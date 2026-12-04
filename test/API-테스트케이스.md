# 백엔드 API 인수 테스트 케이스

기준 문서: [API 목록](../docs/14_API목록.md), [개발 기준](../docs/12_개발기준.md), [구현 체크리스트](../docs/개발/API개발체크리스트.md).

## 실행 조건과 판정

통합 테스트는 backend에서 `mvn test`로 실행한다. MockMvc로 실제 Spring 필터와 컨트롤러를 거쳐 요청하고, Testcontainers가 만든 MariaDB와 Redis를 사용한다. 로그인·가입은 고유 이메일, 학생 데이터는 해당 학년·교과서, 자녀 데이터는 승인된 연결을 준비한다. 관리자 변경은 테스트 전용 계정과 레코드에 적용한다. AI 작업은 테스트 대역으로 검증한다.

아래 각 행은 정상 인수 케이스다. 해당 역할로 요청하고, 경로 변수에는 직전 생성·조회한 ID를 넣는다. JSON 성공 응답은 HTTP 2xx 및 success=true와 표의 업무 결과를 함께 확인한다. 변경은 재조회해 확인하고 파일 조회는 원본 바이트와 비교한다. 단순 경로 일치나 단위 테스트 통과로 인수 케이스를 통과 처리하지 않는다.

## 1. 인증·공통 (`/api/auth`, `/api/admin/auth`, `/api/me`, `/api/public`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-001 | `POST /api/auth/login` | 학생·학부모 로그인 → 액세스 토큰, 리프레시 쿠키, 역할 (AU-01) | [login](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L114) · `LoginRequest` |
| API-002 | `POST /api/auth/refresh` | 토큰 재발급(리프레시 회전) (공통) | [refresh](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L124) |
| API-003 | `POST /api/auth/logout` | 리프레시 토큰 폐기 (공통) | [logout](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L133) |
| API-004 | `GET /api/auth/check-email?email=` | 이메일(로그인 아이디) 중복 확인 (AU-02, 03) | [checkEmail](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L141) |
| API-005 | `POST /api/auth/signup/student` | 학생 가입, 만 14세 미만은 `CONSENT_PENDING` (AU-02) | [signupStudent](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L147) · `StudentSignupRequest` |
| API-006 | `POST /api/auth/signup/parent` | 학부모 가입 (AU-03) | [signupParent](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L154) · `ParentSignupRequest` |
| API-007 | `POST /api/auth/verification` | 인증번호 발송(purpose: `RESET_PASSWORD`) (AU-05) | [sendVerification](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L161) · `VerificationRequest` |
| API-008 | `POST /api/auth/verification/confirm` | 인증번호 확인 → 일회용 확인 토큰 (AU-05) | [confirmVerification](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L167) · `VerificationConfirmRequest` |
| API-009 | `POST /api/auth/reset-password` | 확인 토큰 + 새 비밀번호 (AU-05) | [resetPassword](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L172) · `ResetPasswordRequest` |
| API-010 | `POST /api/admin/auth/login` | 관리자 로그인 (AD-00) | [adminLogin](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L119) · `LoginRequest` |
| API-011 | `GET /api/me` | 내 정보(역할, 상태, 이름) (공통) | [me](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L178) |
| API-012 | `PUT /api/me/password` | 비밀번호 변경(현재 비밀번호 확인) (ST-07, PA-03, 관리자) | [changePassword](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L183) · `ChangePasswordRequest` |
| API-013 | `GET /api/user/menus` | 학생·학부모 메뉴 트리(역할·권한 반영) (공통) | [userMenus](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L192) |
| API-014 | `GET /api/admin/menus` | 관리자 메뉴 트리(권한 반영) (공통) | [adminMenus](../backend/src/main/java/com/dailystudy/api/auth/AuthController.java#L198) |
| API-015 | `GET /api/public/status` | 점검 모드·가입 허용·게시 공지 (공통) — 서비스 설정·공지 테이블에서 읽는다 | [status](../backend/src/main/java/com/dailystudy/api/common/web/PublicController.java#L88) |
| API-016 | `GET /api/public/codes?groups=` | 공통코드 표시명 (공통) — 8장 결정으로 추가 | [codes](../backend/src/main/java/com/dailystudy/api/common/web/PublicController.java#L98) |
| API-017 | `GET /api/public/files/**` | 업로드 이미지 제공 (공통) — 파일 저장소 결정으로 추가 | [file](../backend/src/main/java/com/dailystudy/api/common/web/PublicController.java#L109) |

## 2. 학생 (`/api/user/student`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-018 | `GET /api/user/student/today` | 오늘의 학습: `state`(`OK`/`CONSENT_PENDING`/`NO_COURSE`/`EMPTY`), 항목(수강 과목·교과서 필터, 개인 조정, 항목별 완료 여부), 오늘의 학생 일정 안내 (ST-01) | [today](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L72) |
| API-019 | `GET /api/user/student/subjects` | 수강 과목 목록(교과서명 포함) (ST-02) | [subjects](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L78) |
| API-020 | `GET /api/user/student/subjects/{subjectId}/chapters` | 학생 교과서(또는 공통)의 공개 챕터 목록(자료·문항 수) (ST-02) | [chapters](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L84) |
| API-021 | `GET /api/user/student/chapters/{chapterId}` | 챕터 학습자료 + 기초 확인 문제(정답 제외) (ST-03) | [chapter](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L90) |
| API-022 | `POST /api/user/student/chapters/{chapterId}/check-answers` | 기초 확인 문제 채점(정오·설명 반환, 기록 저장) (ST-03) | [checkAnswers](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L97) · `CheckAnswersRequest` |
| API-023 | `GET /api/user/student/chapters/{chapterId}/questions?set=BASIC\|ADVANCED` | 문항 목록(정답·해설 제외), 유형별 문항 수 (ST-04) | [questions](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L104) |
| API-024 | `POST /api/user/student/chapters/{chapterId}/attempts` | 세트 답안 제출(set, answers, scheduleItemId?) → 채점 → attemptId, `Idempotency-Key` (ST-04) | [submit](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L111) · `SubmitRequest` |
| API-025 | `GET /api/user/student/attempts?page=` | 내 학습 결과 목록 (ST-06) | [attempts](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L120) |
| API-026 | `GET /api/user/student/attempts/{attemptId}` | 결과 상세(문항별 정오·내 답·정답·해설, 제출 당시 버전) (ST-05) | [attempt](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L130) |
| API-027 | `GET /api/user/student/profile` | 학생 정보 조회 (ST-07) | [profile](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L139) |
| API-028 | `PUT /api/user/student/profile` | 학생 정보 수정(학년 변경 시 수강 과목·개인 조정 정리) (ST-07) | [updateProfile](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L146) · `ProfileRequest` |
| API-029 | `GET /api/user/student/course-options` | 학년의 과목과 과목별 교과서 목록 (ST-07) | [courseOptions](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L154) |
| API-030 | `GET /api/user/student/courses` | 수강 과목·교과서 조회 (ST-07) | [courses](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L161) |
| API-031 | `PUT /api/user/student/courses` | 수강 과목·교과서 저장(body: [{subjectId, textbookId}]) (ST-07) | [saveCourses](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L169) |
| API-032 | `POST /api/user/student/link-code` | 보호자 연결 코드 발급·재발급(24시간 유효) (ST-07) | [linkCode](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L177) |
| API-033 | `GET /api/user/student/guardians` | 연결·요청 보호자 목록 (ST-07) | [guardians](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L184) |
| API-034 | `POST /api/user/student/guardians/{linkId}/approve` | 연결 요청 승인 (ST-07) | [approve](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L191) |
| API-035 | `POST /api/user/student/guardians/{linkId}/reject` | 연결 요청 거절 (ST-07) | [reject](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L199) |
| API-036 | `DELETE /api/user/student/guardians/{linkId}` | 연결 해제 (ST-07) | [unlink](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L207) |
| API-037 | `GET /api/user/student/calendar?month=YYYY-MM` | 월간 달력: 배정 학습(조정 반영), 학생 일정, 공휴일 (ST-08) | [calendar](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L216) |
| API-038 | `POST /api/user/student/events` | 방학·학교 휴일·시험 일정 등록 (ST-08) | [createEvent](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L223) · `EventRequest` |
| API-039 | `PUT /api/user/student/events/{eventId}` | 일정 수정 (ST-08) | [updateEvent](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L230) · `EventRequest` |
| API-040 | `DELETE /api/user/student/events/{eventId}` | 일정 삭제 (ST-08) | [deleteEvent](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L237) |
| API-041 | `PUT /api/user/student/schedule-items/{itemId}/move` | 개인 학습일 변경(body: movedDate) (ST-08) | [move](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L244) · `MoveRequest` |
| API-042 | `DELETE /api/user/student/schedule-items/{itemId}/move` | 원래 날짜로 되돌리기 (ST-08) | [revert](../backend/src/main/java/com/dailystudy/api/user/student/StudentController.java#L251) |

## 3. 학부모 (`/api/user/parent`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-043 | `GET /api/user/parent/children` | 연결된 자녀 목록 (PA-01, 03) | [children](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L46) |
| API-044 | `GET /api/user/parent/links` | 연결·승인 대기 자녀 목록(동의 필요 여부 포함) (PA-03) — 연결 상태 화면용으로 추가 | [links](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L64) |
| API-045 | `GET /api/user/parent/children/{studentId}/attempts?from=&to=&subjectId=&page=` | 자녀 풀이 목록(날짜·과목·챕터·유형·맞힌 수/전체·점수, 답안 제외) (PA-01) | [childAttempts](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L52) |
| API-046 | `POST /api/user/parent/links` | 연결 코드 입력 → `PENDING` 연결 (PA-03) | [requestLink](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L70) · `LinkRequest` |
| API-047 | `DELETE /api/user/parent/links/{linkId}` | 연결 해제 (PA-03) | [unlink](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L77) |
| API-048 | `POST /api/user/parent/links/{linkId}/consent` | 14세 미만 자녀 가입 동의 → 학생 `ACTIVE` 전환 (PA-03) | [consent](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L83) |
| API-049 | `GET /api/user/parent/profile` | 보호자 이름·연락처 조회 (PA-03) | [profile](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L89) |
| API-050 | `PUT /api/user/parent/profile` | 보호자 이름·연락처 수정 (PA-03) | [updateProfile](../backend/src/main/java/com/dailystudy/api/user/parent/ParentController.java#L95) · `ProfileRequest` |

## 4. 관리자 — 콘텐츠 (`/api/admin`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-051 | `GET /api/admin/contents?schoolLevel=&grade=&subjectId=&textbookId=&status=` | 챕터별 콘텐츠 현황(자료·문항 수, AI·검수 상태, 스케줄 가능), 상태 필터로 검수 대기열 (AD-01) | [contents](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L122) |
| API-052 | `GET /api/admin/subjects` | 과목 목록 (AD-02) | [subjects](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L138) |
| API-053 | `GET /api/admin/subjects/{id}` | 과목 상세 (AD-02) | [subject](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L145) |
| API-054 | `POST /api/admin/subjects` | 과목 등록 (AD-02) | [createSubject](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L151) · `SubjectRequest` |
| API-055 | `PUT /api/admin/subjects/{id}` | 과목 수정·비활성화(삭제 없음) (AD-02) | [updateSubject](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L158) · `SubjectUpdateRequest` |
| API-056 | `GET /api/admin/subjects/{id}/textbooks` | 과목의 교과서 목록 (AD-02) | [textbooks](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L168) |
| API-057 | `POST /api/admin/subjects/{id}/textbooks` | 교과서 등록 (AD-02) | [createTextbook](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L175) · `TextbookRequest` |
| API-058 | `PUT /api/admin/textbooks/{id}` | 교과서 수정·비활성화 (AD-02) | [updateTextbook](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L183) · `TextbookUpdateRequest` |
| API-059 | `GET /api/admin/subjects/{id}/chapters?textbookId=` | 챕터 목록(교과서 또는 공통) (AD-02) | [chapters](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L193) |
| API-060 | `POST /api/admin/subjects/{id}/chapters` | 챕터 등록 (AD-02) | [createChapter](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L200) · `ChapterRequest` |
| API-061 | `PUT /api/admin/chapters/{id}` | 챕터 수정·비활성화 (AD-02) | [updateChapter](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L208) · `ChapterUpdateRequest` |
| API-062 | `PUT /api/admin/subjects/{id}/chapters/order?textbookId=` | 교과서 안 챕터 정렬 변경 (AD-02) | [reorderChapters](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L217) · `ChapterOrderRequest` |
| API-063 | `GET /api/admin/chapters/{id}/packages` | 콘텐츠 버전 목록 (AD-03) | [packages](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L226) |
| API-064 | `POST /api/admin/chapters/{id}/packages` | 새 버전(수동 작성 또는 승인본 복사) (AD-03) | [createPackage](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L232) · `PackageCreateRequest` |
| API-065 | `GET /api/admin/packages/{packageId}` | 콘텐츠 상세(자료·문항·누락 항목) (AD-03) | [packageDetail](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L239) |
| API-066 | `POST /api/admin/packages/{packageId}/materials` | 학습자료 등록(`DRAFT`·`REJECTED`만) (AD-03 학습자료 탭) | [addMaterial](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L253) · `MaterialRequest` |
| API-067 | `PUT /api/admin/packages/{packageId}/materials/{id}` | 학습자료 수정 (AD-03 학습자료 탭) | [updateMaterial](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L261) · `MaterialRequest` |
| API-068 | `DELETE /api/admin/packages/{packageId}/materials/{id}` | 학습자료 삭제 (AD-03 학습자료 탭) | [deleteMaterial](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L269) |
| API-069 | `POST /api/admin/packages/{packageId}/questions` | 문항·선택지 등록(`DRAFT`·`REJECTED`만) (AD-03 문제 탭) | [addQuestion](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L279) · `QuestionRequest` |
| API-070 | `PUT /api/admin/packages/{packageId}/questions/{id}` | 문항·선택지 수정 (AD-03 문제 탭) | [updateQuestion](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L286) · `QuestionRequest` |
| API-071 | `DELETE /api/admin/packages/{packageId}/questions/{id}` | 문항 삭제 (AD-03 문제 탭) | [deleteQuestion](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L293) |
| API-072 | `POST /api/admin/files` | 이미지 업로드(5MB, 이미지 MIME만) (AD-03) | [upload](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L304) |
| API-073 | `POST /api/admin/packages/{packageId}/submit` | 검수 요청(필수 구성 `COMPLETE`일 때만) (AD-03 검수 탭) | [submit](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L335) · `ReviewRequest` |
| API-074 | `POST /api/admin/packages/{packageId}/approve` | 승인 → 현재 제공 버전 전환 (AD-03 검수 탭) | [approve](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L342) · `ReviewRequest` |
| API-075 | `POST /api/admin/packages/{packageId}/reject` | 반려(사유 필수) (AD-03 검수 탭) | [reject](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L349) · `ReviewRequest` |
| API-076 | `POST /api/admin/packages/{packageId}/suspend` | 사용 중지 (AD-03 검수 탭) | [suspend](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L356) · `ReviewRequest` |
| API-077 | `POST /api/admin/packages/{packageId}/resume` | 사용 재개 (AD-03 검수 탭) | [resume](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L363) · `ReviewRequest` |
| API-078 | `GET /api/admin/packages/{packageId}/reviews` | 검수 이력 (AD-03 검수 탭) | [reviewHistory](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L370) |
| API-079 | `GET /api/admin/packages/{packageId}/preview` | 학생 화면 미리보기 데이터(승인 전 콘텐츠를 학생 화면 형태로) (AD-03) | [preview](../backend/src/main/java/com/dailystudy/api/admin/content/ContentController.java#L245) |
| API-080 | `POST /api/admin/chapters/{id}/ai-jobs` | AI 생성 요청 → 작업 큐 등록 (AD-03 AI 생성 탭) | [request](../backend/src/main/java/com/dailystudy/api/admin/content/ai/AiJobController.java#L44) · `AiJobRequest` |
| API-081 | `GET /api/admin/ai-jobs?status=` | 생성 작업 목록 (AD-01, AD-03) | [list](../backend/src/main/java/com/dailystudy/api/admin/content/ai/AiJobController.java#L53) |
| API-082 | `GET /api/admin/ai-jobs/{jobId}` | 생성 작업 상태 (AD-03) | [detail](../backend/src/main/java/com/dailystudy/api/admin/content/ai/AiJobController.java#L61) |
| API-083 | `POST /api/admin/ai-jobs/{jobId}/retry` | AI 생성 재시도(실패 작업을 같은 조건으로 새 작업으로) (AD-03) | [retry](../backend/src/main/java/com/dailystudy/api/admin/content/ai/AiJobController.java#L67) |

## 5. 관리자 — 스케줄 (`/api/admin`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-084 | `GET /api/admin/schedules?month=&schoolLevel=&grade=` | 월간 편성 현황 + 공휴일 (AD-06) | [month](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L55) |
| API-085 | `GET /api/admin/schedules/{date}?schoolLevel=&grade=` | 날짜 편성 상세 (AD-06) | [day](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L62) |
| API-086 | `PUT /api/admin/schedules/{date}` | 편성 저장(항목·순서·공개 시간), `DRAFT` 유지 또는 게시본 수정, 스케줄 가능 재검사 (AD-06) | [save](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L69) · `SaveRequest` |
| API-087 | `POST /api/admin/schedules/{scheduleDayId}/publish` | 게시(스케줄 가능 재검사, 실패 시 `409`와 해당 항목) (AD-06) | [publish](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L78) |
| API-088 | `POST /api/admin/schedules/{scheduleDayId}/cancel` | 게시 취소 (AD-06) | [cancel](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L84) |
| API-089 | `GET /api/admin/schedulable-contents?grade=&subjectId=&textbookId=&keyword=` | 스케줄 가능 콘텐츠만(교과서 표시) (AD-06) | [schedulable](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L90) |
| API-090 | `GET /api/admin/schedules/{scheduleDayId}/preview?textbookIds=` | 교과서 조합별 학생 화면 미리보기 데이터 (AD-06) | [preview](../backend/src/main/java/com/dailystudy/api/admin/schedule/ScheduleController.java#L99) |

## 6. 관리자 — 시스템 (`/api/admin`)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-091 | `GET /api/admin/holidays?year=` | 연도별 공휴일 목록 (AD-11) | [holidays](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L154) |
| API-092 | `POST /api/admin/holidays` | 공휴일·임시 휴무일 등록 (AD-11) | [createHoliday](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L160) · `HolidayRequest` |
| API-093 | `PUT /api/admin/holidays/{id}` | 공휴일 수정(적용 여부 포함) (AD-11) | [updateHoliday](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L166) · `HolidayUpdateRequest` |
| API-094 | `DELETE /api/admin/holidays/{id}` | 공휴일 삭제 (AD-11) | [deleteHoliday](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L174) |
| API-095 | `GET /api/admin/settings` | 서비스 설정 조회 (AD-07) | [settings](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L83) |
| API-096 | `PUT /api/admin/settings` | 서비스 설정 변경(변경 이력 자동 기록) (AD-07) | [updateSettings](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L91) · `SettingsRequest` |
| API-097 | `GET /api/admin/settings/history` | 설정 변경 이력 (AD-07) | [settingHistory](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L98) |
| API-098 | `GET /api/admin/notices` | 공지 목록 (AD-07) | [notices](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L109) |
| API-099 | `GET /api/admin/notices/{id}` | 공지 상세 (AD-07) | [notice](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L117) |
| API-100 | `POST /api/admin/notices` | 공지 작성 (AD-07) | [createNotice](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L123) · `NoticeRequest` |
| API-101 | `PUT /api/admin/notices/{id}` | 공지 수정·게시·종료 (AD-07) | [updateNotice](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L130) · `NoticeUpdateRequest` |
| API-102 | `GET /api/admin/audit-logs?actorId=&targetType=&from=&to=` | 감사 로그 조회 (AD-07 이력 탭) | [auditLogs](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L140) |
| API-103 | `GET /api/admin/users?keyword=&role=&status=&page=` | 사용자 목록 (AD-12) | [users](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L183) |
| API-104 | `GET /api/admin/users/{id}` | 사용자 상세(연결 관계·수강 과목 포함, 성적 제외) (AD-12) | [user](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L193) |
| API-105 | `PUT /api/admin/users/{id}/status` | 활성·정지(정지 시 리프레시 토큰 폐기) (AD-12) | [changeStatus](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L199) · `StatusRequest` |
| API-106 | `PUT /api/admin/users/{id}/role` | 역할 변경 (AD-12) | [changeRole](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L206) · `RoleRequest` |
| API-107 | `POST /api/admin/users/{id}/password-reset` | 비밀번호 초기화 메일 발송 (AD-12) | [resetPassword](../backend/src/main/java/com/dailystudy/api/admin/system/SystemController.java#L213) |

## 7. 2차 관리 API (`/api/admin/system`, 화면은 2차)

| ID | 요청 | 확인할 업무 결과 | 요청 정의·본문 타입 |
|---|---|---|---|
| API-108 | `GET /api/admin/system/code-groups` | 공통코드 그룹 목록 (AD-08) | [groups](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L62) |
| API-109 | `POST /api/admin/system/code-groups` | 공통코드 그룹 등록 (AD-08) | [createGroup](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L68) · `GroupRequest` |
| API-110 | `GET /api/admin/system/code-groups/{group}/codes` | 그룹의 코드 목록 (AD-08) | [codes](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L75) |
| API-111 | `POST /api/admin/system/code-groups/{group}/codes` | 코드 등록 (AD-08) | [createCode](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L81) · `CodeRequest` |
| API-112 | `PUT /api/admin/system/code-groups/{group}/codes/{code}` | 코드 수정·사용 중지 (AD-08) | [updateCode](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L88) · `CodeUpdateRequest` |
| API-113 | `GET /api/admin/system/menus` | 메뉴 관리용 전체 조회 (AD-09) | [menus](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L97) |
| API-114 | `POST /api/admin/system/menus` | 메뉴 등록 (AD-09) | [createMenu](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L103) · `MenuRequest` |
| API-115 | `PUT /api/admin/system/menus/{id}` | 메뉴 수정 (AD-09) | [updateMenu](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L111) · `MenuUpdateRequest` |
| API-116 | `DELETE /api/admin/system/menus/{id}` | 메뉴 삭제(하위 메뉴가 있으면 불가) (AD-09) | [deleteMenu](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L119) |
| API-117 | `GET /api/admin/system/permissions?role=` | 역할별 메뉴 권한 조회 (AD-10) | [permissions](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L128) |
| API-118 | `PUT /api/admin/system/permissions?role=` | 역할별 메뉴 권한 전체 교체(관리자 AD-10 권한 보호) (AD-10) | [replacePermissions](../backend/src/main/java/com/dailystudy/api/admin/system/MasterDataController.java#L135) |

## 주요 업무 흐름과 입력값

| 흐름 | 준비 및 요청 순서 | 판정 기준 |
|---|---|---|
| 가입·로그인 | 13세와 15세 학생을 각각 고유 이메일로 가입시킨다. 활성 학생으로 로그인하고 발급받은 쿠키로 재발급한 뒤 로그아웃한다. | 학생 상태가 각각 CONSENT_PENDING, ACTIVE다. 재발급 후 이전 쿠키로 재발급할 수 없고 로그아웃 후 새 쿠키도 사용할 수 없다. |
| 콘텐츠 검수·게시 | 관리자 계정으로 과목, 교과서, 챕터, 초안 버전을 만들고 필수 자료·문항을 채운다. 검수를 요청해 승인한 뒤 같은 학년의 날짜에 편성하고 게시한다. | 누락 시 제출이 거부된다. 승인·게시된 챕터만 해당 교과서 학생의 오늘 학습에 나타나며 게시 취소 후 사라진다. |
| 풀이·재제출 | 기본 5문항 중 3개 정답으로 제출하고 같은 Idempotency-Key로 다시 제출한다. 다른 학생으로 결과 상세를 조회한다. | 60점, correctCount=3. 재요청 시 attemptId가 같고 duplicated=true다. 타 학생의 조회는 404다. |
| 보호자 연결·동의 | 학생의 8자리 연결 코드를 보호자가 입력한다. 승인 전후에 자녀 성적을 조회하고 14세 미만 학생에게 가입 동의를 처리한다. | 승인 전 성적 조회는 404다. 승인 후 집계 점수를 볼 수 있으며 개별 답안은 응답에서 제외된다. 동의 후 학생 상태는 ACTIVE다. |
| 시스템 설정 | 관리자 계정으로 점검 모드를 켜고 학생·학부모·관리자 요청을 보낸다. 설정 이력과 감사 로그를 조회하고 원래 값으로 복원한다. | 학생·학부모 업무 요청은 503 MAINTENANCE, 관리자는 접근 가능하다. 변경 이력에 수정 내용이 남는다. |
| AI 생성·재시도 | 테스트 공급자의 정상 응답과 오류 응답으로 각각 작업을 만든다. 실패 작업에 재시도를 요청한다. | 성공 결과는 DRAFT로 저장된다. 실패 시 오류가 기록되고 기존 승인 버전이 유지된다. 재시도는 새 작업으로 생성된다. |

## 상세 실행 시나리오

기존 자동 테스트의 준비 데이터, 요청 본문, 검증식은 아래 클래스 링크에서 확인할 수 있다. 하나의 시나리오가 여러 API를 호출하며, 단위 테스트에는 HTTP 요청이 없다.

### [AiJobIntegrationTest](../backend/src/test/java/com/dailystudy/api/admin/content/ai/AiJobIntegrationTest.java)

- 생성 결과는 DRAFT 로 저장되고 검수를 거쳐야 편성된다
- 실패하면 오류를 기록하고 기존 승인 콘텐츠는 그대로 재시도할 수 있다
- 요청과 다른 출력은 실패로 처리한다
- 작성 중 버전이 있으면 요청할 수 없고 수량 한도를 넘으면 거부
- 출력 검증 규칙
- API 키가 없으면 호출하지 않고 실패 메시지를 준다

### [ContentIntegrationTest](../backend/src/test/java/com/dailystudy/api/admin/content/ContentIntegrationTest.java)

- 과목 교과서 챕터 등록 수정 비활성화 정렬
- 필수 구성이 채워지면 COMPLETE 누락이면 항목을 표시한다
- 문항 입력 검증
- 검수 상태 전이와 승인본 보호
- 학습 정보 목록 상태 필터
- 이미지 업로드와 미리보기
- 관리자가 아니면 콘텐츠 API를 쓸 수 없다

### [ContentRulesTest](../backend/src/test/java/com/dailystudy/api/admin/content/ContentRulesTest.java)

- 기준을 모두 채우면 COMPLETE
- 정답 없음 선택지 중복 출처 없음을 찾는다
- 허용된 상태 전이
- 규칙을 벗어난 전이는 INVALID STATE

### [ScheduleIntegrationTest](../backend/src/test/java/com/dailystudy/api/admin/schedule/ScheduleIntegrationTest.java)

- 미승인 콘텐츠는 편성할 수 없고 승인 콘텐츠만 게시된다
- 한 날짜에 교과서가 다른 챕터를 함께 편성하고 교과서별로 미리본다
- 빈 날은 게시할 수 없고 공휴일이 달력에 표시된다

### [MasterDataIntegrationTest](../backend/src/test/java/com/dailystudy/api/admin/system/MasterDataIntegrationTest.java)

- 공통코드 그룹과 코드 등록 수정
- 메뉴 추가 수정 삭제와 메뉴 트리 반영
- 역할 권한을 바꾸면 바로 적용되고 관리자 권한 관리는 지킨다

### [SystemIntegrationTest](../backend/src/test/java/com/dailystudy/api/admin/system/SystemIntegrationTest.java)

- 점검 모드를 켜면 학생 학부모는 503 관리자는 그대로
- 설정값 검증과 필수 구성 기준 변경 시 누락 재계산
- 공지 작성 게시 종료
- 공휴일 등록 수정 삭제
- 사용자 정지 시 기존 로그인이 끊기고 역할 변경과 비밀번호 초기화

### [AuthIntegrationTest](../backend/src/test/java/com/dailystudy/api/auth/AuthIntegrationTest.java)

- 학생 가입 14세 미만은 동의 대기 이상은 활성
- 가입 입력값 검증
- 같은 Idempotency Key 가입은 한 번만 처리한다
- 로그인 재발급 회전 로그아웃
- 로그인 5회 실패하면 잠긴다
- 학생 로그인과 관리자 로그인은 서로의 계정을 받지 않는다
- 내 정보와 비밀번호 변경
- 비밀번호 찾기 인증번호 확인 후 재설정
- 역할별 메뉴 트리와 다른 역할 경로 차단
- 정지된 계정은 토큰이 있어도 막힌다
- 토큰 없이 보호 API를 부르면 401
- 공개 상태와 공통코드

### [LogMaskingTest](../backend/src/test/java/com/dailystudy/api/common/logging/LogMaskingTest.java)

- 이메일은 앞 두 글자만 남긴다
- 휴대전화 가운데를 가린다
- 비밀번호와 토큰 키의 값을 가린다
- 비슷한 이름의 다른 키는 가리지 않는다
- Bearer 토큰과 JWT를 가린다
- 관계없는 숫자와 문장은 그대로 둔다

### [ApiPermissionCoverageTest](../backend/src/test/java/com/dailystudy/api/common/permission/ApiPermissionCoverageTest.java)

- 보호 API는 모두 메뉴 권한이 지정되어 있다

### [PageQueryTest](../backend/src/test/java/com/dailystudy/api/common/response/PageQueryTest.java)

- 기본값과 최대값을 적용한다
- 전체 페이지 수를 계산한다

### [ErrorResponseFormatTest](../backend/src/test/java/com/dailystudy/api/common/web/ErrorResponseFormatTest.java)

- 업무 예외는 오류 코드와 상태로 바뀐다

### [ParentIntegrationTest](../backend/src/test/java/com/dailystudy/api/user/parent/ParentIntegrationTest.java)

- 연결 코드 입력 승인 후에만 자녀 결과를 본다 답안은 없다
- 십사세 미만 자녀는 연결된 보호자가 동의하면 활성이 된다
- 보호자는 최대 2명 재발급하면 이전 코드는 무효 만료된 코드는 거부
- 학생은 연결 요청을 거절하고 해제할 수 있다
- 보호자 정보 조회 수정

### [StudentIntegrationTest](../backend/src/test/java/com/dailystudy/api/user/student/StudentIntegrationTest.java)

- 수강 과목 교과서에 맞는 오늘의 학습만 보이고 풀이까지 이어진다
- 사용 중지와 게시 취소는 학생 화면에서 바로 사라진다
- 풀던 중 새 버전이 승인되면 제출을 막는다
- 과목 챕터 선택은 공개된 챕터만
- 동의 대기 학생은 학습 API를 쓸 수 없고 학생 정보는 쓸 수 있다
- 학년을 바꾸면 수강 과목과 다른 학년 조정이 정리된다
- 학습일을 옮기면 원래 날짜에서 빠지고 옮긴 날짜에 나온다
- 학생 일정 등록 수정 삭제와 오늘 안내

### [StudyRulesTest](../backend/src/test/java/com/dailystudy/api/user/student/StudyRulesTest.java)

- 점수는 맞힌 수 나누기 전체 곱하기 100 반올림
- 객관식은 정답 선택지일 때만 맞다
- 단답형은 공백과 대소문자를 무시한다 미응답은 오답
- 옮길 수 있는 항목은 오늘 이후 또는 지난 7일 안의 미완료
- 연결 코드는 8자리 혼동 문자 제외

### 공개 파일 조회 추가 검증

| ID | 준비 및 요청 | 예상 결과 |
|---|---|---|
| FILE-01 | 임시 저장소에 PNG를 저장하고 발급된 URL로 GET | 200, image/png, 원본 바이트 일치 |
| FILE-02 | 임시 저장소에 존재하지 않는 파일 URL로 GET | 404, success=false, error=NOT_FOUND |
