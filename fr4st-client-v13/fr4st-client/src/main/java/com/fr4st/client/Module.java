package com.fr4st.client;

import net.minecraft.client.Minecraft;

public abstract class Module {
    public final String name;
    private boolean enabled;

    protected Module(String name) { this.name = name; }

    public boolean enabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (!value) onDisable(Minecraft.getInstance());
    }

    public void tick(Minecraft mc) {}

    /** Draws HUD text from y down and returns the next free y. */
    public int hud(net.minecraft.client.gui.GuiGraphics graphics, Minecraft mc, int y) {
        graphics.drawString(mc.font, name, 4, y, 0xFFAAAAAA);
        return y + 10;
    }

    protected void onDisable(Minecraft mc) {}
}
