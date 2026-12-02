# 테스트 external services — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# Gemini 호출을 공통 함수로 위임해 모델 호출 처리를 분리한다.
# pytest는 테스트 함수와 검증문을 실행하여 예상 결과와 실제 결과를 비교한다.
# try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
from types import SimpleNamespace
from unittest.mock import Mock
import pytest
from app.services import gemini, embedding_service as emb


# 테스트 Gemini success 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_gemini_success(monkeypatch):
    client = Mock()
    client.models.generate_content.return_value = SimpleNamespace(text='결과')
    monkeypatch.setattr(gemini, '_get_client', lambda: client)
    assert gemini.generate('고민', models=['first']) == '결과'
    client.models.generate_content.assert_called_once()


# 테스트 Gemini timeout fallback 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_gemini_timeout_fallback(monkeypatch):
    client = Mock()
    client.models.generate_content.side_effect = [TimeoutError(), SimpleNamespace(text='결과')]
    monkeypatch.setattr(gemini, '_get_client', lambda: client)
    assert gemini.generate('고민', models=['first','second']) == '결과'
    assert [c.kwargs['model'] for c in client.models.generate_content.call_args_list] == ['first','second']


# 테스트 Gemini retry 503 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_gemini_retry_503(monkeypatch):
    # Fake APIError 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    class FakeAPIError(Exception):
        code = 503
    monkeypatch.setattr(gemini.errors, 'APIError', FakeAPIError)
    sleep = Mock()
    monkeypatch.setattr(gemini.time, 'sleep', sleep)
    client = Mock()
    client.models.generate_content.side_effect = [FakeAPIError(), SimpleNamespace(text='결과')]
    monkeypatch.setattr(gemini, '_get_client', lambda: client)
    assert gemini.generate('고민', models=['first']) == '결과'
    assert client.models.generate_content.call_count == 2
    sleep.assert_called_once()


# 테스트 Gemini all fail 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_gemini_all_fail(monkeypatch):
    client = Mock()
    client.models.generate_content.side_effect = [TimeoutError(), SimpleNamespace(text=' ')]
    monkeypatch.setattr(gemini, '_get_client', lambda: client)
    with pytest.raises(gemini.GeminiUnavailable):
        gemini.generate('고민', models=['first','second'])


# 테스트 임베딩 wrong dimension 처리 단위. 입력: monkeypatch, values. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@pytest.mark.parametrize('values', [[], [0.1]*767, None])
def test_embedding_wrong_dimension(monkeypatch, values):
    client = Mock()
    client.models.embed_content.return_value = SimpleNamespace(embeddings=[SimpleNamespace(values=values)])
    monkeypatch.setattr(emb, '_get_client', lambda: client)
    with pytest.raises(RuntimeError):
        emb.create_embedding('고민')


# 테스트 임베딩 document 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_embedding_document(monkeypatch):
    client = Mock()
    vector = [0.1]*768
    client.models.embed_content.return_value = SimpleNamespace(embeddings=[SimpleNamespace(values=vector)])
    monkeypatch.setattr(emb, '_get_client', lambda: client)
    assert emb.create_embedding(' 고민 ') == vector
    args = client.models.embed_content.call_args.kwargs
    assert args['contents'] == '고민'
    assert args['config'].task_type == 'RETRIEVAL_DOCUMENT'
    assert args['config'].output_dimensionality == 768


# 테스트 임베딩 blank 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_embedding_blank(monkeypatch):
    client = Mock()
    monkeypatch.setattr(emb, '_get_client', client)
    with pytest.raises(ValueError):
        emb.create_embedding(' ')
    client.assert_not_called()


# 테스트 임베딩 empty 응답 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_embedding_empty_response(monkeypatch):
    client = Mock()
    client.models.embed_content.return_value = SimpleNamespace(embeddings=[])
    monkeypatch.setattr(emb, '_get_client', lambda: client)
    with pytest.raises(RuntimeError):
        emb.create_embedding('고민')


# 테스트 query 임베딩 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_query_embedding(monkeypatch):
    from google import genai
    client = Mock()
    vector = [0.2]*768
    client.models.embed_content.return_value = SimpleNamespace(embeddings=[SimpleNamespace(values=vector)])
    monkeypatch.setenv('GEMINI_API_KEY','fake-test-key')
    monkeypatch.setattr(genai,'Client',lambda **kwargs: client)
    assert emb.create_query_embedding('검색') == vector
    assert client.models.embed_content.call_args.kwargs['config'].task_type == 'RETRIEVAL_QUERY'
