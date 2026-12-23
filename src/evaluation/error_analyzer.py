"""ZooID (MABIS) - Biyometrik Hata Analizi ve Kalite Dayanıklılığı Modülü (FR-09 / Task 13).

Yanlış eşleşen (misclassified) sorgu görüntülerini tespit eder;
bulanıklık, aşırı parıltı/ıslak burun, pozlama/kontrast, segmentasyon kayması
ve sınıflar arası yüksek doku benzerliği gibi kök nedenleri objektif
görüntü işleme metrikleriyle kategorize eder.
"""

from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple
import cv2
import numpy as np

from src.preprocessing.preprocessor import preprocess
from src.preprocessing.quality_gate import QualityGate
from src.segmentation.cattle_segmenter import CattleMuzzleSegmenter
from src.utils.config import PROJECT_ROOT_DIR
from src.utils.image_io import ReadImage
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ErrorAnalyzer")

# Sabitler (Magic Numbers Engellendi)
BLUR_VARIANCE_THRESHOLD: float = 55.0
HIGHLIGHT_BRIGHTNESS_THRESHOLD: int = 228
HIGHLIGHT_RATIO_THRESHOLD: float = 0.025
LOW_BRIGHTNESS_THRESHOLD: float = 48.0
HIGH_BRIGHTNESS_THRESHOLD: float = 205.0
LOW_CONTRAST_STD_THRESHOLD: float = 24.0

# Hata Kategorileri
CATEGORY_SPECULAR: str = "SPECULAR_REFLECTION"
CATEGORY_BLUR: str = "BLUR_OR_LOW_SHARPNESS"
CATEGORY_EXPOSURE: str = "EXPOSURE_OR_CONTRAST"
CATEGORY_SEGMENTATION: str = "SEGMENTATION_OR_ANGLE"
CATEGORY_INTER_CLASS_SIMILARITY: str = "HIGH_INTER_CLASS_SIMILARITY"


class ErrorAnalyzer:
    """Biyometrik tanıma hatalarını analiz eden ve kök nedenleri kategorize eden sınıf."""

    def __init__(self) -> None:
        """Hata analizcisi bileşenlerini başlatır."""
        self.qualityGate = QualityGate()
        self.segmenter = CattleMuzzleSegmenter()

    def ResolveImagePath(self, imagePathStr: str) -> Optional[Path]:
        """Göreceli veya mutlak görüntü yolunu doğrular ve döndürür."""
        pathCandidate = Path(imagePathStr)
        if pathCandidate.is_file():
            return pathCandidate

        projectCandidate = PROJECT_ROOT_DIR / imagePathStr
        if projectCandidate.is_file():
            return projectCandidate

        return None

    def FindFeatureVector(
        self,
        imagePathStr: str,
        featureStore: Dict[str, Dict[str, np.ndarray]],
        methodName: str,
    ) -> Optional[np.ndarray]:
        """Öznitelik önbelleğinden ilgili görüntünün vektörünü çeker."""
        if imagePathStr in featureStore and methodName in featureStore[imagePathStr]:
            return featureStore[imagePathStr][methodName]

        resolvedPath = self.ResolveImagePath(imagePathStr)
        if resolvedPath:
            resolvedStr = str(resolvedPath.resolve())
            if resolvedStr in featureStore and methodName in featureStore[resolvedStr]:
                return featureStore[resolvedStr][methodName]

        return None

    def IdentifyMisclassifications(
        self,
        galleryItems: List[Dict[str, Any]],
        testItems: List[Dict[str, Any]],
        featureStore: Dict[str, Dict[str, np.ndarray]],
        methodName: str = "lbp_glcm",
    ) -> List[Dict[str, Any]]:
        """Galeri ve test kümeleri arasında yanlış sınıflandırılan tüm sorguları tespit eder.

        Args:
            galleryItems: Galeri görüntü kayıtları listesi.
            testItems: Test görüntü kayıtları listesi.
            featureStore: Öznitelik saklayıcısı sözlüğü.
            methodName: Kullanılan biyometrik öznitelik yöntemi.

        Returns:
            List[Dict[str, Any]]: Yanlış sınıflandırılan sorguların ayrıntılı listesi.
        """
        galleryVectors: List[np.ndarray] = []
        galleryLabels: List[str] = []
        galleryPaths: List[str] = []

        for item in galleryItems:
            vector = self.FindFeatureVector(item["imagePath"], featureStore, methodName)
            if vector is not None:
                galleryVectors.append(vector)
                galleryLabels.append(item["animalId"])
                galleryPaths.append(item["imagePath"])

        if not galleryVectors:
            return []

        galleryMatrix = np.vstack(galleryVectors)
        galleryNorms = np.linalg.norm(galleryMatrix, axis=1, keepdims=True)
        galleryNorms[galleryNorms == 0] = 1.0
        galleryMatrix = galleryMatrix / galleryNorms

        misclassificationsList: List[Dict[str, Any]] = []

        for queryItem in testItems:
            queryPath = queryItem["imagePath"]
            trueLabel = queryItem["animalId"]
            queryVector = self.FindFeatureVector(queryPath, featureStore, methodName)
            if queryVector is None:
                continue

            normalizedQuery = queryVector / max(1e-9, float(np.linalg.norm(queryVector)))
            similarityScores = np.dot(galleryMatrix, normalizedQuery)

            bestMatchIndex = int(np.argmax(similarityScores))
            bestMatchScore = float(similarityScores[bestMatchIndex])
            predictedLabel = galleryLabels[bestMatchIndex]
            bestMatchGalleryPath = galleryPaths[bestMatchIndex]

            # Eğer Rank-1 tahmini hatalıysa kaydet
            if predictedLabel != trueLabel:
                # Doğru sınıfın galerideki en iyi benzerlik skorunu bul
                trueClassIndices = [
                    idx for idx, label in enumerate(galleryLabels) if label == trueLabel
                ]
                if trueClassIndices:
                    trueClassBestScore = float(np.max(similarityScores[trueClassIndices]))
                else:
                    trueClassBestScore = 0.0

                scoreMargin = bestMatchScore - trueClassBestScore

                misclassificationsList.append({
                    "queryImagePath": queryPath,
                    "trueAnimalId": trueLabel,
                    "predictedAnimalId": predictedLabel,
                    "matchedGalleryImagePath": bestMatchGalleryPath,
                    "bestSimilarityScore": bestMatchScore,
                    "trueClassBestScore": trueClassBestScore,
                    "scoreMargin": scoreMargin,
                    "method": methodName,
                })

        return misclassificationsList

    def DiagnoseFailureReason(
        self,
        imagePathStr: str,
        species: str = "cattle",
    ) -> Tuple[str, Dict[str, float]]:
        """Görüntüyü analiz ederek yanlış eşleşmenin objektif kök nedenini belirler.

        Args:
            imagePathStr: İncelenecek görüntü dosya yolu.
            species: Hayvan türü.

        Returns:
            Tuple[str, Dict[str, float]]: (Hata kategorisi, hesaplanan sayısal metrikler).
        """
        metrics: Dict[str, float] = {
            "laplacianVariance": 0.0,
            "highlightRatio": 0.0,
            "meanBrightness": 0.0,
            "stdBrightness": 0.0,
            "segmentationFallback": 0.0,
        }

        resolvedPath = self.ResolveImagePath(imagePathStr)
        if resolvedPath is None or not resolvedPath.is_file():
            return CATEGORY_SEGMENTATION, metrics

        try:
            imageArray = ReadImage(resolvedPath)
            if imageArray is None:
                return CATEGORY_SEGMENTATION, metrics

            # Gri seviye dönüşümü
            if len(imageArray.shape) == 3:
                grayMatrix = cv2.cvtColor(imageArray, cv2.COLOR_BGR2GRAY)
            else:
                grayMatrix = imageArray

            # 1. Laplacian Bulanıklık Analizi
            laplacianMatrix = cv2.Laplacian(grayMatrix, cv2.CV_64F)
            laplacianVariance = float(laplacianMatrix.var())
            metrics["laplacianVariance"] = laplacianVariance

            # 2. Aydınlatma ve Kontrast Analizi
            meanBrightness = float(np.mean(grayMatrix))
            stdBrightness = float(np.std(grayMatrix))
            metrics["meanBrightness"] = meanBrightness
            metrics["stdBrightness"] = stdBrightness

            # 3. Aşırı Parıltı / Islak Yansıma (Specular Highlight) Oranı
            highlightPixels = np.sum(grayMatrix >= HIGHLIGHT_BRIGHTNESS_THRESHOLD)
            highlightRatio = float(highlightPixels / max(1, grayMatrix.size))
            metrics["highlightRatio"] = highlightRatio

            # 4. Segmentasyon ve ROI Tespiti Kontrolü
            _, segmentationSuccess, _, detectedBox = self.segmenter.SegmentMuzzleWithDetails(imageArray)
            metrics["segmentationFallback"] = 0.0 if segmentationSuccess else 1.0

            # Kök Neden Öncelik Sıralaması (Karar Ağacı)
            # A. Ciddi bulanıklık veya odak kaybı
            if laplacianVariance < BLUR_VARIANCE_THRESHOLD:
                return CATEGORY_BLUR, metrics

            # B. Aşırı ıslak burun parlaması / flaş patlaması
            if highlightRatio >= HIGHLIGHT_RATIO_THRESHOLD:
                return CATEGORY_SPECULAR, metrics

            # C. Aşırı karanlık/aydınlık veya düşük kontrast
            if (
                meanBrightness < LOW_BRIGHTNESS_THRESHOLD
                or meanBrightness > HIGH_BRIGHTNESS_THRESHOLD
                or stdBrightness < LOW_CONTRAST_STD_THRESHOLD
            ):
                return CATEGORY_EXPOSURE, metrics

            # D. Segmentasyon konturunun yakalanamaması veya fallback
            if not segmentationSuccess:
                return CATEGORY_SEGMENTATION, metrics

            # E. Görüntü kalitesi standartlara uygunsa: Sınıflar arası yüksek doku benzerliği
            return CATEGORY_INTER_CLASS_SIMILARITY, metrics

        except Exception as errorDetails:
            loggerInstance.warning(f"Hata teşhisi sırasında istisna: {errorDetails}")
            return CATEGORY_SEGMENTATION, metrics

    def CategorizeAllMisclassifications(
        self,
        misclassifiedList: List[Dict[str, Any]],
        species: str = "cattle",
    ) -> Tuple[List[Dict[str, Any]], Dict[str, int]]:
        """Hatalı görüntü listesini topluca teşhis edip sınıflandırır."""
        categorizedList: List[Dict[str, Any]] = []
        categoryCounts: Dict[str, int] = {
            CATEGORY_SPECULAR: 0,
            CATEGORY_BLUR: 0,
            CATEGORY_EXPOSURE: 0,
            CATEGORY_SEGMENTATION: 0,
            CATEGORY_INTER_CLASS_SIMILARITY: 0,
        }

        for item in misclassifiedList:
            queryPath = item["queryImagePath"]
            reasonCategory, metrics = self.DiagnoseFailureReason(queryPath, species=species)
            categoryCounts[reasonCategory] = categoryCounts.get(reasonCategory, 0) + 1

            enrichedItem = dict(item)
            enrichedItem["failureCategory"] = reasonCategory
            enrichedItem["laplacianVariance"] = metrics["laplacianVariance"]
            enrichedItem["highlightRatio"] = metrics["highlightRatio"]
            enrichedItem["meanBrightness"] = metrics["meanBrightness"]
            enrichedItem["stdBrightness"] = metrics["stdBrightness"]
            categorizedList.append(enrichedItem)

        return categorizedList, categoryCounts
