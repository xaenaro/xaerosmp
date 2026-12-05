package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;

/** Anti cheat heuristik: speed, fly, timer, reach, killaura, autoclicker, nuker. */
public final class AntiCheat {
    public static final class State {
        public Location lastSafe;
        public long graceUntil;
        public long lastMove;
        public long speedStart;
        public double speedDist;
        public int hover;
        public int rise;
        public long timerStart;
        public int moves;
        public long clickStart;
        public int clicks;
        public long breakStart;
        public int broken;
        public final Map<UUID, Long> targets = new HashMap<>();
        public final Map<String, Integer> vl = new HashMap<>();

        public void reset() {
            speedStart = 0;
            speedDist = 0;
            hover = 0;
            rise = 0;
            timerStart = 0;
            moves = 0;
        }
    }

    private final DonutEco plugin;
    private final Map<UUID, State> states = new HashMap<>();
    private final Set<UUID> alertsOff = new HashSet<>();

    public AntiCheat(DonutEco plugin) { this.plugin = plugin; }

    public State state(Player p) { return states.computeIfAbsent(p.getUniqueId(), k -> new State()); }

    public void remove(Player p) { states.remove(p.getUniqueId()); }

    public double num(String check, String key, double def) {
        return plugin.getConfig().getDouble("anticheat.checks." + check + "." + key, def);
    }

    public boolean enabled(String check) {
        return plugin.getConfig().getBoolean("anticheat.checks." + check + ".enabled", true);
    }

    /** Apakah pemain ini boleh dicek sekarang? */
    public boolean active(Player p) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("anticheat.enabled", true)) return false;
        GameMode gm = p.getGameMode();
        if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return false;
        if (p.hasPermission("donuteco.bypass.ac")) return false;
        if (Bukkit.getTPS()[0] < cfg.getDouble("anticheat.min-tps", 17)) return false;
        return p.getPing() <= cfg.getInt("anticheat.max-ping", 500);
    }

    public void grace(Player p, long ms) {
        State s = state(p);
        s.graceUntil = Math.max(s.graceUntil, System.currentTimeMillis() + ms);
    }

    public int flag(Player p, String check, String info) {
        State s = state(p);
        int vl = s.vl.merge(check, 1, Integer::sum);
        int max = plugin.getConfig().getInt("anticheat.checks." + check + ".max-vl", 10);
        String msg = "&c[AC] &f" + p.getName() + " &7gagal &c" + check + " &8(&7vl " + vl + "/" + max + "&8) &7" + info;
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("donuteco.alerts") && !alertsOff.contains(staff.getUniqueId())) {
                staff.sendMessage(Util.c(msg));
            }
        }
        plugin.getLogger().info("[AC] " + p.getName() + " failed " + check + " vl=" + vl + " " + info);
        if (vl >= max) {
            s.vl.put(check, 0);
            punish(p, check);
        }
        return vl;
    }

    private void punish(Player p, String check) {
        String cmd = plugin.getConfig().getString("anticheat.punish-command", "");
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (cmd == null || cmd.isBlank()) {
                p.kick(Util.c("&6&lXaero SMP &8| &cTerdeteksi cheat &7(&e" + check + "&7)"));
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        cmd.replace("{player}", p.getName()).replace("{check}", check));
            }
        });
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("donuteco.alerts")) {
                staff.sendMessage(Util.c("&c[AC] &f" + p.getName() + " &7dihukum karena &c" + check + "&7."));
            }
        }
    }

    public void toggleAlerts(Player p) {
        if (alertsOff.remove(p.getUniqueId())) Util.send(p, "Alert anti cheat &adinyalakan&7.");
        else {
            alertsOff.add(p.getUniqueId());
            Util.send(p, "Alert anti cheat &cdimatikan&7.");
        }
    }

    public void startDecay() {
        long ticks = Math.max(1, plugin.getConfig().getLong("anticheat.decay-seconds", 20)) * 20L;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (State s : states.values()) s.vl.replaceAll((k, v) -> Math.max(0, v - 1));
        }, ticks, ticks);
    }
}
