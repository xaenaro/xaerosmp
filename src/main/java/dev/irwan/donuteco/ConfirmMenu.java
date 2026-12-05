package dev.irwan.donuteco;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class ConfirmMenu extends Menu {
    private final AuctionManager.Listing listing;
    private final int backPage;

    public ConfirmMenu(DonutEco plugin, AuctionManager.Listing listing, int backPage) {
        super(plugin);
        this.listing = listing;
        this.backPage = backPage;
        create(27, "&6&lXaero SMP &8| Konfirmasi");
        inv.setItem(13, AuctionMenu.display(listing, false));
        inv.setItem(11, icon(Material.LIME_CONCRETE, "&a&lBELI", "&7Harga: &a" + Money.format(listing.price)));
        inv.setItem(15, icon(Material.RED_CONCRETE, "&c&lBATAL"));
        fill(0, 27);
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != inv) return;
        switch (e.getSlot()) {
            case 11 -> {
                plugin.auctions().buy(p, listing);
                new AuctionMenu(plugin, null, backPage).open(p);
            }
            case 15 -> new AuctionMenu(plugin, null, backPage).open(p);
            default -> {}
        }
    }
}
