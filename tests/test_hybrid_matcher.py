"""Klasik hibrit eslestirici (ORB + SIFT + RANSAC) ve kompakt SIFT paketleme birim testleri."""

from pathlib import Path
import cv2
import numpy as np

from src.database.db_manager import DatabaseManager
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.features.hybrid_extractor import (
    HYBRID_KEY_ORB_ROI,
    HYBRID_KEY_SIFT_FULL,
    HYBRID_KEY_SIFT_ROI,
    ExtractHybridFeatureBundle,
    PackCompactSift,
    UnpackCompactSift,
)
from src.matching.matcher import UNKNOWN_ANIMAL_LABEL, MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.segmentation.router import SegmentationRouter


def test_compact_sift_pack_unpack_roundtrip():
    """SIFT kompakt uint8+zlib paketlemesinin koordinat ve tanimlayicilari dogru cozdugunu dogrular."""
    rng = np.random.default_rng(7)
    coords = rng.uniform(0.0, 300.0, size=(120, 2)).astype(np.float32)
    descriptors = rng.integers(0, 256, size=(120, 128)).astype(np.float32)
    packedSift = np.hstack([coords, descriptors]).astype(np.float32)

    blobBytes, shapeJson, dtypeTag = PackCompactSift(packedSift)
    assert dtypeTag == "sift_u8_zlib"
    assert len(blobBytes) < packedSift.nbytes

    import json
    restored = UnpackCompactSift(blobBytes, json.loads(shapeJson), dtypeTag)
    assert restored.shape == packedSift.shape
    assert np.allclose(restored[:, :2], coords, atol=1e-6)
    assert np.allclose(restored[:, 2:], descriptors, atol=1e-6)


def test_hybrid_db_storage_matching_and_legacy_fallback(tmp_path: Path):
    """Hibrit kayit, onbellek, karma (hibrit+ORB) galeri eslesmesi ve silme temizligi dogrulanir."""
    dbPath = tmp_path / "hybrid_test.db"
    dbManager = DatabaseManager(databasePath=dbPath)
    matcher = MatchingEngine(databaseManager=dbManager)
    segRouter = SegmentationRouter()
    preprocessor = ImagePreprocessor.FromConfigFile()
    extractor = UnifiedFeatureExtractor()

    samplePath = Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_1.jpg")
    otherPath = Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_1.jpg")
    imgA = cv2.imdecode(np.fromfile(str(samplePath), dtype=np.uint8), cv2.IMREAD_COLOR)
    imgB = cv2.imdecode(np.fromfile(str(otherPath), dtype=np.uint8), cv2.IMREAD_COLOR)

    roiA, _, _ = segRouter.SegmentRoiWithStatus(imgA, "cattle")
    procA = preprocessor.ProcessImage(roiA)
    bundleA = ExtractHybridFeatureBundle(imgA, procA, preprocessor, extractor)

    roiB, _, _ = segRouter.SegmentRoiWithStatus(imgB, "cattle")
    procB = preprocessor.ProcessImage(roiB)
    bundleB = ExtractHybridFeatureBundle(imgB, procB, preprocessor, extractor)

    # A hibrit kaydedilir, B eski usul yalnizca ORB olarak kaydedilir
    dbManager.RegisterAnimal(
        animalId="HYB-COW-A",
        speciesName="cattle",
        featureVector=bundleA[HYBRID_KEY_ORB_ROI],
        metadataDict={"source": "unit_test"},
        auxFeatures={
            HYBRID_KEY_SIFT_ROI: bundleA[HYBRID_KEY_SIFT_ROI],
            HYBRID_KEY_SIFT_FULL: bundleA[HYBRID_KEY_SIFT_FULL],
        },
    )
    dbManager.RegisterAnimal(
        animalId="LEGACY-COW-B",
        speciesName="cattle",
        featureVector=bundleB[HYBRID_KEY_ORB_ROI],
        metadataDict={"source": "legacy_orb"},
    )

    loadedHybrid = dbManager.GetHybridRecordsBySpecies("cattle")
    assert len(loadedHybrid) == 2

    topRes = matcher.IdentifyHybrid(bundleA, "cattle", topK=1, minConfidenceThreshold=0.50)
    assert topRes[0][0] == "HYB-COW-A"
    assert topRes[0][1] > 0.90

    legacyRes = matcher.IdentifyHybrid(bundleB, "cattle", topK=1, minConfidenceThreshold=0.50)
    assert legacyRes[0][0] == "LEGACY-COW-B"
    assert legacyRes[0][1] > 0.90

    # Yuksek esikle acik-kume ret
    rejectedRes = matcher.IdentifyHybrid(bundleA, "cattle", topK=1, minConfidenceThreshold=1.5)
    assert rejectedRes[0][0] == UNKNOWN_ANIMAL_LABEL

    # 1:1 Hibrit dogrulama
    sameOk, sameScore = matcher.VerifyHybrid(bundleA, "HYB-COW-A", "cattle", verificationThreshold=0.50)
    diffOk, _ = matcher.VerifyHybrid(bundleA, "LEGACY-COW-B", "cattle", verificationThreshold=0.50)
    assert sameOk is True and sameScore > 0.90
    assert diffOk is False

    # Silme islemi yardimci tabloyu da temizlemelidir
    assert dbManager.DeleteAnimal("HYB-COW-A", speciesName="cattle") == 1
    conn = dbManager.GetConnection()
    try:
        remainingAux = conn.execute("SELECT COUNT(*) FROM animal_aux_features;").fetchone()[0]
        assert remainingAux == 0
    finally:
        conn.close()
