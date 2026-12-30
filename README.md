<img src="docs/icon.webp" width="112" align="right" alt="도토리 달리기 아이콘">

# 도토리 달리기 — 구르며 부수는 액션 게임

다람쥐가 굴러가는 도토리 위에 올라타, 닥치는 대로 부수며 도토리를 키우는 게임입니다. 숲바닥의 버섯에서 시작해 우주의 태양까지 갑니다.

**[소개 페이지](https://jeiel85.github.io/dotori/)** · [Play 비공개 테스트 참여](https://play.google.com/apps/testing/com.jeiel85.dotori)([테스터 그룹](https://groups.google.com/g/sitdory-tester) 가입 후) · [개인정보처리방침](https://jeiel85.github.io/dotori/privacy.html)

| 영어 이름 | 장르 | 기기 | 기술 | 상태 |
|---|---|---|---|---|
| Acorn Roll | 구르며 부수는 액션 게임 | Android 8.0 이상 | Kotlin · libGDX | Google Play 비공개 테스트 |

- 패키지: `com.jeiel85.dotori` (디버그는 `.debug`). Google Play 비공개 테스트에 올립니다([docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)). GitHub에는 소스만 있고 APK는 내지 않습니다.
- 0.2.1까지는 통나무를 뛰어넘는 흔한 달리기였습니다. 0.3.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)).

![화면](docs/screens.jpg)

## 놀이

손가락 하나로 합니다. 화면 어디든 됩니다.

- **누르고 있으면 무거워집니다.** 내리막에서 누르면 빨라지고, 공중에서 누르면 빨리 떨어집니다. 비탈에 나란히 내리면 "딱!" 하고 더 빨라집니다.
- **땅에서 떼면 튀어 오릅니다.** 오래 누를수록 높이 튑니다.
- **부수기**: 도토리보다 작은 것은 부딪히면 부서지고 그만큼 도토리가 커집니다. 끊기지 않고 부술수록 소리가 높아집니다. 붉은 깃발이 꽂힌 것은 아직 너무 커서, 부딪히면 도토리가 깎이고 느려집니다.
- **불도토리**: 딱 맞게 내리고 부술 때마다 달아올라, 가득 차면 불이 붙습니다. 불이 붙은 동안은 무엇이든 부숩니다.
- **일곱 땅**: 도토리가 그 땅보다 커지면 하늘로 튀어 오르고 눈앞이 넓어지며 다음 땅으로 갑니다(숲바닥 → 텃밭 → 마을 → 시내 → 도시 → 산과 바다 → 우주). 방금까지 피하던 집이 성냥갑만 해집니다. 우주 다음은 다시 숲바닥이고, 더 빠릅니다.
- **함께 타는 친구**: 풍선에 매달린 동물에 닿으면 머리 위에 올라탑니다. 셋까지 타고, 저마다 힘이 있습니다(9종). 넷째가 타면 맨 처음 탄 동물이 내립니다.
- **겨울**: 뒤에서 북풍이 쫓아옵니다. 느려지면 따라잡혀 끝납니다. 광고를 보고(광고를 없앤 사람은 바로) 한 번 겨울을 밀어내고 불도토리로 이어 할 수 있습니다.
- 멈췄다가 이어 하면 셋을 세고 다시 달립니다.
- **겨울 채비**에서 은행잎으로 영구 강화 5종을 사고, **부순 것** 도감에 42가지와 친구 9종을 모읍니다.
- **과제** 30개가 셋씩 걸립니다. 놀던 중에 끝내면 바로 보상을 받고, 새 과제는 그 판이 끝난 뒤에 옵니다.

## 구조

규칙과 화면을 나눈 두 층입니다. 놀이 화면은 규칙(`Run`)이 내놓는 사건(`Event`)만 듣고 그림·소리·진동으로 바꿉니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수백 판을 달릴 수 있습니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 꾸러미 | 책임 |
| --- | --- |
| `game` `core/Rules.kt` | 균형을 정하는 숫자 전부 |
| `game` `core/Hills.kt` | 끝없이 이어지는 언덕의 높이와 기울기 |
| `game` `core/Run.kt` | 한 판: 구르기·튀기·부수기·자라기·친구·겨울, 길 앞쪽에 물건 놓기, 사건 내놓기 |
| `game` `core/Save.kt`, `Breaks.kt` | 판 사이에 남는 것(기록·강화·도감) / 전면 광고 간격 |
| `game` `core/Goals.kt` | 과제 목록과 세는 법, 놀이를 지켜보며 세기(`Watch`) |
| `game` `core/Bots.kt` | 솜씨가 다른 엄지 넷으로 균형 재기 |
| `game` `view/Game.kt` | 어느 화면이 떠 있는지와 그 단추들, 저장 |
| `game` `view/Field.kt`, `Bits.kt` | 놀이 화면과 손맛(멈춤·느림·흔들림·카메라), 조각과 불꽃과 눈 |
| `game` `view/Tasks.kt` | 과제 줄과, 끝냈을 때 내려오는 알림 |
| `game` `view/Ui.kt`, `Kit.kt`, `Ears.kt`, `Words.kt` | 단추와 판 / 그림·글자·도형과 땅마다의 색 / 소리와 음악 / 이름과 설명 |
| `app` | 안드로이드 껍데기, 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 노는 모습과 모든 화면을 찍는 도구 |

저장(`rolling` SharedPreferences)은 `save`(`2;가장 컸던 크기(mm);가장 멀리 간 땅;판 수;은행잎;강화…;부순 것…;친구…`), `run`(하던 판), `goals`(`1;끝냈는지…;걸린 셋;얼마나 했는지`), `sound`, `music`, `feel`입니다. 광고를 없앴는지는 전부터 쓰던 `play`의 `noads`에 그대로 있습니다. 0.2.1까지의 최고 점수(`play`의 `best`)는 점수 셈이 달라 이어 쓰지 않습니다.

## 만들고 확인하기

```powershell
.\gradlew.bat :game:test                       # 규칙과 저장, 엄지 순서(가만히 < 아무렇게나 < 조금 봄 < 잘 봄)
.\gradlew.bat :desktop:play                    # PC 창에서 해 보기
.\gradlew.bat :app:assembleDebug
```

- `tools/film.sh <seed> <부터> <까지> <간격> [땅]`, `tools/film.sh pages`: 창 없이 찍어 `build/film/sheet.jpg`로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `.\gradlew.bat :desktop:play --args="monkey <seed> <분>"`: 창 없이 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 오류로 끝납니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 디버그판과 배포판을 나눠 돌립니다.
- 그림: `art/STYLE.md`가 기준이고 `art/new/`가 원본입니다(이미지 생성 도구로 그림). `tools/art.py`가 오려 `assets/gfx`에 넣고, `tools/brush.py`가 단추·판·붓결·제목 글자를 만듭니다.
- 소리: `tools/sound.py`가 전부 합성합니다(녹음이나 외부 음원 없음).
- 글꼴: Black Han Sans, Pretendard의 일부(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).

광고는 Google의 시험용 ID라 수익이 없고, `remove_ads` 상품은 아직 등록하지 않았습니다. 진짜로 켜기 전에 할 일은 [BACKLOG.md](BACKLOG.md)에 있습니다.
