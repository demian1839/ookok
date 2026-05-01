package com.plugins.dragonegg;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class DragonEggPlugin extends JavaPlugin implements Listener {

    private static final TextColor PURPLE = TextColor.color(0xAA00AA);

    private boolean endLocked = false;
    private boolean contestActive = false;
    private BukkitTask glowTask;
    private BukkitTask timerTask;
    private int timeLeft = 300;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("DragonEggContest aktiviert.");
    }

    @Override
    public void onDisable() {
        if (glowTask != null) glowTask.cancel();
        if (timerTask != null) timerTask.cancel();
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon)) return;
        if (contestActive) return;

        World endWorld = event.getEntity().getWorld();

        // Remove the vanilla dragon egg block before it appears (1 tick delay)
        getServer().getScheduler().runTaskLater(this, () -> removeVanillaEgg(endWorld), 1L);

        // Give the egg to a random living player
        giveEggToRandomPlayer();

        // Title for everyone
        Title title = Title.title(
            Component.text("Ab jetzt geht's um das Drachen Ei")
                .color(PURPLE)
                .decoration(TextDecoration.BOLD, true),
            Component.text("Das End Portal ist gesperrt — 5 Minuten!").color(NamedTextColor.GRAY),
            Title.Times.times(Duration.ofSeconds(1), Duration.ofSeconds(6), Duration.ofSeconds(2))
        );
        Bukkit.getOnlinePlayers().forEach(p -> p.showTitle(title));

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", PURPLE));
        Bukkit.broadcast(Component.text("  Der Ender-Drache ist tot!", PURPLE).decoration(TextDecoration.BOLD, true));
        Bukkit.broadcast(Component.text("  Ab jetzt geht's um das Drachen Ei!", PURPLE));
        Bukkit.broadcast(Component.text("  Der Spieler mit dem Ei leuchtet!", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("  Wer das Ei nach 5 Minuten hat, gewinnt!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", PURPLE));

        endLocked = true;
        contestActive = true;
        timeLeft = 300;

        startGlowTask();
        startContestTimer();
    }

    private void removeVanillaEgg(World world) {
        // The dragon egg block spawns on top of the central bedrock fountain (~0, 63, 0)
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 55; y <= 75; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType() == Material.DRAGON_EGG) {
                        block.setType(Material.AIR);
                    }
                }
            }
        }
    }

    private void giveEggToRandomPlayer() {
        List<Player> living = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isDead()) living.add(p);
        }
        if (living.isEmpty()) return;

        Player chosen = living.get(ThreadLocalRandom.current().nextInt(living.size()));
        ItemStack egg = new ItemStack(Material.DRAGON_EGG);

        // If inventory is full, drop the egg at their feet
        if (!chosen.getInventory().addItem(egg).isEmpty()) {
            chosen.getWorld().dropItemNaturally(chosen.getLocation(), egg);
        }

        chosen.sendMessage(Component.text("Du hast das Drachen Ei erhalten! Beschütze es!", PURPLE).decoration(TextDecoration.BOLD, true));
        Bukkit.broadcast(Component.text("  " + chosen.getName() + " hat das Drachen Ei!", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
    }

    @EventHandler
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (!endLocked) return;
        if (event.getPlayer().getWorld().getEnvironment() != World.Environment.THE_END) return;

        event.setCancelled(true);
        event.getPlayer().sendMessage(
            Component.text("Das End Portal ist gesperrt! Halte das Drachen Ei!", NamedTextColor.RED)
        );
    }

    private void startGlowTask() {
        glowTask = getServer().getScheduler().runTaskTimer(this, () -> {
            if (!contestActive) {
                glowTask.cancel();
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                boolean hasEgg = player.getInventory().contains(Material.DRAGON_EGG);
                if (hasEgg) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false));
                } else {
                    player.removePotionEffect(PotionEffectType.GLOWING);
                }
            }
        }, 20L, 20L);
    }

    private void startContestTimer() {
        timerTask = getServer().getScheduler().runTaskTimer(this, () -> {
            timeLeft--;

            if (timeLeft == 240 || timeLeft == 180 || timeLeft == 120 || timeLeft == 60 || timeLeft == 30) {
                String time = timeLeft / 60 + " Minute" + (timeLeft / 60 > 1 ? "n" : "");
                Bukkit.broadcast(Component.text("Noch " + time + " bis zum Ende des Contests!", PURPLE));
            } else if (timeLeft <= 10 && timeLeft > 0) {
                Bukkit.broadcast(Component.text("Noch " + timeLeft + " Sekunde" + (timeLeft != 1 ? "n" : "") + "!", NamedTextColor.RED));
            }

            if (timeLeft <= 0) {
                timerTask.cancel();
                endContest();
            }
        }, 20L, 20L);
    }

    private void endContest() {
        contestActive = false;
        endLocked = false;

        if (glowTask != null) glowTask.cancel();
        Bukkit.getOnlinePlayers().forEach(p -> p.removePotionEffect(PotionEffectType.GLOWING));

        Player winner = null;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getInventory().contains(Material.DRAGON_EGG)) {
                winner = player;
                break;
            }
        }

        final Player finalWinner = winner;

        if (finalWinner != null) {
            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
            Bukkit.broadcast(Component.text("  " + finalWinner.getName() + " hat das Drachen Ei gewonnen!", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));

            Title winTitle = Title.title(
                Component.text(finalWinner.getName() + " gewinnt!").color(NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true),
                Component.text("Das Drachen Ei gehört dir!").color(NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofSeconds(1), Duration.ofSeconds(5), Duration.ofSeconds(2))
            );
            Bukkit.getOnlinePlayers().forEach(p -> p.showTitle(winTitle));
        } else {
            Bukkit.broadcast(Component.text("Niemand hatte das Drachen Ei — kein Gewinner!", NamedTextColor.RED));
        }

        // Kick everyone except the winner after 5 seconds so they can see the title
        getServer().getScheduler().runTaskLater(this, () -> {
            String kickMsg = finalWinner != null
                ? "Das Event ist vorbei. Gewinner: " + finalWinner.getName() + "!"
                : "Das Event ist vorbei. Kein Gewinner!";

            for (Player player : Bukkit.getOnlinePlayers()) {
                if (finalWinner == null || !player.getUniqueId().equals(finalWinner.getUniqueId())) {
                    player.kick(Component.text(kickMsg).color(NamedTextColor.GOLD));
                }
            }
        }, 100L);
    }
}
