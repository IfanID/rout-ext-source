# Rout Ext

Salinan pribadi [keiyoushi/extensions-source](https://github.com/keiyoushi/extensions-source) yang
hanya memuat ekstensi berbahasa Indonesia: `src/id` dengan 7 modul — 5 ber-`ContentWarning.SAFE`
dan Kiryuu serta Komikcast ber-`MIXED`.

Modul `NSFW` sengaja tidak disertakan karena ditandai `tachiyomi.extension.nsfw = 1` oleh aplikasi.
Modul `MIXED` (Kiryuu dan Komikcast) ikut aturan yang sama, jadi hanya tampil bila opsi menampilkan
sumber NSFW diaktifkan.

## Build

Butuh JDK 17 atau lebih baru dan Android SDK. Pilih JDK yang cocok dengan versi Gradle: Gradle
di bawah 8.8 tidak jalan di JDK 25, jadi pakai JDK 21; Gradle 8.8 ke atas aman di JDK 25. Lokasi
JDK dan SDK berbeda di tiap sistem (Linux, Windows 11, macOS), jadi `JAVA_HOME` dan `ANDROID_HOME`
disetel sendiri sesuai tempat pemasangannya.

Kumpulkan APK debug semua ekstensi ke satu folder (7 modul):

```bash
./gradlew collectDebugApks
```

Hasilnya di `build/apk/debug/`. Arahkan ke folder lain dengan `-PapkOut`:

```bash
./gradlew collectDebugApks -PapkOut=<folder-tujuan>
```

Satu ekstensi saja:

```bash
./gradlew :src:id:komiku:assembleDebug
```

APK debug memakai paket berakhiran `.dev` (mis. `com.rout.ext.id.komiku.dev`) supaya bisa dipasang
berdampingan dengan versi rilis dari repo. Konsekuensinya build debug tidak dikenali repo rilis
(tidak dapat pembaruan), tetapi sumbernya tetap terbaca karena dibaca langsung dari APK.

### Repo ekstensi

Repo ekstensi: [IfanID/rout-ext](https://github.com/IfanID/rout-ext).

Perbarui ekstensi dengan `publishRepo`; ganti `<URL repo>` dengan alamat repo ekstensi (milik
repo ini: `https://ifanid.github.io/rout-ext`):

```bash
./gradlew publishRepo -PrepoBaseUrl=<URL repo>
```

`publishRepo` mengumpulkan APK **release**. Supaya bertanda tangan kunci rilis (bukan debug),
letakkan `signingkey.jks` di root proyek dan setel `KEY_STORE_PASSWORD`, `ALIAS`, serta
`KEY_PASSWORD`. Berkas keystore dan cara menyetel variabel lingkungan berbeda di tiap sistem
(mis. `~/.zshrc`, `~/.bashrc`, PowerShell), jadi tidak disimpan di repo. Sidik sertifikat masuk
ke `index.json` sebagai `signingKey`; mengganti kunci berarti semua ekstensi harus dipasang ulang.

### Uji lokal

Bangun repo di folder sementara dengan URL localhost, lalu sajikan lewat server lokal:

```bash
./gradlew publishRepo \
  -PrepoBaseUrl=http://127.0.0.1:3333 \
  -PrepoOut=<folder-sementara>

cd <folder-sementara>
python3 -m http.server 3333
```

Di Komikku: **Tempat ekstensi → Tambah →** `http://127.0.0.1:3333/index.json`.

Selalu sertakan `-PrepoOut`, karena tanpanya `publishRepo` menulis ke `../rout-ext` (default) dan
menimpa `index.json` repo Pages dengan URL localhost. `127.0.0.1` hanya berfungsi bila server
berjalan di perangkat yang sama dengan Komikku.

Sebelum menyunting ekstensi, multisrc theme, atau lib, baca
[CONTRIBUTING.md](CONTRIBUTING.md) - berkas itu sumber aturan konvensi di repo ini.

<!-- ROT -->
## Pembaruan

- Ikon repo Rout Ext diperbarui. Ikon ditulis otomatis oleh `publishRepo` dari `repo/rout-ext.png`.
<!-- /ROT -->

## Lisensi

    Copyright 2015 Javier Tomás

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.

## Disclaimer

Proyek ini tidak berafiliasi dengan penyedia konten mana pun, dan tidak berafiliasi dengan
Mihon/Tachiyomi. Jangan meminta bantuan soal ekstensi ini di kanal dukungan resmi Mihon/Tachiyomi.
Semua kredit kode sumber mengarah ke kontributor aslinya.
