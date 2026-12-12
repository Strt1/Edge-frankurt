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
Tombol **Aktifkan mode game** meminta Android menjaga Wi-Fi dalam mode
performa latensi rendah melalui foreground service, sehingga tetap aktif saat
aplikasi ditutup. Mode ini hanya berdampak pada Wi-Fi, bergantung pada dukungan
perangkat, dan dapat menambah penggunaan baterai; mode ini tidak menjamin ping
game 8 ms. **Tes latensi** tetap merupakan pengukuran manual terpisah.

## Dashboard web

```sh
python3 -m http.server 8000
```

Buka <http://localhost:8000>.
