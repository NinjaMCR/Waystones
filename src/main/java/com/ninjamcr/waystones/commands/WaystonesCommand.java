package com.ninjamcr.waystones.commands;

import com.ninjamcr.waystones.utils.WaystoneRecipeManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class WaystonesCommand {
    public static final String NAME = "waystones";
    public static final String GIVE_PERMISSION = "waystones.give";
    private final WaystoneRecipeManager recipeManager;

    public WaystonesCommand(WaystoneRecipeManager recipeManager) {
        this.recipeManager = recipeManager;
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

        if (args.length != 1) {
            player.sendMessage("Usage: /" + NAME + " give");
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
            case give -> giveWaystone(player);
            case remove, edit -> player.sendMessage("This subcommand is not implemented yet.");
        }
    }

    private void giveWaystone(Player player) {
        if (!player.hasPermission(GIVE_PERMISSION)) {
            player.sendMessage("You do not have permission to give yourself a Waystone.");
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
}
