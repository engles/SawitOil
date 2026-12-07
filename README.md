# SawitNiaga Admin — Aplikasi Android (Kotlin & Jetpack Compose)

Aplikasi Android native berbasis **Kotlin, Jetpack Compose, dan Material 3** yang terhubung langsung ke server **Python Flask** untuk:
1. **Pantau Orderan Masuk & Notifikasi Real-Time** — Polling notifikasi & orderan berkala, notifikasi lokal Android (`NotificationManager`) + badge lonceng saat orderan baru masuk, filter status (`Semua`, `Baru`, `Diproses`, `Dikirim`, `Selesai`), detail item, tombol proses/kirim/selesai/batal, serta hapus semua order.
2. **Laporan Orderan** — Rekap omzet (harga jual), total liter minyak goreng, jumlah transaksi, laba order selesai (jual - beli), rincian metode pembayaran, dan rekapitulasi setoran kas per periode (`Hari Ini`, `7 Hari`, `Bulan Ini`, `Semua`).
3. **Menu Setoran** — Pantau tagihan kas yang belum disetor (basis harga beli), catat setoran kurir/kasir, verifikasi setoran, dan hapus/bersihkan riwayat setoran.
4. **Produk Minyak Goreng** — Tambah, edit, dan hapus varian kemasan minyak goreng (harga beli, harga jual, liter, stok, kategori, SKU) langsung dari Android agar otomatis sinkron dengan form order.

## Pengaturan Server

Secara default, aplikasi menggunakan `http://10.0.2.2:5000` untuk terhubung ke server Flask lokal dari emulator Android. Untuk mengganti alamat server (misalnya IP LAN komputer saat menggunakan perangkat fisik), tekan ikon server di pojok kanan atas aplikasi dan masukkan URL API yang sesuai (tersimpan otomatis menggunakan DataStore).
