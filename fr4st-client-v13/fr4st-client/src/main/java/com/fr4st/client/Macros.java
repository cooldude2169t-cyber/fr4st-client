package com.fr4st.client;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import java.nio.file.Files;
import java.util.*;

/** Runs key-triggered step sequences from config/fr4st-macros.json while enabled. */
public final class Macros extends Module {
    public static final class Step { String action = "wait"; int value; int ticks = 1; }
    public static final class Macro { String name = ""; int key; List<Step> steps = new ArrayList<>(); }
    private static final class File { List<Macro> macros = new ArrayList<>(); }

    private List<Macro> macros = new ArrayList<>();
    private final Deque<Step> queue = new ArrayDeque<>();
    private final Set<Integer> held = new HashSet<>();
    private int wait;

    public Macros() { super("Macros"); load(); }

    private void load() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("fr4st-macros.json");
        try {
            if (!Files.exists(path)) Files.writeString(path, """
                    {"macros":[{"name":"Use slot 2, back to 1","key":71,"steps":[
                      {"action":"slot","value":1},{"action":"use","ticks":3},{"action":"slot","value":0}]}]}
                    """);
            File file = new GsonBuilder().create().fromJson(Files.readString(path), File.class);
            if (file != null && file.macros != null) macros = file.macros;
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Bad macro file, no macros loaded", e);
        }
    }

    @Override
    public void tick(Minecraft mc) {
        if (mc.screen != null) { queue.clear(); return; }
        for (Macro macro : macros) {
            if (macro.key <= 0 || macro.steps == null) continue;
            boolean down = InputConstants.isKeyDown(mc.getWindow(), macro.key);
            if (down && held.add(macro.key) && queue.isEmpty()) queue.addAll(macro.steps);
            if (!down) held.remove(macro.key);
        }
        if (wait > 0) { wait--; return; }
        Step step = queue.poll();
        if (step == null || step.action == null) return;
        var player = mc.player;
        switch (step.action) {
            case "slot" -> player.getInventory().setSelectedSlot(Math.floorMod(step.value, 9));
            case "use" -> mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            case "attack" -> {
                if (mc.hitResult instanceof EntityHitResult hit) mc.gameMode.attack(player, hit.getEntity());
                player.swing(InteractionHand.MAIN_HAND);
            }
            case "jump" -> { if (player.onGround()) player.jumpFromGround(); }
            default -> {}
        }
        wait = Math.max(0, step.ticks - 1);
    }

    @Override
    protected void onDisable(Minecraft mc) { queue.clear(); held.clear(); wait = 0; }
}
