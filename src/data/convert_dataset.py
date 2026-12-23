from pathlib import Path
from typing import Dict, List, Optional, Tuple, Union
import shutil

from src.utils.config import (
    DEFAULT_LAPLACIAN_BLUR_THRESHOLD,
    MIN_IMAGE_DIMENSIONS,
    MIN_IMAGES_PER_ANIMAL,
    RAW_DATA_DIR,
    VALID_SPECIES,
)
from src.utils.image_io import CheckImageQuality, ReadImage, SaveImage, ValidateSpecies
from src.utils.logger import GetLogger

loggerInstance = GetLogger("DatasetConverter")


class DatasetConverter:
    """Farklı kaynaklardaki açık veri setlerini MABIS standart klasör yapısına dönüştürür."""

    def __init__(
        self,
        targetRawDirectory: Path = RAW_DATA_DIR,
        blurThreshold: float = DEFAULT_LAPLACIAN_BLUR_THRESHOLD,
        minImagesPerAnimal: int = MIN_IMAGES_PER_ANIMAL,
        minDimensions: Tuple[int, int] = MIN_IMAGE_DIMENSIONS,
    ) -> None:
        """Dönüştürücüyü başlatır.

        Args:
            targetRawDirectory: Çıktıların yazılacağı data/raw ana dizini.
            blurThreshold: Kabul edilebilir minimum Laplacian varyansı.
            minImagesPerAnimal: Bir bireyin sisteme dahil edilmesi için gereken asgari görüntü adedi.
            minDimensions: Kabul edilebilir minimum (genişlik, yükseklik).
        """
        self.targetRawDirectory = Path(targetRawDirectory).resolve()
        self.blurThreshold = blurThreshold
        self.minImagesPerAnimal = minImagesPerAnimal
        self.minDimensions = minDimensions

    def ConvertFolder(
        self,
        sourceDirectory: Union[str, Path],
        speciesName: str,
        animalIdPrefix: str = "animal_",
    ) -> Dict[str, Union[int, List[str]]]:
        """Kaynak dizindeki birey alt klasörlerini tarar, filtreler ve standart dizine yazar.

        Kaynak klasör yapısı varsayımı:
        source_dir/
            individual_01/
                photo1.jpg, photo2.png ...
            individual_02/
                ...

        Args:
            sourceDirectory: Ham veri setinin bulunduğu dizin.
            speciesName: Tür adı ('cattle', 'dog', 'cat').
            animalIdPrefix: Standartlaştırılmış birey kimliği öneki.

        Returns:
            Dict: İşlem özet istatistikleri.
        """
        resolvedSource = Path(sourceDirectory).resolve()
        if not resolvedSource.is_dir():
            raise FileNotFoundError(f"Kaynak dizin mevcut değil: {resolvedSource}")

        if not ValidateSpecies(speciesName):
            raise ValueError(
                f"Geçersiz tür adı '{speciesName}'. İzin verilenler: {VALID_SPECIES}"
            )

        speciesTargetDirectory = self.targetRawDirectory / speciesName.lower()
        speciesTargetDirectory.mkdir(parents=True, exist_ok=True)

        candidateDirectories = [
            folderItem for folderItem in resolvedSource.iterdir() if folderItem.is_dir()
        ]
        candidateDirectories.sort(key=lambda pathItem: pathItem.name)

        totalCandidates = len(candidateDirectories)
        acceptedAnimalsCount = 0
        rejectedAnimalsList: List[str] = []
        totalAcceptedImages = 0
        totalRejectedImages = 0

        loggerInstance.info(
            f"'{speciesName}' için dönüştürme başlatıldı. {totalCandidates} potansiyel birey bulundu."
        )

        for animalIndex, animalFolder in enumerate(candidateDirectories, start=1):
            imageFiles = [
                fileItem
                for fileItem in animalFolder.iterdir()
                if fileItem.is_file()
                and fileItem.suffix.lower() in (".jpg", ".jpeg", ".png", ".bmp")
            ]
            imageFiles.sort(key=lambda pathItem: pathItem.name)

            validImageArrays: List[Tuple[Path, any]] = []
            for sourceImageFile in imageFiles:
                imageMatrix = ReadImage(sourceImageFile)
                if imageMatrix is None:
                    totalRejectedImages += 1
                    continue

                isQualityPassed, rejectionReason, _ = CheckImageQuality(
                    imageMatrix,
                    blurThreshold=self.blurThreshold,
                    minResolution=self.minDimensions,
                )

                if isQualityPassed:
                    validImageArrays.append((sourceImageFile, imageMatrix))
                else:
                    loggerInstance.debug(
                        f"Görüntü elendi ({sourceImageFile.name}): {rejectionReason}"
                    )
                    totalRejectedImages += 1

            if len(validImageArrays) < self.minImagesPerAnimal:
                rejectionNotice = (
                    f"{animalFolder.name} elendi: "
                    f"{len(validImageArrays)}/{self.minImagesPerAnimal} geçerli görüntü."
                )
                loggerInstance.info(rejectionNotice)
                rejectedAnimalsList.append(animalFolder.name)
                continue

            # Geçerli bireyi standart klasöre yaz
            standardAnimalId = f"{animalIdPrefix}{acceptedAnimalsCount + 1:04d}"
            animalDestinationDir = speciesTargetDirectory / standardAnimalId
            animalDestinationDir.mkdir(parents=True, exist_ok=True)

            for imageIndex, (_, validMatrix) in enumerate(validImageArrays, start=1):
                standardImageName = f"img_{imageIndex:03d}.jpg"
                destinationImagePath = animalDestinationDir / standardImageName
                saveSuccess = SaveImage(destinationImagePath, validMatrix)
                if saveSuccess:
                    totalAcceptedImages += 1
                else:
                    totalRejectedImages += 1

            acceptedAnimalsCount += 1

        summaryReport: Dict[str, Union[int, List[str]]] = {
            "species": speciesName,
            "totalSourceAnimals": totalCandidates,
            "acceptedAnimalsCount": acceptedAnimalsCount,
            "rejectedAnimalsCount": len(rejectedAnimalsList),
            "rejectedAnimals": rejectedAnimalsList,
            "totalAcceptedImages": totalAcceptedImages,
            "totalRejectedImages": totalRejectedImages,
        }

        loggerInstance.info(
            f"Dönüştürme tamamlandı: {acceptedAnimalsCount} birey kabul edildi, "
            f"{totalAcceptedImages} görüntü kaydedildi."
        )
        return summaryReport
