package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.Waystones;
import com.ninjamcr.waystones.models.Waystone;
import com.ninjamcr.waystones.utils.WaystoneRecipeManager;
import org.bukkit.*;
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

public final class WaystonesCommand implements Listener {
    public static final String NAME = "waystones";
    public static final String GIVE_PERMISSION = "waystones.give";
    public static final String EDIT_PERMISSION = "waystones.edit";
    private final WaystoneRecipeManager recipeManager;
    private final List<Waystone> waystones;
    private final Waystones plugin;

    public WaystonesCommand(WaystoneRecipeManager recipeManager, List<Waystone> waystones, Waystones plugin) {
        this.recipeManager = recipeManager;
        this.waystones = waystones;
        this.plugin = plugin;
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
            case remove -> player.sendMessage("This subcommand is not implemented yet.");
        }
    }

    private void editWaystone(Player player, String[] args) {
        if (!player.hasPermission(EDIT_PERMISSION)) {
            player.sendMessage("You do not have permission to edit a Waystone.");
            return;
        }

        if (args.length == 1) {
            ArrayList<Waystone> scopedWaystones = new ArrayList<>();
            Location location = player.getLocation();
            for (Waystone waystone : waystones) {
                World world = waystone.getLocation().getWorld();
                if (world == null) {
                    player.sendMessage(ChatColor.RED + "World not found.");
                    continue;
                }

                if (world.equals(location.getWorld())) {
                    scopedWaystones.add(waystone);
                }
            }

            if (scopedWaystones.isEmpty()) {
                player.sendMessage("No waystones found in world.");
                return;
            }

            Waystone nearestWaystone = null;
            double nearestDistance = Double.POSITIVE_INFINITY;
            for (Waystone waystone : scopedWaystones) {
                double distance = waystone.getLocation().distanceSquared(location);
                if (distance < nearestDistance) {
                    nearestWaystone = waystone;
                    nearestDistance = distance;
                }
            }

            if (nearestWaystone == null) {
                player.sendMessage("No waystones found in world.");
            }
            else {
                player.sendMessage("The UUID of the closest waystone is: " + nearestWaystone.getId());
            }
        }
        if (args.length > 1) {
            // Build the waystone name from the user input args
            String[] waystoneNameArray = Arrays.copyOfRange(args, 1, args.length);
            String waystoneName = String.join(" ", waystoneNameArray).trim();
            ArrayList<Waystone> matchedWaystones = new ArrayList<>();

            for (Waystone waystone : waystones) {
                if (waystoneName.equalsIgnoreCase(waystone.getName())) {
                    matchedWaystones.add(waystone);
                }
            }

            if (matchedWaystones.isEmpty()) {
                player.sendMessage("There is no waystone with that name. Make sure that you have typed the name in correctly.");
                return;
            }
            player.sendMessage("Found " + matchedWaystones.size() + " waystones.");

            if (matchedWaystones.size() == 1) {
                player.sendMessage("Found one waystone " + matchedWaystones.getFirst().getId());
            } else {
                openWaystoneEditMenu(player, matchedWaystones, 0);
            }
        }
    }

    private void openWaystoneEditMenu(Player player, List<Waystone> matchedWaystones, int page) {
        WaystoneEditMenuHolder inventory = new WaystoneEditMenuHolder(plugin.getConfig().getString("edit-waystone-title", "Select a Waystone to edit"), matchedWaystones);
        Inventory gui = inventory.getInventory();
        int waystonesPerPage = 18;

        // Calculate which waystones to display
        int start = page * waystonesPerPage;
        int end = Math.min(start + waystonesPerPage, matchedWaystones.size());

        int slot = 0;
        for (int i = start; i < end; i++) {
            Waystone waystone = matchedWaystones.get(i);
            Location loc = waystone.getLocation();

            ItemStack editSelector = new ItemStack(waystone.getIcon().getMaterial());
            ItemMeta editSelectorMeta = editSelector.getItemMeta();

            // Add teleporter item to gui
            if (editSelectorMeta != null) {
                editSelectorMeta.setDisplayName("§b" + waystone.getName());

                List<String> waystoneLore = new ArrayList<>();
                waystoneLore.add("");
                waystoneLore.add("§6" + waystone.getDescription());
                waystoneLore.add("§6Coords: " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
                World world = loc.getWorld();
                if (world == null) {
                    player.sendMessage(ChatColor.RED + "World not found.");
                    return;
                }
                waystoneLore.add("§6World: " + world.getName());
                editSelectorMeta.setLore(waystoneLore);

                NamespacedKey idKey = new NamespacedKey(plugin, "edit_selector_id");
                editSelectorMeta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, waystone.getId().toString());

                editSelector.setItemMeta(editSelectorMeta);
            }
            gui.setItem(slot++, editSelector);
        }

        // Previous page selection
        if (page > 0) {
            ItemStack previous = new ItemStack(Material.ARROW);
            ItemMeta previousMeta = previous.getItemMeta();

            if (previousMeta != null) {
                previousMeta.setDisplayName("§ePrevious Page");
                NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_edit_gui_action");
                NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_edit_gui_page");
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
                NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_edit_gui_action");
                NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_edit_gui_page");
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

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof WaystoneEditMenuHolder holder)) {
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

        if (meta != null) {
            NamespacedKey idKey = new NamespacedKey(plugin, "edit_selector_id");

            NamespacedKey actionKey = new NamespacedKey(plugin, "waystone_edit_gui_action");

            // Navigation button
            String action = meta.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);

            if (action != null) {
                // Next / previous page
                if (action.equals("next") || action.equals("previous")) {

                    NamespacedKey pageKey = new NamespacedKey(plugin, "waystone_edit_gui_page");

                    Integer page = meta.getPersistentDataContainer().get(pageKey, PersistentDataType.INTEGER);

                    if (page != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!player.isOnline()
                                    || player.getOpenInventory().getTopInventory().getHolder() != holder) {
                                return;
                            }

                            openWaystoneEditMenu(player, holder.getWaystones(), page);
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
                            || player.getOpenInventory().getTopInventory().getHolder() != holder) {
                        return;
                    }

                    boolean found = false;

                    for (Waystone waystone : waystones) {
                        if (waystoneToEditID.equals(waystone.getId())) {
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        player.sendMessage(ChatColor.RED + "The Waystone you have selected has been removed.");
                        return;
                    }

                    player.sendMessage("You have selected a Waystone to be edited! " + waystoneToEditID);
                    player.closeInventory();
                });
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof WaystoneEditMenuHolder) {
            event.setCancelled(true);
        }
    }
}
