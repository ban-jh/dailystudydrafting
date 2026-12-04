-- V2 기본 시드: 공통코드, 메뉴, 역할별 메뉴 권한, 서비스 설정, 공휴일(2026~2027).
-- 관리자 계정은 비밀번호 해시가 필요하므로 여기서 넣지 않고, 앱 기동 시 AdminAccountInitializer 가
-- ADMIN_INITIAL_* 환경값으로 만든다(관리자가 한 명도 없을 때만).
-- 기준 문서: docs/13_데이터모델.md, docs/메뉴구조도.md, docs/10_dailystudy기획.md
SET NAMES UTF8MB4;

-- =====================================================================
-- 1. 공통코드
-- =====================================================================
INSERT INTO `COMMON_CODE_GROUP` (`GROUP_CODE`, `GROUP_NAME`) VALUES
    ('USER_ROLE',           '사용자 역할'),
    ('ACCOUNT_STATUS',      '계정 상태'),
    ('SCHOOL_LEVEL',        '학교급'),
    ('GRADE',               '학년'),
    ('QUESTION_SET',        '문항 세트'),
    ('QUESTION_TYPE',       '문항 유형'),
    ('AI_STATUS',           'AI 생성 작업 상태'),
    ('REVIEW_STATUS',       '검수 상태'),
    ('REVIEW_ACTION',       '검수 처리'),
    ('COMPLETENESS_STATUS', '필수 구성 상태'),
    ('AUTHORING_TYPE',      '작성 방식'),
    ('SCHEDULE_STATUS',     '스케줄 게시 상태'),
    ('LINK_STATUS',         '보호자 연결 상태'),
    ('EVENT_TYPE',          '학생 일정 유형'),
    ('HOLIDAY_TYPE',        '공휴일 유형'),
    ('NOTICE_STATUS',       '공지 상태');

INSERT INTO `COMMON_CODE` (`GROUP_CODE`, `CODE`, `DISPLAY_NAME`, `SORT_ORDER`) VALUES
    ('USER_ROLE', 'STUDENT', '학생', 1),
    ('USER_ROLE', 'PARENT',  '학부모', 2),
    ('USER_ROLE', 'ADMIN',   '관리자', 3),

    ('ACCOUNT_STATUS', 'ACTIVE',          '정상', 1),
    ('ACCOUNT_STATUS', 'CONSENT_PENDING', '동의 대기', 2),
    ('ACCOUNT_STATUS', 'SUSPENDED',       '정지', 3),
    ('ACCOUNT_STATUS', 'WITHDRAWN',       '탈퇴', 4),

    ('SCHOOL_LEVEL', 'MIDDLE', '중학교', 1),
    ('SCHOOL_LEVEL', 'HIGH',   '고등학교', 2),

    ('GRADE', 'MIDDLE_1', '중1', 1),
    ('GRADE', 'MIDDLE_2', '중2', 2),
    ('GRADE', 'MIDDLE_3', '중3', 3),
    ('GRADE', 'HIGH_1',   '고1', 4),
    ('GRADE', 'HIGH_2',   '고2', 5),
    ('GRADE', 'HIGH_3',   '고3', 6),

    ('QUESTION_SET', 'CHECK',    '기초 확인', 1),
    ('QUESTION_SET', 'BASIC',    '기본', 2),
    ('QUESTION_SET', 'ADVANCED', '심화', 3),

    ('QUESTION_TYPE', 'MULTIPLE_CHOICE', '객관식', 1),
    ('QUESTION_TYPE', 'SHORT_ANSWER',    '단답형', 2),

    ('AI_STATUS', 'QUEUED',     '대기', 1),
    ('AI_STATUS', 'GENERATING', '생성 중', 2),
    ('AI_STATUS', 'GENERATED',  '완료', 3),
    ('AI_STATUS', 'FAILED',     '실패', 4),

    ('REVIEW_STATUS', 'DRAFT',          '작성 중', 1),
    ('REVIEW_STATUS', 'REVIEW_PENDING', '검수 대기', 2),
    ('REVIEW_STATUS', 'APPROVED',       '승인', 3),
    ('REVIEW_STATUS', 'REJECTED',       '반려', 4),
    ('REVIEW_STATUS', 'SUSPENDED',      '사용 중지', 5),

    ('REVIEW_ACTION', 'SUBMIT',  '검수 요청', 1),
    ('REVIEW_ACTION', 'APPROVE', '승인', 2),
    ('REVIEW_ACTION', 'REJECT',  '반려', 3),
    ('REVIEW_ACTION', 'SUSPEND', '사용 중지', 4),
    ('REVIEW_ACTION', 'RESUME',  '사용 재개', 5),

    ('COMPLETENESS_STATUS', 'INCOMPLETE', '누락 있음', 1),
    ('COMPLETENESS_STATUS', 'COMPLETE',   '구성 완료', 2),

    ('AUTHORING_TYPE', 'AI',     'AI 생성', 1),
    ('AUTHORING_TYPE', 'MANUAL', '직접 작성', 2),

    ('SCHEDULE_STATUS', 'DRAFT',     '임시 저장', 1),
    ('SCHEDULE_STATUS', 'PUBLISHED', '게시', 2),
    ('SCHEDULE_STATUS', 'CANCELED',  '게시 취소', 3),

    ('LINK_STATUS', 'PENDING',  '승인 대기', 1),
    ('LINK_STATUS', 'LINKED',   '연결됨', 2),
    ('LINK_STATUS', 'REJECTED', '거절', 3),
    ('LINK_STATUS', 'UNLINKED', '연결 해제', 4),

    ('EVENT_TYPE', 'VACATION',       '방학', 1),
    ('EVENT_TYPE', 'SCHOOL_HOLIDAY', '학교 휴일', 2),
    ('EVENT_TYPE', 'MIDTERM',        '중간고사', 3),
    ('EVENT_TYPE', 'FINAL',          '기말고사', 4),

    ('HOLIDAY_TYPE', 'LEGAL',     '법정 공휴일', 1),
    ('HOLIDAY_TYPE', 'TEMPORARY', '임시 휴무일', 2),

    ('NOTICE_STATUS', 'DRAFT',     '작성 중', 1),
    ('NOTICE_STATUS', 'PUBLISHED', '게시', 2),
    ('NOTICE_STATUS', 'ENDED',     '종료', 3);

-- =====================================================================
-- 2. 메뉴 (MENU_CODE = 화면 ID)
--   USER : 최상위(PARENT_ID 없음)가 상단 내비게이션, 하위는 화면 이동용(내비게이션 미노출)
--   ADMIN: 최상위 = 메뉴 그룹, 2단계 = 사이드 메뉴, 3단계 = 화면 이동용
--   로그인 전 화면(AU-*, AD-00)은 권한 검사 대상이 아니라 메뉴에 넣지 않는다.
--   2차 메뉴(AD-08~10)는 화면을 만들 때 추가한다.
-- =====================================================================
INSERT INTO `MENU` (`MENU_CODE`, `PARENT_ID`, `AREA`, `NAME`, `PATH`, `SORT_ORDER`) VALUES
    -- 학생
    ('ST-01', NULL, 'USER', '오늘의 학습',   '/student/home',     10),
    ('ST-02', NULL, 'USER', '과목 선택',     '/student/courses',  20),
    ('ST-06', NULL, 'USER', '내 학습 결과',  '/student/results',  30),
    ('ST-08', NULL, 'USER', '학습 일정',     '/student/calendar', 40),
    ('ST-07', NULL, 'USER', '학생 정보',     '/student/profile',  50),
    -- 학부모
    ('PA-01', NULL, 'USER', '자녀 학습 결과', '/parent/results',  10),
    ('PA-03', NULL, 'USER', '자녀 연결·설정', '/parent/settings', 20),
    -- 관리자 메뉴 그룹
    ('ADG-CONTENT',  NULL, 'ADMIN', '학습 콘텐츠 관리', '/admin/contents',  10),
    ('ADG-SCHEDULE', NULL, 'ADMIN', '일일 학습 스케줄', '/admin/schedules', 20),
    ('ADG-SYSTEM',   NULL, 'ADMIN', '시스템 관리',     '/admin/settings',  30);

-- 2단계 (MariaDB는 같은 테이블을 INSERT ... SELECT 로 참조할 수 있다)
INSERT INTO `MENU` (`MENU_CODE`, `PARENT_ID`, `AREA`, `NAME`, `PATH`, `SORT_ORDER`)
SELECT c.code, p.MENU_ID, c.area, c.name, c.path, c.sort_order
FROM (
    SELECT 'ST-03' AS code, 'ST-01' AS parent, 'USER' AS area, '챕터 학습' AS name, '/student/chapters/:chapterId' AS path, 10 AS sort_order
    UNION ALL SELECT 'ST-04', 'ST-01', 'USER', '문제 풀이', '/student/chapters/:chapterId/quiz', 20
    UNION ALL SELECT 'ST-05', 'ST-06', 'USER', '풀이 결과', '/student/results/:attemptId', 10
    UNION ALL SELECT 'AD-01', 'ADG-CONTENT',  'ADMIN', '학습 정보 목록',      '/admin/contents',  10
    UNION ALL SELECT 'AD-02', 'ADG-CONTENT',  'ADMIN', '과목·교과서·챕터',     '/admin/subjects',  20
    UNION ALL SELECT 'AD-06', 'ADG-SCHEDULE', 'ADMIN', '일일 학습 스케줄',     '/admin/schedules', 10
    UNION ALL SELECT 'AD-07', 'ADG-SYSTEM',   'ADMIN', '서비스 설정',         '/admin/settings',  10
    UNION ALL SELECT 'AD-11', 'ADG-SYSTEM',   'ADMIN', '공휴일 관리',         '/admin/holidays',  20
    UNION ALL SELECT 'AD-12', 'ADG-SYSTEM',   'ADMIN', '사용자 관리',         '/admin/users',     30
) c
JOIN `MENU` p ON p.MENU_CODE = c.parent;

-- 3단계
INSERT INTO `MENU` (`MENU_CODE`, `PARENT_ID`, `AREA`, `NAME`, `PATH`, `SORT_ORDER`)
SELECT 'AD-03', p.MENU_ID, 'ADMIN', '콘텐츠 편집', '/admin/chapters/:chapterId/content', 10
FROM `MENU` p WHERE p.MENU_CODE = 'AD-01';

-- =====================================================================
-- 3. 역할별 메뉴 권한 (접근·조회·등록·수정·삭제)
-- =====================================================================
INSERT INTO `ROLE_MENU_PERMISSION` (`ROLE`, `MENU_ID`, `CAN_ACCESS`, `CAN_READ`, `CAN_CREATE`, `CAN_UPDATE`, `CAN_DELETE`)
SELECT r.role, m.MENU_ID, 1, 1, r.c, r.u, r.d
FROM (
    -- 학생: 조회 위주, 답안 제출(ST-04), 학생 정보·수강 과목·보호자 연결(ST-07), 일정(ST-08)만 쓰기
    SELECT 'STUDENT' AS role, 'ST-01' AS code, 0 AS c, 0 AS u, 0 AS d
    UNION ALL SELECT 'STUDENT', 'ST-02', 0, 0, 0
    UNION ALL SELECT 'STUDENT', 'ST-03', 0, 0, 0
    UNION ALL SELECT 'STUDENT', 'ST-04', 1, 0, 0
    UNION ALL SELECT 'STUDENT', 'ST-05', 0, 0, 0
    UNION ALL SELECT 'STUDENT', 'ST-06', 0, 0, 0
    UNION ALL SELECT 'STUDENT', 'ST-07', 1, 1, 1
    UNION ALL SELECT 'STUDENT', 'ST-08', 1, 1, 1
    -- 학부모: 결과는 조회만, 연결·계정 설정은 쓰기
    UNION ALL SELECT 'PARENT', 'PA-01', 0, 0, 0
    UNION ALL SELECT 'PARENT', 'PA-03', 1, 1, 1
) r
JOIN `MENU` m ON m.MENU_CODE = r.code;

-- 관리자: 관리자 메뉴 전체
INSERT INTO `ROLE_MENU_PERMISSION` (`ROLE`, `MENU_ID`, `CAN_ACCESS`, `CAN_READ`, `CAN_CREATE`, `CAN_UPDATE`, `CAN_DELETE`)
SELECT 'ADMIN', m.MENU_ID, 1, 1, 1, 1, 1 FROM `MENU` m WHERE m.AREA = 'ADMIN';

-- =====================================================================
-- 4. 서비스 설정 (필수 구성 기준: 10_dailystudy기획 5장 파일럿 기준안)
-- =====================================================================
INSERT INTO `SERVICE_SETTING` (`SETTING_KEY`, `SETTING_VALUE`, `DESCRIPTION`) VALUES
    ('MAINTENANCE_MODE',       'false',      '점검 모드. true 이면 학생·학부모에게 점검 화면을 보여준다'),
    ('SIGNUP_ENABLED',         'true',       '학생·학부모 회원가입 허용'),
    ('TIMEZONE',               'Asia/Seoul', '오늘 날짜·공개 시간 판단 기준 시간대'),
    ('MIN_MATERIALS',          '1',          '필수 구성: 학습자료 최소 건수'),
    ('MIN_CHECK_QUESTIONS',    '1',          '필수 구성: 기초 확인 문제 최소 문항 수'),
    ('MIN_BASIC_QUESTIONS',    '5',          '필수 구성: 기본 문제 최소 문항 수'),
    ('MIN_ADVANCED_QUESTIONS', '3',          '필수 구성: 심화 문제 최소 문항 수');

-- =====================================================================
-- 5. 공휴일 2026~2027 (관공서의 공휴일에 관한 규정 기준, 대체공휴일 포함)
--   2026년부터 노동절(5/1)·제헌절(7/17)이 공휴일에 포함된다.
--   2027-05-03(노동절 대체), 2027-07-19(제헌절 대체)는 공개 자료 간 차이가 있어
--   인사혁신처 고시로 최종 확인 후 AD-11(공휴일 관리)에서 조정한다.
-- =====================================================================
INSERT INTO `HOLIDAY` (`HOLIDAY_DATE`, `NAME`, `HOLIDAY_TYPE`) VALUES
    ('2026-01-01', '신정', 'LEGAL'),
    ('2026-02-16', '설날 연휴', 'LEGAL'),
    ('2026-02-17', '설날', 'LEGAL'),
    ('2026-02-18', '설날 연휴', 'LEGAL'),
    ('2026-03-01', '삼일절', 'LEGAL'),
    ('2026-03-02', '대체공휴일(삼일절)', 'LEGAL'),
    ('2026-05-01', '노동절', 'LEGAL'),
    ('2026-05-05', '어린이날', 'LEGAL'),
    ('2026-05-24', '부처님오신날', 'LEGAL'),
    ('2026-05-25', '대체공휴일(부처님오신날)', 'LEGAL'),
    ('2026-06-03', '제9회 전국동시지방선거', 'TEMPORARY'),
    ('2026-06-06', '현충일', 'LEGAL'),
    ('2026-07-17', '제헌절', 'LEGAL'),
    ('2026-08-15', '광복절', 'LEGAL'),
    ('2026-08-17', '대체공휴일(광복절)', 'LEGAL'),
    ('2026-09-24', '추석 연휴', 'LEGAL'),
    ('2026-09-25', '추석', 'LEGAL'),
    ('2026-09-26', '추석 연휴', 'LEGAL'),
    ('2026-10-03', '개천절', 'LEGAL'),
    ('2026-10-05', '대체공휴일(개천절)', 'LEGAL'),
    ('2026-10-09', '한글날', 'LEGAL'),
    ('2026-12-25', '성탄절', 'LEGAL'),

    ('2027-01-01', '신정', 'LEGAL'),
    ('2027-02-06', '설날 연휴', 'LEGAL'),
    ('2027-02-07', '설날', 'LEGAL'),
    ('2027-02-08', '설날 연휴', 'LEGAL'),
    ('2027-02-09', '대체공휴일(설날)', 'LEGAL'),
    ('2027-03-01', '삼일절', 'LEGAL'),
    ('2027-05-01', '노동절', 'LEGAL'),
    ('2027-05-03', '대체공휴일(노동절)', 'LEGAL'),
    ('2027-05-05', '어린이날', 'LEGAL'),
    ('2027-05-13', '부처님오신날', 'LEGAL'),
    ('2027-06-06', '현충일', 'LEGAL'),
    ('2027-07-17', '제헌절', 'LEGAL'),
    ('2027-07-19', '대체공휴일(제헌절)', 'LEGAL'),
    ('2027-08-15', '광복절', 'LEGAL'),
    ('2027-08-16', '대체공휴일(광복절)', 'LEGAL'),
    ('2027-09-14', '추석 연휴', 'LEGAL'),
    ('2027-09-15', '추석', 'LEGAL'),
    ('2027-09-16', '추석 연휴', 'LEGAL'),
    ('2027-10-03', '개천절', 'LEGAL'),
    ('2027-10-04', '대체공휴일(개천절)', 'LEGAL'),
    ('2027-10-09', '한글날', 'LEGAL'),
    ('2027-10-11', '대체공휴일(한글날)', 'LEGAL'),
    ('2027-12-25', '성탄절', 'LEGAL'),
    ('2027-12-27', '대체공휴일(성탄절)', 'LEGAL');
