package com.fr4st.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

public final class Combat {
    private Combat() {}

    public static final class AutoTotem extends Module {
        private int cooldown;

        public AutoTotem() { super("Auto Totem"); }

        @Override
        public void tick(Minecraft mc) {
            if (cooldown > 0) { cooldown--; return; }
            var player = mc.player;
            if (mc.screen != null || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
            // Inventory menu: 9-35 main, 36-44 hotbar. Button 40 swaps with offhand.
            for (int slot = 9; slot <= 44; slot++) {
                if (player.inventoryMenu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) {
                    mc.gameMode.handleInventoryMouseClick(
                            player.inventoryMenu.containerId, slot, 40, ClickType.SWAP, player);
                    cooldown = 5;
                    return;
                }
            }
        }
    }

    /** Nudges the camera only while you hold attack. */
    public static final class AimAssist extends Module {
        private final Config config;

        public AimAssist(Config config) { super("Aim Assist"); this.config = config; }

        @Override
        public void tick(Minecraft mc) {
            var player = mc.player;
            if (mc.screen != null || !mc.options.keyAttack.isDown()) return;
            float bestYaw = 0;
            double best = config.aimAssistFov;
            for (var entity : mc.level.entitiesForRendering()) {
                if (!(entity.getType() == EntityType.ZOMBIE) || entity == player) continue;
                if (!entity.isAlive() || entity.isInvisible() || player.distanceTo(entity) > 5
                        || !player.hasLineOfSight(entity)) continue;
                var d = entity.position().subtract(player.position());
                float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90 - player.getYRot());
                if (Math.abs(yaw) < best) { best = Math.abs(yaw); bestYaw = yaw; }
            }
            float max = (float) config.aimAssistSpeed;
            player.setYRot(player.getYRot() + Mth.clamp(bestYaw * 0.3f, -max, max));
        }
    }

    /** Attacks the entity under your crosshair while you hold attack. */
    public static final class AutoClicker extends Module {
        private final Config config;
        private double budget;

        public AutoClicker(Config config) { super("Auto Clicker"); this.config = config; }

        @Override
        public void tick(Minecraft mc) {
            budget = Math.min(1, budget + Mth.clamp(config.clicksPerSecond, 1, 20) / 20.0);
            if (mc.screen != null || !mc.options.keyAttack.isDown() || budget < 1) return;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity().getType() == EntityType.ZOMBIE) {
                mc.gameMode.attack(mc.player, hit.getEntity());
                mc.player.swing(InteractionHand.MAIN_HAND);
                budget -= 1;
            }
        }
    }

    public static final class TargetHud extends Module {
        public TargetHud() { super("Target HUD"); }

        @Override
        public int hud(GuiGraphics g, Minecraft mc, int y) {
            if (mc.player == null) return y;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity t) {
                y = line(g, mc, y, String.format("%s  %.1f HP  %.1f blocks",
                        t.getName().getString(), t.getHealth(), mc.player.distanceTo(t)));
            }
            y = line(g, mc, y, "Attack charge: " + (int) (mc.player.getAttackStrengthScale(0) * 100) + "%");
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack item = mc.player.getItemBySlot(slot);
                if (item.isDamageableItem()) {
                    y = line(g, mc, y, item.getHoverName().getString() + ": "
                            + (item.getMaxDamage() - item.getDamageValue()));
                }
            }
            return y;
        }

        private int line(GuiGraphics g, Minecraft mc, int y, String text) {
            g.drawString(mc.font, text, 4, y, 0xFFFFFFFF);
            return y + 10;
        }
    }
}
