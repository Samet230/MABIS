"""ZooID (MABIS) - Çoklu Kareyle Kayıt Yöneticisi (Multi-Shot Enrollment Manager).

FR-04 standardına uygun olarak bir birey için birden fazla kaliteli kare (N >= 3)
toplar, her birini biyometrik kalite kapısından geçirir, ROI segmentasyonunu ve
ön işlemesini tamamlar, öznitelik vektörlerini çıkarıp galeri veritabanına kaydeder.
Kalitesiz kareleri reddederek tanısal gerekçeleriyle raporlar.
"""

from dataclasses import dataclass, field
import hashlib
from pathlib import Path
from typing import Any, Dict, Final, List, Optional, Tuple, Union
import cv2
import numpy as np
import yaml

from src.database.db_manager import DatabaseManager
from src.enrollment.consistency_checker import (
    CandidateEnrollmentShot,
    ConsistencyAssessmentResult,
    EnrollmentConsistencyChecker,
)
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.features.hybrid_extractor import (
    HYBRID_KEY_ORB_ROI,
    HYBRID_KEY_SIFT_FULL,
    HYBRID_KEY_SIFT_ROI,
    ExtractHybridFeatureBundle,
)
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.quality.gate import QualityAssessmentResult, QualityGate
from src.segmentation.router import SegmentationRouter
from src.utils.config import (
    METHOD_HYBRID,
    METHOD_ORB,
    VALID_FEATURE_METHODS,
    VALID_SPECIES,
)
from src.utils.image_io import ReadImage, ValidateSpecies
from src.utils.logger import GetLogger

loggerInstance = GetLogger("EnrollmentManager")

DEFAULT_ENROLLMENT_CONFIG_PATH: Final[Path] = Path("configs/enrollment.yaml")
DEFAULT_MIN_SHOTS_REQUIRED: Final[int] = 3
DEFAULT_MAX_SHOTS_ALLOWED: Final[int] = 10
DEFAULT_FEATURE_METHOD: Final[str] = METHOD_ORB
DUPLICATE_DHASH_SIDE_HEIGHT: Final[int] = 16
DUPLICATE_DHASH_SIDE_WIDTH: Final[int] = 17
DUPLICATE_THUMB_SIDE_PX: Final[int] = 64
DUPLICATE_MAX_HAMMING_DISTANCE: Final[int] = 8
DUPLICATE_MAX_PIXEL_MAE: Final[float] = 2.5
DUPLICATE_REJECTION_MESSAGE: Final[str] = (
    "Aynı fotoğraf kayıt sırasında birden fazla kez kullanılamaz. "
    "Lütfen hayvanın farklı açıdan bir fotoğrafını ekleyin."
)


@dataclass
class ImageFingerprint:
    """Tekrarlı kayıt karesi tespiti için görüntü özet ve algısal parmak izi."""

    pixelSha256: str
    dhashBits: np.ndarray
    grayThumb64: np.ndarray


def ComputeImageFingerprint(imageMatrix: np.ndarray) -> ImageFingerprint:
    """Görüntünün piksel SHA-256 özeti, 256-bit dHash ve 64x64 gri küçük resmini hesaplar."""
    contiguousImage = np.ascontiguousarray(imageMatrix)
    shapePrefix = f"{contiguousImage.shape}:{contiguousImage.dtype}:".encode("utf-8")
    digestHasher = hashlib.sha256()
    digestHasher.update(shapePrefix)
    digestHasher.update(contiguousImage.tobytes())

    grayImage = (
        cv2.cvtColor(contiguousImage, cv2.COLOR_BGR2GRAY)
        if contiguousImage.ndim == 3
        else contiguousImage
    )
    resizedHashInput = cv2.resize(
        grayImage,
        (DUPLICATE_DHASH_SIDE_WIDTH, DUPLICATE_DHASH_SIDE_HEIGHT),
        interpolation=cv2.INTER_AREA,
    )
    dhashBits = (resizedHashInput[:, 1:] > resizedHashInput[:, :-1]).ravel()
    grayThumb64 = cv2.resize(
        grayImage,
        (DUPLICATE_THUMB_SIDE_PX, DUPLICATE_THUMB_SIDE_PX),
        interpolation=cv2.INTER_AREA,
    ).astype(np.float32)

    return ImageFingerprint(
        pixelSha256=digestHasher.hexdigest(),
        dhashBits=dhashBits,
        grayThumb64=grayThumb64,
    )


def IsDuplicateFingerprint(
    candidateFingerprint: ImageFingerprint,
    existingFingerprints: List[ImageFingerprint],
    maxHammingDistance: int = DUPLICATE_MAX_HAMMING_DISTANCE,
    maxPixelMae: float = DUPLICATE_MAX_PIXEL_MAE,
) -> bool:
    """Aday parmak izinin mevcut kayıt karelerinden biriyle birebir veya kopya olup olmadığını denetler."""
    for existingItem in existingFingerprints:
        if candidateFingerprint.pixelSha256 == existingItem.pixelSha256:
            return True
        hammingDistance = int(np.sum(candidateFingerprint.dhashBits != existingItem.dhashBits))
        if hammingDistance <= maxHammingDistance:
            pixelMae = float(
                np.mean(np.abs(candidateFingerprint.grayThumb64 - existingItem.grayThumb64))
            )
            if pixelMae <= maxPixelMae:
                return True
    return False


@dataclass
class SingleShotAssessment:
    """Tekil bir çekim karesinin değerlendirme ve işleme sonuçları."""

    shotIndex: int
    isQualityPassed: bool
    qualityScore: float
    rejectionReasons: List[str] = field(default_factory=list)
    isSegmentationSuccess: bool = False
    segmentationReason: Optional[str] = None
    isEnrolled: bool = False
    featureShape: Optional[List[int]] = None

    def ToDictionary(self) -> Dict[str, Any]:
        """Sözlük formatına dönüştürür."""
        return {
            "shotIndex": self.shotIndex,
            "isQualityPassed": self.isQualityPassed,
            "qualityScore": round(self.qualityScore, 2),
            "rejectionReasons": self.rejectionReasons,
            "isSegmentationSuccess": self.isSegmentationSuccess,
            "segmentationReason": self.segmentationReason,
            "isEnrolled": self.isEnrolled,
            "featureShape": self.featureShape,
        }


@dataclass
class EnrollmentSummary:
    """Bir hayvanın çoklu kareyle kayıt süreci sonuç özeti."""

    animalId: str
    species: str
    featureMethod: str
    totalShotsSubmitted: int
    acceptedShotsCount: int
    rejectedShotsCount: int
    minShotsRequired: int
    isEnrollmentSuccess: bool
    statusMessage: str
    shotAssessments: List[SingleShotAssessment] = field(default_factory=list)

    def ToDictionary(self) -> Dict[str, Any]:
        """Sözlük formatına dönüştürür."""
        return {
            "animalId": self.animalId,
            "species": self.species,
            "featureMethod": self.featureMethod,
            "totalShotsSubmitted": self.totalShotsSubmitted,
            "acceptedShotsCount": self.acceptedShotsCount,
            "rejectedShotsCount": self.rejectedShotsCount,
            "minShotsRequired": self.minShotsRequired,
            "isEnrollmentSuccess": self.isEnrollmentSuccess,
            "statusMessage": self.statusMessage,
            "shots": [shotItem.ToDictionary() for shotItem in self.shotAssessments],
        }


class EnrollmentManager:
    """Çoklu kare biyometrik kayıt (Multi-Shot Enrollment) sürecini yöneten sınıf."""

    def __init__(
        self,
        configFilePath: Path = DEFAULT_ENROLLMENT_CONFIG_PATH,
        databaseManager: Optional[DatabaseManager] = None,
        qualityGate: Optional[QualityGate] = None,
        segmenterRouter: Optional[SegmentationRouter] = None,
        preprocessor: Optional[ImagePreprocessor] = None,
        featureExtractor: Optional[UnifiedFeatureExtractor] = None,
        matchingEngine: Optional[MatchingEngine] = None,
        consistencyChecker: Optional[EnrollmentConsistencyChecker] = None,
    ) -> None:
        """Kayıt yöneticisini başlatır ve bağımlılıkları bağlar."""
        self.configFilePath = Path(configFilePath).resolve()

        # Konfigürasyonu yükle
        self.minShotsRequired = DEFAULT_MIN_SHOTS_REQUIRED
        self.maxShotsAllowed = DEFAULT_MAX_SHOTS_ALLOWED
        self.defaultFeatureMethod = DEFAULT_FEATURE_METHOD
        self.enforceQualityGate = True
        self.allowFallbackSegmentation = True
        self.allowCattleFallbackSegmentation = False

        self.LoadConfiguration()

        # Bağımlılıkları başlat
        self.databaseManager = databaseManager or DatabaseManager()
        self.qualityGate = qualityGate or QualityGate()
        self.segmenterRouter = segmenterRouter or SegmentationRouter()
        self.preprocessor = preprocessor or ImagePreprocessor.FromConfigFile()
        self.featureExtractor = featureExtractor or UnifiedFeatureExtractor()
        self.matchingEngine = matchingEngine or MatchingEngine(
            databaseManager=self.databaseManager
        )
        self.consistencyChecker = consistencyChecker or EnrollmentConsistencyChecker(
            configFilePath=self.configFilePath,
            matchingEngine=self.matchingEngine,
            featureExtractor=self.featureExtractor,
        )

    def LoadConfiguration(self) -> None:
        """YAML konfigürasyon dosyasından kayıt parametrelerini yükler."""
        if not self.configFilePath.is_file():
            loggerInstance.warning(
                f"Kayıt konfigürasyon dosyası bulunamadı ({self.configFilePath}), varsayılanlar devrede."
            )
            return

        try:
            with open(self.configFilePath, "r", encoding="utf-8") as yamlFile:
                yamlData: Dict[str, Any] = yaml.safe_load(yamlFile) or {}

            enrollConfig = yamlData.get("enrollment", {})
            self.minShotsRequired = int(
                enrollConfig.get("min_shots_required", DEFAULT_MIN_SHOTS_REQUIRED)
            )
            self.maxShotsAllowed = int(
                enrollConfig.get("max_shots_allowed", DEFAULT_MAX_SHOTS_ALLOWED)
            )
            self.defaultFeatureMethod = str(
                enrollConfig.get("default_feature_method", DEFAULT_FEATURE_METHOD)
            ).lower()
            self.enforceQualityGate = bool(
                enrollConfig.get("enforce_quality_gate", True)
            )
            self.allowFallbackSegmentation = bool(
                enrollConfig.get("allow_fallback_segmentation", True)
            )
            self.allowCattleFallbackSegmentation = bool(
                enrollConfig.get("allow_cattle_fallback_segmentation", False)
            )
            loggerInstance.debug(
                f"Kayıt konfigürasyonu yüklendi: Min={self.minShotsRequired}, Max={self.maxShotsAllowed}, Yöntem={self.defaultFeatureMethod}"
            )
        except Exception as configException:
            loggerInstance.error(
                f"Konfigürasyon okunurken hata oluştu: {configException}. Varsayılanlar devrede."
            )

    def ProcessSingleShot(
        self,
        imageMatrix: np.ndarray,
        speciesName: str,
        shotIndex: int,
        featureMethod: str,
    ) -> Tuple[Optional[np.ndarray], SingleShotAssessment]:
        """Tekil bir kareyi işler (kalite, segmentasyon, ön işleme, öznitelik çıkarımı)."""
        primaryFeature, shotRecord, _ = self.ProcessSingleShotWithAux(
            imageMatrix=imageMatrix,
            speciesName=speciesName,
            shotIndex=shotIndex,
            featureMethod=featureMethod,
        )
        return primaryFeature, shotRecord

    def ProcessSingleShotWithAux(
        self,
        imageMatrix: np.ndarray,
        speciesName: str,
        shotIndex: int,
        featureMethod: str,
    ) -> Tuple[Optional[np.ndarray], SingleShotAssessment, Optional[Dict[str, np.ndarray]]]:
        """Tekil bir kareyi işler; hibrit modda ana ORB yanında yardımcı SIFT tanımlayıcılarını da döndürür."""
        primaryFeature, shotRecord, auxFeaturesMap, _ = self._ProcessSingleShotWithRoi(
            imageMatrix=imageMatrix,
            speciesName=speciesName,
            shotIndex=shotIndex,
            featureMethod=featureMethod,
        )
        return primaryFeature, shotRecord, auxFeaturesMap

    def _ProcessSingleShotWithRoi(
        self,
        imageMatrix: np.ndarray,
        speciesName: str,
        shotIndex: int,
        featureMethod: str,
    ) -> Tuple[
        Optional[np.ndarray],
        SingleShotAssessment,
        Optional[Dict[str, np.ndarray]],
        Optional[np.ndarray],
    ]:
        """Tekil kareyi işler ve tutarlılık denetimi için ön işlenmiş ROI matrisini de döndürür."""
        if imageMatrix is None or imageMatrix.size == 0:
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=False,
                qualityScore=0.0,
                rejectionReasons=["Görüntü verisi boş veya okunamadı."],
            ), None, None

        # 1. Biyometrik Kalite Kapısı Denetimi
        assessmentResult: QualityAssessmentResult = self.qualityGate.AssessQuality(
            imageMatrix,
            speciesName=speciesName
        )
        if self.enforceQualityGate and not assessmentResult.isPassed:
            loggerInstance.warning(
                f"Kare #{shotIndex} kalite kapısından elendi: {assessmentResult.rejectionReasons}"
            )
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=False,
                qualityScore=assessmentResult.blurScore,
                rejectionReasons=assessmentResult.rejectionReasons,
            ), None, None

        # 2. ROI Segmentasyonu
        try:
            (
                roiMatrix,
                segmentSuccess,
                segmentReason,
            ) = self.segmenterRouter.SegmentRoiWithStatus(imageMatrix, speciesName)
        except Exception as segmentError:
            loggerInstance.error(f"Kare #{shotIndex} segmentasyon hatası: {segmentError}")
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=assessmentResult.isPassed,
                qualityScore=assessmentResult.blurScore,
                rejectionReasons=[f"Segmentasyon başarısız: {segmentError}"],
                isSegmentationSuccess=False,
                segmentationReason=str(segmentError),
            ), None, None

        effectiveAllowFallback = (
            self.allowCattleFallbackSegmentation
            if speciesName.strip().lower() == "cattle"
            else self.allowFallbackSegmentation
        )
        if not segmentSuccess and not effectiveAllowFallback:
            loggerInstance.warning(
                f"Kare #{shotIndex} belirgin kontur bulunamadığı için elendi."
            )
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=assessmentResult.isPassed,
                qualityScore=assessmentResult.blurScore,
                rejectionReasons=["Burun konturu tespit edilemedi."],
                isSegmentationSuccess=False,
                segmentationReason=segmentReason,
            ), None, None

        # 3. Ön İşleme (CLAHE + Medyan Filtre)
        try:
            preprocessedRoi = self.preprocessor.ProcessImage(roiMatrix)
        except Exception as preprocessError:
            loggerInstance.error(f"Kare #{shotIndex} ön işleme hatası: {preprocessError}")
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=assessmentResult.isPassed,
                qualityScore=assessmentResult.blurScore,
                rejectionReasons=[f"Ön işleme başarısız: {preprocessError}"],
                isSegmentationSuccess=segmentSuccess,
                segmentationReason=segmentReason,
            ), None, None

        # 4. Öznitelik Çıkarımı
        auxFeaturesMap: Optional[Dict[str, np.ndarray]] = None
        try:
            if featureMethod == METHOD_HYBRID:
                hybridBundle = ExtractHybridFeatureBundle(
                    originalBgrImage=imageMatrix,
                    preprocessedRoi=preprocessedRoi,
                    preprocessor=self.preprocessor,
                    featureExtractor=self.featureExtractor,
                )
                extractedFeature = hybridBundle[HYBRID_KEY_ORB_ROI]
                auxFeaturesMap = {
                    HYBRID_KEY_SIFT_ROI: hybridBundle[HYBRID_KEY_SIFT_ROI],
                    HYBRID_KEY_SIFT_FULL: hybridBundle[HYBRID_KEY_SIFT_FULL],
                }
            else:
                extractedFeature = self.featureExtractor.ExtractFeatures(
                    preprocessedRoi, method=featureMethod
                )
        except Exception as extractError:
            loggerInstance.error(f"Kare #{shotIndex} öznitelik çıkarma hatası: {extractError}")
            return None, SingleShotAssessment(
                shotIndex=shotIndex,
                isQualityPassed=assessmentResult.isPassed,
                qualityScore=assessmentResult.blurScore,
                rejectionReasons=[f"Öznitelik çıkarma başarısız: {extractError}"],
                isSegmentationSuccess=segmentSuccess,
                segmentationReason=segmentReason,
            ), None, None

        featureShapeList = list(extractedFeature.shape)
        shotRecord = SingleShotAssessment(
            shotIndex=shotIndex,
            isQualityPassed=assessmentResult.isPassed,
            qualityScore=assessmentResult.blurScore,
            rejectionReasons=[],
            isSegmentationSuccess=segmentSuccess,
            segmentationReason=segmentReason or "Başarılı",
            isEnrolled=True,
            featureShape=featureShapeList,
        )

        return extractedFeature, shotRecord, auxFeaturesMap, preprocessedRoi

    def EnrollAnimal(
        self,
        animalId: str,
        speciesName: str,
        imageList: List[np.ndarray],
        metadataDict: Optional[Dict[str, Any]] = None,
        featureMethod: Optional[str] = None,
    ) -> EnrollmentSummary:
        """Bir hayvanın birden fazla karesini işler ve galeri kaydını oluşturur.

        Args:
            animalId: Hayvanın tekil kimliği / küpe numarası.
            speciesName: Hayvan türü ('cattle', 'dog', 'cat').
            imageList: İşlenecek görüntü matrisleri listesi.
            metadataDict: İsteğe bağlı ek metaveriler (ahır adı, konum vb.).
            featureMethod: İsteğe bağlı öznitelik yöntemi; belirtilmezse varsayılan.

        Returns:
            EnrollmentSummary: Çoklu kare kayıt süreci ayrıntılı özeti.
        """
        if not animalId or not isinstance(animalId, str) or not animalId.strip():
            raise ValueError("Geçersiz veya boş animalId.")

        if not ValidateSpecies(speciesName):
            raise ValueError(
                f"Geçersiz tür '{speciesName}'. Desteklenenler: {VALID_SPECIES}"
            )

        cleanAnimalId = animalId.strip()
        cleanSpecies = speciesName.strip().lower()
        activeMethod = (
            featureMethod.strip().lower()
            if featureMethod
            else self.defaultFeatureMethod
        )

        if activeMethod not in VALID_FEATURE_METHODS:
            raise ValueError(
                f"Desteklenmeyen öznitelik yöntemi: '{activeMethod}'. Desteklenenler: {VALID_FEATURE_METHODS}"
            )

        if not imageList:
            return EnrollmentSummary(
                animalId=cleanAnimalId,
                species=cleanSpecies,
                featureMethod=activeMethod,
                totalShotsSubmitted=0,
                acceptedShotsCount=0,
                rejectedShotsCount=0,
                minShotsRequired=self.minShotsRequired,
                isEnrollmentSuccess=False,
                statusMessage="Kayıt için hiçbir görüntü sunulmadı.",
            )

        limitedImages = imageList[: self.maxShotsAllowed]
        totalSubmittedCount = len(limitedImages)

        shotAssessmentsList: List[SingleShotAssessment] = []
        acceptedFeaturesList: List[
            Tuple[np.ndarray, SingleShotAssessment, Optional[Dict[str, np.ndarray]]]
        ] = []
        consistencyCandidates: List[CandidateEnrollmentShot] = []
        acceptedFingerprints: List[ImageFingerprint] = []

        loggerInstance.info(
            f"Birey '{cleanAnimalId}' ({cleanSpecies}) için çoklu kare kayıt başlatılıyor ({totalSubmittedCount} kare)..."
        )

        for shotIndex, candidateImage in enumerate(limitedImages, start=1):
            candidateFingerprint: Optional[ImageFingerprint] = None
            if candidateImage is not None and candidateImage.size > 0:
                candidateFingerprint = ComputeImageFingerprint(candidateImage)
                if IsDuplicateFingerprint(candidateFingerprint, acceptedFingerprints):
                    loggerInstance.warning(
                        f"Kare #{shotIndex} tekrarlı fotoğraf olduğu için reddedildi ({cleanAnimalId})."
                    )
                    shotAssessmentsList.append(
                        SingleShotAssessment(
                            shotIndex=shotIndex,
                            isQualityPassed=False,
                            qualityScore=0.0,
                            rejectionReasons=[DUPLICATE_REJECTION_MESSAGE],
                        )
                    )
                    continue

            (
                featureVector,
                shotAssessment,
                auxFeaturesMap,
                preprocessedRoi,
            ) = self._ProcessSingleShotWithRoi(
                imageMatrix=candidateImage,
                speciesName=cleanSpecies,
                shotIndex=shotIndex,
                featureMethod=activeMethod,
            )
            shotAssessmentsList.append(shotAssessment)

            if featureVector is not None and shotAssessment.isEnrolled:
                acceptedFeaturesList.append((featureVector, shotAssessment, auxFeaturesMap))
                if preprocessedRoi is not None and candidateImage is not None:
                    consistencyCandidates.append(
                        CandidateEnrollmentShot(
                            shotIndex=shotIndex,
                            originalImage=candidateImage,
                            preprocessedRoi=preprocessedRoi,
                            primaryFeature=featureVector,
                            auxFeaturesMap=auxFeaturesMap,
                        )
                    )
                if candidateFingerprint is not None:
                    acceptedFingerprints.append(candidateFingerprint)

        # Kayıt içi aynı-birey biyometrik tutarlılık denetimi (bağlı graf)
        consistencyFailureMessage: Optional[str] = None
        if (
            self.consistencyChecker is not None
            and self.consistencyChecker.enabled
            and len(consistencyCandidates) >= 2
        ):
            consistencyResult: ConsistencyAssessmentResult = (
                self.consistencyChecker.EvaluateShotConsistency(
                    candidateShots=consistencyCandidates,
                    speciesName=cleanSpecies,
                    featureMethod=activeMethod,
                    minShotsRequired=self.minShotsRequired,
                )
            )
            if consistencyResult.outlierShotIndices:
                outlierSet = set(consistencyResult.outlierShotIndices)
                filteredEntries: List[
                    Tuple[np.ndarray, SingleShotAssessment, Optional[Dict[str, np.ndarray]]]
                ] = []
                for featureVec, assessmentObj, auxMap in acceptedFeaturesList:
                    if assessmentObj.shotIndex in outlierSet:
                        assessmentObj.isEnrolled = False
                        outlierMsg = consistencyResult.shotRejectionMessages.get(
                            assessmentObj.shotIndex
                        )
                        if outlierMsg:
                            assessmentObj.rejectionReasons.append(outlierMsg)
                    else:
                        filteredEntries.append((featureVec, assessmentObj, auxMap))
                acceptedFeaturesList = filteredEntries

            if not consistencyResult.isConsistent:
                consistencyFailureMessage = consistencyResult.summaryMessage

        acceptedCount = len(acceptedFeaturesList)
        rejectedCount = totalSubmittedCount - acceptedCount

        # Asgari kare sayısı kontrolü
        isSuccess = (consistencyFailureMessage is None) and (acceptedCount >= self.minShotsRequired)

        if isSuccess:
            # Kabul edilen tüm tutarlı kareleri veritabanına kaydet
            baseMetadata = metadataDict.copy() if metadataDict else {}
            baseMetadata["enrollmentMode"] = "multi_shot"
            baseMetadata["featureMethod"] = activeMethod
            baseMetadata["totalAcceptedShots"] = acceptedCount

            for featureVector, assessment, auxFeaturesMap in acceptedFeaturesList:
                shotMetadata = baseMetadata.copy()
                shotMetadata["shotIndex"] = assessment.shotIndex
                shotMetadata["qualityScore"] = assessment.qualityScore

                self.databaseManager.RegisterAnimal(
                    animalId=cleanAnimalId,
                    speciesName=cleanSpecies,
                    featureVector=featureVector,
                    metadataDict=shotMetadata,
                    auxFeatures=auxFeaturesMap,
                )

            statusMessage = (
                f"Kayıt başarılı: {acceptedCount}/{totalSubmittedCount} kaliteli ve tutarlı kare kaydedildi "
                f"(Asgari şart: {self.minShotsRequired})."
            )
            loggerInstance.info(f"'{cleanAnimalId}' kaydı tamamlandı: {statusMessage}")
        elif consistencyFailureMessage is not None:
            statusMessage = consistencyFailureMessage
            loggerInstance.warning(
                f"'{cleanAnimalId}' kaydı aynı-birey tutarlılık kontrolünden geçemedi: {statusMessage}"
            )
        else:
            statusMessage = (
                f"Kayıt reddedildi: Yalnızca {acceptedCount}/{self.minShotsRequired} kaliteli kare sağlandı "
                f"({rejectedCount} kare elendi). Lütfen daha net ve aydınlık çekimler yapınız."
            )
            loggerInstance.warning(
                f"'{cleanAnimalId}' kaydı yetersiz kare nedeniyle tamamlanamadı: {statusMessage}"
            )

        return EnrollmentSummary(
            animalId=cleanAnimalId,
            species=cleanSpecies,
            featureMethod=activeMethod,
            totalShotsSubmitted=totalSubmittedCount,
            acceptedShotsCount=acceptedCount,
            rejectedShotsCount=rejectedCount,
            minShotsRequired=self.minShotsRequired,
            isEnrollmentSuccess=isSuccess,
            statusMessage=statusMessage,
            shotAssessments=shotAssessmentsList,
        )

    def EnrollFromFiles(
        self,
        animalId: str,
        speciesName: str,
        imageFilePaths: List[Path],
        metadataDict: Optional[Dict[str, Any]] = None,
        featureMethod: Optional[str] = None,
    ) -> EnrollmentSummary:
        """Dosya yollarından görüntüleri yükleyip çoklu kare kaydını yürütür."""
        loadedImages: List[np.ndarray] = []
        for filePathItem in imageFilePaths:
            resolvedPath = Path(filePathItem).resolve()
            if not resolvedPath.is_file():
                loggerInstance.warning(f"Dosya bulunamadı: {resolvedPath}")
                continue
            imageMatrix = ReadImage(resolvedPath)
            if imageMatrix is not None:
                loadedImages.append(imageMatrix)

        return self.EnrollAnimal(
            animalId=animalId,
            speciesName=speciesName,
            imageList=loadedImages,
            metadataDict=metadataDict,
            featureMethod=featureMethod,
        )
