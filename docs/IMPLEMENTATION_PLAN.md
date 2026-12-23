# Uygulama Planı (IDE / AI Ajanı İçin)
## ZooID (MABIS) — Sığır Odaklı Biyometrik Kimlik Sistemi: Python çekirdek + FastAPI + Android istemci

**Versiyon:** 1.0
**Süre:** 8 hafta, iki hat: (A) araştırma + çekirdek hat, (B) API + mobil
**İlişkili dokümanlar:** AGENTS.md, REQUIREMENTS.md, ARCHITECTURE.md, DATASET.md, METHOD.md, EVALUATION.md, REFERENCES.md

---

## 0. Bu Plan Nasıl Kullanılır (ajan için)

**Okuma sırası:** AGENTS.md → REQUIREMENTS.md → ARCHITECTURE.md → DATASET.md → METHOD.md → EVALUATION.md → bu plan.

**Çalışma kuralları**
1. Fazları ve görevleri sırayla yap. Her görevin bir kimliği (T0.1, T1.2 ...) ve **kabul kriteri** vardır; kabul kriteri sağlanmadan sonraki göreve geçme.
2. Belirsiz bir şey varsa varsayım yapıp sessizce ilerleme, kullanıcıya kısa bir soru sor. Açık kararlar Bölüm 12'de.
3. **Sürüm ve API uydurma.** Bir kütüphane eklerken güncel kararlı sürümü resmi kaynaktan (PyPI, Maven Central, Google Maven, resmi dokümantasyon) doğrula, sabitle (`requirements.txt`, `libs.versions.toml`). Hafızandan sürüm numarası veya API adı yazma.
4. **Sayı uydurma.** Hiçbir metrik, eşik veya süre "örnek" diye yazılmaz. Her sonuç `results/` altında bir dosyaya yazılır; makale ve raporlar yalnızca bu dosyalardan alıntılar.
5. **Test setini ayar için kullanma.** Parametre ve eşik seçimi yalnızca validation alt kümesinde yapılır.
6. **`data/downloads/` ve `data/raw/` salt okunurdur.** Üzerine yazma, silme, taşıma yok.
7. Her görev sonunda Bölüm 11'deki "Bitti sayılma ölçütü"nü uygula.
8. Çelişki halinde öncelik: kullanıcının son talimatı > bu plan > REQUIREMENTS.md > diğer dokümanlar. Çelişkiyi kullanıcıya bildir.

**Kritik uyarılar**
- Zenodo D1 setini kullanan yayımlanmış bir çalışma **yinelenen kimlik listesi** paylaşmıştır (aynı hayvan birden fazla ID ile kayıtlı olabilir). Bölme yapmadan önce kullanıcıdan bu listeyi iste ve uygula; aksi halde train/test sızıntısıyla şişmiş doğruluk çıkar.
- Klasik yöntemlerle literatürde raporlanan aralık %75–93'tür; ticari seviye (%98+) beklenmez. Sonuçları olduğu gibi raporla.
- Benzerlik skoru kalibre edilmiş bir olasılık değildir. Arayüzde "güven %" yazma; "benzerlik skoru" ve karar etiketi (Eşleşti / Belirsiz / Kayıtsız) göster.

---

## 1. Kararlar

| Durum | Karar |
|---|---|
| **Kilitli** | Backend: Python (OpenCV, scikit-image, scikit-learn) + FastAPI |
| **Kilitli** | Varsayılan yöntem Varyant A (yalnızca klasik). Varyant B (hazır modelden öznitelik) yalnızca kullanıcı ders sorumlusundan izin aldığını açıkça söylerse |
| **Kilitli** | Tür: sığır (P0), köpek (P1), kedi (P2). Manda kapsam dışı |
| **Kilitli** | Android öncelikli ince istemci; uygulama açılışında mod seçimi (Büyükbaş / Sokak Hayvanı / ikisi) |
| **Kilitli** | Öncelikler: akıcılık (kasmama) ve güvenlik |
| **Kilitli** | Veri: D1 ve D2 kullanıcı tarafından indirildi; ham veri salt okunur |
| **Varsayım (kullanıcı onayı bekler)** | Mobil: Kotlin + Jetpack Compose + CameraX + OpenCV Android. Kullanıcı başka bir yol seçerse yalnızca Bölüm 6 ve mobil görevler (T0.7, T1.5-1.6, T2.3-2.5, T3.5-3.6, T4.6, T5.4-5.5, T6.3-6.4) değişir; backend etkilenmez |
| **Açık** | Varyant B izni, D3 yerel veri, şifreleme/parola paketleri onayı, test cihazının Android sürümü (minSdk), TÜRKVET küpe numarası biçimi (Bölüm 12) |

---

## 2. Depo Yapısı

```
zooid/
├── AGENTS.md
├── docs/                    # PRD, REQUIREMENTS, ARCHITECTURE, DATASET, METHOD, EVALUATION, REFERENCES, bu plan, DECISIONS.md
├── configs/                 # preprocess.yaml, quality.yaml, features.yaml, thresholds.yaml (eşiklerin TEK kaynağı)
├── data/
│   ├── downloads/           # indirilen orijinaller (salt okunur)
│   ├── raw/                 # DATASET.md standardına göre standartlaştırılmış kopya (salt okunur)
│   ├── processed/           # ön işlenmiş / ROI'ye kırpılmış
│   ├── splits/              # E1/E3 bölme dosyaları (sabit seed)
│   └── store/               # çalışma zamanı veritabanı ve yüklenen görüntüler (git dışı)
├── src/
│   ├── preprocessing/  segmentation/  quality/  features/
│   ├── matching/  database/  evaluation/  common/
├── api/                     # FastAPI: main.py, routers/, schemas.py, security.py, deps.py
├── scripts/                 # data_audit.py, convert_dataset.py, make_splits.py, calibrate_quality.py,
│                            # run_ablation.py, run_e1.py, run_e2.py, run_e3.py, make_report_assets.py
├── mobile/                  # Android Studio projesi (Kotlin)
├── notebooks/
├── tests/
├── results/                 # tüm deney çıktıları (makalenin tek veri kaynağı)
└── requirements.txt
```

`data/store/`, anahtar/imza dosyaları, `.env` ve model/veri dosyaları `.gitignore`'a eklenir.

---

## 3. Mimari Özeti

- **Çekirdek** (`src/`): istemciden bağımsız saf Python. Kalite kapısı, ön işleme, segmentasyon, öznitelik, eşleştirme, veritabanı, değerlendirme.
- **API** (`api/`): yalnızca `src/` modüllerini çağırır; görüntü işleme mantığı içermez.
- **Mobil** (`mobile/`): ince istemci. Kamera, cihaz üstü kalite kapısı (anında geri bildirim), küçültüp yükleme, sonuç gösterimi. Tanıma kararı sunucuda verilir; **sunucu kalite kapısı son hakemdir.**
- **Eşik tutarlılığı:** Kalite eşikleri `configs/quality.yaml` içinde tek kaynaktır; mobil uygulamaya derleme sırasında bir betikle kopyalanır. Python ve Android aynı örnek görüntülerde aynı kararı vermelidir (T2.4).

---

## 4. Faz Planı

### F0 — Hafta 1: Kurulum, veri denetimi, kararlar

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T0.1 | Python ortamı: `venv`, sabitlenmiş `requirements.txt`, `pytest` kurulumu | `requirements.txt`, `pytest.ini` | Temiz ortamda `pip install -r requirements.txt` ve `pytest` çalışır |
| T0.2 | Veri denetimi: D1 ve D2 için hayvan sayısı, görüntü sayısı, çözünürlük dağılımı, bozuk dosyalar, klasör/etiket yapısı, (varsa) kamera bilgisi ve D2'deki kirli burun etiketlemesi; D1 yinelenen kimlik listesiyle çapraz kontrol | `scripts/data_audit.py`, `results/data_audit.md` + `.json` | Rakamlar dosyada; DATASET.md'deki "doğrulanacak" alanları bu rakamlarla doldurulabilir durumda |
| T0.3 | Standartlaştırma: `data/downloads/` → `data/raw/<species>/<animal_id>/img_NNN.jpg` (kopya/hardlink, taşıma değil) | `scripts/convert_dataset.py` | Sayılar T0.2 ile eşleşir; orijinal dosyalar değişmemiş (sayı ve toplam boyut kontrolü) |
| T0.4 | Bölme dosyaları: E1 (birey-içi %75/%25, validation için her bireyden 1 galeri görüntüsü, seed 0/1/2) ve E3 (bireylerin %20'si "bilinmeyen", birey bazlı); en az 4 görüntü kuralı; D1 yinelenen kimlikleri birleştirilmiş | `scripts/make_splits.py`, `data/splits/*.json` | Aynı seed aynı çıktıyı üretir (hash testi); test sorguları validation/galeri ile kesişmez (assert); elenen hayvan sayısı raporlanır |
| T0.5 | Karar kapısı: Varyant A/B, test cihazının Android sürümü, şifreleme/parola paketleri, TÜRKVET küpe no biçimi; kullanıcıdan cevap al | `docs/DECISIONS.md` | Kararlar dosyada; cevaplanmayanlar "açık" olarak işaretli |
| T0.6 | FastAPI iskeleti: `/health`, `/quality` (şimdilik stub), yapılandırma, günlükleme (kişisel veri/görüntü içeriği yok), CORS kapalı | `api/main.py`, testler | `uvicorn` ile ayağa kalkar; `/health` 200 döner; test geçer |
| T0.7 | Android proje iskeleti: Kotlin, Jetpack Compose, Navigation Compose, `libs.versions.toml`, debug/release build türleri | `mobile/` | `./gradlew assembleDebug` temiz; debug APK Redmi 10'da açılır |

### F1 — Hafta 2: Ön işleme, segmentasyon, kalite kapısı, tasarım sistemi

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T1.1 | `preprocess()` (gri, CLAHE, medyan, hedef boyut); parametreler `configs/preprocess.yaml` | `src/preprocessing/`, birim testleri | Deterministik; boyut/dtype sözleşmesi testle doğrulanmış |
| T1.2 | Kalite kapısı (Python referans): bulanıklık (Laplacian varyansı), parlaklık, minimum çözünürlük, ROI-kadraj kontrolü; eşikler config'ten. `scripts/calibrate_quality.py` D1/D2 örnekleminde metrik dağılımlarını çıkarır | `src/quality/gate.py`, `configs/quality.yaml`, `results/quality_calibration.md` | Eşikler dağılımlara bakılarak seçilmiş ve gerekçelendirilmiş (varsayılan sihirli sayı yok); iyi/kötü örnek görselleri raporda |
| T1.3 | `segment_roi(image, species="cattle")`: D1 için doğrulama/normalizasyon; D2 için tam yüzden burun ROI'si (eşikleme + kontur, başarısızlık bayrağı) | `src/segmentation/`, `results/segmentation_failures/` | D2 örnekleminde başarı oranı ölçülüp raporlanmış; başarısız örnekler kaydedilmiş |
| T1.4 | Görsel QA ızgarası: her set için 20 örnek önce/sonra | `scripts/qa_grid.py`, `results/qa/` | Kullanıcıya gösterilebilir görseller üretilmiş |
| T1.5 | Tasarım sistemi (`ui/theme`, `ui/components`): renk tokenları, tipografi, boşluk, köşe yarıçapı; bileşenler: PrimaryButton, GhostButton, ModeCard, StatusChip, LabeledField, SegmentedToggle, CornerBracketFrame, BottomNav. Emoji yok, tek çizgi ikon seti | `mobile/.../ui/` | Debug "bileşen galerisi" ekranı tüm bileşenleri gösterir |
| T1.6 | Mod seçimi: ModeSelectScreen (Büyükbaş / Sokak Hayvanı / "ikisini de kullanıyorum"); seçim DataStore'da kalıcı; kök navigasyon moda göre grafik seçer; ayarlardan "Modu Değiştir" | `ui/screens/mode/` | Uygulama yeniden açılınca seçim hatırlanır; mod değişimi çalışır |

### F2 — Hafta 3: Öznitelik çıkarımı, kamera

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T2.1 | Çıkarıcılar: LBP, GLCM, SIFT, ORB; ortak arayüz `extract_features(roi, method)`; parametreler METHOD.md'den `configs/features.yaml`'a | `src/features/`, birim testleri | Histogram tabanlı yöntemler sabit uzunlukta vektör verir; anahtar nokta tabanlılar için biçim sözleşmesi testli |
| T2.2 | Ablasyon (küçük alt küme): METHOD.md Bölüm 5'teki 5 kombinasyon | `scripts/run_ablation.py`, `results/ablation.csv` + `.md` | Seçim yalnızca validation sonucuna dayanır; test sorgularına dokunulmaz |
| T2.3 | Kamera ekranı: CameraX + Compose viewfinder, `CornerBracketFrame` kılavuzu, dokunarak odak, torch, tam çözünürlük çekim, izin akışı, yaşam döngüsü | `ui/screens/` + `camera/` | Redmi 10'da önizleme gözle kasmadan akar; dokunarak odak çalışır |
| T2.4 | Cihaz üstü kalite kapısı (OpenCV Android): bulanıklık/parlaklık/kadraj; analiz ana iş parçacığında değil, kare hızı sınırlı; kullanıcıya neden gösterilir; eşikler `quality.yaml`'dan | `quality/` | Sabit test görüntüleri kümesinde Python ve Android kararları örtüşür |
| T2.5 | Yükleme hazırlığı: kırp, yeniden boyutlandır, JPEG sıkıştır | `camera/` | Yüklenen dosya boyutu ve süre ölçülüp kaydedilir |

### F3 — Hafta 4: Veritabanı, eşleştirme, kayıt

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T3.1 | SQLite şeması, göç betiği, `register()` | `src/database/` | Şema testleri; her şablonda yöntem adı ve sürümü kayıtlı |
| T3.2 | Eşleştirme: `identify()` (1:N), `verify()` (1:1); Ki-kare/kosinüs config'ten; çoklu şablon birleştirme; skor normalizasyonu | `src/matching/` | Birim testleri; sentetik örneklerde beklenen sıralama |
| T3.3 | E1 çalıştırıcı: galeri ve sorgu bölme dosyalarından, 3 seed | `scripts/run_e1.py`, `results/e1_*.json` | Rank-1, precision/recall/F1, confusion matrix üretilir; sayılar dosyalarda |
| T3.4 | API: `/quality` (gerçek), `/register`, `/identify`, `/verify`; pydantic şemaları, hata modeli; çift kayıt kontrolü | `api/routers/`, `tests/` | TestClient testleri geçer |
| T3.5 | Mobil API istemcisi: OkHttp + serileştirme, zaman aşımı, idempotent isteklerde yeniden deneme, hata modeli | `data/api/` | Sahte sunucuyla birim testleri geçer |
| T3.6 | Kayıt akışı: resmi küpe no ve sistem biyometrik ID ayrı alanlar; ad, durum, ırk; çoklu kare (N≥5 kaliteli) | `ui/screens/register/` | Uçtan uca: telefondan kayıt → sunucuda kayıt görünür |

### F4 — Hafta 5: Doğrulama, open-set, arama

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T4.1 | Doğrulama metrikleri: FAR/FRR/EER, DIR@FAR (%1 ve %0,1), AUROC | `src/evaluation/metrics.py` | Elle hesaplanmış küçük örneklerle birim testleri |
| T4.2 | Eşik kalibrasyonu: yalnızca validation alt kümesinde, sabit FAR hedefiyle; iki eşik (Eşleşti / Belirsiz / Kayıtsız) | `configs/thresholds.yaml`, `results/threshold_calibration.md` | Test sorguları hiçbir yerde kullanılmaz |
| T4.3 | Open-set: `identify` sonucunda `decision` ve `known` alanları; E3 çalıştırıcı | `scripts/run_e3.py`, `results/e3_*` | DIR@FAR ve AUROC sonuç dosyalarında |
| T4.4 | E1 tam çalıştırma, 3 seed ortalama ± standart sapma; Tablo 1 ve 2 otomatik üretimi | `results/e1_summary.*` | Tablolar sonuç dosyalarından türetilmiş |
| T4.5 | (P1) Köpek: D4 çözünürlük kontrolü; burun kırpması yeterliyse hat, değilse bulguyu rapora yaz | `results/dog_feasibility.md` | Karar ölçüme dayalı ve yazılı |
| T4.6 | Arama ve sonuç ekranı: tek kare çekim, "Kimliği Doğrula & Ara"; sonuç kartı | `ui/screens/search/` | Uçtan uca arama çalışır; bilinmeyen hayvan "Kayıtsız" döner |

### F5 — Hafta 6: Aktarım testi, güvenlik, kayıtlar

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T5.1 | E2: parametreler ve eşik D1'de belirlenir, D2'de değiştirilmeden test edilir; ters yön de | `scripts/run_e2.py`, `results/e2_*` | Tablo 3 sonuç dosyalarından |
| T5.2 | E4: D2 alt kümeleri (kamera türü, temiz/kirli burun; etiket varsa) | `results/e4_*` | Etiket yoksa bu durum raporlanır |
| T5.3 | API güvenliği: kimlik doğrulama, roller, hız sınırı, yükleme doğrulaması, denetim günlüğü | `api/security.py`, testler | Yetkisiz istek 401/403, aşırı boyut 413, hız sınırı 429 testleri geçer |
| T5.4 | Kayıtlar ekranı: liste, arama/filtre, detay ekranı, onaylı silme | `ui/screens/records/` | Onaysız silme mümkün değil |
| T5.5 | Güvenli istemci: Keystore şifreli depo, sertifika sabitleme, cleartext debug yalnızca | `security/`, manifest | Bölüm 7'deki mobil maddeler işaretli |

### F6 — Hafta 7: Hata analizi, performans, APK

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T6.1 | Hata analizi: yanlış eşleşmeleri kategorilere ayır | `results/error_analysis.md` | Kategori tablosu ve örnek görseller |
| T6.2 | Backend performans ölçümü: p50/p95 gecikme, CPU işlerinin API döngüsünü bloklamadığının doğrulanması | `results/perf_backend.md` | Ölçüm yöntemi ve sonuçlar yazılı |
| T6.3 | Mobil performans ölçümü: önizleme akıcılığı, cihaz üstü kalite kapısı süresi, yükleme süresi, APK boyutu | `results/perf_mobile.md` | Tekrarlanabilir ölçüm yöntemi yazılı |
| T6.4 | Release derleme: R8 küçültme, `arm64-v8a`, imza anahtarı repo dışında | `mobile/` release | Redmi 10'da kurulur ve çalışır |
| T6.5 | Güvenlik gözden geçirme: Bölüm 7 listesi madde madde; bağımlılık güvenlik taraması | `results/security_review.md` | Açık kalan maddeler gerekçesiyle yazılı |
| T6.6 | (Bonus) D3 yerel telefon verisiyle saha testi | `results/e5_*` | Veri yoksa atlanır |

### F7 — Hafta 8: Makale, demo, teslim

| ID | Görev | Çıktı | Kabul kriteri |
|---|---|---|---|
| T7.1 | Rapor varlıkları: `results/` içinden tablo/şekil üretimi (PNG/CSV/LaTeX) | `scripts/make_report_assets.py` | Makaledeki her sayı sonuç dosyasına izlenebilir |
| T7.2 | Makale iskeleti (IMRaD) ve Sonuçlar bölümü taslağı | `docs/PAPER_OUTLINE.md` | Her iddianın karşısında kaynak veya sonuç dosyası var |
| T7.3 | Demo senaryosu | `docs/DEMO.md` | Senaryo baştan sona prova edilmiş |
| T7.4 | README ve kurulum kılavuzu, APK teslimi | `README.md` | Temiz makinede talimatlarla kurulum yapılabilir |

---

## 5. Teknik Şartnameler

### 5.1 API Sözleşmesi
Kimlik doğrulama: `Authorization: Bearer <token>` (`/health` hariç). Hatalar: `{"error": {"code": "...", "message": "..."}}`.
Uç noktalar:
- `GET /health`
- `POST /quality` (multipart: image)
- `POST /register` (multipart: species, images[]>=N, status, official_tag_no?, name?, breed?)
- `POST /identify` (multipart: species, image)
- `POST /verify` (multipart: biometric_id, image)
- `GET /animals`, `GET /animals/{biometric_id}`, `PATCH /animals/{biometric_id}`, `DELETE /animals/{biometric_id}`

### 5.2 Veritabanı Şeması (SQLite)
- `users(id, username UNIQUE, password_hash, role, created_at)`
- `animals(biometric_id PK, species, official_tag_no NULL UNIQUE, name NULL, status, breed NULL, owner_user_id FK, created_at, updated_at, deleted_at NULL)`
- `templates(id PK, biometric_id FK, method, method_version, feature BLOB, image_path, quality JSON, created_at)`
- `audit_log(id PK, ts, user_id, action, target_id, result)`

### 5.3 Tasarım Sistemi & Tokenlar (Koyu Tema)
- Zemin: `#0d1211`, Kart: `#131a18`, Yükseltilmiş: `#1c2624`, Kenarlık: `#232b29`
- Metin: `#e7ece9`, İkincil: `#7c8985`, Pasif: `#5e6a66`
- Tek Accent: `#5ee6b8`, Vurgu üstü metin: `#08211a`
- Emoji yok, tek çizgi vektörel ikonlar.

---

## 6. Açık Kararlar (Bölüm 12)
1. Varyant B (Pretrained model izni)
2. Mobil teknoloji (Kotlin + Jetpack Compose + CameraX + OpenCV Android)
3. Test cihazı (Redmi 10 Android sürümü / minSdk)
4. D1 yinelenen kimlik listesi
5. D3 yerel veri (Elazığ çiftlik verisi)
6. Şifreleme ve parola hash kütüphaneleri
7. TÜRKVET küpe numarası biçimi
8. Köpek/kedi verisi (D4/D5)
