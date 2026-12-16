# 루나 클라이언트 인수인계 · 2026-12-16

이 문서는 개발 중인 변경을 설명한다. 이 브랜치에는 문서만 들어 있다. 개발본 소스와 JAR은 작업 PC에 있으며 이 문서로 설치하거나 배포할 수 없다.

## 어떤 버전을 기준으로 볼까

| 구분 | 모드팩 | juru-luna | luna-glass |
| --- | --- | --- | --- |
| 원격 main에서 확인한 커밋 8cbca61 | 1.8.50 | 2.6.1 | 1.1 |
| 로컬 개발을 시작한 커밋 4a95a20 | 1.8.49 | 2.6.0 | 1.1 |
| 로컬에서 테스트한 조합 | 미출시 | 2.9.0 | 1.6.0 |

Minecraft 26.3, Java 25, Fabric Loader 0.20.1 기준이다. 로컬 애드온은 Sodium 0.9.4, Iris 1.12.3을 지정한다. 셰이더 확인에는 Photon v1.4를 썼다. 소스 커밋과 런처가 실제 내려받은 파일은 별도로 확인한다.

## 다음 통합에서 먼저 할 일

1. [접속 오류 수정 8cbca61](../README.md#우주선-모드-client-luna)의 두 변경을 유지한다. 개발본 2.9.0 소스와 설치 JAR의 Hull, Link 모두 기존 `levelRenderer.resetLevelRenderData()` 호출이 남아 있다. Hull의 위치 갱신과 Link의 비활성화에서 각각 `mc.levelExtractor.allChanged()`, `c.client().levelExtractor.allChanged()`를 적용하고 다시 빌드한다. 싱글플레이만으로는 두 원격 경로가 검증되지 않는다.
2. 최신 main을 기준으로 개발 변경을 병합한다. 구버전 2.6.1과 새 코어가 같은 배포물에 들어가지 않게 한다. modrinth.index.json의 versionId는 배포 시점의 최신값보다 올린다. 로컬에 남아 있는 1.8.49를 그대로 올리면 안 된다.
3. [빌드 스크립트](../client-luna/build.ps1)에 Minecraft, Fabric API, Loader, Sodium, Iris, UI와 의존성을 포함한 Classpath를 전달한다. 새 출력 폴더에서 빌드하고 각 JAR의 fabric.mod.json, 클래스, 리소스를 검사한다. 배포 워크플로는 overrides의 JAR을 그대로 압축한다.

## 개발본 구조와 호환 조건

- `client-luna/hull`의 Hull, Link, Contacts, LunaDesk가 선체와 가구 렌더링, 서버 위치 수신, 충돌, UI를 담당한다. 위치 채널은 `juru:luna_site_26`이다. 클라이언트의 `luna/shapes.gz`와 JuruStarship의 `luna-shapes.gz`는 같은 파일이어야 한다.
- `client-luna/glass`의 Joined와 Cabin은 연결 유리, 천장, 조명, 문을 처리한다. 개발본에서 SlidingGates를 client 진입점으로 등록했다. 소스만 복사하면 등록과 텍스처가 빠질 수 있다. 별도 음표 블록 모델 팩은 필요 없다.
- 문 13곳의 열림 정도를 실제 블록 상태에서 읽어 양쪽 문짝을 이동시킨다. 무늬는 문짝에 고정하고 문틀 밖을 잘라낸다. 100ms 보간은 화면에만 적용한다. 서버는 충돌을 결정한다. 큰 위치 차이는 즉시 동기화하므로 기존 서버의 일괄 배치에서는 애니메이션이 건너뛰어질 수 있다.
- 식당 동·서·남문 위에 덮개를 넣고 천창 테두리를 정리했다. 금속 재질과 픽셀 단위를 유지하고 불필요한 격자, 겹친 면, 조명 옆면 노출을 확인한다.

## 검증과 배포

로컬에서 식당 15시점, 문 9단계와 6·7·8칸 문 닫힘을 확인했다. 2틱 간격 영상은 싱글플레이의 블록 배치 재현이다. 실제 Paper에서 접속, 퇴장과 재접속, 우주선 이탈과 복귀, 두 플레이어의 사보타지와 이동 판정, CCTV 표시, 회의 중 복구를 확인한 뒤 출시를 판단한다. [서버 연동 메모](https://github.com/Jinn0527/mc-juru-server/blob/codex/luna-handoff-20261216/docs/luna-server-handoff.md)도 함께 본다.

[release.yml](../.github/workflows/release.yml)은 main 푸시 시 latest의 리소스팩과 모드팩 등을 갱신한다. 롤백에는 호환이 확인된 코어와 애드온, 서버 버전을 함께 사용한다. 접속 오류가 있던 2.6.0으로 돌리지 않는다.
