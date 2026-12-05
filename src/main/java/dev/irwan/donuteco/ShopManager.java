package dev.irwan.donuteco;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;

public final class ShopManager {
    public record ShopItem(Material material, double buy, double sell) {}
    public record Category(String id, String title, Material icon, List<ShopItem> items) {}

    private final DonutEco plugin;
    private final List<Category> categories = new ArrayList<>();
    private final Map<Material, Double> sellPrices = new HashMap<>();

    public ShopManager(DonutEco plugin) { this.plugin = plugin; }

    public List<Category> categories() { return categories; }

    public double sellPrice(Material m) { return sellPrices.getOrDefault(m, 0.0); }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }

    public void load() {
        categories.clear();
        sellPrices.clear();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("shop.categories");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            String base = "shop.categories." + id;
            Material icon = Material.matchMaterial(plugin.getConfig().getString(base + ".icon", "CHEST"));
            if (icon == null) icon = Material.CHEST;
            List<ShopItem> items = new ArrayList<>();
            for (Map<?, ?> m : plugin.getConfig().getMapList(base + ".items")) {
                Material mat = Material.matchMaterial(String.valueOf(m.get("material")));
                if (mat == null || !mat.isItem()) {
                    plugin.getLogger().warning("Material tidak valid di shop." + id + ": " + m.get("material"));
                    continue;
                }
                double buy = num(m.get("buy"));
                double sell = num(m.get("sell"));
                items.add(new ShopItem(mat, buy, sell));
                if (sell > 0) sellPrices.merge(mat, sell, Math::max);
            }
            categories.add(new Category(id, plugin.getConfig().getString(base + ".title", id), icon, items));
        }
    }

    private static boolean plain(ItemStack s, Material m) {
        return s != null && s.getType() == m && !s.hasItemMeta();
    }

    public void buy(Player p, ShopItem it, int qty) {
        if (it.buy() <= 0) {
            Util.send(p, "&cItem ini tidak dijual.");
            return;
        }
        double cost = it.buy() * qty;
        EconomyManager eco = plugin.economy();
        if (!eco.withdraw(p.getUniqueId(), cost)) {
            Util.send(p, "&cUang kamu kurang. Butuh &a" + Money.format(cost) + "&c.");
            return;
        }
        Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack(it.material(), qty));
        int leftover = left.values().stream().mapToInt(ItemStack::getAmount).sum();
        if (leftover > 0) eco.deposit(p.getUniqueId(), it.buy() * leftover);
        int bought = qty - leftover;
        if (bought <= 0) {
            Util.send(p, "&cInventory kamu penuh.");
        } else {
            Util.send(p, "Beli &f" + bought + "x " + it.material().name() + " &7seharga &a" + Money.format(it.buy() * bought));
            if (leftover > 0) Util.send(p, "&eInventory penuh, sebagian uang dikembalikan.");
        }
    }

    /** qty < 0 = jual semua */
    public void sell(Player p, ShopItem it, int qty) {
        if (it.sell() <= 0) {
            Util.send(p, "&cItem ini tidak bisa dijual.");
            return;
        }
        PlayerInventory inv = p.getInventory();
        int have = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (plain(s, it.material())) have += s.getAmount();
        }
        int n = qty < 0 ? have : Math.min(qty, have);
        if (n <= 0) {
            Util.send(p, "&cKamu tidak punya item itu.");
            return;
        }
        int remaining = n;
        for (int i = 0; i < 36 && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!plain(s, it.material())) continue;
            int take = Math.min(remaining, s.getAmount());
            remaining -= take;
            if (take == s.getAmount()) inv.setItem(i, null);
            else s.setAmount(s.getAmount() - take);
        }
        double gain = it.sell() * n;
        plugin.economy().deposit(p.getUniqueId(), gain);
        Util.send(p, "Jual &f" + n + "x " + it.material().name() + " &7dapat &a" + Money.format(gain));
    }
}
