# 15_ERD — DAILY STUDY 파일럿 논리·물리 ERD

논리 모델(엔터티·관계)을 기준으로 물리 정보(테이블·컬럼명, 타입, 키, NULL, 기본값, 인덱스)를 함께 적은 ERD다. 기준 문서는 [13_데이터모델.md](../13_데이터모델.md)이고, 이 문서와 `ERD.html`, `DDL.sql`은 `gen_erd.py`가 같은 정의에서 생성한다.

## 0. 표기 규칙

| 항목 | 규칙 |
|---|---|
| 엔터티 | `논리명 (물리 테이블명)` 예: 사용자 (USER) |
| 속성 | `타입 물리 컬럼명 키 "논리명"`. NULL 허용 컬럼은 논리명 뒤에 `· NULL` |
| 키 | PK 기본키, FK 외래키, UK 유일키(복합 UK는 구성 컬럼마다 표시) |
| 관계선 | 실선 = FK가 있는 관계, 점선 = FK 없는 논리 관계(ATTACHMENT 다형 참조) |
| 카디널리티 | `\|\|` 정확히 1, `\|o` 0 또는 1, `o{` 0 이상 |
| 영문 | 테이블·컬럼·타입·코드값은 모두 대문자. DB 설정 `LOWER_CASE_TABLE_NAMES`와 맞춰 대문자 이름 그대로 생성한다 |
| 공통 컬럼 | 모든 테이블에 `CREATED_AT`, `UPDATED_AT`(DATETIME), `CREATED_BY`, `UPDATED_BY`(BIGINT NULL)가 있다. 그림·정의서에서는 생략하고 DDL에만 넣는다. AUDIT_LOG는 `CREATED_AT`만 둔다 |
| 저장소 | MARIADB 11, INNODB, UTF8MB4. 인증번호·로그인 실패 횟수·리프레시 토큰은 REDIS(TTL)라 ERD에 없다 |

## 1. 전체 개요 (논리)

엔터티 30개. 관리자 참조 관계(승인자·처리자·요청자·게시자·변경자·행위자 → USER)는 선이 많아 개요에서 빼고 영역별 상세에만 그린다.

```mermaid
erDiagram
    USER["사용자 (USER)"]
    STUDENT_PROFILE["학생 프로필 (STUDENT_PROFILE)"]
    STUDENT_COURSE["수강 과목 (STUDENT_COURSE)"]
    GUARDIAN_LINK["보호자 연결 (GUARDIAN_LINK)"]
    LINK_CODE["연결 코드 (LINK_CODE)"]
    MENU["메뉴 (MENU)"]
    ROLE_MENU_PERMISSION["역할별 메뉴 권한 (ROLE_MENU_PERMISSION)"]
    COMMON_CODE_GROUP["공통코드 그룹 (COMMON_CODE_GROUP)"]
    COMMON_CODE["공통코드 (COMMON_CODE)"]
    SUBJECT["과목 (SUBJECT)"]
    TEXTBOOK["교과서 (TEXTBOOK)"]
    CHAPTER["챕터 (CHAPTER)"]
    CONTENT_PACKAGE["콘텐츠 묶음 (CONTENT_PACKAGE)"]
    MATERIAL["학습자료 (MATERIAL)"]
    QUESTION["문항 (QUESTION)"]
    QUESTION_CHOICE["선택지 (QUESTION_CHOICE)"]
    ATTACHMENT["첨부파일 (ATTACHMENT)"]
    CONTENT_REVIEW["검수 이력 (CONTENT_REVIEW)"]
    AI_GENERATION_JOB["AI 생성 작업 (AI_GENERATION_JOB)"]
    SCHEDULE_DAY["일일 스케줄 (SCHEDULE_DAY)"]
    SCHEDULE_ITEM["스케줄 항목 (SCHEDULE_ITEM)"]
    HOLIDAY["공휴일 (HOLIDAY)"]
    STUDENT_EVENT["학생 일정 (STUDENT_EVENT)"]
    SCHEDULE_OVERRIDE["개인 학습일 조정 (SCHEDULE_OVERRIDE)"]
    QUIZ_ATTEMPT["풀이 (QUIZ_ATTEMPT)"]
    ATTEMPT_ANSWER["문항 응답 (ATTEMPT_ANSWER)"]
    SERVICE_SETTING["서비스 설정 (SERVICE_SETTING)"]
    SETTING_HISTORY["설정 변경 이력 (SETTING_HISTORY)"]
    NOTICE["공지 (NOTICE)"]
    AUDIT_LOG["감사 로그 (AUDIT_LOG)"]
    USER ||--o| STUDENT_PROFILE : "프로필"
    USER ||--o{ STUDENT_COURSE : "수강"
    SUBJECT ||--o{ STUDENT_COURSE : "수강 과목"
    TEXTBOOK |o--o{ STUDENT_COURSE : "선택 교과서"
    USER ||--o{ GUARDIAN_LINK : "학생"
    USER ||--o{ GUARDIAN_LINK : "학부모"
    USER ||--o| LINK_CODE : "연결 코드 발급"
    MENU |o--o{ MENU : "상위 메뉴"
    MENU ||--o{ ROLE_MENU_PERMISSION : "권한"
    COMMON_CODE_GROUP ||--o{ COMMON_CODE : "코드"
    SUBJECT ||--o{ TEXTBOOK : "교과서"
    SUBJECT ||--o{ CHAPTER : "챕터"
    TEXTBOOK |o--o{ CHAPTER : "단원"
    CHAPTER ||--o{ CONTENT_PACKAGE : "버전"
    CONTENT_PACKAGE ||--o{ MATERIAL : "학습자료"
    CONTENT_PACKAGE ||--o{ QUESTION : "문항"
    QUESTION ||--o{ QUESTION_CHOICE : "선택지"
    MATERIAL ||..o{ ATTACHMENT : "이미지"
    QUESTION ||..o{ ATTACHMENT : "이미지"
    CONTENT_PACKAGE ||--o{ CONTENT_REVIEW : "검수 이력"
    CHAPTER ||--o{ AI_GENERATION_JOB : "AI 생성"
    CONTENT_PACKAGE |o--o{ AI_GENERATION_JOB : "생성 결과"
    SCHEDULE_DAY ||--o{ SCHEDULE_ITEM : "항목"
    CHAPTER ||--o{ SCHEDULE_ITEM : "배정 챕터"
    CONTENT_PACKAGE ||--o{ SCHEDULE_ITEM : "배정 버전"
    USER ||--o{ STUDENT_EVENT : "학생 일정"
    USER ||--o{ SCHEDULE_OVERRIDE : "학습일 조정"
    SCHEDULE_ITEM ||--o{ SCHEDULE_OVERRIDE : "조정 대상"
    USER ||--o{ QUIZ_ATTEMPT : "제출"
    CHAPTER ||--o{ QUIZ_ATTEMPT : "풀이 챕터"
    CONTENT_PACKAGE ||--o{ QUIZ_ATTEMPT : "제출 당시 버전"
    SCHEDULE_ITEM |o--o{ QUIZ_ATTEMPT : "완료 판정"
    QUIZ_ATTEMPT |o--o{ ATTEMPT_ANSWER : "응답"
    QUESTION ||--o{ ATTEMPT_ANSWER : "응답 문항"
    QUESTION_CHOICE |o--o{ ATTEMPT_ANSWER : "선택"
    USER ||--o{ ATTEMPT_ANSWER : "응답자"
    SERVICE_SETTING ||--o{ SETTING_HISTORY : "변경 이력"
```

## 2. 계정·권한 (ACCOUNT)

엔터티: 사용자(USER), 학생 프로필(STUDENT_PROFILE), 수강 과목(STUDENT_COURSE), 보호자 연결(GUARDIAN_LINK), 연결 코드(LINK_CODE), 메뉴(MENU), 역할별 메뉴 권한(ROLE_MENU_PERMISSION), 공통코드 그룹(COMMON_CODE_GROUP), 공통코드(COMMON_CODE). 다른 영역 엔터티는 PK만 표시한다.

```mermaid
erDiagram
    USER["사용자 (USER)"] {
        BIGINT USER_ID PK "사용자 ID"
        VARCHAR(100) LOGIN_ID UK "로그인 아이디"
        VARCHAR(255) EMAIL UK "이메일"
        VARCHAR(100) PASSWORD_HASH "비밀번호 해시"
        VARCHAR(50) NAME "이름"
        VARCHAR(20) PHONE "연락처 · NULL"
        VARCHAR(20) ROLE "역할"
        VARCHAR(20) STATUS "계정 상태"
        DATETIME TERMS_AGREED_AT "약관 동의 일시"
        DATETIME LAST_LOGIN_AT "최종 로그인 일시 · NULL"
        DATETIME WITHDRAWN_AT "탈퇴 일시 · NULL"
    }
    STUDENT_PROFILE["학생 프로필 (STUDENT_PROFILE)"] {
        BIGINT USER_ID PK, FK "사용자 ID"
        DATE BIRTH_DATE "생년월일"
        VARCHAR(100) SCHOOL_NAME "학교명"
        VARCHAR(20) SCHOOL_LEVEL "학교급"
        VARCHAR(20) GRADE "학년"
    }
    STUDENT_COURSE["수강 과목 (STUDENT_COURSE)"] {
        BIGINT STUDENT_ID PK, FK "학생 ID"
        BIGINT SUBJECT_ID PK, FK "과목 ID"
        BIGINT TEXTBOOK_ID FK "교과서 ID · NULL"
    }
    GUARDIAN_LINK["보호자 연결 (GUARDIAN_LINK)"] {
        BIGINT LINK_ID PK "연결 ID"
        BIGINT STUDENT_ID FK, UK "학생 ID"
        BIGINT PARENT_ID FK, UK "학부모 ID"
        VARCHAR(20) STATUS "연결 상태"
        DATETIME CONSENT_GIVEN_AT "보호자 동의 일시 · NULL"
        DATETIME LINKED_AT "연결 일시 · NULL"
        DATETIME UNLINKED_AT "해제 일시 · NULL"
    }
    LINK_CODE["연결 코드 (LINK_CODE)"] {
        BIGINT STUDENT_ID PK, FK "학생 ID"
        CHAR(8) CODE UK "연결 코드"
        DATETIME EXPIRES_AT "만료 일시"
    }
    MENU["메뉴 (MENU)"] {
        BIGINT MENU_ID PK "메뉴 ID"
        VARCHAR(20) MENU_CODE UK "메뉴 코드"
        BIGINT PARENT_ID FK "상위 메뉴 ID · NULL"
        VARCHAR(10) AREA "영역"
        VARCHAR(50) NAME "메뉴명"
        VARCHAR(200) PATH "경로"
        INT SORT_ORDER "정렬 순서"
        CHAR(1) USE_YN "사용 여부"
    }
    ROLE_MENU_PERMISSION["역할별 메뉴 권한 (ROLE_MENU_PERMISSION)"] {
        VARCHAR(20) ROLE PK "역할"
        BIGINT MENU_ID PK, FK "메뉴 ID"
        TINYINT(1) CAN_ACCESS "접근 권한"
        TINYINT(1) CAN_READ "조회 권한"
        TINYINT(1) CAN_CREATE "등록 권한"
        TINYINT(1) CAN_UPDATE "수정 권한"
        TINYINT(1) CAN_DELETE "삭제 권한"
    }
    COMMON_CODE_GROUP["공통코드 그룹 (COMMON_CODE_GROUP)"] {
        VARCHAR(50) GROUP_CODE PK "그룹 코드"
        VARCHAR(100) GROUP_NAME "그룹명"
        CHAR(1) USE_YN "사용 여부"
    }
    COMMON_CODE["공통코드 (COMMON_CODE)"] {
        VARCHAR(50) GROUP_CODE PK, FK "그룹 코드"
        VARCHAR(50) CODE PK "코드"
        VARCHAR(100) DISPLAY_NAME "표시명"
        INT SORT_ORDER "정렬 순서"
        CHAR(1) USE_YN "사용 여부"
    }
    SUBJECT["과목 (SUBJECT)"] {
        BIGINT SUBJECT_ID PK "과목 ID"
    }
    TEXTBOOK["교과서 (TEXTBOOK)"] {
        BIGINT TEXTBOOK_ID PK "교과서 ID"
    }
    STUDENT_EVENT["학생 일정 (STUDENT_EVENT)"] {
        BIGINT EVENT_ID PK "일정 ID"
    }
    SCHEDULE_OVERRIDE["개인 학습일 조정 (SCHEDULE_OVERRIDE)"] {
        BIGINT OVERRIDE_ID PK "조정 ID"
    }
    QUIZ_ATTEMPT["풀이 (QUIZ_ATTEMPT)"] {
        BIGINT ATTEMPT_ID PK "풀이 ID"
    }
    ATTEMPT_ANSWER["문항 응답 (ATTEMPT_ANSWER)"] {
        BIGINT ANSWER_ID PK "응답 ID"
    }
    CONTENT_PACKAGE["콘텐츠 묶음 (CONTENT_PACKAGE)"] {
        BIGINT PACKAGE_ID PK "콘텐츠 묶음 ID"
    }
    CONTENT_REVIEW["검수 이력 (CONTENT_REVIEW)"] {
        BIGINT REVIEW_ID PK "검수 이력 ID"
    }
    AI_GENERATION_JOB["AI 생성 작업 (AI_GENERATION_JOB)"] {
        BIGINT JOB_ID PK "작업 ID"
    }
    SCHEDULE_DAY["일일 스케줄 (SCHEDULE_DAY)"] {
        BIGINT SCHEDULE_DAY_ID PK "일일 스케줄 ID"
    }
    SETTING_HISTORY["설정 변경 이력 (SETTING_HISTORY)"] {
        BIGINT HISTORY_ID PK "이력 ID"
    }
    AUDIT_LOG["감사 로그 (AUDIT_LOG)"] {
        BIGINT LOG_ID PK "로그 ID"
    }
    USER ||--o| STUDENT_PROFILE : "프로필"
    USER ||--o{ STUDENT_COURSE : "수강"
    SUBJECT ||--o{ STUDENT_COURSE : "수강 과목"
    TEXTBOOK |o--o{ STUDENT_COURSE : "선택 교과서"
    USER ||--o{ GUARDIAN_LINK : "학생"
    USER ||--o{ GUARDIAN_LINK : "학부모"
    USER ||--o| LINK_CODE : "연결 코드 발급"
    MENU |o--o{ MENU : "상위 메뉴"
    MENU ||--o{ ROLE_MENU_PERMISSION : "권한"
    COMMON_CODE_GROUP ||--o{ COMMON_CODE : "코드"
    USER ||--o{ STUDENT_EVENT : "학생 일정"
    USER ||--o{ SCHEDULE_OVERRIDE : "학습일 조정"
    USER ||--o{ QUIZ_ATTEMPT : "제출"
    USER ||--o{ ATTEMPT_ANSWER : "응답자"
    USER |o--o{ CONTENT_PACKAGE : "승인자"
    USER ||--o{ CONTENT_REVIEW : "처리자"
    USER ||--o{ AI_GENERATION_JOB : "요청자"
    USER |o--o{ SCHEDULE_DAY : "게시자"
    USER ||--o{ SETTING_HISTORY : "변경자"
    USER ||--o{ AUDIT_LOG : "행위자"
```

### 사용자 — `USER`

학생·학부모·관리자 계정. 로그인 아이디는 이메일

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 사용자 ID | `USER_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 로그인 아이디 | `LOGIN_ID` | VARCHAR(100) | UK | N |  | 이메일과 같은 값 |
| 이메일 | `EMAIL` | VARCHAR(255) | UK | N |  | 인증·비밀번호 재설정 |
| 비밀번호 해시 | `PASSWORD_HASH` | VARCHAR(100) |  | N |  | BCRYPT |
| 이름 | `NAME` | VARCHAR(50) |  | N |  |  |
| 연락처 | `PHONE` | VARCHAR(20) |  | Y |  | 학부모 필수 |
| 역할 | `ROLE` | VARCHAR(20) |  | N |  | STUDENT / PARENT / ADMIN |
| 계정 상태 | `STATUS` | VARCHAR(20) |  | N | 'ACTIVE' | ACTIVE / CONSENT_PENDING / SUSPENDED / WITHDRAWN |
| 약관 동의 일시 | `TERMS_AGREED_AT` | DATETIME |  | N |  |  |
| 최종 로그인 일시 | `LAST_LOGIN_AT` | DATETIME |  | Y |  |  |
| 탈퇴 일시 | `WITHDRAWN_AT` | DATETIME |  | Y |  |  |

인덱스·제약: `IX_USER_ROLE_STATUS` (ROLE, STATUS)

### 학생 프로필 — `STUDENT_PROFILE`

학생 학교·학년 정보(사용자와 1:1)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 사용자 ID | `USER_ID` | BIGINT | PK, FK | N |  |  → USER.USER_ID |
| 생년월일 | `BIRTH_DATE` | DATE |  | N |  | 만 14세 미만 판정 |
| 학교명 | `SCHOOL_NAME` | VARCHAR(100) |  | N |  |  |
| 학교급 | `SCHOOL_LEVEL` | VARCHAR(20) |  | N |  | MIDDLE / HIGH |
| 학년 | `GRADE` | VARCHAR(20) |  | N |  | MIDDLE_1~3 / HIGH_1~3 |

### 수강 과목 — `STUDENT_COURSE`

학생이 고른 과목과 교과서. 과목당 교과서 1개, 학년 변경 시 삭제

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 학생 ID | `STUDENT_ID` | BIGINT | PK, FK | N |  |  → USER.USER_ID |
| 과목 ID | `SUBJECT_ID` | BIGINT | PK, FK | N |  | 학생 학년의 과목만 → SUBJECT.SUBJECT_ID |
| 교과서 ID | `TEXTBOOK_ID` | BIGINT | FK | Y |  | NULL = 공통(교과서 없는 과목) → TEXTBOOK.TEXTBOOK_ID |

### 보호자 연결 — `GUARDIAN_LINK`

학생-학부모 연결과 14세 미만 보호자 동의

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 연결 ID | `LINK_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 학생 ID | `STUDENT_ID` | BIGINT | FK, UK | N |  |  → USER.USER_ID |
| 학부모 ID | `PARENT_ID` | BIGINT | FK, UK | N |  |  → USER.USER_ID |
| 연결 상태 | `STATUS` | VARCHAR(20) |  | N | 'PENDING' | PENDING / LINKED / REJECTED / UNLINKED |
| 보호자 동의 일시 | `CONSENT_GIVEN_AT` | DATETIME |  | Y |  |  |
| 연결 일시 | `LINKED_AT` | DATETIME |  | Y |  |  |
| 해제 일시 | `UNLINKED_AT` | DATETIME |  | Y |  |  |

인덱스·제약: `UK_GUARDIAN_LINK` (STUDENT_ID, PARENT_ID), `IX_GUARDIAN_LINK_PARENT` (PARENT_ID, STATUS)

### 연결 코드 — `LINK_CODE`

학생당 1개, 재발급 시 갱신, 24시간 유효

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 학생 ID | `STUDENT_ID` | BIGINT | PK, FK | N |  |  → USER.USER_ID |
| 연결 코드 | `CODE` | CHAR(8) | UK | N |  |  |
| 만료 일시 | `EXPIRES_AT` | DATETIME |  | N |  | 발급 후 24시간 |

### 메뉴 — `MENU`

화면 메뉴 트리. 파일럿은 시드로만 관리(AD-09는 2차)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 메뉴 ID | `MENU_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 메뉴 코드 | `MENU_CODE` | VARCHAR(20) | UK | N |  | 화면 ID |
| 상위 메뉴 ID | `PARENT_ID` | BIGINT | FK | Y |  |  → MENU.MENU_ID |
| 영역 | `AREA` | VARCHAR(10) |  | N |  | USER / ADMIN |
| 메뉴명 | `NAME` | VARCHAR(50) |  | N |  |  |
| 경로 | `PATH` | VARCHAR(200) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |

### 역할별 메뉴 권한 — `ROLE_MENU_PERMISSION`

역할 × 메뉴 권한. 파일럿은 시드로만 관리(AD-10은 2차)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 역할 | `ROLE` | VARCHAR(20) | PK | N |  |  |
| 메뉴 ID | `MENU_ID` | BIGINT | PK, FK | N |  |  → MENU.MENU_ID |
| 접근 권한 | `CAN_ACCESS` | TINYINT(1) |  | N | 0 |  |
| 조회 권한 | `CAN_READ` | TINYINT(1) |  | N | 0 |  |
| 등록 권한 | `CAN_CREATE` | TINYINT(1) |  | N | 0 |  |
| 수정 권한 | `CAN_UPDATE` | TINYINT(1) |  | N | 0 |  |
| 삭제 권한 | `CAN_DELETE` | TINYINT(1) |  | N | 0 |  |

### 공통코드 그룹 — `COMMON_CODE_GROUP`

상태값 코드 그룹. 파일럿은 시드로만 관리(AD-08은 2차)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 그룹 코드 | `GROUP_CODE` | VARCHAR(50) | PK | N |  |  |
| 그룹명 | `GROUP_NAME` | VARCHAR(100) |  | N |  |  |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |

### 공통코드 — `COMMON_CODE`

그룹별 코드값

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 그룹 코드 | `GROUP_CODE` | VARCHAR(50) | PK, FK | N |  |  → COMMON_CODE_GROUP.GROUP_CODE |
| 코드 | `CODE` | VARCHAR(50) | PK | N |  |  |
| 표시명 | `DISPLAY_NAME` | VARCHAR(100) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |

## 3. 학습 콘텐츠 (CONTENT)

엔터티: 과목(SUBJECT), 교과서(TEXTBOOK), 챕터(CHAPTER), 콘텐츠 묶음(CONTENT_PACKAGE), 학습자료(MATERIAL), 문항(QUESTION), 선택지(QUESTION_CHOICE), 첨부파일(ATTACHMENT), 검수 이력(CONTENT_REVIEW), AI 생성 작업(AI_GENERATION_JOB). 다른 영역 엔터티는 PK만 표시한다.

```mermaid
erDiagram
    SUBJECT["과목 (SUBJECT)"] {
        BIGINT SUBJECT_ID PK "과목 ID"
        VARCHAR(50) NAME "과목명"
        VARCHAR(20) SCHOOL_LEVEL "학교급"
        VARCHAR(20) GRADE "학년"
        INT SORT_ORDER "정렬 순서"
        CHAR(1) USE_YN "사용 여부"
    }
    TEXTBOOK["교과서 (TEXTBOOK)"] {
        BIGINT TEXTBOOK_ID PK "교과서 ID"
        BIGINT SUBJECT_ID FK "과목 ID"
        VARCHAR(50) PUBLISHER "출판사"
        VARCHAR(100) NAME "교과서명"
        INT SORT_ORDER "정렬 순서"
        CHAR(1) USE_YN "사용 여부"
    }
    CHAPTER["챕터 (CHAPTER)"] {
        BIGINT CHAPTER_ID PK "챕터 ID"
        BIGINT SUBJECT_ID FK "과목 ID"
        BIGINT TEXTBOOK_ID FK "교과서 ID · NULL"
        VARCHAR(200) TITLE "챕터명"
        VARCHAR(1000) DESCRIPTION "설명 · NULL"
        INT SORT_ORDER "정렬 순서"
        CHAR(1) USE_YN "사용 여부"
        VARCHAR(20) CURRICULUM_VERSION "교육과정 버전 · NULL"
        VARCHAR(50) ACHIEVEMENT_CODE "성취기준 코드 · NULL"
    }
    CONTENT_PACKAGE["콘텐츠 묶음 (CONTENT_PACKAGE)"] {
        BIGINT PACKAGE_ID PK "콘텐츠 묶음 ID"
        BIGINT CHAPTER_ID FK, UK "챕터 ID"
        INT VERSION UK "버전"
        VARCHAR(20) SOURCE_TYPE "작성 방식"
        VARCHAR(20) COMPLETENESS "필수 구성 상태"
        JSON MISSING_ITEMS "누락 항목 · NULL"
        VARCHAR(20) REVIEW_STATUS "검수 상태"
        BIGINT APPROVED_BY FK "승인자 ID · NULL"
        DATETIME APPROVED_AT "승인 일시 · NULL"
        TINYINT(1) IS_CURRENT_APPROVED "현재 제공 버전 여부"
    }
    MATERIAL["학습자료 (MATERIAL)"] {
        BIGINT MATERIAL_ID PK "학습자료 ID"
        BIGINT PACKAGE_ID FK "콘텐츠 묶음 ID"
        VARCHAR(200) TITLE "제목"
        MEDIUMTEXT BODY_MD "본문"
        VARCHAR(500) SOURCE "출처"
        INT SORT_ORDER "정렬 순서"
    }
    QUESTION["문항 (QUESTION)"] {
        BIGINT QUESTION_ID PK "문항 ID"
        BIGINT PACKAGE_ID FK "콘텐츠 묶음 ID"
        VARCHAR(20) QUESTION_SET "문항 세트"
        VARCHAR(20) QUESTION_TYPE "문항 유형"
        TEXT BODY_MD "문제"
        VARCHAR(200) ANSWER_TEXT "단답 정답 · NULL"
        TEXT EXPLANATION_MD "해설"
        TINYINT DIFFICULTY "난이도 · NULL"
        VARCHAR(500) SOURCE "출처"
        INT SORT_ORDER "정렬 순서"
    }
    QUESTION_CHOICE["선택지 (QUESTION_CHOICE)"] {
        BIGINT CHOICE_ID PK "선택지 ID"
        BIGINT QUESTION_ID FK "문항 ID"
        VARCHAR(5) LABEL "번호"
        TEXT BODY_MD "내용"
        TINYINT(1) IS_CORRECT "정답 여부"
        INT SORT_ORDER "정렬 순서"
    }
    ATTACHMENT["첨부파일 (ATTACHMENT)"] {
        BIGINT ATTACHMENT_ID PK "첨부파일 ID"
        VARCHAR(20) OWNER_TYPE "소유 유형"
        BIGINT OWNER_ID "소유 ID"
        VARCHAR(500) FILE_PATH "파일 경로"
        VARCHAR(100) MIME_TYPE "MIME 유형"
        INT SIZE "파일 크기"
        VARCHAR(500) ALT_TEXT "대체 텍스트 · NULL"
    }
    CONTENT_REVIEW["검수 이력 (CONTENT_REVIEW)"] {
        BIGINT REVIEW_ID PK "검수 이력 ID"
        BIGINT PACKAGE_ID FK "콘텐츠 묶음 ID"
        VARCHAR(20) ACTION "처리"
        VARCHAR(1000) COMMENT "의견 · NULL"
        BIGINT REVIEWER_ID FK "처리자 ID"
        DATETIME REVIEWED_AT "처리 일시"
    }
    AI_GENERATION_JOB["AI 생성 작업 (AI_GENERATION_JOB)"] {
        BIGINT JOB_ID PK "작업 ID"
        BIGINT CHAPTER_ID FK "챕터 ID"
        BIGINT REQUESTED_BY FK "요청자 ID"
        JSON REQUEST_PARAMS "요청 조건"
        VARCHAR(20) STATUS "작업 상태"
        VARCHAR(100) MODEL_NAME "모델명 · NULL"
        VARCHAR(20) PROMPT_VERSION "프롬프트 버전 · NULL"
        BIGINT RESULT_PACKAGE_ID FK "결과 콘텐츠 묶음 ID · NULL"
        VARCHAR(1000) ERROR_MESSAGE "오류 메시지 · NULL"
        DATETIME STARTED_AT "시작 일시 · NULL"
        DATETIME FINISHED_AT "종료 일시 · NULL"
    }
    STUDENT_COURSE["수강 과목 (STUDENT_COURSE)"] {
        BIGINT STUDENT_ID PK "학생 ID"
        BIGINT SUBJECT_ID PK "과목 ID"
    }
    SCHEDULE_ITEM["스케줄 항목 (SCHEDULE_ITEM)"] {
        BIGINT SCHEDULE_ITEM_ID PK "스케줄 항목 ID"
    }
    QUIZ_ATTEMPT["풀이 (QUIZ_ATTEMPT)"] {
        BIGINT ATTEMPT_ID PK "풀이 ID"
    }
    ATTEMPT_ANSWER["문항 응답 (ATTEMPT_ANSWER)"] {
        BIGINT ANSWER_ID PK "응답 ID"
    }
    USER["사용자 (USER)"] {
        BIGINT USER_ID PK "사용자 ID"
    }
    SUBJECT ||--o{ STUDENT_COURSE : "수강 과목"
    TEXTBOOK |o--o{ STUDENT_COURSE : "선택 교과서"
    SUBJECT ||--o{ TEXTBOOK : "교과서"
    SUBJECT ||--o{ CHAPTER : "챕터"
    TEXTBOOK |o--o{ CHAPTER : "단원"
    CHAPTER ||--o{ CONTENT_PACKAGE : "버전"
    CONTENT_PACKAGE ||--o{ MATERIAL : "학습자료"
    CONTENT_PACKAGE ||--o{ QUESTION : "문항"
    QUESTION ||--o{ QUESTION_CHOICE : "선택지"
    MATERIAL ||..o{ ATTACHMENT : "이미지"
    QUESTION ||..o{ ATTACHMENT : "이미지"
    CONTENT_PACKAGE ||--o{ CONTENT_REVIEW : "검수 이력"
    CHAPTER ||--o{ AI_GENERATION_JOB : "AI 생성"
    CONTENT_PACKAGE |o--o{ AI_GENERATION_JOB : "생성 결과"
    CHAPTER ||--o{ SCHEDULE_ITEM : "배정 챕터"
    CONTENT_PACKAGE ||--o{ SCHEDULE_ITEM : "배정 버전"
    CHAPTER ||--o{ QUIZ_ATTEMPT : "풀이 챕터"
    CONTENT_PACKAGE ||--o{ QUIZ_ATTEMPT : "제출 당시 버전"
    QUESTION ||--o{ ATTEMPT_ANSWER : "응답 문항"
    QUESTION_CHOICE |o--o{ ATTEMPT_ANSWER : "선택"
    USER |o--o{ CONTENT_PACKAGE : "승인자"
    USER ||--o{ CONTENT_REVIEW : "처리자"
    USER ||--o{ AI_GENERATION_JOB : "요청자"
```

### 과목 — `SUBJECT`

학교급·학년별 과목

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 과목 ID | `SUBJECT_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 과목명 | `NAME` | VARCHAR(50) |  | N |  |  |
| 학교급 | `SCHOOL_LEVEL` | VARCHAR(20) |  | N |  |  |
| 학년 | `GRADE` | VARCHAR(20) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |

인덱스·제약: `IX_SUBJECT_GRADE` (SCHOOL_LEVEL, GRADE, SORT_ORDER)

### 교과서 — `TEXTBOOK`

과목별 출판사 교과서

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 교과서 ID | `TEXTBOOK_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 과목 ID | `SUBJECT_ID` | BIGINT | FK | N |  |  → SUBJECT.SUBJECT_ID |
| 출판사 | `PUBLISHER` | VARCHAR(50) |  | N |  |  |
| 교과서명 | `NAME` | VARCHAR(100) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |

### 챕터 — `CHAPTER`

교과서 단원. 교과서가 NULL이면 과목 공통

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 챕터 ID | `CHAPTER_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 과목 ID | `SUBJECT_ID` | BIGINT | FK | N |  |  → SUBJECT.SUBJECT_ID |
| 교과서 ID | `TEXTBOOK_ID` | BIGINT | FK | Y |  | NULL = 공통 → TEXTBOOK.TEXTBOOK_ID |
| 챕터명 | `TITLE` | VARCHAR(200) |  | N |  |  |
| 설명 | `DESCRIPTION` | VARCHAR(1000) |  | Y |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 | 교과서 안 단원 순서 |
| 사용 여부 | `USE_YN` | CHAR(1) |  | N | 'Y' | Y / N |
| 교육과정 버전 | `CURRICULUM_VERSION` | VARCHAR(20) |  | Y |  |  |
| 성취기준 코드 | `ACHIEVEMENT_CODE` | VARCHAR(50) |  | Y |  |  |

인덱스·제약: `IX_CHAPTER_SUBJECT_TEXTBOOK` (SUBJECT_ID, TEXTBOOK_ID, SORT_ORDER)

### 콘텐츠 묶음 — `CONTENT_PACKAGE`

챕터 단위 콘텐츠 버전. 학생 제공 = IS_CURRENT_APPROVED 1 + APPROVED

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 챕터 ID | `CHAPTER_ID` | BIGINT | FK, UK | N |  |  → CHAPTER.CHAPTER_ID |
| 버전 | `VERSION` | INT | UK | N |  | 챕터 안에서 1부터 증가 |
| 작성 방식 | `SOURCE_TYPE` | VARCHAR(20) |  | N |  | AI / MANUAL |
| 필수 구성 상태 | `COMPLETENESS` | VARCHAR(20) |  | N | 'INCOMPLETE' | INCOMPLETE / COMPLETE, 저장 시 자동 계산 |
| 누락 항목 | `MISSING_ITEMS` | JSON |  | Y |  |  |
| 검수 상태 | `REVIEW_STATUS` | VARCHAR(20) |  | N | 'DRAFT' | DRAFT / REVIEW_PENDING / APPROVED / REJECTED / SUSPENDED |
| 승인자 ID | `APPROVED_BY` | BIGINT | FK | Y |  |  → USER.USER_ID |
| 승인 일시 | `APPROVED_AT` | DATETIME |  | Y |  |  |
| 현재 제공 버전 여부 | `IS_CURRENT_APPROVED` | TINYINT(1) |  | N | 0 | 챕터별 1건만 1(서비스에서 보장) |

인덱스·제약: `UK_CONTENT_PACKAGE_VERSION` (CHAPTER_ID, VERSION), `IX_CONTENT_PACKAGE_CURRENT` (CHAPTER_ID, IS_CURRENT_APPROVED), `IX_CONTENT_PACKAGE_STATUS` (REVIEW_STATUS)

### 학습자료 — `MATERIAL`

콘텐츠 묶음의 학습자료(마크다운 + LATEX)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 학습자료 ID | `MATERIAL_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | FK | N |  |  → CONTENT_PACKAGE.PACKAGE_ID |
| 제목 | `TITLE` | VARCHAR(200) |  | N |  |  |
| 본문 | `BODY_MD` | MEDIUMTEXT |  | N |  | MARKDOWN + LATEX |
| 출처 | `SOURCE` | VARCHAR(500) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |

### 문항 — `QUESTION`

기초 확인·기본·심화 문항

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 문항 ID | `QUESTION_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | FK | N |  |  → CONTENT_PACKAGE.PACKAGE_ID |
| 문항 세트 | `QUESTION_SET` | VARCHAR(20) |  | N |  | CHECK / BASIC / ADVANCED |
| 문항 유형 | `QUESTION_TYPE` | VARCHAR(20) |  | N |  | MULTIPLE_CHOICE / SHORT_ANSWER |
| 문제 | `BODY_MD` | TEXT |  | N |  |  |
| 단답 정답 | `ANSWER_TEXT` | VARCHAR(200) |  | Y |  |  |
| 해설 | `EXPLANATION_MD` | TEXT |  | N |  |  |
| 난이도 | `DIFFICULTY` | TINYINT |  | Y |  |  |
| 출처 | `SOURCE` | VARCHAR(500) |  | N |  |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |

인덱스·제약: `IX_QUESTION_PACKAGE_SET` (PACKAGE_ID, QUESTION_SET, SORT_ORDER)

### 선택지 — `QUESTION_CHOICE`

객관식 선택지. 정답(IS_CORRECT 1)은 정확히 1개

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 선택지 ID | `CHOICE_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 문항 ID | `QUESTION_ID` | BIGINT | FK | N |  |  → QUESTION.QUESTION_ID |
| 번호 | `LABEL` | VARCHAR(5) |  | N |  | ①~⑤ |
| 내용 | `BODY_MD` | TEXT |  | N |  |  |
| 정답 여부 | `IS_CORRECT` | TINYINT(1) |  | N | 0 |  |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |

### 첨부파일 — `ATTACHMENT`

학습자료·문항 이미지. OWNER_TYPE + OWNER_ID 다형 참조(FK 없음)

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 첨부파일 ID | `ATTACHMENT_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 소유 유형 | `OWNER_TYPE` | VARCHAR(20) |  | N |  | MATERIAL / QUESTION |
| 소유 ID | `OWNER_ID` | BIGINT |  | N |  | MATERIAL_ID 또는 QUESTION_ID |
| 파일 경로 | `FILE_PATH` | VARCHAR(500) |  | N |  |  |
| MIME 유형 | `MIME_TYPE` | VARCHAR(100) |  | N |  | 이미지만 |
| 파일 크기 | `SIZE` | INT |  | N |  | BYTE, 최대 5MB |
| 대체 텍스트 | `ALT_TEXT` | VARCHAR(500) |  | Y |  |  |

인덱스·제약: `IX_ATTACHMENT_OWNER` (OWNER_TYPE, OWNER_ID)

### 검수 이력 — `CONTENT_REVIEW`

검수 요청·승인·반려·중지·재개 기록

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 검수 이력 ID | `REVIEW_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | FK | N |  |  → CONTENT_PACKAGE.PACKAGE_ID |
| 처리 | `ACTION` | VARCHAR(20) |  | N |  | SUBMIT / APPROVE / REJECT / SUSPEND / RESUME |
| 의견 | `COMMENT` | VARCHAR(1000) |  | Y |  | 반려 시 필수 |
| 처리자 ID | `REVIEWER_ID` | BIGINT | FK | N |  |  → USER.USER_ID |
| 처리 일시 | `REVIEWED_AT` | DATETIME |  | N |  |  |

### AI 생성 작업 — `AI_GENERATION_JOB`

챕터 단위 AI 초안 생성 요청과 결과

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 작업 ID | `JOB_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 챕터 ID | `CHAPTER_ID` | BIGINT | FK | N |  |  → CHAPTER.CHAPTER_ID |
| 요청자 ID | `REQUESTED_BY` | BIGINT | FK | N |  |  → USER.USER_ID |
| 요청 조건 | `REQUEST_PARAMS` | JSON |  | N |  | 수량, 범위 메모 |
| 작업 상태 | `STATUS` | VARCHAR(20) |  | N | 'QUEUED' | QUEUED / GENERATING / GENERATED / FAILED |
| 모델명 | `MODEL_NAME` | VARCHAR(100) |  | Y |  |  |
| 프롬프트 버전 | `PROMPT_VERSION` | VARCHAR(20) |  | Y |  |  |
| 결과 콘텐츠 묶음 ID | `RESULT_PACKAGE_ID` | BIGINT | FK | Y |  |  → CONTENT_PACKAGE.PACKAGE_ID |
| 오류 메시지 | `ERROR_MESSAGE` | VARCHAR(1000) |  | Y |  |  |
| 시작 일시 | `STARTED_AT` | DATETIME |  | Y |  |  |
| 종료 일시 | `FINISHED_AT` | DATETIME |  | Y |  |  |

인덱스·제약: `IX_AI_GENERATION_JOB_STATUS` (STATUS)

## 4. 스케줄 (SCHEDULE)

엔터티: 일일 스케줄(SCHEDULE_DAY), 스케줄 항목(SCHEDULE_ITEM), 공휴일(HOLIDAY), 학생 일정(STUDENT_EVENT), 개인 학습일 조정(SCHEDULE_OVERRIDE). 다른 영역 엔터티는 PK만 표시한다.

```mermaid
erDiagram
    SCHEDULE_DAY["일일 스케줄 (SCHEDULE_DAY)"] {
        BIGINT SCHEDULE_DAY_ID PK "일일 스케줄 ID"
        DATE STUDY_DATE UK "학습일"
        VARCHAR(20) SCHOOL_LEVEL UK "학교급"
        VARCHAR(20) GRADE UK "학년"
        VARCHAR(20) STATUS "게시 상태"
        TIME PUBLISH_TIME "공개 시각"
        BIGINT PUBLISHED_BY FK "게시자 ID · NULL"
        DATETIME PUBLISHED_AT "게시 일시 · NULL"
    }
    SCHEDULE_ITEM["스케줄 항목 (SCHEDULE_ITEM)"] {
        BIGINT SCHEDULE_ITEM_ID PK "스케줄 항목 ID"
        BIGINT SCHEDULE_DAY_ID FK "일일 스케줄 ID"
        BIGINT PACKAGE_ID FK "콘텐츠 묶음 ID"
        BIGINT CHAPTER_ID FK "챕터 ID"
        INT SORT_ORDER "정렬 순서"
    }
    HOLIDAY["공휴일 (HOLIDAY)"] {
        BIGINT HOLIDAY_ID PK "공휴일 ID"
        DATE HOLIDAY_DATE UK "날짜"
        VARCHAR(50) NAME "공휴일명"
        VARCHAR(20) HOLIDAY_TYPE "유형"
        CHAR(1) APPLY_YN "적용 여부"
    }
    STUDENT_EVENT["학생 일정 (STUDENT_EVENT)"] {
        BIGINT EVENT_ID PK "일정 ID"
        BIGINT STUDENT_ID FK "학생 ID"
        VARCHAR(20) EVENT_TYPE "일정 유형"
        VARCHAR(100) TITLE "일정명"
        DATE START_DATE "시작일"
        DATE END_DATE "종료일"
        JSON SUBJECTS "시험 과목 · NULL"
    }
    SCHEDULE_OVERRIDE["개인 학습일 조정 (SCHEDULE_OVERRIDE)"] {
        BIGINT OVERRIDE_ID PK "조정 ID"
        BIGINT STUDENT_ID FK, UK "학생 ID"
        BIGINT SCHEDULE_ITEM_ID FK, UK "스케줄 항목 ID"
        DATE ORIGINAL_DATE "원래 날짜"
        DATE MOVED_DATE "옮긴 날짜"
    }
    CHAPTER["챕터 (CHAPTER)"] {
        BIGINT CHAPTER_ID PK "챕터 ID"
    }
    CONTENT_PACKAGE["콘텐츠 묶음 (CONTENT_PACKAGE)"] {
        BIGINT PACKAGE_ID PK "콘텐츠 묶음 ID"
    }
    USER["사용자 (USER)"] {
        BIGINT USER_ID PK "사용자 ID"
    }
    QUIZ_ATTEMPT["풀이 (QUIZ_ATTEMPT)"] {
        BIGINT ATTEMPT_ID PK "풀이 ID"
    }
    SCHEDULE_DAY ||--o{ SCHEDULE_ITEM : "항목"
    CHAPTER ||--o{ SCHEDULE_ITEM : "배정 챕터"
    CONTENT_PACKAGE ||--o{ SCHEDULE_ITEM : "배정 버전"
    USER ||--o{ STUDENT_EVENT : "학생 일정"
    USER ||--o{ SCHEDULE_OVERRIDE : "학습일 조정"
    SCHEDULE_ITEM ||--o{ SCHEDULE_OVERRIDE : "조정 대상"
    SCHEDULE_ITEM |o--o{ QUIZ_ATTEMPT : "완료 판정"
    USER |o--o{ SCHEDULE_DAY : "게시자"
```

### 일일 스케줄 — `SCHEDULE_DAY`

날짜 × 학교급 × 학년 편성 단위

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 일일 스케줄 ID | `SCHEDULE_DAY_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 학습일 | `STUDY_DATE` | DATE | UK | N |  |  |
| 학교급 | `SCHOOL_LEVEL` | VARCHAR(20) | UK | N |  |  |
| 학년 | `GRADE` | VARCHAR(20) | UK | N |  |  |
| 게시 상태 | `STATUS` | VARCHAR(20) |  | N | 'DRAFT' | DRAFT / PUBLISHED / CANCELED |
| 공개 시각 | `PUBLISH_TIME` | TIME |  | N | '00:00:00' |  |
| 게시자 ID | `PUBLISHED_BY` | BIGINT | FK | Y |  |  → USER.USER_ID |
| 게시 일시 | `PUBLISHED_AT` | DATETIME |  | Y |  |  |

인덱스·제약: `UK_SCHEDULE_DAY` (STUDY_DATE, SCHOOL_LEVEL, GRADE), `IX_SCHEDULE_DAY_DATE` (STUDY_DATE, GRADE, STATUS)

### 스케줄 항목 — `SCHEDULE_ITEM`

날짜에 배정한 챕터. 학생에게는 챕터의 현재 승인 버전을 보여 줌

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 스케줄 항목 ID | `SCHEDULE_ITEM_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 일일 스케줄 ID | `SCHEDULE_DAY_ID` | BIGINT | FK | N |  |  → SCHEDULE_DAY.SCHEDULE_DAY_ID |
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | FK | N |  | 배정 시점 승인 버전 → CONTENT_PACKAGE.PACKAGE_ID |
| 챕터 ID | `CHAPTER_ID` | BIGINT | FK | N |  |  → CHAPTER.CHAPTER_ID |
| 정렬 순서 | `SORT_ORDER` | INT |  | N | 0 |  |

인덱스·제약: `IX_SCHEDULE_ITEM_DAY` (SCHEDULE_DAY_ID, SORT_ORDER)

### 공휴일 — `HOLIDAY`

법정 공휴일과 임시 휴무일

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 공휴일 ID | `HOLIDAY_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 날짜 | `HOLIDAY_DATE` | DATE | UK | N |  |  |
| 공휴일명 | `NAME` | VARCHAR(50) |  | N |  |  |
| 유형 | `HOLIDAY_TYPE` | VARCHAR(20) |  | N |  | LEGAL / TEMPORARY |
| 적용 여부 | `APPLY_YN` | CHAR(1) |  | N | 'Y' |  |

### 학생 일정 — `STUDENT_EVENT`

방학·학교 휴일·시험. 방학 중에도 학습은 계속하고 안내만

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 일정 ID | `EVENT_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 학생 ID | `STUDENT_ID` | BIGINT | FK | N |  |  → USER.USER_ID |
| 일정 유형 | `EVENT_TYPE` | VARCHAR(20) |  | N |  | VACATION / SCHOOL_HOLIDAY / MIDTERM / FINAL |
| 일정명 | `TITLE` | VARCHAR(100) |  | N |  |  |
| 시작일 | `START_DATE` | DATE |  | N |  |  |
| 종료일 | `END_DATE` | DATE |  | N |  |  |
| 시험 과목 | `SUBJECTS` | JSON |  | Y |  | SUBJECT_ID 목록 |

인덱스·제약: `IX_STUDENT_EVENT_PERIOD` (STUDENT_ID, START_DATE, END_DATE)

### 개인 학습일 조정 — `SCHEDULE_OVERRIDE`

학생별 학습일 이동. 되돌리기 = 행 삭제, 학년 변경 시 다른 학년 항목 삭제

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 조정 ID | `OVERRIDE_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 학생 ID | `STUDENT_ID` | BIGINT | FK, UK | N |  |  → USER.USER_ID |
| 스케줄 항목 ID | `SCHEDULE_ITEM_ID` | BIGINT | FK, UK | N |  |  → SCHEDULE_ITEM.SCHEDULE_ITEM_ID |
| 원래 날짜 | `ORIGINAL_DATE` | DATE |  | N |  |  |
| 옮긴 날짜 | `MOVED_DATE` | DATE |  | N |  |  |

인덱스·제약: `UK_SCHEDULE_OVERRIDE` (STUDENT_ID, SCHEDULE_ITEM_ID), `IX_SCHEDULE_OVERRIDE_MOVED` (STUDENT_ID, MOVED_DATE)

## 5. 풀이 기록 (ATTEMPT)

엔터티: 풀이(QUIZ_ATTEMPT), 문항 응답(ATTEMPT_ANSWER). 다른 영역 엔터티는 PK만 표시한다.

```mermaid
erDiagram
    QUIZ_ATTEMPT["풀이 (QUIZ_ATTEMPT)"] {
        BIGINT ATTEMPT_ID PK "풀이 ID"
        BIGINT STUDENT_ID FK, UK "학생 ID"
        BIGINT CHAPTER_ID FK "챕터 ID"
        BIGINT PACKAGE_ID FK "콘텐츠 묶음 ID"
        VARCHAR(20) QUESTION_SET "문항 세트"
        BIGINT SCHEDULE_ITEM_ID FK "스케줄 항목 ID · NULL"
        INT TOTAL_COUNT "전체 문항 수"
        INT CORRECT_COUNT "맞힌 문항 수"
        INT SCORE "점수"
        VARCHAR(64) IDEMPOTENCY_KEY UK "중복 제출 키"
        DATETIME SUBMITTED_AT "제출 일시"
    }
    ATTEMPT_ANSWER["문항 응답 (ATTEMPT_ANSWER)"] {
        BIGINT ANSWER_ID PK "응답 ID"
        BIGINT ATTEMPT_ID FK "풀이 ID · NULL"
        BIGINT STUDENT_ID FK "학생 ID"
        BIGINT QUESTION_ID FK "문항 ID"
        BIGINT SELECTED_CHOICE_ID FK "선택한 선택지 ID · NULL"
        VARCHAR(200) ANSWER_TEXT "단답 응답 · NULL"
        TINYINT(1) IS_CORRECT "정답 여부"
        DATETIME ANSWERED_AT "응답 일시"
    }
    USER["사용자 (USER)"] {
        BIGINT USER_ID PK "사용자 ID"
    }
    CHAPTER["챕터 (CHAPTER)"] {
        BIGINT CHAPTER_ID PK "챕터 ID"
    }
    CONTENT_PACKAGE["콘텐츠 묶음 (CONTENT_PACKAGE)"] {
        BIGINT PACKAGE_ID PK "콘텐츠 묶음 ID"
    }
    SCHEDULE_ITEM["스케줄 항목 (SCHEDULE_ITEM)"] {
        BIGINT SCHEDULE_ITEM_ID PK "스케줄 항목 ID"
    }
    QUESTION["문항 (QUESTION)"] {
        BIGINT QUESTION_ID PK "문항 ID"
    }
    QUESTION_CHOICE["선택지 (QUESTION_CHOICE)"] {
        BIGINT CHOICE_ID PK "선택지 ID"
    }
    USER ||--o{ QUIZ_ATTEMPT : "제출"
    CHAPTER ||--o{ QUIZ_ATTEMPT : "풀이 챕터"
    CONTENT_PACKAGE ||--o{ QUIZ_ATTEMPT : "제출 당시 버전"
    SCHEDULE_ITEM |o--o{ QUIZ_ATTEMPT : "완료 판정"
    QUIZ_ATTEMPT |o--o{ ATTEMPT_ANSWER : "응답"
    QUESTION ||--o{ ATTEMPT_ANSWER : "응답 문항"
    QUESTION_CHOICE |o--o{ ATTEMPT_ANSWER : "선택"
    USER ||--o{ ATTEMPT_ANSWER : "응답자"
```

### 풀이 — `QUIZ_ATTEMPT`

세트 단위 제출과 점수. 완료 판정 = 그 스케줄 항목으로 BASIC 제출

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 풀이 ID | `ATTEMPT_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 학생 ID | `STUDENT_ID` | BIGINT | FK, UK | N |  |  → USER.USER_ID |
| 챕터 ID | `CHAPTER_ID` | BIGINT | FK | N |  |  → CHAPTER.CHAPTER_ID |
| 콘텐츠 묶음 ID | `PACKAGE_ID` | BIGINT | FK | N |  | 제출 당시 버전 → CONTENT_PACKAGE.PACKAGE_ID |
| 문항 세트 | `QUESTION_SET` | VARCHAR(20) |  | N |  | BASIC / ADVANCED |
| 스케줄 항목 ID | `SCHEDULE_ITEM_ID` | BIGINT | FK | Y |  | 오늘의 학습에서 시작한 경우, 완료 판정 기준 → SCHEDULE_ITEM.SCHEDULE_ITEM_ID |
| 전체 문항 수 | `TOTAL_COUNT` | INT |  | N |  |  |
| 맞힌 문항 수 | `CORRECT_COUNT` | INT |  | N |  |  |
| 점수 | `SCORE` | INT |  | N |  | 0~100 |
| 중복 제출 키 | `IDEMPOTENCY_KEY` | VARCHAR(64) | UK | N |  |  |
| 제출 일시 | `SUBMITTED_AT` | DATETIME |  | N |  |  |

인덱스·제약: `UK_QUIZ_ATTEMPT_IDEMPOTENCY` (STUDENT_ID, IDEMPOTENCY_KEY), `IX_QUIZ_ATTEMPT_STUDENT` (STUDENT_ID, SUBMITTED_AT DESC), `IX_QUIZ_ATTEMPT_ITEM` (STUDENT_ID, SCHEDULE_ITEM_ID, QUESTION_SET)

### 문항 응답 — `ATTEMPT_ANSWER`

문항별 응답과 정오. 기초 확인은 풀이 없이 저장

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 응답 ID | `ANSWER_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 풀이 ID | `ATTEMPT_ID` | BIGINT | FK | Y |  | 기초 확인 문제는 NULL → QUIZ_ATTEMPT.ATTEMPT_ID |
| 학생 ID | `STUDENT_ID` | BIGINT | FK | N |  |  → USER.USER_ID |
| 문항 ID | `QUESTION_ID` | BIGINT | FK | N |  |  → QUESTION.QUESTION_ID |
| 선택한 선택지 ID | `SELECTED_CHOICE_ID` | BIGINT | FK | Y |  | 미응답은 NULL → QUESTION_CHOICE.CHOICE_ID |
| 단답 응답 | `ANSWER_TEXT` | VARCHAR(200) |  | Y |  |  |
| 정답 여부 | `IS_CORRECT` | TINYINT(1) |  | N | 0 |  |
| 응답 일시 | `ANSWERED_AT` | DATETIME |  | N |  |  |

인덱스·제약: `IX_ATTEMPT_ANSWER_ATTEMPT` (ATTEMPT_ID), `IX_ATTEMPT_ANSWER_STUDENT_QUESTION` (STUDENT_ID, QUESTION_ID)

## 6. 운영 (OPERATION)

엔터티: 서비스 설정(SERVICE_SETTING), 설정 변경 이력(SETTING_HISTORY), 공지(NOTICE), 감사 로그(AUDIT_LOG). 다른 영역 엔터티는 PK만 표시한다.

```mermaid
erDiagram
    SERVICE_SETTING["서비스 설정 (SERVICE_SETTING)"] {
        VARCHAR(50) SETTING_KEY PK "설정 키"
        VARCHAR(500) SETTING_VALUE "설정값"
        VARCHAR(200) DESCRIPTION "설명 · NULL"
    }
    SETTING_HISTORY["설정 변경 이력 (SETTING_HISTORY)"] {
        BIGINT HISTORY_ID PK "이력 ID"
        VARCHAR(50) SETTING_KEY FK "설정 키"
        VARCHAR(500) BEFORE_VALUE "변경 전 값 · NULL"
        VARCHAR(500) AFTER_VALUE "변경 후 값"
        BIGINT CHANGED_BY FK "변경자 ID"
        DATETIME CHANGED_AT "변경 일시"
    }
    NOTICE["공지 (NOTICE)"] {
        BIGINT NOTICE_ID PK "공지 ID"
        VARCHAR(200) TITLE "제목"
        TEXT BODY "내용"
        VARCHAR(20) STATUS "공지 상태"
        DATETIME START_AT "게시 시작 일시 · NULL"
        DATETIME END_AT "게시 종료 일시 · NULL"
    }
    AUDIT_LOG["감사 로그 (AUDIT_LOG)"] {
        BIGINT LOG_ID PK "로그 ID"
        BIGINT ACTOR_ID FK "행위자 ID"
        VARCHAR(50) ACTION "행위"
        VARCHAR(50) TARGET_TYPE "대상 유형"
        BIGINT TARGET_ID "대상 ID · NULL"
        JSON BEFORE_JSON "변경 전 · NULL"
        JSON AFTER_JSON "변경 후 · NULL"
        VARCHAR(45) IP "IP 주소 · NULL"
        DATETIME CREATED_AT "기록 일시"
    }
    USER["사용자 (USER)"] {
        BIGINT USER_ID PK "사용자 ID"
    }
    SERVICE_SETTING ||--o{ SETTING_HISTORY : "변경 이력"
    USER ||--o{ SETTING_HISTORY : "변경자"
    USER ||--o{ AUDIT_LOG : "행위자"
```

### 서비스 설정 — `SERVICE_SETTING`

점검 모드, 가입 허용, 필수 구성 기준 등

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 설정 키 | `SETTING_KEY` | VARCHAR(50) | PK | N |  | MAINTENANCE_MODE, SIGNUP_ENABLED, TIMEZONE, MIN_*_QUESTIONS |
| 설정값 | `SETTING_VALUE` | VARCHAR(500) |  | N |  |  |
| 설명 | `DESCRIPTION` | VARCHAR(200) |  | Y |  |  |

### 설정 변경 이력 — `SETTING_HISTORY`

서비스 설정 변경 자동 기록

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 이력 ID | `HISTORY_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 설정 키 | `SETTING_KEY` | VARCHAR(50) | FK | N |  |  → SERVICE_SETTING.SETTING_KEY |
| 변경 전 값 | `BEFORE_VALUE` | VARCHAR(500) |  | Y |  |  |
| 변경 후 값 | `AFTER_VALUE` | VARCHAR(500) |  | N |  |  |
| 변경자 ID | `CHANGED_BY` | BIGINT | FK | N |  |  → USER.USER_ID |
| 변경 일시 | `CHANGED_AT` | DATETIME |  | N |  |  |

### 공지 — `NOTICE`

서비스 공지

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 공지 ID | `NOTICE_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 제목 | `TITLE` | VARCHAR(200) |  | N |  |  |
| 내용 | `BODY` | TEXT |  | N |  |  |
| 공지 상태 | `STATUS` | VARCHAR(20) |  | N | 'DRAFT' | DRAFT / PUBLISHED / ENDED |
| 게시 시작 일시 | `START_AT` | DATETIME |  | Y |  |  |
| 게시 종료 일시 | `END_AT` | DATETIME |  | Y |  |  |

### 감사 로그 — `AUDIT_LOG`

승인·반려·게시·취소·권한 변경 등 관리자 행위 기록

| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |
|---|---|---|---|---|---|---|
| 로그 ID | `LOG_ID` | BIGINT | PK | N | AUTO_INCREMENT |  |
| 행위자 ID | `ACTOR_ID` | BIGINT | FK | N |  |  → USER.USER_ID |
| 행위 | `ACTION` | VARCHAR(50) |  | N |  |  |
| 대상 유형 | `TARGET_TYPE` | VARCHAR(50) |  | N |  |  |
| 대상 ID | `TARGET_ID` | BIGINT |  | Y |  |  |
| 변경 전 | `BEFORE_JSON` | JSON |  | Y |  |  |
| 변경 후 | `AFTER_JSON` | JSON |  | Y |  |  |
| IP 주소 | `IP` | VARCHAR(45) |  | Y |  |  |
| 기록 일시 | `CREATED_AT` | DATETIME |  | N | CURRENT_TIMESTAMP |  |

인덱스·제약: `IX_AUDIT_LOG_ACTOR` (ACTOR_ID, CREATED_AT), `IX_AUDIT_LOG_TARGET` (TARGET_TYPE, TARGET_ID)

## 7. 물리 설계 메모

- PK는 `BIGINT AUTO_INCREMENT`. 복합 PK는 STUDENT_COURSE, ROLE_MENU_PERMISSION, COMMON_CODE.
- `CONTENT_PACKAGE.IS_CURRENT_APPROVED = 1`은 챕터별 1건만 허용한다. MARIADB 부분 유일 인덱스가 없어 승인 트랜잭션에서 보장한다.
- `UK_CONTENT_PACKAGE_VERSION(CHAPTER_ID, VERSION)`은 "챕터 안에서 1부터 증가" 규칙을 DB에서 막기 위해 추가했다.
- ATTACHMENT는 `OWNER_TYPE + OWNER_ID` 다형 참조라 FK를 걸지 않고, 학습자료·문항 삭제 시 서비스에서 함께 정리한다.
- 상태값 컬럼(VARCHAR(20))의 값은 COMMON_CODE에 시드로 등록한다.
- 후속 단계 테이블(WRONG_NOTE, MASTERY_SNAPSHOT, STUDY_PLAN 등)은 [13_데이터모델.md](../13_데이터모델.md) 7장 참고.

## 8. 수정 방법

1. `gen_erd.py`의 `TABLES`(엔터티·컬럼)와 `RELS`(관계)를 고친다.
2. 다시 생성한다.

```powershell
python -X utf8 gen_erd.py
```

3. 13_데이터모델.md도 같은 내용으로 맞춘다.
