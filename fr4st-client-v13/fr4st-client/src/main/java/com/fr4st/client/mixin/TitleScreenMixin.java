package com.fr4st.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class) // the game class we hook
public abstract class TitleScreenMixin {
    // Run at the end of TitleScreen.render, so our text draws on top.
    @Inject(method = "render", at = @At("TAIL"))
    private void fr4st$drawMessage(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        graphics.drawString(Minecraft.getInstance().font, "Hello from Fr4st!", 4, 4, 0xFF7FDBFF);
    }
}
