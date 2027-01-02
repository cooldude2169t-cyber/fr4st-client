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
    private int hitDelay;
    private boolean anchorTurn; // alternate crystal pressure with anchor practice
    private boolean fast;
    private int dropTicks, skidTicks;
    private boolean wasGliding;
    // Equipment swaps are asynchronous: wait for the chest slot to confirm the change.
    private int pendingChestSwap;
    private int pendingChestSwapTicks;

    Advanced(Config config) { this.config = config; }

    String run(Minecraft mc, LocalPlayer player, LivingEntity target, SwordAutopilot.Weapon mode) {
        if (!SwordAutopilot.authorised(mc) || player == null || target == null) return "singleplayer only";
        if (cooldown > 0) cooldown--;
        if (hitDelay > 0) hitDelay--;
        fast = mode == SwordAutopilot.Weapon.SPEED_MACE;
        return switch (mode) {
            case CRYSTAL -> crystal(mc, player, target);
            case ANCHOR -> anchor(mc, player, target);
            case RANGED -> ranged(mc, player, target);
            case SPEAR_ELYTRA -> spearElytra(mc, player, target);
            case ROCKET_MACE -> rocketMace(mc, player, target);
            case SPEED_MACE -> speedMace(mc, player, target);
            default -> elytra(mc, player, target);
        };
    }

    private String crystal(Minecraft mc, LocalPlayer player, LivingEntity target) {
        // Use a bow while closing a long gap, then resume close-range crystal practice.
        if (player.distanceTo(target) > 8 && carries(player, Items.BOW) && player.hasLineOfSight(target)) {
            if (!player.getMainHandItem().is(Items.BOW)) select(player, Items.BOW);
            ranged(mc, player, target);
            mc.options.keyDown.setDown(false);
            approach(mc, true);
            return "bowing in";
        }
        mc.options.keyUse.setDown(false);
        approach(mc, player.distanceTo(target) > 3.5);
        if (cooldown > 0) return "crystal";
        for (EndCrystal c : mc.level.getEntitiesOfClass(EndCrystal.class, target.getBoundingBox().inflate(4))) {
            if (c.getBoundingBox().distanceToSqr(player.getEyePosition()) > 9
                    || (player.distanceTo(c) < 2 && player.getHealth() < 14)) continue;
            if (player.getHealth() < 14 && player.distanceToSqr(c) < target.distanceToSqr(c)) continue;
            if (look(player, c.getBoundingBox().getCenter())) {
                mc.gameMode.attack(player, c);
                player.swing(InteractionHand.MAIN_HAND);
                cooldown = 2; // permit the next crystal action on the next opening
                anchorTurn = true;
            }
            return "breaking crystal";
        }
        // Practise a charged sword hit before placing the next crystal.
        if (hitDelay == 0 && target.getHealth() > 8 && player.distanceTo(target) <= 3) {
            for (int slot = 0; slot < 9; slot++) {
                if (!player.getInventory().getItem(slot).is(net.minecraft.tags.ItemTags.SWORDS)) continue;
                player.getInventory().setSelectedSlot(slot);
                look(player, target.getBoundingBox().getCenter());
                if (player.getAttackStrengthScale(0) >= 0.95f
                        && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                        && hit.getEntity() == target) {
                    mc.gameMode.attack(player, target);
                    player.swing(InteractionHand.MAIN_HAND);
                    hitDelay = 40;
                } else if (player.getAttackStrengthScale(0) >= 0.95f) {
                    hitDelay = 10;
                }
                return "hit crystal";
            }
        }
        boolean anchorsAllowed = mc.level.dimension() != net.minecraft.world.level.Level.NETHER;
        if (anchorsAllowed && carries(player, Items.GLOWSTONE)
                && find(mc, player, target, p -> mc.level.getBlockState(p).is(Blocks.RESPAWN_ANCHOR)) != null) {
            return anchor(mc, player, target);
        }
        if (anchorsAllowed && anchorTurn && carries(player, Items.RESPAWN_ANCHOR)
                && carries(player, Items.GLOWSTONE)) {
            return anchor(mc, player, target);
        }
        BlockPos base = find(mc, player, target, p ->
                (mc.level.getBlockState(p).is(Blocks.OBSIDIAN) || mc.level.getBlockState(p).is(Blocks.BEDROCK))
                        && mc.level.getBlockState(p.above()).isAir()
                        && mc.level.getEntities(null, new net.minecraft.world.phys.AABB(p.above())).isEmpty());
        if (anchorsAllowed && (base == null || !carries(player, Items.END_CRYSTAL))
                && carries(player, Items.RESPAWN_ANCHOR) && carries(player, Items.GLOWSTONE)) {
            return anchor(mc, player, target);
        }
        if (base != null && player.getEyePosition().distanceTo(Vec3.atCenterOf(base.above())) <= 3.5) {
            if (!select(player, Items.END_CRYSTAL)) return "no end crystals in hotbar";
            use(mc, player, base);
            cooldown = Math.min(cooldown, 1); // break it on the next opening
            return "placing crystal";
        }
        BlockPos floor = find(mc, player, target, p -> open(mc, p));
        if (!select(player, Items.OBSIDIAN)) return "no obsidian in hotbar";
        if (floor != null) use(mc, player, floor);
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
                if (player.distanceToSqr(Vec3.atCenterOf(placed)) < 4 && player.getHealth() < 14) {
                    return "anchor too close";
                }
                for (int slot = 0; slot < 9; slot++) {
                    if (!player.getInventory().getItem(slot).is(Items.GLOWSTONE)) {
                        player.getInventory().setSelectedSlot(slot);
                        use(mc, player, placed);
                        if (cooldown > 0) anchorTurn = false;
                        break;
                    }
                }
            }
            cooldown = Math.min(cooldown, 1); // charge and detonate back to back
            return charged ? "detonating" : "charging anchor";
        }
        BlockPos floor = find(mc, player, target, p -> open(mc, p));
        if (!select(player, Items.RESPAWN_ANCHOR)) return "no respawn anchor in hotbar";
        if (floor != null) use(mc, player, floor);
        else anchorTurn = false;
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
        boolean sidestepLeft = player.tickCount / 20 % 2 == 0;
        mc.options.keyLeft.setDown(sidestepLeft);
        mc.options.keyRight.setDown(!sidestepLeft);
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
        look(player, aimPoint(player, target));
        if (cooldown == 0 && player.getDeltaMovement().length() < 0.9 && distance > 12) {
            mc.options.keyUse.setDown(false);
            boost(mc, player);
            return "boosting";
        }
        if (!hold(player, s -> s.is(net.minecraft.tags.ItemTags.SPEARS))) return "no spear in hotbar";
        mc.options.keyUse.setDown(true);
        return "charging";
    }

    /** Rocket Mace: deliberate firework-powered climbs before lining up a mace dive. */
    private String rocketMace(Minecraft mc, LocalPlayer player, LivingEntity target) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(Items.ELYTRA)) {
            // Do not repeatedly try to take off while a chestplate swap is still pending.
            if (isChestplate(chest)) return "chestplate equipped";
            if (!player.onGround()) return "need elytra equipped";
            if (!ensureChestItem(mc, player, true)) return "equipping elytra";
        }
        if (!player.isFallFlying()) return takeOff(mc, player, target);
        double distance = player.distanceTo(target);
        double height = player.getY() - target.getY();
        look(player, aimPoint(player, target).add(0, Math.max(5, distance * 0.35), 0));
        if (height < 12 && distance > 5 && cooldown == 0 && player.getDeltaMovement().length() < 1.8) {
            boost(mc, player);
            return "rocket climbing";
        }
        if (distance < 18 && (height >= 8 || height > 0.5 && player.getDeltaMovement().y < 0)) {
            fast = true;
            boolean facing = look(player, aimPoint(player, target));
            if (height > 0.5 && player.getDeltaMovement().y < 0) {
                boolean inReach = facing && player.hasLineOfSight(target)
                        && target.getBoundingBox().distanceToSqr(player.getEyePosition()) <= 9;
                if (!inReach && selectSword(player)) return "rocket mace dive";
                boolean charged = player.getAttackStrengthScale(0) >= 0.5f;
                if (!select(player, Items.MACE)) return "no mace in hotbar";
                if (inReach && charged && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                        && hit.getEntity() == target) {
                    mc.gameMode.attack(player, target);
                    player.swing(InteractionHand.MAIN_HAND);
                }
            }
            if (!ensureChestItem(mc, player, false)) return "swapping to chestplate";
            return "chestplate equipped";
        }
        if (cooldown == 0 && distance > 10 && player.getDeltaMovement().length() < 1.0) {
            boost(mc, player);
            return "re-boosting";
        }
        select(player, Items.MACE);
        return "lining up rocket dive";
    }

    /** AdamRoro-inspired fast-cycle practice pattern; not a reproduction of a player's gameplay. */
    private String speedMace(Minecraft mc, LocalPlayer player, LivingEntity target) {
        // A confirmed chest-slot transition is required before entering the chestplate phase.
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            if (dropTicks > 0 && !player.onGround()) {
                dropTicks--;
                look(player, aimPoint(player, target));
                if (!select(player, Items.MACE)) return "no mace in hotbar";
                if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() == target) {
                    mc.gameMode.attack(player, target);
                    player.swing(InteractionHand.MAIN_HAND);
                    dropTicks = 0;
                }
                return "speed mace drop";
            }
            dropTicks = 0;
            if (!ensureChestItem(mc, player, true)) return "waiting for elytra swap";
            return "re-equipping";
        }
        // Elytra skid: on touchdown with speed, jump and re-open the wings to keep momentum.
        boolean touchedDown = wasGliding && player.onGround()
                && player.getDeltaMovement().horizontalDistance() > 0.5;
        wasGliding = player.isFallFlying();
        if (touchedDown) skidTicks = 8;
        if (skidTicks > 0 && !player.isFallFlying()) {
            skidTicks--;
            look(player, target.getEyePosition());
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            // Press, release, press: jump off the ground, then deploy.
            mc.options.keyJump.setDown(skidTicks % 2 == 1);
            return "ely skid";
        }
        skidTicks = 0;
        if (!player.isFallFlying()) return takeOff(mc, player, target);
        double distance = player.distanceTo(target);
        double height = player.getY() - target.getY();
        if (distance < 6 && height > 2 && player.getDeltaMovement().y < 0) {
            look(player, aimPoint(player, target));
            if (!ensureChestItem(mc, player, false)) return "waiting for chestplate swap";
            dropTicks = 10;
            return "chestplate equipped";
        }
        // Far out and already low: aim near the ground to set up a skid.
        double lift = distance > 14 && height < 6 ? -0.5 : distance > 8 ? 5 : 1;
        look(player, aimPoint(player, target).add(0, lift, 0));
        if (cooldown == 0 && distance > 7 && player.getDeltaMovement().length() < 1.25) {
            boost(mc, player);
            return "speed re-boost";
        }
        if (distance < 10 && height < 4) {
            look(player, player.position().add(player.getLookAngle().scale(8)).add(0, 7, 0));
            select(player, Items.MACE);
            return "quick pull-up";
        }
        select(player, Items.MACE);
        return "speed reposition";
    }
    /**
     * Requests a chest-slot change once, then waits for the server/client inventory
     * state to confirm it. This prevents a one-tick useItem call from being mistaken
     * for a completed equipment swap.
     */
    private boolean ensureChestItem(Minecraft mc, LocalPlayer player, boolean wantElytra) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        if (wantElytra ? worn.is(Items.ELYTRA) : isChestplate(worn)) {
            pendingChestSwap = 0;
            pendingChestSwapTicks = 0;
            return true;
        }

        int requested = wantElytra ? 1 : 2;
        if (pendingChestSwap == requested) {
            if (pendingChestSwapTicks > 0) {
                pendingChestSwapTicks--;
                return false;
            }
            // Timed out without confirmation; clear and allow a fresh attempt.
            pendingChestSwap = 0;
        } else if (pendingChestSwap != 0) {
            pendingChestSwap = 0;
            pendingChestSwapTicks = 0;
        }

        boolean selected = wantElytra
                ? select(player, Items.ELYTRA)
                : hold(player, Advanced::isChestplate);
        if (!selected) return false;

        mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        pendingChestSwap = requested;
        pendingChestSwapTicks = 8;
        return false;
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

    private static boolean selectSword(LocalPlayer player) {
        for (int slot = 0; slot < 9; slot++) {
            if (!player.getInventory().getItem(slot).is(net.minecraft.tags.ItemTags.SWORDS)) continue;
            player.getInventory().setSelectedSlot(slot);
            return true;
        }
        return false;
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

    private static boolean carries(LocalPlayer player, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(item)) return true;
        }
        return false;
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

    /** Leads moving targets with a bounded constant-velocity estimate. */
    private static Vec3 aimPoint(LocalPlayer player, LivingEntity target) {
        Vec3 center = target.getBoundingBox().getCenter();
        if (player.distanceTo(target) < 6) return center;
        Vec3 velocity = target.position().subtract(target.xo, target.yo, target.zo);
        double eta = RelativeMotionPredictor.predict(player.position(), player.getDeltaMovement(),
                target.position(), velocity, 4).etaTicks();
        return center.add(velocity.scale(eta));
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

    /** Searches near a short predicted target position while measuring distance to its current position. */
    private static BlockPos find(Minecraft mc, LocalPlayer player, LivingEntity target,
                                 java.util.function.Predicate<BlockPos> test) {
        Vec3 lead = target.position().add(target.getDeltaMovement().scale(3));
        BlockPos center = BlockPos.containing(lead);
        BlockPos best = null;
        double bestDistance = 12;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-3, -2, -3), center.offset(3, 0, 3))) {
            double d = p.distToCenterSqr(target.position());
            if (d >= bestDistance || player.getEyePosition().distanceTo(Vec3.atCenterOf(p)) > 4.5
                    || !test.test(p)) continue;
            best = p.immutable();
            bestDistance = d;
        }
        return best;
    }
}
