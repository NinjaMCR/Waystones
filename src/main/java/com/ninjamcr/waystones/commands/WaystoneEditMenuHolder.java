package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.models.Waystone;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

final class WaystoneEditMenuHolder implements InventoryHolder {
    private final Inventory inventory;
    private final List<Waystone> waystones;

    WaystoneEditMenuHolder(String title, List<Waystone> waystones) {
        this.inventory = Bukkit.createInventory(this, 27, title);
        this.waystones = List.copyOf(waystones);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public List<Waystone> getWaystones() {
        return waystones;
    }
}