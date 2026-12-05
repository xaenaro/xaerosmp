# Xaero SMP

Plugin all-in-one untuk Paper 26.2 (Java 25). IP: xaerosmp.mcsh.gg

## Ekonomi
/bal /pay (1k, 2.5m) /baltop /eco | /shop /sell | /ah | /orders | scoreboard (/sb)

## Utility
/sethome /home /delhome /homes | /spawn /setspawn | /tpa /tpahere /tpaccept /tpdeny | /back
/warp /warps /setwarp /delwarp | /rtp (alias /wild) | /daily | /kit | /msg /r
/stats /playtime /top <money|kills|playtime> | admin: /heal /feed /fly
Teleport pakai warmup 3 detik (batal kalau bergerak/kena damage), combat tag 20 detik
(logout saat combat = mati), reward kill + ambil % saldo korban, chat anti-spam.

## Crate & Amethyst
/keyall <crate> [jumlah]  -> kunci crate ke SEMUA pemain online
/crate set <tipe> (arahkan ke blok) | remove | give <player> <tipe> [jumlah] | list
Klik kanan blok crate pegang kunci = buka. Klik kiri = lihat isi.
Tool Amethyst: craft pakai Amethyst Block + Stick (bentuk sama seperti tool diamond),
atau /amethyst give <sword|pickaxe|axe|shovel|hoe|all> [player], atau dari Amethyst Crate.

## Anti cheat (heuristik)
speed, fly, timer, reach, killaura, autoclicker, nuker. Alert ke staff (/ac alerts),
VL turun otomatis, default hukuman = kick (atur punish-command di config).
/ac info <player> | reset <player> | reload. Bypass: permission donuteco.bypass.ac

## Deteksi hacked client & ESP
- Meteor/Wurst/LiquidBounce: probe translation key di sign tersembunyi (cek otomatis setelah join).
  Atur aksi (ALERT/KICK/COMMAND) dan daftar key di config `anticheat.client-detect`.
  Bisa dibypass kalau client memakai mod penyamar (mis. OpSec), jadi bukan jaminan.
- ESP murni (cuma menggambar di client) TIDAK bisa dideteksi server. Mitigasi:
  1) Anti-Xray bawaan Paper: config/paper-world-defaults.yml -> anticheat.anti-xray.enabled: true, engine-mode: 2
  2) Anti-ESP pemain: `anticheat.anti-esp.enabled: true` (sembunyikan pemain di balik tembok).

## Menu ESC
Tombol "Xaero SMP" di pause screen (juga quick actions, tombol G).

## Build
JDK 25 + Gradle 9.1+ (atau IntelliJ, task `build`):   gradle build
Hasil: build/libs/XaeroSMP-1.0.0.jar -> plugins/ server Paper 26.2.
Semua harga/crate/kit/anti cheat diatur di plugins/XaeroSMP/config.yml (/eco reload).
