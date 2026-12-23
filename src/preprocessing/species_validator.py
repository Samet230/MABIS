import json
from pathlib import Path
import threading
from typing import Any, Dict, Final, List, Optional, Tuple
import cv2
import joblib
import numpy as np

from src.features.species_features import ExtractSpeciesFeaturesByVersion
from src.utils.logger import GetLogger

loggerInstance = GetLogger("SpeciesValidator")

# Sabitler
PROJECT_ROOT: Final[Path] = Path(__file__).resolve().parent.parent.parent
CASCADE_CAT_DEFAULT: Final[Path] = (
    Path(__file__).resolve().parent.parent / "segmentation" / "cascades" / "haarcascade_frontalcatface.xml"
)
DEFAULT_SPECIES_MODEL_PATH: Final[Path] = PROJECT_ROOT / "models" / "species_classifier_v1.joblib"
DEFAULT_SPECIES_OOD_PATH: Final[Path] = PROJECT_ROOT / "models" / "species_ood_v1.joblib"
DEFAULT_SPECIES_META_PATH: Final[Path] = PROJECT_ROOT / "models" / "species_classifier_meta.json"
MIN_CAT_FACE_AREA_RATIO: Final[float] = 0.045
MIN_CAT_CASCADE_NEIGHBORS: Final[int] = 5
DEFAULT_REJECT_DOG_IN_CATTLE: Final[float] = 0.50
DEFAULT_REJECT_CAT_IN_CATTLE: Final[float] = 0.55
DEFAULT_REJECT_CATTLE_IN_DOG: Final[float] = 0.52
DEFAULT_REJECT_CAT_IN_DOG: Final[float] = 0.55
DEFAULT_REJECT_CATTLE_IN_CAT: Final[float] = 0.55
DEFAULT_REJECT_DOG_IN_CAT: Final[float] = 0.55
DEFAULT_OOD_MAX_REC_ERROR: Final[float] = 0.9674
DEFAULT_OOD_MAX_CLASS_DIST: Final[float] = 1.9592
STRICT_CROSS_SPECIES_CONFIDENCE: Final[float] = 0.65
SYNTHETIC_UNIQUE_INTENSITY_MAX: Final[int] = 16

MIN_NOSTRIL_CONTOUR_AREA: Final[float] = 250.0
CATTLE_MUZZLE_MIN_ASPECT_RATIO: Final[float] = 1.25

_MODEL_CACHE_LOCK = threading.Lock()
_CACHED_CLASSIFIER_BUNDLES: Dict[str, Tuple[Any, Dict[str, Any]]] = {}
_CACHED_OOD_BUNDLES: Dict[str, Dict[str, Any]] = {}


def _LoadCachedSpeciesClassifier(
    modelPath: Path,
    metaPath: Path,
) -> Optional[Tuple[Any, Dict[str, Any]]]:
    """Eğitilmiş klasik tür sınıflandırıcıyı ve meta ayarlarını süreç genelinde tek seferde önbelleğe yükler."""
    resolvedModelPath = Path(modelPath).resolve()
    cacheKey = str(resolvedModelPath)

    with _MODEL_CACHE_LOCK:
        if cacheKey in _CACHED_CLASSIFIER_BUNDLES:
            return _CACHED_CLASSIFIER_BUNDLES[cacheKey]

        if not resolvedModelPath.is_file():
            return None

        try:
            classifierObj = joblib.load(resolvedModelPath)
            metaDict: Dict[str, Any] = {
                "classes": ["cattle", "dog"],
                "featureVersion": "species_features_v1",
                "rejectThresholdDogInCattle": DEFAULT_REJECT_DOG_IN_CATTLE,
                "rejectThresholdCattleInDog": DEFAULT_REJECT_CATTLE_IN_DOG,
                "rejectThresholds": {},
            }

            resolvedMetaPath = Path(metaPath).resolve()
            if resolvedMetaPath.is_file():
                loadedMeta = json.loads(resolvedMetaPath.read_text(encoding="utf-8"))
                metaDict.update(loadedMeta)

            bundle = (classifierObj, metaDict)
            _CACHED_CLASSIFIER_BUNDLES[cacheKey] = bundle
            loggerInstance.info(
                f"Klasik tür sınıflandırıcısı yüklendi: {resolvedModelPath.name} "
                f"(classes={metaDict.get('classes')}, features={metaDict.get('featureVersion')}, "
                f"thresholds={metaDict.get('rejectThresholds') or {'dogInCattle': metaDict.get('rejectThresholdDogInCattle'), 'cattleInDog': metaDict.get('rejectThresholdCattleInDog')}})"
            )
            return bundle
        except Exception as loadException:
            loggerInstance.warning(f"Tür sınıflandırıcı modeli yüklenemedi: {loadException}")
            return None


def _LoadCachedSpeciesOodModel(oodModelPath: Path) -> Optional[Dict[str, Any]]:
    """Cansız nesne ve burun dışı sahneleri ayıran PCA altuzay OOD modelini önbelleğe yükler."""
    resolvedOodPath = Path(oodModelPath).resolve()
    cacheKey = str(resolvedOodPath)

    with _MODEL_CACHE_LOCK:
        if cacheKey in _CACHED_OOD_BUNDLES:
            return _CACHED_OOD_BUNDLES[cacheKey]

        if not resolvedOodPath.is_file():
            return None

        try:
            oodBundle = joblib.load(resolvedOodPath)
            _CACHED_OOD_BUNDLES[cacheKey] = oodBundle
            loggerInstance.info(
                f"PCA OOD burun koruma modeli yüklendi: {resolvedOodPath.name} "
                f"(max_rec={oodBundle.get('maxOodRecError')}, max_dist={oodBundle.get('maxOodClassDist')})"
            )
            return oodBundle
        except Exception as loadException:
            loggerInstance.warning(f"OOD modeli yüklenemedi: {loadException}")
            return None


class SpeciesValidator:
    """Klasik bilgisayarlı görü yöntemleriyle görüntüdeki türün seçilen kategoriyle uyuşup uyuşmadığını denetler."""

    def __init__(
        self,
        catCascadePath: Path = CASCADE_CAT_DEFAULT,
        speciesModelPath: Path = DEFAULT_SPECIES_MODEL_PATH,
        speciesMetaPath: Path = DEFAULT_SPECIES_META_PATH,
        speciesOodPath: Path = DEFAULT_SPECIES_OOD_PATH,
    ) -> None:
        """Tür doğrulayıcı nesnesini ve klasik ML/OOD sınıflandırıcılarını başlatır."""
        self.catCascadeClassifier: Optional[cv2.CascadeClassifier] = None
        self.speciesClassifier: Optional[Any] = None
        self.speciesOodBundle: Optional[Dict[str, Any]] = _LoadCachedSpeciesOodModel(speciesOodPath)
        self.rejectThresholdDogInCattle: float = DEFAULT_REJECT_DOG_IN_CATTLE
        self.rejectThresholdCatInCattle: float = DEFAULT_REJECT_CAT_IN_CATTLE
        self.rejectThresholdCattleInDog: float = DEFAULT_REJECT_CATTLE_IN_DOG
        self.rejectThresholdCatInDog: float = DEFAULT_REJECT_CAT_IN_DOG
        self.rejectThresholdCattleInCat: float = DEFAULT_REJECT_CATTLE_IN_CAT
        self.rejectThresholdDogInCat: float = DEFAULT_REJECT_DOG_IN_CAT
        self.classifierClasses: List[str] = ["cattle", "dog"]
        self.featureVersion: str = "species_features_v1"
        self.maxOodRecError: float = float(
            (self.speciesOodBundle or {}).get("maxOodRecError", DEFAULT_OOD_MAX_REC_ERROR)
        )
        self.maxOodClassDist: float = float(
            (self.speciesOodBundle or {}).get("maxOodClassDist", DEFAULT_OOD_MAX_CLASS_DIST)
        )
        self.strictCattleRecMax: float = float(
            (self.speciesOodBundle or {}).get("strictCattleRecMax", self.maxOodRecError)
        )
        self.strictDogRecMax: float = float(
            (self.speciesOodBundle or {}).get("strictDogRecMax", self.maxOodRecError)
        )
        self.strictCatRecMax: float = float(
            (self.speciesOodBundle or {}).get("strictCatRecMax", self.maxOodRecError)
        )

        cachedBundle = _LoadCachedSpeciesClassifier(speciesModelPath, speciesMetaPath)
        if cachedBundle is not None:
            self.speciesClassifier, metaDict = cachedBundle
            self.classifierClasses = list(metaDict.get("classes") or ["cattle", "dog"])
            self.featureVersion = str(metaDict.get("featureVersion") or "species_features_v1")
            thresholdMap = metaDict.get("rejectThresholds") or {}
            self.rejectThresholdDogInCattle = float(
                thresholdMap.get("dogInCattle", metaDict.get("rejectThresholdDogInCattle", DEFAULT_REJECT_DOG_IN_CATTLE))
            )
            self.rejectThresholdCatInCattle = float(thresholdMap.get("catInCattle", DEFAULT_REJECT_CAT_IN_CATTLE))
            self.rejectThresholdCattleInDog = float(
                thresholdMap.get("cattleInDog", metaDict.get("rejectThresholdCattleInDog", DEFAULT_REJECT_CATTLE_IN_DOG))
            )
            self.rejectThresholdCatInDog = float(thresholdMap.get("catInDog", DEFAULT_REJECT_CAT_IN_DOG))
            self.rejectThresholdCattleInCat = float(thresholdMap.get("cattleInCat", DEFAULT_REJECT_CATTLE_IN_CAT))
            self.rejectThresholdDogInCat = float(thresholdMap.get("dogInCat", DEFAULT_REJECT_DOG_IN_CAT))

        resolvedCascade = Path(catCascadePath).resolve()
        if hasattr(cv2, "CascadeClassifier") and resolvedCascade.is_file():
            try:
                classifier = cv2.CascadeClassifier(str(resolvedCascade))
                if not classifier.empty():
                    self.catCascadeClassifier = classifier
                else:
                    loggerInstance.warning(f"Kedi Haar cascade yüklenemedi: {resolvedCascade}")
            except Exception as cascadeException:
                loggerInstance.warning(f"Cascade başlatma hatası: {cascadeException}")
        elif hasattr(cv2, "data") and hasattr(cv2.data, "haarcascades"):
            # OpenCV dahili cascade yedeği
            fallbackPath = Path(cv2.data.haarcascades) / "haarcascade_frontalcatface.xml"
            if fallbackPath.is_file():
                self.catCascadeClassifier = cv2.CascadeClassifier(str(fallbackPath))

    def DetectCatFace(self, imageMatrix: np.ndarray) -> Tuple[bool, float, Optional[Tuple[int, int, int, int]]]:
        """Görüntüde kedi yüzü olup olmadığını Haar cascade ile doğrular.

        Returns:
            Tuple[bool, float, box]: (kedi_var_mi, guven_orani, bounding_box)
        """
        if self.catCascadeClassifier is None or imageMatrix is None:
            return False, 0.0, None

        imageHeight, imageWidth = imageMatrix.shape[:2]
        totalImageArea = float(imageHeight * imageWidth)

        grayImage = (
            imageMatrix
            if imageMatrix.ndim == 2
            else cv2.cvtColor(imageMatrix, cv2.COLOR_BGR2GRAY)
        )
        equalizedGray = cv2.equalizeHist(grayImage)

        try:
            detectedFaces = self.catCascadeClassifier.detectMultiScale(
                equalizedGray,
                scaleFactor=1.1,
                minNeighbors=MIN_CAT_CASCADE_NEIGHBORS,
                minSize=(int(imageWidth * 0.15), int(imageHeight * 0.15)),
            )

            if len(detectedFaces) > 0:
                # En büyük tespit kutusunu seç
                bestFaceBox = max(detectedFaces, key=lambda box: box[2] * box[3])
                faceX, faceY, faceWidth, faceHeight = bestFaceBox
                faceAreaRatio = float((faceWidth * faceHeight) / totalImageArea)

                if faceAreaRatio >= MIN_CAT_FACE_AREA_RATIO:
                    confidenceScore = min(1.0, 0.6 + faceAreaRatio)
                    loggerInstance.debug(f"Kedi yüzü tespit edildi: alan oranı={faceAreaRatio:.2f}")
                    return True, confidenceScore, (faceX, faceY, faceWidth, faceHeight)

        except Exception as detectionException:
            loggerInstance.debug(f"Kedi yüz tespiti sırasında hata: {detectionException}")

        return False, 0.0, None

    def AnalyzeMuzzleAnatomy(self, imageMatrix: np.ndarray) -> Dict[str, Any]:
        """Burun deseni anatomisini (büyükbaş yatay çift delik vs köpek merkezi burun pedi) analiz eder."""
        if imageMatrix is None or imageMatrix.size == 0:
            return {
                "hasDualHorizontalNostrils": False,
                "nostrilSeparationDistance": 0.0,
                "isDogNosePadCandidate": False,
                "significantContourCount": 0,
                "contrastDifference": 0.0,
            }

        try:
            canonicalSize = 320
            resizedMatrix = cv2.resize(imageMatrix, (canonicalSize, canonicalSize))
            grayImage = (
                resizedMatrix
                if resizedMatrix.ndim == 2
                else cv2.cvtColor(resizedMatrix, cv2.COLOR_BGR2GRAY)
            )

            blurredGray = cv2.GaussianBlur(grayImage, (5, 5), 0)

            # 1. Koyu alanları (burun delikleri / burun pedi) segmente et
            meanIntensity = float(np.mean(blurredGray))
            intensityStd = float(np.std(blurredGray))
            darkThreshold = max(15.0, meanIntensity - 0.45 * intensityStd)

            binaryMask = (blurredGray < darkThreshold).astype(np.uint8) * 255
            morphologyKernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
            cleanedMask = cv2.morphologyEx(binaryMask, cv2.MORPH_OPEN, morphologyKernel)

            contoursList, _ = cv2.findContours(
                cleanedMask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE
            )

            significantContours: List[Dict[str, Any]] = []
            minContourArea = float((canonicalSize * canonicalSize) * 0.0015)  # ~150 px

            for contourItem in contoursList:
                contourArea = cv2.contourArea(contourItem)
                if contourArea >= minContourArea:
                    boxX, boxY, boxW, boxH = cv2.boundingRect(contourItem)
                    aspectRatio = float(boxW / max(1, boxH))
                    significantContours.append({
                        "contour": contourItem,
                        "area": contourArea,
                        "box": (boxX, boxY, boxW, boxH),
                        "aspectRatio": aspectRatio,
                        "centerX": float((boxX + boxW / 2.0) / canonicalSize),
                        "centerY": float((boxY + boxH / 2.0) / canonicalSize),
                        "relW": float(boxW / canonicalSize),
                        "relH": float(boxH / canonicalSize),
                        "boxY": boxY,
                    })

            # 2. Fotometrik Kontrast (Merkez vs Yanaklar) ve Doku Varyansı
            boxTop = int(canonicalSize * 0.30)
            boxBottom = int(canonicalSize * 0.70)
            centerRegion = grayImage[boxTop:boxBottom, int(canonicalSize * 0.35):int(canonicalSize * 0.65)]
            leftCheekRegion = grayImage[boxTop:boxBottom, int(canonicalSize * 0.05):int(canonicalSize * 0.30)]
            rightCheekRegion = grayImage[boxTop:boxBottom, int(canonicalSize * 0.70):int(canonicalSize * 0.95)]

            meanCenterIntensity = float(np.mean(centerRegion))
            meanCheekIntensity = float((np.mean(leftCheekRegion) + np.mean(rightCheekRegion)) / 2.0)
            contrastDifference = float(meanCheekIntensity - meanCenterIntensity)
            laplacianVariance = float(np.var(cv2.Laplacian(centerRegion, cv2.CV_64F)))

            # 3. Yatay simetrik iki büyükbaş burun deliği tespiti
            hasDualHorizontalNostrils = False
            nostrilSeparationDistance = 0.0

            # Gerçek burun deliği adayları (kulak/arka plan gölgeleri ve metin satırları elenir)
            maxSceneContourCount = 12
            nostrilCandidates = [
                item for item in significantContours
                if (item["boxY"] > 8)
                and (0.15 <= item["centerY"] <= 0.70)
                and (0.04 <= item["relW"] <= 0.48)
                and (0.03 <= item["relH"] <= 0.75)
                and (item["aspectRatio"] <= 3.5)
            ]

            leftCandidates = [
                candidateItem for candidateItem in nostrilCandidates
                if candidateItem["centerX"] <= 0.35
            ]
            rightCandidates = [
                candidateItem for candidateItem in nostrilCandidates
                if candidateItem["centerX"] >= 0.65
            ]

            if len(significantContours) <= maxSceneContourCount and leftCandidates and rightCandidates:
                for leftCandidate in leftCandidates:
                    for rightCandidate in rightCandidates:
                        horizontalDifference = float(rightCandidate["centerX"] - leftCandidate["centerX"])
                        verticalDifference = float(abs(rightCandidate["centerY"] - leftCandidate["centerY"]))
                        areaRatio = float(
                            max(leftCandidate["area"], rightCandidate["area"])
                            / max(1.0, min(leftCandidate["area"], rightCandidate["area"]))
                        )

                        # Sığır delikleri yatayda geniş ayrık (horizontalDifference >= 0.38), dikeyde hizada ve benzer boyuttadır
                        if horizontalDifference >= 0.38 and verticalDifference <= 0.20 and areaRatio <= 6.0:
                            hasDualHorizontalNostrils = True
                            nostrilSeparationDistance = horizontalDifference
                            break
                    if hasDualHorizontalNostrils:
                        break

            hasSingleLateralNostril = len(leftCandidates) > 0 or len(rightCandidates) > 0

            # 4. Köpek merkezi burun pedi adayları (merkezde belirgin koyu leke)
            centerDarkBlobs = [
                item for item in significantContours
                if (0.35 <= item["centerX"] <= 0.65)
                and (0.20 <= item["centerY"] <= 0.75)
                and (item["relW"] <= 0.50)
                and (item["relH"] <= 0.45)
            ]
            hasCenterDarkBlob = len(centerDarkBlobs) > 0

            # 1. Sığır burun deseni belirteçleri (yatay çift delik veya tek taraflı koyu delik)
            isCattleCandidate = False
            if hasDualHorizontalNostrils:
                isCattleCandidate = True
            elif hasSingleLateralNostril and contrastDifference < -5.0:
                isCattleCandidate = True

            # 2. Köpek burun pedi belirteçleri
            isDogNosePadCandidate = False
            if not hasDualHorizontalNostrils:
                if contrastDifference > 25.0:
                    isDogNosePadCandidate = True
                elif hasCenterDarkBlob and contrastDifference > 18.0 and not hasSingleLateralNostril:
                    isDogNosePadCandidate = True
                elif hasCenterDarkBlob and laplacianVariance < 200.0 and not hasSingleLateralNostril:
                    isDogNosePadCandidate = True

            # 3. Kesin öncelik: Çift yatay burun deliği varsa KÖPEK OLAMAZ
            if hasDualHorizontalNostrils:
                isDogNosePadCandidate = False
                isCattleCandidate = True

            return {
                "hasDualHorizontalNostrils": hasDualHorizontalNostrils,
                "nostrilSeparationDistance": nostrilSeparationDistance,
                "isDogNosePadCandidate": isDogNosePadCandidate,
                "isCattleCandidate": isCattleCandidate,
                "hasSingleLateralNostril": hasSingleLateralNostril,
                "hasCenterDarkBlob": hasCenterDarkBlob,
                "significantContourCount": len(significantContours),
                "contrastDifference": contrastDifference,
                "laplacianVariance": laplacianVariance,
            }

        except Exception as analysisException:
            loggerInstance.warning(f"Anatomi analizi sırasında hata: {analysisException}")
            return {
                "hasDualHorizontalNostrils": False,
                "nostrilSeparationDistance": 0.0,
                "isDogNosePadCandidate": False,
                "isCattleCandidate": False,
                "hasSingleLateralNostril": False,
                "hasCenterDarkBlob": False,
                "significantContourCount": 0,
                "contrastDifference": 0.0,
                "laplacianVariance": 0.0,
            }

    @staticmethod
    def _IsSyntheticGeometricDrawing(imageMatrix: np.ndarray) -> bool:
        """Düz sentetik test poligonlarını gerçek kamera fotoğraflarından ayırt eder."""
        if imageMatrix is None or imageMatrix.size == 0:
            return False
        sampleSidePixels = 96
        gridSplitCount = 6
        histQuantStep = 8
        histBinCount = 32
        maxMedianBlockStd = 1.5
        minTopTwoBinRatio = 0.75

        resizedSample = cv2.resize(
            imageMatrix,
            (sampleSidePixels, sampleSidePixels),
            interpolation=cv2.INTER_NEAREST,
        )
        graySample = (
            resizedSample
            if resizedSample.ndim == 2
            else cv2.cvtColor(resizedSample, cv2.COLOR_BGR2GRAY)
        )
        if int(len(np.unique(graySample))) <= SYNTHETIC_UNIQUE_INTENSITY_MAX:
            return True

        # JPEG sıkıştırması düz poligon kenarlarında halkalanma üretebilir;
        # blok standart sapması ve baskın 2 histogram kutusu oranı ile düz çizimleri yakala.
        blockRows = np.array_split(graySample, gridSplitCount, axis=0)
        blockStds = [
            float(np.std(subBlock))
            for rowBand in blockRows
            for subBlock in np.array_split(rowBand, gridSplitCount, axis=1)
        ]
        medianBlockStd = float(np.median(blockStds))

        quantizedBins = (graySample // histQuantStep).ravel()
        binCounts = np.bincount(quantizedBins, minlength=histBinCount)
        topTwoRatio = float(np.sort(binCounts)[-2:].sum()) / float(graySample.size)
        return medianBlockStd <= maxMedianBlockStd and topTwoRatio >= minTopTwoBinRatio

    @staticmethod
    def _BuildNeutralMismatchMessage(targetCategoryLabel: str, isCatMode: bool = False) -> str:
        """Cansız nesne veya belirsiz sahnede karşı tür adı vermeden nötr ret mesajı üretir."""
        if isCatMode:
            return (
                f"⚠️ Uyuşmazlık: Seçilen '{targetCategoryLabel}' kategorisine uygun bir kedi yüzü "
                "tespit edilemedi. Lütfen yalnızca kedinin yüzünü net şekilde kadraja alın."
            )
        return (
            f"⚠️ Uyuşmazlık: Seçilen '{targetCategoryLabel}' kategorisine uygun bir hayvan burun "
            "deseni tespit edilemedi. Lütfen cansız nesne yerine doğrudan hayvanın burnunu net şekilde kadraja alın."
        )

    def AssessSpeciesAndDistribution(self, imageMatrix: np.ndarray) -> Optional[Dict[str, Any]]:
        """Klasik ML tür olasılıklarını (2 veya 3 sınıf) ve PCA altuzay OOD metriklerini hesaplar."""
        if self.speciesClassifier is None or imageMatrix is None or imageMatrix.size == 0:
            return None
        if self._IsSyntheticGeometricDrawing(imageMatrix):
            return None

        try:
            featureVector = ExtractSpeciesFeaturesByVersion(
                imageMatrix, featureVersion=self.featureVersion
            ).reshape(1, -1)
            probabilities = self.speciesClassifier.predict_proba(featureVector)[0]
            hasCatClass = "cat" in self.classifierClasses and len(probabilities) >= 3
            catIndex = self.classifierClasses.index("cat") if hasCatClass else -1
            cattleIndex = self.classifierClasses.index("cattle") if "cattle" in self.classifierClasses else 0
            dogIndex = self.classifierClasses.index("dog") if "dog" in self.classifierClasses else 1

            assessment: Dict[str, Any] = {
                "hasCatClass": hasCatClass,
                "cattle": float(probabilities[cattleIndex]),
                "dog": float(probabilities[dogIndex]),
                "cat": float(probabilities[catIndex]) if hasCatClass else 0.0,
                "isOutOfDistribution": False,
                "recErrorCattle": 0.0,
                "recErrorDog": 0.0,
                "recErrorCat": 0.0,
                "minRecError": 0.0,
                "minClassDist": 0.0,
            }

            if self.speciesOodBundle is not None:
                scaledVector = self.speciesOodBundle["scaler"].transform(featureVector)
                projCattle = self.speciesOodBundle["pcaCattle"].transform(scaledVector)
                projDog = self.speciesOodBundle["pcaDog"].transform(scaledVector)
                resCattle = scaledVector - self.speciesOodBundle["pcaCattle"].inverse_transform(projCattle)
                resDog = scaledVector - self.speciesOodBundle["pcaDog"].inverse_transform(projDog)

                recErrorCattle = float(np.sqrt(np.mean(resCattle ** 2)))
                recErrorDog = float(np.sqrt(np.mean(resDog ** 2)))
                distCattle = float(np.sqrt(np.mean(projCattle ** 2) + np.mean(resCattle ** 2)))
                distDog = float(np.sqrt(np.mean(projDog ** 2) + np.mean(resDog ** 2)))

                minRecError = min(recErrorCattle, recErrorDog)
                minClassDist = min(distCattle, distDog)
                recErrorCat = 0.0
                if "pcaCat" in self.speciesOodBundle:
                    projCat = self.speciesOodBundle["pcaCat"].transform(scaledVector)
                    resCat = scaledVector - self.speciesOodBundle["pcaCat"].inverse_transform(projCat)
                    recErrorCat = float(np.sqrt(np.mean(resCat ** 2)))
                    distCat = float(np.sqrt(np.mean(projCat ** 2) + np.mean(resCat ** 2)))
                    minRecError = min(minRecError, recErrorCat)
                    minClassDist = min(minClassDist, distCat)

                isOod = (
                    minRecError > self.maxOodRecError
                    or minClassDist > self.maxOodClassDist
                )
                assessment.update({
                    "isOutOfDistribution": isOod,
                    "recErrorCattle": recErrorCattle,
                    "recErrorDog": recErrorDog,
                    "recErrorCat": recErrorCat,
                    "minRecError": minRecError,
                    "minClassDist": minClassDist,
                })

            return assessment
        except Exception as predictException:
            loggerInstance.warning(f"Tür sınıflandırma tahmini başarısız oldu: {predictException}")
            return None

    def PredictSpeciesProbabilities(self, imageMatrix: np.ndarray) -> Optional[Dict[str, float]]:
        """Eğitilmiş klasik ML sınıflandırıcısı ile sığır, köpek ve (varsa) kedi olasılıklarını hesaplar."""
        assessment = self.AssessSpeciesAndDistribution(imageMatrix)
        if assessment is None:
            return None
        probsDict: Dict[str, float] = {
            "cattle": float(assessment["cattle"]),
            "dog": float(assessment["dog"]),
        }
        if assessment.get("hasCatClass"):
            probsDict["cat"] = float(assessment["cat"])
        return probsDict

    def ValidateCategory(
        self,
        imageMatrix: np.ndarray,
        selectedCategory: str,
        selectedSubType: str = "dog",
    ) -> Tuple[bool, str, Optional[str]]:
        """Görüntüyü analiz ederek seçilen kategori ve türe uygunluğunu denetler.

        Args:
            imageMatrix: Girdi görüntüsü.
            selectedCategory: 'cattle' | 'stray'.
            selectedSubType: 'dog' | 'cat'.

        Returns:
            Tuple[bool, str, Optional[str]]:
                - isValid: Görüntü seçilen kategoriye uygun mu?
                - message: Açıklama veya ret gerekçesi.
                - detectedSpecies: Tespit edilen tür ('cat', 'cattle', 'dog', None).
        """
        if imageMatrix is None or imageMatrix.size == 0:
            return False, "Görüntü verisi boş veya geçersiz.", None

        normalizedCategory = selectedCategory.strip().lower()
        normalizedSubType = selectedSubType.strip().lower()

        # 1. Kedi yüzü ve klasik ML + OOD dağılım tahmini
        isCatFace, catConfidence, _ = self.DetectCatFace(imageMatrix)
        speciesAssessment = self.AssessSpeciesAndDistribution(imageMatrix)

        if speciesAssessment is not None:
            hasCatClass = bool(speciesAssessment.get("hasCatClass", False))
            probCattle = float(speciesAssessment["cattle"])
            probDog = float(speciesAssessment["dog"])
            probCat = float(speciesAssessment.get("cat", 0.0))
            isOod = bool(speciesAssessment["isOutOfDistribution"])
            recErrorCattle = float(speciesAssessment["recErrorCattle"])
            recErrorDog = float(speciesAssessment["recErrorDog"])
            recErrorCat = float(speciesAssessment.get("recErrorCat", 0.0))

            if normalizedCategory == "cattle" or "büyükbaş" in normalizedCategory:
                if isOod:
                    return False, self._BuildNeutralMismatchMessage("Büyükbaş"), None
                if (hasCatClass and probCat >= self.rejectThresholdCatInCattle) or (
                    not hasCatClass and isCatFace and catConfidence >= 0.72
                ):
                    return (
                        False,
                        f"⚠️ Tür Uyuşmazlığı: 'Büyükbaş' kategorisinde KEDİ tespit edildi"
                        + (f" (güven %{probCat * 100:.0f})" if hasCatClass else "")
                        + "! Lütfen 'Sokak Hayvanları -> Kedi' kategorisini seçiniz.",
                        "cat",
                    )
                if probDog >= self.rejectThresholdDogInCattle:
                    if recErrorDog <= self.strictDogRecMax and (hasCatClass or probDog >= STRICT_CROSS_SPECIES_CONFIDENCE):
                        return (
                            False,
                            f"⚠️ Tür Uyuşmazlığı: 'Büyükbaş' kategorisinde KÖPEK burnu tespit edildi (güven %{probDog * 100:.0f})! "
                            "Lütfen 'Sokak Hayvanları -> Köpek' kategorisini seçiniz.",
                            "dog",
                        )
                    return False, self._BuildNeutralMismatchMessage("Büyükbaş"), None
                return True, "Büyükbaş burun deseni onaylandı.", "cattle"

            if normalizedCategory == "stray" and "dog" in normalizedSubType:
                if isOod:
                    return False, self._BuildNeutralMismatchMessage("Köpek"), None
                if (hasCatClass and probCat >= self.rejectThresholdCatInDog) or (
                    not hasCatClass and isCatFace and catConfidence >= 0.72
                ):
                    return (
                        False,
                        f"⚠️ Tür Uyuşmazlığı: 'Köpek' kategorisinde KEDİ yüzü tespit edildi"
                        + (f" (güven %{probCat * 100:.0f})" if hasCatClass else "")
                        + "! Lütfen 'Sokak Hayvanları' altındaki 'Kedi (Yüz)' seçeneğini işaretleyiniz.",
                        "cat",
                    )
                if probCattle >= self.rejectThresholdCattleInDog:
                    if recErrorCattle <= self.strictCattleRecMax and (hasCatClass or probCattle >= STRICT_CROSS_SPECIES_CONFIDENCE):
                        return (
                            False,
                            f"⚠️ Tür Uyuşmazlığı: 'Köpek' kategorisinde BÜYÜKBAŞ (sığır) burun deseni tespit edildi (güven %{probCattle * 100:.0f})! "
                            "Lütfen 'Büyükbaş' kategorisini seçiniz.",
                            "cattle",
                        )
                    return False, self._BuildNeutralMismatchMessage("Köpek"), None
                return True, "Köpek burun bölgesi onaylandı.", "dog"

            if normalizedCategory == "stray" and "cat" in normalizedSubType:
                if isOod:
                    return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None
                if hasCatClass:
                    if probCattle >= self.rejectThresholdCattleInCat and probCattle >= probCat:
                        if recErrorCattle <= self.strictCattleRecMax:
                            return (
                                False,
                                f"⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde BÜYÜKBAŞ burun deseni tespit edildi (güven %{probCattle * 100:.0f})! "
                                "Lütfen 'Büyükbaş' kategorisini seçiniz.",
                                "cattle",
                            )
                        return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None
                    if probDog >= self.rejectThresholdDogInCat and probDog >= probCat:
                        if recErrorDog <= self.strictDogRecMax:
                            return (
                                False,
                                f"⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde KÖPEK burnu/yüzü tespit edildi (güven %{probDog * 100:.0f})! "
                                "Lütfen 'Sokak Hayvanları -> Köpek' seçeneğini işaretleyiniz.",
                                "dog",
                            )
                        return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None
                    if probCat >= 0.40 or isCatFace:
                        return True, "Kedi yüz bölgesi onaylandı.", "cat"
                    return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None

                # Geriye dönük 2 sınıflı model yedeği
                if isCatFace:
                    return True, "Kedi yüz bölgesi onaylandı.", "cat"
                if (
                    probCattle >= self.rejectThresholdCattleInDog
                    and recErrorCattle <= self.strictCattleRecMax
                    and probCattle >= STRICT_CROSS_SPECIES_CONFIDENCE
                ):
                    return (
                        False,
                        "⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde BÜYÜKBAŞ burun deseni tespit edildi! "
                        "Lütfen 'Büyükbaş' kategorisini seçiniz.",
                        "cattle",
                    )
                if (
                    probDog >= self.rejectThresholdDogInCattle
                    and recErrorDog <= self.strictDogRecMax
                    and probDog >= STRICT_CROSS_SPECIES_CONFIDENCE
                ):
                    return (
                        False,
                        "⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde KÖPEK burnu/yüzü tespit edildi! "
                        "Lütfen 'Sokak Hayvanları -> Köpek' seçeneğini işaretleyiniz.",
                        "dog",
                    )
                return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None

        # Yedek (Sentetik geometrik şekiller veya model yoksa klasik anatomik kurallar)
        muzzleAnatomy = self.AnalyzeMuzzleAnatomy(imageMatrix)

        isCattleCandidate = muzzleAnatomy["isCattleCandidate"]
        isDogCandidate = muzzleAnatomy["isDogNosePadCandidate"]
        contrastDifference = muzzleAnatomy["contrastDifference"]
        hasDualHorizontalNostrils = muzzleAnatomy["hasDualHorizontalNostrils"]

        # Tür belirleme motoru
        detectedSpecies: Optional[str] = None
        isCat = isCatFace and not isCattleCandidate and not isDogCandidate
        isDog = isDogCandidate and not isCattleCandidate
        isCattle = isCattleCandidate and not isDogCandidate

        if isDogCandidate and isCattleCandidate:
            # Çakışma durumunda çözücü (tie-breaker)
            if hasDualHorizontalNostrils:
                isCattle = True
                isDog = False
            elif contrastDifference > 20.0:
                isDog = True
                isCattle = False
            else:
                isCattle = True
                isDog = False

        if not isCat and not isCattle and not isDog:
            if normalizedCategory == "cattle" or "büyükbaş" in normalizedCategory:
                return False, self._BuildNeutralMismatchMessage("Büyükbaş"), None
            if normalizedCategory == "stray" and "cat" in normalizedSubType:
                return False, self._BuildNeutralMismatchMessage("Kedi", isCatMode=True), None
            return False, self._BuildNeutralMismatchMessage("Köpek"), None

        detectedSpecies = "cat" if isCat else ("cattle" if isCattle else "dog")

        # Durum 1: Büyükbaş seçildiğinde kedi veya köpek yüklenmesi
        if normalizedCategory == "cattle" or "büyükbaş" in normalizedCategory:
            if isCat:
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Büyükbaş' kategorisinde KEDİ yüzü tespit edildi! "
                    "Lütfen 'Sokak Hayvanları -> Kedi' kategorisini seçiniz.",
                    "cat",
                )
            if detectedSpecies == "dog":
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Büyükbaş' kategorisinde KÖPEK burnu tespit edildi! "
                    "Lütfen 'Sokak Hayvanları -> Köpek' kategorisini seçiniz.",
                    "dog",
                )
            return True, "Büyükbaş burun deseni onaylandı.", "cattle"

        # Durum 2: Sokak Hayvanı -> Köpek seçildiğinde kedi veya büyükbaş yüklenmesi
        if normalizedCategory == "stray" and "dog" in normalizedSubType:
            if detectedSpecies == "cat":
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Köpek' kategorisinde KEDİ yüzü tespit edildi! "
                    "Lütfen 'Sokak Hayvanları' altındaki 'Kedi (Yüz)' seçeneğini işaretleyiniz.",
                    "cat",
                )
            if detectedSpecies == "cattle":
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Köpek' kategorisinde BÜYÜKBAŞ (sığır) burun deseni tespit edildi! "
                    "Lütfen 'Büyükbaş' kategorisini seçiniz.",
                    "cattle",
                )
            return True, "Köpek burun/yüz bölgesi onaylandı.", "dog"

        # Durum 3: Sokak Hayvanı -> Kedi seçildiğinde köpek veya büyükbaş yüklenmesi
        if normalizedCategory == "stray" and "cat" in normalizedSubType:
            if detectedSpecies == "cattle":
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde BÜYÜKBAŞ burun deseni tespit edildi! "
                    "Lütfen 'Büyükbaş' kategorisini seçiniz.",
                    "cattle",
                )
            if detectedSpecies == "dog":
                return (
                    False,
                    "⚠️ Tür Uyuşmazlığı: 'Kedi' kategorisinde KÖPEK burnu/yüzü tespit edildi! "
                    "Lütfen 'Sokak Hayvanları -> Köpek' seçeneğini işaretleyiniz.",
                    "dog",
                )
            return True, "Kedi yüz bölgesi onaylandı.", "cat"

        return True, "Tür doğrulaması tamamlandı.", detectedSpecies
