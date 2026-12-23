"""ZooID (MABIS) - Büyükbaş Burun Kirliliği Öznitelik Çıkarıcısı (Varyant A).

Aşama 2 ikili kalite sınıflandırıcısı ('clean_muzzle' vs 'occluded_muzzle') için
saman, yem artığı ve çamur kapanmasını tanımlayan klasik görüntü işleme
özniteliklerini (HSV/Lab, Uniform LBP, GLCM, yön/Hough anizotropisi ve yerel blok
istatistikleri) sabit boyutlu vektör olarak üretir.
"""

from typing import Final, List, Tuple
import cv2
import numpy as np
from skimage.feature import graycomatrix, graycoprops, local_binary_pattern

OCCLUSION_CANONICAL_SIZE: Final[int] = 160
OCCLUSION_EPSILON: Final[float] = 1e-6
LBP_FINE_POINTS: Final[int] = 8
LBP_FINE_RADIUS: Final[int] = 1
LBP_COARSE_POINTS: Final[int] = 16
LBP_COARSE_RADIUS: Final[int] = 2
GLCM_DISTANCES: Final[List[int]] = [1, 3]
GLCM_ANGLES: Final[List[float]] = [0.0, np.pi / 4.0, np.pi / 2.0, 3.0 * np.pi / 4.0]
GLCM_PROPS: Final[Tuple[str, ...]] = (
    "contrast",
    "dissimilarity",
    "homogeneity",
    "energy",
    "correlation",
)
PATCH_GRID_SIZE: Final[int] = 16


def _NormalizedHistogram(values: np.ndarray, binCount: int, valueRange: Tuple[float, float]) -> np.ndarray:
    """Verilen değer dizisinden L1 normalize histogram üretir."""
    histValues, _ = np.histogram(values, bins=binCount, range=valueRange)
    histFloat = histValues.astype(np.float32)
    totalSum = float(np.sum(histFloat))
    if totalSum > OCCLUSION_EPSILON:
        histFloat /= totalSum
    return histFloat


def _UniformLbpHist(grayPatch: np.ndarray, pointsCount: int, radiusPx: int) -> np.ndarray:
    """Uniform LBP normalize histogramı üretir."""
    lbpMap = local_binary_pattern(grayPatch, P=pointsCount, R=radiusPx, method="uniform")
    binsCount = pointsCount + 2
    return _NormalizedHistogram(lbpMap.ravel(), binsCount, (0.0, float(binsCount)))


def _GlcmStats(grayPatch: np.ndarray) -> np.ndarray:
    """32 seviyeye nicemlenmiş gri yama için GLCM doku özetini çıkarır."""
    quantized = (grayPatch // 8).astype(np.uint8)
    coMatrix = graycomatrix(
        quantized,
        distances=GLCM_DISTANCES,
        angles=GLCM_ANGLES,
        levels=32,
        symmetric=True,
        normed=True,
    )
    featureList: List[float] = []
    for propName in GLCM_PROPS:
        propVals = graycoprops(coMatrix, propName)
        featureList.extend(np.mean(propVals, axis=1).astype(np.float32).tolist())
    return np.asarray(featureList, dtype=np.float32)


def _ColorAndBorderContrastStats(bgrImage: np.ndarray) -> np.ndarray:
    """Merkez ve dış şerit HSV/CIE Lab renk dağılımlarını ve histogramlarını çıkarır."""
    heightPx, widthPx = bgrImage.shape[:2]
    yStart = int(heightPx * 0.20)
    yEnd = int(heightPx * 0.80)
    xStart = int(widthPx * 0.20)
    xEnd = int(widthPx * 0.80)

    centerMask = np.zeros((heightPx, widthPx), dtype=bool)
    centerMask[yStart:yEnd, xStart:xEnd] = True
    borderMask = ~centerMask

    hsvImg = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2HSV)
    labImg = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2LAB)
    merged = np.concatenate([hsvImg, labImg], axis=2).astype(np.float32)

    centerPix = merged[centerMask]
    borderPix = merged[borderMask]

    centerMean = np.mean(centerPix, axis=0)
    centerStd = np.std(centerPix, axis=0)
    borderMean = np.mean(borderPix, axis=0)
    borderStd = np.std(borderPix, axis=0)
    meanDiff = centerMean - borderMean

    centerHsv = hsvImg[yStart:yEnd, xStart:xEnd]
    centerLab = labImg[yStart:yEnd, xStart:xEnd]
    hueHist = _NormalizedHistogram(centerHsv[:, :, 0].ravel(), 16, (0.0, 180.0))
    satHist = _NormalizedHistogram(centerHsv[:, :, 1].ravel(), 16, (0.0, 256.0))
    aHist = _NormalizedHistogram(centerLab[:, :, 1].ravel(), 16, (0.0, 256.0))
    bHist = _NormalizedHistogram(centerLab[:, :, 2].ravel(), 16, (0.0, 256.0))

    # Saman / çamur renk yoğunluk oranları
    strawMask = (
        (centerHsv[:, :, 0] >= 12)
        & (centerHsv[:, :, 0] <= 38)
        & (centerHsv[:, :, 1] >= 55)
        & (centerHsv[:, :, 2] >= 90)
    )
    mudMask = (
        (centerLab[:, :, 0] <= 118)
        & (centerLab[:, :, 1] >= 124)
        & (centerLab[:, :, 1] <= 152)
        & (centerLab[:, :, 2] >= 132)
        & (centerLab[:, :, 2] <= 175)
    )
    ratioFeatures = np.asarray(
        [float(np.mean(strawMask)), float(np.mean(mudMask))],
        dtype=np.float32,
    )

    return np.concatenate(
        [
            centerMean,
            centerStd,
            borderMean,
            borderStd,
            meanDiff,
            hueHist,
            satHist,
            aHist,
            bHist,
            ratioFeatures,
        ]
    ).astype(np.float32)


def _DirectionalStrawAndPatchStats(grayImage: np.ndarray) -> np.ndarray:
    """Sobel gradyan yön histogramı, Hough doğru yoğunluğu ve 16x16 blok yama istatistiklerini hesaplar."""
    sobelX = cv2.Sobel(grayImage, cv2.CV_32F, 1, 0, ksize=3)
    sobelY = cv2.Sobel(grayImage, cv2.CV_32F, 0, 1, ksize=3)
    magnitudes = np.hypot(sobelX, sobelY)
    anglesDeg = (np.degrees(np.arctan2(sobelY, sobelX)) + 180.0) % 180.0

    # Ağırlıklı 8-yönlü gradyan histogramı (saman sapları belirli yönlerde keskin tepe oluşturur)
    orientHist, _ = np.histogram(anglesDeg.ravel(), bins=8, range=(0.0, 180.0), weights=magnitudes.ravel())
    orientHistFloat = orientHist.astype(np.float32)
    orientSum = float(np.sum(orientHistFloat))
    if orientSum > OCCLUSION_EPSILON:
        orientHistFloat /= orientSum

    orientAnisotropy = float(np.max(orientHistFloat) - np.min(orientHistFloat))

    cannyEdges = cv2.Canny(grayImage, 55, 160)
    edgeDensity = float(np.mean(cannyEdges > 0))
    lines = cv2.HoughLinesP(cannyEdges, rho=1, theta=np.pi / 180.0, threshold=24, minLineLength=18, maxLineGap=4)
    totalPixels = float(grayImage.shape[0] * grayImage.shape[1])
    totalLineLen = 0.0
    lineCount = 0
    if lines is not None:
        for seg in lines:
            x0, y0, x1, y1 = seg[0]
            totalLineLen += float(np.hypot(x1 - x0, y1 - y0))
            lineCount += 1
    houghDensity = totalLineLen / max(1.0, totalPixels)

    # 16x16 blok standart sapma ve parlaklık yüzdelikleri (lokal çamur/saman lekelerini yakalar)
    laplacian = cv2.Laplacian(grayImage, cv2.CV_64F)
    blocksY = grayImage.shape[0] // PATCH_GRID_SIZE
    blocksX = grayImage.shape[1] // PATCH_GRID_SIZE
    blockStds: List[float] = []
    blockLapVars: List[float] = []
    blockMeans: List[float] = []
    for rowIdx in range(blocksY):
        for colIdx in range(blocksX):
            y0 = rowIdx * PATCH_GRID_SIZE
            x0 = colIdx * PATCH_GRID_SIZE
            grayBlock = grayImage[y0:y0 + PATCH_GRID_SIZE, x0:x0 + PATCH_GRID_SIZE]
            lapBlock = laplacian[y0:y0 + PATCH_GRID_SIZE, x0:x0 + PATCH_GRID_SIZE]
            blockStds.append(float(np.std(grayBlock)))
            blockLapVars.append(float(np.var(lapBlock)))
            blockMeans.append(float(np.mean(grayBlock)))

    percentiles = (10, 25, 50, 75, 90)
    stdPercentiles = np.percentile(blockStds, percentiles).astype(np.float32) if blockStds else np.zeros(5, dtype=np.float32)
    lapPercentiles = np.percentile(blockLapVars, percentiles).astype(np.float32) / 1000.0 if blockLapVars else np.zeros(5, dtype=np.float32)
    meanPercentiles = np.percentile(blockMeans, percentiles).astype(np.float32) / 255.0 if blockMeans else np.zeros(5, dtype=np.float32)

    scalarStats = np.asarray(
        [
            orientAnisotropy,
            edgeDensity,
            houghDensity,
            float(lineCount) / 100.0,
        ],
        dtype=np.float32,
    )

    return np.concatenate(
        [
            orientHistFloat,
            scalarStats,
            stdPercentiles,
            lapPercentiles,
            meanPercentiles,
        ]
    ).astype(np.float32)


def ExtractOcclusionFeatureVector(muzzleBgrRoi: np.ndarray) -> np.ndarray:
    """Merkez sığır burun BGR yamasından sabit boyutlu klasik kirlilik öznitelik vektörü çıkarır."""
    if muzzleBgrRoi is None or muzzleBgrRoi.size == 0:
        raise ValueError("Kirlilik öznitelik çıkarımı için boş görüntü.")

    if muzzleBgrRoi.ndim == 2:
        bgrResized = cv2.cvtColor(
            cv2.resize(muzzleBgrRoi, (OCCLUSION_CANONICAL_SIZE, OCCLUSION_CANONICAL_SIZE), interpolation=cv2.INTER_AREA),
            cv2.COLOR_GRAY2BGR,
        )
    elif muzzleBgrRoi.ndim == 3 and muzzleBgrRoi.shape[2] == 4:
        bgrResized = cv2.cvtColor(
            cv2.resize(muzzleBgrRoi, (OCCLUSION_CANONICAL_SIZE, OCCLUSION_CANONICAL_SIZE), interpolation=cv2.INTER_AREA),
            cv2.COLOR_BGRA2BGR,
        )
    else:
        bgrResized = cv2.resize(
            muzzleBgrRoi, (OCCLUSION_CANONICAL_SIZE, OCCLUSION_CANONICAL_SIZE), interpolation=cv2.INTER_AREA
        )

    grayResized = cv2.cvtColor(bgrResized, cv2.COLOR_BGR2GRAY)
    centerStart = int(OCCLUSION_CANONICAL_SIZE * 0.20)
    centerEnd = int(OCCLUSION_CANONICAL_SIZE * 0.80)
    centerGray = grayResized[centerStart:centerEnd, centerStart:centerEnd]

    colorFeatures = _ColorAndBorderContrastStats(bgrResized)
    lbpFineFull = _UniformLbpHist(grayResized, LBP_FINE_POINTS, LBP_FINE_RADIUS)
    lbpFineCenter = _UniformLbpHist(centerGray, LBP_FINE_POINTS, LBP_FINE_RADIUS)
    lbpCoarseFull = _UniformLbpHist(grayResized, LBP_COARSE_POINTS, LBP_COARSE_RADIUS)
    lbpCoarseCenter = _UniformLbpHist(centerGray, LBP_COARSE_POINTS, LBP_COARSE_RADIUS)
    glcmFeatures = _GlcmStats(grayResized)
    directionalAndPatchFeatures = _DirectionalStrawAndPatchStats(grayResized)

    return np.concatenate(
        [
            colorFeatures,
            lbpFineFull,
            lbpFineCenter,
            lbpCoarseFull,
            lbpCoarseCenter,
            glcmFeatures,
            directionalAndPatchFeatures,
        ]
    ).astype(np.float32)
