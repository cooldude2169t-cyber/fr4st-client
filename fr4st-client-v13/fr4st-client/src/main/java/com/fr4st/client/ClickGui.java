package com.fr4st.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class ClickGui extends Screen {
    private static final String[] CATEGORIES = {"Overview", "Bot Lab", "Training", "Diagnostics"};
    private static String category = "Overview";
    private final List<Module> modules;
    private long opened;
    private int scrollOffset;
    private boolean showTrainingGuide;
    private boolean showNeuralNetwork = false;

    private int panelWidth() { return Math.max(280, Math.min(660, width - 24)); }
    private int panelHeight() { return Math.min(440, Math.max(200, height - 24)); }
    private int contentWidth(int preferred) { return Math.max(80, Math.min(preferred, panelWidth() - 146)); }
    private int maxScroll() {
        return switch (category) {
            case "Bot Lab" -> 400;
            case "Training" -> 240;
            default -> 110;
        };
    }

    public ClickGui(List<Module> modules) {
        super(Component.literal("Fr4st Client"));
        this.modules = modules;
    }


    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return (height - panelHeight()) / 2; }

    private static void fillRoundedRect(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) {
                double dy = r - row - 0.5;
                inset = r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            } else if (row >= h - r) {
                double dy = row - (h - r) + 0.5;
                inset = r - (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    @Override
    protected void init() {
        if (opened == 0) opened = System.currentTimeMillis();
        int y = top() + 46;
        for (String name : CATEGORIES) {
            addRenderableWidget(Button.builder(Component.literal(name), b -> {
                category = name;
                rebuildWidgets();
            }).bounds(left() + 10, y, 92, 24).build());
            y += 24;
        }
        y = top() + 88 - scrollOffset;
        if (category.equals("Bot Lab")) {
            SwordAutopilot auto = autopilot();
            if (auto != null) {
                addRenderableWidget(Button.builder(Component.literal(auto.isContinuousTraining()
                        ? "Stop continuous training" : "Start continuous training"), b -> {
                    auto.toggleContinuousTraining();
                    rebuildWidgets();
                }).bounds(left() + 122, y, contentWidth(230), 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Training guide: " + (showTrainingGuide ? "SHOWN" : "HIDDEN")), b -> {
                    showTrainingGuide = !showTrainingGuide;
                    rebuildWidgets();
                }).bounds(left() + 122, y, contentWidth(230), 20).build());
                y += 25;

            }
        }
        if (category.equals("Training")) {
            SwordAutopilot auto = autopilot();
            if (auto != null) {
                addRenderableWidget(Button.builder(Component.literal(auto.isContinuousTraining()
                        ? "Stop continuous training" : "Start continuous training"), b -> {
                    auto.toggleContinuousTraining();
                    rebuildWidgets();
                }).bounds(left() + 122, y, contentWidth(230), 20).build());
                y += 25;
            }
            addRenderableWidget(Button.builder(Component.literal("Neural network: " + (showNeuralNetwork ? "SHOWN" : "HIDDEN")), b -> {
                showNeuralNetwork = !showNeuralNetwork;
                rebuildWidgets();
            }).bounds(left() + 122, y, contentWidth(220), 20).build());
        }

    }

    private SwordAutopilot autopilot() {
        for (Module module : modules) if (module instanceof SwordAutopilot auto) return auto;
        return null;
    }

    private static String skill(SwordAutopilot auto) {
        return "Practice style: " + (auto.ht1 ? "HT1-style simulation" : "Standard");
    }

    private static Component label(Module m) {
        return Component.literal(m.name + (m.enabled() ? "  [ON]" : "  [OFF]"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // Ease-out slide on open.
        float t = Math.min(1, (System.currentTimeMillis() - opened) / 180f);
        int slide = Math.round((1 - t) * (1 - t) * 24);
        int x = left(), y = top() + slide, w = panelWidth(), h = panelHeight();
        g.fill(x - 5, y - 5, x + w + 5, y + h + 5, 0x70000000);
        fillRoundedRect(g, x, y, w, h, 9, 0xFF111111);
        fillRoundedRect(g, x, y, w, 2, 8, 0xFFE8E8E8);
        g.fill(x, y + 34, x + w, y + 35, 0xFF292929);
        fillRoundedRect(g, x + 1, y + 36, 108, h - 37, 7, 0xFF0B0B0B);
        g.fill(x + 109, y + 36, x + 110, y + h - 1, 0xFF292929);
        fillRoundedRect(g, x + 116, y + 42, w - 128, h - 54, 7, 0xFF151515);
        g.drawString(font, "FR4ST", x + 14, y + 11, 0xFFFFFFFF, false);
        g.drawString(font, "CLIENT", x + 53, y + 11, 0xFFAAAAAA, false);
        g.drawString(font, "v0.2.3", x + w - 48, y + 11, 0xFF858585, false);
        g.drawString(font, category.toUpperCase(), x + 126, y + 48, 0xFFF2F2F2, false);
        if (category.equals("Overview")) {
            int enabledCount = 0;
            for (Module module : modules) if (module.enabled()) enabledCount++;
            g.drawString(font, "FR4ST CONTROL CENTRE", x + 126, y + 104, 0xFFFFFFFF, false);
            g.drawString(font, "Bot-focused tools and offline model training", x + 126, y + 122, 0xFFAAAAAA, false);
            g.drawString(font, "Session: " + (minecraft.player != null && minecraft.level != null ? "world loaded" : "menu / disconnected"), x + 126, y + 158, 0xFFCCCCCC, false);
            g.drawString(font, "Registered components: " + modules.size(), x + 126, y + 178, 0xFFCCCCCC, false);
            g.drawString(font, "Active components: " + enabledCount, x + 126, y + 194, 0xFFCCCCCC, false);
            SwordAutopilot overviewAuto = autopilot();
            if (overviewAuto != null) {
                g.drawString(font, "Offline model: " + (overviewAuto.neuralPolicyTrained() ? "trained" : "not trained"), x + 126, y + 222, 0xFFCCCCCC, false);
                g.drawString(font, "Training episodes: " + overviewAuto.neuralTrainingEpisodes(), x + 126, y + 238, 0xFFCCCCCC, false);
            }
        }
        g.drawString(font, "MODULES  /  BOT TOOLS", x + 126, y + 62, 0xFF858585, false);
        g.enableScissor(x + 4, y + 36, x + w - 4, y + h - 5);
        // Suppress vanilla button labels while rendering widgets. Labels are drawn once
        // below using the custom minimalist style; drawing both creates a dark doubled glyph.
        java.util.Map<Button, Component> originalMessages = new java.util.IdentityHashMap<>();
        for (var child : children()) {
            if (child instanceof Button button) {
                originalMessages.put(button, button.getMessage());
                button.setMessage(Component.empty());
            }
        }
        super.render(g, mouseX, mouseY, delta);
        for (var entry : originalMessages.entrySet()) entry.getKey().setMessage(entry.getValue());
        // Flat, low-contrast controls; custom labels are rendered exactly once.
        for (var child : children()) {
            if (!(child instanceof Button button)) continue;
            int bx = button.getX();
            int by = button.getY();
            int bw = button.getWidth();
            int bh = button.getHeight();
            boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
            boolean nav = bx < x + 110;
            boolean selected = nav && button.getMessage().getString().equals(category);
            // Paint over vanilla widget sprites so no Minecraft button texture remains.
            fillRoundedRect(g, bx, by, bw, bh, 5, nav ? 0xFF0B0B0B : 0xFF1A1A1A);
            int fill = selected ? 0xFF303030 : hovered ? 0xFF202020 : 0x00000000;
            if (fill != 0) fillRoundedRect(g, bx, by, bw, bh, 5, fill);
            if (selected) fillRoundedRect(g, bx, by, 2, bh, 1, 0xFFFFFFFF);
            String text = originalMessages.getOrDefault(button, button.getMessage()).getString();
            String visibleText = font.plainSubstrByWidth(text, Math.max(12, bw - 12));
            int textColor = selected ? 0xFFFFFFFF : hovered ? 0xFFE8EDF3 : nav ? 0xFFAAAAAA : 0xFFE8E8E8;
            int textX = bx + (bw - font.width(visibleText)) / 2;
            g.drawString(font, visibleText, textX, by + (bh - 8) / 2, textColor, false);
        }
        g.disableScissor();
        g.drawString(font, "SCROLL", x + w - 44, y + h - 14, 0xFF858585, false);
        SwordAutopilot auto = autopilot();
        if (category.equals("Bot Lab") && auto != null) {
            PerformanceTracker.Record r = auto.performance.get(auto.aiSettings.profile);
            int tx = x + 126;
            int maxTextWidth = Math.max(64, w - 144);
            g.enableScissor(x + 120, y + 76, x + w - 8, y + h - 8);
            int ty = y + 236 - scrollOffset;
            g.drawString(font, font.plainSubstrByWidth("Selected mode: " + auto.aiSettings.profile.label, maxTextWidth), tx, ty, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Observed combat index: " + (r.engagements == 0 ? "N/A" : r.observedCombatScore() + "/100"), maxTextWidth), tx, ty + 12, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Aim: " + (r.aimSamples == 0 ? "N/A" : r.aimScore() + "%"), maxTextWidth), tx, ty + 24, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Position: " + (r.spacingSamples == 0 ? "N/A" : r.positioningScore() + "%"), maxTextWidth), tx, ty + 36, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Damage trade: " + (r.damageDealt + r.damageTaken == 0 ? "N/A" : r.damageTradeScore() + "%"), maxTextWidth), tx, ty + 48, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Targets " + r.targetEliminations + " / deaths " + r.playerDeaths + " / engagements " + r.engagements, maxTextWidth), tx, ty + 60, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Samples: aim " + r.aimSamples + " / position " + r.spacingSamples, maxTextWidth), tx, ty + 72, 0xFFFFFFFF, false);
            String weakness = r.aimSamples == 0 && r.spacingSamples == 0 ? "Weakness analysis: collecting data"
                    : r.aimSamples > 0 && r.aimScore() < 60 ? "Weakness: aim alignment"
                    : r.spacingSamples > 0 && r.positioningScore() < 60 ? "Weakness: positioning"
                    : r.damageDealt + r.damageTaken > 0 && r.damageTradeScore() < 50 ? "Weakness: damage trade"
                    : "No measured weakness threshold crossed";
            g.drawString(font, font.plainSubstrByWidth(weakness, maxTextWidth), tx, ty + 84, 0xFFCCCCCC, false);
            g.drawString(font, "Objective completion is not measured by this client.", tx, ty + 96, 0xFFCCCCCC, false);
            g.drawString(font, "HT1 is a target, not a verified rank.", tx, ty + 108, 0xFFFFFFFF, false);
            g.drawString(font, "Offline synthetic training", tx, ty + 128, 0xFFFFFFFF, false);
            g.drawString(font, "Model: " + (auto.neuralPolicyTrained() ? "trained" : "not trained")
                    + " | episodes: " + auto.neuralTrainingEpisodes(), tx, ty + 140, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Last run: " + auto.trainingSummary, maxTextWidth),
                    tx, ty + 152, 0xFFCCCCCC, false);
            g.drawString(font, "Saved model: BEST CHAMPION ONLY", tx, ty + 164, 0xFFFFFFFF, false);
            g.drawString(font, font.plainSubstrByWidth("Candidates are evaluated internally; only the champion is saved/displayed.", maxTextWidth),
                    tx, ty + 176, 0xFFCCCCCC, false);
            if (showTrainingGuide) {
                g.drawString(font, "TRAINING GUIDE", tx, ty + 196, 0xFFFFFFFF, false);
                g.drawString(font, "1. Select the Sword profile.", tx, ty + 208, 0xFFCCCCCC, false);
                g.drawString(font, "2. Run 400 offline synthetic episodes per batch.", tx, ty + 220, 0xFFCCCCCC, false);
                g.drawString(font, "3. The champion is kept when it scores best.", tx, ty + 232, 0xFFCCCCCC, false);
                g.drawString(font, "4. Check episode count and last-run score above.", tx, ty + 244, 0xFFCCCCCC, false);
                g.drawString(font, "Training uses synthetic sparring, not live entities.", tx, ty + 256, 0xFFCCCCCC, false);
            }
            g.disableScissor();
        }
        if (category.equals("Training")) {
            int dx = x + 126;
            int dy = y + 108;
            int enabled = 0;
            for (Module module : modules) if (module.enabled()) enabled++;
            g.enableScissor(x + 120, y + 76, x + w - 8, y + h - 8);
            g.drawString(font, "OFFLINE BOT TRAINING", dx, dy, 0xFFFFFFFF, false);
            g.drawString(font, "Client session: " + (minecraft.player != null && minecraft.level != null ? "world loaded" : "menu / disconnected"), dx, dy + 20, 0xFFCCCCCC, false);
            g.drawString(font, "Loaded modules: " + modules.size(), dx, dy + 36, 0xFFCCCCCC, false);
            g.drawString(font, "Enabled modules: " + enabled, dx, dy + 52, 0xFFCCCCCC, false);
            SwordAutopilot devAuto = autopilot();
            if (devAuto != null) {
                g.drawString(font, "Training: " + (devAuto.isContinuousTraining() ? "RUNNING" : "STOPPED"), dx, dy + 68, 0xFFCCCCCC, false);
                g.drawString(font, "Episodes completed: " + devAuto.neuralTrainingEpisodes(), dx, dy + 84, 0xFFCCCCCC, false);
                g.drawString(font, "Champion model: " + (devAuto.neuralPolicyTrained() ? "available" : "not trained"), dx, dy + 100, 0xFFCCCCCC, false);
                g.drawString(font, font.plainSubstrByWidth("Live: " + devAuto.trainingSummary, Math.max(64, w - 144)), dx, dy + 116, 0xFFCCCCCC, false);
                int barWidth = Math.max(64, w - 150);
                fillRoundedRect(g, dx, dy + 136, barWidth, 6, 3, 0xFF303030);
                int progressWidth = barWidth * devAuto.trainingBatchProgress() / 400;
                if (progressWidth > 0) fillRoundedRect(g, dx, dy + 136, progressWidth, 6, 3, 0xFFE8E8E8);
            }
            g.drawString(font, font.plainSubstrByWidth("Synthetic scenarios only; no live-player actions run here.", Math.max(64, w - 144)), dx, dy + 154, 0xFFAAAAAA, false);
            if (showNeuralNetwork) {
                int networkY = dy + 174 - scrollOffset;
                int[] layerX = {dx, dx + 104, dx + 232, dx + 360};
                int[] layerSizes = {8, 32, 32, 6};
                String[] layerNames = {"INPUT", "HIDDEN 1", "HIDDEN 2", "OUTPUT"};
                String[] layerTypes = {"8 FEATURES", "32 ReLU", "32 ReLU", "6 ACTIONS"};
                for (int layer = 0; layer < layerSizes.length; layer++) {
                    g.drawString(font, layerNames[layer], layerX[layer], networkY, 0xFFE6E6E6, false);
                    g.drawString(font, layerTypes[layer], layerX[layer], networkY + 12, 0xFFAAAAAA, false);
                    for (int node = 0; node < layerSizes[layer]; node++) {
                        int columns = layer == 1 || layer == 2 ? 4 : 1;
                        int nodeX = layerX[layer] + (columns == 4 ? (node % columns) * 9 : 12);
                        int nodeY = networkY + 30 + (columns == 4 ? (node / columns) * 9 : node * 9);
                        fillRoundedRect(g, nodeX, nodeY, 6, 6, 3, layer == 3 ? 0xFFE8E8E8 : 0xFF858585);
                    }
                }
                g.drawString(font, "8 → 32 → 32 → 6", dx, networkY + 112, 0xFFFFFFFF, false);
                g.drawString(font, "ReLU hidden layers · softmax action output", dx, networkY + 128, 0xFFAAAAAA, false);
                g.drawString(font, "Actions: approach / retreat / left / right / hold / attack", dx,
                        networkY + 144, 0xFFCCCCCC, false);
                g.drawString(font, "Live weights are stored locally in the model file.", dx,
                        networkY + 160, 0xFFAAAAAA, false);
            } else {
                g.drawString(font, "NEURAL NETWORK VIEW HIDDEN", dx, dy + 180, 0xFFE6E6E6, false);
                g.drawString(font, "Use the toggle above to display the network architecture.", dx,
                        dy + 196, 0xFFAAAAAA, false);
            }
            g.disableScissor();
        }
        if (category.equals("Diagnostics")) {
            int enabledCount = 0;
            for (Module module : modules) if (module.enabled()) enabledCount++;
            g.enableScissor(x + 120, y + 76, x + w - 8, y + h - 8);
            g.drawString(font, "CLIENT DIAGNOSTICS", x + 126, y + 108, 0xFFFFFFFF, false);
            g.drawString(font, "Session: " + (minecraft.player != null && minecraft.level != null ? "world loaded" : "menu / disconnected"), x + 126, y + 132, 0xFFCCCCCC, false);
            g.drawString(font, "Registered components: " + modules.size(), x + 126, y + 152, 0xFFCCCCCC, false);
            g.drawString(font, "Active components: " + enabledCount, x + 126, y + 168, 0xFFCCCCCC, false);
            g.drawString(font, "Diagnostics are read-only.", x + 126, y + 196, 0xFFAAAAAA, false);
            g.disableScissor();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Math.max(0, Math.min(maxScroll(), scrollOffset - (int) Math.signum(scrollY) * 24));
        if (next != scrollOffset) {
            scrollOffset = next;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
