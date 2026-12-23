"""ZooID (MABIS) - Coğrafi Hiyerarşi Veritabanı ve Konum Yönetimi (Geo Hierarchy).

Bu modül 5 İl (İstanbul, Ankara, İzmir, Bursa, Antalya) ve her il için 12 ilçe ile
örnek mahalle verilerini hiyerarşik olarak saklar ve kademeli sokak hayvanı
sorgulamaları için coğrafi çözümleme işlevleri sunar.
"""

from typing import Any, Dict, List, Optional

# 5 İl ve Her İl İçin 12 İlçe Veritabanı
GEO_HIERARCHY_DATA: Dict[str, Dict[str, List[str]]] = {
    "İstanbul": {
        "Kadıköy": ["Caferağa", "Moda", "Fenerbahçe", "Rasimpaşa", "Caddebostan", "Suadiye", "Bostancı", "Göztepe", "Erenköy", "Koşuyolu"],
        "Beşiktaş": ["Levent", "Bebek", "Etiler", "Ortaköy", "Abbasağa", "Sinanpaşa", "Akatlar", "Ulus", "Gayrettepe", "Yıldız"],
        "Üsküdar": ["Mimar Sinan", "Kuzguncuk", "Beylerbeyi", "Çengelköy", "Kandilli", "Acıbadem", "Altunizade", "Salacak", "Bulgurlu", "Yavuztürk"],
        "Şişli": ["Teşvikiye", "Nişantaşı", "Mecidiyeköy", "Fulya", "Halaskargazi", "Gülbahar", "Feriköy", "Pangaltı", "Esentepe", "Kurtuluş"],
        "Fatih": ["Sultanahmet", "Balat", "Fener", "Aksaray", "Eminönü", "Kocamustafapaşa", "Topkapı", "Cibali", "Yedikule", "Haseki"],
        "Beyoğlu": ["Cihangir", "Galata", "Karaköy", "Asmalımescit", "Tarlabaşı", "Gümüşsuyu", "Hasköy", "Kasımpaşa", "Sütlüce", "Taksim"],
        "Bakırköy": ["Ataköy 1. Kısım", "Ataköy 5. Kısım", "Yeşilköy", "Florya", "Zuhuratbaba", "Kartaltepe", "Osmaniye", "Sakızağacı", "Şenlikköy", "Yenimahalle"],
        "Maltepe": ["Bağlarbaşı", "İdealtepe", "Küçükyalı", "Altıntepe", "Cevizli", "Feyzullah", "Zümrütevler", "Esenkent", "Aydınevler", "Gülsuyu"],
        "Ataşehir": ["Batı Ataşehir", "Atatürk", "Barbaros", "İçerenköy", "Kayışdağı", "Küçükbakkalköy", "Örnek", "Yenisahra", "Ferhatpaşa", "Esatpaşa"],
        "Sarıyer": ["Emirgan", "İstinye", "Yeniköy", "Tarabya", "Büyükdere", "Rumeli Hisarı", "Maslak", "Bahçeköy", "Kilyos", "Zekeriyaköy"],
        "Kartal": ["Kordonboyu", "Atalar", "Cevizli", "Petrol İş", "Soğanlık", "Uğur Mumcu", "Yakacık", "Orhantepe", "Karlıktepe", "Hürriyet"],
        "Pendik": ["Batı", "Doğu", "Kurtköy", "Yenişehir", "Kaynarca", "Güzelyalı", "Bahçelievler", "Çamlık", "Esenyalı", "Güllübağlar"],
    },
    "Ankara": {
        "Çankaya": ["Bahçelievler", "Tunalı Hilmi", "Kızılay", "Kavaklıdere", "Gaziosmanpaşa", "Ümitköy", "Çayyolu", "Ayrancı", "Bilkent", "Yıldız"],
        "Yenimahalle": ["Batıkent", "Demetevler", "Şentepe", "Ergazi", "Çamlıca", "İvedik", "Ostim", "Kardelen", "Macun", "Uğur Mumcu"],
        "Keçiören": ["Etlik", "Aktepe", "Kalaba", "Uyanış", "Bağlum", "Kuşcağız", "Sanatoryum", "Ayvalı", "Pınarbaşı", "İncirli"],
        "Mamak": ["Abidinpaşa", "Tuzluçayır", "Demirlibahçe", "Saimekadın", "Akdere", "Boğaziçi", "Kayaş", "Gülveren", "Kutlu", "Şafaktepe"],
        "Etimesgut": ["Eryaman", "Bağlıca", "Elvankent", "Alsancak", "Süvari", "Piyade", "İstasyon", "Ahimesut", "Göksu", "Şehit Osman Avcı"],
        "Sincan": ["Fatih", "Yenikent", "Tandoğan", "Plevne", "Malazgirt", "İstasyon", "Mareşal Çakmak", "Saraycık", "Törekent", "Temelli"],
        "Altındağ": ["Ulus", "Anafartalar", "Hacı Bayram", "Önder", "Ulubey", "Aydınlıkevler", "Gülpınar", "Kale", "Karapürçek", "Doğantepe"],
        "Gölbaşı": ["İncek", "Karşıyaka", "Bahçelievler", "Şafak", "Kızılcaşar", "Hacılar", "Gaziosmanpaşa", "Ballıkpınar", "Örencik", "Karaoğlan"],
        "Pursaklar": ["Merkez", "Saray", "Fatih", "Mimar Sinan", "Yunus Emre", "Abadan", "Altınova", "Ayyıldız", "Karşıyaka", "Tevfik İleri"],
        "Polatlı": ["Cumhuriyet", "Zafer", "İstiklal", "Fatih", "Kurtuluş", "Gazi", "Mehmet Akif", "Şentepe", "Yenimahalle", "Basri"],
        "Çubuk": ["Yavuzselim", "Yıldırım Beyazıt", "Barbaros", "Cumhuriyet", "Atatürk", "Esenboğa", "Muhsin Yazıcıoğlu", "Akkuzulu", "Kargın", "Tahtayazı"],
        "Kahramankazan": ["Atatürk", "Fatih", "Kayı", "Satıkadın", "Yıldırım Beyazıt", "Saray", "İmrendi", "Kınık", "Güvenç", "Soğucak"],
    },
    "İzmir": {
        "Konak": ["Alsancak", "Göztepe", "Küçükyalı", "Basmane", "Güzelyalı", "Hatay", "Pasaport", "Kahramanlar", "Kemeraltı", "Gültepe"],
        "Karşıyaka": ["Bostanlı", "Mavişehir", "Alaybey", "Aksoy", "Bahçelievler", "Donanmacı", "Nergiz", "Tersane", "Şemikler", "Demirköprü"],
        "Bornova": ["Küçükpark", "Büyükpark", "Erzene", "Kazımdirik", "Evka 3", "Özkanlar", "Mevlana", "Işıklar", "Pınarbaşı", "Doğanlar"],
        "Buca": ["Şirinyer", "Yaylacık", "Adatepe", "Buca Koop", "Efeler", "Çamlıkule", "Yenigün", "Gediz", "İzkent", "Kuruçeşme"],
        "Çiğli": ["Ataşehir", "Balatçık", "Evka 5", "Egekent", "Köyiçi", "Küçük Çiğli", "Yenimahalle", "Harmandalı", "İnönü", "Sasalı"],
        "Bayraklı": ["Manavkuyu", "Mansuroğlu", "Adalet", "Bayraklı Merkez", "Postacılar", "Osmangazi", "Soğukkuyu", "Gümüşpala", "Yamanlar", "Cengizhan"],
        "Karabağlar": ["Üçkuyular", "Poligon", "Basın Sitesi", "Bahçelievler", "Bozyaka", "Yeşilyurt", "Gazi", "Kibar", "Yurtoğlu", "Vatan"],
        "Gaziemir": ["Atıfbey", "Beyazevler", "Gazi", "Dokuz Eylül", "Emrez", "Fatih", "Irmak", "Menderes", "Sevgi", "Yeşiltepe"],
        "Balçova": ["Korutürk", "Teleferik", "Eğitim", "Fevzi Çakmak", "İnciraltı", "Onur", "Bahçelerarası", "Çetin Emeç"],
        "Narlıdere": ["Sahilevleri", "Huzur", "Limanreis", "Ilıca", "Çamtepe", "2. İnönü", "Altıevler", "Yenikale", "Narlı"],
        "Urla": ["İskele", "Zeytinalanı", "Torasan", "Güvendik", "Yelaltı", "Kalabak", "Camiatik", "Sıra", "Rüstem", "İçmeler"],
        "Seferihisar": ["Sığacık", "Camiikebir", "Turabiye", "Hıdırlık", "Ulamış", "Tepecik", "Doğanbey", "Ürkmez", "Payamlı", "Beyler"],
    },
    "Bursa": {
        "Nilüfer": ["Görükle", "Özlüce", "İhsaniye", "Fethiye", "Ataevler", "Beşevler", "Üçevler", "Balat", "Altınşehir", "Yüzüncüyıl"],
        "Osmangazi": ["Heykel", "Çekirge", "Altıparmak", "Dikkaldırım", "Kükürtlü", "Santral Garaj", "Soğanlı", "Demirtaş", "Hamitler", "Yunuseli"],
        "Yıldırım": ["Teleferik", "Emirsultan", "Güllük", "Şükraniye", "Millet", "Duaçınarı", "Arabayatağı", "Hacıvat", "Erikli", "Kazımkarabekir"],
        "Mudanya": ["Tirilye", "Güzelyalı", "Halitpaşa", "Ömerbey", "Bademli", "Mütareke", "Şükrüçavuş", "Kumyaka", "Burgaz", "Hasanbey"],
        "Gemlik": ["Kumla", "Kurşunlu", "Umurbey", "Manastır", "Hamidiye", "Eşref Dinçer", "Dr. Ziya Kaya", "Küçükkumla", "Karacaali", "Ciğertepe"],
        "Gürsu": ["Zafer", "Kurtuluş", "Yenidoğan", "İstiklal", "Dışkaya", "Karahıdır", "Adaköy", "Kazıklı", "Hasanköy", "Ağaköy"],
        "Kestel": ["Kale", "Vani Mehmet", "Ahmet Vefik Paşa", "Esentepe", "Sermayecik", "Barakfakih", "Ümitalan", "Gölbaşı", "Kozluören", "Dudaklı"],
        "İnegöl": ["Kemalpaşa", "Yenice", "Mahmudiye", "Burhaniye", "Turgutalp", "Mesudiye", "Hamidiye", "Akhisar", "Huzur", "Kurşunlu"],
        "Yenişehir": ["Yenigün", "Kurtuluş", "Çayır", "Yüzüncüyıl", "Ulucami", "Hıdırbali", "Tabakhane", "Karaköy", "Menteşe", "Köprühisar"],
        "Karacabey": ["Drama", "Runguçpaşa", "Sırabademler", "Esentepe", "Yenimahalle", "Gazi", "Emirsultan", "Tavşanlı", "Bakırköy", "Bayramdere"],
        "Mustafakemalpaşa": ["Hamidiye", "Lalaşahin", "Şeyhmüftü", "Yalıntaş", "Çırpan", "Cumhuriyet", "Atatürk", "Vıraca", "Züferbey", "Tatkavaklı"],
        "Orhangazi": ["Camikebir", "Muradiye", "Hürriyet", "Tekke", "Arapzade", "Yeniköy", "Çakırlı", "Narlıca", "Üreğil", "Gedelek"],
    },
    "Antalya": {
        "Muratpaşa": ["Lara", "Kaleiçi", "Şirinyalı", "Fener", "Meltem", "Kızıltoprak", "Konuksever", "Meydankavağı", "Yeşilbahçe", "Varlık"],
        "Konyaaltı": ["Arapsuyu", "Liman", "Hurma", "Gürsu", "Altınkum", "Toros", "Uluç", "Sarısu", "Öğretmenevleri", "Kuşkavağı"],
        "Kepez": ["Varsak", "Dokuma", "Güneş", "Sütçüler", "Habibler", "Kuzeyyaka", "Barış", "Fevzi Çakmak", "Teomanpaşa", "Zafer"],
        "Alanya": ["Damlataş", "Mahmutlar", "Oba", "Tosmur", "Kestel", "Avsallar", "Konaklı", "Kargıcak", "Cikcilli", "Güller Pınarı"],
        "Manavgat": ["Side", "Ilıca", "Sarılar", "Çolaklı", "Evrenseki", "Kumköy", "Taşağıl", "Şelale", "Aşağı Pazarcı", "Yukarı Pazarcı"],
        "Serik": ["Belek", "Kadriye", "Boğazkent", "Merkez", "Kökez", "Cumhuriyet", "Çandır", "Gediz", "Abdurrahmanlar", "Yukarıkocayatak"],
        "Kemer": ["Göynük", "Beldibi", "Kiriş", "Çamyuva", "Tekirova", "Kuzdere", "Aslanbucak", "Merkez", "Beyerik", "Olimpos"],
        "Kaş": ["Kalkan", "Andifli", "Patara", "Gökseki", "Çukurbağ", "İslamlar", "Kınık", "Ova", "Yeşilköy", "Gelemiş"],
        "Kumluca": ["Mavikent", "Beykonak", "Bağlık", "Karşıyaka", "Göksu", "Adrasan", "Olimpos", "Narenciye", "Hacıveliler", "Yenimahalle"],
        "Finike": ["Kale", "Kum", "Sahilkent", "Hasyurt", "Yeşilyurt", "Turunçova", "Eski Mahalle", "Yeni Mahalle", "Gökbük", "Karşıyaka"],
        "Gazipaşa": ["Pazarcı", "Cumhuriyet", "Koru", "Bakılar", "Beyobası", "Kahramanlar", "İstiklal", "Yeni Mahalle", "Ekmel", "Sarıağaç"],
        "Döşemealtı": ["Yeniköy", "Yeşilbayır", "Düzlerçamı", "Çığlık", "Altınkale", "Bahçeyaka", "Çıplaklı", "Karaman", "Tomalar", "Nebiler"],
    },
}


class GeoHierarchyService:
    """Coğrafi hiyerarşi ve sokak hayvanı bölge yönetimi servisi."""

    @staticmethod
    def GetProvinces() -> List[str]:
        """Sistemdeki kayıtlı illeri döndürür."""
        return list(GEO_HIERARCHY_DATA.keys())

    @staticmethod
    def GetDistricts(provinceName: str) -> List[str]:
        """Belirtilen ile ait 12 ilçeyi döndürür."""
        if provinceName not in GEO_HIERARCHY_DATA:
            return []
        return list(GEO_HIERARCHY_DATA[provinceName].keys())

    @staticmethod
    def GetNeighborhoods(provinceName: str, districtName: str) -> List[str]:
        """Belirtilen il ve ilçeye ait örnek mahalleleri döndürür."""
        if provinceName not in GEO_HIERARCHY_DATA:
            return []
        districtDict = GEO_HIERARCHY_DATA[provinceName]
        if districtName not in districtDict:
            return []
        return list(districtDict[districtName])

    @staticmethod
    def ValidateLocation(
        provinceName: str, districtName: str, neighborhoodName: Optional[str] = None
    ) -> bool:
        """Verilen konum bilgilerinin geçerli olup olmadığını doğrular."""
        if provinceName not in GEO_HIERARCHY_DATA:
            return False
        districtsDict = GEO_HIERARCHY_DATA[provinceName]
        if districtName not in districtsDict:
            return False
        if neighborhoodName and neighborhoodName not in districtsDict[districtName]:
            # Mahalle serbest yazılmış olabilir, il ve ilçe doğruysa kabul edilir
            return True
        return True
