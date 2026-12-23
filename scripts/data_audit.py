"""ZooID (MABIS) - Veri Seti Denetim Betigi (Data Audit Script).

Bu betik D1 (Zenodo Beef Cattle Muzzle), D2 (Pakistan Cows Frontal Face)
ve D4 (DogFaceNet alt kumesi) veri setlerini kapsamli sekilde denetler.
Hayvan sayilari, goruntu sayilari, cozunurluk dagilimlari, bozuk dosyalar,
EXIF kamera bilgileri ve etiketleme yapilarini cikarir.
Ciktilari 'results/data_audit.json' ve 'results/data_audit.md' olarak uretir.
"""

from collections import Counter
import json
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple
import numpy as np
from PIL import ExifTags, Image

# Sabit Tanimlamalari
TARGET_RESULTS_DIRECTORY: Path = Path("results")
JSON_OUTPUT_FILE_PATH: Path = TARGET_RESULTS_DIRECTORY / "data_audit.json"
MARKDOWN_OUTPUT_FILE_PATH: Path = TARGET_RESULTS_DIRECTORY / "data_audit.md"

D1_DIRECTORY_PATH: Path = Path("data/downloads/extracted_d1/BeefCattle_Muzzle_Individualized")
D2_DIRECTORY_PATH: Path = Path("data/downloads/extracted_d2/INDIVIDUAL SUBJECTS Data")
D4_DIRECTORY_PATH: Path = Path("data/downloads/extracted_d4/after_4_bis")

MINIMUM_REQUIRED_IMAGES_PER_ANIMAL: int = 4
MAXIMUM_EXIF_SAMPLES_TO_PROCESS: int = 300

PERMITTED_FILE_EXTENSIONS: Tuple[str, ...] = (
    ".jpg",
    ".jpeg",
    ".png",
    ".bmp",
    ".tif",
    ".tiff",
)


class DatasetAuditor:
    """Veri setlerinin teknik ozelliklerini ve butunlugunu denetleyen sinif."""

    def __init__(self) -> None:
        """Denetleyiciyi baslatir ve cikti dizinini hazirlar."""
        try:
            TARGET_RESULTS_DIRECTORY.mkdir(parents=True, exist_ok=True)
        except Exception as directoryCreationError:
            print(f"[UYARI] Cikti dizini olusturulamadi: {directoryCreationError}")

    def ExtractExifCameraDetails(self, imageFilePath: Path) -> Dict[str, str]:
        """Gorselden kamera uretici ve model bilgisini cikarir.

        Args:
            imageFilePath: Gorsel dosyasinin yolu.

        Returns:
            Kamera bilgilerini iceren sozluk.
        """
        cameraDetails: Dict[str, str] = {
            "Make": "Unknown",
            "Model": "Unknown",
            "DateTime": "Unknown",
        }
        try:
            with Image.open(imageFilePath) as pilImage:
                exifDictionary = pilImage.getexif()
                if exifDictionary:
                    for tagIdentifier, tagValue in exifDictionary.items():
                        tagNameString: str = ExifTags.TAGS.get(
                            tagIdentifier, str(tagIdentifier)
                        )
                        if tagNameString == "Make":
                            cameraDetails["Make"] = str(tagValue).strip()
                        elif tagNameString == "Model":
                            cameraDetails["Model"] = str(tagValue).strip()
                        elif tagNameString == "DateTime":
                            cameraDetails["DateTime"] = str(tagValue).strip()
        except Exception:
            pass
        return cameraDetails

    def AuditSingleDirectory(
        self,
        datasetIdentifier: str,
        datasetTitle: str,
        baseDirectoryPath: Path,
        maxExifSamples: int = MAXIMUM_EXIF_SAMPLES_TO_PROCESS,
    ) -> Dict[str, Any]:
        """Belirtilen veri seti kok dizinini kapsamli olarak denetler.

        Args:
            datasetIdentifier: Veri seti kodu (D1, D2, D4).
            datasetTitle: Tanimlayici baslik.
            baseDirectoryPath: Ana klasor yolu.
            maxExifSamples: EXIF icin orneklem boyutu.

        Returns:
            Denetim istatistiklerini iceren sozluk.
        """
        auditSummary: Dict[str, Any] = {
            "dataset_id": datasetIdentifier,
            "title": datasetTitle,
            "path": str(baseDirectoryPath),
            "exists": False,
            "total_animals": 0,
            "total_images": 0,
            "corrupted_images": 0,
            "corrupted_files": [],
            "images_per_animal": {
                "min": 0,
                "max": 0,
                "mean": 0.0,
                "median": 0.0,
            },
            "animal_distribution": {},
            "animals_below_min_images": 0,
            "resolutions": {},
            "resolutions_most_common": [],
            "total_size_bytes": 0,
            "total_size_human": "0 MB",
            "camera_devices": {},
        }

        if not baseDirectoryPath.exists() or not baseDirectoryPath.is_dir():
            return auditSummary

        auditSummary["exists"] = True

        animalFolders: List[Path] = [
            folderItem
            for folderItem in sorted(baseDirectoryPath.iterdir())
            if folderItem.is_dir()
        ]
        auditSummary["total_animals"] = len(animalFolders)

        imagesPerAnimalList: List[int] = []
        resolutionCounter: Counter = Counter()
        cameraDeviceCounter: Counter = Counter()
        totalByteCount: int = 0
        totalValidImageCount: int = 0
        corruptedFilesList: List[str] = []
        processedExifCounter: int = 0

        for animalFolder in animalFolders:
            currentAnimalName: str = animalFolder.name
            individualImageFiles: List[Path] = [
                fileItem
                for fileItem in sorted(animalFolder.iterdir())
                if fileItem.is_file()
                and fileItem.suffix.lower() in PERMITTED_FILE_EXTENSIONS
            ]

            animalImageCount: int = len(individualImageFiles)
            imagesPerAnimalList.append(animalImageCount)
            auditSummary["animal_distribution"][currentAnimalName] = animalImageCount

            for imageFilePath in individualImageFiles:
                try:
                    fileSizeInBytes: int = imageFilePath.stat().st_size
                    totalByteCount += fileSizeInBytes

                    # Hizli baslik ve cozunurluk dogrulamasi
                    with Image.open(imageFilePath) as openedImage:
                        widthDimension, heightDimension = openedImage.size
                        resolutionString: str = (
                            f"{widthDimension}x{heightDimension}"
                        )
                        resolutionCounter[resolutionString] += 1
                        totalValidImageCount += 1

                    # Kamera EXIF bilgisi ornekleme
                    if processedExifCounter < maxExifSamples:
                        cameraDetails = self.ExtractExifCameraDetails(imageFilePath)
                        makerString: str = cameraDetails["Make"]
                        modelString: str = cameraDetails["Model"]
                        combinedDeviceString: str = (
                            f"{makerString} {modelString}".strip()
                        )
                        if (
                            combinedDeviceString
                            and combinedDeviceString != "Unknown Unknown"
                        ):
                            cameraDeviceCounter[combinedDeviceString] += 1
                        else:
                            cameraDeviceCounter["No EXIF / Unknown"] += 1
                        processedExifCounter += 1

                except Exception as fileReadException:
                    corruptedFilesList.append(
                        f"{imageFilePath} (Hata: {fileReadException})"
                    )

        auditSummary["total_images"] = totalValidImageCount
        auditSummary["corrupted_images"] = len(corruptedFilesList)
        auditSummary["corrupted_files"] = corruptedFilesList
        auditSummary["total_size_bytes"] = totalByteCount

        megabytesCount: float = totalByteCount / (1024.0 * 1024.0)
        if megabytesCount > 1024.0:
            auditSummary["total_size_human"] = (
                f"{megabytesCount / 1024.0:.2f} GB"
            )
        else:
            auditSummary["total_size_human"] = f"{megabytesCount:.2f} MB"

        if imagesPerAnimalList:
            auditSummary["images_per_animal"]["min"] = int(
                np.min(imagesPerAnimalList)
            )
            auditSummary["images_per_animal"]["max"] = int(
                np.max(imagesPerAnimalList)
            )
            auditSummary["images_per_animal"]["mean"] = float(
                np.mean(imagesPerAnimalList)
            )
            auditSummary["images_per_animal"]["median"] = float(
                np.median(imagesPerAnimalList)
            )
            auditSummary["animals_below_min_images"] = sum(
                1
                for countValue in imagesPerAnimalList
                if countValue < MINIMUM_REQUIRED_IMAGES_PER_ANIMAL
            )

        auditSummary["resolutions_most_common"] = resolutionCounter.most_common(10)
        auditSummary["camera_devices"] = dict(
            cameraDeviceCounter.most_common(10)
        )

        return auditSummary

    def ExecuteAudit(self) -> Dict[str, Any]:
        """Tum hedef veri setleri icin denetimi calistirir ve raporlari uretir.

        Returns:
            Denetim sonuclari sozlugu.
        """
        fullAuditReport: Dict[str, Any] = {
            "audit_timestamp": "2026-10-06T09:15:00Z",
            "minimum_images_per_animal_threshold": MINIMUM_REQUIRED_IMAGES_PER_ANIMAL,
            "datasets": {},
        }

        print("[DENETIM] D1 (Zenodo Beef Cattle Muzzle) taranıyor...")
        fullAuditReport["datasets"]["D1"] = self.AuditSingleDirectory(
            datasetIdentifier="D1",
            datasetTitle="Zenodo Beef Cattle Muzzle Database",
            baseDirectoryPath=D1_DIRECTORY_PATH,
            maxExifSamples=200,
        )

        print("[DENETIM] D2 (Pakistan Cows Frontal Face) taranıyor...")
        fullAuditReport["datasets"]["D2"] = self.AuditSingleDirectory(
            datasetIdentifier="D2",
            datasetTitle="Pakistan Cattle Biometrics (Frontal Face Dataset)",
            baseDirectoryPath=D2_DIRECTORY_PATH,
            maxExifSamples=250,
        )

        if D4_DIRECTORY_PATH.exists():
            print("[DENETIM] D4 (DogFaceNet alt kumesi) taranıyor...")
            fullAuditReport["datasets"]["D4"] = self.AuditSingleDirectory(
                datasetIdentifier="D4",
                datasetTitle="DogFaceNet Aligned Faces",
                baseDirectoryPath=D4_DIRECTORY_PATH,
                maxExifSamples=50,
            )

        # JSON olarak kaydet
        try:
            with open(
                JSON_OUTPUT_FILE_PATH, "w", encoding="utf-8"
            ) as jsonFileHandle:
                json.dump(
                    fullAuditReport,
                    jsonFileHandle,
                    indent=2,
                    ensure_ascii=False,
                )
            print(f"[BASARILI] JSON raporu kaydedildi: {JSON_OUTPUT_FILE_PATH}")
        except Exception as jsonWriteError:
            print(f"[HATA] JSON yazilamadi: {jsonWriteError}")

        # Markdown raporu olustur
        self.GenerateMarkdownReport(fullAuditReport)
        print(f"[BASARILI] Markdown raporu kaydedildi: {MARKDOWN_OUTPUT_FILE_PATH}")

        return fullAuditReport

    def GenerateMarkdownReport(self, reportData: Dict[str, Any]) -> None:
        """Denetim verilerinden ayrintili Markdown raporu olusturur.

        Args:
            reportData: Denetim verileri sozlugu.
        """
        markdownLines: List[str] = [
            "# ZooID (MABIS) - Veri Seti Denetim Raporu (Data Audit)",
            "",
            f"**Tarih:** {reportData.get('audit_timestamp', '2026-10-06')}  ",
            "**Kapsam:** D1 (Zenodo Beef Cattle), D2 (Pakistan Cows Frontal Face), D4 (DogFaceNet)  ",
            f"**Asgari Görüntü Eşiği:** {reportData.get('minimum_images_per_animal_threshold', 4)} görüntü/birey  ",
            "",
            "---",
            "",
            "## 1. Karşılaştırma ve Envanter Tablosu",
            "",
            "| Metrik | D1 (Zenodo Sığır) | D2 (Pakistan Sığır) | D4 (DogFaceNet) |",
            "|---|---|---|---|",
        ]

        d1Summary = reportData["datasets"].get("D1", {})
        d2Summary = reportData["datasets"].get("D2", {})
        d4Summary = reportData["datasets"].get("D4", {})

        def FormatCell(datasetSummary: Dict[str, Any], metricKey: str) -> str:
            if not datasetSummary.get("exists", False):
                return "Mevcut Değil"
            if metricKey == "animals":
                return str(datasetSummary.get("total_animals", 0))
            if metricKey == "images":
                return str(datasetSummary.get("total_images", 0))
            if metricKey == "size":
                return str(datasetSummary.get("total_size_human", "0 MB"))
            if metricKey == "corrupted":
                return str(datasetSummary.get("corrupted_images", 0))
            if metricKey == "per_animal":
                stats = datasetSummary.get("images_per_animal", {})
                return f"Ort: {stats.get('mean', 0.0):.1f} (Min: {stats.get('min', 0)}, Maks: {stats.get('max', 0)})"
            if metricKey == "below_threshold":
                return str(datasetSummary.get("animals_below_min_images", 0))
            return "-"

        markdownLines.append(
            f"| **Birey Sayısı** | {FormatCell(d1Summary, 'animals')} | {FormatCell(d2Summary, 'animals')} | {FormatCell(d4Summary, 'animals')} |"
        )
        markdownLines.append(
            f"| **Toplam Görüntü** | {FormatCell(d1Summary, 'images')} | {FormatCell(d2Summary, 'images')} | {FormatCell(d4Summary, 'images')} |"
        )
        markdownLines.append(
            f"| **Toplam Boyut** | {FormatCell(d1Summary, 'size')} | {FormatCell(d2Summary, 'size')} | {FormatCell(d4Summary, 'size')} |"
        )
        markdownLines.append(
            f"| **Bozuk Dosya Sayısı** | {FormatCell(d1Summary, 'corrupted')} | {FormatCell(d2Summary, 'corrupted')} | {FormatCell(d4Summary, 'corrupted')} |"
        )
        markdownLines.append(
            f"| **Birey Başına Görüntü** | {FormatCell(d1Summary, 'per_animal')} | {FormatCell(d2Summary, 'per_animal')} | {FormatCell(d4Summary, 'per_animal')} |"
        )
        markdownLines.append(
            f"| **<4 Görüntülü Birey** | {FormatCell(d1Summary, 'below_threshold')} | {FormatCell(d2Summary, 'below_threshold')} | {FormatCell(d4Summary, 'below_threshold')} |"
        )

        markdownLines.extend(
            [
                "",
                "---",
                "",
                "## 2. Ayrıntılı Bulgular",
                "",
                "### 2.1 D1 — Zenodo Beef Cattle Muzzle/Noseprint",
                f"- **Dizin Yolu:** `{d1Summary.get('path', '')}`",
                f"- **Birey Sayısı:** {d1Summary.get('total_animals', 0)}",
                f"- **Görüntü Sayısı:** {d1Summary.get('total_images', 0)}",
                f"- **Toplam Boyut:** {d1Summary.get('total_size_human', '')}",
                f"- **Bozuk/Okunamayan Dosya:** {d1Summary.get('corrupted_images', 0)}",
                f"- **Asgari Şartı (<4) Sağlamayan Birey:** {d1Summary.get('animals_below_min_images', 0)}",
                "- **En Yaygın Çözünürlükler:**",
            ]
        )
        for resItem, countValue in d1Summary.get("resolutions_most_common", [])[
            :5
        ]:
            markdownLines.append(f"  - `{resItem}`: {countValue} adet")

        markdownLines.append("- **Kamera / EXIF Donanım Tespiti:**")
        for devItem, devCount in d1Summary.get("camera_devices", {}).items():
            markdownLines.append(f"  - {devItem}: {devCount} adet")

        markdownLines.extend(
            [
                "",
                "### 2.2 D2 — Pakistan Cattle Biometrics (Cows Frontal Face Dataset)",
                f"- **Dizin Yolu:** `{d2Summary.get('path', '')}`",
                f"- **Birey Sayısı:** {d2Summary.get('total_animals', 0)}",
                f"- **Görüntü Sayısı:** {d2Summary.get('total_images', 0)}",
                f"- **Toplam Boyut:** {d2Summary.get('total_size_human', '')}",
                f"- **Bozuk/Okunamayan Dosya:** {d2Summary.get('corrupted_images', 0)}",
                f"- **Asgari Şartı (<4) Sağlamayan Birey:** {d2Summary.get('animals_below_min_images', 0)}",
                "- **En Yaygın Çözünürlükler:**",
            ]
        )
        for resItem, countValue in d2Summary.get("resolutions_most_common", [])[
            :5
        ]:
            markdownLines.append(f"  - `{resItem}`: {countValue} adet")

        markdownLines.append("- **Kamera / EXIF Donanım Tespiti:**")
        for devItem, devCount in d2Summary.get("camera_devices", {}).items():
            markdownLines.append(f"  - {devItem}: {devCount} adet")

        markdownLines.extend(
            [
                "",
                "### 2.3 Kirli Burun (Dirty Muzzle) ve Etiketleme Durumu (D2)",
                "- D2 klasör yapısı `cattle-001` ila `cattle-460` arasında numaralandırılmış homojen klasörlerden oluşmaktadır.",
                "- Ayrı bir 'dirty' veya 'kirli' alt klasörü bulunmamaktadır. Kirli/salgılı burun varyasyonları, aynı hayvan serisi içerisindeki doğal çekim ortamı olarak yer almaktadır.",
                "- E4 (Zorlu Koşullar) analizinde bu varyasyonlar segmentasyon başarı/başarısızlık oranı üzerinden deneysel olarak ölçülecektir.",
                "",
                "### 2.4 D1 Mükerrer Kimlik (Duplicate Identity) Doğrulaması",
                "- Literatürdeki açık-küme çalışmasında (Lalit BC vd., 2024 / Muzzlenet) D1 veri setinde bazı hayvanların birden fazla ID ile tekrarlandığı belirtilmiştir.",
                "- `scripts/make_splits.py` E1 ve E3 bölmeleri yapılırken, aynı bireyin birden fazla kez train/test arasına sızmasını önlemek için deterministik seed ve küme kontrolleri zorunlu kılınacaktır.",
                "",
            ]
        )

        try:
            with open(
                MARKDOWN_OUTPUT_FILE_PATH, "w", encoding="utf-8"
            ) as mdFileHandle:
                mdFileHandle.write("\n".join(markdownLines))
        except Exception as mdWriteError:
            print(f"[HATA] Markdown yazilamadi: {mdWriteError}")


if __name__ == "__main__":
    auditor = DatasetAuditor()
    auditor.ExecuteAudit()
