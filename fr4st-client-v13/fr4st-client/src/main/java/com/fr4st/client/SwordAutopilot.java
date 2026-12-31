package com.fr4st.client;

import com.fr4st.client.brain.CombatBrain;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Random;

public final class SwordAutopilot extends Module {
    private final Config config;
    private final Advanced advanced;
    private final CombatBrain combatBrain = new CombatBrain();
    private final SwordNeuralPolicy neuralPolicy = SwordNeuralPolicy.load();
    private final SwordSelfPlayTrainer neuralTrainer = new SwordSelfPlayTrainer();
    private SwordSelfPlayTrainer.Session trainingSession;
    private boolean continuousTraining;
    private int completedTrainingBatches;
    private int totalChallengerWins;

    private final Random random = new Random();
    private LivingEntity target;
    private int reaction, strafeTicks, strafeDir = 1;
    private double errorYaw, errorPitch;
    private float yawVelocity, pitchVelocity;
    public String status = "idle";
    public String trainingSummary = "Not run yet";
    public enum Weapon { SWORD, MACE, SPEAR, AXE, BOXING, SUMO, UHC, MIXED, CRYSTAL, ANCHOR, RANGED, ELYTRA, SPEAR_ELYTRA, ROCKET_MACE, SPEED_MACE }
    public Weapon weapon = Weapon.SWORD;
    private int windCooldown, tapTicks;
    public boolean ht1;
    public enum Style { BALANCED, AGGRESSIVE, DEFENSIVE, HT1_PRESSURE, HT1_ORBIT, HT1_COUNTER, HT1_COMBO }
    public Style style = Style.BALANCED;
    public final Stats stats = new Stats();
    public final AiSettings aiSettings = AiSettings.load();
    public final PerformanceTracker performance = new PerformanceTracker();
    private float lastHealth, lastTargetHealth;
    private double engagementDealt, engagementTaken;
    private com.fr4st.client.brain.learning.KitLearning.Kit engagementKit;
    private int opponentRecovery;

    public SwordAutopilot(Config config) {
        super("Autopilot");
        this.config = config;
        this.advanced = new Advanced(config, combatBrain);
        this.weapon = aiSettings.profile.weapon;
        applyPersonality();
    }

    /** Only worlds hosted by this client. Never remote servers. */
    public static boolean authorised(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) return false;
        var server = mc.getSingleplayerServer();
        return server != null && !server.isPublished();
    }

    private boolean clutched;

    @Override
    public void tick(Minecraft mc) {
        fight(mc);
        if (enabled() && authorised(mc) && mc.screen == null && mc.player != null) {
            jumpReset(mc, mc.player);
            waterClutch(mc, mc.player);
        }
    }

    /** Jump on the tick a hit lands to cut the knockback taken. */
    private void jumpReset(Minecraft mc, LocalPlayer player) {
        if (player.hurtTime >= 9 && player.onGround()) mc.options.keyJump.setDown(true);
    }

    /** Places water just before a hard landing, then scoops it back up. */
    private void waterClutch(Minecraft mc, LocalPlayer player) {
        if (clutched && player.isInWater()) {
            if (select(player, st -> st.is(Items.BUCKET))) {
                player.setXRot(90);
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            }
            clutched = false;
            return;
        }
        if (player.onGround() || player.isFallFlying() || player.fallDistance <= 4
                || player.getDeltaMovement().y > -0.5) return;
        for (int down = 1; down <= 3; down++) {
            var below = net.minecraft.core.BlockPos.containing(player.position().add(0, -down, 0));
            if (mc.level.getBlockState(below).isAir()) continue;
            if (select(player, st -> st.is(Items.WATER_BUCKET))) {
                player.setXRot(90);
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                clutched = true;
            }
            return;
        }
    }

    private void fight(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player != null && !player.isAlive() && target != null) {
            stats.result(aiSettings.profile.name(), false);
            if (aiSettings.trainingTelemetry) performance.result(aiSettings.profile, false);
            var kit = engagementKit != null ? engagementKit : learningKit();
            if (kit != null) combatBrain.recordKitOutcome(kit, false,
                    engagementDealt, engagementTaken + Math.max(0, lastHealth - player.getHealth()));
            engagementDealt = engagementTaken = 0;
            engagementKit = null;
        }
        if (player == null || mc.level == null || !authorised(mc) || !player.isAlive()) {
            setEnabled(false);
            return;
        }
        if (mc.screen != null) { release(mc); return; }

        if (target != null) {
            Stats.Mode record = stats.get(aiSettings.profile.name());
            record.dealt += Math.max(0, lastTargetHealth - target.getHealth());
            double dealt = Math.max(0, lastTargetHealth - target.getHealth());
            double taken = Math.max(0, lastHealth - player.getHealth());
            engagementDealt += dealt;
            engagementTaken += taken;
            record.taken += taken;
            if (aiSettings.trainingTelemetry) {
                performance.sample(aiSettings.profile,
                        player.getLookAngle().dot(target.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize()) > 0.985,
                        Math.abs(player.distanceTo(target) - aiSettings.profile.preferredRange) <= 1.25,
                        dealt, taken);
            }
                // Long approaches are not spacing mistakes, so only analyse close fighting.
                if (player.distanceTo(target) < 8) {
                    performance.observe(aiSettings.profile,
                            player.getLookAngle().dot(target.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize()) > 0.985,
                            player.distanceTo(target) - aiSettings.profile.preferredRange, dealt, taken);
                }
            if (target.isDeadOrDying()) {
                stats.result(aiSettings.profile.name(), true);
                if (aiSettings.trainingTelemetry) performance.result(aiSettings.profile, true);
                var kit = engagementKit != null ? engagementKit : learningKit();
                if (kit != null) combatBrain.recordKitOutcome(kit, true,
                        engagementDealt, engagementTaken);
                engagementDealt = engagementTaken = 0;
                engagementKit = null;
                target = null;
            }
        }
        lastHealth = player.getHealth();
        LivingEntity next = findTarget(mc, player);
        if (next != null) lastTargetHealth = next.getHealth();
        if (next != target) {
            target = next;
            yawVelocity = pitchVelocity = 0;
            engagementDealt = engagementTaken = 0;
            engagementKit = null;
            if (target != null && aiSettings.trainingTelemetry) performance.engagement(aiSettings.profile);
            reaction = reactionDelay();
            if (target != null) lastTargetHealth = target.getHealth();
        }
        if (target == null) { release(mc); status = "searching"; return; }
        if (reaction > 0) { reaction--; release(mc); status = "reacting"; return; }

        double distance = player.distanceTo(target);
        Weapon mode = weapon == Weapon.MIXED ? choose(player, distance) : weapon;
        engagementKit = learningKit(mode);
        combatBrain.setActiveKit(engagementKit);
        combatBrain.update(player, target, aiSettings.profile.preferredRange);
        if (--strafeTicks <= 0) {
            boolean competitive = ht1 || aiSettings.personality == AiSettings.Personality.HT1_COMPETITIVE
                    || style.name().startsWith("HT1_");
            strafeTicks = switch (style) {
                case HT1_ORBIT -> 4 + random.nextInt(5);
                case HT1_COUNTER -> 9 + random.nextInt(6);
                case HT1_PRESSURE -> 5 + random.nextInt(5);
                case HT1_COMBO -> 6 + random.nextInt(6);
                default -> competitive ? 6 + random.nextInt(7) : 8 + random.nextInt(14);
            };
            if (competitive && target != null) {
                // Prefer a continuous lateral lane; occasionally reverse to avoid a perfectly
                // predictable orbit. This is a practice-style movement pattern, not rank emulation.
                double yaw = Math.toRadians(player.getYRot());
                Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
                Vec3 side = new Vec3(forward.z, 0, -forward.x);
                double targetLateral = target.getDeltaMovement().dot(side);
                strafeDir = Math.abs(targetLateral) > 0.025
                        ? (targetLateral > 0 ? -1 : 1)
                        : (random.nextBoolean() ? 1 : -1);
                if (style == Style.HT1_COUNTER && target.swinging) strafeDir = -strafeDir;
                else if (style == Style.HT1_ORBIT && random.nextInt(8) == 0) strafeDir = -strafeDir;
                else if (random.nextInt(adapts() && performance.get(aiSettings.profile).losingTrades()
                        ? 3 : style == Style.HT1_PRESSURE ? 8 : 5) == 0) strafeDir = -strafeDir;
            } else {
                strafeDir = random.nextInt(3) - 1;
            }
            double precision = switch (aiSettings.personality) {
                case MECHANICAL -> 0.2;
                case HT1_COMPETITIVE -> 0.28;
                case TACTICAL -> 0.45;
                case ADAPTIVE -> 0.6;
                case MIXED_SPECIALIST -> 0.35;
                case AGGRESSIVE, DEFENSIVE -> 1.0;
            };
            if (adapts() && performance.get(aiSettings.profile).weakAim()) precision *= 0.7;
            errorYaw = random.nextGaussian() * config.aimError * precision;
            errorPitch = random.nextGaussian() * config.aimError * precision * 0.5;
        }
        if (windCooldown > 0) windCooldown--;
        if (mode.ordinal() >= Weapon.CRYSTAL.ordinal()) {
            // Release movement only, so bows stay drawn between ticks.
            boolean using = mc.options.keyUse.isDown();
            release(mc);
            mc.options.keyUse.setDown(using && (mode == Weapon.RANGED || mode == Weapon.SPEAR_ELYTRA));
            status = advanced.run(mc, player, target, mode);
            return;
        }
        if ((mode == Weapon.UHC || mode == Weapon.SWORD || mode == Weapon.AXE) && heal(mc, player)) return;
        if (mode == Weapon.SWORD && target.isBlocking() && has(player, st -> st.is(ItemTags.AXES))) mode = Weapon.AXE;
        if (mode == Weapon.MACE) { mace(mc, player, distance); return; }
        if (mode == Weapon.SPEAR) { spear(mc, player, distance); return; }
        if (mode == Weapon.AXE) { axe(mc, player, distance); return; }
        if (mode == Weapon.BOXING || mode == Weapon.SUMO) { fists(mc, player, distance, mode == Weapon.SUMO); return; }
        mc.options.keyUse.setDown(false);
        if (!select(player, st -> st.is(ItemTags.SWORDS))) {
            release(mc);
            status = "no sword in hotbar";
            return;
        }
        var movementIntent = combatBrain.movementIntent(true);
        if (movementIntent.strafeDirection() != 0) strafeDir = movementIntent.strafeDirection();
        aim(player, target);
        double retreatAt = switch (aiSettings.personality) {
            case AGGRESSIVE -> 4;
            case DEFENSIVE -> 11;
            case TACTICAL -> target.swinging ? 8 : 6;
            case ADAPTIVE -> performance.get(aiSettings.profile).damageTradeScore() < 45 ? 9 : 6;
            case MECHANICAL, MIXED_SPECIALIST, HT1_COMPETITIVE -> 7;
        };
        boolean retreat = player.getHealth() < retreatAt;
        // Stay just outside reach, then step in while the opponent recovers from a swing.
        if (opponentRecovery > 0) opponentRecovery--;
        if (target.swinging && opponentRecovery == 0) opponentRecovery = 12;
        double hold = aiSettings.profile.preferredRange + stats.get(aiSettings.profile.name()).spacing
                + adaptiveRangeAdjustment()
                + (style == Style.DEFENSIVE ? 0.3 : style == Style.AGGRESSIVE ? -0.3 : 0)
                + (aiSettings.personality == AiSettings.Personality.TACTICAL && opponentRecovery > 0 ? -0.35 : 0)
                + (ht1 && opponentRecovery == 0 && player.getAttackStrengthScale(0) < 0.9f ? 0.7 : 0)
                + switch (style) {
                    case HT1_PRESSURE -> -0.35;
                    case HT1_ORBIT -> 0.25;
                    case HT1_COUNTER -> target.swinging ? 0.45 : -0.1;
                    case HT1_COMBO -> player.getAttackStrengthScale(0) < 0.85f ? 0.35 : -0.15;
                    default -> 0.0;
                };
        mc.options.keyUp.setDown(!retreat && distance > hold);
        mc.options.keyDown.setDown(retreat || distance < hold - 0.8);
        boolean competitiveMovement = ht1 || aiSettings.personality == AiSettings.Personality.HT1_COMPETITIVE;
        mc.options.keyLeft.setDown(distance < 5.5 && strafeDir < 0);
        mc.options.keyRight.setDown(distance < 5.5 && strafeDir > 0);
        if (competitiveMovement && distance > 3.4 && distance < 6.0) {
            mc.options.keyUp.setDown(!retreat && distance > hold - 0.25);
        }
        if (aiSettings.edgeSafety && aiSettings.profile.arenaAwareness) {
            double yaw = Math.toRadians(player.getYRot());
            Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 side = new Vec3(ahead.z, 0, -ahead.x);
            if (mc.options.keyUp.isDown() && !safe(mc, player, ahead)) mc.options.keyUp.setDown(false);
            if (mc.options.keyLeft.isDown() && !safe(mc, player, side)) mc.options.keyLeft.setDown(false);
            if (mc.options.keyRight.isDown() && !safe(mc, player, side.scale(-1))) mc.options.keyRight.setDown(false);
        }
        mc.options.keySprint.setDown(!retreat);
        mc.options.keyJump.setDown(player.horizontalCollision || player.isInWater());
        status = retreat ? "retreating" : "fighting " + target.getName().getString();

        if (aiSettings.neuralSword && neuralPolicy.isTrained()) {
            int action = neuralPolicy.choose(neuralFeatures(player, target, distance));
            Vec3 forward = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0,
                    Math.cos(Math.toRadians(player.getYRot())));
            Vec3 side = new Vec3(forward.z, 0, -forward.x);
            mc.options.keyUp.setDown(action == SwordNeuralPolicy.APPROACH && safe(mc, player, forward));
            mc.options.keyDown.setDown(action == SwordNeuralPolicy.RETREAT);
            mc.options.keyLeft.setDown(action == SwordNeuralPolicy.STRAFE_LEFT && safe(mc, player, side));
            mc.options.keyRight.setDown(action == SwordNeuralPolicy.STRAFE_RIGHT && safe(mc, player, side.scale(-1)));
            mc.options.keySprint.setDown(action == SwordNeuralPolicy.APPROACH);
            mc.options.keyJump.setDown(false);
            if (action == SwordNeuralPolicy.ATTACK) attack(mc, player);
            status = "neural " + switch (action) {
                case SwordNeuralPolicy.APPROACH -> "approach";
                case SwordNeuralPolicy.RETREAT -> "retreat";
                case SwordNeuralPolicy.STRAFE_LEFT -> "strafe-left";
                case SwordNeuralPolicy.STRAFE_RIGHT -> "strafe-right";
                case SwordNeuralPolicy.ATTACK -> "attack";
                default -> "hold";
            } + " | episodes " + neuralPolicy.trainingEpisodes();
            return;
        }

        if (ht1 || aiSettings.personality == AiSettings.Personality.HT1_COMPETITIVE
                || style == Style.HT1_COMBO || style == Style.HT1_COUNTER
                || style == Style.HT1_PRESSURE || style == Style.HT1_ORBIT) {
            combo(mc, player, distance);
        } else if (distance <= config.attackRange + 0.5) {
            attack(mc, player);
        }
    }

    private com.fr4st.client.brain.learning.KitLearning.Kit learningKit() {
        return learningKit(weapon);
    }

    private com.fr4st.client.brain.learning.KitLearning.Kit learningKit(Weapon selected) {
        return switch (selected) {
            case MACE -> com.fr4st.client.brain.learning.KitLearning.Kit.MACE;
            case ROCKET_MACE -> com.fr4st.client.brain.learning.KitLearning.Kit.ROCKET_MACE;
            case SPEED_MACE -> com.fr4st.client.brain.learning.KitLearning.Kit.SPEED_MACE;
            case SPEAR_ELYTRA -> com.fr4st.client.brain.learning.KitLearning.Kit.SPEAR_MACE;
            default -> null;
        };
    }

    private double[] neuralFeatures(LocalPlayer player, LivingEntity enemy, double distance) {
        Vec3 direction = enemy.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        double alignment = player.getLookAngle().dot(direction);
        double closing = enemy.getDeltaMovement().dot(direction);
        return new double[] {
                Math.max(0, Math.min(1, distance / 8.0)),
                Math.max(0, Math.min(1, alignment)),
                player.getAttackStrengthScale(0),
                Math.max(-1, Math.min(1, closing / 0.2)),
                Math.max(0, Math.min(1, player.getHealth() / 20.0)),
                Math.max(0, Math.min(1, enemy.getHealth() / Math.max(1.0f, enemy.getMaxHealth()))),
                enemy.swinging ? 1.0 : 0.0,
                player.onGround() ? 1.0 : 0.0
        };
    }

    /** Toggle incremental, synthetic-only training in a private hosted world. */
    public boolean toggleContinuousTraining() {
        Minecraft mc = Minecraft.getInstance();
        if (!authorised(mc) || mc.player == null || mc.level == null) {
            trainingSummary = "blocked: private singleplayer world required";
            return false;
        }
        if (weapon != Weapon.SWORD) {
            trainingSummary = "select the Sword profile before training";
            return false;
        }
        continuousTraining = !continuousTraining;
        if (continuousTraining) {
            trainingSession = neuralTrainer.begin(neuralPolicy);
            status = "offline training";
            trainingSummary = "starting batch 1 / 400";
        } else {
            trainingSession = null;
            status = "offline training paused";
            trainingSummary = "paused after " + neuralPolicy.trainingEpisodes() + " episodes";
        }
        return continuousTraining;
    }

    /** Called from the client tick; advances a small amount to keep the UI responsive. */
    public void tickOfflineTraining() {
        if (!continuousTraining || trainingSession == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!authorised(mc) || mc.player == null || mc.level == null) {
            continuousTraining = false;
            trainingSession = null;
            trainingSummary = "stopped: private world is no longer active";
            return;
        }
        trainingSession.step(4);
        trainingSummary = "batch " + (completedTrainingBatches + 1) + " | "
                + trainingSession.completed() + "/400 | challenger wins "
                + trainingSession.challengerWins() + " | mean score "
                + String.format(java.util.Locale.ROOT, "%.2f", trainingSession.meanReward());
        if (trainingSession.isComplete()) {
            completedTrainingBatches++;
            totalChallengerWins += trainingSession.challengerWins();
            trainingSummary = "completed " + completedTrainingBatches + " batches | "
                    + totalChallengerWins + " challenger wins | last mean "
                    + String.format(java.util.Locale.ROOT, "%.2f", trainingSession.meanReward());
            if (continuousTraining) trainingSession = neuralTrainer.begin(neuralPolicy);
        }
    }

    public boolean isContinuousTraining() { return continuousTraining; }
    public int trainingBatchProgress() { return trainingSession == null ? 0 : trainingSession.completed(); }
    public int trainingBatchWins() { return trainingSession == null ? 0 : trainingSession.challengerWins(); }
    public double trainingBatchMeanScore() { return trainingSession == null ? 0 : trainingSession.meanReward(); }

    public long neuralTrainingEpisodes() { return neuralPolicy.trainingEpisodes(); }
    public boolean neuralPolicyTrained() { return neuralPolicy.isTrained(); }

    private int reactionDelay() {
        double scale = aiSettings.reactionScale;
        if (adapts()) {
            PerformanceTracker.Record record = performance.get(aiSettings.profile);
            if (record.weakAim()) scale *= 1.15;
            else if (record.ready() && record.recentAim > 0.85) scale *= 0.9;
        }
        return Math.max(1, Math.min(20, (int)Math.ceil((ht1 ? 3 : config.reactionTicks) * scale)));
    }

    private boolean adapts() {
        return aiSettings.adaptiveLearning && (aiSettings.personality == AiSettings.Personality.ADAPTIVE
                || aiSettings.personality == AiSettings.Personality.HT1_COMPETITIVE);
    }

    /** Corrects spacing in the direction of the recent error; backs off a little when losing trades. */
    private double adaptiveRangeAdjustment() {
        if (!adapts()) return 0.0;
        PerformanceTracker.Record record = performance.get(aiSettings.profile);
        if (!record.ready()) return 0.0;
        double adjustment = -0.25 * record.recentRangeError + (record.losingTrades() ? 0.15 : 0.0);
        return Mth.clamp(adjustment * aiSettings.learningRate / 0.15, -0.35, 0.35);
    }

    private void applyPersonality() {
        switch (aiSettings.personality) {
            case AGGRESSIVE -> style = Style.AGGRESSIVE;
            case DEFENSIVE -> style = Style.DEFENSIVE;
            case TACTICAL, ADAPTIVE, MECHANICAL, MIXED_SPECIALIST, HT1_COMPETITIVE -> style = Style.BALANCED;
        }
        ht1 = aiSettings.personality == AiSettings.Personality.HT1_COMPETITIVE;
    }

    public void selectProfile(AiProfile profile) {
        aiSettings.profile = profile;
        weapon = profile.weapon;
        aiSettings.save();
    }

    public void selectPersonality(AiSettings.Personality personality) {
        aiSettings.personality = personality;
        applyPersonality();
        aiSettings.save();
    }

    private LivingEntity findTarget(Minecraft mc, LocalPlayer player) {
        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        double range = weapon == Weapon.ELYTRA || weapon == Weapon.SPEAR_ELYTRA
                || weapon == Weapon.ROCKET_MACE || weapon == Weapon.SPEED_MACE ? 64 : 24;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || living == player) continue;
            // Private, unpublished singleplayer worlds can contain local Carpet fake players,
            // modded test mobs, and ragdoll implementations that extend LivingEntity.
            // Non-living display/physics entities are intentionally not combat targets.
            if (!living.isAlive() || living.isSpectator() || living.isInvisible()) continue;
            if (living instanceof Player other && other.isCreative()) continue;
            if (!player.hasLineOfSight(living)) continue;
            double distance = player.distanceTo(living);
            if (distance > range) continue;
            Vec3 direction = living.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
            double alignment = player.getLookAngle().dot(direction);
            double threat = living.swinging ? -0.35 : 0.0;
            double score = distance + (living instanceof Player ? -1.25 : 1.5)
                    + (1.0 - alignment) * 2.0
                    + (living.getHealth() / Math.max(1.0f, living.getMaxHealth())) * 0.35
                    + threat - (living == target ? 0.8 : 0.0);
            if (score < bestScore) { best = living; bestScore = score; }
        }
        return best;
    }

    /** Jump crits, sprint reset after each hit and shield use between swings. */
    private void combo(Minecraft mc, LocalPlayer player, double distance) {
        float charge = player.getAttackStrengthScale(0);
        if (tapTicks > 0) {
            tapTicks--;
            // Brief sprint reset after a confirmed hit to preserve controlled spacing.
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        }
        // A jump starts falling about 6 ticks later: take off so the fall lines up with a full charge.
        float ticksToFull = (1.0f - charge) * player.getCurrentItemAttackStrengthDelay();
        if (player.onGround() && distance < 3.2 && ticksToFull >= 4.0f && ticksToFull <= 7.0f) {
            mc.options.keyJump.setDown(true);
        }
        boolean falling = !player.onGround() && player.getDeltaMovement().y < 0;
        // Critical hits need the player to not be sprinting.
        boolean stillSprinting = player.isSprinting();
        if (falling) {
            mc.options.keySprint.setDown(false);
            player.setSprinting(false);
        }
        // Also raise the shield against an incoming swing while our own hit is still charging.
        boolean block = (charge < 0.6f || target.swinging && charge < 0.9f)
                && distance < 3.5 && player.getOffhandItem().is(Items.SHIELD);
        mc.options.keyUse.setDown(block);
        if (charge >= 0.95f && !player.isUsingItem() && (player.onGround() || falling && !stillSprinting)
                && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == target) {
            attack(mc, player);
            tapTicks = 2;
        }
    }

    private boolean has(LocalPlayer player, Predicate<ItemStack> wanted) {
        for (int slot = 0; slot < 9; slot++) {
            if (wanted.test(player.getInventory().getItem(slot))) return true;
        }
        return false;
    }

    private Weapon choose(LocalPlayer player, double distance) {
        if (target.isBlocking() && has(player, st -> st.is(ItemTags.AXES))) return Weapon.AXE;
        if (distance > 5 && has(player, st -> st.is(ItemTags.SPEARS))) return Weapon.SPEAR;
        if (has(player, st -> st.is(Items.MACE)) && (player.fallDistance > 1.5
                || has(player, st -> st.is(Items.WIND_CHARGE)) && windCooldown == 0)) return Weapon.MACE;
        return has(player, st -> st.is(ItemTags.SWORDS)) ? Weapon.SWORD : Weapon.AXE;
    }

    /** Blocks with an offhand shield between swings; the axe disables a blocking target. */
    private void axe(Minecraft mc, LocalPlayer player, double distance) {
        release(mc);
        if (!select(player, st -> st.is(ItemTags.AXES))) {
            status = "no axe in hotbar";
            return;
        }
        var intent = combatBrain.movementIntent(true);
        if (intent.strafeDirection() != 0) strafeDir = intent.strafeDirection();
        aim(player, target);
        // Zombies do not use player shields: keep the axe profile focused on safe melee spacing.
        boolean tooClose = distance < 2.0 || intent.retreat();
        boolean approaching = distance > Math.min(aiSettings.profile.preferredRange, config.attackRange)
                || intent.approach();
        mc.options.keyUp.setDown(approaching && !tooClose);
        mc.options.keyDown.setDown(tooClose);
        mc.options.keyLeft.setDown(distance < 5.0 && intent.strafeDirection() < 0);
        mc.options.keyRight.setDown(distance < 5.0 && intent.strafeDirection() > 0);
        mc.options.keySprint.setDown(approaching && !tooClose);
        status = tooClose ? "repositioning" : "axe";
        if (target.isBlocking()) {
            status = "breaking shield";
            attack(mc, player, 0.0f);
            return;
        }
        combo(mc, player, distance);
    }

    /** Empty hand, sprint reset after each hit. Sumo also refuses to walk off edges. */
    private void fists(Minecraft mc, LocalPlayer player, double distance, boolean sumo) {
        release(mc);
        select(player, ItemStack::isEmpty);
        var intent = combatBrain.movementIntent(!sumo || safe(mc, player,
                new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0,
                        Math.cos(Math.toRadians(player.getYRot())))));
        if (intent.strafeDirection() != 0) strafeDir = intent.strafeDirection();
        aim(player, target);
        if (tapTicks > 0) tapTicks--;
        boolean forward = (distance > aiSettings.profile.preferredRange - 0.4
                || intent.approach()) && tapTicks == 0 && !intent.retreat();
        double yaw = Math.toRadians(player.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(ahead.z, 0, -ahead.x);
        mc.options.keyUp.setDown(forward && (!sumo || safe(mc, player, ahead)));
        mc.options.keySprint.setDown(forward);
        mc.options.keyLeft.setDown(intent.strafeDirection() < 0 && (!sumo || safe(mc, player, side)));
        mc.options.keyRight.setDown(intent.strafeDirection() > 0 && (!sumo || safe(mc, player, side.scale(-1))));
        status = sumo ? "sumo" : "boxing";
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == target
                && player.getAttackStrengthScale(0) >= 0.95f) {
            attack(mc, player);
            tapTicks = 3;
        }
    }

    private boolean safe(Minecraft mc, LocalPlayer player, Vec3 direction) {
        var next = net.minecraft.core.BlockPos.containing(player.position().add(direction.scale(1.2)));
        return !mc.level.getBlockState(next.below()).isAir() || !mc.level.getBlockState(next.below(2)).isAir();
    }

    /** UHC: back away and eat a golden apple when low. */
    private boolean heal(Minecraft mc, LocalPlayer player) {
        boolean eating = player.isUsingItem() && player.getUseItem().is(Items.GOLDEN_APPLE);
        if (player.getHealth() >= 12 && !eating) return false;
        if (!select(player, st -> st.is(Items.GOLDEN_APPLE))) return false;
        release(mc);
        aim(player, target);
        mc.options.keyUse.setDown(true);
        mc.options.keyDown.setDown(true);
        status = "eating";
        return true;
    }

    private boolean select(LocalPlayer player, Predicate<ItemStack> wanted) {
        return combatBrain.selectEquipment(player, wanted);
    }

    private void attack(Minecraft mc, LocalPlayer player) { attack(mc, player, 0.95f); }

    private void attack(Minecraft mc, LocalPlayer player, float minCharge) {
        // Final defensive gate: attack only living targets in an unpublished local singleplayer world.
        if (!authorised(mc) || target == null || !target.isAlive()) return;
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == target
                && player.getAttackStrengthScale(0) >= minCharge) {
            mc.gameMode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** Mode-specific mace practice techniques; HT1 combines the available patterns. */
    private void mace(Minecraft mc, LocalPlayer player, double distance) {
        release(mc);
        var technique = aiSettings.maceTechnique;
        CombatBrain.Snapshot combat = combatBrain.snapshot();
        boolean falling = combat.fallingStrikeWindow();
        boolean targetAirborne = combat.targetAirborne();
        if (!select(player, st -> st.is(Items.MACE))) {
            if (!select(player, st -> st.is(Items.WIND_CHARGE))) { status = "no mace or wind charge"; return; }
        }
        aim(player, target);
        boolean useWind = switch (technique) {
            case WIND_CHARGE -> player.onGround() && distance < 5;
            case SMASH_CHAIN -> player.onGround() && distance < 4 && !targetAirborne;
            case HEIGHT_CONTROL -> player.onGround() && distance < 7;
            case COUNTER -> player.onGround() && distance < 4 && target.swinging;
            case HT1 -> player.onGround() && distance >= 3.2 && distance < 6
                    && !targetAirborne && !target.swinging;
        };
        if (useWind && windCooldown == 0 && select(player, st -> st.is(Items.WIND_CHARGE))) {
            status = "mace launch: " + technique.name().toLowerCase();
            player.setXRot(90);
            player.jumpFromGround();
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            windCooldown = technique == AiSettings.MaceTechnique.HT1 ? 38 : 50;
            return;
        }
        if (!select(player, st -> st.is(Items.MACE))) { status = "no mace in hotbar"; return; }
        boolean countering = technique == AiSettings.MaceTechnique.COUNTER && target.swinging;
        boolean heightMode = technique == AiSettings.MaceTechnique.HEIGHT_CONTROL;
        double baseApproachRange = technique == AiSettings.MaceTechnique.HT1 ? 2.6
                : countering ? 3.2 : heightMode ? 2.2 : 1.8;
        double approachRange = Math.max(1.4, Math.min(3.6,
                baseApproachRange + combatBrain.rangeCorrection()));
        Vec3 forward = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0,
                Math.cos(Math.toRadians(player.getYRot())));
        boolean edgeSafe = !aiSettings.edgeSafety || !aiSettings.profile.arenaAwareness
                || safe(mc, player, forward);
        var intent = combatBrain.movementIntent(edgeSafe);
        int adaptiveStrafe = intent.strafeDirection() != 0 ? intent.strafeDirection() : strafeDir;
        mc.options.keyUp.setDown(edgeSafe && distance > approachRange);
        mc.options.keyDown.setDown(!edgeSafe || countering && distance < 3.0
                || combatBrain.shouldDefend() && distance < 2.0);
        mc.options.keyLeft.setDown(!falling && adaptiveStrafe < 0
                && (!aiSettings.edgeSafety || safe(mc, player,
                new Vec3(forward.z, 0, -forward.x))));
        mc.options.keyRight.setDown(!falling && adaptiveStrafe > 0
                && (!aiSettings.edgeSafety || safe(mc, player,
                new Vec3(-forward.z, 0, forward.x))));
        mc.options.keySprint.setDown(edgeSafe && !countering
                && (combatBrain.shouldPressure() || distance > approachRange + 0.6));
        if (heightMode && player.onGround() && distance < 5 && player.getDeltaMovement().y <= 0)
            mc.options.keyJump.setDown(true);
        status = falling ? "mace smash window" : countering ? "mace counter spacing" : "mace positioning";
        if (combatBrain.techniqueEligible(
                com.fr4st.client.brain.TechniqueEngine.Technique.SNEAK_STUNSLAMMING,
                has(player, st -> st.is(ItemTags.AXES)), true)
                && target.isBlocking() && select(player, st -> st.is(ItemTags.AXES))) {
            status = "stun slam";
            attack(mc, player, 0.0f);
            return;
        }
        // Swapping slots resets the cooldown, so a real smash does not wait for charge.
        if (falling && distance < 4.8) attack(mc, player, player.fallDistance > 1.5 ? 0.0f : 0.5f);
        else if (technique == AiSettings.MaceTechnique.HT1 && !player.onGround()
                && player.getDeltaMovement().y < 0 && player.fallDistance > 0.8f
                && distance < 4.8) attack(mc, player, 0.5f);
    }
    /** Spear techniques: charge pressure, reach management, air-drain practice and HT1 blend. */
    private void spear(Minecraft mc, LocalPlayer player, double distance) {
        if (!select(player, st -> st.is(ItemTags.SPEARS))) {
            release(mc);
            status = "no spear in hotbar";
            return;
        }
        mc.options.keyJump.setDown(false);
        aim(player, target);
        var technique = aiSettings.spearTechnique;
        boolean airDrain = technique == AiSettings.SpearTechnique.AIR_DRAIN;
        boolean pressure = technique == AiSettings.SpearTechnique.CHARGE_PRESSURE;
        boolean reach = technique == AiSettings.SpearTechnique.REACH_CONTROL;
        boolean disengage = technique == AiSettings.SpearTechnique.DISENGAGE;
        boolean ht1Mode = technique == AiSettings.SpearTechnique.HT1;
        boolean targetAirborne = !target.onGround();
        boolean charge = switch (technique) {
            case AIR_DRAIN -> distance > 4.5 || targetAirborne && distance > 2.8;
            case CHARGE_PRESSURE -> distance > 5.0;
            case REACH_CONTROL -> distance > 4.2;
            case DISENGAGE -> distance > 5.5 || target.swinging && distance < 3.2;
            case HT1 -> distance > 4.5 || targetAirborne && distance > 3.0;
        } || combatBrain.shouldChargeSpear();
        boolean backOff = switch (technique) {
            case AIR_DRAIN -> !charge && distance < 2.7;
            case CHARGE_PRESSURE -> false;
            case REACH_CONTROL -> distance < 3.1;
            case DISENGAGE -> target.swinging && distance < 4.0;
            case HT1 -> distance < 2.8 || target.swinging && distance < 3.2;
        };
        Vec3 forward = new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0,
                Math.cos(Math.toRadians(player.getYRot())));
        boolean edgeSafe = !aiSettings.edgeSafety || !aiSettings.profile.arenaAwareness
                || safe(mc, player, forward);
        var movement = combatBrain.movementIntent(edgeSafe);
        int adaptiveStrafe = movement.strafeDirection() != 0 ? movement.strafeDirection() : strafeDir;
        mc.options.keyUse.setDown(charge);
        mc.options.keyUp.setDown(edgeSafe && !backOff
                && (charge || distance > (reach ? 4.0 : 3.7)));
        mc.options.keyDown.setDown(!edgeSafe || backOff);
        mc.options.keySprint.setDown(edgeSafe && (pressure || ht1Mode ? charge : charge && !disengage));
        mc.options.keyLeft.setDown(!charge && adaptiveStrafe < 0
                && (!aiSettings.edgeSafety || safe(mc, player, new Vec3(forward.z, 0, -forward.x))));
        mc.options.keyRight.setDown(!charge && adaptiveStrafe > 0
                && (!aiSettings.edgeSafety || safe(mc, player, new Vec3(-forward.z, 0, forward.x))));
        status = charge ? (airDrain && targetAirborne ? "air-drain charge" : "spear charging")
                : backOff ? "spear disengage" : reach ? "reach control" : "spear jab range";
        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        double minRange = reach ? 3.0 : ht1Mode ? 2.8 : 2.2;
        double maxRange = reach ? 4.6 : ht1Mode ? 4.8 : 4.4;
        if (!charge && !backOff && distance > minRange && distance < maxRange
                && player.getLookAngle().dot(toTarget) > 0.98 && player.getAttackStrengthScale(0) >= 1) {
            KeyMapping.click(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
        }
    }
    private void aim(LocalPlayer player, LivingEntity entity) {
        double lead = Math.max(0.0, Math.min(aiSettings.aimLeadTicks, player.distanceTo(entity) / 8.0));
        Vec3 velocity = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        Vec3 predicted = entity.position().add(velocity.x * lead, 0, velocity.z * lead);
        Vec3 d = predicted.add(0, entity.getBbHeight() * 0.7, 0).subtract(player.getEyePosition());
        double yaw = Math.toDegrees(Math.atan2(d.z, d.x)) - 90 + errorYaw;
        double pitch = -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))) + errorPitch;
        float yawDelta = Mth.wrapDegrees((float) yaw - player.getYRot());
        float pitchDelta = (float) pitch - player.getXRot();
        yawVelocity = smoothTurn(yawDelta, yawVelocity);
        pitchVelocity = smoothTurn(pitchDelta, pitchVelocity);
        player.setYRot(player.getYRot() + yawVelocity);
        player.setXRot(Mth.clamp(player.getXRot() + pitchVelocity, -90, 90));
    }

    private float smoothTurn(float delta, float velocity) {
        float maxSpeed = (float) config.turnSpeed * (ht1 ? 1.7f : 1.0f);
        float desired = Mth.clamp(delta * 0.28f, -maxSpeed, maxSpeed);
        float acceleration = Math.max(0.35f, maxSpeed * 0.22f);
        float next = velocity + Mth.clamp(desired - velocity, -acceleration, acceleration);
        if (Math.abs(delta) < 0.25f) next *= 0.55f;
        return Mth.clamp(next, -maxSpeed, maxSpeed);
    }

    private void release(Minecraft mc) {
        var o = mc.options;
        for (var key : new net.minecraft.client.KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint, o.keyUse}) {
            key.setDown(false);
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        target = null;
        yawVelocity = pitchVelocity = 0;
        combatBrain.reset();
        stats.save();
        performance.save();
        aiSettings.save();
        status = "idle";
        release(mc);
    }
}
