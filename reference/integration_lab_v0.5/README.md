# INTEGRATION_LAB v0.5
최신 승인 추천 정책/특징 부재 보완 통합 참조 패키지. REPORT.md 먼저 읽기. Python 3.10+ 표준 라이브러리.

```
python run_integration.py
python -m unittest test_decision test_flow test_approved_policy -v
python recommend.py results/creamy_only_input.json --room-key creamy_only
```

`data/`의 8개 TSV가 최신 활성 입력. 기존 FOOD_CATALOG v0.3.1 / FOOD_REASONS v0.6의 구성과 일치하고 특징 상태만 v0.5.2 편집 보완. 예전 특징 파일로 덮어쓰지 않는다. `approved_config(room_key)`는 승인 정책, `Config()`는 비교 실험용. `flow.run_flow`의 기본 승인 경로에는 실제 재추천 시 안정적인 room_key가 필요하다. `curate_absence.py`는 원본 v0.4 입력 복사본에 한 번 실행하는 이력 재현용이며 이미 보완된 data에는 재실행하지 않는다. `results/`에는 변경 감사·검증·53개 동일 입력 및 비교 출력. Spring/DB/사용자/레시피 안전 검증 대체 불가.
