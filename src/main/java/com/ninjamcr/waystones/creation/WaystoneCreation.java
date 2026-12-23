package com.ninjamcr.waystones.creation;

import com.ninjamcr.waystones.Waystones;
import com.ninjamcr.waystones.commands.WaystonesCommand;
import com.ninjamcr.waystones.models.Waystone;
import com.ninjamcr.waystones.models.WaystoneIcon;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.type.Snow;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class WaystoneCreation {
    public static final String INPUT_NAME = "waystone_name";
    public static final String INPUT_DESCRIPTION = "waystone_description";
    private static final long PENDING_TIMEOUT_TICKS = 300L * 20;

    private final Waystones plugin;
    private final NamespacedKey isWaystoneKey;
    private final Map<UUID, PendingWaystone> pendingPlacements = new HashMap<>();
    private final WaystoneDialogAdapter dialogAdapter;
    private final WaystoneIconPicker iconPicker;
    private final List<Waystone> waystones;

    public WaystoneCreation(Waystones plugin, List<Waystone> waystones) {
        this.plugin = plugin;
        this.isWaystoneKey = new NamespacedKey(plugin, "is_waystone");
        this.iconPicker = new WaystoneIconPicker(plugin);
        this.waystones = waystones;
        this.dialogAdapter = createAdapter();
        this.dialogAdapter.registerHandlers(plugin);
        Bukkit.getPluginManager().registerEvents(iconPicker, plugin);
        plugin.getLogger().info("Waystone creation UI: " + dialogAdapter.getClass().getSimpleName());
    }

    public Waystones getPlugin() {
        return plugin;
    }

    public void openWaystoneCreationDialog(Player player, Location loc) {
        if (loc.getWorld() == null) {
            player.sendMessage("Cannot create a Waystone in an unknown world.");
            return;
        }

        UUID playerId = player.getUniqueId();
        PendingWaystone pending = new PendingWaystone(loc.clone(), null);
        pendingPlacements.put(playerId, pending);
        try {
            dialogAdapter.open(player, "Create new Waystone", "", "");
            Bukkit.getScheduler().runTaskLater(plugin, () -> expirePlacement(playerId, pending), PENDING_TIMEOUT_TICKS);
        } catch (RuntimeException | LinkageError ex) {
            pendingPlacements.remove(playerId);
            plugin.getLogger().log(Level.SEVERE, "Unable to open the Waystone creation dialog", ex);
            player.sendMessage("Unable to open the Waystone dialog.");
        }
    }

    public void openWaystoneEditDialog(Player player, UUID editTargetId) {
        if (!player.hasPermission(WaystonesCommand.EDIT_PERMISSION)){
            player.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return;
        }

        if (editTargetId == null) {
            player.sendMessage(ChatColor.RED + "Error encountered with selecting waystone id");
            return;
        }

        UUID playerId = player.getUniqueId();
        Waystone waystoneFromId = getWaystoneFromId(editTargetId);
        if (waystoneFromId == null) {
            player.sendMessage(ChatColor.RED + "Error encountered with selecting waystone id");
            return;
        }

        PendingWaystone pending = new PendingWaystone(null, editTargetId);
        pendingPlacements.put(playerId, pending);
        try {
            dialogAdapter.open(player, "Edit Waystone", waystoneFromId.getName(), waystoneFromId.getDescription());
            Bukkit.getScheduler().runTaskLater(plugin, () -> expirePlacement(playerId, pending), PENDING_TIMEOUT_TICKS);
        } catch (RuntimeException | LinkageError ex) {
            pendingPlacements.remove(playerId);
            plugin.getLogger().log(Level.SEVERE, "Unable to open the Waystone edit dialog", ex);
            player.sendMessage("Unable to open the Waystone dialog.");
        }
    }

    public void chooseIcon(Player player, String submittedName, String submittedDescription) {
        UUID playerId = player.getUniqueId();
        runOnMainThread(() -> {
            PendingWaystone pending = pendingPlacements.get(playerId);
            Player onlinePlayer = Bukkit.getPlayer(playerId);
            if (pending == null || pending.pickerInventory != null || onlinePlayer == null || !onlinePlayer.isOnline()) {
                return;
            }

            pendingPlacements.remove(playerId);
            if (submittedName == null) {
                onlinePlayer.sendMessage("Invalid Waystone name. Please try again.");
                return;
            }
            String name = submittedName.trim();
            if (name.isEmpty() || name.length() > 32) {
                onlinePlayer.sendMessage("Waystone names must contain 1-32 characters.");
                return;
            }

            if (submittedDescription == null) {
                onlinePlayer.sendMessage("Invalid Waystone description. Please try again.");
                return;
            }
            String desc = submittedDescription.trim();
            if (desc.length() > 128) {
                onlinePlayer.sendMessage("Waystone descriptions must contain 0-128 characters.");
                return;
            }

            pending.pickerInventory = iconPicker.open(onlinePlayer, icon -> {
                if (pendingPlacements.remove(playerId, pending)) {
                    UUID editTargetId = pending.editTargetId;

                    if (editTargetId == null) {
                        createWaystone(onlinePlayer, pending.location, name, icon, desc);
                    } else {
                        Waystone targetWaystone = getWaystoneFromId(editTargetId);
                        if (targetWaystone == null) {
                            onlinePlayer.sendMessage(ChatColor.RED + "Waystone was broken while dialog was open");
                            return;
                        }
                        if (!onlinePlayer.hasPermission(WaystonesCommand.EDIT_PERMISSION)){
                            onlinePlayer.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
                            return;
                        }
                        updateWaystone(onlinePlayer, targetWaystone, name, icon, desc);
                    }
                }
            });

            pendingPlacements.put(playerId, pending);
        });
    }

    public Waystone getWaystoneFromId (UUID idToFind){
        if (idToFind == null) {
            return null;
        }
        for (Waystone waystone : waystones) {
            if (idToFind.equals(waystone.getId())) {
                return waystone;
            }
        }
        plugin.getLogger().warning("Waystone with id " + idToFind + " not found.");
        return null;
    }

    private void expirePlacement(UUID playerId, PendingWaystone pending) {
        if (!pendingPlacements.remove(playerId, pending)) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return;
        }
        if (pending.pickerInventory == null) {
            dialogAdapter.close(player);
        } else if (player.getOpenInventory().getTopInventory().equals(pending.pickerInventory)) {
            player.closeInventory();
        } else {
            return;
        }
        player.sendMessage("Waystone placement expired. Please try again.");
    }

    public void cancel(Player player) {
        UUID playerId = player.getUniqueId();
        runOnMainThread(() -> pendingPlacements.remove(playerId));
    }

    public void clearPendingPlacement(UUID playerId) {
        runOnMainThread(() -> pendingPlacements.remove(playerId));
    }

    private void runOnMainThread(Runnable action) {
        if (Bukkit.isPrimaryThread()) {
            action.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, action);
        }
    }

    private WaystoneDialogAdapter createAdapter() {
        // This method is used to determine which platform the waystone creation dialog is running on. As the APIs are different for spigot and paper
        boolean paper;
        try {
            Class.forName("io.papermc.paper.dialog.Dialog", false, getClass().getClassLoader());
            paper = true;
        } catch (ClassNotFoundException ex) {
            paper = false;
        }

        String className = "com.ninjamcr.waystones.creation." + (paper ? "PaperDialogAdapter" : "SpigotDialogAdapter");
        try {
            Class<? extends WaystoneDialogAdapter> adapterClass = Class.forName(className, true, getClass().getClassLoader()).asSubclass(WaystoneDialogAdapter.class);
            Constructor<? extends WaystoneDialogAdapter> constructor = adapterClass.getConstructor(WaystoneCreation.class);
            return constructor.newInstance(this);
        } catch (ClassNotFoundException | NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException | LinkageError ex) {
            throw new IllegalStateException("Cannot initialize " + className + " on this server. Check the compatible server API and plugin JAR", ex);
        }
    }

    private void createWaystone(Player player, Location location, String name, WaystoneIcon icon, String description) {
        if (!player.isOnline() || location.getWorld() == null) {
            return;
        }

        Block block = location.getBlock();
        if (!block.getType().isAir() && !isReplaceable(block)) {
            player.sendMessage("The Waystone placement location is no longer empty.");
            return;
        }

        int itemSlot = -1;
        if (player.getGameMode() != GameMode.CREATIVE) {
            itemSlot = findCustomWaystoneSlot(player);
            if (itemSlot < 0) {
                player.sendMessage("You need a Waystone item to place this block.");
                return;
            }
        }

        BlockState previous = block.getState();
        Waystone waystone = new Waystone(UUID.randomUUID(), name, location.clone(), icon, description);

        try {
            block.setType(Material.LODESTONE);
            plugin.waystones.add(waystone);
            plugin.getDatabaseManager().saveWaystone(waystone);
        } catch (RuntimeException ex) {
            plugin.waystones.remove(waystone);
            previous.update(true, false);
            plugin.getLogger().log(Level.SEVERE, "Could not save a new Waystone", ex);
            player.sendMessage("Unable to save your Waystone. No item was consumed.");
            return;
        }

        if (itemSlot >= 0) {
            ItemStack item = player.getInventory().getItem(itemSlot);
            if (item != null) {
                if (item.getAmount() <= 1) {
                    player.getInventory().setItem(itemSlot, null);
                } else {
                    item.setAmount(item.getAmount() - 1);
                    player.getInventory().setItem(itemSlot, item);
                }
            }
        }

        player.sendMessage(plugin.getConfig().getString("messages.placed", "You placed a Waystone!"));
    }

    private void updateWaystone(Player player, Waystone targetWaystone, String name, WaystoneIcon icon, String description) {
        if (!player.isOnline() || !targetWaystone.getLocation().isWorldLoaded()) {
            return;
        }

        if (!player.hasPermission(WaystonesCommand.EDIT_PERMISSION)){
            player.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return;
        }

        UUID idToUpdate = targetWaystone.getId();
        Waystone waystone = new Waystone(idToUpdate, name, targetWaystone.getLocation().clone(), icon, description);
        var index = waystones.indexOf(targetWaystone);
        if (index < 0) {
            player.sendMessage("This Waystone is no longer available");
            return;
        }

        try {
            if (!plugin.getDatabaseManager().updateWaystone(idToUpdate.toString(), name, description, icon.name())){
                player.sendMessage(ChatColor.RED + "Could not update Waystone " + targetWaystone.getId());
                return;
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not update Waystone", ex);
            player.sendMessage("Unable to update your Waystone due to database error");
            return;
        }

        waystones.set(index, waystone);
        player.sendMessage(plugin.getConfig().getString("messages.edit", "You have edited a Waystone"));
    }

    private boolean isReplaceable(Block block) {
        if (block.getBlockData() instanceof Snow snow) {
            return snow.getLayers() == 1;
        }
        return Tag.REPLACEABLE.isTagged(block.getType());
    }

    private int findCustomWaystoneSlot(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() != Material.LODESTONE) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta != null && Boolean.TRUE.equals(
                    meta.getPersistentDataContainer().get(isWaystoneKey, PersistentDataType.BOOLEAN))) {
                return slot;
            }
        }
        return -1;
    }

    private static final class PendingWaystone {
        private final Location location;
        private final UUID editTargetId;
        private Inventory pickerInventory;

        private PendingWaystone(Location location, UUID editTargetId) {
            this.location = location;
            this.editTargetId = editTargetId;
        }
    }
}
