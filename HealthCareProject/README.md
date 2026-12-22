# 헬스 케어 — YOLO Pose 운동 자세 분석

소프트웨어공학 기말 팀 프로젝트(1조)의 구현·테스팅 산출물입니다.
로그인한 사용자가 운동 사진을 등록하면 **YOLO11n-pose** 모델로 관절 17개를 추정하고,
운동 종류(스쿼트·푸시업)별 기준과 비교해 **기준 적합 / 교정 필요 / 판정 불가**를 알려 줍니다.

## 구현한 기능

| 유스케이스 | 기능 | 주요 클래스 |
|---|---|---|
| UC-01 회원가입 | 아이디·비밀번호 규칙 검증, 중복 확인, 비밀번호 해시 저장 | `RegistrationView`, `AuthController`, `MemberService` |
| UC-02 로그인 | 인증 정보 발급, 세션 활성화(30분) | `LoginView`, `AuthController`, `AuthSession` |
| UC-03/05/06 운동 사진 등록 | 갤러리에서 사진 선택 → 미리보기 확인 → 등록 | `PhotoRegistrationView`, `PhotoController`, `DesktopPhotoAdapter` |
| UC-04 운동 자세 분석 | YOLO Pose 추정 → 운동 기준 비교 → 결과·교정 피드백·골격 표시 | `PostureView`, `PostureController`, `AIAnalysisServer`, `YoloPoseEstimator`, `SquatRule`, `PushupRule` |

## 실행 방법

필요한 것은 **JDK 17 이상**뿐입니다(Maven은 포함된 Maven Wrapper가 내려받습니다).

- 실행: `run.bat` 을 더블클릭 (처음에는 빌드하느라 몇 분 걸릴 수 있습니다)
- 시험: `test.bat` 을 더블클릭

명령으로 직접 실행하려면:

```
mvnw.cmd test                       전체 JUnit 시험 실행
mvnw.cmd -DskipTests package        실행 파일(target\healthcare-posture.jar) 만들기
java -jar target\healthcare-posture.jar
mvnw.cmd javadoc:javadoc            API 문서(target\reports\apidocs) 만들기
```

### 사용 순서

1. **회원가입** — 아이디는 영문자로 시작하는 4~15자의 영문자·숫자, 비밀번호는 영문자와 숫자를 포함한 8~20자
2. **로그인**
3. **갤러리에서 선택** → `samples` 폴더의 사진을 고르고 **이 사진 사용**
4. 운동 종류를 고르고 **자세 분석**

회원 정보는 프로그램을 실행한 폴더의 `data/` 아래 H2 파일 DB에 저장됩니다.

## 샘플 사진 (`samples/`)

실제 인물 사진 대신, 관절 각도를 지정해 직접 그린 합성 그림입니다(`tools/make_samples.py`로 다시 만들 수 있습니다).

| 파일 | 운동 종류 | 판정 결과 |
|---|---|---|
| `squat_good.png` | 스쿼트 | 기준 적합 (100점) |
| `squat_shallow.png` | 스쿼트 | 교정 필요 — 무릎 각도 초과(덜 앉음) |
| `squat_lean.png` | 스쿼트 | 교정 필요 — 상체 기울기 초과 |
| `pushup_shallow.png` | 푸시업 | 교정 필요 — 팔꿈치 각도 초과(팔을 덜 굽힘) |
| `two_people.png` | 스쿼트 | 판정 불가 — 여러 사람 감지 |
| `empty_room.png` | 스쿼트 | 판정 불가 — 사람 없음 |

## 판정 기준

측면에서 찍은 전신 사진을 기준으로 하며, 필요한 관절의 신뢰도가 0.5 미만이면 판정 불가입니다.

| 운동 | 판정 항목 | 허용 범위 |
|---|---|---|
| 스쿼트 | 무릎 각도(엉덩이-무릎-발목) | 70° ~ 110° |
| 스쿼트 | 상체 기울기(수직 기준) | 0° ~ 50° |
| 스쿼트 | 정강이 기울기(수직 기준) | 0° ~ 40° |
| 푸시업 | 몸통 일직선(어깨-엉덩이-발목) | 160° ~ 180° |
| 푸시업 | 팔꿈치 각도(어깨-팔꿈치-손목) | 60° ~ 110° |

점수는 항목별로 허용 범위를 벗어난 1°마다 2.5점을 감점한 값의 평균입니다(범위 안이면 100점).

## 프로젝트 구조

```
src/main/java/healthcare
├─ app       Main, AppContext(구성요소 조립), MainView
├─ auth      로그인·회원가입 화면, AuthController, AuthSession, MemberApiClient
├─ photo     사진 등록 화면, PhotoController, PhotoSelection, DesktopPhotoAdapter
├─ posture   자세 판정 화면, PostureController, AIAnalysisClient, SkeletonRenderer
├─ member    회원 DB 서비스(외부 시스템 역할): MemberService, MemberRepository, PasswordHasher
├─ ai        AI 분석 서버(외부 시스템 역할): AIAnalysisServer, YoloPoseEstimator, 운동 기준
└─ contract  계층 사이에 주고받는 값 객체와 인터페이스
src/main/resources/models/yolo11n-pose.onnx   YOLO11n-pose 모델(ONNX)
src/test/java/healthcare                      JUnit 5 시험(TC-01 ~ TC-41)
samples/                                      시연·시험용 합성 사진
docs/screenshots/                             화면 그림과 구성요소 좌표
tools/make_samples.py                         샘플 사진 생성 스크립트(Python, Pillow·numpy)
```

분석·설계 문서의 클래스(구현명)와 이 프로젝트의 클래스 이름은 같습니다.
회원 DB 서비스와 AI 분석 서버는 설계상 외부 시스템이지만, 이 프로토타입에서는 같은 프로그램 안의
독립된 모듈로 구현하고 클라이언트 클래스(`MemberApiClient`, `AIAnalysisClient`)를 통해서만 호출합니다.

## 시험

JUnit 5로 작성했으며 `mvnw.cmd test`로 실행합니다.

- 단위 시험: 각도 계산, 레터박스 좌표 변환, YOLO 출력 디코딩·NMS, 스쿼트·푸시업 판정 기준,
  비밀번호 해시, 회원 서비스, 인증·사진 등록·자세 판정 제어
- 통합 시험(`YoloPoseIntegrationTest`): 실제 모델과 `samples/` 사진으로 분석 흐름 전체를 확인

## 사용한 기술과 라이선스

| 구성요소 | 용도 | 라이선스 |
|---|---|---|
| Ultralytics YOLO11n-pose (ONNX로 변환) | 관절 추정 모델 | AGPL-3.0 |
| ONNX Runtime 1.32.0 | 모델 추론 | MIT |
| H2 Database 2.3.232 | 회원 정보 저장 | MPL 2.0 / EPL 1.0 |
| JUnit 5.13.4 | 시험 | EPL 2.0 |

`samples/`의 그림은 이 프로젝트에서 직접 생성한 합성 그림입니다.
