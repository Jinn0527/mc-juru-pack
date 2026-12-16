# 루나 창밖 우주

`space.py`는 NumPy와 Pillow로 여섯 방향의 배경, 천체 표면 10장, 토성 고리를 생성한다. 게임에서는 미리 저장한 PNG를 읽으며 Python이나 네트워크가 필요하지 않다. 지구의 해안선은 [Natural Earth 1:110m Land](https://github.com/nvkelso/natural-earth-vector/blob/master/geojson/ne_110m_land.geojson) 공개 지리 데이터를 사용한다. [사용 조건](https://www.naturalearthdata.com/about/terms-of-use/)

## 시각 참고 자료

- [NASA 태양계 합성 사진](https://science.nasa.gov/photojournal/solar-system-montage-high-resolution-2001-version/)
- [유클리드·허블·웹 말머리성운 관측 비교](https://science.nasa.gov/asset/webb/horsehead-nebula-euclid-hubble-and-webb-images/)
- [NASA 블랙홀 강착원반 시뮬레이션](https://science.nasa.gov/svs/black-hole-accretion-disk-visualization/)
- [허블 중성자별 합병과 킬로노바 설명 그림](https://science.nasa.gov/asset/hubble/collision-sequence-for-a-magnetar-powered-kilonova-blast-illustration/)

참고 사진과 영상 프레임은 모드에 포함하지 않는다. 스케치에 맞춰 초기 관측 위치를 목성 근처로 두고, 창문에서 구분할 수 있도록 궤도 반경, 겉보기 크기, 자전과 공전 주기를 따로 조정했다. 행성은 원형 궤도로 움직이며 달은 지구를 기준으로 돈다. 실제 날짜의 천체 위치를 예측하는 모델은 아니다. 먼 은하, 성운, 블랙홀은 배경에 합성했고, 중성자별 합병은 식당 천창에서 볼 수 있도록 약 100초 간격으로 반복한다.
