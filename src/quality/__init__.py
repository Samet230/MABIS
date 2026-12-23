"""ZooID (MABIS) Kalite Kapisi Paketi (dairesel import onlemek icin tembel disa aktarim)."""

__all__ = ["QualityGate", "QualityAssessmentResult", "check_quality"]


def __getattr__(name: str):
    if name in __all__:
        from src.quality import gate
        return getattr(gate, name)
    raise AttributeError(f"module {__name__!r} has no attribute {name!r}")
