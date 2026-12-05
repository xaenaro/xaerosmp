package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Mitigasi ESP pemain: pemain yang terhalang blok solid disembunyikan dari client lawan
 * (paket entity tidak dikirim), jadi ESP/wallhack tidak punya data untuk digambar.
 * ESP itu sendiri tidak bisa dideteksi server, karena ia cuma menggambar di client.
 */
public final class AntiEsp {
    private final DonutEco plugin;

    public AntiEsp(DonutEco plugin) { this.plugin = plugin; }

    public void start() {
        if (!plugin.getConfig().getBoolean("anticheat.anti-esp.enabled", false)) return;
        long interval = Math.max(2, plugin.getConfig().getLong("anticheat.anti-esp.interval-ticks", 5));
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, interval);
    }

    private static boolean seesAll(Player p) {
        return p.getGameMode() == GameMode.SPECTATOR || p.hasPermission("donuteco.alerts");
    }

    private boolean blocked(Location eye, Location target) {
        Vector dir = target.toVector().subtract(eye.toVector());
        double dist = dir.length();
        if (dist < 0.5) return false;
        RayTraceResult r = eye.getWorld().rayTraceBlocks(eye, dir.normalize(), dist, FluidCollisionMode.NEVER, true);
        return r != null && r.getHitBlock() != null && r.getHitBlock().getType().isOccluding();
    }

    private boolean shouldSee(Player a, Player b, double near, double range) {
        if (a.getWorld() != b.getWorld()) return true;
        double d2 = a.getLocation().distanceSquared(b.getLocation());
        if (d2 <= near * near || d2 > range * range) return true;
        Location eye = a.getEyeLocation();
        Location base = b.getLocation();
        if (!blocked(eye, b.getEyeLocation())) return true;
        if (!blocked(eye, base.clone().add(0, 0.9, 0))) return true;
        return !blocked(eye, base.clone().add(0, 0.1, 0));
    }

    private void tick() {
        double near = plugin.getConfig().getDouble("anticheat.anti-esp.always-visible-range", 10);
        double range = plugin.getConfig().getDouble("anticheat.anti-esp.max-range", 64);
        List<Player> all = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (Player a : all) {
            for (Player b : all) {
                if (a == b) continue;
                boolean show = seesAll(a) || shouldSee(a, b, near, range);
                boolean visible = a.canSee((Entity) b);
                if (show && !visible) a.showEntity(plugin, b);
                else if (!show && visible) a.hideEntity(plugin, b);
            }
        }
    }

    public void shutdown() {
        for (Player a : Bukkit.getOnlinePlayers()) {
            for (Player b : Bukkit.getOnlinePlayers()) {
                if (a != b && !a.canSee((Entity) b)) a.showEntity(plugin, b);
            }
        }
    }
}
