# 양궁 명중 연출

서버의 `ArcheryCut`이 정하는 프레임에 맞춰 20Hz로 작동한다. 서버와 리소스팩을 한 쌍으로 사용한다. 런처 모드는 변경하지 않는다.

| 연출 | 시작 | 구도 전환 | 발사 | 감속 | 착탄 | 종료 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| PERFECT 10 | 0 | 18 | 36 | 48 | 65 | 136 |
| X-TEN | 0 | 32 | 72 | 86 | 151 | 244 |

- `python tools/archery/make_cut.py`로 프레임 JSON과 하단 글자 텍스처를 만든다. Pillow가 필요하다. `f00`은 기존 모드의 셰이더 예열 대상이다.
- 텍스처는 `textures/effect`에서 읽는다. 조준점 주변은 밝기를 유지하고 외곽에만 빛을 더한다. 화면 처리 코드는 `assets/jurumarble/shaders/post/archery_cut.fsh`에 있다.
- `python tools/archery/sounds.py`로 전용 효과음 8종을 합성한다. NumPy, SciPy와 FFmpeg가 필요하다. 함성은 서버의 `/board cheer volume` 설정을 따른다.
- 서버에서 `ArcheryCutCheck`를 실행할 때 이 저장소 루트를 인자로 주면 380개 프레임의 경로와 시간을 검사한다.
- 팩부터 적용하고 클라이언트가 새 팩을 받은 뒤 서버 플러그인을 교체한다. 기존 서버 호환을 위해 예전 연출 파일은 유지했다.
