package com.fr4st.client;

/** Explicit practice profiles. Values are conservative starting policies, not skill guarantees. */
public enum AiProfile {
    ALL_ROUND_PVP("All-round PvP", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_PVP("Mace PvP", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_PVP("Spear PvP", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    SWORD_PVP("Sword PvP", SwordAutopilot.Weapon.SWORD, 2.8, false),
    AXE_PVP("Axe PvP", SwordAutopilot.Weapon.AXE, 2.8, false),
    AXE_SHIELD_PVP("Axe + Shield PvP", SwordAutopilot.Weapon.AXE, 2.8, false),
    CRYSTAL_PVP("Crystal PvP", SwordAutopilot.Weapon.CRYSTAL, 3.5, false),
    ANCHOR_PVP("Anchor PvP", SwordAutopilot.Weapon.ANCHOR, 3.5, false),
    ROCKET_MACE_PVP("Rocket Mace PvP", SwordAutopilot.Weapon.ROCKET_MACE, 8.0, false),
    SPEED_MACE_PVP("Speed Mace PvP", SwordAutopilot.Weapon.SPEED_MACE, 10.0, false),
    MIXED_WEAPON_PVP("Mixed Weapon PvP", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_DUELS("Mace Duels", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_DUELS("Spear Duels", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    BEDWARS("BedWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    SKYWARS("SkyWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    UHC("UHC", SwordAutopilot.Weapon.UHC, 3.0, false),
    BOXING("Boxing", SwordAutopilot.Weapon.BOXING, 2.4, false),
    SUMO("Sumo", SwordAutopilot.Weapon.SUMO, 2.2, true),
    BRIDGE("Bridge", SwordAutopilot.Weapon.SWORD, 2.8, true),
    COMBO("Combo", SwordAutopilot.Weapon.SWORD, 2.8, false),
    KIT_PVP("KitPvP", SwordAutopilot.Weapon.MIXED, 3.2, false),
    SMP_COMBAT("SMP Combat", SwordAutopilot.Weapon.MIXED, 3.2, false),
    CUSTOM_KIT_DUELS("Custom Kit Duels", SwordAutopilot.Weapon.MIXED, 3.2, false);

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
}
