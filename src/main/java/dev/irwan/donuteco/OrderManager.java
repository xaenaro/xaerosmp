package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Buy order ala DonutSMP: pemain pasang permintaan beli, pemain lain kirim item & dibayar. */
public final class OrderManager {
    public static final class Order {
        public final UUID id;
        public final UUID owner;
        public final String ownerName;
        public final Material material;
        public final int amount;
        public final double priceEach;
        public final long created;
        public int filled;
        public int collected;

        public Order(UUID id, UUID owner, String ownerName, Material material, int amount,
                     double priceEach, long created, int filled, int collected) {
            this.id = id;
            this.owner = owner;
            this.ownerName = ownerName;
            this.material = material;
            this.amount = amount;
            this.priceEach = priceEach;
            this.created = created;
            this.filled = filled;
            this.collected = collected;
        }

        public int remaining() { return amount - filled; }
        public boolean done() { return filled >= amount; }
    }

    private final DonutEco plugin;
    private final File file;
    private final List<Order> orders = new ArrayList<>();

    public OrderManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "orders.yml");
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("orders");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                Material m = Material.matchMaterial(sec.getString(key + ".material", ""));
                if (m == null) continue;
                orders.add(new Order(
                        UUID.fromString(key),
                        UUID.fromString(Objects.requireNonNull(sec.getString(key + ".owner"))),
                        sec.getString(key + ".name", "?"),
                        m,
                        sec.getInt(key + ".amount"),
                        sec.getDouble(key + ".price"),
                        sec.getLong(key + ".created"),
                        sec.getInt(key + ".filled"),
                        sec.getInt(key + ".collected")));
            } catch (IllegalArgumentException | NullPointerException ex) {
                plugin.getLogger().warning("Order rusak dilewati: " + key);
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Order o : orders) {
            String p = "orders." + o.id;
            y.set(p + ".owner", o.owner.toString());
            y.set(p + ".name", o.ownerName);
            y.set(p + ".material", o.material.name());
            y.set(p + ".amount", o.amount);
            y.set(p + ".price", o.priceEach);
            y.set(p + ".created", o.created);
            y.set(p + ".filled", o.filled);
            y.set(p + ".collected", o.collected);
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan orders.yml: " + ex.getMessage());
        }
    }

    public List<Order> active() {
        List<Order> out = new ArrayList<>();
        for (Order o : orders) if (!o.done()) out.add(o);
        out.sort((a, b) -> Double.compare(b.priceEach * b.remaining(), a.priceEach * a.remaining()));
        return out;
    }

    public List<Order> mine(UUID owner) {
        List<Order> out = new ArrayList<>();
        for (Order o : orders) if (o.owner.equals(owner)) out.add(o);
        out.sort((a, b) -> Long.compare(b.created, a.created));
        return out;
    }

    public boolean exists(Order o) { return orders.contains(o); }

    /** Return null kalau sukses, atau pesan error. */
    public String create(Player p, Material m, int amount, double price) {
        var cfg = plugin.getConfig();
        int maxAmt = cfg.getInt("orders.max-amount", 2304);
        if (amount < 1 || amount > maxAmt) return "Jumlah harus 1 sampai " + maxAmt + ".";
        double min = cfg.getDouble("orders.min-price-each", 0.1);
        if (price < min) return "Harga per item minimal " + Money.format(min) + ".";
        int maxOrders = cfg.getInt("orders.max-per-player", 5);
        if (mine(p.getUniqueId()).size() >= maxOrders) {
            return "Order kamu sudah penuh (maks " + maxOrders + "). Ambil/batalkan di /orders mine.";
        }
        double cost = amount * price;
        if (!plugin.economy().withdraw(p.getUniqueId(), cost)) {
            return "Uang kamu kurang. Butuh " + Money.format(cost) + ".";
        }
        orders.add(new Order(UUID.randomUUID(), p.getUniqueId(), p.getName(), m, amount, price,
                System.currentTimeMillis(), 0, 0));
        save();
        plugin.economy().save();
        return null;
    }

    private static boolean plain(ItemStack s, Material m) {
        return s != null && s.getType() == m && !s.hasItemMeta();
    }

    private static int countPlain(Player p, Material m) {
        int c = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (plain(s, m)) c += s.getAmount();
        }
        return c;
    }

    private static void removePlain(Player p, Material m, int n) {
        PlayerInventory inv = p.getInventory();
        int remaining = n;
        for (int i = 0; i < 36 && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!plain(s, m)) continue;
            int take = Math.min(remaining, s.getAmount());
            remaining -= take;
            if (take == s.getAmount()) inv.setItem(i, null);
            else s.setAmount(s.getAmount() - take);
        }
    }

    /** Penjual mengirim item dari inventory ke order. */
    public void fulfill(Player p, Order o) {
        if (!orders.contains(o) || o.done()) {
            Util.send(p, "&cOrder sudah tidak tersedia.");
            return;
        }
        if (o.owner.equals(p.getUniqueId())) {
            Util.send(p, "&cTidak bisa memenuhi order sendiri.");
            return;
        }
        int n = Math.min(countPlain(p, o.material), o.remaining());
        if (n <= 0) {
            Util.send(p, "&cKamu tidak punya &f" + o.material.name() + " &c(tanpa nama/enchant) di inventory.");
            return;
        }
        removePlain(p, o.material, n);
        o.filled += n;
        o.collected += n;
        double pay = n * o.priceEach;
        plugin.economy().deposit(p.getUniqueId(), pay);
        save();
        plugin.economy().save();
        Util.send(p, "Kamu mengirim &f" + n + "x " + o.material.name() + " &7dan dapat &a" + Money.format(pay) + "&7.");
        Player op = Bukkit.getPlayer(o.owner);
        if (op != null) {
            Util.send(op, "&f" + p.getName() + " &7mengirim &f" + n + "x " + o.material.name()
                    + " &7untuk ordermu. Ambil di &f/orders mine&7.");
        }
    }

    /** Pemilik ambil item terkumpul; cancel = true juga membatalkan sisa order & refund. */
    public void claim(Player p, Order o, boolean cancel) {
        if (!orders.contains(o) || !o.owner.equals(p.getUniqueId())) {
            Util.send(p, "&cOrder tidak ditemukan.");
            return;
        }
        int give = o.collected;
        o.collected = 0;
        while (give > 0) {
            int stack = Math.min(give, o.material.getMaxStackSize());
            Util.give(p, new ItemStack(o.material, stack));
            give -= stack;
        }
        double refund = 0;
        if (cancel && !o.done()) {
            refund = o.remaining() * o.priceEach;
            plugin.economy().deposit(p.getUniqueId(), refund);
            orders.remove(o);
        } else if (o.done()) {
            orders.remove(o);
        }
        save();
        plugin.economy().save();
        if (refund > 0) Util.send(p, "Order dibatalkan, uang &a" + Money.format(refund) + " &7dikembalikan.");
        else Util.send(p, "Item order sudah diambil.");
    }
}
