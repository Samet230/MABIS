import cv2
import numpy as np
import pytest

from src.preprocessing.species_validator import SpeciesValidator


@pytest.fixture
def speciesValidatorInstance():
    """SpeciesValidator fixture'ı."""
    return SpeciesValidator()


def CreateSyntheticCattleMuzzle() -> np.ndarray:
    """Yatay iki belirgin delik barındıran sığır burun desenini simüle eder."""
    img = np.ones((300, 400, 3), dtype=np.uint8) * 140
    # İki yatay simetrik koyu burun deliği ekle
    cv2.ellipse(img, (120, 180), (35, 20), 0, 0, 360, (20, 20, 20), thickness=-1)
    cv2.ellipse(img, (280, 180), (35, 20), 0, 0, 360, (20, 20, 20), thickness=-1)
    # Mikro-oluk dokusu
    noise = np.random.randint(-15, 15, (300, 400, 3), dtype=np.int16)
    noisyImg = np.clip(img.astype(np.int16) + noise, 0, 255).astype(np.uint8)
    return noisyImg


def CreateSyntheticDogNose() -> np.ndarray:
    """Merkezi kalp/üçgen şekilli tek burun pedi barındıran köpek burnunu simüle eder."""
    img = np.ones((300, 300, 3), dtype=np.uint8) * 180
    # Merkezde tek koyu burun pedi
    trianglePoints = np.array([[150, 90], [90, 180], [210, 180]], np.int32)
    cv2.fillPoly(img, [trianglePoints], (25, 25, 25))
    cv2.circle(img, (120, 160), 12, (10, 10, 10), -1)
    cv2.circle(img, (180, 160), 12, (10, 10, 10), -1)
    return img


def test_cattle_muzzle_anatomy_detection(speciesValidatorInstance):
    """Sığır burnundaki yatay çift delik anatomisinin tespit edilmesi test edilir."""
    cattleImage = CreateSyntheticCattleMuzzle()
    anatomy = speciesValidatorInstance.AnalyzeMuzzleAnatomy(cattleImage)
    assert anatomy["hasDualHorizontalNostrils"] is True
    assert anatomy["nostrilSeparationDistance"] > 0.25


def test_dog_muzzle_anatomy_detection(speciesValidatorInstance):
    """Köpek burnundaki merkezi burun pedi anatomisinin tespit edilmesi test edilir."""
    dogImage = CreateSyntheticDogNose()
    anatomy = speciesValidatorInstance.AnalyzeMuzzleAnatomy(dogImage)
    assert anatomy["hasDualHorizontalNostrils"] is False
    assert anatomy["isDogNosePadCandidate"] is True


def test_cross_species_rejection_cattle_in_dog_category(speciesValidatorInstance):
    """Köpek kategorisinde büyükbaş sığır burnu yüklendiğinde reddedilmesi test edilir."""
    cattleImage = CreateSyntheticCattleMuzzle()
    isValid, message, detectedSpecies = speciesValidatorInstance.ValidateCategory(
        imageMatrix=cattleImage,
        selectedCategory="stray",
        selectedSubType="dog",
    )
    assert isValid is False
    assert detectedSpecies == "cattle"
    assert "büyükbaş" in message.lower()


def test_cross_species_rejection_dog_in_cattle_category(speciesValidatorInstance):
    """Büyükbaş kategorisinde köpek burnu yüklendiğinde reddedilmesi test edilir."""
    dogImage = CreateSyntheticDogNose()
    isValid, message, detectedSpecies = speciesValidatorInstance.ValidateCategory(
        imageMatrix=dogImage,
        selectedCategory="cattle",
    )
    assert isValid is False
    assert detectedSpecies == "dog"
    assert "köpek" in message.lower()


def test_matching_category_passes(speciesValidatorInstance):
    """Büyükbaş kategorisinde doğru büyükbaş burnu yüklendiğinde onaylanması test edilir."""
    cattleImage = CreateSyntheticCattleMuzzle()
    isValid, message, detectedSpecies = speciesValidatorInstance.ValidateCategory(
        imageMatrix=cattleImage,
        selectedCategory="cattle",
    )
    assert isValid is True
    assert detectedSpecies == "cattle"


def test_cross_species_rejection_cattle_in_cat_category(speciesValidatorInstance):
    """Kedi kategorisinde büyükbaş sığır burnu yüklendiğinde reddedilmesi test edilir."""
    cattleImage = CreateSyntheticCattleMuzzle()
    isValid, message, detectedSpecies = speciesValidatorInstance.ValidateCategory(
        imageMatrix=cattleImage,
        selectedCategory="stray",
        selectedSubType="cat",
    )
    assert isValid is False
    assert detectedSpecies == "cattle"
    assert "büyükbaş" in message.lower()


def test_cross_species_rejection_dog_in_cat_category(speciesValidatorInstance):
    """Kedi kategorisinde köpek burnu yüklendiğinde reddedilmesi test edilir."""
    dogImage = CreateSyntheticDogNose()
    isValid, message, detectedSpecies = speciesValidatorInstance.ValidateCategory(
        imageMatrix=dogImage,
        selectedCategory="stray",
        selectedSubType="cat",
    )
    assert isValid is False
    assert detectedSpecies == "dog"
    assert "köpek" in message.lower()


def test_real_test_split_cattle_dog_cat_isolation(speciesValidatorInstance):
    """Eğitim dışı gerçek test kümesinden sığır, köpek ve D5 kedi görsellerinin çapraz reddi doğrulanır."""
    import json
    from pathlib import Path

    splitFile = Path("data/splits/species_classifier_split_seed_42.json")
    if not splitFile.is_file():
        pytest.skip("Tür sınıflandırıcı split dosyası bulunamadı.")

    splitPayload = json.loads(splitFile.read_text(encoding="utf-8"))
    testCattleItems = splitPayload["test"]["cattle"][:3]
    testDogItems = splitPayload["test"]["dog"][:3]
    testCatItems = splitPayload["test"].get("cat", [])[:3]

    for item in testCattleItems:
        imgPath = Path(item["imagePath"])
        if not imgPath.is_file():
            continue
        rawBytes = np.fromfile(str(imgPath), dtype=np.uint8)
        cattleImg = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
        assert cattleImg is not None

        okCattle, _, detCattle = speciesValidatorInstance.ValidateCategory(cattleImg, "cattle")
        okInDog, msgInDog, detInDog = speciesValidatorInstance.ValidateCategory(cattleImg, "stray", "dog")
        okInCat, msgInCat, detInCat = speciesValidatorInstance.ValidateCategory(cattleImg, "stray", "cat")
        assert okCattle is True
        assert detCattle == "cattle"
        assert okInDog is False
        assert detInDog == "cattle"
        assert "büyükbaş" in msgInDog.lower()
        assert okInCat is False
        assert detInCat == "cattle"
        assert "büyükbaş" in msgInCat.lower()

    for item in testDogItems:
        imgPath = Path(item["imagePath"])
        if not imgPath.is_file():
            continue
        rawBytes = np.fromfile(str(imgPath), dtype=np.uint8)
        dogImg = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
        assert dogImg is not None

        okDog, _, detDog = speciesValidatorInstance.ValidateCategory(dogImg, "stray", "dog")
        okInCattle, msgInCattle, detInCattle = speciesValidatorInstance.ValidateCategory(dogImg, "cattle")
        okInCat, msgInCat, detInCat = speciesValidatorInstance.ValidateCategory(dogImg, "stray", "cat")
        assert okDog is True
        assert detDog == "dog"
        assert okInCattle is False
        assert detInCattle == "dog"
        assert "köpek" in msgInCattle.lower()
        assert okInCat is False
        assert detInCat == "dog"
        assert "köpek" in msgInCat.lower()

    for item in testCatItems:
        imgPath = Path(item["imagePath"])
        if not imgPath.is_file():
            continue
        rawBytes = np.fromfile(str(imgPath), dtype=np.uint8)
        catImg = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
        assert catImg is not None

        okCat, _, detCat = speciesValidatorInstance.ValidateCategory(catImg, "stray", "cat")
        okInCattle, msgInCattle, detInCattle = speciesValidatorInstance.ValidateCategory(catImg, "cattle")
        okInDog, msgInDog, detInDog = speciesValidatorInstance.ValidateCategory(catImg, "stray", "dog")
        assert okCat is True
        assert detCat == "cat"
        assert okInCattle is False
        assert detInCattle == "cat"
        assert "kedi" in msgInCattle.lower()
        assert okInDog is False
        assert detInDog == "cat"
        assert "kedi" in msgInDog.lower()


def CreateInanimateSceneSamples() -> list[np.ndarray]:
    """Cansız nesne ve burun dışı sahneler (kupa, klavye ızgarası, yazılı kağıt) üretir."""
    mugImage = np.full((360, 480, 3), 165, dtype=np.uint8)
    cv2.rectangle(mugImage, (160, 100), (320, 290), (40, 90, 190), -1)
    cv2.ellipse(mugImage, (240, 100), (80, 20), 0, 0, 360, (25, 55, 130), -1)
    rng = np.random.default_rng(17)
    noisyMug = np.clip(
        mugImage.astype(np.int16) + rng.integers(-6, 7, size=mugImage.shape),
        0,
        255,
    ).astype(np.uint8)

    keyboardImage = np.full((360, 480, 3), 45, dtype=np.uint8)
    for rowPos in range(40, 320, 55):
        for colPos in range(40, 440, 55):
            cv2.rectangle(keyboardImage, (colPos, rowPos), (colPos + 40, rowPos + 40), (90, 90, 95), -1)
            cv2.putText(keyboardImage, "A", (colPos + 12, rowPos + 28), cv2.FONT_HERSHEY_SIMPLEX, 0.65, (220, 220, 220), 1)

    paperImage = np.full((360, 480, 3), 210, dtype=np.uint8)
    for rowPos in range(50, 330, 36):
        cv2.putText(paperImage, "MABIS Fatura 2026 - Tutar 125 TL", (30, rowPos), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (30, 30, 30), 2)

    return [noisyMug, keyboardImage, paperImage]


def test_inanimate_objects_rejected_neutrally_without_false_species_claim(speciesValidatorInstance):
    """Sokak hayvanları veya büyükbaş modunda cansız nesne seçildiğinde karşı tür adı verilmeden reddedilir."""
    for inanimateImg in CreateInanimateSceneSamples():
        okDog, msgDog, detDog = speciesValidatorInstance.ValidateCategory(inanimateImg, "stray", "dog")
        assert okDog is False
        assert detDog is None
        assert "büyükbaş" not in msgDog.lower()
        assert "sığır" not in msgDog.lower()

        okCat, msgCat, detCat = speciesValidatorInstance.ValidateCategory(inanimateImg, "stray", "cat")
        assert okCat is False
        assert detCat is None
        assert "büyükbaş" not in msgCat.lower()
        assert "köpek" not in msgCat.lower()

        okCattle, msgCattle, detCattle = speciesValidatorInstance.ValidateCategory(inanimateImg, "cattle")
        assert okCattle is False
        assert detCattle is None
        assert "köpek" not in msgCattle.lower()

