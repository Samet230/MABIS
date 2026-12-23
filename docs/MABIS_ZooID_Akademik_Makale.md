# MABIS (ZooID): Klasik Sayısal Görüntü İşleme Yöntemleriyle Çoklu Tür Hayvan Biyometrik Kimliklendirme, Tür Doğrulama, Hibrit Eşleştirme ve Mobil Saha Sistemi

**MABIS (ZooID): A Classical Digital Image Processing Framework for Multi-Species Animal Biometric Identification, Leak-Free Species Validation, Hybrid Keypoint Matching, and Mobile Field Deployment**

- **Sistem Adı:** ZooID / MABIS (*Multi-species Animal Biometric Identification System*)
- **Yöntem Kapsamı:** Varyant A (Yalnızca Klasik Sayısal Görüntü İşleme ve Klasik Makine Öğrenmesi — Derin Öğrenme / CNN Kullanılmamıştır)
- **Revizyon:** v2.0 (D5 Gerçek Kedi Entegrasyonu, 3 Sınıflı Tür Kapısı, Klasik Hibrit Eşleştirici ve Sığır Burun Kirliliği Kapısı ile Güncellenmiş Final Sürümü — 22 Aralık 2026)

---

## Özet

Hayvan kimliklendirmede yaygın olarak kullanılan kulak küpesi, dövme ve mikroçip gibi fiziksel yöntemler; düşme, tahrip edilme, sahtecilik, hayvan refahı ve maliyet açısından önemli sınırlamalar barındırmaktadır. Bu çalışmada, büyükbaş hayvanlarda (sığır) ve köpeklerde burun deseni (*muzzle dermatoglyphics*), kedilerde ise yüz morfolojisi üzerinden temassız, düşük maliyetli ve açıklanabilir kimliklendirme yapan **MABIS (ZooID)** sistemi tasarlanmış, uygulanmış ve dört veri seti üzerinde (`D1`, `D2`, `D4`, `D5` — toplam **29.152 gerçek görüntü**) kapsamlı biyometrik protokollerle değerlendirilmiştir. Ders ve proje kısıtları doğrultusunda yalnızca klasik yöntemler (**Varyant A**) kullanılmıştır: deterministik kalite kapısı, saf görsel 3 sınıflı tür sınıflandırıcı (`species_features_v1`, 696 boyut, `LinearSVC_Calibrated`) ile 3 altuzaylı `PCA` dağılım-dışı (OOD) cansız nesne koruması, ıslak burun parlaması bastırma (HSV bağlantılı bileşen maskelemesi + Telea inpainting), CLAHE kontrast iyileştirme, medyan filtreleme, tür bazlı ROI segmentasyonu, 4×4 ızgara uniform LBP (160-D), 16 seviyeli GLCM (72-D), LBP+GLCM füzyonu (232-D) ve yeni **Klasik Hibrit Eşleştirici (`ORB+RANSAC` + `SIFT+RANSAC`)**.

Gerçek sığır veri seti D1 (*Zenodo Beef Cattle*, 268 birey, 4.923 görüntü) üzerinde yürütülen kapalı-küme E1 protokolünde (3 bağımsız tohum, %75 galeri / %25 test) LBP yöntemi **%94,41 ± 0,79** Rank-1 doğruluk (Macro F1 = 0,9161), LBP+GLCM füzyonu ise **%92,43 ± 0,54** Rank-1 doğruluk ve en yüksek karar verilebilirlik indeksini (`d' = 1,08 ± 0,01`; `EER = %18,73`) elde ederek klasik yöntem literatüründeki %75–93 bandının üst sınırını aşmıştır. Kontrollü makro çekimden (D1) kontrolsüz mobil tam yüz çekimine (D2 Pakistan, 280 kalifiye birey, 2.457 görüntü) geçişte (E2) LBP+GLCM füzyonu (`%64,70 ± 0,53`) tek başına LBP'yi (`%57,15 ± 1,59`) **+7,55 puan** geride bırakmıştır. Açık-küme E3 protokolünde (2.010 test sorgusu) LBP+GLCM füzyonu `0,8653 ± 0,0078` AUROC ve `FAR = %1` kısıtında `%62,28 ± 1,18` DIR sağlamıştır. E4 hata analizi D2 sahasındaki hataların `%67,1`'inin ıslak burun parlamasından kaynaklandığını göstermiş; geliştirilen parlama bastırma filtresi D2 iç doğrulamada ORB başarımını `%86,67`'den `%90,00`'a (`+3,33` puan) çıkarmıştır.

v2.0 aşamasında gerçek kedi veri seti **D5** (*Cat Individual Images*, 509 birey, 13.019 geçerli JPEG/PNG görüntü) NTFS hardlink ile ek disk tüketmeden sisteme entegre edilmiştir. İlk denenen `species_features_v2` modelinde çözünürlük kısayol sızıntısı (`0/10`) tespit edilerek giderilmiş; yeniden eğitilen saf görsel **`species_features_v1 + LinearSVC_Calibrated`** modeli dokunulmamış 3 sınıflı test setinde (`N = 920`) **%98,15** doğruluk, **%98,06** Macro-F1, **30/30** çözünürlük değişmezliği, **6/6** telefon kedi kabulü ve `PCA OOD` ile **9/9** cansız nesne nötr reddi elde etmiştir. D5 kedi E1 testinde `ORB+RANSAC` **%93,33** Rank-1 (`d' = 1,44`, `EER = %13,33`) ve E3 açık-küme testinde `0,9619` AUROC üretmiştir. Yalnızca validation kümesinde kalibre edilen **Klasik Hibrit Eşleştirici (`ORB+SIFT+RANSAC`)** dokunulmamış test setinde (`35` bilinen / `20` yabancı) sığırda **%100,0 Rank-1 / 1,0000 AUROC / %0,00 EER**, kedide **%97,14 Rank-1 (+14,28 puan) / 0,9786 AUROC / %91,43 DIR (+20,00 puan)** ve köpekte **%54,29 Rank-1 (+17,15 puan) / %0,0 FAR** başarımına ulaşmıştır. Canlı FastAPI `POST /identify` üzerinden `75` ayrı sorgu fotoğrafıyla yürütülen uçtan uca doğrulamada doğru-bilinen tanıma oranı sığırda **`%60 → %92`**, kedide **`%32 → %92`** ve köpekte **`%12 → %20`** seviyesine yükselmiştir. Saha güvenliğini güçlendirmek için büyükbaş burunlarını saman/yem/çamur kapanmalarına karşı denetleyen iki aşamalı klasik **Burun Kirliliği / Kapanma Kapısı (`CattleMuzzleOcclusionDetector`, `189-D`, `RandomForest_Shallow`)** geliştirilmiştir; `7.770` yerel sığır görüntüsünden görsel doğrulamayla küratörlüğü yapılan birey-ayrık test setinde (`N = 71`) doğruluk `%73,24`'ten **`%83,10`**'a (`ROC-AUC = 0,8986`), temiz burun yanlış ret oranı `%33,33`'ten **`%12,50`**'ye, genel `D1_val` (`N = 268`) yanlış reddi ise `%47,39`'dan **`%7,09`**'a (`%4,10` saf ML) indirilmiştir. Ayrıca çoklu kare (`N ≥ 3`) kayıtlarda farklı bireylerin tek kimlik altında karıştırılmasını önleyen **Kayıt İçi Aynı-Birey Tutarlılık Kapısı v2** (`51-D` simetrik klasik ikili öznitelikler + `connected_with_floor` graf kuralı) ile sığırda `%100,0/%100,0/%100,0`, kedide (`RandomForest_Shallow`) `AUROC = 0,9425` (`1+1+1` ret `%97,6`, `2+1` ret `%90,9`), köpekte (`HistGradientBoosting_Reg`) `AUROC = 0,8398` (`1+1+1` ret `%96,1`, `2+1` ret `%82,2`, v1'e göre `+31,1` puan) başarımına ulaşılmıştır. Çekirdek motor; `17` SQLite tablosu, `68` uç noktalı FastAPI arka ucu (`205/205` geçen `pytest` testi) ve CameraX ile tam ekran `osmdroid` haritalı Android istemcisiyle (`76/76` geçen JUnit testi; toplam **281 otomatik test**) çalışan bir ürün prototipine dönüştürülmüştür.

**Anahtar Kelimeler:** Hayvan biyometrisi, sığır burun deseni, kedi yüz tanıma, klasik sayısal görüntü işleme, LBP, GLCM, ORB, SIFT, RANSAC, hibrit eşleştirme, 3 sınıflı tür doğrulama, OOD koruma, açık-küme tanıma, mobil biyometrik sistem.

---

## Abstract

Conventional animal identification methods such as ear tags, branding, and RFID microchips suffer from tag loss, tampering, welfare concerns, and infrastructure costs. This study presents **MABIS (ZooID)**, an end-to-end, contactless, multi-species animal biometric identification and verification framework based on muzzle dermatoglyphics (cattle and dogs) and facial structure (cats), evaluated across four real datasets (`D1`, `D2`, `D4`, `D5` — **29,152 verified real images**). Strictly adhering to classical computer vision and machine learning without deep neural networks (**Variant A**), the pipeline integrates a deterministic quality gate, a leak-free 3-class visual species validator (`species_features_v1`, 696-D, `LinearSVC_Calibrated`) paired with a 3-subspace `PCA` out-of-distribution (OOD) guard, localized specular glare suppression (HSV connected-component masking + Telea inpainting), CLAHE enhancement, median filtering, species-routed ROI segmentation, 4×4 uniform LBP (160-D), 16-level GLCM (72-D), LBP+GLCM fusion (232-D), and a **Classical Hybrid Matcher (`ORB+RANSAC` + `SIFT+RANSAC`)**.

Under the closed-set E1 protocol on the real Zenodo Beef Cattle dataset D1 (268 cattle, 4,923 images, 3 seeds), LBP achieved **94.41% ± 0.79%** Rank-1 accuracy (Macro F1 = 0.9161) and LBP+GLCM achieved **92.43% ± 0.54%** Rank-1 with the highest decidability index (`d' = 1.08 ± 0.01`, `EER = 18.73%`), exceeding classical benchmarks (75–93%). Under cross-dataset transfer (E2) to unconstrained mobile full-face captures (D2 Pakistan, 280 qualified cattle, 2,457 images), LBP+GLCM (`64.70% ± 0.53%`) outperformed standalone LBP (`57.15% ± 1.59%`) by **+7.55 pp**. Under E3 open-set evaluation (2,010 probes), LBP+GLCM attained `0.8653 ± 0.0078` AUROC and `62.28% ± 1.18%` DIR at `FAR = 1%`. Root-cause analysis (E4) identified specular glare on wet muzzles as the dominant field error mode in D2 (`67.1%`); introducing classical glare suppression improved D2 validation ORB accuracy from `86.67%` to `90.00%` (`+3.33 pp`).

In v2.0, the real **D5** Cat Individual Images dataset (509 cats, 13,019 valid JPEG/PNG images) was integrated via zero-copy NTFS hardlinks. After detecting and eliminating a resolution shortcut leak (`0/10` under resize stress) in an initial feature set, the pure-visual `species_features_v1 + LinearSVC_Calibrated` classifier reached **98.15%** accuracy and **98.06%** Macro-F1 on the untouched 3-class test set (`N = 920`), **30/30** resolution invariance, **6/6** phone cat acceptance, and **9/9** neutral inanimate object rejection via `PCA OOD`. On D5 cats, `ORB+RANSAC` yielded **93.33%** Rank-1 (`EER = 13.33%`) and `0.9619` open-set AUROC. Calibrating the **Classical Hybrid Matcher** strictly on validation splits improved untouched test performance (`35` known / `20` unknown) to **100.0% Rank-1 / 1.0000 AUROC / 0.00% EER** for cattle, **97.14% Rank-1 (+14.28 pp) / 0.9786 AUROC / 91.43% DIR (+20.00 pp)** for cats, and **54.29% Rank-1 (+17.15 pp) / 0.0% FAR** for dogs. End-to-end live FastAPI `POST /identify` verification over `75` unseen 4th-photo probes elevated known-ID recognition from **`60% → 92%`** (cattle), **`32% → 92%`** (cat), and **`12% → 20%`** (dog). To guard cattle enrollment and scanning against straw, feed, and mud occlusion, a two-stage classical **Cattle Muzzle Occlusion Gate** (`189-D occlusion_features_v1` + `RandomForest_Shallow`) was trained on visually verified, identity-disjoint samples mined from `7,770` local cattle images, lifting untouched test accuracy from `73.24%` to **`83.10%`** (`ROC-AUC = 0.8986`), cutting clean-muzzle FRR from `33.33%` to **`12.50%`**, and reducing general `D1_val` (`N = 268`) false rejections from `47.39%` to **`7.09%`** (`4.10%` pure ML). To prevent template poisoning during multi-shot (`N ≥ 3`) registration, the **Intra-Enrollment Consistency Gate v2** (`51-D` symmetric classical pairwise descriptors + `connected_with_floor` graph rule) achieved `100.0%` TAR and `100.0%` `2+1`/`1+1+1` rejection on cattle, `AUROC = 0.9425` (`90.9%` `2+1`, `97.6%` `1+1+1` rejection) on cats (`RandomForest_Shallow`), and `AUROC = 0.8398` (`82.2%` `2+1`, `96.1%` `1+1+1` rejection, `+31.1 pp` `2+1` over v1) on dogs (`HistGradientBoosting_Reg`). The deployed prototype spans `17` SQLite tables, `68` FastAPI endpoints (`205/205` passing `pytest` tests), and a Jetpack Compose Android client (`76/76` passing JUnit tests; **281 passing tests total**).

**Keywords:** Animal biometrics, cattle muzzle print, cat face recognition, classical image processing, LBP, GLCM, ORB, SIFT, RANSAC, hybrid matching, 3-class species validation, OOD detection, open-set identification, mobile field system.

---

## 1. Giriş

Modern hayvancılık yönetimi, salgın hastalık kontrolü, tarımsal sigortacılık, gıda güvenliği ve sahipsiz hayvan popülasyonu takibi; her hayvanın yaşamı boyunca güvenilir biçimde bireysel olarak tanınmasını gerektirir. Türkiye'de T.C. Tarım ve Orman Bakanlığı tarafından yürütülen TÜRKVET (sığır cinsi hayvanlar için kulak küpesi ve kayıt) ile PETVET (ev hayvanları için mikroçip) sistemleri resmî yasal zemini oluşturmaktadır [14]. Bununla birlikte, fiziksel kulak küpeleri saha koşullarında düşebilmekte, yırtılabilmekte veya kötü niyetli müdahalelerle değiştirilebilmektedir; mikroçip ve RFID altyapısı ise küçük ölçekli işletmeler için ek donanım maliyeti ve invaziv uygulama gereksinimi doğurmaktadır.

Büyükbaş hayvanların ve köpeklerin burun yüzeyi (*muzzle / nasolabial plate*), tıpkı insan parmak izi gibi oluk (*groove*) ve boncuksu kabartılardan (*beads*) oluşan, doğumdan itibaren kalıcı ve bireye özgü bir topoloji sergiler [1]. Bu biyolojik özellik ilk kez Petersen (1922) tarafından mürekkep baskısı ile belgelenmiştir [1]. Akıllı telefon kameralarının yaygınlaşması (Omdia 2Q25 raporuna göre sevkiyatların %58'i 50 MP sınıfındadır [13]), ek donanım gerektirmeyen, temassız ve hayvan refahını koruyan görsel biyometri sistemlerini sahada uygulanabilir kılmıştır. MABIS (ZooID), yasal kulak küpesi veya mikroçip zorunluluğunun yerine geçmeyi değil; sahte/kayıp küpe ihtilaflarını önleyen ikinci bir biyometrik doğrulama katmanı ve sahipsiz hayvanlar için CBS destekli kimlik/ihbar altyapısı sunmayı hedefler.

Son yıllarda derin öğrenme (CNN ve derin metrik öğrenme) yaklaşımları yüksek kapalı-küme doğruluğuna ulaşmıştır [3, 8, 9, 10]. Ancak derin ağlar yüksek hesaplama maliyeti, büyük etiketli veri gereksinimi ve karar süreçlerinin şeffaf olmaması nedeniyle kaynak kısıtlı ortamlarda ve klasik sayısal görüntü işleme ders/proje kısıtlarında ek zorluklar barındırır. Bu çalışma, tamamen deterministik ve açıklanabilir klasik yöntemlerle (**Varyant A**) yüksek doğrulukta çoklu-tür tanımayı, sızıntısız 3 sınıflı tür doğrulamayı, ıslak burun parlaması bastırmayı ve hibrit yerel anahtar nokta eşleştirmeyi uçtan uca çalışan bir ürün sisteminde birleştirmektedir.

Bu çalışmanın başlıca bilimsel ve mühendislik katkıları şunlardır:
- **Çoklu Tür Klasik Biyometrik Çekirdek ve Hibrit Eşleştirici (Varyant A):** Sığır, köpek ve kedi için doku (`LBP`, `GLCM`, `LBP+GLCM`) ve yeni **Klasik Hibrit Anahtar Nokta Füzyonu (`ORB_roi` + `SIFT_roi` + `SIFT_full` + `RANSAC`)** mimarisi.
- **Kısayol-Arındırılmış 3 Sınıflı Tür Kapısı ve PCA OOD Koruması:** Gerçek D1/D2/D4/D5 verileriyle eğitilen 696 boyutlu saf görsel `LinearSVC_Calibrated` tür kapısı (`%98,15` doğruluk, `30/30` çözünürlük değişmezliği) ve cansız nesneleri karşı tür ithamı olmadan nötr reddeden 3 altuzaylı `PCA OOD` modülü.
- **Kapsamlı Gerçek Veri Değerlendirmesi (`29.152` Görüntü, E1–E4 + Canlı `75/75`):** Sığırda E1–E4, gerçek D5 kedilerde E1/E3, 3 türde hibrit açık-küme kalibrasyonu ve canlı FastAPI `POST /identify` üzerinden `75` görülmemiş 4. sorgu fotoğrafıyla üretim doğrulaması.
- **Islak Burun Parlaması Bastırma, Sığır Kirlilik Kapısı ve Uçtan Uca Ürün Prototipi:** E4 analizinde D2 sahasının birincil hata nedeni (`%67,1`) bulunan parlama için HSV+Telea filtresi; saman/yem/çamur kaplı sığır burunlarını yakalayan 2 aşamalı klasik `CattleMuzzleOcclusionDetector` (`RandomForest_Shallow`, `ROC-AUC = 0,8986`); `51-D` klasik ML ve `connected_with_floor` graf kuralını birleştiren **Kayıt İçi Tutarlılık Kapısı v2** (`EnrollmentConsistencyChecker`); `17` SQLite tablosu, `68` uç noktalı FastAPI arka ucu, CameraX + tam ekran `osmdroid` haritalı Android istemcisi ve **281/281** geçen otomatik test (`205` Python + `76` Android JUnit).

---

## 2. Literatür Özeti

Sığır burun deseninden otomatik kimliklendirme çalışmaları klasik görüntü işleme yöntemleriyle başlamıştır. Noviyanto ve Arymurthy (2013), SIFT anahtar nokta eşleştirmesine ekledikleri eşleşme iyileştirme (*matching refinement*) tekniğiyle yerel yapısal noktaların etkinliğini göstermiştir [4]. Awad ve Hassaballah (2019), Bag-of-Visual-Words çatısında SURF ile `%75–93`, MSER+SURF ile `%52–67` doğruluk aralığı raporlamıştır [5]. Kaur vd. (2022) ise Shi-Tomasi köşe dedektörü ile klasik anahtar nokta yaklaşımını incelemiştir [6].

Veri ölçeğinin büyümesiyle derin öğrenme çalışmaları öne çıkmıştır. Xiong vd. (2022) 268 sığıra ait 4.923 kırpılmış burun görüntüsünden oluşan Zenodo D1 setini yayımlamış [2]; Li vd. (2022) 59 CNN modelini karşılaştırarak `%98,7` en iyi doğruluk elde etmiştir [3]. Ahmed vd. (2024) akıllı telefon ve DSLR tam yüz görüntüleri ile kirli burun örneklerini içeren Pakistan Cattle Biometrics (D2) setini sunmuştur [7]. Açık-küme değerlendirme ve yinelenen kimliklerden kaynaklanan sızıntı riski Lalit vd. (Muzzlenet) tarafından vurgulanmıştır [8]. Türkiye'den erişilebilen tek hakemli çalışma olan Ermetin ve Kahramanlı Örnek (2025), Yozgat'taki 11 mandada SqueezeNet ile `%99,88` doğruluk raporlamıştır [10].

Çoklu tür biyometrisinde Jang vd. (2020) köpek burun desenlerini [11], Mougeot vd. (2019) DogFaceNet köpek yüz doğrulama setini [18], Cat Individual Images (2018) kedi bireysel yüz tanımayı [17], Shinoda ve Shiohara (2024) ise 13 tür ve 1 milyondan fazla görüntülü PetFace kıyaslamasını (ECCV 2024) yayımlamıştır [12]. Saha uygulamalarında Hindistan ICAR GoMukh (`%98` alan testi) [9] ve Avustralya Stoktake (`~%99,6`) öne çıkmaktadır. OpenCows2020 ve Cows2021 gibi üstten gövde/ten deseni setleri burun deseni içermediğinden kapsam dışındadır.

### Tablo 1. Literatürdeki Başlıca Hayvan Biyometrisi Çalışmaları ve MABIS (ZooID) v2.0 Karşılaştırması

| Çalışma / Sistem | Tür | Yöntem Sınıfı | Veri Ölçeği | Raporlanan Başarım / Not |
| --- | --- | --- | --- | --- |
| Noviyanto & Arymurthy (2013) [4] | Sığır | Klasik (SIFT + İyileştirme) | Burun deseni | Yerel anahtar nokta eşleştirme referansı |
| Awad & Hassaballah (2019) [5] | Sığır | Klasik (BoVW + SURF) | Kırpılmış burun | %75–93 Rank-1 (klasik kıyas bandı) |
| Kaur vd. (2022) [6] | Sığır | Klasik (Shi-Tomasi) | Burun deseni | Köşe tabanlı klasik öznitelik yaklaşımı |
| Li / Xiong vd. (2022) [2, 3] | Sığır (D1) | Derin Öğrenme (59 CNN) | 268 birey / 4.923 | %98,7 en iyi doğruluk (kapalı-küme) |
| Girish vd. / GoMukh (2020) [9] | Sığır | Derin Öğrenme (Mobil/Web) | ICAR saha seti | %98 alan testi başarısı |
| Ermetin & Kahramanlı (2025) [10] | Manda (TR) | Derin Öğrenme (SqueezeNet) | 11 manda (Yozgat) | %99,88 (Türkiye kaynaklı tek çalışma) |
| Jang vd. (2020) [11] / DogFaceNet [18] | Köpek | Burun / Yüz Biyometrisi | 1.393 birey / 8.363 | Köpek burun ve hizalı yüz doğrulaması |
| Shinoda & Shiohara (2024) [12] | 13 Tür | Derin Öğrenme (PetFace) | 257K birey / 1M+ | Çoklu tür büyük ölçekli kıyaslama |
| **MABIS / ZooID v2.0 (Bu Çalışma)** | **Sığır, Köpek, Kedi** | **Klasik (LBP+GLCM, Hibrit ORB+SIFT+RANSAC, LinearSVC+PCA OOD)** | **D1+D2+D4+D5 (29.152 gerçek görsel)** | **D1 E1: %94,41; Tür Kapısı: %98,15; Hibrit Test: Sığır %100 / Kedi %97,1 / Köpek %54,3; Canlı 75/75: Sığır & Kedi %92** |

---

## 3. Veri Setleri ve Deneysel Protokol

### 3.1 Veri Seti Envanteri ve Denetim Bulguları (`29.152` Gerçek Görüntü)

Tüm ham veri setleri değiştirilmeden (`data/raw/`) otomatik bütünlük denetiminden geçirilmiştir (`results/data_audit.json`, `results/d5_cat_audit_report.json`):
- **D1 (*Zenodo Beef Cattle Muzzle*):** 268 sığır, 4.923 görüntü (`619,94 MB`, 0 bozuk dosya; birey başı `4–70`, medyan `16,0`; ağırlıklı FUJIFILM X-M1 ve DJI Pocket makro çekimleri).
- **D2 (*Pakistan Cattle Biometrics*):** 459 birey klasörü, 2.847 görüntü (`12,98 GB`, 0 bozuk dosya; OPPO A76 akıllı telefon ve DSLR tam yüz çekimleri). En az 4 görüntü kuralını sağlayan **280 kalifiye birey (2.457 görüntü)** E2 ve E4 deneylerine alınmıştır.
- **D4 (*DogFaceNet*):** 1.393 köpek (`1.205` adedi ≥ 4 görüntülü), 8.363 hizalı `224×224` yüz görüntüsü (`72,16 MB`). Burun bölgesinin sınırlı piksel yoğunluğu klasik yöntemler için açıkça belgelenen bir çözünürlük kısıtıdır.
- **D5 (*Cat Individual Images* — v2.0 Entegrasyonu):** 509 üst düzey gerçek kedi birey klasörü, **13.019 geçerli JPEG/PNG görüntü** (`8.501,3 MB`; birey başı `6–144`, medyan `20`; çözünürlük medyanı `3264×2976`). Depolama verimliliği için NTFS *hardlink* ile `0 MB` ek disk kullanımıyla bağlanmış; `2` bozuk PNG başlığı (`0382_020.png`, `0467_029.PNG`), `457` `.heic`, `39` video (`.mov`/`.mp4`) ve `5` metin/sistem dosyası temizlenmiş; önceki `10` sentetik kedi çizimi `data/store/synthetic_cat_backup/` altına yedeklenmiştir.

### Tablo 2. MABIS (ZooID) v2.0 Veri Seti Envanteri ve Denetim Özeti

| Kod | Tür | Veri Seti | Birey (Kalifiye) | Geçerli Görüntü | Boyut | Çalışmadaki Rolü |
| --- | --- | --- | --- | ---: | ---: | --- |
| D1 | Sığır | Zenodo Beef Cattle Muzzle [2] | 268 (268 ≥4) | 4.923 | 619,94 MB | E1 (kapalı-küme), E3 (open-set), E4, hibrit eşik |
| D2 | Sığır | Pakistan Cattle Biometrics [7] | 459 (280 ≥4) | 2.847 (2.457) | 12,98 GB | E2 (domain shift), tam yüz ROI, E4 parlama, tür kapısı |
| D4 | Köpek | DogFaceNet (224×224 hizalı) [18] | 1.393 (1.205 ≥4) | 8.363 | 72,16 MB | 3 sınıflı tür kapısı, hibrit eşik & canlı 25-köpek testi |
| D5 | Kedi | Cat Individual Images [17] | 509 (509 ≥6) | 13.019 | 8,30 GB (hardlink) | 3 sınıflı tür kapısı, D5 E1/E3, hibrit eşik & canlı 25-kedi testi |
| S1 | 3 Tür | Sentetik Çoklu-Tür Benchmark | 3 × 10 birey | 60 sorgu | Üretilen | Kontrollü 6 bozulma koşulu kavram kanıtı (gerçek veriden ayrı) |
| D3 | Sığır | Yerel Saha Çekimi (Elazığ) | Hedef 20–30 | Planlı | — | Bonus Türkiye saha doğrulaması (gelecek çalışma) |
| **Toplam** | **3 Tür** | **Gerçek Veri Setleri (D1+D2+D4+D5)** | **2.629 birey** | **29.152** | **~21,9 GB** | **Sızıntısız birey-bazlı train / val / test ayrımı** |

### 3.2 Kalite Kapısı Kalibrasyonu ve Veri Sızıntısı Kontrolü

Tüm hiperparametre, füzyon ağırlığı ve karar eşikleri **yalnızca doğrulama (`validation`) alt kümesinde** seçilmiştir; test kümeleri hiçbir ayar aşamasında görülmemiştir. Kalite kapısı eşikleri `configs/quality.yaml` dosyasında tek doğruluk kaynağı olarak tanımlanmış ve Android (`LocalImageQualityEvaluator.kt`) ile paylaşılmıştır: asgari Laplacian varyansı `45,0`, parlaklık `[40,0 – 220,0]`, asgari orijinal çözünürlük `160×160` piksel (`ROI ≥ 25.600 px`) ve kadraj kapsam oranı `[0,25 – 0,95]`. Mobil istemcide büyük dosyalar bellek için alt-örneklenirken yanlış "çözünürlük yetersiz" hatası üretilmemesi için orijinal boyutlar `inJustDecodeBounds = true` ile ön okunur ve `224×224` köpek / `312×247` sığır görüntüleri `inSampleSize = 1` ile çözülür. Büyükbaş sahası için ayrıca `configs/quality.yaml` altında `cattle_occlusion` kirlilik/kapanma kapısı etkinleştirilmiş ve `configs/enrollment.yaml` içinde `allow_cattle_fallback_segmentation: false` ayarlanarak burun segmentasyonu başarısız olan kapalı sığır karelerinin kör merkez-kırpma ile kayda sızması kapatılmıştır.

---

## 4. Önerilen Sistem ve Yöntem (Varyant A — v2.0)

MABIS (ZooID), modüler üç katmanlı bir mimari üzerine kuruludur: (1) klasik görüntü işleme, tür ve kirlilik doğrulama, öznitelik çıkarımı ve hibrit eşleştirme çekirdeği (`src/`), (2) SQLite WAL kalıcılığına bağlı `12` router ve `68` uç noktalı FastAPI REST servisi (`api/`) + Flask web yönetim arayüzü, (3) Kotlin/Jetpack Compose tabanlı Android istemcisi (`mobile/`).

### 4.1 Kısayol-Arındırılmış 3 Sınıflı Tür Kapısı ve PCA OOD Koruması (v2.0)

Çoklu-tür bir sistemde yanlış modda çekilen bir hayvanın (ör. sığır modunda köpek, köpek modunda kedi) veya cansız bir nesnenin (kupa, klavye, kâğıt) biyometrik galeriye girmesi engellenmelidir. v1.0 sonrasında yapılan nesnel karışıklık testinde (`results/dog_vs_cattle_confusion_report.json`) eski 2 sınıflı/sezgisel yapının köpeklerin önemli bir bölümünü sığır olarak gördüğü ve siyah-beyaz kedilerin `0/3` oranında kabul edildiği saptanmıştır.

v2.0'da D1/D2 (sığır), D4 (köpek) ve D5 (kedi) birey-bazlı ayrık kümeleri üzerinde klasik bir 3 sınıflı tür doğrulayıcı geliştirilmiştir. Deneyler sırasında kritik bir bilimsel bulguya ulaşılmıştır: çözünürlük (`logResolution`) ve en-boy oranı (`aspectRatio`) özniteliklerini içeren ilk `species_features_v2 + HistGradientBoosting` modeli testte `%99,67` doğruluk vermiş, ancak çözünürlük değişmezlik stres testinde (`cat/cattle → 224×224`, `dog → 1600×1200`) **`0/10`** doğruluğa düşerek boyut kısayoluna (*shortcut learning*) aşırı uyumlandığı ortaya çıkmıştır. Bu kısayollar tamamen çıkarılarak sabit boyutlu yeniden örnekleme üzerinde saf görsel **696 boyutlu `species_features_v1`** vektörü (renk/HSV dağılımları, kenar/gradyan yönelim histogramları, uzamsal LBP ve bölgesel doku istatistikleri) ile **`LinearSVC_Calibrated`** (`0,0256 ms/örnek`) şampiyon model seçilmiştir. Ek olarak, her tür için `32` bileşenli **3 altuzaylı `PCA` OOD modeli** (`models/species_ood_v1.joblib`, `max_rec = 1,0235`, `max_dist = 1,95`) devreye alınmış; böylece cansız nesneler karşı bir hayvan türü iddia edilmeden nötr biçimde reddedilmektedir.

### 4.2 Ön İşleme Hattı, Parlama Bastırma ve Yinelenen Görsel Engeli

1. **Islak Burun Parlaması Bastırma:** CLAHE öncesinde HSV uzayında `V ≥ 242` ve `S ≤ 45` pikselleri üzerinde `cv2.connectedComponentsWithStats` uygulanır; yalnızca görüntü alanının `%2,5`'ini aşmayan yerel damlacık bileşenleri maskelenip `cv2.INPAINT_TELEA` (`r = 2 px`) ile doldurulur.
2. **Kontrast İyileştirme ve Gürültü Giderme:** Gri seviye dönüşümünün ardından `CLAHE` (`clipLimit = 2,0`, `tileGridSize = 8×8`), `3×3` medyan filtre ve `300×300` piksel boyut normalizasyonu uygulanır.
3. **Çoklu Kayıtta Yinelenen Görsel Engeli:** 3 fotoğraflı kayıt akışında aynı fotoğrafın birden fazla kez yüklenmesini önlemek için hem istemcide hem sunucuda algısal parmak izi (*perceptual duplicate fingerprint*) kontrolü yapılır.

### 4.3 Tür Bazlı ROI Segmentasyonu

`SegmentationRouter` görüntüyü türüne göre yönlendirir:
- **Sığır (`cattle`):** Otsu eşikleme, morfolojik açma-kapama ve anatomik kontur analizi; D2 tam yüz setinde `120/120 (%100,0; ort. 84,07 ms)`, D1 makro setinde `99/100 (%99,0; ort. 10,24 ms)` başarı.
- **Köpek (`dog`):** Yüzün alt-orta burun bölgesi oransal kırpma.
- **Kedi (`cat`):** OpenCV Haar Cascade kedi yüz tespiti + kalite ve 3 sınıflı tür kapısından geçmiş görüntülerde güvenli merkez-ROI yedeklemesi (`identification.py` ve `verification.py`).

### 4.4 Klasik Öznitelik Çıkarımı ve Yeni Klasik Hibrit Eşleştirici (ORB + SIFT + RANSAC)

Doku tabanlı yöntemler — 4×4 ızgaralı uniform **LBP (160-D)**, 16 seviyeli **GLCM (72-D)** ve birleşik **LBP+GLCM (232-D)** — hizalanmış makro sığır görüntülerinde güçlüdür; ancak bakış açısı, ölçek değişimi ve açık-küme kosinüs sıkışmasında (`0,98–1,00`) sınırlı kalır. Tekil `ORB+RANSAC` ise dönmeye dayanıklı olmakla birlikte saha görüntülerinde düşük anahtar nokta yoğunluğu nedeniyle özellikle kedi ve köpekte yüksek yanlış ret üretmiştir. Pilot doğrulama deneyleri `LBP+GLCM` kosinüs skorunun hibrit ortalamada `ORB/SIFT` sinyalini bastırdığını (`dog AUROC = 0,2356`) göstermiş; buna karşılık yerel geometrik anahtar nokta ailelerinin çoklu ölçekte birleştirilmesi her üç türde belirgin kazanım sağlamıştır.

v2.0 üretim varsayılanı (`configs/enrollment.yaml: default_feature_method: "hybrid"`) olarak devreye alınan **Klasik Hibrit Eşleştirici**, tek bir sorgu/kayıt karesinden üç geometrik katman çıkarır (`src/features/hybrid_extractor.py`):
- `orb_roi`: Ön işlenmiş `300×300` ROI üzerinde ORB (`n_features = 1.000`, ikili tanımlayıcı)
- `sift_roi`: Ön işlenmiş `300×300` ROI üzerinde SIFT (`n_features = 500`, 128-D tanımlayıcı)
- `sift_full`: Tam kadraj gri görüntü üzerinde SIFT (`n_features = 500`, küresel yüz/burun geometrisi)

Her katman ayrı ayrı Brute-Force eşleştirme, Lowe oran testi (`0,75`) ve RANSAC homografi doğrulamasından (`5,0 px`) geçirilir. Nihai hibrit benzerlik skoru, yalnızca doğrulama kümesinde optimize edilen tür ağırlıklarıyla hesaplanır:

$$S_{\text{hybrid}}(Q, G) = \sum_{m \in \mathcal{M}_s} w_{s,m} \cdot S_{\text{RANSAC}}^{(m)}(Q, G)$$

- **Sığır ve Köpek:** `0,40 · orb_roi + 0,60 · sift_full` (`unknown/match` eşikleri: sığır `0,0410 / 0,1010`; köpek `0,0287 / 0,0887`).
- **Kedi:** `0,30 · orb_roi + 0,30 · sift_roi + 0,40 · sift_full` (`unknown/match` eşikleri: `0,0342 / 0,0942`).

Yardımcı SIFT öznitelikleri `float32` koordinat + `uint8` tanımlayıcı biçiminde `zlib` (seviye 4) ile sıkıştırılarak yeni `animal_aux_features` yan tablosunda saklanır; eski ORB-only kayıtlarla geriye dönük uyumluluk ağırlık normalizasyonuyla korunur. Ayrıca süreçler arası güncel galeri tutarlılığı için veritabanı ve `-wal` dosyasında sıfır-bağlantılı `os.stat` önbellek tazeleme mekanizması (`_GetDatabaseFileStamp`) eklenmiştir.

### 4.5 Büyükbaş Burun Kirliliği ve Kapanma Kapısı (`CattleMuzzleOcclusionDetector`)

Ahır ve mera saha çekimlerinde büyükbaş burun yüzeyinin saman, yem sapı veya çamurla kaplanması, klasik netlik metriklerinin tek başına yakalayamadığı gizli bir kalite hatası oluşturur: özellikle saman/ot telleri yüksek frekanslı keskin kenarlar ürettiğinden Laplacian varyansı eşiğini (`≥ 45,0`) kolayca aşmakta, ayrıca başarısız burun segmentasyonunda kör merkez-kırpma yedeği kirli görüntüyü galeriye alabilmekteydi.

Varyant A sınırları içinde bu sorunu çözmek için `QualityGate` 7. adımı olarak yalnızca büyükbaş (`species == "cattle"`) akışında çalışan ve `/quality`, `/register` ile `/identify` uç noktalarında **aynı sıkılıkta** uygulanan iki aşamalı klasik bir kapanma kapısı geliştirilmiştir (`src/quality/muzzle_occlusion.py`, `src/features/occlusion_features.py`):
- **Aşama 1 (Fiziksel Sezgisel Katman — `heuristic_v1`):** HSV saman renk maskesi + Canny/`HoughLinesP` doğrusal lif yoğunluğu, CIELAB kahverengi/çamur maskesi ve maske-içi `16×16` blok Laplacian varyansı (`< 9,0`) ile düzleşmiş çamur yaması oranı.
- **Aşama 2 (Klasik ML Kirlilik Sınıflandırıcı — `ml_v1` + Aşırı Fiziksel Koruyucu):** `189` boyutlu saf klasik `occlusion_features_v1` vektörü (merkez/kenar HSV+Lab istatistikleri ve 16-kutu histogramları, çoklu ölçekli uniform LBP, GLCM, 8-kutu Sobel yönelim + Hough anizotropisi ve `16×16` blok yüzdelikleri) üzerinde 5 klasik sınıflandırıcı validation kümesinde kıyaslanmıştır. Şampiyon **`RandomForest_Shallow`** (`models/cattle_occlusion_v1.joblib`) modeli validation kümesinde `maxCleanFrrTarget = %8` kısıtıyla `τ_occ = 0,59` eşiğinde kalibre edilmiş; aşırı saman (`straw ≥ 0,45` ve `line ≥ 0,042`) veya aşırı düz çamur (`mudColor ≥ 0,55`, `mudPatch ≥ 0,50`, `lowTex ≥ 0,80`) için fiziksel aşırı-kapanma koruyucusuyla desteklenmiştir. Eş zamanlı olarak `configs/enrollment.yaml` içinde `allow_cattle_fallback_segmentation: false` ayarlanmıştır.

### 4.6 Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Kapısı v2 (`EnrollmentConsistencyChecker` + `pair_consistency_features.py`)

Çoklu kare (`N ≥ 3`) kayıt sırasında aynı türden farklı hayvanların net fotoğraflarının tek bir `animal_id` altına yüklenmesi (*karma şablon / template poisoning*), tekil kalite ve tür kapıları tarafından yakalanamaz. Varyant A kapsamında `DatabaseManager.RegisterAnimal()` öncesinde `EnrollmentConsistencyChecker` (`src/enrollment/consistency_checker.py`) modülü çalışır. İlk sürümde (`v1`) yalnızca global histogram + hibrit ortalaması kullanıldığı için benzer tüy rengindeki farklı köpekler (ör. canlı `TR_22924` ve `TR_88645` vakaları) ve kırılgan *1–2–3* köprü zincirleri sızabilmiştir. **v2 sürümünde** köpek ve kedi için `src/enrollment/pair_consistency_features.py` içinde **`51` boyutlu simetrik saf klasik ikili öznitelik vektörü** (`128×128` sabit ölçek) tasarlanmıştır: ayrıştırılmış `ORB_roi` / `SIFT_roi` / `SIFT_full` RANSAC ve Lowe oranları (`14` boyut), ön-plan elips 3B `CIELAB` + 2B `HSV` + `fgMinusBgLabBhatt` arka-plan farkı (`8` boyut), yatay ayna değişmez `3×3` mekânsal Lab ızgarası (`6` boyut), kürk ton/parlaklık farkları (`17` boyut) ile yatay ayna değişmez `HOG` ve `2×2`/`3×3` uniform `LBP` (`6` boyut). Yalnızca `train` bölmesinde sert renk-negatif (*hard color-negative*) madenciliğiyle eğitilen klasik ML modelleri (`models/dog_consistency_v2.joblib`, `models/cat_consistency_v2.joblib`), `validation` kümesinde güvenliğe öncelik veren **`connected_with_floor`** graf kuralıyla (`en büyük bağlı bileşen |C_max| ≥ 3` **ve** her kenar için `p_ij ≥ minPairFloor`) kalibre edilmiştir; böylece kırılgan zincir sızıntıları engellenir. Model dosyası bulunamazsa v1 kompozit skoruna zarif geri dönüş yapılır; sığır ise zaten kusursuz çalıştığı için `hybridMean ≥ 0,0091` eşiğinde korunmuştur (`configs/enrollment.yaml`).

---

## 5. Deneysel Sonuçlar ve Analiz

### 5.1 Protokol E1: Gerçek Sığır Veri Setinde (D1) Kapalı-Küme Performansı

D1 (*Zenodo Beef Cattle*, 268 birey; 3.427 galeri, 1.228 test sorgusu, 3 tohum) sonuçları Tablo 3'tedir. 4×4 LBP **%94,41 ± 0,79** Rank-1 doğruluğa ulaşarak klasik literatür bandını (`%75–93`) aşmış, LBP+GLCM ise en yüksek karar verilebilirlik indeksini (`d' = 1,08 ± 0,01`) ve en düşük EER'yi (`%18,73 ± 0,03`) sağlamıştır.

| Yöntem | Boyut | Rank-1 (%) | Macro F1 | Precision | Recall | d' | EER (%) |
| --- | ---: | :---: | :---: | :---: | :---: | :---: | :---: |
| LBP (4×4 Grid) | 160 | **94,41 ± 0,79** | 0,9161 ± 0,0075 | 0,9306 ± 0,0069 | 0,9192 ± 0,0069 | 0,97 ± 0,02 | 19,27 ± 0,10 |
| GLCM (16 Seviye) | 72 | 63,76 ± 0,77 | 0,5624 ± 0,0093 | 0,5855 ± 0,0046 | 0,5762 ± 0,0115 | 0,92 ± 0,01 | 22,78 ± 0,11 |
| LBP + GLCM Füzyon | 232 | 92,43 ± 0,54 | 0,8954 ± 0,0074 | 0,9128 ± 0,0078 | 0,8977 ± 0,0071 | **1,08 ± 0,01** | **18,73 ± 0,03** |

### 5.2 Protokol E2: Çapraz Veri Seti Aktarımı ve Etki Alanı Kayması (D1 ↔ D2)

Kontrollü makro çekimden (D1) mobil tam yüz çekimine (D2, 280 kalifiye birey, 2.457 görüntü) geçildiğinde LBP `-37,26` puan düşerken, LBP+GLCM füzyonu **`%64,70 ± 0,53`** ile tekil LBP'yi (`%57,15 ± 1,59`) **+7,55 puan** geride bırakmıştır. Çapraz eşik aktarımında LBP (`|Δτ| = 0,0402`) ve LBP+GLCM (`|Δτ| = 0,0178`) yüksek FRR (`%85,19` / `%65,69`) üreterek hedef ortam doğrulama kümesinde yeniden eşik kalibrasyonunun zorunlu olduğunu kanıtlamıştır.

| Yöntem | D1 Rank-1 (%) | D2 Rank-1 (%) | Δ Rank-1 | D1 F1 | D2 F1 | D1 EER (%) | D2 EER (%) | |Δτ| |
| --- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| LBP | 94,41 ± 0,79 | 57,15 ± 1,59 | -37,26 | 0,9161 | 0,5035 | 19,27 ± 0,10 | 35,57 ± 0,39 | 0,0402 |
| GLCM | 63,76 ± 0,77 | 55,08 ± 1,61 | -8,69 | 0,5624 | 0,4793 | 22,78 ± 0,11 | 26,52 ± 0,05 | 0,0023 |
| **LBP + GLCM** | 92,43 ± 0,54 | **64,70 ± 0,53** | -27,73 | 0,8954 | **0,5801** | 18,73 ± 0,03 | 33,41 ± 0,38 | 0,0178 |

### 5.3 Protokol E3: Açık-Küme (Open-Set) Tanıma ve Bilinmeyen Reddi (D1)

D1 üzerinde 214 bilinen ve 54 yabancı bireyden oluşan 2.010 test sorgusunda LBP+GLCM `0,8653 ± 0,0078` AUROC ve sabit `FAR = %1` kısıtında `%62,28 ± 1,18` DIR sağlamıştır. Kosinüs skorlarının `0,98–1,00` bandına sıkışması nedeniyle gevşek hatırlama eşiği yüksek FAR (`%98,39`) doğurduğundan, üretim ortamında sabit-FAR kısıtlı eşik veya geometrik RANSAC tabanlı eşleştirme gerekliliği ortaya konmuştur.

| Yöntem | Open-Set AUROC | DIR @ FAR=%1 | DIR @ FAR=%0,1 | Gevşek Kalibre τ | Gevşek FAR (%) |
| --- | :---: | :---: | :---: | :---: | :---: |
| LBP | 0,8321 ± 0,0089 | 60,41 ± 3,66 | 36,30 ± 22,63 | 0,9863 ± 0,0009 | 94,92 ± 2,56 |
| GLCM | 0,7426 ± 0,0158 | 3,91 ± 1,87 | 1,08 ± 0,58 | 0,9904 ± 0,0006 | 99,93 ± 0,10 |
| LBP + GLCM | **0,8653 ± 0,0078** | **62,28 ± 1,18** | **35,45 ± 7,50** | 0,9844 ± 0,0004 | 98,39 ± 1,00 |
| ORB+RANSAC (Kohort*) | **0,8888** | 16,00 (τ=0,51) | — | 0,0106 (EER) | 88,00 |

### 5.4 Protokol E4: Hata Kök-Neden Analizi ve Parlama Bastırma Doğrulaması

D2 mobil saha hatalarının **%67,1'inin (151/225)** ıslak burun parlamasından, `%22,2`'sinin bulanıklıktan kaynaklandığı belirlenmiştir (D1'de ise doku benzerliği `%48,0` ve bulanıklık `%41,2` baskındır). Geliştirilen HSV+Telea parlama bastırma filtresi D2 iç doğrulamada ORB doğruluğunu `%86,67 → %90,00 (+3,33 puan)` yükseltmiş, temiz D1 alt kümesinde gerilemeye yol açmamıştır.

### 5.5 D5 Gerçek Kedi Kıyaslaması ve 3 Sınıflı Tür Kapısı Doğrulaması (v2.0)

**3 Sınıflı Tür Kapısı (`N = 920` Dokunulmamış Test: `212 sığır`, `400 köpek`, `308 kedi`):**
- Saf görsel `species_features_v1 (696-D) + LinearSVC_Calibrated` modeli **%98,15** genel doğruluk (`903/920`), **%98,06** dengeli doğruluk ve **%98,06** Macro-F1 elde etmiştir (çıkarım süresi: `0,0256 ms/örnek`).
- **Çözünürlük Değişmezlik Stres Testi (`30` görsel):** `cat_d5 → 224×224` (`10/10`), `dog_d4 → 1600×1200` (`10/10`), `cattle_d2 → 224×224` (`10/10`) — önceki `v2` kısayol modelindeki `0/10` zaafı tamamen giderilmiştir.
- **Telefon Test Kedileri (`6` görsel) ve Cansız Nesneler (`3 × 3` mod):** Siyah-beyaz ve tekir kediler **`6/6 (%100,0)`** doğru kabul (`2/6 → 6/6`); kupa (`minRecError = 1,1997`), klavye ve fatura kağıdı **`9/9`** nötr reddedilmiştir.

| Gerçek Tür (N) | `cattle` Modu Kabul | `dog` Modu Kabul | `cat` Modu Kabul | OOD Reddi | Sınıf F1 (Argmax) |
| --- | ---: | ---: | ---: | ---: | ---: |
| **Sığır (212)** | **206 (%97,17)** | 3 (%1,42) | 1 (%0,47) | 2 | 0,9788 |
| **Köpek (400)** | **0 (%0,00)** | **394 (%98,50)** | 4 (%1,00) | 0 | 0,9875 |
| **Kedi (308)** | 5 (%1,62) | 3 (%0,97) | **298 (%96,75)** | 1 | 0,9755 |

**D5 Gerçek Kedi Bireysel Tanıma (E1 ve E3):**

| Protokol / Yöntem | Birey / Sorgu | Rank-1 (%) | d' | EER (%) | Open-Set AUROC | DIR / FAR / CRR (%) |
| --- | :---: | ---: | ---: | ---: | :---: | :---: |
| D5 E1 — GLCM (72-D) | 120 / 237 | 40,93 | 0,26 | 54,22 | — | — |
| D5 E1 — LBP (160-D) | 120 / 237 | 74,68 | 0,36 | 34,39 | — | — |
| D5 E1 — LBP+GLCM (232-D) | 120 / 237 | 77,22 | 0,15 | 32,49 | — | — |
| D5 E1 & E3 — ORB+RANSAC | 60 / 60 (+30 yab.) | **93,33** | **1,44** | **13,33** | **0,9619** | `66,67 / 3,33 / 96,67` |

### 5.6 Klasik Hibrit Eşleştirici (ORB + SIFT + RANSAC) ve Canlı `75/75` Sistem Doğrulaması (v2.0)

Tüm hibrit ağırlıklar ve karar eşikleri ayrık bir validation kümesinde (`35` bilinen / `20` yabancı) seçilmiş, ardından dokunulmamış test kümesinde (`35` bilinen / `20` yabancı) tekil `ORB+RANSAC` taban çizgisiyle kıyaslanmıştır (`results/hybrid_matcher_calibration.json`):

| Tür | Seçilen Hibrit Füzyon | ORB → Hibrit Rank-1 | ORB → Hibrit AUROC | ORB → Hibrit EER | ORB → Hibrit DIR | Test FAR (%) | Eşik (`τ`) |
| --- | --- | :---: | :---: | :---: | :---: | ---: | ---: |
| **Sığır** | `0,40 orb_roi + 0,60 sift_full` | 100,0% → **100,0%** | 0,9986 → **1,0000** | 3,93% → **0,00%** | 100,0% → **100,0%** | 5,0% | `0,0410` |
| **Köpek** | `0,40 orb_roi + 0,60 sift_full` | 37,14% → **54,29%** | 0,7014 → **0,7021** | 42,14% → **37,50%** | 17,14% → **22,86%** | 0,0% | `0,0287` |
| **Kedi** | `0,30 orb_roi + 0,30 sift_roi + 0,40 sift_full` | 82,86% → **97,14%** | 0,9164 → **0,9786** | 17,14% → **7,86%** | 71,43% → **91,43%** | 0,0% | `0,0342` |

**Canlı Üretim Sunucusu (`POST /identify`, 75 Ayrı 4. Sorgu Fotoğrafı):**
Her biri **3'er gerçek kayıt fotoğrafı** ile SQLite + `animal_aux_features` veritabanına kaydedilmiş 75 hayvanlık temiz kurumsal hesap (`biyometri.merkez.elazig@mabis.local`) üzerinde, kayıtta hiç kullanılmamış 75 ayrı 4. fotoğraf canlı FastAPI sunucusuna gönderilmiştir (`results/corp_hybrid_75_live_verification.json`):

| Tür | Önceki ORB Doğru+Bilinen | **Yeni Hibrit Doğru+Bilinen** | Yanlış Bilinen | Eşik Altı / 0 | Skor (min / ort / maks) | Ort. Süre |
| --- | :---: | :---: | :---: | :---: | :---: | ---: |
| **Sığır (25)** | 15/25 (%60,0) | **23/25 (%92,0)** | 1 | 1 | `0,0000 / 0,3029 / 0,6064` | 4,14 sn |
| **Kedi (25)** | 8/25 (%32,0) | **23/25 (%92,0)** | 1 | 1 | `0,0265 / 0,1927 / 0,5315` | 13,79 sn |
| **Köpek (25)** | 3/25 (%12,0) | **5/25 (%20,0)** | 1 | 19 | `0,0100 / 0,0691 / 0,6783` | 4,31 sn |

### 5.7 Büyükbaş Burun Kirliliği / Kapanma Kapısı Doğrulaması

Ek veri indirmeden, yerel `D1` (`4.923`) ve `D2` (`2.847`) sığır arşivlerindeki toplam **`7.770` gerçek görüntü** salt-okunur taranarak aday kontakt sayfaları oluşturulmuş; görsel doğrulamayla **`124` gerçek saman/yem/çamur kapanmalı (`55` birey)** ve **`266` temiz (`167` zor negatif + `99` kontrol, `189` birey)** görüntü küratörlenmiştir. Asgari boyut (`28`) ve yinelenen görsel (`5`) elemesinden sonra kalan `357` özgün görüntü (`242` temiz, `115` kapanmış), `animalGroup` bazında sıfır kimlik örtüşmesiyle `train` (`229`), `validation` (`57`: `38` temiz / `19` kapanmış) ve dokunulmamış `test` (`71`: `48` zor negatif temiz / `23` kapanmış) kümelerine bölünmüştür (`data/splits/cattle_occlusion_split.json`). Validation kıyaslamasında (`results/cattle_occlusion_eval.json`) 5 klasik model arasında en yüksek başarımı **`RandomForest_Shallow`** (`val Acc = %77,19`, `val ROC-AUC = 0,8809`, kalibre `τ = 0,59` ile `val FRR = %7,89`) elde etmiştir (`HistGradientBoosting_Reg`: `0,8698`, `LinearSVC`: `0,8518`, `RBF_SVC`: `0,8338`, `LogisticRegression_L2`: `0,8227`).

| Değerlendirme Kümesi / Aşama | Doğruluk (%) | Dengeli Doğruluk (%) | ROC-AUC | Temiz Yanlış Ret (FRR %) | Kapanma Yakalama (Recall %) |
| --- | :---: | :---: | :---: | :---: | :---: |
| Dokunulmamış Test (`N = 71`) — Aşama 1 Sezgisel (`heuristic_v1`) | 73,24 | 76,81 | — | 33,33 (`16/48`) | 86,96 (`20/23`) |
| **Dokunulmamış Test (`N = 71`) — Aşama 2 `RandomForest_Shallow` (`τ = 0,59`)** | **83,10** | **80,71** | **0,8986** | **12,50 (`6/48`)** | **73,91 (`17/23`)** |
| Genel `D1_val` (`N = 268`) — İlk Kalibresiz Sezgisel Kural | — | — | — | 47,39 (`127/268`) | — |
| Genel `D1_val` (`N = 268`) — Kalibreli Aşama 1 Sezgisel | — | — | — | 11,19 (`30/268`) | — |
| **Genel `D1_val` (`N = 268`) — Aşama 2 Saf ML / Final ML + Aşırı Koruyucu** | — | — | — | **4,10 (`11/268`) / 7,09 (`19/268`)** | — |

Ayrıca telefon test setindeki `6/6` temiz sığır fotoğrafı düşük kirlilik olasılığıyla (`p = 0,045–0,170`) sorunsuz kabul edilirken, iki farklı hayvana ait `10/10` gerçek saman/yem kapanmalı sığır fotoğrafı (`animal_0116`, `d2_animal_0401`; `p = 0,72–0,91`) canlı FastAPI sunucusunda yalnızca kapanma nedeniyle reddedilmiştir.

### 5.8 Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Doğrulaması (v2) ve Bağımsız `3×3×5` İnternet Doğrulaması

Kimlik-ayrık `validation` ve dokunulmamış `test` havuzlarından (`1024 px` mobil yükleme boyutu) aynı birey (`A1, A2, A3`), karışık `2+1` (`A1, A2, B1`) ve tam farklı `1+1+1` (`A1, B1, C1`) üçlüleri değerlendirilmiştir (`results/enrollment_consistency_calibration.json`, `results/enrollment_consistency_v2_eval.json`). Köpek ve kedide `51-D` klasik ML + `connected_with_floor` kuralı devreye alınmış; önceki `v1` kompozit eşik taban çizgisi karşılaştırma amacıyla tabloda parantez içinde belirtilmiştir:

| Tür (`val / test` birey) | `validation` Seçimi / Model | Test Aynı Birey TAR (%) | Test `2+1` Ret (%) | Test `1+1+1` Ret (%) | Pairwise AUROC (Val / Test) | EER (Test) |
| --- | --- | :---: | :---: | :---: | :---: | :---: |
| **Sığır (`D1+D2`, `40 / 40`)** | `hybridMean ≥ 0,0091` (korundu) | **100,0 (`D1: 25/25`, `D2: 15/15`)** | **100,0 (`40/40`)** | **100,0 (`40/40`)** | `0,9819 / 0,9911` | — |
| **Kedi v2 (`D5`, `55 / 55`)** | `RandomForest_Shallow`, `connected_with_floor` (`τ=0,3050`, `taban=0,1677`) | **83,6 (`46/55`)** *(v1: 82,9)* | **90,9 (`150/165`)** *(v1: 91,4)* | **97,6 (`161/165`)** *(v1: 94,3)* | `0,9447 / 0,9425` *(v1: 0,9231)* | `%14,65` |
| **Köpek v2 (`D4`, `60 / 60`)** | `HistGradientBoosting_Reg`, `connected_with_floor` (`τ=0,5050`, `taban=0,2777`) | **66,7 (`40/60`)** *(v1: 77,8)* | **82,2 (`148/180`)** *(v1: 51,1)* | **96,1 (`173/180`)** *(v1: 71,1)* | `0,7877 / 0,8398` *(v1: 0,7877)* | `%24,44` |

Canlı regresyon denetiminde daha önce sızan `dog_TR_22924` (`pairProbs = [0,1456; 0,2237; 0,2578]`) ve `dog_TR_88645` (`[0,3275; 0,1506; 0,1920]`) karışık üçlüleri **hem çevrimdışı hem canlı `POST /register` üzerinden `registered = 0` ile reddedilmiştir**. Bilimsel şeffaflık açısından köpekte `2+1` reddinde `+31,1` ve `1+1+1` reddinde `+25,0` puanlık güvenlik sıçramasına karşılık düşük çözünürlüklü `D4` (`224×224`) setinde aynı-birey TAR'da `-11,1` puanlık bilinçli bir güvenlik–kullanılabilirlik ödünleşimi yaşanmıştır (aynı birey için gerektiğinde yeniden çekim istenir). Ayrıca yerel setlerden tamamen ayrık, açık lisanslı **`3×3×5 = 45` gerçek internet fotoğrafı** setinde (`Zenodo 10.5281/zenodo.7988559` `CC BY 4.0` + Wikimedia Commons; `results/internet_test_animals_3x3x5/MANIFEST.md`): **`45/45`** `QualityGate`, **`15/15`** sığır segmentasyonu, **`0`** yinelenen görsel, **`9/9`** aynı-birey kayıt kabulü, **`3/3`** `1+1+1` reddi, **`9/9`** `2+1` reddi ve görülmemiş `img_04/05` sorgularında **`13/18`** hibrit Rank-1 (sığır `6/6`, köpek `5/6`, kedi `2/6`; kalan `5` sorgu Rank-2) elde edilmiştir.

### 5.9 Sentetik Çoklu-Tür Kavram Kanıtı (Gerçek Veriden Ayrı)

Gerçek verilerden ayrı tutulan kontrollü 6 bozulma koşulu (aydınlatma, bulanıklık, gürültü, dönme, düşük ışık) kavram kanıtı deneyinde (tür başı `n = 20` sorgu) `ORB+RANSAC` üç türde de `%100,0` Rank-1 (`d'`: sığır `4,11`; köpek `3,76`; kedi `5,98`) üretirken, dönmeye duyarlı doku histogramları `%0–30` bandında kalmıştır.

### 5.10 Sistem Mühendisliği, Android İstemci ve Test Doğrulaması

- **FastAPI Arka Uç ve SQLite WAL:** `12` router altında **`68` OpenAPI uç noktası** (`58` yol), `17` kalıcı uygulama tablosu, `os.stat` önbellek tazeleme, `450` gerçek pasaport fotoğrafı servis eden korumalı medya/kamusal profil uç noktaları (`GET /animals/{animal_id}/public-profile`, `GET/POST /animals/{animal_id}/photos`), harita ihbarına kayıtlı hayvan bağlama (`linked_animal_id`, `linked_animal_snapshot_json`), `POST /register` içinde `isEnrolled` hizalaması ve başarısız kayıtta `registered = 0` garantisi.
- **Android (Kotlin / Jetpack Compose):** CameraX tarama, 3 boş yuvada toplu galeri seçimi, yüzdelik benzerlik skoru, 8 haneli salt-sayısal kullanıcı kimliği ve tek dokunuşla kopyalama, hesaba izole yüzsüz varsayılan avatar, haritada kayıtlı hayvan bilgisi/3 fotoğraf paylaşımı, sahip olmayan kullanıcılar için salt-okunur 3 fotoğraflı kimlik ve iletişim kartı, farklı hayvan tespitinde özel hata başlığı (`ResolveRegistrationRejectionTitle`), kaydırarak toplu takip, canlı grafikli raporlar ve tam ekran `osmdroid` harita + Google Maps yol tarifi.
- **Otomatik Test Güvencesi:** Tam **`205/205` Python `pytest`** testi (`40` test modülü) + **`76/76` Android JUnit** testi (`15` test paketi) = **281/281 geçen otomatik test**.

---

## 6. Tartışma, Sınırlamalar ve Gelecek Çalışmalar

v2.0 iyileştirmeleri, klasik yöntemlerin gerçek çoklu-tür verilerinde (`29.152` görüntü) hem tür güvenliği (`%98,15`), hem büyükbaş burun kirliliği koruması (`ROC-AUC = 0,8986`), hem de canlı tanıma doğruluğu (`cattle` ve `cat` için `%92,0`) açısından ürünleşebilir düzeye ulaştığını göstermiştir. Bununla birlikte bilimsel şeffaflık gereği beş açık sınırlama kaydedilmiştir:

1. **Düşük Çözünürlüklü Köpek Görüntüleri (`D4, 224×224`):** Köpek burun bölgesi çok az piksele sıkıştığından klasik Hibrit eşleştirici Rank-1'i `%37,14 → %54,29`'a ve canlı bilinen tanımayı `%12 → %20`'ye yükseltmiş olsa da sığır ve kedinin gerisindedir; yüksek çözünürlüklü burun veri seti veya onaylı Varyant B (derin gömme) karşılaştırması gereklidir.
2. **Üç Katmanlı Hibrit Arama Gecikmesi:** Kedi sorgularında tüm galeri üzerinde 3 katmanlı RANSAC doğrusal taraması ortalama `13,79 sn` sürmektedir (`cattle 4,14 sn`, `dog 4,31 sn`); binlerce kayıt için iki aşamalı (*Coarse-to-Fine*) ön eleme veya FLANN indeksleme gereklidir.
3. **Yüksek Çözünürlüklü Kedi Fotoğraflarında Bokeh ve Global Bulanıklık Etkisi:** D5 test kedilerinin `%96,75`'i tür kapısını geçerken, arka plan alan derinliği (bokeh) global Laplacian skorunu düşürdüğü için `%48,05`'i global `QualityGate` eşiğini geçmektedir; ROI-yerel netlik ölçümü önerilmektedir.
4. **Yoğun Çamur Kaplı Gerçek Sığır Örneği Azlığı:** Yerel `D1+D2` arşivinde (`7.770` görüntü) gerçek saman/yem/ot kapanmaları bol (`124` doğrulanmış) bulunurken, burun dokusunu tamamen örten yoğun düz çamur örnekleri sınırlı kalmıştır; bu nedenle çamur vakaları fiziksel koruyucu kurallarla desteklenmekte olup D3 Elazığ saha çalışmasında gerçek çamurlu örneklerin toplanması planlanmaktadır.
5. **Saha Genişlemesi ve Güvenlik:** Elazığ yerel saha veri seti (`D3`), canlılık/sahtecilik engelleme (*anti-spoofing*) ve büyüme kaynaklı şablon yaşlanması (*template aging*) gelecek çalışmaya bırakılmıştır.

---

## 7. Sonuç

MABIS (ZooID) v2.0, tamamen klasik sayısal görüntü işleme ve klasik makine öğrenmesi ilkeleriyle (**Varyant A**) geliştirilmiş, `29.152` gerçek görüntü üzerinde doğrulanmış uçtan uca bir çoklu-tür hayvan biyometri sistemidir. Sığırda D1 kapalı-küme `%94,41` Rank-1 ve hibrit testte `%100,0` Rank-1 (`AUROC = 1,0000`, `EER = %0,00`), gerçek D5 kedilerde hibrit `%97,14` Rank-1 (`DIR = %91,43`), 3 sınıflı saf görsel tür kapısında `%98,15` doğruluk (`30/30` çözünürlük değişmezliği, `9/9` cansız nesne nötr reddi), iki aşamalı klasik büyükbaş burun kirliliği kapısında `0,8986` ROC-AUC (`D1_val` yanlış reddi `%47,39 → %7,09`), `51-D` klasik ML ve `connected_with_floor` kuralına dayalı kayıt içi aynı-birey tutarlılık kapısı v2'de sığırda `%100,0/%100,0/%100,0`, kedide `AUROC = 0,9425` (`1+1+1` ret `%97,6`), köpekte `AUROC = 0,8398` (`2+1` ret `%82,2`, `1+1+1` ret `%96,1`) ile bağımsız `3×3×5` internet setinde `9/9` kabul ve `12/12` karışık ret, canlı `75/75` FastAPI testinde ise sığır ve kedide **`%92,0`** doğru tanıma başarımına ulaşılmıştır. `68` uç noktalı FastAPI arka ucu, `17` SQLite tablosu, `osmdroid` haritalı Android uygulaması ve `281/281` geçen otomatik testiyle hem akademik yayın hem de saha prototipi hedefleri doğrulanabilir biçimde tamamlanmıştır.

---

## Kaynakça

[1] W. E. Petersen, "The identification of the bovine by means of nose-prints," *Journal of Dairy Science*, vol. 5, pp. 249–258, 1922.  
[2] Y. Xiong, G. Li, and G. Erickson, "Beef cattle muzzle/noseprint database for individual identification," Zenodo Dataset, 2022. DOI: `10.5281/zenodo.6324361`.  
[3] G. Li, G. E. Erickson, and Y. Xiong, "Individual Beef Cattle Identification Using Muzzle Images and Deep Learning Techniques," *Animals*, vol. 12, no. 11, art. 1453, 2022. DOI: `10.3390/ani12111453`.  
[4] A. Noviyanto and A. M. Arymurthy, "Beef cattle identification based on muzzle pattern using a matching refinement technique in the SIFT method," *Computers and Electronics in Agriculture*, vol. 99, pp. 77–84, 2013.  
[5] A. I. Awad and M. Hassaballah, "Bag-of-visual-words for cattle identification from muzzle print images," *Applied Sciences*, vol. 9, no. 22, art. 4914, 2019.  
[6] A. Kaur, M. Kumar, and M. K. Jindal, "Shi-Tomasi corner detector for cattle identification from muzzle print image pattern," *Ecological Informatics*, vol. 68, art. 101549, 2022. DOI: `10.1016/j.ecoinf.2021.101549`.  
[7] S. U. Ahmed, J. Frnda, M. Waqas, and M. H. Khan, "Dataset of cattle biometrics through muzzle images," *Data in Brief*, 2024. PMCID: `PMC10869238`, DOI: `10.5281/zenodo.8377921`.  
[8] Lalit B. C., D. S. Chaudhary, and S. Nepal, "Open-Set Cattle Muzzle Identification: A Leakage-Controlled Benchmark and Evaluation Protocol," Muzzlenet Benchmark Repository (GitHub: `Dharmendra016/Muzzlenet`).  
[9] H. Girish et al., "Artificial intelligence based muzzle recognition technology for individual identification of animals (GoMukh)," *Indian Journal of Animal Sciences*, vol. 90, no. 7, pp. 1070–1073, 2020. DOI: `10.56093/ijans.v90i7.106684`.  
[10] O. Ermetin and Ş. Kahramanlı Örnek, "Deep-learning-based buffalo identification through muzzle pattern images," *Archives Animal Breeding*, vol. 68, pp. 473–484, 2025. DOI: `10.5194/aab-68-473-2025`.  
[11] D. H. Jang et al., "Dog Identification Method Based on Muzzle Pattern Image," *Applied Sciences*, vol. 10, no. 24, art. 8994, 2020.  
[12] R. Shinoda and K. Shiohara, "PetFace: A Large-Scale Dataset and Benchmark for Animal Identification," in *Proc. ECCV*, 2024. arXiv:`2407.13555`, DOI: `10.1007/978-3-031-72649-1_2`.  
[13] Omdia (J. Hong), "Smartphone Model Market Tracker 2Q25 — Smartphones now shipping with fewer cameras," Ağustos 2025.  
[14] T.C. Tarım ve Orman Bakanlığı (HAYGEM), "Sığır Cinsi Hayvanların Tanımlanması, Tescili ve İzlenmesi Yönetmeliğinde Değişiklik Yapılmasına Dair Yönetmelik," 11.09.2025.  
[15] S. Bara et al., "Deep learning assisted muzzle-based identification of Vrindavani cattle – A crossbred of India," *Journal of Dairy Research*, Cambridge University Press, 2025.  
[16] V. Singh et al., "Individual Buffalo Identification Through Muzzle Dermatoglyphics Images using Deep Learning Approaches," *J. Adv. Res. Applied Sciences Eng. Tech.*, vol. 59, no. 2, pp. 178–191, 2024. DOI: `10.37934/araset.59.2.178191`.  
[17] Cat Individual Images Dataset, "Cat face recognition using deep learning," 2018 (DariaKern *IndividualAnimalRe-IDDatasets* kürasyonu; bu projede 509 birey / 13.019 geçerli JPEG/PNG).  
[18] G. Mougeot, D. Li, and S. Jia, "A Deep Learning Approach for Dog Face Verification and Recognition (DogFaceNet)," *PRICAI*, 2019 (1.393 köpek / 8.363 hizalı 224×224 görüntü).
