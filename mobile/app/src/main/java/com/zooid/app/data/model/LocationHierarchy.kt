package com.zooid.app.data.model

/**
 * Türkiye 5 İl ve 12 İlçe Coğrafi Hiyerarşi Veritabanı Modeli.
 *
 * Sokak hayvanlarının taranması ve belediye kayıt bildirimlerinde
 * Mahalle -> İlçe -> İl -> Ülke kademeli arama sürecini yönetir.
 */
data class GeoLocation(
    val province: String,
    val district: String,
    val neighborhood: String,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    fun toDisplayName(): String = "$neighborhood, $district / $province"
}

object LocationHierarchy {

    val PROVINCES_MAP: Map<String, Map<String, List<String>>> = mapOf(
        "İstanbul" to mapOf(
            "Kadıköy" to listOf("Caferağa", "Moda", "Fenerbahçe", "Rasimpaşa", "Caddebostan", "Suadiye", "Bostancı", "Göztepe", "Erenköy", "Koşuyolu"),
            "Beşiktaş" to listOf("Levent", "Bebek", "Etiler", "Ortaköy", "Abbasağa", "Sinanpaşa", "Akatlar", "Ulus", "Gayrettepe", "Yıldız"),
            "Üsküdar" to listOf("Mimar Sinan", "Kuzguncuk", "Beylerbeyi", "Çengelköy", "Kandilli", "Acıbadem", "Altunizade", "Salacak", "Bulgurlu", "Yavuztürk"),
            "Şişli" to listOf("Teşvikiye", "Nişantaşı", "Mecidiyeköy", "Fulya", "Halaskargazi", "Gülbahar", "Feriköy", "Pangaltı", "Esentepe", "Kurtuluş"),
            "Fatih" to listOf("Sultanahmet", "Balat", "Fener", "Aksaray", "Eminönü", "Kocamustafapaşa", "Topkapı", "Cibali", "Yedikule", "Haseki"),
            "Beyoğlu" to listOf("Cihangir", "Galata", "Karaköy", "Asmalımescit", "Tarlabaşı", "Gümüşsuyu", "Hasköy", "Kasımpaşa", "Sütlüce", "Taksim"),
            "Bakırköy" to listOf("Ataköy 1. Kısım", "Ataköy 5. Kısım", "Yeşilköy", "Florya", "Zuhuratbaba", "Kartaltepe", "Osmaniye", "Sakızağacı", "Şenlikköy", "Yenimahalle"),
            "Maltepe" to listOf("Bağlarbaşı", "İdealtepe", "Küçükyalı", "Altıntepe", "Cevizli", "Feyzullah", "Zümrütevler", "Esenkent", "Aydınevler", "Gülsuyu"),
            "Ataşehir" to listOf("Batı Ataşehir", "Atatürk", "Barbaros", "İçerenköy", "Kayışdağı", "Küçükbakkalköy", "Örnek", "Yenisahra", "Ferhatpaşa", "Esatpaşa"),
            "Sarıyer" to listOf("Emirgan", "İstinye", "Yeniköy", "Tarabya", "Büyükdere", "Rumeli Hisarı", "Maslak", "Bahçeköy", "Kilyos", "Zekeriyaköy"),
            "Kartal" to listOf("Kordonboyu", "Atalar", "Cevizli", "Petrol İş", "Soğanlık", "Uğur Mumcu", "Yakacık", "Orhantepe", "Karlıktepe", "Hürriyet"),
            "Pendik" to listOf("Batı", "Doğu", "Kurtköy", "Yenişehir", "Kaynarca", "Güzelyalı", "Bahçelievler", "Çamlık", "Esenyalı", "Güllübağlar")
        ),
        "Ankara" to mapOf(
            "Çankaya" to listOf("Bahçelievler", "Tunalı Hilmi", "Kızılay", "Kavaklıdere", "Gaziosmanpaşa", "Ümitköy", "Çayyolu", "Ayrancı", "Bilkent", "Yıldız"),
            "Yenimahalle" to listOf("Batıkent", "Demetevler", "Şentepe", "Ergazi", "Çamlıca", "İvedik", "Ostim", "Kardelen", "Macun", "Uğur Mumcu"),
            "Keçiören" to listOf("Etlik", "Aktepe", "Kalaba", "Uyanış", "Bağlum", "Kuşcağız", "Sanatoryum", "Ayvalı", "Pınarbaşı", "İncirli"),
            "Mamak" to listOf("Abidinpaşa", "Tuzluçayır", "Demirlibahçe", "Saimekadın", "Akdere", "Boğaziçi", "Kayaş", "Gülveren", "Kutlu", "Şafaktepe"),
            "Etimesgut" to listOf("Eryaman", "Bağlıca", "Elvankent", "Alsancak", "Süvari", "Piyade", "İstasyon", "Ahimesut", "Göksu", "Şehit Osman Avcı"),
            "Sincan" to listOf("Fatih", "Yenikent", "Tandoğan", "Plevne", "Malazgirt", "İstasyon", "Mareşal Çakmak", "Saraycık", "Törekent", "Temelli"),
            "Altındağ" to listOf("Ulus", "Anafartalar", "Hacı Bayram", "Önder", "Ulubey", "Aydınlıkevler", "Gülpınar", "Kale", "Karapürçek", "Doğantepe"),
            "Gölbaşı" to listOf("İncek", "Karşıyaka", "Bahçelievler", "Şafak", "Kızılcaşar", "Hacılar", "Gaziosmanpaşa", "Ballıkpınar", "Örencik", "Karaoğlan"),
            "Pursaklar" to listOf("Merkez", "Saray", "Fatih", "Mimar Sinan", "Yunus Emre", "Abadan", "Altınova", "Ayyıldız", "Karşıyaka", "Tevfik İleri"),
            "Polatlı" to listOf("Cumhuriyet", "Zafer", "İstiklal", "Fatih", "Kurtuluş", "Gazi", "Mehmet Akif", "Şentepe", "Yenimahalle", "Basri"),
            "Çubuk" to listOf("Yavuzselim", "Yıldırım Beyazıt", "Barbaros", "Cumhuriyet", "Atatürk", "Esenboğa", "Muhsin Yazıcıoğlu", "Akkuzulu", "Kargın", "Tahtayazı"),
            "Kahramankazan" to listOf("Atatürk", "Fatih", "Kayı", "Satıkadın", "Yıldırım Beyazıt", "Saray", "İmrendi", "Kınık", "Güvenç", "Soğucak")
        ),
        "İzmir" to mapOf(
            "Konak" to listOf("Alsancak", "Göztepe", "Küçükyalı", "Basmane", "Güzelyalı", "Hatay", "Pasaport", "Kahramanlar", "Kemeraltı", "Gültepe"),
            "Karşıyaka" to listOf("Bostanlı", "Mavişehir", "Alaybey", "Aksoy", "Bahçelievler", "Donanmacı", "Nergiz", "Tersane", "Şemikler", "Demirköprü"),
            "Bornova" to listOf("Küçükpark", "Büyükpark", "Erzene", "Kazımdirik", "Evka 3", "Özkanlar", "Mevlana", "Işıklar", "Pınarbaşı", "Doğanlar"),
            "Buca" to listOf("Şirinyer", "Yaylacık", "Adatepe", "Buca Koop", "Efeler", "Çamlıkule", "Yenigün", "Gediz", "İzkent", "Kuruçeşme"),
            "Çiğli" to listOf("Ataşehir", "Balatçık", "Evka 5", "Egekent", "Köyiçi", "Küçük Çiğli", "Yenimahalle", "Harmandalı", "İnönü", "Sasalı"),
            "Bayraklı" to listOf("Manavkuyu", "Mansuroğlu", "Adalet", "Bayraklı Merkez", "Postacılar", "Osmangazi", "Soğukkuyu", "Gümüşpala", "Yamanlar", "Cengizhan"),
            "Karabağlar" to listOf("Üçkuyular", "Poligon", "Basın Sitesi", "Bahçelievler", "Bozyaka", "Yeşilyurt", "Gazi", "Kibar", "Yurtoğlu", "Vatan"),
            "Gaziemir" to listOf("Atıfbey", "Beyazevler", "Gazi", "Dokuz Eylül", "Emrez", "Fatih", "Irmak", "Menderes", "Sevgi", "Yeşiltepe"),
            "Balçova" to listOf("Korutürk", "Teleferik", "Eğitim", "Fevzi Çakmak", "İnciraltı", "Onur", "Bahçelerarası", "Çetin Emeç"),
            "Narlıdere" to listOf("Sahilevleri", "Huzur", "Limanreis", "Ilıca", "Çamtepe", "2. İnönü", "Altıevler", "Yenikale", "Narlı"),
            "Urla" to listOf("İskele", "Zeytinalanı", "Torasan", "Güvendik", "Yelaltı", "Kalabak", "Camiatik", "Sıra", "Rüstem", "İçmeler"),
            "Seferihisar" to listOf("Sığacık", "Camiikebir", "Turabiye", "Hıdırlık", "Ulamış", "Tepecik", "Doğanbey", "Ürkmez", "Payamlı", "Beyler")
        ),
        "Bursa" to mapOf(
            "Nilüfer" to listOf("Görükle", "Özlüce", "İhsaniye", "Fethiye", "Ataevler", "Beşevler", "Üçevler", "Balat", "Altınşehir", "Yüzüncüyıl"),
            "Osmangazi" to listOf("Heykel", "Çekirge", "Altıparmak", "Dikkaldırım", "Kükürtlü", "Santral Garaj", "Soğanlı", "Demirtaş", "Hamitler", "Yunuseli"),
            "Yıldırım" to listOf("Teleferik", "Emirsultan", "Güllük", "Şükraniye", "Millet", "Duaçınarı", "Arabayatağı", "Hacıvat", "Erikli", "Kazımkarabekir"),
            "Mudanya" to listOf("Tirilye", "Güzelyalı", "Halitpaşa", "Ömerbey", "Bademli", "Mütareke", "Şükrüçavuş", "Kumyaka", "Burgaz", "Hasanbey"),
            "Gemlik" to listOf("Kumla", "Kurşunlu", "Umurbey", "Manastır", "Hamidiye", "Eşref Dinçer", "Dr. Ziya Kaya", "Küçükkumla", "Karacaali", "Ciğertepe"),
            "Gürsu" to listOf("Zafer", "Kurtuluş", "Yenidoğan", "İstiklal", "Dışkaya", "Karahıdır", "Adaköy", "Kazıklı", "Hasanköy", "Ağaköy"),
            "Kestel" to listOf("Kale", "Vani Mehmet", "Ahmet Vefik Paşa", "Esentepe", "Sermayecik", "Barakfakih", "Ümitalan", "Gölbaşı", "Kozluören", "Dudaklı"),
            "İnegöl" to listOf("Kemalpaşa", "Yenice", "Mahmudiye", "Burhaniye", "Turgutalp", "Mesudiye", "Hamidiye", "Akhisar", "Huzur", "Kurşunlu"),
            "Yenişehir" to listOf("Yenigün", "Kurtuluş", "Çayır", "Yüzüncüyıl", "Ulucami", "Hıdırbali", "Tabakhane", "Karaköy", "Menteşe", "Köprühisar"),
            "Karacabey" to listOf("Drama", "Runguçpaşa", "Sırabademler", "Esentepe", "Yenimahalle", "Gazi", "Emirsultan", "Tavşanlı", "Bakırköy", "Bayramdere"),
            "Mustafakemalpaşa" to listOf("Hamidiye", "Lalaşahin", "Şeyhmüftü", "Yalıntaş", "Çırpan", "Cumhuriyet", "Atatürk", "Vıraca", "Züferbey", "Tatkavaklı"),
            "Orhangazi" to listOf("Camikebir", "Muradiye", "Hürriyet", "Tekke", "Arapzade", "Yeniköy", "Çakırlı", "Narlıca", "Üreğil", "Gedelek")
        ),
        "Antalya" to mapOf(
            "Muratpaşa" to listOf("Lara", "Kaleiçi", "Şirinyalı", "Fener", "Meltem", "Kızıltoprak", "Konuksever", "Meydankavağı", "Yeşilbahçe", "Varlık"),
            "Konyaaltı" to listOf("Arapsuyu", "Liman", "Hurma", "Gürsu", "Altınkum", "Toros", "Uluç", "Sarısu", "Öğretmenevleri", "Kuşkavağı"),
            "Kepez" to listOf("Varsak", "Dokuma", "Güneş", "Sütçüler", "Habibler", "Kuzeyyaka", "Barış", "Fevzi Çakmak", "Teomanpaşa", "Zafer"),
            "Alanya" to listOf("Damlataş", "Mahmutlar", "Oba", "Tosmur", "Kestel", "Avsallar", "Konaklı", "Kargıcak", "Cikcilli", "Güller Pınarı"),
            "Manavgat" to listOf("Side", "Ilıca", "Sarılar", "Çolaklı", "Evrenseki", "Kumköy", "Taşağıl", "Şelale", "Aşağı Pazarcı", "Yukarı Pazarcı"),
            "Serik" to listOf("Belek", "Kadriye", "Boğazkent", "Merkez", "Kökez", "Cumhuriyet", "Çandır", "Gediz", "Abdurrahmanlar", "Yukarıkocayatak"),
            "Kemer" to listOf("Göynük", "Beldibi", "Kiriş", "Çamyuva", "Tekirova", "Kuzdere", "Aslanbucak", "Merkez", "Beyerik", "Olimpos"),
            "Kaş" to listOf("Kalkan", "Andifli", "Patara", "Gökseki", "Çukurbağ", "İslamlar", "Kınık", "Ova", "Yeşilköy", "Gelemiş"),
            "Kumluca" to listOf("Mavikent", "Beykonak", "Bağlık", "Karşıyaka", "Göksu", "Adrasan", "Olimpos", "Narenciye", "Hacıveliler", "Yenimahalle"),
            "Finike" to listOf("Kale", "Kum", "Sahilkent", "Hasyurt", "Yeşilyurt", "Turunçova", "Eski Mahalle", "Yeni Mahalle", "Gökbük", "Karşıyaka"),
            "Gazipaşa" to listOf("Pazarcı", "Cumhuriyet", "Koru", "Bakılar", "Beyobası", "Kahramanlar", "İstiklal", "Yeni Mahalle", "Ekmel", "Sarıağaç"),
            "Döşemealtı" to listOf("Yeniköy", "Yeşilbayır", "Düzlerçamı", "Çığlık", "Altınkale", "Bahçeyaka", "Çıplaklı", "Karaman", "Tomalar", "Nebiler")
        )
    )

    fun GetProvinces(): List<String> = PROVINCES_MAP.keys.toList()

    fun GetDistricts(province: String): List<String> =
        PROVINCES_MAP[province]?.keys?.toList() ?: emptyList()

    fun GetNeighborhoods(province: String, district: String): List<String> =
        PROVINCES_MAP[province]?.get(district) ?: emptyList()

    val DEFAULT_LOCATION = GeoLocation(
        province = "İstanbul",
        district = "Kadıköy",
        neighborhood = "Moda",
        latitude = 40.9845,
        longitude = 29.0252
    )

    val DISTRICT_CENTROIDS: Map<String, Map<String, Pair<Double, Double>>> = mapOf(
        "İstanbul" to mapOf(
            "Kadıköy" to Pair(40.991, 29.027),
            "Beşiktaş" to Pair(41.042, 29.006),
            "Üsküdar" to Pair(41.026, 29.016),
            "Şişli" to Pair(41.060, 28.987),
            "Fatih" to Pair(41.018, 28.950),
            "Beyoğlu" to Pair(41.036, 28.977),
            "Bakırköy" to Pair(40.983, 28.871),
            "Maltepe" to Pair(40.925, 29.131),
            "Ataşehir" to Pair(40.984, 29.106),
            "Sarıyer" to Pair(41.166, 29.050),
            "Kartal" to Pair(40.889, 29.185),
            "Pendik" to Pair(40.876, 29.233)
        ),
        "Ankara" to mapOf(
            "Çankaya" to Pair(39.919, 32.854),
            "Yenimahalle" to Pair(39.972, 32.812),
            "Keçiören" to Pair(40.003, 32.864),
            "Mamak" to Pair(39.932, 32.915),
            "Etimesgut" to Pair(39.949, 32.668),
            "Sincan" to Pair(39.959, 32.578),
            "Altındağ" to Pair(39.941, 32.864),
            "Gölbaşı" to Pair(39.791, 32.808),
            "Pursaklar" to Pair(40.038, 32.901),
            "Polatlı" to Pair(39.584, 32.145),
            "Çubuk" to Pair(40.238, 33.032),
            "Kahramankazan" to Pair(40.198, 32.684)
        ),
        "İzmir" to mapOf(
            "Konak" to Pair(38.419, 27.128),
            "Karşıyaka" to Pair(38.459, 27.110),
            "Bornova" to Pair(38.468, 27.218),
            "Buca" to Pair(38.384, 27.176),
            "Çiğli" to Pair(38.494, 27.058),
            "Bayraklı" to Pair(38.462, 27.166),
            "Karabağlar" to Pair(38.373, 27.124),
            "Gaziemir" to Pair(38.322, 27.135),
            "Balçova" to Pair(38.389, 27.054),
            "Narlıdere" to Pair(38.396, 26.994),
            "Urla" to Pair(38.322, 26.764),
            "Seferihisar" to Pair(38.198, 26.839)
        ),
        "Bursa" to mapOf(
            "Nilüfer" to Pair(40.213, 28.983),
            "Osmangazi" to Pair(40.188, 29.061),
            "Yıldırım" to Pair(40.193, 29.096),
            "Mudanya" to Pair(40.375, 28.882),
            "Gemlik" to Pair(40.431, 29.158),
            "Gürsu" to Pair(40.218, 29.194),
            "Kestel" to Pair(40.199, 29.214),
            "İnegöl" to Pair(40.078, 29.513),
            "Yenişehir" to Pair(40.264, 29.653),
            "Karacabey" to Pair(40.215, 28.358),
            "Mustafakemalpaşa" to Pair(40.035, 28.411),
            "Orhangazi" to Pair(40.491, 29.308)
        ),
        "Antalya" to mapOf(
            "Muratpaşa" to Pair(36.886, 30.706),
            "Konyaaltı" to Pair(36.872, 30.648),
            "Kepez" to Pair(36.929, 30.702),
            "Alanya" to Pair(36.543, 31.999),
            "Manavgat" to Pair(36.786, 31.442),
            "Serik" to Pair(36.917, 31.099),
            "Kemer" to Pair(36.603, 30.560),
            "Kaş" to Pair(36.200, 29.637),
            "Kumluca" to Pair(36.370, 30.288),
            "Finike" to Pair(36.297, 30.143),
            "Gazipaşa" to Pair(36.269, 32.317),
            "Döşemealtı" to Pair(37.018, 30.604)
        )
    )

    /**
     * Verilen koordinata en yakın kayıtlı il ve ilçeyi bulur.
     */
    fun FindNearestLocation(latitude: Double, longitude: Double): GeoLocation {
        var closestProvince = "İstanbul"
        var closestDistrict = "Kadıköy"
        var minDistanceKm = Double.MAX_VALUE

        val earthRadiusKm = 6371.0

        for ((provinceName, districts) in DISTRICT_CENTROIDS) {
            for ((districtName, coords) in districts) {
                val dLat = Math.toRadians(coords.first - latitude)
                val dLon = Math.toRadians(coords.second - longitude)
                val lat1 = Math.toRadians(latitude)
                val lat2 = Math.toRadians(coords.first)

                val a = kotlin.math.sin(dLat / 2.0) * kotlin.math.sin(dLat / 2.0) +
                        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) *
                        kotlin.math.sin(dLon / 2.0) * kotlin.math.sin(dLon / 2.0)
                val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1.0 - a))
                val distance = earthRadiusKm * c

                if (distance < minDistanceKm) {
                    minDistanceKm = distance
                    closestProvince = provinceName
                    closestDistrict = districtName
                }
            }
        }

        val neighborhoods = PROVINCES_MAP[closestProvince]?.get(closestDistrict) ?: emptyList()
        val defaultNeighborhood = neighborhoods.firstOrNull() ?: "Merkez"

        return GeoLocation(
            province = closestProvince,
            district = closestDistrict,
            neighborhood = defaultNeighborhood,
            latitude = latitude,
            longitude = longitude
        )
    }
}
