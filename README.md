# Müşteri Defteri

Restoran için çevrimdışı müşteri adres defteri. Bu depoda Android APK projesi (`android/`) ve tarayıcıda kullanılabilen web taslağı bulunur. Asıl hedef Android APK sürümüdür.

## Veriler nerede tutulur?

Android sürümü kayıtları uygulamanın özel alanındaki Room/SQLite veritabanında tutar. Kayıtlar APK dosyasına eklenmez ve internet bağlantısı gerektirmez. APK'yı güncellemek normalde veritabanını silmez; uygulamayı kaldırmak veya Android ayarlarından uygulama verisini temizlemek siler. Bu yüzden uygulamada JSON yedek alma ve geri yükleme vardır.

Bu taslak veriyi buluta göndermez. Birden fazla telefon arasında eşitleme istenirse ayrıca çevrimiçi sunucu/veritabanı gerekir. Yedek JSON dosyası şifrelenmez; erişimi güvenli bir yerde saklayın. Tarayıcı taslağından dışa alınan JSON dosyası APK'daki **Yedek yükle** ile içe aktarılabilir.

## APK derleme

1. Android Studio'nun güncel sürümünü kurun (bu proje AGP 8.13.2, Gradle 8.13 ve JDK 17 kullanır; API 36 için Android Studio Narwhal 3 Feature Drop veya üstü gerekir). Kurulumda Android SDK 36'yı da seçin.
2. `android/` klasöründe `prepare-wrapper.bat` dosyasını çalıştırın. Projeye standart Gradle Wrapper dosyalarını ekler; ilk çalıştırmada Gradle 8.13 indirilir ve SHA-256 değeri kontrol edilir. JDK 17 ve internet bağlantısı gerekir.
3. Android Studio'da **Open** ile `android/` klasörünü açın. İlk eşitlemede kütüphaneler indirilir.
4. Telefonu USB ile bağlayıp Android Studio'da **Run** düğmesiyle kurabilir; veya **Build → Generate App Bundles or APKs → Generate APKs** ile APK üretebilirsiniz.
5. APK `android/app/build/outputs/apk/debug/` altında oluşur. Bu debug APK iş telefonu üzerinde elle kurulum içindir. Kalıcı dağıtım için Android Studio'daki **Generate Signed Bundle / APK** akışında imzalı release APK üretin ve imza anahtarını güvenli yedekleyin.

## GitHub'da otomatik derleme

`.github/workflows/build-apk.yml` GitHub Actions akışıdır. Proje GitHub'a yüklendiğinde `main` veya `master` dalına her push'ta, pull request'te ya da Actions sayfasından elle başlatıldığında debug APK üretir. Sonuç, Actions çalıştırmasının **Artifacts** bölümünden `musteri-defteri-debug-apk` adıyla indirilir ve 14 gün tutulur. Bu debug APK iş telefonuna kurmak içindir; Play Store yayını için imzalı release APK gerekir.

Bu çalışma ortamında Android Studio, JDK ve Android SDK kurulu olmadığından APK dosyasının kendisi burada derlenemiyor; proje Android Studio'da derlenmek üzere hazırlanmıştır.

## Gelen aramada otomatik kart

Android uygulaması `CallScreeningService` kullanır. Kurulumdan sonra Android'in **Arama tanıma / Caller ID ve spam uygulaması** seçim ekranında Müşteri Defteri'ne rol verilmelidir. Android bu uygulamayı gelen arama bilgisi için seçilen uygulama olarak kullanır. Servis çağrıyı engellemez; kayıtlı numarayı yerel veritabanında bulup müşteri kartını açar. Android çağrı tanıma servisi genellikle telefonun kendi Kişiler uygulamasında zaten kayıtlı olan numaralar için çağrılmaz; restoran müşterilerini uygulamanın veritabanında tutun. Resmî belgeler: https://developer.android.com/develop/connectivity/telecom/dialer-app/screen-calls

Uygulamaya sistem kişilerine veya arama kayıtlarına erişim izni verilmez; gelen numara Android'in çağrı tanıma rolü üzerinden alınır.
