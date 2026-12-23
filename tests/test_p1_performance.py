"""ZooID (MABIS) - P1 Eşzamanlılık, Galeri Önbelleği, Upload Limiti ve Tesis İzolasyonu Testleri."""

from pathlib import Path
from fastapi.testclient import TestClient
import numpy as np

from api.main import app
from api.runtime import (
    MAX_UPLOAD_BYTES,
    GetWorkerPreprocessor,
    GetWorkerQualityGate,
    GetWorkerSegmentationRouter,
)
from src.database.db_manager import DatabaseManager, ShouldSeedDemoData
from src.utils.security import CreateAccessToken

apiClient = TestClient(app)


def test_species_gallery_cache_hit_and_write_invalidation(tmp_path: Path, monkeypatch) -> None:
    """GetRecordsBySpecies önbellekten hizmet vermeli ve yazma işlemlerinde temizlenmelidir."""
    isolatedDb = DatabaseManager(databasePath=tmp_path / "gallery_cache.db")
    featureSample = np.linspace(0.1, 0.9, 32, dtype=np.float32)

    isolatedDb.RegisterAnimal(
        animalId="TR-CACHE-001",
        speciesName="cattle",
        featureVector=featureSample,
        metadataDict={"ownerName": "İlk Sahip"},
    )

    firstRead = isolatedDb.GetRecordsBySpecies("cattle")
    assert len(firstRead) == 1
    assert firstRead[0][0] == "TR-CACHE-001"
    assert firstRead[0][2].get("ownerName") == "İlk Sahip"

    originalGetConnection = isolatedDb.GetConnection
    connectionCallCount = 0

    def CountingGetConnection():
        nonlocal connectionCallCount
        connectionCallCount += 1
        return originalGetConnection()

    monkeypatch.setattr(isolatedDb, "GetConnection", CountingGetConnection)
    cachedRead = isolatedDb.GetRecordsBySpecies("cattle")
    assert connectionCallCount == 0
    assert len(cachedRead) == 1
    assert cachedRead[0][0] == "TR-CACHE-001"

    # Döndürülen metadata kopyası üzerinde yapılan mutasyon önbelleği bozmamalıdır
    cachedRead[0][2]["ownerName"] = "Yerel Değişiklik"
    secondCachedRead = isolatedDb.GetRecordsBySpecies("cattle")
    assert secondCachedRead[0][2].get("ownerName") == "İlk Sahip"

    monkeypatch.undo()
    updatedRows = isolatedDb.UpdateAnimal(
        animalId="TR-CACHE-001",
        metadataUpdates={"ownerName": "Güncel Sahip"},
        speciesName="cattle",
    )
    assert updatedRows == 1
    afterUpdate = isolatedDb.GetRecordsBySpecies("cattle")
    assert afterUpdate[0][2].get("ownerName") == "Güncel Sahip"

    deletedRows = isolatedDb.DeleteAnimal(animalId="TR-CACHE-001", speciesName="cattle")
    assert deletedRows == 1
    assert isolatedDb.GetRecordsBySpecies("cattle") == []

    isolatedDb.RegisterAnimal("TR-CACHE-002", "cattle", featureSample, {"ownerName": "Test"})
    assert len(isolatedDb.GetRecordsBySpecies("cattle")) == 1
    isolatedDb.ClearDatabase(speciesName="cattle")
    assert isolatedDb.GetRecordsBySpecies("cattle") == []


def test_demo_seed_flag_and_facility_operations_isolation(tmp_path: Path, monkeypatch) -> None:
    """MABIS_SEED_DEMO=false iken demo verisi eklenmemeli ve yeni kurumlar kendi boş listesini görmelidir."""
    monkeypatch.setenv("MABIS_SEED_DEMO", "false")
    assert ShouldSeedDemoData() is False

    cleanDb = DatabaseManager(databasePath=tmp_path / "clean_no_seed.db")
    assert cleanDb.GetUserByEmail("ahmet.yilmaz@email.com") is None
    cleanOps, cleanChecks = cleanDb.GetFacilityOperations("FAC-1042")
    assert cleanOps == []
    assert cleanChecks == []

    monkeypatch.setenv("MABIS_SEED_DEMO", "true")
    assert ShouldSeedDemoData() is True
    seededDb = DatabaseManager(databasePath=tmp_path / "with_seed.db")
    defaultOps, defaultChecks = seededDb.GetFacilityOperations("FAC-1042")
    assert len(defaultOps) >= 1
    assert len(defaultChecks) >= 1

    # Yeni kayıt olan kurumsal kullanıcının tesisi FAC-1042 operasyonlarını görmemelidir
    newFacilityOps, newFacilityChecks = seededDb.GetFacilityOperations("FAC-usr_new_corp_01")
    assert newFacilityOps == []
    assert newFacilityChecks == []

    newCorpToken = CreateAccessToken(
        userId="usr_new_corp_01",
        email="yeni@kurum.local",
        role="farm_manager",
    )
    response = apiClient.get(
        "/auth/facility/operations",
        headers={"Authorization": f"Bearer {newCorpToken}"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["success"] is True
    assert body["activeOperations"] == []
    assert body["healthChecks"] == []


def test_upload_size_limit_returns_413() -> None:
    """10 MB üzerindeki dosya yüklemeleri HTTP 413 ile reddedilmelidir."""
    oversizedBytes = b"Z" * (MAX_UPLOAD_BYTES + 2048)

    qualityResponse = apiClient.post(
        "/quality",
        files={"image": ("oversized.jpg", oversizedBytes, "image/jpeg")},
    )
    assert qualityResponse.status_code == 413

    identifyResponse = apiClient.post(
        "/identify",
        data={"species": "cattle", "top_k": "1"},
        files={"image": ("oversized.jpg", oversizedBytes, "image/jpeg")},
    )
    assert identifyResponse.status_code == 413


def test_worker_thread_local_singletons_reuse_instances() -> None:
    """Aynı işçi iş parçacığı içindeki worker singleton nesneleri yeniden kullanılmalıdır."""
    assert GetWorkerQualityGate() is GetWorkerQualityGate()
    assert GetWorkerPreprocessor() is GetWorkerPreprocessor()
    assert GetWorkerSegmentationRouter() is GetWorkerSegmentationRouter()
