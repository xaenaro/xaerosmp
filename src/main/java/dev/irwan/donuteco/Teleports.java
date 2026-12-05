package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Teleport dengan warmup, /back, /tpa, dan /rtp. */
public final class Teleports {
    private record TpaRequest(UUID from, boolean here, long expires) {}

    private final DonutEco plugin;
    private final Map<UUID, Location> back = new HashMap<>();
    private final Map<UUID, BukkitTask> pending = new HashMap<>();
    private final Map<UUID, TpaRequest> requests = new HashMap<>();
    private final Map<UUID, Long> rtpCooldown = new HashMap<>();

    public Teleports(DonutEco plugin) { this.plugin = plugin; }

    public void setBack(UUID u, Location l) { back.put(u, l.clone()); }

    public Location back(UUID u) { return back.get(u); }

    public void cancel(Player p, boolean notify) {
        BukkitTask t = pending.remove(p.getUniqueId());
        if (t != null) {
            t.cancel();
            if (notify) Util.send(p, "&cTeleport dibatalkan.");
        }
    }

    public void teleport(Player p, Location destination, String label) {
        if (plugin.combat().isTagged(p)) {
            Util.send(p, "&cKamu sedang combat, tidak bisa teleport!");
            return;
        }
        Location dest = destination.clone();
        int secs = plugin.getConfig().getInt("teleport.warmup-seconds", 3);
        if (secs <= 0 || p.hasPermission("donuteco.bypass.warmup")) {
            doTp(p, dest, label);
            return;
        }
        cancel(p, false);
        Location start = p.getLocation();
        Util.send(p, "Teleport ke &f" + label + " &7dalam &e" + secs + " detik&7, jangan bergerak!");
        BukkitTask task = new BukkitRunnable() {
            int left = secs;

            @Override
            public void run() {
                if (!p.isOnline()) {
                    pending.remove(p.getUniqueId());
                    cancel();
                    return;
                }
                Location now = p.getLocation();
                if (now.getWorld() != start.getWorld() || now.distanceSquared(start) > 0.6) {
                    pending.remove(p.getUniqueId());
                    Util.send(p, "&cTeleport dibatalkan karena kamu bergerak.");
                    cancel();
                    return;
                }
                if (--left <= 0) {
                    pending.remove(p.getUniqueId());
                    cancel();
                    doTp(p, dest, label);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
        pending.put(p.getUniqueId(), task);
    }

    private void doTp(Player p, Location dest, String label) {
        setBack(p.getUniqueId(), p.getLocation());
        plugin.antiCheat().grace(p, 3000);
        p.teleportAsync(dest, PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(ok -> {
            if (ok) Util.send(p, "Teleport ke &f" + label + "&7.");
            else Util.send(p, "&cTeleport gagal.");
        });
    }

    // ---------- TPA
    public void tpa(Player from, Player to, boolean here) {
        requests.put(to.getUniqueId(), new TpaRequest(from.getUniqueId(), here, System.currentTimeMillis() + 60_000));
        Util.send(from, "Request dikirim ke &f" + to.getName() + "&7 (berlaku 60 detik).");
        Component msg = Util.c(Util.PREFIX + "&f" + from.getName() + " &7ingin "
                        + (here ? "kamu teleport ke dia. " : "teleport ke kamu. "))
                .append(Util.c("&a&l[TERIMA]").clickEvent(ClickEvent.runCommand("/tpaccept")))
                .append(Util.c(" "))
                .append(Util.c("&c&l[TOLAK]").clickEvent(ClickEvent.runCommand("/tpdeny")));
        to.sendMessage(msg);
    }

    public void accept(Player target) {
        TpaRequest r = requests.remove(target.getUniqueId());
        if (r == null || r.expires() < System.currentTimeMillis()) {
            Util.send(target, "&cTidak ada request teleport.");
            return;
        }
        Player from = Bukkit.getPlayer(r.from());
        if (from == null) {
            Util.send(target, "&cPemain itu sudah offline.");
            return;
        }
        Util.send(target, "Request diterima.");
        if (r.here()) teleport(target, from.getLocation(), from.getName());
        else teleport(from, target.getLocation(), target.getName());
    }

    public void deny(Player target) {
        TpaRequest r = requests.remove(target.getUniqueId());
        if (r == null) {
            Util.send(target, "&cTidak ada request teleport.");
            return;
        }
        Util.send(target, "Request ditolak.");
        Player from = Bukkit.getPlayer(r.from());
        if (from != null) Util.send(from, "&c" + target.getName() + " menolak request teleport kamu.");
    }

    // ---------- RTP
    public void rtp(Player p) {
        World w = p.getWorld();
        if (w.getEnvironment() != World.Environment.NORMAL) {
            Util.send(p, "&c/rtp hanya bisa di overworld.");
            return;
        }
        long cd = plugin.getConfig().getLong("rtp.cooldown-seconds", 300) * 1000;
        long last = rtpCooldown.getOrDefault(p.getUniqueId(), 0L);
        long left = last + cd - System.currentTimeMillis();
        if (left > 0 && !p.hasPermission("donuteco.bypass.cooldown")) {
            Util.send(p, "&cTunggu &e" + Util.duration(left) + " &cuntuk /rtp lagi.");
            return;
        }
        Util.send(p, "Mencari lokasi aman...");
        tryRtp(p, w, 0);
    }

    private void tryRtp(Player p, World w, int attempt) {
        if (!p.isOnline()) return;
        if (attempt >= 12) {
            Util.send(p, "&cGagal menemukan lokasi aman, coba lagi.");
            return;
        }
        int radius = plugin.getConfig().getInt("rtp.radius", 5000);
        int min = Math.min(plugin.getConfig().getInt("rtp.min-radius", 300), radius - 1);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double ang = r.nextDouble() * Math.PI * 2;
        double dist = min + r.nextDouble() * (radius - min);
        int x = (int) (Math.cos(ang) * dist);
        int z = (int) (Math.sin(ang) * dist);
        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> {
            int y = w.getHighestBlockYAt(x, z);
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (b.isLiquid() || m == Material.LAVA || m == Material.MAGMA_BLOCK || m == Material.CACTUS
                    || m == Material.FIRE || m == Material.POWDER_SNOW || Tag.LEAVES.isTagged(m)) {
                tryRtp(p, w, attempt + 1);
                return;
            }
            Location dest = new Location(w, x + 0.5, y + 1, z + 0.5);
            if (!w.getWorldBorder().isInside(dest)) {
                tryRtp(p, w, attempt + 1);
                return;
            }
            rtpCooldown.put(p.getUniqueId(), System.currentTimeMillis());
            teleport(p, dest, "lokasi acak");
        });
    }
}
