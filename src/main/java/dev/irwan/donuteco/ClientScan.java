package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Deteksi hacked client dengan "translation key probe":
 * pemain dibuatkan sign tersembunyi berisi translation key milik mod cheat (dengan fallback).
 * Client vanilla membalas fallback; client yang punya mod itu membalas hal lain.
 * Satu baris kontrol memastikan client memang mendukung fallback (supaya client lama/Via tidak salah flag).
 */
public final class ClientScan implements Listener {
    private static final String FALLBACK = "\u27E6xaero\u27E7";
    private static final String CONTROL_KEY = "xaero.control.probe";

    private static final class Probe {
        final Player player;
        final Block block;
        final BlockData old;
        final List<Map.Entry<String, String>> round;
        final Deque<List<Map.Entry<String, String>>> rest;
        BukkitTask timeout;

        Probe(Player player, Block block, BlockData old, List<Map.Entry<String, String>> round,
              Deque<List<Map.Entry<String, String>>> rest) {
            this.player = player;
            this.block = block;
            this.old = old;
            this.round = round;
            this.rest = rest;
        }
    }

    private final DonutEco plugin;
    private final Map<UUID, Probe> probes = new HashMap<>();

    public ClientScan(DonutEco plugin) { this.plugin = plugin; }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("anticheat.client-detect.enabled", true);
    }

    private List<Map.Entry<String, String>> keys() {
        List<Map.Entry<String, String>> out = new ArrayList<>();
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("anticheat.client-detect.keys");
        if (s == null) return out;
        for (String client : s.getKeys(false)) {
            String key = s.getString(client);
            if (key != null && !key.isBlank()) out.add(Map.entry(client, key));
        }
        return out;
    }

    private static boolean bedrock(Player p) { return p.getUniqueId().getMostSignificantBits() == 0L; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!enabled()) return;
        Player p = e.getPlayer();
        long delay = plugin.getConfig().getLong("anticheat.client-detect.delay-ticks", 60);
        Bukkit.getScheduler().runTaskLater(plugin, () -> start(p), delay);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Probe pr = probes.get(e.getPlayer().getUniqueId());
        if (pr != null) {
            pr.rest.clear();
            finish(pr, null);
        }
    }

    public void start(Player p) {
        if (!enabled() || !p.isOnline() || probes.containsKey(p.getUniqueId())) return;
        if (p.hasPermission("donuteco.bypass.ac") || bedrock(p)) return;
        List<Map.Entry<String, String>> keys = keys();
        if (keys.isEmpty()) return;
        Deque<List<Map.Entry<String, String>>> rounds = new ArrayDeque<>();
        for (int i = 0; i < keys.size(); i += 3) {
            rounds.add(new ArrayList<>(keys.subList(i, Math.min(i + 3, keys.size()))));
        }
        next(p, rounds, 0);
    }

    /** Cari blok padat di bawah kaki pemain (tersembunyi di dalam tanah). */
    private Block findSpot(Player p) {
        if (!p.isOnGround()) return null;
        var l = p.getLocation();
        for (int dy = -2; dy >= -3; dy--) {
            Block b = l.getWorld().getBlockAt(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ());
            if (b.getY() < l.getWorld().getMinHeight()) continue;
            if (b.getType().isAir() || b.isLiquid() || b.getState() instanceof TileState) continue;
            return b;
        }
        return null;
    }

    private void next(Player p, Deque<List<Map.Entry<String, String>>> rounds, int attempt) {
        if (rounds.isEmpty() || !p.isOnline() || probes.containsKey(p.getUniqueId())) return;
        Block b = findSpot(p);
        if (b == null) {
            if (attempt < 6) Bukkit.getScheduler().runTaskLater(plugin, () -> next(p, rounds, attempt + 1), 100L);
            return;
        }
        List<Map.Entry<String, String>> round = rounds.poll();
        Probe pr = new Probe(p, b, b.getBlockData(), round, rounds);
        probes.put(p.getUniqueId(), pr);

        b.setType(Material.OAK_SIGN, false);
        Sign sign = (Sign) b.getState();
        SignSide side = sign.getSide(Side.FRONT);
        for (int i = 0; i < 4; i++) {
            Component line = i < round.size()
                    ? Component.translatable(round.get(i).getValue(), FALLBACK)
                    : Component.translatable(CONTROL_KEY, FALLBACK);
            side.line(i, line);
        }
        side.line(3, Component.translatable(CONTROL_KEY, FALLBACK)); // baris 4 selalu kontrol
        sign.update(true, false);
        p.openSign(sign, Side.FRONT);
        Bukkit.getScheduler().runTaskLater(plugin, p::closeInventory, 2L);
        pr.timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> finish(pr, null), 60L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSign(SignChangeEvent e) {
        Probe pr = probes.get(e.getPlayer().getUniqueId());
        if (pr == null || !e.getBlock().equals(pr.block)) return;
        e.setCancelled(true);
        List<Component> lines = e.lines();
        var plain = PlainTextComponentSerializer.plainText();
        // baris kontrol harus kembali sebagai fallback, kalau tidak hasilnya tidak bisa dipercaya
        if (lines.size() < 4 || !plain.serialize(lines.get(3)).equals(FALLBACK)) {
            finish(pr, null);
            return;
        }
        String hit = null;
        for (int i = 0; i < pr.round.size(); i++) {
            String got = plain.serialize(lines.get(i));
            if (!got.equals(FALLBACK)) {
                hit = pr.round.get(i).getKey();
                break;
            }
        }
        finish(pr, hit);
    }

    private void finish(Probe pr, String hit) {
        UUID id = pr.player.getUniqueId();
        if (probes.get(id) != pr) return;
        probes.remove(id);
        if (pr.timeout != null) pr.timeout.cancel();
        pr.block.setBlockData(pr.old, false);
        Player p = pr.player;
        if (hit != null && p.isOnline()) {
            detected(p, hit);
            return;
        }
        if (!pr.rest.isEmpty() && p.isOnline()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> next(p, pr.rest, 0), 5L);
        }
    }

    private void detected(Player p, String client) {
        var cfg = plugin.getConfig();
        String msg = "&c[AC] &f" + p.getName() + " &7terdeteksi memakai hacked client: &c" + client;
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("donuteco.alerts")) staff.sendMessage(Util.c(msg));
        }
        plugin.getLogger().warning("[AC] " + p.getName() + " terdeteksi hacked client: " + client);
        String action = cfg.getString("anticheat.client-detect.action", "KICK").toUpperCase();
        switch (action) {
            case "ALERT" -> {}
            case "COMMAND" -> {
                String cmd = cfg.getString("anticheat.client-detect.command", "");
                if (!cmd.isBlank()) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            cmd.replace("{player}", p.getName()).replace("{client}", client));
                }
            }
            default -> p.kick(Util.c("&6&lXaero SMP &8| &cHacked client terdeteksi &7(&e" + client + "&7)"));
        }
    }

    /** Kembalikan semua blok probe yang masih aktif (dipanggil saat plugin dimatikan). */
    public void shutdown() {
        for (Probe pr : new ArrayList<>(probes.values())) {
            pr.rest.clear();
            finish(pr, null);
        }
    }
}
