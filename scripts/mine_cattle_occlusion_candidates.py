"""MABIS (ZooID) - Yerel Sığır Veri Seti (D1 + D2) Kirli / Samanlı / Çamurlu Burun Aday Tarayıcısı.

data/raw/cattle/ içindeki TÜM görüntüleri SALT OKUNUR olarak (değiştirmeden) tarar ve
görsel doğrulama için numaralandırılmış aday ızgaralarını üretir:
  - results/mining_d1_top_straw.png  (ilk 60 D1 saman/yem/kırıntı adayı)
  - results/mining_d1_top_mud.png    (ilk 60 D1 çamur/leke adayı)
  - results/mining_d2_top_straw.png  (ilk 60 D2 saman/yem/halat adayı)
  - results/mining_d2_top_straw_2.png (61..120 D2 adayı)
  - results/mining_d2_top_mud.png    (ilk 60 D2 çamur/koyu leke adayı)
  - results/mining_cattle_candidates.json
"""

from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import sys
import time
from typing import Any, Dict, List, Optional, Tuple
import cv2
import numpy as np

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.quality.muzzle_occlusion import CattleMuzzleOcclusionDetector

RAW_CATTLE_DIR = PROJECT_ROOT / "data" / "raw" / "cattle"
RESULTS_DIR = PROJECT_ROOT / "results"
OUTPUT_JSON = RESULTS_DIR / "mining_cattle_candidates.json"

PERMITTED_EXTS = {".jpg", ".jpeg", ".png", ".bmp"}
MAX_WORKERS = 6
GRID_COLS = 6
CELL_W = 220
CELL_H = 200
LARGE_JPEG_BYTES = 1_200_000


def _ReadImageFastUnicode(imagePath: Path) -> Optional[np.ndarray]:
    """Büyük JPEG dosyalarını hızlı ön-ölçekleme ile Türkçe yol uyumlu okur."""
    try:
        fileSize = imagePath.stat().st_size
        rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
        decodeFlag = (
            cv2.IMREAD_REDUCED_COLOR_4
            if (fileSize > LARGE_JPEG_BYTES and imagePath.suffix.lower() in (".jpg", ".jpeg"))
            else cv2.IMREAD_COLOR
        )
        decoded = cv2.imdecode(rawBytes, decodeFlag)
        if decoded is None:
            decoded = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
        return decoded
    except Exception:
        return None


def _AnalyzeSingleImage(argsTuple: Tuple[Path, CattleMuzzleOcclusionDetector]) -> Optional[Dict[str, Any]]:
    """Tek görüntünün kirlilik sinyallerini çıkarır."""
    imagePath, detector = argsTuple
    bgrImg = _ReadImageFastUnicode(imagePath)
    if bgrImg is None or bgrImg.size == 0:
        return None

    # D2 tam yüzlerde ROI alt-merkezi daha dar tut (çene altındaki saman zemini azalt)
    imgH, imgW = bgrImg.shape[:2]
    animalId = imagePath.parent.name
    datasetTag = "D2" if animalId.startswith("d2_") else "D1"

    coreBgr, roiBox = detector.ExtractCenterMuzzleBgr(bgrImg)
    signals = detector._ComputeHeuristicSignals(coreBgr)

    strawRank = float(min(signals["strawColorRatio"], 0.85) * (0.01 + signals["strawLineDensity"]) * 100.0)
    mudRank = float(signals["mudPatchRatio"] * signals["mudColorRatio"] * (0.2 + signals["lowTextureBlockRatio"]))

    return {
        "dataset": datasetTag,
        "animalId": animalId,
        "fileName": imagePath.name,
        "imagePath": str(imagePath.resolve()),
        "width": int(imgW),
        "height": int(imgH),
        "strawColorRatio": round(signals["strawColorRatio"], 4),
        "strawLineDensity": round(signals["strawLineDensity"], 4),
        "mudColorRatio": round(signals["mudColorRatio"], 4),
        "mudPatchRatio": round(signals["mudPatchRatio"], 4),
        "lowTexRatio": round(signals["lowTextureBlockRatio"], 4),
        "compositeStraw": round(signals["compositeStraw"], 4),
        "compositeMud": round(signals["compositeMud"], 4),
        "strawRank": round(strawRank, 4),
        "mudRank": round(mudRank, 4),
        "roiBox": list(roiBox),
    }


def _RenderCandidateGrid(
    entries: List[Dict[str, Any]],
    outputPath: Path,
    prefix: str,
    metricLabel: str,
    metricKey: str,
) -> None:
    """Seçilen aday kareleri ID etiketiyle görsel ızgaraya kaydeder."""
    if not entries:
        return
    rowsCount = (len(entries) + GRID_COLS - 1) // GRID_COLS
    canvas = np.full((rowsCount * CELL_H, GRID_COLS * CELL_W, 3), 22, dtype=np.uint8)

    for idx, entry in enumerate(entries):
        rowIdx = idx // GRID_COLS
        colIdx = idx % GRID_COLS
        y0 = rowIdx * CELL_H
        x0 = colIdx * CELL_W

        img = _ReadImageFastUnicode(Path(entry["imagePath"]))
        if img is None:
            continue
        thumb = cv2.resize(img, (CELL_W - 6, CELL_H - 38), interpolation=cv2.INTER_AREA)
        roiBox = entry.get("roiBox")
        if roiBox is not None:
            rx, ry, rw, rh = roiBox
            sx = (CELL_W - 6) / float(max(1, img.shape[1]))
            sy = (CELL_H - 38) / float(max(1, img.shape[0]))
            cv2.rectangle(
                thumb,
                (int(rx * sx), int(ry * sy)),
                (int((rx + rw) * sx), int((ry + rh) * sy)),
                (0, 215, 255),
                1,
            )

        canvas[y0 + 3:y0 + CELL_H - 35, x0 + 3:x0 + CELL_W - 3] = thumb
        cv2.rectangle(canvas, (x0 + 1, y0 + 1), (x0 + CELL_W - 1, y0 + CELL_H - 1), (80, 180, 180), 1)
        tag = f"{prefix}{idx + 1:02d}"
        entry["gridTag"] = tag
        line1 = f"{tag} {entry['animalId']}/{entry['fileName']}"
        line2 = f"{metricLabel}={entry[metricKey]:.3f} st={entry['strawColorRatio']:.2f}/{entry['strawLineDensity']:.3f} md={entry['mudPatchRatio']:.2f}"
        cv2.putText(canvas, line1[:32], (x0 + 4, y0 + CELL_H - 20), cv2.FONT_HERSHEY_SIMPLEX, 0.34, (240, 245, 245), 1, cv2.LINE_AA)
        cv2.putText(canvas, line2[:36], (x0 + 4, y0 + CELL_H - 6), cv2.FONT_HERSHEY_SIMPLEX, 0.31, (100, 235, 190), 1, cv2.LINE_AA)

    outputPath.parent.mkdir(parents=True, exist_ok=True)
    ok, encoded = cv2.imencode(".png", canvas)
    if ok:
        encoded.tofile(str(outputPath))
    print(f"Izgara yazıldı: {outputPath} ({len(entries)} kare)")


def Main() -> None:
    startTime = time.time()
    allImages = sorted(
        pathItem
        for pathItem in RAW_CATTLE_DIR.rglob("*")
        if pathItem.is_file() and pathItem.suffix.lower() in PERMITTED_EXTS
    )
    print(f"Taranacak toplam yerel sığır görseli: {len(allImages)}")

    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)
    tasks = [(imgPath, detector) for imgPath in allImages]

    results: List[Dict[str, Any]] = []
    with ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
        for processedCount, item in enumerate(executor.map(_AnalyzeSingleImage, tasks), start=1):
            if item is not None:
                results.append(item)
            if processedCount % 1000 == 0:
                print(f"  İlerleme: {processedCount}/{len(allImages)} ({time.time() - startTime:.1f}s)")

    d1Items = [rec for rec in results if rec["dataset"] == "D1"]
    d2Items = [rec for rec in results if rec["dataset"] == "D2"]
    print(f"Tamamlandı: D1={len(d1Items)}, D2={len(d2Items)}, süre={time.time() - startTime:.1f}s")

    # Görsel etiketleme için çeşitlendirilmiş en iyi adaylar (tek hayvan tüm ızgarayı doldurmasın: hayvan başı maks 2 kare!)
    def _SelectTopDiverse(pool: List[Dict[str, Any]], keyName: str, limit: int, maxPerAnimal: int = 2) -> List[Dict[str, Any]]:
        sortedPool = sorted(pool, key=lambda r: r[keyName], reverse=True)
        picked: List[Dict[str, Any]] = []
        counts: Dict[str, int] = {}
        for rec in sortedPool:
            aid = rec["animalId"]
            if counts.get(aid, 0) >= maxPerAnimal:
                continue
            picked.append(dict(rec))
            counts[aid] = counts.get(aid, 0) + 1
            if len(picked) >= limit:
                break
        return picked

    d1TopStraw = _SelectTopDiverse(d1Items, "strawRank", 60, maxPerAnimal=2)
    d1TopStraw2 = _SelectTopDiverse(
        [r for r in d1Items if r["imagePath"] not in {x["imagePath"] for x in d1TopStraw}],
        "strawRank",
        60,
        maxPerAnimal=2,
    )
    d1TopMud = _SelectTopDiverse(d1Items, "mudRank", 60, maxPerAnimal=2)
    d2TopStraw = _SelectTopDiverse(d2Items, "strawRank", 60, maxPerAnimal=2)
    d2TopStraw2 = _SelectTopDiverse(
        [r for r in d2Items if r["imagePath"] not in {x["imagePath"] for x in d2TopStraw}],
        "strawRank",
        60,
        maxPerAnimal=2,
    )
    d2TopMud = _SelectTopDiverse(d2Items, "mudRank", 60, maxPerAnimal=2)

    _RenderCandidateGrid(d1TopStraw, RESULTS_DIR / "mining_d1_top_straw_1.png", "A", "sr", "strawRank")
    _RenderCandidateGrid(d1TopStraw2, RESULTS_DIR / "mining_d1_top_straw_2.png", "B", "sr", "strawRank")
    _RenderCandidateGrid(d1TopMud, RESULTS_DIR / "mining_d1_top_mud.png", "M", "mr", "mudRank")
    _RenderCandidateGrid(d2TopStraw, RESULTS_DIR / "mining_d2_top_straw_1.png", "C", "sr", "strawRank")
    _RenderCandidateGrid(d2TopStraw2, RESULTS_DIR / "mining_d2_top_straw_2.png", "D", "sr", "strawRank")
    _RenderCandidateGrid(d2TopMud, RESULTS_DIR / "mining_d2_top_mud.png", "N", "mr", "mudRank")

    payload = {
        "totalScanned": len(results),
        "d1Count": len(d1Items),
        "d2Count": len(d2Items),
        "elapsedSeconds": round(time.time() - startTime, 2),
        "grids": {
            "A_d1_top_straw_1": d1TopStraw,
            "B_d1_top_straw_2": d1TopStraw2,
            "M_d1_top_mud": d1TopMud,
            "C_d2_top_straw_1": d2TopStraw,
            "D_d2_top_straw_2": d2TopStraw2,
            "N_d2_top_mud": d2TopMud,
        },
        "d1CleanPool": sorted(d1Items, key=lambda r: max(r["compositeStraw"], r["compositeMud"]))[:500],
        "d2CleanPool": sorted(d2Items, key=lambda r: max(r["compositeStraw"], r["compositeMud"]))[:500],
        # Kahverengi/sarı tonlu fakat temiz (düşük strawLine) zor negatif havuzu
        "d1HardCleanPool": [
            r for r in d1Items
            if r["strawLineDensity"] <= 0.002 and r["lowTexRatio"] <= 0.25 and (r["strawColorRatio"] >= 0.15 or r["mudColorRatio"] >= 0.35)
        ][:300],
    }
    OUTPUT_JSON.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Aday JSON yazıldı: {OUTPUT_JSON}")


if __name__ == "__main__":
    Main()
