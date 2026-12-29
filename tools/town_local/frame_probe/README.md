# Juru Frame Probe · 마을 프레임 시간 측정

Minecraft Java 26.3 Fabric용 선택 설치 모드다. 시험할 인스턴스의 `mods`에 JAR 한 개만 넣어 실행하고, 측정이 끝나면 게임을 종료한 뒤 제거한다. 서버와 UI 모드 변경은 없다.

1. 같은 월드와 시점에서 셰이더 적용과 청크 로딩을 마친 뒤 30초 이상 기다린다.
2. 화면을 닫고 **Ctrl+F8**을 한 번 누른다. 5초 준비 후 30초간 측정하고 결과를 로컬 채팅에 알린다. 다시 누르거나 메뉴와 채팅창을 열거나 창 포커스를 잃으면 취소된다. 측정 중에는 셰이더와 설정을 변경하지 않는다.
3. 게임 폴더의 `frame-probe` 아래에 시간별 CSV와 TXT가 생긴다. CSV의 `frametime_ms`는 `Minecraft.renderFrame` 종료 사이의 실제 간격이다. TXT는 그래픽 장치, 백엔드, 적용 중인 셰이더 이름, 프레임버퍼 크기, 설정 및 유효 렌더 거리, VSync, FPS 제한도 남긴다. 플레이어 이름, 월드, 좌표, 채팅, 서버 주소를 수집하거나 파일을 업로드하지 않는다.
4. `tools/town_local`에서 `py -3 town.py report "게임폴더\frame-probe" -o town-results-01.csv`로 기존 보고서를 만들 수 있다. 같은 조건으로 A→B→B→A 순서로 반복하고 파일을 구분해 둔다.

FPS는 구간 수를 실측 초로 나눈 값이다. P99는 구간 시간의 오름차순 99백분위이고, 초과 비율은 1초의 60분의 1보다 오래 걸린 구간의 비율이다. FPS 평균이 60을 넘겨도 긴 구간이 많으면 끊길 수 있다. 이 측정은 게임 프레임 간격을 본다. 모니터에 실제로 표시된 시각과 GPU 사용 시간은 별도 측정해야 한다.

## 빌드와 개발 테스트

JDK 25와 Minecraft 26.3 클라이언트, 라이브러리, Fabric Loader, Mixin, LWJGL, Iris 1.12.3이 포함된 클래스 경로가 필요하다. Bash 예시에서 `CP`는 위 의존성이 포함된 경로 문자열이다.

```bash
./build.sh "$CP" ./juru-frame-probe.jar
tmp=$(mktemp -d)
javac -proc:none -d "$tmp" src/Intervals.java tests/IntervalsTest.java
java -cp "$tmp" kr.juru.frameprobe.IntervalsTest "$tmp"
```

자동 시험용 JVM 인수 `-Djuru.frameProbe.auto=true -Djuru.frameProbe.warmup=5 -Djuru.frameProbe.seconds=4`는 첫 월드 진입 후 한 번만 시작한다. 준비 시간은 0~120초, 측정 시간은 1~120초다. 개발 시험에서 `-Djuru.frameProbe.allowUnfocused=true`로 비활성 창을 허용할 수 있다. 비활성 창과 짧은 시험 결과는 성능 비교에서 제외한다.
