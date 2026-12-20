"""Validation et normalisation des données issues de fournisseurs externes ou manuels."""

from __future__ import annotations

import re
from typing import List, Tuple

from providers.base import ProviderCharacterDTO

_SLUG_CLEAN = re.compile(r"[^a-z0-9]+")


def slugify(text: str) -> str:
    lowered = text.strip().lower()
    return _SLUG_CLEAN.sub("-", lowered).strip("-") or "character"


def validate_character_dto(dto: ProviderCharacterDTO) -> Tuple[bool, List[str]]:
    errors: List[str] = []
    if not dto.provider_code.strip():
        errors.append("provider_code manquant")
    if not dto.external_id.strip():
        errors.append("external_id manquant")
    if not dto.name.strip():
        errors.append("name manquant")
    return (len(errors) == 0, errors)


def normalize_character_dto(dto: ProviderCharacterDTO) -> dict:
    """Convertit un DTO externe vers la représentation interne sans inventer de trait manquant."""
    return {
        "slug": slugify(dto.name),
        "canonical_name": " ".join(dto.name.split()),
        "alt_names": sorted({n.strip() for n in dto.alt_names if n.strip()}),
        "description": dto.description.strip(),
        "universe": dto.universe.strip() if dto.universe else None,
        "work_type": dto.work_type.strip().lower() if dto.work_type else None,
        "primary_image_url": dto.primary_image_url,
        "traits": dto.traits,
        "provenance": {
            "provider_code": dto.provider_code,
            "external_id": dto.external_id,
            "source_url": dto.source_url,
            "license_or_tos": dto.license_or_tos,
        },
    }
