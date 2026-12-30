package com.fr4st.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class ClickGui extends Screen {
    private static final String[] CATEGORIES = {"Combat", "Visuals", "Macros", "Autopilot", "Configure", "Dev"};
    private static String category = "Combat";
    private final List<Module> modules;
    private long opened;
    private int scrollOffset;
    private boolean showTrainingGuide;
    private boolean showAllTrainingBots = false;

    private int panelWidth() { return Math.max(240, Math.min(600, width - 24)); }
    private int panelHeight() { return Math.min(400, Math.max(180, height - 24)); }
    private int contentWidth(int preferred) { return Math.max(80, Math.min(preferred, panelWidth() - 124)); }
    private int maxScroll() {
        return switch (category) {
            case "Configure" -> 400;
            case "Dev" -> 4800;
            case "Autopilot" -> 190;
            default -> 110;
        };
    }

    public ClickGui(List<Module> modules) {
        super(Component.literal("Fr4st Client"));
        this.modules = modules;
    }

    private static String categoryOf(Module m) {
        if (m instanceof Esp) return "Visuals";
        if (m instanceof Macros) return "Macros";
        if (m instanceof SwordAutopilot) return "Autopilot";
        return "Combat";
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
        int y = top() + 30;
        for (String name : CATEGORIES) {
            addRenderableWidget(Button.builder(Component.literal(name), b -> {
                category = name;
                rebuildWidgets();
            }).bounds(left() + 10, y, 82, 22).build());
            y += 24;
        }
        y = top() + 30 - scrollOffset;
        if (category.equals("Configure")) {
            SwordAutopilot auto = autopilot();
            if (auto != null) {
                addRenderableWidget(Button.builder(Component.literal("Train best model (400 episodes)"), b -> {
                    String result = auto.trainNeuralPolicy(400);
                    auto.trainingSummary = result.replace("offline training: ", "");
                    rebuildWidgets();
                }).bounds(left() + 110, y, contentWidth(230), 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Training guide: " + (showTrainingGuide ? "SHOWN" : "HIDDEN")), b -> {
                    showTrainingGuide = !showTrainingGuide;
                    rebuildWidgets();
                }).bounds(left() + 110, y, contentWidth(230), 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Mode: " + auto.aiSettings.profile.label), b -> {
                    AiProfile[] all = AiProfile.values();
                    auto.selectProfile(all[(auto.aiSettings.profile.ordinal() + 1) % all.length]);
                    rebuildWidgets();
                }).bounds(left() + 110, y, contentWidth(210), 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Personality: " + auto.aiSettings.personality), b -> {
                    AiSettings.Personality[] all = AiSettings.Personality.values();
                    auto.selectPersonality(all[(auto.aiSettings.personality.ordinal() + 1) % all.length]);
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Telemetry: " + (auto.aiSettings.trainingTelemetry ? "ON" : "OFF")), b -> {
                    auto.aiSettings.trainingTelemetry = !auto.aiSettings.trainingTelemetry;
                    auto.aiSettings.save();
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Reaction: " + String.format("%.1fx", auto.aiSettings.reactionScale)), b -> {
                    auto.aiSettings.reactionScale = auto.aiSettings.reactionScale >= 1.5 ? 0.5 : auto.aiSettings.reactionScale + 0.25;
                    auto.aiSettings.save();
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Adaptive learning: " + (auto.aiSettings.adaptiveLearning ? "ON" : "OFF")), b -> {
                    auto.aiSettings.adaptiveLearning = !auto.aiSettings.adaptiveLearning;
                    auto.aiSettings.save();
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Arena edge safety: " + (auto.aiSettings.edgeSafety ? "ON" : "OFF")), b -> {
                    auto.aiSettings.edgeSafety = !auto.aiSettings.edgeSafety;
                    auto.aiSettings.save();
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
                y += 25;
                addRenderableWidget(Button.builder(Component.literal("Aim lead: " + String.format("%.1f ticks", auto.aiSettings.aimLeadTicks)), b -> {
                    auto.aiSettings.aimLeadTicks = auto.aiSettings.aimLeadTicks >= 5.0 ? 0.0 : auto.aiSettings.aimLeadTicks + 1.0;
                    auto.aiSettings.save();
                    rebuildWidgets();
                }).bounds(left() + 110, y, 210, 20).build());
            }
        }
        if (category.equals("Dev")) {
            addRenderableWidget(Button.builder(Component.literal("Training display: " + (showAllTrainingBots ? "ALL 400" : "BEST ONLY")), b -> {
                showAllTrainingBots = !showAllTrainingBots;
                rebuildWidgets();
            }).bounds(left() + 110, y, contentWidth(220), 20).build());
        }
        for (Module module : modules) {
            if (category.equals("Autopilot") && module instanceof SwordAutopilot auto) {
                addRenderableWidget(Button.builder(Component.literal("Style: " + auto.style), b -> {
                    var all = SwordAutopilot.Style.values();
                    auto.style = all[(auto.style.ordinal() + 1) % all.length];
                    b.setMessage(Component.literal("Style: " + auto.style));
                }).bounds(left() + 110, top() + 100 - scrollOffset, contentWidth(140), 20).build());
            }
            if (!categoryOf(module).equals(category)) continue;
            addRenderableWidget(Button.builder(label(module), b -> {
                module.setEnabled(!module.enabled());
                b.setMessage(label(module));
            }).bounds(left() + 110, y, contentWidth(140), 20).build());
            y += 24;
            if (module instanceof SwordAutopilot auto) {
                addRenderableWidget(Button.builder(Component.literal("Weapon: " + auto.weapon), b -> {
                    var all = SwordAutopilot.Weapon.values();
                    auto.weapon = all[(auto.weapon.ordinal() + 1) % all.length];
                    b.setMessage(Component.literal("Weapon: " + auto.weapon));
                }).bounds(left() + 110, y, 140, 20).build());
                y += 24;
                if (auto.weapon == SwordAutopilot.Weapon.MACE) {
                    addRenderableWidget(Button.builder(Component.literal("Mace technique: " + auto.aiSettings.maceTechnique), b -> {
                        var all = AiSettings.MaceTechnique.values();
                        auto.aiSettings.maceTechnique = all[(auto.aiSettings.maceTechnique.ordinal() + 1) % all.length];
                        auto.aiSettings.save();
                        b.setMessage(Component.literal("Mace technique: " + auto.aiSettings.maceTechnique));
                    }).bounds(left() + 110, y, contentWidth(190), 20).build());
                    y += 24;
                } else if (auto.weapon == SwordAutopilot.Weapon.SPEAR) {
                    addRenderableWidget(Button.builder(Component.literal("Spear technique: " + auto.aiSettings.spearTechnique), b -> {
                        var all = AiSettings.SpearTechnique.values();
                        auto.aiSettings.spearTechnique = all[(auto.aiSettings.spearTechnique.ordinal() + 1) % all.length];
                        auto.aiSettings.save();
                        b.setMessage(Component.literal("Spear technique: " + auto.aiSettings.spearTechnique));
                    }).bounds(left() + 110, y, 190, 20).build());
                    y += 24;
                }
                addRenderableWidget(Button.builder(Component.literal(skill(auto)), b -> {
                    auto.ht1 = !auto.ht1;
                    b.setMessage(Component.literal(skill(auto)));
                }).bounds(left() + 110, y, 140, 20).build());
                y += 24;
            }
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
        g.fill(x, y + 26, x + w, y + 27, 0xFF292929);
        g.fill(x + 1, y + 27, x + 99, y + h - 1, 0xFF0B0B0B);
        g.fill(x + 99, y + 27, x + 100, y + h - 1, 0xFF292929);
        g.drawString(font, "FR4ST", x + 12, y + 8, 0xFFFFFFFF, false);
        g.drawString(font, "CLIENT", x + 51, y + 8, 0xFFAAAAAA, false);
        g.drawString(font, category, x + 116, y + 9, 0xFFF2F2F2, false);
        g.enableScissor(x + 3, y + 27, x + w - 3, y + h - 5);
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
            boolean nav = bx < x + 100;
            boolean selected = nav && button.getMessage().getString().equals(category);
            // Paint over vanilla widget sprites so no Minecraft button texture remains.
            fillRoundedRect(g, bx, by, bw, bh, 5, nav ? 0xFF0B0B0B : 0xFF111111);
            int fill = selected ? 0xFF303030 : hovered ? 0xFF202020 : 0x00000000;
            if (fill != 0) fillRoundedRect(g, bx, by, bw, bh, 5, fill);
            if (selected) fillRoundedRect(g, bx, by, 2, bh, 1, 0xFFFFFFFF);
            String text = originalMessages.getOrDefault(button, button.getMessage()).getString();
            int textColor = selected ? 0xFFFFFFFF : hovered ? 0xFFE8EDF3 : nav ? 0xFFAAAAAA : 0xFFE8E8E8;
            g.drawString(font, font.plainSubstrByWidth(text, Math.max(12, bw - 12)),
                    bx + 7, by + (bh - 8) / 2, textColor, false);
        }
        g.disableScissor();
        g.drawString(font, "SCROLL", x + w - 44, y + h - 14, 0xFF858585, false);
        SwordAutopilot auto = autopilot();
        if (category.equals("Configure") && auto != null) {
            PerformanceTracker.Record r = auto.performance.get(auto.aiSettings.profile);
            int tx = x + 100;
            int maxTextWidth = Math.max(64, w - 116);
            g.enableScissor(x + 104, y + 27, x + w - 4, y + h - 5);
            int ty = y + 220 - scrollOffset;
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
        if (category.equals("Dev")) {
            int dx = x + 110;
            int dy = y + 62;
            int enabled = 0;
            for (Module module : modules) if (module.enabled()) enabled++;
            g.enableScissor(x + 104, y + 27, x + w - 4, y + h - 5);
            g.drawString(font, "DEVELOPER DIAGNOSTICS", dx, dy, 0xFFFFFFFF, false);
            g.drawString(font, "Client session: " + (minecraft.player != null && minecraft.level != null ? "world loaded" : "menu / disconnected"), dx, dy + 20, 0xFFCCCCCC, false);
            g.drawString(font, "Loaded modules: " + modules.size(), dx, dy + 36, 0xFFCCCCCC, false);
            g.drawString(font, "Enabled modules: " + enabled, dx, dy + 52, 0xFFCCCCCC, false);
            SwordAutopilot devAuto = autopilot();
            if (devAuto != null) {
                g.drawString(font, "Training episodes: " + devAuto.neuralTrainingEpisodes(), dx, dy + 68, 0xFFCCCCCC, false);
                g.drawString(font, "Champion model: " + (devAuto.neuralPolicyTrained() ? "available" : "not trained"), dx, dy + 84, 0xFFCCCCCC, false);
                g.drawString(font, font.plainSubstrByWidth("Last training run: " + devAuto.trainingSummary, Math.max(64, w - 116)), dx, dy + 100, 0xFFCCCCCC, false);
            }
            g.drawString(font, "Diagnostics are read-only; no gameplay actions are run here.", dx, dy + 124, 0xFFAAAAAA, false);
            {
                String[] styles = {"PRESSURE", "ORBIT", "COUNTER", "ADAPTIVE", "MIXED"};
                if (showAllTrainingBots) {
                    int rowY = dy + 150 - (scrollOffset % 12);
                    int firstRow = scrollOffset / 12;
                    g.drawString(font, "ALL 400 SYNTHETIC TRAINING SCENARIOS", dx, dy + 140, 0xFFE6E6E6, false);
                    for (int i = firstRow; i < 400 && rowY < y + h - 12; i++) {
                        g.drawString(font, String.format("Training slot %03d  /  %s", i + 1, styles[i % styles.length]),
                                dx, rowY, 0xFFBDBDBD, false);
                        rowY += 12;
                    }
                } else {
                    g.drawString(font, "BEST CHAMPION MODEL", dx, dy + 150, 0xFFE6E6E6, false);
                    g.drawString(font, "One champion is retained and saved after evaluation.", dx, dy + 166, 0xFFBDBDBD, false);
                    g.drawString(font, "The other 399 training slots remain part of the batch.", dx, dy + 182, 0xFFAAAAAA, false);
                }
            }
            g.disableScissor();
        }
        if (minecraft.player != null && !category.equals("Configure") && !category.equals("Dev")) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 330, y + 24, x + 410, y + 170,
                    55, 0.0625f, mouseX, mouseY, minecraft.player);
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
