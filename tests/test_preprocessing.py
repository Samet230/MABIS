"""ZooID (MABIS) - Görüntü Ön İşleme Birim Testleri (Test Preprocessing).

Bu modül 'preprocess()' fonksiyonunun determinizmini, girdi/çıktı sözleşmesini
(boyut, kanal, dtype=uint8), yapılandırma dosyasından yüklenmesini ve hata yönetimini test eder.
"""

from pathlib import Path
import cv2
import numpy as np
import pytest

from src.preprocessing.preprocessor import (
    DEFAULT_CONFIG_PATH,
    ImagePreprocessor,
    preprocess,
)


def test_preprocessor_basic_flow():
    """Ön işleme adımlarının BGR görüntü üzerinde doğru çalıştığını test eder."""
    np.random.seed(42)
    syntheticBgr = np.random.randint(0, 256, (200, 200, 3), dtype=np.uint8)

    preprocessedOutput = preprocess(syntheticBgr)

    assert preprocessedOutput is not None
    assert len(preprocessedOutput.shape) == 2
    assert preprocessedOutput.shape == (200, 200)
    assert preprocessedOutput.dtype == np.uint8


def test_preprocessor_grayscale_input():
    """Ön işlemenin doğrudan gri seviye girdiyi de kabul ettiğini test eder."""
    np.random.seed(42)
    syntheticGray = np.random.randint(0, 256, (150, 180), dtype=np.uint8)

    preprocessedOutput = preprocess(syntheticGray)

    assert preprocessedOutput.shape == (150, 180)
    assert preprocessedOutput.dtype == np.uint8


def test_preprocessor_invalid_input():
    """Geçersiz veya boş girdilerde hata fırlatıldığını test eder."""
    preprocessorInstance = ImagePreprocessor()

    with pytest.raises(ValueError):
        preprocessorInstance.ProcessImage(None)

    with pytest.raises(ValueError):
        preprocessorInstance.ProcessImage(np.array([]))


def test_preprocessor_determinism():
    """Aynı girdi ile çağrıldığında sonucun %100 deterministik olduğunu doğrular."""
    np.random.seed(123)
    sampleInputImage = np.random.randint(20, 220, (250, 250, 3), dtype=np.uint8)

    firstPassOutput = preprocess(sampleInputImage)
    secondPassOutput = preprocess(sampleInputImage)
    thirdPassOutput = preprocess(sampleInputImage)

    assert np.array_equal(firstPassOutput, secondPassOutput)
    assert np.array_equal(secondPassOutput, thirdPassOutput)


def test_preprocessor_with_target_dimensions():
    """Hedef boyut belirtildiğinde çıktının tam olarak o boyuta getirildiğini doğrular."""
    np.random.seed(99)
    arbitraryInput = np.random.randint(0, 256, (180, 240, 3), dtype=np.uint8)

    targetWidth = 300
    targetHeight = 300
    preprocessedOutput = preprocess(arbitraryInput, targetDimensions=(targetWidth, targetHeight))

    assert preprocessedOutput.shape == (targetHeight, targetWidth)
    assert preprocessedOutput.dtype == np.uint8


def test_preprocessor_from_config_file():
    """configs/preprocess.yaml dosyasından parametrelerin başarıyla okunduğunu doğrular."""
    preprocessorFromConfig = ImagePreprocessor.FromConfigFile(DEFAULT_CONFIG_PATH)

    assert preprocessorFromConfig.claheClipLimit == 2.0
    assert preprocessorFromConfig.claheTileGridSize == (8, 8)
    assert preprocessorFromConfig.medianKernelSize == 3
    assert preprocessorFromConfig.targetDimensions == (300, 300)

    # Örnek görseli bu nesne ile işle
    sampleInput = np.random.randint(0, 256, (100, 100, 3), dtype=np.uint8)
    outputResult = preprocessorFromConfig.ProcessImage(sampleInput)

    assert outputResult.shape == (300, 300)
    assert outputResult.dtype == np.uint8
    assert preprocessorFromConfig.enableGlareSuppression is True
    assert preprocessorFromConfig.glareValueThreshold == 242
    assert preprocessorFromConfig.glareSaturationThreshold == 45
    assert preprocessorFromConfig.glareMaxAreaRatio == 0.025
    assert preprocessorFromConfig.glareInpaintRadius == 2


def test_preprocessor_suppresses_localized_specular_glare():
    """Islak burun yüzeyindeki yerelleşmiş parlama damlacıklarının bastırıldığını doğrular."""
    np.random.seed(7)
    muzzleTexture = np.random.randint(45, 95, (200, 200, 3), dtype=np.uint8)

    # Küçük yerelleşmiş specular parlama noktaları (alan < %2.5)
    cv2.circle(muzzleTexture, (70, 80), 6, (255, 255, 255), thickness=-1)
    cv2.circle(muzzleTexture, (130, 120), 5, (252, 252, 252), thickness=-1)

    preprocessor = ImagePreprocessor.FromConfigFile(DEFAULT_CONFIG_PATH)
    suppressedGray = preprocessor.SuppressSpecularGlare(muzzleTexture)

    # Doymuş parlama pikselleri (>= 242) temizlenmiş olmalı
    assert int(np.sum(suppressedGray >= 242)) == 0
    assert suppressedGray.shape == (200, 200)
    assert suppressedGray.dtype == np.uint8

    # Tam ön işleme hattının parlama içeren görselde de deterministik kaldığını doğrula
    firstPass = preprocess(muzzleTexture)
    secondPass = preprocess(muzzleTexture)
    assert np.array_equal(firstPass, secondPass)


def test_preprocessor_preserves_large_bright_regions():
    """Geniş beyaz kürk veya parlak arka plan alanlarının yanlışlıkla silinmediğini doğrular."""
    largeBrightScene = np.full((200, 200, 3), 60, dtype=np.uint8)
    # Görüntünün %25'ini kaplayan geniş parlak blok (max_component_area_ratio=%2.5 üzerinde)
    largeBrightScene[0:100, 0:100] = (255, 255, 255)

    preprocessor = ImagePreprocessor.FromConfigFile(DEFAULT_CONFIG_PATH)
    _, detectedMask = preprocessor.DetectSpecularGlareMask(largeBrightScene)

    assert detectedMask is None
    suppressedGray = preprocessor.SuppressSpecularGlare(largeBrightScene)
    assert int(np.mean(suppressedGray[0:100, 0:100])) == 255

