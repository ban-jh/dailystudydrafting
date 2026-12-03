# -*- coding: utf-8 -*-
"""DAILY STUDY 파일럿 ERD 생성기.

논리 모델(엔터티·관계)을 기준으로 물리 정보(테이블명, 컬럼명, 타입, 키, NULL, 기본값, 인덱스)를
한 곳에 정의하고 아래 세 파일을 만든다. 영문은 모두 대문자로 쓴다.

- ERD.md   : MERMAID ERD(전체 개요 + 영역별 상세)와 테이블 정의서
- ERD.html : 브라우저로 보는 ERD
- DDL.sql  : MARIADB CREATE TABLE / 인덱스 / FK

실행: python -X utf8 gen_erd.py
"""
import os, html

HERE = os.path.dirname(os.path.abspath(__file__))


class C:
    """컬럼 정의."""
    def __init__(self, name, typ, logical, key='', null=False, default=None, ref=None, note=''):
        self.name, self.typ, self.logical, self.key = name, typ, logical, key
        self.null, self.default, self.ref, self.note = null, default, ref, note


class T:
    """엔터티(테이블) 정의."""
    def __init__(self, name, logical, area, desc, cols, uniques=(), indexes=(), common=True):
        self.name, self.logical, self.area, self.desc = name, logical, area, desc
        self.cols, self.uniques, self.indexes, self.common = cols, list(uniques), list(indexes), common


PK = lambda name, logical: C(name, 'BIGINT', logical, 'PK', default='AUTO_INCREMENT')
USE_YN = C('USE_YN', 'CHAR(1)', '사용 여부', default="'Y'", note='Y / N')
SORT = C('SORT_ORDER', 'INT', '정렬 순서', default='0')

AREAS = [
    ('ACCOUNT', '계정·권한'),
    ('CONTENT', '학습 콘텐츠'),
    ('SCHEDULE', '스케줄'),
    ('ATTEMPT', '풀이 기록'),
    ('OPERATION', '운영'),
]

# ------------------------------------------------------------------ 엔터티
TABLES = [
    # ---------------- 계정·권한
    T('USER', '사용자', 'ACCOUNT', '학생·학부모·관리자 계정. 로그인 아이디는 이메일', [
        PK('USER_ID', '사용자 ID'),
        C('LOGIN_ID', 'VARCHAR(100)', '로그인 아이디', 'UK', note='이메일과 같은 값'),
        C('EMAIL', 'VARCHAR(255)', '이메일', 'UK', note='인증·비밀번호 재설정'),
        C('PASSWORD_HASH', 'VARCHAR(100)', '비밀번호 해시', note='BCRYPT'),
        C('NAME', 'VARCHAR(50)', '이름'),
        C('PHONE', 'VARCHAR(20)', '연락처', null=True, note='학부모 필수'),
        C('ROLE', 'VARCHAR(20)', '역할', note='STUDENT / PARENT / ADMIN'),
        C('STATUS', 'VARCHAR(20)', '계정 상태', default="'ACTIVE'", note='ACTIVE / CONSENT_PENDING / SUSPENDED / WITHDRAWN'),
        C('TERMS_AGREED_AT', 'DATETIME', '약관 동의 일시'),
        C('LAST_LOGIN_AT', 'DATETIME', '최종 로그인 일시', null=True),
        C('WITHDRAWN_AT', 'DATETIME', '탈퇴 일시', null=True),
    ], indexes=[('IX_USER_ROLE_STATUS', 'ROLE, STATUS')]),

    T('STUDENT_PROFILE', '학생 프로필', 'ACCOUNT', '학생 학교·학년 정보(사용자와 1:1)', [
        C('USER_ID', 'BIGINT', '사용자 ID', 'PK,FK', ref='USER.USER_ID'),
        C('BIRTH_DATE', 'DATE', '생년월일', note='만 14세 미만 판정'),
        C('SCHOOL_NAME', 'VARCHAR(100)', '학교명'),
        C('SCHOOL_LEVEL', 'VARCHAR(20)', '학교급', note='MIDDLE / HIGH'),
        C('GRADE', 'VARCHAR(20)', '학년', note='MIDDLE_1~3 / HIGH_1~3'),
    ]),

    T('STUDENT_COURSE', '수강 과목', 'ACCOUNT', '학생이 고른 과목과 교과서. 과목당 교과서 1개, 학년 변경 시 삭제', [
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'PK,FK', ref='USER.USER_ID'),
        C('SUBJECT_ID', 'BIGINT', '과목 ID', 'PK,FK', ref='SUBJECT.SUBJECT_ID', note='학생 학년의 과목만'),
        C('TEXTBOOK_ID', 'BIGINT', '교과서 ID', 'FK', null=True, ref='TEXTBOOK.TEXTBOOK_ID', note='NULL = 공통(교과서 없는 과목)'),
    ]),

    T('GUARDIAN_LINK', '보호자 연결', 'ACCOUNT', '학생-학부모 연결과 14세 미만 보호자 동의', [
        PK('LINK_ID', '연결 ID'),
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'FK,UK', ref='USER.USER_ID'),
        C('PARENT_ID', 'BIGINT', '학부모 ID', 'FK,UK', ref='USER.USER_ID'),
        C('STATUS', 'VARCHAR(20)', '연결 상태', default="'PENDING'", note='PENDING / LINKED / REJECTED / UNLINKED'),
        C('CONSENT_GIVEN_AT', 'DATETIME', '보호자 동의 일시', null=True),
        C('LINKED_AT', 'DATETIME', '연결 일시', null=True),
        C('UNLINKED_AT', 'DATETIME', '해제 일시', null=True),
    ], uniques=[('UK_GUARDIAN_LINK', 'STUDENT_ID, PARENT_ID')], indexes=[('IX_GUARDIAN_LINK_PARENT', 'PARENT_ID, STATUS')]),

    T('LINK_CODE', '연결 코드', 'ACCOUNT', '학생당 1개, 재발급 시 갱신, 24시간 유효', [
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'PK,FK', ref='USER.USER_ID'),
        C('CODE', 'CHAR(8)', '연결 코드', 'UK'),
        C('EXPIRES_AT', 'DATETIME', '만료 일시', note='발급 후 24시간'),
    ]),

    T('MENU', '메뉴', 'ACCOUNT', '화면 메뉴 트리. 파일럿은 시드로만 관리(AD-09는 2차)', [
        PK('MENU_ID', '메뉴 ID'),
        C('MENU_CODE', 'VARCHAR(20)', '메뉴 코드', 'UK', note='화면 ID'),
        C('PARENT_ID', 'BIGINT', '상위 메뉴 ID', 'FK', null=True, ref='MENU.MENU_ID'),
        C('AREA', 'VARCHAR(10)', '영역', note='USER / ADMIN'),
        C('NAME', 'VARCHAR(50)', '메뉴명'),
        C('PATH', 'VARCHAR(200)', '경로'),
        SORT, USE_YN,
    ]),

    T('ROLE_MENU_PERMISSION', '역할별 메뉴 권한', 'ACCOUNT', '역할 × 메뉴 권한. 파일럿은 시드로만 관리(AD-10은 2차)', [
        C('ROLE', 'VARCHAR(20)', '역할', 'PK'),
        C('MENU_ID', 'BIGINT', '메뉴 ID', 'PK,FK', ref='MENU.MENU_ID'),
        C('CAN_ACCESS', 'TINYINT(1)', '접근 권한', default='0'),
        C('CAN_READ', 'TINYINT(1)', '조회 권한', default='0'),
        C('CAN_CREATE', 'TINYINT(1)', '등록 권한', default='0'),
        C('CAN_UPDATE', 'TINYINT(1)', '수정 권한', default='0'),
        C('CAN_DELETE', 'TINYINT(1)', '삭제 권한', default='0'),
    ]),

    T('COMMON_CODE_GROUP', '공통코드 그룹', 'ACCOUNT', '상태값 코드 그룹. 파일럿은 시드로만 관리(AD-08은 2차)', [
        C('GROUP_CODE', 'VARCHAR(50)', '그룹 코드', 'PK'),
        C('GROUP_NAME', 'VARCHAR(100)', '그룹명'),
        USE_YN,
    ]),

    T('COMMON_CODE', '공통코드', 'ACCOUNT', '그룹별 코드값', [
        C('GROUP_CODE', 'VARCHAR(50)', '그룹 코드', 'PK,FK', ref='COMMON_CODE_GROUP.GROUP_CODE'),
        C('CODE', 'VARCHAR(50)', '코드', 'PK'),
        C('DISPLAY_NAME', 'VARCHAR(100)', '표시명'),
        SORT, USE_YN,
    ]),

    # ---------------- 학습 콘텐츠
    T('SUBJECT', '과목', 'CONTENT', '학교급·학년별 과목', [
        PK('SUBJECT_ID', '과목 ID'),
        C('NAME', 'VARCHAR(50)', '과목명'),
        C('SCHOOL_LEVEL', 'VARCHAR(20)', '학교급'),
        C('GRADE', 'VARCHAR(20)', '학년'),
        SORT, USE_YN,
    ], indexes=[('IX_SUBJECT_GRADE', 'SCHOOL_LEVEL, GRADE, SORT_ORDER')]),

    T('TEXTBOOK', '교과서', 'CONTENT', '과목별 출판사 교과서', [
        PK('TEXTBOOK_ID', '교과서 ID'),
        C('SUBJECT_ID', 'BIGINT', '과목 ID', 'FK', ref='SUBJECT.SUBJECT_ID'),
        C('PUBLISHER', 'VARCHAR(50)', '출판사'),
        C('NAME', 'VARCHAR(100)', '교과서명'),
        SORT, USE_YN,
    ]),

    T('CHAPTER', '챕터', 'CONTENT', '교과서 단원. 교과서가 NULL이면 과목 공통', [
        PK('CHAPTER_ID', '챕터 ID'),
        C('SUBJECT_ID', 'BIGINT', '과목 ID', 'FK', ref='SUBJECT.SUBJECT_ID'),
        C('TEXTBOOK_ID', 'BIGINT', '교과서 ID', 'FK', null=True, ref='TEXTBOOK.TEXTBOOK_ID', note='NULL = 공통'),
        C('TITLE', 'VARCHAR(200)', '챕터명'),
        C('DESCRIPTION', 'VARCHAR(1000)', '설명', null=True),
        C('SORT_ORDER', 'INT', '정렬 순서', default='0', note='교과서 안 단원 순서'),
        USE_YN,
        C('CURRICULUM_VERSION', 'VARCHAR(20)', '교육과정 버전', null=True),
        C('ACHIEVEMENT_CODE', 'VARCHAR(50)', '성취기준 코드', null=True),
    ], indexes=[('IX_CHAPTER_SUBJECT_TEXTBOOK', 'SUBJECT_ID, TEXTBOOK_ID, SORT_ORDER')]),

    T('CONTENT_PACKAGE', '콘텐츠 묶음', 'CONTENT', '챕터 단위 콘텐츠 버전. 학생 제공 = IS_CURRENT_APPROVED 1 + APPROVED', [
        PK('PACKAGE_ID', '콘텐츠 묶음 ID'),
        C('CHAPTER_ID', 'BIGINT', '챕터 ID', 'FK,UK', ref='CHAPTER.CHAPTER_ID'),
        C('VERSION', 'INT', '버전', 'UK', note='챕터 안에서 1부터 증가'),
        C('SOURCE_TYPE', 'VARCHAR(20)', '작성 방식', note='AI / MANUAL'),
        C('COMPLETENESS', 'VARCHAR(20)', '필수 구성 상태', default="'INCOMPLETE'", note='INCOMPLETE / COMPLETE, 저장 시 자동 계산'),
        C('MISSING_ITEMS', 'JSON', '누락 항목', null=True),
        C('REVIEW_STATUS', 'VARCHAR(20)', '검수 상태', default="'DRAFT'", note='DRAFT / REVIEW_PENDING / APPROVED / REJECTED / SUSPENDED'),
        C('APPROVED_BY', 'BIGINT', '승인자 ID', 'FK', null=True, ref='USER.USER_ID'),
        C('APPROVED_AT', 'DATETIME', '승인 일시', null=True),
        C('IS_CURRENT_APPROVED', 'TINYINT(1)', '현재 제공 버전 여부', default='0', note='챕터별 1건만 1(서비스에서 보장)'),
    ], uniques=[('UK_CONTENT_PACKAGE_VERSION', 'CHAPTER_ID, VERSION')],
       indexes=[('IX_CONTENT_PACKAGE_CURRENT', 'CHAPTER_ID, IS_CURRENT_APPROVED'), ('IX_CONTENT_PACKAGE_STATUS', 'REVIEW_STATUS')]),

    T('MATERIAL', '학습자료', 'CONTENT', '콘텐츠 묶음의 학습자료(마크다운 + LATEX)', [
        PK('MATERIAL_ID', '학습자료 ID'),
        C('PACKAGE_ID', 'BIGINT', '콘텐츠 묶음 ID', 'FK', ref='CONTENT_PACKAGE.PACKAGE_ID'),
        C('TITLE', 'VARCHAR(200)', '제목'),
        C('BODY_MD', 'MEDIUMTEXT', '본문', note='MARKDOWN + LATEX'),
        C('SOURCE', 'VARCHAR(500)', '출처'),
        SORT,
    ]),

    T('QUESTION', '문항', 'CONTENT', '기초 확인·기본·심화 문항', [
        PK('QUESTION_ID', '문항 ID'),
        C('PACKAGE_ID', 'BIGINT', '콘텐츠 묶음 ID', 'FK', ref='CONTENT_PACKAGE.PACKAGE_ID'),
        C('QUESTION_SET', 'VARCHAR(20)', '문항 세트', note='CHECK / BASIC / ADVANCED'),
        C('QUESTION_TYPE', 'VARCHAR(20)', '문항 유형', note='MULTIPLE_CHOICE / SHORT_ANSWER'),
        C('BODY_MD', 'TEXT', '문제'),
        C('ANSWER_TEXT', 'VARCHAR(200)', '단답 정답', null=True),
        C('EXPLANATION_MD', 'TEXT', '해설'),
        C('DIFFICULTY', 'TINYINT', '난이도', null=True),
        C('SOURCE', 'VARCHAR(500)', '출처'),
        SORT,
    ], indexes=[('IX_QUESTION_PACKAGE_SET', 'PACKAGE_ID, QUESTION_SET, SORT_ORDER')]),

    T('QUESTION_CHOICE', '선택지', 'CONTENT', '객관식 선택지. 정답(IS_CORRECT 1)은 정확히 1개', [
        PK('CHOICE_ID', '선택지 ID'),
        C('QUESTION_ID', 'BIGINT', '문항 ID', 'FK', ref='QUESTION.QUESTION_ID'),
        C('LABEL', 'VARCHAR(5)', '번호', note='①~⑤'),
        C('BODY_MD', 'TEXT', '내용'),
        C('IS_CORRECT', 'TINYINT(1)', '정답 여부', default='0'),
        SORT,
    ]),

    T('ATTACHMENT', '첨부파일', 'CONTENT', '학습자료·문항 이미지. OWNER_TYPE + OWNER_ID 다형 참조(FK 없음)', [
        PK('ATTACHMENT_ID', '첨부파일 ID'),
        C('OWNER_TYPE', 'VARCHAR(20)', '소유 유형', note='MATERIAL / QUESTION'),
        C('OWNER_ID', 'BIGINT', '소유 ID', note='MATERIAL_ID 또는 QUESTION_ID'),
        C('FILE_PATH', 'VARCHAR(500)', '파일 경로'),
        C('MIME_TYPE', 'VARCHAR(100)', 'MIME 유형', note='이미지만'),
        C('SIZE', 'INT', '파일 크기', note='BYTE, 최대 5MB'),
        C('ALT_TEXT', 'VARCHAR(500)', '대체 텍스트', null=True),
    ], indexes=[('IX_ATTACHMENT_OWNER', 'OWNER_TYPE, OWNER_ID')]),

    T('CONTENT_REVIEW', '검수 이력', 'CONTENT', '검수 요청·승인·반려·중지·재개 기록', [
        PK('REVIEW_ID', '검수 이력 ID'),
        C('PACKAGE_ID', 'BIGINT', '콘텐츠 묶음 ID', 'FK', ref='CONTENT_PACKAGE.PACKAGE_ID'),
        C('ACTION', 'VARCHAR(20)', '처리', note='SUBMIT / APPROVE / REJECT / SUSPEND / RESUME'),
        C('COMMENT', 'VARCHAR(1000)', '의견', null=True, note='반려 시 필수'),
        C('REVIEWER_ID', 'BIGINT', '처리자 ID', 'FK', ref='USER.USER_ID'),
        C('REVIEWED_AT', 'DATETIME', '처리 일시'),
    ]),

    T('AI_GENERATION_JOB', 'AI 생성 작업', 'CONTENT', '챕터 단위 AI 초안 생성 요청과 결과', [
        PK('JOB_ID', '작업 ID'),
        C('CHAPTER_ID', 'BIGINT', '챕터 ID', 'FK', ref='CHAPTER.CHAPTER_ID'),
        C('REQUESTED_BY', 'BIGINT', '요청자 ID', 'FK', ref='USER.USER_ID'),
        C('REQUEST_PARAMS', 'JSON', '요청 조건', note='수량, 범위 메모'),
        C('STATUS', 'VARCHAR(20)', '작업 상태', default="'QUEUED'", note='QUEUED / GENERATING / GENERATED / FAILED'),
        C('MODEL_NAME', 'VARCHAR(100)', '모델명', null=True),
        C('PROMPT_VERSION', 'VARCHAR(20)', '프롬프트 버전', null=True),
        C('RESULT_PACKAGE_ID', 'BIGINT', '결과 콘텐츠 묶음 ID', 'FK', null=True, ref='CONTENT_PACKAGE.PACKAGE_ID'),
        C('ERROR_MESSAGE', 'VARCHAR(1000)', '오류 메시지', null=True),
        C('STARTED_AT', 'DATETIME', '시작 일시', null=True),
        C('FINISHED_AT', 'DATETIME', '종료 일시', null=True),
    ], indexes=[('IX_AI_GENERATION_JOB_STATUS', 'STATUS')]),

    # ---------------- 스케줄
    T('SCHEDULE_DAY', '일일 스케줄', 'SCHEDULE', '날짜 × 학교급 × 학년 편성 단위', [
        PK('SCHEDULE_DAY_ID', '일일 스케줄 ID'),
        C('STUDY_DATE', 'DATE', '학습일', 'UK'),
        C('SCHOOL_LEVEL', 'VARCHAR(20)', '학교급', 'UK'),
        C('GRADE', 'VARCHAR(20)', '학년', 'UK'),
        C('STATUS', 'VARCHAR(20)', '게시 상태', default="'DRAFT'", note='DRAFT / PUBLISHED / CANCELED'),
        C('PUBLISH_TIME', 'TIME', '공개 시각', default="'00:00:00'"),
        C('PUBLISHED_BY', 'BIGINT', '게시자 ID', 'FK', null=True, ref='USER.USER_ID'),
        C('PUBLISHED_AT', 'DATETIME', '게시 일시', null=True),
    ], uniques=[('UK_SCHEDULE_DAY', 'STUDY_DATE, SCHOOL_LEVEL, GRADE')],
       indexes=[('IX_SCHEDULE_DAY_DATE', 'STUDY_DATE, GRADE, STATUS')]),

    T('SCHEDULE_ITEM', '스케줄 항목', 'SCHEDULE', '날짜에 배정한 챕터. 학생에게는 챕터의 현재 승인 버전을 보여 줌', [
        PK('SCHEDULE_ITEM_ID', '스케줄 항목 ID'),
        C('SCHEDULE_DAY_ID', 'BIGINT', '일일 스케줄 ID', 'FK', ref='SCHEDULE_DAY.SCHEDULE_DAY_ID'),
        C('PACKAGE_ID', 'BIGINT', '콘텐츠 묶음 ID', 'FK', ref='CONTENT_PACKAGE.PACKAGE_ID', note='배정 시점 승인 버전'),
        C('CHAPTER_ID', 'BIGINT', '챕터 ID', 'FK', ref='CHAPTER.CHAPTER_ID'),
        SORT,
    ], indexes=[('IX_SCHEDULE_ITEM_DAY', 'SCHEDULE_DAY_ID, SORT_ORDER')]),

    T('HOLIDAY', '공휴일', 'SCHEDULE', '법정 공휴일과 임시 휴무일', [
        PK('HOLIDAY_ID', '공휴일 ID'),
        C('HOLIDAY_DATE', 'DATE', '날짜', 'UK'),
        C('NAME', 'VARCHAR(50)', '공휴일명'),
        C('HOLIDAY_TYPE', 'VARCHAR(20)', '유형', note='LEGAL / TEMPORARY'),
        C('APPLY_YN', 'CHAR(1)', '적용 여부', default="'Y'"),
    ]),

    T('STUDENT_EVENT', '학생 일정', 'SCHEDULE', '방학·학교 휴일·시험. 방학 중에도 학습은 계속하고 안내만', [
        PK('EVENT_ID', '일정 ID'),
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'FK', ref='USER.USER_ID'),
        C('EVENT_TYPE', 'VARCHAR(20)', '일정 유형', note='VACATION / SCHOOL_HOLIDAY / MIDTERM / FINAL'),
        C('TITLE', 'VARCHAR(100)', '일정명'),
        C('START_DATE', 'DATE', '시작일'),
        C('END_DATE', 'DATE', '종료일'),
        C('SUBJECTS', 'JSON', '시험 과목', null=True, note='SUBJECT_ID 목록'),
    ], indexes=[('IX_STUDENT_EVENT_PERIOD', 'STUDENT_ID, START_DATE, END_DATE')]),

    T('SCHEDULE_OVERRIDE', '개인 학습일 조정', 'SCHEDULE', '학생별 학습일 이동. 되돌리기 = 행 삭제, 학년 변경 시 다른 학년 항목 삭제', [
        PK('OVERRIDE_ID', '조정 ID'),
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'FK,UK', ref='USER.USER_ID'),
        C('SCHEDULE_ITEM_ID', 'BIGINT', '스케줄 항목 ID', 'FK,UK', ref='SCHEDULE_ITEM.SCHEDULE_ITEM_ID'),
        C('ORIGINAL_DATE', 'DATE', '원래 날짜'),
        C('MOVED_DATE', 'DATE', '옮긴 날짜'),
    ], uniques=[('UK_SCHEDULE_OVERRIDE', 'STUDENT_ID, SCHEDULE_ITEM_ID')],
       indexes=[('IX_SCHEDULE_OVERRIDE_MOVED', 'STUDENT_ID, MOVED_DATE')]),

    # ---------------- 풀이 기록
    T('QUIZ_ATTEMPT', '풀이', 'ATTEMPT', '세트 단위 제출과 점수. 완료 판정 = 그 스케줄 항목으로 BASIC 제출', [
        PK('ATTEMPT_ID', '풀이 ID'),
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'FK,UK', ref='USER.USER_ID'),
        C('CHAPTER_ID', 'BIGINT', '챕터 ID', 'FK', ref='CHAPTER.CHAPTER_ID'),
        C('PACKAGE_ID', 'BIGINT', '콘텐츠 묶음 ID', 'FK', ref='CONTENT_PACKAGE.PACKAGE_ID', note='제출 당시 버전'),
        C('QUESTION_SET', 'VARCHAR(20)', '문항 세트', note='BASIC / ADVANCED'),
        C('SCHEDULE_ITEM_ID', 'BIGINT', '스케줄 항목 ID', 'FK', null=True, ref='SCHEDULE_ITEM.SCHEDULE_ITEM_ID', note='오늘의 학습에서 시작한 경우, 완료 판정 기준'),
        C('TOTAL_COUNT', 'INT', '전체 문항 수'),
        C('CORRECT_COUNT', 'INT', '맞힌 문항 수'),
        C('SCORE', 'INT', '점수', note='0~100'),
        C('IDEMPOTENCY_KEY', 'VARCHAR(64)', '중복 제출 키', 'UK'),
        C('SUBMITTED_AT', 'DATETIME', '제출 일시'),
    ], uniques=[('UK_QUIZ_ATTEMPT_IDEMPOTENCY', 'STUDENT_ID, IDEMPOTENCY_KEY')],
       indexes=[('IX_QUIZ_ATTEMPT_STUDENT', 'STUDENT_ID, SUBMITTED_AT DESC'),
                ('IX_QUIZ_ATTEMPT_ITEM', 'STUDENT_ID, SCHEDULE_ITEM_ID, QUESTION_SET')]),

    T('ATTEMPT_ANSWER', '문항 응답', 'ATTEMPT', '문항별 응답과 정오. 기초 확인은 풀이 없이 저장', [
        PK('ANSWER_ID', '응답 ID'),
        C('ATTEMPT_ID', 'BIGINT', '풀이 ID', 'FK', null=True, ref='QUIZ_ATTEMPT.ATTEMPT_ID', note='기초 확인 문제는 NULL'),
        C('STUDENT_ID', 'BIGINT', '학생 ID', 'FK', ref='USER.USER_ID'),
        C('QUESTION_ID', 'BIGINT', '문항 ID', 'FK', ref='QUESTION.QUESTION_ID'),
        C('SELECTED_CHOICE_ID', 'BIGINT', '선택한 선택지 ID', 'FK', null=True, ref='QUESTION_CHOICE.CHOICE_ID', note='미응답은 NULL'),
        C('ANSWER_TEXT', 'VARCHAR(200)', '단답 응답', null=True),
        C('IS_CORRECT', 'TINYINT(1)', '정답 여부', default='0'),
        C('ANSWERED_AT', 'DATETIME', '응답 일시'),
    ], indexes=[('IX_ATTEMPT_ANSWER_ATTEMPT', 'ATTEMPT_ID'), ('IX_ATTEMPT_ANSWER_STUDENT_QUESTION', 'STUDENT_ID, QUESTION_ID')]),

    # ---------------- 운영
    T('SERVICE_SETTING', '서비스 설정', 'OPERATION', '점검 모드, 가입 허용, 필수 구성 기준 등', [
        C('SETTING_KEY', 'VARCHAR(50)', '설정 키', 'PK', note='MAINTENANCE_MODE, SIGNUP_ENABLED, TIMEZONE, MIN_*_QUESTIONS'),
        C('SETTING_VALUE', 'VARCHAR(500)', '설정값'),
        C('DESCRIPTION', 'VARCHAR(200)', '설명', null=True),
    ]),

    T('SETTING_HISTORY', '설정 변경 이력', 'OPERATION', '서비스 설정 변경 자동 기록', [
        PK('HISTORY_ID', '이력 ID'),
        C('SETTING_KEY', 'VARCHAR(50)', '설정 키', 'FK', ref='SERVICE_SETTING.SETTING_KEY'),
        C('BEFORE_VALUE', 'VARCHAR(500)', '변경 전 값', null=True),
        C('AFTER_VALUE', 'VARCHAR(500)', '변경 후 값'),
        C('CHANGED_BY', 'BIGINT', '변경자 ID', 'FK', ref='USER.USER_ID'),
        C('CHANGED_AT', 'DATETIME', '변경 일시'),
    ]),

    T('NOTICE', '공지', 'OPERATION', '서비스 공지', [
        PK('NOTICE_ID', '공지 ID'),
        C('TITLE', 'VARCHAR(200)', '제목'),
        C('BODY', 'TEXT', '내용'),
        C('STATUS', 'VARCHAR(20)', '공지 상태', default="'DRAFT'", note='DRAFT / PUBLISHED / ENDED'),
        C('START_AT', 'DATETIME', '게시 시작 일시', null=True),
        C('END_AT', 'DATETIME', '게시 종료 일시', null=True),
    ]),

    T('AUDIT_LOG', '감사 로그', 'OPERATION', '승인·반려·게시·취소·권한 변경 등 관리자 행위 기록', [
        PK('LOG_ID', '로그 ID'),
        C('ACTOR_ID', 'BIGINT', '행위자 ID', 'FK', ref='USER.USER_ID'),
        C('ACTION', 'VARCHAR(50)', '행위'),
        C('TARGET_TYPE', 'VARCHAR(50)', '대상 유형'),
        C('TARGET_ID', 'BIGINT', '대상 ID', null=True),
        C('BEFORE_JSON', 'JSON', '변경 전', null=True),
        C('AFTER_JSON', 'JSON', '변경 후', null=True),
        C('IP', 'VARCHAR(45)', 'IP 주소', null=True),
        C('CREATED_AT', 'DATETIME', '기록 일시', default='CURRENT_TIMESTAMP'),
    ], indexes=[('IX_AUDIT_LOG_ACTOR', 'ACTOR_ID, CREATED_AT'), ('IX_AUDIT_LOG_TARGET', 'TARGET_TYPE, TARGET_ID')], common=False),
]
BY = {t.name: t for t in TABLES}

# ------------------------------------------------------------------ 관계 (논리)
# (부모, 기호, 자식, 관계명, 관리자 참조 여부)  기호는 MERMAID 표기, 점선(..)은 FK 없는 논리 관계
RELS = [
    ('USER', '||--o|', 'STUDENT_PROFILE', '프로필', False),
    ('USER', '||--o{', 'STUDENT_COURSE', '수강', False),
    ('SUBJECT', '||--o{', 'STUDENT_COURSE', '수강 과목', False),
    ('TEXTBOOK', '|o--o{', 'STUDENT_COURSE', '선택 교과서', False),
    ('USER', '||--o{', 'GUARDIAN_LINK', '학생', False),
    ('USER', '||--o{', 'GUARDIAN_LINK', '학부모', False),
    ('USER', '||--o|', 'LINK_CODE', '연결 코드 발급', False),
    ('MENU', '|o--o{', 'MENU', '상위 메뉴', False),
    ('MENU', '||--o{', 'ROLE_MENU_PERMISSION', '권한', False),
    ('COMMON_CODE_GROUP', '||--o{', 'COMMON_CODE', '코드', False),
    ('SUBJECT', '||--o{', 'TEXTBOOK', '교과서', False),
    ('SUBJECT', '||--o{', 'CHAPTER', '챕터', False),
    ('TEXTBOOK', '|o--o{', 'CHAPTER', '단원', False),
    ('CHAPTER', '||--o{', 'CONTENT_PACKAGE', '버전', False),
    ('CONTENT_PACKAGE', '||--o{', 'MATERIAL', '학습자료', False),
    ('CONTENT_PACKAGE', '||--o{', 'QUESTION', '문항', False),
    ('QUESTION', '||--o{', 'QUESTION_CHOICE', '선택지', False),
    ('MATERIAL', '||..o{', 'ATTACHMENT', '이미지', False),
    ('QUESTION', '||..o{', 'ATTACHMENT', '이미지', False),
    ('CONTENT_PACKAGE', '||--o{', 'CONTENT_REVIEW', '검수 이력', False),
    ('CHAPTER', '||--o{', 'AI_GENERATION_JOB', 'AI 생성', False),
    ('CONTENT_PACKAGE', '|o--o{', 'AI_GENERATION_JOB', '생성 결과', False),
    ('SCHEDULE_DAY', '||--o{', 'SCHEDULE_ITEM', '항목', False),
    ('CHAPTER', '||--o{', 'SCHEDULE_ITEM', '배정 챕터', False),
    ('CONTENT_PACKAGE', '||--o{', 'SCHEDULE_ITEM', '배정 버전', False),
    ('USER', '||--o{', 'STUDENT_EVENT', '학생 일정', False),
    ('USER', '||--o{', 'SCHEDULE_OVERRIDE', '학습일 조정', False),
    ('SCHEDULE_ITEM', '||--o{', 'SCHEDULE_OVERRIDE', '조정 대상', False),
    ('USER', '||--o{', 'QUIZ_ATTEMPT', '제출', False),
    ('CHAPTER', '||--o{', 'QUIZ_ATTEMPT', '풀이 챕터', False),
    ('CONTENT_PACKAGE', '||--o{', 'QUIZ_ATTEMPT', '제출 당시 버전', False),
    ('SCHEDULE_ITEM', '|o--o{', 'QUIZ_ATTEMPT', '완료 판정', False),
    ('QUIZ_ATTEMPT', '|o--o{', 'ATTEMPT_ANSWER', '응답', False),
    ('QUESTION', '||--o{', 'ATTEMPT_ANSWER', '응답 문항', False),
    ('QUESTION_CHOICE', '|o--o{', 'ATTEMPT_ANSWER', '선택', False),
    ('USER', '||--o{', 'ATTEMPT_ANSWER', '응답자', False),
    ('SERVICE_SETTING', '||--o{', 'SETTING_HISTORY', '변경 이력', False),
    # 관리자 참조(개요에서는 생략)
    ('USER', '|o--o{', 'CONTENT_PACKAGE', '승인자', True),
    ('USER', '||--o{', 'CONTENT_REVIEW', '처리자', True),
    ('USER', '||--o{', 'AI_GENERATION_JOB', '요청자', True),
    ('USER', '|o--o{', 'SCHEDULE_DAY', '게시자', True),
    ('USER', '||--o{', 'SETTING_HISTORY', '변경자', True),
    ('USER', '||--o{', 'AUDIT_LOG', '행위자', True),
]

COMMON_COLS = [
    C('CREATED_AT', 'DATETIME', '등록 일시', default='CURRENT_TIMESTAMP'),
    C('UPDATED_AT', 'DATETIME', '수정 일시', default='CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP'),
    C('CREATED_BY', 'BIGINT', '등록자 ID', null=True),
    C('UPDATED_BY', 'BIGINT', '수정자 ID', null=True),
]


# ------------------------------------------------------------------ MERMAID
def ent_label(t):
    return f'{t.name}["{t.logical} ({t.name})"]'


def mermaid_entity(t, attrs=True):
    if not attrs:
        return f'    {ent_label(t)}'
    lines = [f'    {ent_label(t)} {{']
    for c in t.cols:
        cm = c.logical + (' · NULL' if c.null else '')
        key = f' {c.key.replace(",", ", ")}' if c.key else ''
        lines.append(f'        {c.typ} {c.name}{key} "{cm}"')
    lines.append('    }')
    return '\n'.join(lines)


def mermaid_rel(r):
    a, sym, b, label, _ = r
    return f'    {a} {sym} {b} : "{label}"'


def overview():
    out = ['erDiagram']
    out += [mermaid_entity(t, attrs=False) for t in TABLES]
    out += [mermaid_rel(r) for r in RELS if not r[4]]
    return '\n'.join(out)


def area_diagram(area):
    own = [t for t in TABLES if t.area == area]
    names = {t.name for t in own}
    rels = [r for r in RELS if r[0] in names or r[2] in names]
    ext = []
    for r in rels:
        for n in (r[0], r[2]):
            if n not in names and n not in ext:
                ext.append(n)
    out = ['erDiagram']
    out += [mermaid_entity(t) for t in own]
    # 다른 영역 엔터티는 PK만 보여 준다
    for n in ext:
        t = BY[n]
        pk = [c for c in t.cols if 'PK' in c.key]
        out.append(f'    {ent_label(t)} {{')
        out += [f'        {c.typ} {c.name} PK "{c.logical}"' for c in pk]
        out.append('    }')
    out += [mermaid_rel(r) for r in rels]
    return '\n'.join(out)


# ------------------------------------------------------------------ DDL
def ddl():
    out = ['-- DAILY STUDY 파일럿 DDL (MARIADB 11). gen_erd.py로 생성. 직접 고치지 말고 gen_erd.py를 고친다.',
           'SET NAMES UTF8MB4;', '']
    fks = []
    for t in TABLES:
        cols = t.cols + (COMMON_COLS if t.common else [])
        lines = []
        for c in cols:
            s = f'    `{c.name}` {c.typ}'
            if c.default == 'AUTO_INCREMENT':
                s += ' NOT NULL AUTO_INCREMENT'
            else:
                s += ' NULL' if c.null else ' NOT NULL'
                if c.default:
                    s += f' DEFAULT {c.default}'
            s += f" COMMENT '{c.logical}" + (f' · {c.note}' if c.note else '') + "'"
            lines.append(s)
            if c.ref:
                rt, rc = c.ref.split('.')
                fks.append((t.name, c.name, rt, rc))
        pk = [c.name for c in t.cols if 'PK' in c.key]
        lines.append(f'    PRIMARY KEY ({", ".join(f"`{n}`" for n in pk)})')
        single_uk = [c.name for c in t.cols if c.key in ('UK',) and not any(c.name in u[1] for u in t.uniques)]
        for n in single_uk:
            lines.append(f'    UNIQUE KEY `UK_{t.name}_{n}` (`{n}`)')
        bq = lambda cs: ', '.join('`' + p.split()[0] + '`' + ''.join(' ' + w for w in p.split()[1:]) for p in cs.split(','))
        for name, cs in t.uniques:
            lines.append(f'    UNIQUE KEY `{name}` ({bq(cs)})')
        for name, cs in t.indexes:
            lines.append(f'    KEY `{name}` ({bq(cs)})')
        out.append(f'CREATE TABLE `{t.name}` (')
        out.append(',\n'.join(lines))
        out.append(f") ENGINE=INNODB DEFAULT CHARSET=UTF8MB4 COLLATE=UTF8MB4_UNICODE_CI COMMENT='{t.logical}';")
        out.append('')
    out.append('-- 외래 키')
    for tn, cn, rt, rc in fks:
        out.append(f'ALTER TABLE `{tn}` ADD CONSTRAINT `FK_{tn}_{cn}` FOREIGN KEY (`{cn}`) REFERENCES `{rt}` (`{rc}`);')
    return '\n'.join(out) + '\n'


# ------------------------------------------------------------------ 문서
def col_table(t):
    rows = ['| 논리명 | 물리명 | 타입 | 키 | NULL | 기본값 | 설명 |', '|---|---|---|---|---|---|---|']
    for c in t.cols:
        ref = f' → {c.ref}' if c.ref else ''
        rows.append(f'| {c.logical} | `{c.name}` | {c.typ} | {c.key.replace(",", ", ")} | {"Y" if c.null else "N"} | '
                    f'{(c.default or "").replace("|", "/")} | {c.note}{ref} |')
    extra = [f'`{n}` ({cs})' for n, cs in t.uniques] + [f'`{n}` ({cs})' for n, cs in t.indexes]
    tail = f'\n\n인덱스·제약: {", ".join(extra)}' if extra else ''
    return '\n'.join(rows) + tail


def build_md():
    out = ['# 15_ERD — DAILY STUDY 파일럿 논리·물리 ERD', '',
           '논리 모델(엔터티·관계)을 기준으로 물리 정보(테이블·컬럼명, 타입, 키, NULL, 기본값, 인덱스)를 함께 적은 ERD다. '
           '기준 문서는 [13_데이터모델.md](../13_데이터모델.md)이고, 이 문서와 `ERD.html`, `DDL.sql`은 `gen_erd.py`가 같은 정의에서 생성한다.', '',
           '## 0. 표기 규칙', '',
           '| 항목 | 규칙 |', '|---|---|',
           '| 엔터티 | `논리명 (물리 테이블명)` 예: 사용자 (USER) |',
           '| 속성 | `타입 물리 컬럼명 키 "논리명"`. NULL 허용 컬럼은 논리명 뒤에 `· NULL` |',
           '| 키 | PK 기본키, FK 외래키, UK 유일키(복합 UK는 구성 컬럼마다 표시) |',
           '| 관계선 | 실선 = FK가 있는 관계, 점선 = FK 없는 논리 관계(ATTACHMENT 다형 참조) |',
           '| 카디널리티 | `\\|\\|` 정확히 1, `\\|o` 0 또는 1, `o{` 0 이상 |',
           '| 영문 | 테이블·컬럼·타입·코드값은 모두 대문자. DB 설정 `LOWER_CASE_TABLE_NAMES`와 맞춰 대문자 이름 그대로 생성한다 |',
           '| 공통 컬럼 | 모든 테이블에 `CREATED_AT`, `UPDATED_AT`(DATETIME), `CREATED_BY`, `UPDATED_BY`(BIGINT NULL)가 있다. 그림·정의서에서는 생략하고 DDL에만 넣는다. AUDIT_LOG는 `CREATED_AT`만 둔다 |',
           '| 저장소 | MARIADB 11, INNODB, UTF8MB4. 인증번호·로그인 실패 횟수·리프레시 토큰은 REDIS(TTL)라 ERD에 없다 |',
           '',
           '## 1. 전체 개요 (논리)', '',
           f'엔터티 {len(TABLES)}개. 관리자 참조 관계(승인자·처리자·요청자·게시자·변경자·행위자 → USER)는 선이 많아 개요에서 빼고 영역별 상세에만 그린다.', '',
           '```mermaid', overview(), '```', '']
    for i, (code, nm) in enumerate(AREAS, start=2):
        own = [t for t in TABLES if t.area == code]
        out += [f'## {i}. {nm} ({code})', '',
                f'엔터티: {", ".join(f"{t.logical}({t.name})" for t in own)}. 다른 영역 엔터티는 PK만 표시한다.', '',
                '```mermaid', area_diagram(code), '```', '']
        for t in own:
            out += [f'### {t.logical} — `{t.name}`', '', t.desc, '', col_table(t), '']
    n = len(AREAS) + 2
    out += [f'## {n}. 물리 설계 메모', '',
            '- PK는 `BIGINT AUTO_INCREMENT`. 복합 PK는 STUDENT_COURSE, ROLE_MENU_PERMISSION, COMMON_CODE.',
            '- `CONTENT_PACKAGE.IS_CURRENT_APPROVED = 1`은 챕터별 1건만 허용한다. MARIADB 부분 유일 인덱스가 없어 승인 트랜잭션에서 보장한다.',
            '- `UK_CONTENT_PACKAGE_VERSION(CHAPTER_ID, VERSION)`은 "챕터 안에서 1부터 증가" 규칙을 DB에서 막기 위해 추가했다.',
            '- ATTACHMENT는 `OWNER_TYPE + OWNER_ID` 다형 참조라 FK를 걸지 않고, 학습자료·문항 삭제 시 서비스에서 함께 정리한다.',
            '- 상태값 컬럼(VARCHAR(20))의 값은 COMMON_CODE에 시드로 등록한다.',
            '- 후속 단계 테이블(WRONG_NOTE, MASTERY_SNAPSHOT, STUDY_PLAN 등)은 [13_데이터모델.md](../13_데이터모델.md) 7장 참고.', '',
            f'## {n + 1}. 수정 방법', '',
            '1. `gen_erd.py`의 `TABLES`(엔터티·컬럼)와 `RELS`(관계)를 고친다.',
            '2. 다시 생성한다.', '', '```powershell', 'python -X utf8 gen_erd.py', '```', '',
            '3. 13_데이터모델.md도 같은 내용으로 맞춘다.', '']
    return '\n'.join(out)


def build_html():
    nav, secs = [], []
    nav.append('<a href="#OVERVIEW">전체 개요</a>')
    secs.append(f'<section id="OVERVIEW"><h2>1. 전체 개요 (논리)</h2><p>엔터티 {len(TABLES)}개. 관리자 참조 관계는 영역별 상세에만 표시</p>'
                f'<div class="mm"><pre class="mermaid">{html.escape(overview())}</pre></div></section>')
    for i, (code, nm) in enumerate(AREAS, start=2):
        own = [t for t in TABLES if t.area == code]
        nav.append(f'<a href="#{code}">{nm}</a>')
        tables = ''
        for t in own:
            rows = ''.join(
                f'<tr><td>{html.escape(c.logical)}</td><td class="m">{c.name}</td><td class="m">{c.typ}</td>'
                f'<td class="k">{c.key.replace(",", ", ")}</td><td>{"Y" if c.null else "N"}</td>'
                f'<td class="m">{html.escape(c.default or "")}</td><td>{html.escape(c.note)}{" → " + c.ref if c.ref else ""}</td></tr>'
                for c in t.cols)
            extra = [f'{n} ({cs})' for n, cs in t.uniques + t.indexes]
            tables += (f'<h3>{t.logical} <span class="m">{t.name}</span></h3><p>{html.escape(t.desc)}</p>'
                       f'<table><tr><th>논리명</th><th>물리명</th><th>타입</th><th>키</th><th>NULL</th><th>기본값</th><th>설명</th></tr>{rows}</table>'
                       + (f'<p class="ix">인덱스·제약: {html.escape(", ".join(extra))}</p>' if extra else ''))
        secs.append(f'<section id="{code}"><h2>{i}. {nm} ({code})</h2>'
                    f'<div class="mm"><pre class="mermaid">{html.escape(area_diagram(code))}</pre></div>{tables}</section>')
    return f'''<!DOCTYPE html>
<html lang="ko"><head><meta charset="UTF-8"><title>DAILY STUDY 파일럿 ERD</title>
<style>
body{{margin:0;font-family:"Pretendard","Malgun Gothic",sans-serif;color:#1f2937;background:#f8fafc}}
header{{position:sticky;top:0;background:#1e3a5f;color:#fff;padding:12px 24px;display:flex;gap:24px;align-items:center;z-index:2}}
header h1{{font-size:18px;margin:0}} header a{{color:#cfe0f5;text-decoration:none;font-size:14px}} header a:hover{{color:#fff}}
main{{padding:16px 24px 64px}} section{{background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:16px 20px;margin-bottom:24px}}
h2{{margin:0 0 8px;font-size:20px;color:#1e3a5f}} h3{{margin:24px 0 4px;font-size:15px}} p{{margin:4px 0;font-size:13px;color:#475569}}
.mm{{cursor:zoom-in;overflow:auto;border:1px solid #e2e8f0;border-radius:6px;background:#fff;padding:8px;margin:8px 0 12px}}
table{{border-collapse:collapse;width:100%;font-size:12.5px;margin-top:6px}} th,td{{border:1px solid #e2e8f0;padding:4px 8px;text-align:left;vertical-align:top}}
th{{background:#f1f5f9}} .m{{font-family:Consolas,monospace}} .k{{font-weight:700;color:#b45309}} .ix{{font-family:Consolas,monospace;font-size:12px}}
.legend{{font-size:13px;line-height:1.7}}
</style></head><body>
<header><h1>DAILY STUDY 파일럿 ERD (논리·물리)</h1>{"".join(nav)}</header>
<main>
<section class="legend"><h2>표기 규칙</h2>
엔터티 = <b>논리명 (물리 테이블명)</b> · 속성 = <b>타입 물리 컬럼명 키 "논리명"</b>(NULL 허용은 "· NULL") · PK 기본키 / FK 외래키 / UK 유일키 ·
실선 = FK 관계, 점선 = FK 없는 논리 관계 · 영문은 모두 대문자 ·
공통 컬럼 CREATED_AT, UPDATED_AT, CREATED_BY, UPDATED_BY는 생략(DDL.sql에 포함) · 그림을 누르면 실제 크기 ↔ 화면 맞춤 전환</section>
{"".join(secs)}
</main>
<script type="module">
import mermaid from "https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs";
import elkLayouts from "https://cdn.jsdelivr.net/npm/@mermaid-js/layout-elk@0/dist/mermaid-layout-elk.esm.min.mjs";
mermaid.registerLayoutLoaders(elkLayouts);
mermaid.initialize({{startOnLoad:false, theme:"default", layout:"elk", elk:{{mergeEdges:false, nodePlacementStrategy:"BRANDES_KOEPF"}},
  securityLevel:"loose", er:{{useMaxWidth:false}}, maxTextSize:200000}});
await mermaid.run();
// 처음에는 화면 폭에 맞추고, 그림을 누르면 실제 크기 ↔ 맞춤을 전환한다
const fit = box => {{ const svg = box.querySelector("svg"); if (!svg) return;
  const w = svg.getBoundingClientRect().width / (parseFloat(svg.style.zoom) || 1);
  svg.style.zoom = Math.min(1, (box.clientWidth - 20) / w); box.dataset.fit = "1"; }};
document.querySelectorAll(".mm").forEach(box => {{ fit(box);
  box.addEventListener("click", () => {{ const svg = box.querySelector("svg");
    if (box.dataset.fit === "1") {{ svg.style.zoom = 1; box.dataset.fit = "0"; }} else fit(box); }}); }});
</script>
</body></html>
'''


if __name__ == '__main__':
    for fn, body in (('ERD.md', build_md()), ('ERD.html', build_html()), ('DDL.sql', ddl())):
        with open(os.path.join(HERE, fn), 'w', encoding='utf-8', newline='\n') as f:
            f.write(body)
    print(f'{len(TABLES)} tables, {len(RELS)} relations -> ERD.md, ERD.html, DDL.sql')
