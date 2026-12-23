# MABIS (ZooID) — Kapsamlı Proje Anlatım, Mimari, Kod Yapısı ve Teknik Sözlük Raporu

> **Proje Adı:** ZooID / MABIS (Mobil Hayvan Biyometrik Kimliklendirme ve Pasaport Takip Sistemi)  
> **Sürüm & Tarih:** v2.0 Final (22 Aralık 2026)  
> **Proje Türü:** Uçtan Uca Bilgisayarlı Görü + FastAPI REST Arka Uç + Native Android (Kotlin / Jetpack Compose) + CBS Harita Platformu  
> **Temel Yöntem:** Saf Klasik Sayısal Görüntü İşleme ve Klasik Makine Öğrenmesi (**Varyant A** — Derin Öğrenme / CNN / GPU Ağırlığı Olmadan Açıklanabilir Biyometri)  
> **Hedef Türler & Gerçek Veri Ölçeği:** Sığır (`cattle` — burun izi deseni, D1+D2), Köpek (`dog` — burun ucu, D4) ve Kedi (`cat` — yüz biyometrisi, D5) • Toplam **29.152 doğrulanmış gerçek görüntü**

---

## 1. Yönetici Özeti ve Projenin Çözdüğü Problem

Geleneksel hayvan kimliklendirme yöntemleri olan plastik kulak küpeleri (TÜRKVET) ve deri altı mikroçipler (PETVET); sahada düşme, yırtılma, taklit edilme, okuma cihazı bağımlılığı ve maliyet gibi ciddi sorunlar barındırır. Özellikle büyükbaş hayvancılıkta sürü kayıtlarının doğrulanması ile belediyelerin, veteriner kliniklerinin ve barınakların sokak hayvanlarını aşılama, kısırlaştırma ve kayıp takibi süreçlerinde **hayvanın kendi bedeninden ayrılmayan, kopyalanamayan ve ek donanım gerektirmeyen** ikinci bir biyometrik doğrulama katmanına ihtiyaç vardır.

**MABIS (ZooID)**, tıpkı insan parmak izi gibi her bireyde yaşam boyu benzersiz olan **sığır burun izi desenini (muzzle dermatoglyphics)**, köpek burun ucu dokusunu ve kedi yüz yapısını standart bir akıllı telefon kamerasıyla analiz ederek:

1. **Çoklu Kareyle Biyometrik Kayıt (`Enrollment`):** Tek bir fotoğraf yerine kalite kapısı, 3 sınıflı tür doğrulaması ve yinelenen görsel parmak izi denetiminden geçen en az **3 farklı kaliteli kare** ($N \ge 3$) ile hibrit şablon (template) oluşturur.
2. **1:N Kimlik Tespiti (`Identification`):** Bilinmeyen bir hayvanı galerideki kayıtlarla **Klasik Hibrit Eşleştirici (`ORB+SIFT+RANSAC`)** üzerinden karşılaştırır, yüzdelik benzerlik skorunu (%) ve açık-küme (open-set) güven kararını (`match` / `uncertain` / `unknown`) üretir.
3. **1:1 Kimlik Doğrulama (`Verification`):** Küpe veya kimlik numarası iddia edilen hayvanın gerçekten o birey olduğunu biyometrik olarak teyit eder.
4. **3 Sınıflı Tür Güvenliği, Cansız Nesne Koruması ve Büyükbaş Burun Kirliliği Kapısı (`Species Gate + PCA OOD + Cattle Occlusion Gate`):** Yanlış modda çekilen hayvanları `%98,15` test doğruluğuyla ayırır; kupa, klavye, kâğıt gibi cansız nesneleri **nötr** reddeder (`9/9`); büyükbaş sahasında saman/yem/çamur kaplı burunları iki aşamalı klasik `CattleMuzzleOcclusionDetector` (`RandomForest_Shallow`, `ROC-AUC = 0,8986`) ile kayıtta ve taramada aynı sıkılıkta engeller.
5. **Çok Kiracılı (Multi-Tenant) Kurumsal & Canlı CBS Harita Ekosistemi:** Bireysel kullanıcılar, kurumsal hesaplar (veteriner, belediye, barınak) ve Root yönetici için ayrı rol akışları; 8 haneli salt-sayısal User ID + kopyalama, hesaba izole yüzsüz varsayılan avatar, tam ekran `osmdroid` harita üzerinde çoklu etiketli/fotoğraflı ve **kayıtlı hayvan bağlantılı** ihbar, sahip olmayan kullanıcılar için 3 fotoğraflı salt-okunur kimlik/iletişim kartı, `10 km` yakındaki onaylı kurumlara özel bildirim, Google Maps yol tarifi, kaydırarak toplu hayvan takibi ve gerçek veriye dayalı grafikli raporlar sunar.

> [!IMPORTANT]
> **Neden Derin Öğrenme Değil, Saf Klasik Bilgisayarlı Görü (Varyant A)?**  
> Derin öğrenme (CNN/Transformer) modelleri yüksek GPU/bellek maliyeti, büyük etiketli veri ihtiyacı ve kara-kutu (black-box) karar yapısı taşır. MABIS, üniversite Sayısal Görüntü İşleme kapsamına uygun biçimde tamamen **açıklanabilir, deterministik, CPU üzerinde çalışan** klasik algoritmalar (HSV Parlama Bastırma, CLAHE, Morfolojik Segmentasyon, LBP, GLCM, `LinearSVC` + `PCA OOD`, Hibrit `ORB+SIFT+RANSAC`) üzerine kurulmuştur. Aynı zamanda kontrollü laboratuvar görüntülerinden mobil saha görüntülerine geçişteki **domain shift**, **open-set rejection** ve **kısayol öğrenme (shortcut learning)** sınırlarını bilimsel olarak ölçüp belgeler.

---

## 2. Uçtan Uca Sistem Mimarisi ve İşleyiş

Sistem 4 ana katmandan oluşur: **İstemci Katmanı (Android & Web)**, **REST API Katmanı (FastAPI)**, **Çekirdek Biyometrik Motor (`src/`)** ve **Veri / Harita Altyapısı (SQLite WAL, Supabase, OpenStreetMap)**. API katmanı görüntü işleme mantığı içermez; yalnızca doğrulama, yetkilendirme, eşzamanlılık ve yönlendirme yapar, tüm bilimsel işlemleri `src/` modüllerine devreder.

```mermaid
flowchart TD
    subgraph ClientLayer["1. İstemci Katmanı"]
        AndroidApp["Android Uygulaması (Kotlin + Jetpack Compose + CameraX + osmdroid)"]
        WebApp["Dokunmatik Web Arayüzü (Flask - src/web/app.py :5000)"]
        CliTool["Komut Satırı Aracı (main.py CLI)"]
    end

    subgraph ApiLayer["2. FastAPI Arka Uç Katmanı (api/ :8000)"]
        FastApiMain["FastAPI Giriş Noktası (api/main.py + CORS + Audit Middleware)"]
        AuthSecurity["Güvenlik & RBAC (PBKDF2-HMAC-SHA256 + HS256 JWT + X-Admin-Key)"]
        RuntimePool["Çalışma Zamanı (api/runtime.py: 10 MB Guard + Thread-Local Singletons + ThreadPool)"]
        Routers["12 Modüler Router • 68 OpenAPI Uç Noktası"]
    end

    subgraph CvCore["3. Çekirdek Biyometrik Motor (src/)"]
        QualityGate["Kalite + 3-Sınıf Tür + Sığır RF Kirlilik Kapısı (Laplacian + LinearSVC 696-D + RF 189-D + PCA OOD)"]
        Preprocess["Ön İşleme (HSV Specular Glare Inpainting, Gri, CLAHE, Medyan, 300x300)"]
        Segmenter["Tür Yönlendiricili ROI Segmentasyonu (Cattle / Dog / Cat + Merkez Yedek)"]
        Features["Hibrit & Doku Öznitelikleri (ORB_roi + SIFT_roi + SIFT_full | LBP / GLCM)"]
        Matcher["Eşleştirme Motoru (Tür Ağırlıklı Hibrit RANSAC Füzyon + 3 Bölgeli Karar)"]
    end

    subgraph StorageGeo["4. Depolama ve Coğrafi Servisler"]
        SqliteDb["SQLite WAL (17 Tablo + 19 İndeks + 450 Pasaport Fotoğrafı + os.stat Önbellek)"]
        SupabaseCloud["Supabase Cloud (Opsiyonel PostgreSQL + GoTrue Auth + RLS)"]
        OsmMap["OpenStreetMap (osmdroid) + Nominatim + Google Maps Yol Tarifi"]
    end

    AndroidApp -->|"HTTP/HTTPS + 1024px EXIF JPEG + Bearer JWT"| FastApiMain
    AndroidApp -->|"Harita Karoları, Adres ve Yol Tarifi"| OsmMap
    WebApp --> CvCore
    CliTool --> CvCore

    FastApiMain --> AuthSecurity
    FastApiMain --> Routers
    Routers --> RuntimePool
    RuntimePool --> QualityGate
    QualityGate --> Preprocess
    Preprocess --> Segmenter
    Segmenter --> Features
    Features --> Matcher

    Matcher --> SqliteDb
    Routers --> SqliteDb
    Routers -.->|"Arka Plan Senkronizasyonu (.env aktifse)"| SupabaseCloud
```

### 2.1. Biyometrik Tarama (1:N Tanıma) Uçtan Uca Akışı

Kullanıcı akıllı telefon kamerasını hayvanın burnuna/yüzüne doğrulttuğunda veya galeriden fotoğraf seçtiğinde sistemin arka planda yürüttüğü adım adım yaşam döngüsü şöyledir:

```mermaid
sequenceDiagram
    actor User as "Kullanıcı (Çiftçi / Veteriner / Vatandaş)"
    participant Cam as "CameraCaptureScreen (CameraX / Galeri)"
    participant LocalQA as "LocalImageQualityEvaluator (IO)"
    participant ApiClient as "ZooIdApiClient (EXIF 1024px Sıkıştırma)"
    participant FastAPI as "FastAPI /identify (ThreadPool)"
    participant CV as "CV Pipeline (Quality+Species -> Glare+CLAHE -> ROI -> Hibrit RANSAC)"
    participant DB as "SQLite WAL + os.stat Galeri Önbelleği"

    User->>Cam: "Fotoğraf çeker veya galeriden seçer"
    Cam->>LocalQA: "inJustDecodeBounds boyut + Laplacian & parlaklık testi"
    alt "Görüntü bulanık, karanlık veya çözünürlük yetersiz"
        LocalQA-->>Cam: "Reddedildi + Türkçe yönlendirme (Tekrar çek)"
    else "Yerel kalite geçti"
        Cam->>ApiClient: "POST /identify isteği başlatılır"
        ApiClient->>ApiClient: "EXIF düzeltme + 1024px JPEG %85 sıkıştırma"
        ApiClient->>FastAPI: "Multipart/form-data (species, image) + Bearer JWT"
        FastAPI->>FastAPI: "ReadUploadBytesWithLimit (<= 10 MB kontrolü)"
        FastAPI->>CV: "run_in_threadpool + Thread-Local Worker Singletons"
        CV->>CV: "3 Sınıflı LinearSVC (v1, 696-D) + 3-Altuzay PCA OOD + Sığır RF Kirlilik (189-D)"
        CV->>CV: "HSV Parlama Bastırma -> ROI -> orb_roi + sift_roi + sift_full"
        CV->>DB: "GetHybridRecordsBySpecies (os.stat güncel -> 0 SQL sorgusu)"
        DB-->>CV: "Türe ait ORB + zlib sıkıştırılmış SIFT şablonları"
        CV->>CV: "Lowe Ratio (0.75) + RANSAC (5px) + Tür Ağırlıklı Füzyon"
        CV-->>FastAPI: "match/uncertain/unknown + % Benzerlik + Kalibre Eşik"
        FastAPI-->>ApiClient: "JSON yanıtı (IdentifyResponse)"
        ApiClient->>ApiClient: "Geçici sıkıştırılmış dosyayı finally'de siler"
        ApiClient-->>User: "ResultScreen (3 Fotoğraflı Pasaport + Sahip Olmayanlara Salt-Okunur İletişim)"
    end
```

### 2.2. Çoklu Kareyle Kayıt (`POST /register`) ve 1:1 Doğrulama (`POST /verify`)

- **Çoklu Kareyle Hibrit Kayıt (`EnrollmentManager` & `EnrollmentConsistencyChecker` v2):** Tek bir açıdan çekilen fotoğraf ışık veya kafa eğimi değişiminde tanımayı zayıflatır. Bu yüzden kayıt modunda sistem varsayılan olarak en az **3 farklı kaliteli kare** (`configs/enrollment.yaml` → `min_shots_required: 3`, `default_feature_method: "hybrid"`, `allow_cattle_fallback_segmentation: false`, en fazla 10 kare) toplar. Android'de tüm yuvalar boşsa kullanıcı galeriden **tek seferde 3 fotoğraf** seçebilir. Aynı fotoğrafın iki kez kullanılması **yinelenen görsel parmak izi** denetimiyle, aynı türden farklı hayvanların karıştırılması ise **kayıt içi tutarlılık kapısı v2 (`consistency_checker.py` + `pair_consistency_features.py` — `51-D` klasik ML + `connected_with_floor` graf kuralı)** ile engellenir. Başarısız kayıtta veritabanına `0` satır yazılır ve API `registered = 0` döndürür; `4` fotoğrafta (`3 aynı + 1 yabancı`) yabancı kare elenip yalnızca tutarlı `3` kare kaydedilir. Her kare bağımsız olarak `QualityGate (Kalite + 3-Sınıf Tür + PCA OOD + Sığır Kirlilik) → ImagePreprocessor → SegmentationRouter → ExtractHybridFeatureBundle` hattından geçer; ana ORB matrisi `animal_records` tablosuna, `zlib` ile sıkıştırılmış `sift_roi` ve `sift_full` matrisleri ise atomik olarak `animal_aux_features` yan tablosuna yazılır.
- **1:1 Doğrulama (`POST /verify`):** Yalnızca hedef `animal_id` değerine ait kayıtlar (ana + yardımcı hibrit şablonlar) sorgulanır; en yüksek skor (`maxScore`) türe özel kalibre eşikle (`configs/thresholds.yaml`) kıyaslanır. Kedi doğrulamasında yüz kaskadı kutu bulamazsa kalite+tür onaylı merkez-ROI yedeği devrededir.

### 2.3. Tam Ekran Canlı CBS Haritası (`/map`) ve Sokak Hayvanı İhbar Akışı

v2.0 ile harita modülü klasik il-ilçe-mahalle açılır listelerinden ayrıştırılarak tam ekran native **`osmdroid`** (OpenStreetMap) CBS altyapısına kavuşturulmuştur:
- **Varsayılan `5 km` Yarıçap ve Modern Filtre Çekmecesi:** Tek bir modern filtre ikonundan arama yarıçapı, kurumsal türler (*Belediye, Veteriner Kliniği, Barınak*) ve **5 çoklu ihbar etiketi** (`saldırgan`, `hasta`, `aç`, `başıboş`, `kayıp`) anlık filtrelenir.
- **Fotoğraflı, Kayıtlı Hayvan Bağlantılı ve Süreli İhbar:** Vatandaş haritaya dokunarak ihbar oluştururken birden fazla etiket seçebilir, sahadan fotoğraf yükleyebilir (`POST /map/focus-points/upload-image`), isterse sistemde kayıtlı bir hayvanı (`linked_animal_id`, `linked_animal_snapshot_json`) bildirime bağlayarak hayvanın 3 fotoğrafını ve sahip iletişim bilgilerini harita kartında paylaşabilir ve bildirimin haritada kalma süresini **12 saat ile 1 ay** arasında belirleyebilir.
- **Topluluk vs. `10 km` Özel Kurumsal Gönderim:** Bildiri herkese açık topluluk akışına veya `10 km` çevresindeki haritada görünür (`map_visible = 1`) onaylı kurumlardan (belediye öncelikli) bir veya birkaçına özel olarak gönderilebilir. Kurumsal yanıtlar bireysel kullanıcının **Raporlar** sekmesinde görüntülenir.
- **Google Maps Yol Tarifi:** Herhangi bir ihbar veya kurum pinine dokunulduğunda yol tarifi doğrudan **Google Maps** uygulamasını açar.
- **Kademeli Sokak Hayvanı Arama (`POST /stray/hierarchical-search`):** Mahalle → İlçe → İl sırasıyla bölgesel biyometrik havuz daraltması da desteklenmeye devam eder.

### 2.4. Kullanıcı Rolleri ve Hesap Akışları

- **Bireysel Kullanıcı (`user` / `individual`):** **8 haneli salt-sayısal kullanıcı ID** ve yanında tek dokunuşla kopyalama ikonu (`ProfileIdentityHelpers.kt`), her yeni hesap için temiz **hesaba izole yüzsüz varsayılan avatar** (`ic_default_faceless_avatar.xml`), kendi kayıtlı hayvanları (3 fotoğraflı pasaport + iletişim araması + tüm alanları düzenleme), taramada veya haritada başkasının kayıtlı hayvanına rastladığında **salt-okunur 3 fotoğraflı kimlik ve sahip iletişim kartı** (`GET /animals/{animal_id}/public-profile`), **parmağını kaydırarak toplu takip** edebildiği hayvanlar, 5 km çevresindeki kayıt/bildirimler ve gerçek veriye dayalı **grafikli bireysel raporlar** sunar. Haritaya kurum ekleyemez.
- **Kurumsal Hesap (`vet_clinic`, `municipality`, `shelter`, `farm_manager`, `veterinarian`, `barn_owner`):** Kendi tesisine izole (`FAC-<userId>`) sıfır-mock verili portföy (`450` sunucuda barındırılan gerçek pasaport fotoğrafı), haritada görünürlüğü açıp kapatma (`map_visible`), ilk kayıt sonrası haritadan kurum konumu değişikliği talep etme (**Root onayıyla aktifleşir**), vatandaş ihbarlarına yanıt verme, ekip daveti ve grafikli sürü raporları sunar. Profil ekranında hesap türüne göre kilitli görünüm ve tekrarlı üst ikonlardan arındırılmış temiz başlık uygulanır.
- **Misafir Modu (`GuestHomeScreen`):** Hesap açmadan biyometrik tarama yapabilir, taramalarını yerel geçici oturumda (`GuestSessionRepository`) tutar.
- **Root / Sistem Yöneticisi (`admin`):** `RequireAdminAuth` (imzalı `admin` JWT veya zamanlama-güvenli `X-Admin-Key`) ile korunan yönetici panelinden (`AdminDashboardScreen`) kurumsal başvuruları, **kurum konum değişikliği taleplerini**, vatandaş şikayetlerini ve denetim günlüklerini (`audit_logs`) yönetir.

---

## 3. Biyometrik Görüntü İşleme Hattı (Adım Adım Algoritmalar)

Tüm eşik ve algoritma parametreleri kod içine gömülmeden `configs/` altındaki **5 YAML dosyasında** (Single Source of Truth) tutulur.

### Aşama 1 — Kalite Kapısı, 3 Sınıflı Kısayolsuz Tür Kapısı ve PCA OOD (`src/quality/` & `src/preprocessing/species_validator.py`)

Sisteme bulanık, karanlık, yanlış türden, yinelenen veya cansız nesneli karelerin girmesini en başta engeller:
- **Netlik (Blur):** Gri seviye görüntüye OpenCV `cv2.Laplacian(..., cv2.CV_64F)` uygulanır. Eşik: $\sigma^2_{\text{Lap}} \ge 45.0$ (`recommended_min: 70.0`).
- **Parlaklık & Çözünürlük:** Ortalama parlaklık $40.0 \le \mu \le 220.0$, standart sapma $\ge 20.0$, orijinal boyut $\ge 160 \times 160$ piksel (ROI $\ge 25.600$ piksel). Android tarafında [LocalImageQualityEvaluator.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/quality/LocalImageQualityEvaluator.kt) önce `inJustDecodeBounds = true` ile orijinal boyutları doğrular ve `224×224` köpek / `312×247` sığır karelerini `inSampleSize = 1` ile çözerek yanlış düşük-çözünürlük reddi üretmez.
- **Yinelenen Görsel Engeli:** 3 fotoğraflı kayıtta aynı karenin tekrar yüklenmesini engelleyen algısal parmak izi (*duplicate fingerprint*) denetimi.
- **3 Sınıflı Saf Görsel Tür Sınıflandırıcı (`models/species_classifier_v1.joblib`):** İlk denenen `species_features_v2 + HistGradientBoosting` adayında `logResolution` ve `aspectRatio` öznitelikleri yüzünden çözünürlük kısayol sızıntısı (`0/10` stres testi) yakalanmıştır. Kısayollar tamamen kaldırılarak sabit boyutlu yeniden örnekleme üzerinde saf görsel **696 boyutlu `species_features_v1`** vektörü (HSV/renk dağılımları, gradyan/kenar yönelimleri, uzamsal LBP ve bölgesel doku istatistikleri) + **`LinearSVC_Calibrated`** (`0,0256 ms/örnek`) eğitilmiştir.
- **3 Altuzaylı `PCA` OOD Koruması (`models/species_ood_v1.joblib`):** Her tür (`cattle`, `dog`, `cat`) için 32 bileşenli ayrı PCA altuzayı kurulmuştur (`max_rec = 1,0235`, `max_dist = 1,95`). Kupa (`minRecError = 1,1997`), klavye, kâğıt gibi cansız nesneler başka bir hayvan türü iddia edilmeden **nötr** reddedilir.
- **Büyükbaş Burun Kirliliği / Kapanma Kapısı ([muzzle_occlusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/muzzle_occlusion.py) & [occlusion_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/occlusion_features.py)):** Saman/ot lifleri keskin yüksek frekanslı kenar ürettiği için klasik Laplacian kapısından geçebilmektedir. `QualityGate` 7. adımı olarak yalnızca `cattle` akışında (ve `/quality`, `/register`, `/identify` uç noktalarında **aynı sıkılıkta**) çalışan iki aşamalı klasik bir kapanma kapısı eklenmiştir:
  1. *Aşama 1 (`heuristic_v1`):* HSV saman maskesi + Canny/`HoughLinesP` doğrusal lif yoğunluğu, CIELAB kahverengi/çamur maskesi ve maske-içi `16×16` blok Laplacian varyansı (`< 9,0`) ile düzleşmiş çamur yaması oranı.
  2. *Aşama 2 (`ml_v1` + Aşırı Fiziksel Koruyucu):* `189` boyutlu saf klasik `occlusion_features_v1` vektörü (merkez/kenar HSV+Lab istatistikleri ve 16-kutu histogramları, çoklu ölçekli uniform LBP, GLCM, 8-kutu Sobel yönelim + Hough anizotropisi, `16×16` blok yüzdelikleri) üzerinde eğitilen **`RandomForest_Shallow`** (`models/cattle_occlusion_v1.joblib`, validation kalibrasyonlu `τ = 0,59`) + aşırı saman/çamur fiziksel koruyucusu. Ayrıca `configs/enrollment.yaml` altında `allow_cattle_fallback_segmentation: false` ayarlanmıştır.

### Aşama 2 — Deterministik Ön İşleme (`src/preprocessing/preprocessor.py` & `configs/preprocess.yaml`)

1. **Islak Burun Parlaması Bastırma (Specular Glare Suppression):** E4 hata analizinde D2 sahasındaki hataların `%67,1`'inin ıslak burun yansımasından kaynaklandığı tespit edilmiştir. CLAHE öncesinde HSV uzayında $V \ge 242$ ve $S \le 45$ pikselleri üzerinde `cv2.connectedComponentsWithStats` çalıştırılır; yalnızca görüntü alanının `%2,5`'ini (`max_component_area_ratio = 0.025`) aşmayan yerel damlacık bileşenleri maskelenerek beyaz tüy/arka plan korunur ve **Telea Inpainting** ($r=2$ px) ile onarılır.
2. **Gri Seviye Dönüşümü:** Pigment farklarını bastırıp oluk-kabartı (*ridge-valley*) topolojisine odaklanmak için BGR → Gray dönüşümü yapılır.
3. **CLAHE:** `clipLimit=2.0`, `tileGridSize=(8, 8)` ile yerel kontrast artırılır, gürültü büyümesi sınırlanır.
4. **Gürültü Giderme & Standardizasyon:** $3 \times 3$ **Medyan Filtre** tuz-biber gürültüsünü temizler; ROI çıktıları $300 \times 300$ piksel standart matrise normalize edilir.

### Aşama 3 — Tür Bazlı ROI Segmentasyonu (`src/segmentation/`)

`SegmentationRouter`, tür parametresine (`cattle`, `dog`, `cat`) göre uygun segmentere yönlendirir:
- **`CattleMuzzleSegmenter` (`cattle_segmenter.py`):** Otsu eşikleme, $5 \times 5$ morfolojik açma-kapama ve anatomik kontur analizi; D2 tam yüz setinde **`120/120 (%100,0)`**, D1 makro setinde **`99/100 (%99,0)`** başarı.
- **`DogMuzzleSegmenter` (`dog_segmenter.py`):** Köpek yüzünün alt-orta burun penceresinden ($y \in [0.40, 0.85]$, $x \in [0.20, 0.80]$) burun ucu kırpması.
- **`CatFaceSegmenter` (`cat_segmenter.py`):** OpenCV Haar Cascade (`haarcascade_frontalcatface.xml`) ile kedi yüz tespiti; kalite ve 3 sınıflı tür kapısını geçmiş ancak yan açılı kedi karelerinde hem `/identify` hem `/verify` içinde güvenli **merkez-ROI yedeği** devreye girer.

### Aşama 4 — Öznitelik Çıkarımı ve Klasik Hibrit Paket (`src/features/` & `configs/features.yaml`)

`UnifiedFeatureExtractor` ve [hybrid_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/hybrid_extractor.py) **6 klasik yöntemi** ortak sözleşme altında sunar:

| Yöntem | Modül | Çıktı Boyutu / Tipi | Algoritma Özeti |
| --- | --- | --- | --- |
| **`hybrid`** *(Varsayılan)* | `hybrid_extractor.py` | `orb_roi` + `sift_roi` + `sift_full` (`zlib` paketli) | **v2.0 üretim varsayılanı.** ROI üzerinde ORB (1.000) + SIFT (500) ve tam kadrajda SIFT (500) çoklu ölçekli geometrik füzyon. |
| **`orb`** | `keypoint_extractor.py` | $(N, 34)$ (`uint8`) | Hızlı ikili tanımlayıcı (32 bayt + 2 koordinat), patent-serbest ve geriye dönük uyumlu. |
| **`sift`** | `keypoint_extractor.py` | $(N, 130)$ (`float32`) | Ölçek/dönme değişmez 128-D gradyan tanımlayıcı + $(x, y)$ koordinat paketlemesi. |
| **`lbp`** | `lbp_extractor.py` | 160D (`float32`) | Uniform LBP ($R=1, P=8 \Rightarrow 10$ bin) üzerinde $4 \times 4$ mekânsal ızgara ($16 \times 10 = 160$), L2 normalize. |
| **`glcm`** | `glcm_extractor.py` | 72D (`float32`) | 16 gri seviye, 3 mesafe ($1,2,3$) $\times$ 4 yön $\times$ 6 istatistik (`contrast`, `dissimilarity`, `homogeneity`, `energy`, `correlation`, `ASM`). |
| **`lbp_glcm`** | `feature_extractor.py` | 232D (`float32`) | LBP (160) ve GLCM (72) birleşik doku vektörü + L2 normalizasyonu. |

### Aşama 5 — Klasik Hibrit Eşleştirme ve Açık-Küme Karar Motoru (`src/matching/matcher.py` & `configs/thresholds.yaml`)

Pilot doğrulama deneyleri, ham kosinüs skorları `0,98–0,997` bandında yığılan `LBP+GLCM`'nin hibrit ortalamada `ORB/SIFT` sinyalini bastırdığını (`dog AUROC = 0,2356`) gösterdiğinden, v2.0 hibrit motorunda yalnızca geometrik anahtar nokta aileleri birleştirilir:

$$S_{\text{hybrid}}(Q, G) = \sum_{m \in \mathcal{M}_s} w_{s,m} \cdot S_{\text{RANSAC}}^{(m)}(Q, G)$$

Her katman ayrı ayrı `cv2.BFMatcher` + **Lowe Oran Testi** (`0,75`) + **RANSAC Homografi Doğrulaması** (`5,0 px`) ile skorlanır; eski ORB-only kayıtlarla karşılaştırma yapılırken mevcut katman ağırlıkları otomatik normalize edilir.

| Tür | Hibrit Ağırlıklar (`configs/thresholds.yaml`) | `unknown` / `uncertain` Eşiği ($\tau_{\text{unk}}$) | Kesin `match` Eşiği ($\tau_{\text{match}}$) |
| --- | --- | :---: | :---: |
| **Sığır (`cattle`)** | `0,40 orb_roi + 0,60 sift_full` | `0,0410` | `0,1010` |
| **Köpek (`dog`)** | `0,40 orb_roi + 0,60 sift_full` | `0,0287` | `0,0887` |
| **Kedi (`cat`)** | `0,30 orb_roi + 0,30 sift_roi + 0,40 sift_full` | `0,0342` | `0,0942` |

- $\text{Skor} \ge \tau_{\text{match}}$ → **`match`** (Eşleşti + yüzdelik benzerlik)
- $\tau_{\text{unk}} \le \text{Skor} < \tau_{\text{match}}$ → **`uncertain`** (Belirsiz — aday gösterilir)
- $\text{Skor} < \tau_{\text{unk}}$ → **`unknown`** (Kayıtsız / Yabancı birey reddi)

---

## 4. Kullanılan Teknolojiler: Neden Seçildi ve Nasıl Kullanıldı?

### 4.1. Görüntü İşleme ve Bilimsel Hesaplama Katmanı (Python)

| Teknoloji | Neden Seçildi? | Projede Nasıl Kullanıldı? |
| --- | --- | --- |
| **Python 3.12** | Görüntü işleme, bilimsel veri analizi ve modern REST API ekosisteminin endüstri standardı. | Tüm biyometrik çekirdek (`src/`, 58 dosya), FastAPI arka ucu (`api/`, 16 dosya), CLI (`main.py`) ve deney/kalibrasyon betikleri (`scripts/`, 17 dosya). |
| **OpenCV (`opencv-python`)** | C++ tabanlı yüksek performanslı klasik görüntü işleme kütüphanesi. | Parlama bastırma (HSV + `connectedComponentsWithStats` + Telea inpainting), saman/çamur kirlilik kapısı (HSV/Lab + Canny + `HoughLinesP`), CLAHE, Medyan filtre, Laplacian bulanıklık, morfolojik kontur segmentasyonu, Haar Cascade, ORB/SIFT, `BFMatcher`, RANSAC homografi. |
| **scikit-image** | Akademik literatürde standart doku analizi implementasyonları. | `local_binary_pattern` (`lbp_extractor.py`, `occlusion_features.py`) ve `graycomatrix` / `graycoprops` (`glcm_extractor.py`). |
| **scikit-learn & `joblib`** | Klasik ML tür doğrulama, kirlilik sınıflandırma, OOD altuzay modelleme ve biyometrik eğri metrikleri (derin öğrenme kullanmadan). | 3 sınıflı `LinearSVC` + `CalibratedClassifierCV` (`species_classifier_v1.joblib`), 3 altuzaylı `PCA` OOD (`species_ood_v1.joblib`), büyükbaş kirlilik `RandomForest_Shallow` (`cattle_occlusion_v1.joblib`), ROC/AUROC ve karışıklık matrisi hesaplamaları. |
| **NumPy, SciPy, `zlib`** | Vektörel matris aritmetiği ve kompakt ikili öznitelik depolama. | L2 normalizasyonu, Ki-Kare/Kosinüs benzerliği, `float32+uint8+zlib` (seviye 4) kompakt SIFT paketleme (`hybrid_extractor.py`). |
| **Pandas, Matplotlib, Seaborn, PyYAML** | Tekrarlanabilir akademik deney, 300-DPI grafik üretimi ve tek kaynaklı yapılandırma. | E1–E4 + D5 + Hibrit kalibrasyon tabloları, 300-DPI yayın grafikleri ve `configs/*.yaml` eşik yönetimi. |

### 4.2. Arka Uç, Veritabanı ve Güvenlik Katmanı

| Teknoloji | Neden Seçildi? | Projede Nasıl Kullanıldı? |
| --- | --- | --- |
| **FastAPI & Uvicorn** | Yüksek performanslı ASGI çerçevesi, otomatik OpenAPI (`/docs`) ve `run_in_threadpool` ile CPU/I/O ayrımı. | `api/main.py` ve **12 modüler router** altında **68 OpenAPI uç noktası** (`58` yol), `SafeAuditLoggingMiddleware` ve yaşam döngüsü yönetimi. |
| **Pydantic v2** | İstek/yanıt şemalarında otomatik tip doğrulama ve serileştirme güvenliği. | `api/schemas.py` içinde tüm API giriş/çıkış sözleşmeleri. |
| **SQLite WAL (`sqlite3`)** | Kurulumsuz, sıfır gecikmeli, eşzamanlı okuma/yazmaya dayanıklı gömülü ilişkisel veritabanı. | `src/database/db_manager.py` içinde **17 uygulama tablosu**, **19 performans indeksi**, `animal_aux_features` yan tablosu ve süreçler arası sıfır-bağlantılı `os.stat` önbellek tazeleme (`_GetDatabaseFileStamp`). |
| **Supabase & `httpx`** | Opsiyonel bulut PostgreSQL + GoTrue Auth + RLS senkronizasyonu. | `src/database/supabase_client.py` (`AsyncClient` havuzu + temiz `Close()`) ve `docs/supabase_schema.sql`. |
| **Standart `hashlib` + `hmac`** | Harici bağımlılık riski olmadan güçlü kriptografi. | `src/utils/security.py` içinde 200.000 turlu tuzlu **PBKDF2-HMAC-SHA256**, **HS256 JWT** ve `hmac.compare_digest` ile `X-Admin-Key` doğrulaması. |
| **Flask & Pytest** | Hızlı tarayıcı test arayüzü ve izole otomatik test güvencesi. | `src/web/app.py` (`:5000`) ve `tests/` altında **40 test dosyasında 205/205 geçen `pytest` testi**. |

### 4.3. Native Android Mobil İstemci Katmanı

| Teknoloji | Neden Seçildi? | Projede Nasıl Kullanıldı? |
| --- | --- | --- |
| **Kotlin (JVM 17) & Jetpack Compose (Material 3)** | Modern bildirimsel Android UI geliştirme ve reaktif durum yönetimi. | `62` ana Kotlin dosyası (`screens/`, `ui/components/`, `data/`), `15` JUnit test dosyası (**76/76 geçen test**). |
| **AndroidX Navigation Compose** | Tek aktiviteli yapıda rol korumalı ve oturum senkronlu rota yönetimi. | `NavRoutes.kt` ve `ZooIdNavHost.kt` (Welcome → Login/Register → ModeSelect → Home/StrayHome/Guest → Camera → Result / Admin). |
| **CameraX** | Cihazlar arası tutarlı önizleme, flaş/odak ve kararlı fotoğraf çekimi. | `CameraCaptureScreen.kt` (biyometrik kadraj, 3'lü toplu galeri seçimi, yinelenen görsel engeli). |
| **OpenStreetMap (`osmdroid`) & Nominatim** | API anahtarı veya faturalandırma gerektirmeyen tam ekran canlı harita ve ters jeokodlama. | `HomeMapTab.kt`, `MapFilterAndTagComponents.kt`, `LocationPickerMapDialog.kt`, `NominatimGeocodingService.kt` + tek dokunuşla **Google Maps** yol tarifi intent'i. |
| **AndroidX DataStore, Coroutines & `ExifInterface`** | Ana iş parçacığını bloklamadan oturum/tercih saklama, `inJustDecodeBounds` boyut doğrulama ve EXIF-duyarlı 1024 px sıkıştırma. | `UserPreferencesRepository.kt`, `ImageProcessingHelpers.kt`, `LocalImageQualityEvaluator.kt`. |
| **Saf Kotlin `JsonCodec` & `HttpURLConnection`** | Sıfır ek JSON kütüphanesiyle JVM birim testlerinde deterministik ayrıştırma ve aday sunucu failover. | `JsonCodec.kt`, `ZooIdApiClient.kt`, `ZooIdApiModels.kt`. |
| **R8 / ProGuard & `network_security_config.xml`** | Release APK küçültme ve harici ağlarda şifresiz HTTP yasağı. | `build.gradle.kts`, `proguard-rules.pro` ve `network_security_config.xml`. |

---

## 5. Proje Klasör Yapısı ve Kod Mimarisi Rehberi

```text
MABIS/
├── main.py                      # Komut satırı (CLI) giriş noktası (register, identify, evaluate, ablation)
├── requirements.txt             # Python bağımlılıkları (yalnızca izin verilen klasik CV/ML + API paketleri)
├── configs/                     # Tek doğruluk kaynağı YAML yapılandırmaları (5 dosya)
│   ├── enrollment.yaml          # Çoklu kare kayıt (min 3, max 10, hybrid, tutarlılık v2 parametreleri)
│   ├── features.yaml            # LBP, GLCM, SIFT, ORB hiperparametreleri
│   ├── preprocess.yaml          # CLAHE, Medyan, 300x300 ve Specular Glare parametreleri
│   ├── quality.yaml             # Bulanıklık, parlaklık, çözünürlük, kadraj eşikleri ve mesajlar
│   └── thresholds.yaml          # Tür bazlı legacy ORB ve yeni hybrid ağırlık & eşik değerleri
├── models/                      # 5 klasik ML modeli (tür, PCA OOD, sığır kirlilik, köpek/kedi tutarlılık v2) + 3 meta JSON
├── src/                         # Çekirdek Python kütüphanesi (58 dosya)
├── api/                         # FastAPI REST API sunucusu (16 dosya, 12 router, 68 uç nokta)
├── scripts/                     # Veri denetimi, eğitim ve kalibrasyon betikleri (17 dosya)
├── mobile/                      # Native Android projesi (Kotlin + Jetpack Compose: 61 ana + 15 test dosyası)
├── tests/                       # Otomatik Python test paketi (40 dosya, 205/205 geçen test)
├── results/                     # Bilimsel deney tabloları, kalibrasyon JSON'ları, canlı 75/75 raporu ve 300-DPI grafikler
└── docs/                        # Akademik Makale (PDF/MD), 18 Slayt Sunum (PDF/HTML), Konuşmacı Notları, Hesap Bilgileri
```

### 5.1. Çekirdek Python Modülleri (`src/`)

| Paket | Öne Çıkan Dosya ve Sınıflar | Sorumluluğu |
| --- | --- | --- |
| **`src/quality/`** | [gate.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/gate.py) (`QualityGate`), [muzzle_occlusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/muzzle_occlusion.py) (`CattleMuzzleOcclusionDetector`), [animal_validator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/animal_validator.py) | Laplacian bulanıklık, parlaklık, kontrast, çözünürlük, 3 sınıflı tür, PCA OOD ve iki aşamalı büyükbaş burun kirliliği/kapanma kapısı orkestrasyonu. |
| **`src/preprocessing/`** | [preprocessor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/preprocessor.py) (`ImagePreprocessor`), [species_validator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/species_validator.py) (`SpeciesValidator`) | Islak burun parlama giderme (HSV+Telea), CLAHE, medyan filtre, 696-D saf görsel 3 sınıflı `LinearSVC` + 3 altuzaylı `PCA OOD` tür doğrulaması. |
| **`src/segmentation/`** | [router.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/router.py) (`SegmentationRouter`), [cattle_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/cattle_segmenter.py), [dog_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/dog_segmenter.py), [cat_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/cat_segmenter.py) | Türe özel anatomik ROI kırpma, kedi merkez-ROI yedekleme ve $300 \times 300$ standardizasyonu. |
| **`src/features/`** | [hybrid_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/hybrid_extractor.py), [occlusion_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/occlusion_features.py), [feature_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/feature_extractor.py), [lbp_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/lbp_extractor.py), [glcm_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/glcm_extractor.py), [keypoint_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/keypoint_extractor.py) | Hibrit `orb_roi + sift_roi + sift_full` (kompakt `zlib` paketleme), `189-D` büyükbaş kirlilik öznitelikleri ile LBP, GLCM, LBP+GLCM, SIFT ve ORB çıkarıcıları. |
| **`src/matching/`** | [matcher.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/matching/matcher.py) (`MatchingEngine`) | `IdentifyHybrid`, `VerifyHybrid`, `MatchHybrid`, geriye dönük ORB normalizasyonu, Ki-Kare/Kosinüs, `BFMatcher` + Lowe + RANSAC homografi ve 3 bölgeli karar. |
| **`src/enrollment/`** | [enrollment_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/enrollment_manager.py) (`EnrollmentManager`), [consistency_checker.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/consistency_checker.py) (`EnrollmentConsistencyChecker`), [pair_consistency_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/pair_consistency_features.py) (`51-D`) | Çoklu kare ($N \ge 3$) hibrit kayıt orkestrasyonu, yinelenen görsel engeli ve `51-D` klasik ML + `connected_with_floor` aynı-birey biyometrik tutarlılık kapısı v2. |
| **`src/database/`** | [db_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/db_manager.py) (`DatabaseManager`), [supabase_client.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/supabase_client.py), `admin_store.py`, `repository_manager.py` | SQLite WAL **17 tablo + 19 indeks**, `animal_aux_features` yan tablosu, sıfır-bağlantılı `os.stat` önbellek damgalama (`_GetDatabaseFileStamp`) ve Supabase senkronizasyonu. |
| **`src/evaluation/` & `src/experiments/`** | `evaluator.py`, `error_analyzer.py`, `visualizer.py`, `ablation.py`, `run_e1_evaluation.py`, `run_e2_evaluation.py`, `run_e3_evaluation.py` | Rank-1, Macro F1, FAR/FRR, EER, AUROC, $d'$ hesaplamaları, E1–E4 protokolleri ve grafik üretimi. |
| **`src/data/` & `notebooks/`** | `convert_dataset.py`, `convert_d5_cat_dataset.py`, `train_species_classifier.py`, `calibrate_hybrid_thresholds.py`, `calibrate_cat_thresholds.py` | D1–D5 bütünlük denetimi, NTFS hardlink dönüşümü, birey-ayrık Train/Val/Test bölme, 3 sınıflı tür modeli ve hibrit eşik kalibrasyonu. |
| **`src/utils/`** | [security.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/security.py), [animal_media.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/animal_media.py), [config.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/config.py), `geo.py`, `geo_hierarchy.py`, `image_io.py`, `logger.py` | PBKDF2/JWT/RBAC/XSS temizliği, path-traversal korumalı 3-fotoğraflı pasaport medya yönetimi, Haversine mesafe hesabı ve güvenli loglama. |
| **`src/web/`** | `app.py` | Flask tabanlı dokunmatik web test arayüzü (`:5000`). |

### 5.2. FastAPI Arka Uç Katmanı (`api/` — 12 Router, 68 Uç Nokta)

- **[api/main.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/main.py):** FastAPI uygulamasını başlatır, CORS politikasını ve kişisel veri sızdırmayan `SafeAuditLoggingMiddleware` katmanını bağlar.
- **[api/runtime.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/runtime.py):** 10 MB üst sınırlı dosya okuyucu (`HTTP 413`) ve `threading.local()` worker singleton sağlayıcıları.
- **[api/schemas.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/schemas.py):** Tüm Pydantic v2 sözleşmeleri.

| Router Dosyası | Önek | Başlıca Uç Noktalar (Toplam 68 Operasyon / 58 Yol) | Görevi |
| --- | --- | --- | --- |
| `quality.py` | `/` | `POST /quality` | Sunucu tarafı kalite + 3 sınıflı tür + PCA OOD + büyükbaş burun kirliliği denetimi. |
| `registration.py` | `/` | `POST /register` | Çoklu kareyle ($N \ge 3$) hibrit biyometrik kayıt. |
| `identification.py` | `/` | `POST /identify` | 1:N hibrit kimlik tespiti (`default: hybrid`) ve açık-küme kararı. |
| `verification.py` | `/` | `POST /verify` | 1:1 hedef hayvan hibrit doğrulaması. |
| `records.py` | `/` | `PUT/DELETE /animals/{id}`, `GET /animals/{id}/public-profile`, `GET/POST /animals/{id}/photos`, `GET /audit-logs`, `GET /records/export-report` | Kayıt güncelleme/silme, kamuya açık salt-okunur 3-fotoğraf/iletişim profili, korumalı medya servisi ve rapor dışa aktarımı. |
| `individual.py` | `/` | `POST/DELETE /animals/{id}/follow`, `POST /animals/follow/bulk`, `GET /animals/nearby`, `GET /users/me/followed-animals`, `GET/POST /users/me/notifications` | Bireysel hayvan takibi, parmak kaydırmalı toplu takip, 5 km yakındaki zenginleştirilmiş kayıtlar ve durum bildirimleri. |
| `auth.py` | `/auth` | `POST /register`, `/login`, `GET/PUT /profile`, `/facility`, `PUT/PATCH /facility/map-visibility`, `GET/POST /facility/location-change-request`, `PUT /change-password`, `GET/PUT /notification-preferences` | Kimlik doğrulama, 8 haneli salt-sayısal User ID, harita görünürlüğü ve Root onaylı kurum konum değişikliği talebi. |
| `map.py` | `/map` | `GET/POST /focus-points`, `POST /focus-points/upload-image`, `GET /uploads/{filename}`, `GET /my-points`, `GET/POST /focus-points/{id}/replies`, `GET /nearby-institutions`, `GET /reverse-geocode` | Çoklu etiketli + fotoğraflı + kayıtlı hayvan bağlantılı (`linked_animal_id`) + süreli harita ihbarları, kurumsal yanıtlar ve `10 km` yakındaki görünür kurumlar. |
| `stray.py` | `/stray` | `GET /geo-hierarchy`, `POST /hierarchical-search`, `POST/GET /municipal-reports` | Kademeli sokak hayvanı arama ve belediye ihbarları. |
| `invitations.py` | `/invitations` | `GET /search-users`, `POST /send`, `GET /sent`, `GET /inbox`, `POST /{id}/respond`, `POST /{id}/cancel` | Kurum ekip üyesi davetiyeleri. |
| `support.py` | `/support` | `GET /faqs`, `POST /ticket`, `GET /tickets` | SSS ve destek talepleri. |
| `admin.py` | `/admin` | `GET /stats`, `GET/POST /manager-applications`, `GET/POST /location-change-requests`, `GET/POST /citizen-reports`, `GET /audit-logs` | `RequireAdminAuth` korumalı başvuru, kurum konum değişikliği ve ihbar onay yönetimi. |

### 5.3. Veritabanı Tabloları ve İndeks Yapısı (`src/database/db_manager.py`)

Yerel SQLite WAL veritabanı **17 ilişkisel uygulama tablosu** ve **19 performans indeksi** içerir:
- **Biyometri & Denetim:** `animal_records` (`idx_species`, `idx_animal_id`), `animal_aux_features` (`idx_aux_method` — `zlib` SIFT katmanları), `audit_logs` (`idx_audit_animal_id`, `idx_audit_timestamp`).
- **Kullanıcı, Tesis & Onay:** `users` (`idx_users_email`), `user_profiles`, `facilities`, `facility_operations` (`idx_facility_operations_facility`), `facility_location_change_requests` (`idx_facility_loc_req_status`), `manager_applications`.
- **Takip, Bildirim, Harita & Ekip:** `animal_follows` (`idx_animal_follows_user`, `idx_animal_follows_animal`), `user_notifications` (`idx_user_notifications_user_read`), `map_focus_points` (`linked_animal_id`, `linked_animal_snapshot_json`; `idx_map_focus_points_filter`, `idx_map_focus_points_visibility`, `idx_map_focus_points_expires`), `map_point_replies` (`idx_map_point_replies_point`), `citizen_reports` (`idx_citizen_reports_status_loc`), `team_users`, `team_invitations` (`idx_team_invitations_sender`, `idx_team_invitations_recipient`), `support_tickets` (`idx_support_tickets_user`). Ayrıca `data/uploads/animals/` altında `150` hayvan × `3` = **`450` gerçek pasaport fotoğrafı** barındırılır ve tüm kullanıcı kimlikleri (`40` eski kayıt göç edilerek) salt-sayısal 8 haneli formata standardize edilmiştir.

### 5.4. Native Android Uygulaması (`mobile/app/src/main/java/com/zooid/app/` — 61 Ana + 15 Test Dosyası)

| Katman | Temel Dosyalar | Görevi ve Mimari Rolü |
| --- | --- | --- |
| **Uygulama Girişi** | [ZooIdApplication.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ZooIdApplication.kt), [MainActivity.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/MainActivity.kt) | Singleton `UserPreferencesRepository` başlatma; soğuk açılışta ayarlanabilir oturum kalıcılığı politikası (`Dispatchers.IO`). |
| **Ağ & JSON** | [ZooIdApiClient.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiClient.kt), [JsonCodec.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/JsonCodec.kt), [ZooIdApiModels.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiModels.kt) | Singleton HTTP istemcisi, Bearer JWT + `X-Admin-Key`, saf Kotlin JSON ayrıştırıcı, 1024 px EXIF sıkıştırmalı multipart yükleme. |
| **Görsel & Kalite** | [ImageProcessingHelpers.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/image/ImageProcessingHelpers.kt), [LocalImageQualityEvaluator.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/quality/LocalImageQualityEvaluator.kt) | `inJustDecodeBounds` ile orijinal çözünürlük doğrulaması (`224×224` köpek / `312×247` sığır uyumlu), EXIF-duyarlı sıkıştırma, yerel Laplacian/parlaklık denetimi ve garantili `.recycle()`. |
| **Konum & Depo** | `CurrentLocationProvider.kt`, `NominatimGeocodingService.kt`, `AnimalRepository.kt`, `GuestSessionRepository.kt`, `UserPreferencesRepository.kt` | GPS konum izni, Nominatim ters jeokodlama, hesaba izole 3 fotoğraflı kayıt saklama (`zooid_animal_records_prefs.xml`) ve DataStore tercihleri. |
| **Navigasyon** | [NavRoutes.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/navigation/NavRoutes.kt), [ZooIdNavHost.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/navigation/ZooIdNavHost.kt) | Rol bazlı yönlendirme ve oturum senkronizasyonu. |
| **Ana Ekranlar (`screens/`)** | `WelcomeScreen`, `LoginScreen`, `RegisterScreen`, `ModeSelectScreen`, `HomeScreen`, `GuestHomeScreen`, `CameraCaptureScreen`, `ResultScreen`, `AdminDashboardScreen` | Karşılama, kurumsal/bireysel giriş-kayıt, CameraX tarama & 3'lü toplu galeri seçimi, yüzdelik benzerlik sonucu ve Root onay paneli. |
| **Ana Sekmeler & Harita (`ui/components/home/`)** | `HomeDashboardTab`, `HomeRosterAndReportsTab`, `HomeMapTab`, `MapFilterAndTagComponents`, `HomeProfileTab`, `ProfileIdentityHelpers`, `HomeAnalyticsComponents` | Tam ekran `osmdroid` harita + kayıtlı hayvan bağlı ihbar + çoklu etiket/kurum filtresi + Google Maps yol tarifi, 8 haneli salt-sayısal ID kopyalama, hesaba izole yüzsüz avatar (`ic_default_faceless_avatar.xml`), kaydırarak toplu takip ve canlı grafikli raporlar. |
| **Modallar & Fotoğraf Bileşenleri** | `AnimalPassportDetailModal`, `StrayPassportDetailModal`, `AnimalPhotoComponents`, `LocationPickerMapDialog`, `MunicipalReportModal`, `InviteUserModal`, `InvitationInboxModal`, `ProfileModals`, `RemoteImageLoader` | 3 fotoğraflı gerçek pasaport kartı (sıfır mock veri + sahip olmayanlar için `Salt Okunur Bilgi Kartı` + uzak `/animals/` fotoğraf akışı + doğrudan arama + tam düzenleme), haritadan kurum konum seçici ve bildirim/davetiye modalları. |
| **Güvenlik & Paketleme** | [AndroidManifest.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/AndroidManifest.xml), [network_security_config.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/xml/network_security_config.xml), [build.gradle.kts](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/build.gradle.kts), [proguard-rules.pro](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/proguard-rules.pro) | Özel MABIS adaptif ikonu, yerel geliştirme ağı dışı şifresiz HTTP engeli ve R8 küçültme. |

---

## 6. Bilimsel Deneysel Sonuçlar (`29.152` Gerçek Görüntü • E1–E4 + D5 + Hibrit + Canlı `75/75`)

Tüm ölçümler gerçek veri setleri (`D1`: 4.923 sığır, `D2`: 2.847 mobil sığır, `D4`: 8.363 köpek, `D5`: 13.019 gerçek kedi — NTFS hardlink ile `0 MB` ek disk) üzerinden, sıfır veri sızıntısı kuralıyla üretilmiştir (`results/`).

### 6.1. E1 — Kapalı-Küme Karşılaştırma (D1 Zenodo Beef Cattle: 268 Sığır, 3.427 Galeri / 1.228 Test, 3 Tohum)

| Yöntem | Rank-1 (%) | Macro F1 | Precision | Recall | Decidability ($d'$) | EER (%) |
| --- | :---: | :---: | :---: | :---: | :---: | :---: |
| **LBP ($4 \times 4$ Grid)** | **94,41 ± 0,79** | **0,9161 ± 0,0075** | 0,9306 ± 0,0069 | 0,9192 ± 0,0069 | 0,97 ± 0,02 | 19,27 ± 0,10 |
| **GLCM** | 63,76 ± 0,77 | 0,5624 ± 0,0093 | 0,5855 ± 0,0046 | 0,5762 ± 0,0115 | 0,92 ± 0,01 | 22,78 ± 0,11 |
| **LBP + GLCM (232D)** | 92,43 ± 0,54 | 0,8954 ± 0,0074 | 0,9128 ± 0,0078 | 0,8977 ± 0,0071 | **1,08 ± 0,01** | **18,73 ± 0,03** |

### 6.2. E2 — Çapraz Veri Seti & Domain Shift (D1 Makro → D2 Pakistan Mobil Tam Yüz: 280 Kalifiye Birey, 2.457 Görüntü)

| Yöntem | D1 Rank-1 (%) | D2 Rank-1 (%) | $\Delta$ Rank-1 | D1 EER (%) | D2 EER (%) |
| --- | :---: | :---: | :---: | :---: | :---: |
| **LBP** | 94,41 ± 0,79 | 57,15 ± 1,59 | -37,26 puan | 19,27 ± 0,10 | 35,57 ± 0,39 |
| **GLCM** | 63,76 ± 0,77 | 55,08 ± 1,61 | **-8,69 puan** | 22,78 ± 0,11 | **26,52 ± 0,05** |
| **LBP + GLCM** | 92,43 ± 0,54 | **64,70 ± 0,53** | -27,73 puan | 18,73 ± 0,03 | 33,41 ± 0,38 |

- **Temel Bulgu:** Zorlu mobil tam yüz çekimlerinde **LBP + GLCM füzyonu tekil LBP'yi `+7,55` puan geçmiştir**; ayrıca yeni kamera ortamına geçerken karar eşiğinin hedef doğrulama kümesinde yeniden kalibre edilmesi gerektiği kanıtlanmıştır.

### 6.3. E3 — Açık-Küme (Open-Set) ve E4 — Hata Kök-Neden / Parlama Bastırma

- **D1 Açık-Küme (`214` bilinen + `54` yabancı, `2.010` sorgu):** LBP+GLCM `0,8653 ± 0,0078` AUROC ve `FAR = %1` kısıtında `%62,28 ± 1,18` DIR sağlamıştır (LBP `0,8321`, GLCM `0,7426`). `ORB + RANSAC` kalibrasyon kohortu `1:1 AUROC = 0,9675`, `Open-Set AUROC = 0,8888`, $d' = 1,62$, `EER = %12,67` elde etmiştir.
- **E4 Hata Kök-Neden Analizi:** D2 mobil saha hatalarının **`%67,1`'inin (`151/225`)** ıslak burun parlamasından, `%22,2`'sinin bulanıklıktan kaynaklandığı kanıtlanmıştır (D1'de doku benzerliği `%48,0`, bulanıklık `%41,2`). Geliştirilen HSV+Telea parlama bastırma filtresi D2 iç doğrulamada ORB başarımını `%86,67 → %90,00` (**+3,33 puan**) yükseltmiştir.

### 6.4. v2.0 — 3 Sınıflı Saf Görsel Tür Kapısı (`N = 920`) ve D5 Gerçek Kedi (`509` Birey, `13.019` Görüntü)

- **3 Sınıflı Tür Kapısı (`species_features_v1` 696-D + `LinearSVC_Calibrated`, `0,0256 ms/örnek`):**
  - Dokunulmamış test (`212` sığır, `400` köpek, `308` kedi): **Genel Doğruluk `%98,15` (`903/920`)**, **Dengeli Doğruluk `%98,06`**, **Macro-F1 `%98,06`** (Sığır F1 `0,9788`, Köpek F1 `0,9875`, Kedi F1 `0,9755`).
  - **Kısayol Giderimi Stres Testi:** `cat→224×224`, `dog→1600×1200`, `cattle→224×224` tümünde **`10/10` (toplam `30/30`, önceki `v2` kısayol modelinde `0/10`)**.
  - **Telefon Kedileri & Cansız Nesneler:** Siyah-beyaz Palmerston ve tekir kediler **`6/6 (%100,0)`** doğru kabul (`%33,3 → %100,0`); kupa, klavye ve kâğıt **`9/9`** nötr reddedildi (`PCA OOD`).
- **D5 Gerçek Kedi E1 & E3 (`ORB+RANSAC`):** E1 kapalı-kümede **`%93,33` Rank-1** ($d' = 1,44$, `EER = %13,33` — doku `LBP+GLCM` `%77,22` idi), E3 açık-kümede **`0,9619` AUROC** (`CRR = %96,67`, `FAR = %3,33`).

### 6.5. v2.0 — Klasik Hibrit Eşleştirici (Dokunulmamış Test ve Canlı `75/75` FastAPI Doğrulaması)

**Dokunulmamış Açık-Küme Testi (`35` bilinen / `20` yabancı — validation'da kalibre):**

| Tür | Füzyon | ORB → Hibrit Rank-1 | ORB → Hibrit AUROC | ORB → Hibrit EER | ORB → Hibrit DIR | Test FAR (%) |
| --- | --- | :---: | :---: | :---: | :---: | ---: |
| **Sığır** | `0,40 orb_roi + 0,60 sift_full` | 100,0% → **100,0%** | 0,9986 → **1,0000** | 3,93% → **0,00%** | 100,0% → **100,0%** | 5,0% |
| **Köpek** | `0,40 orb_roi + 0,60 sift_full` | 37,14% → **54,29%** | 0,7014 → **0,7021** | 42,14% → **37,50%** | 17,14% → **22,86%** | **0,0%** |
| **Kedi** | `0,30 orb_roi + 0,30 sift_roi + 0,40 sift_full` | 82,86% → **97,14%** | 0,9164 → **0,9786** | 17,14% → **7,86%** | 71,43% → **91,43%** | **0,0%** |

**Canlı FastAPI `POST /identify` Doğrulaması (`75` Hayvan × `3` Kayıt Fotoğrafı; `75` Ayrı 4. Sorgu):**

| Tür (`N = 25`) | Önceki ORB Doğru+Bilinen | **Yeni Hibrit Doğru+Bilinen** | Yanlış Bilinen | Eşik Altı / 0 | Ort. Süre |
| --- | :---: | :---: | :---: | :---: | ---: |
| **Sığır (`cattle`)** | 15/25 (%60,0) | **23/25 (%92,0)** | 1 | 1 | 4,14 sn |
| **Kedi (`cat`)** | 8/25 (%32,0) | **23/25 (%92,0)** | 1 | 1 | 13,79 sn |
| **Köpek (`dog`)** | 3/25 (%12,0) | **5/25 (%20,0)** | 1 | 19 | 4,31 sn |

### 6.6. v2.0 — Büyükbaş Burun Kirliliği / Kapanma Kapısı Doğrulaması (`CattleMuzzleOcclusionDetector`)

Yerel `D1` (`4.923`) ve `D2` (`2.847`) sığır arşivlerindeki **`7.770` gerçek görüntü** salt-okunur taranarak aday kontakt sayfaları görsel olarak doğrulanmış; **`124` gerçek saman/yem/çamur kapanmalı (`55` birey)** ve **`266` temiz (`167` zor negatif + `99` kontrol, `189` birey)** görüntü küratörlenmiştir. Boyut (`28`) ve yineleme (`5`) elemesi sonrası `357` özgün görüntü `animalGroup` bazında sıfır kimlik örtüşmesiyle `train` (`229`), `validation` (`57`: `38` temiz / `19` kapanmış) ve dokunulmamış `test` (`71`: `48` zor negatif temiz / `23` kapanmış) kümelerine bölünmüştür (`data/splits/cattle_occlusion_split.json`). Validation kıyaslamasında (`results/cattle_occlusion_eval.json`) 5 klasik model arasından **`RandomForest_Shallow`** (`val ROC-AUC = 0,8809`, `τ = 0,59`) şampiyon seçilmiştir:

| Değerlendirme Kümesi / Aşama | Doğruluk (%) | Dengeli Doğruluk (%) | ROC-AUC | Temiz FRR (%) | Kapanma Recall (%) |
| --- | :---: | :---: | :---: | :---: | :---: |
| Dokunulmamış Test (`N = 71`) — Aşama 1 Sezgisel (`heuristic_v1`) | 73,24 | 76,81 | — | 33,33 (`16/48`) | 86,96 (`20/23`) |
| **Dokunulmamış Test (`N = 71`) — Aşama 2 `RandomForest_Shallow` (`τ = 0,59`)** | **83,10** | **80,71** | **0,8986** | **12,50 (`6/48`)** | **73,91 (`17/23`)** |
| Genel `D1_val` (`N = 268`) — İlk Kalibresiz Sezgisel Kural | — | — | — | 47,39 (`127/268`) | — |
| Genel `D1_val` (`N = 268`) — Kalibreli Aşama 1 Sezgisel | — | — | — | 11,19 (`30/268`) | — |
| **Genel `D1_val` (`N = 268`) — Aşama 2 Saf ML / Final ML + Aşırı Koruyucu** | — | — | — | **4,10 (`11/268`) / 7,09 (`19/268`)** | — |

Canlı doğrulamada temiz telefon sığır fotoğrafları **`6/6`** kabul edilirken (`p = 0,045–0,170`), iki farklı hayvana ait **`10/10`** gerçek saman/yem kapanmalı sığır fotoğrafı (`animal_0116`, `d2_animal_0401`; `p = 0,72–0,91`) yalnızca kapanma gerekçesiyle reddedilmiştir.

### 6.7. v2.0 — Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Doğrulaması v2 (`EnrollmentConsistencyChecker` + `51-D`)

`1024 px` mobil yükleme boyutunda kimlik-ayrık `validation` ve dokunulmamış `test` üçlüleri (`A1,A2,A3` aynı, `A1,A2,B1` karışık `2+1`, `A1,B1,C1` tam farklı `1+1+1`) üzerinde kalibrasyon yapılmıştır (`results/enrollment_consistency_calibration.json`, `results/enrollment_consistency_v2_eval.json`). Köpek ve kedide `src/enrollment/pair_consistency_features.py` ile çıkarılan `51-D` simetrik saf klasik ikili öznitelikler (ayrıştırılmış ORB/SIFT RANSAC + Lowe oranları, ön-plan elips 3B CIELAB + 2B HSV + `fgMinusBgLabBhatt`, ayna değişmez `3×3` Lab ızgarası, kürk ton farkları, ayna değişmez HOG + `2×2/3×3` uniform LBP) ve `connected_with_floor` graf kuralı kullanılmıştır; v1 kompozit taban çizgisi karşılaştırma için parantez içindedir:

| Tür (`val / test`) | Seçilen Kural / Model (`validation`) | Test Aynı Birey TAR | Test `2+1` Ret | Test `1+1+1` Ret | AUROC (Val / Test) | EER (Test) |
| --- | --- | :---: | :---: | :---: | :---: | :---: |
| **Sığır (`D1+D2`, `40 / 40`)** | `hybridMean ≥ 0,0091` (korundu) | **%100,0** (`D1:25/25`, `D2:15/15`) | **%100,0** (`40/40`) | **%100,0** (`40/40`) | `0,9819 / 0,9911` | — |
| **Kedi v2 (`D5`, `55 / 55`)** | `RandomForest_Shallow`, `connected_with_floor` (`τ=0,3050`, `taban=0,1677`) | **%83,6** *(v1: %82,9)* | **%90,9** *(v1: %91,4)* | **%97,6** *(v1: %94,3)* | `0,9447 / 0,9425` *(v1: 0,9231)* | `%14,65` |
| **Köpek v2 (`D4`, `60 / 60`)** | `HistGradientBoosting_Reg`, `connected_with_floor` (`τ=0,5050`, `taban=0,2777`) | **%66,7** *(v1: %77,8)* | **%82,2** *(v1: %51,1)* | **%96,1** *(v1: %71,1)* | `0,7877 / 0,8398` *(v1: 0,7877)* | `%24,44` |

Canlı regresyon testinde önceki sızıntı vakaları `dog_TR_22924` (`[0,1456; 0,2237; 0,2578]`) ve `dog_TR_88645` (`[0,3275; 0,1506; 0,1920]`) `POST /register` üzerinden `registered = 0` ile reddedilmiştir. Köpekteki `+31,1` (`2+1`) ve `+25,0` (`1+1+1`) puanlık güvenlik sıçramasına karşılık `D4` (`224×224`) setinde `-11,1` puanlık bilinçli TAR ödünleşimi vardır. Yerel setlerden tamamen ayrık **`3×3×5 = 45` gerçek internet fotoğrafı** setinde (`results/internet_test_animals_3x3x5/MANIFEST.md`; `CC BY 4.0` + Wikimedia Commons): **`45/45`** `QualityGate`, **`15/15`** sığır segmentasyonu, **`0`** kopya, **`9/9`** aynı-birey kabul, **`3/3`** `1+1+1` ret, **`9/9`** `2+1` ret ve görülmemiş `img_04/05` sorgularında **`13/18`** hibrit Rank-1 (sığır `6/6`, köpek `5/6`, kedi `2/6`) doğrulanmıştır.

### 6.8. Dürüstçe Kaydedilen 5 Teknik Sınırlama

1. **Düşük Çözünürlüklü Köpek Görüntüleri (`D4, 224×224`):** Burun bölgesi çok az pikselde kaldığı için klasik Hibrit eşleştirici köpekte `%54,29` test Rank-1 / `%20,0` canlı bilinen tanımada kalmıştır (ancak `%0,0` test FAR korunmuştur).
2. **Kedi 3-Katmanlı Doğrusal Tarama Gecikmesi (`13,79 sn`):** Büyük galerilerde saniye altına inmek için iki aşamalı (*Coarse-to-Fine*) ön eleme / FLANN indeksleme önerilir.
3. **Yüksek Çözünürlüklü Kedilerde Bokeh Etkisi:** D5 test kedilerinin `%96,75`'i tür kapısını geçerken arka plan bulanıklığı global Laplacian değerini düşürdüğü için `%48,05`'i global kalite kapısını geçmektedir (ROI-yerel netlik ölçümü önerilir).
4. **Yoğun Çamur Kaplı Gerçek Sığır Örneği Azlığı:** Yerel `D1+D2` arşivinde (`7.770` görüntü) gerçek saman/yem kapanmaları bol (`124` doğrulanmış) bulunurken, yoğun düz çamur kaplı gerçek örnekler sınırlı kaldığından çamur vakaları fiziksel koruyucu kurallarla desteklenmekte olup D3 Elazığ saha çalışmasında gerçek çamurlu örneklerin toplanması planlanmaktadır.
5. **Saha Genişlemesi ve Canlılık:** D3 Elazığ yerel saha çekimi, sahtecilik/canlılık tespiti (*anti-spoofing*) ve büyüme kaynaklı şablon yaşlanması gelecek çalışma kapsamındadır.

---

## 7. Mühendislik Sertleştirme ve Test Kapsamı Özeti

- **Güvenlik (P0):** 200.000 turlu tuzlu **PBKDF2-HMAC-SHA256**, **HS256 JWT**, sahip/yönetici erişim denetimi (`AssertUserOwnershipOrAdmin`, `AssertFacilityOwnershipOrAdmin`), `X-Admin-Key` Root koruması, path-traversal korumalı medya servisi (`animal_media.py`), `.env` gizli anahtar yönetimi ve özyinelemeli `JsonCodec`.
- **Performans & Eşzamanlılık (P1):** `run_in_threadpool`, thread-local CV worker singleton'ları, süreçler arası sıfır-bağlantılı **`os.stat` önbellek damgalama** (`mabis_features.db` + `-wal`), `zlib` sıkıştırılmış `animal_aux_features`, 10 MB upload koruması, EXIF-duyarlı 1024 px sıkıştırma ve `inJustDecodeBounds` ön boyut denetimi.
- **Üretim Hazırlığı & Canlı Demo (P2 + v2.0):** R8 kod/kaynak küçültme, özel MABIS adaptif ikonu, `19` SQLite indeksi, `40` eski kullanıcı ID'sinin salt-sayısal 8 haneli formata taşınması (`0` kalan), 2 kurumsal hesapta toplam `450` gerçek pasaport fotoğrafı (`2 × 75` hayvan × `3`), temiz kurumsal demo hesabı (`biyometri.merkez.elazig@mabis.local` / `Biyometri2026!`) ve fiziksel telefona yüklenmiş `10` gerçek saman/yem kapanmalı test görüntüsü (`MABIS_Kirlilik_Test`).
- **Otomatik Test Güvencesi:** Backend tarafında **40 test dosyasında `205/205` geçen `pytest` testi**; Android tarafında **15 test sınıfında `76/76` geçen JUnit testi** — toplam **`281/281` geçen otomatik test**.

---

## 8. Kapsamlı Teknik Terimler ve Teknolojiler Sözlüğü (A–Z)

### A
- **Ablation Study (Çıkarım / Katkı Deneyi):** Bir sistemdeki bileşenlerin (ör. LBP, GLCM, LBP+GLCM, ORB, Hibrit) tek tek ve birlikte test edilerek her birinin başarıma katkısının ölçülmesi.
- **Adaptive Icon (Adaptif Uygulama İkonu):** Android 8.0+ (API 26) sürümlerinde ön plan ve arka plan katmanlarını ayrı tanımlayarak her cihaz maskesine uyan launcher simgesi.
- **ASGI (Asynchronous Server Gateway Interface):** Python web uygulamalarının eşzamanlı (`async/await`) HTTP isteklerini işlemesini sağlayan standart sunucu arayüzü (FastAPI + Uvicorn).
- **Audit Log (Denetim İzi):** Kimlik kaydı, güncelleme, silme ve yönetici onaylarının zaman damgası ve kullanıcı kimliğiyle `audit_logs` tablosuna kaydedilmesi.
- **AUROC (Area Under the ROC Curve):** Sınıflandırıcının veya biyometrik sistemin tüm karar eşiklerindeki ayırt ediciliğini 0 ile 1 arasında ölçen metrik (1.0 mükemmel ayrım).

### B
- **BAC (Balanced Accuracy / Dengeli Doğruluk):** Dengesiz sınıflarda duyarlılık ve özgüllüğün ortalaması; $\text{BAC} = 1 - \frac{\text{FAR} + \text{FRR}}{2}$.
- **Bearer Token:** HTTP `Authorization: Bearer <token>` başlığı içinde gönderilen kriptografik erişim belirteci.
- **BFMatcher (Brute-Force Matcher):** OpenCV'de bir sorgu görüntüsündeki her anahtar nokta tanımlayıcısını galeri tanımlayıcılarıyla karşılaştıran eşleştirici (`NORM_HAMMING` veya `NORM_L2`).
- **BLOB (Binary Large Object):** SQLite veritabanında NumPy vektörlerinin veya sıkıştırılmış SIFT tanımlayıcılarının ham bayt dizisi olarak saklandığı sütun tipi.
- **Bokeh (Alan Derinliği Bulanıklığı):** Yüksek çözünürlüklü portre fotoğraflarında ön plandaki hayvan netken arka planın kasıtlı bulanık olması durumu; global Laplacian netlik skorunu düşürebilir.
- **Biyometri (Biometrics):** Bir canlının parmak izi, burun deseni veya yüz geometrisi gibi benzersiz fiziksel özellikleriyle kimliklendirilmesi bilimi.

### C
- **CalibratedClassifierCV:** `LinearSVC` gibi olasılık üretmeyen doğrusal sınıflandırıcıların karar skorlarını kalibre ederek güvenilir sınıf olasılıklarına ($p_{\text{cattle}}, p_{\text{dog}}, p_{\text{cat}}$) dönüştüren `scikit-learn` sarmalayıcısı.
- **CameraX:** Google Jetpack'in kamera donanım farklılıklarını soyutlayan, yaşam döngüsüne duyarlı modern Android kamera kütüphanesi.
- **Chi-Square Distance (Ki-Kare Mesafesi):** İki doku histogramı (ör. LBP) arasındaki farkı ölçen istatistiksel mesafe metriği.
- **Connected Component (Bağlı Bileşen / Bağlı Graf):** Yönsüz grafta birbirine eşik-üstü kenarlarla ulaşılabilen düğüm kümesi; MABIS'te kayıt içi tutarlılık kontrolünde *sol–ön–sağ* açılı aynı hayvan karelerini kabul edip izole farklı hayvan karelerini ayırmak için BFS ile hesaplanır.
- **CLAHE (Contrast Limited Adaptive Histogram Equalization):** Görüntüyü karolara (`8×8`) bölüp yerel kontrastı artıran, gürültüyü `clipLimit` ile sınırlayan ön işleme algoritması.
- **Closed-Set Identification (Kapalı-Küme Tanıma):** Sorgulanan her hayvanın galeride mutlaka kayıtlı olduğunun varsayıldığı değerlendirme senaryosu.
- **CORS (Cross-Origin Resource Sharing):** Tarayıcıların hangi alan adlarından API'ye istek atabileceğini belirleyen güvenlik politikası.
- **Cosine Similarity (Kosinüs Benzerliği):** İki vektör arasındaki açının kosinüsü ile benzerlik ölçümü.
- **Coroutine & `Dispatchers.IO`:** Kotlin'de ana UI iş parçacığını kilitlemeden ağ, dosya ve görsel işlemlerini arka planda yürütme mekanizması.
- **CRR (Correct Rejection Rate):** Açık-küme senaryosunda kayıtsız yabancı hayvanların doğru şekilde `unknown` olarak reddedilme oranı ($\text{CRR} = 1 - \text{FAR}$).

### D
- **DataStore Preferences:** Android Jetpack'in Coroutines ve `Flow` tabanlı asenkron yerel tercih depolama kütüphanesi.
- **Decidability Index ($d'$):** Gerçek (genuine) ve sahte (impostor) benzerlik dağılımlarının ayrışma derecesi: $d' = \frac{|\mu_g - \mu_i|}{\sqrt{\frac{1}{2}(\sigma_g^2 + \sigma_i^2)}}$.
- **DET Curve (Detection Error Tradeoff):** FAR ve FRR hata oranlarının karşılaştırıldığı biyometrik grafik.
- **DIR @ FAR (Detection and Identification Rate at Fixed FAR):** Sabit bir yanlış kabul oranı (ör. `%1` FAR) altında bilinen hayvanların doğru kimlikle tespit edilme oranı.
- **Domain Shift (Etki Alanı Kayması):** Kontrollü makro veriden (D1) farklı kamera/ışık dağılımlı mobil saha verisine (D2) geçildiğinde yaşanan başarım düşüşü.
- **Duplicate Fingerprint (Yinelenen Görsel Parmak İzi):** Çoklu kare kaydında aynı fotoğrafın birden fazla yuvaya yüklenmesini engellemek için üretilen algısal/kriptografik görsel özeti.

### E–F
- **EER (Equal Error Rate — Eşit Hata Oranı):** FAR ile FRR'nin eşit olduğu nokta; ne kadar düşükse doğrulama o kadar güçlüdür.
- **Enrollment (Biyometrik Kayıt):** Bir bireyin birden fazla kaliteli fotoğrafının işlenerek şablon halinde veritabanına kaydedilmesi.
- **EXIF (Exchangeable Image File Format):** JPEG dosyalarındaki kamera yönelim/çekim meta verileri; dikey fotoğrafların yan dönmemesi için okunarak piksel matrisi düzeltilir.
- **FAR (False Acceptance Rate):** Farklı veya kayıtsız bir hayvanın yanlışlıkla kayıtlı bir bireyle eşleştirilme oranı (güvenlik hatası).
- **FastAPI:** Python tip ipuçları ve Pydantic üzerine kurulu yüksek performanslı REST API çerçevesi.
- **Feature Fusion (Öznitelik Füzyonu):** Birden fazla betimleyicinin (LBP+GLCM veya `orb_roi + sift_roi + sift_full`) birleştirilerek ayırt ediciliğin artırılması.
- **FRR (False Rejection Rate):** Gerçekten kayıtlı olan bir hayvanın yanlışlıkla reddedilme oranı (kullanılabilirlik hatası).

### G–H
- **Gallery & Probe (Galeri ve Sorgu):** Galeri kayıtlı şablon havuzu, Probe ise tanınmak üzere gönderilen yeni sorgu görüntüsüdür.
- **Genuine vs. Impostor Pair:** Aynı bireye ait çift *Genuine*, farklı bireylere ait çift *Impostor* olarak adlandırılır.
- **GLCM (Gray-Level Co-occurrence Matrix):** Gri seviye piksel çiftlerinin mesafe ve yönelim bazlı birlikte bulunma istatistikleri.
- **Haar Cascade Classifier:** OpenCV'de dikdörtgen özelliklerle nesne/yüz (kedi yüzü) tespiti yapan klasik algılayıcı.
- **Hamming Distance:** İkili tanımlayıcılarda (ORB) iki bit dizisi arasındaki farklı bit sayısı.
- **Hardlink (NTFS Sabit Bağlantı):** Aynı fiziksel dosya verisine iki farklı klasörden sıfır ek disk tüketimiyle erişim sağlayan dosya sistemi bağlantısı (D5 kedi verisinde `0 MB` ek alan).
- **Hard Negative (Zor Negatif):** Sınıflandırıcının yanlışlıkla pozitif (ör. kirli/kapanmış) saymaya yatkın olduğu ama gerçekte negatif (temiz kahverengi/sarı-ışıklı sığır burnu) olan eğitim/test örnekleri; yanlış ret (FRR) oranını düşürmek için özellikle modele öğretilir.
- **Haversine Formülü:** İki enlem/boylam koordinatı arasındaki küresel yüzey mesafesini hesaplayan denklem (`5 km` / `10 km` harita filtreleri).
- **HMAC (Hash-Based Message Authentication Code):** Gizli anahtar ve SHA-256 ile veri bütünlüğü/kimlik doğrulama mekanizması.
- **Homografi (Homography Matrix):** İki görüntü düzlemi arasındaki $3 \times 3$ projektif dönüşüm matrisi.
- **HoughLinesP (Olasılıksal Hough Doğru Dönüşümü):** Kenar haritası üzerindeki doğrusal parçaları (ör. sığır burnu önündeki ince saman ve yem sapları) tespit eden klasik OpenCV algoritması.
- **Hybrid Keypoint Matcher (Klasik Hibrit Eşleştirici):** MABIS v2.0'da `orb_roi`, `sift_roi` ve `sift_full` RANSAC skorlarını türe özel kalibre ağırlıklarla birleştiren saf klasik eşleştirme motoru.

### I–L
- **Identification (1:N Tanıma):** Sorgu görüntüsünü galerideki tüm kayıtlarla karşılaştırıp kimlik tespiti yapan mod.
- **inJustDecodeBounds:** Android `BitmapFactory.Options` içinde pikselleri RAM'e yüklemeden yalnızca görüntünün gerçek genişlik/yükseklik bilgisini okuyan bayrak.
- **Inpainting (Telea Algoritması):** Maskelenmiş bozuk piksellerin (ıslak burun parlaması) komşu sağlıklı piksellerden onarılması.
- **inSampleSize:** Android'de büyük görüntüleri $2^k$ oranında küçülterek RAM/OOM riskini azaltan alt-örnekleme parametresi.
- **Intra-Enrollment Consistency (Kayıt İçi Tutarlılık):** Tek bir kayıt oturumundaki birden çok fotoğrafın aynı bireye ait olduğunu veritabanına yazmadan önce doğrulayan kapı (`EnrollmentConsistencyChecker` v2; köpek ve kedide `51-D` klasik ML + `connected_with_floor` graf kuralı, sığırda `hybridMean`).
- **Jetpack Compose:** Kotlin `@Composable` fonksiyonlarıyla reaktif Android arayüzü geliştirme araç takımı.
- **JWT (JSON Web Token — HS256):** Durumsuz (stateless) kimlik doğrulama sağlayan kriptografik imzalı erişim belirteci.
- **Laplacian Variance:** Görüntünün ikinci türevinin varyansı; netliği nicel olarak ölçer.
- **LBP (Local Binary Pattern):** Aydınlatma değişimlerine dayanıklı yerel mikro-doku ikili örüntü özniteliği.
- **LinearSVC:** Yüksek boyutlu klasik görsel vektörlerde (696-D) çok hızlı ve kararlı sınıf ayrımı yapan Doğrusal Destek Vektör Makinesi.
- **Lowe Ratio Test:** Anahtar nokta eşleştirmede en yakın iki komşu mesafesi oranını ($\frac{d_1}{d_2} < 0.75$) kontrol ederek belirsiz eşleşmeleri eleyen filtre.

### M–P
- **Median Filter (Medyan Filtre):** Kenarları koruyarak tuz-biber gürültüsünü temizleyen $3 \times 3$ doğrusal olmayan filtre.
- **Morphological Operations:** İkili maskelerde gürültü temizleme ve bölge birleştirme için kullanılan aşındırma, genişletme, açma ve kapama işlemleri.
- **Multi-Tenancy (Çok Kiracılı Mimari):** Farklı kurumların (`FAC-<id>`) verilerinin aynı altyapıda birbirinden izole tutulması.
- **Network Security Config:** Android'de şifresiz HTTP kullanımını yalnızca yerel geliştirme adresleriyle sınırlandıran güvenlik politikası.
- **Nominatim:** OpenStreetMap üzerinde ücretsiz adres arama ve ters jeokodlama servisi.
- **Occlusion / Kapanma Kapısı (`CattleMuzzleOcclusionDetector`):** Büyükbaş burun dokusunu örten saman, yem veya çamur katmanlarını klasik HSV/Lab + `HoughLinesP` + `189-D` `RandomForest_Shallow` ile tespit edip kayda/taramaya alınmasını engelleyen kalite modülü.
- **OOD (Out-of-Distribution / Dağılım-Dışı Tespit):** Eğitimdeki bilinen hayvan sınıflarının (sığır, köpek, kedi) dışındaki cansız nesnelerin (kupa, klavye, kâğıt) tespit edilip nötr reddedilmesi.
- **OOM (`OutOfMemoryError`):** Mobil cihazda tam çözünürlüklü ham Bitmap'lerin kontrolsüz yüklenmesi sonucu oluşan bellek taşması hatası.
- **Open-Set Identification (Açık-Küme Tanıma):** Galeride kaydı olmayan yabancı hayvanların doğru biçimde `unknown` olarak reddedilmesini zorunlu kılan gerçek dünya senaryosu.
- **ORB (Oriented FAST and Rotated BRIEF):** Patent-serbest, dönmeye dayanıklı ve hızlı ikili anahtar nokta algoritması.
- **osmdroid:** Android'de API anahtarı gerektirmeden native OpenStreetMap harita katmanları sunan açık kaynak kütüphane.
- **PBKDF2-HMAC-SHA256:** 200.000 turlu rastgele tuzlu parola özetleme fonksiyonu.
- **PCA (Principal Component Analysis):** Verinin ana varyans altuzayını çıkaran boyut indirgeme tekniği; MABIS'te her tür için 32 bileşenli yeniden yapılandırma hatası tabanlı OOD korumasında kullanılır.
- **ProGuard / R8:** Android release derlemesinde kullanılmayan kod ve kaynakları temizleyen optimizasyon aracı.
- **Pydantic:** Python tip ipuçlarıyla çalışma zamanı şema doğrulama kütüphanesi.

### Q–S
- **Quality Gate (Kalite Kapısı):** Düşük kaliteli, yanlış türden, cansız nesneli veya saman/çamur kaplı sığır karelerini işlemin en başında reddeden denetim katmanı.
- **RandomForest_Shallow (Sığ Rastgele Orman):** Derinliği sınırlandırılmış çoklu karar ağaçlarından oluşan, aşırı öğrenmeye dirençli klasik topluluk (ensemble) sınıflandırıcısı; MABIS'te `189-D` sığır burun kirliliği kapısında (`cattle_occlusion_v1.joblib`) şampiyon modeldir.
- **Rank-1 Accuracy:** 1:N tanımada 1. sırada döndürülen kimliğin gerçek kimlikle eşleşme yüzdesi.
- **RANSAC (Random Sample Consensus):** Gürültülü eşleşmeler (outliers) içinden geometrik olarak tutarlı doğru eşleşmeleri (inliers) seçen dayanıklı kestirim algoritması.
- **RBAC (Role-Based Access Control):** Kullanıcı rolüne (`user`, `vet_clinic`, `municipality`, `shelter`, `admin`) göre yetkilendirme modeli.
- **RLS (Row-Level Security):** PostgreSQL/Supabase üzerinde satır düzeyinde erişim kontrolü.
- **ROI (Region of Interest — İlgi Bölgesi):** Biyometrik bilginin yoğunlaştığı hedef bölgenin (burun veya yüz) kırpılmış hali.
- **`run_in_threadpool`:** FastAPI/Starlette içinde bloklayıcı CPU/SQLite işlemlerini ana asenkron olay döngüsünü dondurmadan ayrı işçi havuzunda yürütme aracı.
- **Shortcut Learning (Kısayol Öğrenme):** Bir sınıflandırıcının gerçek görsel doku yerine veri setindeki çözünürlük/en-boy oranı gibi yapay ipuçlarını ezberlemesi (MABIS v2.0'da tespit edilip tamamen giderildi).
- **SIFT (Scale-Invariant Feature Transform):** Ölçek ve dönme değişimlerine dayanıklı 128 boyutlu klasik anahtar nokta algoritması.
- **Singleton & Thread-Local:** Çok iş parçacıklı sunucuda her işçi thread'in kendi izole OpenCV/motor örneğini bir kez oluşturup güvenle paylaşması.
- **Specular Glare (Aynasal Parlama):** Islak burun yüzeyinde ışığın doğrudan yansımasıyla oluşan parlak beyaz doku kaybı bölgeleri.
- **StratifiedGroupKFold:** Sınıf oranlarını korurken aynı bireye (`animalGroup`) ait görüntülerin hem eğitim hem test kümesine düşmesini (kimlik sızıntısını) kesin olarak engelleyen çapraz doğrulama/bölme stratejisi.

### T–Z
- **Template (Biyometrik Şablon):** Ham fotoğraf yerine veritabanında saklanan matematiksel öznitelik/tanımlayıcı temsili.
- **Template Poisoning (Karma Şablon Zehirlenmesi):** Aynı kimlik (`animal_id`) altına farklı hayvan fotoğraflarının kaydedilmesiyle kimlik galerisinin bozulması riski; `EnrollmentConsistencyChecker` ile engellenir.
- **Verification (1:1 Doğrulama):** İddia edilen tek bir kimliğin (`animal_id`) biyometrik örnekle eşleşip eşleşmediğini kontrol eden mod.
- **WAL (Write-Ahead Logging):** SQLite'ta eşzamanlı okuma ve yazma performansını artıran günlüklü depolama modu (`mabis_features.db-wal`).
- **Write / `os.stat` Invalidation:** Bellek içi galeri önbelleğinin hem yazma anında hem de süreçler arası dosya zaman damgası (`mtime`/`size`) değiştiğinde otomatik yenilenmesi.
- **XSS Sanitization (`SanitizeText`):** Kullanıcı girdilerindeki betik enjeksiyon karakterlerinin saklanmadan önce temizlenmesi.
- **`zlib` Sıkıştırma:** Yardımcı SIFT koordinat ve tanımlayıcılarının SQLite `animal_aux_features` tablosunda kompakt saklanması için kullanılan standart sıkıştırma algoritması.
