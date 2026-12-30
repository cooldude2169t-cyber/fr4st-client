package com.fr4st.client;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;

public final class Esp extends Module {
    private final Config config;

    public Esp(Config config) {
        super("ESP");
        this.config = config;
    }

    @Override
    public void tick(Minecraft mc) {
        try (var ignored = mc.collectPerTickGizmos()) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity == mc.player || mc.player.distanceTo(entity) > config.espRange) continue;
                int color;
                if (entity instanceof Player) color = config.playerColor;
                else if (entity instanceof Monster) color = config.mobColor;
                else if (entity instanceof ItemEntity) color = config.itemColor;
                else if (entity instanceof EndCrystal) color = config.crystalColor;
                else continue;
                box(entity.getBoundingBox(), color);
                if (config.tracers) {
                    var eye = mc.player.getEyePosition().add(mc.player.getLookAngle());
                    Gizmos.line(eye, entity.getBoundingBox().getCenter(), color).setAlwaysOnTop();
                }
            }

            var centre = mc.player.chunkPosition();
            int r = config.storageChunkRadius;
            for (int x = centre.x - r; x <= centre.x + r; x++) {
                for (int z = centre.z - r; z <= centre.z + r; z++) {
                    if (!mc.level.hasChunk(x, z)) continue;
                    for (BlockEntity be : mc.level.getChunk(x, z).getBlockEntities().values()) {
                        if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
                                || be instanceof ShulkerBoxBlockEntity || be instanceof EnderChestBlockEntity) {
                            box(new AABB(be.getBlockPos()), config.storageColor);
                        }
                    }
                }
            }
        }
    }

    private static void box(AABB box, int color) {
        Gizmos.cuboid(box, GizmoStyle.stroke(color)).setAlwaysOnTop();
    }
}
