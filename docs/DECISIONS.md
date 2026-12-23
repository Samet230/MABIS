# Kararlar Kaydı (DECISIONS.md)

**Proje:** ZooID (MABIS) — Sığır Odaklı Biyometrik Kimlik Sistemi  
**Tarih:** 2026-10-06  
**Versiyon:** 1.0  

---

## 1. Kilitli Kararlar

| Karar ID | Alan | Karar | Gerekçe / Dayanak |
|---|---|---|---|
| **DEC-01** | **Backend Çerçevesi** | Python (OpenCV, scikit-image, scikit-learn) + **FastAPI** | Asenkron yüksek performans, otomatik OpenAPI dokümantasyonu, Pydantic şema doğrulaması. |
| **DEC-02** | **Biyometrik Yöntem** | **Varyant A (Saf Klasik Görü)**: ORB / SIFT / LBP / GLCM + RANSAC homografi eşleme. | Ders projesi kuralı ve akademik şeffaflık; derin öğrenme (Varyant B) izinsiz kullanılmaz. |
| **DEC-03** | **Hedef Tür Kapsamı** | **Sığır (P0)** öncelikli, Köpek (P1), Kedi (P2). Manda kapsam dışı. | Birincil odak tarım ve sürü yönetimi biyometrisi; sokak hayvanları ikincil modül. |
| **DEC-04** | **Mobil Mimari** | Android öncelikli **ince istemci** (Thin client). Açılışta mod seçimi (Büyükbaş / Sokak Hayvanı). | Cihaz üstü hafif kalite kapısı, son hakem sunucu kalite kapısı. |
| **DEC-05** | **Performans Önceliği** | Akıcılık (kasmama, <16ms kare süresi) ve güvenlik önceliklidir. | Sahada kullanıcı deneyimi ve biyometrik veri bütünlüğü. |
| **DEC-06** | **Veri Güvenliği** | `data/downloads/` ve `data/raw/` salt okunurdur. Üzerine yazma, silme, taşıma yapılmaz. | Veri seti bütünlüğü ve tekrarlanabilir E1/E2/E3 deneyleri. |
| **DEC-07** | **Arayüz Skor Terminolojisi** | "Güven %" ifadesi yerine **"Benzerlik Skoru"** ve karar etiketi (**Eşleşti / Belirsiz / Kayıtsız**) kullanılır. | Klasik mesafeler kalibre edilmiş olasılık değildir. |

---

## 2. Açık Kararlar (Kullanıcı Onayı Bekleyenler — Bölüm 12)

| Madde | Konu | Durum | Varsayılan Öneri | Kullanıcı Yanıtı |
|---|---|---|---|---|
| **OP-01** | **Varyant B İzni** | ⏳ Açık | Ders sorumlusu izin vermediği sürece **Varyant A (Klasik)** geçerlidir. | Bekleniyor |
| **OP-02** | **Mobil Teknoloji Yığını** | ⏳ Açık | **Kotlin + Jetpack Compose + CameraX + OpenCV Android** (Maven Central). | Bekleniyor |
| **OP-03** | **Test Cihazı & minSdk** | ⏳ Açık | Redmi 10 (Android 11 / API 30 veya Android 12 / API 31). Öneri: `minSdk = 26` (Android 8.0+), `targetSdk = 34`. | Bekleniyor |
| **OP-04** | **D1 Yinelenen Kimlik Listesi** | ⏳ Açık | Zenodo D1'deki mükerrer ID'lerin listesi kullanıcıdan istenir veya denetim betiğiyle analiz edilir. | Bekleniyor |
| **OP-05** | **D3 Yerel Veri (Saha)** | ⏳ Açık | Elazığ çiftlik çekimi imkanı yoksa T6.6 bonus görevi atlanır. | Bekleniyor |
| **OP-06** | **Şifreleme & Parola Kütüphaneleri** | ⏳ Açık | `passlib[bcrypt]` / `bcrypt` ve `cryptography` onaylanır. | Bekleniyor |
| **OP-07** | **TÜRKVET Küpe No Biçimi** | ⏳ Açık | Resmi biçim doğrulanana kadar gevşek doğrulama (boş olmama + makul karakter uzunluğu). | Bekleniyor |
| **OP-08** | **Köpek / Kedi Verisi (D4/D5)** | ⏳ Açık | MVP aşamasında P0 Sığır odaklı ilerlenir; D4/D5 indirildikçe entegre edilir. | Bekleniyor |
