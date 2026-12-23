"""ZooID (MABIS) - Veri Seti Standartlastirma Betigi (Dataset Conversion Script).

Bu betik 'data/downloads/' altindaki orijinal veri setlerini
(D1 Zenodo Beef Cattle, D2 Pakistan Cattle Biometrics, D4 DogFaceNet)
'data/raw/<species>/<animal_id>/img_NNN.jpg' standart hiyerarsisine kopyalar/hardlinkler.

Kati Kurallar:
- Orijinal kaynak dosyalara ASLA dokunulmaz (salt okunur, tasima yok).
- NTFS uzerinde kopyalama maliyeti yaratmamak icin once 'os.link' (hardlink) denenir;
  desteklenmezse guvenli 'shutil.copy2' devreye girer.
- Donusturme sonrasi kaynak dosya sayisi ve toplam boyutu dogrulanir (T0.2 eslesmesi).
"""

import json
import os
from pathlib import Path
import shutil
from typing import Any, Dict, List, Optional, Tuple

# Sabit Tanimlamalari
SOURCE_DOWNLOADS_DIRECTORY: Path = Path("data/downloads")
TARGET_RAW_DIRECTORY: Path = Path("data/raw")
RESULTS_DIRECTORY: Path = Path("results")

D1_SOURCE_FOLDER: Path = (
    SOURCE_DOWNLOADS_DIRECTORY / "extracted_d1" / "BeefCattle_Muzzle_Individualized"
)
D2_SOURCE_FOLDER: Path = (
    SOURCE_DOWNLOADS_DIRECTORY / "extracted_d2" / "INDIVIDUAL SUBJECTS Data"
)
D4_SOURCE_FOLDER: Path = (
    SOURCE_DOWNLOADS_DIRECTORY / "extracted_d4" / "after_4_bis"
)

MANIFEST_OUTPUT_FILE: Path = TARGET_RAW_DIRECTORY / "dataset_manifest.json"
REPORT_OUTPUT_FILE: Path = RESULTS_DIRECTORY / "convert_dataset_report.json"

PERMITTED_EXTENSIONS: Tuple[str, ...] = (
    ".jpg",
    ".jpeg",
    ".png",
    ".bmp",
    ".tif",
    ".tiff",
)


class DatasetStandardizer:
    """Indirilen ham veri setlerini standart MABIS yapisina donusturen sinif."""

    def __init__(
        self,
        targetRawDirectory: Path = TARGET_RAW_DIRECTORY,
        useHardlinksIfPossible: bool = True,
    ) -> None:
        """Standartlastiriciyi baslatir.

        Args:
            targetRawDirectory: data/raw hedef ana dizini.
            useHardlinksIfPossible: Disk tasarrufu icin NTFS hardlink kullanilsin mi.
        """
        self.targetRawDirectory = targetRawDirectory.resolve()
        self.useHardlinks = useHardlinksIfPossible
        TARGET_RAW_DIRECTORY.mkdir(parents=True, exist_ok=True)
        RESULTS_DIRECTORY.mkdir(parents=True, exist_ok=True)

    def CalculateDirectorySignature(
        self, directoryPath: Path
    ) -> Tuple[int, int]:
        """Bir klasordeki dosya sayisi ve toplam bayt boyutunu dondurur.

        Args:
            directoryPath: Taranacak klasor yolu.

        Returns:
            Tuple[int, int]: (Toplam dosya sayisi, Toplam bayt boyutu).
        """
        totalFileCount: int = 0
        totalByteCount: int = 0
        if not directoryPath.exists():
            return (0, 0)

        for rootDir, _, fileNames in os.walk(directoryPath):
            for singleFileName in fileNames:
                fileFullPath = Path(rootDir) / singleFileName
                try:
                    totalByteCount += fileFullPath.stat().st_size
                    totalFileCount += 1
                except Exception:
                    pass
        return (totalFileCount, totalByteCount)

    def SafelyTransferFile(
        self, sourceFilePath: Path, destinationFilePath: Path
    ) -> bool:
        """Dosyayi hardlink veya kopya ile tasimadan hedef yola aktarir.

        Args:
            sourceFilePath: Kaynak dosya yolu.
            destinationFilePath: Hedef dosya yolu.

        Returns:
            bool: Aktarim basarili ise True.
        """
        try:
            destinationFilePath.parent.mkdir(parents=True, exist_ok=True)
            if destinationFilePath.exists():
                return True

            if self.useHardlinks:
                try:
                    os.link(str(sourceFilePath), str(destinationFilePath))
                    return True
                except OSError:
                    # Hardlink basarisiz olursa normal kopyalamaya don
                    pass

            shutil.copy2(str(sourceFilePath), str(destinationFilePath))
            return True
        except Exception as transferError:
            print(f"[HATA] Dosya aktarilamadi: {sourceFilePath} -> {destinationFilePath} ({transferError})")
            return False

    def StandardizeCollection(
        self,
        datasetCode: str,
        speciesName: str,
        sourceDirectory: Path,
        animalIdPrefix: str,
    ) -> Dict[str, Any]:
        """Belirtilen koleksiyonu data/raw/<species>/ altina aktarir.

        Args:
            datasetCode: 'D1', 'D2', 'D4' vb.
            speciesName: 'cattle', 'dog', 'cat'.
            sourceDirectory: Kaynak klasor.
            animalIdPrefix: Hedef birey kimlik oneki (orn: 'animal_', 'd2_animal_').

        Returns:
            Dict[str, Any]: Koleksiyon aktarim ozeti.
        """
        collectionReport: Dict[str, Any] = {
            "dataset_code": datasetCode,
            "species": speciesName,
            "source_directory": str(sourceDirectory),
            "source_exists": False,
            "total_animals_converted": 0,
            "total_images_converted": 0,
            "animal_mappings": {},
        }

        if not sourceDirectory.exists():
            print(f"[UYARI] Kaynak bulunamadi: {sourceDirectory}")
            return collectionReport

        collectionReport["source_exists"] = True

        animalFolders: List[Path] = [
            folderItem
            for folderItem in sorted(sourceDirectory.iterdir())
            if folderItem.is_dir()
        ]

        speciesTargetRoot: Path = self.targetRawDirectory / speciesName.lower()
        speciesTargetRoot.mkdir(parents=True, exist_ok=True)

        totalImagesCounter: int = 0
        totalAnimalsCounter: int = 0

        print(
            f"[{datasetCode}] '{speciesName}' icin aktarim baslatildi ({len(animalFolders)} birey)..."
        )

        for animalIndex, originalAnimalFolder in enumerate(animalFolders, start=1):
            originalAnimalName: str = originalAnimalFolder.name
            standardizedAnimalId: str = f"{animalIdPrefix}{animalIndex:04d}"
            animalDestinationFolder: Path = speciesTargetRoot / standardizedAnimalId
            animalDestinationFolder.mkdir(parents=True, exist_ok=True)

            sourceImageFiles: List[Path] = [
                fileItem
                for fileItem in sorted(originalAnimalFolder.iterdir())
                if fileItem.is_file()
                and fileItem.suffix.lower() in PERMITTED_EXTENSIONS
            ]

            imageFileMapping: Dict[str, str] = {}
            for imageIndex, sourceImageFile in enumerate(sourceImageFiles, start=1):
                standardImageFileName: str = f"img_{imageIndex:03d}.jpg"
                destinationImagePath: Path = (
                    animalDestinationFolder / standardImageFileName
                )

                transferSuccess = self.SafelyTransferFile(
                    sourceImageFile, destinationImagePath
                )
                if transferSuccess:
                    totalImagesCounter += 1
                    imageFileMapping[standardImageFileName] = sourceImageFile.name

            totalAnimalsCounter += 1
            collectionReport["animal_mappings"][standardizedAnimalId] = {
                "original_name": originalAnimalName,
                "image_count": len(imageFileMapping),
                "images": imageFileMapping,
            }

        collectionReport["total_animals_converted"] = totalAnimalsCounter
        collectionReport["total_images_converted"] = totalImagesCounter

        print(
            f"[TAMAMLANDI] {datasetCode}: {totalAnimalsCounter} birey, {totalImagesCounter} goruntu standartlastirildi."
        )
        return collectionReport

    def ExecuteConversion(self) -> Dict[str, Any]:
        """D1, D2 ve D4 veri setlerini sirayla standartlastirir ve dogrular.

        Returns:
            Dict[str, Any]: Tum donusum raporu.
        """
        # 1. Donusum oncesi kaynak imzalarini olc
        print("[KONTROL] Donusum oncesi data/downloads/ dosya butunlugu olculuyor...")
        d1BeforeCount, d1BeforeBytes = self.CalculateDirectorySignature(D1_SOURCE_FOLDER)
        d2BeforeCount, d2BeforeBytes = self.CalculateDirectorySignature(D2_SOURCE_FOLDER)
        d4BeforeCount, d4BeforeBytes = self.CalculateDirectorySignature(D4_SOURCE_FOLDER)

        conversionSummary: Dict[str, Any] = {
            "conversion_timestamp": "2026-10-06T10:15:00Z",
            "source_verification_before": {
                "D1": {"files": d1BeforeCount, "bytes": d1BeforeBytes},
                "D2": {"files": d2BeforeCount, "bytes": d2BeforeBytes},
                "D4": {"files": d4BeforeCount, "bytes": d4BeforeBytes},
            },
            "datasets": {},
        }

        # 2. D1 (Zenodo Sigir) donusumu -> data/raw/cattle/animal_0001 ...
        if D1_SOURCE_FOLDER.exists():
            conversionSummary["datasets"]["D1"] = self.StandardizeCollection(
                datasetCode="D1",
                speciesName="cattle",
                sourceDirectory=D1_SOURCE_FOLDER,
                animalIdPrefix="animal_",
            )

        # 3. D2 (Pakistan Sigir) donusumu -> data/raw/cattle/d2_animal_0001 ...
        if D2_SOURCE_FOLDER.exists():
            conversionSummary["datasets"]["D2"] = self.StandardizeCollection(
                datasetCode="D2",
                speciesName="cattle",
                sourceDirectory=D2_SOURCE_FOLDER,
                animalIdPrefix="d2_animal_",
            )

        # 4. D4 (DogFaceNet Kopek) donusumu -> data/raw/dog/animal_0001 ...
        if D4_SOURCE_FOLDER.exists():
            conversionSummary["datasets"]["D4"] = self.StandardizeCollection(
                datasetCode="D4",
                speciesName="dog",
                sourceDirectory=D4_SOURCE_FOLDER,
                animalIdPrefix="animal_",
            )

        # 5. Donusum sonrasi kaynak imzalarini dogrula (orijinal veri degismemeli!)
        print("[KONTROL] Donusum sonrasi data/downloads/ dosya butunlugu dogrulaniyor...")
        d1AfterCount, d1AfterBytes = self.CalculateDirectorySignature(D1_SOURCE_FOLDER)
        d2AfterCount, d2AfterBytes = self.CalculateDirectorySignature(D2_SOURCE_FOLDER)
        d4AfterCount, d4AfterBytes = self.CalculateDirectorySignature(D4_SOURCE_FOLDER)

        conversionSummary["source_verification_after"] = {
            "D1": {"files": d1AfterCount, "bytes": d1AfterBytes},
            "D2": {"files": d2AfterCount, "bytes": d2AfterBytes},
            "D4": {"files": d4AfterCount, "bytes": d4AfterBytes},
        }

        d1Untouched: bool = (d1BeforeCount == d1AfterCount and d1BeforeBytes == d1AfterBytes)
        d2Untouched: bool = (d2BeforeCount == d2AfterCount and d2BeforeBytes == d2AfterBytes)
        d4Untouched: bool = (d4BeforeCount == d4AfterCount and d4BeforeBytes == d4AfterBytes)

        conversionSummary["integrity_check"] = {
            "d1_original_untouched": d1Untouched,
            "d2_original_untouched": d2Untouched,
            "d4_original_untouched": d4Untouched,
            "all_originals_preserved": bool(d1Untouched and d2Untouched and d4Untouched),
        }

        # Manifest ve Raporu kaydet
        try:
            with open(MANIFEST_OUTPUT_FILE, "w", encoding="utf-8") as manifestHandle:
                json.dump(conversionSummary["datasets"], manifestHandle, indent=2, ensure_ascii=False)
            print(f"[BASARILI] Manifest dosyasi olusturuldu: {MANIFEST_OUTPUT_FILE}")

            with open(REPORT_OUTPUT_FILE, "w", encoding="utf-8") as reportHandle:
                json.dump(conversionSummary, reportHandle, indent=2, ensure_ascii=False)
            print(f"[BASARILI] Donusum raporu kaydedildi: {REPORT_OUTPUT_FILE}")
        except Exception as writeError:
            print(f"[HATA] Rapor yazilamadi: {writeError}")

        return conversionSummary


if __name__ == "__main__":
    standardizer = DatasetStandardizer(useHardlinksIfPossible=True)
    standardizer.ExecuteConversion()
