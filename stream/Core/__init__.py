# Bu araç @keyiflerolsun tarafından | @KekikAkademi için yazılmıştır.

import os
from fastapi                 import FastAPI, Request, Response, HTTPException, Form, Depends
from fastapi.middleware.cors import CORSMiddleware
from fastapi.middleware.gzip import GZipMiddleware
from Core.Modules            import lifespan
from fastapi.staticfiles     import StaticFiles
from fastapi.responses       import JSONResponse, HTMLResponse, RedirectResponse, PlainTextResponse, FileResponse
from Settings                import PROJE

kekik_FastAPI = FastAPI(
    title       = PROJE,
    openapi_url = None,
    docs_url    = None,
    redoc_url   = None,
    lifespan    = lifespan
)

# ! ----------------------------------------» Middlewares

kekik_FastAPI.add_middleware(CORSMiddleware, allow_origins=["*"], allow_credentials=True, allow_methods=["*"], allow_headers=["*"])
kekik_FastAPI.add_middleware(GZipMiddleware, minimum_size=1000)

# NetMovies: env-tabanlı Basic Auth (AUTH_USER boşsa devre dışı)
from Core.Modules._auth import AdminAuthMiddleware, BasicAuthMiddleware
kekik_FastAPI.add_middleware(BasicAuthMiddleware)
# İzleme açık kalsa bile yönetim paneli ADMIN_PASS ile korunur
kekik_FastAPI.add_middleware(AdminAuthMiddleware)
# Tünelden açılan site için PIN kapısı (çerezle; TV istemcisini kırmaz).
from Core.Modules._pin import SitePinMiddleware
kekik_FastAPI.add_middleware(SitePinMiddleware)
# Yüklü uygulamanın cihaz kimliği → profil (geçmiş/favoriler profile özel).
from Core.Modules._profil import ProfileMiddleware
kekik_FastAPI.add_middleware(ProfileMiddleware)

# ! ----------------------------------------» Routers

from Core.Modules          import _guard, _istek, _hata, _security
from Public.Home.Routers   import home_router
from Public.API.v1.Routers import api_v1_router
from Public.Proxy.Routers  import proxy_router

kekik_FastAPI.include_router(home_router)
kekik_FastAPI.mount("/static/home", StaticFiles(directory="Public/Home/Static"), name="static_home")
# Surround test clips (lists/demo.m3u); FileResponse serves Range, so seeking works.
kekik_FastAPI.mount("/demo", StaticFiles(directory=os.getenv("DEMO_DIR", "/data/demo"), check_dir=False), name="demo")
# Downloaded movies (lists/indirilenler.m3u, Public/Home/Routers/indirilenler.py); read-only mounts.
kekik_FastAPI.mount("/yerel/sata", StaticFiles(directory="/yerel/sata", check_dir=False), name="yerel_sata")
kekik_FastAPI.mount("/yerel/usb", StaticFiles(directory="/yerel/usb", check_dir=False), name="yerel_usb")

kekik_FastAPI.include_router(api_v1_router)
kekik_FastAPI.include_router(proxy_router)
