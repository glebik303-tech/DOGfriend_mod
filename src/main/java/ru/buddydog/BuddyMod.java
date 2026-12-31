package ru.buddydog;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public class BuddyMod implements ModInitializer {
    public static final String ID = "buddydog";
    public static final ResourceLocation COMMAND_PACKET = new ResourceLocation(ID, "command");

    public static final EntityType<BuddyEntity> BUDDY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, new ResourceLocation(ID, "buddy"),
            EntityType.Builder.<BuddyEntity>of(BuddyEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.45F).clientTrackingRange(10).build("buddy"));

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(BUDDY, BuddyEntity.createAttributes());

        Item egg = Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(ID, "buddy_spawn_egg"),
                new SpawnEggItem(BUDDY, 0xD68A3A, 0xF6E2BE, new Item.Properties()));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> entries.accept(egg));

        ServerPlayNetworking.registerGlobalReceiver(COMMAND_PACKET, (server, player, handler, buf, sender) -> {
            int index = buf.readVarInt();
            server.execute(() -> Orders.handle(player, index));
        });
    }
}
