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
Aplikasi hanya mengukur latensi saat tombol tes ditekan; tidak ada pemantauan
berulang atau layanan latar belakang. Sasaran 8 ms bukan jaminan dan aplikasi
tidak dapat mengatur latensi game atau jaringan.

## Dashboard web

```sh
python3 -m http.server 8000
```

Buka <http://localhost:8000>.
