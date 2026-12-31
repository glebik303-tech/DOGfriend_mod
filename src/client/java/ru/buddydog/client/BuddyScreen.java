package ru.buddydog.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import ru.buddydog.BuddyMod;
import ru.buddydog.Command;

/** Меню выбора задания. */
public class BuddyScreen extends Screen {
    public BuddyScreen() {
        super(Component.translatable("buddydog.menu.title"));
    }

    @Override
    protected void init() {
        Command[] commands = Command.values();
        for (int i = 0; i < commands.length; i++) {
            Command command = commands[i];
            int x = width / 2 - 154 + (i % 2) * 158;
            int y = height / 2 - 44 + (i / 2) * 24;
            addRenderableWidget(Button.builder(Component.translatable(command.translationKey()), b -> send(command))
                    .bounds(x, y, 150, 20).build());
        }
    }

    private void send(Command command) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(command.ordinal());
        ClientPlayNetworking.send(BuddyMod.COMMAND_PACKET, buf);
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 66, 0xFFD27F);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (BuddyClient.menuKey.matches(key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
