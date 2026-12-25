# mc-juru-pack

주루마블 서버 리소스팩. main 에 push 하면 Actions 가 `pack.zip` 을 만들어
[latest 릴리스](../../releases/tag/latest)에 올리고, 서버(BoardGame 플러그인)가 접속자에게 이 주소를 보낸다.

```
assets/jurumarble/items/dice.json          아이템 정의 (jurumarble:dice)
assets/jurumarble/models/item/dice.json    주사위 모델 (Blockbench "Java Block/Item" 로 내보낸 파일로 교체 가능)
assets/jurumarble/textures/item/dice.png   텍스처
```

주사위 면 배치: 위=1, 아래=6, 북=2, 남=5, 동=3, 서=4. 모델을 바꿔도 이 배치는 유지할 것
(플러그인이 결과 숫자가 위로 오게 회전시킨다).

팩을 바꾼 뒤 서버에서 `/board pack reload` 하면 접속자에게 새 팩을 다시 보낸다.
## 모드팩 (modpack/)

`modpack/` 은 친구들 클라이언트용 Prism/Modrinth 모드팩. push 하면 `juru.mrpack` 으로 묶여 같은 latest 릴리스에 올라간다.
모드를 바꿀 땐 `modrinth.index.json` 의 `versionId` 를 올려야 주루마블 런처에 [업데이트] 버튼이 뜬다.

## 큰 영상 파일 (media/)

회상(`media/memory/`)과 사진 엔딩(`media/finale/`)은 모드팩·리소스팩에 넣지 않는다. Actions 가 `media` 릴리스에 올리고,
모드팩에는 주소와 해시만 적혀 있어서 **내용이 바뀔 때만** 다시 받는다. 게임 폴더의 `juru-media/` 에 깔린다.

바꿀 때: `media/` 의 파일을 고친다 → `python tools/media.py` (색인에 주소·해시 기록) → `versionId` 올리기 → 함께 push.
색인을 안 고치고 push 하면 Actions 가 실패하고 릴리스는 그대로 남는다.

## 런처 (launcher/)

- 소스는 `launcher/src/Launcher.cs`, 빌드는 `launcher/src/build.ps1` (→ `launcher/JuruLauncher.exe`).
- 고치면 `Launcher.cs` 의 `VERSION` 과 `launcher/version.txt` 를 **같이** +1. push 하면 켜져 있는 런처에도 1~2분 안에 [업데이트] 버튼이 뜬다.
- Windows 가 없을 땐 리눅스에서 mono 의 `mcs` 로 같은 옵션으로 빌드해도 됨 (`mcs -codepage:65001 -target:winexe -optimize -sdk:4.5 -out:../JuruLauncher.exe -r:… -resource:bg.jpg,bg.jpg -resource:pack.mrpack,pack.mrpack -win32icon:icon.ico Launcher.cs`, 참조는 build.ps1 과 같게). v6 이 이렇게 빌드됨.
- 공지는 `launcher/news.txt` (한 줄 = 공지 하나). 런처 빌드 없이 push 만 하면 바뀐다.
- [업데이트]를 해도 **고른 셰이더는 그대로 남는다** (v5, `SaveShader` / `RestoreShader`).

## UI 모드 (client-mod/)

Fabric 모드 `jurumarble-ui` (지금 **1.0.106**, 모드팩 **1.8.117**): 치장 상점 창, 몸에 붙는 치장(날개·튜브·잔상), 미니 보드판, 양궁 미세 조준, 컬링 하우스 미니맵, J 키 관리자 미니게임 창, 마피아 미션 창 25종·할 일 목록·우주선 지도, 마피아 더미(마네킹도 찌르기·이름·얼굴이 사람처럼), 영상 화면(Dream Displays)과 셰이더를 같이 켜면 색이 깨지던 것 고침(`DisplayStateMixin`)(Z 키)·보안실 CCTV(`CamScreen`, 카메라 4대를 프레임마다 번갈아 그림), 실시간 마피아(`mafia/`: 시체·피 물리 `Gore`, 투표판, 역할·신고·추방 화면, 사보타지, 정전 손전등·산소 경보 조명·김·시야 제한 `Torch`, 열리는 환풍구 뚜껑 `Vents`, 시체 김 `Torch`, 나만 들리는 발소리 `Steps`).

글래스 모드에서 채팅창, 술 순위표, 보드판, Esc 게임 메뉴, 치장 상점에 배경 흐림과 굴절 효과를 적용한다. 채팅 입력란은 채팅을 열 때만 나타난다. 평소에는 새 메시지를 최대 10초간 표시하고, 줄이 바뀌어도 한 메시지로 센다. 보드판이나 치장 상점을 열면 채팅창과 술 순위표는 잠시 숨긴다. M 키로 HUD 편집을 열어 기존·글래스·경량 모드를 선택하고 채팅 미리보기와 글자 크기를 바꿀 수 있다. 프레임 비교를 시작하면 약 45초 동안 세 모드를 측정한 뒤 원래 설정으로 돌아간다.

글래스 모드의 Esc 메뉴는 왼쪽에 내 캐릭터를 보여 주고 오른쪽에는 게임 복귀, 설정, 기록과 종료 버튼을 배치한다. Tab으로 복귀부터 차례로 이동할 수 있다. 서버에서 추가 대화상자 버튼을 등록했거나 GUI 크기가 310×230보다 작으면 기본 배치를 유지한다.

Esc 메뉴를 수정한 뒤에는 작은 GUI(320×240)와 일반 GUI(960×540)에서 게임 복귀 버튼과 하단 종료 버튼의 양쪽 끝이 일치하는지 확인한다. 종료 버튼의 아이콘과 글자는 한 묶음으로 가운데에 와야 한다. 마우스 판정이 양 끝까지 이어지는지, Tab으로 여섯 번째에 종료 버튼 전체가 선택되는지 점검한다.

글래스 모드의 치장 상점에서는 왼쪽에서 착용 모습을 확인하고 오른쪽에서 상품을 고른다. 금색 테두리는 미리 보는 상품, 민트색 체크는 현재 착용 중인 상품, 자물쇠는 아직 잔 수가 부족한 상품을 표시한다. Tab으로 상품 목록에 들어가면 방향키로 이동하고 Enter로 선택할 수 있다. 전체 해제 확인창에서는 Tab을 처음 누르면 ‘그대로 두기’가 선택된다.

성소 1단계의 별똥별 연출은 모드팩 1.8.117과 BoardGame의 60초 버전을 함께 사용한다. 기존 서버가 보내는 짧은 연출도 지원하므로 먼저 클라이언트를 업데이트한다. 소원을 입력할 때 셰이더를 미리 준비하고, 15~35초에 개인별 별을, 40초부터 유성우를, 49초부터 모래시계 별자리를 보여 준다. 시각을 바꿀 때는 서버의 `StarTimeline`과 `sanc_blink.ogg`, 모드의 `StarShow`와 `star.fsh`를 함께 확인한다.

새 버전 내는 순서:
큰 연출 그림(별 숲, 폭발, 별길 하늘)은 `client-mod/art/` 에 있고 `juru-art-<버전>.jar` 로 따로 빌드된다. UI 모드는 이 jar 가 없으면 켜지지 않는다.
**그림을 바꿨을 때만** `client-mod/art/fabric.mod.json` 의 `version` 을 올리고 `modpack/overrides/mods/` 의 옛 `juru-art-*.jar` 를 새것으로 바꾼다.

1. `client-mod/gradle.properties` 의 `version` 을 올린다 (서버에 보내는 버전은 1.0.21부터 빌드 버전을 그대로 씀).
2. `JAVA_HOME=<JDK25> ./gradlew clean build`
3. 새 jar 를 `modpack/overrides/mods/` 에 **먼저 복사**한 다음 옛 jar 를 `git rm` 한다.
4. `modpack/modrinth.index.json` 의 `versionId` 를 올리고 push.

자세한 설명은 `mc-server` 저장소의 `docs/cosmetic-ui.md`, `docs/game-guide.md`.

### 성소 사진 엔딩

쉬프트로 자리를 고정하고 숫자키로 포즈를 고른다. 전원 준비 후 kimkc35 또는 S0NN3T가 좌클릭하면 37초 영상과 음악이 시작된다. 클라이언트는 같은 카메라 구도로 각자 렌더한 마지막 화면을 첫 126프레임과 2003프레임부터 끝까지 표시한다. 사진은 서버에 보내지 않는다. 모의 행사에서 관리자 명령 `/성소 디버그 영상 시작`도 지원한다. 영상과 음악은 `media/finale/`에 있고 모드팩이 `juru-media/`로 받아 온다. 음악은 컷씬 음량을 따른다. 60초 회상(`media/memory/`)과는 따로 관리한다.

원본은 서버 저장소의 `docs/photo-finale/finale-37s.mp4`다. JDK 25와 FFmpeg로 다음과 같이 변환한다. 아래는 두 저장소를 같은 상위 폴더에 두고 팩 저장소 루트에서 실행하는 예다.

```sh
set -eo pipefail
src=../mc-juru-server/docs/photo-finale/finale-37s.mp4
dir=media/finale
ffmpeg -nostdin -y -i "$src" -map 0:a -af atrim=duration=37 -ac 2 -ar 44100 -c:a pcm_s16le "$dir/music.wav"
ffmpeg -nostdin -i "$src" -map 0:v -f rawvideo -pix_fmt bgr24 - | java -Djava.awt.headless=true tools/sanctuary/EncodeFinale.java "$dir/film.jf"
python tools/media.py
```

`film.jf`는 1440×1440, 60fps의 2,220프레임에서 변한 16×16 영역만 모은다. `tools/sanctuary/CheckFinale.java`와 UI 모드의 `FinaleStream.java`를 LWJGL 3.4.3 코어, STB 및 플랫폼 네이티브 라이브러리와 함께 컴파일하고 `kr.jurumarble.ui.CheckFinale`에 위 디렉터리를 전달하면 게임 실행 없이 전체 프레임과 음원 길이를 검증할 수 있다.

### 성소 3단계 별길 열차

카트의 모양과 색은 `tools/sanctuary/starliner.py`에서 수정한다. Python 3과 Pillow가 설치된 환경에서 `python3 tools/sanctuary/starliner.py`를 실행하면 주행용 `starliner.glsl`과 하차 후 표시할 `jurumarble:starliner` 아이템 모델 및 팔레트가 함께 생성된다. 생성 후 클라이언트 모드를 다시 빌드한다.

## 우주선 모드 (client-luna/)

마피아 우주선의 외부 선체·태양계와 움직이는 우주 배경·가구·엔진·배선과 충돌은 `juru-luna` 2.9.5, 천장 조명·문·연결 유리는 `luna-glass` 1.8.4에서 처리한다. `client-luna/build.ps1` 로 만들어 `modpack/overrides/mods/` 에 넣는다.
- 청크를 다시 그릴 땐 `mc.levelExtractor.allChanged()` 를 쓴다. `levelRenderer.resetLevelRenderData()` 만 부르면 다음 화면에서 게임이 튕긴다 (2.6.0 → 2.6.1 에서 고침).

## FancyMenu

- 로딩 화면 꾸미기는 `modpack/overrides/config/fancymenu/customization/`.
- 화면 위에 뜨는 FancyMenu 편집 상단바는 `modpack/overrides/config/fancymenu/options.txt` 의 `show_customization_overlay = 'false'` 로 숨김 (모드는 그대로).
  편집할 땐 게임에서 **Ctrl + Alt + C** 로 잠깐 다시 켤 수 있다.

## 셰이더

팩에 든 것은 둘뿐: photon_juru(기본), Photon 1.4. 유색 조명은 UI 모드(`ColoredLights`)가 처음 한 번만 켜 두고, 그 뒤로는 각자 셰이더 설정에서 끄고 켠 대로 남는다 (팩에 설정 파일을 넣으면 업데이트 때 각자 설정이 지워짐).
우주 하늘이 보이는 동안 안개를 끄는 것도 UI 모드(`Space`, `FogMixin`, `IrisFarMixin`).

`modpack/overrides/shaderpacks/photon_v1.4_juru.zip` = Photon 1.4 를 `tools/photon_patch.py` 로 고친 것.
어떤 그래픽카드에서 깨진 값이 이전 화면에 남아 점점 어두워지는 문제를 막으려고 만들었다 (아직 친구 확인 전).

## 다시 만드는 도구 (tools/)

- `cosmetics/` 치장 모델·아이콘·복셀 날개(`voxel_wings.py`)·복셀 튜브(`voxel_rings.py`)
- `miniboard/` 미니 보드판 그림 · `vote/` 투표 카드 · `ui/` 상점 창 그림과 글꼴
