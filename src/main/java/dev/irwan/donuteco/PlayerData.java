package dev.irwan.donuteco;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Data per pemain: home, kills/deaths, playtime, daily, kit. */
public final class PlayerData {
    public static final class Data {
        public String name = "?";
        public final Map<String, Location> homes = new LinkedHashMap<>();
        public int kills;
        public int deaths;
        public long playtimeMs;
        public long lastDaily;
        public int streak;
        public final Map<String, Long> kitUsed = new HashMap<>();
        public long joinedAt; // awal sesi (tidak disimpan)
    }

    private final DonutEco plugin;
    private final File file;
    private final Map<UUID, Data> data = new HashMap<>();

    public PlayerData(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public Data get(UUID u) { return data.computeIfAbsent(u, k -> new Data()); }

    public boolean has(UUID u) { return data.containsKey(u); }

    public long playtime(UUID u) {
        Data d = get(u);
        return d.playtimeMs + (d.joinedAt > 0 ? System.currentTimeMillis() - d.joinedAt : 0);
    }

    public void join(Player p) {
        Data d = get(p.getUniqueId());
        d.name = p.getName();
        d.joinedAt = System.currentTimeMillis();
    }

    public void quit(Player p) {
        Data d = get(p.getUniqueId());
        if (d.joinedAt > 0) d.playtimeMs += System.currentTimeMillis() - d.joinedAt;
        d.joinedAt = 0;
    }

    public List<Map.Entry<UUID, Data>> topKills(int n) {
        List<Map.Entry<UUID, Data>> l = new ArrayList<>(data.entrySet());
        l.sort((a, b) -> Integer.compare(b.getValue().kills, a.getValue().kills));
        return l.subList(0, Math.min(n, l.size()));
    }

    public List<Map.Entry<UUID, Data>> topPlaytime(int n) {
        List<Map.Entry<UUID, Data>> l = new ArrayList<>(data.entrySet());
        l.sort((a, b) -> Long.compare(playtime(b.getKey()), playtime(a.getKey())));
        return l.subList(0, Math.min(n, l.size()));
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String key : y.getKeys(false)) {
            try {
                UUID u = UUID.fromString(key);
                Data d = new Data();
                d.name = y.getString(key + ".name", "?");
                d.kills = y.getInt(key + ".kills");
                d.deaths = y.getInt(key + ".deaths");
                d.playtimeMs = y.getLong(key + ".playtime");
                d.lastDaily = y.getLong(key + ".daily");
                d.streak = y.getInt(key + ".streak");
                ConfigurationSection hs = y.getConfigurationSection(key + ".homes");
                if (hs != null) {
                    for (String h : hs.getKeys(false)) {
                        Location l = hs.getLocation(h);
                        if (l != null && l.getWorld() != null) d.homes.put(h, l);
                    }
                }
                ConfigurationSection ks = y.getConfigurationSection(key + ".kits");
                if (ks != null) for (String k : ks.getKeys(false)) d.kitUsed.put(k, ks.getLong(k));
                data.put(u, d);
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Data> e : data.entrySet()) {
            String k = e.getKey().toString();
            Data d = e.getValue();
            y.set(k + ".name", d.name);
            y.set(k + ".kills", d.kills);
            y.set(k + ".deaths", d.deaths);
            y.set(k + ".playtime", playtime(e.getKey()));
            y.set(k + ".daily", d.lastDaily);
            y.set(k + ".streak", d.streak);
            for (Map.Entry<String, Location> h : d.homes.entrySet()) y.set(k + ".homes." + h.getKey(), h.getValue());
            for (Map.Entry<String, Long> kit : d.kitUsed.entrySet()) y.set(k + ".kits." + kit.getKey(), kit.getValue());
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan players.yml: " + ex.getMessage());
        }
    }
}
