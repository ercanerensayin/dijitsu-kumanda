# Dijitsu Kumanda

Dijitsu Android TV'yi telefondan ADB (ağ hata ayıklama, port 5555) ile kontrol eden kumanda uygulaması.

- Yön tuşları, ses, kanal, güç, oynatma tuşları
- HDMI 1/2/3 ve giriş listesi
- Telefondan TV'ye yazı yazma, uygulama açma, favoriler
- Touchpad ve telefonun ses tuşlarıyla TV sesi
- Makrolar

Son APK: [Releases → son-surum](../../releases/tag/son-surum)

## Bilgisayar (Windows) sürümü

`pc/` klasöründe aynı özelliklere sahip Windows sürümü var (Kotlin + Swing, aynı ADB kodu).
Her değişiklikte GitHub Actions bunu derleyip **pc-son-surum** sürümüne `DijitsuKumanda-PC.zip` olarak koyar.
Zip'i aç, `DijitsuKumanda\DijitsuKumanda.exe`'yi çalıştır; Java kurmaya gerek yok.
Ayarlar `%APPDATA%\DijitsuKumanda` klasöründe tutulur.
