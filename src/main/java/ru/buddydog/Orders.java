package ru.buddydog;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Выполнение команд из меню на сервере. */
public final class Orders {
    private Orders() {}

    public static void handle(ServerPlayer player, int index) {
        if (index < 0 || index >= Command.values().length || player.isSpectator()) return;
        Command command = Command.values()[index];
        ServerLevel level = player.serverLevel();
        List<BuddyEntity> mine = level.getEntitiesOfClass(BuddyEntity.class,
                player.getBoundingBox().inflate(128), b -> b.isAlive() && b.isOwnedBy(player));

        if (mine.isEmpty()) {
            if (command == Command.CALL) call(player, level);
            else player.displayClientMessage(Component.translatable("buddydog.no_buddy"), false);
            return;
        }
        for (BuddyEntity buddy : mine) buddy.obey(command, player);
    }

    private static void call(ServerPlayer player, ServerLevel level) {
        // сначала берём дикого Дружка рядом, иначе создаём нового
        List<BuddyEntity> wild = level.getEntitiesOfClass(BuddyEntity.class,
                player.getBoundingBox().inflate(16), b -> b.isAlive() && !b.isTame());
        BuddyEntity buddy = wild.isEmpty() ? BuddyMod.BUDDY.create(level) : wild.get(0);
        if (buddy == null) return;
        if (wild.isEmpty()) {
            buddy.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            level.addFreshEntity(buddy);
        }
        buddy.tame(player);
        buddy.chatter.force(Phrase.GREET);
    }
}
