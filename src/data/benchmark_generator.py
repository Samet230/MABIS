from pathlib import Path
from typing import Dict, List, Tuple
import cv2
import numpy as np

from src.utils.config import RAW_DATA_DIR, ROI_TARGET_HEIGHT, ROI_TARGET_WIDTH
from src.utils.image_io import SaveImage
from src.utils.logger import GetLogger

loggerInstance = GetLogger("BenchmarkGenerator")


class BiometricBenchmarkGenerator:
    """İndirme gerektirmeksizin gerçekçi biyometrik zorlukları (ışık, gürültü, açı) simüle eden veri üreteci."""

    def __init__(self, outputRawDirectory: Path = RAW_DATA_DIR) -> None:
        """Üreteci başlatır."""
        self.outputRawDirectory = Path(outputRawDirectory).resolve()

    @staticmethod
    def ApplyConditionVariations(
        baseImage: np.ndarray,
        variationIndex: int,
    ) -> np.ndarray:
        """Görüntüye gerçekçi saha koşulu varyasyonları (ışık, açı, bulanıklık, gürültü) uygular.

        Args:
            baseImage: Referans taban görüntüsü (350x350).
            variationIndex: 0: Referans, 1: Işık değişimi, 2: Bulanıklık, 3: Gürültü, 4: Açı/Ölçek.

        Returns:
            np.ndarray: Varyasyon uygulanmış görüntü.
        """
        outputImage = baseImage.copy()
        imageHeight = outputImage.shape[0]
        imageWidth = outputImage.shape[1]

        if variationIndex == 0:
            # Standart referans görüntü
            return outputImage

        elif variationIndex == 1:
            # Aydınlatma ve kontrast gradyanı (güneş ışığı / gölge etkisi)
            yGrid, xGrid = np.mgrid[0:imageHeight, 0:imageWidth]
            gradientMask = (xGrid / float(imageWidth) * 35.0) - 15.0
            adjustedImage = np.clip(outputImage.astype(np.float32) + gradientMask[:, :, np.newaxis], 0, 255)
            return adjustedImage.astype(np.uint8)

        elif variationIndex == 2:
            # Odak sapması / hafif hareket bulanıklığı
            blurredImage = cv2.GaussianBlur(outputImage, (5, 5), 1.2)
            return blurredImage

        elif variationIndex == 3:
            # Sensör gürültüsü (Gaussian + hafif tuz-biber)
            noiseArray = np.random.RandomState(42).normal(0, 7.0, outputImage.shape)
            noisyImage = np.clip(outputImage.astype(np.float32) + noiseArray, 0, 255)
            return noisyImage.astype(np.uint8)

        elif variationIndex == 4:
            # Küçük açı sapması (±3 derece) ve hafif ölçek değişimi
            centerPoint = (imageWidth // 2, imageHeight // 2)
            rotationMatrix = cv2.getRotationMatrix2D(centerPoint, angle=3.0, scale=0.98)
            rotatedImage = cv2.warpAffine(outputImage, rotationMatrix, (imageWidth, imageHeight), borderMode=cv2.BORDER_REPLICATE)
            return rotatedImage

        elif variationIndex == 5:
            # Düşük ışık koşulu
            darkenedImage = np.clip(outputImage.astype(np.float32) * 0.85 - 10.0, 0, 255)
            return darkenedImage.astype(np.uint8)

        return outputImage

    def GenerateCattleBaseImage(self, individualSeed: int) -> np.ndarray:
        """Bireye özgü burun olukları, boncuk desenleri ve deliklere sahip sığır görüntüsü üretir."""
        canvasImage = np.full((350, 350, 3), 155, dtype=np.uint8)
        # Burun taban elipsi
        cv2.ellipse(canvasImage, (175, 175), (110, 75), 0, 0, 360, (65, 65, 65), -1)

        randomGenerator = np.random.RandomState(individualSeed)
        patternStyle = individualSeed % 4

        if patternStyle == 0:
            # Yatay sırt ve oluk deseni
            stepSize = 10 + (individualSeed % 5) * 2
            for coordY in range(125, 225, stepSize):
                cv2.line(canvasImage, (105, coordY), (245, coordY), (25, 25, 25), 2)
        elif patternStyle == 1:
            # Dikey sırt ve oluk deseni
            stepSize = 10 + (individualSeed % 5) * 2
            for coordX in range(115, 235, stepSize):
                cv2.line(canvasImage, (coordX, 120), (coordX, 230), (25, 25, 25), 2)
        elif patternStyle == 2:
            # Boncuk ve benekli doku
            gridStep = 12 + (individualSeed % 4) * 2
            for coordY in range(125, 225, gridStep):
                for coordX in range(115, 235, gridStep):
                    radiusValue = 3 + (coordX * coordY + individualSeed) % 3
                    cv2.circle(canvasImage, (coordX, coordY), radiusValue, (20, 20, 20), -1)
        else:
            # Çapraz girdap ve oluklar
            angleOffsetValue = 10 + (individualSeed % 6) * 3
            for lineOffset in range(-80, 80, 11):
                cv2.line(canvasImage, (120 + lineOffset, 125), (230 + lineOffset + angleOffsetValue, 225), (25, 25, 25), 2)

        # Bireye özgü zengin mikroskobik oluk ve sırt ağı (Dermal ridges)
        for _ in range(65):
            startX = randomGenerator.randint(110, 240)
            startY = randomGenerator.randint(125, 225)
            endX = startX + randomGenerator.randint(-18, 18)
            endY = startY + randomGenerator.randint(-12, 12)
            cv2.line(canvasImage, (startX, startY), (endX, endY), (20, 20, 20), 1)

        # Burun delikleri
        cv2.circle(canvasImage, (135, 175), 15, (20, 20, 20), -1)
        cv2.circle(canvasImage, (215, 175), 15, (20, 20, 20), -1)
        return canvasImage

    def GenerateDogBaseImage(self, individualSeed: int) -> np.ndarray:
        """Bireye özgü burun lekesi ve yüz çizgilerine sahip köpek görüntüsü üretir."""
        canvasImage = np.full((350, 350, 3), 140, dtype=np.uint8)
        # Yüz tabanı
        cv2.circle(canvasImage, (175, 175), 125, (100, 100, 100), -1)

        # Alt-orta burun lekesi (y=215, x=175)
        muzzleWidth = 45 + (individualSeed % 5) * 3
        muzzleHeight = 32 + (individualSeed % 4) * 2
        cv2.ellipse(canvasImage, (175, 215), (muzzleWidth, muzzleHeight), 0, 0, 360, (30, 30, 30), -1)

        randomGenerator = np.random.RandomState(individualSeed + 500)
        # Burun derisi olukları ve gözenekler
        for _ in range(45):
            startX = randomGenerator.randint(175 - muzzleWidth + 8, 175 + muzzleWidth - 8)
            startY = randomGenerator.randint(215 - muzzleHeight + 6, 215 + muzzleHeight - 6)
            endX = startX + randomGenerator.randint(-12, 12)
            endY = startY + randomGenerator.randint(-8, 8)
            cv2.line(canvasImage, (startX, startY), (endX, endY), (15, 15, 15), 1)

        # Bireye özgü burun benekleri
        for _ in range(15):
            spotX = randomGenerator.randint(175 - muzzleWidth + 10, 175 + muzzleWidth - 10)
            spotY = randomGenerator.randint(215 - muzzleHeight + 8, 215 + muzzleHeight - 8)
            cv2.circle(canvasImage, (spotX, spotY), 2, (15, 15, 15), -1)

        # Burun delikleri
        cv2.circle(canvasImage, (160, 220), 7, (15, 15, 15), -1)
        cv2.circle(canvasImage, (190, 220), 7, (15, 15, 15), -1)
        return canvasImage

    def GenerateCatBaseImage(self, individualSeed: int) -> np.ndarray:
        """Bireye özgü yüz geometrisi, kulak ve bıyık çizgilerine sahip kedi görüntüsü üretir."""
        canvasImage = np.full((350, 350, 3), 150, dtype=np.uint8)
        # Kafa çemberi
        cv2.circle(canvasImage, (175, 175), 105, (120, 120, 120), -1)

        # Kulak üçgenleri
        earHeightOffset = (individualSeed % 4) * 4
        leftEar = np.array([[95, 115], [125, 40 - earHeightOffset], [150, 105]])
        rightEar = np.array([[200, 105], [225, 40 - earHeightOffset], [255, 115]])
        cv2.fillPoly(canvasImage, [leftEar, rightEar], (95, 95, 95))

        # Gözler
        eyeSpacing = 35 + (individualSeed % 3) * 4
        cv2.circle(canvasImage, (175 - eyeSpacing, 150), 12, (20, 20, 20), -1)
        cv2.circle(canvasImage, (175 + eyeSpacing, 150), 12, (20, 20, 20), -1)

        # Burun
        cv2.circle(canvasImage, (175, 185), 6, (40, 40, 40), -1)

        # Bireye özgü alın tüy ve tekir (Tabby 'M' mark) çizgileri
        randomGenerator = np.random.RandomState(individualSeed + 999)
        for _ in range(16):
            startX = randomGenerator.randint(130, 220)
            startY = randomGenerator.randint(75, 135)
            endX = startX + randomGenerator.randint(-14, 14)
            endY = startY + randomGenerator.randint(10, 28)
            cv2.line(canvasImage, (startX, startY), (endX, endY), (35, 35, 35), 2)

        # Bireye özgü yanak ve bıyık alanı çizgileri
        for _ in range(8):
            startY = randomGenerator.randint(155, 210)
            cv2.line(canvasImage, (100, startY), (135, startY + randomGenerator.randint(-6, 6)), (45, 45, 45), 2)
            cv2.line(canvasImage, (250, startY), (215, startY + randomGenerator.randint(-6, 6)), (45, 45, 45), 2)

        return canvasImage

    def GenerateBenchmarkDataset(
        self,
        animalsPerSpecies: int = 10,
        imagesPerAnimal: int = 6,
    ) -> Dict[str, int]:
        """Tüm türler için kontrollü benchmark veri setini data/raw/ altına oluşturur.

        Args:
            animalsPerSpecies: Tür başına oluşturulacak birey sayısı (varsayılan: 10).
            imagesPerAnimal: Birey başına üretilecek farklı varyasyon sayısı (varsayılan: 6).

        Returns:
            Dict[str, int]: Üretilen görüntü ve birey sayıları özeti.
        """
        speciesGenerators = {
            "cattle": self.GenerateCattleBaseImage,
            "dog": self.GenerateDogBaseImage,
            "cat": self.GenerateCatBaseImage,
        }

        totalSavedImages = 0
        totalGeneratedAnimals = 0

        for speciesName, baseGeneratorFunction in speciesGenerators.items():
            speciesDirectory = self.outputRawDirectory / speciesName
            speciesDirectory.mkdir(parents=True, exist_ok=True)

            loggerInstance.info(f"'{speciesName}' için {animalsPerSpecies} birey oluşturuluyor...")

            for animalIndex in range(1, animalsPerSpecies + 1):
                animalId = f"animal_{animalIndex:04d}"
                animalDirectory = speciesDirectory / animalId
                animalDirectory.mkdir(parents=True, exist_ok=True)

                baseImage = baseGeneratorFunction(individualSeed=animalIndex * 17)

                for variationIndex in range(imagesPerAnimal):
                    variedImage = self.ApplyConditionVariations(
                        baseImage=baseImage,
                        variationIndex=variationIndex,
                    )
                    imageFileName = f"img_{variationIndex + 1:03d}.jpg"
                    destinationPath = animalDirectory / imageFileName
                    SaveImage(destinationPath, variedImage)
                    totalSavedImages += 1

                totalGeneratedAnimals += 1

        summaryDictionary = {
            "speciesCount": len(speciesGenerators),
            "animalsPerSpecies": animalsPerSpecies,
            "totalAnimals": totalGeneratedAnimals,
            "imagesPerAnimal": imagesPerAnimal,
            "totalImages": totalSavedImages,
        }
        loggerInstance.info(
            f"Benchmark veri seti hazır: {totalGeneratedAnimals} birey, {totalSavedImages} görüntü."
        )
        return summaryDictionary
