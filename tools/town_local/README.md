# 주루마블 마을 최적화 · Photon Town R2.1

[RTX 3070 노트북 시험 절차](R2.md) · [R2 검증 결과](RESULTS-R2.md) · [R2 ZIP](photon_v1.4_juru_town_r2.zip) · [측정 모드](frame_probe/README.md)

R2.1은 기존 포톤 설정을 따르고 Iris의 하늘 반사 옵션 인식을 고쳤다. 시험용 셰이더 파일명과 설치 명령은 R2와 같다. R2를 설치하려면 아래 R1 명령에 `--r2`를 붙인다. 런처와 서버에는 자동 반영되지 않는다.

## 이전 판 · Photon Town R1

[인수인계서 열기](START.md) · [시험용 셰이더 ZIP](photon_v1.4_juru_town_r1.zip) · [광장 캡처 비교](START.md#광장-비교)

1.8.128에 포함된 Photon을 기준으로 만든 로컬 시험본이다. 원본은 그대로 유지된다. 실제 GPU에서 속도와 화질을 비교한 뒤 채택 여부를 판단한다.

## 새 Codex 세션에 붙여넣기

> mc-juru-pack의 tools/town_local/START.md를 먼저 읽고, tools/town_local/town.py와 tools/photon_town.py를 확인해 줘. 로컬 변경과 기존 셰이더 설정을 보존하고, 마을 광장과 상점부터 원본 Photon과 Town R1을 동일한 옵션으로 실측해 줘. 화질과 렌더 거리를 유지하면서 FPS, 프레임 시간 P95·P99, F3+L의 prepareFeatures와 화면 차이를 비교해 줘. CPU와 GPU 병목을 구분한 뒤 비용이 큰 곳부터 한 가지씩 최적화하고 다시 측정해 줘. 서버와 런처 배포는 보류해 줘.

## 기존 로컬 저장소에서 시작

아래 명령은 mc-juru-pack의 main 브랜치에서 실행한다. 설치할 때는 게임을 종료한다.

```powershell
git pull --ff-only origin main
Set-Location .\tools\town_local
py -3 .\town.py install
py -3 .\town.py check
```

설치 후 Iris에서 `photon_v1.4_juru_town_r1.zip`을 선택한다. Python이 없거나 인스턴스가 여러 개면 [설치 안내](START.md)를 따른다. 기존 셰이더를 다시 선택하면 원상 복귀된다.
