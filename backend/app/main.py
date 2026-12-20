"""Point d'entrée FastAPI du Waifu Recommendation Engine."""

from __future__ import annotations

import uuid

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from backend.app.api.v1 import health
from backend.app.api.v1.routes import (
    admin_router,
    auth_router,
    characters_router,
    favorites_router,
    feedback_router,
    preferences_router,
    ratings_router,
    recommendations_router,
    reports_router,
    settings_router,
)
from backend.app.core.config import get_settings
from backend.app.core.exceptions import AppError
from backend.app.core.logging import configure_logging


def create_app() -> FastAPI:
    settings = get_settings()
    configure_logging(settings.log_level)

    app = FastAPI(
        title=settings.app_name,
        version=settings.app_version,
        description="API commune multi-plateformes (Web, Android, Discord) versionnée sous /api/v1/.",
        openapi_url=f"{settings.api_prefix}/openapi.json",
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.origins_list(),
        allow_credentials=True,
        allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"],
        allow_headers=["Authorization", "Content-Type", "X-Request-ID"],
    )

    @app.middleware("http")
    async def attach_request_id(request: Request, call_next):
        req_id = request.headers.get("X-Request-ID") or str(uuid.uuid4())
        response = await call_next(request)
        response.headers["X-Request-ID"] = req_id
        return response

    @app.exception_handler(AppError)
    async def app_error_handler(_: Request, exc: AppError) -> JSONResponse:
        return JSONResponse(
            status_code=exc.status_code,
            content={"error": {"code": exc.code, "message": exc.message}},
        )

    @app.exception_handler(Exception)
    async def unhandled_error_handler(_: Request, __: Exception) -> JSONResponse:
        return JSONResponse(
            status_code=500,
            content={
                "error": {
                    "code": "internal_error",
                    "message": "Une erreur interne est survenue.",
                }
            },
        )

    prefix = settings.api_prefix
    for router in (
        health.router,
        auth_router,
        characters_router,
        favorites_router,
        ratings_router,
        feedback_router,
        recommendations_router,
        preferences_router,
        settings_router,
        reports_router,
        admin_router,
    ):
        app.include_router(router, prefix=prefix)

    return app


app = create_app()
