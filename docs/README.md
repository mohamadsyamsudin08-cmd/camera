# Panduan Instalasi, Pairing, Keamanan & Pengujian — ADZKHA PRO REMOTE CAMERA

## 1. Instalasi & Konfigurasi Firebase
- Project Firebase & Cloud Firestore Enterprise sudah diprovisioning di `app/google-services.json` dan `app/src/main/res/values/firebase_applet_config.xml`.
- Rules keamanan terletak di `firestore.rules` dan sudah diuji dengan emulator lokal.
- Untuk mengaktifkan Email/Password atau Push Notification (FCM) tambahan, buka Firebase Console → Authentication / Cloud Messaging.

## 2. Deployment Server WebRTC STUN/TURN & Signaling
- Salin folder `backend/` ke VPS Linux Anda (Ubuntu 22.04/24.04).
- Install Coturn: `sudo apt install coturn`, edit `/etc/turnserver.conf` dari `backend/coturn/turnserver.conf`, ganti domain & secret.
- Jalankan signaling server di balik Nginx/Caddy TLS: `SIGNALING_SHARED_SECRET=<secret> npm start` di dalam `backend/`.
- Masukkan URL `turns://` dan `wss://` pada menu **Privacy & Security** di dalam aplikasi.

## 3. Panduan Pairing 2 HP
1. Masuk dengan akun Google yang sama di HP A (Camera Device) dan HP B (Remote Controller).
2. Di HP A: buka **Pairing QR → Buat QR Pairing** (berlaku 5 menit, sekali pakai).
3. Di HP B: buka **Pairing QR → Pindai QR (HP B)** lalu scan QR atau masukkan kode 6 karakter.
4. Di HP A: tekan **Setujui** pada banner permintaan pairing.
5. Kedua HP otomatis masuk **Trusted Device Mode** dengan kontrol jadwal, hak akses kamera depan/belakang, mikrofon, masa berlaku, dan tombol **Cabut Izin**.

## 4. Keamanan & Privasi
- Autentikasi: Google Sign-In via Jetpack Credential Manager + Zero-Trust Firestore Rules (isolasi per-UID).
- PIN Keamanan: di-hash dengan **SHA-256 + random salt** dan dibandingkan secara *constant-time*.
- Screen-Off Streaming: menggunakan Android Foreground Service (`camera|microphone`) dengan notifikasi permanen & tombol **STOP CAMERA** darurat.
- Aplikasi **tidak menyembunyikan** indikator privasi kamera/mikrofon bawaan Android.

## 5. Daftar Uji Multi-Perangkat (Wajib Dilakukan Sebelum Produksi)
Uji di perangkat fisik sebelum mengklaim kompatibilitas penuh pada Samsung, Xiaomi/Redmi/POCO, OPPO, Vivo, Realme, Infinix, Tecno, Motorola, Pixel, dan ASUS:
- Pairing 2 HP & banyak HP, persetujuan, dan penolakan.
- Kamera depan/belakang & penanganan saat kamera dipakai aplikasi lain.
- Layar terkunci (Screen-Off Streaming) & pembatasan optimasi baterai OEM.
- Perpindahan Wi-Fi ↔ Data Seluler & reconnect otomatis.
- Baterai lemah (< 15%), restart perangkat, pencabutan izin kamera, & pencabutan Trusted Device.
