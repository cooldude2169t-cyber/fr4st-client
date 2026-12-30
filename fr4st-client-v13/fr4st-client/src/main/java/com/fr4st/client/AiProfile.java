package com.fr4st.client;

/** Explicit practice profiles. Values are starting policies, not skill guarantees. */
public enum AiProfile {
    ALL_ROUND_PVP("All-round Bot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_PVP("Mace Bot", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_PVP("Spear Bot", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    SWORD_PVP("Sword Bot", SwordAutopilot.Weapon.SWORD, 2.8, false),
    AXE_PVP("Axe Bot", SwordAutopilot.Weapon.AXE, 2.8, false),
    AXE_SHIELD_PVP("Axe + Shield Bot", SwordAutopilot.Weapon.AXE, 2.8, false),
    CRYSTAL_PVP("Crystal Bot", SwordAutopilot.Weapon.CRYSTAL, 3.5, false),
    ANCHOR_PVP("Anchor Bot", SwordAutopilot.Weapon.ANCHOR, 3.5, false),
    ROCKET_MACE_PVP("Rocket Mace Bot", SwordAutopilot.Weapon.ROCKET_MACE, 8.0, false),
    SPEED_MACE_PVP("Speed Mace Bot", SwordAutopilot.Weapon.SPEED_MACE, 10.0, false),
    MIXED_WEAPON_PVP("Mixed Weapon Bot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_DUELS("Mace Duels", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_DUELS("Spear Duels", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    BEDWARS("BedWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    SKYWARS("SkyWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    UHC("UHC", SwordAutopilot.Weapon.UHC, 3.0, false),
    BOXING("Boxing", SwordAutopilot.Weapon.BOXING, 2.4, false),
    SUMO("Sumo", SwordAutopilot.Weapon.SUMO, 2.2, true),
    BRIDGE("Bridge", SwordAutopilot.Weapon.SWORD, 2.8, true),
    COMBO("Combo", SwordAutopilot.Weapon.SWORD, 2.8, false),
    KIT_PVP("KitBot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    SMP_COMBAT("SMP Combat", SwordAutopilot.Weapon.MIXED, 3.2, false),
    CUSTOM_KIT_DUELS("Custom Kit Duels", SwordAutopilot.Weapon.MIXED, 3.2, false),
    SWORD_DEFENSE("Sword - Guard", SwordAutopilot.Weapon.SWORD, 3.6, false),
    SWORD_PRESSURE("Sword - Pressure", SwordAutopilot.Weapon.SWORD, 2.6, false),
    MACE_COUNTER("Mace - Counter", SwordAutopilot.Weapon.MACE, 3.0, false),
    SPEAR_REACH("Spear - Reach", SwordAutopilot.Weapon.SPEAR, 4.6, false),
    AXE_CONTROL("Axe - Control", SwordAutopilot.Weapon.AXE, 3.1, false),
    BOXING_FOOTWORK("Boxing - Footwork", SwordAutopilot.Weapon.BOXING, 2.8, false),
    SUMO_EDGE("Sumo - Edge Guard", SwordAutopilot.Weapon.SUMO, 2.4, true),
    UHC_SURVIVAL("UHC - Survival", SwordAutopilot.Weapon.UHC, 3.4, false);

    public final String label;
    public final SwordAutopilot.Weapon weapon;
    public final double preferredRange;
    public final boolean arenaAwareness;

    AiProfile(String label, SwordAutopilot.Weapon weapon, double preferredRange, boolean arenaAwareness) {
        this.label = label;
        this.weapon = weapon;
        this.preferredRange = preferredRange;
        this.arenaAwareness = arenaAwareness;
    }

    public String description() {
        return switch (this) {
            case SWORD_DEFENSE -> "Patient sword spacing with defensive repositioning.";
            case SWORD_PRESSURE -> "Closer sword spacing with steady forward pressure.";
            case MACE_COUNTER -> "Waits for openings and manages mace engagement distance.";
            case SPEAR_REACH -> "Maintains spear range and controls approach distance.";
            case AXE_CONTROL -> "Uses axe range and defensive timing against shield users.";
            case BOXING_FOOTWORK -> "Uses lateral movement and measured fist-range entries.";
            case SUMO_EDGE -> "Prioritizes arena awareness and avoiding unsafe edges.";
            case UHC_SURVIVAL -> "Balances engagement with recovery and survival decisions.";
            default -> "General " + label.toLowerCase(java.util.Locale.ROOT) + " practice profile.";
        };
    }
}
