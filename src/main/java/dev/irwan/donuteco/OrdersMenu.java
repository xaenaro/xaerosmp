package dev.irwan.donuteco;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class OrdersMenu extends Menu {
    private final UUID owner; // null = semua order, non-null = order saya
    private final int page;
    private final int pages;
    private final List<OrderManager.Order> shown = new ArrayList<>();

    public OrdersMenu(DonutEco plugin, UUID owner, int page) {
        super(plugin);
        this.owner = owner;
        List<OrderManager.Order> all = owner != null ? plugin.orders().mine(owner) : plugin.orders().active();
        this.pages = Math.max(1, (int) Math.ceil(all.size() / 45.0));
        this.page = Math.min(Math.max(page, 0), pages - 1);
        create(54, owner != null ? "&6&lXaero SMP &8| Order Saya"
                : "&6&lXaero SMP &8| Orders (" + (this.page + 1) + "/" + pages + ")");

        for (int i = 0; i < 45; i++) {
            int idx = this.page * 45 + i;
            if (idx >= all.size()) break;
            OrderManager.Order o = all.get(idx);
            shown.add(o);
            inv.setItem(i, display(o, owner != null));
        }
        if (this.page > 0) inv.setItem(45, icon(Material.SPECTRAL_ARROW, "&7Halaman sebelumnya"));
        if (this.page < pages - 1) inv.setItem(53, icon(Material.SPECTRAL_ARROW, "&7Halaman berikutnya"));
        inv.setItem(49, owner != null
                ? icon(Material.CHEST, "&eSemua Orders")
                : icon(Material.ENDER_CHEST, "&eOrder Saya", "&7Ambil item & batalkan order"));
        inv.setItem(48, icon(Material.PAPER, "&6Buat order",
                "&f/orders create <item|hand> <jumlah> <harga/item>",
                "&7Contoh: &f/orders create diamond 64 500"));
        fill(45, 54);
    }

    private static ItemStack display(OrderManager.Order o, boolean mine) {
        ItemStack it = new ItemStack(o.material);
        ItemMeta m = it.getItemMeta();
        List<Component> lore = new ArrayList<>();
        lore.add(Util.c("&7Harga: &a" + Money.format(o.priceEach) + " &7/item"));
        if (mine) {
            lore.add(Util.c("&7Terisi: &f" + o.filled + "&7/&f" + o.amount));
            lore.add(Util.c("&7Siap diambil: &e" + o.collected));
            lore.add(Component.empty());
            lore.add(Util.c("&aKlik kiri &7ambil item"));
            if (!o.done()) lore.add(Util.c("&cKlik kanan &7batalkan & refund sisa"));
        } else {
            lore.add(Util.c("&7Pemesan: &f" + o.ownerName));
            lore.add(Util.c("&7Dibutuhkan: &f" + o.remaining() + "&7/&f" + o.amount));
            lore.add(Util.c("&7Total bayaran: &a" + Money.format(o.remaining() * o.priceEach)));
            lore.add(Component.empty());
            lore.add(Util.c("&aKlik untuk kirim item dari inventory"));
        }
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != inv) return;
        int slot = e.getSlot();

        if (slot < 45) {
            if (slot >= shown.size()) return;
            OrderManager.Order o = shown.get(slot);
            if (owner != null) {
                if (e.isLeftClick()) plugin.orders().claim(p, o, false);
                else if (e.isRightClick()) plugin.orders().claim(p, o, true);
                else return;
            } else {
                plugin.orders().fulfill(p, o);
            }
            new OrdersMenu(plugin, owner, page).open(p);
            return;
        }
        switch (slot) {
            case 45 -> { if (page > 0) new OrdersMenu(plugin, owner, page - 1).open(p); }
            case 53 -> { if (page < pages - 1) new OrdersMenu(plugin, owner, page + 1).open(p); }
            case 49 -> new OrdersMenu(plugin, owner != null ? null : p.getUniqueId(), 0).open(p);
            default -> {}
        }
    }
}
