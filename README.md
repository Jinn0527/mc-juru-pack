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

Fabric 모드 `jurumarble-ui` (지금 **1.0.107**, 모드팩 **1.8.118**): 치장 상점 창, 몸에 붙는 치장(날개·튜브·잔상), 미니 보드판, 양궁 미세 조준, 컬링 하우스 미니맵, J 키 관리자 미니게임 창, 마피아 미션 창 25종·할 일 목록·우주선 지도, 마피아 더미(마네킹도 찌르기·이름·얼굴이 사람처럼), 영상 화면(Dream Displays)과 셰이더를 같이 켜면 색이 깨지던 것 고침(`DisplayStateMixin`)(Z 키)·보안실 CCTV(`CamScreen`, 카메라 4대를 프레임마다 번갈아 그림), 실시간 마피아(`mafia/`: 시체·피 물리 `Gore`, 투표판, 역할·신고·추방 화면, 사보타지, 정전 손전등·산소 경보 조명·김·시야 제한 `Torch`, 열리는 환풍구 뚜껑 `Vents`, 시체 김 `Torch`, 나만 들리는 발소리 `Steps`).

글래스 모드에서 채팅창, 술 순위표, 보드판, Esc 게임 메뉴, 치장 상점에 배경 흐림과 굴절 효과를 적용한다. 채팅 입력란은 채팅을 열 때만 나타난다. 평소에는 새 메시지를 최대 10초간 표시하고, 줄이 바뀌어도 한 메시지로 센다. 보드판이나 치장 상점을 열면 채팅창과 술 순위표는 잠시 숨긴다. M 키로 HUD 편집을 열어 기존·글래스·경량 모드를 선택하고 채팅 미리보기와 글자 크기를 바꿀 수 있다. 프레임 비교를 시작하면 약 45초 동안 세 모드를 측정한 뒤 원래 설정으로 돌아간다.

글래스 모드의 Esc 메뉴는 왼쪽에 내 캐릭터를 보여 주고 오른쪽에는 게임 복귀, 설정, 기록과 종료 버튼을 배치한다. Tab으로 복귀부터 차례로 이동할 수 있다. 서버에서 추가 대화상자 버튼을 등록했거나 GUI 크기가 310×230보다 작으면 기본 배치를 유지한다.

Esc 메뉴를 수정한 뒤에는 작은 GUI(320×240)와 일반 GUI(960×540)에서 게임 복귀 버튼과 하단 종료 버튼의 양쪽 끝이 일치하는지 확인한다. 종료 버튼의 아이콘과 글자는 한 묶음으로 가운데에 와야 한다. 마우스 판정이 양 끝까지 이어지는지, Tab으로 여섯 번째에 종료 버튼 전체가 선택되는지 점검한다.

글래스 모드의 치장 상점에서는 왼쪽에서 착용 모습을 확인하고 오른쪽에서 상품을 고른다. 금색 테두리는 미리 보는 상품, 민트색 체크는 현재 착용 중인 상품, 자물쇠는 아직 잔 수가 부족한 상품을 표시한다. Tab으로 상품 목록에 들어가면 방향키로 이동하고 Enter로 선택할 수 있다. 전체 해제 확인창에서는 Tab을 처음 누르면 ‘그대로 두기’가 선택된다.

성소 1단계 〈소원의 물결〉은 모드팩 1.8.117과 BoardGame에서 함께 재생하는 84초 연말 연출이다. 클라이언트를 먼저 업데이트한다.

소원을 입력하고 [빌기]를 누르면 보낸 사람에게만 금색 ✦가 뜬다. 연출 패킷에는 소원 원문이 들어가지 않는다. 실제 소원을 빈 사람의 수만큼 빛을 띄우며 시연용 빈자리와 구경하는 사람은 세지 않는다.

첫 장면부터 모두가 물가에 나란히 앉아 있다. 두 손을 모으고 고개를 숙이면 손 사이에 금빛이 켜진다. 5초부터 한 명씩 빛이 올라오고 고개가 빛을 따라 움직인다. 9초에 카메라가 등 뒤로 옮겨 가고 모인 빛이 호수로 날아간다. 12.2초부터 약 5초간 수면 가까이에서 가속한 빛이 호수를 가른다. 지나간 자리에 물살과 거품이 남고, 양옆으로 물보라가 튄다. 17.4초부터 빛이 물을 떠나 오로라 위로 흩어진다. 이 장면의 눈은 월드 좌표에서 움직이고 인물과 지면에 가려진다.

21.43초부터 마을에서 찍은 두 친구의 사진으로 넘어간다. 24~40초에는 보드판에서 던진 주사위, 컬링, 벽 통과, 초성 퀴즈, 모루 피하기, 황금 블록 쟁탈전과 저녁 마을을 돌아본다.

39.32초부터 회상 사진이 걷히면 모두 이미 하늘을 올려다보고 있다. 40~49초에 실제로 소원을 빈 참가자의 이름만 별과 함께 나타난다. 시연용 빈자리에서는 별만 지나간다. 51초에 유성우가 시작되고 53~58초에 같은 별을 보던 친구들과 여덟 명의 단체 사진이 이어진다. 60초부터 별들이 모래시계 윤곽을 그린다. 네 모서리를 지나온 빛이 중심에서 하나로 모인다. 67초에 각자의 손으로 빛이 내려앉는다. 69.52초에 1인칭으로 전환해 소원을 빈 사람이 자신의 두 손으로 빈 모래시계를 받는다. 구경하는 사람에게는 손이 보이지 않는다.

72초에 모래시계에서 빛 한 알이 떠오른다. 검은 하늘에 이번에 소원을 빈 사람 수만큼 별이 켜진다. 73.63초와 75.92초에 “시간은 사라지는 게 아니라, 즐거웠던 만큼 쌓인다.”가 한 줄씩 천천히 나타난다. 글씨가 사라지는 81.53초 무렵에 처음 호수에 번진 물결과 별빛이 다시 보인다. 81.47초의 종소리에 맞춰 별똥별 하나가 소원 별 위를 지나 오른쪽 아래 능선 뒤로 떨어진다. 수면에 비친 별과 꼬리가 물결 한가운데를 지나고, 파문이 넓어지면서 타원의 중앙에 남은 잔광이 사라진다.

연출이 끝나면 소원을 빈 참가자에게 빈 모래시계가 지급된다. 2단계에서 주사위를 굴리고 미니게임을 하며 각자의 모래시계를 채운다. 전원이 모래시계를 전부 채우고 한 명 이상이 보드판을 완주하면 치장 상점 카펫에서 3단계 별길 열차를 탈 수 있다. 3단계 계단에서는 다 함께 사진을 찍는다.

서버의 `StarTimeline`과 `sanc_blink.ogg`, 모드의 `StarShow`와 `star.fsh`가 같은 시각을 사용한다. 84초 원곡에는 멀리서 들리는 기적 소리가 포함된다. 별, 유성우와 모래시계 효과음은 참가자 수와 연출 시각에 맞춰 모드에서 더한다.

1단계 전용 `memories.png`는 1024×480 타일 16개를 4열로 배치한다. 0부터 세어 4번은 이전 연출과 공유하는 마을 단체 사진이다. 5번은 마지막 두 줄(G)과 번짐(B) 마스크다. R은 비워 둔다. 6번 칸은 비워 두고 다른 14칸에 회상 사진을 담는다. 밤하늘 문구는 [고운바탕 Regular](https://github.com/google/fonts/tree/main/ofl/gowunbatang)로 조판한다. 원본 서체와 [SIL OFL 1.1](tools/sanctuary/fonts/gowunbatang-OFL.txt)은 제작 도구에만 포함한다. Pillow를 설치한 뒤 `python tools/sanctuary/wish_script.py`를 실행하면 5번 칸만 갱신한다. `village_film.glsl`의 사진 순서와 함께 관리한다. 사진은 미리 촬영한 장면이며 3단계 실제 촬영과 별개다.

새 버전 내는 순서:
큰 연출 그림(별 숲, 폭발, 별길 하늘)은 `client-mod/art/` 에 있고 `juru-art-<버전>.jar` 로 따로 빌드된다. UI 모드는 이 jar 가 없으면 켜지지 않는다.
**그림을 바꿨을 때만** `client-mod/art/fabric.mod.json` 의 `version` 을 올리고 `modpack/overrides/mods/` 의 옛 `juru-art-*.jar` 를 새것으로 바꾼다.

1. `client-mod/gradle.properties` 의 `version` 을 올린다 (서버에 보내는 버전은 1.0.21부터 빌드 버전을 그대로 씀).
2. `JAVA_HOME=<JDK25> ./gradlew clean build`
3. 새 jar 를 `modpack/overrides/mods/` 에 **먼저 복사**한 다음 옛 jar 를 `git rm` 한다.
4. `modpack/modrinth.index.json` 의 `versionId` 를 올리고 push.

자세한 설명은 `mc-server` 저장소의 `docs/cosmetic-ui.md`, `docs/game-guide.md`.

### 성소 3단계 〈소원이 돌아오는 밤〉

치장 상점의 카펫 위로 첫날의 여덟 별이 내려온다. 별이 닿은 자리마다 작은 빛의 물결이 퍼지고 카펫이 안으로 말려 들어간다. 승강장에서는 빈 좌석을 빛이 가리킨다. 승강장, 성소 건축, 정원과 편지까지 이어지는 동선은 JuruSanctuary의 `COMMANDS.md`에 정리했다.

| 열차 영상 시각 | 화면 |
| --- | --- |
| 0~4.46초 | 탑승자의 시점에서 구름을 벗어나 1단계 호수 위의 별길로 진입한다. |
| 4.46~7.60초 | 물에 비친 객차를 옆에서 따라간다. 수면을 스치던 빛이 열차와 나란히 달린다. |
| 7.60~10.36초 | 앞 좌석 두 사람이 서로 바라보고 차례로 고개를 끄덕인다. |
| 10.36~13.89초 | 여덟 빛이 객차 위로 떠오른다. 열차가 수면을 벗어나 구름 위를 오른다. |
| 13.89~20.85초 | 천문 시계의 두 바늘이 자정에 만난다. 시계 중심에 모래시계의 윤곽이 남고 시점이 성소로 넘어간다. |

`coaster.fsh`와 `homebound.glsl`에서 객차와 레일의 기하를 수면 반사에도 사용한다. 카메라가 바뀌어도 사람과 기차가 이동한 거리, 탑승 순서, 시계의 진행 시간은 이어진다. 일반 주행에서는 매달 자막을 띄우지 않는다. 별도로 전송된 자막은 `CoasterShow.set`에서 처리한다.

#### 모래시계와 정원의 소원

열차에서 내리면 호숫가에서 떠오른 여덟 빛이 다리를 지나 모래시계로 모인다. 성소 플러그인의 `ReturningLight`가 참가자에게만 `juru:wish_lights`로 2틱마다 각 빛의 위치와 크기를 보낸다. `WishLights`가 최근 1초간의 경로를 따라 색이 옅어지는 꼬리와 작은 불빛을 그린다. 모래를 붓는 순서와 시각은 서버가 정한다. 이 채널이 없는 구버전은 기본 입자로 표시한다.

네 조가 각각 148틱 동안 모래를 붓는다. 첫 조는 섬 위에서 접근하고, 두 번째 조는 손과 병을 따라간다. 세 번째 조는 모래가 떨어지는 곳에서 올려다보고 마지막 조는 시계 전체가 보이도록 물러난다. 성소가 쌓일 때는 층이 올라가는 높이와 지붕 가장자리를 따라 카메라와 여덟 갈래 빛이 함께 움직인다.

#### 광량과 움직임

1단계 호수와 3단계 별길 열차는 RGBA16_FLOAT 색상 버퍼에서 밝은 부분의 색과 광량을 계산한다. `shore_print.fsh`가 밝기를 화면 범위에 맞춰 SDR로 출력한다. 모니터의 HDR 모드를 전환하지 않는다. 회상 사진과 문구는 이 처리에서 제외한다.

물살과 열차는 진행 방향에 따라 한 프레임 안에서 여러 위치를 샘플링한다. 성소와 캡슐 카메라는 직전 회전 정보를 사용한다. 180ms 이상 프레임이 끊기거나 6블록 넘게 시점이 바뀌면 회전 잔상을 끈다. 모션 블러 강도는 마인크래프트의 화면 효과 설정(`screenEffectScale`)을 따르며 0에서 꺼진다.

#### 정원 회상과 사진 엔딩

모드팩 1.8.118과 대응하는 성소 플러그인은 `juru:grove_shot`으로 4틱마다 캡슐 기준 좌표와 진행 시각을 보낸다. `GroveShot`은 뚜껑이 닫힐 때 편지를 내려다보다가 캡슐이 가라앉을 때 시선을 낮추고, 나무가 자라면 가지를 따라 올라간다. 수신이 0.8초 이상 끊기거나 월드가 바뀌면 시점을 해제한다.

시계 되감기와 정지, 모래, 기단, 지붕, 잎과 봉인 소리는 참가자의 청취 위치를 기준으로 한 번씩 재생한다. 구버전은 기존 월드 소리를 사용한다. 1단계의 소원 소리는 성소 완성과 캡슐이 사라진 뒤 다시 들린다. 열차 음악이 시작되면 서버에서 받은 건축 음원의 9초 지점부터 미리 디코딩한다. 준비가 끝나면 이를 사용하고 그 외에는 기존 스트림으로 재생한다. 건축 음악은 회상 직전 2.5초 동안 줄인다. 교실을 포함한 회상 음원의 큰 소리는 양쪽 채널에 같은 비율로 줄이고 재생 시간은 유지한다. 음원 변경 시 `python tools/media.py`로 색인을 갱신한다.

`ReunionFilm`과 `reunion.fsh`가 회상 원본과 현장 촬영 화면을 받아 한 번에 그린다. 모닥불에서 시작하는 60초 회상은 원래 HUD를 포함한 가로 비율을 유지한다. 엔딩 28.38초부터 사진이 걷히고 29.12초에 호수가 화면을 채운다. 여덟 별이 물에 비치며 내려오고 33.38초에 실제로 찍은 단체 사진으로 돌아온다. 서버에서 지정한 교체 사진은 해당 컷에서 우선한다. 34초를 지나며 사진 하단에 “우리, 다음에도 다시 여기서 만나자.”가 떠오른다. 1단계와 같은 고운바탕을 사용한다. Pillow 환경에서 `python tools/sanctuary/promise.py`로 문구 이미지를 갱신한다.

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

#### 별길 열차 모델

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
