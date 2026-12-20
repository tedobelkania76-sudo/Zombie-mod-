package com.zombieapoc.client;

import com.zombieapoc.ModEntities;
import com.zombieapoc.ZombieApocMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ZombieApocClient implements ClientModInitializer {
    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        // название категории берётся из lang: key.category.zombieapoc.main
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(ZombieApocMod.MOD_ID, "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.zombieapoc.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        EntityRendererRegistry.register(ModEntities.TEAMMATE, TeammateRenderer::new);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new TeammateScreen());
                }
            }
        });
    }
}
