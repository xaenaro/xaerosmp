package dev.irwan.donuteco;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class AuctionManager {
    public static final class Listing {
        public final UUID id;
        public final UUID seller;
        public final String sellerName;
        public final ItemStack item;
        public final double price;
        public final long expiresAt;

        public Listing(UUID id, UUID seller, String sellerName, ItemStack item, double price, long expiresAt) {
            this.id = id;
            this.seller = seller;
            this.sellerName = sellerName;
            this.item = item;
            this.price = price;
            this.expiresAt = expiresAt;
        }

        public boolean expired() { return System.currentTimeMillis() > expiresAt; }
    }

    private final DonutEco plugin;
    private final File file;
    private final List<Listing> listings = new ArrayList<>();

    public AuctionManager(DonutEco plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "auctions.yml");
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("listings");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                ItemStack it = sec.getItemStack(key + ".item");
                if (it == null) continue;
                listings.add(new Listing(
                        UUID.fromString(key),
                        UUID.fromString(Objects.requireNonNull(sec.getString(key + ".seller"))),
                        sec.getString(key + ".name", "?"),
                        it,
                        sec.getDouble(key + ".price"),
                        sec.getLong(key + ".expires")));
            } catch (IllegalArgumentException | NullPointerException ex) {
                plugin.getLogger().warning("Listing rusak dilewati: " + key);
            }
        }
    }

    /** Dipanggil setiap ada perubahan supaya item tidak hilang/dupe kalau server crash. */
    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Listing l : listings) {
            String p = "listings." + l.id;
            y.set(p + ".seller", l.seller.toString());
            y.set(p + ".name", l.sellerName);
            y.set(p + ".price", l.price);
            y.set(p + ".expires", l.expiresAt);
            y.set(p + ".item", l.item);
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan auctions.yml: " + ex.getMessage());
        }
    }

    public List<Listing> active() {
        List<Listing> out = new ArrayList<>();
        for (Listing l : listings) if (!l.expired()) out.add(l);
        out.sort((a, b) -> Long.compare(b.expiresAt, a.expiresAt));
        return out;
    }

    public List<Listing> mine(UUID seller) {
        List<Listing> out = new ArrayList<>();
        for (Listing l : listings) if (l.seller.equals(seller)) out.add(l);
        out.sort((a, b) -> Long.compare(b.expiresAt, a.expiresAt));
        return out;
    }

    public boolean exists(Listing l) { return listings.contains(l); }

    public void add(Player p, ItemStack item, double price) {
        long dur = plugin.getConfig().getLong("auction.duration-hours", 48) * 3_600_000L;
        listings.add(new Listing(UUID.randomUUID(), p.getUniqueId(), p.getName(), item.clone(), price,
                System.currentTimeMillis() + dur));
        save();
    }

    public void cancel(Player p, Listing l) {
        if (!listings.remove(l)) {
            Util.send(p, "&cListing sudah tidak ada.");
            return;
        }
        save();
        Util.give(p, l.item);
        Util.send(p, "Listing dibatalkan, item dikembalikan.");
    }

    public void buy(Player p, Listing l) {
        if (!listings.contains(l) || l.expired()) {
            Util.send(p, "&cListing sudah tidak tersedia.");
            return;
        }
        if (l.seller.equals(p.getUniqueId())) {
            Util.send(p, "&cTidak bisa membeli item sendiri.");
            return;
        }
        EconomyManager eco = plugin.economy();
        if (!eco.withdraw(p.getUniqueId(), l.price)) {
            Util.send(p, "&cUang kamu kurang. Butuh &a" + Money.format(l.price) + "&c.");
            return;
        }
        listings.remove(l);
        double tax = l.price * plugin.getConfig().getDouble("auction.tax-percent", 5) / 100.0;
        eco.deposit(l.seller, l.price - tax);
        save();
        eco.save();
        Util.give(p, l.item);
        Util.send(p, "Kamu membeli item dari &f" + l.sellerName + " &7seharga &a" + Money.format(l.price) + "&7.");
        Player sp = Bukkit.getPlayer(l.seller);
        if (sp != null) {
            Util.send(sp, "&f" + p.getName() + " &7membeli itemmu, kamu dapat &a" + Money.format(l.price - tax) + "&7.");
        }
    }
}
