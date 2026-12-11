# ub-stealth-proxy

Proxy WireGuard *userspace* khusus Windows untuk mengakses layanan internal Universitas Brawijaya (`*.ub.ac.id`) **tanpa virtual network adapter, tanpa hak akses Administrator, dan tanpa ikon VPN di system tray**.

---

## Cara Kerja Singkat

1. **WireGuard Userspace (`wireproxy`):** Aplikasi membaca file `.conf` WireGuard milikmu secara *in-memory* (file asli tidak pernah diubah) dan membuka proxy SOCKS5 lokal di `127.0.0.1:10808` tanpa memasang driver/adapter jaringan Windows.
2. **Split-Tunnel via PAC (`ub.pac`):** Server HTTP lokal menyajikan file Proxy Auto-Config (`/ub.pac`) dan mendaftarkannya sementara ke pengaturan proxy Windows (`AutoConfigURL`).
3. **Hanya `*.ub.ac.id`:** Trafik menuju `ub.ac.id` dan `*.ub.ac.id` dibelokkan lewat VPN UB, sedangkan situs lain (Google, YouTube, GitHub, dll.) langsung lewat koneksi internet normal (`DIRECT`).
4. **Cleanup Otomatis:** Saat aplikasi ditutup lewat menu tray **Keluar** atau sinyal sistem, pengaturan `AutoConfigURL` di Registry Windows otomatis dihapus sehingga koneksi internetmu kembali normal.

---

## Download

Unduh file rilis terbaru sesuai perangkatmu melalui halaman Releases:

- **Windows (`amd64`):** `ub-stealth-proxy-windows-amd64.exe`
- **Android (`arm64-v8a` & `armeabi-v7a`):** `ub-stealth-proxy-android-universal.apk`

👉 **[Download di GitHub Releases](https://github.com/singongo-hhh/ub-stealth-proxy/releases)**

---

## Cara Mengambil File Konfigurasi dari `vpn.ub.ac.id`

1. Buka **[https://vpn.ub.ac.id](https://vpn.ub.ac.id)** dan login menggunakan akun **SSO UB** (IAM UB).
2. Pilih menu pembuatan konfigurasi manual (**Manual Configuration / WireGuard**).
3. Pastikan protokol yang dipilih adalah **WireGuard (UDP)** (bukan OpenVPN/TCP).
4. Unduh file konfigurasi `.conf` ke komputermu (misalnya di folder `Downloads`).

> ⏳ **Pengingat Penting:** Konfigurasi WireGuard dari eduVPN `vpn.ub.ac.id` memiliki masa berlaku **30 hari**. Setelah 30 hari (atau jika koneksi gagal terhubung), unduh file `.conf` baru dari `vpn.ub.ac.id` lalu pilih melalui menu tray **"Ganti File .conf"**.

---

## Cara Menjalankan

1. Jalankan `ub-stealth-proxy-windows-amd64.exe` (atau *drag-and-drop* file `.conf` langsung ke file `.exe`).
2. Jika belum ada konfigurasi tersimpan, jendela **Pilih File Konfigurasi WireGuard (`.conf`)** akan muncul otomatis. Pilih file `.conf` yang sudah kamu unduh dari `vpn.ub.ac.id`.
3. Aplikasi akan menyalin konfigurasi tersebut secara lokal ke `%APPDATA%\ub-stealth-proxy\active.conf` agar di pemakaian berikutnya kamu tidak perlu memilih ulang.
4. Urutan prioritas pencarian file `.conf`:
   - Argumen CLI atau file yang di-*drag-and-drop* ke `.exe`
   - File `*.conf` pertama di dalam folder `./config/` sebelah `.exe`
   - File tersimpan di `%APPDATA%\ub-stealth-proxy\active.conf`
   - Dialog pilih file Windows (jika ketiga di atas belum ada)
5. Ikon aplikasi akan muncul di **System Tray** (pojok kanan bawah taskbar) dengan menu:
   - **Status: Aktif (...)**
   - **Ganti File .conf** — memilih ulang file `.conf` baru tanpa menutup aplikasi
   - **Keluar** — memutus tunnel dan membersihkan pengaturan proxy Windows secara otomatis

---

## Catatan Pengaturan Browser

- **Google Chrome, Microsoft Edge, dan Brave:** Otomatis mengikuti pengaturan PAC Windows secara langsung tanpa perlu *restart* browser.
- **Mozilla Firefox:** Secara bawaan Firefox kadang tidak mengikuti proxy sistem Windows. Ubah pengaturannya di:
  `Settings` → `General` → `Network Settings` → pilih **`Use system proxy settings`**.

---

## Mengatasi Peringatan Windows SmartScreen

Karena executable ini belum memiliki sertifikat *code-signing* komersial, Windows Defender SmartScreen dapat menampilkan peringatan **"Windows protected your PC"** saat pertama kali dijalankan:

1. Klik teks **`More info`** (atau *Info selengkapnya*).
2. Klik tombol **`Run anyway`** (atau *Tetap jalankan*).

Kamu juga selalu bisa memeriksa kode sumber atau membangun ulang `.exe` sendiri dari repositori ini menggunakan Go (`CGO_ENABLED=0`).

---

## Panduan Android (UB Stealth Browser — Tanpa Ikon VPN)

Aplikasi Android **UB Stealth Browser** menjalankan binary userspace WireGuard (`libwireproxy.so`) secara internal dan mengarahkan trafik **khusus WebView di dalam aplikasi** melalui `ProxyController` (`127.0.0.1:18081`). Karena tidak memakai `VpnService`:
- Tidak ada ikon kunci VPN di status bar Android.
- Aplikasi lain di HP tetap berjalan normal tanpa melewati terowongan UB.

### Cara Instal & Menggunakan di Android

1. Unduh **`ub-stealth-proxy-android-universal.apk`** dari [GitHub Releases](https://github.com/singongo-hhh/ub-stealth-proxy/releases).
2. Buka file `.apk` tersebut di HP Android kamu; jika diminta, aktifkan izin **Install unknown apps** untuk browser/file manager yang dipakai.
3. Siapkan file `.conf` **WireGuard (UDP)** dari `vpn.ub.ac.id` (ingat masa berlaku 30 hari).
4. Buka aplikasi **UB Stealth Browser**, ketuk **"Import File .conf (WireGuard)"**, lalu pilih file `.conf` dari penyimpanan HP.
5. Tunggu hingga indikator status di pojok kiri atas berwarna **hijau**, lalu gunakan pintasan cepat **Brone**, **SIAM**, atau **Gapura** (mendukung upload tugas & unduh PDF materi langsung).
6. Jika masa berlaku config 30 hari habis, ketuk **Ganti .conf** di bar atas untuk mengimpor file baru.
