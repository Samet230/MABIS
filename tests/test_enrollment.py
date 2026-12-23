"""ZooID (MABIS) - Çoklu Kareyle Kayıt Birim Testleri (Test Multi-Shot Enrollment).

FR-04 standardına uygun olarak EnrollmentManager sınıfının çoklu kare kabul/red,
kalite kapısı süzgeci, asgari kare sayısı ve veritabanı kayıt mantığını test eder.
"""

import io
from pathlib import Path
import tempfile
from typing import List
import cv2
from fastapi.testclient import TestClient
import numpy as np
import pytest

from api.main import app
from src.database.db_manager import DatabaseManager
from src.enrollment.enrollment_manager import EnrollmentManager, EnrollmentSummary
from src.utils.config import METHOD_ORB


@pytest.fixture
def tempDatabaseManager():
    """Geçici SQLite veritabanı fixture'ı."""
    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tempDbFile:
        tempDbPath = Path(tempDbFile.name)
    manager = DatabaseManager(databasePath=tempDbPath)
    yield manager
    try:
        tempDbPath.unlink(missing_ok=True)
    except Exception:
        pass


REAL_CATTLE_TEST_IMAGES: List[Path] = [
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_1.jpg"),
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_2.jpg"),
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_3.jpg"),
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_1.jpg"),
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_2.jpg"),
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_3.jpg"),
]


def LoadRealCattleTestImage(sampleIndex: int) -> np.ndarray:
    """Kalite kapısını ve 3 sınıflı tür doğrulayıcısını geçen gerçek sığır burun görüntüsü yükler."""
    imagePath = REAL_CATTLE_TEST_IMAGES[sampleIndex % len(REAL_CATTLE_TEST_IMAGES)]
    assert imagePath.is_file(), f"Test sığır görüntüsü bulunamadı: {imagePath}"
    decodedImage = cv2.imdecode(np.fromfile(str(imagePath), dtype=np.uint8), cv2.IMREAD_COLOR)
    assert decodedImage is not None, f"Test sığır görüntüsü çözülemedi: {imagePath}"
    return decodedImage


def CreateBlurredSyntheticImage(width: int = 320, height: int = 320) -> np.ndarray:
    """Kalite kapısından elenecek aşırı bulanık görsel üretir."""
    baseImage = np.full((height, width, 3), 110, dtype=np.uint8)
    # Aşırı Gaussian blur ile netlik tamamen sıfırlanır
    return cv2.GaussianBlur(baseImage, (51, 51), 30.0)


def test_enrollment_manager_defaults():
    """EnrollmentManager varsayılan parametrelerinin doğru yüklendiğini test eder."""
    manager = EnrollmentManager()
    assert manager.minShotsRequired >= 1
    assert manager.maxShotsAllowed >= manager.minShotsRequired
    assert manager.defaultFeatureMethod in ("hybrid", "orb", "sift", "lbp_glcm")


def test_multi_shot_successful_enrollment(tempDatabaseManager):
    """3 kaliteli karenin başarıyla işlenip veritabanına kaydedildiğini test eder."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    manager.minShotsRequired = 3

    imagesList = [
        LoadRealCattleTestImage(0),
        LoadRealCattleTestImage(1),
        LoadRealCattleTestImage(2),
    ]

    summary: EnrollmentSummary = manager.EnrollAnimal(
        animalId="cow_test_001",
        speciesName="cattle",
        imageList=imagesList,
        featureMethod=METHOD_ORB,
    )

    assert summary.isEnrollmentSuccess is True
    assert summary.acceptedShotsCount == 3
    assert summary.rejectedShotsCount == 0
    assert summary.totalShotsSubmitted == 3

    # Veritabanında 3 bağımsız kaydın oluştuğu doğrulanır
    storedFeatures = tempDatabaseManager.GetRecordsByAnimalId("cow_test_001", "cattle")
    assert len(storedFeatures) == 3


def test_rejection_of_low_quality_shots_insufficient_total(tempDatabaseManager):
    """Kalitesiz karelerin elendiği ve asgari kare şartı (3) sağlanamadığında kaydın reddedildiği test edilir."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    manager.minShotsRequired = 3

    # 1 adet net gerçek sığır, 2 adet bulanık görsel
    mixedImages = [
        LoadRealCattleTestImage(0),
        CreateBlurredSyntheticImage(),
        CreateBlurredSyntheticImage(),
    ]

    summary: EnrollmentSummary = manager.EnrollAnimal(
        animalId="cow_test_002",
        speciesName="cattle",
        imageList=mixedImages,
        featureMethod=METHOD_ORB,
    )

    assert summary.isEnrollmentSuccess is False
    assert summary.acceptedShotsCount == 1
    assert summary.rejectedShotsCount == 2
    assert "Yetersiz" in summary.statusMessage or "reddedildi" in summary.statusMessage

    # Reddedilen kaydın veritabanına eklenmediği doğrulanır
    storedFeatures = tempDatabaseManager.GetRecordsByAnimalId("cow_test_002", "cattle")
    assert len(storedFeatures) == 0


def test_enrollment_with_rejected_and_accepted_mixed_reaching_threshold(tempDatabaseManager):
    """Bazı kareler elense bile aynı hayvana ait kabul edilen kare sayısı asgari şartı (3) karşılıyorsa kaydın başarılı olması test edilir."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    manager.minShotsRequired = 3

    # 3 net gerçek aynı sığır, 1 bulanık, 1 farklı sığır (3 tutarlı kare >= 3 kaydedilir, 2 kare elenir)
    mixedImages = [
        LoadRealCattleTestImage(0),
        LoadRealCattleTestImage(1),
        CreateBlurredSyntheticImage(),
        LoadRealCattleTestImage(2),
        LoadRealCattleTestImage(3),
    ]

    summary = manager.EnrollAnimal(
        animalId="cow_test_003",
        speciesName="cattle",
        imageList=mixedImages,
    )

    assert summary.isEnrollmentSuccess is True
    assert summary.acceptedShotsCount == 3
    assert summary.rejectedShotsCount == 2

    storedFeatures = tempDatabaseManager.GetRecordsByAnimalId("cow_test_003", "cattle")
    assert len(storedFeatures) == 3


def test_api_fastapi_register_endpoint():
    """FastAPI POST /register uç noktasının çoklu kare yüklemesini ve FR-15 sözleşmesini test eder."""
    client = TestClient(app)

    # 3 adet gerçek sığır jpeg baytı hazırla
    filePayloads = []
    for sampleIdx in (0, 1, 2):
        sharpImage = LoadRealCattleTestImage(sampleIdx)
        success, buffer = cv2.imencode(".jpg", sharpImage)
        assert success is True
        filePayloads.append(
            ("images", (f"shot_{sampleIdx}.jpg", buffer.tobytes(), "image/jpeg"))
        )

    response = client.post(
        "/register",
        data={"animal_id": "api_cow_999", "species": "cattle"},
        files=filePayloads,
    )

    assert response.status_code == 200
    responseData = response.json()
    assert "registered" in responseData
    assert responseData["registered"] >= 1
    assert responseData["animalId"] == "api_cow_999"
    assert responseData["species"] == "cattle"


def test_duplicate_exact_image_rejected_in_enrollment(tempDatabaseManager):
    """Aynı görüntünün birden fazla kez gönderildiğinde tekrarlı karenin reddedildiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    manager.minShotsRequired = 3

    repeatedImage = LoadRealCattleTestImage(0)
    distinctImage = LoadRealCattleTestImage(3)

    summary = manager.EnrollAnimal(
        animalId="cow_dup_001",
        speciesName="cattle",
        imageList=[repeatedImage, repeatedImage.copy(), distinctImage],
        featureMethod=METHOD_ORB,
    )

    assert summary.isEnrollmentSuccess is False
    assert summary.acceptedShotsCount == 2
    assert summary.rejectedShotsCount == 1
    assert any(
        "aynı fotoğraf" in reason.lower()
        for shotItem in summary.shotAssessments
        for reason in shotItem.rejectionReasons
    )
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cow_dup_001", "cattle")) == 0


def test_duplicate_recompressed_jpeg_rejected_in_enrollment(tempDatabaseManager):
    """Aynı görüntünün farklı JPEG sıkıştırma kopyasının da tekrarlı sayılarak reddedildiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    manager.minShotsRequired = 3

    originalImage = LoadRealCattleTestImage(0)
    okEncoded, jpegBuffer = cv2.imencode(".jpg", originalImage, [int(cv2.IMWRITE_JPEG_QUALITY), 75])
    assert okEncoded is True
    recompressedCopy = cv2.imdecode(jpegBuffer, cv2.IMREAD_COLOR)
    assert recompressedCopy is not None

    secondDistinct = LoadRealCattleTestImage(1)
    thirdDistinct = LoadRealCattleTestImage(2)

    summary = manager.EnrollAnimal(
        animalId="cow_dup_recomp_001",
        speciesName="cattle",
        imageList=[originalImage, recompressedCopy, secondDistinct, thirdDistinct],
        featureMethod=METHOD_ORB,
    )

    assert summary.isEnrollmentSuccess is True
    assert summary.acceptedShotsCount == 3
    assert summary.rejectedShotsCount == 1
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cow_dup_recomp_001", "cattle")) == 3


def test_real_cattle_and_dog_triplets_not_flagged_duplicate():
    """Gerçek test setindeki farklı açılı aynı hayvan üçlülerinin yanlışlıkla kopya sayılmadığını doğrular."""
    from src.enrollment.enrollment_manager import ComputeImageFingerprint, IsDuplicateFingerprint

    for folderName in (
        "01_Sigir_Kayitli_TR_TEST_SIGIR_01",
        "02_Sigir_YeniKayit_Aday",
        "03_Kopek_Kayitli_DOG_TEST_01",
        "04_Kopek_YeniKayit_Aday",
    ):
        folderPath = Path("results/phone_test_animals") / folderName
        if not folderPath.is_dir():
            continue
        imageFiles = sorted(folderPath.glob("*.jpg"))
        seenFingerprints = []
        for filePath in imageFiles:
            imageMatrix = cv2.imread(str(filePath))
            assert imageMatrix is not None
            candidateFp = ComputeImageFingerprint(imageMatrix)
            assert IsDuplicateFingerprint(candidateFp, seenFingerprints) is False
            seenFingerprints.append(candidateFp)
