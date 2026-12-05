package dev.irwan.donuteco;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class EconomyManager {
    private final DonutEco plugin;
    private final File file;
    private final Map<UUID, Double> balances = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    public EconomyManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "balances.yml");
    }

    private static double r(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String key : y.getKeys(false)) {
            try {
                UUID u = UUID.fromString(key);
                balances.put(u, y.getDouble(key + ".balance"));
                names.put(u, y.getString(key + ".name", "?"));
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Double> e : balances.entrySet()) {
            y.set(e.getKey() + ".balance", e.getValue());
            y.set(e.getKey() + ".name", names.getOrDefault(e.getKey(), "?"));
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan balances.yml: " + ex.getMessage());
        }
    }

    public void touch(Player p) {
        names.put(p.getUniqueId(), p.getName());
        balances.putIfAbsent(p.getUniqueId(), plugin.getConfig().getDouble("starting-balance", 1000));
    }

    public boolean known(UUID u) { return balances.containsKey(u); }

    public String name(UUID u) { return names.getOrDefault(u, "?"); }

    public double get(UUID u) { return balances.getOrDefault(u, 0.0); }

    public void set(UUID u, double amount) { balances.put(u, r(Math.max(0, amount))); }

    public void deposit(UUID u, double amount) { set(u, get(u) + amount); }

    public boolean withdraw(UUID u, double amount) {
        if (get(u) + 0.001 < amount) return false;
        set(u, get(u) - amount);
        return true;
    }

    public List<Map.Entry<UUID, Double>> top(int n) {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(balances.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list.subList(0, Math.min(n, list.size()));
    }
}
