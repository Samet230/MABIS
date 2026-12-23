# MABIS (ZooID) — Proje Dizin Yapısı ve Kod Dosyaları Detaylı Açıklama Raporu

> **Tarih:** 22 Aralık 2026 • **Kapsam:** Varyant A (Saf Klasik Görüntü İşleme + Klasik ML; derin öğrenme kütüphanesi yok) • **Doğrulama:** AST ve dosya sistemi taramasıyla `%100` kaynak dosyasından üretilmiştir.

Bu rapor, `MABIS` deposundaki **her dizini** ve **her kod/yapılandırma dosyasını** tek tek açıklar: her dosyanın ne işe yaradığı, hangi sınıfları/fonksiyonları/`@Composable` bileşenleri/HTTP rotalarını/SQL tablolarını/sabitleri içerdiği ve mimari içindeki yeri doğrudan güncel kaynak koddan çıkarılmıştır.

## 1. Genel Bakış ve Dosya Envanteri

| Katman / Dizin | Dosya Sayısı | Toplam Satır | Rol |
| --- | ---: | ---: | --- |
| Kök `main.py` + `configs/` | `1` `.py` + `5` `.yaml` | `399` (`.py`) | CLI giriş noktası ve tek doğruluk kaynaklı YAML eşikleri |
| `src/` (Python çekirdek + Flask web) | `58` `.py` + `1` `.html` + `1` `.xml` | `18,783` (`.py`) | Biyometrik motor, veritabanı, kalite/tür/kirlilik kapıları, deneyler ve web paneli |
| `api/` (FastAPI REST arka uç) | `16` `.py` (`4` kök + `12` router) | `6,946` | `68` OpenAPI uç noktası, JWT/RBAC, threadpool delegasyonu |
| `scripts/` (Kalibrasyon & veri araçları) | `17` `.py` | `6,584` | Split, denetim, kirlilik madenciliği/eğitimi, tutarlılık kalibrasyonu, QA ızgarası, ikon üretici |
| `notebooks/` (Deney ve eğitim betikleri) | `5` `.py` (+ `.gitkeep`) | — | Tür sınıflandırıcı eğitimi, karışıklık testi ve eşik kalibrasyonları |
| `tests/` (Python `pytest` paketi) | `41` `.py` (`40` `test_*.py` + `__init__.py`) | `6,769` | `205/205` geçen otomatik Python birim/entegrasyon testi |
| `mobile/app/src/main/` (Android Kotlin) | `61` `.kt` + `95` drawable + XML | `41,547` (`.kt`) | Jetpack Compose + CameraX + `osmdroid` istemci uygulaması |
| `mobile/app/src/test/` (Android JUnit) | `15` `.kt` | `2,031` | `76/76` geçen JVM birim testi |
| **Toplam Python + Kotlin Kodu** | **`133` `.py` (notebooks hariç) + `76` `.kt`** | **`83,059`** | **Toplam `281/281` geçen otomatik test** |

```mermaid
flowchart LR
    Mobile["mobile/ (61 Kotlin + Compose + CameraX + osmdroid)"] -->|"REST + JWT"| Api["api/ (12 Router • 68 OpenAPI Uç Noktası)"]
    Web["src/web/ (Flask :5000 + index.html)"] --> Core["src/ (58 Python • Biyometrik Çekirdek)"]
    Cli["main.py (CLI)"] --> Core
    Api -->|"run_in_threadpool"| Core
    Core --> Cfg["configs/*.yaml (5 Konfigürasyon)"]
    Core --> Models["models/ (5 Joblib Model + 3 Meta JSON)"]
    Core --> Db["data/database/mabis_features.db (SQLite WAL)"]
    Scripts["scripts/ & notebooks/"] --> Core
    Tests["tests/ (40 pytest) & mobile/test (15 JUnit)"] -.-> Api
    Tests -.-> Core
```

### Tam Üst Dizin Ağacı
```text
MABIS/
├── main.py                      # CLI giriş noktası
├── configs/                     # 5 YAML konfigürasyon dosyası (tek doğruluk kaynağı)
├── src/                         # 58 Python çekirdek modülü (12 alt paket + Haar cascade + Flask şablonu)
│   ├── data/                    # Dönüştürme, bölme ve sentetik benchmark
│   ├── database/                # SQLite WAL, AdminStore, RepositoryManager, SupabaseClient
│   ├── enrollment/              # Çoklu kare kayıt + aynı-birey bağlı graf tutarlılık kapısı
│   ├── evaluation/              # Biyometrik metrikler, hata kök-neden analizi, 300-DPI grafikler
│   ├── experiments/             # E1, E2, E3, E4, ablasyon ve hiperparametre araması
│   ├── features/                # LBP, GLCM, ORB/SIFT, Hibrit, Tür (696-D) ve Kirlilik (189-D)
│   ├── matching/                # Kosinüs/Chi2, RANSAC ve tür ağırlıklı Hibrit eşleştirici
│   ├── preprocessing/           # HSV+Telea parlama bastırma, CLAHE, 3 sınıflı tür + PCA OOD
│   ├── quality/                 # QualityGate, AnimalBiometricValidator, CattleMuzzleOcclusionDetector
│   ├── segmentation/            # Sığır/köpek/kedi ROI yönlendirici + cascades/haarcascade_frontalcatface.xml
│   ├── utils/                   # Config, medya/path-traversal, geo, logger, güvenlik/PBKDF2/JWT
│   └── web/                     # Flask yönetim paneli (:5000) + templates/index.html
├── api/                         # FastAPI servis katmanı (:8000, 16 Python dosyası, 12 router)
├── scripts/                     # 17 kalibrasyon, veri denetimi, kirlilik ve QA betiği
├── notebooks/                   # 5 eğitim/kalibrasyon/denetim betiği
├── tests/                       # 41 dosya (40 test_*.py — 205/205 geçen pytest testi)
├── mobile/                      # Android Kotlin/Compose istemcisi (61 ana + 15 test .kt, 95 drawable)
├── models/                      # Eğitilmiş klasik modeller (*.joblib + meta JSON)
├── data/                        # raw/ (salt-okunur 29.152 görsel), splits/, database/, uploads/, external/
├── results/                     # Kalibrasyon JSON'ları, QA ızgaraları, figures/, tables/, telefon test setleri
├── docs/                        # Akademik makale, sunum, raporlar, HESAP_BILGILERI.md, SQL şema
├── references/papers/           # 5 indirilen akademik referans PDF'i
└── logs/                        # zooid.log uygulama günlüğü
```

## 2. Kök Dizin Dosyaları

| Dosya | Boyut (bayt) | Satır | Açıklama |
| --- | ---: | ---: | --- |
| [.env](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/.env) | `714` | `—` | Yerel ortam değişkenleri (API/yönetici anahtarları, opsiyonel Supabase ayarları ve demo seed bayrağı). Güvenlik nedeniyle gizli içerik bu raporda yer almaz; git takibine alınmaz. |
| [.env.example](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/.env.example) | `638` | `16` | `.env` şablon dosyası. Projeyi yeni ortamda kurarken doldurulması gereken ortam değişkeni isimlerini içerir. |
| [.gitignore](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/.gitignore) | `997` | `—` | Git tarafından izlenmemesi gereken ağır veri setleri, sanal ortam (`.venv`), derleme çıktıları (`build/`), `.env` ve geçici önbellek kurallarını tanımlar. |
| [AGENTS.md](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/AGENTS.md) | `5,948` | `119` | Yapay zekâ kod asistanları için proje bağlamı ve değişmez kısıt kuralları: Varyant A (saf klasik görüntü işleme, derin öğrenme yasak), izinli kütüphaneler, modül/API sözleşmeleri, test ve veri güvenliği kuralları. |
| [main.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/main.py) | `18,247` | `399` | Komut satırı (CLI) giriş noktası (`399` satır). Alt komutları (`HandleRegisterCommand`, `HandleIdentifyCommand`, `HandleVerifyCommand`, `HandleWebCommand`, `HandleSplitCommand`, `HandleConvertCommand`, `HandleAblationCommand`, `HandleDeleteCommand`, `HandleAuditCommand`) `BuildCommandLineParser` üzerinden yönlendirir. |
| [pytest.ini](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/pytest.ini) | `197` | `9` | `pytest` yapılandırması: `testpaths = tests`, `test_*.py` / `Test*` / `test_*` keşif desenleri, `-v --tb=short` çıktı biçimi ve uyarı filtreleri. |
| [README.md](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/README.md) | `4,684` | `102` | Projenin hızlı başlangıç rehberi, mimari özeti, kurulum ve çalıştırma komutları. |
| [requirements.txt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/requirements.txt) | `647` | `31` | Python bağımlılık listesi (tamamı Varyant A uyumlu): `opencv-python`, `scikit-image`, `scikit-learn`, `numpy`, `scipy`, `pillow`, `matplotlib`, `seaborn`, `pandas`, `fastapi`, `uvicorn[standard]`, `python-multipart`, `pydantic`, `pyyaml`, `httpx`, `passlib[bcrypt]`, `bcrypt`, `cryptography`, `pytest`. |
| [ROADMAP.md](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/ROADMAP.md) | `5,926` | `95` | Projenin faz bazlı geliştirme yol haritası ve tamamlanan/planlanan kilometre taşları. |

#### [main.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/main.py) — `399` satır (`18,247` bayt)
- **Ne işe yarar:** Projenin komut satırı (CLI) arayüzü. Alt komutları (`register`, `identify`, `verify`, `web`, `split`, `convert`, `ablation`, `delete`, `audit`) doğrudan `src/` modüllerine bağlar.
- **Önemli kısımlar ve işleyiş:** Her komut için ayrı `Handle*Command` işleyicisi barındırır; argüman ayrıştırması `BuildCommandLineParser()` içinde toplanır ve tek sorumluluk ilkesini izler.
- **Modül fonksiyonları:** `HandleRegisterCommand`, `HandleIdentifyCommand`, `HandleVerifyCommand`, `HandleWebCommand`, `HandleSplitCommand`, `HandleConvertCommand`, `HandleAblationCommand`, `HandleDeleteCommand`, `HandleAuditCommand`, `BuildCommandLineParser`, `Main`

## 3. Konfigürasyon Dosyaları (`configs/` — 5 YAML)

### [configs/enrollment.yaml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/configs/enrollment.yaml) (`2,918` bayt)
- **Ne işe yarar:** Çoklu kareyle kayıt (FR-04) ve kayıt içi aynı-birey tutarlılık kapısı (v1 + v2) parametrelerini tek merkezden yönetir.
- **Önemli parametreler:** `min_shots_required: 3`, `max_shots_allowed: 10`, `default_feature_method: 'hybrid'`, `enforce_quality_gate: true`, `allow_cattle_fallback_segmentation: false` (sığırda kontur yoksa kör merkez kırpmayı kapatır). `consistency_check:` bloğu validation kümesinde kalibre edilen eşikleri taşır: sığır `hybridMean >= 0.0091`; kedi v2 (`models/cat_consistency_v2.joblib`, `connected_with_floor`, `τ=0.3050`, `minPairFloor=0.1677`); köpek v2 (`models/dog_consistency_v2.joblib`, `connected_with_floor`, `τ=0.5050`, `minPairFloor=0.2777`).

### [configs/features.yaml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/configs/features.yaml) (`782` bayt)
- **Ne işe yarar:** Tüm klasik öznitelik çıkarıcıların (LBP, GLCM, SIFT, ORB) deterministik parametre dosyasıdır.
- **Önemli parametreler:** LBP (`radius=1, n_points=8, uniform` + genişletilmiş `radius=3, n_points=24`), GLCM (`distances=[1,2,3]`, 4 açı `[0°,45°,90°,135°]`, `levels=16`, 6 özellik), SIFT (`n_features=500`, `lowe_ratio=0.75`), ORB (`n_features=1000`, `ransac_reproj_threshold=5.0`).

### [configs/preprocess.yaml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/configs/preprocess.yaml) (`397` bayt)
- **Ne işe yarar:** Ön işleme hattının (`ImagePreprocessor`) hedef boyut, kontrast ve parlama bastırma ayarlarını tutar.
- **Önemli parametreler:** Hedef ROI `300×300`, CLAHE (`clip_limit=2.0`, `tile_grid_size=[8,8]`), `median_filter.kernel_size=3`, `gaussian_blur=[3,3] / sigma=0.5`, `specular_glare` (`enabled=true`, `value_threshold=242`, `saturation_threshold=45`, `max_component_area_ratio=0.025`, `inpaint_radius=2`).

### [configs/quality.yaml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/configs/quality.yaml) (`2,282` bayt)
- **Ne işe yarar:** Python çekirdeği ve Android istemcinin paylaştığı **tek doğruluk kaynaklı** kalite ve büyükbaş kirlilik eşikleri dosyasıdır.
- **Önemli parametreler:** `blur.laplacian_var_min=45.0` (önerilen `70.0`), `brightness=[40.0, 220.0]`, `resolution>=160×160` (`min_roi_area=25600`), `framing=[0.25, 0.95]`, `cattle_occlusion` (HSV saman maskesi + `HoughLinesP` lif yoğunluğu + CIELAB çamur maskesi + blok Laplacian `<9.0`) ve tüm Türkçe kullanıcı red mesajları.

### [configs/thresholds.yaml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/configs/thresholds.yaml) (`1,864` bayt)
- **Ne işe yarar:** Tür bazlı açık-küme (`unknown` / `uncertain` / `match`) karar eşiklerini ve klasik hibrit füzyon ağırlıklarını tanımlar.
- **Önemli parametreler:** Legacy ORB eşikleri (`cattle 0.15/0.24`, `dog 0.09/0.18`, `cat 0.1533/0.2533`) ile yeni `hybrid:` bölümü: sığır `0.40 orb_roi + 0.60 sift_full` (`0.0410 / 0.1010`), köpek `0.40 orb_roi + 0.60 sift_full` (`0.0287 / 0.0887`), kedi `0.30 orb_roi + 0.30 sift_roi + 0.40 sift_full` (`0.0342 / 0.0942`).

## 4. Python Biyometrik Çekirdek (`src/` — 58 Python Dosyası)

### 4.0 Kök Paket (`src/`)

#### [src/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/__init__.py) — `1` satır (`36` bayt)
- **Ne işe yarar:** `src` kök Python paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Tek satırlık paket docstring'i.

### 4.1 Veri İndirme, Dönüştürme ve Bölme (`src/data/`)

#### [src/data/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/data/__init__.py) — `1` satır (`60` bayt)
- **Ne işe yarar:** `src.data` veri indirme, dönüştürme ve bölme paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Paket docstring'i.

#### [src/data/benchmark_generator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/data/benchmark_generator.py) — `245` satır (`11,233` bayt)
- **Ne işe yarar:** İnternet indirmesi gerektirmeden kontrollü bozulma koşullarıyla (aydınlatma, bulanıklık, gürültü, dönme, düşük ışık) sentetik çoklu-tür kavram kanıtı görüntüleri üretir.
- **Önemli kısımlar ve işleyiş:** `BiometricBenchmarkGenerator` sınıfı sığır, köpek ve kedi için ayrı baz desenler (`GenerateCattleBaseImage`, `GenerateDogBaseImage`, `GenerateCatBaseImage`) ve `ApplyConditionVariations` ile varyasyonlar üretir.
- **Sınıflar / Veri modelleri:** `BiometricBenchmarkGenerator` (`__init__`, `ApplyConditionVariations`, `GenerateCattleBaseImage`, `GenerateDogBaseImage`, `GenerateCatBaseImage`, `GenerateBenchmarkDataset`)

#### [src/data/convert_dataset.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/data/convert_dataset.py) — `160` satır (`6,341` bayt)
- **Ne işe yarar:** Harici veri setlerini MABIS standart `data/raw/<species>/<animal_id>/img_NNN.jpg` dizin yapısına dönüştüren yardımcı sınıf.
- **Önemli kısımlar ve işleyiş:** `DatasetConverter.ConvertFolder` dosya doğrulaması ve yeniden adlandırma ile standart klasör düzeni oluşturur.
- **Sınıflar / Veri modelleri:** `DatasetConverter` (`__init__`, `ConvertFolder`)

#### [src/data/split_data.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/data/split_data.py) — `242` satır (`9,372` bayt)
- **Ne işe yarar:** Kapalı-küme (closed-set) deney protokolü için birey bazında deterministik çoklu tohum (multi-seed) galeri/test bölmeleri üretir.
- **Önemli kısımlar ve işleyiş:** `DatasetSplitter` sınıfındaki `CreateClosedSetSplit`, `GenerateMultiSeedSplits` ve `LoadSplit` metotları veri sızıntısız JSON bölmeleri sağlar.
- **Sınıflar / Veri modelleri:** `DatasetSplitter` (`__init__`, `CreateClosedSetSplit`, `GenerateMultiSeedSplits`, `LoadSplit`)

### 4.2 Veritabanı ve Bulut Kalıcılık (`src/database/`)

#### [src/database/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/__init__.py) — `5` satır (`147` bayt)
- **Ne işe yarar:** `src.database` kalıcılık paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Veritabanı sınıflarını dışa aktarır.

#### [src/database/admin_store.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/admin_store.py) — `1001` satır (`45,828` bayt)
- **Ne işe yarar:** Root/Admin onay süreçleri için yönetici başvuruları, vatandaş ihbarları ve kurumsal konum değişiklik taleplerini SQLite üzerinde kalıcı olarak yönetir (`1.001` satır).
- **Önemli kısımlar ve işleyiş:** `AdminDataStore` sınıfı: `AddManagerApplication`, `ReviewManagerApplication`, `AddCitizenReport`, `ReplyToCitizenReport`, `AddOrUpdateLocationChangeRequest`, `ReviewLocationChangeRequest`, `GetDashboardStats` ve satır dönüştürücü yardımcılar (`_RowTo*`).
- **Sınıflar / Veri modelleri:** `AdminDataStore` (`__init__`, `_EnsureInitialSeedData`, `_RowToManagerApplication`, `_RowToLocationChangeRequest`, `_RowToCitizenReport`, `AddManagerApplication`, `GetManagerApplications`, `ReviewManagerApplication`, `AddCitizenReport`, `GetCitizenReports`, `ReplyToCitizenReport`, `AddOrUpdateLocationChangeRequest`, `GetLocationChangeRequests`, `GetLatestLocationChangeRequestForFacility` (+2 metot))
- **Önemli sabitler:** `INITIAL_MANAGER_APPLICATIONS`, `INITIAL_CITIZEN_REPORTS`

#### [src/database/db_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/db_manager.py) — `3538` satır (`157,273` bayt)
- **Ne işe yarar:** Sistemin ana SQLite WAL veritabanı katmanı (`3.538` satır). Tüm biyometrik şablonlar, kullanıcılar, kurumlar, harita noktaları, takipler, bildirimler ve denetim günlükleri burada yönetilir.
- **Önemli kısımlar ve işleyiş:** `17` uygulama tablosu (`animal_records`, `animal_aux_features`, `users`, `user_profiles`, `facilities`, `facility_operations`, `facility_location_change_requests`, `manager_applications`, `citizen_reports`, `map_focus_points`, `map_point_replies`, `animal_follows`, `user_notifications`, `team_invitations`, `team_users`, `support_tickets`, `audit_logs`). Kritik mekanizmalar: `InitializeSchema` + `_EnsureColumnExists` migrasyonları, `NUMERIC_USER_ID_MIN` 8 haneli salt-sayısal kullanıcı kimlikleri, `ShouldSeedDemoData` ile temiz hesap izolasyonu, `os.stat` (`_GetDatabaseFileStamp`) tabanlı sıfır-bağlantılı süreçler arası galeri önbelleği (`_SPECIES_GALLERY_CACHE`) ve `zlib` sıkıştırılmış hibrit SIFT kayıtları (`GetHybridRecordsBySpecies`, `GetHybridRecordsByAnimalId`).
- **Tanımladığı SQL tabloları:** `animal_aux_features`, `animal_follows`, `animal_records`, `audit_logs`, `citizen_reports`, `facilities`, `facility_location_change_requests`, `facility_operations`, `manager_applications`, `map_focus_points`, `map_point_replies`, `support_tickets`, `team_invitations`, `team_users`, `user_notifications`, `user_profiles`, `users`
- **Sınıflar / Veri modelleri:** `DatabaseManager` (`__init__`, `GetConnection`, `InitializeSchema`, `_EnsureColumnExists`, `_SeedDefaultUsers`, `RegisterAnimal`, `InvalidateRecordsCache`, `_GetDatabaseFileStamp`, `GetRecordsBySpecies`, `GetHybridRecordsBySpecies`, `GetHybridRecordsByAnimalId`, `GetRecordsByAnimalId`, `ClearDatabase`, `CountRecords` (+45 metot))
- **Modül fonksiyonları:** `ShouldSeedDemoData`, `register`
- **Önemli sabitler:** `DEFAULT_DATABASE_PATH`, `SQLITE_BUSY_TIMEOUT_MS`, `SQLITE_CACHE_SIZE_KB`, `NUMERIC_USER_ID_MIN`, `NUMERIC_USER_ID_RANGE`, `LEGACY_DEMO_NUMERIC_IDS`, `FALLBACK_CENTER_LATITUDE`, `FALLBACK_CENTER_LONGITUDE`, `_SCHEMA_INIT_LOCK`, `_INITIALIZED_DB_PATHS`, `_GALLERY_CACHE_LOCK`, `_SPECIES_GALLERY_CACHE`, `_SPECIES_GALLERY_CACHE_VERSIONS`, `_HYBRID_GALLERY_CACHE`, `_HYBRID_GALLERY_CACHE_VERSIONS`

#### [src/database/repository_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/repository_manager.py) — `590` satır (`24,883` bayt)
- **Ne işe yarar:** Özel ahır/çiftlik veri havuzları ile herkese açık sokak hayvanı depolarını (`repositories`, `repo_members`) ve erişim kodlarını yönetir.
- **Önemli kısımlar ve işleyiş:** `RepositoryManager`: `CreateRepository`, `GenerateAccessCode`, `JoinRepositoryWithCode`, `RegenerateAccessCode`, `ListPublicRepositories`, `ListUserRepositories`, `CheckAccess`.
- **Tanımladığı SQL tabloları:** `repo_members`, `repositories`
- **Sınıflar / Veri modelleri:** `RepositoryManager` (`__init__`, `GetConnection`, `InitializeSchema`, `GenerateAccessCode`, `SeedDefaultRepositories`, `CreateRepository`, `GetRepository`, `GetRepositoryByAccessCode`, `JoinRepositoryWithCode`, `RegenerateAccessCode`, `ListPublicRepositories`, `ListUserRepositories`, `CheckAccess`)
- **Önemli sabitler:** `DATABASE_PATH`

#### [src/database/supabase_client.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/database/supabase_client.py) — `199` satır (`8,185` bayt)
- **Ne işe yarar:** Ağır harici SDK eklemeden saf `httpx` ile Supabase Auth (GoTrue) ve PostgREST API bağlantısı sağlar; bağlantı yoksa yerel SQLite'a otomatik geri çekilir.
- **Önemli kısımlar ve işleyiş:** `SupabaseClient`: `SignUp`, `SignInWithPassword`, `GetAnimals`, `UpsertAnimal`, `LogAudit`, kalıcı bağlantı havuzu (`_GetHttpClient`) ve düzgün kaynak kapanışı (`Close`).
- **Sınıflar / Veri modelleri:** `SupabaseClient` (`__init__`, `_GetHttpClient`, `isConfigured`, `_GetHeaders`, `SignUp`, `SignInWithPassword`, `GetAnimals`, `UpsertAnimal`, `LogAudit`, `Close`)
- **Önemli sabitler:** `DEFAULT_CONNECT_TIMEOUT_SEC`, `DEFAULT_READ_TIMEOUT_SEC`, `DEFAULT_MAX_CONNECTIONS`, `DEFAULT_MAX_KEEPALIVE_CONNECTIONS`

### 4.3 Çoklu Kare Kayıt ve Tutarlılık Kapısı (`src/enrollment/`)

#### [src/enrollment/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/__init__.py) — `23` satır (`592` bayt)
- **Ne işe yarar:** `src.enrollment` kayıt paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Çoklu kare kayıt yöneticisi ve tutarlılık denetleyicisini dışa aktarır.

#### [src/enrollment/consistency_checker.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/consistency_checker.py) — `963` satır (`40,242` bayt)
- **Ne işe yarar:** Kayıt içi aynı-birey biyometrik tutarlılık kapısı v2 (Varyant A). Aynı `animal_id` altına farklı hayvan fotoğraflarının yüklenmesini (*karma şablon / template poisoning*) `51-D` klasik ML + `connected_with_floor` graf kuralıyla engeller (model yoksa v1 skoruna zarif geri döner).
- **Önemli kısımlar ve işleyiş:** `ComputeAppearanceHistogram`, `FindLargestConnectedComponent` (deterministik BFS), `EnforcePairwiseFloorOnCluster`, `LoadCachedConsistencyModel` (thread-safe önbellek), `EnrollmentConsistencyChecker` (`_ResolveV2ModelPath`, `_TryLoadV2ModelBundle`, `_EvaluateV2HybridSet`, `EvaluateShotConsistency`), `DEFAULT_V2_RULE_NAME` ve aykırı kare Türkçe ret şablonu.
- **Sınıflar / Veri modelleri:** `CandidateEnrollmentShot`; `PairwiseShotScore` (`ToDictionary`); `ConsistencyAssessmentResult` (`ToDictionary`); `EnrollmentConsistencyChecker` (`__init__`, `LoadConfiguration`, `_GetSpeciesConfig`, `_ResolveV2ModelPath`, `_TryLoadV2ModelBundle`, `_EvaluateV2HybridSet`, `_ComputeSymmetricHybridScore`, `_BuildHybridBundleDict`, `_ComputeSymmetricDescriptorScore`, `_EvaluatePair`, `EvaluateShotConsistency`)
- **Modül fonksiyonları:** `ComputeAppearanceHistogram`, `ComputeHistogramBhattacharyyaSimilarity`, `ComputeChiSquareSimilarity`, `FindLargestConnectedComponent`, `EnforcePairwiseFloorOnCluster`, `LoadCachedConsistencyModel`
- **Önemli sabitler:** `DEFAULT_ENROLLMENT_CONFIG_PATH`, `CONSISTENCY_HIST_SIZE_PX`, `CONSISTENCY_HIST_H_BINS`, `CONSISTENCY_HIST_SV_BINS`, `CONSISTENCY_HIST_AB_BINS`, `CONSISTENCY_EPSILON`, `DEFAULT_HYBRID_SCALE_FACTOR`, `DEFAULT_V2_RULE_NAME`, `FG_LAB_BHATT_FEATURE_INDEX`, `LBP_2X2_FEATURE_INDEX`, `_MODEL_CACHE_LOCK`, `_CACHED_V2_MODELS`, `CONSISTENCY_KEY_TAG`, `DEFAULT_HYBRID_PAIR_THRESHOLDS`, `DEFAULT_ORB_PAIR_THRESHOLDS`, `DEFAULT_TEXTURE_PAIR_THRESHOLD`, `OUTLIER_SHOT_REJECTION_TEMPLATE`, `ALL_DIFFERENT_SUMMARY_TEMPLATE`, `PARTIAL_OUTLIER_SUMMARY_TEMPLATE`

#### [src/enrollment/enrollment_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/enrollment_manager.py) — `655` satır (`27,347` bayt)
- **Ne işe yarar:** FR-04 standardına göre çoklu kareyle kayıt (varsayılan `N >= 3`) sürecini orkestre eder; kalite kapısı, yineleme engeli, segmentasyon, hibrit öznitelik çıkarımı ve tutarlılık kontrolünü yürütüp veritabanına atomik yazar.
- **Önemli kısımlar ve işleyiş:** `ComputeImageFingerprint` & `IsDuplicateFingerprint` (SHA-256 + dHash + piksel MAE ile aynı fotoğrafın iki kez kullanımını önler), `EnrollmentManager` (`_ProcessSingleShotWithRoi`, `ProcessSingleShotWithAux`, `EnrollAnimal`, `EnrollFromFiles`). Tutarlılık başarısızsa veritabanına `0` satır yazar.
- **Sınıflar / Veri modelleri:** `ImageFingerprint`; `SingleShotAssessment` (`ToDictionary`); `EnrollmentSummary` (`ToDictionary`); `EnrollmentManager` (`__init__`, `LoadConfiguration`, `ProcessSingleShot`, `ProcessSingleShotWithAux`, `_ProcessSingleShotWithRoi`, `EnrollAnimal`, `EnrollFromFiles`)
- **Modül fonksiyonları:** `ComputeImageFingerprint`, `IsDuplicateFingerprint`
- **Önemli sabitler:** `DEFAULT_ENROLLMENT_CONFIG_PATH`, `DEFAULT_MIN_SHOTS_REQUIRED`, `DEFAULT_MAX_SHOTS_ALLOWED`, `DEFAULT_FEATURE_METHOD`, `DUPLICATE_DHASH_SIDE_HEIGHT`, `DUPLICATE_DHASH_SIDE_WIDTH`, `DUPLICATE_THUMB_SIDE_PX`, `DUPLICATE_MAX_HAMMING_DISTANCE`, `DUPLICATE_MAX_PIXEL_MAE`, `DUPLICATE_REJECTION_MESSAGE`

#### [src/enrollment/pair_consistency_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/enrollment/pair_consistency_features.py) — `689` satır (`26,279` bayt)
- **Ne işe yarar:** Köpek ve kedi kayıt içi aynı-birey tutarlılık kapısı v2 için `51` boyutlu simetrik saf klasik ikili öznitelik çıkarıcı (Varyant A, sabit `128×128` ölçek).
- **Önemli kısımlar ve işleyiş:** `LayerMatchStats`, `UnaryConsistencySignature`, `ExtractUnaryConsistencySignature`, `ComputeSymmetricLayerStats`, `ComputePairwiseGeometryStats`, `BuildPairConsistencyFeatureVector` ve `PAIR_FEATURE_NAMES` (14 ayrıştırılmış ORB/SIFT RANSAC+Lowe, 8 ön-plan elips CIELAB/HSV + `fgMinusBgLabBhatt`, 6 ayna değişmez `3×3` Lab ızgarası, 17 ton/parlaklık farkı, 6 ayna değişmez HOG + `2×2/3×3` uniform LBP).
- **Sınıflar / Veri modelleri:** `LayerMatchStats`; `UnaryConsistencySignature`
- **Modül fonksiyonları:** `_BuildEllipticalMasks`, `_CreateHogDescriptor`, `_NormalizeHistogram`, `_BhattacharyyaCoeff`, `_ChiSquareSimilarity`, `_HistogramCorrelation`, `_CosineSimilarity`, `_ComputeSpatialLabGrid`, `_ComputeSpatialLbpCells`, `_ComputeHogVector`, `ExtractUnaryConsistencySignature`, `_ScoreSingleDirectionDescriptors`, `ComputeSymmetricLayerStats`, `ComputePairwiseGeometryStats`, `_CompareSpatialLabGrids`, `_CompareLbpCellGrids`, `BuildPairConsistencyFeatureVector`
- **Önemli sabitler:** `CANONICAL_PAIR_SIZE_PX`, `TEXTURE_SIZE_PX`, `PAIR_EPSILON`, `LAB_3D_BINS`, `INNER_LAB_3D_BINS`, `BG_LAB_3D_BINS`, `HSV_H_BINS`, `HSV_S_BINS`, `HSV_V_BINS`, `SPATIAL_GRID_SIDE`, `LBP_FINE_GRID_SIDE`, `LBP_COARSE_GRID_SIDE`, `LBP_UNIFORM_BINS`, `LBP_RADIUS`, `LBP_POINTS`, `DARK_FUR_L_THRESHOLD`, `MID_DARK_L_THRESHOLD`, `LIGHT_FUR_L_THRESHOLD`, `HIGH_SAT_THRESHOLD`, `PAIR_FEATURE_NAMES`, `_FG_BOOL_MASK`, `_INNER_BOOL_MASK`, `_BG_BOOL_MASK`, `_HOG_DESCRIPTOR`

### 4.4 Biyometrik Değerlendirme ve Hata Analizi (`src/evaluation/`)

#### [src/evaluation/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/evaluation/__init__.py) — `17` satır (`381` bayt)
- **Ne işe yarar:** `src.evaluation` değerlendirme ve görselleştirme paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Metrik ve grafik sınıflarını dışa aktarır.

#### [src/evaluation/error_analyzer.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/evaluation/error_analyzer.py) — `270` satır (`11,055` bayt)
- **Ne işe yarar:** FR-09 / E4 protokolü kapsamında yanlış eşleşen sorguların kök nedenlerini nesnel görüntü işleme metrikleriyle (bulanıklık, ıslak burun parlaması, pozlama, segmentasyon kayması, doku benzerliği) sınıflandırır.
- **Önemli kısımlar ve işleyiş:** `ErrorAnalyzer`: `IdentifyMisclassifications`, `DiagnoseFailureReason`, `CategorizeAllMisclassifications` ve `BLUR_VARIANCE_THRESHOLD`, `HIGHLIGHT_BRIGHTNESS_THRESHOLD`, `CATEGORY_*` sabitleri.
- **Sınıflar / Veri modelleri:** `ErrorAnalyzer` (`__init__`, `ResolveImagePath`, `FindFeatureVector`, `IdentifyMisclassifications`, `DiagnoseFailureReason`, `CategorizeAllMisclassifications`)
- **Önemli sabitler:** `BLUR_VARIANCE_THRESHOLD`, `HIGHLIGHT_BRIGHTNESS_THRESHOLD`, `HIGHLIGHT_RATIO_THRESHOLD`, `LOW_BRIGHTNESS_THRESHOLD`, `HIGH_BRIGHTNESS_THRESHOLD`, `LOW_CONTRAST_STD_THRESHOLD`, `CATEGORY_SPECULAR`, `CATEGORY_BLUR`, `CATEGORY_EXPOSURE`, `CATEGORY_SEGMENTATION`, `CATEGORY_INTER_CLASS_SIMILARITY`

#### [src/evaluation/evaluator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/evaluation/evaluator.py) — `538` satır (`20,207` bayt)
- **Ne işe yarar:** Biyometrik doğrulama, kapalı-küme ve açık-küme metriklerini hesaplayan çekirdek değerlendirme motoru.
- **Önemli kısımlar ve işleyiş:** `BiometricEvaluator`: `Evaluate` (Rank-1, Macro F1, Precision, Recall), `CalculateDecidabilityIndex` (`d'`), `CalculateVerificationMetrics`, `CalculateEER`, `CalculateROCCurve`, `CalculateDETCurve`, `EvaluateOpenSet` ve referans sözleşme işlevleri (`evaluate`, `evaluate_verification`, `evaluate_open_set`).
- **Sınıflar / Veri modelleri:** `BiometricEvaluator` (`__init__`, `NormalizePredictions`, `Evaluate`, `CalculateDecidabilityIndex`, `CalculateVerificationMetrics`, `CalculateEER`, `CalculateROCCurve`, `CalculateDETCurve`, `EvaluateOpenSet`)
- **Modül fonksiyonları:** `evaluate`, `evaluate_verification`, `evaluate_open_set`

#### [src/evaluation/visualizer.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/evaluation/visualizer.py) — `284` satır (`10,621` bayt)
- **Ne işe yarar:** Akademik makale ve sunum için `300 DPI` grafikler, karışıklık matrisleri, ROC/DET eğrileri ve özet tablolar üretir.
- **Önemli kısımlar ve işleyiş:** `ResultVisualizer`: `PlotConfusionMatrix`, `PlotMethodComparison`, `SaveSummaryTable`, `PlotROCCurve`, `PlotDETCurve`, `PlotScoreDistributions`.
- **Sınıflar / Veri modelleri:** `ResultVisualizer` (`__init__`, `PlotConfusionMatrix`, `PlotMethodComparison`, `SaveSummaryTable`, `PlotROCCurve`, `PlotDETCurve`, `PlotScoreDistributions`)

### 4.5 Deney Protokolleri E1–E4 ve Ablasyon (`src/experiments/`)

#### [src/experiments/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/__init__.py) — `1` satır (`45` bayt)
- **Ne işe yarar:** `src.experiments` deney ve ablasyon paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Paket docstring'i.

#### [src/experiments/ablation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/ablation.py) — `178` satır (`6,897` bayt)
- **Ne işe yarar:** Farklı klasik öznitelik çıkarıcıların (LBP, GLCM, LBP+GLCM, ORB, SIFT) doğruluk ve çıkarım hızını aynı bölme üzerinde kıyaslar.
- **Önemli kısımlar ve işleyiş:** `AblationExperiment.RunAblationOnSplit` metodu.
- **Sınıflar / Veri modelleri:** `AblationExperiment` (`__init__`, `RunAblationOnSplit`)

#### [src/experiments/parameter_tuning.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/parameter_tuning.py) — `352` satır (`14,187` bayt)
- **Ne işe yarar:** Ön işleme, doku ve eşleştirme hiperparametreleri üzerinde sistematik ızgara araması (grid search) yürütür ve sonuç grafiği çizer.
- **Önemli kısımlar ve işleyiş:** `ParameterTuner`: `EvaluateConfiguration`, `RunGridSearch`, `PlotTuningChart`.
- **Sınıflar / Veri modelleri:** `ParameterTuner` (`__init__`, `EvaluateConfiguration`, `RunGridSearch`, `PlotTuningChart`)

#### [src/experiments/run_e1_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/run_e1_evaluation.py) — `382` satır (`15,878` bayt)
- **Ne işe yarar:** Protokol E1: Gerçek D1 Zenodo sığır veri setinde (268 birey, 3 tohum) öznitelik önbellekleme ve kapalı-küme karşılaştırmasını çalıştırır.
- **Önemli kısımlar ve işleyiş:** `ExtractSingleImageFeatures`, `BatchExtractAndCacheFeatures`, `EvaluateVectorMethodOnSplit`, `RunE1BenchmarkSuite`.
- **Modül fonksiyonları:** `ExtractSingleImageFeatures`, `BatchExtractAndCacheFeatures`, `EvaluateVectorMethodOnSplit`, `RunE1BenchmarkSuite`
- **Önemli sabitler:** `CACHE_DIR`, `CACHE_FILE`

#### [src/experiments/run_e2_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/run_e2_evaluation.py) — `611` satır (`27,199` bayt)
- **Ne işe yarar:** Protokol E2: D1 (makro DSLR) ile D2 (Pakistan mobil tam yüz) arasında domain shift ve çapraz eşik aktarımı (FAR/FRR/BAC) ölçer.
- **Önemli kısımlar ve işleyiş:** `BatchExtractAndCacheFeaturesD2`, `EvaluateThresholdTransfer`, `FormatDataFrameToMarkdown`, `RunE2CrossDatasetEvaluationSuite`.
- **Modül fonksiyonları:** `ExtractSingleImageFeatures`, `BatchExtractAndCacheFeaturesD2`, `FindFeatureInStore`, `EvaluateVectorMethodOnSplit`, `EvaluateThresholdTransfer`, `FormatDataFrameToMarkdown`, `RunE2CrossDatasetEvaluationSuite`
- **Önemli sabitler:** `CACHE_DIR`, `CACHE_FILE_D1`, `CACHE_FILE_D2`, `RESULTS_TABLES_DIR`, `RESULTS_FIGURES_DIR`

#### [src/experiments/run_e3_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/run_e3_evaluation.py) — `410` satır (`19,038` bayt)
- **Ne işe yarar:** Protokol E3: D1'de %20 tamamen yabancı birey (54 birey, 1.043 impostor sorgu) ayrımıyla açık-küme (AUROC, DIR@FAR, CRR) deneyini yürütür.
- **Önemli kısımlar ve işleyiş:** `EvaluateOpenSetOnSplit`, `FormatDataFrameToMarkdown`, `RunE3OpenSetEvaluationSuite`.
- **Modül fonksiyonları:** `FindFeatureVector`, `EvaluateOpenSetOnSplit`, `FormatDataFrameToMarkdown`, `RunE3OpenSetEvaluationSuite`
- **Önemli sabitler:** `CACHE_DIR`, `SPLITS_DIR`, `RESULTS_TABLES_DIR`, `RESULTS_FIGURES_DIR`, `CACHE_FILE_D1`

#### [src/experiments/run_error_analysis.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/run_error_analysis.py) — `256` satır (`11,917` bayt)
- **Ne işe yarar:** D1 ve D2 yanlış eşleşmelerini `ErrorAnalyzer` ile toplu inceleyip kök neden dağılımı tabloları ve grafikleri üretir.
- **Önemli kısımlar ve işleyiş:** `RunErrorAnalysisSuite` ve `CATEGORY_HUMAN_NAMES` etiket eşlemesi.
- **Modül fonksiyonları:** `FormatDataFrameToMarkdown`, `RunErrorAnalysisSuite`
- **Önemli sabitler:** `CACHE_DIR`, `SPLITS_DIR`, `RESULTS_TABLES_DIR`, `RESULTS_FIGURES_DIR`, `CATEGORY_HUMAN_NAMES`

#### [src/experiments/run_tuning_and_ablation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/experiments/run_tuning_and_ablation.py) — `109` satır (`4,812` bayt)
- **Ne işe yarar:** Hiperparametre optimizasyonu ile ablasyon çalışmalarını tek boru hattında çalıştıran orkestrasyon modülü.
- **Önemli kısımlar ve işleyiş:** `RunFullTuningAndAblationPipeline` fonksiyonu.
- **Modül fonksiyonları:** `RunFullTuningAndAblationPipeline`

### 4.6 Klasik Öznitelik Çıkarıcılar (`src/features/`)

#### [src/features/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/__init__.py) — `14` satır (`483` bayt)
- **Ne işe yarar:** `src.features` öznitelik çıkarım paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Çıkarıcı sınıflarını dışa aktarır.

#### [src/features/feature_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/feature_extractor.py) — `103` satır (`3,871` bayt)
- **Ne işe yarar:** Tüm klasik öznitelik yöntemlerini (`lbp`, `glcm`, `lbp_glcm`, `sift`, `orb`) tek arayüzde toplayan yönlendirici modül.
- **Önemli kısımlar ve işleyiş:** `UnifiedFeatureExtractor.ExtractFeatures` ve referans `extract_features(roi, method)` sözleşme fonksiyonu.
- **Sınıflar / Veri modelleri:** `UnifiedFeatureExtractor` (`__init__`, `ExtractFeatures`)
- **Modül fonksiyonları:** `extract_features`

#### [src/features/glcm_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/glcm_extractor.py) — `95` satır (`3,347` bayt)
- **Ne işe yarar:** Gri seviye eş-oluşum matrisi (GLCM) doku istatistiklerini (`16` seviye, `3` mesafe × `4` yönelim × `6` özellik = `72-D`) çıkarır.
- **Önemli kısımlar ve işleyiş:** `GlcmFeatureExtractor`: `QuantizeGrayscale`, `ExtractFeatures`.
- **Sınıflar / Veri modelleri:** `GlcmFeatureExtractor` (`__init__`, `QuantizeGrayscale`, `ExtractFeatures`)

#### [src/features/hybrid_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/hybrid_extractor.py) — `96` satır (`3,997` bayt)
- **Ne işe yarar:** v2.0 üretim varsayılanı Klasik Hibrit Eşleştirici için 3 geometrik katman (`orb_roi`, `sift_roi`, `sift_full`) çıkarır ve SIFT matrislerini `zlib` (seviye 4) ile kayıpsız sıkıştırır.
- **Önemli kısımlar ve işleyiş:** `ExtractHybridFeatureBundle`, `PackCompactSift`, `UnpackCompactSift` (`float32` koordinat + `uint8` tanımlayıcı biçimi).
- **Modül fonksiyonları:** `PackCompactSift`, `UnpackCompactSift`, `ExtractHybridFeatureBundle`
- **Önemli sabitler:** `HYBRID_KEY_ORB_ROI`, `HYBRID_KEY_SIFT_ROI`, `HYBRID_KEY_SIFT_FULL`, `SIFT_PACKED_WIDTH`, `ZLIB_COMPRESSION_LEVEL`

#### [src/features/keypoint_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/keypoint_extractor.py) — `140` satır (`5,283` bayt)
- **Ne işe yarar:** ORB (`1.000` ikili nokta) ve SIFT (`500` 128-D nokta) anahtar nokta/tanımlayıcı matrislerini çıkaran modül.
- **Önemli kısımlar ve işleyiş:** `KeypointFeatureExtractor`: `ExtractKeypointsAndDescriptors`, `ExtractFeatures`.
- **Sınıflar / Veri modelleri:** `KeypointFeatureExtractor` (`__init__`, `ExtractKeypointsAndDescriptors`, `ExtractFeatures`)
- **Önemli sabitler:** `DEFAULT_MAX_KEYPOINTS`, `DEFAULT_ORB_FAST_THRESHOLD`, `DEFAULT_ORB_EDGE_THRESHOLD`, `DEFAULT_SIFT_CONTRAST_THRESHOLD`, `DEFAULT_SIFT_EDGE_THRESHOLD`, `SIFT_DESCRIPTOR_DIMENSION`, `ORB_DESCRIPTOR_DIMENSION`, `COORDINATE_DIMENSION`

#### [src/features/lbp_extractor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/lbp_extractor.py) — `124` satır (`4,350` bayt)
- **Ne işe yarar:** 4×4 uzamsal ızgarada uniform Yerel İkili Örüntü (LBP) histogramları (`160-D`, L2 normalize) üretir.
- **Önemli kısımlar ve işleyiş:** `LbpFeatureExtractor`: `ExtractCellHistogram`, `ExtractFeatures`.
- **Sınıflar / Veri modelleri:** `LbpFeatureExtractor` (`__init__`, `ExtractCellHistogram`, `ExtractFeatures`)
- **Önemli sabitler:** `DEFAULT_GRID_CELLS_X`, `DEFAULT_GRID_CELLS_Y`

#### [src/features/occlusion_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/occlusion_features.py) — `249` satır (`9,851` bayt)
- **Ne işe yarar:** Aşama 2 büyükbaş burun kirliliği sınıflandırıcısı için `189` boyutlu saf klasik öznitelik vektörü çıkarır.
- **Önemli kısımlar ve işleyiş:** `ExtractOcclusionFeatureVector`: merkez/kenar HSV+Lab istatistik ve histogramları (`_ColorAndBorderContrastStats`), çok ölçekli uniform LBP (`_UniformLbpHist`), GLCM (`_GlcmStats`), 8-kutu Sobel yönelim + Hough anizotropisi ve `16×16` blok yüzdelikleri (`_DirectionalStrawAndPatchStats`).
- **Modül fonksiyonları:** `_NormalizedHistogram`, `_UniformLbpHist`, `_GlcmStats`, `_ColorAndBorderContrastStats`, `_DirectionalStrawAndPatchStats`, `ExtractOcclusionFeatureVector`
- **Önemli sabitler:** `OCCLUSION_CANONICAL_SIZE`, `OCCLUSION_EPSILON`, `LBP_FINE_POINTS`, `LBP_FINE_RADIUS`, `LBP_COARSE_POINTS`, `LBP_COARSE_RADIUS`, `GLCM_DISTANCES`, `GLCM_ANGLES`, `GLCM_PROPS`, `PATCH_GRID_SIZE`

#### [src/features/species_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/features/species_features.py) — `373` satır (`16,340` bayt)
- **Ne işe yarar:** 3 sınıflı (sığır/köpek/kedi) tür sınıflandırıcı için saf görsel `696-D` `species_features_v1` ve kısayol analizi için karşılaştırılan `v2` özniteliklerini çıkarır.
- **Önemli kısımlar ve işleyiş:** `ExtractSpeciesFeatureVector` (`v1`: çözünürlük ve en-boy kısayollarından arındırılmış HOG, çok ölçekli LBP, GLCM, HSV/Lab ve philtrum simetri istatistikleri), `ExtractSpeciesFeatureVectorV2`, `ExtractSpeciesFeaturesByVersion`.
- **Modül fonksiyonları:** `_NormalizeHistogram`, `_ExtractUniformLbpHistogram`, `_ExtractGlcmFeatures`, `_ExtractColorAndSpatialStats`, `_ExtractPhiltrumAndSymmetryFeatures`, `ExtractSpeciesFeatureVector`, `_LoadCatCascadesForFeatures`, `_ExtractCatVsDogSpatialCues`, `ExtractSpeciesFeatureVectorV2`, `ExtractSpeciesFeaturesByVersion`
- **Önemli sabitler:** `SPECIES_CANONICAL_SIZE`, `DEFAULT_EPSILON`, `LBP_RADIUS_FINE`, `LBP_POINTS_FINE`, `LBP_RADIUS_COARSE`, `LBP_POINTS_COARSE`, `GLCM_DISTANCES`, `GLCM_ANGLES`, `GLCM_PROPERTIES`, `_FEATURE_V2_CAT_CASCADES`

### 4.7 Eşleştirme ve Hibrit Füzyon Motoru (`src/matching/`)

#### [src/matching/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/matching/__init__.py) — `5` satır (`160` bayt)
- **Ne işe yarar:** `src.matching` eşleştirme paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Eşleştirme motorunu dışa aktarır.

#### [src/matching/matcher.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/matching/matcher.py) — `625` satır (`26,460` bayt)
- **Ne işe yarar:** Histogram mesafeleri (`Chi-Square`, `Cosine`), `ORB/SIFT + Lowe(0.75) + RANSAC(5.0 px)` geometrik doğrulama ve tür ağırlıklı Klasik Hibrit füzyon eşleştirmesini yürüten çekirdek motor (`625` satır).
- **Önemli kısımlar ve işleyiş:** `MatchingEngine`: `LoadThresholds`, `GetHybridWeights`, `MatchHistogramVector`, `MatchDescriptors`, `Identify`, `Verify`, `MatchHybrid`, `IdentifyHybrid`, `VerifyHybrid` + sözleşme işlevleri (`identify`, `verify`).
- **Sınıflar / Veri modelleri:** `MatchingEngine` (`__init__`, `LoadThresholds`, `GetHybridWeights`, `GetHybridDefaultThreshold`, `GetHybridUnknownThreshold`, `GetDefaultThreshold`, `GetUnknownThreshold`, `CalculateChiSquareDistance`, `CalculateCosineSimilarity`, `MatchHistogramVector`, `MatchDescriptors`, `Identify`, `Verify`, `MatchHybrid` (+2 metot))
- **Modül fonksiyonları:** `identify`, `verify`
- **Önemli sabitler:** `DEFAULT_EPSILON`, `DEFAULT_RANSAC_REPROJECTION_THRESHOLD`, `MINIMUM_RANSAC_MATCHES`, `ORB_PACKED_DIMENSION`, `SIFT_PACKED_DIMENSION`, `ORB_RAW_DIMENSION`, `SIFT_RAW_DIMENSION`, `ORB_LOWE_RATIO_THRESHOLD`, `SIFT_LOWE_RATIO_THRESHOLD`, `NORMALIZATION_INLIER_COUNT`, `NORMALIZATION_GOOD_MATCH_COUNT`, `DEFAULT_VERIFICATION_THRESHOLD`, `DEFAULT_OPEN_SET_REJECTION_THRESHOLD`, `DEFAULT_THRESHOLDS_CONFIG_PATH`, `UNKNOWN_ANIMAL_LABEL`

### 4.8 Ön İşleme ve 3 Sınıflı Tür Kapısı (`src/preprocessing/`)

#### [src/preprocessing/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/__init__.py) — `16` satır (`403` bayt)
- **Ne işe yarar:** `src.preprocessing` ön işleme paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Ön işleyici ve tür doğrulayıcıyı dışa aktarır.

#### [src/preprocessing/preprocessor.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/preprocessor.py) — `363` satır (`15,078` bayt)
- **Ne işe yarar:** Deterministik ön işleme hattı: ıslak burun parlaması bastırma (HSV+Telea), gri dönüşüm, CLAHE, medyan filtre ve `300×300` boyut normalizasyonu.
- **Önemli kısımlar ve işleyiş:** `ImagePreprocessor`: `FromConfigFile`, `DetectSpecularGlareMask` (`V>=242, S<=45`, `cv2.connectedComponentsWithStats`, alan `<= %2,5`), `SuppressSpecularGlare` (`cv2.INPAINT_TELEA`), `ApplyClahe`, `ApplyMedianFilter`, `ApplyResize`, `ProcessImage` + `preprocess()`.
- **Sınıflar / Veri modelleri:** `ImagePreprocessor` (`__init__`, `FromConfigFile`, `ConvertToGrayscale`, `DetectSpecularGlareMask`, `SuppressSpecularGlare`, `ApplyClahe`, `ApplyMedianFilter`, `ApplyResize`, `ProcessImage`)
- **Modül fonksiyonları:** `preprocess`
- **Önemli sabitler:** `DEFAULT_CONFIG_PATH`, `DEFAULT_CLAHE_CLIP_LIMIT`, `DEFAULT_CLAHE_TILE_GRID`, `DEFAULT_MEDIAN_KERNEL_SIZE`, `DEFAULT_TARGET_WIDTH`, `DEFAULT_TARGET_HEIGHT`, `DEFAULT_GLARE_SUPPRESSION_ENABLED`, `DEFAULT_GLARE_VALUE_THRESHOLD`, `DEFAULT_GLARE_SATURATION_THRESHOLD`, `DEFAULT_GLARE_MAX_AREA_RATIO`, `DEFAULT_GLARE_INPAINT_RADIUS`

#### [src/preprocessing/quality_gate.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/quality_gate.py) — `18` satır (`415` bayt)
- **Ne işe yarar:** Geriye dönük uyumluluk sarmalayıcısı (alias).
- **Önemli kısımlar ve işleyiş:** Güncel `src.quality.gate.QualityGate` sınıfını eski import yollarından erişilebilir kılar.

#### [src/preprocessing/species_validator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/preprocessing/species_validator.py) — `760` satır (`38,182` bayt)
- **Ne işe yarar:** Kısayol-arındırılmış 3 sınıflı saf görsel tür kapısı (`LinearSVC_Calibrated`, `0,0256 ms/örnek`) ve 3 altuzaylı `PCA OOD` cansız nesne kalkanı (`760` satır).
- **Önemli kısımlar ve işleyiş:** `SpeciesValidator`: `AssessSpeciesAndDistribution`, `PredictSpeciesProbabilities`, `ValidateCategory`, `_BuildNeutralMismatchMessage` (cansız nesnede başka tür ithamı yapmaz), `DetectCatFace`, `AnalyzeMuzzleAnatomy` ve önbellekli model yükleyiciler (`_LoadCachedSpeciesClassifier`, `_LoadCachedSpeciesOodModel`).
- **Sınıflar / Veri modelleri:** `SpeciesValidator` (`__init__`, `DetectCatFace`, `AnalyzeMuzzleAnatomy`, `_IsSyntheticGeometricDrawing`, `_BuildNeutralMismatchMessage`, `AssessSpeciesAndDistribution`, `PredictSpeciesProbabilities`, `ValidateCategory`)
- **Modül fonksiyonları:** `_LoadCachedSpeciesClassifier`, `_LoadCachedSpeciesOodModel`
- **Önemli sabitler:** `PROJECT_ROOT`, `CASCADE_CAT_DEFAULT`, `DEFAULT_SPECIES_MODEL_PATH`, `DEFAULT_SPECIES_OOD_PATH`, `DEFAULT_SPECIES_META_PATH`, `MIN_CAT_FACE_AREA_RATIO`, `MIN_CAT_CASCADE_NEIGHBORS`, `DEFAULT_REJECT_DOG_IN_CATTLE`, `DEFAULT_REJECT_CAT_IN_CATTLE`, `DEFAULT_REJECT_CATTLE_IN_DOG`, `DEFAULT_REJECT_CAT_IN_DOG`, `DEFAULT_REJECT_CATTLE_IN_CAT`, `DEFAULT_REJECT_DOG_IN_CAT`, `DEFAULT_OOD_MAX_REC_ERROR`, `DEFAULT_OOD_MAX_CLASS_DIST`, `STRICT_CROSS_SPECIES_CONFIDENCE`, `SYNTHETIC_UNIQUE_INTENSITY_MAX`, `MIN_NOSTRIL_CONTOUR_AREA`, `CATTLE_MUZZLE_MIN_ASPECT_RATIO`, `_MODEL_CACHE_LOCK`, `_CACHED_CLASSIFIER_BUNDLES`, `_CACHED_OOD_BUNDLES`

### 4.9 Kalite, Hayvan Varlığı ve Burun Kirliliği (`src/quality/`)

#### [src/quality/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/__init__.py) — `10` satır (`365` bayt)
- **Ne işe yarar:** `src.quality` paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Dairesel importu önlemek için `__getattr__` ile tembel (lazy) dışa aktarım yapar.
- **Modül fonksiyonları:** `__getattr__`

#### [src/quality/animal_validator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/animal_validator.py) — `147` satır (`6,435` bayt)
- **Ne işe yarar:** Masa, duvar, klavye, ekran veya fatura gibi cansız nesnelerin hayvan burun deseni sanılmasını önleyen klasik kenar/Otsu/blok varyansı/neon piksel doğrulayıcısı.
- **Önemli kısımlar ve işleyiş:** `AnimalBiometricValidator.ValidateAnimalPresence` ve eşik sabitleri (`MIN_EDGE_DENSITY_THRESHOLD`, `MIN_OTSU_DARK_RATIO`, `MIN_LOCAL_BLOCK_STD`, `MAX_NEON_PIXEL_RATIO`).
- **Sınıflar / Veri modelleri:** `AnimalBiometricValidator` (`__init__`, `ValidateAnimalPresence`)
- **Önemli sabitler:** `MAX_SCALED_DIMENSION`, `MIN_EDGE_DENSITY_THRESHOLD`, `MIN_OTSU_DARK_RATIO`, `MAX_OTSU_DARK_RATIO`, `MIN_LOCAL_BLOCK_STD`, `BLOCK_SIZE_PX`, `MAX_NEON_SATURATION_VALUE`, `MAX_NEON_PIXEL_RATIO`

#### [src/quality/gate.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/gate.py) — `296` satır (`13,410` bayt)
- **Ne işe yarar:** FR-01 uyumlu merkezi kalite kapısı. `configs/quality.yaml` eşikleriyle bulanıklık, parlaklık, çözünürlük, kadraj, hayvan varlığı, 3 sınıflı tür ve büyükbaş burun kirliliği denetimini birleştirir.
- **Önemli kısımlar ve işleyiş:** `QualityGate`: `CalculateLaplacianBlurScore`, `ConvertToGrayscale`, `AssessQuality`, `QualityAssessmentResult.ToDictionary` ve referans `check_quality()`.
- **Sınıflar / Veri modelleri:** `QualityAssessmentResult` (`ToDictionary`); `QualityGate` (`__init__`, `CalculateLaplacianBlurScore`, `ConvertToGrayscale`, `AssessQuality`)
- **Modül fonksiyonları:** `check_quality`
- **Önemli sabitler:** `DEFAULT_QUALITY_CONFIG_PATH`

#### [src/quality/muzzle_occlusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/quality/muzzle_occlusion.py) — `542` satır (`25,052` bayt)
- **Ne işe yarar:** Yalnızca büyükbaş (`cattle`) akışında çalışan 2 aşamalı klasik saman/yem/çamur kapanma dedektörü (`542` satır).
- **Önemli kısımlar ve işleyiş:** `CattleMuzzleOcclusionDetector`: Aşama 1 (`_ComputeHeuristicSignals` — HSV saman + Hough lif + Lab çamur + `16×16` blok Laplacian) ve Aşama 2 (`models/cattle_occlusion_v1.joblib` `RandomForest_Shallow`, `τ=0.59` + aşırı saman/çamur fiziksel koruyucu). `AssessOcclusion` ve önbellekli model yükleyici (`_LoadCachedOcclusionModel`).
- **Sınıflar / Veri modelleri:** `OcclusionAssessmentResult` (`ToDictionary`); `CattleMuzzleOcclusionDetector` (`__init__`, `_LoadYamlConfig`, `ExtractCenterMuzzleBgr`, `_ComputeHeuristicSignals`, `AssessOcclusion`)
- **Modül fonksiyonları:** `_LoadCachedOcclusionModel`
- **Önemli sabitler:** `PROJECT_ROOT`, `DEFAULT_QUALITY_CONFIG_PATH`, `DEFAULT_OCCLUSION_MODEL_PATH`, `DEFAULT_OCCLUSION_META_PATH`, `SYNTHETIC_UNIQUE_INTENSITY_MAX`, `CANONICAL_OCCLUSION_SIZE`, `MIN_TEXTURE_BLOCK_SIZE`, `PORTRAIT_ASPECT_THRESHOLD`, `_MODEL_CACHE_LOCK`, `_CACHED_OCCLUSION_BUNDLES`

### 4.10 Tür Bazlı ROI Segmentasyonu (`src/segmentation/`)

#### [src/segmentation/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/__init__.py) — `14` satır (`443` bayt)
- **Ne işe yarar:** `src.segmentation` ROI segmentasyon paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Segmentasyon yönlendiricisini dışa aktarır.

#### [src/segmentation/cat_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/cat_segmenter.py) — `216` satır (`9,831` bayt)
- **Ne işe yarar:** Kedi yüz ve kafa bölgesini Haar cascade, CLAHE ve eğim açısı toleransıyla segmente eder.
- **Önemli kısımlar ve işleyiş:** `CatFaceSegmenter`: `SegmentFaceWithStatus`, `SegmentFace`, `CropSquareRegion`, `FallbackCenterCrop` (`haarcascade_frontalcatface.xml` kullanır).
- **Sınıflar / Veri modelleri:** `CatFaceSegmenter` (`__init__`, `CropSquareRegion`, `FallbackCenterCrop`, `SegmentFaceWithStatus`, `SegmentFace`)
- **Önemli sabitler:** `CASCADE_PATH_DEFAULT`, `DEFAULT_CAT_FACE_SCALE_FACTOR`, `DEFAULT_CAT_FACE_MIN_NEIGHBORS`, `DEFAULT_FACE_EXPANSION_RATIO`, `DEFAULT_TILT_ANGLES_DEG`

#### [src/segmentation/cattle_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/cattle_segmenter.py) — `311` satır (`13,320` bayt)
- **Ne işe yarar:** D1 makro ve D2 tam yüz sığır görüntülerinden burun aynasını (ROI) Otsu eşikleme, morfolojik açma-kapama ve anatomik kontur analiziyle izole eder.
- **Önemli kısımlar ve işleyiş:** `CattleMuzzleSegmenter`: `SegmentMuzzleWithDetails`, `SegmentMuzzleWithStatus`, `SegmentMuzzle`, `FallbackCenterCrop` (`allow_cattle_fallback_segmentation=false` iken kör kırpma kapatılır).
- **Sınıflar / Veri modelleri:** `CattleMuzzleSegmenter` (`__init__`, `CropSquareRegion`, `FallbackCenterCrop`, `SegmentMuzzleWithDetails`, `SegmentMuzzleWithStatus`, `SegmentMuzzle`)
- **Önemli sabitler:** `DEFAULT_MIN_CONTOUR_AREA`, `DEFAULT_MORPHOLOGY_KERNEL_SIZE`, `DEFAULT_CENTER_CROP_RATIO`, `FULL_FACE_ASPECT_RATIO_THRESHOLD`, `FULL_FACE_Y_MIN_RATIO`, `FULL_FACE_Y_MAX_RATIO`, `FULL_FACE_X_MIN_RATIO`, `FULL_FACE_X_MAX_RATIO`

#### [src/segmentation/dog_segmenter.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/dog_segmenter.py) — `172` satır (`7,018` bayt)
- **Ne işe yarar:** Köpek yüz görüntülerinden alt-orta burun pedi bölgesini oransal kırpma ve kontur denetimiyle izole eder.
- **Önemli kısımlar ve işleyiş:** `DogMuzzleSegmenter`: `SegmentMuzzleWithStatus`, `SegmentMuzzle`, `FallbackProportionalCrop`.
- **Sınıflar / Veri modelleri:** `DogMuzzleSegmenter` (`__init__`, `CropSquareRegion`, `FallbackProportionalCrop`, `SegmentMuzzleWithStatus`, `SegmentMuzzle`)
- **Önemli sabitler:** `DEFAULT_NOSE_REGION_Y_MIN_RATIO`, `DEFAULT_NOSE_REGION_Y_MAX_RATIO`, `DEFAULT_NOSE_REGION_X_MIN_RATIO`, `DEFAULT_NOSE_REGION_X_MAX_RATIO`, `MIN_DOG_NOSE_CONTOUR_AREA`

#### [src/segmentation/router.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/router.py) — `113` satır (`4,127` bayt)
- **Ne işe yarar:** `species` değerine (`cattle`, `dog`, `cat`) göre doğru ROI segmenter sınıfını çalıştıran merkezi yönlendirici.
- **Önemli kısımlar ve işleyiş:** `SegmentationRouter` (`SegmentRoiWithStatus`, `SegmentRoi`) ve referans `segment_roi(image, species)` sözleşme fonksiyonu.
- **Sınıflar / Veri modelleri:** `SegmentationRouter` (`__init__`, `SegmentRoiWithStatus`, `SegmentRoi`)
- **Modül fonksiyonları:** `segment_roi`

#### [src/segmentation/cascades/haarcascade_frontalcatface.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/segmentation/cascades/haarcascade_frontalcatface.xml) — `411.388` bayt
- **Ne işe yarar:** `CatFaceSegmenter` ve `SpeciesValidator.DetectCatFace` tarafından kullanılan OpenCV önceden eğitilmiş klasik Haar Cascade kedi yüz tespit modeli (XML).

### 4.11 Yardımcı Araçlar, Medya ve Güvenlik (`src/utils/`)

#### [src/utils/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/__init__.py) — `1` satır (`50` bayt)
- **Ne işe yarar:** `src.utils` ortak yardımcı paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Paket docstring'i.

#### [src/utils/animal_media.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/animal_media.py) — `151` satır (`5,973` bayt)
- **Ne işe yarar:** Kayıtlı hayvanların en fazla `3` pasaport fotoğrafını `data/uploads/animals/<safe_key>/photo_{0,1,2}.jpg` altında **path-traversal korumalı** olarak saklar ve sunar.
- **Önemli kısımlar ve işleyiş:** `SanitizeAnimalStorageKey`, `DecodeAndResizeAnimalPhoto`, `SaveAnimalPassportPhotos`, `ListExistingAnimalPhotoUrls`, `ResolveAnimalPhotoPath`.
- **Modül fonksiyonları:** `SanitizeAnimalStorageKey`, `DecodeAndResizeAnimalPhoto`, `ResizeAnimalPhoto`, `ListExistingAnimalPhotoUrls`, `SaveAnimalPassportPhotos`, `ResolveAnimalPhotoPath`
- **Önemli sabitler:** `ANIMAL_PHOTOS_ROOT_DIR`, `MAX_ANIMAL_PASSPORT_PHOTOS`, `MAX_ANIMAL_PHOTO_WIDTH`, `MAX_ANIMAL_PHOTO_BYTES`, `ANIMAL_PHOTO_JPEG_QUALITY`, `ANIMAL_PHOTO_FILENAME_PATTERN`, `_SAFE_KEY_ALLOWED_PATTERN`, `_HASH_SUFFIX_PATTERN`

#### [src/utils/config.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/config.py) — `106` satır (`3,855` bayt)
- **Ne işe yarar:** Proje dizin sabitlerini (`DATA_DIR`, `RAW_DATA_DIR`, `SPLITS_DIR`, `RESULTS_DIR`, `LOGS_DIR`), geçerli türleri (`VALID_SPECIES`) ve `.env` yükleyicisini tanımlar.
- **Önemli kısımlar ve işleyiş:** `_LoadDotEnv` (harici `python-dotenv` bağımlılığı olmadan `.env` okur) ve `ROI_TARGET_WIDTH` / `ROI_TARGET_HEIGHT`.
- **Modül fonksiyonları:** `_LoadDotEnv`
- **Önemli sabitler:** `PROJECT_ROOT_DIR`, `DATA_DIR`, `RAW_DATA_DIR`, `PROCESSED_DATA_DIR`, `SPLITS_DIR`, `RESULTS_DIR`, `FIGURES_DIR`, `TABLES_DIR`, `LOGS_DIR`, `VALID_SPECIES`, `ROI_TARGET_WIDTH`, `ROI_TARGET_HEIGHT`, `ROI_TARGET_SIZE`, `MIN_IMAGES_PER_ANIMAL`, `DEFAULT_LAPLACIAN_BLUR_THRESHOLD`, `MIN_IMAGE_WIDTH`, `MIN_IMAGE_HEIGHT`, `MIN_IMAGE_DIMENSIONS`, `DEFAULT_TRAIN_RATIO`, `DEFAULT_TEST_RATIO`, `DEFAULT_RANDOM_SEEDS`, `METHOD_LBP`, `METHOD_GLCM`, `METHOD_LBP_GLCM`, `METHOD_SIFT`, `METHOD_ORB`, `METHOD_HYBRID`, `VALID_FEATURE_METHODS`, `LBP_DEFAULT_RADIUS`, `LBP_DEFAULT_POINTS`, `LBP_EXTENDED_RADIUS`, `LBP_EXTENDED_POINTS`, `LBP_METHOD_UNIFORM`, `GLCM_GRAY_LEVELS`, `GLCM_DISTANCES`, `GLCM_ANGLES`, `GLCM_PROPERTIES`, `LOWE_RATIO_THRESHOLD`, `DEFAULT_KNN_NEIGHBORS`, `SUPABASE_URL`, `SUPABASE_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `STORAGE_BACKEND`, `REPO_TYPE_PRIVATE`, `REPO_TYPE_PUBLIC`, `VALID_REPO_TYPES`, `DEFAULT_STRAY_REPO_ID`, `DEFAULT_BARN_REPO_ID`

#### [src/utils/geo.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/geo.py) — `96` satır (`3,988` bayt)
- **Ne işe yarar:** İki GPS koordinatı arasındaki Haversine mesafesini ve sokak hayvanı bölge yarıçap istatistiklerini hesaplar.
- **Önemli kısımlar ve işleyiş:** `CalculateHaversineDistanceMeters`, `CalculateTerritoryStats`.
- **Modül fonksiyonları:** `CalculateHaversineDistanceMeters`, `CalculateTerritoryStats`
- **Önemli sabitler:** `EARTH_RADIUS_METERS`, `DEFAULT_TERRITORY_MIN_RADIUS_METERS`, `DEFAULT_TERRITORY_DEFAULT_RADIUS_METERS`

#### [src/utils/geo_hierarchy.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/geo_hierarchy.py) — `123` satır (`11,212` bayt)
- **Ne işe yarar:** 5 il (İstanbul, Ankara, İzmir, Bursa, Antalya), ilçe ve mahalle hiyerarşik konum ağacını tutar.
- **Önemli kısımlar ve işleyiş:** `GEO_HIERARCHY_DATA` sabiti ve `GeoHierarchyService` (`GetProvinces`, `GetDistricts`, `GetNeighborhoods`, `ValidateLocation`).
- **Sınıflar / Veri modelleri:** `GeoHierarchyService` (`GetProvinces`, `GetDistricts`, `GetNeighborhoods`, `ValidateLocation`)
- **Önemli sabitler:** `GEO_HIERARCHY_DATA`

#### [src/utils/image_io.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/image_io.py) — `194` satır (`6,657` bayt)
- **Ne işe yarar:** Unicode dosya yolu uyumlu güvenli görüntü okuma/yazma, bayttan çözümleme, Laplacian netlik ve tür doğrulama yardımcıları.
- **Önemli kısımlar ve işleyiş:** `ReadImage`, `ReadImageFromBytes`, `SaveImage`, `CalculateLaplacianVariance`, `CheckImageQuality`, `ValidateSpecies`.
- **Modül fonksiyonları:** `ReadImage`, `ReadImageFromBytes`, `SaveImage`, `CalculateLaplacianVariance`, `CheckImageQuality`, `ValidateSpecies`

#### [src/utils/logger.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/logger.py) — `48` satır (`1,544` bayt)
- **Ne işe yarar:** Tüm modüllerde ortak formatlı loglama altyapısını (`logs/zooid.log` + konsol) başlatır.
- **Önemli kısımlar ve işleyiş:** `GetLogger(name)` fonksiyonu.
- **Modül fonksiyonları:** `GetLogger`
- **Önemli sabitler:** `LOGGER_NAME_DEFAULT`

#### [src/utils/security.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/utils/security.py) — `402` satır (`15,166` bayt)
- **Ne işe yarar:** PBKDF2-HMAC-SHA256 parola özetleme (eski sabit tuzdan otomatik yükseltme destekli), HMAC imzalı Bearer JWT token üretimi/doğrulaması, `X-Admin-Key` RBAC ve XSS girdi temizleme katmanı (`381` satır).
- **Önemli kısımlar ve işleyiş:** `HashPassword`, `VerifyPassword`, `NeedsPasswordRehash`, `CreateAccessToken`, `VerifyAccessToken`, `RequireAuthenticatedUser`, `RequireAdminAuth`, `AssertUserOwnershipOrAdmin`, `AssertFacilityOwnershipOrAdmin`, `SanitizeText`.
- **Modül fonksiyonları:** `_ReadEnvFileValue`, `_GetTokenSigningKey`, `_Base64UrlEncode`, `_Base64UrlDecode`, `_ExtractBearerToken`, `_IsValidAdminKey`, `SanitizeText`, `CreateAccessToken`, `VerifyAccessToken`, `ResolveUserFromHeaders`, `GetOptionalAuthenticatedUser`, `RequireAuthenticatedUser`, `RequireAdminAuth`, `BuildOwnedAliases`, `AssertUserOwnershipOrAdmin`, `AssertFacilityOwnershipOrAdmin`, `HashPassword`, `NeedsPasswordRehash`, `VerifyPassword`
- **Önemli sabitler:** `PROJECT_ROOT_DIR`, `ENV_FILE_PATH`, `ADMIN_API_KEY`, `VALID_ADMIN_KEYS`, `PBKDF2_PREFIX`, `PBKDF2_ITERATIONS`, `PBKDF2_SALT_BYTES`, `LEGACY_STATIC_SALT`, `TOKEN_ISSUER`, `DEFAULT_TOKEN_TTL_SECONDS`, `DEMO_VET_USER_ID`, `DEMO_VET_EMAIL`, `DEMO_PROFILE_ALIAS`, `DEMO_FACILITY_ALIAS`

### 4.12 Flask Web Yönetim Paneli (`src/web/`)

#### [src/web/app.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/web/app.py) — `1140` satır (`50,313` bayt)
- **Ne işe yarar:** Flask tabanlı tarayıcı yönetim ve hızlı görsel test paneli (`:5000`, `1.140` satır). Doğrudan `src/` modüllerini çağırır.
- **Önemli kısımlar ve işleyiş:** `18` HTTP rotası: `/`, `/api/quality_check`, `/api/repositories*`, `/api/register`, `/api/identify`, `/api/animals*` (listeleme, silme, güncelleme, görüş kayıtları), `/api/stray_map`, `/api/stats`, `/api/clear`, `/api/sample_image/<sample_key>`.
- **HTTP rotaları (`18`):** `ROUTE /` (`IndexRoute`), `ROUTE /api/quality_check` (`QualityCheckEndpoint`), `ROUTE /api/repositories` (`ListRepositoriesEndpoint`), `ROUTE /api/repositories/create` (`CreateRepositoryEndpoint`), `ROUTE /api/repositories/join` (`JoinRepositoryEndpoint`), `ROUTE /api/repositories/regenerate_code` (`RegenerateAccessCodeEndpoint`), `ROUTE /api/repositories/<repo_id>` (`GetRepositoryDetailEndpoint`), `ROUTE /api/register` (`RegisterAnimalEndpoint`), `ROUTE /api/identify` (`IdentifyAnimalEndpoint`), `ROUTE /api/animals` (`ListAnimalsEndpoint`), `ROUTE /api/animals/<animal_id>` (`GetAnimalDetailEndpoint`), `ROUTE /api/animals/<animal_id>/sightings` (`AnimalSightingsEndpoint`), `ROUTE /api/stray_map` (`GetStrayOverviewMapEndpoint`), `ROUTE /api/animals/<animal_id>/update` (`UpdateAnimalEndpoint`), `ROUTE /api/animals/<animal_id>` (`DeleteAnimalEndpoint`), `ROUTE /api/clear` (`ClearRegistryEndpoint`), `ROUTE /api/stats` (`GetSystemStatsEndpoint`), `ROUTE /api/sample_image/<sample_key>` (`GetSampleImageEndpoint`)
- **Modül fonksiyonları:** `GetCurrentRequestUser`, `ConvertImageMatrixToBase64`, `DecodeUploadedImageFile`, `MapCategoryToSpecies`
- **Önemli sabitler:** `WEB_MODULE_DIR`, `TEMPLATES_DIR`, `STATIC_DIR`, `CATEGORY_CATTLE`, `CATEGORY_STRAY`, `VALID_CATEGORIES`, `DEFAULT_CONFIDENCE_THRESHOLD`, `MAX_IMAGE_UPLOAD_BYTES`, `IN_MEMORY_ANIMAL_REGISTRY`

#### [src/web/templates/index.html](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/src/web/templates/index.html) — `5190` satır (`213,121` bayt)
- **Ne işe yarar:** Flask web panelinin (`:5000`) tek sayfalık HTML/CSS/JS arayüzü. Koyu obsidyen/zümrüt tasarım, API anahtarı gerektirmeyen Leaflet `1.9.4` harita entegrasyonu ve `/api/*` uç noktaları üzerinden tarayıcıdan kalite/kayıt/tanıma/depo testlerini sunar.

## 5. FastAPI REST Servis Katmanı (`api/` — 16 Python Dosyası)

API katmanı **hiçbir görüntü işleme mantığı barındırmaz**; tüm ağır CV/ML işlerini `api/runtime.py` üzerinden threadpool işçi iş parçacıklarında `src/` modüllerine delege eder (`68` doğrulanmış OpenAPI HTTP uç noktası).

### 5.1 Çekirdek API Dosyaları (`api/`)

#### [api/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/__init__.py) — `1` satır (`32` bayt)
- **Ne işe yarar:** `api` FastAPI paketi işaretleyicisi.
- **Önemli kısımlar ve işleyiş:** Paket docstring'i.

#### [api/main.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/main.py) — `136` satır (`4,625` bayt)
- **Ne işe yarar:** FastAPI ana uygulama giriş noktası (`:8000`). Görüntü işleme içermez; `12` router modülünü bağlar, CORS ve güvenli denetim loglama ara yazılımını kurar.
- **Önemli kısımlar ve işleyiş:** `LifespanContext`, `SafeAuditLoggingMiddleware`, `GET /health` ve router kayıtları.
- **HTTP rotaları (`1`):** `GET /health` (`HealthCheckEndpoint`)
- **Modül fonksiyonları:** `LifespanContext`, `SafeAuditLoggingMiddleware`
- **Önemli sabitler:** `API_TITLE`, `API_VERSION`, `API_DESCRIPTION`, `ALLOWED_ORIGINS`

#### [api/runtime.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/runtime.py) — `112` satır (`4,641` bayt)
- **Ne işe yarar:** Yükleme boyutu koruyucusu (`MAX_UPLOAD_BYTES` aşımında HTTP `413`) ve Starlette threadpool işçi iş parçacığı başına bir kez başlatılan önbellekli `src/` singleton yöneticisi.
- **Önemli kısımlar ve işleyiş:** `ReadUploadBytesWithLimit`, `GetWorkerQualityGate`, `GetWorkerSegmentationRouter`, `GetWorkerPreprocessor`, `GetWorkerFeatureExtractor`, `GetWorkerMatchingEngine`, `GetWorkerEnrollmentManager`.
- **Modül fonksiyonları:** `ReadUploadBytesWithLimit`, `GetWorkerQualityGate`, `GetWorkerSegmentationRouter`, `GetWorkerPreprocessor`, `GetWorkerFeatureExtractor`, `GetWorkerMatchingEngine`, `GetWorkerEnrollmentManager`
- **Önemli sabitler:** `MAX_UPLOAD_BYTES`, `UPLOAD_READ_CHUNK_BYTES`

#### [api/schemas.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/schemas.py) — `931` satır (`48,763` bayt)
- **Ne işe yarar:** Tüm FastAPI uç noktaları için Pydantic istek/yanıt veri sözleşmelerini (`931` satır, `78` şema sınıfı) tanımlar.
- **Önemli kısımlar ve işleyiş:** Temel biyometrik sözleşmeler (`QualityCheckResponse`, `RegisterResponse`, `IdentifyResponse`, `VerifyResponse`), kimlik/tesis/konum onayı, harita/çoklu etiket/yanıt, bireysel takip/toplu takip/bildirim, kamusal hayvan profili ve `Admin` şemaları.
- **Sınıflar / Modeller (`78`):** `HealthCheckResponse`, `QualityCheckResponse`, `QualityStubRequest`, `RegisterResponse`, `VerifyResponse`, `IdentifyResponse`, `DeleteAnimalResponse`, `UpdateAnimalRequest`, `UpdateAnimalResponse`, `AuditLogEntry`, `AuditLogResponse`, `UserRegisterRequest`, `UserLoginRequest`, `AuthResponse`, `SearchStepDetail`, `HierarchicalSearchResponse`, `MunicipalReportRequest`, `MunicipalReportResponse`, `ManagerApplicationReviewRequest`, `ManagerApplicationReviewResponse`, `MunicipalReportReplyRequest`, `MunicipalReportReplyResponse`, `AdminDashboardStatsResponse`, `MapFocusPoint`, `MapFocusPointsResponse`, `AddMapPointRequest`, `AddMapPointResponse`, `NearbyInstitutionItem`, `NearbyInstitutionsResponse`, `ReverseGeocodeResponse`, `UserSearchResult`, `UserSearchResponse`, `InvitationItem`, `SendInvitationRequest`, `SendInvitationResponse`, `InvitationsListResponse`, `RespondInvitationRequest`, `RespondInvitationResponse`, `UserProfileUpdateRequest`, `UserProfileResponse`, `FacilityUpdateRequest`, `FacilityMapVisibilityUpdateRequest`, `FacilityContactUpdateRequest`, `FacilityInfoResponse`, `FacilityLocationChangeRequestCreate`, `FacilityLocationChangeRequestItem`, `FacilityLocationChangeReviewRequest`, `FacilityLocationChangeReviewResponse`, `FacilityOperationItem`, `FacilityOperationsResponse`, `ChangePasswordRequest`, `ChangePasswordResponse`, `NotificationPreferencesRequest`, `NotificationPreferencesResponse`, `SupportTicketRequest`, `SupportTicketItem`, `SupportTicketResponse`, `FaqItem`, `FaqListResponse`, `ReportExportResponse`, `FollowAnimalRequest`, `FollowActionResponse`, `FollowedAnimalItem`, `FollowedAnimalsResponse`, `BulkFollowAnimalItem`, `BulkFollowAnimalsRequest`, `BulkFollowAnimalsResponse`, `UserNotificationItem`, `UserNotificationsResponse`, `AddMapPointReplyRequest`, `MapPointReplyItem`, `MapPointRepliesResponse`, `MyMapPointWithRepliesItem`, `MyMapPointsResponse`, `NearbyAnimalDetailItem`, `NearbyAnimalsResponse`, `AnimalPublicProfileResponse`, `AnimalPhotosUploadResponse`

### 5.2 Modüler Router'lar (`api/routers/` — 12 Modül)

#### [api/routers/admin.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/admin.py) — `281` satır (`11,072` bayt)
- **Ne işe yarar:** Tüm uç noktaları `RequireAdminAuth` (`X-Admin-Key`) bağımlılığıyla korunan Root Yönetici paneli yönlendiricisi.
- **Önemli kısımlar ve işleyiş:** `8` uç nokta: `/stats`, `/manager-applications`, `/review`, `/citizen-reports`, `/reply`, `/location-change-requests`, `/review`, `/audit-logs`.
- **HTTP rotaları (`8`):** `GET /stats` (`GetAdminStatsEndpoint`), `GET /manager-applications` (`ListManagerApplicationsEndpoint`), `POST /manager-applications/{applicantId}/review` (`ReviewManagerApplicationEndpoint`), `GET /citizen-reports` (`ListCitizenReportsEndpoint`), `POST /citizen-reports/{reportId}/reply` (`ReplyToCitizenReportEndpoint`), `GET /location-change-requests` (`ListLocationChangeRequestsEndpoint`), `POST /location-change-requests/{requestId}/review` (`ReviewLocationChangeRequestEndpoint`), `GET /audit-logs` (`GetAuditLogsEndpoint`)

#### [api/routers/auth.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/auth.py) — `863` satır (`36,669` bayt)
- **Ne işe yarar:** Kimlik doğrulama, hızlı yerel-öncelikli kayıt/giriş (opsiyonel arka plan Supabase senkronizasyonu), kullanıcı profili, tesis bilgisi, harita görünürlüğü, şifre değişimi, bildirim tercihleri ve Root onaylı konum değişiklik talebi rotaları (`863` satır).
- **Önemli kısımlar ve işleyiş:** `18` uç nokta: `/register`, `/login`, `/status`, `/profile` (GET/PUT), `/facility` (GET/PUT), `/facility/contact`, `/facility/operations`, `/facility/location-change-request`, `/facility/map-visibility` (PATCH/PUT), `/change-password`, `/notification-preferences`, `/manager-applications*`.
- **HTTP rotaları (`18`):** `POST /register` (`RegisterUserEndpoint`), `POST /login` (`LoginUserEndpoint`), `GET /manager-applications` (`GetManagerApplicationsEndpoint`), `POST /manager-applications/{applicantId}/approve` (`ApproveManagerApplicationEndpoint`), `GET /status` (`AuthStatusEndpoint`), `GET /facility/operations` (`GetFacilityOperationsEndpoint`), `GET /profile` (`GetUserProfileEndpoint`), `PUT /profile` (`UpdateUserProfileEndpoint`), `GET /facility` (`GetFacilityInfoEndpoint`), `PUT /facility` (`UpdateFacilityEndpoint`), `PUT /facility/contact` (`UpdateFacilityContactEndpoint`), `POST /facility/location-change-request` (`SubmitFacilityLocationChangeRequestEndpoint`), `GET /facility/location-change-request` (`GetMyFacilityLocationChangeRequestEndpoint`), `PATCH /facility/map-visibility` (`UpdateFacilityMapVisibilityEndpoint`), `PUT /facility/map-visibility` (`UpdateFacilityMapVisibilityEndpoint`), `PUT /change-password` (`ChangePasswordEndpoint`), `GET /notification-preferences` (`GetNotificationPreferencesEndpoint`), `PUT /notification-preferences` (`UpdateNotificationPreferencesEndpoint`)
- **Modül fonksiyonları:** `_SyncUserRegistrationToSupabaseBackground`, `_ResolveDefaultFacilityId`, `_BuildFacilityInfoResponse`

#### [api/routers/identification.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/identification.py) — `209` satır (`8,134` bayt)
- **Ne işe yarar:** FR-08/15 uyumlu `1:N` biyometrik tanıma ve açık-küme ret uç noktası (`POST /identify`).
- **Önemli kısımlar ve işleyiş:** `_ProcessIdentifyImageBytes` threadpool'da `QualityGate → Preprocessor → SegmentationRouter → ExtractHybridFeatureBundle → MatchingEngine.IdentifyHybrid` akışını çalıştırır; `match`, `score`, `known` ve kalibre eşik alanlarını döndürür.
- **HTTP rotaları (`1`):** `POST /identify` (`IdentifyAnimalEndpoint`)
- **Modül fonksiyonları:** `_ProcessIdentifyImageBytes`

#### [api/routers/individual.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/individual.py) — `353` satır (`13,756` bayt)
- **Ne işe yarar:** Bireysel kullanıcıların hayvan takip (`follow/unfollow`), kaydırarak toplu takip (`bulk`), profil bildirimleri ve `5 km` çapındaki kayıtlı hayvan sorguları.
- **Önemli kısımlar ve işleyiş:** `8` uç nokta: `/animals/{animal_id}/follow` (POST/DELETE), `/animals/follow/bulk` (`MAX_BULK_FOLLOW_ITEMS`), `/users/me/followed-animals`, `/users/me/notifications*`, `/animals/nearby`.
- **HTTP rotaları (`8`):** `POST /animals/{animal_id}/follow` (`FollowAnimalEndpoint`), `DELETE /animals/{animal_id}/follow` (`UnfollowAnimalEndpoint`), `POST /animals/follow/bulk` (`BulkFollowAnimalsEndpoint`), `GET /users/me/followed-animals` (`GetMyFollowedAnimalsEndpoint`), `GET /users/me/notifications` (`GetMyNotificationsEndpoint`), `POST /users/me/notifications/read-all` (`MarkAllNotificationsReadEndpoint`), `POST /users/me/notifications/{notification_id}/read` (`MarkSingleNotificationReadEndpoint`), `GET /animals/nearby` (`GetNearbyAnimalsEndpoint`)
- **Önemli sabitler:** `MAX_BULK_FOLLOW_ITEMS`

#### [api/routers/invitations.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/invitations.py) — `721` satır (`28,611` bayt)
- **Ne işe yarar:** Kurumsal hesapların bireysel kullanıcıları sayısal ID/isim ile arayıp ekibe davet etmesi ve gelen kutusu yönetimi (`721` satır).
- **Önemli kısımlar ve işleyiş:** `InvitationDataStore` (SQLite kalıcı) + `6` uç nokta: `/search-users`, `/send`, `/sent`, `/inbox`, `/{invitationId}/respond`, `/{invitationId}/cancel`.
- **HTTP rotaları (`6`):** `GET /search-users` (`SearchUsersEndpoint`), `POST /send` (`SendInvitationEndpoint`), `GET /sent` (`GetSentInvitationsEndpoint`), `GET /inbox` (`GetInboxInvitationsEndpoint`), `POST /{invitationId}/respond` (`RespondInvitationEndpoint`), `POST /{invitationId}/cancel` (`CancelInvitationEndpoint`)
- **Sınıflar / Veri modelleri:** `InvitationDataStore` (`__init__`, `_EnsureInitialSeedData`, `_RowToUser`, `_RowToInvitation`, `_FetchAllUsers`, `SearchUsers`, `FindUserById`, `AddInvitation`, `GetSentInvitations`, `GetInboxInvitations`, `GetInvitationById`, `RespondInvitation`, `CancelInvitation`)
- **Modül fonksiyonları:** `NormalizeUserId`
- **Önemli sabitler:** `INITIAL_REGISTERED_USERS`, `INITIAL_INVITATIONS`

#### [api/routers/map.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/map.py) — `1625` satır (`70,088` bayt)
- **Ne işe yarar:** Canlı CBS harita odak noktaları, çoklu etiketli ve fotoğraflı ihbarlar, geçerlilik süresi (`12 saat – 1 ay`), `10 km` belediye öncelikli özel kurum önerisi, kurumsal yanıtlar ve ters coğrafi kodlama (`1.625` satır).
- **Önemli kısımlar ve işleyiş:** `MapDataStore` + `9` uç nokta: `/nearby-institutions`, `/focus-points` (GET/POST), `/focus-points/upload-image`, `/uploads/{filename}`, `/my-points`, `/focus-points/{point_id}/replies` (GET/POST), `/reverse-geocode`. Görünürlük, süre aşımı ve anti-spoofing doğrulamalarını barındırır.
- **HTTP rotaları (`9`):** `GET /nearby-institutions` (`GetNearbyInstitutionsEndpoint`), `GET /focus-points` (`GetMapFocusPointsEndpoint`), `POST /focus-points` (`AddMapPointEndpoint`), `POST /focus-points/upload-image` (`UploadMapPointImageEndpoint`), `GET /uploads/{filename}` (`GetMapPointImageEndpoint`), `GET /my-points` (`GetMyMapPointsEndpoint`), `GET /focus-points/{point_id}/replies` (`GetMapPointRepliesEndpoint`), `POST /focus-points/{point_id}/replies` (`AddMapPointReplyEndpoint`), `GET /reverse-geocode` (`ReverseGeocodeEndpoint`)
- **Sınıflar / Veri modelleri:** `MapDataStore` (`__init__`, `_EnsureInitialSeedData`, `_ParseFacilityIdsJson`, `_IsPointExpired`, `_ParseTagsJson`, `_RowToMapFocusPoint`, `GetFocusPoints`, `AddFocusPoint`, `GetFocusPointById`, `GetFocusPointsByCreator`)
- **Modül fonksiyonları:** `_NormalizeReportTag`, `_ValidateAndNormalizeReportTags`, `_IsCorporateResponderRole`, `CalculateHaversineDistanceKm`, `_ClassifyInstitutionPriority`, `_ResolveInstitutionCoordinates`, `_ResolveUserFacilityIds`, `_CanUserViewMapPoint`, `ValidateAndResolveInstitutionsWithinRadius`
- **Önemli sabitler:** `DISTRICT_CENTROIDS`, `INITIAL_MAP_POINTS`, `DEFAULT_FALLBACK_LATITUDE`, `DEFAULT_FALLBACK_LONGITUDE`, `NEARBY_INSTITUTION_RADIUS_KM`, `MIN_REPORT_DURATION_HOURS`, `MAX_REPORT_DURATION_HOURS`, `DEFAULT_REPORT_DURATION_HOURS`, `EPHEMERAL_REPORT_TYPES`, `PRIORITY_MUNICIPALITY`, `PRIORITY_VET_CLINIC`, `PRIORITY_OTHER_INSTITUTION`, `ALLOWED_MAP_VISIBILITIES`, `ALLOWED_REPORT_TAGS`, `MAP_POINT_UPLOAD_DIR`, `MAP_POINT_UPLOAD_MAX_BYTES`, `MAP_POINT_UPLOAD_MAX_WIDTH`, `MAP_POINT_FILENAME_PATTERN`, `MAP_POINT_IMAGE_URL_PATTERN`, `CORPORATE_ONLY_POINT_TYPES`, `INDIVIDUAL_ROLES`, `ALLOWED_CORPORATE_REPLY_ROLES`, `VALID_REPLY_STATUSES`

#### [api/routers/quality.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/quality.py) — `83` satır (`3,028` bayt)
- **Ne işe yarar:** Görüntü kalite, 3 sınıflı tür ve büyükbaş burun kirliliği denetim uç noktası (`POST /quality`).
- **Önemli kısımlar ve işleyiş:** `_EvaluateQualityBytes` threadpool'da `QualityGate.AssessQuality` çağırır; `ok` ve Türkçe `reasons` listesi döndürür.
- **HTTP rotaları (`1`):** `POST /quality` (`CheckImageQualityEndpoint`)
- **Modül fonksiyonları:** `_EvaluateQualityBytes`

#### [api/routers/records.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/records.py) — `489` satır (`19,816` bayt)
- **Ne işe yarar:** FR-10 kayıt CRUD, denetim izi, rapor dışa aktarma, `3` pasaport fotoğrafı yükleme/sunma ve sahip olmayan kullanıcılar için salt-okunur kamusal profil rotaları.
- **Önemli kısımlar ve işleyiş:** `7` uç nokta: `DELETE/PUT /animals/{animal_id}`, `GET /audit-logs`, `GET /records/export-report`, `GET /animals/{animal_id}/photos/{filename}`, `POST /animals/{animal_id}/photos`, `GET /animals/{animal_id}/public-profile`.
- **HTTP rotaları (`7`):** `DELETE /animals/{animal_id}` (`DeleteAnimalEndpoint`), `PUT /animals/{animal_id}` (`UpdateAnimalEndpoint`), `GET /audit-logs` (`GetAuditLogsEndpoint`), `GET /records/export-report` (`ExportReportEndpoint`), `GET /animals/{animal_id}/photos/{filename}` (`GetAnimalPassportPhotoEndpoint`), `POST /animals/{animal_id}/photos` (`UploadAnimalPassportPhotosEndpoint`), `GET /animals/{animal_id}/public-profile` (`GetAnimalPublicProfileEndpoint`)

#### [api/routers/registration.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/registration.py) — `264` satır (`11,861` bayt)
- **Ne işe yarar:** Çoklu kare biyometrik kayıt uç noktası (`POST /register`). `EnrollmentManager` ve `EnrollmentConsistencyChecker` üzerinden geçer.
- **Önemli kısımlar ve işleyiş:** `_ProcessEnrollmentBatch`: `isEnrolled` durumunu `shotItem.shotIndex - 1` ile hizalar; başarısız kayıtta `registered=0` döndürür ve diske pasaport fotoğrafı yazmaz.
- **HTTP rotaları (`1`):** `POST /register` (`RegisterAnimalEndpoint`)
- **Modül fonksiyonları:** `_ProcessEnrollmentBatch`

#### [api/routers/stray.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/stray.py) — `408` satır (`16,047` bayt)
- **Ne işe yarar:** Sokak hayvanları için `Mahalle → İlçe → İl → Ülke` kademeli arama ve belediye resmi ihbar/kayıt rotaları.
- **Önemli kısımlar ve işleyiş:** `_ExecuteHierarchicalSearch`, `_EvaluateTierCandidates` + `4` uç nokta: `/geo-hierarchy`, `/hierarchical-search`, `/municipal-reports` (POST/GET).
- **HTTP rotaları (`4`):** `GET /geo-hierarchy` (`GetGeoHierarchyEndpoint`), `POST /hierarchical-search` (`HierarchicalSearchEndpoint`), `POST /municipal-reports` (`SubmitMunicipalReportEndpoint`), `GET /municipal-reports` (`ListMunicipalReportsEndpoint`)
- **Modül fonksiyonları:** `_EvaluateTierCandidates`, `_ExecuteHierarchicalSearch`

#### [api/routers/support.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/support.py) — `269` satır (`11,180` bayt)
- **Ne işe yarar:** SSS listesi ve kullanıcı/kurum destek talepleri (`SupportDataStore` SQLite kalıcı).
- **Önemli kısımlar ve işleyiş:** `3` uç nokta: `GET /faqs`, `POST /ticket`, `GET /tickets`.
- **HTTP rotaları (`3`):** `GET /faqs` (`GetFaqsEndpoint`), `POST /ticket` (`CreateSupportTicketEndpoint`), `GET /tickets` (`GetUserTicketsEndpoint`)
- **Sınıflar / Veri modelleri:** `SupportDataStore` (`__init__`, `_EnsureInitialSeedData`, `CreateTicket`, `GetTicketsByUser`)
- **Önemli sabitler:** `INITIAL_FAQS`, `INITIAL_SUPPORT_TICKETS`

#### [api/routers/verification.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/api/routers/verification.py) — `201` satır (`7,600` bayt)
- **Ne işe yarar:** FR-15 uyumlu `1:1` kimlik doğrulama uç noktası (`POST /verify`). Hedef `animal_id` şablonlarıyla karşılaştırma yapar.
- **Önemli kısımlar ve işleyiş:** `_ProcessVerifyImageBytes` threadpool'da hibrit şablon doğrulaması (`same`, `score`) çalıştırır; kedi yüz kaskadı kaçırdığında güvenli merkez-ROI yedeği devrededir.
- **HTTP rotaları (`1`):** `POST /verify` (`VerifyAnimalEndpoint`)
- **Modül fonksiyonları:** `_ProcessVerifyImageBytes`

## 6. Kalibrasyon, Denetim ve Veri Hazırlama Betikleri (`scripts/` — 17 Python Dosyası)

#### [scripts/audit_cattle_occlusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/audit_cattle_occlusion.py) — `185` satır (`7,899` bayt)
- **Ne işe yarar:** Yalnızca `validation` sığır bölmelerinde Aşama 1 kirlilik yanlış ret oranını (FRR) ölçer ve en yüksek skorlu 30 görseli inceleme ızgarasına kaydeder.
- **Önemli kısımlar ve işleyiş:** `_BuildVisualGrid`, `results/cattle_occlusion_audit_grid.png` ve JSON raporu.
- **Modül fonksiyonları:** `_ReadImageUnicode`, `_BuildVisualGrid`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `VALIDATION_SPLITS`, `OUTPUT_REPORT_JSON`, `OUTPUT_GRID_PNG`, `GRID_TOP_K`, `GRID_COLS`, `CELL_W`, `CELL_H`

#### [scripts/calibrate_enrollment_consistency.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/calibrate_enrollment_consistency.py) — `676` satır (`28,199` bayt)
- **Ne işe yarar:** Sığır (`D1+D2`), kedi (`D5`) ve köpek (`D4`) kimlik-ayrık havuzlarında `A1,A2,A3`, `2+1` ve `1+1+1` üçlüleriyle kayıt içi tutarlılık v1 eşiklerini yalnızca validation'da seçip testte doğrular.
- **Önemli kısımlar ve işleyiş:** `CollectQualifiedAnimals`, `BuildTripletsAndScore`, `HasConnectedTriplet`, `CalibrateBestThreshold` -> `results/enrollment_consistency_calibration.json`.
- **Sınıflar / Veri modelleri:** `ExtractedShot`
- **Modül fonksiyonları:** `CollectQualifiedAnimals`, `ComputePairwiseMetrics`, `HasConnectedTriplet`, `BuildTripletsAndScore`, `ExtractPairwiseGenuineImpostor`, `ComputePairwiseRocStats`, `EvaluateThresholdOnTriplets`, `CalibrateBestThreshold`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `RANDOM_SEED`, `REQUIRED_SHOTS_PER_ANIMAL`, `MAX_IMAGES_TO_TRY_PER_ANIMAL`, `RAW_DATA_ROOT`, `OUTPUT_REPORT_PATH`, `TARGET_CATTLE_D1_VAL`, `TARGET_CATTLE_D1_TEST`, `TARGET_CATTLE_D2_VAL`, `TARGET_CATTLE_D2_TEST`, `TARGET_CAT_VAL`, `TARGET_CAT_TEST`, `TARGET_DOG_VAL`, `TARGET_DOG_TEST`, `MAX_PRODUCTION_UPLOAD_SIDE_PX`, `IMAGE_EXTENSIONS`, `HIST_H_BINS`, `HIST_SV_BINS`, `HIST_AB_BINS`, `HIST_EPSILON`

#### [scripts/calibrate_open_set.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/calibrate_open_set.py) — `400` satır (`19,246` bayt)
- **Ne işe yarar:** E3 validation alt kümesinde ORB+RANSAC açık-küme FAR/FRR/EER ve `d'` kalibrasyonunu yürütür.
- **Önemli kısımlar ve işleyiş:** `RunOpenSetCalibration`, `GenerateMarkdownReport` -> `results/open_set_calibration.*`.
- **Modül fonksiyonları:** `RunOpenSetCalibration`, `GenerateMarkdownReport`
- **Önemli sabitler:** `SPLIT_FILE_PATH`, `REPORT_OUTPUT_PATH`, `JSON_OUTPUT_PATH`, `FIGURES_DIRECTORY`, `CALIBRATION_COHORT_SIZE`, `GALLERY_SHOTS_PER_ANIMAL`

#### [scripts/calibrate_quality.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/calibrate_quality.py) — `283` satır (`13,515` bayt)
- **Ne işe yarar:** D1 validation ve D2 örnekleminde Laplacian varyansı, parlaklık ve çözünürlük dağılımlarını çıkarıp `configs/quality.yaml` eşiklerini gerekçelendirir.
- **Önemli kısımlar ve işleyiş:** `QualityCalibrator` -> `results/quality_calibration.*`.
- **Sınıflar / Veri modelleri:** `QualityCalibrator` (`__init__`, `CollectD1ValidationImagePaths`, `CollectD2SampleImagePaths`, `AnalyzeSampleSet`, `RunCalibration`, `GenerateMarkdownReport`)
- **Önemli sabitler:** `PROJECT_ROOT`, `SPLITS_DIRECTORY`, `D1_VALIDATION_SPLIT_FILE`, `D2_RAW_DIRECTORY`, `RESULTS_DIRECTORY`, `CALIBRATION_MD_PATH`, `CALIBRATION_JSON_PATH`

#### [scripts/convert_d5_cat_dataset.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/convert_d5_cat_dataset.py) — `281` satır (`11,225` bayt)
- **Ne işe yarar:** Eski D5 `cat_individuals_dataset` kedi arşivini kaynağa dokunmadan NTFS *hardlink* ile `data/raw/cat/d5_cat_XXXX/` yapısına taşımış ve bozuk PNG/HEIC/video dosyalarını ayırmış dönüştürücü (kaynak arşiv temizlikte kaldırıldı, `data/raw/cat/` içindeki `13.019` hardlink korundu).
- **Önemli kısımlar ve işleyiş:** `VerifyFastMagicAndSize`, `LinkOrCopyFile`, `ProcessSingleCatFolder` -> `results/d5_cat_audit_report.json`.
- **Modül fonksiyonları:** `VerifyFastMagicAndSize`, `LinkOrCopyFile`, `ProcessSingleCatFolder`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `SOURCE_D5_DIR`, `TARGET_CAT_DIR`, `BACKUP_SYNTHETIC_DIR`, `MANIFEST_PATH`, `AUDIT_REPORT_PATH`, `PERMITTED_IMAGE_EXTS`, `EXCLUDED_KNOWN_CATEGORIES`

#### [scripts/convert_dataset.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/convert_dataset.py) — `305` satır (`11,969` bayt)
- **Ne işe yarar:** İndirilen D1/D2/D4 arşivlerini salt-okunur biçimde `data/raw/<species>/<animal_id>/img_NNN.jpg` yapısına standartlaştırır.
- **Önemli kısımlar ve işleyiş:** `DatasetStandardizer` -> `results/convert_dataset_report.json`.
- **Sınıflar / Veri modelleri:** `DatasetStandardizer` (`__init__`, `CalculateDirectorySignature`, `SafelyTransferFile`, `StandardizeCollection`, `ExecuteConversion`)
- **Önemli sabitler:** `SOURCE_DOWNLOADS_DIRECTORY`, `TARGET_RAW_DIRECTORY`, `RESULTS_DIRECTORY`, `D1_SOURCE_FOLDER`, `D2_SOURCE_FOLDER`, `D4_SOURCE_FOLDER`, `MANIFEST_OUTPUT_FILE`, `REPORT_OUTPUT_FILE`, `PERMITTED_EXTENSIONS`

#### [scripts/curate_verified_local_occlusion_set.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/curate_verified_local_occlusion_set.py) — `160` satır (`7,066` bayt)
- **Ne işe yarar:** Aday kontakt sayfalarından görsel olarak doğrulanan `clean_muzzle` ve `occluded_muzzle` etiketlerini `data/external/muzzle_quality/` altına kopyalar (`data/raw/` değişmez).
- **Önemli kısımlar ve işleyiş:** `VERIFIED_OCCLUDED_TAGS`, `VERIFIED_HARD_CLEAN_TAGS`, `_CopyUnique`.
- **Modül fonksiyonları:** `_CopyUnique`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `MINING_JSON`, `OUTPUT_ROOT`, `VERIFIED_OCCLUDED_TAGS`, `VERIFIED_HARD_CLEAN_TAGS`

#### [scripts/data_audit.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/data_audit.py) — `425` satır (`18,300` bayt)
- **Ne işe yarar:** D1, D2 ve D4 ham veri setlerinin dosya bütünlüğü, çözünürlük, bozuk görüntü ve EXIF kamera denetimini yapar.
- **Önemli kısımlar ve işleyiş:** `DatasetAuditor` -> `results/data_audit.{json,md}`.
- **Sınıflar / Veri modelleri:** `DatasetAuditor` (`__init__`, `ExtractExifCameraDetails`, `AuditSingleDirectory`, `ExecuteAudit`, `GenerateMarkdownReport`)
- **Önemli sabitler:** `TARGET_RESULTS_DIRECTORY`, `JSON_OUTPUT_FILE_PATH`, `MARKDOWN_OUTPUT_FILE_PATH`, `D1_DIRECTORY_PATH`, `D2_DIRECTORY_PATH`, `D4_DIRECTORY_PATH`, `MINIMUM_REQUIRED_IMAGES_PER_ANIMAL`, `MAXIMUM_EXIF_SAMPLES_TO_PROCESS`, `PERMITTED_FILE_EXTENSIONS`

#### [scripts/evaluate_segmentation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/evaluate_segmentation.py) — `226` satır (`10,349` bayt)
- **Ne işe yarar:** D2 tam yüz ve D1 validation setlerinde `CattleMuzzleSegmenter` başarı oranını ve başarısız kırpımları raporlar.
- **Önemli kısımlar ve işleyiş:** `SegmentationEvaluator` -> `results/segmentation_d2_report.*`.
- **Sınıflar / Veri modelleri:** `SegmentationEvaluator` (`__init__`, `CollectD2ImagePaths`, `CollectD1ValidationPaths`, `EvaluateSet`, `ExecuteEvaluation`, `GenerateMarkdownReport`)
- **Önemli sabitler:** `PROJECT_ROOT`, `D2_RAW_DIRECTORY`, `D1_VALIDATION_SPLIT_FILE`, `RESULTS_DIRECTORY`, `FAILURES_DIRECTORY`, `REPORT_MD_PATH`, `REPORT_JSON_PATH`, `MAX_D2_SAMPLES_TO_EVALUATE`

#### [scripts/generate_ui_icons.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/generate_ui_icons.py) — `767` satır (`28,732` bayt)
- **Ne işe yarar:** Android `mobile/app/src/main/res/drawable/` altındaki temiz tek tip vektör (VectorDrawable XML) arayüz simgelerini (`ic_ui_*.xml` vb.) programatik olarak üretir.
- **Önemli kısımlar ve işleyiş:** `drawables` sözlüğü (kamera, görsel, saat, zil vb. çizgisel SVG/VectorDrawable path tanımları).

#### [scripts/make_cat_d5_splits.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/make_cat_d5_splits.py) — `178` satır (`7,510` bayt)
- **Ne işe yarar:** D5 gerçek kedi setinde birey bazlı sızıntısız E1 kapalı-küme ve E3 açık-küme bölme JSON'larını üretir.
- **Önemli kısımlar ve işleyiş:** `BuildE1Split`, `BuildE3Split`, `ComputeSplitHash`.
- **Modül fonksiyonları:** `ComputeSplitHash`, `CollectQualifiedCats`, `BuildE1Split`, `BuildE3Split`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `CAT_RAW_DIR`, `SPLITS_DIR`, `IMAGE_EXTENSIONS`, `RANDOM_SEED`, `TRAIN_RATIO`, `UNKNOWN_ANIMAL_RATIO`, `MIN_IMAGES_PER_ANIMAL`, `MAX_IMAGES_PER_ANIMAL_BENCH`

#### [scripts/make_splits.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/make_splits.py) — `513` satır (`22,232` bayt)
- **Ne işe yarar:** D1/D2/D4 için deterministik çoklu tohum E1 ve E3 bölme dosyalarını (`data/splits/`) üretip çakışmasızlığı doğrular.
- **Önemli kısımlar ve işleyiş:** `ProtocolSplitGenerator` -> `results/splits_summary.md`.
- **Sınıflar / Veri modelleri:** `ProtocolSplitGenerator` (`__init__`, `GetQualifiedAnimals`, `CreateE1ClosedSetSplit`, `CreateE3OpenSetSplit`, `SaveSplitToFile`, `RunAllSplitsAndVerify`, `GenerateSplitsMarkdownReport`)
- **Önemli sabitler:** `RAW_DATA_DIRECTORY`, `SPLITS_DIRECTORY`, `RESULTS_DIRECTORY`, `MINIMUM_REQUIRED_IMAGES`, `DEFAULT_E1_TRAIN_RATIO`, `DEFAULT_E3_UNKNOWN_ANIMAL_RATIO`, `PRIMARY_SEEDS`, `COMPATIBILITY_SEEDS`, `VALID_IMAGE_EXTENSIONS`

#### [scripts/mine_cattle_occlusion_candidates.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/mine_cattle_occlusion_candidates.py) — `237` satır (`10,158` bayt)
- **Ne işe yarar:** Yerel `D1+D2` arşivindeki `7.770` gerçek sığır görüntüsünü salt-okunur tarayarak saman ve çamur adayı kontakt ızgaraları (`mining_*.png`) oluşturur.
- **Önemli kısımlar ve işleyiş:** `_AnalyzeSingleImage`, `_RenderCandidateGrid` -> `results/mining_cattle_candidates.json`.
- **Modül fonksiyonları:** `_ReadImageFastUnicode`, `_AnalyzeSingleImage`, `_RenderCandidateGrid`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `RAW_CATTLE_DIR`, `RESULTS_DIR`, `OUTPUT_JSON`, `PERMITTED_EXTS`, `MAX_WORKERS`, `GRID_COLS`, `CELL_W`, `CELL_H`, `LARGE_JPEG_BYTES`

#### [scripts/prepare_muzzle_quality_dataset.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/prepare_muzzle_quality_dataset.py) — `171` satır (`6,954` bayt)
- **Ne işe yarar:** Küratörlenen temiz/kapanmış burun görsellerini bozuk/yineleme elemesinden geçirip kimlik-gruplu `train/val/test` JSON bölmesine (`cattle_occlusion_split.json`) ayırır.
- **Önemli kısımlar ve işleyiş:** `_ComputeDhash`, `_ReadAndValidateImage`, `BuildOcclusionSplit`.
- **Modül fonksiyonları:** `_ComputeDhash`, `_ReadAndValidateImage`, `_CollectClassEntries`, `BuildOcclusionSplit`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `PERMITTED_EXTS`, `MIN_IMAGE_DIM`, `DEFAULT_INPUT_ROOT`, `DEFAULT_OUTPUT_SPLIT`

#### [scripts/qa_grid.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/qa_grid.py) — `723` satır (`28,953` bayt)
- **Ne işe yarar:** D1 ve D2'den `20`'şer temsili görüntü için Orijinal+BBox / Ham ROI / CLAHE ROI yan yana QA kartları ve veri seti mozaikleri üretir.
- **Önemli kısımlar ve işleyiş:** `VisualQaGenerator` -> `results/qa/`.
- **Sınıflar / Veri modelleri:** `VisualQaGenerator` (`__init__`, `SelectDatasetSamples`, `RenderComparisonCard`, `BuildDatasetMosaic`, `ProcessDatasetSamples`, `GenerateQaReport`)
- **Modül fonksiyonları:** `main`
- **Önemli sabitler:** `PROJECT_ROOT`, `DATA_RAW_CATTLE_DIRECTORY`, `RESULTS_QA_DIRECTORY`, `REPORT_MD_PATH`, `REPORT_JSON_PATH`, `TARGET_SAMPLES_PER_DATASET`, `PANEL_IMAGE_SIZE`, `CARD_CANVAS_WIDTH`, `CARD_CANVAS_HEIGHT`

#### [scripts/train_enrollment_consistency_v2.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/train_enrollment_consistency_v2.py) — `797` satır (`33,323` bayt)
- **Ne işe yarar:** Köpek (`D4`) ve kedi (`D5`) için `51-D` simetrik klasik ikili öznitelikler ve sert renk-negatif madenciliğiyle v2 kayıt içi tutarlılık modellerini eğitir; `connected_with_floor` eşiklerini yalnızca validation'da seçip `models/{dog,cat}_consistency_v2.joblib` olarak kaydeder.
- **Önemli kısımlar ve işleyiş:** `ShotRecord`, `LoadDisjointSubjectIds`, `CollectQualifiedSplit`, `BuildTrainPairMatrix`, `BuildEvaluationTriplets`, `BuildCandidateModels`, `CalibrateSafetyFirstRule`, `EvaluateLiveDogRegressionFixtures`, `Main` -> `results/enrollment_consistency_v2_eval.json`.
- **Sınıflar / Veri modelleri:** `ShotRecord`
- **Modül fonksiyonları:** `LoadDisjointSubjectIds`, `CollectQualifiedSplit`, `ComputePairFeature`, `BuildTrainPairMatrix`, `BuildEvaluationTriplets`, `BuildCandidateModels`, `ScoreTripletMatrix`, `CheckTripletAccepted`, `EvaluateRuleOnProbs`, `ComputePairwiseRocSummary`, `CalibrateSafetyFirstRule`, `EvaluateLiveDogRegressionFixtures`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `RANDOM_SEED`, `REQUIRED_SHOTS_PER_ANIMAL`, `MAX_IMAGES_TO_TRY_PER_ANIMAL`, `MAX_PRODUCTION_UPLOAD_SIDE_PX`, `IMAGE_EXTENSIONS`, `SPECIES_SPLIT_JSON`, `RAW_DATA_ROOT`, `MODELS_DIR`, `OUTPUT_META_JSON`, `OUTPUT_EVAL_JSON`, `TARGET_COUNTS`, `SAFETY_TARGETS`, `RANDOM_IMPOSTORS_PER_ANCHOR`, `HARD_IMPOSTORS_PER_ANCHOR`, `TRIPLET_EXPANSION_FACTOR`

#### [scripts/train_muzzle_occlusion_classifier.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/scripts/train_muzzle_occlusion_classifier.py) — `257` satır (`10,891` bayt)
- **Ne işe yarar:** `189-D` `occlusion_features_v1` üzerinde klasik ML modellerini (`RandomForest_Shallow`, `HistGradientBoosting`, `LinearSVC`, `RBF_SVC`, `LogReg`) validation'da kıyaslayıp `models/cattle_occlusion_v1.joblib` olarak kaydeder.
- **Önemli kısımlar ve işleyiş:** `_ExtractSplitMatrix`, `_CalibrateThresholdOnValidation` -> `results/cattle_occlusion_eval.json`.
- **Modül fonksiyonları:** `_ExtractSplitMatrix`, `_CalibrateThresholdOnValidation`, `Main`
- **Önemli sabitler:** `PROJECT_ROOT`, `DEFAULT_SPLIT_PATH`, `OUTPUT_MODEL_PATH`, `OUTPUT_META_PATH`, `OUTPUT_EVAL_PATH`, `TARGET_MAX_CLEAN_FRR`

## 7. Deney, Eğitim ve Kalibrasyon Betikleri (`notebooks/` — 6 Dosya)

#### [notebooks/.gitkeep](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/.gitkeep) — `24` bayt
- **Ne işe yarar:** `notebooks/` dizinini git'te tutmak için boş işaretçi dosyası.
- **Çıktılar / önemli noktalar:** Boş yer tutucu.

#### [notebooks/calibrate_cat_thresholds.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/calibrate_cat_thresholds.py) — `20,056` bayt
- **Ne işe yarar:** D5 gerçek kedi veri setinde LBP/GLCM/LBP+GLCM/ORB E1 & E3 değerlendirmesini ve validation ORB eşik kalibrasyonunu yürütür.
- **Çıktılar / önemli noktalar:** `results/cat_d5_threshold_calibration.json` ve D5 kıyaslama tablolarını üretir.

#### [notebooks/calibrate_dog_cattle_thresholds.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/calibrate_dog_cattle_thresholds.py) — `6,900` bayt
- **Ne işe yarar:** Validation alt kümesinde köpek ve sığır ORB+RANSAC karar eşiklerini (`FAR <= %1`) kalibre eder.
- **Çıktılar / önemli noktalar:** `SafeReadBgrImage`, `species_classifier_split_seed_42.json` üzerinden test sızıntısız eşik seçimi.

#### [notebooks/calibrate_hybrid_thresholds.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/calibrate_hybrid_thresholds.py) — `15,228` bayt
- **Ne işe yarar:** Klasik Hibrit Eşleştirici (`orb_roi`, `sift_roi`, `sift_full`) ağırlık ve açık-küme eşiklerini validation'da seçip dokunulmamış testte tekil ORB ile kıyaslar.
- **Çıktılar / önemli noktalar:** `ThreadPoolExecutor` + `_TL_MATCHER` ile paralel eşleştirme -> `results/hybrid_matcher_calibration.json`.

#### [notebooks/evaluate_dog_vs_cattle_confusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/evaluate_dog_vs_cattle_confusion.py) — `19,894` bayt
- **Ne işe yarar:** Köpek ve sığır burunları arasında tür kapısı, kalite kapısı ve 1:N çapraz-tür sahte eşleşme (`CS-FMR`) karışıklık denetimini çalıştırır.
- **Çıktılar / önemli noktalar:** `CollectSubjectImages` -> `results/dog_vs_cattle_confusion_report.json`.

#### [notebooks/train_species_classifier.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/notebooks/train_species_classifier.py) — `26,074` bayt
- **Ne işe yarar:** 3 sınıflı (sığır/köpek/kedi) klasik tür doğrulayıcısını (`LinearSVC_Calibrated` vs diğerleri) ve 3 altuzaylı `PCA OOD` modelini birey-ayrık eğitim/validation/test üzerinde eğitir.
- **Çıktılar / önemli noktalar:** `ExtractSpeciesFeaturesByVersion`, `ProcessPoolExecutor` -> `models/species_classifier_v1.joblib`, `models/species_ood_v1.joblib`.

## 8. Python Otomatik Test Paketi (`tests/` — 41 Dosya, `205/205` Geçen Test)

#### [tests/__init__.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/__init__.py) — `1` satır, `0` test fonksiyonu
- **Ne doğrular:** `tests` paketi işaretleyicisi.

#### [tests/test_admin_security.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_admin_security.py) — `103` satır, `6` test fonksiyonu
- **Ne doğrular:** Root `X-Admin-Key` yetki kontrolü (anahtarsız ret / geçerli anahtar kabul), yönetici başvuru onay/ret, vatandaş ihbarı yanıtı, XSS temizleme ve denetim günlüklerini test eder.
- **Testler:** `test_admin_auth_forbidden_without_key`, `test_admin_auth_success_with_header`, `test_admin_list_and_review_manager_application`, `test_admin_reply_to_citizen_report`, `test_xss_sanitization_security`, `test_admin_audit_logs_retrieval`

#### [tests/test_api_fastapi.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_api_fastapi.py) — `177` satır, `8` test fonksiyonu
- **Ne doğrular:** `/health`, `/quality` (net, bulanık, bozuk dosya), OpenAPI şeması, çapraz-tür (sığır modunda köpek) ve cansız nesne nötr reddini doğrular.
- **Testler:** `test_health_check_endpoint`, `test_quality_check_endpoint_stub_call`, `test_quality_check_endpoint_with_sharp_image`, `test_quality_check_endpoint_with_blurry_image`, `test_quality_check_endpoint_with_corrupted_file`, `test_openapi_schema_generated`, `test_quality_endpoint_rejects_cross_species_dog_in_cattle`, `test_quality_endpoint_rejects_inanimate_object_in_stray_mode_neutrally`

#### [tests/test_api_invitations.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_api_invitations.py) — `193` satır, `9` test fonksiyonu
- **Ne doğrular:** Kullanıcı arama (ID/isim/tümü), ekip daveti gönderme, gelen/giden kutusu, kabul/ret ve iptal akışlarını test eder.
- **Testler:** `test_search_users_all`, `test_search_users_by_id`, `test_search_users_by_name`, `test_send_invitation_success`, `test_get_sent_invitations`, `test_get_inbox_invitations`, `test_respond_invitation_accept`, `test_respond_invitation_reject`, `test_cancel_invitation`

#### [tests/test_api_map.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_api_map.py) — `806` satır, `14` test fonksiyonu
- **Ne doğrular:** Harita noktası CRUD, filtreleme, ters geokodlama, `10 km` belediye öncelikli kurum önerisi, özel/çoklu kurum görünürlüğü, bireysel kurum ekleme engeli, `12 saat–1 ay` süre sınırı, `map_visible` izolasyonu, çoklu etiket ve fotoğraf yüklemeyi test eder.
- **Testler:** `test_get_map_focus_points_success`, `test_get_map_focus_points_filtered`, `test_reverse_geocode_kadikoy`, `test_reverse_geocode_cankaya`, `test_add_map_point_success`, `test_nearby_institutions_municipality_priority`, `test_private_institution_point_visibility_and_multi_filter`, `test_individual_cannot_add_institution_but_corporate_can_reply`, `test_nearby_institutions_strict_10km_filter`, `test_multi_institution_private_report_and_anti_spoofing`, `test_map_point_duration_bounds_and_expiration`, `test_municipal_report_multi_institution_validation`, `test_corporate_map_visibility_toggle_and_isolation`, `test_map_report_multi_tags_and_image_upload`

#### [tests/test_api_profile_and_support.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_api_profile_and_support.py) — `264` satır, `9` test fonksiyonu
- **Ne doğrular:** Profil/tesis güncelleme, iletişim, tesis operasyonları, şifre değiştirme, bildirim tercihleri, SSS, destek talebi ve rapor dışa aktarmayı doğrular.
- **Testler:** `test_get_and_update_user_profile`, `test_get_and_update_facility_info`, `test_update_facility_contact`, `test_get_facility_operations`, `test_change_password_success_and_validation`, `test_notification_preferences`, `test_get_faqs`, `test_create_and_get_support_ticket`, `test_export_report`

#### [tests/test_audit_records.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_audit_records.py) — `195` satır, `5` test fonksiyonu
- **Ne doğrular:** Kayıtta otomatik denetim izi, hayvan silme/güncelleme CRUD ve FastAPI `/animals` + `/audit-logs` uç noktalarını test eder.
- **Testler:** `test_audit_log_on_register`, `test_delete_animal_success_and_audit`, `test_delete_nonexistent_animal`, `test_update_animal_id_and_metadata`, `test_api_records_endpoints_crud_flow`

#### [tests/test_auth_supabase.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_auth_supabase.py) — `102` satır, `6` test fonksiyonu
- **Ne doğrular:** `/auth/status`, `SupabaseClient` başlatma, kayıt/giriş validasyon hataları, ön-tohumlu giriş ve yerel kayıt-giriş akışını doğrular.
- **Testler:** `test_auth_status_endpoint`, `test_supabase_client_initialization`, `test_auth_register_validation_error`, `test_auth_login_validation_error`, `test_auth_preseeded_user_login`, `test_auth_user_registration_and_login_flow`

#### [tests/test_cli.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_cli.py) — `59` satır, `2` test fonksiyonu
- **Ne doğrular:** `main.py` CLI ayrıştırıcısı ve `--help` çalışabilirliğini test eder.
- **Testler:** `test_cli_parser_help`, `test_cli_execution_help_screen`

#### [tests/test_data_pipeline.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_data_pipeline.py) — `119` satır, `1` test fonksiyonu
- **Ne doğrular:** Sentetik görsellerle `DatasetConverter` ve `DatasetSplitter` boru hattını test eder.
- **Testler:** `test_dataset_converter_and_splitter_pipeline`

#### [tests/test_database.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_database.py) — `61` satır, `2` test fonksiyonu
- **Ne doğrular:** `DatabaseManager` temel CRUD ve 2B anahtar nokta tanımlayıcı saklama/okuma işlemlerini test eder.
- **Testler:** `test_database_manager_crud`, `test_database_2d_descriptors`

#### [tests/test_e2_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_e2_evaluation.py) — `99` satır, `4` test fonksiyonu
- **Ne doğrular:** E2 eşik transferi, öznitelik arama, Markdown biçimlendirme ve sentetik bölme değerlendirmesini test eder.
- **Testler:** `test_evaluate_threshold_transfer_metrics`, `test_find_feature_in_store`, `test_format_dataframe_to_markdown`, `test_evaluate_vector_method_on_synthetic_split`

#### [tests/test_e3_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_e3_evaluation.py) — `63` satır, `2` test fonksiyonu
- **Ne doğrular:** E3 açık-küme öznitelik bulma ve sentetik bölme metriklerini test eder.
- **Testler:** `test_find_feature_vector_variants`, `test_evaluate_open_set_on_synthetic_split`

#### [tests/test_enrollment.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_enrollment.py) — `255` satır, `8` test fonksiyonu
- **Ne doğrular:** Çoklu kare kayıt varsayılanları, düşük kalite reddi, karışık kabul/ret, `/register` uç noktası, tam/yeniden sıkıştırılmış yinelenen görsel engeli ve gerçek üçlülerde yanlış yineleme olmadığını doğrular.
- **Testler:** `test_enrollment_manager_defaults`, `test_multi_shot_successful_enrollment`, `test_rejection_of_low_quality_shots_insufficient_total`, `test_enrollment_with_rejected_and_accepted_mixed_reaching_threshold`, `test_api_fastapi_register_endpoint`, `test_duplicate_exact_image_rejected_in_enrollment`, `test_duplicate_recompressed_jpeg_rejected_in_enrollment`, `test_real_cattle_and_dog_triplets_not_flagged_duplicate`

#### [tests/test_enrollment_consistency.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_enrollment_consistency.py) — `397` satır, `12` test fonksiyonu
- **Ne doğrular:** Bağlı bileşen ve `connected_with_floor` kırılgan zincir reddi, gerçek sığır/kedi/köpek üçlüleri, v2 köpek canlı regresyon fixture'ları (`dog_TR_22924`, `dog_TR_88645`), v2 kedi karışık üçlü reddi ve canlı FastAPI `POST /register` reddini (`registered=0`, fotoğraf yazılmaması) doğrular (`14` test).
- **Testler:** `test_connected_component_graph_logic`, `test_cattle_same_animal_triplet_accepted`, `test_cattle_mixed_2_plus_1_rejected_with_outlier_message`, `test_cattle_all_three_different_rejected`, `test_cattle_four_shots_filters_outlier_and_enrolls_cluster`, `test_cat_consistency_accepts_same_and_rejects_mixed`, `test_dog_consistency_config_loaded_and_evaluates_real_shots`, `test_api_register_rejects_mixed_cattle_without_persisting_photos`, `test_connected_with_floor_rejects_fragile_chain`, `test_v2_dog_rejects_live_failure_fixtures`, `test_v2_cat_config_and_mixed_triplet_rejection`, `test_api_register_rejects_live_dog_regression_fixtures`

#### [tests/test_error_analysis.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_error_analysis.py) — `77` satır, `3` test fonksiyonu
- **Ne doğrular:** Bulanıklık ve parlama kök neden teşhisi ile sentetik yanlış sınıflandırma tespitini test eder.
- **Testler:** `test_diagnose_failure_reason_blur`, `test_diagnose_failure_reason_specular_highlight`, `test_identify_misclassifications_synthetic`

#### [tests/test_evaluation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_evaluation.py) — `77` satır, `4` test fonksiyonu
- **Ne doğrular:** `BiometricEvaluator` tam/kusurlu tahminler, tuple normalizasyonu ve `ResultVisualizer` çıktılarını doğrular.
- **Testler:** `test_evaluator_perfect_predictions`, `test_evaluator_imperfect_predictions`, `test_evaluator_tuple_predictions_normalization`, `test_result_visualizer_outputs`

#### [tests/test_evaluation_biometrics.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_evaluation_biometrics.py) — `68` satır, `4` test fonksiyonu
- **Ne doğrular:** Doğrulama metrikleri, simetrik dağılımlarda EER, `d'` ve sözleşme fonksiyonunu test eder.
- **Testler:** `test_calculate_verification_metrics_perfect_separation`, `test_calculate_eer_symmetric_distributions`, `test_calculate_decidability_index`, `test_evaluate_verification_contract_function`

#### [tests/test_facility_location_approval.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_facility_location_approval.py) — `248` satır, `2` test fonksiyonu
- **Ne doğrular:** İlk kurumsal kayıtta konumun Root onayıyla tesise işlenmesini ve sonraki konum değişikliklerinin Root onayı kilidine tabi olduğunu doğrular.
- **Testler:** `test_corporate_initial_registration_location_seeds_facility_on_root_approval`, `test_post_registration_location_change_requires_root_approval`

#### [tests/test_features.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_features.py) — `98` satır, `4` test fonksiyonu
- **Ne doğrular:** LBP, GLCM, anahtar nokta çıkarıcılar ve birleşik `extract_features()` sözleşmesini doğrular.
- **Testler:** `test_lbp_extractor`, `test_glcm_extractor`, `test_keypoint_extractor`, `test_unified_extract_features`

#### [tests/test_hybrid_matcher.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_hybrid_matcher.py) — `108` satır, `2` test fonksiyonu
- **Ne doğrular:** Kompakt SIFT `zlib` paketleme/açma kayıpsız dönüşümünü, hibrit DB saklamayı ve eski ORB-only kayıt geriye dönük uyumluluğunu test eder.
- **Testler:** `test_compact_sift_pack_unpack_roundtrip`, `test_hybrid_db_storage_matching_and_legacy_fallback`

#### [tests/test_individual_reports_and_ids.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_individual_reports_and_ids.py) — `230` satır, `4` test fonksiyonu
- **Ne doğrular:** Sadece rakamlardan oluşan kullanıcı ID üretimini, takip edilen hayvan güncellemesinde profil bildirimini, `5 km` yakın kayıtlı hayvanları ve toplu takip/bırakmayı test eder.
- **Testler:** `test_registered_user_receives_numeric_only_id`, `test_follow_animal_update_triggers_profile_notification`, `test_nearby_registered_animals_within_5km`, `test_bulk_follow_and_unfollow_animals`

#### [tests/test_matching.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_matching.py) — `70` satır, `3` test fonksiyonu
- **Ne doğrular:** Mesafe metrikleri, `MatchingEngine.Identify` ve boş veritabanı davranışını test eder.
- **Testler:** `test_distance_metrics`, `test_matching_engine_identify`, `test_matching_empty_database`

#### [tests/test_muzzle_occlusion.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_muzzle_occlusion.py) — `144` satır, `6` test fonksiyonu
- **Ne doğrular:** Temiz sığır kabulü, saman/çamur örtülü sığır reddi, sığır dışı türlerin atlanması, `/quality` API reddi ve `189-D` öznitelik vektörü şekil/sonluluk kontrolünü doğrular.
- **Testler:** `test_clean_cattle_muzzle_passes_occlusion_gate`, `test_straw_covered_cattle_muzzle_is_rejected`, `test_mud_covered_cattle_muzzle_is_rejected`, `test_occlusion_gate_skips_non_cattle_species`, `test_quality_api_rejects_straw_covered_cattle`, `test_occlusion_feature_vector_shape_and_finite`

#### [tests/test_open_set.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_open_set.py) — `246` satır, `8` test fonksiyonu
- **Ne doğrular:** Açık-küme bilinen kabul/bilinmeyen ret, ROC/DET eğrileri, grafik çizimi ve `POST /identify` sözleşmesini doğrular.
- **Testler:** `test_matching_engine_open_set_accept_known`, `test_matching_engine_open_set_reject_unknown`, `test_matching_engine_open_set_empty_db`, `test_evaluator_roc_and_det_curves`, `test_evaluator_open_set_metrics`, `test_evaluate_open_set_contract_function`, `test_visualizer_open_set_plots`, `test_fastapi_identify_endpoint_contract`

#### [tests/test_p0_persistence.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_p0_persistence.py) — `265` satır, `5` test fonksiyonu
- **Ne doğrular:** Sunucu yeniden başlatma sonrasında AdminStore, davetiye, destek, harita ve profil/tesis verilerinin SQLite'ta kalıcılığını ve sahte/rastgele veri olmadığını doğrular.
- **Testler:** `test_admin_store_sqlite_persistence`, `test_invitation_support_map_sqlite_persistence`, `test_profile_facility_and_report_summary_sqlite`, `test_stray_hierarchical_search_no_fake_random_matches`, `test_export_report_uses_real_db_records`

#### [tests/test_p0_security_fixes.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_p0_security_fixes.py) — `94` satır, `3` test fonksiyonu
- **Ne doğrular:** Rastgele tuzlu PBKDF2 özetleme + eski hash yükseltme, imzalı tokenlar, sabit admin token temizliği ve yeni hesaplarda `Yeşil Vadi` sızıntısı olmadığını test eder.
- **Testler:** `test_pbkdf2_random_salt_and_legacy_rehash`, `test_signed_tokens_and_hardcoded_admin_token_removal`, `test_new_facility_and_profile_never_leak_yesil_vadi`

#### [tests/test_p1_performance.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_p1_performance.py) — `137` satır, `4` test fonksiyonu
- **Ne doğrular:** Tür galeri önbellek isabeti/yazmada geçersiz kılma, demo seed bayrağı izolasyonu, upload `413` sınırı ve thread-local singleton yeniden kullanımını doğrular.
- **Testler:** `test_species_gallery_cache_hit_and_write_invalidation`, `test_demo_seed_flag_and_facility_operations_isolation`, `test_upload_size_limit_returns_413`, `test_worker_thread_local_singletons_reuse_instances`

#### [tests/test_p2_hardening.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_p2_hardening.py) — `46` satır, `2` test fonksiyonu
- **Ne doğrular:** SQLite performans indekslerinin oluşturulduğunu ve `SupabaseClient.Close()` ile bağlantı havuzunun kapandığını test eder.
- **Testler:** `test_sqlite_performance_indexes_created`, `test_supabase_client_close_releases_pool`

#### [tests/test_pipeline_cattle.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_pipeline_cattle.py) — `124` satır, `1` test fonksiyonu
- **Ne doğrular:** Sığır için uçtan uca dikey boru hattı (ön işleme → segmentasyon → öznitelik → kayıt → tanıma) testi.
- **Testler:** `test_cattle_end_to_end_vertical_slice`

#### [tests/test_pipeline_multi_species.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_pipeline_multi_species.py) — `126` satır, `1` test fonksiyonu
- **Ne doğrular:** Gerçek sığır, köpek ve kedi çiftleriyle çoklu-tür boru hattı entegrasyon testi.
- **Testler:** `test_multi_species_pipeline_integration`

#### [tests/test_preprocessing.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_preprocessing.py) — `137` satır, `8` test fonksiyonu
- **Ne doğrular:** Temel ön işleme, gri girdi, geçersiz girdi, determinizm, hedef boyut, YAML yükleme ve yerel parlama bastırma / büyük parlak alanı koruma testleri.
- **Testler:** `test_preprocessor_basic_flow`, `test_preprocessor_grayscale_input`, `test_preprocessor_invalid_input`, `test_preprocessor_determinism`, `test_preprocessor_with_target_dimensions`, `test_preprocessor_from_config_file`, `test_preprocessor_suppresses_localized_specular_glare`, `test_preprocessor_preserves_large_bright_regions`

#### [tests/test_public_profile_photos_and_linked_map.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_public_profile_photos_and_linked_map.py) — `155` satır, `3` test fonksiyonu
- **Ne doğrular:** Sayısal kullanıcı ID migrasyonu, 3 pasaport fotoğrafı saklama + path-traversal koruması, kamusal hayvan profili ve harita ihbarına hayvan bağlama akışını test eder.
- **Testler:** `test_ensure_numeric_user_ids_migration`, `test_animal_photo_storage_and_path_traversal_guard`, `test_public_profile_and_map_linked_animal_flow`

#### [tests/test_quality_gate.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_quality_gate.py) — `155` satır, `7` test fonksiyonu
- **Ne doğrular:** Net/bulanık/karanlık/parlak/düşük çözünürlük/en-boy kontrolleri, `check_quality()` sözleşmesi, sığır modunda gerçek köpek reddi ve cansız nesne nötr reddini doğrular.
- **Testler:** `test_quality_gate_sharp_image_passes`, `test_quality_gate_blurred_image_rejection`, `test_quality_gate_dark_and_bright_rejection`, `test_quality_gate_resolution_and_aspect_ratio`, `test_check_quality_contract_function`, `test_quality_gate_rejects_real_dog_in_cattle_mode`, `test_quality_gate_rejects_inanimate_object_without_false_cattle_claim`

#### [tests/test_repository_manager.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_repository_manager.py) — `209` satır, `5` test fonksiyonu
- **Ne doğrular:** Özel ahır deposu erişim kodu üretme/katılma/yenileme, ortak sokak deposu yakınlık sıralaması ve web depo uç noktalarını test eder.
- **Testler:** `test_private_barn_creation_and_access_code`, `test_worker_join_repository_with_code`, `test_regenerate_barn_access_code`, `test_public_stray_repositories_proximity_sorting`, `test_api_repository_endpoints_flow`

#### [tests/test_segmentation.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_segmentation.py) — `91` satır, `5` test fonksiyonu
- **Ne doğrular:** Sığır, köpek, kedi (gerçek D5 görseli dahil) segmentasyon sınıfları ve `SegmentationRouter` sözleşmesini doğrular.
- **Testler:** `test_cattle_segmenter`, `test_dog_segmenter`, `test_cat_segmenter`, `test_segmentation_router_and_interface`, `test_cat_segmenter_on_real_d5_image`

#### [tests/test_species_validator.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_species_validator.py) — `234` satır, `9` test fonksiyonu
- **Ne doğrular:** Sığır/köpek/kedi tür ayrımı, çapraz-tür ret, gerçek test bölmesi izolasyonu ve cansız nesnelerin karşı tür ithamı olmadan nötr reddini doğrular.
- **Testler:** `test_cattle_muzzle_anatomy_detection`, `test_dog_muzzle_anatomy_detection`, `test_cross_species_rejection_cattle_in_dog_category`, `test_cross_species_rejection_dog_in_cattle_category`, `test_matching_category_passes`, `test_cross_species_rejection_cattle_in_cat_category`, `test_cross_species_rejection_dog_in_cat_category`, `test_real_test_split_cattle_dog_cat_isolation`, `test_inanimate_objects_rejected_neutrally_without_false_species_claim`

#### [tests/test_stray_hierarchy.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_stray_hierarchy.py) — `138` satır, `5` test fonksiyonu
- **Ne doğrular:** Coğrafi hiyerarşi bütünlüğü, `/geo-hierarchy`, kademeli sokak araması, belediye bildirimi ve yönetici başvuru onay akışını test eder.
- **Testler:** `test_geo_hierarchy_data_completeness`, `test_geo_hierarchy_endpoint`, `test_hierarchical_search_endpoint_flow`, `test_municipal_report_submission_and_listing`, `test_manager_application_and_approval_flow`

#### [tests/test_utils.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_utils.py) — `92` satır, `5` test fonksiyonu
- **Ne doğrular:** Konfigürasyon sabitleri, tür doğrulama, görsel I/O, Laplacian netliği ve çözünürlük reddini doğrular.
- **Testler:** `test_config_constants`, `test_species_validation`, `test_image_save_and_read`, `test_laplacian_variance_and_quality`, `test_image_resolution_rejection`

#### [tests/test_verification.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_verification.py) — `155` satır, `6` test fonksiyonu
- **Ne doğrular:** `1:1` doğru eşleşme, yabancı reddi, olmayan hayvan, açık-küme ret, çoklu kare şablon ve `POST /verify` API sözleşmesini doğrular.
- **Testler:** `test_verification_genuine_match`, `test_verification_impostor_rejection`, `test_verification_nonexistent_animal`, `test_open_set_rejection`, `test_verification_multi_shot_template_matching`, `test_api_fastapi_verify_endpoint`

#### [tests/test_web_app.py](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/tests/test_web_app.py) — `351` satır, `6` test fonksiyonu
- **Ne doğrular:** Flask web paneli (`:5000`) ana sayfa, kalite, kayıt/tanıma + pasaport, çapraz-tür ret ve sokak hayvanı coğrafi harita uç noktalarını doğrular.
- **Testler:** `test_index_route`, `test_api_quality_check`, `test_api_register_and_identify_with_passport`, `test_cross_species_rejection_in_endpoints`, `test_cross_species_rejection_cattle_in_stray_endpoints`, `test_stray_animal_geolocation_and_territory_mapping`

## 9. Android Mobil İstemci (`mobile/` — Gradle/XML + 61 Ana `.kt` + 15 Test `.kt`)

### 9.1 Derleme, Manifest ve Kaynak Dosyaları

| Dosya / Dizin | Boyut / Adet | Açıklama |
| --- | ---: | --- |
| [mobile/.gitignore](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/.gitignore) | `120` bayt | Android/Gradle derleme ve yerel IDE çıktılarını dışlar. |
| [mobile/build.gradle.kts](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/build.gradle.kts) | `219` bayt | Üst seviye Gradle eklenti bildirimleri (`android.application`, `kotlin.android`). |
| [mobile/gradle.properties](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/gradle.properties) | `201` bayt | JVM bellek ve AndroidX ayarları. |
| [mobile/gradlew](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/gradlew) | `8,714` bayt | Unix Gradle wrapper çalıştırıcısı. |
| [mobile/gradlew.bat](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/gradlew.bat) | `2,848` bayt | Windows Gradle wrapper çalıştırıcısı. |
| [mobile/local.properties](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/local.properties) | `242` bayt | Yerel makine Android SDK yolu (`git`'e eklenmez). |
| [mobile/settings.gradle.kts](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/settings.gradle.kts) | `529` bayt | Depo kaynakları (`google()`, `mavenCentral()`) ve `:app` modül tanımı (`rootProject.name = ZooID`). |
| [mobile/app/build.gradle.kts](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/build.gradle.kts) | `2,534` bayt | Uygulama modülü derleme yapılandırması: `compileSdk=34`, `minSdk=26`, `targetSdk=34`, debug suffix `.debug`, Compose (`1.5.14`), CameraX (`1.3.3`), DataStore (`1.1.1`), `osmdroid` (`6.1.20`), JUnit (`4.13.2`). |
| [mobile/app/proguard-rules.pro](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/proguard-rules.pro) | `517` bayt | Release sürüm küçültme/gizleme (R8/ProGuard) koruma kuralları. |
| [mobile/app/src/main/AndroidManifest.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/AndroidManifest.xml) | `1,946` bayt | Kamera, internet, ağ durumu ve hassas/kaba konum izinleri; Google Maps `<queries>` paket/URI izinleri; `ZooIdApplication` ve dikey sabitlenmiş `MainActivity` tanımı. |
| [mobile/app/src/main/res/values/strings.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/values/strings.xml) | `327` bayt | Uygulama adı (`ZooID (MABIS)`) ve temel Türkçe ekran dizgeleri. |
| [mobile/app/src/main/res/values/themes.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/values/themes.xml) | `341` bayt | `Theme.ZooID` (`NoActionBar`), koyu pencere/durum/gezinme çubuğu renkleri. |
| [mobile/app/src/main/res/xml/network_security_config.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/xml/network_security_config.xml) | `778` bayt | Genel bağlantılarda HTTPS zorunlu (`cleartextTrafficPermitted=false`); yalnızca yerel geliştirme adreslerinde (`127.0.0.1`, `localhost`, `10.0.2.2` ve kayıtlı yerel LAN IP'leri) HTTP izni verir. |
| [mobile/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml) | `273` bayt | Android 8+ uyarlanabilir başlatıcı ikonu tanımı. |
| [mobile/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml) | `273` bayt | Android 8+ yuvarlak uyarlanabilir başlatıcı ikonu tanımı. |
| [mobile/gradle/wrapper/gradle-wrapper.jar](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/gradle/wrapper/gradle-wrapper.jar) | `43,453` bayt | Gradle wrapper yürütülebilir JAR dosyası. |
| [mobile/gradle/wrapper/gradle-wrapper.properties](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/gradle/wrapper/gradle-wrapper.properties) | `250` bayt | Sabitlenmiş Gradle sürüm dağıtım adresi. |
| mobile/app/src/main/res/drawable/ | `95` dosya | `95` adet vektör simge ve görsel kaynak (`ic_default_faceless_avatar.xml`, `ic_mabis_*.xml`, `ic_ui_*.xml` ve başlatıcı arka/ön planları). |

### 9.2 Ana Uygulama Kotlin Kaynakları (`mobile/app/src/main/java/` — 61 `.kt`)

#### Paket Grubu: `app/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/MainActivity.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/MainActivity.kt) — `79` satır (`2,748` bayt)
- **Paket:** `com.zooid.app`
- **Ne işe yarar:** Tekil `Activity` giriş noktası. Uygulamanın arka plana geçişini (`onStop`/`onResume`) izleyerek `ExternalActivityTracker` ile galeri/harita dış yönlendirmelerini gerçek çıkıştan ayırır ve `keepSessionOnExit` ayarına göre oturum temizliğini tetikler.
- **Tipler:** `object ExternalActivityTracker`, `class MainActivity`
- **Önemli fonksiyonlar / testler:** `getPrefsRepository`, `onCreate`, `onResume`, `onStop`

#### [mobile/app/src/main/java/com/zooid/app/ZooIdApplication.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ZooIdApplication.kt) — `23` satır (`622` bayt)
- **Paket:** `com.zooid.app`
- **Ne işe yarar:** Android `Application` sınıfı. Uygulama seviyesinde başlatma kancasını sağlar.
- **Tipler:** `class ZooIdApplication`
- **Önemli fonksiyonlar / testler:** `onCreate`

#### Paket Grubu: `app/data/api/` (`3` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/api/JsonCodec.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/JsonCodec.kt) — `320` satır (`12,261` bayt)
- **Paket:** `com.zooid.app.data.api`
- **Ne işe yarar:** Android SDK veya harici kütüphane gerektirmeyen (JVM birim testlerinde de çalışan) güvenli JSON serileştirici ve özyinelemeli ayrıştırıcı (`JsonTokenReader`).
- **Tipler:** `object JsonCodec`, `class JsonTokenReader`
- **Önemli fonksiyonlar / testler:** `BuildObject`, `SerializeValue`, `AppendSerialized`, `AppendEscapedString`, `ParseValue`, `ParseObject`
- **Sabitler:** `CONTROL_CHAR_THRESHOLD`, `UNICODE_HEX_LENGTH`

#### [mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiClient.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiClient.kt) — `1623` satır (`67,705` bayt)
- **Paket:** `com.zooid.app.data.api`
- **Ne işe yarar:** FastAPI arka ucuna (`DEFAULT_BASE_URL = http://127.0.0.1:8000` + aday LAN/emülatör önbelleği) `HttpURLConnection` ile konuşan merkezi REST istemcisi (`1.623` satır). Bearer JWT, `X-Admin-Key`, multipart görsel yükleme (`Identify`, `Verify`, `Register`, `CheckQuality`), giriş/kayıt, harita, takip, profil ve admin çağrılarını içerir.
- **Tipler:** `class ZooIdApiClient`
- **Önemli fonksiyonlar / testler:** `GetOrderedCandidateBases`, `BuildAuthHeaders`, `BuildAdminHeaders`, `EncodeParam`, `Identify`, `Verify`, `Register`, `CheckQuality`, `ExecuteMultipartPost`, `SignUp`, `HierarchicalStraySearch`, `SubmitMunicipalReport`, `SignIn`, `GetAdminStats`, `GetManagerApplications`, `ReviewManagerApplication`, `GetAdminCitizenReports`, `ReplyCitizenReport`, `GetAdminAuditLogs`, `GetMapFocusPoints`, `GetNearbyInstitutions`, `GetReverseGeocode`, `AddMapFocusPoint`, `GetAnimalPublicProfile`, `UploadAnimalPassportPhotos`, `UploadMapPointImage`, `ResolveMediaUrl`, `UpdateAnimalMetadata`, `SearchUsers`, `SendInvitation`, `GetSentInvitations`, `GetInboxInvitations`, `RespondToInvitation`, `CancelInvitation`, `GetUserProfile`, `UpdateUserProfile`, `GetFacilityInfo`, `UpdateFacilityInfo`, `UpdateFacilityMapVisibility`, `RequestFacilityLocationChange`, `GetAdminLocationChangeRequests`, `ReviewAdminLocationChangeRequest`, `UpdateFacilityContact`, `GetFacilityOperations`, `ChangePassword`, `GetNotificationPreferences`, `UpdateNotificationPreferences`, `GetFaqs`, `CreateSupportTicket`, `ExportReport`, `FollowAnimal`, `UnfollowAnimal`, `GetFollowedAnimals`, `BulkFollowAnimals`, `GetUserNotifications`, `MarkNotificationRead`, `MarkAllNotificationsRead`, `GetMyMapPoints`, `GetMapPointReplies`, `AddMapPointReply`, `GetNearbyAnimals`, `ParseResult`, `ReadHttpResponse`, `ExecuteJsonPost`, `ExecuteGetWithHeaders`, `ExecuteDeleteWithHeaders`, `ExecuteMethodWithoutBody`, `ExecuteJsonPostWithHeaders`, `ExecuteJsonPutWithHeaders`, `ExecuteJsonRequestWithHeaders`
- **Sabitler:** `DEFAULT_BASE_URL`, `DEFAULT_TIMEOUT_MS`, `AUTH_READ_TIMEOUT_MS`, `CANDIDATE_CONNECT_TIMEOUT_MS`, `LINE_FEED`, `BUFFER_SIZE`, `HTTP_OK_START`, `HTTP_OK_END`

#### [mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiModels.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/api/ZooIdApiModels.kt) — `2061` satır (`76,261` bayt)
- **Paket:** `com.zooid.app.data.api`
- **Ne işe yarar:** Ağ sonuç sarmalayıcısı (`NetworkResult`: `Success`/`Error`/`Failure`), `SimpleJsonParser` ve tüm API istek/yanıt veri sınıflarını barındırır (`2.061` satır).
- **Tipler:** `interface NetworkResult`, `class Success`, `class Error`, `class Failure`, `class SimpleJsonParser`, `class ApiIdentifyResponse`, `class ApiVerifyResponse`, `class ApiRegisterResponse`, `class ApiQualityResponse`, `class ApiAuthResponse`, `class ApiSearchStepDetail`, `class ApiHierarchicalSearchResponse`, `class ApiMunicipalReportRequest`, `class ApiMunicipalReportResponse`, `class ApiAdminStatsResponse`, `class ApiFacilityLocationChangeRequest`, `class ApiFacilityLocationChangeRequestsResponse`, `class ApiFacilityLocationChangeSubmitResponse`, `class ApiFacilityLocationChangeReviewResponse`, `class ApiManagerApplicationItem`, `class ApiManagerApplicationsListResponse`, `class ApiManagerReviewRequest`, `class ApiManagerReviewResponse`, `class ApiAdminReplyItem`, `class ApiAdminCitizenReportItem`, `class ApiAdminCitizenReportsListResponse`, `class ApiMunicipalReportReplyRequest`, `class ApiMunicipalReportReplyResponse`, `class ApiAuditLogItem`, `class ApiAuditLogsResponse`, `class ApiLinkedAnimalSnapshot`, `class ApiAnimalPublicProfile`, `class ApiAnimalPhotosUploadResponse`, `class ApiMapFocusPoint`, `class ApiNearbyInstitutionItem`, `class ApiNearbyInstitutionsResponse`, `class ApiMapFocusPointsResponse`, `class ApiReverseGeocodeResponse`, `class ApiUserSearchResult`, `class ApiUserSearchResponse`, `class ApiInvitationItem`, `class ApiSendInvitationResponse`, `class ApiInvitationsListResponse`, `class ApiRespondInvitationResponse`, `class ApiUserProfileResponse`, `class ApiFacilityInfoResponse`, `class ApiFacilityOperationItem`, `class ApiFacilityOperationsResponse`, `class ApiChangePasswordResponse`, `class ApiNotificationPreferencesResponse`, `class ApiFaqItem`, `class ApiFaqListResponse`, `class ApiSupportTicketItem`, `class ApiSupportTicketResponse`, `class ApiReportExportResponse`, `class ApiFollowActionResponse`, `class ApiFollowedAnimalItem`, `class ApiFollowedAnimalsResponse`, `class ApiBulkFollowAnimalItem`, `class ApiBulkFollowAnimalsResponse`, `class ApiUserNotificationItem`, `class ApiUserNotificationsResponse`, `class ApiMapPointReplyItem`, `class ApiMapPointRepliesResponse`, `class ApiMyMapPointItem`, `class ApiMyMapPointsResponse`, `class ApiNearbyAnimalItem`, `class ApiNearbyAnimalsResponse`
- **Önemli fonksiyonlar / testler:** `GetStringOrNull`, `GetString`, `GetDouble`, `GetDoubleOrNull`, `GetInt`, `GetBoolean`, `GetStringList`, `GetChildParser`, `GetChildParserList`, `GetJsonObject`, `GetJsonArrayObjects`, `ToJson`, `ToJson`, `ToJson`, `ToMap`

#### Paket Grubu: `app/data/image/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/image/ImageDuplicateDetector.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/image/ImageDuplicateDetector.kt) — `270` satır (`10,420` bayt)
- **Paket:** `com.zooid.app.data.image`
- **Ne işe yarar:** Çoklu kare kayıtta aynı fotoğrafın iki kez eklenmesini cihaz üzerinde engelleyen algısal parmak izi (`SHA-256 + 256-bit dHash + 64×64 gri MAE`).
- **Tipler:** `class ImageFingerprint`, `object ImageDuplicateDetector`
- **Önemli fonksiyonlar / testler:** `equals`, `hashCode`, `ComputeFingerprintFromFile`, `ComputeFingerprintFromGrayMatrix`, `IsDuplicateOfAny`, `IsDuplicatePair`, `ComputeFileSha256`, `DecodeSmallBitmapForFingerprint`, `ComputeFingerprintFromBitmap`, `ResizeGrayNearestOrArea`
- **Sabitler:** `DHASH_SIDE_WIDTH`, `DHASH_SIDE_HEIGHT`, `THUMB_SIDE_PX`, `MAX_HAMMING_DISTANCE`, `MAX_PIXEL_MAE`, `DUPLICATE_MESSAGE`

#### [mobile/app/src/main/java/com/zooid/app/data/image/ImageProcessingHelpers.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/image/ImageProcessingHelpers.kt) — `334` satır (`12,597` bayt)
- **Paket:** `com.zooid.app.data.image`
- **Ne işe yarar:** EXIF yön düzeltme, bellek güvenli `inSampleSize` alt-örnekleme ve yükleme öncesi `1024px` JPEG `%85` sıkıştırma yardımcıları + `RememberScaledImageBitmap`.
- **Tipler:** `class CompressedUploadFile`, `object ImageProcessingHelpers`
- **`@Composable` bileşenler:** `RememberScaledImageBitmap`
- **Önemli fonksiyonlar / testler:** `CalculateInSampleSize`, `CompressImageForUpload`, `LoadSampledBitmap`, `LoadSampledBitmapFromUri`, `SaveCompressedUriToFile`, `SaveScaledBitmapToFile`, `ReadExifRotationDegrees`, `DecodeScaledAndOrientedBitmap`
- **Sabitler:** `DEFAULT_UPLOAD_MAX_DIMENSION_PX`, `DEFAULT_UPLOAD_JPEG_QUALITY`, `DEFAULT_UI_MAX_DIMENSION_PX`, `SKIP_REENCODE_MAX_BYTES`, `MIN_SAMPLE_SIZE`, `SAMPLE_SCALE_STEP`

#### Paket Grubu: `app/data/location/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/location/CurrentLocationProvider.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/location/CurrentLocationProvider.kt) — `396` satır (`16,435` bayt)
- **Paket:** `com.zooid.app.data.location`
- **Ne işe yarar:** GPS/Ağ konum izni, sağlayıcı durumu ve tek seferlik yüksek doğruluklu koordinat/serbest adres çözümleme sağlayıcısı.
- **Tipler:** `class LocationDetectionResult`, `class Success`, `class PermissionNeeded`, `class ProviderDisabled`, `class Error`, `class RawLocationResult`, `class Success`, `class PermissionNeeded`, `class ProviderDisabled`, `class Error`, `class CurrentLocationProvider`, `class FreeformAddress`
- **Önemli fonksiyonlar / testler:** `HasLocationPermission`, `IsLocationEnabled`, `DetectCurrentLocation`, `DetectRawCoordinates`, `ResolveFreeformAddress`, `RequestSingleLocationUpdate`, `ResolveCoordinatesToGeoLocation`
- **Sabitler:** `LOCATION_TIMEOUT_MS`, `MAX_ACCURACY_METERS`

#### [mobile/app/src/main/java/com/zooid/app/data/location/NominatimGeocodingService.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/location/NominatimGeocodingService.kt) — `238` satır (`9,680` bayt)
- **Paket:** `com.zooid.app.data.location`
- **Ne işe yarar:** API anahtarı gerektirmeyen OpenStreetMap Nominatim yer arama, ters geokodlama (koordinat → adres) ve Haversine mesafe biçimlendirme servisi.
- **Tipler:** `class MapPlaceSearchResult`, `object NominatimGeocodingService`
- **Önemli fonksiyonlar / testler:** `SearchPlaces`, `ReverseGeocode`, `CalculateHaversineDistanceKm`, `FormatDistanceLabel`, `ParseCoordinatePair`, `ExtractFirstNonBlank`, `ExecuteGetRequest`
- **Sabitler:** `USER_AGENT`, `CONNECT_TIMEOUT_MS`, `READ_TIMEOUT_MS`

#### Paket Grubu: `app/data/model/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/model/AnimalRecord.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/model/AnimalRecord.kt) — `280` satır (`10,534` bayt)
- **Paket:** `com.zooid.app.data.model`
- **Ne işe yarar:** Hayvan pasaportu çekirdek veri modeli (`AnimalRecord`) ve alt kayıtları (`AnimalTreatmentEntry`, `AnimalVaccineEntry`, `AnimalDocumentEntry`, `AnimalHistoryEntry`), mock veriden arındırılmış varsayılanlar ve metadata dönüşümleri.
- **Tipler:** `class AnimalTreatmentEntry`, `class AnimalVaccineEntry`, `class AnimalDocumentEntry`, `class AnimalHistoryEntry`, `class AnimalRecord`
- **Önemli fonksiyonlar / testler:** `ToMap`, `ToMap`, `ToMap`, `ToMap`, `ToBackendMetadataUpdates`, `ToJson`
- **Sabitler:** `HEALTHY`, `SICK`, `LOST`, `QUARANTINE`, `SPECIES_CATTLE`, `SPECIES_DOG`, `SPECIES_CAT`, `DEFAULT_QUALITY_SCORE`, `DEFAULT_BARN_NAME`, `DEFAULT_TEMPLATE_COUNT`

#### [mobile/app/src/main/java/com/zooid/app/data/model/LocationHierarchy.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/model/LocationHierarchy.kt) — `225` satır (`15,979` bayt)
- **Paket:** `com.zooid.app.data.model`
- **Ne işe yarar:** Uygulama içi 5 il / ilçe / mahalle coğrafi hiyerarşi veri kümesi ve en yakın konum bulucu (`FindNearestLocation`).
- **Tipler:** `class GeoLocation`, `object LocationHierarchy`
- **Önemli fonksiyonlar / testler:** `toDisplayName`, `GetProvinces`, `GetDistricts`, `GetNeighborhoods`, `FindNearestLocation`

#### Paket Grubu: `app/data/preferences/` (`1` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/preferences/UserPreferencesRepository.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/preferences/UserPreferencesRepository.kt) — `184` satır (`6,659` bayt)
- **Paket:** `com.zooid.app.data.preferences`
- **Ne işe yarar:** `DataStore Preferences` tabanlı oturum, rol, seçili mod (`cattle`/`stray`/`both`), onboarding ve `keepSessionOnExit` (çıkışta oturumu koru/kapat) ayar deposu.
- **Tipler:** `class UserPreferencesRepository`
- **Önemli fonksiyonlar / testler:** `saveUserSession`, `setKeepSessionOnExit`, `clearUserSession`, `saveSelectedMode`, `setOnboardingCompleted`, `clearPreferences`
- **Sabitler:** `PREFERENCES_NAME`, `MODE_CATTLE`, `MODE_STRAY`, `MODE_BOTH`

#### Paket Grubu: `app/data/quality/` (`1` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/quality/LocalImageQualityEvaluator.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/quality/LocalImageQualityEvaluator.kt) — `423` satır (`17,114` bayt)
- **Paket:** `com.zooid.app.data.quality`
- **Ne işe yarar:** Cihaz üstü hızlı kalite kapısı (`configs/quality.yaml` uyumlu). `inJustDecodeBounds` ile orijinal çözünürlüğü önceden doğrular; `224×224` köpek ve `312×247` sığır karelerini `inSampleSize=1` ile kayıpsız analiz eder.
- **Tipler:** `class QualityAssessmentResult`, `class LocalImageQualityEvaluator`
- **Önemli fonksiyonlar / testler:** `CalculateDecodeSampleSize`, `AssessGrayscalePixels`, `AssessBitmap`, `AssessFile`, `CalculateMeanBrightness`, `CalculateLaplacianVariance`, `CalculateEdgeDensity`, `CalculateOtsuBalance`
- **Sabitler:** `DEFAULT_MIN_LAPLACIAN_VARIANCE`, `DEFAULT_MIN_BRIGHTNESS`, `DEFAULT_MAX_BRIGHTNESS`, `DEFAULT_MIN_WIDTH`, `DEFAULT_MIN_HEIGHT`, `DEFAULT_MIN_EDGE_DENSITY`, `QUALITY_ANALYSIS_MAX_WIDTH`, `FILE_DECODE_TARGET_DIMENSION`, `MIN_SAMPLE_SIZE`, `SAMPLE_SCALE_STEP`, `REASON_BLUR`, `REASON_DARK`, `REASON_OVEREXPOSED`, `REASON_LOW_RESOLUTION`, `REASON_NO_ANIMAL_PATTERN`, `ACTION_STABILIZE`, `ACTION_LIGHTING`, `ACTION_REPOSITION`, `ACTION_GET_CLOSER`, `ACTION_FOCUS_ANIMAL`

#### Paket Grubu: `app/data/repository/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/data/repository/AnimalRepository.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/repository/AnimalRepository.kt) — `210` satır (`8,219` bayt)
- **Paket:** `com.zooid.app.data.repository`
- **Ne işe yarar:** Hesap bazlı (`SetActiveAccountScope`) izole edilmiş yerel hayvan pasaportu deposu. Tür filtresi, arama, durum güncelleme ve eski mock kayıt temizliğini (`ClearLegacyMockRecords`) yürütür.
- **Tipler:** `class AnimalRepository`
- **Önemli fonksiyonlar / testler:** `ClearLegacyMockRecords`, `SetActiveAccountScope`, `GetActiveStorageKey`, `LoadRecords`, `PersistRecords`, `RegisterAnimal`, `UpdateHealthStatus`, `GetAnimalById`, `DeleteAnimal`, `GetFilteredAnimals`
- **Sabitler:** `PREFS_NAME`, `KEY_LEGACY_RECORDS_JSON`, `KEY_SCOPED_PREFIX`, `DEFAULT_SCOPE_KEY`, `RECORD_SEPARATOR`

#### [mobile/app/src/main/java/com/zooid/app/data/repository/GuestSessionRepository.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/data/repository/GuestSessionRepository.kt) — `59` satır (`2,033` bayt)
- **Paket:** `com.zooid.app.data.repository`
- **Ne işe yarar:** Misafir kullanıcıların yalnızca RAM'de tutulan, diske asla yazılmayan ve oturum kapanınca silinen geçici hayvan listesi.
- **Tipler:** `object GuestSessionRepository`
- **Önemli fonksiyonlar / testler:** `GetSessionAnimals`, `RegisterSessionAnimal`, `RemoveSessionAnimal`, `GetSessionAnimalById`, `ClearSession`

#### Paket Grubu: `app/screens/` (`10` dosya)

#### [mobile/app/src/main/java/com/zooid/app/screens/AdminDashboardScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/AdminDashboardScreen.kt) — `1705` satır (`76,125` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Root Yönetici ekranı (`1.705` satır): yönetici başvuruları, vatandaş ihbarları, kurum konum değişikliği onay/ret talepleri, güvenlik rozetleri ve denetim günlükleri sekmeleri.
- **`@Composable` bileşenler:** `AdminDashboardScreen`, `ManagerApplicationsTab`, `ManagerApplicationCard`, `CitizenReportsTab`, `CitizenReportCard`, `AuditLogsAndSecurityTab`, `AuditLogCard`, `ReviewManagerApplicationModal`, `ReplyCitizenReportModal`, `AdminQuickStatBadge`, `AdminTabButton`, `AdminDetailRow`, `SecurityHealthPill`, `StatusOptionButton`, `LocationChangeRequestsTab`, `LocationComparisonDialog`, `ReviewLocationChangeModal`
- **Önemli fonksiyonlar / testler:** `LoadAllAdminData`

#### [mobile/app/src/main/java/com/zooid/app/screens/CameraCaptureScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/CameraCaptureScreen.kt) — `1548` satır (`64,444` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** CameraX canlı tarama ve çoklu kayıt ekranı (`1.548` satır): biyometrik vizör HUD, sürekli zoom kaydırıcısı, flaş/kamera çevirme, `3` boş yuvada toplu galeri seçimi (`MAX_BATCH_GALLERY_SELECTION`), yerel kalite ve tekrarlı görsel kontrolü.
- **`@Composable` bileşenler:** `CameraCaptureScreen`, `BiometricViewfinderHud`, `HudZoomContinuousSlider`, `BiometricShutterButton`, `GalleryImportButton`, `TorchToggleButton`, `CameraFlipButton`, `CameraXLivePreview`, `CameraPermissionRationaleView`
- **Önemli fonksiyonlar / testler:** `TriggerPhotoCapture`, `ComputeRemainingGallerySlots`, `CopyUriToDestinationFile`, `ValidateCapturedFrameWithSpecies`
- **Sabitler:** `FEEDBACK_AUTO_DISMISS_MS`, `DEFAULT_ENROLLMENT_SHOTS`, `ZOOM_RATIO_STANDARD`, `ZOOM_RATIO_CLOSEUP`, `MAX_BATCH_GALLERY_SELECTION`

#### [mobile/app/src/main/java/com/zooid/app/screens/ComponentGalleryScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/ComponentGalleryScreen.kt) — `245` satır (`9,609` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Geliştirme aşamasında ortak arayüz bileşenlerini önizlemek için kullanılan vitrin ekranı.
- **`@Composable` bileşenler:** `ComponentGalleryScreen`, `SectionHeader`

#### [mobile/app/src/main/java/com/zooid/app/screens/GuestHomeScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/GuestHomeScreen.kt) — `1449` satır (`57,348` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Misafir (oturumsuz) kullanıcı ana ekranı (`1.449` satır): geçici RAM kayıt listesi, tür seçici, tarama kartı ve hızlı geçici kayıt/detay pencereleri.
- **`@Composable` bileşenler:** `GuestHomeScreen`, `GuestTopHeader`, `GuestSessionInfoBanner`, `GuestSpeciesSelector`, `GuestScanHeroCard`, `GuestFeatureBadge`, `GuestQuickRegistryHeader`, `GuestSearchBar`, `GuestEmptyRegistryCard`, `GuestSessionAnimalCard`, `GuestQuickRegisterDialog`, `GuestSessionAnimalDetailDialog`

#### [mobile/app/src/main/java/com/zooid/app/screens/HomeScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/HomeScreen.kt) — `604` satır (`28,799` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Büyükbaş ve birleşik hesap ana kabuğu: Dashboard, Kayıtlar, Harita, Raporlar ve Profil sekmelerini koordine eder.
- **`@Composable` bileşenler:** `HomeScreen`

#### [mobile/app/src/main/java/com/zooid/app/screens/LoginScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/LoginScreen.kt) — `772` satır (`37,670` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** E-posta/şifre giriş ekranı, hesap oturumu yönlendirmesi ve hızlı mod seçimi bağlantıları.
- **`@Composable` bileşenler:** `LoginScreen`

#### [mobile/app/src/main/java/com/zooid/app/screens/ModeSelectScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/ModeSelectScreen.kt) — `231` satır (`9,942` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Kullanıcının Büyükbaş / Sokak Hayvanları / Her İkisi çalışma modunu seçtiği ekran.
- **`@Composable` bileşenler:** `ModeSelectScreen`
- **Önemli fonksiyonlar / testler:** `selectMode`

#### [mobile/app/src/main/java/com/zooid/app/screens/RegisterScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/RegisterScreen.kt) — `1243` satır (`60,209` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Bireysel veya kurumsal üyelik kayıt ekranı (`1.243` satır): kurum türü/il/ilçe seçimi ve ilk kurumsal kayıtta haritadan konum seçici entegrasyonu.
- **`@Composable` bileşenler:** `RegisterScreen`, `SelectionListDialog`

#### [mobile/app/src/main/java/com/zooid/app/screens/ResultScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/ResultScreen.kt) — `1898` satır (`91,007` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Biyometrik işlem sonuç ekranı (`1.898` satır): `POST /identify`, `/verify` ve `/register` çağrılarını yürütür; güven skoru göstergesi, pasaport fotoğrafı kalıcılığı, en yakın kurum bilgisi ve karışık hayvan tutarsızlık reddinde özel başlık (`ResolveRegistrationRejectionTitle`) sunar.
- **Tipler:** `interface ResultScreenUiState`, `object Loading`, `class SuccessIdentify`, `class SuccessVerify`, `class SuccessRegister`, `class Error`, `class NearestInstitutionInfo`
- **`@Composable` bileşenler:** `ResultScreen`, `LoadingView`, `ErrorResultView`, `IdentifyResultContentView`, `VerifyResultContentView`, `RegisterResultContentView`, `ConfidenceScoreMeter`
- **Önemli fonksiyonlar / testler:** `GetNearestInstitution`, `executeApiRequest`, `IsRegisterStatusSuccessful`, `PersistAnimalPhotos`, `LoadCurrentUserContactDefaults`, `TranslateSpecies`, `ResolveRegistrationRejectionTitle`

#### [mobile/app/src/main/java/com/zooid/app/screens/WelcomeScreen.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/screens/WelcomeScreen.kt) — `285` satır (`12,980` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Karşılama ekranı: giriş, kayıt, misafir modu ve Root Yönetici Paneli erişimini sunar.
- **`@Composable` bileşenler:** `WelcomeScreen`

#### Paket Grubu: `app/ui/components/` (`24` dosya)

#### [mobile/app/src/main/java/com/zooid/app/ui/components/AnimalPassportDetailModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/AnimalPassportDetailModal.kt) — `2488` satır (`129,984` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Kapsamlı dijital hayvan pasaportu penceresi (`2.488` satır): Genel, Sağlık, Aşılar, Geçmiş, Belgeler ve Fotoğraflar sekmeleri; mock verisiz alanlar, sahibi olmayanlar için salt-okunur 3 fotoğraflı iletişim kartı (`ResolveDialablePhone`) ve kapsamlı düzenleme diyaloğu (`ComprehensiveAnimalEditDialog`).
- **`@Composable` bileşenler:** `AnimalPassportDetailModal`, `PassportGeneralTabContent`, `PassportInfoLine`, `PassportHealthTabContent`, `PassportVaccinesTabContent`, `PassportHistoryTabContent`, `PassportDocumentsTabContent`, `PassportPhotosTabContent`, `SectionHeaderRow`, `ComprehensiveAnimalEditDialog`, `EditSectionHeader`, `PassportOutlinedField`, `SelectionChipsRow`
- **Önemli fonksiyonlar / testler:** `FormatNowDateTime`, `FormatTodayShort`, `BuildAnimalHistoryWithEntry`, `ResolveDialablePhone`, `ResolveSpeciesDisplayName`, `ResolveHealthStatusMeta`, `ResolveOwnershipBool`, `ResolveNeuteredLabel`, `SavePassportBitmapToFilesDir`, `SavePassportUriToFilesDir`
- **Sabitler:** `NOT_SPECIFIED_LABEL`, `PASSPORT_DATE_PATTERN`, `SHORT_DATE_PATTERN`, `MAX_PHOTO_DIMENSION_PX`, `PHOTO_JPEG_QUALITY`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/AnimalPhotoComponents.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/AnimalPhotoComponents.kt) — `245` satır (`8,475` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Tür uyumlu yer tutucu ikonlar (rastgele stok fotoğraf yerine gerçek türe uygun ikon), adaptif fotoğraf hücreleri ve 3'lü pasaport fotoğraf şeridi.
- **`@Composable` bileşenler:** `AnimalThumbnailImage`, `AnimalAdaptivePhotoCell`, `AnimalPhotoStrip`
- **Önemli fonksiyonlar / testler:** `ResolveSpeciesPlaceholderIconRes`, `IsRemoteAnimalImagePath`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/CornerBracketFrame.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/CornerBracketFrame.kt) — `149` satır (`5,676` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Biyometrik tarama vizörü için köşe parantez çerçevesi bileşeni.
- **`@Composable` bileşenler:** `CornerBracketFrame`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/GhostButton.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/GhostButton.kt) — `107` satır (`4,064` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** İkincil aksiyonlar için şeffaf/kenarlıklı ortak buton bileşeni.
- **`@Composable` bileşenler:** `GhostButton`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/InvitationInboxModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/InvitationInboxModal.kt) — `515` satır (`28,986` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Bireysel kullanıcıların gelen ekip davetlerini inceleyip kabul/reddettiği pencere.
- **`@Composable` bileşenler:** `InvitationInboxModal`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/InviteUserModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/InviteUserModal.kt) — `690` satır (`37,773` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Kurumsal hesapların bireysel kullanıcıları sayısal ID/isim ile arayıp davet gönderdiği ve giden davetleri yönettiği pencere.
- **`@Composable` bileşenler:** `InviteUserModal`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/LabeledField.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/LabeledField.kt) — `113` satır (`4,065` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Etiketli metin giriş alanı bileşeni.
- **`@Composable` bileşenler:** `LabeledField`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/LocationPickerMapDialog.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/LocationPickerMapDialog.kt) — `693` satır (`30,679` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Kurum kaydı ve konum güncelleme taleplerinde kullanılan `osmdroid` pin seçici diyaloğu ve önizleme kartı (`CompactOsmPinMapCard`).
- **Tipler:** `class LocationPickerResult`, `class OsmPinSpec`
- **`@Composable` bileşenler:** `CompactOsmPinMapCard`, `LocationPickerMapDialog`
- **Önemli fonksiyonlar / testler:** `EnsureOsmPickerConfig`, `CreateColoredPinDrawable`
- **Sabitler:** `DEFAULT_TURKEY_LAT`, `DEFAULT_TURKEY_LON`, `DEFAULT_PICKER_ZOOM`, `MAX_PREVIEW_ZOOM`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/LocationSelectorModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/LocationSelectorModal.kt) — `444` satır (`21,577` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** İl / ilçe / mahalle kademeli seçim penceresi.
- **`@Composable` bileşenler:** `LocationSelectorModal`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MabisAccountTypeToggle.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MabisAccountTypeToggle.kt) — `174` satır (`6,019` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Bireysel / kurumsal hesap türü seçici anahtar bileşeni.
- **Tipler:** `class MabisAccountType`
- **`@Composable` bileşenler:** `MabisAccountTypeToggle`, `AccountTypeOption`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MabisAnimalModeCard.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MabisAnimalModeCard.kt) — `308` satır (`12,200` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Büyükbaş / sokak hayvanları mod kartı ve köşe HUD parantezi.
- **Tipler:** `class ModeFeatureItem`
- **`@Composable` bileşenler:** `MabisAnimalModeCard`, `HudCornerBracket`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MabisGlassInputField.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MabisGlassInputField.kt) — `210` satır (`8,449` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Glassmorphism temalı giriş kutusu bileşeni.
- **`@Composable` bileşenler:** `MabisGlassInputField`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MabisModeActionButton.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MabisModeActionButton.kt) — `332` satır (`12,794` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** HTML tasarım referansıyla uyumlu mod seçim kartları ve aksiyon butonları.
- **Tipler:** `class MabisModeFeature`
- **`@Composable` bileşenler:** `MabisHtmlModeCard`, `MabisHtmlModeSelectionRow`, `MabisModeActionButton`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MabisUiModifiers.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MabisUiModifiers.kt) — `59` satır (`1,988` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Dokunsal basma efekti (`Modifier.mabisTactilePress`) gibi ortak Compose modifier yardımcıları.
- **Önemli fonksiyonlar / testler:** `Modifier.mabisTactilePress`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/ModeCard.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/ModeCard.kt) — `166` satır (`6,041` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Basit mod seçim kartı bileşeni.
- **`@Composable` bileşenler:** `ModeCard`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/MunicipalReportModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/MunicipalReportModal.kt) — `770` satır (`42,296` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Belediye/kurum resmi sokak hayvanı bildirim ve takip formu penceresi (`770` satır).
- **`@Composable` bileşenler:** `MunicipalReportModal`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/PremiumSearchBar.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/PremiumSearchBar.kt) — `204` satır (`7,632` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Ortak arama çubuğu ve filtre hap (`FilterPill`) bileşenleri.
- **`@Composable` bileşenler:** `PremiumSearchBar`, `FilterPill`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/PrimaryButton.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/PrimaryButton.kt) — `144` satır (`5,325` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Birincil vurgu renkli aksiyon butonu.
- **`@Composable` bileşenler:** `PrimaryButton`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/ProfileModals.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/ProfileModals.kt) — `2044` satır (`91,023` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Profil ve tesis yönetimi modallarının tamamı (`2.044` satır): profil/tesis düzenleme, harita görünürlüğü, Root onaylı konum değişikliği, iletişim, güvenlik/şifre/oturum ayarı, bildirim tercihleri ve bildirim merkezi, yardım/destek, hakkında ve operasyon özeti.
- **Tipler:** `class NotificationCardItem`
- **`@Composable` bileşenler:** `EditProfileModal`, `EditFacilityModal`, `FacilityLocationChangeModal`, `FacilityContactModal`, `SecuritySettingsModal`, `NotificationSettingsModal`, `HelpSupportModal`, `AboutAppModal`, `OperationsSummaryModal`, `ProfileInputField`, `NotificationToggleCard`, `TabButton`, `AboutRow`, `OperationCardItem`, `NotificationCenterModal`, `NotificationItemRow`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/RemoteImageLoader.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/RemoteImageLoader.kt) — `104` satır (`3,838` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Üçüncü taraf kütüphane eklemeden sunucu görsellerini `inSampleSize` ve bellek içi LRU önbelleği (`MAX_CACHED_REMOTE_IMAGES`) ile yükleyen yardımcı.
- **Tipler:** `object RemoteImageMemoryCache`
- **`@Composable` bileşenler:** `RememberRemoteImageBitmap`
- **Önemli fonksiyonlar / testler:** `Get`, `Put`, `ComputeSampleSize`
- **Sabitler:** `MAX_CACHED_REMOTE_IMAGES`, `REMOTE_IMAGE_CONNECT_TIMEOUT_MS`, `REMOTE_IMAGE_READ_TIMEOUT_MS`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/SlidingModeToggle.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/SlidingModeToggle.kt) — `162` satır (`5,654` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Kayıt / tarama alt modları arasında kayan seçici bileşen.
- **Tipler:** `class RegistrationSubMode`
- **`@Composable` bileşenler:** `SlidingModeToggle`, `ToggleOption`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/StatusChip.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/StatusChip.kt) — `100` satır (`3,260` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Hayvan ve işlem durumu rozet bileşeni (`StatusSeverity`).
- **Tipler:** `class StatusSeverity`
- **`@Composable` bileşenler:** `StatusChip`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/StrayPassportDetailModal.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/StrayPassportDetailModal.kt) — `430` satır (`19,578` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Sokak hayvanı pasaport/kimlik özet penceresi.
- **`@Composable` bileşenler:** `StrayPassportDetailModal`, `DetailItem`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/ZooIdBottomNav.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/ZooIdBottomNav.kt) — `99` satır (`3,757` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** Standart alt gezinme çubuğu bileşeni.
- **Tipler:** `class BottomNavItem`
- **`@Composable` bileşenler:** `ZooIdBottomNav`

#### Paket Grubu: `app/ui/components/home/` (`7` dosya)

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeAnalyticsComponents.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeAnalyticsComponents.kt) — `1282` satır (`50,290` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Kurumsal ve bireysel rapor sekmeleri için gerçek veriden hesaplanan halka (donut), çubuk (bar) ve yatay kırılım grafikleri (`1.282` satır; tekilleştirilmiş takip hesapları).
- **Tipler:** `class HealthDistributionItem`, `class DemographicBreakdownItem`, `class IndividualSummaryBarItem`, `class IndividualHealthSlice`, `class IndividualHorizontalBarItem`, `class IndividualChartData`
- **`@Composable` bileşenler:** `EmptyAnalyticsCard`, `HealthDistributionCard`, `HealthLegendChip`, `DemographicBreakdownCard`, `BiometricKpiSummaryCard`, `CorporateAnalyticsSection`, `IndividualAnalyticsSection`, `IndividualSummaryBarChartCard`, `IndividualHealthDonutCard`, `IndividualReportAndSpeciesCard`, `IndividualHorizontalBarRow`
- **Önemli fonksiyonlar / testler:** `ComputeHealthDistribution`, `pct`, `ComputeDemographicBreakdown`, `NormalizeIndividualHealthBucket`, `FilterExternalFollowedAnimals`, `ComputeIndividualChartData`
- **Sabitler:** `DONUT_STROKE_DP`, `BAR_CHART_HEIGHT_DP`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeDashboardTab.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeDashboardTab.kt) — `1787` satır (`75,330` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Büyükbaş ve sokak modları için ana gösterge paneli (`DashboardMainContent`, `StrayDashboardMainContent`), alt gezinme çubuğu (`MabisDashboardBottomNav`), özet istatistik kartları ve son aktiviteler.
- **Tipler:** `class RecentActivityItem`, `class DashboardNavItem`, `class StrayRecentRecordItem`
- **`@Composable` bileşenler:** `DashboardMainContent`, `DashboardActionTile`, `DashboardStatTile`, `DashboardEmptyRecordsCard`, `ActionPillCard`, `GeneralStatusColumn`, `RecentActivityCard`, `MabisDashboardBottomNav`, `StrayDashboardMainContent`, `StrayActionCard`, `StrayOverviewColumn`, `StrayRecentRecordRow`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeMapTab.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeMapTab.kt) — `3761` satır (`188,860` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Tam ekran native `osmdroid` OpenStreetMap harita sekmesi (`3.761` satır): dokunarak nokta bırakma, katman değişimi, `12 saat–1 ay` süreli ve fotoğraflı/hayvan bağlantılı ihbar ekleme, `10 km` özel kurum seçimi, kurumsal yanıtlar ve tek dokunuşla Google Maps yol tarifi (`OpenExternalDirections`).
- **Tipler:** `class MapLayerStyle`, `class DroppedMapPin`
- **`@Composable` bileşenler:** `MapTabContent`, `NativeOsmMapCanvas`, `DroppedPinActionCard`, `SelectedFocusPointCard`, `NearbyPointsListPanel`, `AddMapOrganizationDialog`
- **Önemli fonksiyonlar / testler:** `getTileURLString`, `InitializeOsmDroidConfig`, `CreateCustomPinDrawable`, `CreateTapEventsOverlay`, `FormatDurationHoursLabel`, `FormatRemainingDurationLabel`, `MapPointTypeLabel`, `OpenExternalDirections`
- **Sabitler:** `DEFAULT_MAP_LATITUDE`, `DEFAULT_MAP_LONGITUDE`, `DEFAULT_MAP_ZOOM`, `SELECTED_PIN_ZOOM`, `ANIMATION_SPEED_MS`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeProfileTab.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeProfileTab.kt) — `2427` satır (`108,383` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Bireysel ve kurumsal profil görünümleri (`2.427` satır): yalnızca giriş yapılan hesap tipine uygun profil gösterimi, hesaba izole yüzsüz varsayılan avatar, 8 haneli salt-sayısal ID + tek dokunuşla kopyalama ve yönetim menüleri.
- **Tipler:** `class SavedProfileImageController`
- **`@Composable` bileşenler:** `ProfileTabContent`, `ProfileTypeToggleBar`, `CorporateProfileView`, `IndividualProfileView`, `RememberSavedProfileImageController`, `ChangeProfilePhotoModal`, `CorporateStatPillCard`, `CorporateMenuItemCard`, `IndividualMenuRowItem`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeRosterAndReportsTab.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/HomeRosterAndReportsTab.kt) — `3453` satır (`174,145` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Kayıtlı hayvan listesi ve raporlar sekmesi (`3.453` satır): parmağı kaydırarak toplu takip (`ComputeDragRangeSelection`), tür/durum rozetleri, bireysel rapor özeti (`kayıtlı`, `takip edilen`, `yapılan bildirimler + kurumsal yanıtlar`, `5 km bölge`) ve grafik entegrasyonu.
- **Tipler:** `class QuintupleStatus`, `class RosterFilterItem`, `class StatusBadgeInfo`
- **`@Composable` bileşenler:** `ReportsTabContent`, `ReportMetricGridCard`, `EmptyReportNoticeCard`, `IndividualReportsView`, `GuestRosterRestrictedContent`, `RosterTabContent`, `RosterAnimalCard`, `StrayRosterAnimalCard`
- **Önemli fonksiyonlar / testler:** `ComputeDragRangeSelection`, `GetStatusBadgeInfo`, `ExtractAgeAndWeight`, `ParseRegistrationDateKey`, `ParseAnimalAgeInMonths`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/MapFilterAndTagComponents.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/MapFilterAndTagComponents.kt) — `763` satır (`32,388` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** 5 çoklu ihbar etiketi (`Saldırgan`, `Hasta`, `Aç`, `Başıboş`, `Kayıp`), fotoğraf ekleme bölümü, modern alt filtre çekmecesi (`MapFilterBottomSheet`: yarıçap + kurum türü + etiketler) ve birleşik filtreleme fonksiyonu (`FilterMapPointsCombined`).
- **Tipler:** `class ReportTagOption`
- **`@Composable` bileşenler:** `ReportTagBadgesRow`, `RemoteReportImageThumbnail`, `ReportPhotoAttachmentSection`, `MapFilterBottomSheet`
- **Önemli fonksiyonlar / testler:** `ResolveReportTagOption`, `ResolvePinColorForPoint`, `CountActiveMapFilters`, `FilterMapPointsCombined`, `SaveBitmapToTempReportFile`

#### [mobile/app/src/main/java/com/zooid/app/ui/components/home/ProfileIdentityHelpers.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/components/home/ProfileIdentityHelpers.kt) — `66` satır (`2,222` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Kullanıcı kimliğini öneksiz salt-sayısal biçime dönüştüren (`FormatPureNumericUserId`) ve hesaba izole avatar dosya adı üreten (`BuildScopedAvatarFileName`) saf yardımcı fonksiyonlar.
- **Önemli fonksiyonlar / testler:** `FormatPureNumericUserId`, `BuildScopedAvatarFileName`
- **Sabitler:** `FALLBACK_NUMERIC_ID_MIN`, `FALLBACK_NUMERIC_ID_SPAN`

#### Paket Grubu: `app/ui/navigation/` (`2` dosya)

#### [mobile/app/src/main/java/com/zooid/app/ui/navigation/NavRoutes.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/navigation/NavRoutes.kt) — `18` satır (`621` bayt)
- **Paket:** `com.zooid.app.ui.navigation`
- **Ne işe yarar:** Compose Navigation rota sabitleri (`Welcome`, `Login`, `Register`, `ModeSelect`, `Home`, `StrayHome`, `CameraCapture`, `ResultScreen`, `ComponentGallery`, `AdminDashboard`).
- **Tipler:** `class NavRoutes`, `object Welcome`, `object Login`, `object Register`, `object ModeSelect`, `object Home`, `object StrayHome`, `object CameraCapture`, `object ResultScreen`, `object ComponentGallery`, `object AdminDashboard`

#### [mobile/app/src/main/java/com/zooid/app/ui/navigation/ZooIdNavHost.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/navigation/ZooIdNavHost.kt) — `367` satır (`16,021` bayt)
- **Paket:** `com.zooid.app.ui.navigation`
- **Ne işe yarar:** Uygulamanın tüm ekran geçişlerini, oturum başlangıç kararını (`SESSION_LOADING_SENTINEL`) ve argüman aktarımını yöneten merkezi gezinme grafiği.
- **`@Composable` bileşenler:** `ZooIdNavHost`
- **Sabitler:** `SESSION_LOADING_SENTINEL`

#### Paket Grubu: `app/ui/theme/` (`3` dosya)

#### [mobile/app/src/main/java/com/zooid/app/ui/theme/Color.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/theme/Color.kt) — `70` satır (`2,214` bayt)
- **Paket:** `com.zooid.app.ui.theme`
- **Ne işe yarar:** Koyu obsidyen ve biyometrik zümrüt/camgöbeği renk paleti (`BrandEmerald`, `BrandCyan`, durum renkleri ve resmi MABIS yüzey tonları).

#### [mobile/app/src/main/java/com/zooid/app/ui/theme/Theme.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/theme/Theme.kt) — `28` satır (`672` bayt)
- **Paket:** `com.zooid.app.ui.theme`
- **Ne işe yarar:** `ZooIdTheme` Material 3 koyu tema sarmalayıcısı.
- **`@Composable` bileşenler:** `ZooIdTheme`

#### [mobile/app/src/main/java/com/zooid/app/ui/theme/Type.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/main/java/com/zooid/app/ui/theme/Type.kt) — `70` satır (`1,985` bayt)
- **Paket:** `com.zooid.app.ui.theme`
- **Ne işe yarar:** Tipografi ölçeği (`titleLarge`..`labelSmall`).

### 9.3 Android JVM Birim Testleri (`mobile/app/src/test/java/` — 15 `.kt`, `76/76` Geçen Test)

#### [mobile/app/src/test/java/com/zooid/app/data/api/ZooIdApiClientTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/api/ZooIdApiClientTest.kt) — `614` satır (`24,938` bayt)
- **Paket:** `com.zooid.app.data.api`
- **Ne işe yarar:** `JsonCodec`, API istemci konfigürasyonu, iç içe yanıtlı raporlar, `10 km` kurum önerisi, sayısal ID, konum değişikliği ve tüm biyometrik yanıt ayrıştırmalarını (`14` test) doğrular.
- **Tipler:** `class ZooIdApiClientTest`
- **Önemli fonksiyonlar / testler:** `testClientDefaultConfiguration`, `testCustomBaseUrlSanitization`, `testAuthTokenAndAdminKeyLifecycle`, `testJsonEscapingAndAnimalRecordRoundTrip`, `testNestedReportsWithAdminRepliesAreNotTruncated`, `testHierarchicalSearchAndAuditLogsParsing`, `testApiIdentifyResponseParsingKnownMatch`, `testApiIdentifyResponseParsingUnknownRejection`, `testApiVerifyResponseParsingGenuineAndImpostor`, `testApiRegisterResponseParsing`, `testApiQualityResponseParsing`, `testNearbyInstitutionsAndPrivateFocusPointParsing`, `testNumericUserIdAndIndividualReportsContracts`, `testFacilityLocationChangeAndNearbyAddressParsing`

#### [mobile/app/src/test/java/com/zooid/app/data/image/ImageDuplicateDetectorTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/image/ImageDuplicateDetectorTest.kt) — `58` satır (`2,375` bayt)
- **Paket:** `com.zooid.app.data.image`
- **Ne işe yarar:** Birebir SHA-256 eşleşmesi, yeniden sıkıştırılmış yakın kopya tespiti ve farklı görsellerin ayrımını test eder.
- **Tipler:** `class ImageDuplicateDetectorTest`
- **Önemli fonksiyonlar / testler:** `CreateGradientMatrix`, `testExactShaMatchDetectedAsDuplicate`, `testNearIdenticalRecompressedCopyDetectedAsDuplicate`, `testDistinctImagesNotFlaggedAsDuplicate`

#### [mobile/app/src/test/java/com/zooid/app/data/image/ImageProcessingHelpersTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/image/ImageProcessingHelpersTest.kt) — `61` satır (`2,543` bayt)
- **Paket:** `com.zooid.app.data.image`
- **Ne işe yarar:** `CalculateInSampleSize` güç-2 hesabı, geçersiz boyut güvenliği, eksik dosya koruması ve varsayılan kurum/ahır değerlerinde mock veri olmadığını doğrular.
- **Tipler:** `class ImageProcessingHelpersTest`
- **Önemli fonksiyonlar / testler:** `testCalculateInSampleSizePowersOfTwo`, `testCalculateInSampleSizeHandlesInvalidDimensions`, `testCompressImageForUploadHandlesMissingFileSafely`, `testDefaultBarnNameAndInstitutionHaveNoMockValues`

#### [mobile/app/src/test/java/com/zooid/app/data/model/AnimalRecordAndPassportTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/model/AnimalRecordAndPassportTest.kt) — `106` satır (`4,922` bayt)
- **Paket:** `com.zooid.app.data.model`
- **Ne işe yarar:** Eski JSON geriye dönük uyumu, mock-sız alanlar, iletişim + alt liste dönüşümleri, kayıt başarı yardımcısı, türe uygun ikon ve göreli medya URL çözümlemesini test eder.
- **Tipler:** `class AnimalRecordAndPassportTest`
- **Önemli fonksiyonlar / testler:** `LegacyJsonDeserializesCleanlyWithEmptyMockFreeDefaults`, `FullJsonRoundTripPreservesContactAndSubLists`, `RegisterStatusHelperTreatsOnlineAndOfflineSavedAsSuccess`, `SpeciesPlaceholderIconMatchesActualSpecies`, `ApiClientIncludesCurrentLanCandidateAndResolvesRelativeMedia`

#### [mobile/app/src/test/java/com/zooid/app/data/preferences/UserPreferencesRepositoryTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/preferences/UserPreferencesRepositoryTest.kt) — `35` satır (`1,195` bayt)
- **Paket:** `com.zooid.app.data.preferences`
- **Ne işe yarar:** Tercih sabitleri, anahtarlar ve mod doğrulama sözleşmesini test eder.
- **Tipler:** `class UserPreferencesRepositoryTest`
- **Önemli fonksiyonlar / testler:** `testPreferencesConstants`, `testPreferencesKeys`, `testModeValidationContract`

#### [mobile/app/src/test/java/com/zooid/app/data/quality/LocalImageQualityEvaluatorTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/quality/LocalImageQualityEvaluatorTest.kt) — `183` satır (`7,164` bayt)
- **Paket:** `com.zooid.app.data.quality`
- **Ne işe yarar:** Net/bulanık/karanlık/aşırı parlak/düşük çözünürlük testleri, Laplacian ve parlaklık matematiği ve `inSampleSize=1` küçük sığır/köpek koruma mantığını test eder.
- **Tipler:** `class LocalImageQualityEvaluatorTest`
- **Önemli fonksiyonlar / testler:** `testSharpHighContrastPatternPasses`, `testBlurryUniformImageRejection`, `testDarkImageRejection`, `testOverexposedImageRejection`, `testLowResolutionRejection`, `testMeanBrightnessCalculation`, `testLaplacianVarianceCalculation`, `testDecodeSampleSizePreservesSmallCattleAndDogImages`, `testWideScaledImageUsesOriginalDimensionsForResolutionCheck`, `testSmallOriginalDimensionsRejectedEvenWhenWorkingBufferLarger`

#### [mobile/app/src/test/java/com/zooid/app/data/repository/AnimalRepositoryTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/data/repository/AnimalRepositoryTest.kt) — `175` satır (`6,659` bayt)
- **Paket:** `com.zooid.app.data.repository`
- **Ne işe yarar:** Temiz mock-sız başlangıç, büyükbaş/sokak tür izolasyonu, arama, kayıt, sağlık güncelleme ve silme testleri.
- **Tipler:** `class AnimalRepositoryTest`
- **Önemli fonksiyonlar / testler:** `SetUp`, `SeedSampleRecords`, `TestInitialRepositoryStartsCleanWithoutMockData`, `TestInitialSeedDataContainsBothCattleAndStray`, `TestSpeciesIsolationForCattleNeverReturnsDogsOrCats`, `TestSpeciesIsolationForStrayNeverReturnsCattle`, `TestSearchQueryFiltersByEarTagOrName`, `TestRegisterNewAnimalSuccessfully`, `TestUpdateHealthStatus`, `TestDeleteAnimal`

#### [mobile/app/src/test/java/com/zooid/app/ExampleUnitTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ExampleUnitTest.kt) — `14` satır (`218` bayt)
- **Paket:** `com.zooid.app`
- **Ne işe yarar:** Gradle/JUnit kurulum doğrulaması için temel duman testi.
- **Tipler:** `class ExampleUnitTest`
- **Önemli fonksiyonlar / testler:** `addition_isCorrect`

#### [mobile/app/src/test/java/com/zooid/app/ProfileIdentityAndPublicAccessTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ProfileIdentityAndPublicAccessTest.kt) — `120` satır (`5,153` bayt)
- **Paket:** `com.zooid.app`
- **Ne işe yarar:** Salt-sayısal ID biçimlendirme, hesaba izole avatar adı, uzak görsel yolu tanıma ve kamusal profil + hayvan bağlı harita ayrıştırmasını test eder.
- **Tipler:** `class ProfileIdentityAndPublicAccessTest`
- **Önemli fonksiyonlar / testler:** `FormatPureNumericUserId_stripsPrefixesAndPreservesDigits`, `FormatPureNumericUserId_convertsLegacyAlphaIdToDeterministic8Digits`, `BuildScopedAvatarFileName_isolatesAccountsAndBlocksGuest`, `IsRemoteAnimalImagePath_recognizesAnimalsAndMapPaths`, `ParsePublicProfileAndLinkedMapPoint_extractsPhotosAndContact`

#### [mobile/app/src/test/java/com/zooid/app/screens/CameraCaptureScreenTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/screens/CameraCaptureScreenTest.kt) — `133` satır (`5,108` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Tür yönlendirme metinleri, mod başlıkları, ilerleme biçimi, çoklu kare tamamlama ve kalan galeri yuvası hesabını test eder.
- **Tipler:** `class CameraCaptureScreenTest`
- **Önemli fonksiyonlar / testler:** `testGuidanceTextForCattle`, `testGuidanceTextForDogAndCat`, `testModeTitles`, `getModeTitle`, `testFocusRingParameters`, `testMultiShotProgressFormatting`, `formatProgress`, `testRegistrationCompletionCondition`, `testMultiFrameCompletionDispatchesOnlyMultiCallback`, `testModeBadgeIndicatorLabels`, `resolveBadgeText`, `testComputeRemainingGallerySlots`

#### [mobile/app/src/test/java/com/zooid/app/screens/ResultScreenTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/screens/ResultScreenTest.kt) — `82` satır (`3,078` bayt)
- **Paket:** `com.zooid.app.screens`
- **Ne işe yarar:** Skor normalizasyonu, başlık/tür çevirisi ve karışık hayvan tutarsızlık reddinde `ResolveRegistrationRejectionTitle` çıktısını test eder.
- **Tipler:** `class ResultScreenTest`
- **Önemli fonksiyonlar / testler:** `testConfidenceScoreNormalizationAndThresholding`, `testModeTitleResolution`, `resolveTitle`, `testSpeciesTranslation`, `translateSpecies`, `testResolveRegistrationRejectionTitleForMixedAnimals`

#### [mobile/app/src/test/java/com/zooid/app/ui/components/ComponentContractTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ui/components/ComponentContractTest.kt) — `46` satır (`1,496` bayt)
- **Paket:** `com.zooid.app.ui.components`
- **Ne işe yarar:** `StatusSeverity`, `BottomNavItem` ve `NavRoutes` sabit sözleşmelerini test eder.
- **Tipler:** `class ComponentContractTest`
- **Önemli fonksiyonlar / testler:** `testStatusSeverityValues`, `testBottomNavItemProperties`, `testNavRoutesDefinitions`

#### [mobile/app/src/test/java/com/zooid/app/ui/components/home/BulkFollowDragSelectionTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ui/components/home/BulkFollowDragSelectionTest.kt) — `50` satır (`1,614` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Parmağı ileri/geri kaydırarak toplu takip aralık seçimini ve boş/sınır dışı indeks güvenliğini test eder.
- **Tipler:** `class BulkFollowDragSelectionTest`
- **Önemli fonksiyonlar / testler:** `testForwardAndBackwardDragRangeSelection`, `testEmptyListAndOutOfBoundsIndicesHandledSafely`

#### [mobile/app/src/test/java/com/zooid/app/ui/components/home/IndividualAnalyticsChartsTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ui/components/home/IndividualAnalyticsChartsTest.kt) — `249` satır (`9,691` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Bireysel rapor grafiklerinde boş liste sıfırları, hayvan tekilleştirme, oran hesapları ve harici takip filtresini test eder.
- **Tipler:** `class IndividualAnalyticsChartsTest`
- **Önemli fonksiyonlar / testler:** `testEmptyListsProduceZeroedChartData`, `testPopulatedDataDeduplicatesAnimalsAndComputesRates`, `testFilterExternalFollowedAnimalsIgnoresCaseAndWhitespace`

#### [mobile/app/src/test/java/com/zooid/app/ui/components/home/MapFilterAndTagComponentsTest.kt](file:///c:/Users/smt1s/OneDrive/Belgeler/GitHub/MABIS/mobile/app/src/test/java/com/zooid/app/ui/components/home/MapFilterAndTagComponentsTest.kt) — `105` satır (`3,911` bayt)
- **Paket:** `com.zooid.app.ui.components.home`
- **Ne işe yarar:** Çoklu etiket/görsel JSON ayrıştırması ve kurum türü + çoklu tag + yarıçap birleşik filtrelemesini test eder.
- **Tipler:** `class MapFilterAndTagComponentsTest`
- **Önemli fonksiyonlar / testler:** `BuildSamplePoint`, `testParseTagsAndImageUrlFromJson`, `testCombinedCorporateAndMultiTagFiltering`

## 10. Veri, Model, Sonuç, Dokümantasyon ve Yedek Dizinleri

### `models/` — 8 üst düzey öğe
- **Amaç:** Eğitilmiş klasik ML modelleri (`5` `.joblib` dosyası) ve eşik/metaveri JSON dosyaları (`3` meta JSON). Eski `backup_2class_v1/` yedeği temizlendi.
- **İçerik:** `cat_consistency_v2.joblib` (`1,149,977` bayt), `cattle_occlusion_meta.json` (`1,938` bayt), `cattle_occlusion_v1.joblib` (`570,553` bayt), `dog_consistency_v2.joblib` (`326,172` bayt), `enrollment_consistency_v2_meta.json` (`1,971` bayt), `species_classifier_meta.json` (`3,971` bayt), `species_classifier_v1.joblib` (`65,606` bayt), `species_ood_v1.joblib` (`275,759` bayt)

### `docs/` — 19 üst düzey öğe
- **Amaç:** Yayın ve mühendislik belgeleri: akademik makale (`.md`/`.pdf`), 18 slaytlık sunum (`.html`/`.pdf`), konuşma notları, detaylı proje raporu, `HESAP_BILGILERI.md`, `supabase_schema.sql` ve bu dosya.
- **İçerik:** `AGENTS.md` (`5,948` bayt), `ARCHITECTURE.md` (`7,763` bayt), `DATASET.md` (`7,402` bayt), `DECISIONS.md` (`3,129` bayt), `EVALUATION.md` (`5,775` bayt), `HESAP_BILGILERI.md` (`5,290` bayt), `IMPLEMENTATION_PLAN.md` (`18,145` bayt), `MABIS_DETAYLI_PROJE_ANLATIM_RAPORU.md` (`73,387` bayt), `MABIS_PROJE_DIZIN_VE_KOD_DOSYALARI_RAPORU.md` (`194,245` bayt), `MABIS_ZooID_Akademik_Makale.md` (`55,403` bayt), `MABIS_ZooID_Akademik_Makale.pdf` (`3,110,185` bayt), `MABIS_ZooID_Proje_Sunumu.html` (`2,164,796` bayt), `MABIS_ZooID_Proje_Sunumu.pdf` (`2,538,968` bayt), `MABIS_ZooID_Sunum_Konusma_Notlari.md` (`80,423` bayt), `METHOD.md` (`7,000` bayt), `PRD.md` (`4,519` bayt), `REFERENCES.md` (`11,193` bayt), `REQUIREMENTS.md` (`14,486` bayt), `supabase_schema.sql` (`6,213` bayt)

### `results/` — 42 üst düzey öğe
- **Amaç:** Tüm deney/kalibrasyon çıktıları: JSON/MD raporları, `figures/` (`17` grafik), `tables/` (`22` tablo), `qa/` (`44` görsel kart), kirlilik madencilik ızgaraları ve güncel telefon test görsel klasörleri (`corp_hybrid_75_phone_images/`, `internet_test_animals_3x3x5/`, `occlusion_phone_test_animals/`, `phone_test_animals/`, `phone_test_animals_d5_cats/`).
- **İçerik:** `.gitkeep` (`22` bayt), `cat_d5_threshold_calibration.json` (`1,439` bayt), `cattle_occlusion_audit_grid.png` (`3,042,934` bayt), `cattle_occlusion_audit_val.json` (`19,148` bayt), `cattle_occlusion_eval.json` (`1,938` bayt), `convert_dataset_report.json` (`1,069,670` bayt), `corp_hybrid_75_live_verification.json` (`28,849` bayt), `corp_hybrid_75_phone_images/` (`75` dosya), `d5_cat_audit_report.json` (`1,562` bayt), `data_audit.json` (`50,162` bayt), `data_audit.md` (`2,938` bayt), `dog_vs_cattle_confusion_report.json` (`3,465` bayt), `enrollment_consistency_calibration.json` (`31,381` bayt), `enrollment_consistency_cat_refined.json` (`6,770` bayt), `enrollment_consistency_v2_eval.json` (`12,902` bayt), `figures/` (`17` dosya), `hybrid_matcher_calibration.json` (`9,161` bayt), `internet_test_animals_3x3x5/` (`46` dosya), `mining_cattle_candidates.json` (`1,058,885` bayt), `mining_d1_top_mud.png` (`3,759,044` bayt), `mining_d1_top_straw_1.png` (`4,714,056` bayt), `mining_d1_top_straw_2.png` (`4,615,398` bayt), `mining_d2_top_mud.png` (`4,566,477` bayt), `mining_d2_top_straw_1.png` (`5,347,547` bayt), `mining_d2_top_straw_2.png` (`5,349,812` bayt), `occlusion_phone_test_animals/` (`10` dosya), `open_set_calibration.json` (`1,420` bayt), `open_set_calibration.md` (`3,322` bayt), `orb_threshold_validation_calibration.json` (`976` bayt), `phone_test_animals/` (`18` dosya), `phone_test_animals_d5_cats/` (`6` dosya), `qa/` (`44` dosya), `quality_calibration.json` (`13,674` bayt), `quality_calibration.md` (`3,648` bayt), `segmentation_d2_report.json` (`891` bayt), `segmentation_d2_report.md` (`1,510` bayt), `segmentation_failures/` (`1` dosya), `species_classifier_eval.json` (`3,971` bayt), `species_gate_unseen_test_report.json` (`50,011` bayt), `species_ood_eval.json` (`508` bayt), `splits_summary.md` (`2,114` bayt), `tables/` (`22` dosya)

### `references/` — 1 üst düzey öğe
- **Amaç:** İndirilen `5` akademik referans PDF makalesi (`references/papers/`).
- **İçerik:** `papers/` (`5` dosya)

### `logs/` — 1 üst düzey öğe
- **Amaç:** Uygulama çalışma zamanı günlüğü (`zooid.log`).
- **İçerik:** `zooid.log` (`1,505` bayt)

### `data/` — 8 üst düzey öğe
- **Amaç:** Veri katmanı: `raw/` (`29.152` gerçek görüntü — ASLA değiştirilmez), `splits/` (`25` bölme JSON'u), `database/` (`mabis_features.db` + `-wal`), `uploads/` (pasaport/ihbar medyası), `external/` (küratörlü kirlilik veri seti), `cache/`, `processed/`, `downloads/`.
- **İçerik:** `cache/` (`2` dosya), `database/` (`2` dosya), `downloads/` (ham/büyük veri dizini), `external/` (ham/büyük veri dizini), `processed/` (`1` dosya), `raw/` (ham/büyük veri dizini), `splits/` (`25` dosya), `uploads/` (`478` dosya)

