package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.models.Waystone;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.UUID;

final class WaystoneRemovalConfirmationHolder implements InventoryHolder {
    private final Inventory inventory;
    private final UUID targetWaystone;

    WaystoneRemovalConfirmationHolder(String title, UUID targetWaystone) {
        this.inventory = Bukkit.createInventory(this, 9, title);
        this.targetWaystone = targetWaystone;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public UUID getTargetWaystone() {
        return targetWaystone;
    }
}