package com.fr4st.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Fr4st control panel: grouped sidebar with one shared theme. */
public final class ClickGui extends Screen {
    private static final String[][] GROUPS = {
            {"MAIN", "Dashboard", "Profiles", "Modules"},
            {"PRACTICE", "Bot Settings", "Statistics", "Kit Queue"},
            {"CLIENT", "Visuals", "Keybinds", "About"}
    };
    private static final int SIDE_W = 108, HEADER = 28;
    private int bg, side, card, hover, accent, text, dim, line;
    private static String tab = "Dashboard";
    private record Card(Button button, Supplier<String> title, BooleanSupplier active, boolean nav) {}
    private record Label(String value, int x, int y, int width, boolean card) {}
    private final List<Label> labels = new ArrayList<>();
    private final List<Module> modules;
    private final List<Card> cards = new ArrayList<>();
    private int scroll, maxScroll;

    public ClickGui(List<Module> modules) {
        super(Component.literal("Fr4st Client"));
        this.modules = modules;
    }

    private boolean compact() {
        SwordAutopilot auto = autopilot();
        return auto != null && auto.aiSettings.compactGui;
    }
    private int w() { return Math.max(1, Math.min(compact() ? 500 : 620, width - 20)); }
    private int h() { return Math.max(1, Math.min(compact() ? 300 : 390, height - 20)); }
    private int left() { return (width - w()) / 2; }
    private int top() { return (height - h()) / 2; }

    private void applyTheme() {
        SwordAutopilot auto = autopilot();
        boolean light = auto != null && auto.aiSettings.lightTheme;
        String name = auto == null ? "blue" : String.valueOf(auto.aiSettings.accent);
        bg = light ? 0xF8F4F6FA : 0xF20D0F14;
        side = light ? 0xFFE6EAF1 : 0xFF12151C;
        card = light ? 0xFFFFFFFF : 0xFF191D27;
        hover = light ? 0xFFD8DFEA : 0xFF232938;
        text = light ? 0xFF151A23 : 0xFFF0F4FA;
        dim = light ? 0xFF5E687A : 0xFF7D879A;
        line = light ? 0xFFCBD3E0 : 0xFF293241;
        accent = switch (name) {
            case "purple" -> light ? 0xFF7B45D6 : 0xFFB48CFF;
            case "green" -> light ? 0xFF16834A : 0xFF5CE69A;
            case "red" -> light ? 0xFFC0343F : 0xFFFF6B75;
            default -> light ? 0xFF0877B8 : 0xFF5CC8FF;
        };
    }

    private SwordAutopilot autopilot() {
        for (Module module : modules) if (module instanceof SwordAutopilot auto) return auto;
        return null;
    }

    @Override protected void init() {
        cards.clear();
        labels.clear();
        int count = 0;
        for (String[] group : GROUPS) count += group.length - 1;
        int rowH = Math.max(11, Math.min(22, (h() - HEADER - 8 - GROUPS.length * 11) / count));
        int y = top() + HEADER + 4;
        for (String[] group : GROUPS) {
            labels.add(new Label(group[0], left() + 9, y + 1, SIDE_W - 14, false));
            y += 11;
            for (int i = 1; i < group.length; i++) {
                String name = group[i];
                add(left() + 5, y, SIDE_W - 10, rowH - 1, () -> name, () -> tab.equals(name), () -> {
                    tab = name;
                    scroll = 0;
                }, true);
                y += rowH;
            }
        }

        SwordAutopilot auto = autopilot();
        if (auto == null) return;
        AiSettings settings = auto.aiSettings;
        List<Object[]> items = new ArrayList<>();

        switch (tab) {
            case "Dashboard" -> {
                info(items, "Client version: 0.3.3");
                info(items, "Autopilot: " + (auto.enabled() ? "enabled" : "disabled"));
                info(items, "Selected profile: " + settings.profile.label);
                info(items, "Status: " + auto.status);
                item(items, () -> auto.enabled() ? "Stop practice bot" : "Start practice bot",
                        auto::enabled, () -> auto.setEnabled(!auto.enabled()));
            }
            case "Modules" -> {
                for (Module module : modules) {
                    item(items, () -> module.name, module::enabled,
                            () -> module.setEnabled(!module.enabled()));
                }
            }
            case "Bot Settings" -> {
                item(items, () -> "Personality: " + pretty(settings.personality), () -> false,
                        () -> auto.selectPersonality(next(settings.personality)));
                item(items, () -> "Targets: " + pretty(settings.targetMode), () -> false,
                        () -> {
                            AiSettings.TargetMode nextMode = next(settings.targetMode);
                            if (nextMode == AiSettings.TargetMode.LOCKED) nextMode = AiSettings.TargetMode.ANY;
                            settings.targetMode = nextMode;
                            auto.clearLockedTarget();
                        });
                item(items, () -> "Lock looked-at: " + auto.lockedName,
                        () -> settings.targetMode == AiSettings.TargetMode.LOCKED, auto::lockLookedAt);
                item(items, () -> "Clear target lock", () -> false, auto::clearLockedTarget);
                item(items, () -> "Style: " + pretty(auto.style), () -> false,
                        () -> auto.style = next(auto.style));
                item(items, () -> "Mace technique: " + pretty(settings.maceTechnique), () -> false,
                        () -> settings.maceTechnique = next(settings.maceTechnique));
                item(items, () -> "Spear technique: " + pretty(settings.spearTechnique), () -> false,
                        () -> settings.spearTechnique = next(settings.spearTechnique));
                item(items, () -> "Telemetry: " + onOff(settings.trainingTelemetry),
                        () -> settings.trainingTelemetry, () -> settings.trainingTelemetry = !settings.trainingTelemetry);
                item(items, () -> "Adaptive learning: " + onOff(settings.adaptiveLearning),
                        () -> settings.adaptiveLearning, () -> settings.adaptiveLearning = !settings.adaptiveLearning);
                item(items, () -> "Edge safety: " + onOff(settings.edgeSafety),
                        () -> settings.edgeSafety, () -> settings.edgeSafety = !settings.edgeSafety);
                item(items, () -> "Reaction scale: " + settings.reactionScale, () -> false,
                        () -> settings.reactionScale = settings.reactionScale >= 2.0 ? 0.5 : settings.reactionScale + 0.25);
                item(items, () -> "Aim lead ticks: " + settings.aimLeadTicks, () -> false,
                        () -> settings.aimLeadTicks = settings.aimLeadTicks >= 5 ? 0 : settings.aimLeadTicks + 1);
                item(items, () -> "Learning rate: " + String.format(java.util.Locale.ROOT, "%.2f", settings.learningRate),
                        () -> false, () -> settings.learningRate = settings.learningRate >= 0.5 ? 0.05
                                : Math.round((settings.learningRate + 0.05) * 100.0) / 100.0);
            }
            case "Profiles" -> {
                info(items, "Choose a preset practice profile:");
                for (AiProfile profile : AiProfile.values()) {
                    item(items, () -> profile.label, () -> settings.profile == profile,
                            () -> auto.selectProfile(profile));
                }
            }
            case "Statistics" -> {
                PerformanceTracker.Record record = auto.performance.get(settings.profile);
                info(items, "Profile: " + settings.profile.label);
                info(items, "Aim samples: " + record.aimSamples);
                info(items, "Aim score: " + (record.aimSamples == 0 ? "N/A" : record.aimScore() + "%"));
                info(items, "Position samples: " + record.spacingSamples);
                info(items, "Position score: " + (record.spacingSamples == 0 ? "N/A" : record.positioningScore() + "%"));
                info(items, "Damage dealt: " + record.damageDealt);
                info(items, "Damage taken: " + record.damageTaken);
                info(items, "Eliminations: " + record.targetEliminations);
                info(items, "Deaths: " + record.playerDeaths);
            }
            case "Kit Queue" -> {
                KitTrainingQueue queue = KitTrainingQueue.load();
                info(items, "Saved manual checklist — no bot/combat automation.");
                info(items, "Current kit: " + queue.currentKit().label);
                info(items, "Next review slot: " + (queue.currentKitComplete()
                        ? "kit complete" : (queue.completedForCurrentKit() + 1) + " of 3"));
                info(items, "Completed in this kit: " + queue.completedForCurrentKit() + " / 3");
                info(items, "Overall checklist: " + queue.totalCompletedBots() + " / " + queue.totalBots());
                item(items, () -> queue.currentKitComplete() ? "Kit already reviewed" :
                        "Mark Bot " + (queue.completedForCurrentKit() + 1) + " reviewed",
                        queue::currentKitComplete, queue::completeCurrentBot);
                item(items, () -> "Next kit", () -> false, queue::selectNextKit);
                item(items, () -> "Reset current kit progress", () -> false, queue::resetCurrentKit);
            }
            case "Visuals" -> {
                item(items, () -> "HUD: " + onOff(settings.showHud), () -> settings.showHud,
                        () -> settings.showHud = !settings.showHud);
                item(items, () -> "Compact HUD: " + onOff(settings.compactHud), () -> settings.compactHud,
                        () -> settings.compactHud = !settings.compactHud);
                item(items, () -> "Bot status HUD: " + onOff(settings.showBotStatus), () -> settings.showBotStatus,
                        () -> settings.showBotStatus = !settings.showBotStatus);
                item(items, () -> "HUD on right: " + onOff(settings.hudRight), () -> settings.hudRight,
                        () -> settings.hudRight = !settings.hudRight);
                item(items, () -> "Animations: " + onOff(settings.animations), () -> settings.animations,
                        () -> settings.animations = !settings.animations);
                item(items, () -> "Compact GUI: " + onOff(settings.compactGui), () -> settings.compactGui,
                        () -> settings.compactGui = !settings.compactGui);
                item(items, () -> "Light theme: " + onOff(settings.lightTheme), () -> settings.lightTheme,
                        () -> settings.lightTheme = !settings.lightTheme);
                item(items, () -> "Accent: " + settings.accent, () -> false,
                        () -> settings.accent = switch (settings.accent) {
                            case "blue" -> "purple";
                            case "purple" -> "green";
                            case "green" -> "red";
                            default -> "blue";
                        });
            }
            case "Keybinds" -> {
                info(items, "Autopilot toggle: K");
                info(items, "Stop autopilot: END");
                info(items, "Open GUI: RIGHT SHIFT");
                info(items, "Module keys: J / Y / R / V / H");
                info(items, "Change bindings in Minecraft Controls.");
            }
            case "About" -> {
                info(items, "Fr4st Client 0.3.3");
                info(items, "Fabric client mod for local practice worlds.");
                info(items, "Practice controls are restricted to worlds you host.");
                info(items, "Configuration is saved in your Minecraft config folder.");
            }
            default -> info(items, "Select a tab.");
        }

        int areaX = left() + SIDE_W + 8, areaY = top() + HEADER + 20;
        int areaW = Math.max(60, w() - SIDE_W - 16);
        int columns = areaW >= 340 ? 2 : 1;
        int cardW = (areaW - (columns - 1) * 6) / columns;
        int visibleRows = Math.max(1, (h() - HEADER - 34) / 28);

        // Text rows span the full width; buttons flow into columns.
        List<int[]> slots = new ArrayList<>();
        int row = 0, col = 0;
        for (Object[] entry : items) {
            boolean isInfo = entry[2] == null;
            if (isInfo && col > 0) { row++; col = 0; }
            slots.add(new int[] {row, col});
            if (isInfo || ++col == columns) { row++; col = 0; }
        }
        int rows = row + (col > 0 ? 1 : 0);
        maxScroll = Math.max(0, rows - visibleRows);
        scroll = Math.min(scroll, maxScroll);
        for (int i = 0; i < items.size(); i++) {
            int r = slots.get(i)[0] - scroll;
            if (r < 0 || r >= visibleRows) continue;
            Object[] entry = items.get(i);
            @SuppressWarnings("unchecked") Supplier<String> title = (Supplier<String>) entry[0];
            int x = areaX + slots.get(i)[1] * (cardW + 6), cy = areaY + r * 28;
            if (entry[2] == null) labels.add(new Label(title.get(), x, cy, areaW, true));
            else add(x, cy, cardW, 24, title, (BooleanSupplier) entry[1], (Runnable) entry[2], false);
        }
    }

    private static void info(List<Object[]> list, String value) {
        item(list, () -> value, () -> false, null);
    }

    private static void item(List<Object[]> list, Supplier<String> title,
                             BooleanSupplier active, Runnable action) {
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

    private static String onOff(boolean value) { return value ? "ON" : "OFF"; }

    private static <E extends Enum<E>> E next(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[(value.ordinal() + 1) % all.length];
    }

    private static String pretty(Enum<?> value) {
        return value.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        applyTheme();
        super.render(graphics, mouseX, mouseY, delta);
        int x = left(), y = top();
        graphics.fill(x, y, x + w(), y + h(), bg);
        graphics.fill(x, y, x + w(), y + HEADER, side);
        graphics.fill(x, y + HEADER, x + SIDE_W, y + h(), side);
        graphics.fill(x, y, x + w(), y + 2, accent);
        graphics.fill(x, y + HEADER - 1, x + w(), y + HEADER, line);
        graphics.fill(x + SIDE_W, y + HEADER, x + SIDE_W + 1, y + h(), line);
        graphics.drawString(font, "FR4ST", x + 10, y + 11, accent, false);
        graphics.drawString(font, "CLIENT", x + 14 + font.width("FR4ST"), y + 11, text, false);
        graphics.drawString(font, "v0.3.3", x + w() - 8 - font.width("v0.3.3"), y + 11, dim, false);
        graphics.drawString(font, tab.toUpperCase(java.util.Locale.ROOT), x + SIDE_W + 8, y + HEADER + 7, dim, false);

        for (Label label : labels) {
            if (label.card()) graphics.fill(label.x(), label.y(), label.x() + label.width(), label.y() + 24, card);
            graphics.drawString(font, font.plainSubstrByWidth(label.value(), label.width() - 10),
                    label.x() + (label.card() ? 8 : 0), label.y() + (label.card() ? 8 : 0),
                    label.card() ? text : dim, false);
        }
        for (Card entry : cards) {
            Button button = entry.button();
            int bx = button.getX(), by = button.getY(), bw = button.getWidth(), bh = button.getHeight();
            boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
            boolean active = entry.active().getAsBoolean();
            graphics.fill(bx, by, bx + bw, by + bh, hovered ? hover : entry.nav() ? (active ? card : side) : card);
            if (active) graphics.fill(bx, by, bx + 2, by + bh, accent);
            graphics.drawString(font, font.plainSubstrByWidth(entry.title().get(), bw - 12),
                    bx + 8, by + (bh - 8) / 2, active ? accent : text, false);
        }
        if (maxScroll > 0) {
            String hint = "scroll " + (scroll + 1) + "/" + (maxScroll + 1);
            graphics.drawString(font, hint, x + w() - 8 - font.width(hint), y + HEADER + 7, dim, false);
        }
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(scrollY)));
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
        }
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
