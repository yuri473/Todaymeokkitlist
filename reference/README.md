# 참조 구현 (실행 서비스 코드 아님)

`integration_lab_v0.5/`: 추천·최초 판정 알고리즘의 Python 참조 구현. 팀이 만든 핸드오프 패키지 `03_DATA/integration_lab_v0.5/`를
그대로 옮겼다(출력 JSON 제외, 시나리오 입력 53개와 기록 파일 포함). Java 이식의 기준이며 서비스 코드를 대체하지 않는다.

```bash
cd reference/integration_lab_v0.5
python3 -m unittest test_decision test_flow test_approved_policy -v   # 38개 통과 (2026-12-12 확인)
python3 run_integration.py                                             # results/summary.tsv와 같은 결과 재현 (확인함)
```

- 승인 정책은 `approved_config(room_key)`. `Config()`는 비교 실험용이다.
- `data/`는 `../../data/catalog/`의 lab 데이터와 같은 파일이다. 정본은 `data/catalog/`이고, 이 폴더는 Python 코드가 상대 경로로 읽기 위한 사본이다.
- 최초 판정·동점·펼침 규칙은 v1.1 명세(02_SPEC)가 우선한다.
