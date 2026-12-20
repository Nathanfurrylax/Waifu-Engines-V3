"""Valide un fichier JSON de fiches personnages avant importation contrôlée."""

from __future__ import annotations

import json
import pathlib
import sys

from providers.base import ProviderCharacterDTO
from providers.validation import validate_character_dto


def main(path_str: str) -> int:
    path = pathlib.Path(path_str)
    if not path.exists():
        print(f"Fichier introuvable : {path}", file=sys.stderr)
        return 1
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, list):
        print("Le fichier doit contenir une liste JSON de fiches.", file=sys.stderr)
        return 1
    invalid = 0
    for idx, row in enumerate(data):
        dto = ProviderCharacterDTO(
            provider_code=str(row.get("provider_code", "")),
            external_id=str(row.get("external_id", "")),
            name=str(row.get("name", "")),
        )
        ok, errors = validate_character_dto(dto)
        if not ok:
            invalid += 1
            print(f"[{idx}] Invalide : {', '.join(errors)}")
    print(f"{len(data) - invalid}/{len(data)} fiche(s) valide(s).")
    return 1 if invalid else 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print("Usage : python3 scripts/validate_catalogue.py <fichier.json>", file=sys.stderr)
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
