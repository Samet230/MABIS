# 🐾 MABIS (ZooID) v2.0 — Çoklu Tür Hayvan Biyometrik Kimliklendirme ve CBS Sistemi

[![Python 3.12](https://img.shields.io/badge/python-3.12-blue.svg)](https://www.python.org/downloads/)
[![License: MIT](https://img.shields.io/badge/License-MIT-emerald.svg)](LICENSE)
[![Tests: 281/281](https://img.shields.io/badge/tests-281%2F281%20passing-brightgreen.svg)](tests/)
[![Architecture: Variant A Classical CV](https://img.shields.io/badge/architecture-Variant%20A%20(ORB%2BSIFT%2BRANSAC)-orange.svg)](src/)
[![Mobile: Kotlin + Compose](https://img.shields.io/badge/mobile-Kotlin%20%2B%20Compose%20%2B%20osmdroid-purple.svg)](mobile/)

**MABIS (ZooID)**, sığır burun izi deseni (*muzzle dermatoglyphics*), köpek burun ucu ve kedi yüz morfolojisi üzerinden **derin öğrenme kullanmadan (Varyant A — saf klasik bilgisayarlı görü ve klasik makine öğrenmesi)** 1:N kimliklendirme, 1:1 doğrulama, pasaport yönetimi ve canlı CBS harita/ihbar takibi sunan uçtan uca bir sistemdir.

---

## ✨ Öne Çıkan Özellikler (v2.0)

- **Klasik Hibrit Eşleştirici (`ORB + SIFT + RANSAC`):** Her hayvandan `3` farklı kaliteli kare kaydedilir (`animal_records` + `zlib` sıkıştırılmış `animal_aux_features`). Dokunulmamış test setinde sığır **`%100,0`** Rank-1 (`AUROC = 1,0000`), kedi **`%97,14`** Rank-1 (`DIR = %91,43`), köpek **`%54,29`** Rank-1 (`%0,0` FAR); canlı FastAPI `75/75` testinde sığır **`%92`** ve kedi **`%92`**.
- **3 Sınıflı Saf Görsel Tür Kapısı + 3 Altuzaylı `PCA OOD`:** Boyut/çözünürlük kısayollarından arındırılmış `696-D` `LinearSVC_Calibrated` (**`%98,15`** doğruluk, `30/30` çözünürlük değişmezliği, `0,0256 ms/görüntü`) ve cansız nesneler için **`9/9` nötr ret**.
- **İki Aşamalı Büyükbaş Burun Kirliliği Kapısı:** `189-D` `occlusion_features_v1` + `RandomForest_Shallow` (`τ = 0,59`, **`ROC-AUC = 0,8986`**) + fiziksel saman/çamur koruyucu (`D1_val` yanlış reddi **`%47,39 → %7,09`**).
- **Kayıt İçi Aynı-Birey Tutarlılık Kapısı v2:** `SHA-256 + dHash + MAE` yineleme engeline ek olarak sığırda `hybridMean ≥ 0,0091` (**`%100/%100/%100`**), köpek (`HistGradientBoosting_Reg`) ve kedide (`RandomForest_Shallow`) `51-D` klasik ikili öznitelikler + **`connected_with_floor`** graf kuralı (kedi `AUROC = 0,9425`, `1+1+1` ret `%97,6`; köpek `AUROC = 0,8398`, `2+1` ret `%82,2`, `1+1+1` ret `%96,1`).
- **Islak Burun Parlaması Bastırma:** E4 kök-neden analizinde D2 hatalarının `%67,1`'i olan parlama için `HSV + ≤%2,5 alan + Telea inpainting` (`D2 ORB +3,33 puan`, `D1 %0 gerileme`).
- **Üç Katmanlı Ürün Mimarisi:** `12` router altında **`68` OpenAPI uç noktalı FastAPI** arka ucu (`SQLite WAL`, `17` tablo, `os.stat` önbellek tazeleme, `PBKDF2`, `HS256 JWT`, `X-Admin-Key`), **Flask** hızlı test paneli (`:5000`) ve **Kotlin / Jetpack Compose + CameraX + `osmdroid`** Android istemcisi (Bireysel, Kurumsal, Root yönetici rolleri).

---

## 📊 Veri Setleri ve İndirme Bağlantıları (Toplam `29.152` Doğrulanmış Gerçek Görüntü)

> **Önemli Not (YMH463 Teslimi):** Kullanılan tüm veri setleri internet üzerindeki açık/ücretsiz bilimsel kaynaklardan alınmıştır; bu nedenle kod arşivinde (`230541096_YMH463_Kodlar.zip`) ve Git deposunda **veri setlerinin kendisi yer almamaktadır** (`/data/`, `/results/` hariç tutulmuştur). Ayrı bir `VeriSeti.zip` dosyası yerine aşağıdaki orijinal indirme bağlantıları paylaşılmıştır. *(Yalnızca `tests/fixtures/` altında `pytest` regresyon doğrulaması için `6` küçük test karesi bulunur.)*

| ID | Tür | Veri Seti Adı | Birey | Görüntü | Kullanım Rolü | Kaynak / İndirme Bağlantısı (URL) |
| :-: | --- | --- | ---: | ---: | --- | --- |
| **D1** | Sığır | **Beef Cattle Muzzle/Noseprint Database** *(Xiong, Li & Erickson, 2022)* | 268 | 4.923 | Ana geliştirme, kapalı-küme (`E1`), açık-küme (`E3`), hata analizi (`E4`), hibrit eşik ve sığır tutarlılık doğrulaması (`619,94 MB`, kırpılmış makro burun görüntüleri) | https://zenodo.org/record/6324361<br>DOI: `10.5281/zenodo.6324361` |
| **D2** | Sığır | **Pakistan Cattle Biometrics — Cows Frontal Face Dataset** *(Ahmed, Frnda, Waqas & Khan, 2024)* | 459 *(280 ≥4 foto)* | 2.847 | Etki alanı kayması (`E2`), otomatik burun segmentasyonu (`120/120`), ıslak parlama analizi (`%67,1`) ve saman/çamur kirlilik madenciliği (`~12,98 GB` tam yüz) | https://zenodo.org/records/10535934<br>DOI: `10.5281/zenodo.8377921`<br>Makale: https://www.ncbi.nlm.nih.gov/pmc/articles/PMC10869238/ |
| **D4** | Köpek | **DogFaceNet** *(Mougeot, Li & Jia, 2019)* | 1.393 *(1.205 ≥4 foto)* | 8.363 | 3 sınıflı tür kapısı, hibrit eşleştirme testi ve köpek tutarlılık v2 modeli (`72,16 MB`, hizalı `224×224` yüzler) | https://zenodo.org/record/12578449<br>Kod: https://github.com/GuillaumeMougeot/DogFaceNet |
| **D5** | Kedi | **Cat Individual Images** *(derleyen: Tzu-Yuan Lin, CC BY 4.0)* | 509 geçerli *(ham: 518)* | 13.019 geçerli *(ham: 13.536)* | 3 sınıflı tür kapısı, kedi yüz tanıma, hibrit eşleştirme ve kedi tutarlılık v2 modeli (`860` bozuk/video/HEIC dosya ayıklandı) | Kaggle: *Cat Individual Images* (`timost1234/cat-individuals`)<br>Dizin: https://github.com/DariaKern/IndividualAnimalRe-IDDatasets |

### Veri Seti Hazırlama ve Türetilmiş Küçük Kümeler
- **Ham Veri Standardı:** İndirilen `D1/D2/D4` arşivleri [scripts/convert_dataset.py](scripts/convert_dataset.py) ile, `D5` kedi arşivi ise [scripts/convert_d5_cat_dataset.py](scripts/convert_d5_cat_dataset.py) ile `data/raw/<species>/<animal_id>/img_NNN.jpg` yapısına dönüştürülür; birey-ayrık `train/val/test` bölmeleri [scripts/make_splits.py](scripts/make_splits.py) ve [scripts/make_cat_d5_splits.py](scripts/make_cat_d5_splits.py) ile üretilir.
- **Sığır Burun Kirliliği Kümesi (`390` görüntü):** Dışarıdan yeni veri indirilmeden yerel `D1+D2` arşivindeki `7.770` sığır görüntüsünden [scripts/mine_cattle_occlusion_candidates.py](scripts/mine_cattle_occlusion_candidates.py) ve [scripts/curate_verified_local_occlusion_set.py](scripts/curate_verified_local_occlusion_set.py) ile görsel doğrulamayla türetilmiştir (`124` kapanmış + `266` temiz).
- **Bağımsız Saha Test Seti (`3×3×5 = 45` fotoğraf, sıfır örtüşme):**
  - Sığır (`3` birey × `5`, `CC BY 4.0`): https://zenodo.org/records/7988559 (DOI: `10.5281/zenodo.7988559` — *Muzzle Cow New Dataset*)
  - Köpek (`Commander`, `Sunny`, `Major`) & Kedi (`Larry`, `Palmerston`, `Gladstone`): açık lisanslı **Wikimedia Commons** (https://commons.wikimedia.org) kategorileri.
- **Kapsam Dışı Tutulanlar:** *OpenCows2020* (https://data.bris.ac.uk/data/dataset/10m32xl88x2b61zlkkgz3fml17) ve *Cows2021* (https://arxiv.org/abs/2105.01938) üstten vücut/ten deseni verisi olduğundan; *PetFace* (https://arxiv.org/abs/2407.13555) ise ölçeği (`1M+` görüntü) nedeniyle bu çalışma kapsamı dışında bırakılmıştır.

**Proje Bilgisi:** Öğrenci No: `230541096` • Ders: `YMH463`

---

## 🛠️ Kurulum ve Çalıştırma

### 1. Ortam Kurulumu
```bash
git clone https://github.com/Samet230/MABIS.git
cd MABIS

python -m venv .venv
# Windows:
.venv\Scripts\activate
# Linux/macOS:
source .venv/bin/activate

pip install -r requirements.txt
cp .env.example .env
```
`.env` dosyasında `ZOOID_ADMIN_KEY` değerini güçlü bir anahtarla güncelleyin (isteğe bağlı olarak `STORAGE_BACKEND=supabase` ve Supabase bilgilerinizi tanımlayabilirsiniz).

### 2. FastAPI Sunucusu (`:8000`) — Ana Üretim Arka Ucu
```bash
python -m uvicorn api.main:app --host 0.0.0.0 --port 8000
```
Etkileşimli OpenAPI dokümantasyonu: `http://127.0.0.1:8000/docs`

### 3. Flask Web Test Paneli (`:5000`)
```bash
python -m src.web.app
```

### 4. Android Uygulaması (`mobile/`)
- Android Studio ile `mobile/` dizinini açın veya komut satırından derleyin:
```bash
cd mobile
./gradlew testDebugUnitTest   # Windows: .\gradlew.bat testDebugUnitTest
```
- USB ile test için:
```bash
adb reverse tcp:8000 tcp:8000
adb reverse tcp:5000 tcp:5000
```

---

## 🧪 Testleri Çalıştırma

```bash
# Python birim ve entegrasyon testleri (40 modül, 205/205 geçen test)
pytest -q

# Android JVM birim testleri (15 paket, 76/76 geçen test)
cd mobile && ./gradlew testDebugUnitTest
```

---

## 📂 Proje Dizin Yapısı

```text
MABIS/
├── main.py                      # CLI giriş noktası
├── configs/                     # Tek doğruluk kaynağı 5 YAML yapılandırması
├── src/                         # Biyometrik çekirdek (58 Python dosyası, 12 alt paket)
│   ├── data/                    # Dönüştürme, bölme ve sentetik benchmark
│   ├── database/                # SQLite WAL (17 tablo), AdminStore, SupabaseClient
│   ├── enrollment/              # Çoklu kare kayıt + tutarlılık kapısı v2 (51-D)
│   ├── evaluation/              # Biyometrik metrikler, E4 hata analizi, grafikler
│   ├── experiments/             # E1–E4 protokolleri ve ablasyon
│   ├── features/                # LBP, GLCM, ORB, SIFT, Hibrit, 696-D Tür, 189-D Kirlilik
│   ├── matching/                # Kosinüs/Chi2, RANSAC ve Hibrit eşleştirici
│   ├── preprocessing/           # HSV+Telea parlama bastırma, CLAHE, tür + PCA OOD
│   ├── quality/                 # QualityGate, iki aşamalı sığır kirlilik kapısı
│   ├── segmentation/            # Sığır/köpek/kedi ROI yönlendirici + Haar cascade
│   ├── utils/                   # Config, güvenlik (PBKDF2/JWT/RBAC), medya, geo
│   └── web/                     # Flask yönetim paneli (:5000)
├── api/                         # FastAPI servis katmanı (16 dosya, 12 router, 68 uç nokta)
├── mobile/                      # Android Kotlin/Compose (61 ana + 15 test .kt)
├── models/                      # 5 eğitilmiş klasik .joblib modeli + 3 meta JSON
├── scripts/                     # 17 veri, kirlilik, tutarlılık v2 ve QA betiği
├── notebooks/                   # 5 eğitim, karışıklık analizi ve kalibrasyon betiği
├── tests/                       # 41 dosya (40 test_*.py — 205/205 pytest) + fixtures/
├── docs/                        # Makale (MD/PDF), 18 slayt sunum (HTML/PDF), raporlar
├── references/papers/           # 5 akademik referans PDF'i
├── pytest.ini                   # pytest ayarları
├── requirements.txt             # Varyant A uyumlu Python bağımlılıkları
└── .env.example                 # Gizli anahtar içermeyen çevre değişkeni şablonu
```

---

## 📚 Başlıca Dokümanlar

- [Akademik Makale (MD)](docs/MABIS_ZooID_Akademik_Makale.md) • [Akademik Makale (PDF)](docs/MABIS_ZooID_Akademik_Makale.pdf)
- [18 Slaytlık Proje Sunumu (HTML)](docs/MABIS_ZooID_Proje_Sunumu.html) • [Sunum (PDF)](docs/MABIS_ZooID_Proje_Sunumu.pdf) • [Konuşma Notları, Grafik Rehberi & Sözlük](docs/MABIS_ZooID_Sunum_Konusma_Notlari.md)
- [Detaylı Proje Anlatım Raporu](docs/MABIS_DETAYLI_PROJE_ANLATIM_RAPORU.md)
- [Proje Dizin ve Kod Dosyaları Raporu](docs/MABIS_PROJE_DIZIN_VE_KOD_DOSYALARI_RAPORU.md)
- [Veri Seti Notu](docs/DATASET.md) • [Mimari](docs/ARCHITECTURE.md) • [AGENTS.md](AGENTS.md)

---

## 📄 Lisans

Bu proje **MIT** lisansı ile korunmaktadır.
