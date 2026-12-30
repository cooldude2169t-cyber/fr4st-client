package com.fr4st.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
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
    private boolean diving;
    private boolean extending;
    private boolean diveBoosted;
    private boolean restoreElytra;
    private SwordAutopilot.Weapon lastMode;

    Advanced(Config config) { this.config = config; }

    String run(Minecraft mc, LocalPlayer player, LivingEntity target, SwordAutopilot.Weapon mode) {
        if (!SwordAutopilot.authorised(mc) || player == null || target == null) return "singleplayer only";
        if (cooldown > 0) cooldown--;
        if (mode != lastMode) { diving = false; extending = false; diveBoosted = false; restoreElytra = false; lastMode = mode; }
        fast = mode == SwordAutopilot.Weapon.SPEED_MACE;
        return switch (mode) {
            case CRYSTAL -> crystal(mc, player, target);
            case ANCHOR -> anchor(mc, player, target);
            case RANGED -> ranged(mc, player, target);
            case SPEAR_ELYTRA -> spearElytra(mc, player, target);
            case ROCKET_MACE, SPEED_MACE -> maceDive(mc, player, target);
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

    /** Glides toward the target, then climbs ahead to establish a safe spear pass. */
    private String spearElytra(Minecraft mc, LocalPlayer player, LivingEntity target) {
        if (!player.isFallFlying()) {
            mc.options.keyUse.setDown(false);
            return takeOff(mc, player, target);
        }
        double distance = player.distanceTo(target);
        if (distance < 5 || extending) {
            mc.options.keyUse.setDown(false);
            extending = true;
            if (climbAhead(player, target)) extending = false;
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

    /** Shared rocket-mace state machine; SPEED_MACE uses a shorter cycle. */
    private String maceDive(Minecraft mc, LocalPlayer player, LivingEntity target) {
        if (restoreElytra) {
            if (swapChestItem(mc, player, Items.ELYTRA)) restoreElytra = false;
            else return "elytra not in hotbar";
        }
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            if (!player.onGround()) return "need elytra equipped";
            if (select(player, Items.ELYTRA)) mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            return "equipping elytra";
        }
        if (!player.isFallFlying()) return takeOff(mc, player, target);

        double distance = player.distanceTo(target);
        double height = player.getY() - target.getY();
        Vec3 predictedTarget = flightTarget(player, target, fast ? 4.0 : 2.5);
        if (diving && (distance < 3.5 || player.getDeltaMovement().y > 0.2)) {
            diving = false;
            extending = true;
            diveBoosted = false;
        }
        if (extending) {
            if (climbAhead(player, target)) extending = false;
            return "extending after dive";
        }
        if (!diving && height < config.diveHeight && distance > 4) {
            look(player, predictedTarget.add(0, config.diveHeight, 0));
            if (!diveBoosted && cooldown == 0 && player.getDeltaMovement().length() < (fast ? 1.15 : 1.55)) {
                boost(mc, player);
                diveBoosted = true;
                return "climbing for dive";
            }
            if (height < config.diveHeight * 0.65 && distance > config.runUp * 0.5 && cooldown == 0) {
                look(player, predictedTarget.add(0, config.diveHeight * 0.9, 0));
            }
            return "lining up dive";
        }
        if (!diving && height >= config.diveHeight * 0.65 && distance <= config.runUp) {
            diving = true;
        }
        if (diving) return dive(mc, player, target);
        if (cooldown == 0 && distance > config.runUp && player.getDeltaMovement().length() < 1.0) {
            boost(mc, player);
            return "re-boosting";
        }
        select(player, Items.MACE);
        look(player, predictedTarget.add(0, Math.max(3, config.diveHeight * 0.5), 0));
        return "approaching dive lane";
    }

    /** Commits to a mace pass only while descending and aligned to the selected target. */
    private String dive(Minecraft mc, LocalPlayer player, LivingEntity target) {
        look(player, flightTarget(player, target, fast ? 3.5 : 2.0));
        if (!select(player, Items.MACE)) return "no mace in hotbar";
        if (player.getDeltaMovement().y < 0
                && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() == target && player.getAttackStrengthScale(0) >= 0.5f) {
            // Swap to a chestplate for the impact tick, then restore the elytra next tick.
            if (swapChestItem(mc, player, null)) restoreElytra = true;
            mc.gameMode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND);
            cooldown = fast ? 5 : config.boostCooldown;
            diving = false;
            extending = true;
            diveBoosted = false;
            return "mace dive hit";
        }
        if (distancePassed(player, target) || player.getY() < target.getY() + 1) {
            diving = false;
            extending = true;
            diveBoosted = false;
            return "dive passed";
        }
        return "diving";
    }

    private boolean distancePassed(LocalPlayer player, LivingEntity target) {
        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(player.position());
        return toTarget.length() < 2.5 && player.getDeltaMovement().dot(toTarget) < 0;
    }

    /** Predicts horizontal target motion so fast rocket passes lead moving targets. */
    private Vec3 flightTarget(LocalPlayer player, LivingEntity target, double ticks) {
        Vec3 velocity = target.position().subtract(target.xo, target.yo, target.zo);
        double lead = Mth.clamp(ticks, 0.0, 5.0);
        return target.getBoundingBox().getCenter().add(velocity.x * lead, velocity.y * lead * 0.35, velocity.z * lead);
    }

    /** Pulls up and aims beyond the target to create room for the next approach. */
    private boolean climbAhead(LocalPlayer player, LivingEntity target) {
        Vec3 forward = target.position().subtract(player.position()).normalize();
        Vec3 point = target.position().add(forward.scale(config.runUp)).add(0, config.diveHeight, 0);
        look(player, point);
        return player.getY() >= target.getY() + config.diveHeight * 0.8
                && player.position().distanceTo(target.position()) >= config.runUp * 0.65;
    }

    private static boolean isChestplate(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST && !stack.is(Items.ELYTRA);
    }

    /** Swaps the chest slot with a matching hotbar item using the inventory's SWAP action.
     * A null wanted item means any chestplate. Returns false when no matching item is available.
     */
    private boolean swapChestItem(Minecraft mc, LocalPlayer player, Item wanted) {
        if (wanted == null && isChestplate(player.getItemBySlot(EquipmentSlot.CHEST))) return true;
        if (wanted != null && player.getItemBySlot(EquipmentSlot.CHEST).is(wanted)) return true;
        for (int hotbar = 0; hotbar < 9; hotbar++) {
            ItemStack candidate = player.getInventory().getItem(hotbar);
            boolean match = wanted == null ? isChestplate(candidate) : candidate.is(wanted);
            if (!match) continue;
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, 6, hotbar, ClickType.SWAP);
            return wanted == null ? isChestplate(player.getItemBySlot(EquipmentSlot.CHEST))
                    : player.getItemBySlot(EquipmentSlot.CHEST).is(wanted);
        }
        return false;
    }

    private String takeOff(Minecraft mc, LocalPlayer player, LivingEntity target) {
        look(player, target.getEyePosition());
        mc.options.keyJump.setDown(player.onGround() || player.tickCount % 4 < 2);
        return "taking off";
    }

    private void boost(Minecraft mc, LocalPlayer player) {
        if (select(player, Items.FIREWORK_ROCKET)) {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            cooldown = fast ? Math.max(6, config.boostCooldown / 3) : config.boostCooldown;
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
