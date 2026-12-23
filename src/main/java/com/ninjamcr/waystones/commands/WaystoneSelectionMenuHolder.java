package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.models.Waystone;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

final class WaystoneSelectionMenuHolder implements InventoryHolder {
    private final Inventory inventory;
    private final List<Waystone> waystones;
    private final Commands operation;

    WaystoneSelectionMenuHolder(String title, List<Waystone> waystones, Commands operation) {
        this.inventory = Bukkit.createInventory(this, 27, title);
        this.waystones = List.copyOf(waystones);
        this.operation = operation;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public List<Waystone> getWaystones() {
        return waystones;
    }

    public Commands getOperation() {
        return operation;
    }
}