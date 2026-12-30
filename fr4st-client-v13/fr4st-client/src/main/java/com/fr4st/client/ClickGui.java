package com.fr4st.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.IntConsumer;

/** Nine-tab practice control panel. */
public final class ClickGui extends Screen {
    private static final String[] TABS = {
            "Dashboard", "Bots", "Modules", "Bot Settings", "Profiles",
            "Statistics", "Visuals", "Keybinds", "About"
    };
    private static final int BG = 0xF20D0F14, SIDE = 0xFF12151C, CARD = 0xFF191D27,
            HOVER = 0xFF232938, ACCENT = 0xFF5CC8FF, TEXT = 0xFFF0F4FA, DIM = 0xFF7D879A;
    private static String tab = "Dashboard";
    private record Card(Button button, Supplier<String> title, BooleanSupplier active, boolean nav) {}
    private record Choice(String label, List<String> options, Supplier<String> selected, IntConsumer choose) {}
    private record OpenChoice(Choice choice, int x, int y, int width) {}
    private final List<Module> modules;
    private final List<Card> cards = new ArrayList<>();
    private int scroll, maxScroll;
    private OpenChoice openChoice;

    public ClickGui(List<Module> modules) {
        super(Component.literal("Fr4st Client"));
        this.modules = modules;
    }

    private int w() { return Math.max(1, Math.min(620, width - 20)); }
    private int h() { return Math.max(1, Math.min(390, height - 20)); }
    private int left() { return (width - w()) / 2; }
    private int top() { return (height - h()) / 2; }

    private SwordAutopilot autopilot() {
        for (Module module : modules) if (module instanceof SwordAutopilot auto) return auto;
        return null;
    }

    @Override protected void init() {
        cards.clear();
        int y = top() + 34;
        for (String name : TABS) {
            add(left() + 7, y, 96, 22, () -> name, () -> tab.equals(name), () -> {
                tab = name;
                scroll = 0;
            }, true);
            y += 25;
        }

        SwordAutopilot auto = autopilot();
        if (auto == null) return;
        AiSettings settings = auto.aiSettings;
        List<Object[]> items = new ArrayList<>();

        switch (tab) {
            case "Dashboard" -> {
                info(items, "Client version: 0.3.0");
                info(items, "Autopilot: " + (auto.enabled() ? "enabled" : "disabled"));
                info(items, "Selected profile: " + settings.profile.label);
                info(items, "Status: " + auto.status);
                item(items, () -> auto.enabled() ? "Stop practice bot" : "Start practice bot",
                        auto::enabled, () -> auto.setEnabled(!auto.enabled()));
            }
            case "Bots" -> {
                item(items, () -> auto.enabled() ? "Autopilot: ON" : "Autopilot: OFF", auto::enabled,
                        () -> auto.setEnabled(!auto.enabled()));
                for (AiProfile profile : AiProfile.values()) {
                    item(items, () -> profile.label, () -> settings.profile == profile,
                            () -> auto.selectProfile(profile));
                }
            }
            case "Modules" -> {
                for (Module module : modules) {
                    item(items, () -> module.name, module::enabled,
                            () -> module.setEnabled(!module.enabled()));
                }
            }
            case "Bot Settings" -> {
                choice(items, "Personality", java.util.Arrays.stream(AiSettings.Personality.values())
                                .map(ClickGui::pretty).toList(),
                        () -> pretty(settings.personality),
                        i -> auto.selectPersonality(AiSettings.Personality.values()[i]));
                choice(items, "Style", java.util.Arrays.stream(SwordAutopilot.Style.values())
                                .map(ClickGui::pretty).toList(),
                        () -> pretty(auto.style), i -> auto.style = SwordAutopilot.Style.values()[i]);
                choice(items, "Mace technique", java.util.Arrays.stream(AiSettings.MaceTechnique.values())
                                .map(ClickGui::pretty).toList(),
                        () -> pretty(settings.maceTechnique),
                        i -> settings.maceTechnique = AiSettings.MaceTechnique.values()[i]);
                choice(items, "Spear technique", java.util.Arrays.stream(AiSettings.SpearTechnique.values())
                                .map(ClickGui::pretty).toList(),
                        () -> pretty(settings.spearTechnique),
                        i -> settings.spearTechnique = AiSettings.SpearTechnique.values()[i]);
                item(items, () -> "Telemetry: " + onOff(settings.telemetry),
                        () -> settings.telemetry, () -> settings.telemetry = !settings.telemetry);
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
                info(items, "Preset bot profile:");
                for (AiProfile profile : AiProfile.values()) {
                    item(items, () -> profile.label, () -> settings.profile == profile,
                            () -> auto.selectProfile(profile));
                }
                info(items, "Saved configuration: " + ProfileStore.activeName());
                item(items, () -> "Save current settings", () -> false,
                        () -> message(ProfileStore.save(ProfileStore.activeName(), auto.config(), settings)));
                item(items, () -> "Load saved settings", () -> false,
                        () -> message(ProfileStore.load(ProfileStore.activeName(), auto.config(), settings)));
                item(items, () -> "Duplicate as " + ProfileStore.activeName() + "_copy", () -> false,
                        () -> message(ProfileStore.duplicate(ProfileStore.activeName(),
                                ProfileStore.activeName() + "_copy")));
                item(items, () -> "Rename saved profile to " + ProfileStore.activeName() + "_new", () -> false,
                        () -> message(ProfileStore.rename(ProfileStore.activeName(),
                                ProfileStore.activeName() + "_new")));
                item(items, () -> "Delete saved profile", () -> false,
                        () -> message(ProfileStore.delete(ProfileStore.activeName())));
                item(items, () -> "Reset saved profiles and settings", () -> false,
                        () -> message(ProfileStore.reset(auto.config(), settings)));
                item(items, () -> "Export saved profile JSON", () -> false,
                        () -> message(ProfileStore.exportProfile(ProfileStore.activeName())));
                item(items, () -> "Import exported JSON", () -> false,
                        () -> message(ProfileStore.importProfile(
                                net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                                        .resolve("fr4st-profiles").resolve("exports")
                                        .resolve(ProfileStore.activeName() + ".json"),
                                ProfileStore.activeName() + "_import")));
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
                info(items, "Fr4st Client 0.3.0");
                info(items, "Fabric client mod for local practice worlds.");
                info(items, "Practice controls are restricted to worlds you host.");
                info(items, "Configuration is saved in your Minecraft config folder.");
            }
            default -> info(items, "Select a tab.");
        }

        int columns = w() >= 460 ? 2 : 1;
        int areaX = left() + 112, areaY = top() + 34;
        int cardW = Math.max(90, (w() - 124 - (columns - 1) * 8) / columns);
        int visibleRows = Math.max(1, (h() - 54) / 34);
        maxScroll = Math.max(0, (items.size() + columns - 1) / columns - visibleRows);
        scroll = Math.min(scroll, maxScroll);
        for (int i = scroll * columns; i < items.size() && i < (scroll + visibleRows) * columns; i++) {
            Object[] entry = items.get(i);
            int cell = i - scroll * columns;
            @SuppressWarnings("unchecked") Supplier<String> title = (Supplier<String>) entry[0];
            int cx = areaX + (cell % columns) * (cardW + 8);
            int cy = areaY + (cell / columns) * 34;
            if (entry.length > 3) {
                Choice choice = (Choice) entry[3];
                add(cx, cy, cardW, 28, () -> choice.label() + ": " + choice.selected().get() + "  v",
                        () -> false, () -> openChoice = new OpenChoice(choice, cx, cy, cardW), false);
            } else {
                add(cx, cy, cardW, 28, title, (BooleanSupplier) entry[1], (Runnable) entry[2], false);
            }
        }
    }

    private void message(String text) {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal("Fr4st: " + text), true);
        }
    }

    private static void info(List<Object[]> list, String value) {
        item(list, () -> value, () -> false, () -> {});
    }

    private static void choice(List<Object[]> list, String label, List<String> options,
                               Supplier<String> selected, IntConsumer choose) {
        list.add(new Object[] {() -> label, () -> false, (Runnable) () -> {},
                new Choice(label, options, selected, choose)});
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
        super.render(graphics, mouseX, mouseY, delta);
        int x = left(), y = top();
        graphics.fill(x, y, x + w(), y + h(), BG);
        graphics.fill(x, y + 28, x + 106, y + h(), SIDE);
        graphics.fill(x, y, x + w(), y + 2, ACCENT);
        graphics.drawString(font, "FR4ST", x + 10, y + 11, ACCENT, false);
        graphics.drawString(font, "CLIENT", x + 44, y + 11, TEXT, false);
        graphics.drawString(font, "v0.3.0", x + w() - 40, y + 11, DIM, false);
        graphics.fill(x + 112, y + 29, x + w() - 8, y + 31, 0xFF293241);
        graphics.drawString(font, tab.toUpperCase(java.util.Locale.ROOT) + " / PRACTICE CONTROL",
                x + 114, y + 39, DIM, false);

        for (Card card : cards) {
            Button button = card.button();
            int bx = button.getX(), by = button.getY(), bw = button.getWidth(), bh = button.getHeight();
            boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
            boolean active = card.active().getAsBoolean();
            graphics.fill(bx, by, bx + bw, by + bh, hovered ? HOVER : card.nav() ? SIDE : CARD);
            if (active) graphics.fill(bx, by, bx + 2, by + bh, ACCENT);
            graphics.drawString(font, font.plainSubstrByWidth(card.title().get(), bw - 14),
                    bx + 8, by + (bh - 8) / 2, active ? ACCENT : TEXT, false);
        }
        if (maxScroll > 0) {
            graphics.drawString(font, "scroll " + (scroll + 1) + "/" + (maxScroll + 1),
                    x + w() - 82, y + h() - 11, DIM, false);
        }
        if (openChoice != null) {
            OpenChoice open = openChoice;
            int rowH = 20;
            int popupH = open.choice().options().size() * rowH;
            int popupY = open.y() + 28;
            if (popupY + popupH > top() + h() - 5) popupY = open.y() - popupH;
            graphics.fill(open.x(), popupY, open.x() + open.width(), popupY + popupH, 0xFF0B0E14);
            graphics.fill(open.x(), popupY, open.x() + open.width(), popupY + 1, ACCENT);
            for (int i = 0; i < open.choice().options().size(); i++) {
                int ry = popupY + i * rowH;
                String option = open.choice().options().get(i);
                boolean selected = option.equals(open.choice().selected().get());
                boolean hovered = mouseX >= open.x() && mouseX < open.x() + open.width()
                        && mouseY >= ry && mouseY < ry + rowH;
                graphics.fill(open.x() + 1, ry + 1, open.x() + open.width() - 1,
                        ry + rowH, hovered ? HOVER : 0xFF0B0E14);
                graphics.drawString(font, option, open.x() + 8, ry + 6,
                        selected ? ACCENT : TEXT, false);
            }
        }
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (openChoice != null && button == 0) {
            OpenChoice open = openChoice;
            int popupY = open.y() + 28;
            int popupH = open.choice().options().size() * 20;
            if (popupY + popupH > top() + h() - 5) popupY = open.y() - popupH;
            if (mouseX >= open.x() && mouseX < open.x() + open.width()
                    && mouseY >= popupY && mouseY < popupY + popupH) {
                int index = (int) ((mouseY - popupY) / 20);
                if (index >= 0 && index < open.choice().options().size()) {
                    open.choice().choose().accept(index);
                    openChoice = null;
                    SwordAutopilot auto = autopilot();
                    if (auto != null) auto.aiSettings.save();
                    rebuildWidgets();
                }
                return true;
            }
            openChoice = null;
            rebuildWidgets();
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
