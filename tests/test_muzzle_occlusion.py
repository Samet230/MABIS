"""ZooID (MABIS) - Büyükbaş Burun Kirliliği (Saman / Çamur) Tespit Birim ve API Testleri."""

from pathlib import Path
import cv2
from fastapi.testclient import TestClient
import numpy as np

from api.main import app
from src.features.occlusion_features import ExtractOcclusionFeatureVector
from src.quality.gate import QualityGate
from src.quality.muzzle_occlusion import CattleMuzzleOcclusionDetector

REAL_CLEAN_CATTLE_PATH = Path(
    "results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_1.jpg"
)
REAL_DOG_PATH = Path("results/phone_test_animals")


def _LoadRealCleanCattle() -> np.ndarray:
    """Gerçek temiz sığır burun görüntüsünü yükler."""
    assert REAL_CLEAN_CATTLE_PATH.is_file()
    decoded = cv2.imdecode(
        np.fromfile(str(REAL_CLEAN_CATTLE_PATH), dtype=np.uint8), cv2.IMREAD_COLOR
    )
    assert decoded is not None
    return decoded


def _OverlaySyntheticStraw(baseBgr: np.ndarray, lineCount: int = 28) -> np.ndarray:
    """Görüntünün burun merkezine yoğun sarı/altın saman sapı çizgileri ekler."""
    dirty = baseBgr.copy()
    heightPx, widthPx = dirty.shape[:2]
    rng = np.random.default_rng(7)
    for _ in range(lineCount):
        x1 = int(rng.integers(int(widthPx * 0.12), int(widthPx * 0.88)))
        y1 = int(rng.integers(int(heightPx * 0.18), int(heightPx * 0.82)))
        angleRad = float(rng.uniform(-0.85, 0.85))
        lengthPx = int(rng.integers(int(min(widthPx, heightPx) * 0.30), int(min(widthPx, heightPx) * 0.68)))
        x2 = int(np.clip(x1 + np.cos(angleRad) * lengthPx, 0, widthPx - 1))
        y2 = int(np.clip(y1 + np.sin(angleRad) * lengthPx, 0, heightPx - 1))
        # BGR altın-sarı saman tonu (H ~ 22-26, yüksek S ve V)
        colorBgr = (
            int(rng.integers(45, 85)),
            int(rng.integers(175, 220)),
            int(rng.integers(205, 245)),
        )
        thickness = int(rng.integers(max(3, min(widthPx, heightPx) // 65), max(6, min(widthPx, heightPx) // 32)))
        cv2.line(dirty, (x1, y1), (x2, y2), colorBgr, thickness=thickness, lineType=cv2.LINE_AA)
    return dirty


def _OverlaySyntheticMud(baseBgr: np.ndarray) -> np.ndarray:
    """Görüntünün burun merkezine yoğun kahverengi çamur yamaları uygular."""
    muddy = baseBgr.copy()
    heightPx, widthPx = muddy.shape[:2]
    centerX = widthPx // 2
    centerY = heightPx // 2
    # OpenCV BGR koyu toprak/çamur rengi (düşük L*, hafif kırmızı-sarı a*/b*)
    mudColorBgr = (35, 55, 82)
    cv2.ellipse(
        muddy,
        (centerX, centerY),
        (int(widthPx * 0.36), int(heightPx * 0.29)),
        angle=8,
        startAngle=0,
        endAngle=360,
        color=mudColorBgr,
        thickness=-1,
    )
    # Çok hafif gerçekçi doku gürültüsü (sentetik bypass tetiklenmesin)
    rng = np.random.default_rng(13)
    noise = rng.integers(-6, 7, size=muddy.shape, dtype=np.int16)
    muddy = np.clip(muddy.astype(np.int16) + noise, 0, 255).astype(np.uint8)
    return muddy


def test_clean_cattle_muzzle_passes_occlusion_gate():
    """Gerçek temiz sığır burun görüntüsü kirlilik kapısından geçmelidir."""
    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)
    cleanImg = _LoadRealCleanCattle()
    result = detector.AssessOcclusion(cleanImg)
    assert result.isClean is True
    assert result.mode == "heuristic_v1"
    assert result.rejectionReason is None


def test_straw_covered_cattle_muzzle_is_rejected():
    """Saman saplarıyla kaplı sığır burun görüntüsü reddedilmelidir."""
    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)
    strawImg = _OverlaySyntheticStraw(_LoadRealCleanCattle(), lineCount=34)
    result = detector.AssessOcclusion(strawImg)
    assert result.isClean is False
    assert result.rejectionReason is not None
    assert "saman" in result.rejectionReason.lower() or "yem" in result.rejectionReason.lower()


def test_mud_covered_cattle_muzzle_is_rejected():
    """Yoğun çamur yamalı sığır burun görüntüsü reddedilmelidir."""
    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)
    mudImg = _OverlaySyntheticMud(_LoadRealCleanCattle())
    result = detector.AssessOcclusion(mudImg)
    assert result.isClean is False
    assert result.rejectionReason is not None
    assert "çamur" in result.rejectionReason.lower() or "leke" in result.rejectionReason.lower()


def test_occlusion_gate_skips_non_cattle_species():
    """Büyükbaş kirlilik kapısı köpek/kedi modlarında tetiklenmemelidir."""
    gate = QualityGate(enableSpeciesValidation=False, enableOcclusionCheck=True)
    strawImg = _OverlaySyntheticStraw(_LoadRealCleanCattle(), lineCount=34)
    dogResult = gate.AssessQuality(strawImg, speciesName="dog")
    assert dogResult.occlusionMetrics is None

    cattleResult = gate.AssessQuality(strawImg, speciesName="cattle")
    assert cattleResult.isPassed is False
    assert cattleResult.occlusionMetrics is not None
    assert cattleResult.occlusionMetrics["isClean"] is False


def test_quality_api_rejects_straw_covered_cattle():
    """POST /quality uç noktası saman kaplı sığır görüntüsünde ok=false döndürmelidir."""
    strawImg = _OverlaySyntheticStraw(_LoadRealCleanCattle(), lineCount=34)
    ok, encoded = cv2.imencode(".jpg", strawImg, [cv2.IMWRITE_JPEG_QUALITY, 92])
    assert ok
    client = TestClient(app)
    response = client.post(
        "/quality",
        data={"species": "cattle"},
        files={"image": ("straw_cow.jpg", encoded.tobytes(), "image/jpeg")},
    )
    assert response.status_code == 200
    payload = response.json()
    assert payload["ok"] is False
    assert len(payload["reasons"]) >= 1


def test_occlusion_feature_vector_shape_and_finite():
    """Aşama 2 öznitelik çıkarıcısı sabit boyutlu sonlu float32 vektör üretmelidir."""
    cleanImg = _LoadRealCleanCattle()
    vec = ExtractOcclusionFeatureVector(cleanImg)
    assert vec.ndim == 1
    assert vec.dtype == np.float32
    assert vec.shape[0] > 100
    assert np.all(np.isfinite(vec))
