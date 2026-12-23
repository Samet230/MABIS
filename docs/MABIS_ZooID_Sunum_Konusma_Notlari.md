# MABIS (ZooID) v2.0 — Sunum Konuşma Rehberi ve Jüri Soru-Cevap Hazırlığı

> **Hedef Süre:** 12–15 dakika sunum + 3–5 dakika canlı mobil demo / soru-cevap  
> **Sunum Dosyaları:** `docs/MABIS_ZooID_Proje_Sunumu.pdf` (16:9 PDF) ve `docs/MABIS_ZooID_Proje_Sunumu.html` (tarayıcıda `F11` tam ekran, `N` konuşmacı notları, `O` genel bakış).

---

## 1. Zaman Planı

| Bölüm | Slaytlar | Önerilen Süre | Amaç |
| --- | :---: | :---: | --- |
| Giriş, Problem ve Varyant A Kısıtları | 01–03 | ~2 dk | Motivasyonu, TÜRKVET/PETVET konumlanmasını ve klasik yöntem kararını netleştir |
| Sistem Mimarisi ve 7 Adımlı Çalışma Mantığı | 04–09 | ~5 dk | Sistemin nasıl çalıştığını adım adım (Kalite → Tür Kapısı → Parlama → ROI → Hibrit RANSAC) anlat |
| Veri Setleri ve Deneysel Kanıtlar (E1–E4, D5, Hibrit) | 10–14 | ~4 dk | 29.152 gerçek görüntü, kısayol giderimi ve canlı 75/75 sıçramasını rakamlarla kanıtla |
| Mobil Ürün, CBS Haritası, Testler ve Kapanış | 15–18 | ~3 dk | Çalışan Android + osmdroid uygulamasını, 281 testi ve dürüst sınırlamaları özetle |

---

## 2. Slayt Bazlı Konuşma Metni

### Slayt 01 — MABIS (ZooID)
- **Bölüm:** BİTİRME / SAYISAL GÖRÜNTÜ İŞLEME PROJE SUNUMU
- **Anlatım:** Hoş geldiniz. Bugün size yalnızca klasik sayısal görüntü işleme ve klasik makine öğrenmesi yöntemleriyle (Varyant A) geliştirdiğimiz çoklu tür hayvan biyometrik kimliklendirme sistemi MABIS (ZooID)'i sunacağım. Sunum boyunca önce problemi ve 3 katmanlı mimariyi, ardından görüntünün kameradan veritabanına kadar hangi matematiksel adımlardan geçtiğini, sonra 29.152 gerçek görüntü üzerindeki deney sonuçlarımızı ve en son çalışan mobil+CBS ürün prototipimizi paylaşacağım.

### Slayt 02 — Neden Görsel Hayvan Biyometrisi? Mevcut Yöntemlerin Sınırları
- **Bölüm:** 01 • PROBLEM VE MOTİVASYON
- **Anlatım:** Hayvancılıkta ve sahipsiz hayvan yönetiminde temel sorun bireysel kimliğin yaşam boyu güvenilir takibidir. Türkiye'de TÜRKVET kulak küpesi ve PETVET mikroçip yasal standarttır; ancak küpeler düşebiliyor veya değiştirilebiliyor, mikroçip ise invaziv ve okuyucu cihaz gerektiriyor. Sığır ve köpek burnundaki oluk-kabartı topolojisi tıpkı insan parmak izi gibi kalıcıdır. MABIS, yasal küpenin yerine geçmez; kayıp/sahte küpe ihtilaflarını önleyen temassız ikinci bir doğrulama katmanı ve sokak hayvanları için harita destekli kimlik ağı sunar.

### Slayt 03 — Neden Varyant A (Saf Klasik Görüntü İşleme) ve Katı Bilimsel Kurallar?
- **Bölüm:** 02 • KAPSAM VE TASARIM KISITLARI
- **Anlatım:** Projemizin en ayırt edici akademik kuralı Varyant A kısıtıdır: TensorFlow, PyTorch veya hazır CNN ağları kesinlikle kullanılmadı. Bunun üç nedeni var: ders/proje kapsamı gereği klasik sayısal görüntü işleme yöntemlerini derinlemesine göstermek, GPU gerektirmeyen açıklanabilir bir karar mekanizması kurmak ve hangi piksel/anahtar noktanın neden eşleştiğini şeffaf biçimde denetleyebilmek. Ayrıca sıfır veri sızıntısı kuralıyla tüm eşikler yalnızca validation kümesinde ayarlandı; test setleri kalibrasyon sırasında hiç görülmedi.

### Slayt 04 — Üç Katmanlı Modüler Mimari: İstemci ↔ FastAPI ↔ Biyometrik Çekirdek
- **Bölüm:** 03 • SİSTEM MİMARİSİ
- **Anlatım:** Sistemin büyük resmine bakalım. Sol sütunda Android mobil uygulamamız (Kotlin/Jetpack Compose) ve hızlı tarayıcı testi için Flask web paneli var. Ortada FastAPI arka ucumuz bulunuyor: 12 ayrı router altında 68 OpenAPI uç noktası sunuyor; ancak tek satır görüntü işleme kodu içermiyor, ağır işlemleri Starlette threadpool'a devrediyor. Sağda ise Python biyometrik çekirdeğimiz (src/) ve WAL modunda çalışan 17 tablolu SQLite veritabanı yer alıyor. YAML konfigürasyon dosyaları hem Python hem Android için tek doğruluk kaynağıdır.

### Slayt 05 — Bir Fotoğraf Çekildiğinde Arka Planda Neler Oluyor? (7 Adım)
- **Bölüm:** 04 • ÇALIŞMA MANTIĞI (UÇTAN UCA AKIŞ)
- **Anlatım:** Jüri için sistemin çalışma mantığını tek slaytta özetleyen akış budur. Kullanıcı kamerayla fotoğrafı çeker veya galeriden seçer. Önce 2. adımda Kalite, 3 Sınıflı Tür ve Büyükbaş Burun Kirliliği Kapısı devreye girer: bulanık, karanlık, yanlış türden, cansız nesneli veya saman/çamur kaplı sığır kareleri en başta elenir. 3. adımda ıslak burun parlaması onarılır ve CLAHE ile doku belirginleştirilir. 4. adımda türe özel ROI kırpılır. 5. adımda Hibrit ORB ve SIFT öznitelikleri çıkarılır. 6. adımda RANSAC geometrik doğrulamayla galerideki tüm 3'lü şablonlarla karşılaştırılır ve 7. adımda Match, Uncertain veya Unknown kararı verilir.

### Slayt 06 — Kalite Kapısı, Sığır Kirlilik Kapısı, 3 Sınıflı Tür Kapısı ve PCA OOD
- **Bölüm:** 05 • ÇALIŞMA MANTIĞI — ADIM 1 & 2
- **Anlatım:** Kötü, kirli, farklı hayvana ait veya alakasız bir fotoğrafın galeriye girmesi tüm biyometrik eşleştirme kalitesini bozar. Bu yüzden çok katmanlı bir savunma hattımız var. İlk katmanda Laplacian netlik, parlaklık, çözünürlük, yinelenen görsel engeli ve yeni Kayıt İçi Aynı-Birey Tutarlılık Kapısı v2 (51-D klasik ML + connected_with_floor graf kuralı) denetlenir: farklı hayvanların net fotoğrafları tek kayda karıştırılırsa sığırda %100/%100/%100, kedide (RandomForest) %90,9/%97,6 (AUC 0,943) ve köpekte (HistGradientBoosting) %82,2/%96,1 (AUC 0,840; v1'e göre +31,1/+25,0 puan!) oranında engellenir. Büyükbaş sahasında 189-D RandomForest_Shallow kirlilik kapısı 0,8986 ROC-AUC elde etti. Sağda ise kısayoldan arındırılmış 696-D LinearSVC tür kapısı (%98,15) ve 9/9 cansız nesne nötr reddi sağlayan 3 altuzaylı PCA OOD katmanını görüyorsunuz.

### Slayt 07 — Islak Burun Parlaması Bastırma, Ön İşleme ve Tür Bazlı Segmentasyon
- **Bölüm:** 06 • ÇALIŞMA MANTIĞI — ADIM 3 & 4
- **Anlatım:** Sahada çekilen fotoğraflarda bizi en çok zorlayan sorun ıslak burun üzerindeki parlak güneş/flaş yansımaları oldu. E4 hata analizimiz D2 saha hatalarının %67,1'inin bundan kaynaklandığını gösterdi. Bu yüzden CLAHE öncesinde klasik bir parlama bastırma filtresi ekledik: HSV uzayında çok parlak ve düşük doygunluklu pikselleri bulup sadece alanın %2,5'inden küçük yerel damlacıkları Telea inpainting ile onarıyoruz; böylece beyaz tüy veya arka plan bozulmuyor. Ardından CLAHE, medyan filtre ve türe özel segmentasyon ile 300×300 standart ROI üretiyoruz.

### Slayt 08 — Klasik Öznitelik Aileleri: Doku Histogramları vs Yerel Anahtar Noktalar
- **Bölüm:** 07 • ÇALIŞMA MANTIĞI — ADIM 5
- **Anlatım:** Sistemde iki ana klasik öznitelik ailesini sistematik olarak karşılaştırdık. Sol tarafta doku aileleri var: 4×4 ızgaralı uniform LBP (160 boyut) ve 16 seviyeli GLCM (72 boyut). Bunlar iyi hizalanmış makro sığır burnunda %94,41 gibi çok yüksek kapalı-küme başarısı verir; ancak kafa döndüğünde veya açık-kümede kosinüs benzerliği 0,98–1,00 arasına sıkıştığı için yabancı hayvanları ayırmakta zorlanır. Sağda ise ORB ve SIFT anahtar noktaları var: Lowe oran testi ve RANSAC homografi ile geometrik olarak tutarlı noktaları saydığı için açı/ölçek değişimine dayanıklıdır ve açık-kümede çok daha keskin ayrım sağlar.

### Slayt 09 — Klasik Hibrit Eşleştirici (ORB + SIFT + RANSAC) ve 3'lü Kayıt Mimarisi
- **Bölüm:** 08 • ÇALIŞMA MANTIĞI — ADIM 6 & 7
- **Anlatım:** Canlı testlerde tek başına ORB kullanıldığında bazı kayıtlı hayvanların bulunamadığını fark ettik ve sistemin üretim varsayılanını Klasik Hibrit Eşleştiriciye yükselttik. Tek bir kareden hem kırpılmış ROI üzerinde ORB ve SIFT, hem de tam kadraj üzerinde SIFT çıkarıyoruz. Yardımcı SIFT verileri float32+uint8+zlib ile sıkıştırılarak SQLite animal_aux_features yan tablosunda saklanıyor; böylece eski ORB kayıtları da bozulmuyor. Her hayvan artık 3 farklı fotoğrafla kaydediliyor ve tarama sırasında 3 şablonun en güçlü ağırlıklı RANSAC skoru validation'da kalibre edilen tür eşikleriyle karşılaştırılıyor.

### Slayt 10 — 29.152 Gerçek Görüntü Envanteri (D1–D5) ve Dört Katmanlı Protokol
- **Bölüm:** 09 • VERİ SETLERİ VE DENEY PROTOKOLLERİ
- **Anlatım:** Şimdi deneysel doğrulama bölümüne geçiyoruz. Toplam 29.152 doğrulanmış gerçek görüntüyle çalıştık: D1 Zenodo kırpılmış sığır (4.923), D2 Pakistan mobil tam yüz sığır (2.847), D4 DogFaceNet köpek (8.363) ve v2.0'da NTFS hardlink ile sıfır ek disk alanıyla entegre ettiğimiz D5 gerçek kedi veri seti (509 birey, 13.019 geçerli JPEG/PNG). Grafikte solda D5 gerçek kedilerde klasik doku yöntemlerinden 3 katmanlı Hibrit eşleştiriciye çıktıkça Rank-1'in %40,9'dan %97,1'e yükseldiğini ve EER'nin %54,2'den %7,9'a düştüğünü görüyorsunuz.

### Slayt 11 — Sığırda Kapalı-Küme (D1: %94,41) ve Etki Alanı Kayması (D1 ↔ D2)
- **Bölüm:** 10 • DENEYSEL SONUÇLAR I (E1 & E2)
- **Anlatım:** D1 Zenodo sığır veri setinde 3 bağımsız rastgele tohum ortalamasında 4×4 LBP %94,41 ± 0,79 Rank-1 doğruluğa ulaşarak klasik yöntem literatüründeki %75–93 bandını aştı. LBP+GLCM ise en yüksek karar verilebilirlik indeksini (d'=1,08) verdi. Ancak D1 makro çekimden D2 mobil tam yüz çekimine geçtiğimizde ciddi bir domain shift gözledik: tekil LBP -37,26 puan düşerken LBP+GLCM füzyonu %64,70 ile tekil LBP'yi +7,55 puan geride bıraktı. Ayrıca çapraz eşik transferi, yeni kamera ortamında hedef validation kümesiyle yeniden eşik kalibrasyonunun şart olduğunu bilimsel olarak kanıtladı.

### Slayt 12 — Açık-Küme Bilinmeyen Reddi (E3) ve Parlama Kök-Neden Keşfi (E4)
- **Bölüm:** 11 • DENEYSEL SONUÇLAR II (E3 & E4)
- **Anlatım:** Solda E3 açık-küme sonuçları var: 2.010 test sorgusunun 1.043'ü sistemde hiç kaydı olmayan yabancı sığırlardan oluşuyor. LBP+GLCM 0,8653 AUROC ve sıkı %1 FAR kısıtında %62,28 doğru teşhis oranı sundu. Sağda ise projemize yön veren E4 hata kök-neden grafiği yer alıyor: D2 mobil sahadaki 225 hatanın tam %67,1'i ıslak burun parlamasından kaynaklanıyordu. Buna karşı yazdığımız HSV+Telea parlama bastırma filtresi D2 iç doğrulamada ORB başarımını %86,67'den %90,00'a (+3,33 puan) yükseltti.

### Slayt 13 — 3 Sınıflı Saf Görsel Tür Kapısı: %98,15 Doğruluk ve Kısayol Giderimi
- **Bölüm:** 12 • DENEYSEL SONUÇLAR III (TÜRLER ARASI GÜVENLİK)
- **Anlatım:** Burada v2.0'ın en önemli güvenlik kazanımını görüyoruz. Sol grafikte 920 dokunulmamış test görüntüsünün karışıklık matrisi var: sığır %98,1, köpek %99,0, kedi %97,1 — genel doğruluk %98,15 ve Macro-F1 %98,06, üstelik örnek başına sadece 0,0256 milisaniye! Sağ grafikte ise önceki sorunların nasıl çözüldüğü görülüyor: siyah-beyaz kediler dahil telefon test kedileri %33,3'ten %100'e çıktı, çözünürlük stres testi 0/10'dan 30/30'a yükseldi ve kupa/klavye/kâğıt gibi cansız nesneler 9/9 nötr reddedildi.

### Slayt 14 — ORB → Hibrit (ORB+SIFT+RANSAC) Sıçraması ve Canlı 75/75 FastAPI Testi
- **Bölüm:** 13 • DENEYSEL SONUÇLAR IV (KLASİK HİBRİT EŞLEŞTİRİCİ)
- **Anlatım:** Bu slayt Hibrit eşleştiricinin hem bilimsel testte hem de canlı üretim sunucusunda yarattığı farkı gösteriyor. Solda dokunulmamış 35 bilinen / 20 yabancı test seti var: sığır %100 Rank-1 ve 1,0000 AUROC ile %0,0 EER'ye ulaştı; kedi Rank-1 %82,9'dan %97,1'e, açık-küme DIR %71,4'ten %91,4'e sıçradı; köpek Rank-1 %37,1'den %54,3'e çıktı ve sıfır FAR korudu. Sağda ise her biri 3 fotoğrafla kaydedilen 75 hayvanlık temiz kurumsal hesabın canlı FastAPI POST /identify sonuçları var: görülmemiş 4. fotoğraflarda sığır %60'tan %92'ye, kedi %32'den %92'ye, köpek %12'den %20'ye yükseldi.

### Slayt 15 — Üç Rol, Tek Uygulama: Bireysel, Kurumsal ve Root Yönetici Akışları
- **Bölüm:** 14 • MOBİL ÜRÜN EKOSİSTEMİ (ANDROID / COMPOSE)
- **Anlatım:** MABIS yalnızca bir Python algoritması değil, fiziksel Android cihazda çalışan eksiksiz bir mobil uygulamadır. Üç ayrı rolü destekler: Bireysel kullanıcılar 8 haneli salt-sayısal User ID ve tek dokunuşla kopyalama, hesaba izole yüzsüz varsayılan avatar, parmağını kaydırarak toplu takip ve grafikli 5 km raporlarla çalışır; taramada veya haritada başkasının kayıtlı hayvanına rastlandığında 3 fotoğraf ve sahip iletişim bilgileri salt-okunur bilgi kartında açılır. Kurumsal hesaplar (veteriner, belediye, barınak) 3'er fotoğraflı sürü/klinik kaydı tutar, harita görünürlüğünü yönetir ve vatandaş ihbarlarına yanıt yazar. Root yönetici ise kurumsal başvuruları ve kurum konum değişiklik taleplerini onaylar.

### Slayt 16 — Gerçek Zamanlı osmdroid Harita, Çoklu Etiketli İhbar ve Kurum Yönlendirme
- **Bölüm:** 15 • CANLI CBS / HARİTA MODÜLÜ
- **Anlatım:** Uygulamamızdaki harita modülünü klasik il-ilçe-mahalle açılır listelerinden tamamen ayırıp gerçek bir CBS haritasına dönüştürdük. Native osmdroid ve OpenStreetMap tabanlı tam ekran harita, GPS izniyle kullanıcının konumunu alır. Modern filtre paneliyle yarıçap, kurum türü ve 5 çoklu ihbar etiketi (saldırgan, hasta, aç, başıboş, kayıp) anlık filtrelenir. İhbar oluşturulurken sahadan fotoğraf eklenebilir veya sistemde kayıtlı bir hayvanın 3 fotoğraflı bilgi ve sahip iletişim kartı doğrudan noktaya bağlanabilir; 12 saat ile 1 ay arası geçerlilik süresi seçilir, ya topluluğa açılır ya da 10 km içindeki onaylı kurumlara (belediye öncelikli) özel gönderilir. Yol tarifi doğrudan Google Maps uygulamasını açar.

### Slayt 17 — Test Güvencesi (281/281) ve Bilimsel Şeffaflıkla Açık Sınırlamalar
- **Bölüm:** 16 • YAZILIM KALİTESİ VE DÜRÜST SINIRLAMALAR
- **Anlatım:** Bir mühendislik projesini güçlü kılan yalnızca yüksek rakamları değil, test güvencesi ve eksiklerini dürüstçe ölçüp bilmesidir. Sol sütunda 40 Python test modülünde 205/205 pytest ve 15 Android test paketinde 76/76 JUnit olmak üzere toplam 281 otomatik testimizin tamamının geçtiğini görüyorsunuz. Sağ sütunda ise sahada ölçtüğümüz somut sınırlamaları açıkça paylaşıyoruz: 224×224 düşük çözünürlüklü köpek verisi, kedi 3-katman RANSAC'ın 13,8 sn'lik tarama süresi, bokehli D5 kedi fotoğraflarında global Laplacian etkisi, yerel arşivde yoğun düz çamur kaplı sığır örneklerinin azlığı ve canlılık (anti-spoofing) konusu.

### Slayt 18 — Özet Katkılar, Yol Haritası ve Canlı Demo
- **Bölüm:** 17 • SONUÇ VE GELECEK YOL HARİTASI
- **Anlatım:** Özetlemek gerekirse MABIS (ZooID) v2.0, derin öğrenme kullanmadan tamamen klasik sayısal görüntü işleme ve klasik makine öğrenmesiyle 29.152 gerçek görüntü üzerinde doğrulanmış, sığır ve kedide canlı %92 tanıma, %98,15 tür güvenliği ve 0,8986 ROC-AUC büyükbaş burun kirliliği korumasına ulaşan eksiksiz bir mobil+API sistemidir. Bir sonraki aşamada Coarse-to-Fine indeksleme ile hızı saniye altına indirmeyi, ROI-yerel netlik ölçümünü, gerçek çamurlu sığır örneklerini de içeren Elazığ yerel saha veri setini (D3) ve akademik onay hâlinde Varyant B derin öğrenme kıyaslamasını hedefliyoruz. Dinlediğiniz için teşekkür ederim; sorularınızı yanıtlamaya ve telefon üzerinden canlı demo göstermeye hazırım.

---

## 3. Olası Jüri Soruları ve Kısa, Net Cevaplar

1. **Neden derin öğrenme (CNN / ArcFace) kullanmadınız?**  
   *Cevap:* Proje ve Sayısal Görüntü İşleme dersi kapsamı gereği **Varyant A (saf klasik CV/ML)** kuralına sadık kaldık. Bu sayede GPU gerektirmeyen, tamamen açıklanabilir ve hangi anahtar noktaların geometrik olarak eşleştiğini kanıtlayabilen bir çekirdek kurduk. İzin/onay verilirse aynı değerlendirme protokolüyle Varyant B karşılaştırmasına mimari olarak hazırız.

2. **LBP D1'de %94,41 verdiyse neden canlı sistemde Hibrit `ORB+SIFT+RANSAC` seçtiniz?**  
   *Cevap:* LBP hizalanmış makro sığır burnunda (D1) çok güçlü; fakat E2'de açı/kamera değişince -37,26 puan düştü ve E3 açık-kümede kosinüs skorları `0,98–1,00` bandına sıkıştığı için yabancı hayvan reddi zorlaştı. Hibrit `ORB+SIFT+RANSAC` hem dönme/ölçek değişimine dayanıklı hem de canlı 75/75 testte sığır ve kedide **`%92,0`** doğru tanımaya ulaştı.

3. **Tür kapısında 'kısayol sızıntısı' dediğiniz olay tam olarak neydi?**  
   *Cevap:* İlk `species_features_v2` modelinde görüntünün çözünürlüğü (`logResolution`) ve en-boy oranı (`aspectRatio`) vardı. DogFaceNet `224×224`, D5 kedileri ise ~`3264×2976` olduğu için model görseli değil dosya boyutunu ezberlemişti — kediyi `224×224`'e küçültünce `0/10` oldu! Bu kısayolları tamamen silip saf görsel `v1` (696-D) + `LinearSVC` eğittik; `30/30` çözünürlük değişmezliği ve `N=920` testte **`%98,15`** doğruluk aldık.

4. **Cansız bir nesne (ör. kupa, klavye) çekilirse sistem ne yapıyor?**  
   *Cevap:* Her 3 tür için ayrı 32 bileşenli `PCA` altuzayı (`species_ood_v1.joblib`) çalıştırıyoruz. Yeniden yapılandırma hatası `1,0235`'i aşan görüntüler dağıtım-dışı (OOD) olarak işaretlenip başka bir hayvan türü iddia edilmeden nötr biçimde reddediliyor (`9/9` doğrulandı).

5. **Köpek başarımı neden sığır ve kedinin gerisinde kaldı (`%20` canlı / `%54,29` test)?**  
   *Cevap:* Kullandığımız açık D4 DogFaceNet seti `224×224` hizalı yüzlerden oluşuyor; burun bölgesi çok az piksele sıkışıyor. Klasik `ORB+SIFT` bu düşük pikselde çok az kararlı anahtar nokta bulabildiği için `19/25` örneği eşik altında güvenle `unknown` olarak reddetti (yalnızca `1/25` yanlış eşleşme, test FAR `%0`). Yüksek çözünürlüklü burun verisi veya Varyant B ile bu alan doğrudan iyileştirilebilir.

6. **Kedi taraması neden ortalama `13,79 sn` sürüyor? Nasıl hızlandırılır?**  
   *Cevap:* Kedi hibrit modeli 3 katmanlı (`orb_roi + sift_roi + sift_full`) RANSAC doğrulamasını galerideki tüm kedi kayıtlarıyla doğrusal (1:N) çalıştırıyor. İki aşamalı (*Coarse-to-Fine*) LBP/BoVW ön eleme veya FLANN indeksleme ile aday sayısı ilk 5–10 hayvana indirilerek saniye altına düşürülebilir.

7. **Büyükbaşın burnu saman, yem veya çamurla kaplıysa sistem yine de kabul ediyor mu?**  
   *Cevap:* Hayır. İlk aşamada saman telleri keskin kenar ürettiği için klasik Laplacian bulanıklık kapısını geçebiliyordu. Buna karşı Varyant A sınırlarında iki aşamalı klasik `CattleMuzzleOcclusionDetector` geliştirdik: yerel `D1+D2` arşivindeki `7.770` sığır görselinden görsel doğrulamayla küratörlenen `124` kapanmış + `266` temiz (`167` zor negatif) görüntü üzerinde `189-D` klasik öznitelikler + `RandomForest_Shallow` eğittik (`τ = 0,59`). Dokunulmamış `test` (`N=71`) setinde **`0,8986` ROC-AUC** ve `%83,10` doğruluk aldık, temiz burun FRR'sini `%33,33`'ten `%12,50`'ye, genel `D1_val` yanlış reddini `%47,39`'dan `%7,09`'a düşürdük. Ayrıca `allow_cattle_fallback_segmentation: false` ile başarısız segmentasyonun kör merkez-kırpmayla geçilmesi engellendi. Dürüst bir sınırlama olarak yerel arşivde çamur örneği az olduğu için yoğun çamur vakaları fiziksel kurallarla korunmakta ve D3 saha çekiminde toplanacaktır.

8. **Sokakta kayıtlı ama bana ait olmayan bir hayvanı taratırsam veya haritada kayıp ilanı görürsem sahibine nasıl ulaşırım?**  
   *Cevap:* `GET /animals/{animal_id}/public-profile` ve path-traversal korumalı `GET /animals/{animal_id}/photos/{filename}` uç noktaları ile harita odak noktalarındaki `linked_animal_id` / `linked_animal_snapshot_json` bağlantısı sayesinde, hayvanın sahibi olmayan kullanıcılar bile **salt-okunur bilgi kartında** hayvanın 3 fotoğrafını ve sahibinin iletişim bilgilerini görüp tek dokunuşla arayabilir; düzenleme yetkisi ise yalnızca sahibe/kuruma açıktır.

9. **Kullanıcı bir kayıt sırasında aynı türden 3 farklı hayvanın net fotoğrafını yüklerse ne oluyor?**  
   *Cevap:* `EnrollmentConsistencyChecker` v2 (Varyant A) kayıt öncesinde 3 karenin kendi aralarındaki `51-D` simetrik klasik öznitelik vektörünü (ORB/SIFT RANSAC + ön-plan CIELAB/HSV + `3×3` ayna değişmez Lab ızgarası + kürk ton farkları + HOG/LBP) eğitilmiş klasik ML modelleriyle skorlar ve `connected_with_floor` graf kuralıyla denetler. Karışık `2+1` veya `1+1+1` fotoğraflar veritabanına **0 kayıt** yazılarak reddedilir (önceki canlı sızıntılar `TR_22924` ve `TR_88645` dahil). Dokunulmamış testte sığırda **%100 / %100 / %100** (`AUC = 0,9911`), kedide (`RandomForest_Shallow`) **%83,6 TAR / %90,9 `2+1` ret / %97,6 `1+1+1` ret** (`AUC = 0,9425`), köpekte (`HistGradientBoosting_Reg`) **%66,7 TAR / %82,2 `2+1` ret / %96,1 `1+1+1` ret** (`AUC = 0,8398`; v1'e göre `+31,1`/`+25,0` puan, D4 TAR'da bilinçli `-11,1` puan güvenlik ödünleşimi) elde edilmiştir. Bağımsız `3×3×5` açık lisanslı internet setinde de `9/9` aynı-birey kabul, `3/3` `1+1+1` ret ve `9/9` `2+1` ret doğrulanmıştır.

10. **Canlı Demo Önerisi (2–3 dakika):**  
   - Uygulamaya `biyometri.merkez.elazig@mabis.local` / `Biyometri2026!` ile giriş yapın (`75` hayvan × `3` fotoğraf).  
   - Galeri `MABIS_Hibrit_75` klasöründen bir sığır (`01_Sigir_Hibrit_25`) ve bir kedi (`03_Kedi_Hibrit_25`) tarayıp yüzdelik benzerlik + 3 fotoğraflı pasaportu gösterin.  
   - Galeri `MABIS_Kirlilik_Test` klasöründen saman kaplı bir sığır burnu seçerek kirlilik kapısının reddettiğini canlı kanıtlayın.  
   - Harita sekmesinde Elazığ'daki 5 onaylı kurumu, kayıtlı hayvan bağlı ihbar kartını, çoklu etiket filtresini ve Google Maps yol tarifini gösterin.

---

## 4. Sunumdaki Tüm Grafik ve Diyagramların Detaylı Okuma Rehberi

> Bu bölüm sunumdaki **3 mimari/akış diyagramının (SVG)** ve **7 deneysel grafiğin (PNG)** her eksenini, rengini, eğrisini ve jüriye söylenecek temel mesajını adım adım açıklar.

### 4.1 Slayt 04 — Üç Katmanlı Sistem Mimarisi Diyagramı (SVG)
- **Görsel Yapı:** Soldan sağa **3 ana sütun** ve aralarında çift yönlü iletişim okları yer alır:
  1. **Sol Sütun — İstemci Katmanı:** Üst kutuda sahada kullanılan **Android uygulaması** (Kotlin + Jetpack Compose, CameraX canlı tarama + 3'lü toplu galeri, yerel `inJustDecodeBounds` ön kontrolü, tam ekran `osmdroid` harita + Google Maps, 3 kullanıcı rolü, `76/76` geçen JUnit testi). Alt mavi kutuda hızlı geliştirici/tarayıcı testi için **Flask Web Yönetim Paneli (`:5000`)** bulunur; Flask doğrudan `src/` modüllerini çağırır.
  2. **Orta Sütun — FastAPI Servis Katmanı (`:8000`):** İstemci ile `REST + JWT` üzerinden konuşur. Üst yeşil kutu 4 temel biyometrik uç noktayı (`POST /quality`, `/register`, `/identify`, `/verify`) gösterir; ağır görüntü işleme hesapları sunucuyu kilitlemesin diye **Starlette threadpool**'a aktarılır. Alt kutu `12` router modülü altında toplam **`68` doğrulanmış OpenAPI uç noktasını** (auth, profil, harita, kurumsal konum onayı, kamusal 3 fotoğraf profili, admin) listeler.
  3. **Sağ Sütun — Çekirdek ve Veritabanı:** Üst kutu tüm algoritmaların yaşadığı **`src/` Python biyometrik çekirdeğidir** (`quality/`, `preprocessing/`, `segmentation/`, `features/`, `matching/` — **`205/205` pytest**). Alt sarı kutu **SQLite WAL** kalıcı veritabanını (`17` tablo, `zlib` sıkıştırılmış SIFT yan tablosu `animal_aux_features`, süreçler arası sıfır-bağlantılı `os.stat` önbellek tazeleme) ve tüm eşiklerin tek kaynağı olan `configs/*.yaml` dosyalarını gösterir.
- **Jüriye Tek Cümlelik Mesaj:** *"API katmanında tek satır görüntü işleme kodu yoktur; istemci, servis ve çekirdek katmanları temiz arayüzlerle ayrılmıştır ve tüm sistem `281/281` otomatik testle korunur."*

### 4.2 Slayt 05 — 7 Adımlı Biyometrik Çalışma Mantığı Diyagramı (SVG)
- **Görsel Yapı:** Üst satırda **1 → 4**, alt satırda **5 → 7** numaralı kutular bir fotoğrafın ham kareden nihai kimlik kararına yolculuğunu gösterir:
  - **Adım 1 (Görüntü Alımı):** CameraX canlı yakalama veya 3'lü galeri seçimi; orijinal piksel boyutu doğrulanır; kayıtta 3 farklı fotoğraf zorunludur.
  - **Adım 2 (Kalite + Tür & Kirlilik):** Netlik (`Laplacian ≥ 45`), ışık (`[40–220]`), saf görsel 3 sınıflı tür kapısı (`LinearSVC 696-D`, `%98,15`, `0,026 ms`), cansız nesne kalkanı (`PCA OOD`) ve büyükbaş burun kirliliği kapısı (`RF AUC 0,899`) burada çalışır. Kötü kare içeri hiç alınmaz.
  - **Adım 3 (Parlama & Ön İşleme):** Islak burundaki küçük güneş/flaş parlamaları `HSV + Telea` ile onarılır, ardından gri dönüşüm + `CLAHE (2.0, 8×8)` + `3×3` medyan filtre + `300×300` normalizasyon uygulanır.
  - **Adım 4 (Tür ROI Segmentasyonu):** Sığırda Otsu + morfoloji + kontur (`D2 %100`, `D1 %99`), köpekte alt-orta burun kırpması, kedide Haar yüz tespiti + güvenli merkez yedeğiyle yalnızca biyometrik bölge kesilir.
  - **Adım 5 (Hibrit Klasik Öznitelik Çıkarımı):** Kırpılmış ROI'den `1.000` ORB ve `500` SIFT noktası, tam kadrajdan ayrıca `500` SIFT noktası çıkarılır (doku alternatifleri LBP 160-D / GLCM 72-D). Yardımcı SIFT verileri `zlib` ile sıkıştırılıp veritabanına yazılır.
  - **Adım 6 (RANSAC Geometrik Eşleştirme):** Brute-Force eşleştirme → `Lowe 0,75` oran testi → `RANSAC 5,0 px` homografi ile yalnızca geometrik olarak tutarlı noktalar sayılır; tür ağırlıklarıyla füzyon yapılır ve 3 kayıt karesinden en iyi skor seçilir.
  - **Adım 7 (Üçlü Açık-Küme Kararı):** Koyu lacivert kutuda 3 renkli karar şeridi vardır: **Yeşil `MATCH`** (`Skor ≥ τ_match`: kimlik bulundu + yüzde skor), **Sarı `UNCERTAIN`** (`τ_unk ≤ Skor < τ_match`: olası aday, tekrar çekim/doğrulama önerisi), **Kırmızı `UNKNOWN`** (`Skor < τ_unk`: sistemde kayıtsız, güvenle ret).
- **Jüriye Tek Cümlelik Mesaj:** *"Fotoğraf önce 4 katmanlı kalite/güvenlik kapısından geçer, parlaması onarılıp standartlaştırılır, sonra geometrik RANSAC füzyonuyla eşleştirilip kesin-belirsiz-yabancı şeklinde üç bölgeli karar verilir."*

### 4.3 Slayt 09 — Klasik Hibrit Eşleştirici (ORB + SIFT + RANSAC) Füzyon Şeması (SVG)
- **Görsel Yapı:** Soldan sağa 4 aşama vardır:
  1. **Sorgu Görüntüsü (Lacivert Kutu):** Kalite ve tür kapısını geçmiş fotoğraf iki kolda beslenir: `ROI (300×300)` ve `Tam Kadraj`.
  2. **3 Paralel Anahtar Nokta Katmanı:**
     - **Katman 1 (Mavi — `ORB ROI`):** `1.000` hızlı ikili nokta → Hamming mesafesi + Lowe (`0,75`) + RANSAC. Ağırlığı sığır/köpekte **`0,40`**, kedide **`0,30`**.
     - **Katman 2 (Zümrüt — `SIFT ROI`):** `500` adet `128-D` nokta → L2 mesafesi + Lowe + RANSAC. Yalnızca kedide yüz mikro-dokusu için **`0,30`** ağırlıkla devreye girer (sığır/köpekte `0,00`).
     - **Katman 3 (Lacivert — `SIFT Tam Kadraj`):** `500` adet `128-D` nokta → kadraj/ölçek/açı değişiminde ROI kenarı kaçarsa bile tüm yüz/burun bağlamını kurtarır. Ağırlığı sığır/köpekte **`0,60`**, kedide **`0,40`**.
  3. **Ağırlıklı Füzyon Kutusu:** $S = \sum w_m \cdot S_m$ formülüyle tek hibrit skor üretilir. Eski ORB-only kayıtlar varsa eksik katman ağırlıkları otomatik normalize edilir (geriye dönük uyumluluk). Bir hayvanın 3 kayıt fotoğrafı arasından **en yüksek (`max`) skor** o hayvanın eşleşme skoru alınır.
  4. **Kalibre Karar Eşikleri (Sağ Kutu):** Yalnızca `validation` kümesinde ayarlanan tür bazlı eşikler gösterilir: **Sığır** (`τ_unk = 0,0410`, `τ_match = 0,1010`), **Kedi** (`0,0342` / `0,0942`), **Köpek** (`0,0287` / `0,0887`).
- **Jüriye Tek Cümlelik Mesaj:** *"Tek başına ORB dönme/ölçek değişiminde zayıf kalıyordu; ROI ve tam kadraj SIFT katmanlarını tür ağırlıklarıyla birleştirip her hayvanı 3 şablonla temsil ederek hem doğruluğu hem geriye uyumluluğu garanti altına aldık."*

### 4.4 Slayt 10 — D5 Kedi Yöntem İlerlemesi ve Veri Seti Envanteri (`fig_d5_cat_and_dataset_scale.png`)
- **Panel (a) — `D5 Gerçek Kedi (509 Birey) — Yöntem İlerlemesi` (Çift Eksenli Grafik):**
  - **Sol Y Ekseni (Sütunlar — Rank-1 Doğruluk %, yüksek daha iyi):** Soldan sağa yöntemler geliştikçe sütunlar basamak basamak yükselir: `GLCM (72-D)` **`%40,9`** → `LBP (160-D)` **`%74,7`** → `LBP+GLCM (232-D)` **`%77,2`** → `ORB+RANSAC (D5 E1)` **`%93,3`** → `Hibrit 3-Katman (D5 Test)` **`%97,1`**.
  - **Sağ Y Ekseni (Kırmızı Çizgi — EER %, düşük daha iyi):** Aynı yöntemler boyunca Eşit Hata Oranı tam tersi yönde sert biçimde aşağı iner: **`%54,2`** → **`%34,4`** → **`%32,5`** → **`%13,3`** → **`%7,9`**.
  - **Nasıl Okunur?** Sütunların yukarı çıkıp kırmızı hata çizgisinin dibe çökmesi, kedi yüzlerinde global doku histogramlarından (`%40–77`) geometrik anahtar nokta eşleştirmesine (`%93–97`) geçmenin dev kazanımını tek bakışta kanıtlar.
- **Panel (b) — `Çoklu Tür Gerçek Veri Envanteri (D1–D5)` (Yatay Çubuk Grafik):**
  - **X Ekseni:** Geçerli gerçek görüntü sayısı (toplam **`29.152`**). Çubuklar: **D1 Sığır (Zenodo)** lacivert `4.923` görsel (`268` birey), **D2 Sığır (Pakistan)** mavi `2.847` görsel (`459` birey), **D4 Köpek (DogFaceNet)** turuncu `8.363` görsel (`1.393` birey), **D5 Kedi (Cat Indiv.)** zümrüt yeşil `13.019` görsel (`509` birey).
- **Jüriye Tek Cümlelik Mesaj:** *"Çalışmamız küçük bir oyuncak veri setinde değil, 3 türden 29.152 gerçek görüntü üzerinde yapıldı; gerçek kedilerde klasik yöntemleri adım adım geliştirerek Rank-1'i `%40,9`'dan `%97,1`'e çıkarıp hatayı (EER) `%54,2`'den `%7,9`'a indirdik."*

### 4.5 Slayt 11 (Sol) — E1 Protokolü: D1 Sığır Yöntem Karşılaştırması (`e1_rank1_comparison.png`)
- **Ne Gösteriyor?** Kontrollü makro çekimli **D1 Zenodo Sığır** veri setinde (`268` birey, `3` bağımsız rastgele bölme ortalaması) üç klasik doku yönteminin kapalı-küme **Rank-1 Doğruluk (%)** kıyaslamasıdır.
- **Sütunlar:** Mavi **`LBP`: `%94,41`**, Yeşil **`GLCM`: `%63,76`**, Mor **`LBP_GLCM`: `%92,43`**.
- **Nasıl Okunur?**
  - `LBP (%94,41)`, burnu `4×4 = 16` hücreye bölüp her hücrenin mikro kabartı/oluk desenini ayrı kodladığı için hizalanmış makro çekimde klasik literatür bandını (`%75–93`) aşar.
  - `GLCM (%63,76)` tüm burun üzerinden tek bir global eş-oluşum istatistiği aldığı için konum bilgisini kaybeder ve tek başına geride kalır.
  - `LBP_GLCM (%92,43)` Rank-1'de LBP'nin 2 puan altında kalsa da en yüksek karar verilebilirlik indeksini (`d' = 1,08`) ve en düşük EER'yi (`%18,73`) verir.
- **Jüriye Tek Cümlelik Mesaj:** *"İyi hizalanmış makro sığır burnunda 4×4 LBP tek başına `%94,41` ile klasik literatürün üst bandını geçmektedir."*

### 4.6 Slayt 11 (Sağ) — E2 Protokolü: Çapraz Veri Seti (`D1 ↔ D2`) ve Domain Shift (`e2_cross_dataset_comparison.png`)
- **Sol Alt Grafik (`Veri Kümeleri Arası Rank-1 Karşılaştırması`):**
  - **Lacivert çubuklar:** `D1 (Zenodo Macro)` — yakın çekim, kontrollü kırpılmış burunlar.
  - **Turuncu çubuklar:** `D2 (Pakistan Mobile)` — sahada telefonla çekilmiş tam yüz sığır fotoğrafları (otomatik segmentasyondan geçirilmiş).
  - **Kritik Okuma:** D1'den D2'ye geçilince her yöntemde keskin bir **etki alanı kayması (domain shift)** görülür: `LBP` `%94,4 → %57,1` (**`-37,3` puan** çöküş), `GLCM` `%63,8 → %55,1`, `LBP_GLCM` `%92,4 → %64,7`. Turuncu sütunlarda açık ara en iyi olan **`LBP_GLCM (%64,7)`**, zorlu mobil sahada tekil LBP'yi **`+7,55` puan** geçer.
- **Sağ Alt Grafik (`Doğrulama EER Karşılaştırması — Düşük İyi`):**
  - **Mor çubuklar:** `D1 EER` (`LBP %19,3`, `GLCM %22,8`, `LBP_GLCM %18,7`).
  - **Pembe çubuklar:** `D2 EER` (`LBP` `%35` eksen tavanını aşarak **`%35,57`**, `GLCM %26,5`, `LBP_GLCM %33,4`).
  - **Kritik Okuma:** Kamera, ışık ve mesafe değişince doğrulama hata oranı (EER) belirgin yükselir; alt şeritte belirtildiği gibi D1'de seçilen eşik doğrudan D2'ye taşındığında FRR `%65–85`'e fırlar. Bu yüzden yeni saha ortamında hedef `validation` setiyle eşik kalibrasyonu zorunludur.
- **Jüriye Tek Cümlelik Mesaj:** *"Tek veri setinde `%94` almak yetmez; farklı telefon ve saha ortamına (D2) geçince tekil LBP `-37` puan düşerken, füzyon `+7,55` puan daha dayanıklı kalmış ve bize saha hatalarının kök nedenini araştırmamız gerektiğini göstermiştir."*

### 4.7 Slayt 12 (Sol) — E3 Protokolü: Açık-Küme Tanıma ve Bilinmeyen Reddi (`e3_open_set_evaluation.png`)
- **Sol Alt Grafik (`Açık-Küme Ayrışım Başarımı — AUROC & DIR`):**
  - `2.010` test sorgusunun `1.043`'ü sistemde **hiç kaydı olmayan yabancı** hayvanlardır.
  - **Lacivert çubuk (`Açık-Küme AUROC`, 0–1 arası, 1 mükemmel):** `LBP = 0,832`, `GLCM = 0,743`, **`LBP_GLCM = 0,865`**.
  - **Yeşil çubuk (`DIR @ FAR=1%`):** Yabancı hayvanların en fazla `%1`'ine yanlış onay verilecek sıkı eşikte, kayıtlı hayvanların kaçta kaçının doğru tanındığını gösterir: `LBP = 0,604 (%60,4)`, `GLCM = 0,039 (%3,9 — neredeyse sıfır!)`, **`LBP_GLCM = 0,623 (%62,3)`**.
- **Sağ Alt Grafik (`Skor Ayrışım Dağılımı — LBP Seed 0`):**
  - **X Ekseni:** `0,90 – 1,00` arasında **Kosinüs Benzerlik Skoru**. **Y Ekseni:** Örnek yoğunluğu (*Density*).
  - **Mavi histogram:** Sistemde kayıtlı (**Bilinen / Known**) hayvanların en yüksek benzerlik skorları (`~0,995–1,00` bandına yapışık).
  - **Kırmızı histogram:** Sistemde hiç kaydı olmayan (**Bilinmeyen / Unknown**) yabancı hayvanların en yüksek benzerlik skorları.
  - **Siyah kesikli dikey çizgi:** `FAR = %1` için seçilen karar eşiği **`τ = 0,988`**.
  - **KRİTİK GÖZLEM (Kosinüs Sıkışması):** Kırmızı dağılımın tepe noktası da `0,995`'lere kadar sokulup kesikli eşik çizgisinin sağına taşmaktadır! Doku vektörleri `0,98–1,00` gibi çok dar bir aralığa sıkıştığı için yabancı ile bilineni kesin ayırmak zordur. İşte canlı sistemde doku yerine **geometrik `ORB+SIFT+RANSAC` Hibrit Eşleştiriciye** geçmemizin matematiksel sebebi bu sağdaki grafiktir!
- **Jüriye Tek Cümlelik Mesaj:** *"Sağdaki dağılım grafiği doku histogramlarının neden `0,98–1,00` aralığına sıkıştığını ve yabancı hayvanları güvenle reddetmek için neden geometrik RANSAC eşleştirmesine geçtiğimizi doğrudan kanıtlıyor."*

### 4.8 Slayt 12 (Sağ) — E4 Hata Kök-Neden Analizi (`error_analysis_distribution.png`)
- **Ne Gösteriyor?** Yanlış eşleşen sorguların (`D1: 102 hata`, `D2: 225 hata`) nesnel görüntü işleme metrikleriyle hangi fiziksel nedenden bozulduğunu yüzde (%) olarak karşılaştırır.
- **Renkler:** **Lacivert** = `D1 Hata Payı (%)` (kontrollü makro), **Turuncu** = `D2 Hata Payı (%)` (mobil saha).
- **5 Kategori Çubukları:**
  1. **`Islak Parlama`:** D1 `%8,8` vs **D2 `%67,1` (`151/225` hata!)** — Mobil sahadaki en dev sütun! Islak sığır burnu güneş/flaşı ayna gibi yansıtıp mikro olukları beyaz lekeye çevirmiştir.
  2. **`Bulanıklık`:** D1 `%41,2` vs D2 `%22,2` — Hareket/odak kaybı kaynaklı hatalar.
  3. **`Pozlama/Kontrast`:** D1 `%1,0` vs D2 `%0,0` — CLAHE sayesinde neredeyse sıfır.
  4. **`Segmentasyon`:** D1 `%1,0` vs D2 `%0,0` — Segmentasyon neredeyse hiç hata üretmemiştir.
  5. **`Doku Benzerliği`:** D1 `%48,0` vs D2 `%10,7` — Temiz D1 fotoğraflarında kalan hatalar doğal olarak birbirine çok benzeyen iki ayrı burun dokusundan kaynaklanır.
- **Jüriye Tek Cümlelik Mesaj:** *"Hataları tahmin etmek yerine ölçtük; D2 mobil sahadaki hataların `%67,1`'inin ıslak burun parlaması olduğunu bulduk ve buna özel yazdığımız HSV+Telea filtresiyle D2 ORB başarımını `+3,33` puan artırırken temiz D1'de `%0` gerileme yaşadık."*

### 4.9 Slayt 13 — 3 Sınıflı Saf Görsel Tür Kapısı (`fig_species_gate_3class.png`)
- **Panel (a) — `3×3` Karışıklık Matrisi (`N = 920`, Doğruluk `%98,15`, Macro-F1 `%98,06`):**
  - **Satırlar:** Fotoğrafın **gerçek türü** (`Sığır n=212`, `Köpek n=400`, `Kedi n=308`). **Sütunlar:** Modelin **tahmin ettiği tür**. **Sağ renk skalası:** Sınıf içi yüzde (`%0` açık buz mavisi → `%100` koyu lacivert).
  - **Ana Köşegen (Doğru Tahminler — Koyu Lacivert):** `Sığır 208 (%98,1)`, `Köpek 396 (%99,0)`, `Kedi 299 (%97,1)`. Toplam `903 / 920` doğru!
  - **Köşegen Dışı (Hatalar — Neredeyse Beyaz):** Sığır → `2` köpek (`%0,9`), `2` kedi (`%0,9`); Köpek → **`0` sığır (`%0,0`!)**, `4` kedi (`%1,0`); Kedi → `5` sığır (`%1,6`), `4` köpek (`%1,3`).
  - *İnce Detay (Jüri Sorarsa):* Matris saf `argmax` tahminini (`2/212` sığır→köpek) gösterir; slaytın alt şeridindeki `3/212 (%1,4)` sayısı ise `dogInCattle` reddetme eşiği `τ = 0,45` uygulandığında `p(dog) ≥ 0,45` olup yanlış reddedilen sığırların gerçek oranıdır (`%1,42`).
- **Panel (b) — `Tür Kapısı İyileştirmeleri ve Kısayol Giderimi` (Yatay Çift Çubuk Grafik):**
  - **Gri-mavi çubuk:** `Önce (2 Sınıflı / v2 Kısayol)` — eski durum.
  - **Zümrüt yeşil çubuk:** `Sonra (v1 Saf Görsel + PCA OOD)` — güncel sistem.
  - **4 Kritik Kıyaslama:**
    1. `Telefon Kedi Kabulü (6 görsel)`: `%33,3 → %100,0` (siyah-beyaz kedilerin köpek sanılması tamamen bitti).
    2. `Çözünürlük Stres Testi (30 görsel)`: **`%0,0 → %100,0`** (ilk v2 modelinin dosya boyutunu ezberlediği yakalanıp kısayollar silindi!).
    3. `Köpek→Kedi Doğru Ret (N=400)`: `%94,8 → %99,0`.
    4. `Cansız Nesne Nötr Ret (9 test)`: **`%0,0 → %100,0`** (kupa, klavye, kâğıt artık başka hayvan sanılmadan PCA OOD ile nötr reddediliyor).
- **Jüriye Tek Cümlelik Mesaj:** *"Soldaki koyu köşegen `%98,15` doğruluğu, sağdaki yeşil çubuklar ise kısayol sızıntısını sıfırlayıp hem siyah-beyaz kedilerde hem de cansız nesnelerde `%100` güvenliğe ulaştığımızı kanıtlıyor."*

### 4.10 Slayt 14 — ORB → Hibrit Sıçraması ve Canlı 75/75 FastAPI (`fig_hybrid_before_after.png`)
- **Panel (a) — `Dokunulmamış Test Seti (35 Bilinen / 20 Yabancı)` (4 Çubuklu Gruplu Grafik):**
  - Her tür için 4 çubuk yan yanadır: **Gri** = `ORB Rank-1`, **Koyu Lacivert** = `Hibrit Rank-1`, **Çapraz Taralı Gri** = `ORB Açık-Küme DIR`, **Zümrüt Yeşil** = `Hibrit Açık-Küme DIR`. Üstteki açık mavi kutular Hibrit modelin `AUROC | EER` değerini gösterir:
    - **Sığır (Cattle):** 4 çubuğun hepsi tavan **`%100,0`** (`AUROC = 1,000 | EER = %0,0`).
    - **Köpek (Dog):** Rank-1 `%37,1 → %54,3` (`+17,2` puan), Açık-Küme DIR `%17,1 → %22,9` (`AUROC = 0,702 | EER = %37,5`; `224×224` düşük çözünürlük kısıtına rağmen sıfır FAR korunarak net artış).
    - **Kedi (Cat):** Rank-1 `%82,9 → %97,1` (`+14,2` puan), Açık-Küme DIR `%71,4 → %91,4` (**`+20,0` puan**; `AUROC = 0,979 | EER = %7,9`).
- **Panel (b) — `Canlı FastAPI POST /identify (75 Ayrı Sorgu)`:**
  - Gerçek çalışan sunucuya 3'er fotoğrafla kayıtlı `75` hayvanın görülmemiş `4.` fotoğrafları gönderilmiştir. **Gri** = `Önceki ORB (karma.klinik)`, **Zümrüt Yeşil** = `Yeni Hibrit (biyometri.merkez)`:
    - **Sığır:** `%60 → %92` (**`+32 puan`**, `23/25`).
    - **Köpek:** `%12 → %20` (**`+8 puan`**, `5/25`; `19`'u eşik altında güvenle `unknown`, yalnızca `1` yanlış eşleşme).
    - **Kedi:** `%32 → %92` (**`+60 puan`**, `23/25` — en büyük canlı iyileşme!).
- **Jüriye Tek Cümlelik Mesaj:** *"Hibrit ORB+SIFT+RANSAC mimarisi yalnızca çevrimdışı testte değil, canlı FastAPI sunucusunda da görülmemiş fotoğraflarda sığırda `+32`, kedide `+60` puan sıçrama sağlayarak her ikisini `%92` canlı tanıma düzeyine taşıdı."*

---

## 5. Sunumda Geçen Tüm Teknik Kelimeler ve Kısaltmalar Sözlüğü

> Sunum sırasında jüriden gelebilecek *"Bu kavram tam olarak ne anlama geliyor?"* sorularına anında ve sade yanıt verebilmeniz için Slayt 01–18 arasında geçen **tüm teknik terimler** 6 grupta toplanmıştır.

### 5.1 Biyometri, Veri Seti ve Deney Protokolü Terimleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve MABIS'teki Rolü |
| --- | :---: | --- |
| **MABIS / ZooID** | 01–18 | Projenin adı: *Multi-species Animal Biometric Identification System* — Sığır, köpek ve kediler için temassız görsel kimliklendirme ve CBS takip sistemi. |
| **TÜRKVET / PETVET** | 02 | T.C. Tarım ve Orman Bakanlığı'nın resmi kayıt sistemleri: TÜRKVET büyükbaş kulak küpesi, PETVET ev hayvanı mikroçip kayıt sistemidir. MABIS bunların yerine geçmez, doğrulayıcı ikinci katman sunar. |
| **RFID / Mikroçip** | 02 | Radyo frekansıyla çalışan, deri altına yerleştirilen elektronik kimlik etiketi. Özel okuyucu cihaz ve **invaziv** (vücut içine müdahale eden) işlem gerektirir. |
| **Muzzle Dermatoglyphics (Groove / Beads)** | 02 | Sığır ve köpek burun yüzeyindeki doğal oluk (*groove*) ve boncuksu kabartı (*beads*) topolojisi. Tıpkı insan parmak izi gibi doğumdan itibaren bireye özgü ve kalıcıdır (Petersen, 1922). |
| **Nasal Pad** | 07 | Köpeklerde burun ucunun nemli, desenli deri bölgesi; köpek segmentasyonunda alt-orta kadrajdan kırpılan ana biyometrik alandır. |
| **Varyant A vs Varyant B** | 01, 03, 18 | **Varyant A:** Yalnızca klasik sayısal görüntü işleme ve klasik ML (CNN/PyTorch/TensorFlow yok — aktif sistemimiz). **Varyant B:** Gelecekte onay alınırsa kıyaslanabilecek hafif derin öğrenme (MobileNetV3 + ArcFace) seçeneği. |
| **Deterministik** | 03 | Aynı giriş görüntüsü ve ayarlar verildiğinde her seferinde birebir aynı sonucu üreten, rastgele sürpriz yapmayan algoritma özelliği. |
| **Birey-Bazlı Ayrık Split (Identity-Disjoint)** | 03, 10 | Bir hayvanın tüm fotoğraflarının ya sadece `train`, ya sadece `validation`, ya da sadece `test` kümesinde yer alması. Aynı hayvan iki kümede birden bulunursa **veri sızıntısı (data leakage)** olur ve skorlar yapay şişer. |
| **Validation vs Test Kümesi** | 03, 09, 11 | **Validation (Doğrulama):** Model seçimi ve eşik (`τ`) ayarı için kullanılan küme. **Test:** Kalibrasyon boyunca hiç bakılmayan, yalnızca final başarıyı ölçmek için açılan dokunulmaz küme. |
| **Kısayol Öğrenmesi (Shortcut Learning)** | 06, 13 | Bir ML modelinin gerçek görsel desen yerine veri setindeki yan ipuçlarını (ör. köpeklerin `224×224`, kedilerin `3000 px` olması gibi çözünürlük/en-boy oranını) ezberlemesi. `logResolution` ve `aspectRatio` silinerek tamamen giderildi (`0/10 → 30/30`). |
| **Domain Shift (Etki Alanı Kayması)** | 10, 11 | Eğitim/kalibrasyon ortamı ile saha ortamı arasındaki kamera, açı, ışık ve çözünürlük farkı (D1 makro DSLR → D2 mobil tam yüz geçişi). |
| **E1 / E2 / E3 / E4 Protokolleri** | 10–12 | **E1:** Kapalı-küme (her sorgu galeride kayıtlı). **E2:** Çapraz veri seti aktarımı (`D1 ↔ D2`). **E3:** Açık-küme (sorguların bir kısmı hiç kaydı olmayan yabancı hayvanlar). **E4:** Hataların fiziksel kök-neden analizi. |
| **1:N Tanıma (`Identify`) vs 1:1 Doğrulama (`Verify`)** | 04, 17 | **1:N Tanıma:** *"Bu hayvan veritabanındaki kim?"* (tüm galeri taranır). **1:1 Doğrulama:** *"Bu fotoğraf gerçekten `ID=42` numaralı hayvana mı ait?"* (tek kimlikle kıyaslanır). |
| **Template Poisoning (Karma Şablon Zehirlenmesi)** | 06, 17 | Tek bir hayvan kaydı (`animal_id`) altına yanlışlıkla farklı hayvanların fotoğraflarının kaydedilip kimlik galerisinin bozulması; `EnrollmentConsistencyChecker v2` ile engellenir. |
| **NTFS Hardlink** | 10 | Windows dosya sisteminde aynı disk verisini ikinci bir klasör yolunda **sıfır ek disk alanı** harcayarak görünür kılan bağlantı (`D5` kedi seti bu yolla `data/raw/cat/` altına bağlandı). |
| **Anti-Spoofing (Canlılık Tespiti)** | 17, 18 | Kameraya gerçek hayvan yerine telefon ekranından veya kağıt baskıdan fotoğraf gösterilmesi hilesini yakalayan koruma (gelecek çalışma). |
| **Şablon Yaşlanması (Template Aging)** | 17 | Hayvan büyüdükçe (buzağı → ergin sığır) burun/yüz geometrisinin zamanla değişmesi nedeniyle eski kayıt şablonunun skorunun düşmesi riski. |
| **D1 / D2 / D3 / D4 / D5** | 01, 10, 18 | **D1:** Zenodo kırpılmış sığır (`4.923`). **D2:** Pakistan mobil tam yüz sığır (`2.847`). **D3:** Planlanan Elazığ yerel saha seti. **D4:** DogFaceNet köpek (`8.363`, `224×224`). **D5:** Cat Individual Images gerçek kedi (`13.019`). |

### 5.2 Biyometrik Performans ve İstatistik Metrikleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve Yorumlama Kuralı |
| --- | :---: | --- |
| **Rank-1 Doğruluk** | 08, 10, 11, 14 | Sistemin en yüksek puanı verdiği **1. sıradaki tahminin** doğru hayvan olma yüzdesi. **Yüksek olması iyidir** (`%100` mükemmel). |
| **Macro-F1** | 13 | Her sınıfın (sığır, köpek, kedi) kesinlik (*precision*) ve duyarlılık (*recall*) harmonik ortalamalarının eşit ağırlıklı ortalaması. Sınıf sayıları dengesiz olsa bile adil ölçüm verir. |
| **FAR (False Accept Rate — Yanlış Kabul Oranı)** | 12, 14, 17 | Sistemde kaydı olmayan yabancı bir hayvanın (veya yanlış bireyin) yanlışlıkla "eşleşti" diye kabul edilme oranı. Güvenlik için **sıfıra yakın (`%0–1`)** olmalıdır. |
| **FRR (False Reject Rate — Yanlış Ret Oranı)** | 06, 11 | Gerçekten kayıtlı (veya temiz) bir hayvanın sistem tarafından haksız yere reddedilme oranı. Kullanılabilirlik için **düşük** olmalıdır. |
| **TAR (True Accept Rate — Doğru Kabul Oranı)** | 06 | Aynı bireye ait gerçek eşleşmenin (veya aynı birey 3'lü kaydının) doğru biçimde kabul edilme yüzdesi (`TAR = 1 - FRR`). |
| **EER (Equal Error Rate — Eşit Hata Oranı)** | 10, 11, 14 | Karar eşiği öyle bir noktaya getirildiğinde ki **FAR = FRR** olur; işte o ortak hata yüzdesidir. **Düşük olması iyidir** (`%0,0` kusursuz, `%50` yazı-tura). |
| **AUROC / ROC-AUC** | 06, 12, 14, 18 | *Area Under the ROC Curve* — Tüm olası karar eşikleri boyunca sistemin doğru eşleşmeyi yanlış eşleşmeden (veya kirli burnu temizden) ayırma gücü. **`0,50` rastgele, `1,00` kusursuz ayrımdır.** |
| **DIR @ FAR=1%** | 10, 12, 14 | *Detection & Identification Rate* — Açık-kümede yabancı hayvanların en fazla `%1`'ine yanlış onay verilirken, gerçekten kayıtlı hayvanların yüzde kaçının **hem eşiği geçip hem doğru ID ile** bulunabildiğini ölçer. |
| **CRR (Correct Rejection Rate)** | 10 | Açık-kümede sistemde kaydı olmayan yabancı hayvanların doğru biçimde `UNKNOWN` olarak reddedilme yüzdesi (`CRR = 1 - FAR`). |
| **d' (Decidability Index — Karar Verilebilirlik)** | 11 | Aynı-hayvan skor dağılımı ile farklı-hayvan skor dağılımı arasındaki normalize uzaklık: $d' = |\mu_g - \mu_i| / \sqrt{(\sigma_g^2 + \sigma_i^2)/2}$. **Yüksek olması** iki dağılımın birbirinden net ayrıldığını gösterir. |
| **Karışıklık Matrisi (Confusion Matrix)** | 13 | Satırları gerçek sınıfı, sütunları modelin tahminini gösteren tablo. Köşegen üzerindeki büyük sayılar doğruları, köşegen dışındakiler hangi sınıfın hangisiyle karıştığını gösterir. |
| **τ (Tau — Karar Eşiği)** | 05, 06, 09, 12 | Karar sınır sayısı. **`τ_match`:** Kesin eşleşme sınırı. **`τ_unk`:** Altında `UNKNOWN` (kayıtsız) sayılan sınır. **`τ_occ`:** Sığır kirlilik olasılık sınırı (`0,59`). |
| **MATCH / UNCERTAIN / UNKNOWN** | 05, 09 | Üç bölgeli açık-küme çıktısı: kesin eşleşme (`≥ τ_match`), şüpheli aday bölgesi (`[τ_unk, τ_match)`), kayıtsız hayvan reddi (`< τ_unk`). |
| **2+1 ve 1+1+1 Üçlü Testleri** | 06 | Kayıt içi tutarlılık test senaryoları: **`2+1`** aynı hayvandan 2 foto + başka hayvandan 1 foto (`A1,A2,B1`); **`1+1+1`** tamamen 3 farklı hayvandan 1'er foto (`A1,B1,C1`). Sistem ikisini de reddetmelidir. |

### 5.3 Görüntü İşleme ve Ön İşleme Terimleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve MABIS'teki Rolü |
| --- | :---: | --- |
| **Laplacian Varyansı** | 05, 06, 17, 18 | Görüntüye ikinci türev (kenar) filtresi uygulanıp varyansının alınmasıyla **netlik/odak** ölçen klasik metrik. Bulanık fotoğrafta kenarlar yumuşadığı için değer düşer (`< 45` ret, `≥ 70` önerilen). |
| **Bokeh Etkisi** | 17, 18 | Yüksek kaliteli portre/telefon kameralarında özne (kedi yüzü) netken arka planın sanatsal biçimde bulanık çıkması. Tüm karede ölçülen global Laplacian skorunu yapay olarak düşürebilir. |
| **ROI (Region of Interest — İlgi Bölgesi)** | 04–09, 18 | Fotoğrafın tamamı yerine sadece biyometrik bilgi taşıyan anatomik bölgenin (sığır/köpek burnu, kedi yüzü) kesilip `300×300` piksele standartlaştırılması. |
| **HSV Renk Uzayı** | 05–07 | Rengi **Hue** (renk tonu), **Saturation** (doygunluk) ve **Value** (parlaklık) olarak ayırır. Beyaz ıslak parlama çok parlak (`V ≥ 242`) ama renksiz (`S ≤ 45`) olduğu için HSV'de kolayca yakalanır. |
| **CIELAB (Lab) Renk Uzayı** | 06 | İnsan gözünün renk algısına yakın uzay (`L`: aydınlık, `a`: yeşil–kırmızı, `b`: mavi–sarı). Çamur/kürk rengi farkları aydınlıktan bağımsız olarak `a` ve `b` kanallarında ölçülür. |
| **Specular Glare (Islak Burun Parlaması)** | 05, 07, 12 | Nemli burun yüzeyinde güneş veya flaşın oluşturduğu küçük parlak beyaz yansıma noktaları. D2 saha hatalarının `%67,1`'inin sebebidir. |
| **`connectedComponentsWithStats`** | 07 | İkili maskede birbirine bitişik beyaz pikselleri ayrı adacıklar hâlinde gruplayıp alanını ölçen OpenCV fonksiyonu. Sadece alanın `≤ %2,5`'i olan küçük parlama damlacıklarını seçip büyük beyaz tüyleri korur. |
| **Telea Inpainting (`cv2.INPAINT_TELEA`)** | 05, 07, 12, 18 | Maskelenmiş küçük parlama deliklerini çevresindeki komşu piksellerin doku/parlaklık akışına göre (`r = 2 px`) doğal biçimde dolduran klasik görüntü onarma algoritması. |
| **CLAHE (`clipLimit`, `tileGridSize`)** | 04, 05, 07 | *Contrast Limited Adaptive Histogram Equalization* — Görüntüyü `8×8` karolara bölüp yerel kontrastı dengeler; `clipLimit = 2,0` gürültünün aşırı büyümesini engeller. Burun oluklarını belirginleştirir. |
| **Medyan Filtre (`3×3`)** | 05, 07 | Her pikseli `3×3` komşuluğunun ortanca değeriyle değiştiren doğrusal-olmayan filtre. Kenarları/olukları bulanıklaştırmadan sensör gürültüsünü temizler. |
| **Otsu Eşikleme & Morfolojik İşlemler** | 05, 07 | **Otsu:** Görüntü histogramından ön-plan/arka-plan ayrım eşiğini otomatik bulan klasik yöntem. **Morfolojik Açma/Kapama:** Küçük gürültü beneklerini silip maske içindeki delikleri kapatarak temiz burun konturu çıkarır. |
| **Haar Cascade** | 05, 07 | Dikdörtgen aydınlık-karanlık fark özellikleriyle hızlı nesne tespiti yapan klasik OpenCV yüz bulucusu (`haarcascade_frontalcatface.xml` — kedi yüz segmentasyonu). |
| **Merkez-ROI Yedekleme (Fallback)** | 05, 07 | Kedi yan dönük olduğunda Haar yüz bulamazsa kalite+tür onaylı karede güvenli merkez kırpması yapılması. Büyükbaşta ise saman/çamur sızmasın diye `allow_cattle_fallback_segmentation: false` ile kapalıdır. |

### 5.4 Klasik Öznitelik Çıkarımı, Eşleştirme ve Makine Öğrenmesi Terimleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve MABIS'teki Rolü |
| --- | :---: | --- |
| **Uniform LBP (`4×4` Izgara, `160-D`)** | 05, 08, 10, 11 | *Local Binary Patterns* — Her pikseli çevresindeki `P=8` komşusuyla (`R=1`) kıyaslayıp mikro kabartı/çukur deseni kodlar. `4×4 = 16` hücre × `10` uniform kutu = `160` boyutlu **L2 normalize** doku vektörü. |
| **GLCM (`16` Seviye, `72-D`)** | 05, 08, 10–12 | *Gray-Level Co-occurrence Matrix* — Gri ton çiftlerinin `3` mesafe (`1,2,3`) ve `4` yönde (`0°, 45°, 90°, 135°`) yan yana gelme sıklığından `6` doku istatistiği (`contrast, dissimilarity, homogeneity, energy, correlation, ASM`) çıkarır (`3×4×6 = 72-D`). |
| **L2 Normalizasyon & Kosinüs Benzerliği** | 08, 12 | Öznitelik vektörünün uzunluğunu `1`'e eşitleyip iki vektör arasındaki açının kosinüsünü ölçmek (`1` aynı yön). Doku histogramlarında tüm hayvanlar birbirine benzeyip `0,98–1,00` bandına sıkıştığı için açık-kümede zorluk çıkarır (*kosinüs sıkışması*). |
| **ORB (Oriented FAST & Rotated BRIEF)** | 05, 08, 09, 14 | Görüntüdeki belirgin köşe/oluk noktalarını (`1.000` nokta) dönmeye dayanıklı `32` baytlık (256 bit) ikili kodlarla özetleyen çok hızlı klasik anahtar nokta çıkarıcı. |
| **SIFT (Scale-Invariant Feature Transform)** | 05, 08, 09, 14 | Ölçek (yakın/uzak çekim), ışık ve perspektif değişimine çok dirençli `128` boyutlu gradyan tanımlayıcı (`500` nokta). Hibrit motorun kalbidir. |
| **Hamming vs L2 Mesafesi** | 08, 09 | İki tanımlayıcı arası uzaklık ölçütü: İkili bit dizisi olan **ORB** için farklı bit sayısı (**Hamming**), gerçel sayılı **SIFT** için Öklid mesafesi (**L2**) kullanılır. |
| **Brute-Force (`BFMatcher`) & Lowe Oran Testi (`0,75`)** | 05, 08, 09 | Sorgudaki her nokta için galerideki en yakın 2 komşuyu bulur; 1. komşu 2. komşudan belirgin şekilde (`< 0,75` katı) daha yakın değilse belirsiz/sahte eşleşme elenir. |
| **RANSAC Homografi (`5,0 px`) & Inlier** | 05, 08, 09 | *Random Sample Consensus* — Eşleşen nokta çiftlerinin aynı 2B burun/yüz düzlemine geometrik bir perspektif dönüşümüyle (homografi) uyup uymadığını `5,0` piksel toleransla sınar. Uyanlar gerçek eşleşme (**inlier**), rastgele arka plan çakışmaları (**outlier**) atılır. |
| **`LinearSVC_Calibrated` (`696-D`)** | 05, 06, 13, 18 | Doğrusal Destek Vektör Makinesi + olasılık kalibrasyonu. Saf görsel `696` özellikten `0,0256 ms` hızla sığır/köpek/kedi olasılığı üretir (`%98,15` test doğruluğu). |
| **`RandomForest_Shallow` (`RF`)** | 05, 06, 18 | Aşırı ezberlemeyi önlemek için derinliği sınırlandırılmış klasik karar ağacı topluluğu. Hem **Sığır Burun Kirliliği Kapısında** (`189-D`, `AUC 0,899`) hem **Kedi Tutarlılık v2** modelinde (`51-D`, `AUC 0,943`) şampiyon seçildi. |
| **`HistGradientBoosting_Reg` (`HGB`)** | 06 | Düzenlileştirilmiş klasik histogram tabanlı gradyan artırma ağaçları (`scikit-learn`). **Köpek Tutarlılık v2** modelinde (`51-D`) `1+1+1` reddini `%71,1 → %96,1` seviyesine çıkaran şampiyon modeldir. |
| **PCA OOD & Yeniden Yapılandırma Hatası** | 05, 06, 13, 18 | *Principal Component Analysis — Out-of-Distribution*: Her hayvan türü için `32` ana bileşenli bir altuzay kurulur. Fotoğraf bu altuzaylara yansıtılıp geri oluşturulduğunda hata `> 1,0235` ise görüntü hiçbir hayvana ait olmayan **cansız nesnedir** ve nötr reddedilir (`9/9`). |
| **`51-D` Simetrik İkili Öznitelik & `connected_with_floor`** | 06 | İki kayıt fotoğrafının aynı hayvana ait olup olmadığını ölçen `51` klasik özellik (ORB/SIFT, ön-plan CIELAB/HSV, ayna değişmez `3×3` Lab ızgarası, kürk ton farkları, HOG/LBP). **`connected_with_floor`** graf kuralı ise 3 fotoğrafın hem bağlı bileşen oluşturmasını hem de her kenarın minimum olasılık tabanını geçmesini şart koşarak kırılgan *1–2–3* zincirlerini engeller. |
| **Coarse-to-Fine / BoVW / FLANN** | 18 | Gelecek hızlandırma mimarisi: Önce ucuz bir özetle (*Bag of Visual Words* / LBP veya yaklaşık en yakın komşu **FLANN**) galeriden en yakın `5–10` aday seçilip, pahalı RANSAC sadece bu küçük aday listesinde çalıştırılarak süreyi `< 1 sn`'ye indirmek. |
| **MobileNetV3 + ArcFace** | 18 | Gelecekte ders/akademik izin alınırsa Varyant A ile kıyaslanmak üzere planlanan hafif mobil sinir ağı (`MobileNetV3`) + açısal marjlı biyometrik gömme kaybı (`ArcFace`). |

### 5.5 Yazılım Mimarisi, API, Veritabanı ve Güvenlik Terimleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve MABIS'teki Rolü |
| --- | :---: | --- |
| **REST API & OpenAPI (`68` Uç Nokta)** | 04, 17 | Mobil uygulama ile sunucunun HTTP (`GET/POST/PUT/DELETE` + JSON) üzerinden haberleşme standardı. OpenAPI, tüm `68` uç noktanın otomatik belgelenmiş şemasıdır. |
| **FastAPI / Flask / Starlette Threadpool** | 04, 14, 18 | **FastAPI (`:8000`):** Ana yüksek hızlı üretim REST sunucusu. **Flask (`:5000`):** Hızlı tarayıcı test paneli. **Starlette Threadpool:** Ağır OpenCV hesaplarını ayrı iş parçacıklarında çalıştırarak API'nin diğer isteklere kilitlenmeden yanıt vermesini sağlar. |
| **SQLite WAL (Write-Ahead Logging)** | 01, 04, 17, 18 | `17` tablolu gömülü veritabanının eşzamanlı okuma ve yazmaya izin veren yüksek performanslı günlük modu (`mabis_features.db` + `-wal`). |
| **`zlib` Sıkıştırma (`animal_aux_features`)** | 04, 05, 09 | Yardımcı SIFT koordinat ve tanımlayıcı matrislerini seviye `4` kayıpsız sıkıştırmayla ayrı yan tabloda tutarak veritabanı şişmesini önler ve eski ORB kayıtlarıyla uyumu korur. |
| **`os.stat` Önbellek Tazeleme** | 04, 09, 17 | Veritabanı dosyası başka bir süreçten değiştiğinde (ör. kayıt eklendiğinde) yeni DB bağlantısı bile açmadan dosya zaman/boyut damgasını kontrol edip bellek içi galeriyi anında güncelleyen mekanizma. |
| **YAML Tek Doğruluk Kaynağı (`configs/*.yaml`)** | 04, 06 | Tüm kalite, eşik ve kayıt ayarlarının kod içine gömülmeden tek merkezdeki YAML dosyalarından okunması. |
| **JWT / PBKDF2 / `X-Admin-Key` / `.env`** | 04, 15, 17 | **JWT:** İmzalı oturum belirteci. **PBKDF2:** Parolaları düz metin yerine tuzlu özetle (hash) saklama. **`X-Admin-Key`:** Root yönetici uç noktaları için ek güvenlik başlığı. **`.env`:** Gizli anahtarların kod dışında tutulması. |
| **Path-Traversal Koruması** | 17 | Medya uç noktalarına `../../` gibi kötü niyetli dosya yolu verilerek sunucudaki başka dosyaların okunmasını engelleyen yol doğrulama güvenliği. |
| **Mock Veri & `audit_logs`** | 15, 17 | **Mock Veri:** Gerçek olmayan sahte örnek veri (MABIS canlı kurumsal galerisi sıfır mock verili, tamamen gerçek fotoğraflardan oluşur). **`audit_logs`:** Kayıt/silme/onay işlemlerinin değiştirilemez denetim izi. |
| **`pytest` & `JUnit` (`281/281`)** | 01, 04, 17 | Kodda yapılan her değişiklikten sonra tüm işlevlerin bozulmadığını doğrulayan otomatik yazılım test çerçeveleri (`205` Python + `76` Android). |

### 5.6 Android Mobil Uygulama ve CBS / Harita Terimleri
| Terim / Kısaltma | Slayt | Sade Anlamı ve MABIS'teki Rolü |
| --- | :---: | --- |
| **Kotlin & Jetpack Compose** | 01, 04, 15 | Google'ın resmi modern Android dili (Kotlin) ve bildirimsel (*declarative*) kullanıcı arayüzü kütüphanesi (Jetpack Compose). |
| **CameraX & `inJustDecodeBounds`** | 04, 05, 15 | **CameraX:** Farklı Android telefonlarda kararlı kamera önizleme/çekim kütüphanesi. **`inJustDecodeBounds`:** Fotoğrafı belleğe tam yüklemeden önce yalnızca genişlik/yükseklik bilgisini okuyarak çökme olmadan boyut doğrulama tekniği. |
| **CBS (Coğrafi Bilgi Sistemi / GIS)** | 02, 16 | Hayvan ihbarlarını ve onaylı kurumları gerçek enlem-boylam koordinatları üzerinde sorgulayan, yarıçap ve etiketlerle filtreleyen harita altyapısı. |
| **`osmdroid` & OpenStreetMap (OSM)** | 04, 16, 18 | Ücretli harita API anahtarına bağlı kalmadan Android'de tam ekran etkileşimli harita sunan açık kaynak native kütüphane (`osmdroid`) ve açık harita verisi (`OSM`). |
| **Nominatim Ters Coğrafi Kodlama** | 16 | Haritada dokunulan enlem-boylam koordinatını otomatik olarak okunabilir mahalle/cadde/ilçe adresine çeviren OpenStreetMap servisi. |
| **`map_visible` & `linked_animal_id`** | 15, 16 | **`map_visible`:** Kurumun haritada ve `10 km` özel ihbar listesinde görünüp görünmeme ayarı. **`linked_animal_id`:** Bir kayıp/acil harita ihbarına sistemde kayıtlı hayvanın 3 fotoğraflı bilgi ve sahip iletişim kartının bağlanması. |
| **Salt-Okunur Bilgi Kartı & Yüzsüz Avatar** | 15 | **Salt-Okunur Kart:** Başkasının kayıtlı hayvanı tarandığında veya haritada açıldığında 3 fotoğraf + sahip telefonunu gösterip düzenlemeyi kapatan güvenli ekran. **Yüzsüz Avatar:** Yeni açılan hesaplarda eski hesaptan görsel sızmasını önleyen varsayılan boş profil ikonu. |

---

## 6. Önemli Alt Sistemlerin Çalışma Mantığı ve "Neden Başka Bir Teknik Değil de Bu?" Rehberi

> Jüri savunmasında en çok puan getiren kısım yalnızca *"Ne yaptık?"* değil, ***"Nasıl çalışıyor ve neden alternatif yöntem yerine bunu seçtik?"*** sorularına somut mühendislik ve deney kanıtıyla yanıt vermektir. Aşağıda MABIS'in **9 temel alt sistemi** bu bakış açısıyla özetlenmiştir.

### 6.1 Deterministik Kalite Kapısı (`QualityGate` — `src/quality/gate.py`)
- **Nasıl Çalışır?** Bir fotoğraf sunucuya ulaştığında (ayrıca Android'de `inJustDecodeBounds` ile yerel ön denetimde) 7 sıralı kapıdan geçer: **(1)** Çözünürlük (`≥ 160×160 px`, ROI alanı `≥ 25.600 px²`), **(2)** Ortalama parlaklık (`[40–220]`), **(3)** Kontrast/dinamik aralık, **(4)** Netlik (`Laplacian varyansı ≥ 45,0`; önerilen `≥ 70`), **(5)** Kadraj kapsama oranı (`[%25–%95]`), **(6)** 3 sınıflı tür + `PCA OOD` cansız nesne kapısı ve **(7)** Büyükbaşta 2 aşamalı burun kirliliği kapısı. Herhangi bir adım başarısız olursa kullanıcıya hangi fiziksel sorunun oluştuğu net Türkçe mesajla (`configs/quality.yaml`) döner.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden derin öğrenmeli kalite puanlayıcı (BRISQUE/NIQE veya CNN-IQA) değil?* Hem Varyant A kısıtına aykırıdır hem de kara kutu tek bir "kalite = 0,42" sayısı üretir; kullanıcıya *"kamerayı sabit tut"* veya *"daha aydınlık ortama geç"* gibi **eyleme dönük neden** söyleyemez. Deterministik fiziksel metrikler milisaniyeler içinde şeffaf geri bildirim verir.
  - *Neden sadece tek bir eşik (ör. sadece netlik) değil?* Aşırı parlak/patlamış veya çok uzak küçük bir fotoğrafın kenar varyansı yüksek çıkabilir ama burun detayı içermez; çoklu kapı birbirinin kör noktalarını kapatır.

### 6.2 3 Sınıflı Saf Görsel Tür Kapısı + 3 Altuzaylı `PCA OOD` Kalkanı (`SpeciesValidator`)
- **Nasıl Çalışır?** Görüntü önce sabit boyuta yeniden örneklenir (çözünürlük bilgisinin sızmasını kesmek için) ve **`696` boyutlu saf görsel `species_features_v1`** vektörü (HSV renk dağılımları, kenar/gradyan yönelim histogramları, uzamsal LBP ve bölgesel doku istatistikleri) çıkarılır. Önce her tür için ayrı eğitilmiş `32` bileşenli **3 `PCA` altuzayına** yansıtılır; en düşük yeniden yapılandırma hatası `> 1,0235` (veya mesafe `> 1,95`) ise görüntü hiçbir hayvana ait olmayan **cansız nesne** olarak nötr reddedilir (`9/9`). Hayvan olarak geçen kare ise **`LinearSVC_Calibrated`** sınıflandırıcısına girer (`0,0256 ms/örnek`, `N=920` testte **`%98,15` doğruluk**, `Macro-F1 = %98,06`). Seçili mod ile tahmin çelişirse (validation kalibrasyonlu `0,45–0,48` eşikleriyle) yanlış tür engellenir.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden YOLO / MobileNet / ResNet değil?* Varyant A (sıfır DL) kuralına sadıktır, GPU istemez, toplam model boyutu yalnızca `64 KB` + `269 KB` (`PCA`) olup CPU'da görüntü başına `0,0256 ms`'de karar verir.
  - *Neden `HistGradientBoosting` veya `RBF_SVC` değil de `LinearSVC_Calibrated`?* Validation kıyaslamasında `LinearSVC` (`%96,71` doğruluk, `10,7 sn` eğitim) hem `HistGradientBoosting`'i (`%96,28`, `254 sn`) hem `RBF_SVC`'yi (`%96,17`, `36 sn`) geride bıraktı ve yüksek boyutlu (`696-D`) histogram vektörlerinde doğrusal ayırıcı en az aşırı ezberlemeyi verdi.
  - *Neden ilk denenen `species_features_v2` değil de `v1`?* `v2`'ye eklenen `logResolution` ve `aspectRatio` özellikleri modelin görseli değil dosya boyutunu ezberlemesine (*shortcut learning*) yol açtı; çözünürlük stres testinde **`0/10`**'a düştü. Kısayolları silip sabit ölçekli saf görsel `v1`'e dönerek **`30/30` çözünürlük değişmezliği** sağladık.
  - *Neden sadece Softmax/SVM olasılık eşiği değil de 3 altuzaylı `PCA OOD`?* Kapalı-küme sınıflandırıcılar (SVM veya Softmax) kupa ya da klavye gördüğünde bile bir sınıfa yüksek olasılık basıp *"bu bir büyükbaş"* diyebiliyordu. 3 ayrı PCA altuzayı görüntüyü geri oluşturma hatasıyla ölçtüğü için cansız nesneyi karşı tür ithamı olmadan **nötr** reddeder.

### 6.3 İki Aşamalı Büyükbaş Burun Kirliliği / Kapanma Kapısı (`CattleMuzzleOcclusionDetector`)
- **Nasıl Çalışır?** Yalnızca büyükbaş (`species == "cattle"`) akışında `/quality`, `/register` ve `/identify` uç noktalarının tamamında aynı sıkılıkla çalışır. **Aşama 1 (Fiziksel Sinyaller):** HSV uzayında sarı-altın saman maskesi (`H∈[12,38]`) + `Canny`/`HoughLinesP` doğrusal sap yoğunluğu; CIELAB uzayında koyu kahverengi çamur maskesi + maske içi `16×16` blok Laplacian varyansı (`< 9,0`) hesaplanır. **Aşama 2 (Klasik ML + Aşırı Koruyucu):** Merkez ve kenar HSV+Lab istatistikleri/histogramları, çoklu ölçekli uniform LBP, GLCM, 8-kutu Sobel yönelim + Hough anizotropisi ve `16×16` blok yüzdeliklerinden oluşan **`189-D` `occlusion_features_v1`** vektörü **`RandomForest_Shallow`** modeline verilir (`τ_occ = 0,59`, `ROC-AUC = 0,8986`). Yoğun saman (`straw ≥ 0,45` & `line ≥ 0,042`) veya düz çamur için fiziksel aşırı-kapanma koruyucusu destek verir; ayrıca `allow_cattle_fallback_segmentation: false` ile burun konturu yoksa kör kırpma kapatılır.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden standart Laplacian netlik kapısı yetmedi?* Burun üzerindeki saman ve ot sapları çok keskin yüksek frekanslı kenarlar ürettiği için Laplacian skorunu yükseltip netlik kapısından rahatça geçiyordu!
  - *Neden sadece Aşama 1 renk eşiği değil?* Sadece sarı/kahverengi renge bakınca kahverengi-sarı tüylü temiz sığırlar da kirli sanıldı (`Test FRR = %33,33`, `D1_val FRR = %47,39`). `189-D` doku + doğrusal yönelim anizotropisi + `RandomForest_Shallow` eklenince test doğruluğu `%73,24 → %83,10`, temiz burun FRR'si **`%33,33 → %12,50`**, genel `D1_val` yanlış reddi ise **`%47,39 → %7,09`** (`%4,10` saf ML) seviyesine düştü.
  - *Neden derin segmentasyon (U-Net) veya derin sınıflandırıcı değil?* Varyant A kısıtı dışında, yerel `7.770` sığır görüntüsünden görsel doğrulamayla küratörlenen `390` örnek (`124` kapanmış + `266` temiz) derin ağ için küçüktür ve aşırı ezberler; sığ `RandomForest` (`557 KB`) bu veri ölçeğinde kararlı ve açıklanabilir genelleme sunar.

### 6.4 Islak Burun Parlaması Bastırma ve Ön İşleme Hattı (`ImagePreprocessor`)
- **Nasıl Çalışır?** Sırayla 4 deterministik adım uygulanır: **(A)** `HSV` uzayında `V ≥ 242` ve `S ≤ 45` pikselleri maskelenir; `connectedComponentsWithStats` ile yalnızca görüntü alanının **`≤ %2,5`**'ini kaplayan küçük parlama damlacıkları seçilip **`cv2.INPAINT_TELEA` (`r = 2 px`)** ile onarılır. **(B)** Gri seviyeye çevrilip **`CLAHE` (`clipLimit = 2,0`, `tileGridSize = 8×8`)** uygulanır. **(C)** **`3×3` Medyan filtre** sensör gürültüsünü temizler. **(D)** Görüntü `300×300` piksele normalize edilir.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden RGB değil de HSV uzayı?* RGB'de parlak beyaz güneş yansıması ile açık renkli tüy birbirine karışır; HSV parlaklığı (`V`) renk doygunluğundan (`S`) ayırarak renksiz aynasal parlamayı kesin yakalar.
  - *Neden tüm beyaz pikselleri silmek yerine `≤ %2,5` bağlı bileşen filtresi?* Siyah-beyaz bir kedinin beyaz yüz tüyleri veya aydınlık arka plan geniş alan kaplar; alan sınırı yalnızca ıslak burundaki küçük parlama noktalarını onarır (temiz `D1` setinde **`%0` gerileme**, `D2` ORB'de **`+3,33` puan artış**).
  - *Neden `INPAINT_TELEA` (Fast Marching) vs `INPAINT_NS` (Navier-Stokes)?* `r = 2 px` gibi mikro deliklerde Telea daha hızlı çalışır ve komşu oluk dokusunu akış yönünde bulanıklaştırmadan doldurur.
  - *Neden global Histogram Eşitleme yerine CLAHE?* Global eşitleme tüm kareyi tek eğriyle gerdiği için karanlık/parlak alanları patlatır ve arka plan gürültüsünü büyütür; CLAHE `8×8` yerel karolar ve `clipLimit = 2,0` sınırı sayesinde yalnızca burun oluk/kabartı kontrastını dengeler.
  - *Neden Gaussian Blur yerine `3×3` Medyan Filtre?* Gauss filtresi kenarları yumuşatarak burun oluklarının keskinliğini kaybettirir; medyan filtre doğrusal-olmayan yapısıyla tuz-biber/sensör gürültüsünü silerken kenarları korur.

### 6.5 Tür-Yönlendirmeli ROI Segmentasyonu (`SegmentationRouter`)
- **Nasıl Çalışır?** Tek bir kalıp yerine seçilen türe göre özel klasik segmenter çağrılır: **Sığırda** Otsu eşikleme + morfolojik açma/kapama + anatomik kontur analizi (`D2` tam yüz `120/120 = %100`, `D1 %99`); **köpekte** hizalı yüzün alt-orta `nasal pad` bölgesinin oransal kırpması (+ hibritte tam kadraj desteği); **kedide** OpenCV `Haar Cascade` kedi yüz tespiti + yan açılarda kalite ve 3 sınıflı tür onaylı kareler için güvenli merkez-ROI yedeği.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden tek bir evrensel segmenter veya Mask R-CNN / YOLO-Seg değil?* Üç türün biyometrik yüzeyi anatomik olarak tamamen farklıdır (sığırda koyu geniş burun düzlemi, köpekte küçük burun ucu, kedide tüm yüz/göz/kulak oranları). Tür yönlendirmeli klasik segmentasyon sıfır GPU ile milisaniyeler içinde çalışır ve `D2`'de `%100` kontur başarısı verir.
  - *Neden sığırda fallback kapalı, kedide açık?* Kedinin yüzü hafif yan dönünce Haar cascade kaçırabilir ama kalite+tür kapısı kediyi zaten onaylamıştır, merkez-ROI yüzü korur. Büyükbaşta ise burun saman/çamurla kaplıysa kontur bulunamaz; fallback kapatılarak (`allow_cattle_fallback_segmentation: false`) kirli görüntünün kör kırpmayla galeriye sızması engellenir.

### 6.6 Klasik Hibrit Eşleştirici (`ORB + SIFT + RANSAC`) ve 3'lü Kayıt Mimarisi (`MatchingEngine`)
- **Nasıl Çalışır?** Kayıtta her hayvandan en az `3` farklı kaliteli fotoğraf alınır; ana ORB matrisi `animal_records` tablosuna, `zlib` (seviye 4) ile sıkıştırılmış `sift_roi` ve `sift_full` matrisleri ise `animal_aux_features` yan tablosuna yazılır. Tarama (`POST /identify`) sırasında sorgu 3 paralel geometrik koldan geçer: `ORB ROI (1.000 nokta, Hamming)` + `SIFT ROI (500 nokta, L2 — kedi)` + `SIFT Full (500 nokta, L2)`. Her kolda `BFMatcher` → `Lowe 0,75` oran testi → `RANSAC 5,0 px` homografi ile yalnızca geometrik *inlier* oranı ölçülür; tür ağırlıklarıyla (`Sığır/Köpek 0,40/0,60`; `Kedi 0,30/0,30/0,40`) birleştirilir. Her hayvanın 3 şablonu arasından **en yüksek (`max`) skor** seçilip validation eşikleriyle `MATCH / UNCERTAIN / UNKNOWN` kararı verilir.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden E1'de `%94,41` veren `LBP` veya `LBP+GLCM` canlı sistemde seçilmedi?* Doku histogramları yalnızca hizalanmış makro çekimde (D1) parlar; E2 mobil sahaya geçince tekil LBP **`-37,26` puan** çöktü, E3 açık-kümede ise tüm skorlar **`0,98–1,00`** bandına sıkıştığı (*kosinüs sıkışması*) için yabancı hayvanı ayırmak zorlaştı. Pilot deneyde `LBP+GLCM` skorunu `ORB/SIFT`'e eklediğimizde ise yüksek kosinüs tabanı anahtar nokta sinyalini boğdu (köpek `AUROC = 0,2356`)!
  - *Neden tek başına `ORB` yetmedi?* ORB çok hızlıdır ama ölçek ve perspektif değişiminde kararlı nokta sayısı hızla düşer; canlı `75/75` FastAPI testinde tekil ORB sığırda `%60`, kedide `%32`'de kalırken `SIFT` eklenen Hibrit motor sığır ve kediyi **`%92 / %92`**'ye sıçrattı (`+32` ve `+60` puan)!
  - *Neden sadece `SIFT` değil de `ORB + SIFT`?* ORB keskin burun oluklarında tamamlayıcı hızlı köşe bilgisi verir ve eski ORB-only kayıtlarla otomatik ağırlık normalizasyonu sayesinde `%100` geriye dönük uyumluluk sağlar.
  - *Neden tek fotoğraf yerine `3` kayıt şablonu ve ortalama değil `max` skor?* Hayvan kameraya her seferinde tam aynı açıyla bakmaz; *sol–ön–sağ* 3 farklı şablon kaydedilip sorguda en yakın açıdaki şablonun `max` skoru alındığında poz farkı telafi edilir (ortalama alınsaydı uzak açıdaki şablon skoru aşağı çekerdi).

### 6.7 Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Kapısı v2 (`EnrollmentConsistencyChecker` + `51-D`)
- **Nasıl Çalışır?** Çoklu kare (`N ≥ 3`) kayıt veritabanına yazılmadan önce 2 aşamalı kontrol çalışır: **(1)** `SHA-256 + dHash + piksel MAE` ile aynı fotoğrafın iki kez yüklenmesi engellenir. **(2)** Tüm kare çiftleri (`1↔2`, `1↔3`, `2↔3`) karşılaştırılır: sığırda doğrudan `hybridMean ≥ 0,0091`; köpek (`HistGradientBoosting_Reg`) ve kedide (`RandomForest_Shallow`) `src/enrollment/pair_consistency_features.py` tarafından `128×128` sabit ölçekte çıkarılan **`51-D` simetrik klasik ikili öznitelik vektörü** (14 ayrıştırılmış ORB/SIFT RANSAC+Lowe, 8 ön-plan elips 3B CIELAB + 2B HSV + `fgMinusBgLabBhatt` arka-plan farkı, 6 ayna değişmez `3×3` Lab ızgarası, 17 kürk ton/parlaklık farkı, 6 ayna değişmez HOG + `2×2/3×3` uniform LBP) ile aynı-birey olasılığı hesaplanır. Ardından **`connected_with_floor`** graf kuralı (en büyük bağlı bileşen `|C_max| ≥ 3` **ve** kümedeki tüm çiftler `≥ minPairFloor`) uygulanır. Başarısızsa DB'ye `0` satır yazılır ve `registered = 0` döner.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden v1 global renk histogramı + hibrit ortalama yetmedi?* Benzer tüy rengindeki farklı köpekler (canlı `TR_22924`, `TR_88645`) veya benzer arka planlı fotoğraflar global renk benzerliğini şişirip geçebiliyordu (v1 köpek `2+1` ret `%51,1`, `1+1+1` ret `%71,1`). Ön-plan elips odaklanması, arka-plan çıkarma sinyali (`fgMinusBgLabBhatt`), yatay ayna değişmez `3×3` uzamsal Lab + HOG/LBP ve yalnızca `train` kümesinde **sert renk-negatif (*hard color-negative*) madenciliği** ile köpek `2+1` reddi **`%82,2`** (`+31,1` puan), `1+1+1` reddi **`%96,1`** (`+25,0` puan) seviyesine çıktı.
  - *Neden tam klik (her çift `≥ τ`) veya sade BFS bağlı bileşen değil de `connected_with_floor`?* Tam klik kuralı gerçek *sol–ön–sağ* açılı aynı hayvanı (sol↔sağ kenarı düşük kalacağı için) haksız reddeder. Sade BFS ise 3 farklı köpekten `1↔2` ve `2↔3` şans eseri eşiği aşarsa *kırılgan zincir* oluşturup kabul eder. `connected_with_floor`, bağlı bileşen + minimum kenar olasılık tabanı (`minPairFloor`) ile gerçek açı değişimini koruyup zayıf sahte köprüleri keser.
  - *Neden sığırda ML modeline geçilmedi?* Sığır burun olukları zaten geometrik olarak o kadar benzersizdir ki sade `hybridMean ≥ 0,0091` dokunulmamış testte **`%100 / %100 / %100`** (`AUROC = 0,9911`) verir — kusursuz çalışan basit kurala gereksiz ML karmaşıklığı eklenmedi.

### 6.8 Arka Uç, Veritabanı ve Eşzamanlılık Mimarisi (FastAPI + Threadpool + SQLite WAL + `os.stat`)
- **Nasıl Çalışır?** `api/` katmanı `12` router altında `68` OpenAPI uç noktası sunar ve tek satır görüntü işleme kodu içermez; tüm ağır CV/ML çağrıları `run_in_threadpool` üzerinden iş parçacığı başına izole edilmiş (*thread-local*) worker'lara devredilir. Kalıcılık `SQLite WAL` (`17` tablo, `19` indeks) ile sağlanır; `animal_aux_features` SIFT matrislerini `zlib` seviye 4 ile sıkıştırır. Bellek-içi galeri önbelleği başka bir süreçten yazma olduğunda yeni DB bağlantısı açmadan `mabis_features.db` ve `-wal` dosyalarının `os.stat` damgasına bakıp kendini tazeler. Güvenlik `PBKDF2` (200.000 tur) + `HS256 JWT` + `X-Admin-Key` + path-traversal korumalı medya servisiyle sağlanır.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden sadece Flask veya Django değil de FastAPI?* FastAPI otomatik OpenAPI sözleşmesi, Pydantic veri doğrulaması ve yüksek eşzamanlılık sunar; mobil istemciyle tip güvenli REST iletişimi kurar. Flask (`:5000`) yalnızca tarayıcıdan hızlı görsel test paneli olarak ayrılmıştır.
  - *Neden doğrudan PostgreSQL + Redis kümesi yerine SQLite WAL + `os.stat`?* Akademik/saha prototipinde sıfır dış servis kurulumuyla tek dizinden taşınabilir ve güvenilir demo sağlar; WAL modu okuma/yazma kilitlenmesini çözer. Üretim ölçeğinde buluta geçiş için `SupabaseClient` ve `docs/supabase_schema.sql` şeması mimariye şimdiden entegredir.
  - *Neden `async def` içinde doğrudan OpenCV değil de `run_in_threadpool`?* OpenCV/NumPy işlemleri CPU-yoğundur; doğrudan async döngüde çalışırsa tek bir tarama isteği sunucudaki tüm harita/profil isteklerini dondurur. Threadpool eşzamanlı yanıt akıcılığını korur.

### 6.9 Android İstemci ve Canlı CBS Haritası (Kotlin/Compose + CameraX + `osmdroid`)
- **Nasıl Çalışır?** Android istemcisi Kotlin + Jetpack Compose ile 3 rolü (Bireysel, Kurumsal, Root) tek uygulamada toplar. CameraX canlı kadraj ve 3 boş yuvada toplu galeri seçimi sunar; EXIF-duyarlı `1024 px` sıkıştırma ve `inJustDecodeBounds` ile bellek aşımını önler. Harita sekmesi tam ekran native `osmdroid` + OpenStreetMap katmanı, `Nominatim` ters coğrafi kodlama, varsayılan `5 km` yarıçap + çoklu etiket filtresi, `10 km` belediye öncelikli özel kurum gönderimi, kayıtlı hayvan/3 fotoğraf bağlantılı ihbar ve Google Maps Intent yol tarifi sunar.
- **Neden Başka Bir Teknik Değil de Bu?**
  - *Neden Flutter / React Native yerine Native Kotlin + Jetpack Compose?* Canlı kamera akışı (`CameraX`), büyük bitmap EXIF/boyut denetimi (`inJustDecodeBounds`), native `osmdroid` harita akıcılığı ve Android konum/galeri izinlerinde üçüncü parti eklenti uyumsuzluğu olmadan doğrudan işletim sistemi API'lerine erişim sağlar.
  - *Neden Google Maps SDK yerine `osmdroid` + OpenStreetMap?* Google Maps SDK kredi kartlı faturalandırma hesabı ve API anahtarı kotasına bağımlıdır; kota veya ağ kısıtında harita gri ekrana düşer. `osmdroid` tamamen ücretsiz, açık kaynaklı ve anahtarsızdır; kullanıcı yalnızca navigasyon (*"Yol Tarifi"*) istediğinde telefonundaki Google Maps uygulamasına ücretsiz Android `Intent` ile yönlendirilir.
