# Etalase Web SARAMA ECOSYSTEM — Firebase Hosting (`https://saramahub.web.app`)

Single Page Application (SPA) etalase & katalog produk jadi **Toko Sarama / Coders Gabut** (Tailwind CSS CDN + Google Fonts `Plus Jakarta Sans` + SVG inline, tema Dark Obsidian) dilengkapi demo interaktif ringan **Sarama SmartKey**.

## URL Hosting (Firebase Project: `sarama-autora`)
- **URL Resmi Utama (`site: saramahub`)**: https://saramahub.web.app/
- Hosting kini fokus hanya ke **1 site resmi (`saramahub`)**. *(Jangan hapus proyek Firebase `sarama-autora` karena site `saramahub` berada di dalam proyek tersebut.)*

## Struktur File (`website/`)
- `public/index.html` — SPA berisi 5 tab tanpa reload:
  1. **Beranda** (hero, grid 2×2 simetris 4 kategori produk, 4 keunggulan)
  2. **InfoDesaDigital** (portal web layanan & informasi desa)
  3. **JWS Masjid** (display jam waktu sholat & iqomah)
  4. **SmartIoT** (kontrol kelistrikan multi-channel + saklar fisik manual)
  5. **Sarama SmartKey** (3 varian resmi: **Bikora**, **Bikora Pro**, **Autora Pro**, kontainer demo `#smartkey-demo`, alur pemakaian, & tabel perbandingan 13 baris)
- `public/demo-smartkey.js` — Simulasi interaktif ringan khusus etalase untuk **Bikora**, **Bikora Pro**, dan **Autora Pro** (tanpa kode modul internal).
- `public/img/motor.webp` — Gambar motor untuk peragaan demo.
- `public/img/mobil.webp` — Gambar mobil untuk peragaan demo.
- `firebase.json` — Konfigurasi tunggal untuk `site: saramahub` (SPA rewrite, `Cache-Control: no-cache, no-store, must-revalidate`, dan header keamanan `CSP`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`).
- `.firebaserc` — Target default proyek Firebase `sarama-autora`.

## Perintah Deploy (Windows PowerShell)
```powershell
Set-Location e:\AUTORA\website
npx.cmd --yes firebase-tools deploy --only hosting
```

## Opsional: Matikan Site Default Lama (`sarama-autora.web.app`)
Jika tautan lama belum pernah dibagikan dan Anda ingin menonaktifkannya secara manual di Firebase:
```powershell
Set-Location e:\AUTORA\website
npx.cmd --yes firebase-tools hosting:disable --site sarama-autora
```

## Catatan Keamanan
- Hanya folder `website/public/` yang diunggah ke Firebase Hosting.
- Demo interaktif berjalan murni di browser sebagai peragaan etalase tanpa memuat kode inti perangkat.
- Tidak mencantumkan nama chip/istilah teknis internal maupun nomor versi perangkat lunak di halaman publik.
