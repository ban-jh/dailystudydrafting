# API 개발 체크리스트

[14_API목록.md](../14_API목록.md)의 API를 메서드 단위로 나눠 개발 체크리스트로 만들었다. 공통 규약은 [12_개발기준.md](../12_개발기준.md), 개발 순서는 [20_개발진행순서.md](../20_개발진행순서.md)를 따른다.

- 기준일: 2026-12-04 (파일럿 API 전체 구현 완료, 백엔드 테스트 87개 통과)
- 표기: `[x]` 완료, `[ ]` 미완료. 일부만 된 항목은 `[ ]`로 두고 끝에 **부분**과 남은 일을 적는다.
- 경로는 카테고리 머리의 접두어를 생략하지 않고 전체 경로로 적는다.
- API를 추가·변경하면 14_API목록.md와 이 문서를 함께 고친다.

## 진행 현황

| 카테고리 | 개발 단계 | 완료 / 전체 |
|---|---|---|
| 0. 공통 기반 | 1·2단계 | 20 / 20 |
| 1. 인증·공통 | 2단계 | 17 / 17 |
| 2. 학생 | 6·7단계 | 28 / 28 |
| 3. 학부모 | 8단계 | 8 / 8 |
| 4. 관리자 — 콘텐츠 | 3·4·9단계 | 37 / 37 |
| 5. 관리자 — 스케줄 | 5단계 | 7 / 7 |
| 6. 관리자 — 시스템 | 5·10단계 | 18 / 18 |
| **파일럿 합계** | | **135 / 135** |
| 7. 2차 관리 API | 2차(화면) | 11 / 11 |

API 를 확인하는 테스트: `backend/src/test` 의 통합 테스트(인증, 콘텐츠, 스케줄, 학생, 학부모, 시스템, AI, 2차 관리, 메뉴 권한 누락 검사)와 규칙 단위 테스트(채점·점수, 필수 구성, 상태 전이, 학습일 조정, 로그 마스킹).

## 0. 공통 기반

API가 공통으로 기대는 기능이다. 개별 API보다 먼저 만든다.

- [x] 공통 응답 래퍼(`ApiResponse`)와 페이지 응답(`PageQuery`, `PageResponse`, 기본 20건·최대 100건)
- [x] 오류 코드(`ErrorCode`)와 전역 예외 처리, 입력 검증 오류(`fieldErrors`)
- [x] 역할별 경로 보안(`/api/user/student/**`, `/api/user/parent/**`, `/api/admin/**`)과 401·403 JSON 응답
- [x] CORS 설정(환경별 허용 출처)
- [x] Swagger(OpenAPI) 문서: local·dev에서만 노출
- [x] DB 스키마(Flyway V1, 31개 테이블)
- [x] 기본 시드(Flyway V2: 공통코드, 메뉴, 역할별 권한, 서비스 설정, 2026~2027 공휴일)와 첫 관리자 계정 생성
- [x] 로그 마스킹(이메일, 전화번호, 비밀번호·토큰 값, JWT)
- [x] JWT 액세스 토큰 발급·검증 필터
- [x] 리프레시 토큰: HttpOnly 쿠키, Redis 저장, 재발급 시 회전, 로그아웃·비밀번호 변경·정지·역할 변경 시 전부 폐기
- [x] 로그인 실패 잠금(5회 실패 시 10분, Redis)
- [x] 권한 3단계 검사 공통 컴포넌트: 역할 → 메뉴 권한(메뉴 코드 + 동작) → 대상 관계(본인·연결 자녀)
- [x] 계정 상태 검사(`SUSPENDED` 차단, `CONSENT_PENDING` 제한)
- [x] 점검 모드 처리: 켜져 있으면 학생·학부모 API에 `503 MAINTENANCE`
- [x] 감사 로그 기록(승인·반려·사용 중지·게시·설정 변경·사용자 상태/역할 변경)
- [x] 중복 제출 방지(`Idempotency-Key`, 답안 제출에 적용)
- [x] 메일 발송(인증번호, 비밀번호 초기화 안내)
- [x] 파일 저장소(개발 로컬 디스크, 운영 객체 스토리지)
- [x] 캐시(오늘의 학습 Redis 캐시, 게시·설정 변경 시 무효화)
- [x] LLM 클라이언트(모델 교체 가능, 타임아웃·재시도·호출 한도)

## 1. 인증·공통 (`/api/auth`, `/api/admin/auth`, `/api/me`, `/api/public`)

화면: AU-01·02·03·05, AD-00, 공통 레이아웃

- [x] `POST /api/auth/login` 학생·학부모 로그인 → 액세스 토큰, 리프레시 쿠키, 역할 (AU-01)
- [x] `POST /api/auth/refresh` 토큰 재발급(리프레시 회전) (공통)
- [x] `POST /api/auth/logout` 리프레시 토큰 폐기 (공통)
- [x] `GET /api/auth/check-email?email=` 이메일(로그인 아이디) 중복 확인 (AU-02, 03)
- [x] `POST /api/auth/signup/student` 학생 가입, 만 14세 미만은 `CONSENT_PENDING` (AU-02)
- [x] `POST /api/auth/signup/parent` 학부모 가입 (AU-03)
- [x] `POST /api/auth/verification` 인증번호 발송(purpose: `RESET_PASSWORD`) (AU-05)
- [x] `POST /api/auth/verification/confirm` 인증번호 확인 → 일회용 확인 토큰 (AU-05)
- [x] `POST /api/auth/reset-password` 확인 토큰 + 새 비밀번호 (AU-05)
- [x] `POST /api/admin/auth/login` 관리자 로그인 (AD-00)
- [x] `GET /api/me` 내 정보(역할, 상태, 이름) (공통)
- [x] `PUT /api/me/password` 비밀번호 변경(현재 비밀번호 확인) (ST-07, PA-03, 관리자)
- [x] `GET /api/user/menus` 학생·학부모 메뉴 트리(역할·권한 반영) (공통)
- [x] `GET /api/admin/menus` 관리자 메뉴 트리(권한 반영) (공통)
- [x] `GET /api/public/status` 점검 모드·가입 허용·게시 공지 (공통) — 서비스 설정·공지 테이블에서 읽는다
- [x] `GET /api/public/codes?groups=` 공통코드 표시명 (공통) — 8장 결정으로 추가
- [x] `GET /api/public/files/**` 업로드 이미지 제공 (공통) — 파일 저장소 결정으로 추가

## 2. 학생 (`/api/user/student`)

화면: ST-01~08

### 오늘의 학습·학습 (6단계)

- [x] `GET /api/user/student/today` 오늘의 학습: `state`(`OK`/`CONSENT_PENDING`/`NO_COURSE`/`EMPTY`), 항목(수강 과목·교과서 필터, 개인 조정, 항목별 완료 여부), 오늘의 학생 일정 안내 (ST-01)
- [x] `GET /api/user/student/subjects` 수강 과목 목록(교과서명 포함) (ST-02)
- [x] `GET /api/user/student/subjects/{subjectId}/chapters` 학생 교과서(또는 공통)의 공개 챕터 목록(자료·문항 수) (ST-02)
- [x] `GET /api/user/student/chapters/{chapterId}` 챕터 학습자료 + 기초 확인 문제(정답 제외) (ST-03)
- [x] `POST /api/user/student/chapters/{chapterId}/check-answers` 기초 확인 문제 채점(정오·설명 반환, 기록 저장) (ST-03)
- [x] `GET /api/user/student/chapters/{chapterId}/questions?set=BASIC|ADVANCED` 문항 목록(정답·해설 제외), 유형별 문항 수 (ST-04)
- [x] `POST /api/user/student/chapters/{chapterId}/attempts` 세트 답안 제출(set, answers, scheduleItemId?) → 채점 → attemptId, `Idempotency-Key` (ST-04)
- [x] `GET /api/user/student/attempts?page=` 내 학습 결과 목록 (ST-06)
- [x] `GET /api/user/student/attempts/{attemptId}` 결과 상세(문항별 정오·내 답·정답·해설, 제출 당시 버전) (ST-05)

### 학생 정보·수강 과목 (7단계, 수강 과목은 6단계 전에 먼저 해도 됨)

- [x] `GET /api/user/student/profile` 학생 정보 조회 (ST-07)
- [x] `PUT /api/user/student/profile` 학생 정보 수정(학년 변경 시 수강 과목·개인 조정 정리) (ST-07)
- [x] `GET /api/user/student/course-options` 학년의 과목과 과목별 교과서 목록 (ST-07)
- [x] `GET /api/user/student/courses` 수강 과목·교과서 조회 (ST-07)
- [x] `PUT /api/user/student/courses` 수강 과목·교과서 저장(body: [{subjectId, textbookId}]) (ST-07)

### 보호자 연결 (7단계)

- [x] `POST /api/user/student/link-code` 보호자 연결 코드 발급·재발급(24시간 유효) (ST-07)
- [x] `GET /api/user/student/guardians` 연결·요청 보호자 목록 (ST-07)
- [x] `POST /api/user/student/guardians/{linkId}/approve` 연결 요청 승인 (ST-07)
- [x] `POST /api/user/student/guardians/{linkId}/reject` 연결 요청 거절 (ST-07)
- [x] `DELETE /api/user/student/guardians/{linkId}` 연결 해제 (ST-07)

### 학습 일정 (7단계)

- [x] `GET /api/user/student/calendar?month=YYYY-MM` 월간 달력: 배정 학습(조정 반영), 학생 일정, 공휴일 (ST-08)
- [x] `POST /api/user/student/events` 방학·학교 휴일·시험 일정 등록 (ST-08)
- [x] `PUT /api/user/student/events/{eventId}` 일정 수정 (ST-08)
- [x] `DELETE /api/user/student/events/{eventId}` 일정 삭제 (ST-08)
- [x] `PUT /api/user/student/schedule-items/{itemId}/move` 개인 학습일 변경(body: movedDate) (ST-08)
- [x] `DELETE /api/user/student/schedule-items/{itemId}/move` 원래 날짜로 되돌리기 (ST-08)

### 학생 API 공통 확인

- [x] 모든 학생 API가 본인 데이터만 다루는지(다른 학생 ID로 호출 시 거부) 자동 테스트
- [x] 정답·해설이 풀이 전 응답에 포함되지 않는지 자동 테스트
- [x] 채점·점수 규칙(맞힌 수 ÷ 전체 × 100 반올림, 미응답 오답) 단위 테스트

## 3. 학부모 (`/api/user/parent`)

화면: PA-01, PA-03 (8단계)

- [x] `GET /api/user/parent/children` 연결된 자녀 목록 (PA-01, 03)
- [x] `GET /api/user/parent/links` 연결·승인 대기 자녀 목록(동의 필요 여부 포함) (PA-03) — 연결 상태 화면용으로 추가
- [x] `GET /api/user/parent/children/{studentId}/attempts?from=&to=&subjectId=&page=` 자녀 풀이 목록(날짜·과목·챕터·유형·맞힌 수/전체·점수, 답안 제외) (PA-01)
- [x] `POST /api/user/parent/links` 연결 코드 입력 → `PENDING` 연결 (PA-03)
- [x] `DELETE /api/user/parent/links/{linkId}` 연결 해제 (PA-03)
- [x] `POST /api/user/parent/links/{linkId}/consent` 14세 미만 자녀 가입 동의 → 학생 `ACTIVE` 전환 (PA-03)
- [x] `GET /api/user/parent/profile` 보호자 이름·연락처 조회 (PA-03)
- [x] `PUT /api/user/parent/profile` 보호자 이름·연락처 수정 (PA-03)

학부모 API를 만들 때 함께 확인할 것: 연결 승인된 자녀만 조회되는지, 응답에 답안·문항별 정오가 없는지 자동 테스트로 검증한다.

## 4. 관리자 — 콘텐츠 (`/api/admin`)

화면: AD-01, AD-02, AD-03

### 학습 정보 목록 (3단계)

- [x] `GET /api/admin/contents?schoolLevel=&grade=&subjectId=&textbookId=&status=` 챕터별 콘텐츠 현황(자료·문항 수, AI·검수 상태, 스케줄 가능), 상태 필터로 검수 대기열 (AD-01)

### 과목·교과서·챕터 (3단계)

- [x] `GET /api/admin/subjects` 과목 목록 (AD-02)
- [x] `GET /api/admin/subjects/{id}` 과목 상세 (AD-02)
- [x] `POST /api/admin/subjects` 과목 등록 (AD-02)
- [x] `PUT /api/admin/subjects/{id}` 과목 수정·비활성화(삭제 없음) (AD-02)
- [x] `GET /api/admin/subjects/{id}/textbooks` 과목의 교과서 목록 (AD-02)
- [x] `POST /api/admin/subjects/{id}/textbooks` 교과서 등록 (AD-02)
- [x] `PUT /api/admin/textbooks/{id}` 교과서 수정·비활성화 (AD-02)
- [x] `GET /api/admin/subjects/{id}/chapters?textbookId=` 챕터 목록(교과서 또는 공통) (AD-02)
- [x] `POST /api/admin/subjects/{id}/chapters` 챕터 등록 (AD-02)
- [x] `GET /api/admin/chapters/{id}` 챕터 상세 (AD-02, AD-03) — 화면 개발 중 추가
- [x] `PUT /api/admin/chapters/{id}` 챕터 수정·비활성화 (AD-02)
- [x] `PUT /api/admin/subjects/{id}/chapters/order?textbookId=` 교과서 안 챕터 정렬 변경 (AD-02)

### 콘텐츠 버전·편집 (3단계)

- [x] `GET /api/admin/chapters/{id}/packages` 콘텐츠 버전 목록 (AD-03)
- [x] `POST /api/admin/chapters/{id}/packages` 새 버전(수동 작성 또는 승인본 복사) (AD-03)
- [x] `GET /api/admin/packages/{packageId}` 콘텐츠 상세(자료·문항·누락 항목) (AD-03)
- [x] `POST /api/admin/packages/{packageId}/materials` 학습자료 등록(`DRAFT`·`REJECTED`만) (AD-03 학습자료 탭)
- [x] `PUT /api/admin/packages/{packageId}/materials/{id}` 학습자료 수정 (AD-03 학습자료 탭)
- [x] `DELETE /api/admin/packages/{packageId}/materials/{id}` 학습자료 삭제 (AD-03 학습자료 탭)
- [x] `POST /api/admin/packages/{packageId}/questions` 문항·선택지 등록(`DRAFT`·`REJECTED`만) (AD-03 문제 탭)
- [x] `PUT /api/admin/packages/{packageId}/questions/{id}` 문항·선택지 수정 (AD-03 문제 탭)
- [x] `DELETE /api/admin/packages/{packageId}/questions/{id}` 문항 삭제 (AD-03 문제 탭)
- [x] `POST /api/admin/files` 이미지 업로드(5MB, 이미지 MIME만) (AD-03)
- [x] 필수 구성 자동 검사: 자료·문항 저장 시 누락 항목 계산, 기준값은 서비스 설정에서 읽음 (AD-03)

### 검수·승인 (4단계)

- [x] `POST /api/admin/packages/{packageId}/submit` 검수 요청(필수 구성 `COMPLETE`일 때만) (AD-03 검수 탭)
- [x] `POST /api/admin/packages/{packageId}/approve` 승인 → 현재 제공 버전 전환 (AD-03 검수 탭)
- [x] `POST /api/admin/packages/{packageId}/reject` 반려(사유 필수) (AD-03 검수 탭)
- [x] `POST /api/admin/packages/{packageId}/suspend` 사용 중지 (AD-03 검수 탭)
- [x] `POST /api/admin/packages/{packageId}/resume` 사용 재개 (AD-03 검수 탭)
- [x] `GET /api/admin/packages/{packageId}/reviews` 검수 이력 (AD-03 검수 탭)
- [x] `GET /api/admin/packages/{packageId}/preview` 학생 화면 미리보기 데이터(승인 전 콘텐츠를 학생 화면 형태로) (AD-03)
- [x] 상태 전이 규칙 위반 시 `409 INVALID_STATE` 단위 테스트

### AI 콘텐츠 생성 (9단계, 4단계 이후 병행 가능)

- [x] `POST /api/admin/chapters/{id}/ai-jobs` AI 생성 요청 → 작업 큐 등록 (AD-03 AI 생성 탭)
- [x] `GET /api/admin/ai-jobs?status=` 생성 작업 목록 (AD-01, AD-03)
- [x] `GET /api/admin/ai-jobs/{jobId}` 생성 작업 상태 (AD-03)
- [x] 생성 작업 처리기: 프롬프트 템플릿(버전 관리), JSON 스키마 검증, 결과를 `DRAFT` 콘텐츠 묶음으로 저장, 실패 기록
- [x] `POST /api/admin/ai-jobs/{jobId}/retry` AI 생성 재시도(실패 작업을 같은 조건으로 새 작업으로) (AD-03)

## 5. 관리자 — 스케줄 (`/api/admin`)

화면: AD-06 (5단계)

- [x] `GET /api/admin/schedules?month=&schoolLevel=&grade=` 월간 편성 현황 + 공휴일 (AD-06)
- [x] `GET /api/admin/schedules/{date}?schoolLevel=&grade=` 날짜 편성 상세 (AD-06)
- [x] `PUT /api/admin/schedules/{date}` 편성 저장(항목·순서·공개 시간), `DRAFT` 유지 또는 게시본 수정, 스케줄 가능 재검사 (AD-06)
- [x] `POST /api/admin/schedules/{scheduleDayId}/publish` 게시(스케줄 가능 재검사, 실패 시 `409`와 해당 항목) (AD-06)
- [x] `POST /api/admin/schedules/{scheduleDayId}/cancel` 게시 취소 (AD-06)
- [x] `GET /api/admin/schedulable-contents?grade=&subjectId=&textbookId=&keyword=` 스케줄 가능 콘텐츠만(교과서 표시) (AD-06)
- [x] `GET /api/admin/schedules/{scheduleDayId}/preview?textbookIds=` 교과서 조합별 학생 화면 미리보기 데이터 (AD-06)

## 6. 관리자 — 시스템 (`/api/admin`)

화면: AD-07, AD-11, AD-12

### 공휴일 (5단계, 스케줄 달력에 필요)

- [x] `GET /api/admin/holidays?year=` 연도별 공휴일 목록 (AD-11)
- [x] `POST /api/admin/holidays` 공휴일·임시 휴무일 등록 (AD-11)
- [x] `PUT /api/admin/holidays/{id}` 공휴일 수정(적용 여부 포함) (AD-11)
- [x] `DELETE /api/admin/holidays/{id}` 공휴일 삭제 (AD-11)

### 서비스 설정·공지·감사 로그 (10단계, 2단계 이후 병행 가능)

- [x] `GET /api/admin/settings` 서비스 설정 조회 (AD-07)
- [x] `PUT /api/admin/settings` 서비스 설정 변경(변경 이력 자동 기록) (AD-07)
- [x] `GET /api/admin/settings/history` 설정 변경 이력 (AD-07)
- [x] `GET /api/admin/notices` 공지 목록 (AD-07)
- [x] `GET /api/admin/notices/{id}` 공지 상세 (AD-07)
- [x] `POST /api/admin/notices` 공지 작성 (AD-07)
- [x] `PUT /api/admin/notices/{id}` 공지 수정·게시·종료 (AD-07)
- [x] `GET /api/admin/audit-logs?actorId=&targetType=&from=&to=` 감사 로그 조회 (AD-07 이력 탭)

### 사용자 관리 (10단계)

- [x] `GET /api/admin/users?keyword=&role=&status=&page=` 사용자 목록 (AD-12)
- [x] `GET /api/admin/users/{id}` 사용자 상세(연결 관계·수강 과목 포함, 성적 제외) (AD-12)
- [x] `PUT /api/admin/users/{id}/status` 활성·정지(정지 시 리프레시 토큰 폐기) (AD-12)
- [x] `PUT /api/admin/users/{id}/role` 역할 변경 (AD-12)
- [x] `POST /api/admin/users/{id}/password-reset` 비밀번호 초기화 메일 발송 (AD-12)
- [x] 사용자 정지 시 기존 로그인이 끊기는지 자동 테스트

## 7. 2차 관리 API (`/api/admin/system`, 화면은 2차)

화면: AD-08, AD-09, AD-10

- [x] `GET /api/admin/system/code-groups` 공통코드 그룹 목록 (AD-08)
- [x] `POST /api/admin/system/code-groups` 공통코드 그룹 등록 (AD-08)
- [x] `GET /api/admin/system/code-groups/{group}/codes` 그룹의 코드 목록 (AD-08)
- [x] `POST /api/admin/system/code-groups/{group}/codes` 코드 등록 (AD-08)
- [x] `PUT /api/admin/system/code-groups/{group}/codes/{code}` 코드 수정·사용 중지 (AD-08)
- [x] `GET /api/admin/system/menus` 메뉴 관리용 전체 조회 (AD-09)
- [x] `POST /api/admin/system/menus` 메뉴 등록 (AD-09)
- [x] `PUT /api/admin/system/menus/{id}` 메뉴 수정 (AD-09)
- [x] `DELETE /api/admin/system/menus/{id}` 메뉴 삭제(하위 메뉴가 있으면 불가) (AD-09)
- [x] `GET /api/admin/system/permissions?role=` 역할별 메뉴 권한 조회 (AD-10)
- [x] `PUT /api/admin/system/permissions?role=` 역할별 메뉴 권한 전체 교체(관리자 AD-10 권한 보호) (AD-10)

## 8. 구현 중 정한 것

체크리스트 작성 때 "검토 필요"였던 항목과 구현하면서 정한 기준이다. 관련 문서(14_API목록, 12_개발기준, 16_시스템구성도)에 함께 반영했다.

| 항목 | 결정 |
|---|---|
| 공통코드 조회 | `GET /api/public/codes?groups=` 를 추가했다. 화면은 상태·학년 라벨을 이 API 로 받는다(프론트 고정값 없음). |
| 메뉴 API 경로 충돌 | 메뉴 트리는 `GET /api/admin/menus`, 2차 관리 API 는 `/api/admin/system/*` 로 나눴다. 2차 메뉴(AD-08~10)는 V3 시드에 숨김(`USE_YN=N`)으로 넣고 관리자 권한만 줬다. `USE_YN` 은 메뉴 트리 노출만 정하고 권한 검사는 `ROLE_MENU_PERMISSION` 으로 한다. |
| 스케줄 필터 선택지 | 별도 API 없이 4장 과목·교과서 API(`/api/admin/subjects?grade=`, `/subjects/{id}/textbooks`)를 쓴다. |
| 학생에게 보이는 버전 | 스케줄 항목은 배정 시점 버전을 기록하고, 학생에게는 챕터의 **현재 제공 버전**(승인·필수 구성 완료, 사용 중지 아님)을 보여준다. 새 버전이 승인되면 그 버전으로 바뀌고, 풀던 중 바뀌면 제출을 409 로 막는다. 결과는 제출 당시 버전으로 보여준다. |
| 공개 챕터(ST-02) | 학생 학년의 게시 스케줄에 공개 시간이 지난 적이 있거나, 학생이 오늘 이전으로 옮겨 온 항목의 챕터. 그 밖의 챕터는 404. |
| 첫 관리자 계정 | 비밀번호를 저장소에 남기지 않도록 시드 대신 기동 시 `ADMIN_INITIAL_*` 환경값으로 한 번 만든다. |
| 파일 저장소 | 파일럿은 로컬 디스크(운영은 Docker 볼륨 `uploads`)에 저장하고 `/api/public/files/**` 로 제공한다. 객체 스토리지는 2차. |
| AI 공급자 | Claude API 공식 Java SDK, 모델 `claude-opus-5-5`(설정 `AI_MODEL`), 구조화 출력(JSON 스키마), 타임아웃 60초·재시도 1회, 안전 분류기 거절 시 서버측 대체 모델(`fallbacks: "default"`). 키가 없으면 작업을 실패로 기록한다. |
| 테스트 | 통합 테스트는 Testcontainers 로 MariaDB·Redis 를 띄워 공유 개발 DB 를 쓰지 않는다(로컬·CI 모두 Docker 필요). |

## 9. 남은 일 (API 밖)

- 화면: 학생·학부모·관리자 화면이 아직 골격뿐이다. 이 API 에 화면을 붙인다(20_개발진행순서 2~10단계의 화면 작업).
- 실제 Claude API 호출 확인: API 키를 넣고 샘플 챕터로 생성해 품질·수정률을 점검한다(9단계 "생성 품질 점검").
- 프론트 린트(ESLint)와 E2E(Playwright) — 11단계.
- 공휴일 확인: 2027-05-03(노동절 대체), 2027-07-19(제헌절 대체)는 인사혁신처 고시로 확인한다.
