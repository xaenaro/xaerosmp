package dev.irwan.donuteco;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

public final class ServerData {
    private final DonutEco plugin;
    private final File file;
    private Location spawn;
    private final Map<String, Location> warps = new TreeMap<>();

    public ServerData(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "server.yml");
    }

    public Location spawn() { return spawn; }

    public void setSpawn(Location l) { spawn = l; save(); }

    public Map<String, Location> warps() { return warps; }

    public void setWarp(String name, Location l) { warps.put(name, l); save(); }

    public boolean delWarp(String name) {
        boolean r = warps.remove(name) != null;
        if (r) save();
        return r;
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        Location s = y.getLocation("spawn");
        if (s != null && s.getWorld() != null) spawn = s;
        ConfigurationSection ws = y.getConfigurationSection("warps");
        if (ws != null) {
            for (String k : ws.getKeys(false)) {
                Location l = ws.getLocation(k);
                if (l != null && l.getWorld() != null) warps.put(k, l);
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        if (spawn != null) y.set("spawn", spawn);
        for (Map.Entry<String, Location> e : warps.entrySet()) y.set("warps." + e.getKey(), e.getValue());
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan server.yml: " + ex.getMessage());
        }
    }
}
