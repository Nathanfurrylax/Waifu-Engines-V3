"""Reconstruit les embeddings versionnés d'un export catalogue JSON (TF-IDF par défaut)."""

from __future__ import annotations

import hashlib
import json
import pathlib
import sys

from recommendation_engine.embeddings import TfidfEmbeddingModel, build_character_document
from recommendation_engine.types import CharacterRecord, TraitEntry, TraitStatus


def rebuild_from_json(input_path: str, version: str = "tfidf-v1.0.0") -> dict:
    raw = json.loads(pathlib.Path(input_path).read_text(encoding="utf-8"))
    records = []
    for row in raw:
        traits = [
            TraitEntry(
                category=t["category"],
                value=t["value"],
                status=TraitStatus(t.get("status", "confirmed")),
                intensity=t.get("intensity", 1.0),
                confidence=t.get("confidence", 0.8),
            )
            for t in row.get("traits", [])
        ]
        records.append(
            CharacterRecord(
                character_id=row["id"],
                name=row["name"],
                description=row.get("description", ""),
                universe=row.get("universe"),
                traits=traits,
            )
        )
    docs = {r.character_id: build_character_document(r) for r in records}
    model = TfidfEmbeddingModel(version=version)
    model.fit(list(docs.values()))
    vectors = {}
    for cid, doc in docs.items():
        digest = hashlib.sha256(doc.encode("utf-8")).hexdigest()[:16]
        vectors[cid] = {
            "model_version": version,
            "content_hash": digest,
            "sparse_vector": model.embed(doc),
        }
    return {"model_version": version, "count": len(vectors), "embeddings": vectors}


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(
            "Usage : python3 scripts/rebuild_embeddings.py <catalogue.json> [version]",
            file=sys.stderr,
        )
        sys.exit(2)
    ver = sys.argv[2] if len(sys.argv) >= 3 else "tfidf-v1.0.0"
    print(json.dumps(rebuild_from_json(sys.argv[1], version=ver), indent=2, ensure_ascii=False))
