"""Embeddings sémantiques versionnés (TF-IDF pur Python par défaut, extensible vers Sentence Transformers)."""

from __future__ import annotations

import math
import re
from collections import Counter
from typing import Dict, List, Protocol, Sequence

from recommendation_engine.types import CharacterRecord, TraitStatus

_TOKEN_RE = re.compile(r"[a-zA-Z0-9àâäéèêëïîôöùûüç_]{2,}")


class EmbeddingProvider(Protocol):
    version: str

    def embed(self, text: str) -> Dict[str, float]:
        ...


def build_character_document(character: CharacterRecord) -> str:
    parts: List[str] = []
    if character.description:
        parts.append(character.description)
    if character.universe:
        parts.append(character.universe)
    for trait in character.traits:
        if trait.status not in (TraitStatus.UNKNOWN, TraitStatus.ABSENT):
            parts.append(f"{trait.category}_{trait.normalized_value()}")
    return " ".join(parts).lower()


class TfidfEmbeddingModel:
    """Modèle lexical TF-IDF léger et versionné ne nécessitant pas PyTorch."""

    def __init__(self, version: str = "tfidf-v1.0.0") -> None:
        self.version = version
        self._idf: Dict[str, float] = {}

    @staticmethod
    def _tokenize(text: str) -> List[str]:
        return _TOKEN_RE.findall(text.lower())

    def fit(self, documents: Sequence[str]) -> None:
        doc_count = len(documents)
        if doc_count == 0:
            self._idf = {}
            return
        df: Counter[str] = Counter()
        for doc in documents:
            for token in set(self._tokenize(doc)):
                df[token] += 1
        self._idf = {
            token: math.log((1.0 + doc_count) / (1.0 + freq)) + 1.0
            for token, freq in df.items()
        }

    def embed(self, text: str) -> Dict[str, float]:
        tokens = self._tokenize(text)
        if not tokens:
            return {}
        tf = Counter(tokens)
        total = float(len(tokens))
        vec = {
            token: (count / total) * self._idf.get(token, 1.0)
            for token, count in tf.items()
        }
        norm = math.sqrt(sum(v * v for v in vec.values()))
        if norm == 0.0:
            return {}
        return {k: v / norm for k, v in vec.items()}


def sparse_cosine(vec_a: Dict[str, float], vec_b: Dict[str, float]) -> float:
    if not vec_a or not vec_b:
        return 0.0
    if len(vec_a) > len(vec_b):
        vec_a, vec_b = vec_b, vec_a
    dot = sum(val * vec_b.get(tok, 0.0) for tok, val in vec_a.items())
    return max(0.0, min(1.0, dot))
