package com.plugins.eventstart;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class EventStartPlugin extends JavaPlugin implements Listener {

    private boolean pvpEnabled = true;
    private boolean timerRunning = false;
    private BukkitTask countdownTask;
    private BossBar bossBar;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("EventStart aktiviert.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("endeventstart")) {
            if (!sender.hasPermission("eventstart.use")) {
                sender.sendMessage(Component.text("Du hast keine Berechtigung.", NamedTextColor.RED));
                return true;
            }
            if (timerRunning) {
                sender.sendMessage(Component.text("Der Timer läuft bereits!", NamedTextColor.RED));
                return true;
            }
            World endWorld = getEndWorld();
            if (endWorld == null) {
                sender.sendMessage(Component.text("Kein End-World gefunden!", NamedTextColor.RED));
                return true;
            }
            startCountdown(endWorld);
            return true;
        }

        if (command.getName().equalsIgnoreCase("kitedit")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Nur Spieler können diesen Befehl nutzen.");
                return true;
            }
            if (!player.hasPermission("eventstart.kitedit")) {
                player.sendMessage(Component.text("Du hast keine Berechtigung.", NamedTextColor.RED));
                return true;
            }
            openKitEditor(player);
            return true;
        }

        return false;
    }

    private void startCountdown(World endWorld) {
        timerRunning = true;
        pvpEnabled = false;

        bossBar = Bukkit.createBossBar("⚔  Das Event startet in 10 Sekunden!  ⚔", BarColor.YELLOW, BarStyle.SOLID);
        bossBar.setProgress(1.0);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("  Das Event startet in 10 Sekunden!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text("  PvP ist deaktiviert!", NamedTextColor.RED));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.YELLOW));

        Bukkit.getOnlinePlayers().forEach(p ->
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.8f));

        final int[] secondsLeft = {10};

        countdownTask = getServer().getScheduler().runTaskTimer(this, () -> {
            if (secondsLeft[0] > 0) {
                int s = secondsLeft[0];
                boolean isLast3 = s <= 3;

                bossBar.setProgress(s / 10.0);
                if (isLast3) {
                    bossBar.setColor(BarColor.RED);
                    bossBar.setTitle("⚔  Noch " + s + " Sekunde" + (s == 1 ? "" : "n") + "!  ⚔");
                } else {
                    bossBar.setColor(BarColor.YELLOW);
                    bossBar.setTitle("⚔  Das Event startet in " + s + " Sekunden!  ⚔");
                }

                Title title = Title.title(
                    Component.text(String.valueOf(s))
                        .color(isLast3 ? NamedTextColor.RED : NamedTextColor.YELLOW)
                        .decoration(TextDecoration.BOLD, true),
                    Component.text("Event startet gleich — PvP ist aus").color(NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(50), Duration.ofMillis(900), Duration.ofMillis(50))
                );

                Component actionBar = isLast3
                    ? Component.text("⚠  PvP startet in " + s + "s!  ⚠").color(NamedTextColor.RED).decoration(TextDecoration.BOLD, true)
                    : Component.text("⚔  PvP startet in " + s + "s  ⚔").color(NamedTextColor.YELLOW);

                float pitch = isLast3 ? 1.4f + (3 - s) * 0.3f : 0.8f + (10 - s) * 0.04f;
                float volume = isLast3 ? 1.5f : 1.0f;

                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.showTitle(title);
                    p.sendActionBar(actionBar);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, volume, pitch);
                }

                secondsLeft[0]--;
            } else {
                countdownTask.cancel();
                timerRunning = false;
                pvpEnabled = true;

                bossBar.removeAll();
                bossBar = null;

                giveKitToAll();
                spawnDragon(endWorld);
                spawnEndCrystals(endWorld);

                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));
                Bukkit.broadcast(Component.text("  Das Event hat begonnen!", NamedTextColor.GREEN));
                Bukkit.broadcast(Component.text("  Der Ender-Drache wurde beschworen!", NamedTextColor.DARK_PURPLE));
                Bukkit.broadcast(Component.text("  PvP ist jetzt aktiv!", NamedTextColor.RED));
                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GREEN));

                Title startTitle = Title.title(
                    Component.text("START!").color(NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true),
                    Component.text("PvP ist aktiv — Tötet den Drachen!").color(NamedTextColor.RED),
                    Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(800))
                );

                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.showTitle(startTitle);
                    p.sendActionBar(Component.empty());
                    p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                }
            }
        }, 20L, 20L);
    }

    private void spawnDragon(World world) {
        // Remove stale dragons before spawning
        world.getEntitiesByClass(EnderDragon.class).forEach(Entity::remove);

        world.spawnEntity(
            world.getSpawnLocation().toVector().setY(128).toLocation(world),
            EntityType.ENDER_DRAGON
        );
        getLogger().info("Ender-Drache beschworen.");
    }

    private void spawnEndCrystals(World world) {
        int count = 0;
        // The 10 pillars sit on a ring roughly 38-50 blocks from the center.
        // Try each of the 10 standard angles and scan radially for the bedrock top.
        for (int i = 0; i < 10; i++) {
            double angle = Math.toRadians(i * 36.0);
            boolean placed = false;
            for (int r = 38; r <= 50 && !placed; r++) {
                int px = (int) Math.round(Math.cos(angle) * r);
                int pz = (int) Math.round(Math.sin(angle) * r);
                // Walk down from y=120 to find the bedrock cap of the pillar
                for (int y = 120; y >= 44; y--) {
                    Block block = world.getBlockAt(px, y, pz);
                    if (block.getType() == Material.BEDROCK) {
                        // Kill any crystal already sitting here
                        block.getLocation().add(0.5, 1, 0.5).getNearbyEntitiesByType(EnderCrystal.class, 1.0)
                            .forEach(Entity::remove);

                        EnderCrystal crystal = (EnderCrystal) world.spawnEntity(
                            block.getLocation().add(0.5, 1, 0.5), EntityType.ENDER_CRYSTAL);
                        crystal.setShowingBottom(true);
                        placed = true;
                        count++;
                        break;
                    }
                }
            }
        }
        getLogger().info("End-Kristalle gespawnt: " + count);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (bossBar != null) bossBar.addPlayer(event.getPlayer());
    }

    private void giveKitToAll() {
        List<ItemStack> items = loadKit();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.getInventory().clear();
            for (ItemStack item : items) {
                if (!equipArmor(player.getInventory(), item.clone())) {
                    player.getInventory().addItem(item.clone());
                }
            }
            if (!items.isEmpty()) {
                player.sendMessage(Component.text("Du hast dein Event-Kit erhalten!", NamedTextColor.GREEN));
            }
        }
    }

    // Returns true when the item was placed into an armor slot.
    private boolean equipArmor(PlayerInventory inv, ItemStack item) {
        String name = item.getType().name();
        if (name.endsWith("_HELMET") || name.equals("CARVED_PUMPKIN") || name.equals("PLAYER_HEAD")) {
            if (inv.getHelmet() == null) { inv.setHelmet(item); return true; }
        } else if (name.endsWith("_CHESTPLATE") || name.equals("ELYTRA")) {
            if (inv.getChestplate() == null) { inv.setChestplate(item); return true; }
        } else if (name.endsWith("_LEGGINGS")) {
            if (inv.getLeggings() == null) { inv.setLeggings(item); return true; }
        } else if (name.endsWith("_BOOTS")) {
            if (inv.getBoots() == null) { inv.setBoots(item); return true; }
        }
        return false;
    }

    private void openKitEditor(Player player) {
        Inventory inv = Bukkit.createInventory(new KitEditorHolder(), 54, "Kit bearbeiten");

        List<ItemStack> existingKit = loadKit();
        for (int i = 0; i < existingKit.size() && i < 54; i++) {
            inv.setItem(i, existingKit.get(i));
        }

        player.openInventory(inv);
        player.sendMessage(Component.text("Lege Items und Rüstung ins Inventar. Beim Schließen wird das Kit gespeichert.", NamedTextColor.YELLOW));
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof KitEditorHolder)) return;

        saveKit(event.getInventory().getContents());
        event.getPlayer().sendMessage(Component.text("Kit wurde erfolgreich gespeichert!", NamedTextColor.GREEN));
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (pvpEnabled) return;

        if (event.getDamager() instanceof Player && event.getEntity() instanceof Player) {
            event.setCancelled(true);
            ((Player) event.getDamager()).sendMessage(
                Component.text("PvP ist während des Countdowns deaktiviert!", NamedTextColor.RED));
        }
    }

    private World getEndWorld() {
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() == World.Environment.THE_END) return world;
        }
        return null;
    }

    private List<ItemStack> loadKit() {
        List<ItemStack> items = new ArrayList<>();
        ConfigurationSection section = getConfig().getConfigurationSection("kit");
        if (section == null) return items;

        for (String key : section.getKeys(false)) {
            ItemStack item = section.getItemStack(key);
            if (item != null) items.add(item);
        }
        return items;
    }

    private void saveKit(ItemStack[] contents) {
        getConfig().set("kit", null);
        int index = 0;
        for (ItemStack item : contents) {
            if (item != null) {
                getConfig().set("kit." + index, item);
                index++;
            }
        }
        saveConfig();
    }
}
