"""Configuration typée du backend chargée uniquement depuis l'environnement."""

from __future__ import annotations

from functools import lru_cache
from typing import List

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    app_name: str = "Waifu Recommendation Engine API"
    app_env: str = "development"
    app_version: str = "0.1.0"
    log_level: str = "INFO"
    api_prefix: str = "/api/v1"

    cors_allowed_origins: str = "http://localhost:3000,http://127.0.0.1:3000"

    supabase_url: str = ""
    supabase_anon_key: str = ""
    supabase_service_role_key: str = ""
    supabase_jwt_secret: str = ""
    database_url: str = ""

    rate_limit_requests_per_minute: int = 120
    embedding_backend: str = "tf_idf"
    embedding_model_version: str = "tfidf-v1.0.0"

    def origins_list(self) -> List[str]:
        return [o.strip() for o in self.cors_allowed_origins.split(",") if o.strip()]

    def is_database_configured(self) -> bool:
        return bool(self.database_url.strip())

    def is_auth_configured(self) -> bool:
        return bool(self.supabase_jwt_secret.strip() or self.supabase_url.strip())


@lru_cache
def get_settings() -> Settings:
    return Settings()
