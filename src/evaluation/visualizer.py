from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple, Union
import matplotlib
# Sunucu/test ortamında GUI penceresi açılmasını engellemek için 'Agg' backend
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd
import seaborn as sns

from src.utils.config import FIGURES_DIR, TABLES_DIR
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ResultVisualizer")


class ResultVisualizer:
    """Akademik rapor ve makale için grafik, ısı haritası ve özet tabloları üreten sınıf."""

    def __init__(
        self,
        figuresDirectory: Path = FIGURES_DIR,
        tablesDirectory: Path = TABLES_DIR,
    ) -> None:
        """Görselleştiriciyi başlatır."""
        self.figuresDirectory = Path(figuresDirectory).resolve()
        self.tablesDirectory = Path(tablesDirectory).resolve()
        self.figuresDirectory.mkdir(parents=True, exist_ok=True)
        self.tablesDirectory.mkdir(parents=True, exist_ok=True)

    def PlotConfusionMatrix(
        self,
        confusionMatrixArray: Union[List[List[int]], Any],
        classLabels: Sequence[str],
        outputFileName: str = "confusion_matrix.png",
        plotTitle: str = "ZooID Biyometrik Tanıma Karmaşıklık Matrisi",
    ) -> Path:
        """Karmaşıklık matrisini ısı haritası olarak çizer ve kaydeder."""
        destinationPath = self.figuresDirectory / outputFileName

        plt.figure(figsize=(8, 6))
        sns.heatmap(
            confusionMatrixArray,
            annot=True,
            fmt="d",
            cmap="Blues",
            xticklabels=classLabels,
            yticklabels=classLabels,
            cbar=True,
        )
        plt.title(plotTitle, fontsize=12, pad=12)
        plt.xlabel("Tahmin Edilen Birey", fontsize=10)
        plt.ylabel("Gerçek Birey", fontsize=10)
        plt.tight_layout()

        plt.savefig(destinationPath, dpi=300)
        plt.close()
        loggerInstance.info(f"Karmaşıklık matrisi kaydedildi: {destinationPath}")
        return destinationPath

    def PlotMethodComparison(
        self,
        comparisonData: Dict[str, float],
        outputFileName: str = "method_comparison.png",
        metricName: str = "Rank-1 Doğruluk",
    ) -> Path:
        """Farklı öznitelik çıkarma yöntemlerinin başarı oranlarını çubuk grafik olarak çizer."""
        destinationPath = self.figuresDirectory / outputFileName

        methodsList = list(comparisonData.keys())
        scoresList = [comparisonData[key] * 100.0 for key in methodsList]

        plt.figure(figsize=(9, 5))
        barColors = ["#2b5c8f", "#3c7cb8", "#4e9ce0", "#68b5f0", "#1a3b5c"][:len(methodsList)]
        barContainer = plt.bar(methodsList, scoresList, color=barColors, width=0.55)

        plt.axhline(90.0, color="#d9534f", linestyle="--", linewidth=1.5, label="Hedef Başarı (%90)")
        plt.ylim(0, 105)
        plt.title(f"Öznitelik Çıkarma Yöntemleri Karşılaştırması ({metricName})", fontsize=12, pad=12)
        plt.xlabel("Yöntem", fontsize=10)
        plt.ylabel(f"{metricName} (%)", fontsize=10)
        plt.legend(loc="lower right")

        # Çubukların üstüne sayısal yüzdeleri yaz
        for individualBar in barContainer:
            barHeight = individualBar.get_height()
            plt.text(
                individualBar.get_x() + individualBar.get_width() / 2.0,
                barHeight + 1.5,
                f"%{barHeight:.1f}",
                ha="center",
                va="bottom",
                fontsize=9,
                fontweight="bold",
            )

        plt.tight_layout()
        plt.savefig(destinationPath, dpi=300)
        plt.close()
        loggerInstance.info(f"Yöntem karşılaştırma grafiği kaydedildi: {destinationPath}")
        return destinationPath

    def SaveSummaryTable(
        self,
        recordRows: List[Dict[str, Any]],
        outputFileName: str = "evaluation_summary.csv",
    ) -> Path:
        """Deney sonuçlarını pandas DataFrame üzerinden CSV tablosu olarak kaydeder."""
        destinationPath = self.tablesDirectory / outputFileName
        try:
            dataframeInstance = pd.DataFrame(recordRows)
            dataframeInstance.to_csv(destinationPath, index=False, encoding="utf-8-sig")
            loggerInstance.info(f"Özet tablo kaydedildi: {destinationPath}")
            return destinationPath
        except Exception as saveError:
            loggerInstance.error(f"Tablo kaydetme hatası: {saveError}")
            raise

    def PlotROCCurve(
        self,
        farList: Sequence[float],
        tarList: Sequence[float],
        aurocValue: float,
        eerPoint: Optional[Tuple[float, float]] = None,
        outputFileName: str = "roc_curve.png",
        plotTitle: str = "ZooID Biyometrik ROC Eğrisi",
    ) -> Path:
        """Biyometrik doğrulama veya açık-küme için ROC eğrisini çizer ve kaydeder."""
        destinationPath = self.figuresDirectory / outputFileName

        try:
            plt.figure(figsize=(7, 6))
            plt.plot(
                farList,
                tarList,
                color="#2b5c8f",
                linewidth=2.0,
                label=f"ROC (AUC = {aurocValue:.4f})",
            )
            # Rastgele sınıflandırıcı referans çizgisi
            plt.plot(
                [0.0, 1.0],
                [0.0, 1.0],
                color="#888888",
                linestyle="--",
                linewidth=1.0,
                label="Rastgele Tahmin",
            )

            if eerPoint is not None:
                eerFar, eerTar = eerPoint
                plt.scatter(
                    [eerFar],
                    [eerTar],
                    color="#d9534f",
                    s=60,
                    zorder=5,
                    label=f"EER Noktası ({eerFar:.3f}, {eerTar:.3f})",
                )

            plt.xlim([0.0, 1.0])
            plt.ylim([0.0, 1.05])
            plt.xlabel("Yanlış Kabul Oranı (FAR / FPR)", fontsize=10)
            plt.ylabel("Doğru Kabul Oranı (TAR / TPR)", fontsize=10)
            plt.title(plotTitle, fontsize=12, pad=12)
            plt.grid(True, linestyle=":", alpha=0.6)
            plt.legend(loc="lower right", fontsize=9)
            plt.tight_layout()

            plt.savefig(destinationPath, dpi=300)
            loggerInstance.info(f"ROC eğrisi kaydedildi: {destinationPath}")
            return destinationPath
        except Exception as plotError:
            loggerInstance.error(f"ROC eğrisi çizim hatası: {plotError}")
            raise
        finally:
            plt.close()

    def PlotDETCurve(
        self,
        farList: Sequence[float],
        frrList: Sequence[float],
        eerPoint: Optional[Tuple[float, float]] = None,
        outputFileName: str = "det_curve.png",
        plotTitle: str = "ZooID Hata Takas (DET) Eğrisi",
    ) -> Path:
        """FAR vs FRR hata takas (Detection Error Tradeoff) eğrisini çizer ve kaydeder."""
        destinationPath = self.figuresDirectory / outputFileName

        try:
            plt.figure(figsize=(7, 6))
            plt.plot(
                farList,
                frrList,
                color="#d9534f",
                linewidth=2.0,
                label="DET Eğrisi (FAR vs FRR)",
            )

            if eerPoint is not None:
                eerFar, eerFrr = eerPoint
                plt.scatter(
                    [eerFar],
                    [eerFrr],
                    color="#2b5c8f",
                    s=60,
                    zorder=5,
                    label=f"EER (Eşit Hata = %{eerFar * 100:.2f})",
                )

            plt.xlim([0.0, 1.0])
            plt.ylim([0.0, 1.0])
            plt.xlabel("Yanlış Kabul Oranı (FAR)", fontsize=10)
            plt.ylabel("Yanlış Ret Oranı (FRR)", fontsize=10)
            plt.title(plotTitle, fontsize=12, pad=12)
            plt.grid(True, linestyle=":", alpha=0.6)
            plt.legend(loc="upper right", fontsize=9)
            plt.tight_layout()

            plt.savefig(destinationPath, dpi=300)
            loggerInstance.info(f"DET eğrisi kaydedildi: {destinationPath}")
            return destinationPath
        except Exception as plotError:
            loggerInstance.error(f"DET eğrisi çizim hatası: {plotError}")
            raise
        finally:
            plt.close()

    def PlotScoreDistributions(
        self,
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
        decisionThreshold: Optional[float] = None,
        outputFileName: str = "score_distribution.png",
        plotTitle: str = "ZooID Biyometrik Benzerlik Skor Dağılımları",
    ) -> Path:
        """Gerçek (genuine) ve sahte (impostor) skor dağılımlarını histogram ve KDE ile çizer."""
        destinationPath = self.figuresDirectory / outputFileName

        try:
            plt.figure(figsize=(8, 5))
            if len(impostorScores) > 0:
                sns.histplot(
                    impostorScores,
                    color="#d9534f",
                    label=f"Sahte / Yabancı (N={len(impostorScores)})",
                    kde=True,
                    stat="density",
                    bins=30,
                    alpha=0.4,
                )
            if len(genuineScores) > 0:
                sns.histplot(
                    genuineScores,
                    color="#2b5c8f",
                    label=f"Gerçek Eşleşme (N={len(genuineScores)})",
                    kde=True,
                    stat="density",
                    bins=30,
                    alpha=0.4,
                )

            if decisionThreshold is not None:
                plt.axvline(
                    decisionThreshold,
                    color="#28a745",
                    linestyle="--",
                    linewidth=2.0,
                    label=f"Karar Eşiği ({decisionThreshold:.3f})",
                )

            plt.title(plotTitle, fontsize=12, pad=12)
            plt.xlabel("Biyometrik Benzerlik Skoru", fontsize=10)
            plt.ylabel("Yoğunluk (Density)", fontsize=10)
            plt.legend(loc="upper right", fontsize=9)
            plt.tight_layout()

            plt.savefig(destinationPath, dpi=300)
            loggerInstance.info(f"Skor dağılımı kaydedildi: {destinationPath}")
            return destinationPath
        except Exception as plotError:
            loggerInstance.error(f"Skor dağılımı çizim hatası: {plotError}")
            raise
        finally:
            plt.close()
