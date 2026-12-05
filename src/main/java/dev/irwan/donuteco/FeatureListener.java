package dev.irwan.donuteco;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FeatureListener implements Listener {
    private final DonutEco plugin;
    private final Map<UUID, Long> lastChat = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastText = new ConcurrentHashMap<>();

    public FeatureListener(DonutEco plugin) { this.plugin = plugin; }

    private String fmt(String path, String def, Player p) {
        return plugin.getConfig().getString(path, def).replace("{player}", p.getName());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.playerData().join(p);
        e.joinMessage(Util.c(fmt("messages.join", "&8[&a+&8] &7{player}", p)));
        List<String> welcome = plugin.getConfig().getStringList("welcome");
        String ip = plugin.getConfig().getString("server-ip", "xaerosmp.mcsh.gg");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (String line : welcome) {
                p.sendMessage(Util.c(line.replace("{player}", p.getName()).replace("{ip}", ip)));
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        e.quitMessage(Util.c(fmt("messages.quit", "&8[&c-&8] &7{player}", p)));
        plugin.teleports().cancel(p, false);
        if (plugin.combat().isTagged(p)) {
            plugin.combat().untag(p);
            Bukkit.broadcast(Util.c(Util.PREFIX + "&c" + p.getName() + " &7logout saat combat dan mati!"));
            p.setHealth(0);
        }
        plugin.playerData().quit(p);
        lastChat.remove(p.getUniqueId());
        lastText.remove(p.getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        plugin.playerData().get(victim.getUniqueId()).deaths++;
        plugin.teleports().setBack(victim.getUniqueId(), victim.getLocation());
        plugin.combat().untag(victim);
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        plugin.playerData().get(killer.getUniqueId()).kills++;
        double reward = plugin.getConfig().getDouble("pvp.kill-reward", 100);
        double percent = plugin.getConfig().getDouble("pvp.steal-percent", 5);
        double stolen = plugin.economy().get(victim.getUniqueId()) * percent / 100.0;
        if (stolen > 0) plugin.economy().withdraw(victim.getUniqueId(), stolen);
        plugin.economy().deposit(killer.getUniqueId(), reward + stolen);
        Util.send(killer, "Kill &f" + victim.getName() + "&7! +&a" + Money.format(reward + stolen));
        if (stolen > 0) Util.send(victim, "&c" + killer.getName() + " &7mengambil &c" + Money.format(stolen) + " &7dari saldomu.");
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) plugin.teleports().cancel(p, true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        if (e.getDamager() instanceof Player a) attacker = a;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player a2) attacker = a2;
        if (attacker == null || attacker.equals(victim)) return;
        plugin.combat().tag(attacker);
        plugin.combat().tag(victim);
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!plugin.combat().isTagged(p)) return;
        String root = e.getMessage().substring(1).split(" ")[0].toLowerCase();
        if (root.contains(":")) root = root.substring(root.indexOf(':') + 1);
        if (plugin.getConfig().getStringList("combat.blocked-commands").contains(root)) {
            e.setCancelled(true);
            Util.send(p, "&cCommand itu tidak bisa dipakai saat combat.");
        }
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        if (!p.hasPermission("donuteco.bypass.chat")) {
            long cd = plugin.getConfig().getLong("chat.cooldown-ms", 1500);
            Long last = lastChat.get(p.getUniqueId());
            String plain = PlainTextComponentSerializer.plainText().serialize(e.message());
            if (last != null && now - last < cd) {
                e.setCancelled(true);
                Util.send(p, "&cJangan spam chat!");
                return;
            }
            if (last != null && now - last < 10_000 && plain.equalsIgnoreCase(lastText.get(p.getUniqueId()))) {
                e.setCancelled(true);
                Util.send(p, "&cJangan mengulang pesan yang sama.");
                return;
            }
            lastText.put(p.getUniqueId(), plain);
        }
        lastChat.put(p.getUniqueId(), now);
        e.renderer(ChatRenderer.viewerUnaware((source, sourceDisplayName, message) -> {
            String prefix = source.hasPermission("donuteco.admin") ? "&c[Admin] " : "";
            return Util.c(prefix + "&7" + source.getName() + " &8» &f").append(message);
        }));
    }
}
