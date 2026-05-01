package com.plugins.autospectator;

import org.bukkit.GameMode;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class AutoSpectatorPlugin extends JavaPlugin implements Listener {

    private final Set<UUID> pendingSpectator = new HashSet<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("AutoSpectator aktiviert.");
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        pendingSpectator.add(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        if (pendingSpectator.remove(event.getPlayer().getUniqueId())) {
            getServer().getScheduler().runTaskLater(this,
                () -> event.getPlayer().setGameMode(GameMode.SPECTATOR), 1L);
        }
    }
}
