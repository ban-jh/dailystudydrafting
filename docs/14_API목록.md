# Daily Study 파일럿 API 목록

공통 규약(응답 래퍼, 오류 코드, 페이지네이션, 인증)은 [12_개발기준.md](12_개발기준.md)를 따른다. 구현 현황은 [개발/API개발체크리스트.md](개발/API개발체크리스트.md)에 있다(2026-12-04 파일럿 API 전체 구현). 화면 ID는 [11_화면컨텐츠.md](11_화면컨텐츠.md), 테이블은 [13_데이터모델.md](13_데이터모델.md) 기준이다. 세부 요청·응답 스키마는 구현하면서 OpenAPI(Swagger)로 관리한다.

## 1. 인증 (`/api/auth`, `/api/admin/auth`)

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| POST | `/api/auth/login` | 학생·학부모 로그인 → 액세스 토큰, 리프레시 쿠키(`ds_refresh`, HttpOnly), 역할. 관리자 계정은 받지 않는다 | AU-01 |
| POST | `/api/auth/refresh` | 토큰 재발급(리프레시 회전) | 공통 |
| POST | `/api/auth/logout` | 리프레시 토큰 폐기 | 공통 |
| GET | `/api/auth/check-email?email=` | 이메일(로그인 아이디) 중복 확인 | AU-02, 03 |
| POST | `/api/auth/signup/student` | 학생 가입 (14세 미만은 `CONSENT_PENDING`, `Idempotency-Key` 선택) | AU-02 |
| POST | `/api/auth/signup/parent` | 학부모 가입 | AU-03 |
| POST | `/api/auth/verification` | 인증번호 발송 (purpose: `RESET_PASSWORD`) | AU-05 |
| POST | `/api/auth/verification/confirm` | 인증번호 확인 → 일회용 확인 토큰 | AU-05 |
| POST | `/api/auth/reset-password` | 확인 토큰 + 새 비밀번호 | AU-05 |
| POST | `/api/admin/auth/login` | 관리자 로그인(관리자 계정만, 감사 로그) | AD-00 |
| GET | `/api/me` | 내 정보(역할, 상태, 이름) | 공통 |
| PUT | `/api/me/password` | 비밀번호 변경(현재 비밀번호 확인) | ST-07, PA-03, 관리자 |
| GET | `/api/user/menus`, `/api/admin/menus` | 역할·권한 반영 메뉴 트리 | 공통 |
| GET | `/api/public/status` | 점검 모드·가입 허용·게시 공지 | 공통 |
| GET | `/api/public/codes?groups=` | 공통코드 표시명(그룹 쉼표 구분, 비우면 전체). 화면 라벨은 이 값을 쓴다 | 공통 |
| GET | `/api/public/files/**` | 업로드 이미지(학습자료·문항 첨부) | 공통 |

## 2. 학생 (`/api/user/student`)

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET | `/today` | 오늘의 학습. `state`(`OK`/`CONSENT_PENDING`/`NO_COURSE`/`EMPTY`), 항목(수강 과목·교과서 필터, 개인 조정, 항목별 완료 여부), 오늘의 학생 일정 안내 | ST-01 |
| GET | `/subjects` | 수강 과목 목록(교과서명 포함) | ST-02 |
| GET | `/subjects/{subjectId}/chapters` | 학생 교과서(또는 공통)의 공개 챕터 목록(자료·문항 수). 공개 = 학생 학년의 게시 스케줄에 공개 시간이 지난 적이 있는 챕터 | ST-02 |
| GET | `/chapters/{chapterId}?item=` | 챕터 학습자료 + 기초 확인 문제(정답 제외). 열 수 없는 챕터는 404 | ST-03 |
| POST | `/chapters/{chapterId}/check-answers` | 기초 확인 문제 채점(정오·설명 반환, 기록 저장) | ST-03 |
| GET | `/chapters/{chapterId}/questions?set=BASIC\|ADVANCED` | 문항 목록(정답·해설 제외), 유형별 문항 수 | ST-04 |
| POST | `/chapters/{chapterId}/attempts` | 세트 답안 제출(body: set, packageId?, answers, scheduleItemId?) → 채점 → attemptId. `Idempotency-Key` 필수. 풀던 중 새 버전이 승인되면 409 | ST-04 |
| GET | `/attempts?from=&to=&subjectId=&page=` | 내 학습 결과 목록 | ST-06 |
| GET | `/attempts/{attemptId}` | 결과 상세(문항별 정오·내 답·정답·해설, 제출 당시 버전) | ST-05 |
| GET / PUT | `/profile` | 학생 정보 조회·수정(학년 변경 시 수강 과목·개인 조정 정리) | ST-07 |
| GET | `/course-options` | 학년의 과목과 과목별 교과서 목록 | ST-07 |
| GET / PUT | `/courses` | 수강 과목·교과서 조회·저장 (body: [{subjectId, textbookId}]) | ST-07 |
| POST | `/link-code` | 보호자 연결 코드 발급/재발급 | ST-07 |
| GET | `/guardians` | 연결·요청 보호자 목록 | ST-07 |
| POST | `/guardians/{linkId}/approve`, `/reject` | 연결 요청 승인·거절 | ST-07 |
| DELETE | `/guardians/{linkId}` | 연결 해제 | ST-07 |
| GET | `/calendar?month=YYYY-MM` | 월간 달력: 배정 학습(조정 반영), 학생 일정, 공휴일 | ST-08 |
| POST / PUT / DELETE | `/events`, `/events/{eventId}` | 방학·학교 휴일·시험 일정 등록·수정·삭제 | ST-08 |
| PUT | `/schedule-items/{itemId}/move` | 개인 학습일 변경 (body: movedDate) | ST-08 |
| DELETE | `/schedule-items/{itemId}/move` | 원래 날짜로 되돌리기 | ST-08 |

## 3. 학부모 (`/api/user/parent`)

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET | `/children` | 연결된 자녀 목록 | PA-01, 03 |
| GET | `/links` | 연결·승인 대기 자녀 목록(동의 필요 여부 포함) | PA-03 |
| GET | `/children/{studentId}/attempts?from=&to=&subjectId=&page=` | 자녀 풀이 목록(날짜·과목·챕터·유형·맞힌 수/전체·점수, 답안 제외) | PA-01 |
| POST | `/links` | 연결 코드 입력 → `PENDING` 연결 | PA-03 |
| DELETE | `/links/{linkId}` | 연결 해제 | PA-03 |
| POST | `/links/{linkId}/consent` | 14세 미만 자녀 가입 동의 | PA-03 |
| GET / PUT | `/profile` | 보호자 이름·연락처 | PA-03 |

## 4. 관리자 — 콘텐츠 (`/api/admin`)

AD-03 콘텐츠 편집 화면은 학습자료·문제·AI 생성·검수 탭으로 아래 API를 함께 쓴다.

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET | `/contents?schoolLevel=&grade=&subjectId=&textbookId=&status=` | 챕터별 콘텐츠 현황(자료·문항 수, AI·검수 상태, 스케줄 가능), 상태 필터로 검수 대기열 | AD-01 |
| GET / POST / PUT | `/subjects?schoolLevel=&grade=&includeInactive=`, `/subjects/{id}` | 과목 CRUD(삭제 대신 비활성화) | AD-02 |
| GET / POST / PUT | `/subjects/{id}/textbooks`, `/textbooks/{id}` | 교과서 CRUD(삭제 대신 비활성화) | AD-02 |
| GET / POST / PUT | `/subjects/{id}/chapters?textbookId=&common=`, `/chapters/{id}`(GET 은 챕터 상세) | 챕터 CRUD(교과서 또는 공통). textbookId=교과서 챕터, common=true=공통 챕터, 둘 다 없으면 과목 전체 | AD-02 |
| PUT | `/subjects/{id}/chapters/order?textbookId=` | 교과서(없으면 공통) 안 챕터 정렬 변경(body: chapterIds 전체) | AD-02 |
| GET | `/chapters/{id}/packages` | 콘텐츠 버전 목록 | AD-03 |
| POST | `/chapters/{id}/packages` | 새 버전(수동 작성 또는 copyFromPackageId 복사). 챕터에 작성·검수 중 버전은 하나만 | AD-03 |
| GET | `/packages/{packageId}` | 콘텐츠 상세(자료·문항·누락 항목) | AD-03 |
| GET | `/packages/{packageId}/preview` | 학생 화면 미리보기(자료 → 기초 확인 → 기본/심화, 정답·해설 포함) | AD-03 |
| POST / PUT / DELETE | `/packages/{packageId}/materials[/{id}]` | 학습자료 편집 (`DRAFT`·`REJECTED`만) | AD-03 학습자료 탭 |
| POST / PUT / DELETE | `/packages/{packageId}/questions[/{id}]` | 문항·선택지 편집 (`DRAFT`·`REJECTED`만) | AD-03 문제 탭 |
| POST | `/files` | 이미지 업로드(multipart: file, ownerType=MATERIAL\|QUESTION, ownerId, altText. 5MB, PNG·JPEG·GIF·WEBP를 파일 내용으로 판별) | AD-03 |
| POST | `/chapters/{id}/ai-jobs` | AI 생성 요청(수량·학습 범위 메모, 일일 한도) | AD-03 AI 생성 탭 |
| POST | `/ai-jobs/{jobId}/retry` | 실패한 작업을 같은 조건으로 다시 요청 | AD-03 AI 생성 탭 |
| GET | `/ai-jobs?status=&chapterId=`, `/ai-jobs/{jobId}` | 생성 작업 상태 | AD-03, AD-01 |
| POST | `/packages/{packageId}/submit` | 검수 요청 (필수 구성 `COMPLETE`일 때만) | AD-03 검수 탭 |
| POST | `/packages/{packageId}/approve` | 승인 → 현재 제공 버전 전환 | AD-03 검수 탭 |
| POST | `/packages/{packageId}/reject` | 반려(사유 필수) | AD-03 검수 탭 |
| POST | `/packages/{packageId}/suspend`, `/resume` | 사용 중지·재개 | AD-03 검수 탭 |
| GET | `/packages/{packageId}/reviews` | 검수 이력 | AD-03 검수 탭 |

## 5. 관리자 — 스케줄

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET | `/schedules?month=&schoolLevel=&grade=` | 월간 편성 현황 + 공휴일 | AD-06 |
| GET | `/schedules/{date}?schoolLevel=&grade=` | 날짜 편성 상세 | AD-06 |
| PUT | `/schedules/{date}` | 편성 저장(항목·순서·공개 시간), `DRAFT` 유지 또는 게시본 수정 | AD-06 |
| POST | `/schedules/{scheduleDayId}/publish` | 게시 | AD-06 |
| POST | `/schedules/{scheduleDayId}/cancel` | 게시 취소 | AD-06 |
| GET | `/schedulable-contents?grade=&subjectId=&textbookId=&keyword=` | 스케줄 가능 콘텐츠만(교과서 표시) | AD-06 |
| GET | `/schedules/{scheduleDayId}/preview?textbookIds=` | 교과서 조합별 학생 화면 미리보기 데이터 | AD-06 |

서버는 저장·게시 시 모든 항목이 스케줄 가능 상태인지 다시 검사하고, 아니면 `409 INVALID_STATE`와 해당 항목을 반환한다.

## 6. 관리자 — 시스템

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET / PUT | `/settings` | 서비스 설정 조회·변경(body: {settings: {KEY: 값}}, 변경 이력·감사 로그 자동 기록) | AD-07 |
| GET | `/settings/history?settingKey=&page=` | 설정 변경 이력 | AD-07 |
| GET / POST / PUT | `/notices?status=`, `/notices/{id}` | 공지 작성·게시(status=PUBLISHED)·종료(ENDED) | AD-07 |
| GET / POST / PUT / DELETE | `/holidays?year=`, `/holidays/{id}` | 공휴일 | AD-11 |
| GET | `/users?keyword=&role=&status=&page=` | 사용자 목록 | AD-12 |
| GET | `/users/{id}` | 사용자 상세(연결 관계·수강 과목 포함, 성적 제외) | AD-12 |
| PUT | `/users/{id}/status` | 활성·정지 | AD-12 |
| PUT | `/users/{id}/role` | 역할 변경 | AD-12 |
| POST | `/users/{id}/password-reset` | 비밀번호 초기화(기존 비밀번호 무효화·로그인 해제) + 비밀번호 찾기 안내 메일 | AD-12 |
| GET | `/audit-logs?actorId=&targetType=&from=&to=` | 감사 로그 조회 | AD-07(이력 탭) |

## 7. 2차 관리 API (`/api/admin/system`, 파일럿은 시드 데이터로 운영)

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
관리자 메뉴 트리 조회(`GET /api/admin/menus`)와 겹치지 않도록 `/api/admin/system` 아래에 둔다. API는 구현되어 있고, 화면(AD-08~10)은 2차에 만든다(메뉴는 V3 시드에 `USE_YN=N`으로 숨김).

| 메서드 | 경로 | 설명 | 화면 |
|---|---|---|---|
| GET / POST | `/code-groups` | 공통코드 그룹 | AD-08 |
| GET / POST / PUT | `/code-groups/{group}/codes`, `/code-groups/{group}/codes/{code}` | 공통코드(코드 값은 바꾸지 않고 표시명·순서·사용 여부만) | AD-08 |
| GET / POST / PUT / DELETE | `/menus`, `/menus/{id}` | 메뉴(하위가 있으면 삭제 불가) | AD-09 |
| GET / PUT | `/permissions?role=` | 역할별 메뉴 권한 전체 교체(관리자의 AD-10 권한은 뺄 수 없음) | AD-10 |

