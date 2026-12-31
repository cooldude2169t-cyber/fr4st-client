package com.fr4st.client.brain;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Predictive target observations with smoothed relative velocity. */
public final class TargetTracker {
    public record Prediction(Vec3 position, Vec3 velocity, double closingSpeed, double lateralSpeed) {}
    private double closingEma, lateralEma;
    private boolean initialized;

    public Prediction update(LocalPlayer player, LivingEntity target) {
        Vec3 offset = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        Vec3 direction = offset.lengthSqr() < 1.0e-8 ? Vec3.ZERO : offset.normalize();
        Vec3 horizontal = new Vec3(direction.x, 0, direction.z);
        Vec3 relative = target.getDeltaMovement().subtract(player.getDeltaMovement());
        double closing = relative.dot(horizontal);
        double lateral = relative.dot(new Vec3(-horizontal.z, 0, horizontal.x));
        double alpha = initialized ? 0.22 : 1.0;
        closingEma += (closing - closingEma) * alpha;
        lateralEma += (lateral - lateralEma) * alpha;
        initialized = true;
        return new Prediction(target.position().add(target.getDeltaMovement().scale(2.0)),
                target.getDeltaMovement(), closingEma, lateralEma);
    }

    public void reset() { initialized = false; closingEma = lateralEma = 0; }
}
