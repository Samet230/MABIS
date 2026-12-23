"""ZooID (MABIS) - Klasik Tür Sınıflandırma Öznitelik Çıkarıcısı (Varyant A).

Büyükbaş (sığır) burun aynası ile köpek burun pedi görüntülerini ayırmak için
HOG, çok ölçekli Uniform LBP, GLCM doku matrisi, HSV/Lab renk dağılımı ve
philtrum (orta dikey yarık) gradyan istatistiklerini birleştiren sabit boyutlu
klasik bilgisayarlı görü öznitelik vektörü üretir.
"""

from typing import Final, List, Tuple
import cv2
import numpy as np
from skimage.feature import graycomatrix, graycoprops, hog, local_binary_pattern

SPECIES_CANONICAL_SIZE: Final[int] = 160
DEFAULT_EPSILON: Final[float] = 1e-6
LBP_RADIUS_FINE: Final[int] = 1
LBP_POINTS_FINE: Final[int] = 8
LBP_RADIUS_COARSE: Final[int] = 2
LBP_POINTS_COARSE: Final[int] = 16
GLCM_DISTANCES: Final[List[int]] = [1, 3]
GLCM_ANGLES: Final[List[float]] = [0.0, np.pi / 4.0, np.pi / 2.0, 3.0 * np.pi / 4.0]
GLCM_PROPERTIES: Final[Tuple[str, ...]] = (
    "contrast",
    "dissimilarity",
    "homogeneity",
    "energy",
    "correlation",
)


def _NormalizeHistogram(values: np.ndarray, binCount: int, valueRange: Tuple[float, float]) -> np.ndarray:
    """Verilen kanal değerleri için L1 normalize edilmiş histogram üretir."""
    histogram, _ = np.histogram(values, bins=binCount, range=valueRange)
    histogramFloat = histogram.astype(np.float32)
    totalSum = float(np.sum(histogramFloat))
    if totalSum > DEFAULT_EPSILON:
        histogramFloat /= totalSum
    return histogramFloat


def _ExtractUniformLbpHistogram(grayRegion: np.ndarray, pointsCount: int, radiusPx: int) -> np.ndarray:
    """Belirtilen gri seviye bölge için uniform LBP normalize histogramı döndürür."""
    lbpMap = local_binary_pattern(grayRegion, P=pointsCount, R=radiusPx, method="uniform")
    numBins = pointsCount + 2
    histogram, _ = np.histogram(lbpMap.ravel(), bins=numBins, range=(0, numBins))
    histogramFloat = histogram.astype(np.float32)
    totalSum = float(np.sum(histogramFloat))
    if totalSum > DEFAULT_EPSILON:
        histogramFloat /= totalSum
    return histogramFloat


def _ExtractGlcmFeatures(grayImage: np.ndarray) -> np.ndarray:
    """32 seviyeli gri görüntüden çok mesafeli GLCM doku özniteliklerini çıkarır."""
    quantizedImage = (grayImage // 8).astype(np.uint8)
    coMatrix = graycomatrix(
        quantizedImage,
        distances=GLCM_DISTANCES,
        angles=GLCM_ANGLES,
        levels=32,
        symmetric=True,
        normed=True,
    )
    featureValues: List[float] = []
    for propName in GLCM_PROPERTIES:
        propMatrix = graycoprops(coMatrix, propName)
        meanPerDistance = np.mean(propMatrix, axis=1)
        featureValues.extend(meanPerDistance.astype(np.float32).tolist())
    return np.asarray(featureValues, dtype=np.float32)


def _ExtractColorAndSpatialStats(bgrImage: np.ndarray) -> np.ndarray:
    """Merkez burun bölgesi ve dış çevre şeridi için HSV/Lab istatistiklerini hesaplar."""
    heightPx, widthPx = bgrImage.shape[:2]
    yStart = int(heightPx * 0.22)
    yEnd = int(heightPx * 0.78)
    xStart = int(widthPx * 0.22)
    xEnd = int(widthPx * 0.78)

    centerMask = np.zeros((heightPx, widthPx), dtype=bool)
    centerMask[yStart:yEnd, xStart:xEnd] = True
    borderMask = ~centerMask

    hsvImage = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2HSV)
    labImage = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2LAB)
    combinedChannels = np.concatenate([hsvImage, labImage], axis=2).astype(np.float32)

    centerPixels = combinedChannels[centerMask]
    borderPixels = combinedChannels[borderMask]

    centerMean = np.mean(centerPixels, axis=0)
    centerStd = np.std(centerPixels, axis=0)
    borderMean = np.mean(borderPixels, axis=0)
    borderStd = np.std(borderPixels, axis=0)
    meanDiff = centerMean - borderMean

    centerValueHist = _NormalizeHistogram(hsvImage[yStart:yEnd, xStart:xEnd, 2].ravel(), 8, (0.0, 256.0))
    centerSatHist = _NormalizeHistogram(hsvImage[yStart:yEnd, xStart:xEnd, 1].ravel(), 8, (0.0, 256.0))

    return np.concatenate(
        [
            centerMean,
            centerStd,
            borderMean,
            borderStd,
            meanDiff,
            centerValueHist,
            centerSatHist,
        ]
    ).astype(np.float32)


def _ExtractPhiltrumAndSymmetryFeatures(grayImage: np.ndarray) -> np.ndarray:
    """Köpek philtrum dikey yarığı, yatay simetri ve kenar dağılım oranlarını çıkarır."""
    heightPx, widthPx = grayImage.shape[:2]
    grayFloat = grayImage.astype(np.float32) / 255.0

    # 1. Merkez alt şerit (philtrum bölgesi: dikey vs yatay kenar enerjisi)
    philtrumStrip = grayFloat[int(heightPx * 0.42):int(heightPx * 0.88), int(widthPx * 0.40):int(widthPx * 0.60)]
    sobelVerticalEdges = np.abs(cv2.Sobel(philtrumStrip, cv2.CV_32F, 1, 0, ksize=3))
    sobelHorizontalEdges = np.abs(cv2.Sobel(philtrumStrip, cv2.CV_32F, 0, 1, ksize=3))
    verticalEnergy = float(np.mean(sobelVerticalEdges))
    horizontalEnergy = float(np.mean(sobelHorizontalEdges))
    philtrumRatio = float(verticalEnergy / (horizontalEnergy + DEFAULT_EPSILON))

    # 2. Üst-orta yarım ve alt-orta yarım yatay ayna simetrisi
    leftHalf = grayFloat[:, : widthPx // 2]
    rightHalfFlipped = cv2.flip(grayFloat[:, widthPx - (widthPx // 2) :], 1)
    leftFlat = leftHalf.ravel() - float(np.mean(leftHalf))
    rightFlat = rightHalfFlipped.ravel() - float(np.mean(rightHalfFlipped))
    symmetryDenom = float(np.linalg.norm(leftFlat) * np.linalg.norm(rightFlat)) + DEFAULT_EPSILON
    symmetryCorr = float(np.dot(leftFlat, rightFlat) / symmetryDenom)

    # 3. Merkez vs Dış Kenar Canny yoğunluğu + koyu piksel oranları
    cannyEdges = cv2.Canny(grayImage, 50, 150) > 0
    centerEdges = float(
        np.mean(cannyEdges[int(heightPx * 0.25):int(heightPx * 0.75), int(widthPx * 0.25):int(widthPx * 0.75)])
    )
    outerEdges = float(np.mean(cannyEdges))
    edgeConcentration = float(centerEdges / (outerEdges + DEFAULT_EPSILON))

    centerPatch = grayImage[int(heightPx * 0.25):int(heightPx * 0.75), int(widthPx * 0.25):int(widthPx * 0.75)]
    centerDarkRatio = float(np.mean(centerPatch < 75))
    centerSpecularRatio = float(np.mean(centerPatch > 210))
    centerLaplacianVar = float(np.var(cv2.Laplacian(centerPatch, cv2.CV_32F))) / 1000.0

    return np.asarray(
        [
            verticalEnergy,
            horizontalEnergy,
            philtrumRatio,
            symmetryCorr,
            edgeConcentration,
            centerDarkRatio,
            centerSpecularRatio,
            centerLaplacianVar,
        ],
        dtype=np.float32,
    )


def ExtractSpeciesFeatureVector(imageMatrix: np.ndarray) -> np.ndarray:
    """Tek bir BGR veya gri seviye görselden tür sınıflandırması için öznitelik vektörü çıkarır."""
    if imageMatrix is None or imageMatrix.size == 0:
        raise ValueError("Tür öznitelik çıkarımı için geçersiz veya boş görüntü.")

    if imageMatrix.ndim == 2:
        bgrResized = cv2.cvtColor(
            cv2.resize(imageMatrix, (SPECIES_CANONICAL_SIZE, SPECIES_CANONICAL_SIZE), interpolation=cv2.INTER_AREA),
            cv2.COLOR_GRAY2BGR,
        )
    elif imageMatrix.ndim == 3 and imageMatrix.shape[2] == 4:
        bgrResized = cv2.cvtColor(
            cv2.resize(imageMatrix, (SPECIES_CANONICAL_SIZE, SPECIES_CANONICAL_SIZE), interpolation=cv2.INTER_AREA),
            cv2.COLOR_BGRA2BGR,
        )
    else:
        bgrResized = cv2.resize(
            imageMatrix, (SPECIES_CANONICAL_SIZE, SPECIES_CANONICAL_SIZE), interpolation=cv2.INTER_AREA
        )

    grayResized = cv2.cvtColor(bgrResized, cv2.COLOR_BGR2GRAY)
    grayEqualized = cv2.createCLAHE(clipLimit=2.0, tileGridSize=(8, 8)).apply(grayResized)

    centerStart = int(SPECIES_CANONICAL_SIZE * 0.20)
    centerEnd = int(SPECIES_CANONICAL_SIZE * 0.80)
    centerGray = grayResized[centerStart:centerEnd, centerStart:centerEnd]

    # 1. HOG şekil tanımlayıcısı (576 boyut)
    hogFeatures = hog(
        grayEqualized,
        orientations=9,
        pixels_per_cell=(32, 32),
        cells_per_block=(2, 2),
        block_norm="L2-Hys",
        feature_vector=True,
    ).astype(np.float32)

    # 2. Çok ölçekli Uniform LBP (tam görüntü + merkez ROI = 56 boyut)
    lbpFineFull = _ExtractUniformLbpHistogram(grayResized, LBP_POINTS_FINE, LBP_RADIUS_FINE)
    lbpFineCenter = _ExtractUniformLbpHistogram(centerGray, LBP_POINTS_FINE, LBP_RADIUS_FINE)
    lbpCoarseFull = _ExtractUniformLbpHistogram(grayResized, LBP_POINTS_COARSE, LBP_RADIUS_COARSE)
    lbpCoarseCenter = _ExtractUniformLbpHistogram(centerGray, LBP_POINTS_COARSE, LBP_RADIUS_COARSE)

    # 3. GLCM doku matrisi (10 boyut)
    glcmFeatures = _ExtractGlcmFeatures(grayResized)

    # 4. HSV & Lab renk/yoğunluk istatistikleri (46 boyut)
    colorSpatialFeatures = _ExtractColorAndSpatialStats(bgrResized)

    # 5. Philtrum gradyan, simetri ve kenar dağılımı (8 boyut)
    philtrumSymmetryFeatures = _ExtractPhiltrumAndSymmetryFeatures(grayResized)

    return np.concatenate(
        [
            hogFeatures,
            lbpFineFull,
            lbpFineCenter,
            lbpCoarseFull,
            lbpCoarseCenter,
            glcmFeatures,
            colorSpatialFeatures,
            philtrumSymmetryFeatures,
        ]
    ).astype(np.float32)


def _LoadCatCascadesForFeatures() -> Tuple[cv2.CascadeClassifier | None, cv2.CascadeClassifier | None]:
    """V2 öznitelik çıkarıcısı için OpenCV dahili kedi Haar kaskatlarını yükler."""
    baseCascade = None
    extCascade = None
    if hasattr(cv2, "data") and hasattr(cv2.data, "haarcascades"):
        from pathlib import Path

        cascadeDir = Path(cv2.data.haarcascades)
        basePath = cascadeDir / "haarcascade_frontalcatface.xml"
        extPath = cascadeDir / "haarcascade_frontalcatface_extended.xml"
        if basePath.is_file():
            loadedBase = cv2.CascadeClassifier(str(basePath))
            if not loadedBase.empty():
                baseCascade = loadedBase
        if extPath.is_file():
            loadedExt = cv2.CascadeClassifier(str(extPath))
            if not loadedExt.empty():
                extCascade = loadedExt
    return baseCascade, extCascade


_FEATURE_V2_CAT_CASCADES: Tuple[cv2.CascadeClassifier | None, cv2.CascadeClassifier | None] | None = None


def _ExtractCatVsDogSpatialCues(bgrOriginal: np.ndarray, bgrCanonical: np.ndarray, grayCanonical: np.ndarray) -> np.ndarray:
    """Kedi-köpek-sığır ayrımını güçlendiren çözünürlükten bağımsız klasik uzamsal/Haar sinyalleri (26 boyut)."""
    global _FEATURE_V2_CAT_CASCADES
    if _FEATURE_V2_CAT_CASCADES is None:
        _FEATURE_V2_CAT_CASCADES = _LoadCatCascadesForFeatures()
    baseCascade, extCascade = _FEATURE_V2_CAT_CASCADES

    # NOT: Veri seti çözünürlük/en-boy kısayolunu (shortcut leakage) önlemek için
    # ham görüntü çözünürlüğü ve aspect ratio kasıtlı olarak öznitelik dışındadır.
    heightPx, widthPx = grayCanonical.shape[:2]
    halfH = heightPx // 2
    halfW = widthPx // 2
    # 1. Üst-alt, sol-sağ kenar ve doku dağılımı (üçgen kulaklar üstte, koyu burun pedi alt-ortada)
    cannyEdges = (cv2.Canny(grayCanonical, 50, 150) > 0).astype(np.float32)
    upperEdge = float(np.mean(cannyEdges[:halfH, :]))
    lowerEdge = float(np.mean(cannyEdges[halfH:, :]))
    edgeTopBottomRatio = float(upperEdge / (lowerEdge + DEFAULT_EPSILON))
    upperLeftCornerEdge = float(np.mean(cannyEdges[: int(heightPx * 0.35), : int(widthPx * 0.35)]))
    upperRightCornerEdge = float(np.mean(cannyEdges[: int(heightPx * 0.35), int(widthPx * 0.65) :]))
    lowerCenterDark = float(np.mean(grayCanonical[int(heightPx * 0.45) : int(heightPx * 0.85), int(widthPx * 0.30) : int(widthPx * 0.70)] < 70))
    upperCenterBright = float(np.mean(grayCanonical[: int(heightPx * 0.40), int(widthPx * 0.25) : int(widthPx * 0.75)] > 170))

    # 2. Üst-orta vs alt-orta ve göz bölgesi kontrastı
    eyeBand = grayCanonical[int(heightPx * 0.25) : int(heightPx * 0.55), int(widthPx * 0.15) : int(widthPx * 0.85)]
    snoutBand = grayCanonical[int(heightPx * 0.55) : int(heightPx * 0.90), int(widthPx * 0.25) : int(widthPx * 0.75)]
    eyeMean = float(np.mean(eyeBand)) / 255.0
    eyeStd = float(np.std(eyeBand)) / 255.0
    snoutMean = float(np.mean(snoutBand)) / 255.0
    snoutStd = float(np.std(snoutBand)) / 255.0

    # 3. 3x3 kaba yoğunluk + yerel standart sapma özeti (kürk desenini vs düz burun aynasını yakalar)
    sobelX = cv2.Sobel(grayCanonical, cv2.CV_32F, 1, 0, ksize=3)
    sobelY = cv2.Sobel(grayCanonical, cv2.CV_32F, 0, 1, ksize=3)
    gradMag = np.sqrt(sobelX ** 2 + sobelY ** 2)
    diagEnergy = float(np.mean(np.abs(np.abs(sobelX) - np.abs(sobelY)))) / 255.0
    # 4 kadran ortalama gradyan
    quadTopLeft = float(np.mean(gradMag[:halfH, :halfW])) / 255.0
    quadTopRight = float(np.mean(gradMag[:halfH, halfW:])) / 255.0
    quadBotLeft = float(np.mean(gradMag[halfH:, :halfW])) / 255.0
    quadBotRight = float(np.mean(gradMag[halfH:, halfW:])) / 255.0

    # 4. RGB kanal korelasyon ve ton histogramı (kedi vs köpek burun/tüy farkı)
    hsvCanonical = cv2.cvtColor(bgrCanonical, cv2.COLOR_BGR2HSV)
    hueHist = _NormalizeHistogram(hsvCanonical[:, :, 0].ravel(), 6, (0.0, 180.0))

    # 5. Klasik Haar kedi yüz dedektörü skor sinyalleri (base + extended)
    eqGray = cv2.equalizeHist(grayCanonical)
    minSize = (max(24, int(widthPx * 0.16)), max(24, int(heightPx * 0.16)))
    baseHit = 0.0
    baseArea = 0.0
    extHit = 0.0
    extArea = 0.0
    totalArea = float(widthPx * heightPx)
    if baseCascade is not None:
        baseFaces = baseCascade.detectMultiScale(eqGray, scaleFactor=1.1, minNeighbors=3, minSize=minSize)
        if len(baseFaces) > 0:
            bestBase = max(baseFaces, key=lambda b: b[2] * b[3])
            baseHit = 1.0
            baseArea = float(bestBase[2] * bestBase[3]) / totalArea
    if extCascade is not None:
        extFaces = extCascade.detectMultiScale(eqGray, scaleFactor=1.1, minNeighbors=3, minSize=minSize)
        if len(extFaces) > 0:
            bestExt = max(extFaces, key=lambda b: b[2] * b[3])
            extHit = 1.0
            extArea = float(bestExt[2] * bestExt[3]) / totalArea

    scalarBlock = np.asarray(
        [
            upperEdge,
            lowerEdge,
            edgeTopBottomRatio,
            upperLeftCornerEdge,
            upperRightCornerEdge,
            lowerCenterDark,
            upperCenterBright,
            eyeMean,
            eyeStd,
            snoutMean,
            snoutStd,
            diagEnergy,
            quadTopLeft,
            quadTopRight,
            quadBotLeft,
            quadBotRight,
            baseHit,
            baseArea,
            extHit,
            extArea,
        ],
        dtype=np.float32,
    )
    return np.concatenate([scalarBlock, hueHist]).astype(np.float32)


def ExtractSpeciesFeatureVectorV2(imageMatrix: np.ndarray) -> np.ndarray:
    """v1 özniteliklerine kedi-köpek-sığır ayrımı için çözünürlükten bağımsız uzamsal/Haar sinyalleri ekler (722 boyut)."""
    if imageMatrix is None or imageMatrix.size == 0:
        raise ValueError("Tür öznitelik çıkarımı için geçersiz veya boş görüntü.")

    if imageMatrix.ndim == 2:
        bgrOriginal = cv2.cvtColor(imageMatrix, cv2.COLOR_GRAY2BGR)
    elif imageMatrix.ndim == 3 and imageMatrix.shape[2] == 4:
        bgrOriginal = cv2.cvtColor(imageMatrix, cv2.COLOR_BGRA2BGR)
    else:
        bgrOriginal = imageMatrix

    bgrCanonical = cv2.resize(
        bgrOriginal,
        (SPECIES_CANONICAL_SIZE, SPECIES_CANONICAL_SIZE),
        interpolation=cv2.INTER_AREA,
    )
    grayCanonical = cv2.cvtColor(bgrCanonical, cv2.COLOR_BGR2GRAY)
    v1Vector = ExtractSpeciesFeatureVector(imageMatrix)
    v2Extra = _ExtractCatVsDogSpatialCues(bgrOriginal, bgrCanonical, grayCanonical)
    return np.concatenate([v1Vector, v2Extra]).astype(np.float32)


def ExtractSpeciesFeaturesByVersion(imageMatrix: np.ndarray, featureVersion: str = "species_features_v1") -> np.ndarray:
    """Belirtilen sürüm adına göre uygun klasik tür öznitelik vektörünü üretir."""
    if featureVersion == "species_features_v2":
        return ExtractSpeciesFeatureVectorV2(imageMatrix)
    return ExtractSpeciesFeatureVector(imageMatrix)
