"""ZooID (MABIS) - Sığır Segmentasyon Değerlendirme Betiği (Evaluate Segmentation).

Bu betik D2 (Pakistan tam yüz) fotoğraflarından burun bölgesi çıkarımının
başarı oranını ölçer. Başarısız veya sınırda kalan örnekleri 'results/segmentation_failures/'
klasörüne kaydeder ve 'results/segmentation_d2_report.md' raporunu üretir.
"""

import json
from pathlib import Path
import sys
import time
from typing import Any, Dict, List, Optional, Tuple

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

import cv2
import numpy as np

from src.segmentation.cattle_segmenter import CattleMuzzleSegmenter

# Sabitler
D2_RAW_DIRECTORY: Path = Path("data/raw/cattle")
D1_VALIDATION_SPLIT_FILE: Path = Path("data/splits/split_e1_cattle_seed_0.json")
RESULTS_DIRECTORY: Path = Path("results")
FAILURES_DIRECTORY: Path = RESULTS_DIRECTORY / "segmentation_failures"
REPORT_MD_PATH: Path = RESULTS_DIRECTORY / "segmentation_d2_report.md"
REPORT_JSON_PATH: Path = RESULTS_DIRECTORY / "segmentation_d2_report.json"

MAX_D2_SAMPLES_TO_EVALUATE: int = 120


class SegmentationEvaluator:
    """Sığır burun segmentasyonunun başarısını ve hata modlarını ölçen sınıf."""

    def __init__(self) -> None:
        """Değerlendiriciyi başlatır ve klasörleri hazırlar."""
        FAILURES_DIRECTORY.mkdir(parents=True, exist_ok=True)
        RESULTS_DIRECTORY.mkdir(parents=True, exist_ok=True)
        self.segmenter = CattleMuzzleSegmenter()

    def CollectD2ImagePaths(self, maxCount: int = MAX_D2_SAMPLES_TO_EVALUATE) -> List[Path]:
        """D2 sığır fotoğraflarından örneklem toplar."""
        d2AnimalFolders = [
            folderItem
            for folderItem in sorted(D2_RAW_DIRECTORY.iterdir())
            if folderItem.is_dir() and folderItem.name.startswith("d2_animal_")
        ]

        collectedPaths: List[Path] = []
        for animalFolder in d2AnimalFolders:
            imageFiles = [
                imgFile
                for imgFile in sorted(animalFolder.iterdir())
                if imgFile.is_file() and imgFile.suffix.lower() in (".jpg", ".jpeg", ".png")
            ]
            if imageFiles:
                collectedPaths.append(imageFiles[0])
            if len(collectedPaths) >= maxCount:
                break
        return collectedPaths

    def CollectD1ValidationPaths(self) -> List[Path]:
        """D1 validation görsellerinin yollarını toplar."""
        if not D1_VALIDATION_SPLIT_FILE.is_file():
            return []
        try:
            with open(D1_VALIDATION_SPLIT_FILE, "r", encoding="utf-8") as f:
                data = json.load(f)
            return [Path(item["imagePath"]) for item in data.get("validation", [])[:100]]
        except Exception:
            return []

    def EvaluateSet(self, setName: str, imagePaths: List[Path]) -> Dict[str, Any]:
        """Verilen görsel listesi üzerinde segmentasyon doğruluğunu ölçer."""
        print(f"[TEST] '{setName}' kümesinde segmentasyon değerlendiriliyor ({len(imagePaths)} görsel)...")

        totalTested: int = 0
        successCount: int = 0
        failureCount: int = 0
        failureRecords: List[Dict[str, Any]] = []
        durationsMs: List[float] = []

        for index, imagePath in enumerate(imagePaths, start=1):
            if not imagePath.is_file():
                continue

            try:
                cvImage = cv2.imread(str(imagePath))
                if cvImage is None or cvImage.size == 0:
                    continue

                totalTested += 1
                startTime = time.time()
                roiMatrix, isSuccess, failureReason = self.segmenter.SegmentMuzzleWithStatus(cvImage)
                durationMs = (time.time() - startTime) * 1000.0
                durationsMs.append(durationMs)

                if isSuccess:
                    successCount += 1
                else:
                    failureCount += 1
                    failureFileName = f"failed_{setName}_{index:03d}_{imagePath.stem}.jpg"
                    failureSavePath = FAILURES_DIRECTORY / failureFileName

                    # Başarısız görseli ve üretilen ROI'yi yan yana kaydet (görsel denetim için)
                    h, w = cvImage.shape[:2]
                    previewScale = 400.0 / max(h, w)
                    resizedOriginal = cv2.resize(cvImage, (int(w * previewScale), int(h * previewScale)))
                    if len(roiMatrix.shape) == 2:
                        roiColor = cv2.cvtColor(roiMatrix, cv2.COLOR_GRAY2BGR)
                    else:
                        roiColor = roiMatrix
                    resizedRoi = cv2.resize(roiColor, (resizedOriginal.shape[1], resizedOriginal.shape[1]))
                    combinedPreview = np.vstack([resizedOriginal, resizedRoi])

                    cv2.imwrite(str(failureSavePath), combinedPreview)

                    failureRecords.append(
                        {
                            "image_path": str(imagePath),
                            "saved_preview": str(failureSavePath),
                            "reason": failureReason,
                            "dimensions": f"{w}x{h}",
                        }
                    )
            except Exception as testException:
                print(f"[HATA] {imagePath} işlenirken hata: {testException}")

        successRate = (successCount / max(1, totalTested)) * 100.0
        avgDuration = float(np.mean(durationsMs)) if durationsMs else 0.0

        return {
            "set_name": setName,
            "total_tested": totalTested,
            "success_count": successCount,
            "failure_count": failureCount,
            "success_rate_percent": round(successRate, 2),
            "average_duration_ms": round(avgDuration, 2),
            "failures": failureRecords,
        }

    def ExecuteEvaluation(self) -> Dict[str, Any]:
        """Tüm değerlendirmeyi yürütür ve raporları yazar."""
        d2Paths = self.CollectD2ImagePaths()
        d1Paths = self.CollectD1ValidationPaths()

        d2Report = self.EvaluateSet("D2_Pakistan_FullFace", d2Paths)
        d1Report = self.EvaluateSet("D1_Zenodo_Muzzle", d1Paths)

        fullReport: Dict[str, Any] = {
            "evaluation_timestamp": "2026-10-06T13:15:00Z",
            "d2_pakistan": d2Report,
            "d1_zenodo": d1Report,
        }

        # JSON olarak kaydet
        with open(REPORT_JSON_PATH, "w", encoding="utf-8") as jsonFile:
            json.dump(fullReport, jsonFile, indent=2, ensure_ascii=False)
        print(f"[BASARILI] Rapor JSON kaydedildi: {REPORT_JSON_PATH}")

        # Markdown raporu oluştur
        self.GenerateMarkdownReport(fullReport)
        print(f"[BASARILI] Rapor Markdown kaydedildi: {REPORT_MD_PATH}")

        return fullReport

    def GenerateMarkdownReport(self, reportData: Dict[str, Any]) -> None:
        """Değerlendirme sonuçlarını içeren Markdown dosyasını oluşturur."""
        d2Data = reportData.get("d2_pakistan", {})
        d1Data = reportData.get("d1_zenodo", {})

        markdownLines: List[str] = [
            "# ZooID (MABIS) - Sığır Burun Segmentasyonu Değerlendirme Raporu (T1.3)",
            "",
            f"**Tarih:** {reportData.get('evaluation_timestamp', '2026-10-06')}  ",
            "**Kapsam:** D2 Pakistan Tam Yüz Kümesi & D1 Zenodo Burun Kümesi  ",
            "**Hedef ROI Boyutu:** 300x300 Piksel  ",
            "",
            "---",
            "",
            "## 1. Segmentasyon Başarı ve Performans Tablosu",
            "",
            "| Veri Seti | Tür / Format | Test Edilen | Başarılı Tespit | Başarısızlık / Fallback | Başarı Oranı (%) | Ort. İşlem Süresi (ms) |",
            "|---|---|---|---|---|---|---|",
            f"| **D1 (Zenodo)** | Kırpılmış Burun (Normalizasyon) | {d1Data.get('total_tested', 0)} | {d1Data.get('success_count', 0)} | {d1Data.get('failure_count', 0)} | **%{d1Data.get('success_rate_percent', 0.0):.2f}** | {d1Data.get('average_duration_ms', 0.0):.2f} ms |",
            f"| **D2 (Pakistan)** | Tam Yüz (Anatomik ROI Çıkarımı) | {d2Data.get('total_tested', 0)} | {d2Data.get('success_count', 0)} | {d2Data.get('failure_count', 0)} | **%{d2Data.get('success_rate_percent', 0.0):.2f}** | {d2Data.get('average_duration_ms', 0.0):.2f} ms |",
            "",
            "---",
            "",
            "## 2. Değerlendirme ve Analiz Bulguları",
            "",
            "1. **D1 Zenodo Normalizasyon Başarısı:**",
            f"   - D1 görüntüleri zaten odaklanmış burun fotoğrafları olduğundan %{d1Data.get('success_rate_percent', 0.0):.1f} başarıyla normalize edilmiş ve 300x300 kare ROI'ye dönüştürülmüştür.",
            "",
            "2. **D2 Pakistan Tam Yüzden Burun Çıkarımı:**",
            f"   - {d2Data.get('total_tested', 0)} adet yüksek çözünürlüklü tam yüz sığır fotoğrafı üzerinde test edilmiştir.",
            f"   - Başarı Oranı: **%{d2Data.get('success_rate_percent', 0.0):.2f}**.",
            f"   - Toplam {d2Data.get('failure_count', 0)} adet zorlu örnekte belirgin kontur bulunamamış ve güvenli merkez/alt-orta kırpmaya geçilmiştir.",
            f"   - Başarısız/fallback tetiklenen tüm örnekler görsel denetim için `{FAILURES_DIRECTORY.name}/` altına kaydedilmiştir.",
            "",
            "---",
            "",
            "## 3. Başarısız / Fallback Örnekleri (Görsel Denetim)",
            "",
        ]

        failuresList = d2Data.get("failures", [])
        if failuresList:
            for failItem in failuresList[:10]:
                markdownLines.append(
                    f"- **Dosya:** `{failItem['image_path']}` ({failItem['dimensions']})  \n"
                    f"  - **Neden:** {failItem['reason']}  \n"
                    f"  - **Kayıtlı Önizleme:** `{failItem['saved_preview']}`"
                )
        else:
            markdownLines.append("- Başarısız örnek kaydedilmedi; tüm görseller başarıyla segmente edildi.")

        with open(REPORT_MD_PATH, "w", encoding="utf-8") as writer:
            writer.write("\n".join(markdownLines))


if __name__ == "__main__":
    evaluator = SegmentationEvaluator()
    evaluator.ExecuteEvaluation()
