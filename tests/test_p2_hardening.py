"""ZooID (MABIS) - P2 SQLite İndeksleri ve Kaynak Kapanışı Doğrulama Testleri."""

import asyncio
from pathlib import Path

from src.database.db_manager import DatabaseManager
from src.database.supabase_client import SupabaseClient


def test_sqlite_performance_indexes_created(tmp_path: Path) -> None:
    """Tüm P2 performans indeksleri SQLite şemasında oluşturulmuş olmalıdır."""
    isolatedDb = DatabaseManager(databasePath=tmp_path / "indexes_check.db")
    connection = isolatedDb.GetConnection()
    try:
        expectedIndexes = {
            "team_invitations": {"idx_team_invitations_sender", "idx_team_invitations_recipient"},
            "support_tickets": {"idx_support_tickets_user"},
            "citizen_reports": {"idx_citizen_reports_status_loc"},
            "map_focus_points": {"idx_map_focus_points_filter"},
            "facility_operations": {"idx_facility_operations_facility"},
        }
        for tableName, requiredIndexNames in expectedIndexes.items():
            rows = connection.execute(f"PRAGMA index_list('{tableName}');").fetchall()
            presentNames = {row[1] for row in rows}
            assert requiredIndexNames.issubset(presentNames), (
                f"{tableName} üzerinde eksik indeksler: {requiredIndexNames - presentNames}"
            )
    finally:
        connection.close()


def test_supabase_client_close_releases_pool() -> None:
    """SupabaseClient.Close() açık httpx havuzunu güvenle kapatıp sıfırlamalıdır."""

    async def RunPoolLifecycle() -> None:
        client = SupabaseClient(supabaseUrl="https://example.supabase.co", supabaseKey="dummy_key")
        httpClient = client._GetHttpClient()
        assert httpClient is not None
        assert not httpClient.is_closed
        await client.Close()
        assert httpClient.is_closed
        assert client._sharedClient is None
        # Tekrarlanan kapanış çağrıları idempotent olmalı
        await client.Close()

    asyncio.run(RunPoolLifecycle())
