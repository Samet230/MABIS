"""ZooID (MABIS) - D5 Gerçek Kedi E1 (Kapalı-Küme) ve E3 (Açık-Küme) Split Üreticisi.

AGENTS.md ve DATASET.md kurallarına uygun olarak birey bazında sızıntısız bölmeler üretir:
- data/splits/split_cat_d5_e1_seed_0.json: Her bireyden %75 galeri / %25 test (+1 validation karesi).
- data/splits/split_cat_d5_e3_seed_0.json: %80 bilinen / %20 bilinmeyen kedi bireyleri.
"""

import hashlib
import json
from pathlib import Path
import random
from typing import Any, Dict, List

PROJECT_ROOT = Path(__file__).resolve().parent.parent
CAT_RAW_DIR = PROJECT_ROOT / "data" / "raw" / "cat"
SPLITS_DIR = PROJECT_ROOT / "data" / "splits"
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png")
RANDOM_SEED = 0
TRAIN_RATIO = 0.75
UNKNOWN_ANIMAL_RATIO = 0.20
MIN_IMAGES_PER_ANIMAL = 4
MAX_IMAGES_PER_ANIMAL_BENCH = 8  # Hızlı ve dengeli klasik CV değerlendirmesi için üst sınır


def ComputeSplitHash(payload: Dict[str, Any]) -> str:
    """Split içeriğinin tekrarlanabilir SHA-256 özetini hesaplar."""
    serialized = json.dumps(payload, sort_keys=True, ensure_ascii=False).encode("utf-8")
    return hashlib.sha256(serialized).hexdigest()


def CollectQualifiedCats() -> Dict[str, List[str]]:
    """data/raw/cat/ altında en az MIN_IMAGES_PER_ANIMAL görseli olan gerçek D5 kedilerini toplar."""
    qualified: Dict[str, List[str]] = {}
    for subjectDir in sorted(CAT_RAW_DIR.iterdir(), key=lambda p: p.name):
        if not subjectDir.is_dir() or not subjectDir.name.startswith("d5_cat_"):
            continue
        imageFiles = sorted(
            [
                str(fileItem.relative_to(PROJECT_ROOT))
                for fileItem in subjectDir.iterdir()
                if fileItem.is_file() and fileItem.suffix.lower() in IMAGE_EXTENSIONS
            ]
        )
        if len(imageFiles) >= MIN_IMAGES_PER_ANIMAL:
            qualified[subjectDir.name] = imageFiles[:MAX_IMAGES_PER_ANIMAL_BENCH]
    return qualified


def BuildE1Split(qualifiedCats: Dict[str, List[str]], seed: int = RANDOM_SEED) -> Dict[str, Any]:
    """E1 kapalı-küme (%75 galeri / %25 test + 1 validation) bölünmesini üretir."""
    rng = random.Random(seed)
    galleryItems: List[Dict[str, str]] = []
    validationItems: List[Dict[str, str]] = []
    testItems: List[Dict[str, str]] = []

    for animalId, imgList in sorted(qualifiedCats.items()):
        shuffledImgs = list(imgList)
        rng.shuffle(shuffledImgs)
        valImg = shuffledImgs[0]
        remaining = shuffledImgs[1:]
        trainCut = max(1, int(round(len(remaining) * TRAIN_RATIO)))
        if trainCut >= len(remaining):
            trainCut = len(remaining) - 1
        galleryImgs = remaining[:trainCut]
        testImgs = remaining[trainCut:]

        validationItems.append({"animal_id": animalId, "image_path": valImg})
        for pathText in galleryImgs:
            galleryItems.append({"animal_id": animalId, "image_path": pathText})
        for pathText in testImgs:
            testItems.append({"animal_id": animalId, "image_path": pathText})

    payload: Dict[str, Any] = {
        "protocol": "E1_closed_set_d5_cat",
        "species": "cat",
        "randomSeed": seed,
        "trainRatio": TRAIN_RATIO,
        "testRatio": round(1.0 - TRAIN_RATIO, 2),
        "minimumImagesPerAnimal": MIN_IMAGES_PER_ANIMAL,
        "maxImagesPerAnimalCap": MAX_IMAGES_PER_ANIMAL_BENCH,
        "totalQualifiedAnimals": len(qualifiedCats),
        "galleryCount": len(galleryItems),
        "validationCount": len(validationItems),
        "testCount": len(testItems),
        "animalIds": sorted(qualifiedCats.keys()),
        "gallery": galleryItems,
        "validation": validationItems,
        "test": testItems,
    }
    payload["sha256_hash"] = ComputeSplitHash(payload)
    return payload


def BuildE3Split(qualifiedCats: Dict[str, List[str]], seed: int = RANDOM_SEED) -> Dict[str, Any]:
    """E3 açık-küme (%80 bilinen / %20 bilinmeyen birey) bölünmesini üretir."""
    rng = random.Random(seed)
    allAnimalIds = sorted(qualifiedCats.keys())
    rng.shuffle(allAnimalIds)

    unknownCount = max(1, int(round(len(allAnimalIds) * UNKNOWN_ANIMAL_RATIO)))
    unknownIds = sorted(allAnimalIds[:unknownCount])
    knownIds = sorted(allAnimalIds[unknownCount:])

    galleryItems: List[Dict[str, str]] = []
    validationItems: List[Dict[str, str]] = []
    genuineProbes: List[Dict[str, str]] = []
    impostorProbes: List[Dict[str, str]] = []

    for animalId in knownIds:
        shuffledImgs = list(qualifiedCats[animalId])
        rng.shuffle(shuffledImgs)
        valImg = shuffledImgs[0]
        remaining = shuffledImgs[1:]
        trainCut = max(1, int(round(len(remaining) * TRAIN_RATIO)))
        if trainCut >= len(remaining):
            trainCut = len(remaining) - 1
        validationItems.append({"animal_id": animalId, "image_path": valImg})
        for pathText in remaining[:trainCut]:
            galleryItems.append({"animal_id": animalId, "image_path": pathText})
        for pathText in remaining[trainCut:]:
            genuineProbes.append({"animal_id": animalId, "image_path": pathText})

    for animalId in unknownIds:
        for pathText in qualifiedCats[animalId]:
            impostorProbes.append({"animal_id": animalId, "image_path": pathText})

    payload: Dict[str, Any] = {
        "protocol": "E3_open_set_d5_cat",
        "species": "cat",
        "randomSeed": seed,
        "unknownAnimalRatio": UNKNOWN_ANIMAL_RATIO,
        "minimumImagesPerAnimal": MIN_IMAGES_PER_ANIMAL,
        "maxImagesPerAnimalCap": MAX_IMAGES_PER_ANIMAL_BENCH,
        "totalQualifiedAnimals": len(allAnimalIds),
        "knownAnimalsCount": len(knownIds),
        "unknownAnimalsCount": len(unknownIds),
        "galleryCount": len(galleryItems),
        "validationCount": len(validationItems),
        "genuineProbesCount": len(genuineProbes),
        "impostorProbesCount": len(impostorProbes),
        "totalProbesCount": len(genuineProbes) + len(impostorProbes),
        "knownAnimalIds": knownIds,
        "unknownAnimalIds": unknownIds,
        "gallery": galleryItems,
        "validation": validationItems,
        "genuineProbes": genuineProbes,
        "impostorProbes": impostorProbes,
    }
    payload["sha256_hash"] = ComputeSplitHash(payload)
    return payload


def Main() -> None:
    """D5 kedi E1 ve E3 split dosyalarını üretip diske yazar."""
    SPLITS_DIR.mkdir(parents=True, exist_ok=True)
    qualifiedCats = CollectQualifiedCats()
    print(f"[D5 SPLIT] Kalifiye kedi birey sayısı: {len(qualifiedCats)}")

    e1Payload = BuildE1Split(qualifiedCats, seed=RANDOM_SEED)
    e1Path = SPLITS_DIR / f"split_cat_d5_e1_seed_{RANDOM_SEED}.json"
    e1Path.write_text(json.dumps(e1Payload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(
        f"[E1] Yazıldı: {e1Path.name} "
        f"(gallery={e1Payload['galleryCount']}, val={e1Payload['validationCount']}, test={e1Payload['testCount']})"
    )

    e3Payload = BuildE3Split(qualifiedCats, seed=RANDOM_SEED)
    e3Path = SPLITS_DIR / f"split_cat_d5_e3_seed_{RANDOM_SEED}.json"
    e3Path.write_text(json.dumps(e3Payload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(
        f"[E3] Yazıldı: {e3Path.name} "
        f"(known={e3Payload['knownAnimalsCount']}, unknown={e3Payload['unknownAnimalsCount']}, "
        f"gallery={e3Payload['galleryCount']}, genuine={e3Payload['genuineProbesCount']}, impostor={e3Payload['impostorProbesCount']})"
    )


if __name__ == "__main__":
    Main()
