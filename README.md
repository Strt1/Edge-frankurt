# Edge Frankfurt

Dashboard web dan aplikasi Android untuk mengukur HTTP round-trip time (RTT) ke
Cloudflare edge. Aplikasi menampilkan kode POP aktual, misalnya `FRA` jika jaringan
Anda dirutekan ke Frankfurt. Target 8 ms adalah sasaran, bukan jaminan; hasil
bergantung pada lokasi, koneksi, dan rute jaringan. Pengukuran ini bukan ICMP ping.

## Android debug APK

Dengan Android SDK terpasang, dari folder `android/` jalankan:

```sh
./gradlew assembleDebug
```

APK tersedia di `android/app/build/outputs/apk/debug/app-debug.apk`.
Gunakan tombol **Aktifkan monitor** untuk menjalankan pemantauan latensi dengan
notifikasi tetap saat layar aplikasi ditutup. Tekan **Hentikan monitor** untuk
mematikannya. Android atau mode hemat baterai dapat membatasi aktivitas jaringan
latar belakang; aplikasi yang dihentikan paksa juga tidak dapat melanjutkan
pemantauan sampai dibuka kembali.

## Dashboard web

```sh
python3 -m http.server 8000
```

Buka <http://localhost:8000>.
