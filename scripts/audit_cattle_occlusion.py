"""MABIS (ZooID) - Büyükbaş Burun Kirliliği Aşama 1 Validation Denetimi ve Görsel Izgara.

Yalnızca validation alt kümelerini (test setine DOKUNMADAN) tarar:
1. Yanlış ret oranını (FRR) ve kirlilik sinyal dağılımlarını (p50/p90/p95/p99/max) raporlar.
2. En yüksek kirlilik skoru alan ilk 30 görüntüyü görsel inceleme ızgarasına kaydeder
   ('results/cattle_occlusion_audit_grid.png'). Bu ızgara mevcut veri setindeki gerçek
   saman/yem/çamur adaylarını etiketlemek için kullanılabilir.
"""

import json
from pathlib import Path
import sys
from typing import Any, Dict, List, Tuple
import cv2
import numpy as np

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.quality.muzzle_occlusion import CattleMuzzleOcclusionDetector

VALIDATION_SPLITS: List[Tuple[str, Path]] = [
    ("D1_val", PROJECT_ROOT / "data" / "splits" / "split_cattle_seed_42.json"),
    ("D2_val", PROJECT_ROOT / "data" / "splits" / "split_e2_d2_cattle_seed_0.json"),
]
OUTPUT_REPORT_JSON = PROJECT_ROOT / "results" / "cattle_occlusion_audit_val.json"
OUTPUT_GRID_PNG = PROJECT_ROOT / "results" / "cattle_occlusion_audit_grid.png"
GRID_TOP_K = 30
GRID_COLS = 6
CELL_W = 240
CELL_H = 220


def _ReadImageUnicode(imagePath: Path) -> np.ndarray | None:
    """Türkçe karakterli Windows yollarını güvenle OpenCV ile okur."""
    try:
        rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
        return cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
    except Exception:
        return None


def _BuildVisualGrid(topEntries: List[Dict[str, Any]], outputPath: Path) -> None:
    """En yüksek kirlilik skoru alan kareleri etiketli ızgara PNG olarak kaydeder."""
    if not topEntries:
        return
    rowsCount = (len(topEntries) + GRID_COLS - 1) // GRID_COLS
    canvas = np.full((rowsCount * CELL_H, GRID_COLS * CELL_W, 3), 24, dtype=np.uint8)

    for idx, entry in enumerate(topEntries):
        rowIdx = idx // GRID_COLS
        colIdx = idx % GRID_COLS
        y0 = rowIdx * CELL_H
        x0 = colIdx * CELL_W

        img = _ReadImageUnicode(Path(entry["imagePath"]))
        if img is None:
            continue
        thumb = cv2.resize(img, (CELL_W - 8, CELL_H - 44), interpolation=cv2.INTER_AREA)
        roiBox = entry.get("roiBox")
        if roiBox is not None:
            rx, ry, rw, rh = roiBox
            sx = (CELL_W - 8) / float(max(1, img.shape[1]))
            sy = (CELL_H - 44) / float(max(1, img.shape[0]))
            cv2.rectangle(
                thumb,
                (int(rx * sx), int(ry * sy)),
                (int((rx + rw) * sx), int((ry + rh) * sy)),
                (0, 215, 255),
                1,
            )

        borderColor = (60, 60, 240) if not entry["isClean"] else (0, 200, 120)
        canvas[y0 + 4:y0 + CELL_H - 40, x0 + 4:x0 + CELL_W - 4] = thumb
        cv2.rectangle(canvas, (x0 + 2, y0 + 2), (x0 + CELL_W - 2, y0 + CELL_H - 2), borderColor, 2)

        statusTag = "RED" if not entry["isClean"] else "GEC"
        line1 = f"#{idx + 1} [{statusTag}] {entry['split']} {entry['animalId']}"
        line2 = f"sc={entry['score']:.2f} st={entry['straw']:.2f}/{entry['strawLine']:.3f} md={entry['mudPatch']:.2f}"
        cv2.putText(canvas, line1[:32], (x0 + 6, y0 + CELL_H - 24), cv2.FONT_HERSHEY_SIMPLEX, 0.37, (235, 240, 240), 1, cv2.LINE_AA)
        cv2.putText(canvas, line2[:36], (x0 + 6, y0 + CELL_H - 9), cv2.FONT_HERSHEY_SIMPLEX, 0.34, borderColor, 1, cv2.LINE_AA)

    outputPath.parent.mkdir(parents=True, exist_ok=True)
    ok, encoded = cv2.imencode(".png", canvas)
    if ok:
        encoded.tofile(str(outputPath))


def Main() -> None:
    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)
    allRecords: List[Dict[str, Any]] = []
    summaryBySplit: Dict[str, Any] = {}

    for splitLabel, splitPath in VALIDATION_SPLITS:
        if not splitPath.is_file():
            print(f"[SKIP] Bulunamadı: {splitPath}")
            continue
        splitData = json.loads(splitPath.read_text(encoding="utf-8"))
        # Test setine ASLA dokunulmaz: validation varsa onu, yoksa D2 gallery alt kümesini örneklemle
        valEntries = splitData.get("validation") or (splitData.get("gallery") or [])[:300]
        splitRecords: List[Dict[str, Any]] = []
        rejectedCount = 0

        for item in valEntries:
            imagePath = Path(str(item.get("imagePath") or ""))
            if not imagePath.is_file():
                continue
            imageBgr = _ReadImageUnicode(imagePath)
            if imageBgr is None:
                continue
            result = detector.AssessOcclusion(imageBgr)
            if not result.isClean:
                rejectedCount += 1
            record = {
                "split": splitLabel,
                "animalId": str(item.get("animalId") or ""),
                "imagePath": str(imagePath),
                "isClean": result.isClean,
                "rejectionReason": result.rejectionReason,
                "score": round(result.occlusionScore, 4),
                "straw": round(result.strawColorRatio, 4),
                "strawLine": round(result.strawLineDensity, 4),
                "mudColor": round(result.mudColorRatio, 4),
                "mudPatch": round(result.mudPatchRatio, 4),
                "lowTex": round(result.lowTextureBlockRatio, 4),
                "roiBox": list(result.roiBox) if result.roiBox else None,
            }
            splitRecords.append(record)
            allRecords.append(record)

        totalCount = len(splitRecords)
        frrPct = (100.0 * rejectedCount / totalCount) if totalCount else 0.0
        strawRejected = sum(
            1 for rec in splitRecords
            if (not rec["isClean"]) and ("saman" in (rec["rejectionReason"] or "").lower() or "yem" in (rec["rejectionReason"] or "").lower())
        )
        mudRejected = rejectedCount - strawRejected

        def _Percentiles(fieldName: str) -> Dict[str, float]:
            vals = [rec[fieldName] for rec in splitRecords]
            if not vals:
                return {}
            return {
                f"p{p}": round(float(np.percentile(vals, p)), 4)
                for p in (50, 90, 95, 99)
            } | {"max": round(float(max(vals)), 4)}

        summaryBySplit[splitLabel] = {
            "totalValidationImages": totalCount,
            "rejectedCount": rejectedCount,
            "strawRejectedCount": strawRejected,
            "mudRejectedCount": mudRejected,
            "rejectRatePct": round(frrPct, 2),
            "occlusionScore": _Percentiles("score"),
            "strawColorRatio": _Percentiles("straw"),
            "strawLineDensity": _Percentiles("strawLine"),
            "mudColorRatio": _Percentiles("mudColor"),
            "mudPatchRatio": _Percentiles("mudPatch"),
            "lowTextureBlockRatio": _Percentiles("lowTex"),
        }
        print(
            f"[{splitLabel}] n={totalCount} rejected={rejectedCount} ({frrPct:.2f}%) "
            f"[straw={strawRejected}, mud={mudRejected}] | "
            f"straw p95={summaryBySplit[splitLabel]['strawColorRatio'].get('p95')} | "
            f"mudPatch p95={summaryBySplit[splitLabel]['mudPatchRatio'].get('p95')}"
        )

    allRecords.sort(key=lambda rec: rec["score"], reverse=True)
    topCandidates = allRecords[:GRID_TOP_K]
    _BuildVisualGrid(topCandidates, OUTPUT_GRID_PNG)

    reportPayload = {
        "mode": "heuristic_v1",
        "splitsEvaluated": summaryBySplit,
        "topSuspects": topCandidates,
    }
    OUTPUT_REPORT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_REPORT_JSON.write_text(json.dumps(reportPayload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Rapor kaydedildi: {OUTPUT_REPORT_JSON}")
    print(f"Görsel ızgara kaydedildi: {OUTPUT_GRID_PNG}")


if __name__ == "__main__":
    Main()
