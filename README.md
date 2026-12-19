# NinjaKeys

Keyboard Android (IME) bergaya Gboard dengan mode **Ninjargon** (tulisan Ninjago).

## Fitur
- QWERTY, shift (ketuk dua kali = caps lock), simbol 2 halaman, baris angka opsional
- Tekan lama huruf baris atas = angka, tekan lama hapus = hapus terus, geser spasi = pindah kursor
- Saran kata Indonesia + English (20 ribu kata masing-masing), belajar kata baru dari ketikanmu
- Huruf besar otomatis, spasi dua kali = titik, tombol Enter menyesuaikan aksi kolom (Cari/Kirim/Go...)
- Panel emoji (kategori + terakhir dipakai), riwayat clipboard
- 7 tema (Gelap, Terang, Api, Petir, Es, Bumi, Energi), tinggi keyboard, mode satu tangan
- Getar/suara tombol, popup huruf, tidak menyaring saran di kolom password
- Mode Ninjargon: tombol bintang ninja di sebelah kiri spasi (tekan lama = ganti keyboard)
- Teks dari clipboard yang ditandai sensitif (mis. dari password manager) tidak disimpan di riwayat

Belum ada: ketik geser (swipe), ketik suara (mic), autocorrect.
Tekan lama koma = `?`, tekan lama titik = `!`. Pengaturan ada di ikon roda gigi di atas keyboard.

## Build APK dari HP (GitHub Actions)
Di Termux:

    pkg install unzip git gh
    unzip NinjaKeys.zip && cd NinjaKeys
    gh auth login
    git init && git add . && git commit -m "NinjaKeys"
    gh repo create ninjakeys --private --source=. --push

Buka repo di GitHub, tab **Actions**, tunggu "Build APK" hijau (5-10 menit), lalu unduh artifact
**NinjaKeys-apk** (isinya `app-debug.apk`), ekstrak, dan install.

Kalau build gagal, salin log error dari langkah "Build debug APK" dan kirim ke Claude.

## Pasang
1. Buka app NinjaKeys, tekan "1. Aktifkan NinjaKeys", nyalakan switch-nya.
2. Tekan "2. Pilih NinjaKeys sebagai keyboard".

## Soal Ninjargon
Glyph asli Ninjargon bukan bagian Unicode dan tidak ada font resminya. Jadi:
- **Rune Unicode** (bawaan): huruf diganti karakter Runic (U+16A0-U+16EA), tampil di semua app.
  Ini pengganti bergaya rune, bukan glyph asli. Kalau tampil kotak kosong, HP-mu belum punya font Runic.
- **Huruf Latin**: tetap huruf biasa. Taruh font Ninjargon milikmu sebagai
  `app/src/main/assets/fonts/ninjargon.ttf` sebelum build; tombol akan memakainya, dan teks tampil
  sebagai Ninjargon di aplikasi yang memakai font itu.

Ubah lewat app NinjaKeys, bagian Ninjargon.


## Ninjargon edition update

- Keyboard letter keys and suggestion labels are rendered with the built-in Ninjargon rune mapping. If `app/src/main/assets/fonts/ninjargon.ttf` is supplied, the view uses that font instead.
- Emoji panel and emoji key have been removed. The former bottom-row shortcut now opens Clipboard.
- Clipboard history supports pin/unpin (long-press an item), clear unpinned items, and clear all items from Settings. Data stays in local SharedPreferences.
- Settings has been reorganized into Gboard-style sections for appearance, typing, Ninjargon output, and clipboard.
- The keyboard can display Ninjargon while outputting either Ninjargon rune characters or Latin text, configurable in Settings.
