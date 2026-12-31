package com.fr4st.client.brain;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.function.Predicate;

/** Hotbar lookup helpers. Selection is explicit and never fabricates missing equipment. */
public final class EquipmentManager {
    public int findHotbarSlot(LocalPlayer player, Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(item)) return slot;
        }
        return -1;
    }

    public int findHotbarSlot(LocalPlayer player, Predicate<ItemStack> wanted) {
        for (int slot = 0; slot < 9; slot++) {
            if (wanted.test(player.getInventory().getItem(slot))) return slot;
        }
        return -1;
    }

    public boolean select(LocalPlayer player, Predicate<ItemStack> wanted) {
        int slot = findHotbarSlot(player, wanted);
        if (slot < 0) return false;
        player.getInventory().setSelectedSlot(slot);
        return true;
    }

    public boolean select(LocalPlayer player, Item item) {
        int slot = findHotbarSlot(player, item);
        if (slot < 0) return false;
        player.getInventory().setSelectedSlot(slot);
        return true;
    }

    public boolean hasHotbarItem(LocalPlayer player, Item item) {
        return findHotbarSlot(player, item) >= 0;
    }

    public ItemStack selected(LocalPlayer player) {
        return player.getInventory().getSelectedItem();
    }
}
