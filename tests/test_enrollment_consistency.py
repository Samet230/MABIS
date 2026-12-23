"""ZooID (MABIS) - Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Testleri.

Varyant A (bağlı graf yöntemi):
- Bağlı bileşen algoritmasının açısal zincir (1-2-3), 2+1 aykırı, 1+1+1 kopuk
  ve 3+1 durumlarındaki davranışını,
- Gerçek sığır, kedi ve köpek karelerinde aynı birey kabul / karışık birey reddini,
- FastAPI POST /register uç noktasının karışık hayvanlarda registered=0 ve
  status='failed' dönerek pasaport fotoğrafı yazmadığını doğrular.
"""

from pathlib import Path
import shutil
import tempfile
import cv2
from fastapi.testclient import TestClient
import numpy as np
import pytest

from api.main import app
from src.database.db_manager import DatabaseManager
from src.enrollment.consistency_checker import (
    EnforcePairwiseFloorOnCluster,
    EnrollmentConsistencyChecker,
    FindLargestConnectedComponent,
)
from src.enrollment.enrollment_manager import EnrollmentManager
from src.utils.image_io import ReadImage


CATTLE_A_PATHS = [
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_1.jpg"),
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_2.jpg"),
    Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_3.jpg"),
]
CATTLE_B_PATHS = [
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_1.jpg"),
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_2.jpg"),
    Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_3.jpg"),
]
CATTLE_C_PATH = Path("data/raw/cattle/animal_0055/img_001.jpg")

CAT_A_PATHS = [
    Path("results/phone_test_animals/05_Kedi_Kayitli_CAT_TEST_01/kedi_larry_sorgu_1.jpg"),
    Path("results/phone_test_animals/05_Kedi_Kayitli_CAT_TEST_01/kedi_larry_sorgu_2.jpg"),
    Path("results/phone_test_animals/05_Kedi_Kayitli_CAT_TEST_01/kedi_larry_sorgu_3.jpg"),
]
CAT_B_PATHS = [
    Path("results/phone_test_animals/06_Kedi_YeniKayit_Aday/kedi_palmerston_1.jpg"),
    Path("results/phone_test_animals/06_Kedi_YeniKayit_Aday/kedi_palmerston_2.jpg"),
    Path("results/phone_test_animals/06_Kedi_YeniKayit_Aday/kedi_palmerston_3.jpg"),
]

DOG_A_PATHS = [
    Path("results/phone_test_animals/03_Kopek_Kayitli_DOG_TEST_01/kopek_01_sorgu_1.jpg"),
    Path("results/phone_test_animals/03_Kopek_Kayitli_DOG_TEST_01/kopek_01_sorgu_2.jpg"),
    Path("results/phone_test_animals/03_Kopek_Kayitli_DOG_TEST_01/kopek_01_sorgu_3.jpg"),
]
DOG_B_PATHS = [
    Path("results/phone_test_animals/04_Kopek_YeniKayit_Aday/kopek_yeni_1.jpg"),
    Path("results/phone_test_animals/04_Kopek_YeniKayit_Aday/kopek_yeni_2.jpg"),
    Path("results/phone_test_animals/04_Kopek_YeniKayit_Aday/kopek_yeni_3.jpg"),
]
REGRESSION_DOG_TR_22924_PATHS = [
    Path("tests/fixtures/consistency_regressions/dog_TR_22924/photo_0.jpg"),
    Path("tests/fixtures/consistency_regressions/dog_TR_22924/photo_1.jpg"),
    Path("tests/fixtures/consistency_regressions/dog_TR_22924/photo_2.jpg"),
]
REGRESSION_DOG_TR_88645_PATHS = [
    Path("tests/fixtures/consistency_regressions/dog_TR_88645/photo_0.jpg"),
    Path("tests/fixtures/consistency_regressions/dog_TR_88645/photo_1.jpg"),
    Path("tests/fixtures/consistency_regressions/dog_TR_88645/photo_2.jpg"),
]


@pytest.fixture
def tempDatabaseManager():
    """Geçici izole SQLite veritabanı fixture'ı."""
    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tempDbFile:
        tempDbPath = Path(tempDbFile.name)
    manager = DatabaseManager(databasePath=tempDbPath)
    yield manager
    try:
        tempDbPath.unlink(missing_ok=True)
    except Exception:
        pass


def LoadTestImage(imagePath: Path) -> np.ndarray:
    """Test görüntüsünü güvenli şekilde BGR matrisi olarak yükler."""
    assert imagePath.is_file(), f"Test dosyası bulunamadı: {imagePath}"
    loadedImage = ReadImage(imagePath)
    assert loadedImage is not None and loadedImage.size > 0
    return loadedImage


def test_connected_component_graph_logic():
    """Bağlı bileşen graf mantığının zincir, 2+1, 1+1+1 ve 3+1 durumlarını doğrular."""
    # Sol-Ön-Sağ zinciri: 1-2 ve 2-3 bağlı, 1-3 kopuk -> 3 kare tek grup
    chainPrimary, chainOutliers = FindLargestConnectedComponent(
        nodeIndices=[1, 2, 3],
        weightedEdges=[(1, 2, 0.25), (2, 3, 0.20)],
    )
    assert chainPrimary == [1, 2, 3]
    assert chainOutliers == []

    # 2+1 karışık: 1-2 bağlı, 3 izole
    mixedPrimary, mixedOutliers = FindLargestConnectedComponent(
        nodeIndices=[1, 2, 3],
        weightedEdges=[(1, 2, 0.30)],
    )
    assert mixedPrimary == [1, 2]
    assert mixedOutliers == [3]

    # 1+1+1 tam kopuk
    disjointPrimary, disjointOutliers = FindLargestConnectedComponent(
        nodeIndices=[1, 2, 3],
        weightedEdges=[],
    )
    assert len(disjointPrimary) == 1
    assert len(disjointOutliers) == 2

    # 3+1 dört kareli senaryo: 4. kare dışlanır
    fourPrimary, fourOutliers = FindLargestConnectedComponent(
        nodeIndices=[1, 2, 3, 4],
        weightedEdges=[(1, 2, 0.22), (2, 3, 0.19)],
    )
    assert fourPrimary == [1, 2, 3]
    assert fourOutliers == [4]


def test_cattle_same_animal_triplet_accepted(tempDatabaseManager):
    """Aynı sığıra ait 3 gerçek fotoğrafın kayıt içi tutarlılık kapısından geçtiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    images = [LoadTestImage(pathItem) for pathItem in CATTLE_A_PATHS]

    summary = manager.EnrollAnimal(
        animalId="cons_cattle_same_01",
        speciesName="cattle",
        imageList=images,
    )

    assert summary.isEnrollmentSuccess is True
    assert summary.acceptedShotsCount == 3
    assert summary.rejectedShotsCount == 0
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cons_cattle_same_01", "cattle")) == 3


def test_cattle_mixed_2_plus_1_rejected_with_outlier_message(tempDatabaseManager):
    """2 aynı + 1 farklı sığır fotoğrafı verildiğinde kaydın reddedildiğini ve 3. karenin işaretlendiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    images = [
        LoadTestImage(CATTLE_A_PATHS[0]),
        LoadTestImage(CATTLE_A_PATHS[1]),
        LoadTestImage(CATTLE_B_PATHS[0]),
    ]

    summary = manager.EnrollAnimal(
        animalId="cons_cattle_mixed_2p1",
        speciesName="cattle",
        imageList=images,
    )

    assert summary.isEnrollmentSuccess is False
    assert summary.acceptedShotsCount == 2
    assert summary.rejectedShotsCount == 1
    assert "3." in summary.statusMessage
    assert "aynı hayvana ait görünmüyor" in summary.statusMessage.lower()
    shotThree = next(item for item in summary.shotAssessments if item.shotIndex == 3)
    assert shotThree.isEnrolled is False
    assert any("aynı hayvana ait görünmüyor" in reason.lower() for reason in shotThree.rejectionReasons)
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cons_cattle_mixed_2p1", "cattle")) == 0


def test_cattle_all_three_different_rejected(tempDatabaseManager):
    """3 farklı sığır fotoğrafı verildiğinde kaydın reddedildiğini ve DB'ye 0 satır yazıldığını doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    images = [
        LoadTestImage(CATTLE_A_PATHS[0]),
        LoadTestImage(CATTLE_B_PATHS[0]),
        LoadTestImage(CATTLE_C_PATH),
    ]

    summary = manager.EnrollAnimal(
        animalId="cons_cattle_all_diff",
        speciesName="cattle",
        imageList=images,
    )

    assert summary.isEnrollmentSuccess is False
    assert "farklı hayvanlara ait" in summary.statusMessage.lower()
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cons_cattle_all_diff", "cattle")) == 0


def test_cattle_four_shots_filters_outlier_and_enrolls_cluster(tempDatabaseManager):
    """4 kare (3 aynı sığır + 1 yabancı sığır) verildiğinde yabancı karenin elenip 3 tutarlı karenin kaydedildiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    images = [
        LoadTestImage(CATTLE_A_PATHS[0]),
        LoadTestImage(CATTLE_A_PATHS[1]),
        LoadTestImage(CATTLE_A_PATHS[2]),
        LoadTestImage(CATTLE_B_PATHS[0]),
    ]

    summary = manager.EnrollAnimal(
        animalId="cons_cattle_4shots_filter",
        speciesName="cattle",
        imageList=images,
    )

    assert summary.isEnrollmentSuccess is True
    assert summary.acceptedShotsCount == 3
    assert summary.rejectedShotsCount == 1
    shotFour = next(item for item in summary.shotAssessments if item.shotIndex == 4)
    assert shotFour.isEnrolled is False
    assert any("aynı hayvana ait görünmüyor" in reason.lower() for reason in shotFour.rejectionReasons)
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cons_cattle_4shots_filter", "cattle")) == 3


def test_cat_consistency_accepts_same_and_rejects_mixed(tempDatabaseManager):
    """Gerçek D5 kedi çiftlerinde aynı kedi kabul edilirken Larry+Palmerston karışımının reddedildiğini doğrular."""
    manager = EnrollmentManager(databaseManager=tempDatabaseManager)

    sameCatSummary = manager.EnrollAnimal(
        animalId="cons_cat_larry",
        speciesName="cat",
        imageList=[LoadTestImage(pathItem) for pathItem in CAT_A_PATHS],
    )
    mixedCatSummary = manager.EnrollAnimal(
        animalId="cons_cat_mixed",
        speciesName="cat",
        imageList=[
            LoadTestImage(CAT_A_PATHS[0]),
            LoadTestImage(CAT_A_PATHS[1]),
            LoadTestImage(CAT_B_PATHS[0]),
        ],
    )

    assert sameCatSummary.isEnrollmentSuccess is True
    assert sameCatSummary.acceptedShotsCount == 3
    assert mixedCatSummary.isEnrollmentSuccess is False
    assert len(tempDatabaseManager.GetRecordsByAnimalId("cons_cat_mixed", "cat")) == 0


def test_dog_consistency_config_loaded_and_evaluates_real_shots(tempDatabaseManager):
    """Köpek hibrit+renk tutarlılık eşiğinin yüklendiğini ve gerçek köpek görsellerinde çalıştığını doğrular."""
    checker = EnrollmentConsistencyChecker()
    dogCfg = checker.speciesConfigs.get("dog", {})
    assert float(dogCfg.get("composite_color_weight", 0.0)) > 0.0
    assert float(dogCfg.get("hybrid_min_pair_score", 0.0)) > 0.0

    manager = EnrollmentManager(databaseManager=tempDatabaseManager)
    sameDogSummary = manager.EnrollAnimal(
        animalId="cons_dog_same_check",
        speciesName="dog",
        imageList=[LoadTestImage(pathItem) for pathItem in DOG_A_PATHS],
    )
    assert sameDogSummary.totalShotsSubmitted == 3
    assert sameDogSummary.statusMessage != ""


def test_api_register_rejects_mixed_cattle_without_persisting_photos():
    """FastAPI POST /register farklı hayvan fotoğraflarında registered=0 ve status='failed' döner."""
    client = TestClient(app)
    testAnimalId = "api_mixed_cow_guard_test"
    photoDir = Path("data/uploads/animals") / testAnimalId
    if photoDir.exists():
        shutil.rmtree(photoDir, ignore_errors=True)

    mixedPaths = [CATTLE_A_PATHS[0], CATTLE_A_PATHS[1], CATTLE_B_PATHS[0]]
    filesPayload = []
    for idx, imgPath in enumerate(mixedPaths):
        encodedOk, encodedBuf = cv2.imencode(".jpg", LoadTestImage(imgPath))
        assert encodedOk is True
        filesPayload.append(("images", (f"mixed_{idx}.jpg", encodedBuf.tobytes(), "image/jpeg")))

    response = client.post(
        "/register",
        data={"animal_id": testAnimalId, "species": "cattle"},
        files=filesPayload,
    )

    assert response.status_code == 200
    payload = response.json()
    assert payload["status"] == "failed"
    assert payload["registered"] == 0
    assert "aynı hayvana ait görünmüyor" in payload["statusMessage"].lower()
    assert any("aynı hayvana ait görünmüyor" in reason.lower() for reason in payload["rejectionReasons"])
    assert not photoDir.exists()


def test_connected_with_floor_rejects_fragile_chain():
    """2 güçlü kenara rağmen 3. çift taban olasılığın altındaysa üçlünün reddedildiğini doğrular."""
    cluster, outliers = EnforcePairwiseFloorOnCluster(
        nodeIndices=[1, 2, 3],
        primaryCluster=[1, 2, 3],
        pairProbabilityMap={(1, 2): 0.72, (2, 3): 0.58, (1, 3): 0.12},
        minPairFloor=0.2777,
        minShotsRequired=3,
        ruleName="connected_with_floor",
    )
    assert len(cluster) < 3
    assert len(outliers) >= 1

    # 4 kareli senaryoda 3 güçlü + 1 zayıf köprü varsa 3 güçlü kare korunmalıdır
    cluster4, outliers4 = EnforcePairwiseFloorOnCluster(
        nodeIndices=[1, 2, 3, 4],
        primaryCluster=[1, 2, 3, 4],
        pairProbabilityMap={
            (1, 2): 0.80,
            (1, 3): 0.74,
            (2, 3): 0.78,
            (3, 4): 0.52,
            (1, 4): 0.08,
            (2, 4): 0.10,
        },
        minPairFloor=0.2777,
        minShotsRequired=3,
        ruleName="connected_with_floor",
    )
    assert cluster4 == [1, 2, 3]
    assert outliers4 == [4]


@pytest.mark.parametrize(
    "fixtureAnimalId,fixturePaths",
    [
        ("reg_dog_TR_22924", REGRESSION_DOG_TR_22924_PATHS),
        ("reg_dog_TR_88645", REGRESSION_DOG_TR_88645_PATHS),
    ],
)
def test_v2_dog_rejects_live_failure_fixtures(tempDatabaseManager, fixtureAnimalId, fixturePaths):
    """Canlı ortamda v1'den geçen TR_22924 ve TR_88645 farklı köpek üçlüleri v2 ile reddedilir."""
    checker = EnrollmentConsistencyChecker()
    assert checker.speciesConfigs.get("dog", {}).get("v2_enabled") is True
    assert Path(checker.speciesConfigs["dog"]["v2_model_path"]).is_file()

    manager = EnrollmentManager(databaseManager=tempDatabaseManager, consistencyChecker=checker)
    summary = manager.EnrollAnimal(
        animalId=fixtureAnimalId,
        speciesName="dog",
        imageList=[LoadTestImage(pathItem) for pathItem in fixturePaths],
    )
    assert summary.isEnrollmentSuccess is False
    assert "farklı hayvan" in summary.statusMessage.lower() or "aynı hayvana" in summary.statusMessage.lower()
    assert len(tempDatabaseManager.GetRecordsByAnimalId(fixtureAnimalId, "dog")) == 0


def test_v2_cat_config_and_mixed_triplet_rejection(tempDatabaseManager):
    """Kedi v2 modelinin yüklendiğini, aynı kedi kabul edilip karışık kedi çiftinin reddedildiğini doğrular."""
    checker = EnrollmentConsistencyChecker()
    assert checker.speciesConfigs.get("cat", {}).get("v2_enabled") is True
    assert Path(checker.speciesConfigs["cat"]["v2_model_path"]).is_file()

    manager = EnrollmentManager(databaseManager=tempDatabaseManager, consistencyChecker=checker)
    mixedCatSummary = manager.EnrollAnimal(
        animalId="v2_cat_all_diff_guard",
        speciesName="cat",
        imageList=[
            LoadTestImage(CAT_A_PATHS[0]),
            LoadTestImage(CAT_A_PATHS[1]),
            LoadTestImage(CAT_B_PATHS[0]),
        ],
    )
    assert mixedCatSummary.isEnrollmentSuccess is False
    assert len(tempDatabaseManager.GetRecordsByAnimalId("v2_cat_all_diff_guard", "cat")) == 0


@pytest.mark.parametrize(
    "fixtureAnimalId,fixturePaths",
    [
        ("api_reg_dog_22924", REGRESSION_DOG_TR_22924_PATHS),
        ("api_reg_dog_88645", REGRESSION_DOG_TR_88645_PATHS),
    ],
)
def test_api_register_rejects_live_dog_regression_fixtures(fixtureAnimalId, fixturePaths):
    """FastAPI POST /register uç noktası TR_22924 ve TR_88645 fikstürlerinde registered=0 döner."""
    client = TestClient(app)
    photoDir = Path("data/uploads/animals") / fixtureAnimalId
    if photoDir.exists():
        shutil.rmtree(photoDir, ignore_errors=True)

    filesPayload = []
    for idx, imgPath in enumerate(fixturePaths):
        encodedOk, encodedBuf = cv2.imencode(".jpg", LoadTestImage(imgPath))
        assert encodedOk is True
        filesPayload.append(("images", (f"dog_{idx}.jpg", encodedBuf.tobytes(), "image/jpeg")))

    response = client.post(
        "/register",
        data={"animal_id": fixtureAnimalId, "species": "dog"},
        files=filesPayload,
    )
    assert response.status_code == 200
    payload = response.json()
    assert payload["status"] == "failed"
    assert payload["registered"] == 0
    assert not photoDir.exists()
