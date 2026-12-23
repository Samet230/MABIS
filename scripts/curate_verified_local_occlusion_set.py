"""MABIS (ZooID) - Görsel Olarak Doğrulanmış Yerel D1+D2 Kirlilik Veri Seti Oluşturucu.

'results/mining_cattle_candidates.json' içindeki görsel ızgaralardan elle/görsel olarak
tek tek doğrulanmış etiketleri 'data/external/muzzle_quality/{clean_muzzle,occluded_muzzle}/<animal_id>/'
altına kopyalar. 'data/raw/' klasörüne ASLA dokunmaz.
"""

import json
from pathlib import Path
import shutil
import sys
from typing import Dict, List, Set

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

MINING_JSON = PROJECT_ROOT / "results" / "mining_cattle_candidates.json"
OUTPUT_ROOT = PROJECT_ROOT / "data" / "external" / "muzzle_quality"

# Görsel ızgaralardan (mining_d1_top_straw_1/2, mining_d1_top_mud, mining_d2_top_straw_1/2, mining_d2_top_mud)
# tek tek doğrulanmış GERÇEK saman / yem / kırıntı / çamur kaplı burunlar:
VERIFIED_OCCLUDED_TAGS: Dict[str, List[str]] = {
    "A_d1_top_straw_1": [
        "A01", "A02", "A03", "A04", "A05", "A06", "A07", "A08", "A09", "A10",
        "A11", "A12", "A13", "A14", "A15", "A16", "A17", "A19", "A20", "A21",
        "A22", "A24", "A25", "A32", "A33", "A34", "A41", "A44",
    ],
    "B_d1_top_straw_2": [
        "B01", "B02", "B03", "B04", "B05", "B06", "B07", "B08", "B09", "B10",
        "B11", "B12", "B13", "B14", "B15", "B16", "B17", "B18", "B19", "B25",
        "B28", "B29", "B30", "B32", "B34", "B37", "B39",
    ],
    "C_d2_top_straw_1": [
        "C03", "C06", "C08", "C15", "C17", "C22", "C23", "C24", "C26", "C27",
        "C32", "C35", "C38", "C39", "C40", "C43", "C47", "C49", "C50", "C51",
        "C54", "C55", "C57", "C58", "C59",
    ],
    "D_d2_top_straw_2": [
        "D04", "D06", "D08", "D10", "D11", "D12", "D13", "D15", "D17", "D18",
        "D19", "D20", "D21", "D22", "D26", "D27", "D29", "D33", "D34", "D35",
        "D37", "D38", "D39", "D40", "D44", "D45", "D46", "D47", "D50", "D52",
        "D56", "D58", "D59",
    ],
    "N_d2_top_mud": [
        "N03", "N22", "N28", "N29", "N37", "N39", "N42", "N45", "N50", "N51",
        "N52", "N53", "N57",
    ],
}

# Görsel olarak TEMİZ olduğu doğrulanmış zor negatifler (kahverengi/sarı deri, burun halatı, arka plan samanı):
VERIFIED_HARD_CLEAN_TAGS: Dict[str, List[str]] = {
    "A_d1_top_straw_1": [
        "A18", "A26", "A27", "A28", "A35", "A36", "A39", "A42", "A43", "A45",
        "A47", "A49", "A50", "A51", "A53", "A54", "A55", "A58", "A59", "A60",
    ],
    "B_d1_top_straw_2": [
        "B23", "B24", "B26", "B27", "B35", "B36", "B40", "B41", "B42", "B45",
        "B46", "B48", "B52", "B54", "B56", "B57", "B58", "B59", "B60",
    ],
    "M_d1_top_mud": [
        "M01", "M03", "M05", "M06", "M07", "M08", "M09", "M10", "M11", "M12",
        "M13", "M14", "M15", "M16", "M17", "M18", "M19", "M20", "M21", "M22",
        "M23", "M24", "M25", "M26", "M28", "M29", "M30", "M31", "M32", "M33",
        "M34", "M35", "M36", "M37", "M38", "M39", "M40", "M42", "M43", "M44",
        "M45", "M46", "M47", "M48", "M49", "M50", "M51", "M52", "M53", "M54",
        "M55", "M56", "M57", "M58", "M59",
    ],
    "C_d2_top_straw_1": [
        "C01", "C02", "C04", "C16", "C18", "C19", "C28", "C33", "C36", "C41",
        "C46", "C48", "C52", "C53", "C56",
    ],
    "D_d2_top_straw_2": [
        "D01", "D02", "D09", "D14", "D16", "D23", "D24", "D30", "D31", "D41",
        "D42", "D43", "D48", "D49", "D51", "D53", "D54", "D55", "D60",
    ],
    "N_d2_top_mud": [
        "N01", "N02", "N04", "N05", "N06", "N07", "N08", "N09", "N10", "N11",
        "N12", "N13", "N14", "N15", "N16", "N17", "N18", "N19", "N20", "N21",
        "N23", "N24", "N26", "N27", "N32", "N35", "N36", "N40", "N41", "N44",
        "N46", "N47", "N48", "N49", "N54", "N55", "N56", "N58", "N60",
    ],
}


def _CopyUnique(srcPath: Path, destClassDir: Path, animalId: str, copiedSet: Set[str]) -> bool:
    """Kaynak görseli hedef sınıf/hayvan klasörüne tekilleştirerek kopyalar."""
    resolved = str(srcPath.resolve())
    if resolved in copiedSet or not srcPath.is_file():
        return False
    targetDir = destClassDir / animalId
    targetDir.mkdir(parents=True, exist_ok=True)
    targetFile = targetDir / f"{animalId}_{srcPath.name}"
    if not targetFile.exists():
        shutil.copy2(str(srcPath), str(targetFile))
    copiedSet.add(resolved)
    return True


def Main() -> None:
    if not MINING_JSON.is_file():
        raise FileNotFoundError(f"Aday JSON bulunamadı: {MINING_JSON}")

    miningData = json.loads(MINING_JSON.read_text(encoding="utf-8"))
    grids = miningData["grids"]

    if OUTPUT_ROOT.exists():
        shutil.rmtree(OUTPUT_ROOT)
    cleanDir = OUTPUT_ROOT / "clean_muzzle"
    occDir = OUTPUT_ROOT / "occluded_muzzle"
    cleanDir.mkdir(parents=True, exist_ok=True)
    occDir.mkdir(parents=True, exist_ok=True)

    copiedPaths: Set[str] = set()
    occludedAnimals: Set[str] = set()
    occludedCount = 0
    for gridKey, tagList in VERIFIED_OCCLUDED_TAGS.items():
        tagSet = set(tagList)
        for entry in grids.get(gridKey, []):
            if entry.get("gridTag") in tagSet:
                if _CopyUnique(Path(entry["imagePath"]), occDir, entry["animalId"], copiedPaths):
                    occludedCount += 1
                    occludedAnimals.add(entry["animalId"])

    hardCleanCount = 0
    cleanAnimals: Set[str] = set()
    for gridKey, tagList in VERIFIED_HARD_CLEAN_TAGS.items():
        tagSet = set(tagList)
        for entry in grids.get(gridKey, []):
            if entry.get("gridTag") in tagSet:
                # Önemli: Aynı hayvanı hem temiz hem kirli olarak farklı gruplara dağıtmamak için
                # yalnızca animalId bazında çakışma kontrolü (clean_muzzle/occluded_muzzle) yapma —
                # split betiği etiket+animalId yerine animalId bazlı ayıracak şekilde güncellenecektir!
                if _CopyUnique(Path(entry["imagePath"]), cleanDir, entry["animalId"], copiedPaths):
                    hardCleanCount += 1
                    cleanAnimals.add(entry["animalId"])

    # Ek temiz D1 ve D2 çeşitlilik örnekleri (sadece henüz eklenmemiş hayvanlardan, hayvan başı 1 kare)
    extraCleanAdded = 0
    for poolKey, cap in (("d1CleanPool", 60), ("d2CleanPool", 60)):
        addedHere = 0
        for entry in miningData.get(poolKey, []):
            aid = entry["animalId"]
            if aid in cleanAnimals or aid in occludedAnimals:
                continue
            if _CopyUnique(Path(entry["imagePath"]), cleanDir, aid, copiedPaths):
                extraCleanAdded += 1
                addedHere += 1
                cleanAnimals.add(aid)
                if addedHere >= cap:
                    break

    print(
        f"Kürasyon tamamlandı -> occluded_muzzle: {occludedCount} ({len(occludedAnimals)} hayvan) | "
        f"clean_muzzle: {hardCleanCount + extraCleanAdded} (zor negatif={hardCleanCount}, ek temiz={extraCleanAdded}, {len(cleanAnimals)} hayvan)"
    )


if __name__ == "__main__":
    Main()
