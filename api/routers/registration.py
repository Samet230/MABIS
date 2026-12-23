"""ZooID (MABIS) - FastAPI Kayıt Uç Noktası (Registration Router).

FR-15 ve AGENTS.md gereksinimlerine uygun olarak çoklu kare biyometrik kayıt yapar.
Görüntü işleme mantığı içermez, doğrudan 'src.enrollment.EnrollmentManager' modülünü çağırır.
"""

from typing import Any, Dict, List, Optional
import cv2
from fastapi import APIRouter, Depends, File, Form, HTTPException, UploadFile, status
import numpy as np
from starlette.concurrency import run_in_threadpool

from api.runtime import GetWorkerEnrollmentManager, ReadUploadBytesWithLimit
from api.schemas import RegisterResponse
from src.database.db_manager import DatabaseManager
from src.utils.animal_media import SaveAnimalPassportPhotos
from src.utils.config import VALID_SPECIES
from src.utils.logger import GetLogger
from src.utils.security import GetOptionalAuthenticatedUser, SanitizeText

loggerInstance = GetLogger("ApiRegistration")
router = APIRouter(prefix="", tags=["Registration"])
registrationDbManager = DatabaseManager()


def _ProcessEnrollmentBatch(
    rawImagePayloads: List[bytes],
    cleanAnimalId: str,
    cleanSpecies: str,
    method: Optional[str],
    submittedFileCount: int,
    extraMetadata: Optional[dict] = None,
) -> RegisterResponse:
    """Yüklenen görselleri çözümleyip EnrollmentManager üzerinden işçi thread'inde kaydeder."""
    decodedImages: List[np.ndarray] = []
    for imageBytes in rawImagePayloads:
        try:
            numpyBuffer = np.frombuffer(imageBytes, dtype=np.uint8)
            decodedMatrix = cv2.imdecode(numpyBuffer, cv2.IMREAD_COLOR)
            if decodedMatrix is not None and decodedMatrix.size > 0:
                decodedImages.append(decodedMatrix)
        except Exception as decodeError:
            loggerInstance.warning(f"Kayıt görüntüsü çözümlenemedi: {decodeError}")

    if not decodedImages:
        raise ValueError("DECODE_EMPTY:Yüklenen dosyaların hiçbiri geçerli görüntü olarak okunamadı.")

    mergedMetadata = {"source": "fastapi_upload", "filenameCount": submittedFileCount}
    if extraMetadata:
        mergedMetadata.update(extraMetadata)

    manager = GetWorkerEnrollmentManager()
    summary = manager.EnrollAnimal(
        animalId=cleanAnimalId,
        speciesName=cleanSpecies,
        imageList=decodedImages,
        metadataDict=mergedMetadata,
        featureMethod=method,
    )

    allRejectionReasons: List[str] = []
    acceptedImageCandidates: List[np.ndarray] = []
    for shotItem in summary.shotAssessments:
        allRejectionReasons.extend(shotItem.rejectionReasons)
        sourceImageIndex = shotItem.shotIndex - 1
        if shotItem.isEnrolled and 0 <= sourceImageIndex < len(decodedImages):
            acceptedImageCandidates.append(decodedImages[sourceImageIndex])

    if summary.isEnrollmentSuccess and summary.acceptedShotsCount > 0:
        photosToPersist = acceptedImageCandidates if acceptedImageCandidates else decodedImages[:3]
        try:
            savedPhotoUrls = SaveAnimalPassportPhotos(
                animalId=summary.animalId,
                decodedImages=photosToPersist[:3],
                overwriteExisting=True,
            )
            if savedPhotoUrls:
                registrationDbManager.UpdateAnimal(
                    animalId=summary.animalId,
                    metadataUpdates={"photoUrls": savedPhotoUrls},
                    speciesName=summary.species,
                    operatorId=str((extraMetadata or {}).get("ownerUserId") or "system"),
                )
        except Exception as photoPersistError:
            loggerInstance.warning(
                f"Pasaport fotoğrafları kaydedilemedi ({summary.animalId}): {photoPersistError}"
            )

    return RegisterResponse(
        registered=summary.acceptedShotsCount if summary.isEnrollmentSuccess else 0,
        animalId=summary.animalId,
        species=summary.species,
        status="success" if summary.isEnrollmentSuccess else "failed",
        rejectionReasons=allRejectionReasons,
        statusMessage=summary.statusMessage,
    )


@router.post(
    "/register",
    response_model=RegisterResponse,
    status_code=status.HTTP_200_OK,
    summary="Çoklu kareyle hayvan biyometrik kaydı yap",
    description="Bir hayvan için 1 veya birden fazla kaliteli kare yükler. Asgari şartı sağlayanlar galeriye kaydedilir.",
)
async def RegisterAnimalEndpoint(
    animal_id: str = Form(..., description="Hayvan kimliği / küpe no"),
    species: str = Form(..., description="Hayvan türü ('cattle', 'dog', 'cat')"),
    images: List[UploadFile] = File(..., description="Yüklenecek biyometrik fotoğraflar"),
    method: Optional[str] = Form(None, description="Öznitelik yöntemi ('orb', 'sift', vb.)"),
    latitude: Optional[float] = Form(None, description="Kayıt enlem koordinatı"),
    longitude: Optional[float] = Form(None, description="Kayıt boylam koordinatı"),
    province: Optional[str] = Form(None, description="İl"),
    district: Optional[str] = Form(None, description="İlçe"),
    animal_name: Optional[str] = Form(None, description="Hayvan adı"),
    breed: Optional[str] = Form(None, description="Irk"),
    health_status: Optional[str] = Form(None, description="Sağlık durumu"),
    notes: Optional[str] = Form(None, description="Notlar"),
    owner_user_id: Optional[str] = Form(None, description="Kaydı yapan kullanıcı kimliği"),
    contact_name: Optional[str] = Form(None, description="Sahip veya sorumlu adı"),
    contact_phone: Optional[str] = Form(None, description="İletişim telefonu"),
    contact_email: Optional[str] = Form(None, description="İletişim e-postası"),
    coat_color: Optional[str] = Form(None, description="Tüy/kıl rengi"),
    age: Optional[str] = Form(None, description="Yaş bilgisi"),
    gender: Optional[str] = Form(None, description="Cinsiyet bilgisi"),
    neutered_status: Optional[str] = Form(None, description="Kısırlaştırma durumu"),
    ownership_type: Optional[str] = Form(None, description="Sahiplik durumu"),
    microchip_or_tag: Optional[str] = Form(None, description="Mikroçip veya küpe numarası"),
    barn_name: Optional[str] = Form(None, description="İşletme/kurum/barınak adı"),
    currentUser: Optional[Dict[str, Any]] = Depends(GetOptionalAuthenticatedUser),
) -> RegisterResponse:
    """Çoklu kareyle biyometrik kayıt işlemini gerçekleştirir."""
    cleanSpecies = species.strip().lower()
    if cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{species}'. Desteklenenler: {VALID_SPECIES}",
        )

    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="animal_id boş olamaz.",
        )

    if not images:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="En az 1 görüntü yüklenmelidir.",
        )

    rawImagePayloads: List[bytes] = []
    for imageFile in images:
        try:
            imageBytes = await ReadUploadBytesWithLimit(imageFile)
            if imageBytes:
                rawImagePayloads.append(imageBytes)
        except HTTPException:
            raise
        except Exception as readError:
            loggerInstance.warning(f"Görüntü okunamadı ({imageFile.filename}): {readError}")

    if not rawImagePayloads:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Yüklenen dosyaların hiçbiri geçerli görüntü olarak okunamadı.",
        )

    extraMetadata: dict = {}
    if latitude is not None and longitude is not None:
        extraMetadata["latitude"] = latitude
        extraMetadata["longitude"] = longitude
    if province and province.strip():
        extraMetadata["province"] = province.strip()
    if district and district.strip():
        extraMetadata["district"] = district.strip()
    if animal_name and animal_name.strip():
        extraMetadata["name"] = animal_name.strip()
    if breed and breed.strip():
        extraMetadata["breed"] = breed.strip()
    if health_status and health_status.strip():
        extraMetadata["healthStatus"] = health_status.strip()
    if notes and notes.strip():
        extraMetadata["notes"] = notes.strip()
    if owner_user_id and owner_user_id.strip():
        extraMetadata["ownerUserId"] = owner_user_id.strip()
    elif currentUser and currentUser.get("userId"):
        extraMetadata["ownerUserId"] = str(currentUser.get("userId")).strip()

    optionalFieldMappings = (
        ("contactName", contact_name),
        ("contactPhone", contact_phone),
        ("contactEmail", contact_email),
        ("coatColor", coat_color),
        ("age", age),
        ("gender", gender),
        ("neuteredStatus", neutered_status),
        ("ownershipType", ownership_type),
        ("microchipOrTag", microchip_or_tag),
        ("barnName", barn_name),
    )
    for metadataKey, rawFieldValue in optionalFieldMappings:
        if rawFieldValue and rawFieldValue.strip():
            extraMetadata[metadataKey] = SanitizeText(rawFieldValue.strip())

    if currentUser and currentUser.get("userId"):
        authUserId = str(currentUser.get("userId")).strip()
        try:
            userRow = await run_in_threadpool(registrationDbManager.GetUserById, authUserId)
            profileRow = await run_in_threadpool(registrationDbManager.GetUserProfile, authUserId)
            if not extraMetadata.get("contactName"):
                resolvedName = str(
                    (profileRow or {}).get("fullName")
                    or (userRow or {}).get("full_name")
                    or ""
                ).strip()
                if resolvedName:
                    extraMetadata["contactName"] = resolvedName
            if not extraMetadata.get("contactEmail"):
                resolvedEmail = str(
                    (profileRow or {}).get("email")
                    or (userRow or {}).get("email")
                    or currentUser.get("email")
                    or ""
                ).strip()
                if resolvedEmail:
                    extraMetadata["contactEmail"] = resolvedEmail
            if not extraMetadata.get("contactPhone"):
                resolvedPhone = str((profileRow or {}).get("phoneNumber") or "").strip()
                if resolvedPhone:
                    extraMetadata["contactPhone"] = resolvedPhone
            if not extraMetadata.get("barnName") and userRow and userRow.get("barn_name"):
                extraMetadata["barnName"] = str(userRow.get("barn_name")).strip()
        except Exception as enrichError:
            loggerInstance.warning(f"Kayıt iletişim bilgisi zenginleştirilemedi ({authUserId}): {enrichError}")

    try:
        return await run_in_threadpool(
            _ProcessEnrollmentBatch,
            rawImagePayloads,
            cleanAnimalId,
            cleanSpecies,
            method,
            len(images),
            extraMetadata,
        )
    except ValueError as valueError:
        errorText = str(valueError)
        if errorText.startswith("DECODE_EMPTY:"):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=errorText.split(":", 1)[1],
            )
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kayıt işlemi sırasında sunucu hatası: {errorText}",
        )
    except Exception as processError:
        loggerInstance.error(f"Kayıt API hatası: {processError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kayıt işlemi sırasında sunucu hatası: {str(processError)}",
        )
