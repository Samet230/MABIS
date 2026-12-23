import json
import random
from pathlib import Path
from typing import Dict, List, Optional, Tuple, Union

from src.utils.config import (
    DEFAULT_RANDOM_SEEDS,
    DEFAULT_TEST_RATIO,
    DEFAULT_TRAIN_RATIO,
    MIN_IMAGES_PER_ANIMAL,
    PROJECT_ROOT_DIR,
    RAW_DATA_DIR,
    SPLITS_DIR,
    VALID_SPECIES,
)
from src.utils.image_io import ValidateSpecies
from src.utils.logger import GetLogger

loggerInstance = GetLogger("DatasetSplitter")


class DatasetSplitter:
    """Kapalı-küme (closed-set) tanıma protokolü için veri setini galeri ve test kümelerine ayırır."""

    def __init__(
        self,
        rawDirectory: Path = RAW_DATA_DIR,
        splitsDirectory: Path = SPLITS_DIR,
    ) -> None:
        """Bölümleyiciyi başlatır.

        Args:
            rawDirectory: data/raw ana dizini.
            splitsDirectory: Üretilen bölümleme dosyalarının kaydedileceği data/splits dizini.
        """
        self.rawDirectory = Path(rawDirectory).resolve()
        self.splitsDirectory = Path(splitsDirectory).resolve()

    def CreateClosedSetSplit(
        self,
        speciesName: str,
        randomSeed: int = 42,
        trainRatio: float = DEFAULT_TRAIN_RATIO,
        minImagesPerAnimal: int = MIN_IMAGES_PER_ANIMAL,
        folderPrefix: Optional[str] = None,
        outputFileName: Optional[str] = None,
        protocolName: str = "E1_closed_set",
    ) -> Dict:
        """Belirtilen tür için kapalı-küme galeri/test ayrımı oluşturur ve JSON dosyasına yazar.

        Her bireyin görüntülerinin trainRatio kadarı galeriye, geri kalanı teste ayrılır.
        Her birey hem galeri hem test kümesinde en az bir görüntü ile temsil edilir.

        Args:
            speciesName: Ayrımı yapılacak tür ('cattle', 'dog', 'cat').
            randomSeed: Tekrarlanabilirlik için rastgele tohum değeri.
            trainRatio: Galeri (eğitim) oranı (varsayılan: 0.75).
            minImagesPerAnimal: Bir bireyde bulunması gereken asgari görüntü adedi.
            folderPrefix: İsteğe bağlı klasör ön eki filtresi (ör: 'd2_').
            outputFileName: İsteğe bağlı çıktı JSON dosya adı.
            protocolName: Protokol etiketi ('E1_closed_set', 'E2_cross_dataset' vb.).

        Returns:
            Dict: Ayrım meta verisi ve galeri/test dosya yolları.
        """
        if not ValidateSpecies(speciesName):
            raise ValueError(
                f"Geçersiz tür '{speciesName}'. İzin verilenler: {VALID_SPECIES}"
            )

        speciesFolder = self.rawDirectory / speciesName.lower()
        if not speciesFolder.is_dir():
            raise FileNotFoundError(
                f"Tür dizini bulunamadı: {speciesFolder}. Önce veriyi standartlaştırın."
            )

        animalFolders = [
            folderItem for folderItem in speciesFolder.iterdir() if folderItem.is_dir()
        ]
        if folderPrefix is not None:
            animalFolders = [
                folderItem for folderItem in animalFolders if folderItem.name.startswith(folderPrefix)
            ]
        animalFolders.sort(key=lambda pathItem: pathItem.name)

        if not animalFolders:
            raise ValueError(f"'{speciesName}' altında kayıtlı birey klasörü bulunamadı.")

        randomGenerator = random.Random(randomSeed)

        galleryEntries: List[Dict[str, str]] = []
        testEntries: List[Dict[str, str]] = []
        includedAnimalIds: List[str] = []

        for animalFolder in animalFolders:
            animalId = animalFolder.name
            imageFiles = [
                fileItem
                for fileItem in animalFolder.iterdir()
                if fileItem.is_file() and fileItem.suffix.lower() in (".jpg", ".jpeg", ".png")
            ]
            imageFiles.sort(key=lambda pathItem: pathItem.name)

            if len(imageFiles) < minImagesPerAnimal:
                loggerInstance.warning(
                    f"Birey '{animalId}' elendi: {len(imageFiles)}/{minImagesPerAnimal} görüntü."
                )
                continue

            shuffledImages = list(imageFiles)
            randomGenerator.shuffle(shuffledImages)

            # En az 1 görüntü teste, en az 1 görüntü galeriye ayrılacak şekilde hesapla
            calculatedTestCount = max(1, int(round((1.0 - trainRatio) * len(shuffledImages))))
            calculatedGalleryCount = len(shuffledImages) - calculatedTestCount

            # Eğer oran gereği tüm görüntüler galeriye giderse en az 1 tanesini teste bırak
            if calculatedGalleryCount < 1:
                calculatedGalleryCount = 1
                calculatedTestCount = len(shuffledImages) - 1

            animalGalleryImages = shuffledImages[:calculatedGalleryCount]
            animalTestImages = shuffledImages[calculatedGalleryCount:]

            for galleryItem in animalGalleryImages:
                try:
                    relativeGalleryPath = str(galleryItem.relative_to(PROJECT_ROOT_DIR))
                except ValueError:
                    relativeGalleryPath = str(galleryItem.resolve())
                galleryEntries.append(
                    {
                        "animalId": animalId,
                        "species": speciesName,
                        "imagePath": relativeGalleryPath,
                    }
                )

            for testItem in animalTestImages:
                try:
                    relativeTestPath = str(testItem.relative_to(PROJECT_ROOT_DIR))
                except ValueError:
                    relativeTestPath = str(testItem.resolve())
                testEntries.append(
                    {
                        "animalId": animalId,
                        "species": speciesName,
                        "imagePath": relativeTestPath,
                    }
                )

            includedAnimalIds.append(animalId)

        splitMetadata = {
            "protocol": protocolName,
            "species": speciesName,
            "randomSeed": randomSeed,
            "trainRatio": trainRatio,
            "testRatio": 1.0 - trainRatio,
            "totalQualifiedAnimals": len(includedAnimalIds),
            "galleryCount": len(galleryEntries),
            "testCount": len(testEntries),
            "animalIds": includedAnimalIds,
            "gallery": galleryEntries,
            "test": testEntries,
        }

        self.splitsDirectory.mkdir(parents=True, exist_ok=True)
        splitFileName = (
            outputFileName
            if outputFileName
            else f"split_{speciesName.lower()}_seed_{randomSeed}.json"
        )
        destinationFilePath = self.splitsDirectory / splitFileName

        with open(destinationFilePath, "w", encoding="utf-8") as jsonFileWriter:
            json.dump(splitMetadata, jsonFileWriter, indent=2, ensure_ascii=False)

        loggerInstance.info(
            f"Ayrım kaydedildi: {destinationFilePath} "
            f"({len(includedAnimalIds)} birey, {len(galleryEntries)} galeri, {len(testEntries)} test)."
        )
        return splitMetadata

    def GenerateMultiSeedSplits(
        self,
        speciesName: str,
        seedList: Tuple[int, ...] = DEFAULT_RANDOM_SEEDS,
        trainRatio: float = DEFAULT_TRAIN_RATIO,
        folderPrefix: Optional[str] = None,
        filePrefix: Optional[str] = None,
        protocolName: str = "E1_closed_set",
    ) -> List[Path]:
        """Varsayılan tohum listesindeki her bir seed için ayrım dosyalarını oluşturur.

        Args:
            speciesName: Ayrımı yapılacak tür ('cattle', 'dog', 'cat').
            seedList: Tohum değerleri demeti (varsayılan: (42, 100, 2024)).
            trainRatio: Galeri oranı.
            folderPrefix: İsteğe bağlı klasör filtresi.
            filePrefix: İsteğe bağlı çıktı dosya ön eki (varsayılan: 'split_{species}').
            protocolName: Protokol adı.

        Returns:
            List[Path]: Oluşturulan bölümleme dosyalarının yolları.
        """
        createdPaths: List[Path] = []
        for individualSeed in seedList:
            outputFileName = (
                f"{filePrefix}_seed_{individualSeed}.json"
                if filePrefix
                else f"split_{speciesName.lower()}_seed_{individualSeed}.json"
            )
            self.CreateClosedSetSplit(
                speciesName=speciesName,
                randomSeed=individualSeed,
                trainRatio=trainRatio,
                folderPrefix=folderPrefix,
                outputFileName=outputFileName,
                protocolName=protocolName,
            )
            createdPaths.append(self.splitsDirectory / outputFileName)

        return createdPaths

    @staticmethod
    def LoadSplit(splitFilePath: Union[str, Path]) -> Dict:
        """JSON formatındaki ayrım dosyasını yükler ve doğrular.

        Args:
            splitFilePath: Bölümleme JSON dosyasının yolu.

        Returns:
            Dict: Ayrım meta verisi ve dosya listesi.
        """
        resolvedPath = Path(splitFilePath).resolve()
        if not resolvedPath.is_file():
            raise FileNotFoundError(f"Ayrım dosyası bulunamadı: {resolvedPath}")

        with open(resolvedPath, "r", encoding="utf-8") as jsonReader:
            loadedData = json.load(jsonReader)

        return loadedData
