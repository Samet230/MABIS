import cv2
import numpy as np
import pytest

from src.preprocessing.quality_gate import QualityGate, check_quality


def test_quality_gate_sharp_image_passes():
    """Yeterli kontrasta ve keskinliğe sahip sentetik görüntünün kalite kapısından geçmesi beklenir."""
    syntheticSharpImage = np.random.randint(50, 200, (300, 300, 3), dtype=np.uint8)
    # Belirgin çizgiler ve köşeler ekle
    cv2.rectangle(syntheticSharpImage, (50, 50), (250, 250), (0, 0, 0), thickness=5)
    cv2.circle(syntheticSharpImage, (150, 150), 40, (255, 255, 255), thickness=-1)

    gateInstance = QualityGate(blurThreshold=50.0)
    result = gateInstance.AssessQuality(syntheticSharpImage)

    assert result.isPassed is True
    assert len(result.rejectionReasons) == 0
    assert result.blurScore > 50.0
    assert 40.0 <= result.meanBrightness <= 225.0


def test_quality_gate_blurred_image_rejection():
    """Ağır bulanıklaştırılmış bir görüntünün bulanıklık sebebiyle reddedilmesi doğrulanır."""
    baseImage = np.random.randint(60, 180, (250, 250, 3), dtype=np.uint8)
    blurredImage = cv2.GaussianBlur(baseImage, (25, 25), 10.0)

    gateInstance = QualityGate(blurThreshold=100.0)
    result = gateInstance.AssessQuality(blurredImage)

    assert result.isPassed is False
    assert any("bulanık" in reason.lower() for reason in result.rejectionReasons)


def test_quality_gate_dark_and_bright_rejection():
    """Aşırı karanlık ve aşırı parlak patlamış görüntülerin elenmesi doğrulanır."""
    darkImage = np.full((200, 200, 3), 15, dtype=np.uint8)
    brightImage = np.full((200, 200, 3), 245, dtype=np.uint8)

    gateInstance = QualityGate()

    darkResult = gateInstance.AssessQuality(darkImage)
    assert darkResult.isPassed is False
    assert any("karanlık" in reason.lower() for reason in darkResult.rejectionReasons)

    brightResult = gateInstance.AssessQuality(brightImage)
    assert brightResult.isPassed is False
    assert any("parlak" in reason.lower() for reason in brightResult.rejectionReasons)


def test_quality_gate_resolution_and_aspect_ratio():
    """Düşük çözünürlüklü veya aşırı basık en/boy oranına sahip görüntülerin elenmesi doğrulanır."""
    lowResImage = np.ones((80, 80, 3), dtype=np.uint8) * 128
    gateInstance = QualityGate(minDimensions=(120, 120), maxAspectRatio=3.0)
    lowResResult = gateInstance.AssessQuality(lowResImage)
    assert lowResResult.isPassed is False
    assert any("çözünürlük" in reason.lower() for reason in lowResResult.rejectionReasons)

    distortedImage = np.ones((400, 100, 3), dtype=np.uint8) * 128
    distortedResult = gateInstance.AssessQuality(distortedImage)
    assert distortedResult.isPassed is False
    assert any("en/boy" in reason.lower() for reason in distortedResult.rejectionReasons)


def test_check_quality_contract_function():
    """check_quality sözleşme fonksiyonunun doğru tipleri döndürmesi doğrulanır."""
    sampleImage = np.ones((200, 200, 3), dtype=np.uint8) * 100
    isPassed, reasonText, metricsDict = check_quality(sampleImage)
    assert isinstance(isPassed, bool)
    assert isinstance(reasonText, str)
    assert "blur_score" in metricsDict
    assert "mean_brightness" in metricsDict


def test_quality_gate_rejects_real_dog_in_cattle_mode():
    """QualityGate giriş kapısının büyükbaş modunda gerçek köpek burnunu reddettiğini doğrular."""
    import json
    from pathlib import Path

    splitFile = Path("data/splits/species_classifier_split_seed_42.json")
    if not splitFile.is_file():
        pytest.skip("Tür sınıflandırıcı split dosyası bulunamadı.")

    splitPayload = json.loads(splitFile.read_text(encoding="utf-8"))
    dogPath = Path(splitPayload["test"]["dog"][0]["imagePath"])
    cattlePath = Path(splitPayload["test"]["cattle"][0]["imagePath"])
    if not dogPath.is_file() or not cattlePath.is_file():
        pytest.skip("Test görüntüleri diskte bulunamadı.")

    dogImg = cv2.imdecode(np.fromfile(str(dogPath), dtype=np.uint8), cv2.IMREAD_COLOR)
    cattleImg = cv2.imdecode(np.fromfile(str(cattlePath), dtype=np.uint8), cv2.IMREAD_COLOR)

    gateInstance = QualityGate()
    dogAsCattleResult = gateInstance.AssessQuality(dogImg, speciesName="cattle")
    assert dogAsCattleResult.isPassed is False
    assert any("köpek" in reason.lower() for reason in dogAsCattleResult.rejectionReasons)

    cattleAsDogResult = gateInstance.AssessQuality(cattleImg, speciesName="dog")
    assert cattleAsDogResult.isPassed is False
    assert any("büyükbaş" in reason.lower() for reason in cattleAsDogResult.rejectionReasons)

    catItems = splitPayload["test"].get("cat", [])
    if catItems:
        gateNoSpecies = QualityGate(enableSpeciesValidation=False)
        selectedCatImg = None
        for catItem in catItems[:25]:
            catPath = Path(catItem["imagePath"])
            if not catPath.is_file():
                continue
            candidateCatImg = cv2.imdecode(np.fromfile(str(catPath), dtype=np.uint8), cv2.IMREAD_COLOR)
            if candidateCatImg is None:
                continue
            if (
                gateNoSpecies.AssessQuality(candidateCatImg, speciesName="cat").isPassed
                and gateNoSpecies.AssessQuality(candidateCatImg, speciesName="dog").isPassed
                and gateNoSpecies.AssessQuality(candidateCatImg, speciesName="cattle").isPassed
            ):
                selectedCatImg = candidateCatImg
                break
        assert selectedCatImg is not None, "Ön kalite kapısını geçen D5 test kedisi bulunamadı."
        catAsCatResult = gateInstance.AssessQuality(selectedCatImg, speciesName="cat")
        assert catAsCatResult.isPassed is True
        catAsDogResult = gateInstance.AssessQuality(selectedCatImg, speciesName="dog")
        assert catAsDogResult.isPassed is False
        assert any("kedi" in reason.lower() for reason in catAsDogResult.rejectionReasons)
        catAsCattleResult = gateInstance.AssessQuality(selectedCatImg, speciesName="cattle")
        assert catAsCattleResult.isPassed is False
        assert any("kedi" in reason.lower() for reason in catAsCattleResult.rejectionReasons)


def test_quality_gate_rejects_inanimate_object_without_false_cattle_claim():
    """Köpek veya kedi modunda cansız nesne çekildiğinde büyükbaş burnu iddia edilmeden reddedilir."""
    mugImage = np.full((360, 480, 3), 165, dtype=np.uint8)
    cv2.rectangle(mugImage, (160, 100), (320, 290), (40, 90, 190), -1)
    cv2.ellipse(mugImage, (240, 100), (80, 20), 0, 0, 360, (25, 55, 130), -1)
    rng = np.random.default_rng(29)
    noisyMug = np.clip(
        mugImage.astype(np.int16) + rng.integers(-6, 7, size=mugImage.shape),
        0,
        255,
    ).astype(np.uint8)

    gateInstance = QualityGate()
    dogModeResult = gateInstance.AssessQuality(noisyMug, speciesName="dog")
    assert dogModeResult.isPassed is False
    joinedDogReasons = " ".join(dogModeResult.rejectionReasons).lower()
    assert "büyükbaş" not in joinedDogReasons
    assert "sığır" not in joinedDogReasons

    catModeResult = gateInstance.AssessQuality(noisyMug, speciesName="cat")
    assert catModeResult.isPassed is False
    joinedCatReasons = " ".join(catModeResult.rejectionReasons).lower()
    assert "büyükbaş" not in joinedCatReasons
    assert "köpek" not in joinedCatReasons
