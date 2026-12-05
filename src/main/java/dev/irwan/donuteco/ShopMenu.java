package dev.irwan.donuteco;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.Material;

import java.util.List;

public final class ShopMenu extends Menu {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private final List<ShopManager.Category> cats;

    public ShopMenu(DonutEco plugin) {
        super(plugin);
        this.cats = plugin.shop().categories();
        create(36, "&6&lXaero SMP &8| Shop");
        for (int i = 0; i < cats.size() && i < SLOTS.length; i++) {
            ShopManager.Category c = cats.get(i);
            inv.setItem(SLOTS[i], icon(c.icon(), c.title(), "&7" + c.items().size() + " item", "", "&eKlik untuk membuka"));
        }
        inv.setItem(31, icon(Material.GOLD_INGOT, "&6Tips",
                "&7Di dalam kategori:",
                "&aKlik kiri &7= beli 1",
                "&aShift+kiri &7= beli 1 stack",
                "&eKlik kanan &7= jual 1",
                "&eShift+kanan &7= jual semua"));
        fill(0, 36);
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != inv) return;
        for (int i = 0; i < cats.size() && i < SLOTS.length; i++) {
            if (SLOTS[i] == e.getSlot()) {
                new CategoryMenu(plugin, cats.get(i), 0).open(p);
                return;
            }
        }
    }
}
