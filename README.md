# 헬스 케어 프로그램 — AI 운동 자세 분석·교정

소프트웨어 공학 1조 팀 프로젝트.
운동 사진 한 장을 **YOLO Pose**(YOLO11n-pose)로 분석해 스쿼트·푸시업 자세가 기준에 맞는지 판정하고 교정 방법을 알려준다.

## 구현 기능

| 기능 | 설명 |
|---|---|
| 회원가입 · 로그인 | 아이디/비밀번호 가입, PBKDF2 해시 저장(H2), 30분 인증 세션 |
| 운동 사진 등록 | 파일에서 사진 한 장을 골라 분석 대상으로 등록 |
| 운동 자세 판정 (YOLO Pose) | 17개 관절 추정 → 운동별 규칙(관절 각도·기울기) 비교 → 기준 적합 / 교정 필요 / 판정 불가, 점수, 교정 안내, 골격 표시 |

## 저장소 구성

```
├─ docs/                 계획·분석·설계 문서와 다이어그램
│   ├─ 01_project_plan.md
│   ├─ 02_requirements.md
│   ├─ 03_usecase.md
│   ├─ 04_design.md
│   └─ diagrams/
├─ uml/                  분석·설계 모델 (WhiteStarUML .uml)
└─ HealthCareProject/    구현 (Java 17 · Maven · Swing · ONNX Runtime · H2 · JUnit 5)
```

## 실행 방법

JDK 17 이상이 필요하다. Maven은 포함된 Maven Wrapper가 내려받는다.

```
cd HealthCareProject
mvnw.cmd test        (JUnit 5 테스트 실행)
run.bat              (프로그램 실행)
```

자세한 내용은 [HealthCareProject/README.md](HealthCareProject/README.md)를 참고한다.

## 브랜치

작업 하나마다 브랜치를 만들고 끝나면 `main`에 병합한다.

| 브랜치 | 작업 |
|---|---|
| `docs/project-plan` | 개발 계획 문서, 저장소 안내 |
| `analysis/usecase-model` | 요구사항·유스케이스 분석 모델 |
| `design/class-sequence` | 클래스·순차 설계 모델, 알고리즘·DB 설계 |
| `feature/login` | 회원가입·로그인 |
| `feature/photo-registration` | 운동 사진 등록 |
| `feature/posture-analysis-yolo` | YOLO Pose 운동 자세 판정 |
| `feature/app-shell` | 메인 화면과 실행 진입점 |
| `test/junit` | JUnit 5 테스트 |
| `docs/javadoc-readme` | Javadoc, 사용 설명서 |

## 라이선스

포함된 YOLO11n-pose 모델이 Ultralytics의 AGPL-3.0으로 배포되므로 이 저장소도 AGPL-3.0을 따른다.
함께 사용한 공개 소프트웨어: ONNX Runtime(MIT), H2 Database(MPL 2.0 / EPL 1.0), JUnit 5(EPL 2.0).
