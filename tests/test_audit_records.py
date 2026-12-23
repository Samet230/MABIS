"""ZooID (MABIS) - Kayıt Yönetimi ve Denetim İzi Birim Testleri (FR-10).

DatabaseManager delete/update metodları, audit_logs tablosu ve FastAPI /animals, /audit-logs
uç noktalarının işlevselliğini ve veri tutarlılığını test eder.
"""

from pathlib import Path
import numpy as np
import pytest
from fastapi.testclient import TestClient

from api.main import app
from src.database.db_manager import DatabaseManager
from src.utils.security import ADMIN_API_KEY, CreateAccessToken


@pytest.fixture
def temp_database(tmp_path: Path) -> DatabaseManager:
    """Geçici SQLite veritabanı yöneticisi üretir."""
    dbFile = tmp_path / "test_audit_mabis.db"
    return DatabaseManager(databasePath=dbFile)


@pytest.fixture
def api_test_client() -> TestClient:
    """FastAPI TestClient örneği sağlar."""
    return TestClient(app)


def test_audit_log_on_register(temp_database: DatabaseManager) -> None:
    """RegisterAnimal çağrıldığında audit_logs tablosuna otomatik REGISTER kaydı düşmeli."""
    dummyVector = np.ones(128, dtype=np.float32)
    temp_database.RegisterAnimal(
        animalId="COW_AUDIT_01",
        speciesName="cattle",
        featureVector=dummyVector,
        metadataDict={"operator_id": "vet_ahmet", "barn": "Barn_A"},
    )

    logs = temp_database.GetAuditLogs(animalId="COW_AUDIT_01")
    assert len(logs) >= 1
    latestLog = logs[0]
    assert latestLog["actionType"] == "REGISTER"
    assert latestLog["animalId"] == "COW_AUDIT_01"
    assert latestLog["species"] == "cattle"
    assert latestLog["operatorId"] == "vet_ahmet"
    assert "Barn_A" in str(latestLog["details"])


def test_delete_animal_success_and_audit(temp_database: DatabaseManager) -> None:
    """DeleteAnimal var olan hayvanın tüm karelerini silmeli ve DELETE audit logu oluşturmalı."""
    dummyVector = np.ones(64, dtype=np.float32)
    # Aynı hayvana 3 kare ekle
    temp_database.RegisterAnimal("COW_TO_DELETE", "cattle", dummyVector)
    temp_database.RegisterAnimal("COW_TO_DELETE", "cattle", dummyVector)
    temp_database.RegisterAnimal("COW_TO_DELETE", "cattle", dummyVector)

    assert temp_database.CountRecords("cattle") == 3

    # Sil
    deletedCount = temp_database.DeleteAnimal(
        animalId="COW_TO_DELETE",
        speciesName="cattle",
        operatorId="admin_user",
        reason="sold_to_other_farm",
    )
    assert deletedCount == 3
    assert temp_database.CountRecords("cattle") == 0

    # Audit log doğrula
    logs = temp_database.GetAuditLogs(animalId="COW_TO_DELETE", actionType="DELETE")
    assert len(logs) == 1
    deleteLog = logs[0]
    assert deleteLog["actionType"] == "DELETE"
    assert deleteLog["operatorId"] == "admin_user"
    assert deleteLog["details"]["deletedCount"] == 3
    assert deleteLog["details"]["reason"] == "sold_to_other_farm"


def test_delete_nonexistent_animal(temp_database: DatabaseManager) -> None:
    """Var olmayan bir hayvan silinmek istendiğinde 0 dönmeli ve hata fırlatmamalıdır."""
    deletedCount = temp_database.DeleteAnimal("NONEXISTENT_COW", "cattle")
    assert deletedCount == 0


def test_update_animal_id_and_metadata(temp_database: DatabaseManager) -> None:
    """UpdateAnimal hayvan kimliğini değiştirmeli, meta verileri birleştirmeli ve UPDATE audit logu üretmelidir."""
    dummyVector = np.ones(32, dtype=np.float32)
    temp_database.RegisterAnimal(
        animalId="OLD_TAG_101",
        speciesName="cattle",
        featureVector=dummyVector,
        metadataDict={"breed": "Holstein", "color": "black_white"},
    )

    updatedCount = temp_database.UpdateAnimal(
        animalId="OLD_TAG_101",
        newAnimalId="NEW_TAG_202",
        metadataUpdates={"ear_tag_replaced": True, "vaccination_date": "2026-10-07"},
        speciesName="cattle",
        operatorId="vet_mehmet",
    )
    assert updatedCount == 1

    # Eski kimlikle sorgulanınca bulunamamalı
    oldRecords = temp_database.GetRecordsByAnimalId("OLD_TAG_101")
    assert len(oldRecords) == 0

    # Yeni kimlikle sorgulanınca meta veriler birleşmiş olmalı
    newRecords = temp_database.GetRecordsByAnimalId("NEW_TAG_202")
    assert len(newRecords) == 1
    newMeta = newRecords[0][2]
    assert newMeta["breed"] == "Holstein"
    assert newMeta["ear_tag_replaced"] is True
    assert newMeta["vaccination_date"] == "2026-10-07"

    # Audit log doğrula
    updateLogs = temp_database.GetAuditLogs(animalId="NEW_TAG_202", actionType="UPDATE")
    assert len(updateLogs) == 1
    updateLog = updateLogs[0]
    assert updateLog["operatorId"] == "vet_mehmet"
    assert updateLog["details"]["oldAnimalId"] == "OLD_TAG_101"
    assert updateLog["details"]["newAnimalId"] == "NEW_TAG_202"


def test_api_records_endpoints_crud_flow(api_test_client: TestClient) -> None:
    """FastAPI DELETE /animals, PUT /animals ve GET /audit-logs uç noktaları test edilir."""
    # 1. API üzerinden önce kayıt yapalım
    import io
    dummyFileContent = b"\xff\xd8\xff\xe0" + b"\x00" * 200
    regResponse = api_test_client.post(
        "/register",
        data={"animal_id": "API_TEST_COW_01", "species": "cattle"},
        files=[("images", ("test_cow.jpg", io.BytesIO(dummyFileContent), "image/jpeg"))],
    )
    # Eğer görüntü decode edilemezse veya kayıt dönerse kontrol et
    # Doğrudan database üzerinden ekleyip API ile silelim (daha izole ve deterministik)
    db = DatabaseManager()
    dummyVector = np.ones(128, dtype=np.float32)
    db.RegisterAnimal("API_COW_TARGET", "cattle", dummyVector, metadataDict={"note": "api_test"})

    # 2. PUT /animals/{animal_id} (Yetkisiz istek 401 dönmeli)
    unauthPut = api_test_client.put(
        "/animals/API_COW_TARGET",
        json={"newAnimalId": "API_COW_UPDATED"},
    )
    assert unauthPut.status_code == 401

    authHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='vet_tester', email='vet@mabis.local', role='veterinarian')}"
    }
    putResponse = api_test_client.put(
        "/animals/API_COW_TARGET",
        headers=authHeaders,
        json={
            "newAnimalId": "API_COW_UPDATED",
            "metadataUpdates": {"status": "healthy"},
            "species": "cattle",
            "operatorId": "api_tester",
        },
    )
    assert putResponse.status_code == 200
    putData = putResponse.json()
    assert putData["success"] is True
    assert putData["oldAnimalId"] == "API_COW_TARGET"
    assert putData["newAnimalId"] == "API_COW_UPDATED"
    assert putData["updatedRecordsCount"] >= 1

    # 3. GET /audit-logs
    getLogsResponse = api_test_client.get(
        "/audit-logs?animal_id=API_COW_UPDATED&limit=10",
        headers=authHeaders,
    )
    assert getLogsResponse.status_code == 200
    logsData = getLogsResponse.json()
    assert logsData["total"] >= 1
    assert any(log["actionType"] == "UPDATE" for log in logsData["logs"])

    # 4. DELETE /animals/{animal_id}
    deleteResponse = api_test_client.delete(
        "/animals/API_COW_UPDATED?species=cattle&operator_id=api_tester&reason=test_cleanup",
        headers=authHeaders,
    )
    assert deleteResponse.status_code == 200
    delData = deleteResponse.json()
    assert delData["success"] is True
    assert delData["animalId"] == "API_COW_UPDATED"
    assert delData["deletedRecordsCount"] >= 1

    # 5. Silinen hayvanı tekrar silmeye çalışınca 404 dönmeli
    delNotFoundResponse = api_test_client.delete(
        "/animals/API_COW_UPDATED?species=cattle",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert delNotFoundResponse.status_code == 404
