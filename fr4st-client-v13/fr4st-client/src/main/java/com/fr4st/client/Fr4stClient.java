package com.fr4st.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Fr4stClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("fr4st");

    @Override
    public void onInitializeClient() {
        NativeBridge.initialize();
        if (NativeBridge.isLoaded()) LOG.info("{}", NativeBridge.buildInfo());
        Config config = Config.load();
        SwordAutopilot autopilot = new SwordAutopilot(config);
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("fr4st", "main"));
        KeyMapping toggle = key("key.fr4st.autopilot", GLFW.GLFW_KEY_K, category);
        KeyMapping stop = key("key.fr4st.stop", GLFW.GLFW_KEY_END, category);

        var modules = java.util.List.of(
                new Esp(config), new Combat.AutoTotem(), new Combat.AimAssist(config),
                new Combat.AutoClicker(config), new Combat.TargetHud(), new Macros());
        var guiModules = new java.util.ArrayList<Module>(modules);
        guiModules.add(autopilot);
        KeyMapping gui = key("key.fr4st.gui", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        int[] keys = {GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_Y, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_H};
        var binds = new java.util.ArrayList<KeyMapping>();
        for (int i = 0; i < keys.length; i++) {
            binds.add(key("key.fr4st.module" + i, keys[i], category));
        }

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean allowed = SwordAutopilot.authorised(mc) && mc.player != null && mc.level != null;
            while (gui.consumeClick()) {
                if (allowed) mc.setScreen(new ClickGui(guiModules));
            }
            for (int i = 0; i < modules.size(); i++) {
                Module module = modules.get(i);
                while (i < binds.size() && binds.get(i).consumeClick()) {
                    if (allowed) {
                        module.setEnabled(!module.enabled());
                        mc.player.displayClientMessage(Component.literal(
                                module.name + (module.enabled() ? " on" : " off")), true);
                    }
                }
                if (!allowed) module.setEnabled(false);
                else if (module.enabled() && !(module instanceof Macros && autopilot.enabled())) module.tick(mc);
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fr4st", "modules"), (graphics, delta) -> {
            int y = 30;
            for (Module module : modules) {
                if (module.enabled()) y = module.hud(graphics, Minecraft.getInstance(), y);
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            while (toggle.consumeClick()) {
                if (autopilot.enabled()) autopilot.setEnabled(false);
                else if (SwordAutopilot.authorised(mc)) autopilot.setEnabled(true);
                else if (mc.player != null) {
                    mc.player.displayClientMessage(Component.literal("Fr4st: only in worlds you host"), true);
                }
            }
            while (stop.consumeClick()) autopilot.setEnabled(false);
            if (autopilot.enabled()) autopilot.tick(mc);
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fr4st", "hud"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !autopilot.aiSettings.showHud) return;
            var settings = autopilot.aiSettings;
            String title = settings.compactHud ? "FR4ST " + mc.getFps() + " FPS" : "FR4ST CLIENT | " + mc.getFps() + " FPS";
            int x = settings.hudRight ? mc.getWindow().getGuiScaledWidth() - mc.font.width(title) - 5 : 4;
            graphics.drawString(mc.font, title, x, 4, 0xFF7FDBFF);
            if (settings.showBotStatus && autopilot.enabled()) {
                String line = "Autopilot: " + autopilot.status;
                int statusX = settings.hudRight ? mc.getWindow().getGuiScaledWidth() - mc.font.width(line) - 5 : 4;
                graphics.drawString(mc.font, line, statusX, 16, 0xFFFFFFFF);
            }
        });
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, InputConstants.Type.KEYSYM, code, category));
    }
}
