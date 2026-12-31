package ru.buddydog.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import ru.buddydog.BuddyMod;

public class BuddyClient implements ClientModInitializer {
    public static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(BuddyModel.LAYER, BuddyModel::createBodyLayer);
        EntityRendererRegistry.register(BuddyMod.BUDDY, BuddyRenderer::new);

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.buddydog.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.buddydog"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null && client.player != null) client.setScreen(new BuddyScreen());
            }
        });
    }
}
