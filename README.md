# Serial Monitor Android (USB OTG)

Aplikasi **USB OTG Serial Monitor** untuk Android berbasis **Kotlin** dan **Jetpack Compose (Material 3)**. Dirancang untuk berkomunikasi langsung dengan mikrokontroler (ESP32, Arduino, STM32, RP2040), modul IoT, maupun port UART STB/router langsung dari HP atau Android STB tanpa memerlukan PC.

---

## Tangkapan Layar

| Tampilan Utama Terminal | Terminal dengan Input Keyboard |
| :---: | :---: |
| <img src="docs/screenshots/terminal-main.png" width="280" alt="Tampilan Utama Terminal Serial Monitor" /> | <img src="docs/screenshots/terminal-keyboard.png" width="280" alt="Terminal dengan Keyboard Terbuka" /> |

> **Catatan:** Anda dapat langsung mengetuk status baud rate di header (`115200 bps • 8N1`) untuk membuka panel pengaturan port (baud rate, data/stop bits, parity, DTR/RTS, dan tampilan log).

---

## Cara Kerja dengan HP / Android STB

```mermaid
flowchart LR
    subgraph Android["HP / Android STB (USB Host)"]
        UI["Jetpack Compose Terminal UI"]
        Repo["SerialRepository & Ring Buffer"]
        USB["UsbSerialManager (Android USB Host API)"]
        UI <--> Repo <--> USB
    end

    OTG["Kabel / Adapter USB OTG"]
    Bridge["Chip USB-to-Serial (CH340 / CP2102 / FTDI / CDC)"]
    Target["Perangkat Target (ESP32 / Arduino / UART STB)"]

    USB <-->|"USB Bulk Transfer"| OTG
    OTG <--> Bridge
    Bridge <-->|"TX / RX / GND (TTL UART)"| Target
```

1. **HP / Android STB** bertindak sebagai **USB Host** dan memberikan daya + komunikasi USB melalui kabel/adapter **OTG**.
2. Driver di aplikasi (`usb-serial-for-android`) mendeteksi chipset USB-to-Serial atau port **USB CDC/ACM** secara otomatis.
3. Data serial diterima secara asinkron di background thread melalui `SerialInputOutputManager`, digabungkan per baris di `TerminalBuffer`, lalu ditampilkan secara real-time dalam mode **ASCII** atau **HEX**.

---

## Chip USB-to-Serial yang Didukung

Filter perangkat di [device_filter.xml](app/src/main/res/xml/device_filter.xml) dan driver bawaan mendukung chipset berikut:

| Chipset / Keluarga | Vendor ID (Hex) | Contoh Perangkat |
| :--- | :--- | :--- |
| **QinHeng CH340 / CH341 / CH9102** | `0x1A86` (`6790`) | Arduino clone, NodeMCU, ESP32 devkit, USB-TTL murah |
| **Silicon Labs CP210x** (CP2102, CP2104, CP2105, CP2108) | `0x10C4` (`4292`) | ESP32 DevKitC, NodeMCU v2, modul UART CP2102 |
| **FTDI** (FT232R, FT2232, FT232H, FT-X) | `0x0403` (`1027`) | Adapter FTDI232RL, kabel UART industri |
| **Prolific PL2303** | `0x067B` (`1659`) | Kabel USB-to-Serial RS232/TTL PL2303 |
| **Arduino SA** | `0x2341` (`9025`) | Arduino Uno/Mega/Leonardo/Micro resmi |
| **Espressif Systems** | `0x303A` (`12346`) | ESP32-S2 / S3 / C3 / C6 (Native USB-JTAG/Serial) |
| **Raspberry Pi** | `0x2E8A` (`11914`) | Raspberry Pi Pico / RP2040 USB CDC |
| **STMicroelectronics** | `0x0483` (`1155`) | STM32 Virtual COM Port (VCP) |
| **Generic USB CDC / ACM** | Class `0x02` | Berbagai perangkat microcontroller USB CDC standar |

---

## Fitur Utama

- **Konfigurasi Port Lengkap**: Preset baud rate (`1200`–`921600` bps) + input custom baud rate, Data Bits (`5`, `6`, `7`, `8`), Stop Bits (`1`, `1.5`, `2`), dan Parity (`None`, `Odd`, `Even`, `Mark`, `Space`).
- **Kontrol Sinyal DTR & RTS**: Toggle langsung untuk mencegah board Arduino/ESP32 melakukan auto-reset atau masuk mode bootloader saat port dibuka.
- **Mode ASCII & HEX**: Beralih tampilan log dan mode pengiriman perintah antara teks **ASCII** dan byte **HEX** (mendukung format seperti `AA 55 0D 0A` atau `0xAA`).
- **Line Ending & Telemetry**: Pilihan akhir baris `None`, `LF (\n)`, `CR (\r)`, `CRLF (\r\n)`, penghitung byte `RX` / `TX`, timestamp opsional, auto-scroll, pause/resume stream, dan filter pencarian log.
- **Quick Macros**: Bar tombol perintah cepat yang tersimpan otomatis (ketuk untuk mengirim, **tekan lama** untuk mengedit atau menghapus, ketuk `+` untuk menambah).
- **Ekspor & Bagikan Log**: Simpan riwayat terminal ke file `.txt` menggunakan Storage Access Framework atau bagikan langsung ke aplikasi lain.

---

## Instalasi APK

1. Buka halaman **[Releases](https://github.com/muhamad-bekti-wibowo/Serial-Monitor-Android/releases)** di sisi kanan repositori ini.
2. Unduh file **`SerialMonitor-v1.0-release.apk`** (sudah ditandatangani / *signed* sehingga dapat langsung diinstal di Android 8.0+ / Android STB).
3. Pastikan fitur **OTG Connection** aktif di pengaturan perangkat (beberapa HP seperti Realme/OPPO memerlukan aktivasi manual di *Settings → Additional settings*).
4. Hubungkan perangkat serial lewat kabel OTG, ketuk ikon USB di aplikasi, lalu setujui dialog izin USB Android.

---

## Build dari Source (Developer)

Prasyarat: **JDK 17** dan **Android SDK** (`compileSdk 36`, `minSdk 26`).

```bash
# Jalankan unit test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug
```

Untuk menghasilkan APK Release yang ditandatangani (`app-release.apk`), buat file `keystore.properties` (tidak ikut ter-commit karena diabaikan oleh `.gitignore`):

```properties
storeFile=/path/ke/release.jks
storePassword=password_keystore
keyAlias=alias_key
keyPassword=password_key
```

Lalu jalankan:

```bash
./gradlew assembleRelease
```

---

## Teknologi yang Digunakan

- **Kotlin** & **Jetpack Compose (Material 3)**
- **[usb-serial-for-android](https://github.com/mik3y/usb-serial-for-android)** — driver USB Host serial untuk Android
- **Jetpack DataStore (Preferences)** — penyimpanan konfigurasi port & macro
- **Kotlin Coroutines & StateFlow** — manajemen stream RX/TX asinkron
