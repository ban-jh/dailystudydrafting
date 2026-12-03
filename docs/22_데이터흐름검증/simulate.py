# -*- coding: utf-8 -*-
"""Daily Study 파일럿 데이터 흐름 검증 시뮬레이터.

13_데이터모델.md 테이블을 SQLite 메모리 DB로 만들고, 11_화면컨텐츠.md 업무 규칙대로
샘플 데이터를 흘려 보내 화면별 입력·출력과 규칙 위반 여부를 확인한다.
v1.1(2026-12-03): 1차 검증 결과 반영 — 교과서·수강 과목, 항목 기준 완료, 학년 변경 정리,
오늘의 학습 state, 방학(VACATION), PA-01 통합, 화면 22개.

실행: python simulate.py  →  결과.md 생성
"""
import sqlite3, json, os, random, string, hashlib
from datetime import date, datetime, timedelta

TODAY = date(2026, 12, 3)          # 검증 기준일(목)
NOW = datetime(2026, 12, 3, 7, 30)  # 학생이 홈을 여는 시각
random.seed(7)

db = sqlite3.connect(':memory:')
db.row_factory = sqlite3.Row
q = lambda sql, *a: db.execute(sql, a)
one = lambda sql, *a: db.execute(sql, a).fetchone()
allr = lambda sql, *a: db.execute(sql, a).fetchall()

# ---------------------------------------------------------------- 스키마
db.executescript("""
CREATE TABLE user(user_id INTEGER PRIMARY KEY, login_id TEXT UNIQUE, email TEXT UNIQUE, password_hash TEXT,
  name TEXT, phone TEXT, role TEXT, status TEXT, terms_agreed_at TEXT, last_login_at TEXT);
CREATE TABLE student_profile(user_id INTEGER PRIMARY KEY, birth_date TEXT, school_name TEXT, school_level TEXT, grade TEXT);
CREATE TABLE guardian_link(link_id INTEGER PRIMARY KEY, student_id INT, parent_id INT, status TEXT,
  consent_given_at TEXT, linked_at TEXT, UNIQUE(student_id, parent_id));
CREATE TABLE link_code(student_id INTEGER PRIMARY KEY, code TEXT UNIQUE, expires_at TEXT);
CREATE TABLE menu(menu_id INTEGER PRIMARY KEY, menu_code TEXT UNIQUE, area TEXT, name TEXT, path TEXT, use_yn TEXT);
CREATE TABLE role_menu_permission(role TEXT, menu_id INT, can_access INT, can_read INT, can_create INT, can_update INT, can_delete INT,
  PRIMARY KEY(role, menu_id));
CREATE TABLE subject(subject_id INTEGER PRIMARY KEY, name TEXT, school_level TEXT, grade TEXT, sort_order INT, use_yn TEXT);
CREATE TABLE textbook(textbook_id INTEGER PRIMARY KEY, subject_id INT, publisher TEXT, name TEXT, sort_order INT, use_yn TEXT);
CREATE TABLE chapter(chapter_id INTEGER PRIMARY KEY, subject_id INT, textbook_id INT, title TEXT, description TEXT, sort_order INT, use_yn TEXT);
CREATE TABLE student_course(student_id INT, subject_id INT, textbook_id INT, PRIMARY KEY(student_id, subject_id));
CREATE TABLE content_package(package_id INTEGER PRIMARY KEY, chapter_id INT, version INT, source_type TEXT,
  completeness TEXT, missing_items TEXT, review_status TEXT, approved_by INT, approved_at TEXT, is_current_approved INT DEFAULT 0);
CREATE TABLE material(material_id INTEGER PRIMARY KEY, package_id INT, title TEXT, body_md TEXT, source TEXT, sort_order INT);
CREATE TABLE question(question_id INTEGER PRIMARY KEY, package_id INT, question_set TEXT, question_type TEXT, body_md TEXT,
  explanation_md TEXT, source TEXT, sort_order INT);
CREATE TABLE question_choice(choice_id INTEGER PRIMARY KEY, question_id INT, label TEXT, body_md TEXT, is_correct INT, sort_order INT);
CREATE TABLE content_review(review_id INTEGER PRIMARY KEY, package_id INT, action TEXT, comment TEXT, reviewer_id INT, reviewed_at TEXT);
CREATE TABLE ai_generation_job(job_id INTEGER PRIMARY KEY, chapter_id INT, requested_by INT, request_params TEXT, status TEXT,
  model_name TEXT, prompt_version TEXT, result_package_id INT, error_message TEXT);
CREATE TABLE schedule_day(schedule_day_id INTEGER PRIMARY KEY, study_date TEXT, school_level TEXT, grade TEXT, status TEXT,
  publish_time TEXT, published_by INT, published_at TEXT, UNIQUE(study_date, school_level, grade));
CREATE TABLE schedule_item(schedule_item_id INTEGER PRIMARY KEY, schedule_day_id INT, package_id INT, chapter_id INT, sort_order INT);
CREATE TABLE holiday(holiday_id INTEGER PRIMARY KEY, holiday_date TEXT UNIQUE, name TEXT, holiday_type TEXT, apply_yn TEXT);
CREATE TABLE student_event(event_id INTEGER PRIMARY KEY, student_id INT, event_type TEXT, title TEXT, start_date TEXT, end_date TEXT, subjects TEXT);
CREATE TABLE schedule_override(override_id INTEGER PRIMARY KEY, student_id INT, schedule_item_id INT, original_date TEXT, moved_date TEXT,
  UNIQUE(student_id, schedule_item_id));
CREATE TABLE quiz_attempt(attempt_id INTEGER PRIMARY KEY, student_id INT, chapter_id INT, package_id INT, question_set TEXT,
  schedule_item_id INT, total_count INT, correct_count INT, score INT, idempotency_key TEXT, submitted_at TEXT,
  UNIQUE(student_id, idempotency_key));
CREATE TABLE attempt_answer(answer_id INTEGER PRIMARY KEY, attempt_id INT, student_id INT, question_id INT, selected_choice_id INT,
  is_correct INT, answered_at TEXT);
CREATE TABLE service_setting(setting_key TEXT PRIMARY KEY, setting_value TEXT);
CREATE TABLE audit_log(log_id INTEGER PRIMARY KEY, actor_id INT, action TEXT, target_type TEXT, target_id INT, after_json TEXT);
""")

# ---------------------------------------------------------------- 기록 도구
LOG, CHECKS, FINDINGS, OBS = [], [], [], []
TOUCHED = {}  # 화면 ID → 읽고/쓴 테이블

def section(t): LOG.append(f'\n## {t}\n')
def step(sid, msg, data=None, r=(), w=()):
    TOUCHED.setdefault(sid, {'r': set(), 'w': set()})
    TOUCHED[sid]['r'].update(r); TOUCHED[sid]['w'].update(w)
    LOG.append(f'- **{sid}** {msg}')
    if data is not None:
        LOG.append('  ```json\n  ' + json.dumps(data, ensure_ascii=False, default=str).replace('\n', '\n  ') + '\n  ```')
def check(name, ok, detail=''):
    CHECKS.append((name, bool(ok), detail))
    LOG.append(f'  - {"✅" if ok else "❌"} {name}' + (f' — {detail}' if detail else ''))
def observe(msg, data=None):
    OBS.append(msg); LOG.append(f'  - 🔎 관찰: {msg}' + (f' — `{json.dumps(data, ensure_ascii=False)}`' if data is not None else ''))
def finding(kind, title, detail):
    FINDINGS.append((kind, title, detail))

class ApiError(Exception):
    def __init__(self, status, code): super().__init__(f'{status} {code}'); self.status, self.code = status, code
def expect_error(fn, status, code):
    try: fn(); return False, '오류가 나지 않음'
    except ApiError as e: return (e.status == status and e.code == code), f'{e.status} {e.code}'

H = lambda pw: hashlib.sha256(pw.encode()).hexdigest()  # BCrypt 대용
def age(birth, on=TODAY):
    b = date.fromisoformat(birth); return on.year - b.year - ((on.month, on.day) < (b.month, b.day))
def setting(k): return one('SELECT setting_value FROM service_setting WHERE setting_key=?', k)[0]

# ---------------------------------------------------------------- 서비스 로직(업무 규칙)
def audit(actor, action, ttype, tid, after=None):
    q('INSERT INTO audit_log(actor_id,action,target_type,target_id,after_json) VALUES(?,?,?,?,?)', actor, action, ttype, tid, json.dumps(after, ensure_ascii=False))

def signup_student(login_id, pw, name, birth, school, level, grade):
    """로그인 아이디 = 이메일."""
    if setting('SIGNUP_ENABLED') != 'Y': raise ApiError(403, 'SIGNUP_DISABLED')
    if '@' not in login_id: raise ApiError(400, 'VALIDATION_FAILED')
    if one('SELECT 1 FROM user WHERE login_id=?', login_id): raise ApiError(409, 'DUPLICATED')
    status = 'CONSENT_PENDING' if age(birth) < 14 else 'ACTIVE'
    uid = q('INSERT INTO user(login_id,email,password_hash,name,role,status,terms_agreed_at) VALUES(?,?,?,?,?,?,?)',
            login_id, login_id, H(pw), name, 'STUDENT', status, str(NOW)).lastrowid
    q('INSERT INTO student_profile VALUES(?,?,?,?,?)', uid, birth, school, level, grade)
    return uid, status

def signup_parent(login_id, pw, name, phone):
    if one('SELECT 1 FROM user WHERE login_id=?', login_id): raise ApiError(409, 'DUPLICATED')
    return q('INSERT INTO user(login_id,email,password_hash,name,phone,role,status,terms_agreed_at) VALUES(?,?,?,?,?,?,?,?)',
             login_id, login_id, H(pw), name, phone, 'PARENT', 'ACTIVE', str(NOW)).lastrowid

FIRST = {'STUDENT': 'ST-01', 'PARENT': 'PA-01', 'ADMIN': 'AD-01'}
def login(login_id, pw, admin=False):
    u = one('SELECT * FROM user WHERE login_id=?', login_id)
    if not u or u['password_hash'] != H(pw): raise ApiError(401, 'INVALID_CREDENTIALS')
    if admin != (u['role'] == 'ADMIN'): raise ApiError(403, 'FORBIDDEN')
    if u['status'] == 'SUSPENDED': raise ApiError(403, 'ACCOUNT_SUSPENDED')
    q('UPDATE user SET last_login_at=? WHERE user_id=?', str(NOW), u['user_id'])
    return {'userId': u['user_id'], 'role': u['role'], 'status': u['status'], 'firstScreen': FIRST[u['role']]}

def require(uid, role, learning=False):
    u = one('SELECT role,status FROM user WHERE user_id=?', uid)
    if u['role'] != role: raise ApiError(403, 'FORBIDDEN')
    if u['status'] == 'SUSPENDED': raise ApiError(403, 'ACCOUNT_SUSPENDED')
    if learning and u['status'] == 'CONSENT_PENDING': raise ApiError(403, 'CONSENT_REQUIRED')
    if setting('MAINTENANCE_MODE') == 'Y' and role != 'ADMIN': raise ApiError(503, 'MAINTENANCE')

# --- 콘텐츠
def new_package(chapter_id, source='MANUAL'):
    v = (one('SELECT MAX(version) FROM content_package WHERE chapter_id=?', chapter_id)[0] or 0) + 1
    return q('INSERT INTO content_package(chapter_id,version,source_type,completeness,review_status) VALUES(?,?,?,?,?)',
             chapter_id, v, source, 'INCOMPLETE', 'DRAFT').lastrowid

def add_material(pid, title, body, source='Daily Study 자체 제작'):
    q('INSERT INTO material(package_id,title,body_md,source,sort_order) VALUES(?,?,?,?,1)', pid, title, body, source)
    recompute(pid)

def add_question(pid, qset, body, choices, correct, expl='해설', source='Daily Study 자체 제작'):
    st = one('SELECT review_status FROM content_package WHERE package_id=?', pid)[0]
    if st not in ('DRAFT', 'REJECTED'): raise ApiError(409, 'INVALID_STATE')
    n = one('SELECT COUNT(*) FROM question WHERE package_id=?', pid)[0]
    qid = q('INSERT INTO question(package_id,question_set,question_type,body_md,explanation_md,source,sort_order) VALUES(?,?,?,?,?,?,?)',
            pid, qset, 'MULTIPLE_CHOICE', body, expl, source, n + 1).lastrowid
    for i, c in enumerate(choices):
        q('INSERT INTO question_choice(question_id,label,body_md,is_correct,sort_order) VALUES(?,?,?,?,?)', qid, '①②③④⑤'[i], c, int(i == correct), i)
    recompute(pid)
    return qid

def recompute(pid):
    need = {'CHECK': int(setting('MIN_CHECK_QUESTIONS')), 'BASIC': int(setting('MIN_BASIC_QUESTIONS')), 'ADVANCED': int(setting('MIN_ADVANCED_QUESTIONS'))}
    miss = []
    if one('SELECT COUNT(*) FROM material WHERE package_id=?', pid)[0] < 1: miss.append('학습자료 없음')
    for k, v in need.items():
        c = one('SELECT COUNT(*) FROM question WHERE package_id=? AND question_set=?', pid, k)[0]
        if c < v: miss.append(f'{k} {c}/{v}')
    bad = one('''SELECT COUNT(*) FROM question qq WHERE package_id=? AND (explanation_md IS NULL OR explanation_md='' OR source IS NULL OR
              (SELECT SUM(is_correct) FROM question_choice c WHERE c.question_id=qq.question_id) <> 1)''', pid)[0]
    if bad: miss.append(f'정답·해설·출처 오류 {bad}문항')
    q('UPDATE content_package SET completeness=?, missing_items=? WHERE package_id=?', 'COMPLETE' if not miss else 'INCOMPLETE', json.dumps(miss, ensure_ascii=False), pid)
    return miss

def submit_review(pid, admin):
    p = one('SELECT * FROM content_package WHERE package_id=?', pid)
    if p['completeness'] != 'COMPLETE': raise ApiError(409, 'INVALID_STATE')
    if p['review_status'] not in ('DRAFT', 'REJECTED'): raise ApiError(409, 'INVALID_STATE')
    q("UPDATE content_package SET review_status='REVIEW_PENDING' WHERE package_id=?", pid)
    q("INSERT INTO content_review(package_id,action,reviewer_id,reviewed_at) VALUES(?,'SUBMIT',?,?)", pid, admin, str(NOW))

def reject(pid, admin, reason):
    if not reason: raise ApiError(400, 'VALIDATION_FAILED')
    if one('SELECT review_status FROM content_package WHERE package_id=?', pid)[0] != 'REVIEW_PENDING': raise ApiError(409, 'INVALID_STATE')
    q("UPDATE content_package SET review_status='REJECTED' WHERE package_id=?", pid)
    q("INSERT INTO content_review(package_id,action,comment,reviewer_id,reviewed_at) VALUES(?,'REJECT',?,?,?)", pid, reason, admin, str(NOW))
    audit(admin, 'REJECT', 'PACKAGE', pid, {'reason': reason})

def approve(pid, admin):
    p = one('SELECT * FROM content_package WHERE package_id=?', pid)
    if p['review_status'] != 'REVIEW_PENDING' or p['completeness'] != 'COMPLETE': raise ApiError(409, 'INVALID_STATE')
    q('UPDATE content_package SET is_current_approved=0 WHERE chapter_id=?', p['chapter_id'])
    q("UPDATE content_package SET review_status='APPROVED', approved_by=?, approved_at=?, is_current_approved=1 WHERE package_id=?", admin, str(NOW), pid)
    q("INSERT INTO content_review(package_id,action,reviewer_id,reviewed_at) VALUES(?,'APPROVE',?,?)", pid, admin, str(NOW))
    audit(admin, 'APPROVE', 'PACKAGE', pid)

def suspend(pid, admin):
    q("UPDATE content_package SET review_status='SUSPENDED' WHERE package_id=?", pid); audit(admin, 'SUSPEND', 'PACKAGE', pid)

def copy_for_edit(pid):
    """승인본 수정 → 새 버전(DRAFT) 복사."""
    p = one('SELECT * FROM content_package WHERE package_id=?', pid)
    np = new_package(p['chapter_id'])
    for m in allr('SELECT * FROM material WHERE package_id=?', pid):
        q('INSERT INTO material(package_id,title,body_md,source,sort_order) VALUES(?,?,?,?,?)', np, m['title'], m['body_md'], m['source'], m['sort_order'])
    for qq in allr('SELECT * FROM question WHERE package_id=?', pid):
        nq = q('INSERT INTO question(package_id,question_set,question_type,body_md,explanation_md,source,sort_order) VALUES(?,?,?,?,?,?,?)',
               np, qq['question_set'], qq['question_type'], qq['body_md'], qq['explanation_md'], qq['source'], qq['sort_order']).lastrowid
        for c in allr('SELECT * FROM question_choice WHERE question_id=?', qq['question_id']):
            q('INSERT INTO question_choice(question_id,label,body_md,is_correct,sort_order) VALUES(?,?,?,?,?)', nq, c['label'], c['body_md'], c['is_correct'], c['sort_order'])
    recompute(np); return np

def schedulable(level, grade):
    return allr('''SELECT p.package_id, s.name subject, COALESCE(t.name,'공통') textbook, c.title chapter, p.version, c.chapter_id FROM content_package p
                   JOIN chapter c USING(chapter_id) JOIN subject s ON s.subject_id=c.subject_id LEFT JOIN textbook t ON t.textbook_id=c.textbook_id
                   WHERE p.is_current_approved=1 AND p.review_status='APPROVED' AND p.completeness='COMPLETE'
                     AND c.use_yn='Y' AND s.use_yn='Y' AND s.school_level=? AND s.grade=?''', level, grade)

def save_schedule(admin, d, level, grade, package_ids, publish_time='00:00'):
    ok = {r['package_id'] for r in schedulable(level, grade)}
    bad = [p for p in package_ids if p not in ok]
    if bad: raise ApiError(409, 'INVALID_STATE')
    row = one('SELECT schedule_day_id FROM schedule_day WHERE study_date=? AND school_level=? AND grade=?', d, level, grade)
    sid = row[0] if row else q("INSERT INTO schedule_day(study_date,school_level,grade,status,publish_time) VALUES(?,?,?,'DRAFT',?)", d, level, grade, publish_time).lastrowid
    q('DELETE FROM schedule_item WHERE schedule_day_id=?', sid)
    for i, p in enumerate(package_ids):
        ch = one('SELECT chapter_id FROM content_package WHERE package_id=?', p)[0]
        q('INSERT INTO schedule_item(schedule_day_id,package_id,chapter_id,sort_order) VALUES(?,?,?,?)', sid, p, ch, i + 1)
    return sid

def publish(admin, sid):
    q("UPDATE schedule_day SET status='PUBLISHED', published_by=?, published_at=? WHERE schedule_day_id=?", admin, str(NOW), sid); audit(admin, 'PUBLISH', 'SCHEDULE', sid)
def cancel(admin, sid):
    q("UPDATE schedule_day SET status='CANCELED' WHERE schedule_day_id=?", sid); audit(admin, 'CANCEL', 'SCHEDULE', sid)

# --- 학생
def items_on(student, d, now=NOW):
    """ST-01 규칙 7.1: 게시·공개시간·학년·사용중지·개인 조정 반영."""
    p = one('SELECT school_level, grade FROM student_profile WHERE user_id=?', student)
    base = allr('''SELECT i.schedule_item_id, i.chapter_id, i.sort_order, d.study_date, d.publish_time FROM schedule_item i
                   JOIN schedule_day d USING(schedule_day_id)
                   WHERE d.status='PUBLISHED' AND d.school_level=? AND d.grade=? AND d.study_date=?''', p['school_level'], p['grade'], d)
    moved_out = {r[0] for r in allr('SELECT schedule_item_id FROM schedule_override WHERE student_id=? AND original_date=?', student, d)}
    moved_in = allr('''SELECT i.schedule_item_id, i.chapter_id, i.sort_order, o.moved_date study_date, sd.publish_time FROM schedule_override o
                      JOIN schedule_item i USING(schedule_item_id) JOIN schedule_day sd USING(schedule_day_id)
                      WHERE o.student_id=? AND o.moved_date=? AND sd.status='PUBLISHED' ''', student, d)
    courses = {r['subject_id']: r['textbook_id'] for r in allr('SELECT subject_id, textbook_id FROM student_course WHERE student_id=?', student)}
    out = []
    for r in list(base) + list(moved_in):
        if r['schedule_item_id'] in moved_out: continue
        ch = one('SELECT subject_id, textbook_id FROM chapter WHERE chapter_id=?', r['chapter_id'])
        if ch['subject_id'] not in courses: continue                                       # 수강 과목만
        if ch['textbook_id'] is not None and ch['textbook_id'] != courses[ch['subject_id']]: continue  # 내 교과서 또는 공통
        if d == str(now.date()) and r['publish_time'] > now.strftime('%H:%M'): continue
        cur = one("SELECT package_id FROM content_package WHERE chapter_id=? AND is_current_approved=1 AND review_status='APPROVED'", r['chapter_id'])
        if not cur: continue
        c = one('SELECT c.title, s.name, COALESCE(t.name,\'공통\') tb FROM chapter c JOIN subject s ON s.subject_id=c.subject_id LEFT JOIN textbook t ON t.textbook_id=c.textbook_id WHERE chapter_id=?', r['chapter_id'])
        cnt = {k: one('SELECT COUNT(*) FROM question WHERE package_id=? AND question_set=?', cur[0], k)[0] for k in ('BASIC', 'ADVANCED')}
        done = one("SELECT 1 FROM quiz_attempt WHERE student_id=? AND schedule_item_id=? AND question_set='BASIC'", student, r['schedule_item_id']) is not None  # 항목 기준 완료
        out.append({'itemId': r['schedule_item_id'], 'order': r['sort_order'], 'subject': c['name'], 'textbook': c['tb'], 'chapter': c['title'],
                    'basic': cnt['BASIC'], 'advanced': cnt['ADVANCED'], 'done': done, 'movedIn': r['schedule_item_id'] in {m['schedule_item_id'] for m in moved_in}})
    return sorted(out, key=lambda x: x['order'])

def today(student, d=TODAY, now=NOW):
    """state: CONSENT_PENDING(오류 대신 안내) / NO_COURSE / EMPTY / OK. 방학 중에도 학습은 계속, 안내만."""
    require(student, 'STUDENT')
    if one('SELECT status FROM user WHERE user_id=?', student)[0] == 'CONSENT_PENDING':
        return {'date': str(d), 'state': 'CONSENT_PENDING', 'items': [], 'notices': []}
    ev = [dict(e) for e in allr('SELECT event_type,title FROM student_event WHERE student_id=? AND start_date<=? AND end_date>=?', student, str(d), str(d))]
    if not one('SELECT 1 FROM student_course WHERE student_id=?', student):
        return {'date': str(d), 'state': 'NO_COURSE', 'items': [], 'notices': ev}
    items = items_on(student, str(d), now)
    return {'date': str(d), 'state': 'OK' if items else 'EMPTY', 'items': items, 'notices': ev}

def course_options(student):
    p = one('SELECT school_level, grade FROM student_profile WHERE user_id=?', student)
    return [{'subjectId': s['subject_id'], 'subject': s['name'],
             'textbooks': [dict(t) for t in allr("SELECT textbook_id, publisher, name FROM textbook WHERE subject_id=? AND use_yn='Y' ORDER BY sort_order", s['subject_id'])]}
            for s in allr("SELECT * FROM subject WHERE school_level=? AND grade=? AND use_yn='Y' ORDER BY sort_order", p['school_level'], p['grade'])]

def set_courses(student, pairs):
    """ST-07 수강 과목·교과서 저장. 학년 과목만, 교과서는 그 과목 것만(교과서 없는 과목은 None)."""
    require(student, 'STUDENT')
    opts = {o['subjectId']: {t['textbook_id'] for t in o['textbooks']} for o in course_options(student)}
    for sid, tid in pairs:
        if sid not in opts: raise ApiError(400, 'VALIDATION_FAILED')
        if (tid is None and opts[sid]) or (tid is not None and tid not in opts[sid]): raise ApiError(400, 'VALIDATION_FAILED')
    q('DELETE FROM student_course WHERE student_id=?', student)
    for sid, tid in pairs: q('INSERT INTO student_course VALUES(?,?,?)', student, sid, tid)

def change_grade(student, level, grade):
    """ST-07 학년 변경: 수강 과목과 다른 학년 스케줄의 개인 조정을 정리한다."""
    require(student, 'STUDENT')
    q('UPDATE student_profile SET school_level=?, grade=? WHERE user_id=?', level, grade, student)
    q('DELETE FROM student_course WHERE student_id=?', student)
    q('''DELETE FROM schedule_override WHERE student_id=? AND schedule_item_id IN (
           SELECT i.schedule_item_id FROM schedule_item i JOIN schedule_day d USING(schedule_day_id) WHERE d.grade<>? OR d.school_level<>?)''', student, grade, level)

def my_chapters(student, subject_id):
    """ST-02: 수강 과목의 내 교과서 또는 공통 챕터 중 승인본이 있는 것."""
    tb = one('SELECT textbook_id FROM student_course WHERE student_id=? AND subject_id=?', student, subject_id)
    if not tb: raise ApiError(403, 'FORBIDDEN')
    return [r['title'] for r in allr('''SELECT c.title FROM chapter c WHERE c.subject_id=? AND c.use_yn='Y' AND (c.textbook_id IS NULL OR c.textbook_id=?)
            AND EXISTS(SELECT 1 FROM content_package p WHERE p.chapter_id=c.chapter_id AND p.is_current_approved=1 AND p.review_status='APPROVED') ORDER BY c.sort_order''', subject_id, tb[0])]

def chapter_view(student, chapter_id):
    require(student, 'STUDENT', learning=True)
    cur = one("SELECT package_id FROM content_package WHERE chapter_id=? AND is_current_approved=1 AND review_status='APPROVED'", chapter_id)
    if not cur: raise ApiError(404, 'NOT_FOUND')
    m = one('SELECT title, body_md, source FROM material WHERE package_id=?', cur[0])
    checks = [{'questionId': r['question_id'], 'body': r['body_md'], 'choices': [c['body_md'] for c in allr('SELECT body_md FROM question_choice WHERE question_id=? ORDER BY sort_order', r['question_id'])]}
              for r in allr("SELECT * FROM question WHERE package_id=? AND question_set='CHECK'", cur[0])]
    return {'packageId': cur[0], 'material': dict(m), 'checkQuestions': checks}

def questions(student, chapter_id, qset):
    v = chapter_view(student, chapter_id)
    return v['packageId'], [{'questionId': r['question_id'], 'body': r['body_md'],
             'choices': [{'choiceId': c['choice_id'], 'label': c['label'], 'body': c['body_md']} for c in allr('SELECT * FROM question_choice WHERE question_id=? ORDER BY sort_order', r['question_id'])]}
            for r in allr('SELECT * FROM question WHERE package_id=? AND question_set=? ORDER BY sort_order', v['packageId'], qset)]

def submit(student, chapter_id, qset, answers, key, item=None):
    require(student, 'STUDENT', learning=True)
    dup = one('SELECT attempt_id FROM quiz_attempt WHERE student_id=? AND idempotency_key=?', student, key)
    if dup: return dup[0]
    pid, qs = questions(student, chapter_id, qset)
    correct = 0
    aid = q('INSERT INTO quiz_attempt(student_id,chapter_id,package_id,question_set,schedule_item_id,idempotency_key,submitted_at) VALUES(?,?,?,?,?,?,?)',
            student, chapter_id, pid, qset, item, key, str(NOW)).lastrowid
    for qq in qs:
        sel = answers.get(qq['questionId'])
        ok = int(sel is not None and one('SELECT is_correct FROM question_choice WHERE choice_id=?', sel)[0] == 1)
        correct += ok
        q('INSERT INTO attempt_answer(attempt_id,student_id,question_id,selected_choice_id,is_correct,answered_at) VALUES(?,?,?,?,?,?)', aid, student, qq['questionId'], sel, ok, str(NOW))
    score = round(correct / len(qs) * 100)
    q('UPDATE quiz_attempt SET total_count=?, correct_count=?, score=? WHERE attempt_id=?', len(qs), correct, score, aid)
    return aid

def result(student, aid):
    a = one('SELECT * FROM quiz_attempt WHERE attempt_id=?', aid)
    if a['student_id'] != student: raise ApiError(403, 'FORBIDDEN')
    rows = allr('''SELECT qq.sort_order no, aa.is_correct, sc.label mine, cc.label answer, qq.explanation_md expl FROM attempt_answer aa
                   JOIN question qq USING(question_id) LEFT JOIN question_choice sc ON sc.choice_id=aa.selected_choice_id
                   JOIN question_choice cc ON cc.question_id=qq.question_id AND cc.is_correct=1 WHERE aa.attempt_id=? ORDER BY qq.sort_order''', aid)
    return {'score': a['score'], 'correct': a['correct_count'], 'total': a['total_count'], 'packageId': a['package_id'],
            'items': [dict(r) for r in rows]}

def my_results(student):
    return [dict(r) for r in allr('''SELECT a.attempt_id, substr(a.submitted_at,1,10) date, s.name subject, c.title chapter, a.question_set, a.score
                FROM quiz_attempt a JOIN chapter c USING(chapter_id) JOIN subject s ON s.subject_id=c.subject_id WHERE a.student_id=? ORDER BY a.attempt_id DESC''', student)]

def move_item(student, item_id, new_date):
    d = one('SELECT d.study_date FROM schedule_item i JOIN schedule_day d USING(schedule_day_id) WHERE schedule_item_id=?', item_id)[0]
    orig = date.fromisoformat(d)
    done = one("SELECT 1 FROM quiz_attempt WHERE student_id=? AND schedule_item_id=? AND question_set='BASIC'", student, item_id)
    if not (orig >= TODAY or (TODAY - orig).days <= 7 and not done): raise ApiError(409, 'INVALID_STATE')
    if date.fromisoformat(new_date) < TODAY: raise ApiError(400, 'VALIDATION_FAILED')
    q('INSERT OR REPLACE INTO schedule_override(student_id,schedule_item_id,original_date,moved_date) VALUES(?,?,?,?)', student, item_id, d, new_date)

# --- 연결
def issue_code(student):
    require(student, 'STUDENT')   # 동의 대기여도 허용
    code = ''.join(random.choice(string.ascii_uppercase + string.digits) for _ in range(8))
    q('INSERT OR REPLACE INTO link_code VALUES(?,?,?)', student, code, str(NOW + timedelta(hours=24)))
    return code

def parent_link(parent, code, at=NOW):
    require(parent, 'PARENT')
    r = one('SELECT * FROM link_code WHERE code=?', code)
    if not r or r['expires_at'] < str(at): raise ApiError(400, 'INVALID_CODE')
    if one("SELECT COUNT(*) FROM guardian_link WHERE student_id=? AND status='LINKED'", r['student_id'])[0] >= 2: raise ApiError(409, 'LIMIT')
    return q("INSERT INTO guardian_link(student_id,parent_id,status) VALUES(?,?,'PENDING')", r['student_id'], parent).lastrowid

def student_approve(student, link_id):
    l = one('SELECT * FROM guardian_link WHERE link_id=?', link_id)
    if l['student_id'] != student: raise ApiError(403, 'FORBIDDEN')
    q("UPDATE guardian_link SET status='LINKED', linked_at=? WHERE link_id=?", str(NOW), link_id)

def parent_consent(parent, link_id):
    l = one('SELECT * FROM guardian_link WHERE link_id=?', link_id)
    if l['parent_id'] != parent or l['status'] != 'LINKED': raise ApiError(409, 'INVALID_STATE')
    q('UPDATE guardian_link SET consent_given_at=? WHERE link_id=?', str(NOW), link_id)
    q("UPDATE user SET status='ACTIVE' WHERE user_id=? AND status='CONSENT_PENDING'", l['student_id'])

def linked(parent, student):
    return one("SELECT 1 FROM guardian_link WHERE parent_id=? AND student_id=? AND status='LINKED'", parent, student) is not None

def parent_results(parent, student):
    require(parent, 'PARENT')
    if not linked(parent, student): raise ApiError(403, 'FORBIDDEN')
    # PA-01 한 화면: 날짜·과목·챕터·유형·맞힌 수/전체·점수 (PA-02 결과 상세 삭제)
    return [dict(r) for r in allr('''SELECT a.attempt_id, substr(a.submitted_at,1,10) date, s.name subject, c.title chapter, a.question_set,
            a.correct_count correct, a.total_count total, a.score
            FROM quiz_attempt a JOIN chapter c USING(chapter_id) JOIN subject s ON s.subject_id=c.subject_id WHERE a.student_id=? ORDER BY a.attempt_id DESC''', student)]

# ================================================================ 시나리오
section('0. 시드 데이터 (1단계 개발 기반)')
for k, v in {'SIGNUP_ENABLED': 'Y', 'MAINTENANCE_MODE': 'N', 'TIMEZONE': 'Asia/Seoul', 'MIN_CHECK_QUESTIONS': '1', 'MIN_BASIC_QUESTIONS': '5', 'MIN_ADVANCED_QUESTIONS': '3'}.items():
    q('INSERT INTO service_setting VALUES(?,?)', k, v)
MENUS = [('ST-01','USER','학습 홈','/student/home'),('ST-02','USER','과목·챕터 선택','/student/courses'),('ST-06','USER','내 학습 결과','/student/results'),
         ('ST-07','USER','학생 정보','/student/profile'),('ST-08','USER','학습 일정','/student/calendar'),('PA-01','USER','자녀 학습 결과','/parent/results'),
         ('PA-03','USER','계정 설정','/parent/settings')] + [(f'AD-{i:02d}','ADMIN',n,p) for i,n,p in [(1,'학습 콘텐츠 관리','/admin/contents'),
         (6,'일일 학습 스케줄','/admin/schedules'),(7,'서비스 설정','/admin/settings'),(11,'공휴일','/admin/holidays'),(12,'사용자','/admin/users')]]
# 메뉴·권한·공통코드는 시드로만 관리(AD-08~10은 2차)
for code, area, name, path in MENUS:
    mid = q("INSERT INTO menu(menu_code,area,name,path,use_yn) VALUES(?,?,?,?,'Y')", code, area, name, path).lastrowid
    role = 'ADMIN' if area == 'ADMIN' else ('PARENT' if code.startswith('PA') else 'STUDENT')
    q('INSERT INTO role_menu_permission VALUES(?,?,1,1,1,1,1)', role, mid)
ADMIN = q("INSERT INTO user(login_id,email,password_hash,name,role,status) VALUES('admin','admin@dailystudy.test',?,'운영 관리자','ADMIN','ACTIVE')", H('Admin!234')).lastrowid
for d, n in [('2026-12-25', '성탄절'), ('2027-01-01', '신정')]:
    q("INSERT INTO holiday(holiday_date,name,holiday_type,apply_yn) VALUES(?,?,'LEGAL','Y')", d, n)
step('SEED', '설정 6, 메뉴 %d, 권한 %d, 관리자 1, 공휴일 2' % (len(MENUS), len(MENUS)), w=('service_setting', 'menu', 'role_menu_permission', 'user', 'holiday'))

# ---------------- 관리자
section('1. 관리자 — 콘텐츠 준비 → 승인 → 스케줄 게시')
r = login('admin', 'Admin!234', admin=True)
step('AD-00', '관리자 로그인', r, r=('user',), w=('user',))
check('관리자 첫 화면은 AD-01', r['firstScreen'] == 'AD-01')

MATH = q("INSERT INTO subject(name,school_level,grade,sort_order,use_yn) VALUES('수학','MIDDLE','MIDDLE_2',1,'Y')").lastrowid
SCI = q("INSERT INTO subject(name,school_level,grade,sort_order,use_yn) VALUES('과학','MIDDLE','MIDDLE_2',2,'Y')").lastrowid
TB_A = q("INSERT INTO textbook(subject_id,publisher,name,sort_order,use_yn) VALUES(?,'가출판','수학 2 (가출판)',1,'Y')", MATH).lastrowid
TB_B = q("INSERT INTO textbook(subject_id,publisher,name,sort_order,use_yn) VALUES(?,'나출판','수학 2 (나출판)',2,'Y')", MATH).lastrowid
CH = {}
for i, (t, dsc) in enumerate([('유리수와 순환소수', '유한소수와 순환소수'), ('식의 계산', '지수법칙과 다항식'), ('일차함수와 그래프', '기울기와 y절편')]):
    CH[t] = q("INSERT INTO chapter(subject_id,textbook_id,title,description,sort_order,use_yn) VALUES(?,?,?,?,?,'Y')", MATH, TB_A, t, dsc, i + 1).lastrowid
CH['나: 수와 연산'] = q("INSERT INTO chapter(subject_id,textbook_id,title,description,sort_order,use_yn) VALUES(?,?,'나: 수와 연산','',1,'Y')", MATH, TB_B).lastrowid
CH['물질의 구성'] = q("INSERT INTO chapter(subject_id,textbook_id,title,description,sort_order,use_yn) VALUES(?,NULL,'물질의 구성','원소와 원자',1,'Y')", SCI).lastrowid
step('AD-02', '과목 2(수학·과학 중2), 수학 교과서 2종(가·나출판), 챕터 5 등록(과학은 공통)',
     {'textbooks': [dict(r) for r in allr('SELECT textbook_id,name FROM textbook')], 'chapters': CH}, w=('subject', 'textbook', 'chapter'))

def build_full(ch, nb=5, na=3, title='핵심 개념 정리'):
    pid = new_package(ch)
    add_material(pid, title, '## 개념\n$y=ax+b$ …')
    add_question(pid, 'CHECK', '기초 확인 문제', ['3', '2', '-2'], 1)
    for i in range(nb): add_question(pid, 'BASIC', f'기본 {i+1}', ['①', '②', '③', '④'], i % 4)
    for i in range(na): add_question(pid, 'ADVANCED', f'심화 {i+1}', ['①', '②', '③', '④'], (i + 1) % 4)
    return pid

P_RAT = build_full(CH['유리수와 순환소수'])
P_LIN = build_full(CH['일차함수와 그래프'], nb=10, na=5)
P_SCI = build_full(CH['물질의 구성'], nb=8)
P_TBB = build_full(CH['나: 수와 연산'])
step('AD-03', '수동 작성(학습자료·문제 탭): 나출판 수와 연산 포함: 유리수(기본5·심화3), 일차함수(기본10·심화5), 물질의 구성(기본8·심화3)',
     {r['package_id']: [r['completeness'], r['missing_items']] for r in allr('SELECT * FROM content_package')}, w=('content_package', 'material', 'question', 'question_choice'))
check('필수 구성을 채운 콘텐츠는 COMPLETE', all(r[0] == 'COMPLETE' for r in allr('SELECT completeness FROM content_package')))

# AI 생성: 심화 2문항만 생성되어 미완료
job = q("INSERT INTO ai_generation_job(chapter_id,requested_by,request_params,status,model_name,prompt_version) VALUES(?,?,?,'GENERATING','llm-x','v3')",
        CH['식의 계산'], ADMIN, json.dumps({'basic': 5, 'advanced': 3})).lastrowid
P_EXP = new_package(CH['식의 계산'], 'AI')
add_material(P_EXP, '지수법칙', '…')
add_question(P_EXP, 'CHECK', '확인', ['a', 'b'], 0)
for i in range(5): add_question(P_EXP, 'BASIC', f'AI 기본 {i+1}', ['①', '②', '③', '④'], 0)
for i in range(2): add_question(P_EXP, 'ADVANCED', f'AI 심화 {i+1}', ['①', '②', '③', '④'], 0)
q("UPDATE ai_generation_job SET status='GENERATED', result_package_id=? WHERE job_id=?", P_EXP, job)
miss = json.loads(one('SELECT missing_items FROM content_package WHERE package_id=?', P_EXP)[0])
step('AD-03', 'AI 생성 탭(식의 계산) → DRAFT 저장, 필수 구성 검사', {'jobStatus': 'GENERATED', 'missing': miss}, w=('ai_generation_job', 'content_package', 'question'))
check('AI 결과는 DRAFT로 저장', one('SELECT review_status FROM content_package WHERE package_id=?', P_EXP)[0] == 'DRAFT')
ok, det = expect_error(lambda: submit_review(P_EXP, ADMIN), 409, 'INVALID_STATE')
check('미완료 콘텐츠는 검수 요청 불가', ok, det)
add_question(P_EXP, 'ADVANCED', 'AI 심화 3(수동 보완)', ['①', '②', '③', '④'], 2)
submit_review(P_EXP, ADMIN)
ok, det = expect_error(lambda: reject(P_EXP, ADMIN, ''), 400, 'VALIDATION_FAILED')
check('반려 사유 없이는 반려 불가', ok, det)
reject(P_EXP, ADMIN, '기본 3번 정답 오류')
step('AD-03', '문제 탭에서 심화 1문항 수동 보완 → 검수 요청 → 반려(사유 기록)', [dict(r) for r in allr('SELECT action,comment FROM content_review WHERE package_id=?', P_EXP)], w=('content_review', 'audit_log'))
q("UPDATE question_choice SET is_correct=CASE WHEN label='②' THEN 1 ELSE 0 END WHERE question_id=(SELECT question_id FROM question WHERE package_id=? AND body_md='AI 기본 3')", P_EXP)
recompute(P_EXP)
for p in (P_RAT, P_LIN, P_SCI, P_EXP, P_TBB): submit_review(p, ADMIN); approve(p, ADMIN)
step('AD-03', '검수 탭: 수정 후 재요청, 5개 콘텐츠 승인', {r['package_id']: r['review_status'] for r in allr('SELECT * FROM content_package')}, w=('content_package', 'content_review'))
check('승인 콘텐츠만 스케줄 가능 목록에 나옴', len(schedulable('MIDDLE', 'MIDDLE_2')) == 5)
check('AD-01 상태 필터로 검수 대기열을 대신함', one("SELECT COUNT(*) FROM content_package WHERE review_status='REVIEW_PENDING'")[0] == 0)

# 미승인 신규 챕터로 배정 시도
CH['연립방정식'] = q("INSERT INTO chapter(subject_id,textbook_id,title,description,sort_order,use_yn) VALUES(?,?,'연립방정식','',4,'Y')", MATH, TB_A).lastrowid
P_DRAFT = build_full(CH['연립방정식'])
ok, det = expect_error(lambda: save_schedule(ADMIN, str(TODAY), 'MIDDLE', 'MIDDLE_2', [P_DRAFT]), 409, 'INVALID_STATE')
check('미승인 콘텐츠를 API로 편성하면 409', ok, det)

# 이번 주 편성: 12/1(화)~12/4(금), 12/3 공개시간 06:00 / 12/4는 DRAFT 유지
plan = {'2026-12-01': [P_RAT], '2026-12-02': [P_EXP], '2026-12-03': [P_LIN, P_TBB, P_SCI], '2026-12-04': [P_RAT]}
SD = {}
for d, ps in plan.items():
    SD[d] = save_schedule(ADMIN, d, 'MIDDLE', 'MIDDLE_2', ps, '06:00' if d == '2026-12-03' else '00:00')
    if d != '2026-12-04': publish(ADMIN, SD[d])
check('스케줄 가능 목록에 교과서명이 함께 나옴', {r['textbook'] for r in schedulable('MIDDLE', 'MIDDLE_2')} == {'수학 2 (가출판)', '수학 2 (나출판)', '공통'})
step('AD-06', '중2 스케줄 편성: 12/1~12/3 게시(12/3은 가·나 교과서 + 공통 과학), 12/4 임시 저장', [dict(r) for r in allr('SELECT study_date,status,publish_time,(SELECT COUNT(*) FROM schedule_item i WHERE i.schedule_day_id=d.schedule_day_id) items FROM schedule_day d')],
     r=('content_package', 'holiday'), w=('schedule_day', 'schedule_item', 'audit_log'))

# ---------------- 학생
section('2. 학생 — 가입 → 로그인 → 정보·일정 → 오늘의 학습 → 결과')
S1, st1 = signup_student('minjun@dailystudy.test', 'Pass!2345', '김민준', '2012-03-15', '한빛중학교', 'MIDDLE', 'MIDDLE_2')
S2, st2 = signup_student('jiwoo@dailystudy.test', 'Pass!2345', '박지우', '2013-02-20', '한빛중학교', 'MIDDLE', 'MIDDLE_2')
step('AU-02', '학생 2명 가입(만 14세 / 만 13세)', {'김민준': st1, '박지우': st2}, w=('user', 'student_profile'))
check('만 14세는 ACTIVE', st1 == 'ACTIVE'); check('만 14세 미만은 CONSENT_PENDING', st2 == 'CONSENT_PENDING')
ok, det = expect_error(lambda: signup_student('minjun@dailystudy.test', 'x', 'x', '2012-01-01', 'x', 'MIDDLE', 'MIDDLE_2'), 409, 'DUPLICATED')
check('이메일 중복 가입 차단', ok, det)
ok, det = expect_error(lambda: signup_student('minjun', 'x', 'x', '2012-01-01', 'x', 'MIDDLE', 'MIDDLE_2'), 400, 'VALIDATION_FAILED')
check('로그인 아이디는 이메일 형식만 허용(아이디 찾기 불필요)', ok, det)

r1 = login('minjun@dailystudy.test', 'Pass!2345'); r2 = login('jiwoo@dailystudy.test', 'Pass!2345')
step('AU-01', '학생 로그인', [r1, r2], r=('user',), w=('user',))
check('학생 첫 화면은 ST-01', r1['firstScreen'] == 'ST-01')
check('동의 대기 학생 홈은 state=CONSENT_PENDING 안내', today(S2)['state'] == 'CONSENT_PENDING')
ok, det = expect_error(lambda: chapter_view(S2, CH['물질의 구성']), 403, 'CONSENT_REQUIRED')
check('동의 대기 학생은 학습 API 차단', ok, det)
check('수강 과목 등록 전 홈은 state=NO_COURSE', today(S1)['state'] == 'NO_COURSE')
ok, det = expect_error(lambda: login('jiwoo@dailystudy.test', 'Pass!2345', admin=True), 403, 'FORBIDDEN')
check('학생 계정으로 관리자 로그인 불가', ok, det)

# 학생 정보 / 일정
q("UPDATE student_profile SET school_name='한빛중학교' WHERE user_id=?", S1)
step('ST-07', '학생 정보 확인·저장(학교명·학교급·학년)', dict(one('SELECT * FROM student_profile WHERE user_id=?', S1)), r=('student_profile',), w=('student_profile',))
q("INSERT INTO student_event(student_id,event_type,title,start_date,end_date) VALUES(?, 'VACATION','겨울방학','2026-12-24','2027-02-28')", S1)
q("INSERT INTO student_event(student_id,event_type,title,start_date,end_date,subjects) VALUES(?, 'FINAL','2학기 기말고사','2026-12-08','2026-12-10',?)", S1, json.dumps([MATH, SCI]))
q("INSERT INTO student_event(student_id,event_type,title,start_date,end_date) VALUES(?, 'SCHOOL_HOLIDAY','개교기념일','2026-12-03','2026-12-03')", S1)
step('ST-08', '방학(겨울방학), 학교 휴일(개교기념일), 기말고사 등록', [dict(r) for r in allr('SELECT event_type,title,start_date,end_date FROM student_event WHERE student_id=?', S1)], w=('student_event',))

# 수강 과목·교과서 등록 (ST-07 ②)
opts = course_options(S1)
step('ST-07', '수강 과목·교과서 선택지(학년 기준)', opts, r=('subject', 'textbook'))
ok, det = expect_error(lambda: set_courses(S1, [(MATH, None)]), 400, 'VALIDATION_FAILED')
check('교과서가 있는 과목은 교과서를 골라야 저장', ok, det)
ok, det = expect_error(lambda: set_courses(S1, [(SCI, TB_A)]), 400, 'VALIDATION_FAILED')
check('다른 과목의 교과서는 저장 불가', ok, det)
set_courses(S1, [(MATH, TB_A), (SCI, None)])
set_courses(S2, [(MATH, TB_B), (SCI, None)])   # 동의 대기여도 학생 정보는 허용
step('ST-07', '김민준: 수학(가출판)·과학(공통), 박지우: 수학(나출판)·과학(공통) 저장',
     [dict(r) for r in allr('SELECT * FROM student_course')], w=('student_course',))

# 과목·챕터 선택
open_ch = my_chapters(S1, MATH)
step('ST-02', '수강 과목의 내 교과서·공통 챕터', {'수학(가출판)': open_ch, '과학': my_chapters(S1, SCI)}, r=('student_course', 'subject', 'textbook', 'chapter', 'content_package'))
check('미승인 챕터(연립방정식)는 학생 과목 화면에 안 보임', '연립방정식' not in open_ch, ', '.join(open_ch))
check('다른 교과서(나출판) 챕터는 안 보임', '나: 수와 연산' not in open_ch)

# 오늘의 학습
t = today(S1)
step('ST-01', '12/3 07:30 오늘의 학습', t, r=('schedule_day', 'schedule_item', 'schedule_override', 'content_package', 'quiz_attempt', 'student_event'))
check('홈 state=OK', t['state'] == 'OK')
check('12/3 편성 3건 중 내 교과서(가)·공통 2건만 노출', [i['chapter'] for i in t['items']] == ['일차함수와 그래프', '물질의 구성'])
early = items_on(S1, str(TODAY), datetime(2026, 12, 3, 5, 0))
check('공개 시간 전(05:00)에는 노출 안 됨', len(early) == 0)
check('개교기념일(학교 휴일)이 홈 안내로 표시', any(n['title'] == '개교기념일' for n in t['notices']))
check('12/4 임시 저장 스케줄은 학생에게 안 보임', items_on(S1, '2026-12-04') == [])

# 챕터 학습 → 문제 풀이 → 결과
cv = chapter_view(S1, CH['일차함수와 그래프'])
step('ST-03', '챕터 학습(학습자료 + 기초 확인 문제, 정답 미포함)', {'material': cv['material']['title'], 'checkQuestions': len(cv['checkQuestions'])}, r=('content_package', 'material', 'question'))
check('기초 확인 문제 응답에 정답 필드 없음', all('is_correct' not in json.dumps(c) for c in cv['checkQuestions']))
pid, qs = questions(S1, CH['일차함수와 그래프'], 'BASIC')
check('기본 문제 조회 응답에 정답·해설 없음', all('explanation' not in json.dumps(x) and 'is_correct' not in json.dumps(x) for x in qs))
answers = {}
for i, qq in enumerate(qs):
    corr = one('SELECT choice_id FROM question_choice WHERE question_id=? AND is_correct=1', qq['questionId'])[0]
    if i < 8: answers[qq['questionId']] = corr                  # 8개 정답
    elif i == 8: answers[qq['questionId']] = [c['choiceId'] for c in qq['choices'] if c['choiceId'] != corr][0]  # 1개 오답
    # 10번째 미응답
item_lin = t['items'][0]['itemId']
A1 = submit(S1, CH['일차함수와 그래프'], 'BASIC', answers, 'k-001', item_lin)
A1b = submit(S1, CH['일차함수와 그래프'], 'BASIC', answers, 'k-001', item_lin)
step('ST-04', '기본 10문항 제출(8정답·1오답·1미응답), 같은 키로 재전송', {'attemptId': A1, 'resent': A1b}, w=('quiz_attempt', 'attempt_answer'))
check('중복 제출은 1건만 저장', A1 == A1b and one('SELECT COUNT(*) FROM quiz_attempt')[0] == 1)
res = result(S1, A1)
step('ST-05', '풀이 결과', {k: res[k] for k in ('score', 'correct', 'total')} | {'첫 3문항': res['items'][:3]}, r=('quiz_attempt', 'attempt_answer', 'question', 'question_choice'))
check('점수 80점(8/10, 미응답은 오답)', res['score'] == 80 and res['correct'] == 8)
A2 = submit(S1, CH['일차함수와 그래프'], 'ADVANCED', {}, 'k-002', item_lin)
check('심화는 별도 결과 건(0점)', result(S1, A2)['score'] == 0)
check('기본 제출 후 홈 항목이 완료로 표시', today(S1)['items'][0]['done'] is True)

# 콘텐츠 개정: 승인 후 수정 → 새 버전 승인. 지난 결과는 제출 당시 버전 유지
P_LIN2 = copy_for_edit(P_LIN)
q("UPDATE question SET body_md='(개정) '||body_md WHERE package_id=?", P_LIN2)
submit_review(P_LIN2, ADMIN); approve(P_LIN2, ADMIN)
step('AD-03/05', '일차함수 v2 개정·승인', {'v1': P_LIN, 'v2': P_LIN2}, w=('content_package', 'question'))
check('지난 결과는 제출 당시 버전(v1) 유지', result(S1, A1)['packageId'] == P_LIN)
check('학생 챕터 화면은 새 승인 버전(v2) 제공', chapter_view(S1, CH['일차함수와 그래프'])['packageId'] == P_LIN2)

# 개인 학습일 조정: 12/2(어제) 미완료 '식의 계산'을 12/5로
y_item = items_on(S1, '2026-12-02')[0]['itemId']
move_item(S1, y_item, '2026-12-05')
step('ST-08', '어제(12/2) 미완료 학습을 12/5로 옮김', dict(one('SELECT * FROM schedule_override WHERE student_id=?', S1)), w=('schedule_override',))
check('원래 날짜(12/2)에서 빠짐', items_on(S1, '2026-12-02') == [])
check('12/5 학습으로 나타남', len(items_on(S1, '2026-12-05')) == 1, '12/5는 관리자 편성 없음, 이동분만')
ok, det = expect_error(lambda: move_item(S1, item_lin, '2026-11-30'), 400, 'VALIDATION_FAILED')
check('지난 날짜로는 옮길 수 없음', ok, det)

# 사용 중지 → 홈 제외
suspend(P_SCI, ADMIN)
check('사용 중지 콘텐츠(물질의 구성)는 오늘의 학습에서 제외', [i['chapter'] for i in today(S1)['items']] == ['일차함수와 그래프'])

step('ST-06', '내 학습 결과 목록', my_results(S1), r=('quiz_attempt', 'chapter', 'subject'))
check('기록 2건(기본·심화)', len(my_results(S1)) == 2)

# ---------------- 학부모
section('3. 학부모 — 가입 → 로그인 → 자녀 연결 → 결과 조회')
P1 = signup_parent('seoyeon@dailystudy.test', 'Pass!2345', '이서연', '010-0000-1111')
P2 = signup_parent('other@dailystudy.test', 'Pass!2345', '최보호', '010-0000-2222')
step('AU-03', '학부모 2명 가입', {'이서연': P1, '최보호': P2}, w=('user',))
rp = login('seoyeon@dailystudy.test', 'Pass!2345')
step('AU-01', '학부모 로그인', rp, r=('user',))
check('학부모 첫 화면은 PA-01', rp['firstScreen'] == 'PA-01')
ok, det = expect_error(lambda: parent_results(P1, S1), 403, 'FORBIDDEN')
check('연결 전에는 자녀 결과 조회 불가', ok, det)

c1 = issue_code(S1); c2 = issue_code(S2)
step('ST-07', '학생 연결 코드 발급(동의 대기 학생 포함)', {'김민준': c1, '박지우': c2}, w=('link_code',))
L1 = parent_link(P1, c1); L2 = parent_link(P1, c2)
step('PA-03', '학부모가 두 자녀 코드 입력 → PENDING', [dict(r) for r in allr('SELECT link_id,student_id,status FROM guardian_link')], w=('guardian_link',))
ok, det = expect_error(lambda: parent_link(P2, c1, NOW + timedelta(hours=25)), 400, 'INVALID_CODE')
check('24시간 지난 코드는 거부', ok, det)
ok, det = expect_error(lambda: parent_results(P1, S1), 403, 'FORBIDDEN')
check('학생 승인 전(PENDING)에는 조회 불가', ok, det)
student_approve(S1, L1); student_approve(S2, L2)
ok, det = expect_error(lambda: student_approve(S1, L2), 403, 'FORBIDDEN')
check('다른 학생의 연결 요청은 승인 불가', ok, det)
parent_consent(P1, L2)
step('ST-07 → PA-03', '학생 승인 → LINKED, 박지우(14세 미만) 보호자 동의', [dict(r) for r in allr('SELECT u.name, u.status, g.status link, g.consent_given_at IS NOT NULL consent FROM guardian_link g JOIN user u ON u.user_id=g.student_id')],
     w=('guardian_link', 'user'))
check('보호자 동의 후 박지우 ACTIVE', one('SELECT status FROM user WHERE user_id=?', S2)[0] == 'ACTIVE')
t2 = today(S2)
check('동의 후 박지우는 나출판 챕터만 보임(과학은 사용 중지)', t2['state'] == 'OK' and [i['chapter'] for i in t2['items']] == ['나: 수와 연산'])

pr = parent_results(P1, S1)
step('PA-01', '자녀(김민준) 결과 목록', pr, r=('guardian_link', 'quiz_attempt', 'chapter', 'subject'))
check('PA-01 목록에 유형·맞힌 수/전체 포함(PA-02 불필요)', set(pr[0]) == {'attempt_id', 'date', 'subject', 'chapter', 'question_set', 'correct', 'total', 'score'})
check('기본 결과는 8/10 · 80점', any(r['question_set'] == 'BASIC' and (r['correct'], r['total'], r['score']) == (8, 10, 80) for r in pr))
check('학부모 목록에 답안·문항별 정오 없음', all('items' not in r and 'answer' not in json.dumps(r) for r in pr))
ok, det = expect_error(lambda: parent_results(P2, S1), 403, 'FORBIDDEN')
check('연결 안 된 보호자는 조회 불가', ok, det)

# ---------------- 관리자 운영
section('4. 관리자 — 운영')
step('AD-12', '사용자 목록(성적 제외)', [dict(r) for r in allr('SELECT name,role,status FROM user')], r=('user', 'guardian_link'))
q("UPDATE service_setting SET setting_value='Y' WHERE setting_key='MAINTENANCE_MODE'")
ok, det = expect_error(lambda: today(S1), 503, 'MAINTENANCE')
check('점검 모드에서는 학생 API 503', ok, det)
q("UPDATE service_setting SET setting_value='N' WHERE setting_key='MAINTENANCE_MODE'")
step('AD-07', '점검 모드 켜기/끄기', None, w=('service_setting',))
step('AD-01', '학습 정보 목록', [dict(r) for r in allr('''SELECT c.title, p.version, p.completeness, p.review_status, p.is_current_approved cur FROM content_package p JOIN chapter c USING(chapter_id) ORDER BY c.chapter_id, p.version''')],
     r=('subject', 'chapter', 'content_package', 'question'))
step('AD-11', '공휴일 조회', [dict(r) for r in allr('SELECT holiday_date,name FROM holiday')], r=('holiday',))
cancel(ADMIN, SD['2026-12-03'])
check('게시 취소 시 학생 홈에서 즉시 제외', today(S1)['items'] == [])
check('게시 취소 후에도 풀이 기록 유지', len(my_results(S1)) == 2)
check('감사 로그에 승인·반려·게시·취소 기록', {r[0] for r in allr('SELECT DISTINCT action FROM audit_log')} >= {'APPROVE', 'REJECT', 'PUBLISH', 'CANCEL', 'SUSPEND'})

section('5. 1차 관찰 사항 반영 확인')
# 5-1 완료 판정은 항목 기준
publish(ADMIN, SD['2026-12-04'])
rat_item = items_on(S1, '2026-12-01')[0]['itemId']
submit(S1, CH['유리수와 순환소수'], 'BASIC', {}, 'k-003', rat_item)
d1, d4 = items_on(S1, '2026-12-01'), items_on(S1, '2026-12-04')
step('ST-01', '12/1 유리수 풀이 후 12/1·12/4(복습 편성) 완료 표시', {'12/1': [i['done'] for i in d1], '12/4': [i['done'] for i in d4]}, r=('quiz_attempt',))
check('같은 챕터라도 다른 날 배정(12/4 복습)은 미완료로 남음', d1[0]['done'] is True and d4[0]['done'] is False)

# 5-2 학년 변경 시 정리
change_grade(S1, 'MIDDLE', 'MIDDLE_3')
step('ST-07', '학년을 중3으로 변경', {'courses': one('SELECT COUNT(*) FROM student_course WHERE student_id=?', S1)[0],
     'overrides': one('SELECT COUNT(*) FROM schedule_override WHERE student_id=?', S1)[0]}, w=('student_profile', 'student_course', 'schedule_override'))
check('학년 변경 시 수강 과목 삭제 → 홈 state=NO_COURSE', today(S1)['state'] == 'NO_COURSE')
check('학년 변경 시 옮겨 둔 중2 학습(12/5) 삭제', one('SELECT COUNT(*) FROM schedule_override WHERE student_id=?', S1)[0] == 0)
change_grade(S1, 'MIDDLE', 'MIDDLE_2'); set_courses(S1, [(MATH, TB_A), (SCI, None)])
check('중2로 되돌려도 12/5에 옛 조정이 살아나지 않음', items_on(S1, '2026-12-05') == [])

# 5-3 방학 중에도 학습 계속, 안내만
SD['2026-12-28'] = save_schedule(ADMIN, '2026-12-28', 'MIDDLE', 'MIDDLE_2', [P_RAT]); publish(ADMIN, SD['2026-12-28'])
tv = today(S1, date(2026, 12, 28), datetime(2026, 12, 28, 9, 0))
step('ST-01', '방학 중(12/28) 오늘의 학습', tv)
check('방학 중에도 배정 학습 노출', tv['state'] == 'OK' and len(tv['items']) == 1)
check('방학(VACATION) 안내 표시', any(n['event_type'] == 'VACATION' for n in tv['notices']))

# 5-4 편성은 있지만 내 과목이 아닌 날
SD['2026-12-29'] = save_schedule(ADMIN, '2026-12-29', 'MIDDLE', 'MIDDLE_2', [P_TBB]); publish(ADMIN, SD['2026-12-29'])
check('편성이 다른 교과서뿐인 날은 state=EMPTY', today(S1, date(2026, 12, 29), datetime(2026, 12, 29, 9, 0))['state'] == 'EMPTY')

# ================================================================ 화면별 데이터 사용 요약
SCREENS = {
 'AU-01':'로그인','AU-02':'학생 회원가입','AU-03':'학부모 회원가입','AU-05':'비밀번호 찾기','AD-00':'관리자 로그인',
 'ST-01':'학습 홈','ST-02':'과목·챕터 선택','ST-03':'챕터 학습','ST-04':'문제 풀이','ST-05':'풀이 결과','ST-06':'내 학습 결과','ST-07':'학생 정보','ST-08':'학습 일정',
 'PA-01':'자녀 학습 결과','PA-03':'자녀 연결·계정 설정',
 'AD-01':'학습 정보 목록·검수 대기열','AD-02':'과목·교과서·챕터 편집','AD-03':'콘텐츠 편집(자료·문제·AI·검수)','AD-06':'일일 학습 스케줄',
 'AD-07':'서비스 설정','AD-11':'공휴일 관리','AD-12':'사용자 관리'}
used = {}
for k, v in TOUCHED.items():
    for sid in k.replace(' → ', '/').split('/'):
        sid = sid if sid.startswith(('AU', 'ST', 'PA', 'AD', 'SEED')) else ('AD-' + sid if sid.isdigit() else sid)
        used.setdefault(sid, {'r': set(), 'w': set()}); used[sid]['r'] |= v['r']; used[sid]['w'] |= v['w']

passed = sum(ok for _, ok, _ in CHECKS)
out = ['# 데이터 흐름 검증 결과 (자동 생성)', '',
       f'- 생성: `python simulate.py` · 기준일 {TODAY} {NOW:%H:%M} · 규칙 v1.1(1차 검증 반영)',
       f'- 대상 화면: {len(SCREENS)}개',
       f'- 검증 항목: **{passed} / {len(CHECKS)} 통과**', '',
       '## 검증 항목 요약', '', '| 결과 | 항목 | 상세 |', '|---|---|---|']
out += [f'| {"✅" if ok else "❌"} | {n} | {d} |' for n, ok, d in CHECKS]
out += ['', '## 관찰 사항', ''] + ([f'- 🔎 {o}' for o in OBS] or ['- 없음. 1차 관찰 4건은 5장에서 검증 항목으로 확인한다.'])
out += ['', '## 화면별 데이터 사용', '', '| 화면 | 이름 | 읽은 테이블 | 쓴 테이블 |', '|---|---|---|---|']
for sid, nm in SCREENS.items():
    u = used.get(sid)
    out.append(f'| {sid} | {nm} | {", ".join(sorted(u["r"])) if u else "—"} | {", ".join(sorted(u["w"])) if u else "—"} |')
out += ['', '## 테이블 최종 건수', '', '| 테이블 | 건수 |', '|---|---:|']
for (tname,) in allr("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name"):
    out.append(f'| {tname} | {one(f"SELECT COUNT(*) FROM {tname}")[0]} |')
out += ['', '## 실행 로그'] + LOG
here = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(here, '결과.md'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(out) + '\n')
print(f'{passed}/{len(CHECKS)} checks passed')
for n, ok, d in CHECKS:
    if not ok: print('FAIL', n, d)
