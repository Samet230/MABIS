"""MABIS (ZooID) - Aşama 2 Büyükbaş Kirlilik Veri Seti Kürasyon ve Sızıntısız Bölünme Betiği.

Etiketli 'clean_muzzle' ve 'occluded_muzzle' kaynak klasörlerini doğrular, bozuk/tekrarlı
görselleri eler ve hayvan kimliği bazlı gruplu (train=%70 / val=%15 / test=%15) split JSON
dosyası ('data/splits/cattle_occlusion_split.json') üretir.

Beklenen girdi yapısı (varsayılan: 'data/external/muzzle_quality/'):
  data/external/muzzle_quality/
    clean_muzzle/<animal_id>/*.jpg   (veya doğrudan *.jpg)
    occluded_muzzle/<animal_id>/*.jpg
"""

import argparse
import hashlib
import json
from pathlib import Path
import sys
from typing import Dict, List, Set, Tuple
import cv2
import numpy as np
from sklearn.model_selection import StratifiedGroupKFold

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

PERMITTED_EXTS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}
MIN_IMAGE_DIM = 120
DEFAULT_INPUT_ROOT = PROJECT_ROOT / "data" / "external" / "muzzle_quality"
DEFAULT_OUTPUT_SPLIT = PROJECT_ROOT / "data" / "splits" / "cattle_occlusion_split.json"


def _ComputeDhash(grayImage: np.ndarray) -> str:
    """Tekrarlı görselleri tespit etmek için 64-bit fark hash'i üretir."""
    small = cv2.resize(grayImage, (9, 8), interpolation=cv2.INTER_AREA)
    diffBits = (small[:, 1:] > small[:, :-1]).flatten()
    byteVal = 0
    hexParts: List[str] = []
    for bitIdx, bitFlag in enumerate(diffBits):
        byteVal = (byteVal << 1) | int(bitFlag)
        if (bitIdx + 1) % 4 == 0:
            hexParts.append(f"{byteVal:x}")
            byteVal = 0
    return "".join(hexParts)


def _ReadAndValidateImage(imagePath: Path) -> Tuple[bool, str]:
    """Görüntüyü okunabilirlik, boyut ve tekrar hash açısından doğrular."""
    try:
        rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
        decoded = cv2.imdecode(rawBytes, cv2.IMREAD_GRAYSCALE)
        if decoded is None or decoded.size == 0:
            return False, ""
        heightPx, widthPx = decoded.shape[:2]
        if heightPx < MIN_IMAGE_DIM or widthPx < MIN_IMAGE_DIM:
            return False, ""
        return True, _ComputeDhash(decoded)
    except Exception:
        return False, ""


def _CollectClassEntries(classDir: Path, labelName: str, seenHashes: Set[str]) -> Tuple[List[Dict[str, str]], int, int]:
    """Sınıf klasöründeki geçerli ve tekil görselleri hayvan kimliğiyle birlikte toplar."""
    records: List[Dict[str, str]] = []
    invalidCount = 0
    duplicateCount = 0

    if not classDir.is_dir():
        return records, invalidCount, duplicateCount

    for filePath in sorted(classDir.rglob("*")):
        if not filePath.is_file() or filePath.suffix.lower() not in PERMITTED_EXTS:
            continue
        isValid, dhash = _ReadAndValidateImage(filePath)
        if not isValid:
            invalidCount += 1
            continue
        if dhash in seenHashes:
            duplicateCount += 1
            continue
        seenHashes.add(dhash)

        relParent = filePath.parent.relative_to(classDir)
        animalGroup = (
            str(relParent.parts[0])
            if relParent.parts
            else f"{labelName}_{filePath.stem}"
        )
        records.append(
            {
                "imagePath": str(filePath.resolve()),
                "label": labelName,
                "animalGroup": animalGroup,
            }
        )
    return records, invalidCount, duplicateCount


def BuildOcclusionSplit(inputRoot: Path, outputSplitPath: Path, randomSeed: int = 42) -> Dict:
    """Kürasyon sonrası sızıntısız gruplu train/validation/test JSON bölünmesi üretir."""
    seenHashes: Set[str] = set()
    cleanRecords, cleanInvalid, cleanDup = _CollectClassEntries(
        inputRoot / "clean_muzzle", "clean_muzzle", seenHashes
    )
    occRecords, occInvalid, occDup = _CollectClassEntries(
        inputRoot / "occluded_muzzle", "occluded_muzzle", seenHashes
    )

    if len(cleanRecords) < 10 or len(occRecords) < 10:
        raise RuntimeError(
            f"Yetersiz etiketli veri! clean_muzzle={len(cleanRecords)}, "
            f"occluded_muzzle={len(occRecords)}. Her iki sınıftan da en az 10 gerçek "
            f"görsel gereklidir ({inputRoot})."
        )

    allEntries = cleanRecords + occRecords
    labels = np.array([1 if item["label"] == "occluded_muzzle" else 0 for item in allEntries])
    groups = np.array([item["animalGroup"] for item in allEntries])

    # 70 / 15 / 15 gruplu katmanlı bölünme (10 fold: 7 train, 1.5 val -> 2 fold val, 1.5 test -> 2 fold test)
    outerSplitter = StratifiedGroupKFold(n_splits=5, shuffle=True, random_state=randomSeed)
    trainValIdx, testIdx = next(outerSplitter.split(np.zeros(len(allEntries)), labels, groups))

    innerLabels = labels[trainValIdx]
    innerGroups = groups[trainValIdx]
    innerSplitter = StratifiedGroupKFold(n_splits=5, shuffle=True, random_state=randomSeed + 1)
    relTrainIdx, relValIdx = next(innerSplitter.split(np.zeros(len(trainValIdx)), innerLabels, innerGroups))

    trainRecords = [allEntries[int(trainValIdx[idx])] for idx in relTrainIdx]
    valRecords = [allEntries[int(trainValIdx[idx])] for idx in relValIdx]
    testRecords = [allEntries[int(idx)] for idx in testIdx]

    payload = {
        "task": "cattle_muzzle_occlusion_binary",
        "classes": ["clean_muzzle", "occluded_muzzle"],
        "randomSeed": randomSeed,
        "inputRoot": str(inputRoot.resolve()),
        "stats": {
            "cleanTotal": len(cleanRecords),
            "occludedTotal": len(occRecords),
            "invalidSkipped": cleanInvalid + occInvalid,
            "duplicatesSkipped": cleanDup + occDup,
            "trainCount": len(trainRecords),
            "validationCount": len(valRecords),
            "testCount": len(testRecords),
        },
        "train": trainRecords,
        "validation": valRecords,
        "test": testRecords,
    }
    serialized = json.dumps(payload, ensure_ascii=False, indent=2)
    payload["sha256"] = hashlib.sha256(serialized.encode("utf-8")).hexdigest()
    outputSplitPath.parent.mkdir(parents=True, exist_ok=True)
    outputSplitPath.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    return payload


def Main() -> None:
    parser = argparse.ArgumentParser(description="Büyükbaş kirlilik veri seti bölünme oluşturucu")
    parser.add_argument("--input-root", type=Path, default=DEFAULT_INPUT_ROOT)
    parser.add_argument("--output-split", type=Path, default=DEFAULT_OUTPUT_SPLIT)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    result = BuildOcclusionSplit(args.input_root, args.output_split, randomSeed=args.seed)
    print(f"Split oluşturuldu: {args.output_split}")
    print(json.dumps(result["stats"], ensure_ascii=False, indent=2))


if __name__ == "__main__":
    Main()
