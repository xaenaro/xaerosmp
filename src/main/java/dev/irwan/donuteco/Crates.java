package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Crate sederhana: blok crate + kunci (item). /keyall membagikan kunci ke semua pemain online. */
public final class Crates implements Listener {
    private final DonutEco plugin;
    private final NamespacedKey keyType;
    private final File file;
    private final Map<String, String> crates = new HashMap<>(); // "world;x;y;z" -> tipe

    public Crates(DonutEco plugin) {
        this.plugin = plugin;
        this.keyType = new NamespacedKey(plugin, "crate_key");
        this.file = new File(plugin.getDataFolder(), "crates.yml");
    }

    private static String id(Location l) {
        return l.getWorld().getName() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String line : y.getStringList("crates")) {
            int i = line.lastIndexOf('|');
            if (i > 0) crates.put(line.substring(0, i), line.substring(i + 1));
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : crates.entrySet()) out.add(e.getKey() + "|" + e.getValue());
        y.set("crates", out);
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan crates.yml: " + ex.getMessage());
        }
    }

    public boolean exists(String type) { return plugin.getConfig().contains("crates." + type + ".rewards"); }

    public Set<String> types() {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("crates");
        return s == null ? Set.of() : s.getKeys(false);
    }

    public String crateName(String type) { return plugin.getConfig().getString("crates." + type + ".name", type); }

    public String keyName(String type) { return plugin.getConfig().getString("crates." + type + ".key-name", type + " Key"); }

    public ItemStack makeKey(String type, int amount) {
        ItemStack it = new ItemStack(Material.TRIPWIRE_HOOK, amount);
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.c(keyName(type)));
        m.lore(List.of(Util.c("&7Klik kanan pada &f" + crateName(type)), Util.c("&7untuk membuka crate.")));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(keyType, PersistentDataType.STRING, type);
        it.setItemMeta(m);
        return it;
    }

    public void give(Player p, String type, int amount) {
        int left = amount;
        while (left > 0) {
            int n = Math.min(64, left);
            Util.give(p, makeKey(type, n));
            left -= n;
        }
    }

    private boolean isKey(ItemStack it, String type) {
        if (it == null || it.getType() != Material.TRIPWIRE_HOOK || !it.hasItemMeta()) return false;
        String t = it.getItemMeta().getPersistentDataContainer().get(keyType, PersistentDataType.STRING);
        return type.equals(t);
    }

    public void set(Block b, String type) {
        crates.put(id(b.getLocation()), type);
        save();
    }

    public boolean remove(Block b) {
        boolean r = crates.remove(id(b.getLocation())) != null;
        if (r) save();
        return r;
    }

    // ---------- reward
    private static double num(Object o) { return o instanceof Number n ? n.doubleValue() : 0; }

    private static int weight(Map<?, ?> m) { return Math.max(0, (int) num(m.get("weight"))); }

    private String describe(Map<?, ?> m) {
        if (m.get("name") != null) return String.valueOf(m.get("name"));
        String t = String.valueOf(m.get("type")).toLowerCase();
        switch (t) {
            case "money":
                return Money.format(num(m.get("amount")));
            case "item": {
                Material mat = Material.matchMaterial(String.valueOf(m.get("material")));
                return (int) Math.max(1, num(m.get("amount"))) + "x " + (mat == null ? "?" : mat.name());
            }
            case "amethyst": {
                AmethystTools.Type tool = AmethystTools.parse(String.valueOf(m.get("tool")));
                return "Amethyst " + (tool == null ? "?" : tool.label);
            }
            default:
                return "?";
        }
    }

    private void grant(Player p, Map<?, ?> m) {
        String t = String.valueOf(m.get("type")).toLowerCase();
        switch (t) {
            case "money" -> plugin.economy().deposit(p.getUniqueId(), num(m.get("amount")));
            case "item" -> {
                Material mat = Material.matchMaterial(String.valueOf(m.get("material")));
                if (mat != null) Util.give(p, new ItemStack(mat, (int) Math.max(1, num(m.get("amount")))));
            }
            case "amethyst" -> {
                AmethystTools.Type tool = AmethystTools.parse(String.valueOf(m.get("tool")));
                if (tool != null) Util.give(p, plugin.amethyst().create(tool));
            }
            default -> {}
        }
    }

    private void preview(Player p, String type) {
        List<Map<?, ?>> rewards = plugin.getConfig().getMapList("crates." + type + ".rewards");
        int total = 0;
        for (Map<?, ?> m : rewards) total += weight(m);
        p.sendMessage(Util.c(Util.PREFIX + crateName(type) + " &7- isi crate:"));
        for (Map<?, ?> m : rewards) {
            double chance = total == 0 ? 0 : weight(m) * 100.0 / total;
            p.sendMessage(Util.c("&8- &f" + describe(m) + " &8(&7" + String.format(Locale.US, "%.1f", chance) + "%&8)"));
        }
    }

    private void open(Player p, String type) {
        List<Map<?, ?>> rewards = plugin.getConfig().getMapList("crates." + type + ".rewards");
        int total = 0;
        for (Map<?, ?> m : rewards) total += weight(m);
        if (total <= 0) {
            Util.send(p, "&cCrate ini belum punya reward.");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getAmount() <= 1) {
            p.getInventory().setItemInMainHand(null);
        } else {
            ItemStack rest = hand.clone();
            rest.setAmount(hand.getAmount() - 1);
            p.getInventory().setItemInMainHand(rest);
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        Map<?, ?> won = rewards.get(0);
        for (Map<?, ?> m : rewards) {
            roll -= weight(m);
            if (roll < 0) {
                won = m;
                break;
            }
        }
        grant(p, won);
        String label = describe(won);
        Util.send(p, "Kamu mendapat &f" + label + " &7dari " + crateName(type) + "&7!");
        if (Boolean.parseBoolean(String.valueOf(won.get("broadcast")))) {
            Bukkit.broadcast(Util.c(Util.PREFIX + "&d" + p.getName() + " &7mendapat &f" + label + " &7dari " + crateName(type) + "&7!"));
        }
    }

    // ---------- event
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        String type = crates.get(id(b.getLocation()));
        if (type == null) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            preview(p, type);
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!isKey(p.getInventory().getItemInMainHand(), type)) {
            Util.send(p, "&cKamu butuh &f" + keyName(type) + "&c. Pegang kuncinya di tangan.");
            return;
        }
        open(p, type);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (crates.containsKey(id(e.getBlock().getLocation()))) {
            e.setCancelled(true);
            Util.send(e.getPlayer(), "&cIni crate. Admin: pakai &f/crate remove&c.");
        }
    }
}
