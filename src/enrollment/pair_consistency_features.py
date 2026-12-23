"""ZooID (MABIS) - İkili Kayıt İçi Tutarlılık Öznitelik Çıkarıcısı (v2, Varyant A).

Köpek ve kedi çoklu kare kayıtlarında arka plan yanılsamasını (çim, koltuk, duvar) ve
1B marjinal renk sıkışmasını önlemek için tamamen klasik bilgisayarlı görü tabanlı,
simetrik ve çözünürlük kısayolundan arındırılmış ikili benzerlik öznitelikleri üretir:
- Merkez eliptik ön-plan maskeli ortak 3B CIELAB (L*a*b) ve 2B HSV (H*S + V) histogramları
- Yatay aynalama-duyarsız (flip-invariant) 3x3 uzamsal kürk/yüz renk & parlaklık ızgarası
- Ön-plan tüy tonu/parlaklık yüzdelik ve koyu/açık tüy oranı farkları
- Ön-plan vs kenar/arka plan benzerlik ayrımı (fg_sim - bg_sim)
- Yatay aynalama-duyarsız HOG ve çok ölçekli (2x2 / 3x3) uniform LBP benzerlikleri
- Ayrıştırılmış ORB / SIFT_ROI / SIFT_FULL RANSAC ve Lowe oran iyi eşleşme yoğunlukları
"""

from dataclasses import dataclass
from typing import Dict, Final, List, Tuple
import cv2
import numpy as np
from skimage.feature import local_binary_pattern

from src.features.hybrid_extractor import (
    HYBRID_KEY_ORB_ROI,
    HYBRID_KEY_SIFT_FULL,
    HYBRID_KEY_SIFT_ROI,
)
from src.matching.matcher import (
    DEFAULT_RANSAC_REPROJECTION_THRESHOLD,
    MINIMUM_RANSAC_MATCHES,
    ORB_LOWE_RATIO_THRESHOLD,
    ORB_PACKED_DIMENSION,
    SIFT_LOWE_RATIO_THRESHOLD,
    SIFT_PACKED_DIMENSION,
)

CANONICAL_PAIR_SIZE_PX: Final[int] = 128
TEXTURE_SIZE_PX: Final[int] = 96
PAIR_EPSILON: Final[float] = 1e-10
LAB_3D_BINS: Final[Tuple[int, int, int]] = (6, 6, 6)
INNER_LAB_3D_BINS: Final[Tuple[int, int, int]] = (4, 4, 4)
BG_LAB_3D_BINS: Final[Tuple[int, int, int]] = (4, 4, 4)
HSV_H_BINS: Final[int] = 12
HSV_S_BINS: Final[int] = 6
HSV_V_BINS: Final[int] = 12
SPATIAL_GRID_SIDE: Final[int] = 3
LBP_FINE_GRID_SIDE: Final[int] = 3
LBP_COARSE_GRID_SIDE: Final[int] = 2
LBP_UNIFORM_BINS: Final[int] = 10
LBP_RADIUS: Final[int] = 1
LBP_POINTS: Final[int] = 8
DARK_FUR_L_THRESHOLD: Final[float] = 70.0
MID_DARK_L_THRESHOLD: Final[float] = 120.0
LIGHT_FUR_L_THRESHOLD: Final[float] = 180.0
HIGH_SAT_THRESHOLD: Final[float] = 110.0

PAIR_FEATURE_NAMES: Final[Tuple[str, ...]] = (
    # Geometrik / RANSAC + Lowe iyi eşleşme yoğunlukları (14)
    "orbRoiMean",
    "orbRoiMax",
    "orbRoiMin",
    "orbRoiGoodRatio",
    "siftRoiMean",
    "siftRoiMax",
    "siftRoiGoodRatio",
    "siftFullMean",
    "siftFullMax",
    "siftFullGoodRatio",
    "hybridMean",
    "hybridMax",
    "hybridMin",
    "hybridLogScaled",
    # Ön-plan ortak 3B CIELAB & 2B HSV histogram benzerlikleri (8)
    "fgLab3dBhatt",
    "fgLab3dCorr",
    "fgLab3dChi2Sim",
    "innerLab3dBhatt",
    "innerLab3dChi2Sim",
    "fgHs2dBhatt",
    "fgV1dBhatt",
    "fgMinusBgLabBhatt",
    # Aynalama-duyarsız 3x3 uzamsal renk/parlaklık ızgarası (7)
    "gridLabL1SimMaxFlip",
    "gridLabL1SimRaw",
    "gridLabChromaSimMaxFlip",
    "gridLabLightSimMaxFlip",
    "gridLabStdDiff",
    "gridLabMinCellSim",
    "absDiffUpperLowerL",
    # Tüy tonu / parlaklık istatistik farkları (16)
    "absDiffMeanL",
    "absDiffStdL",
    "absDiffP10L",
    "absDiffP50L",
    "absDiffP90L",
    "absDiffDarkRatio",
    "absDiffMidDarkRatio",
    "absDiffLightRatio",
    "absDiffMeanS",
    "absDiffStdS",
    "absDiffHighSatRatio",
    "absDiffMeanA",
    "absDiffMeanB",
    "absDiffStdA",
    "absDiffStdB",
    "absDiffInnerOuterL",
    # Aynalama-duyarsız HOG ve çok ölçekli uniform LBP (6)
    "hogCosineMaxFlip",
    "hogCosineRaw",
    "lbp2x2Chi2MaxFlip",
    "lbp3x3Chi2MaxFlip",
    "lbp3x3MinCellSim",
    "lbpInnerChi2Sim",
)


@dataclass
class LayerMatchStats:
    """Tek bir anahtar nokta katmanı için simetrik RANSAC ve Lowe oran istatistikleri."""

    meanScore: float
    maxScore: float
    minScore: float
    goodMatchRatio: float


@dataclass
class UnaryConsistencySignature:
    """Tekil kare için ön-hesaplanmış klasik renk, uzamsal ızgara ve doku imzası."""

    fgLab3dHist: np.ndarray
    innerLab3dHist: np.ndarray
    bgLab3dHist: np.ndarray
    fgHs2dHist: np.ndarray
    fgV1dHist: np.ndarray
    gridLabMean: np.ndarray
    gridLabMeanFlip: np.ndarray
    gridLabStd: np.ndarray
    gridLabStdFlip: np.ndarray
    toneStats: np.ndarray
    hogVec: np.ndarray
    hogVecFlip: np.ndarray
    lbp2x2Cells: np.ndarray
    lbp2x2CellsFlip: np.ndarray
    lbp3x3Cells: np.ndarray
    lbp3x3CellsFlip: np.ndarray
    lbpInnerHist: np.ndarray


def _BuildEllipticalMasks() -> Tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Ön-plan yüz/baş elipsi, iç burun/yüz elipsi ve arka plan kenar halkası maskelerini üretir."""
    center = (CANONICAL_PAIR_SIZE_PX // 2, CANONICAL_PAIR_SIZE_PX // 2)
    fgMask = np.zeros((CANONICAL_PAIR_SIZE_PX, CANONICAL_PAIR_SIZE_PX), dtype=np.uint8)
    cv2.ellipse(
        fgMask,
        center,
        (int(CANONICAL_PAIR_SIZE_PX * 0.41), int(CANONICAL_PAIR_SIZE_PX * 0.45)),
        0,
        0,
        360,
        255,
        -1,
    )
    innerMask = np.zeros((CANONICAL_PAIR_SIZE_PX, CANONICAL_PAIR_SIZE_PX), dtype=np.uint8)
    cv2.ellipse(
        innerMask,
        center,
        (int(CANONICAL_PAIR_SIZE_PX * 0.25), int(CANONICAL_PAIR_SIZE_PX * 0.29)),
        0,
        0,
        360,
        255,
        -1,
    )
    bgMask = cv2.bitwise_not(fgMask)
    return fgMask, innerMask, bgMask


_FG_MASK, _INNER_MASK, _BG_MASK = _BuildEllipticalMasks()
_FG_BOOL_MASK = _FG_MASK > 0
_INNER_BOOL_MASK = _INNER_MASK > 0
_BG_BOOL_MASK = _BG_MASK > 0


def _CreateHogDescriptor() -> cv2.HOGDescriptor:
    """Sabit 96x96 gri merkez yüz görüntüsü için kompakt klasik HOG tanımlayıcısı oluşturur."""
    return cv2.HOGDescriptor(
        (TEXTURE_SIZE_PX, TEXTURE_SIZE_PX),
        (48, 48),
        (24, 24),
        (24, 24),
        8,
    )


_HOG_DESCRIPTOR = _CreateHogDescriptor()


def _NormalizeHistogram(rawHist: np.ndarray) -> np.ndarray:
    """Histogramı L1 olasılık dağılımına normalize eder."""
    flat = rawHist.astype(np.float32).ravel()
    total = float(np.sum(flat))
    if total <= PAIR_EPSILON:
        return np.zeros_like(flat, dtype=np.float32)
    return (flat / total).astype(np.float32)


def _BhattacharyyaCoeff(histAlpha: np.ndarray, histBeta: np.ndarray) -> float:
    """İki L1-normalize histogram arasında Bhattacharyya katsayısını [0, 1] döndürür."""
    coeff = float(np.sum(np.sqrt(np.maximum(histAlpha, 0.0) * np.maximum(histBeta, 0.0))))
    return float(max(0.0, min(1.0, coeff)))


def _ChiSquareSimilarity(histAlpha: np.ndarray, histBeta: np.ndarray) -> float:
    """İki L1-normalize histogram arasında Ki-Kare tabanlı benzerliği [0, 1] döndürür."""
    denom = histAlpha + histBeta + PAIR_EPSILON
    chiDist = 0.5 * float(np.sum(((histAlpha - histBeta) ** 2) / denom))
    return float(1.0 / (1.0 + max(0.0, chiDist)))


def _HistogramCorrelation(histAlpha: np.ndarray, histBeta: np.ndarray) -> float:
    """İki histogram arasındaki Pearson korelasyonunu [0, 1] aralığına eşler."""
    centeredAlpha = histAlpha - float(np.mean(histAlpha))
    centeredBeta = histBeta - float(np.mean(histBeta))
    denom = float(np.linalg.norm(centeredAlpha) * np.linalg.norm(centeredBeta))
    if denom <= PAIR_EPSILON:
        return 0.0
    corr = float(np.dot(centeredAlpha, centeredBeta) / denom)
    return float(max(0.0, min(1.0, 0.5 * (corr + 1.0))))


def _CosineSimilarity(vecAlpha: np.ndarray, vecBeta: np.ndarray) -> float:
    """İki vektör arasında kosinüs benzerliğini [0, 1] aralığında döndürür."""
    denom = float(np.linalg.norm(vecAlpha) * np.linalg.norm(vecBeta))
    if denom <= PAIR_EPSILON:
        return 0.0
    return float(max(0.0, min(1.0, float(np.dot(vecAlpha, vecBeta) / denom))))


def _ComputeSpatialLabGrid(labImage: np.ndarray) -> Tuple[np.ndarray, np.ndarray]:
    """3x3 uzamsal hücrelerde normalize CIELAB ortalama ve standart sapmalarını çıkarır."""
    cellHeight = CANONICAL_PAIR_SIZE_PX // SPATIAL_GRID_SIDE
    cellWidth = CANONICAL_PAIR_SIZE_PX // SPATIAL_GRID_SIDE
    means: List[np.ndarray] = []
    stds: List[np.ndarray] = []
    for rowIdx in range(SPATIAL_GRID_SIDE):
        for colIdx in range(SPATIAL_GRID_SIDE):
            yStart = rowIdx * cellHeight
            xStart = colIdx * cellWidth
            patch = labImage[
                yStart : yStart + cellHeight,
                xStart : xStart + cellWidth,
            ].astype(np.float32) / 255.0
            means.append(np.mean(patch, axis=(0, 1)))
            stds.append(np.std(patch, axis=(0, 1)))
    return np.stack(means, axis=0).astype(np.float32), np.stack(stds, axis=0).astype(np.float32)


def _ComputeSpatialLbpCells(grayPatch: np.ndarray, gridSide: int) -> np.ndarray:
    """Merkez gri görüntüde gridSide x gridSide uniform LBP histogram matrisi çıkarır."""
    lbpMap = local_binary_pattern(grayPatch, P=LBP_POINTS, R=LBP_RADIUS, method="uniform")
    cellHeight = TEXTURE_SIZE_PX // gridSide
    cellWidth = TEXTURE_SIZE_PX // gridSide
    cellHists: List[np.ndarray] = []
    for rowIdx in range(gridSide):
        for colIdx in range(gridSide):
            yStart = rowIdx * cellHeight
            xStart = colIdx * cellWidth
            cellValues = lbpMap[yStart : yStart + cellHeight, xStart : xStart + cellWidth]
            rawHist, _ = np.histogram(
                cellValues.ravel(),
                bins=LBP_UNIFORM_BINS,
                range=(0, LBP_UNIFORM_BINS),
            )
            cellHists.append(_NormalizeHistogram(rawHist))
    return np.stack(cellHists, axis=0).astype(np.float32)


def _ComputeHogVector(grayPatch: np.ndarray) -> np.ndarray:
    """96x96 gri merkez görüntüden L2-normalize kompakt HOG vektörü çıkarır."""
    descriptor = _HOG_DESCRIPTOR.compute(grayPatch)
    if descriptor is None or descriptor.size == 0:
        return np.zeros(1, dtype=np.float32)
    flat = descriptor.ravel().astype(np.float32)
    norm = float(np.linalg.norm(flat))
    return flat / (norm + PAIR_EPSILON)


def ExtractUnaryConsistencySignature(imageBgr: np.ndarray) -> UnaryConsistencySignature:
    """Tek bir kare için arka plan ayrıştırmalı klasik tutarlılık imzası çıkarır."""
    if imageBgr is None or imageBgr.size == 0:
        raise ValueError("Tutarlılık imzası için boş görüntü verildi.")

    if imageBgr.ndim == 2:
        bgrFrame = cv2.cvtColor(imageBgr, cv2.COLOR_GRAY2BGR)
    else:
        bgrFrame = imageBgr

    resizedBgr = cv2.resize(
        bgrFrame,
        (CANONICAL_PAIR_SIZE_PX, CANONICAL_PAIR_SIZE_PX),
        interpolation=cv2.INTER_AREA,
    )
    flippedBgr = cv2.flip(resizedBgr, 1)

    labImage = cv2.cvtColor(resizedBgr, cv2.COLOR_BGR2LAB)
    labFlip = cv2.cvtColor(flippedBgr, cv2.COLOR_BGR2LAB)
    hsvImage = cv2.cvtColor(resizedBgr, cv2.COLOR_BGR2HSV)

    fgLab3dHist = _NormalizeHistogram(
        cv2.calcHist([labImage], [0, 1, 2], _FG_MASK, list(LAB_3D_BINS), [0, 256, 0, 256, 0, 256])
    )
    innerLab3dHist = _NormalizeHistogram(
        cv2.calcHist(
            [labImage], [0, 1, 2], _INNER_MASK, list(INNER_LAB_3D_BINS), [0, 256, 0, 256, 0, 256]
        )
    )
    bgLab3dHist = _NormalizeHistogram(
        cv2.calcHist(
            [labImage], [0, 1, 2], _BG_MASK, list(BG_LAB_3D_BINS), [0, 256, 0, 256, 0, 256]
        )
    )
    fgHs2dHist = _NormalizeHistogram(
        cv2.calcHist([hsvImage], [0, 1], _FG_MASK, [HSV_H_BINS, HSV_S_BINS], [0, 180, 0, 256])
    )
    fgV1dHist = _NormalizeHistogram(
        cv2.calcHist([hsvImage], [2], _FG_MASK, [HSV_V_BINS], [0, 256])
    )

    gridLabMean, gridLabStd = _ComputeSpatialLabGrid(labImage)
    gridLabMeanFlip, gridLabStdFlip = _ComputeSpatialLabGrid(labFlip)

    # Ön-plan tüy tonu ve parlaklık dağılım istatistikleri [0, 1] ölçeğinde
    fgLabPixels = labImage[_FG_BOOL_MASK].astype(np.float32)
    fgHsvPixels = hsvImage[_FG_BOOL_MASK].astype(np.float32)
    innerLPixels = labImage[_INNER_BOOL_MASK, 0].astype(np.float32)
    bgLPixels = labImage[_BG_BOOL_MASK, 0].astype(np.float32)

    fgL = fgLabPixels[:, 0]
    fgA = fgLabPixels[:, 1]
    fgB = fgLabPixels[:, 2]
    fgS = fgHsvPixels[:, 1]

    upperHalfMeanL = float(np.mean(labImage[16:64, 24:104, 0]))
    lowerHalfMeanL = float(np.mean(labImage[64:112, 24:104, 0]))

    toneStats = np.array(
        [
            float(np.mean(fgL)) / 255.0,
            float(np.std(fgL)) / 255.0,
            float(np.percentile(fgL, 10)) / 255.0,
            float(np.percentile(fgL, 50)) / 255.0,
            float(np.percentile(fgL, 90)) / 255.0,
            float(np.mean(fgL < DARK_FUR_L_THRESHOLD)),
            float(np.mean((fgL >= DARK_FUR_L_THRESHOLD) & (fgL < MID_DARK_L_THRESHOLD))),
            float(np.mean(fgL > LIGHT_FUR_L_THRESHOLD)),
            float(np.mean(fgS)) / 255.0,
            float(np.std(fgS)) / 255.0,
            float(np.mean(fgS > HIGH_SAT_THRESHOLD)),
            float(np.mean(fgA)) / 255.0,
            float(np.mean(fgB)) / 255.0,
            float(np.std(fgA)) / 255.0,
            float(np.std(fgB)) / 255.0,
            (float(np.mean(innerLPixels)) - float(np.mean(bgLPixels))) / 255.0,
            (upperHalfMeanL - lowerHalfMeanL) / 255.0,
        ],
        dtype=np.float32,
    )

    # Merkez yüz kırpımı (arka planı kırp) üzerinde aynalama-duyarsız HOG + LBP
    cropMargin = 16
    centerBgr = resizedBgr[
        cropMargin : CANONICAL_PAIR_SIZE_PX - cropMargin,
        cropMargin : CANONICAL_PAIR_SIZE_PX - cropMargin,
    ]
    centerGray = cv2.cvtColor(centerBgr, cv2.COLOR_BGR2GRAY)
    claheObj = cv2.createCLAHE(clipLimit=2.0, tileGridSize=(4, 4))
    centerGrayEq = claheObj.apply(centerGray)
    centerGrayEqFlip = cv2.flip(centerGrayEq, 1)

    hogVec = _ComputeHogVector(centerGrayEq)
    hogVecFlip = _ComputeHogVector(centerGrayEqFlip)
    lbp2x2Cells = _ComputeSpatialLbpCells(centerGrayEq, LBP_COARSE_GRID_SIDE)
    lbp2x2CellsFlip = _ComputeSpatialLbpCells(centerGrayEqFlip, LBP_COARSE_GRID_SIDE)
    lbp3x3Cells = _ComputeSpatialLbpCells(centerGrayEq, LBP_FINE_GRID_SIDE)
    lbp3x3CellsFlip = _ComputeSpatialLbpCells(centerGrayEqFlip, LBP_FINE_GRID_SIDE)

    innerCrop = centerGrayEq[24:72, 24:72]
    innerLbpMap = local_binary_pattern(innerCrop, P=LBP_POINTS, R=LBP_RADIUS, method="uniform")
    innerRawHist, _ = np.histogram(
        innerLbpMap.ravel(), bins=LBP_UNIFORM_BINS, range=(0, LBP_UNIFORM_BINS)
    )
    lbpInnerHist = _NormalizeHistogram(innerRawHist)

    return UnaryConsistencySignature(
        fgLab3dHist=fgLab3dHist,
        innerLab3dHist=innerLab3dHist,
        bgLab3dHist=bgLab3dHist,
        fgHs2dHist=fgHs2dHist,
        fgV1dHist=fgV1dHist,
        gridLabMean=gridLabMean,
        gridLabMeanFlip=gridLabMeanFlip,
        gridLabStd=gridLabStd,
        gridLabStdFlip=gridLabStdFlip,
        toneStats=toneStats,
        hogVec=hogVec,
        hogVecFlip=hogVecFlip,
        lbp2x2Cells=lbp2x2Cells,
        lbp2x2CellsFlip=lbp2x2CellsFlip,
        lbp3x3Cells=lbp3x3Cells,
        lbp3x3CellsFlip=lbp3x3CellsFlip,
        lbpInnerHist=lbpInnerHist,
    )


def _ScoreSingleDirectionDescriptors(
    queryPacked: np.ndarray,
    candPacked: np.ndarray,
) -> Tuple[float, float]:
    """Tek yönlü (query -> cand) RANSAC güven skoru ve Lowe iyi eşleşme oranını döndürür."""
    if (
        queryPacked is None
        or candPacked is None
        or queryPacked.ndim != 2
        or candPacked.ndim != 2
        or queryPacked.shape[0] < 2
        or candPacked.shape[0] < 2
    ):
        return 0.0, 0.0

    colCount = queryPacked.shape[1]
    if colCount != candPacked.shape[1]:
        return 0.0, 0.0

    if colCount == ORB_PACKED_DIMENSION:
        queryCoords = queryPacked[:, :2]
        candCoords = candPacked[:, :2]
        queryDesc = queryPacked[:, 2:].astype(np.uint8)
        candDesc = candPacked[:, 2:].astype(np.uint8)
        matcher = cv2.BFMatcher(cv2.NORM_HAMMING, crossCheck=False)
        loweThreshold = ORB_LOWE_RATIO_THRESHOLD
    elif colCount == SIFT_PACKED_DIMENSION:
        queryCoords = queryPacked[:, :2]
        candCoords = candPacked[:, :2]
        queryDesc = queryPacked[:, 2:].astype(np.float32)
        candDesc = candPacked[:, 2:].astype(np.float32)
        matcher = cv2.BFMatcher(cv2.NORM_L2, crossCheck=False)
        loweThreshold = SIFT_LOWE_RATIO_THRESHOLD
    else:
        return 0.0, 0.0

    try:
        knnMatches = matcher.knnMatch(queryDesc, candDesc, k=2)
    except Exception:
        return 0.0, 0.0

    goodMatches = []
    for matchPair in knnMatches:
        if len(matchPair) == 2:
            matchFirst, matchSecond = matchPair
            if matchFirst.distance < loweThreshold * matchSecond.distance:
                goodMatches.append(matchFirst)

    totalQueryCount = max(1, queryDesc.shape[0])
    goodRatio = float(len(goodMatches)) / float(totalQueryCount)

    if len(goodMatches) >= MINIMUM_RANSAC_MATCHES:
        sourcePoints = np.float32([queryCoords[item.queryIdx] for item in goodMatches]).reshape(
            -1, 1, 2
        )
        destinationPoints = np.float32(
            [candCoords[item.trainIdx] for item in goodMatches]
        ).reshape(-1, 1, 2)
        _, inlierMask = cv2.findHomography(
            sourcePoints,
            destinationPoints,
            cv2.RANSAC,
            DEFAULT_RANSAC_REPROJECTION_THRESHOLD,
        )
        inlierCount = int(np.sum(inlierMask)) if inlierMask is not None else 0
        confidenceScore = float(inlierCount) / float(totalQueryCount)
    else:
        confidenceScore = float(len(goodMatches)) / float(totalQueryCount * 4.0)

    return confidenceScore, goodRatio


def ComputeSymmetricLayerStats(
    packedAlpha: np.ndarray,
    packedBeta: np.ndarray,
) -> LayerMatchStats:
    """İki anahtar nokta matrisi arasında çift yönlü RANSAC ve Lowe oran istatistikleri hesaplar."""
    scoreFwd, goodFwd = _ScoreSingleDirectionDescriptors(packedAlpha, packedBeta)
    scoreBwd, goodBwd = _ScoreSingleDirectionDescriptors(packedBeta, packedAlpha)
    return LayerMatchStats(
        meanScore=0.5 * (scoreFwd + scoreBwd),
        maxScore=max(scoreFwd, scoreBwd),
        minScore=min(scoreFwd, scoreBwd),
        goodMatchRatio=0.5 * (goodFwd + goodBwd),
    )


def ComputePairwiseGeometryStats(
    bundleAlpha: Dict[str, np.ndarray],
    bundleBeta: Dict[str, np.ndarray],
    hybridWeights: Dict[str, float],
) -> Tuple[LayerMatchStats, LayerMatchStats, LayerMatchStats, float, float, float]:
    """İki hibrit öznitelik paketi için katman bazlı simetrik eşleşme istatistiklerini döndürür."""
    orbStats = ComputeSymmetricLayerStats(
        bundleAlpha.get(HYBRID_KEY_ORB_ROI),
        bundleBeta.get(HYBRID_KEY_ORB_ROI),
    )
    siftRoiStats = ComputeSymmetricLayerStats(
        bundleAlpha.get(HYBRID_KEY_SIFT_ROI),
        bundleBeta.get(HYBRID_KEY_SIFT_ROI),
    )
    siftFullStats = ComputeSymmetricLayerStats(
        bundleAlpha.get(HYBRID_KEY_SIFT_FULL),
        bundleBeta.get(HYBRID_KEY_SIFT_FULL),
    )

    weightMap = {
        HYBRID_KEY_ORB_ROI: float(hybridWeights.get(HYBRID_KEY_ORB_ROI, 0.0)),
        HYBRID_KEY_SIFT_ROI: float(hybridWeights.get(HYBRID_KEY_SIFT_ROI, 0.0)),
        HYBRID_KEY_SIFT_FULL: float(hybridWeights.get(HYBRID_KEY_SIFT_FULL, 0.0)),
    }
    weightSum = sum(weightMap.values())
    if weightSum <= PAIR_EPSILON:
        weightMap = {HYBRID_KEY_ORB_ROI: 0.4, HYBRID_KEY_SIFT_ROI: 0.0, HYBRID_KEY_SIFT_FULL: 0.6}
        weightSum = 1.0

    hybridMean = (
        weightMap[HYBRID_KEY_ORB_ROI] * orbStats.meanScore
        + weightMap[HYBRID_KEY_SIFT_ROI] * siftRoiStats.meanScore
        + weightMap[HYBRID_KEY_SIFT_FULL] * siftFullStats.meanScore
    ) / weightSum
    hybridMax = (
        weightMap[HYBRID_KEY_ORB_ROI] * orbStats.maxScore
        + weightMap[HYBRID_KEY_SIFT_ROI] * siftRoiStats.maxScore
        + weightMap[HYBRID_KEY_SIFT_FULL] * siftFullStats.maxScore
    ) / weightSum
    hybridMin = (
        weightMap[HYBRID_KEY_ORB_ROI] * orbStats.minScore
        + weightMap[HYBRID_KEY_SIFT_ROI] * siftRoiStats.minScore
        + weightMap[HYBRID_KEY_SIFT_FULL] * siftFullStats.minScore
    ) / weightSum

    return orbStats, siftRoiStats, siftFullStats, hybridMean, hybridMax, hybridMin


def _CompareSpatialLabGrids(
    meanAlpha: np.ndarray,
    meanBeta: np.ndarray,
) -> Tuple[float, float, float, float]:
    """3x3 CIELAB ızgarasında toplam, kroma, parlaklık ve en düşük hücre benzerliğini döndürür."""
    cellDiffs = np.abs(meanAlpha - meanBeta)
    cellTotalSims = 1.0 - np.clip(np.mean(cellDiffs, axis=1), 0.0, 1.0)
    cellLightSims = 1.0 - np.clip(cellDiffs[:, 0], 0.0, 1.0)
    cellChromaSims = 1.0 - np.clip(np.mean(cellDiffs[:, 1:3], axis=1), 0.0, 1.0)
    return (
        float(np.mean(cellTotalSims)),
        float(np.mean(cellChromaSims)),
        float(np.mean(cellLightSims)),
        float(np.min(cellTotalSims)),
    )


def _CompareLbpCellGrids(cellsAlpha: np.ndarray, cellsBeta: np.ndarray) -> Tuple[float, float]:
    """Çok hücreli uniform LBP matrislerinde ortalama ve en düşük Ki-Kare benzerliğini döndürür."""
    cellSims = [
        _ChiSquareSimilarity(cellsAlpha[idx], cellsBeta[idx]) for idx in range(cellsAlpha.shape[0])
    ]
    return float(np.mean(cellSims)), float(np.min(cellSims))


def BuildPairConsistencyFeatureVector(
    sigAlpha: UnaryConsistencySignature,
    sigBeta: UnaryConsistencySignature,
    orbStats: LayerMatchStats,
    siftRoiStats: LayerMatchStats,
    siftFullStats: LayerMatchStats,
    hybridMean: float,
    hybridMax: float,
    hybridMin: float,
) -> np.ndarray:
    """İki aday kare için tam simetrik 51 boyutlu klasik tutarlılık vektörü üretir."""
    fgLab3dBhatt = _BhattacharyyaCoeff(sigAlpha.fgLab3dHist, sigBeta.fgLab3dHist)
    fgLab3dCorr = _HistogramCorrelation(sigAlpha.fgLab3dHist, sigBeta.fgLab3dHist)
    fgLab3dChi2Sim = _ChiSquareSimilarity(sigAlpha.fgLab3dHist, sigBeta.fgLab3dHist)
    innerLab3dBhatt = _BhattacharyyaCoeff(sigAlpha.innerLab3dHist, sigBeta.innerLab3dHist)
    innerLab3dChi2Sim = _ChiSquareSimilarity(sigAlpha.innerLab3dHist, sigBeta.innerLab3dHist)
    bgLab3dBhatt = _BhattacharyyaCoeff(sigAlpha.bgLab3dHist, sigBeta.bgLab3dHist)
    fgHs2dBhatt = _BhattacharyyaCoeff(sigAlpha.fgHs2dHist, sigBeta.fgHs2dHist)
    fgV1dBhatt = _BhattacharyyaCoeff(sigAlpha.fgV1dHist, sigBeta.fgV1dHist)
    fgMinusBgLabBhatt = fgLab3dBhatt - bgLab3dBhatt

    rawTotal, rawChroma, rawLight, rawMinCell = _CompareSpatialLabGrids(
        sigAlpha.gridLabMean, sigBeta.gridLabMean
    )
    flipTotal, flipChroma, flipLight, flipMinCell = _CompareSpatialLabGrids(
        sigAlpha.gridLabMean, sigBeta.gridLabMeanFlip
    )
    useFlippedGrid = flipTotal >= rawTotal
    gridLabL1SimMaxFlip = flipTotal if useFlippedGrid else rawTotal
    gridLabChromaSimMaxFlip = flipChroma if useFlippedGrid else rawChroma
    gridLabLightSimMaxFlip = flipLight if useFlippedGrid else rawLight
    gridLabMinCellSim = flipMinCell if useFlippedGrid else rawMinCell
    gridLabStdDiff = float(
        min(
            np.mean(np.abs(sigAlpha.gridLabStd - sigBeta.gridLabStd)),
            np.mean(np.abs(sigAlpha.gridLabStd - sigBeta.gridLabStdFlip)),
        )
    )

    toneDiffs = np.abs(sigAlpha.toneStats - sigBeta.toneStats)

    hogRaw = _CosineSimilarity(sigAlpha.hogVec, sigBeta.hogVec)
    hogFlip = _CosineSimilarity(sigAlpha.hogVec, sigBeta.hogVecFlip)
    hogMaxFlip = max(hogRaw, hogFlip)

    lbp2RawMean, _ = _CompareLbpCellGrids(sigAlpha.lbp2x2Cells, sigBeta.lbp2x2Cells)
    lbp2FlipMean, _ = _CompareLbpCellGrids(sigAlpha.lbp2x2Cells, sigBeta.lbp2x2CellsFlip)
    lbp2x2Chi2MaxFlip = max(lbp2RawMean, lbp2FlipMean)

    lbp3RawMean, lbp3RawMin = _CompareLbpCellGrids(sigAlpha.lbp3x3Cells, sigBeta.lbp3x3Cells)
    lbp3FlipMean, lbp3FlipMin = _CompareLbpCellGrids(sigAlpha.lbp3x3Cells, sigBeta.lbp3x3CellsFlip)
    if lbp3FlipMean >= lbp3RawMean:
        lbp3x3Chi2MaxFlip = lbp3FlipMean
        lbp3x3MinCellSim = lbp3FlipMin
    else:
        lbp3x3Chi2MaxFlip = lbp3RawMean
        lbp3x3MinCellSim = lbp3RawMin

    lbpInnerChi2Sim = _ChiSquareSimilarity(sigAlpha.lbpInnerHist, sigBeta.lbpInnerHist)

    featureVector = np.array(
        [
            orbStats.meanScore,
            orbStats.maxScore,
            orbStats.minScore,
            orbStats.goodMatchRatio,
            siftRoiStats.meanScore,
            siftRoiStats.maxScore,
            siftRoiStats.goodMatchRatio,
            siftFullStats.meanScore,
            siftFullStats.maxScore,
            siftFullStats.goodMatchRatio,
            hybridMean,
            hybridMax,
            hybridMin,
            float(np.log1p(100.0 * max(0.0, hybridMean))),
            fgLab3dBhatt,
            fgLab3dCorr,
            fgLab3dChi2Sim,
            innerLab3dBhatt,
            innerLab3dChi2Sim,
            fgHs2dBhatt,
            fgV1dBhatt,
            fgMinusBgLabBhatt,
            gridLabL1SimMaxFlip,
            rawTotal,
            gridLabChromaSimMaxFlip,
            gridLabLightSimMaxFlip,
            gridLabStdDiff,
            gridLabMinCellSim,
            float(toneDiffs[16]),  # absDiffUpperLowerL
            float(toneDiffs[0]),   # absDiffMeanL
            float(toneDiffs[1]),   # absDiffStdL
            float(toneDiffs[2]),   # absDiffP10L
            float(toneDiffs[3]),   # absDiffP50L
            float(toneDiffs[4]),   # absDiffP90L
            float(toneDiffs[5]),   # absDiffDarkRatio
            float(toneDiffs[6]),   # absDiffMidDarkRatio
            float(toneDiffs[7]),   # absDiffLightRatio
            float(toneDiffs[8]),   # absDiffMeanS
            float(toneDiffs[9]),   # absDiffStdS
            float(toneDiffs[10]),  # absDiffHighSatRatio
            float(toneDiffs[11]),  # absDiffMeanA
            float(toneDiffs[12]),  # absDiffMeanB
            float(toneDiffs[13]),  # absDiffStdA
            float(toneDiffs[14]),  # absDiffStdB
            float(toneDiffs[15]),  # absDiffInnerOuterL
            hogMaxFlip,
            hogRaw,
            lbp2x2Chi2MaxFlip,
            lbp3x3Chi2MaxFlip,
            lbp3x3MinCellSim,
            lbpInnerChi2Sim,
        ],
        dtype=np.float32,
    )
    return np.nan_to_num(featureVector, nan=0.0, posinf=1.0, neginf=-1.0)
