# Edge Frankfurt

Dashboard ringan untuk mengukur waktu respons HTTP dari browser ke endpoint edge.
Target 8 ms ditampilkan sebagai sasaran visual, bukan jaminan: hasil bergantung pada
lokasi, perangkat, koneksi, dan rute jaringan. Pengukuran ini bukan ICMP `ping`.

## Menjalankan

Tidak perlu memasang dependensi. Dari folder proyek, jalankan:

```sh
python3 -m http.server 8000
```

Buka <http://localhost:8000>. Gunakan endpoint HTTPS yang Anda percaya dan boleh
Anda ukur. Browser melakukan satu permintaan setiap dua detik saat pemantauan aktif.
