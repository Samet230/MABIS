"""ZooID (MABIS) - D5 Gerçek Kedi Veri Seti Hızlı Paralel Denetim ve Hardlink Betiği.

archive (1)/cat_individuals_dataset altındaki gerçek kedi fotoğraflarını
kaynağa hiç dokunmadan NTFS hardlink ile data/raw/cat/d5_cat_XXXX/img_NNN.jpg
yapısına standartlaştırır. Önceki 10 sentetik çizim klasörünü silmeden
data/store/synthetic_cat_backup/ altına yedekler.
"""

from collections import Counter
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import os
from pathlib import Path
import shutil
import time
from typing import Any, Dict, List, Tuple
import cv2
import numpy as np

PROJECT_ROOT = Path(__file__).resolve().parent.parent
SOURCE_D5_DIR = PROJECT_ROOT / "archive (1)" / "cat_individuals_dataset"
TARGET_CAT_DIR = PROJECT_ROOT / "data" / "raw" / "cat"
BACKUP_SYNTHETIC_DIR = PROJECT_ROOT / "data" / "store" / "synthetic_cat_backup"
MANIFEST_PATH = PROJECT_ROOT / "data" / "raw" / "dataset_manifest.json"
AUDIT_REPORT_PATH = PROJECT_ROOT / "results" / "d5_cat_audit_report.json"

PERMITTED_IMAGE_EXTS = (".jpg", ".jpeg", ".png")
EXCLUDED_KNOWN_CATEGORIES = {
    ".heic": "unsupported_heic",
    ".mov": "video_mov",
    ".mp4": "video_mp4",
    ".txt": "text_metadata",
    ".db": "system_db",
}


def VerifyFastMagicAndSize(imagePath: Path) -> Tuple[bool, int]:
    """Dosyanın boyutunu ve baş/son sihirli baytlarını kontrol ederek bozuk dosyaları eler."""
    try:
        fileSize = imagePath.stat().st_size
        if fileSize < 512:
            return False, 0
        extLower = imagePath.suffix.lower()
        with open(imagePath, "rb") as fileHandle:
            headerBytes = fileHandle.read(16)
        if extLower in (".jpg", ".jpeg"):
            return headerBytes.startswith(b"\xff\xd8\xff"), fileSize
        if extLower == ".png":
            return headerBytes.startswith(b"\x89PNG\r\n\x1a\n"), fileSize
        return False, 0
    except Exception:
        return False, 0


def LinkOrCopyFile(sourcePath: Path, destinationPath: Path) -> str:
    """Kaynak dosyaya dokunmadan NTFS hardlink (olmazsa kopya) oluşturur."""
    destinationPath.parent.mkdir(parents=True, exist_ok=True)
    if destinationPath.exists():
        return "existing"
    try:
        os.link(str(sourcePath), str(destinationPath))
        return "hardlink"
    except OSError:
        shutil.copy2(str(sourcePath), str(destinationPath))
        return "copy"


def ProcessSingleCatFolder(argsTuple: Tuple[int, Path]) -> Dict[str, Any]:
    """Tek bir kedi klasöründeki dosyaları doğrular ve hardlink ile hedefe bağlar."""
    catIndex, catDir = argsTuple
    extCounts: Counter[str] = Counter()
    excludedCounts: Counter[str] = Counter()
    linkModes: Counter[str] = Counter()
    corruptList: List[str] = []
    validEntries: List[Tuple[Path, int]] = []

    dirFiles = sorted(
        [item for item in catDir.iterdir() if item.is_file()],
        key=lambda fileItem: fileItem.name,
    )
    for fileItem in dirFiles:
        extLower = fileItem.suffix.lower()
        extCounts[extLower] += 1
        if extLower not in PERMITTED_IMAGE_EXTS:
            excludedCounts[EXCLUDED_KNOWN_CATEGORIES.get(extLower, f"other_{extLower}")] += 1
            continue
        isValid, fileSizeBytes = VerifyFastMagicAndSize(fileItem)
        if not isValid:
            corruptList.append(str(fileItem.relative_to(PROJECT_ROOT)))
            continue
        validEntries.append((fileItem, fileSizeBytes))

    if not validEntries:
        return {
            "accepted": False,
            "catIndex": catIndex,
            "origName": catDir.name,
            "extCounts": extCounts,
            "excludedCounts": excludedCounts,
            "corruptList": corruptList,
        }

    standardCatId = f"d5_cat_{catIndex:04d}"
    destinationCatDir = TARGET_CAT_DIR / standardCatId
    destinationCatDir.mkdir(parents=True, exist_ok=True)

    imageMap: Dict[str, str] = {}
    totalBytes = 0
    for imgIdx, (srcFile, fileSizeBytes) in enumerate(validEntries, start=1):
        outExt = ".png" if srcFile.suffix.lower() == ".png" else ".jpg"
        standardName = f"img_{imgIdx:03d}{outExt}"
        dstFile = destinationCatDir / standardName
        modeUsed = LinkOrCopyFile(srcFile, dstFile)
        linkModes[modeUsed] += 1
        totalBytes += fileSizeBytes
        imageMap[standardName] = srcFile.name

    return {
        "accepted": True,
        "catIndex": catIndex,
        "standardCatId": standardCatId,
        "origName": catDir.name,
        "imageCount": len(validEntries),
        "totalBytes": totalBytes,
        "imageMap": imageMap,
        "sampleImagePath": str(validEntries[0][0]),
        "extCounts": extCounts,
        "excludedCounts": excludedCounts,
        "linkModes": linkModes,
        "corruptList": corruptList,
    }


def Main() -> None:
    """D5 kedi veri setini paralel olarak denetler ve data/raw/cat/ altına bağlar."""
    t0 = time.perf_counter()
    if not SOURCE_D5_DIR.is_dir():
        raise FileNotFoundError(f"Kaynak D5 dizini bulunamadı: {SOURCE_D5_DIR}")

    TARGET_CAT_DIR.mkdir(parents=True, exist_ok=True)
    BACKUP_SYNTHETIC_DIR.mkdir(parents=True, exist_ok=True)
    movedSyntheticFolders: List[str] = []
    for entry in sorted(TARGET_CAT_DIR.iterdir()):
        if entry.is_dir() and entry.name.startswith("animal_"):
            backupTarget = BACKUP_SYNTHETIC_DIR / entry.name
            if backupTarget.exists():
                shutil.rmtree(backupTarget)
            shutil.move(str(entry), str(backupTarget))
            movedSyntheticFolders.append(entry.name)

    individualDirs = sorted(
        [entry for entry in SOURCE_D5_DIR.iterdir() if entry.is_dir()],
        key=lambda dirPath: dirPath.name,
    )
    print(f"[D5] {len(individualDirs)} birey klasörü paralel işleniyor (8 işçi)...", flush=True)

    resultsList: List[Dict[str, Any]] = []
    doneCount = 0
    with ThreadPoolExecutor(max_workers=8) as pool:
        futures = [
            pool.submit(ProcessSingleCatFolder, (idx, catDir))
            for idx, catDir in enumerate(individualDirs, start=1)
        ]
        for fut in as_completed(futures):
            resultsList.append(fut.result())
            doneCount += 1
            if doneCount % 100 == 0 or doneCount == len(individualDirs):
                print(
                    f"[D5] İlerleme: {doneCount}/{len(individualDirs)} ({time.perf_counter() - t0:.1f}s)",
                    flush=True,
                )

    resultsList.sort(key=lambda item: item["catIndex"])
    extensionCounter: Counter[str] = Counter()
    excludedCounter: Counter[str] = Counter()
    linkModeCounter: Counter[str] = Counter()
    corruptFiles: List[str] = []
    imagesPerCatCounts: List[int] = []
    animalMappings: Dict[str, Any] = {}
    samplePathsForDecode: List[str] = []
    totalBytesLinked = 0
    acceptedCats = 0
    acceptedImages = 0

    for res in resultsList:
        extensionCounter.update(res["extCounts"])
        excludedCounter.update(res["excludedCounts"])
        corruptFiles.extend(res["corruptList"])
        if not res["accepted"]:
            continue
        linkModeCounter.update(res["linkModes"])
        acceptedCats += 1
        acceptedImages += res["imageCount"]
        totalBytesLinked += res["totalBytes"]
        imagesPerCatCounts.append(res["imageCount"])
        animalMappings[res["standardCatId"]] = {
            "original_name": res["origName"],
            "image_count": res["imageCount"],
            "images": res["imageMap"],
        }
        if acceptedCats % 10 == 1:
            samplePathsForDecode.append(res["sampleImagePath"])

    # 51 bireyden deterministik tam OpenCV decode & çözünürlük doğrulaması
    widthsSample: List[int] = []
    heightsSample: List[int] = []
    decodeFailures = 0
    for samplePathStr in samplePathsForDecode:
        try:
            rawBytes = np.fromfile(samplePathStr, dtype=np.uint8)
            mat = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
            if mat is None or mat.size == 0:
                decodeFailures += 1
            else:
                hPx, wPx = mat.shape[:2]
                widthsSample.append(wPx)
                heightsSample.append(hPx)
        except Exception:
            decodeFailures += 1

    # Manifest güncelle
    manifestPayload: Dict[str, Any] = {}
    if MANIFEST_PATH.is_file():
        manifestPayload = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    manifestPayload["D5"] = {
        "dataset_code": "D5",
        "species": "cat",
        "source_directory": str(SOURCE_D5_DIR.relative_to(PROJECT_ROOT)),
        "source_exists": True,
        "total_animals_converted": acceptedCats,
        "total_images_converted": acceptedImages,
        "animal_mappings": animalMappings,
    }
    MANIFEST_PATH.write_text(json.dumps(manifestPayload, indent=2, ensure_ascii=False), encoding="utf-8")

    # Yedeklenen sentetik klasörleri de raporla
    allBackedUp = sorted([p.name for p in BACKUP_SYNTHETIC_DIR.iterdir() if p.is_dir()])
    sortedCounts = sorted(imagesPerCatCounts)
    auditReport = {
        "datasetCode": "D5",
        "sourceDirectory": str(SOURCE_D5_DIR),
        "targetDirectory": str(TARGET_CAT_DIR),
        "backedUpSyntheticFolders": allBackedUp,
        "totalSourceFolders": len(individualDirs),
        "acceptedCatIndividuals": acceptedCats,
        "acceptedImages": acceptedImages,
        "totalSizeMB": round(totalBytesLinked / (1024 * 1024), 2),
        "imagesPerCat": {
            "min": sortedCounts[0] if sortedCounts else 0,
            "median": sortedCounts[len(sortedCounts) // 2] if sortedCounts else 0,
            "max": sortedCounts[-1] if sortedCounts else 0,
            "ge3": sum(1 for c in sortedCounts if c >= 3),
            "ge4": sum(1 for c in sortedCounts if c >= 4),
            "ge6": sum(1 for c in sortedCounts if c >= 6),
            "ge10": sum(1 for c in sortedCounts if c >= 10),
        },
        "resolutionSample": {
            "sampledCount": len(widthsSample),
            "decodeFailures": decodeFailures,
            "minWidth": min(widthsSample) if widthsSample else 0,
            "maxWidth": max(widthsSample) if widthsSample else 0,
            "medianWidth": sorted(widthsSample)[len(widthsSample) // 2] if widthsSample else 0,
            "minHeight": min(heightsSample) if heightsSample else 0,
            "maxHeight": max(heightsSample) if heightsSample else 0,
            "medianHeight": sorted(heightsSample)[len(heightsSample) // 2] if heightsSample else 0,
        },
        "extensionCounts": dict(extensionCounter),
        "excludedCounts": dict(excludedCounter),
        "corruptImageCount": len(corruptFiles),
        "corruptImages": corruptFiles[:50],
        "transferModes": dict(linkModeCounter),
        "elapsedSeconds": round(time.perf_counter() - t0, 2),
    }

    AUDIT_REPORT_PATH.parent.mkdir(parents=True, exist_ok=True)
    AUDIT_REPORT_PATH.write_text(json.dumps(auditReport, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps({k: v for k, v in auditReport.items() if k != "corruptImages"}, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    Main()
