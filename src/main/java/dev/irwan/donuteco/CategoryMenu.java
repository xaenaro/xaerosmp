package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class CategoryMenu extends Menu {
    private final ShopManager.Category cat;
    private final int page;

    public CategoryMenu(DonutEco plugin, ShopManager.Category cat, int page) {
        super(plugin);
        this.cat = cat;
        this.page = page;
        int maxPage = Math.max(0, (cat.items().size() - 1) / 45);
        create(54, cat.title() + " &8(" + (page + 1) + "/" + (maxPage + 1) + ")");

        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= cat.items().size()) break;
            ShopManager.ShopItem si = cat.items().get(idx);
            ItemStack it = new ItemStack(si.material());
            ItemMeta m = it.getItemMeta();
            List<Component> lore = new ArrayList<>();
            lore.add(Util.c(si.buy() > 0 ? "&7Beli: &a" + Money.format(si.buy()) : "&8Tidak dijual"));
            lore.add(Util.c(si.sell() > 0 ? "&7Jual: &e" + Money.format(si.sell()) : "&8Tidak bisa dijual"));
            lore.add(Component.empty());
            lore.add(Util.c("&aKlik kiri &7beli 1 &8| &aShift+kiri &7beli stack"));
            lore.add(Util.c("&eKlik kanan &7jual 1 &8| &eShift+kanan &7jual semua"));
            m.lore(lore);
            it.setItemMeta(m);
            inv.setItem(i, it);
        }
        inv.setItem(45, icon(Material.ARROW, "&cKembali"));
        if (page > 0) inv.setItem(48, icon(Material.SPECTRAL_ARROW, "&7Halaman sebelumnya"));
        if (page < maxPage) inv.setItem(50, icon(Material.SPECTRAL_ARROW, "&7Halaman berikutnya"));
        fill(45, 54);
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != inv) return;
        int slot = e.getSlot();
        int maxPage = Math.max(0, (cat.items().size() - 1) / 45);

        if (slot < 45) {
            int idx = page * 45 + slot;
            if (idx >= cat.items().size()) return;
            ShopManager.ShopItem si = cat.items().get(idx);
            ClickType t = e.getClick();
            switch (t) {
                case LEFT -> plugin.shop().buy(p, si, 1);
                case SHIFT_LEFT -> plugin.shop().buy(p, si, si.material().getMaxStackSize());
                case RIGHT -> plugin.shop().sell(p, si, 1);
                case SHIFT_RIGHT -> plugin.shop().sell(p, si, -1);
                default -> {}
            }
            return;
        }
        switch (slot) {
            case 45 -> new ShopMenu(plugin).open(p);
            case 48 -> { if (page > 0) new CategoryMenu(plugin, cat, page - 1).open(p); }
            case 50 -> { if (page < maxPage) new CategoryMenu(plugin, cat, page + 1).open(p); }
            default -> {}
        }
    }
}
