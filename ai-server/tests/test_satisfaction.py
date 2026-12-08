from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.routers.satisfaction import router

app = FastAPI()
app.include_router(router)
client = TestClient(app)
KEYS = ['budget_fit', 'condition_fit', 'preference_fit', 'past_satisfaction']


def test_prediction_range():
    for value in [0, .5, 1]:
        response = client.post('/prediction/satisfaction', json=dict.fromkeys(KEYS, value))
        assert response.status_code == 200
        assert 1 <= response.json()['score'] <= 5
        assert response.json()['synthetic_only'] is True


def test_invalid_input():
    assert client.post('/prediction/satisfaction', json=dict.fromkeys(KEYS, 2)).status_code == 422
    assert client.post('/prediction/satisfaction', json={}).status_code == 422
