"""ZooID (MABIS) - FastAPI Ana Uygulama Modulu (FastAPI Entrypoint).

Bu modul REST API uc noktalarini, saglik kontrolunu (/health),
CORS yapilandirmasini ve guvenli gunlukleme (logging) katmanini baslatir.
Goruntu isleme ve biyometrik tanima mantigi 'src/' modullerine delege edilir.
"""

from contextlib import asynccontextmanager
import time
from typing import AsyncGenerator
from fastapi import FastAPI, Request, Response, status
from fastapi.middleware.cors import CORSMiddleware

from api.routers.admin import router as adminRouter
from api.routers.auth import router as authRouter, supabaseClientInstance as authSupabaseClient
from api.routers.identification import router as identificationRouter
from api.routers.individual import router as individualRouter
from api.routers.invitations import router as invitationsRouter
from api.routers.map import router as mapRouter
from api.routers.quality import router as qualityRouter
from api.routers.records import router as recordsRouter
from api.routers.registration import router as registrationRouter
from api.routers.stray import router as strayRouter
from api.routers.support import router as supportRouter
from api.routers.verification import router as verificationRouter
from api.schemas import HealthCheckResponse
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ZooIdApiServer")

# API Sabitleri
API_TITLE: str = "ZooID (MABIS) Biometric Identification API"
API_VERSION: str = "1.0.0"
API_DESCRIPTION: str = (
    "Sigir odakli biyometrik kimlik kaydi, tanima ve dogrulama REST API servisi."
)


@asynccontextmanager
async def LifespanContext(applicationInstance: FastAPI) -> AsyncGenerator[None, None]:
    """Uygulama yasam dongusu yoneticisi (Startup ve Shutdown)."""
    _ = applicationInstance
    loggerInstance.info("ZooID FastAPI sunucusu baslatiliyor...")
    try:
        yield
    finally:
        await authSupabaseClient.Close()
        loggerInstance.info("ZooID FastAPI sunucusu kapatiliyor...")


app = FastAPI(
    title=API_TITLE,
    version=API_VERSION,
    description=API_DESCRIPTION,
    lifespan=LifespanContext,
    docs_url="/docs",
    redoc_url="/redoc",
)

# CORS Yapilandirmasi: T0.6 gereksinimi uyarinca varsayilan olarak kapali/kisitli
# Yalnizca yerel istemci ve mobil testler icin izin verilebilir origin'ler
ALLOWED_ORIGINS = [
    "http://localhost:8000",
    "http://127.0.0.1:8000",
]

app.add_middleware(
    CORSMiddleware,
    allow_origins=ALLOWED_ORIGINS,
    allow_credentials=True,
    allow_methods=["GET", "POST", "PUT", "DELETE"],
    allow_headers=["*"],
)


@app.middleware("http")
async def SafeAuditLoggingMiddleware(request: Request, callNext) -> Response:
    """Kisisel veri veya gorsel bayti icermeyen guvenli istek gunlukleme ara yazilimi."""
    requestStartTime = time.time()
    requestPath = request.url.path
    requestMethod = request.method

    try:
        responseInstance: Response = await callNext(request)
        elapsedDurationMs = (time.time() - requestStartTime) * 1000.0

        # Guvenli log: Gorsel icerigi veya parametreleri degil, sadece metod, yol ve kodu kaydeder
        loggerInstance.info(
            f"HTTP {requestMethod} {requestPath} -> Durum: {responseInstance.status_code} ({elapsedDurationMs:.2f}ms)"
        )
        return responseInstance

    except Exception as unhandledException:
        elapsedDurationMs = (time.time() - requestStartTime) * 1000.0
        loggerInstance.error(
            f"HTTP {requestMethod} {requestPath} HATA: {unhandledException} ({elapsedDurationMs:.2f}ms)"
        )
        raise unhandledException


@app.get(
    "/health",
    response_model=HealthCheckResponse,
    status_code=status.HTTP_200_OK,
    summary="Sistem Saglik Kontrolu",
    description="API servisinin ayakta oldugunu ve calistigini dogrular.",
    tags=["System"],
)
async def HealthCheckEndpoint() -> HealthCheckResponse:
    """Saglik durumu uc noktasi."""
    return HealthCheckResponse(
        status="healthy",
        service="ZooID API",
        version=API_VERSION,
    )


# Rotalari bagla
app.include_router(adminRouter)
app.include_router(authRouter)
app.include_router(qualityRouter)
app.include_router(registrationRouter)
app.include_router(verificationRouter)
app.include_router(identificationRouter)
app.include_router(recordsRouter)
app.include_router(individualRouter)
app.include_router(strayRouter)
app.include_router(mapRouter)
app.include_router(invitationsRouter)
app.include_router(supportRouter)


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("api.main:app", host="127.0.0.1", port=8000, reload=True)
