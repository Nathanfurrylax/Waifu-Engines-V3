"""Middleware Request-ID et corrélation de traces HTTP."""

from __future__ import annotations

import uuid
from collections.abc import Callable

from fastapi import Request


async def request_id_middleware(request: Request, call_next: Callable):
    req_id = request.headers.get("X-Request-ID") or str(uuid.uuid4())
    response = await call_next(request)
    response.headers["X-Request-ID"] = req_id
    return response
