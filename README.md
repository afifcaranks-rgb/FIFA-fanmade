# Jungle Tag (Android fanmade)

Prototipe game tag 3D Android yang memakai locomotion ayun-tangan versi kontrol layar sentuh. Karakternya gorila kartun orisinal dengan badan kekar, tangan besar, dan lengan panjang untuk animasi ayunan. Bot yang mendekat dapat menarik lengan secara elastis; lengan tampak lemas sebentar lalu pulih dengan efek bintang non-grafis. Arena, karakter, dan UI dibuat secara prosedural; proyek ini bukan produk resmi Gorilla Tag dan tidak menyertakan model, peta, atau audio aslinya. Game memakai ambience hutan orisinal yang berulang dan efek suara untuk lompatan, tag, dan item. Audio WAV dibuat dari generator di `scripts/generate_forest_audio.cpp` dan dipakai langsung oleh aplikasi, bukan file pengisi ukuran.

## Jalankan

Buka folder ini di Android Studio, sinkronkan Gradle, lalu jalankan konfigurasi `app` pada perangkat Android landscape.

## Multiplayer online

Client Android membutuhkan alamat server WebSocket. Jalankan server prototipe dengan Node.js:

```bash
cd server
npm install
npm start
```

Server mendengarkan pada port `8080` (atau nilai environment `PORT`) dan dapat dijalankan langsung atau lewat `server/Dockerfile`. Deploy di host publik di belakang TLS/reverse proxy, lalu masukkan alamat `wss://...`. Untuk pengujian lokal, masukkan alamat `ws://IP-HOST:8080`.

Menu utama dapat membuat room atau bergabung memakai kode. Di dalam arena, dekati komputer 3D dan tekan **KOMPUTER** untuk membuka lobby: nama profil, membuat/bergabung room, melihat leaderboard, memilih warna, dan memulai ranked. Ranked **Obby** adalah balapan melewati empat checkpoint (minimal 2 pemain); ranked **Infeksi** dimulai dengan satu pemain terinfeksi dan pemain terakhir yang bertahan menang (minimal 3 pemain). Pemenang mendapat 10 rank point, tanpa pengurangan poin saat kalah; match dibatasi 3 menit. Kode room bisa dibuat otomatis atau ditentukan sendiri. Profil, rank point, dan skor tag disimpan server di `server/data/profiles.json`; atur `DATA_DIR` untuk memilih lokasi penyimpanan persisten pada host. ID profil disimpan lokal di perangkat, jadi ini belum merupakan sistem akun yang bisa dipulihkan lintas perangkat. Server contoh ini juga belum memiliki moderasi atau proteksi anti-cheat untuk produksi.

## Kontrol

- Joystick **TANGAN KIRI/KANAN**: gerakkan tangan dan bergerak
- **LOMPAT**: lompat
- **TAG**: tag bot atau pemain online yang dekat
- **ITEM**: ambil/lepas buah di hutan
- Tahan **PANJAT ATAS/BAWAH** saat dekat pohon untuk memanjat
- Dekati komputer 3D di arena, lalu tekan **KOMPUTER** untuk mengelola profil/lobby, melihat leaderboard, atau mengganti warna gorila
- Ambience hutan dan efek suara diputar selama permainan; audio berhenti sementara saat aplikasi berada di background

## Audio aset

Untuk membuat ulang ambience dan efek suara orisinal, gunakan compiler C++17:

```bash
g++ -std=c++17 -O3 scripts/generate_forest_audio.cpp -o /tmp/generate_forest_audio
/tmp/generate_forest_audio
```

Generator menyimpan WAV stereo di `app/src/main/res/raw/`; ambience berdurasi 8 menit 30 detik agar dapat diputar sebagai loop panjang tanpa cepat berulang.
