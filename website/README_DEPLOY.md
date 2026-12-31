# Etalase Web SARAMA ECOSYSTEM — Firebase Hosting (`https://saramahub.web.app`)

Single Page Application (SPA) etalase & katalog produk jadi **Toko Sarama / Coders Gabut** dalam satu file **`public/index.html`** (Tailwind CSS CDN + Google Fonts `Plus Jakarta Sans` + SVG inline, tema Dark Obsidian).

## URL Hosting (Firebase Project: `sarama-autora`)
- **URL Resmi Utama (`site: saramahub`)**: https://saramahub.web.app/
- **URL Lama (`site: sarama-autora`)**: https://sarama-autora.web.app/ (otomatis `301 redirect` ke `https://saramahub.web.app`)

## Struktur File (`website/`)
- `public/index.html` — Satu file SPA berisi 5 tab tanpa reload:
  1. **Beranda** (hero, grid 2×2 simetris 4 kategori produk, 4 keunggulan)
  2. **InfoDesaDigital** (portal web layanan & informasi desa)
  3. **JWS Masjid** (display jam waktu sholat & iqomah)
  4. **SmartIoT** (kontrol kelistrikan multi-channel + saklar fisik manual)
  5. **Sarama SmartKey** (3 varian resmi: **Bikora**, **Bikora Pro**, **Autora Pro** + tabel perbandingan 11 baris)
- `firebase.json` — Konfigurasi multi-site (`saramahub` SPA rewrite + `sarama-autora` 301 redirect), `Cache-Control: no-cache, no-store, must-revalidate`, dan header keamanan (`CSP`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`).
- `.firebaserc` — Target default proyek Firebase `sarama-autora`.

## Perintah Deploy (Windows PowerShell)
```powershell
Set-Location e:\AUTORA\website
npx.cmd --yes firebase-tools deploy --only hosting
```

## Catatan Keamanan
- Hanya folder `website/public/` (`index.html`) yang diunggah ke Firebase Hosting.
- Tidak mencantumkan nama chip/istilah hardware internal maupun nomor versi perangkat lunak di halaman publik.
