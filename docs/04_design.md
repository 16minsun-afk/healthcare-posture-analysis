# 4. 설계

설계 모델 파일: [`uml/1조_설계.uml`](../uml/1조_설계.uml) (WhiteStarUML) — 패키지 "구현 설계 (로그인·YOLO Pose 자세 판정)"

## 4.1 시스템 구성

![시스템 구성도](diagrams/arch.png)

- 화면(boundary): `LoginView`, `RegistrationView`, `MainView`, `PhotoRegistrationView`, `PostureView`
- 제어(control): `AuthController`, `PhotoController`, `PostureController`
- 외부 시스템: 회원 DB 서비스(`MemberService` + H2), AI 분석 서버(`AIAnalysisServer` + YOLO Pose)
- 1차 구현에서는 두 외부 시스템을 같은 프로그램 안에서 `MemberApiClient`, `AIAnalysisClient`로 분리해 호출한다.

## 4.2 클래스 다이어그램 (정제 1~4단계)

| 단계 | 내용 | 다이어그램 |
|---|---|---|
| 1단계 | 구현명과 가시성 | ![](diagrams/dcd1.png) |
| 2단계 | 신규 클래스 식별 (YOLO Pose 추정·판정 규칙·저장소 등) | ![](diagrams/dcd2.png) |
| 3단계 | 자료형·매개변수 (회원·인증) | ![](diagrams/dcd3a.png) |
| 3단계 | 자료형·매개변수 (자세 판정·YOLO Pose) | ![](diagrams/dcd3b.png) |
| 4단계 | 패키지 | ![](diagrams/dcd4a.png) |

패키지

| 패키지 | 역할 |
|---|---|
| `healthcare.contract` | 계층 간 데이터 계약(값 객체·열거형·예외) |
| `healthcare.auth` | 회원가입·로그인 화면과 인증 제어, 인증 세션 |
| `healthcare.member` | 회원 DB 서비스(회원 저장소, 비밀번호 해시, H2 연결) |
| `healthcare.photo` | 운동 사진 등록 |
| `healthcare.posture` | 자세 판정 화면·제어, 골격 표시 |
| `healthcare.ai` | AI 분석 서버: YOLO Pose 추정, 운동별 판정 규칙 |
| `healthcare.app` | 실행 진입점과 메인 화면 |

## 4.3 순차 다이어그램

| 기능 | 다이어그램 |
|---|---|
| 로그인 | ![](diagrams/sd_login_d.png) |
| YOLO Pose 자세 판정 | ![](diagrams/sd_posture_d.png) |
| AI 분석 서버 내부 | ![](diagrams/sd_posture_d2.png) |

## 4.4 알고리즘

### (1) `AuthController.login`

1. 아이디와 비밀번호가 비어 있는지 검사한다.
2. `MemberApiClient.authenticate`로 회원 DB 서비스에 인증을 요청한다.
3. 회원 DB 서비스는 회원을 찾고 `PasswordHasher.matches`로 입력 비밀번호를 저장된 솔트·해시(PBKDF2WithHmacSHA256, 10,000회)와 비교한다.
4. 성공하면 `AuthSession.activate`(유효 시간 30분) 후 성공 결과를, 실패하면 "아이디 또는 비밀번호가 올바르지 않습니다."를 반환한다.

### (2) `YoloPoseEstimator.estimate`

1. **전처리** — 비율을 유지해 640×640 안에 맞게 축소하고 남는 부분을 회색(114)으로 채운다(letterbox). 화소 값을 0~1로 정규화해 `[1, 3, 640, 640]` 텐서를 만든다.
2. **추론** — ONNX Runtime으로 `yolo11n-pose.onnx`를 실행해 `[1, 56, 8400]` 출력을 얻는다.
3. **디코딩** — 후보 8,400개마다 상자(cx, cy, w, h), 신뢰도, 17 × (x, y, 가시성)을 읽고 신뢰도 0.25 미만은 버린다.
4. **NMS** — 신뢰도 순으로 정렬해 IoU 0.5 이상 겹치는 상자를 제거한다. 남은 상자 수가 검출 인원 수다.
5. **좌표 복원** — letterbox 여백을 빼고 축소 비율로 나누어 원본 사진 좌표로 되돌린다.

### (3) `SquatRule.evaluate` / `PushupRule.evaluate`

1. 좌·우 중 필요한 관절의 신뢰도 합이 큰 쪽을 고른다. 신뢰도 0.5 미만 관절이 있으면 판정 불가.
2. `AngleCalculator`로 관절 각도·기울기를 계산한다.
3. 허용 범위와 비교해 항목별 결과(`RuleFinding`)와 교정 문구를 만든다.
4. 항목 점수의 평균을 자세 점수로 하고, 모두 적합하면 기준 적합, 하나라도 벗어나면 교정 필요를 반환한다.

## 4.5 데이터베이스

![E-R](diagrams/er.png)

| 컬럼 | 자료형 | NULL | 키 | 설명 |
|---|---|---|---|---|
| `member_id` | VARCHAR(15) | NOT NULL | PK | 회원 아이디 |
| `password_hash` | VARCHAR(64) | NOT NULL | | 비밀번호 해시(PBKDF2) |
| `salt` | VARCHAR(32) | NOT NULL | | 솔트 |
| `created_at` | TIMESTAMP | NOT NULL | | 가입 일시 |

운동 사진, 관절 좌표, 판정 결과는 저장하지 않는다.
