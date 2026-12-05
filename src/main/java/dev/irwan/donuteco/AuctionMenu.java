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

public final class AuctionMenu extends Menu {
    private final UUID owner; // null = tampilan publik, non-null = "listing saya"
    private final int page;
    private final int pages;
    private final List<AuctionManager.Listing> shown = new ArrayList<>();

    public AuctionMenu(DonutEco plugin, UUID owner, int page) {
        super(plugin);
        this.owner = owner;
        List<AuctionManager.Listing> all = owner != null ? plugin.auctions().mine(owner) : plugin.auctions().active();
        this.pages = Math.max(1, (int) Math.ceil(all.size() / 45.0));
        this.page = Math.min(Math.max(page, 0), pages - 1);
        create(54, owner != null ? "&6&lXaero SMP &8| Listing Saya" : "&6&lXaero SMP &8| Auction (" + (this.page + 1) + "/" + pages + ")");

        for (int i = 0; i < 45; i++) {
            int idx = this.page * 45 + i;
            if (idx >= all.size()) break;
            AuctionManager.Listing l = all.get(idx);
            shown.add(l);
            inv.setItem(i, display(l, owner != null));
        }
        if (this.page > 0) inv.setItem(45, icon(Material.SPECTRAL_ARROW, "&7Halaman sebelumnya"));
        if (this.page < pages - 1) inv.setItem(53, icon(Material.SPECTRAL_ARROW, "&7Halaman berikutnya"));
        inv.setItem(49, owner != null
                ? icon(Material.CHEST, "&eKembali ke Auction House")
                : icon(Material.ENDER_CHEST, "&eListing Saya", "&7Lihat & batalkan listing kamu"));
        inv.setItem(48, icon(Material.PAPER, "&6Cara jual", "&7Pegang item lalu ketik", "&f/ah sell <harga>", "&7Contoh: &f/ah sell 1.5k"));
        fill(45, 54);
    }

    static ItemStack display(AuctionManager.Listing l, boolean mine) {
        ItemStack d = l.item.clone();
        ItemMeta m = d.getItemMeta();
        List<Component> old = m.lore();
        List<Component> lore = old == null ? new ArrayList<>() : new ArrayList<>(old);
        lore.add(Component.empty());
        lore.add(Util.c("&7Penjual: &f" + l.sellerName));
        lore.add(Util.c("&7Harga: &a" + Money.format(l.price)));
        if (l.expired()) {
            lore.add(Util.c("&cKedaluwarsa"));
            if (mine) lore.add(Util.c("&eKlik untuk ambil item"));
        } else {
            lore.add(Util.c("&7Sisa waktu: &f" + Util.duration(l.expiresAt - System.currentTimeMillis())));
            lore.add(Util.c(mine ? "&eKlik untuk batalkan & ambil item" : "&aKlik untuk beli"));
        }
        m.lore(lore);
        d.setItemMeta(m);
        return d;
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != inv) return;
        int slot = e.getSlot();

        if (slot < 45) {
            if (slot >= shown.size()) return;
            AuctionManager.Listing l = shown.get(slot);
            if (!plugin.auctions().exists(l)) {
                new AuctionMenu(plugin, owner, page).open(p);
                return;
            }
            if (owner != null) {
                plugin.auctions().cancel(p, l);
                new AuctionMenu(plugin, owner, page).open(p);
            } else {
                new ConfirmMenu(plugin, l, page).open(p);
            }
            return;
        }
        switch (slot) {
            case 45 -> { if (page > 0) new AuctionMenu(plugin, owner, page - 1).open(p); }
            case 53 -> { if (page < pages - 1) new AuctionMenu(plugin, owner, page + 1).open(p); }
            case 49 -> new AuctionMenu(plugin, owner != null ? null : p.getUniqueId(), 0).open(p);
            default -> {}
        }
    }
}
