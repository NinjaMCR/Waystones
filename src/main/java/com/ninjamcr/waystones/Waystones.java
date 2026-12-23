package com.ninjamcr.waystones;

import com.ninjamcr.waystones.commands.WaystonesCommand;
import com.ninjamcr.waystones.creation.WaystoneCreation;
import com.ninjamcr.waystones.database.DatabaseManager;
import com.ninjamcr.waystones.listeners.BlockListener;
import com.ninjamcr.waystones.listeners.InventoryListener;
import com.ninjamcr.waystones.listeners.PlayerListener;
import com.ninjamcr.waystones.models.Waystone;
import com.ninjamcr.waystones.utils.DatapackLoader;
import com.ninjamcr.waystones.utils.UpdateChecker;
import com.ninjamcr.waystones.utils.WaystoneRecipeManager;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Waystones extends JavaPlugin {
    private DatabaseManager databaseManager;
    private WaystoneRecipeManager recipeManager;
    private WaystonesCommand waystonesCommand;
    private WaystoneCreation waystoneCreation;
    public List<Waystone> waystones = new ArrayList<>();

    @Override
    public void onLoad() {
        // On Paper/Purpur the paper-plugin.yml bootstrapper registers the datapack directly from the jar.
        // Spigot requires a lot more work to copy the datapack into the world
        if (!isPaperServer()) {
            DatapackLoader.installSpigotDatapack(this);
        }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();

        if (getDescription().getVersion().contains("beta")) {
            getLogger().warning("WARNING: You are using a beta version which may be unstable");
        } else {
            UpdateChecker updateChecker = new UpdateChecker(this);
            updateChecker.CheckForUpdates();
        }

        databaseManager = new DatabaseManager(this);
        databaseManager.initialize();
        waystones.addAll(databaseManager.loadWaystones());
        waystoneCreation = new WaystoneCreation(this, waystones);

        BlockListener blockListener = new BlockListener(this, waystoneCreation);
        InventoryListener inventoryListener = new InventoryListener(this);
        PlayerListener playerListener = new PlayerListener(this);

        recipeManager = new WaystoneRecipeManager(this);
        waystonesCommand = new WaystonesCommand(recipeManager, waystones, this, waystoneCreation);

        recipeManager.registerIfMissing();
        recipeManager.startRestoreCheck();

        PluginManager pluginManager = getServer().getPluginManager();
        SetupPermissions(pluginManager);

        pluginManager.registerEvents(blockListener, this);
        pluginManager.registerEvents(inventoryListener, this);
        pluginManager.registerEvents(playerListener, this);
        pluginManager.registerEvents(waystonesCommand, this);

        if (!isPaperServer()) {
            Objects.requireNonNull(getCommand(WaystonesCommand.NAME), "Missing waystones command in plugin.yml")
                    .setExecutor((sender, command, label, args) -> {
                        executeWaystonesCommand(sender, args);
                        return true;
                    });
            DatapackLoader.activateSpigotDatapack(this);
        } else {
            getLogger().info("Paper datapack is provided by the bootstrapper (waystones/provided).");
        }
        getLogger().info("Waystone Plugin successfully loaded!");
    }

    private static void SetupPermissions(PluginManager pluginManager) {
        if (pluginManager.getPermission(WaystonesCommand.GIVE_PERMISSION) == null) {
            pluginManager.addPermission(new Permission(WaystonesCommand.GIVE_PERMISSION,
                    "Allows a player to give themselves a Waystone.", PermissionDefault.OP));
        }
        if (pluginManager.getPermission(WaystonesCommand.EDIT_PERMISSION) == null) {
            pluginManager.addPermission(new Permission(WaystonesCommand.EDIT_PERMISSION,
                    "Allows a player to edit a Waystone.", PermissionDefault.OP));
        }
        if (pluginManager.getPermission(WaystonesCommand.REMOVE_PERMISSION) == null) {
            pluginManager.addPermission(new Permission(WaystonesCommand.REMOVE_PERMISSION,
                    "Allows a player to remove a Waystone.", PermissionDefault.OP));
        }
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    void executeWaystonesCommand(CommandSender sender, String[] args) {
        waystonesCommand.execute(sender, args);
    }

    public void registerWaystoneRecipe() {
        if (recipeManager == null) {
            recipeManager = new WaystoneRecipeManager(this);
        }
        recipeManager.registerIfMissing();
    }

    public static boolean isPaperServer() {
        try {
            Class.forName("io.papermc.paper.plugin.bootstrap.PluginBootstrap", false, DatapackLoader.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }
}
