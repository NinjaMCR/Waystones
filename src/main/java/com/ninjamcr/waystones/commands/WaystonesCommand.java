package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.Waystones;
import com.ninjamcr.waystones.creation.WaystoneCreation;
import com.ninjamcr.waystones.models.Waystone;
import com.ninjamcr.waystones.utils.BlockUtils;
import com.ninjamcr.waystones.utils.WaystoneRecipeManager;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.logging.Level;

public final class WaystonesCommand implements Listener {
    public static final String NAME = "waystones";
    public static final String GIVE_PERMISSION = "waystones.give";
    public static final String EDIT_PERMISSION = "waystones.edit";
    public static final String REMOVE_PERMISSION = "waystones.remove";
    private final WaystoneRecipeManager recipeManager;
    private final List<Waystone> waystones;
    private final Waystones plugin;
    private final WaystoneCreation waystoneCreation;

    public WaystonesCommand(WaystoneRecipeManager recipeManager, List<Waystone> waystones, Waystones plugin, WaystoneCreation waystoneCreation) {
        this.recipeManager = recipeManager;
        this.waystones = waystones;
        this.plugin = plugin;
        this.waystoneCreation = waystoneCreation;
    }

    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /" + NAME + ".");
            return;
        }

        if (args.length == 0) {
            player.sendMessage("Hello from Waystones!");
            return;
        }

        Commands command;
        try {
            command = Commands.valueOf(args[0].toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            player.sendMessage("Invalid command.");
            return;
        }

        switch (command) {
            case give -> giveWaystone(player, args);
            case edit -> editWaystone(player, args);
            case remove -> removeWaystone(player, args);
        }
    }

    private void removeWaystone(Player player, String[] args) {
        if (!player.hasPermission(REMOVE_PERMISSION)) {
            player.sendMessage("You do not have permission to remove a Waystone.");
            return;
        }

        if (args.length == 1) {
            Waystone nearestWaystone = findNearestWaystone(player);

            if (nearestWaystone == null) {
                player.sendMessage("No waystones found in world.");
            } else {
                openRemoveConfirmationMenu(player, nearestWaystone);
            }
        }
        if (args.length > 1) {
            List<Waystone> matchedWaystones = getWaystonesByNameArgs(player, args);
            if (matchedWaystones.isEmpty()) {
                player.sendMessage("There is no waystone with that name. Make sure that you have typed the name in correctly.");
                return;
            }

            if (matchedWaystones.size() == 1) {
                openRemoveConfirmationMenu(player, matchedWaystones.getFirst());
            } else {
                openWaystoneSelectionMenu(player, matchedWaystones, 0, Commands.remove);
            }
        }
    }

    private void editWaystone(Player player, String[] args) {
        if (!player.hasPermission(EDIT_PERMISSION)) {
            player.sendMessage("You do not have permission to edit a Waystone.");
            return;
        }

        if (args.length == 1) {
            Waystone nearestWaystone = findNearestWaystone(player);

            if (nearestWaystone == null) {
                player.sendMessage("No waystones found in world.");
            }
            else {
                waystoneCreation.openWaystoneEditDialog(player, nearestWaystone.getId());
            }
        }
        if (args.length > 1) {
            List<Waystone> matchedWaystones = getWaystonesByNameArgs(player, args);
            if (matchedWaystones.isEmpty()) {
                player.sendMessage("There is no waystone with that name. Make sure that you have typed the name in correctly.");
                return;
            }

            if (matchedWaystones.size() == 1) {
                UUID matchedId = matchedWaystones.getFirst().getId();
                waystoneCreation.openWaystoneEditDialog(player, matchedId);
            } else {
                openWaystoneSelectionMenu(player, matchedWaystones, 0, Commands.edit);
            }
        }
    }

    private void openRemoveConfirmationMenu(Player player, Waystone targetWaystone) {
        if (!player.hasPermission(REMOVE_PERMISSION)) {
            player.sendMessage("You do not have permission to remove a Waystone.");
            return;
        }

        WaystoneRemovalConfirmationHolder holder = new WaystoneRemovalConfirmationHolder(plugin.getConfig().getString("removal-confirmation-title", "Are you sure?"), targetWaystone.getId());
        Inventory gui = holder.getInventory();
        ItemStack selector = createGuiWaystone(targetWaystone);
        if (selector == null) {
            player.sendMessage("Waystone is unavailable.");
            return;
        }

        ItemStack confirmItem = new ItemStack(Material.LIME_CONCRETE);
        ItemMeta confirmMeta = confirmItem.getItemMeta();
        if (confirmMeta == null) { return; }
        confirmMeta.setDisplayName(ChatColor.GREEN + "Confirm removal of Waystone " + targetWaystone.getName());

        NamespacedKey removalConfirmationKey = new NamespacedKey(plugin, "removal-confirmation");
        confirmMeta.getPersistentDataContainer().set(removalConfirmationKey, PersistentDataType.STRING, targetWaystone.getId().toString());
        confirmItem.setItemMeta(confirmMeta);

        ItemStack cancelItem = new ItemStack(Material.RED_CONCRETE);
        ItemMeta cancelMeta = cancelItem.getItemMeta();
        if (cancelMeta == null) { return; }
        cancelMeta.setDisplayName(ChatColor.GREEN + "Cancel removal of Waystone " + targetWaystone.getName());

        NamespacedKey removalCancellationKey = new NamespacedKey(plugin, "removal-cancellation");
        cancelMeta.getPersistentDataContainer().set(removalCancellationKey, PersistentDataType.BOOLEAN, false);
        cancelItem.setItemMeta(cancelMeta);

        gui.setItem(3, confirmItem);
        gui.setItem(4, selector);
        gui.setItem(5, cancelItem);
        player.openInventory(gui);
    }

    private void openWaystoneSelectionMenu(Player player, List<Waystone> matchedWaystones, int page, Commands operation) {
        WaystoneSelectionMenuHolder inventory = new WaystoneSelectionMenuHolder(plugin.getConfig().getString("command-selection-waystone-title", "Select a Waystone"), matchedWaystones, operation);
        Inventory gui = inventory.getInventory();
        int waystonesPerPage = 18;

        // Calculate which waystones to display
        int start = page * waystonesPerPage;
        int end = Math.min(start + waystonesPerPage, matchedWaystones.size());

        int slot = 0;
        for (int i = start; i < end; i++) {
            Waystone waystone = matchedWaystones.get(i);
            ItemStack selector = createGuiWaystone(waystone);

            gui.setItem(slot++, selector);
        }

        // Previous page selection
        if (page > 0) {
            ItemStack previous = new ItemStack(Material.ARROW);
            ItemMeta previousMeta = previous.getItemMeta();

            if (previousMeta != null) {
                previousMeta.setDisplayName("§ePrevious Page");
                NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_command_selection_gui_action");
                NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_command_selection_gui_page");
                previousMeta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "previous");
                previousMeta.getPersistentDataContainer().set(pageKey, PersistentDataType.INTEGER, page - 1);
                previous.setItemMeta(previousMeta);
            }
            gui.setItem(18, previous);
        }

        // Next page selection
        if (end < matchedWaystones.size()) {
            ItemStack next = new ItemStack(Material.ARROW);
            ItemMeta nextMeta = next.getItemMeta();

            if (nextMeta != null) {
                nextMeta.setDisplayName("§eNext Page");
                NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_command_selection_gui_action");
                NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_command_selection_gui_page");
                nextMeta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "next");
                nextMeta.getPersistentDataContainer().set(pageKey, PersistentDataType.INTEGER, page + 1);
                next.setItemMeta(nextMeta);
            }
            gui.setItem(26, next);
        }

        player.openInventory(gui);
    }

    private void giveWaystone(Player player, String[] args) {
        if (!player.hasPermission(GIVE_PERMISSION)) {
            player.sendMessage("You do not have permission to give yourself a Waystone.");
            return;
        }

        if (args.length != 1) {
            player.sendMessage("Usage: /" + NAME + " give");
            return;
        }

        ItemStack waystone = recipeManager.getWaystoneItem();
        if (waystone == null) {
            player.sendMessage("Could not create a Waystone item.");
            return;
        }

        if (!player.getInventory().addItem(waystone).isEmpty()) {
            player.sendMessage("Your inventory is full. Make room for a Waystone and try again.");
            return;
        }

        player.sendMessage("You received a Waystone!");
    }

    private ItemStack createGuiWaystone(Waystone waystone) {
        ItemStack selector = new ItemStack(waystone.getIcon().getMaterial());
        ItemMeta selectorMeta = selector.getItemMeta();
        if (selectorMeta == null) { return null; }

        selectorMeta.setDisplayName("§b" + waystone.getName());
        Location loc = waystone.getLocation();
        if (!loc.isWorldLoaded()){
            return null;
        }

        List<String> waystoneLore = new ArrayList<>();
        waystoneLore.add("");
        waystoneLore.add("§6" + waystone.getDescription());
        waystoneLore.add("§6Coords: " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
        World world = loc.getWorld();
        if (world == null) {
            return null;
        }
        waystoneLore.add("§6World: " + world.getName());
        selectorMeta.setLore(waystoneLore);

        // Add teleporter item to gui
        NamespacedKey idKey = new NamespacedKey(plugin, "waystone_selector_id");
        selectorMeta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, waystone.getId().toString());

        selector.setItemMeta(selectorMeta);
        return selector;
    }

    private List<Waystone> getWaystonesByNameArgs(Player player, String[] args) {
        String[] waystoneNameArray = Arrays.copyOfRange(args, 1, args.length);
        String waystoneName = String.join(" ", waystoneNameArray).trim();
        ArrayList<Waystone> matchedWaystones = new ArrayList<>();

        for (Waystone waystone : waystones) {
            if (waystoneName.equalsIgnoreCase(waystone.getName())) {
                matchedWaystones.add(waystone);
            }
        }

        player.sendMessage("Found " + matchedWaystones.size() + " waystones.");
        return matchedWaystones;
    }

    private Waystone findNearestWaystone(Player player) {
        ArrayList<Waystone> scopedWaystones = new ArrayList<>();
        Location playerLocation = player.getLocation();
        for (Waystone waystone : waystones) {
            Location wsLocation = waystone.getLocation();
            if (!wsLocation.isWorldLoaded()){
                continue;
            }

            World world = wsLocation.getWorld();
            if (world == null) {
                player.sendMessage(ChatColor.RED + "World not found.");
                continue;
            }

            if (world.equals(playerLocation.getWorld())) {
                scopedWaystones.add(waystone);
            }
        }

        if (scopedWaystones.isEmpty()) {
            return null;
        }

        Waystone nearestWaystone = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Waystone waystone : scopedWaystones) {
            double distance = waystone.getLocation().distanceSquared(playerLocation);
            if (distance < nearestDistance) {
                nearestWaystone = waystone;
                nearestDistance = distance;
            }
        }

        return nearestWaystone;
    }

    private void removeConfirmedWaystone(Player player, Waystone waystoneToRemove) {
        Location loc = waystoneToRemove.getLocation();

        if (!loc.isWorldLoaded()) {
            player.sendMessage(ChatColor.RED + "The world of that Waystone is not found.");
            return;
        }

        World world = loc.getWorld();
        Block block = loc.getBlock();
        BlockUtils blockUtils = new BlockUtils(plugin);
        if (block.getType() != Material.LODESTONE) {
            player.sendMessage(ChatColor.RED + "The block at that Waystone's position is no longer a Waystone.");
            return;
        }

        if (!blockUtils.isBlockLocationInList(block.getLocation())) {
            player.sendMessage(ChatColor.RED + "The block at that Waystone's position is not in Waystone list.");
            return;
        }

        try {
            if (!plugin.getDatabaseManager().deleteWaystoneById(waystoneToRemove.getId())) {
                player.sendMessage(ChatColor.RED + "Could not remove Waystone " + waystoneToRemove.getId());
                return;
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not remove Waystone", ex);
            player.sendMessage("Unable to remove your Waystone due to database error");
            return;
        }

        waystones.remove(waystoneToRemove);
        block.setType(Material.AIR);

        plugin.getLogger().info(
                "Waystone '" + waystoneToRemove.getName() + "' at " +
                        world.getName() + " " +
                        loc.getBlockX() + ", " +
                        loc.getBlockY() + ", " +
                        loc.getBlockZ() +
                        " was destroyed and removed from the network."
        );
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof WaystoneSelectionMenuHolder || top.getHolder() instanceof WaystoneRemovalConfirmationHolder)) {
            return;
        }

        event.setCancelled(true);

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= top.getSize()
                || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) return;

        ItemMeta meta = clicked.getItemMeta();

        // Handle all selection menu holder click events
        if (meta != null && top.getHolder() instanceof WaystoneSelectionMenuHolder selectionMenuHolder) {
            NamespacedKey idKey = new NamespacedKey(plugin, "waystone_selector_id");

            NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_command_selection_gui_action");

            // Navigation button
            String action = meta.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);

            if (action != null) {
                // Next / previous page
                if (action.equals("next") || action.equals("previous")) {

                    NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_command_selection_gui_page");

                    Integer page = meta.getPersistentDataContainer().get(pageKey, PersistentDataType.INTEGER);

                    if (page != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!player.isOnline()
                                    || player.getOpenInventory().getTopInventory().getHolder() != selectionMenuHolder) {
                                return;
                            }

                            openWaystoneSelectionMenu(player, selectionMenuHolder.getWaystones(), page, selectionMenuHolder.getOperation());
                        });
                    }
                    return;
                }
            }

            if (meta.getPersistentDataContainer().has(idKey, PersistentDataType.STRING)) {
                String idAsString = meta.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
                if (idAsString == null) { return; }

                UUID waystoneToEditID = UUID.fromString(idAsString);

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()
                            || player.getOpenInventory().getTopInventory().getHolder() != selectionMenuHolder) {
                        return;
                    }

                    boolean found = false;
                    Waystone selectedWaystone = null;

                    for (Waystone waystone : waystones) {
                        if (waystoneToEditID.equals(waystone.getId())) {
                            found = true;
                            selectedWaystone = waystone;
                            break;
                        }
                    }

                    if (!found) {
                        player.sendMessage(ChatColor.RED + "The Waystone you have selected has been removed.");
                        player.closeInventory();
                        return;
                    }

                    switch (selectionMenuHolder.getOperation()) {
                        case edit:
                            player.closeInventory();
                            waystoneCreation.openWaystoneEditDialog(player, waystoneToEditID);
                            break;
                        case remove:
                            player.closeInventory();
                            openRemoveConfirmationMenu(player, selectedWaystone);
                    }

                });
            }
        }

        // Waystone removal click events
        if (meta != null && top.getHolder() instanceof WaystoneRemovalConfirmationHolder waystoneRemovalConfirmationHolder) {
            NamespacedKey removalConfirmationKey = new NamespacedKey(plugin, "removal-confirmation");
            NamespacedKey removalCancellationKey = new NamespacedKey(plugin, "removal-cancellation");
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()
                        || player.getOpenInventory().getTopInventory().getHolder() != waystoneRemovalConfirmationHolder) {
                    return;
                }

                if (meta.getPersistentDataContainer().has(removalConfirmationKey, PersistentDataType.STRING)) {
                    if (!player.hasPermission(REMOVE_PERMISSION)) {
                        player.sendMessage("You do not have permission to remove a Waystone.");
                        return;
                    }

                    UUID idOfTarget = waystoneRemovalConfirmationHolder.getTargetWaystone();
                    Waystone waystoneToRemove = waystoneCreation.getWaystoneFromId(idOfTarget);
                    if (waystoneToRemove == null) {
                        player.sendMessage(ChatColor.RED + "The Waystone you have selected no longer exists.");
                        player.closeInventory();
                        return;
                    }

                    removeConfirmedWaystone(player, waystoneToRemove);
                    player.closeInventory();
                }
                if (meta.getPersistentDataContainer().has(removalCancellationKey, PersistentDataType.BOOLEAN)) {
                    player.sendMessage(ChatColor.GREEN + "Waystone removal has been cancelled.");
                    player.closeInventory();
                }
            });
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof WaystoneSelectionMenuHolder || event.getView().getTopInventory().getHolder() instanceof WaystoneRemovalConfirmationHolder) {
            event.setCancelled(true);
        }
    }
}
