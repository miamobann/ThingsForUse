# 러닝·식단 (안드로이드)

러닝과 식단을 주·일 단위로 계획하고 기록하는 개인용 앱. 지금은 Health Connect 연동 테스트 단계.

## 현재 기능 (연동 테스트)

- Health Connect 사용 가능 여부, 읽기 권한 상태 표시
- 권한 요청: 운동 세션, 거리, 심박, 걸음
- 최근 30일 운동 세션 목록: 종류, 시작 시각, 운동 시간, 거리, 평균 페이스, 심박(평균/최고), 걸음 수, 구간·랩 수, 경로 유무, 보낸 앱
- 거리·심박·걸음은 세션 시간대에서 세션을 보낸 앱의 기록만 합산

## 설치

1. GitHub 저장소의 **Releases → "러닝·식단 앱 최신"** 에서 `health-app.apk`를 폰으로 받기
2. 받은 파일을 눌러 설치 (처음이면 "출처를 알 수 없는 앱 설치 허용"을 켜야 함)
3. 삼성 헬스 설정에서 Health Connect 동기화 켜기 (메뉴 위치는 버전마다 다를 수 있음)
4. 앱 실행 → **권한 요청** → 모두 허용 → **최근 30일 운동 불러오기**

Android 14 이상만 지원 (Health Connect가 OS에 포함된 버전).

## 구조

```
health-app/
  app/   안드로이드 앱 (Health Connect 읽기, Compose 화면)
```

- APK 빌드는 GitHub Actions(`.github/workflows/health-app.yml`)가 `health-app/` 변경마다 함
- 공개 저장소라 서명 키는 저장소에 두지 않음. GitHub 시크릿 `HEALTH_KEYSTORE_B64`(키 파일 base64), `HEALTH_KEYSTORE_PASSWORD`가 있으면 그 키로 서명하고, 없으면 빌드마다 임시 키로 서명함 (임시 키면 업데이트 설치가 안 되어 지우고 다시 설치해야 함)
