package com.fr4st.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Dark card-style menu: sidebar tabs and a two or three column grid. */
public final class ClickGui extends Screen {
    private static final String[] TABS = {"Bots", "Modules", "Settings", "Stats"};
    private static final int BG = 0xF20D0F14, SIDE = 0xFF12151C, CARD = 0xFF191D27,
            HOVER = 0xFF232938, ACCENT = 0xFF5CC8FF, TEXT = 0xFFF0F4FA, DIM = 0xFF7D879A;
    private static String tab = "Bots";
    private record Card(Button button, Supplier<String> title, BooleanSupplier active, boolean nav) {}
    private final List<Module> modules;
    private final List<Card> cards = new ArrayList<>();
    private int scroll, maxScroll;

    public ClickGui(List<Module> modules) {
        super(Component.literal("Fr4st Client"));
        this.modules = modules;
    }
    private int w() { return Math.max(1, Math.min(560, width - 20)); }
    private int h() { return Math.max(1, Math.min(340, height - 20)); }
    private int left() { return (width - w()) / 2; }
    private int top() { return (height - h()) / 2; }

    private SwordAutopilot autopilot() {
        for (Module module : modules) if (module instanceof SwordAutopilot auto) return auto;
        return null;
    }

    @Override protected void init() {
        cards.clear();
        int y = top() + 36;
        for (String name : TABS) {
            add(left() + 8, y, 84, 22, () -> name, () -> tab.equals(name), () -> {
                tab = name; scroll = 0;
            }, true);
            y += 26;
        }
        SwordAutopilot auto = autopilot();
        if (auto == null) return;
        List<Object[]> items = new ArrayList<>();
        if (tab.equals("Bots")) {
            item(items, () -> auto.enabled() ? "Autopilot: ON" : "Autopilot: OFF", auto::enabled,
                    () -> auto.setEnabled(!auto.enabled()));
            for (AiProfile p : AiProfile.values())
                item(items, () -> p.label, () -> auto.aiSettings.profile == p, () -> auto.selectProfile(p));
        } else if (tab.equals("Modules")) {
            for (Module m : modules)
                item(items, () -> m.name, m::enabled, () -> m.setEnabled(!m.enabled()));
        } else if (tab.equals("Settings")) {
            AiSettings s = auto.aiSettings;
            item(items, () -> "Personality: " + pretty(s.personality), () -> false,
                    () -> auto.selectPersonality(next(s.personality)));
            item(items, () -> "Style: " + pretty(auto.style), () -> false, () -> auto.style = next(auto.style));
            item(items, () -> "Mace: " + pretty(s.maceTechnique), () -> false, () -> s.maceTechnique = next(s.maceTechnique));
            item(items, () -> "Spear: " + pretty(s.spearTechnique), () -> false, () -> s.spearTechnique = next(s.spearTechnique));
            item(items, () -> "Telemetry", () -> s.trainingTelemetry, () -> s.trainingTelemetry = !s.trainingTelemetry);
            item(items, () -> "Adaptive", () -> s.adaptiveLearning, () -> s.adaptiveLearning = !s.adaptiveLearning);
            item(items, () -> "Edge safety", () -> s.edgeSafety, () -> s.edgeSafety = !s.edgeSafety);
            item(items, () -> "Neural sword", () -> s.neuralSword, () -> s.neuralSword = !s.neuralSword);
            item(items, () -> "Reaction x" + s.reactionScale, () -> false,
                    () -> s.reactionScale = s.reactionScale >= 2.0 ? 0.5 : s.reactionScale + 0.25);
            item(items, () -> "Aim lead: " + s.aimLeadTicks, () -> false,
                    () -> s.aimLeadTicks = s.aimLeadTicks >= 5 ? 0 : Math.min(5, s.aimLeadTicks + 1));
            item(items, () -> "Learning rate: " + String.format(java.util.Locale.ROOT, "%.2f", s.learningRate),
                    () -> false, () -> s.learningRate = s.learningRate >= 0.5 ? 0.05
                            : Math.round((s.learningRate + 0.05) * 100.0) / 100.0);
            item(items, () -> "Compact HUD", () -> s.compactHud, () -> s.compactHud = !s.compactHud);
            item(items, () -> "Bot status HUD", () -> s.showBotStatus, () -> s.showBotStatus = !s.showBotStatus);
            item(items, () -> "Training stats", () -> s.showTrainingStats, () -> s.showTrainingStats = !s.showTrainingStats);
            item(items, () -> "Varied practice", () -> s.variedPractice, () -> s.variedPractice = !s.variedPractice);
            item(items, () -> "Sword training", auto::isContinuousTraining, auto::toggleContinuousTraining);
        }
        int columns = w() >= 420 ? 3 : 2;
        int areaX = left() + 108, areaY = top() + 36;
        int cardW = (w() - 116 - (columns - 1) * 6) / columns;
        int visibleRows = Math.max(1, (h() - 44) / 34);
        maxScroll = Math.max(0, (items.size() + columns - 1) / columns - visibleRows);
        scroll = Math.min(scroll, maxScroll);
        for (int i = scroll * columns; i < items.size() && i < (scroll + visibleRows) * columns; i++) {
            Object[] item = items.get(i);
            int cell = i - scroll * columns;
            @SuppressWarnings("unchecked") Supplier<String> title = (Supplier<String>) item[0];
            add(areaX + (cell % columns) * (cardW + 6), areaY + (cell / columns) * 34, cardW, 28,
                    title, (BooleanSupplier) item[1], (Runnable) item[2], false);
        }
    }
    private static void item(List<Object[]> list, Supplier<String> title, BooleanSupplier active, Runnable action) {
        list.add(new Object[] {title, active, action});
    }
    private void add(int x, int y, int cw, int ch, Supplier<String> title, BooleanSupplier active,
                     Runnable action, boolean nav) {
        Button button = Button.builder(Component.literal(title.get()), b -> {
            action.run();
            SwordAutopilot auto = autopilot();
            if (auto != null) auto.aiSettings.save();
            rebuildWidgets();
        }).bounds(x, y, cw, ch).build();
        addRenderableWidget(button);
        cards.add(new Card(button, title, active, nav));
    }
    private static <E extends Enum<E>> E next(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[(value.ordinal() + 1) % all.length];
    }
    private static String pretty(Enum<?> value) {
        return value.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = left(), y = top();
        g.fill(x, y, x + w(), y + h(), BG);
        g.fill(x, y + 28, x + 100, y + h(), SIDE);
        g.fill(x, y, x + w(), y + 2, ACCENT);
        g.drawString(font, "FR4ST", x + 10, y + 11, ACCENT, false);
        g.drawString(font, "CLIENT", x + 44, y + 11, TEXT, false);
        g.drawString(font, "v0.2.7", x + w() - 40, y + 11, DIM, false);
        g.fill(x + 108, y + 29, x + w() - 8, y + 31, 0xFF293241);
        g.drawString(font, tab.toUpperCase(java.util.Locale.ROOT) + " / PRACTICE CONTROL",
                x + 110, y + 39, DIM, false);
        for (Card card : cards) {
            Button b = card.button();
            int bx = b.getX(), by = b.getY(), bw = b.getWidth(), bh = b.getHeight();
            boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
            boolean on = card.active().getAsBoolean();
            g.fill(bx, by, bx + bw, by + bh, hovered ? HOVER : card.nav() ? SIDE : CARD);
            if (on) g.fill(bx, by, bx + 2, by + bh, ACCENT);
            g.drawString(font, font.plainSubstrByWidth(card.title().get(), bw - 14),
                    bx + 8, by + (bh - 8) / 2, on ? ACCENT : TEXT, false);
        }
        SwordAutopilot auto = autopilot();
        if (auto != null && tab.equals("Bots")) {
            g.drawString(font, "ACTIVE PROFILE", x + 110, y + h() - 27, DIM, false);
            g.drawString(font, auto.aiSettings.profile.label, x + 190, y + h() - 27, ACCENT, false);
        }
        if (tab.equals("Stats") && auto != null && auto.aiSettings.showTrainingStats) {
            PerformanceTracker.Record r = auto.performance.get(auto.aiSettings.profile);
            String[] lines = {
                    auto.aiSettings.profile.label,
                    "Aim: " + (r.aimSamples == 0 ? "N/A" : r.aimScore() + "%"),
                    "Position: " + (r.spacingSamples == 0 ? "N/A" : r.positioningScore() + "%"),
                    "Damage trade: " + (r.damageDealt + r.damageTaken == 0 ? "N/A" : r.damageTradeScore() + "%"),
                    "Kills " + r.targetEliminations + " / deaths " + r.playerDeaths,
                    "Model episodes: " + auto.neuralTrainingEpisodes(),
                    "Training: " + auto.trainingSummary
            };
            for (int i = 0; i < lines.length; i++)
                g.drawString(font, font.plainSubstrByWidth(lines[i], w() - 120),
                        x + 112, y + 54 + i * 17, i == 0 ? ACCENT : TEXT, false);
        }
        if (tab.equals("Settings") && auto != null) {
            g.drawString(font, "CONFIG VALUES SAVE AUTOMATICALLY", x + 110, y + h() - 18, DIM, false);
        }
        if (maxScroll > 0) g.drawString(font, "scroll", x + w() - 38, y + h() - 10, DIM, false);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(scrollY)));
        if (next != scroll) { scroll = next; rebuildWidgets(); }
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
}