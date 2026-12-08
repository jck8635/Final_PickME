"""Experimental synthetic-data model; independent of the LLM workflow."""
import json
from pathlib import Path

from fastapi import APIRouter
from pydantic import BaseModel, Field

router = APIRouter(tags=['experimental-prediction'])
LAYERS = json.loads((Path(__file__).parent / 'satisfaction_weights.json').read_text())


class PredictionInput(BaseModel):
    budget_fit: float = Field(ge=0, le=1)
    condition_fit: float = Field(ge=0, le=1)
    preference_fit: float = Field(ge=0, le=1)
    past_satisfaction: float = Field(ge=0, le=1)


def predict_score(values: list[float]) -> float:
    for index, layer in enumerate(LAYERS):
        values = [sum(w * x for w, x in zip(row, values, strict=True)) + bias
                  for row, bias in zip(layer['weight'], layer['bias'], strict=True)]
        if index < len(LAYERS) - 1:
            values = [max(0.0, x) for x in values]
    return min(5.0, max(1.0, values[0]))


@router.post('/prediction/satisfaction')
def predict(req: PredictionInput):
    return {'score': round(predict_score(list(req.model_dump().values())), 2),
            'model': 'MLP', 'synthetic_only': True}
