"""ZooID (MABIS) - Geriye Donuk Uyumluluk Katmani (Quality Gate Alias).

Bu modul 'src.quality.gate' modülündeki güncel QualityGate sinifini disa aktarir.
"""

from src.quality.gate import (
    DEFAULT_QUALITY_CONFIG_PATH,
    QualityAssessmentResult,
    QualityGate,
    check_quality,
)

__all__ = [
    "DEFAULT_QUALITY_CONFIG_PATH",
    "QualityAssessmentResult",
    "QualityGate",
    "check_quality",
]
