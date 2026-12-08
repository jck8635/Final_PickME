"""Run on the local PC only. Expose this gateway, never raw Ollama."""

import logging
import os
import secrets
import threading
import httpx
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)
lock = threading.Lock()
logger = logging.getLogger(__name__)
MODEL = "gemma4:e2b"

def model_loaded():
    try:
        with httpx.Client(timeout=2, trust_env=False) as client:
            r = client.get("http://127.0.0.1:11434/api/ps")
            r.raise_for_status()
            return any(m.get("name") == MODEL or m.get("model") == MODEL for m in r.json().get("models", []))
    except (httpx.HTTPError, ValueError, AttributeError, TypeError):
        return False



class Request(BaseModel):
    prompt: str = Field(min_length=1, max_length=16000)


@app.post("/generate")
def generate(req: Request, authorization: str = Header(default="")):
    token = os.environ.get("LOCAL_LLM_TOKEN", "")
    if len(token) < 32:
        raise HTTPException(503, "Gateway not configured")
    if not secrets.compare_digest(authorization.encode(), ("Bearer " + token).encode()):
        raise HTTPException(401, "Unauthorized")
    if not lock.acquire(blocking=False):
        raise HTTPException(429, "Gateway busy")
    try:
        warm = model_loaded()
        with httpx.Client(timeout=httpx.Timeout(35 if warm else 100, connect=2), trust_env=False) as client:
            r = client.post(
                "http://127.0.0.1:11434/api/generate",
                json={
                    "model": MODEL,
                    "prompt": req.prompt,
                    "stream": False,
                    "think": False,
                    "keep_alive": "10m",
                    "options": {"temperature": 0, "num_ctx": 4096, "num_predict": 512},
                },
            )
            r.raise_for_status()
            data = r.json()
        if data.get("done_reason") != "stop" or not isinstance(data.get("response"), str):
            raise HTTPException(502, "Incomplete response")
        return {"response": data["response"], "done_reason": "stop"}
    except (httpx.HTTPError, ValueError, AttributeError, TypeError) as exc:
        logger.warning("Ollama request failed: %s", type(exc).__name__)
        raise HTTPException(503, "Local model unavailable") from None
    finally:
        lock.release()
