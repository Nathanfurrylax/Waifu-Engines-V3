"""Déduplication multi-sources des fiches normalisées."""

from __future__ import annotations

from collections.abc import Iterable


def deduplicate_normalized(records: Iterable[dict]) -> tuple[list[dict], int]:
    """Fusionne les entrées ayant le même (nom normalisé, univers) sans perdre la provenance."""
    index: dict[tuple[str, str], dict] = {}
    duplicates = 0
    for rec in records:
        key = (
            rec["canonical_name"].strip().lower(),
            (rec.get("universe") or "").strip().lower(),
        )
        if key not in index:
            copy = dict(rec)
            copy["sources"] = [rec["provenance"]]
            index[key] = copy
        else:
            duplicates += 1
            existing = index[key]
            existing["sources"].append(rec["provenance"])
            existing["alt_names"] = sorted(
                set(existing["alt_names"]) | set(rec.get("alt_names", []))
            )
            if not existing.get("description") and rec.get("description"):
                existing["description"] = rec["description"]
    return list(index.values()), duplicates
