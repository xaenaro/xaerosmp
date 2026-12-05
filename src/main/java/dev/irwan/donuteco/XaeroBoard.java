package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Sidebar "XAERO SMP" per pemain, di-update tiap 1 detik tanpa kedip (pakai team prefix). */
public final class XaeroBoard {
    private final DonutEco plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Set<UUID> hidden = new HashSet<>();

    public XaeroBoard(DonutEco plugin) { this.plugin = plugin; }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) update(p);
        }, 20L, 20L);
    }

    public void remove(Player p) { boards.remove(p.getUniqueId()); }

    public void toggle(Player p) {
        UUID u = p.getUniqueId();
        if (hidden.remove(u)) {
            update(p);
            Util.send(p, "Scoreboard dinyalakan.");
        } else {
            hidden.add(u);
            boards.remove(u);
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            Util.send(p, "Scoreboard dimatikan.");
        }
    }

    private List<String> lines(Player p) {
        String ip = plugin.getConfig().getString("server-ip", "xaerosmp.mcsh.gg");
        return List.of(
                " ",
                "&6Saldo: &a" + Money.format(plugin.economy().get(p.getUniqueId())),
                "&6Kills: &f" + plugin.playerData().get(p.getUniqueId()).kills,
                "&6Online: &f" + Bukkit.getOnlinePlayers().size(),
                "&6Ping: &f" + p.getPing() + "ms",
                "&6Orders: &f" + plugin.orders().mine(p.getUniqueId()).size(),
                "  ",
                "&e" + ip);
    }

    public void update(Player p) {
        UUID u = p.getUniqueId();
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true) || hidden.contains(u)) return;
        List<String> lines = lines(p);
        Scoreboard sb = boards.get(u);
        if (sb == null) {
            sb = create(lines.size());
            boards.put(u, sb);
            p.setScoreboard(sb);
        }
        for (int i = 0; i < lines.size(); i++) {
            Team t = sb.getTeam("l" + i);
            if (t != null) t.prefix(Util.c(lines.get(i)));
        }
    }

    private Scoreboard create(int n) {
        Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = sb.registerNewObjective("xaero", Criteria.DUMMY,
                Util.c(plugin.getConfig().getString("scoreboard.title", "&6&lXAERO SMP")));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        obj.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank()); // sembunyikan angka merah
        for (int i = 0; i < n; i++) {
            String entry = "\u00A7" + Integer.toHexString(i);
            Team t = sb.registerNewTeam("l" + i);
            t.addEntry(entry);
            obj.getScore(entry).setScore(n - i);
        }
        return sb;
    }
}
