package dev.irwan.donuteco;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.keys.DialogKeys;
import io.papermc.paper.registry.keys.tags.DialogTagKeys;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;

/**
 * ESC tidak bisa dicegat oleh plugin server. Yang bisa: menambahkan tombol "Xaero SMP"
 * di pause screen (menu ESC) lewat Dialog API. Tombol yang sama juga muncul di quick actions (tombol G).
 */
public final class XaeroBootstrap implements PluginBootstrap {

    private static ActionButton btn(String label, NamedTextColor color, String tooltip, String command) {
        return ActionButton.create(
                Component.text(label, color),
                Component.text(tooltip),
                200,
                DialogAction.staticAction(ClickEvent.runCommand(command)));
    }

    @Override
    public void bootstrap(BootstrapContext context) {
        var key = DialogKeys.create(Key.key("xaero:menu"));

        // 1) daftarkan dialognya
        context.getLifecycleManager().registerEventHandler(RegistryEvents.DIALOG.compose().newHandler(event ->
                event.registry().register(key, builder -> builder
                        .base(DialogBase.builder(
                                Component.text("Xaero SMP", NamedTextColor.GOLD, TextDecoration.BOLD)).build())
                        .type(DialogType.multiAction(
                                List.of(
                                        btn("Shop", NamedTextColor.GREEN, "Beli & jual item", "/shop"),
                                        btn("Sell", NamedTextColor.YELLOW, "Jual item cepat", "/sell"),
                                        btn("Auction House", NamedTextColor.GOLD, "Pasar antar pemain", "/ah"),
                                        btn("Spawn", NamedTextColor.AQUA, "Teleport ke spawn", "/spawn"),
                                        btn("RTP", NamedTextColor.AQUA, "Teleport acak", "/rtp"),
                                        btn("Daily", NamedTextColor.YELLOW, "Klaim hadiah harian", "/daily"),
                                        btn("Orders", NamedTextColor.GREEN, "Jual item ke permintaan pemain", "/orders"),
                                        btn("Listing Saya", NamedTextColor.AQUA, "Listing auctionmu", "/ah mine"),
                                        btn("Saldo", NamedTextColor.WHITE, "Cek uangmu", "/bal"),
                                        btn("Top Saldo", NamedTextColor.LIGHT_PURPLE, "Leaderboard uang", "/baltop")),
                                ActionButton.create(Component.text("Tutup", NamedTextColor.RED), null, 200, null),
                                2))
                )));

        // 2) pasang ke tombol pause screen (ESC) dan quick actions (G)
        context.getLifecycleManager().registerEventHandler(
                LifecycleEvents.TAGS.postFlatten(RegistryKey.DIALOG).newHandler(event -> {
                    var registrar = event.registrar();
                    registrar.addToTag(DialogTagKeys.PAUSE_SCREEN_ADDITIONS, List.of(key));
                    registrar.addToTag(DialogTagKeys.QUICK_ACTIONS, List.of(key));
                }));
    }
}
