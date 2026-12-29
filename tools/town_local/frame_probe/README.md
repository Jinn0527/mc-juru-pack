# Juru Frame Probe 1.1 · 마을 프레임 시간 측정

Minecraft Java 26.3 Fabric용 선택 설치 모드다. 시험할 인스턴스의 `mods`에 JAR 한 개만 넣어 실행하고, 측정이 끝나면 게임을 종료한 뒤 제거한다. 서버와 UI 모드 변경은 없다.

1. 같은 월드와 시점에서 셰이더 적용과 청크 로딩을 마친 뒤 30초 이상 기다린다.
2. 화면을 닫고 **Ctrl+F8**을 한 번 누른다. 5초 준비 후 30초간 측정하고 결과를 로컬 채팅에 알린다. 다시 누르거나 메뉴와 채팅창을 열거나 창 포커스를 잃으면 취소된다. 측정 중에는 셰이더와 설정을 변경하지 않는다.
3. 게임 폴더의 `frame-probe` 아래에 시간별 CSV, TXT와 진단용 `.spikes.tsv`가 생긴다. CSV의 `frametime_ms`는 `Minecraft.renderFrame` 종료 사이의 실제 간격이다. TXT는 그래픽 장치, 백엔드, 적용 중인 셰이더 이름, 프레임버퍼 크기, 설정 및 유효 렌더 거리, VSync, FPS 제한도 남긴다. 플레이어 이름, 월드, 좌표, 채팅, 서버 주소를 수집하거나 파일을 업로드하지 않는다.
4. `tools/town_local`에서 `py -3 town.py report "게임폴더\frame-probe" -o town-results-01.csv`로 기존 보고서를 만들 수 있다. 같은 조건으로 A→B→B→A 순서로 반복하고 파일을 구분해 둔다.

FPS는 구간 수를 실측 초로 나눈 값이다. P99는 구간 시간의 오름차순 99백분위이고, 초과 비율은 1초의 60분의 1보다 오래 걸린 구간의 비율이다. FPS 평균이 60을 넘겨도 긴 구간이 많으면 끊길 수 있다. 이 측정은 게임 프레임 간격을 본다. 모니터에 실제로 표시된 시각과 GPU 사용 시간은 별도 측정해야 한다.

## 느린 프레임 읽기

준비 시간이 지난 첫 프레임부터 기준 시각을 잡는다. TXT의 `warmup_frames`는 그전까지 지나간 프레임 수이고 `warmup_elapsed_s`는 기준 시각까지 걸린 초다. 취소하면 어느 단계에서 멈췄는지 로컬 채팅과 클라이언트 로그에 남기고 결과를 저장하지 않는다.

CSV는 측정 구간 전체를 담는다. TXT는 전체 구간을 요약한다. 진단 파일은 **16,666,667ns 이상** 걸린 구간 중 가장 긴 256개까지 시간순으로 보여 준다. `frame`은 CSV의 첫 데이터 행을 1로 센 번호이고, `elapsed_ms`는 측정 시작부터 해당 구간 종료까지 걸린 시간이다. 빈칸은 값을 제공할 수 없거나 해당 이벤트가 관찰되지 않은 경우다.

| 진단 열 | 읽는 방법 |
|---|---|
| `frame_thread_cpu_ms` | 구간 동안 게임 프레임을 담당한 스레드가 CPU에서 실행된 시간이다. TXT의 `frame_thread_cpu_percent`는 합산 CPU 시간을 전체 구간 시간으로 나눈 비율이다. `slow_frame_thread_cpu_percent`는 느린 구간 전체에 같은 계산을 적용한다. JVM에서 CPU 시간 측정이 이미 켜져 있을 때만 읽는다. |
| `gc_count`, `gc_time_ms` | JVM이 보고한 가비지 컬렉션 횟수와 누적 밀리초의 증가분이다. 집계 시각과 실제 일시 정지 시각은 다를 수 있고 동시 수집 시간도 포함될 수 있다. TXT의 `slow_frames_with_gc`는 횟수가 증가한 느린 구간 수다. |
| `client_ticks`, `client_tick_wall_ms` | 해당 구간에 완료된 클라이언트 틱 수와 경과 시간 합이다. 한 프레임 사이에 여러 틱이 실행될 수 있다. |
| `integrated_tick_max_ms` | 싱글플레이 내장 서버의 `tickServer` 실행 중 해당 구간에 끝난 가장 긴 틱의 경과 시간이다. 프레임 경계를 걸칠 수 있다. 원격 서버에서는 비어 있다. TXT에는 내장 서버 틱이 50ms를 넘긴 느린 구간 수도 남긴다. |
| `focused` | 구간 종료 시 게임 창에 포커스가 있었는지 보여 준다. 일반 측정은 포커스를 잃으면 취소된다. |

GC나 내장 서버 틱이 긴 프레임과 겹치는지 먼저 본다. 자주 겹치면 같은 위치에서 F3+L을 별도 실행해 원인을 좁힌다. CPU 시간이 프레임 시간과 비슷하면 게임 스레드의 연산을 확인한다. 두 값의 차이가 클 때는 프레임 제한, VSync, 운영체제 대기, 다른 스레드와의 동기화, 그래픽 드라이버 대기 등이 모두 가능하다. Windows에서는 CPU 시간의 갱신 주기가 길어 개별 값이 0이거나 프레임 시간을 넘을 수도 있어 합산 비율을 함께 본다. **이 자료만으로 GPU 병목이나 끊김의 원인을 확정할 수 없다.** GPU 작업 시간은 PresentMon의 GPU Busy 등으로 별도 확인한다.

`-Djuru.frameProbe.cpu=false`는 스레드 CPU 측정만 끈다. `-Djuru.frameProbe.diagnostics=false`는 틱, CPU, GC 진단과 TSV 생성을 모두 끈다. 측정 부담을 확인할 때만 켠 경우와 끈 경우를 비교하고, 셰이더 비교 실험에서는 진단 옵션을 동일하게 유지한다.

## 빌드와 개발 테스트

JDK 25와 Minecraft 26.3 클라이언트, 라이브러리, Fabric Loader, Mixin, LWJGL, Iris 1.12.3이 포함된 클래스 경로가 필요하다. Bash 예시에서 `CP`는 위 의존성이 포함된 경로 문자열이다.

```bash
./build.sh "$CP" ./juru-frame-probe.jar
tmp=$(mktemp -d)
javac -proc:none -d "$tmp" src/Intervals.java src/Diagnostics.java tests/IntervalsTest.java
java -cp "$tmp" kr.juru.frameprobe.IntervalsTest "$tmp"
```

자동 시험용 JVM 인수 `-Djuru.frameProbe.auto=true -Djuru.frameProbe.warmup=5 -Djuru.frameProbe.seconds=4`는 첫 월드 진입 후 한 번만 시작한다. 준비 시간은 0~120초, 측정 시간은 1~120초다. 개발 시험에서 `-Djuru.frameProbe.allowUnfocused=true`로 비활성 창을 허용할 수 있다. 비활성 창과 짧은 시험 결과는 성능 비교에서 제외한다.
