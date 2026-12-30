package com.fr4st.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Crystal, anchor, ranged and elytra behaviour. */
final class Advanced {
    private final Config config;
    private int cooldown;
    private boolean fast;

    Advanced(Config config) { this.config = config; }

    String run(Minecraft mc, LocalPlayer player, LivingEntity target, SwordAutopilot.Weapon mode) {
        if (cooldown > 0) cooldown--;
        fast = mode == SwordAutopilot.Weapon.SPEED_MACE;
        return switch (mode) {
            case CRYSTAL -> crystal(mc, player, target);
            case ANCHOR -> anchor(mc, player, target);
            case RANGED -> ranged(mc, player, target);
            case SPEAR_ELYTRA -> spearElytra(mc, player, target);
            case ROCKET_MACE, SPEED_MACE -> rocketMace(mc, player, target);
            default -> elytra(mc, player, target);
        };
    }

    private String crystal(Minecraft mc, LocalPlayer player, LivingEntity target) {
        approach(mc, player.distanceTo(target) > 3.5);
        if (cooldown > 0) return "crystal";
        for (EndCrystal c : mc.level.getEntitiesOfClass(EndCrystal.class, target.getBoundingBox().inflate(4))) {
            if (player.distanceTo(c) > 3 || (player.distanceTo(c) < 2 && player.getHealth() < 14)) continue;
            if (look(player, c.getBoundingBox().getCenter())) {
                mc.gameMode.attack(player, c);
                player.swing(InteractionHand.MAIN_HAND);
                cooldown = config.reactionTicks + 2;
            }
            return "breaking crystal";
        }
        BlockPos base = find(mc, player, target, p ->
                (mc.level.getBlockState(p).is(Blocks.OBSIDIAN) || mc.level.getBlockState(p).is(Blocks.BEDROCK))
                        && mc.level.getBlockState(p.above()).isAir()
                        && mc.level.getEntities(null, new net.minecraft.world.phys.AABB(p.above())).isEmpty());
        if (base != null) {
            if (select(player, Items.END_CRYSTAL)) use(mc, player, base);
            return "placing crystal";
        }
        BlockPos floor = find(mc, player, target, p -> open(mc, p));
        if (floor != null && select(player, Items.OBSIDIAN)) use(mc, player, floor);
        return "placing obsidian";
    }

    private String anchor(Minecraft mc, LocalPlayer player, LivingEntity target) {
        approach(mc, player.distanceTo(target) > 3.5);
        if (cooldown > 0) return "anchor";
        BlockPos placed = find(mc, player, target, p -> mc.level.getBlockState(p).is(Blocks.RESPAWN_ANCHOR));
        if (placed != null) {
            boolean charged = mc.level.getBlockState(placed).getValue(RespawnAnchorBlock.CHARGE) > 0;
            if (!charged && select(player, Items.GLOWSTONE)) use(mc, player, placed);
            else if (charged && player.getHealth() >= 10) {
                for (int slot = 0; slot < 9; slot++) {
                    if (!player.getInventory().getItem(slot).is(Items.GLOWSTONE)) {
                        player.getInventory().setSelectedSlot(slot);
                        use(mc, player, placed);
                        break;
                    }
                }
            }
            return charged ? "detonating" : "charging anchor";
        }
        BlockPos floor = find(mc, player, target, p -> open(mc, p));
        if (floor != null && select(player, Items.RESPAWN_ANCHOR)) use(mc, player, floor);
        return "placing anchor";
    }

    /** Bow, crossbow or trident. */
    private String ranged(Minecraft mc, LocalPlayer player, LivingEntity target) {
        double distance = player.distanceTo(target);
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem
                || held.is(Items.TRIDENT))
                && !select(player, Items.BOW) && !select(player, Items.CROSSBOW)
                && !select(player, Items.TRIDENT)) return "no ranged weapon";
        held = player.getMainHandItem();
        // Rough drop compensation; needs tuning in game.
        boolean onTarget = look(player, target.getEyePosition().add(0, distance * distance * 0.004, 0));
        mc.options.keyDown.setDown(distance < 8);
        if (held.getItem() instanceof CrossbowItem) {
            if (CrossbowItem.isCharged(held)) {
                if (onTarget && cooldown == 0) {
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                    cooldown = 8;
                }
            } else if (cooldown == 0) {
                mc.options.keyUse.setDown(true);
            }
        } else {
            boolean drawn = player.getTicksUsingItem() >= (held.is(Items.TRIDENT) ? 12 : 20);
            mc.options.keyUse.setDown(!(drawn && onTarget));
        }
        return "ranged";
    }

    /** Needs a worn elytra and rockets in the hotbar. */
    private String elytra(Minecraft mc, LocalPlayer player, LivingEntity target) {
        double distance = player.distanceTo(target);
        if (!player.isFallFlying()) {
            look(player, target.getEyePosition());
            // Alternate the key so the second press deploys the wings.
            mc.options.keyJump.setDown(player.onGround() || player.tickCount % 4 < 2);
            return "taking off";
        }
        look(player, target.getEyePosition().add(0, distance > 8 ? 4 : 0, 0));
        boolean slow = player.getDeltaMovement().length() < 0.7;
        if (cooldown == 0 && slow && distance > 6 && select(player, Items.FIREWORK_ROCKET)) {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            cooldown = 30;
        } else if (distance < 4) {
            if (!select(player, Items.MACE)) {
                for (int slot = 0; slot < 9; slot++) {
                    ItemStack item = player.getInventory().getItem(slot);
                    if (item.is(net.minecraft.tags.ItemTags.SWORDS)) player.getInventory().setSelectedSlot(slot);
                }
            }
            if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() == target
                    && player.getAttackStrengthScale(0) >= 0.95f) {
                mc.gameMode.attack(player, target);
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
        return "flying";
    }

    /** Glides at the target with the spear lowered, boosting when slow. */
    private String spearElytra(Minecraft mc, LocalPlayer player, LivingEntity target) {
        if (!player.isFallFlying()) {
            mc.options.keyUse.setDown(false);
            return takeOff(mc, player, target);
        }
        double distance = player.distanceTo(target);
        if (distance < 5) {
            // Pull up and out to line up another pass.
            mc.options.keyUse.setDown(false);
            look(player, player.position().add(player.getLookAngle().scale(10)).add(0, 12, 0));
            return "pulling out";
        }
        look(player, target.getBoundingBox().getCenter());
        if (cooldown == 0 && player.getDeltaMovement().length() < 0.9 && distance > 12) {
            mc.options.keyUse.setDown(false);
            boost(mc, player);
            return "boosting";
        }
        if (!hold(player, s -> s.is(net.minecraft.tags.ItemTags.SPEARS))) return "no spear in hotbar";
        mc.options.keyUse.setDown(true);
        return "charging";
    }

    /** Rocket up, swap elytra for chestplate above the target, smash, swap back. */
    private String rocketMace(Minecraft mc, LocalPlayer player, LivingEntity target) {
        boolean wearingElytra = player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
        double height = player.getY() - target.getY();
        double flat = Math.hypot(target.getX() - player.getX(), target.getZ() - player.getZ());
        if (!wearingElytra) {
            if (player.onGround()) {
                if (cooldown == 0 && select(player, Items.ELYTRA)) {
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                    cooldown = fast ? 2 : 10;
                }
                return "re-equipping elytra";
            }
            if (!select(player, Items.MACE)) return "no mace in hotbar";
            look(player, target.getBoundingBox().getCenter());
            mc.options.keyUp.setDown(flat > 1);
            if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                    && hit.getEntity() == target && player.fallDistance > 1.5) {
                mc.gameMode.attack(player, target);
                player.swing(InteractionHand.MAIN_HAND);
            }
            return "diving";
        }
        if (!player.isFallFlying()) return takeOff(mc, player, target);
        if (height > (fast ? 6 : 10) && flat < 5) {
            if (cooldown == 0 && hold(player, Advanced::isChestplate)) {
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                cooldown = fast ? 2 : 10;
            }
            return "swapping to chestplate";
        }
        look(player, target.position().add(0, fast ? 12 : 18, 0));
        if (cooldown == 0 && height < (fast ? 9 : 14) && player.getDeltaMovement().length() < 0.8) boost(mc, player);
        return "climbing";
    }

    private static boolean isChestplate(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST && !stack.is(Items.ELYTRA);
    }

    private String takeOff(Minecraft mc, LocalPlayer player, LivingEntity target) {
        look(player, target.getEyePosition());
        mc.options.keyJump.setDown(player.onGround() || player.tickCount % 4 < 2);
        return "taking off";
    }

    private void boost(Minecraft mc, LocalPlayer player) {
        if (select(player, Items.FIREWORK_ROCKET)) {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            cooldown = fast ? 10 : 25;
        }
    }

    private boolean hold(LocalPlayer player, java.util.function.Predicate<ItemStack> wanted) {
        for (int slot = 0; slot < 9; slot++) {
            if (wanted.test(player.getInventory().getItem(slot))) {
                player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }
        return false;
    }

    private static void approach(Minecraft mc, boolean forward) {
        mc.options.keyUp.setDown(forward);
    }

    private boolean select(LocalPlayer player, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }
        return false;
    }

    /** Turns toward a point at the configured speed; true once facing it. */
    private boolean look(LocalPlayer player, Vec3 point) {
        Vec3 d = point.subtract(player.getEyePosition());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90 - player.getYRot());
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))) - player.getXRot();
        float max = (float) config.turnSpeed * (fast ? 2.5f : 1);
        player.setYRot(player.getYRot() + Mth.clamp(yaw, -max, max));
        player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp(pitch, -max, max), -90, 90));
        return Math.abs(yaw) < 5 && Math.abs(pitch) < 5;
    }

    /** Clicks the top face of a block once the camera is on it. */
    private void use(Minecraft mc, LocalPlayer player, BlockPos pos) {
        Vec3 top = Vec3.atCenterOf(pos).add(0, 0.5, 0);
        if (!look(player, top)) return;
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(top, Direction.UP, pos, false));
        player.swing(InteractionHand.MAIN_HAND);
        cooldown = config.reactionTicks + 2;
    }

    /** A solid block with free space above, for placing on. */
    private static boolean open(Minecraft mc, BlockPos p) {
        return !mc.level.getBlockState(p).canBeReplaced() && mc.level.getBlockState(p.above()).isAir()
                && mc.level.getEntities(null, new net.minecraft.world.phys.AABB(p.above())).isEmpty();
    }

    /** Nearest match to the target that the player can reach. */
    private static BlockPos find(Minecraft mc, LocalPlayer player, LivingEntity target,
                                 java.util.function.Predicate<BlockPos> test) {
        BlockPos best = null;
        double bestDistance = 12;
        for (BlockPos p : BlockPos.betweenClosed(target.blockPosition().offset(-3, -2, -3),
                target.blockPosition().offset(3, 0, 3))) {
            double d = p.distToCenterSqr(target.position());
            if (d >= bestDistance || player.getEyePosition().distanceTo(Vec3.atCenterOf(p)) > 4.5
                    || !test.test(p)) continue;
            best = p.immutable();
            bestDistance = d;
        }
        return best;
    }
}
