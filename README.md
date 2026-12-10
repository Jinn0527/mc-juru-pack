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

## 런처 (launcher/)

- 소스는 `launcher/src/Launcher.cs`, 빌드는 `launcher/src/build.ps1` (→ `launcher/JuruLauncher.exe`).
- 고치면 `Launcher.cs` 의 `VERSION` 과 `launcher/version.txt` 를 **같이** +1. push 하면 켜져 있는 런처에도 1~2분 안에 [업데이트] 버튼이 뜬다.
- 공지는 `launcher/news.txt` (한 줄 = 공지 하나). 런처 빌드 없이 push 만 하면 바뀐다.
