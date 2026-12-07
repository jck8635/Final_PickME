# 만족도 예측 PoC
합성 데이터 전용 실험이며 실제 사용자 만족도를 검증하지 않았습니다. 4개 입력은 사용자가 직접 평가하는 0~100 점수이며 API에서 0~1로 변환합니다. 과거 경험이 없으면 중립값 50을 사용할 수 있습니다. 모델 결과는 기존 LLM 판단과 별도로 표시합니다.

## 재현 (프로젝트 루트, PowerShell)
```powershell
.\.venv\Scripts\python.exe -m pip install -r ai-server\requirements-ml.txt matplotlib
.\.venv\Scripts\python.exe ai-server\experiments\satisfaction\train.py
```
실험 결과는 results 폴더에 생성됩니다. 검증 MAE로 모델을 선정하고 테스트는 별도로 보고합니다. 고정 seed 42, 70/15/15 분리. 현재 배포 후보 MLP는 JSON 가중치로 추론하여 PyTorch 설치가 운영 서버에 필요하지 않습니다. 재학습 후 모델 선정과 검증을 다시 하고 MLP 선정 시 JSON을 app/routers/satisfaction_weights.json에 복사해야 합니다.

## 시연
기존 방식으로 세 서버 실행 → 결정 도우미 상담 완료 → 결과 아래 실험적 예측 영역 → 선택지별 4개 값 입력 → 예측 버튼. Swagger /docs에서 POST /prediction/satisfaction도 확인 가능. 기존 상담은 예측 실패와 독립적입니다.

## 한계
합성 라벨 생성 규칙과 동일한 분포에서만 평가했습니다. 실제 사용자 데이터, 외부 검증, 브라우저/전체 서버 통합 검증은 별도 필요합니다. 추론 시간은 배치 평균이며 HTTP 지연이 아닙니다.
