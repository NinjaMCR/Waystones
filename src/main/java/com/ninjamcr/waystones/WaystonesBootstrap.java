package com.ninjamcr.waystones;

import com.ninjamcr.waystones.commands.WaystonesCommand;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;

public final class WaystonesBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        // Resolve the plugin when a player runs the command, after onEnable initializes the handler.
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(WaystonesCommand.NAME, "Run a Waystones command.",
                        (source, args) -> JavaPlugin.getPlugin(Waystones.class)
                                .executeWaystonesCommand(source.getSender(), args)));

        context.getLifecycleManager().registerEventHandler(
                LifecycleEvents.DATAPACK_DISCOVERY,
                event -> {
                    URL resource = getClass().getResource("/waystones_datapack");
                    if (resource == null) {
                        throw new IllegalStateException( "Missing waystones_datapack resources in Waystones JAR");
                    }
                    try {
                        event.registrar().discoverPack(resource.toURI(), "provided", options -> options.autoEnableOnServerStart(true));
                    } catch (IOException | URISyntaxException e) {
                        throw new IllegalStateException(
                                "Could not register the bundled Waystones datapack", e);
                    }
                }
        );
    }
}
