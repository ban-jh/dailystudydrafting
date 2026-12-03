# -*- coding: utf-8 -*-
"""Daily Study 화면설계서 HTML 생성기 (Figma html_to_figma 용)."""
import sys, os, html

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.abspath(__file__))
os.makedirs(OUT, exist_ok=True)

CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:'Noto Sans KR',sans-serif;background:#E9ECF1;color:#1F2937;padding:40px}
.spec{width:1600px;background:#fff;margin:0 0 60px 0;border:1px solid #CBD2DC}
.sh{display:flex;align-items:stretch;border-bottom:2px solid #1E3A5F}
.sh .id{background:#1E3A5F;color:#fff;font-size:26px;font-weight:700;padding:18px 28px;display:flex;align-items:center;min-width:150px;justify-content:center}
.sh .nm{padding:14px 24px;flex:1}
.sh .nm h1{font-size:24px;font-weight:700}
.sh .nm p{font-size:13px;color:#6B7280;margin-top:4px}
.sh table{border-collapse:collapse;font-size:12px}
.sh td{border-left:1px solid #E5E7EB;padding:6px 14px;vertical-align:middle}
.sh td.k{background:#F3F5F8;color:#6B7280;font-weight:700;width:70px}
.sb{display:flex}
.canvas{width:1080px;padding:28px;background:#F6F7F9;border-right:1px solid #E5E7EB}
.desc{width:520px;padding:24px 26px}
.desc h2{font-size:15px;color:#1E3A5F;border-bottom:1px solid #1E3A5F;padding-bottom:6px;margin:18px 0 10px}
.desc h2:first-child{margin-top:0}
.desc ol{list-style:none}
.desc li{display:flex;gap:10px;font-size:13px;line-height:1.6;margin-bottom:9px}
.desc li b.n{flex:none}
.desc ul.r li{display:block;padding-left:12px;position:relative}
.desc ul.r{list-style:none}
.desc .api{font-family:Consolas,monospace;font-size:12px;background:#F3F5F8;padding:3px 8px;margin-bottom:4px;display:block}
b.n{display:inline-flex;width:22px;height:22px;border-radius:11px;background:#E11D48;color:#fff;font-size:12px;font-weight:700;align-items:center;justify-content:center}
.m{position:absolute;top:-10px;left:-10px;z-index:5}
.rel{position:relative}
/* browser mock */
.br{background:#fff;border:1px solid #CBD2DC;border-radius:8px;overflow:hidden}
.bar{height:30px;background:#EEF0F3;display:flex;align-items:center;padding:0 12px;gap:6px;border-bottom:1px solid #DDE1E6}
.bar i{width:10px;height:10px;border-radius:5px;background:#C9CED6;display:inline-block}
.bar span{margin-left:12px;background:#fff;border-radius:4px;font-size:11px;color:#6B7280;padding:3px 10px;width:420px}
.top{height:56px;display:flex;align-items:center;padding:0 24px;border-bottom:1px solid #E5E7EB;gap:22px;position:relative}
.logo{font-weight:800;color:#2563EB;font-size:17px}
.nav{display:flex;gap:18px;font-size:13px;color:#4B5563;flex:1}
.nav .on{color:#2563EB;font-weight:700}
.usr{font-size:13px;border:1px solid #D1D5DB;border-radius:16px;padding:5px 12px}
.pg{padding:24px 28px;min-height:560px}
.pg h3.t{font-size:22px;font-weight:700;margin-bottom:4px}
.sub{font-size:13px;color:#6B7280;margin-bottom:16px}
.card{border:1px solid #E5E7EB;border-radius:10px;padding:16px;margin-bottom:14px;background:#fff}
.card h4{font-size:14px;margin-bottom:10px}
.row{display:flex;gap:14px;align-items:center}
.col{display:flex;flex-direction:column;gap:10px}
.grow{flex:1}
.btn{display:inline-block;white-space:nowrap;flex:none;font-size:13px;padding:8px 16px;border-radius:6px;border:1px solid #D1D5DB;background:#fff;color:#374151}
.btn.p{background:#2563EB;border-color:#2563EB;color:#fff;font-weight:700}
.btn.s{font-size:12px;padding:5px 10px}
.btn.d{background:#F3F4F6;color:#9CA3AF}
.fld{display:flex;flex-direction:column;gap:5px;font-size:12px;color:#4B5563}
.inp{border:1px solid #D1D5DB;border-radius:6px;height:36px;padding:0 10px;font-size:13px;color:#9CA3AF;display:flex;align-items:center;background:#fff}
.tabs{display:flex;border-bottom:1px solid #E5E7EB;margin-bottom:14px}
.tabs span{font-size:13px;padding:8px 16px;color:#6B7280}
.tabs span.on{color:#2563EB;border-bottom:2px solid #2563EB;font-weight:700}
table.g{width:100%;border-collapse:collapse;font-size:12px}
table.g th{background:#F3F5F8;color:#4B5563;text-align:left;padding:8px;border-bottom:1px solid #E5E7EB}
table.g td{padding:8px;border-bottom:1px solid #F0F1F3}
.bd{display:inline-block;font-size:11px;padding:2px 8px;border-radius:10px;background:#E5E7EB;color:#374151}
.bd.g{background:#DCFCE7;color:#166534}.bd.y{background:#FEF3C7;color:#92400E}.bd.r{background:#FEE2E2;color:#991B1B}.bd.b{background:#DBEAFE;color:#1E40AF}
.item{display:flex;align-items:center;gap:12px;border:1px solid #E5E7EB;border-radius:8px;padding:12px 14px;margin-bottom:8px;font-size:13px;background:#fff}
.num{width:26px;height:26px;border-radius:13px;background:#EFF6FF;color:#2563EB;font-weight:700;font-size:12px;display:flex;align-items:center;justify-content:center}
.ph{background:#F3F4F6;border:1px dashed #C9CED6;border-radius:6px;color:#9CA3AF;font-size:12px;display:flex;align-items:center;justify-content:center}
.cal{display:grid;grid-template-columns:repeat(7,1fr);gap:4px;font-size:11px}
.cal div{border:1px solid #EEF0F3;height:54px;padding:4px;color:#6B7280;background:#fff}
.cal div.h{color:#DC2626}.cal div.sel{border:2px solid #2563EB}.cal div.hd{height:auto;border:none;background:none;text-align:center;font-weight:700}
.cal em{display:block;font-style:normal;font-size:10px;margin-top:3px;border-radius:3px;padding:1px 3px;background:#DBEAFE;color:#1E40AF}
.cal em.x{background:#FEE2E2;color:#991B1B}.cal em.e{background:#FEF3C7;color:#92400E}
.choice{border:1px solid #D1D5DB;border-radius:6px;padding:9px 12px;font-size:13px;margin-bottom:6px;background:#fff}
.choice.on{border-color:#2563EB;background:#EFF6FF}
.note{font-size:12px;border-radius:6px;padding:10px 12px;background:#EFF6FF;color:#1E40AF}
.warn{font-size:12px;border-radius:6px;padding:10px 12px;background:#FEF3C7;color:#92400E}
.auth{width:420px;margin:30px auto;border:1px solid #E5E7EB;border-radius:12px;padding:28px;background:#fff}
.auth h3{font-size:22px;text-align:center;margin-bottom:6px}
.links{display:flex;justify-content:center;gap:14px;font-size:12px;color:#6B7280;margin-top:14px}
.side{width:200px;flex:none;border-right:1px solid #E5E7EB;padding:16px 0;font-size:13px;background:#FAFBFC}
.side div{padding:8px 18px;color:#4B5563}.side div.on{background:#EFF6FF;color:#2563EB;font-weight:700;border-right:3px solid #2563EB}
.side div.g{font-size:11px;color:#9CA3AF;font-weight:700;padding-top:14px}
/* cover */
.cover{width:1600px;background:#1E3A5F;color:#fff;padding:60px 70px;margin-bottom:60px}
.cover h1{font-size:44px}
.cover .meta{margin-top:12px;font-size:15px;color:#C7D2E0}
.cover table{margin-top:36px;border-collapse:collapse;font-size:13px;width:100%;background:#fff;color:#1F2937}
.cover th{background:#EEF2F7;text-align:left;padding:8px 10px;border:1px solid #D6DCE4}
.cover td{padding:7px 10px;border:1px solid #E5E7EB}
.cover .grid{display:flex;gap:24px;margin-top:30px}
.cover .box{flex:1;background:#27496F;border-radius:10px;padding:18px;font-size:13px;line-height:1.7}
.cover .box h3{font-size:16px;margin-bottom:8px}
"""

def M(n):
    return f'<b class="n m">{n}</b>'

def e(s):
    return html.escape(s)

NAV = {
 'ST': ['학습 홈', '과목·챕터 선택', '내 학습 결과', '학생 정보', '학습 일정'],
 'PA': ['자녀 학습 결과', '계정 설정'],
}
ADMIN_SIDE = [('g','학습 콘텐츠'),('AD-01','학습 정보 목록'),('AD-05','AI 콘텐츠 준비'),('g','운영'),('AD-06','일일 학습 스케줄'),
              ('g','시스템 관리'),('AD-07','서비스 설정'),('AD-08','공통코드 관리'),('AD-09','메뉴 관리'),('AD-10','메뉴 권한 관리'),('AD-11','공휴일 관리'),('AD-12','사용자 관리')]
ADMIN_ACTIVE = {'AD-02':'AD-01','AD-03':'AD-01','AD-04':'AD-01'}

def browser(path, body):
    return f'<div class="br"><div class="bar"><i></i><i></i><i></i><span>dailystudy.kr{e(path)}</span></div>{body}</div>'

def user_shell(sid, path, active, user, body):
    role = sid[:2]
    nav = ''.join(f'<span class="{"on" if n==active else ""}">{n}</span>' for n in NAV[role])
    top = f'<div class="top"><b class="n" style="position:absolute;top:4px;left:4px">A</b><span class="logo">Daily Study</span><div class="nav">{nav}</div><span class="usr">{user} ▾</span></div>'
    return browser(path, top + f'<div class="pg">{body}</div>')

def admin_shell(sid, path, body):
    act = ADMIN_ACTIVE.get(sid, sid)
    side = ''.join(f'<div class="g">{n}</div>' if k=='g' else f'<div class="{"on" if k==act else ""}">{n}</div>' for k,n in ADMIN_SIDE)
    top = f'<div class="top"><b class="n" style="position:absolute;top:4px;left:4px">A</b><span class="logo">Daily Study 관리자</span><div class="nav"></div><span class="usr">운영 관리자 ▾</span></div>'
    return browser(path, top + f'<div style="display:flex"><div class="side">{side}</div><div class="pg grow">{body}</div></div>')

def auth_shell(path, body):
    return browser(path, f'<div class="pg" style="background:#F8FAFC">{body}</div>')

def fld(label, ph=''):
    return f'<div class="fld">{label}<div class="inp">{ph}</div></div>'

def spec(sid, name, purpose, path, role, apis, mock, items, rules):
    head = (f'<div class="sh"><div class="id">{sid}</div><div class="nm"><h1>{e(name)}</h1><p>{e(purpose)}</p></div>'
            f'<table><tr><td class="k">경로</td><td>{e(path)}</td></tr><tr><td class="k">사용자</td><td>{e(role)}</td></tr>'
            f'<tr><td class="k">문서</td><td>11_화면컨텐츠.md</td></tr></table></div>')
    li = ''.join(f'<li><b class="n">{k}</b><span>{v}</span></li>' for k,v in items)
    ru = ''.join(f'<li>· {r}</li>' for r in rules)
    ap = ''.join(f'<span class="api">{e(a)}</span>' for a in apis)
    desc = f'<div class="desc"><h2>화면 요소</h2><ol>{li}</ol><h2>업무 규칙·예외</h2><ul class="r">{ru}</ul><h2>관련 API</h2>{ap}</div>'
    return f'<section class="spec" id="{sid}">{head}<div class="sb"><div class="canvas">{mock}</div>{desc}</div></section>'

S = []  # list of (group, html)
A_ITEM = ('A', '상단 공통: 서비스명, 역할별 메뉴, 사용자명 ▾ (개인정보 수정·로그아웃)')

# ---------------- 인증 ----------------
S.append(('auth', spec('AU-01','로그인','학생·학부모가 계정으로 로그인한다','/login','학생, 학부모',
 ['POST /api/auth/login','GET /api/public/status'],
 auth_shell('/login', f'''<div class="auth"><h3>Daily Study</h3><p class="sub" style="text-align:center">오늘의 학습을 시작하세요</p>
 <div class="rel tabs">{M(1)}<span class="on">학생</span><span>학부모</span></div>
 <div class="col rel">{M(2)}{fld('아이디 또는 이메일','아이디를 입력하세요')}{fld('비밀번호','••••••••')}</div>
 <div class="rel" style="margin-top:16px">{M(3)}<span class="btn p" style="display:block;text-align:center">로그인</span></div>
 <div class="links rel">{M(4)}<span>학생 회원가입</span><span>학부모 회원가입</span><span>아이디 찾기</span><span>비밀번호 찾기</span></div></div>'''),
 [(1,'사용자 유형 탭: 가입 링크 안내용. 실제 역할은 계정 정보로 판정'),(2,'아이디/이메일, 비밀번호 입력'),(3,'로그인 → 학생 ST-01, 학부모 PA-01로 이동'),(4,'AU-02, AU-03, AU-04, AU-05 링크')],
 ['5회 연속 실패 시 10분 잠금(423 LOGIN_LOCKED)','정지 계정은 로그인 불가 안내','점검 모드 시 점검 안내 화면','로그인 후 원래 요청 경로로 복귀'])))

S.append(('auth', spec('AU-02','학생 회원가입','학생 계정을 신청한다','/signup/student','비회원',
 ['GET /api/auth/check-id','POST /api/auth/signup/student'],
 auth_shell('/signup/student', f'''<div class="auth" style="width:520px"><h3>학생 회원가입</h3><p class="sub" style="text-align:center">학교와 학년 정보로 오늘의 학습이 준비됩니다</p>
 <div class="col rel">{M(1)}{fld('이름')}<div class="row"><div class="grow">{fld('아이디/이메일')}</div><span class="btn s" style="margin-top:18px">중복 확인</span></div>
 <div class="row"><div class="grow">{fld('비밀번호','8자 이상')}</div><div class="grow">{fld('비밀번호 확인')}</div></div>{fld('생년월일','YYYY-MM-DD')}</div>
 <div class="col rel" style="margin-top:12px">{M(2)}{fld('학교명','예: 한빛중학교')}<div class="row"><div class="grow">{fld('학교급','중학교 ▾')}</div><div class="grow">{fld('학년','2학년 ▾')}</div></div></div>
 <div class="rel" style="margin-top:12px;font-size:12px">{M(3)}☐ 이용약관 동의(필수)<br>☐ 개인정보 수집·이용 동의(필수)</div>
 <div class="warn rel" style="margin-top:10px">{M(4)}만 14세 미만은 보호자 동의 후 학습할 수 있습니다.</div>
 <div style="margin-top:14px"><span class="btn p" style="display:block;text-align:center">회원가입 신청</span></div></div>'''),
 [(1,'계정 정보: 이름, 아이디(중복 확인), 비밀번호·확인, 생년월일'),(2,'학교 정보: 학교명, 학교급, 학년(오늘의 학습 기준)'),(3,'필수 약관 동의'),(4,'14세 미만 안내: CONSENT_PENDING으로 가입')],
 ['아이디 4~20자 영문 소문자·숫자 또는 이메일','비밀번호 8~64자, 2종 이상 조합','신규 가입 허용 OFF면 가입 불가 안내','중복 제출 방지(Idempotency-Key)'])))

S.append(('auth', spec('AU-03','학부모 회원가입','보호자 계정을 신청한다','/signup/parent','비회원',
 ['GET /api/auth/check-id','POST /api/auth/signup/parent'],
 auth_shell('/signup/parent', f'''<div class="auth" style="width:520px"><h3>학부모 회원가입</h3>
 <div class="col rel" style="margin-top:14px">{M(1)}{fld('이름')}<div class="row"><div class="grow">{fld('아이디/이메일')}</div><span class="btn s" style="margin-top:18px">중복 확인</span></div>
 <div class="row"><div class="grow">{fld('비밀번호')}</div><div class="grow">{fld('비밀번호 확인')}</div></div>{fld('연락처','010-0000-0000')}</div>
 <div class="rel" style="margin-top:12px;font-size:12px">{M(2)}☐ 이용약관 동의(필수)<br>☐ 개인정보 수집·이용 동의(필수)</div>
 <div class="note rel" style="margin-top:10px">{M(3)}가입 후 자녀에게 받은 연결 코드를 계정 설정에서 입력하세요.</div>
 <div style="margin-top:14px"><span class="btn p" style="display:block;text-align:center">회원가입 신청</span></div></div>'''),
 [(1,'이름, 아이디(중복 확인), 비밀번호·확인, 연락처'),(2,'필수 약관 동의'),(3,'자녀 연결 안내 → 가입 후 PA-03')],
 ['연락처 형식 검증','가입 후 PA-01로 이동, 연결된 자녀 없음 상태 안내'])))

S.append(('auth', spec('AU-04','아이디 찾기','이메일 인증으로 아이디를 확인한다','/find-id','비회원',
 ['POST /api/auth/verification','POST /api/auth/verification/confirm','POST /api/auth/find-id'],
 auth_shell('/find-id', f'''<div class="auth"><h3>아이디 찾기</h3>
 <div class="col rel" style="margin-top:14px">{M(1)}{fld('이름')}<div class="row"><div class="grow">{fld('가입 이메일')}</div><span class="btn s" style="margin-top:18px">인증번호 받기</span></div></div>
 <div class="row rel" style="margin-top:10px">{M(2)}<div class="grow">{fld('인증번호','6자리 · 04:52')}</div><span class="btn s" style="margin-top:18px">확인</span></div>
 <div class="card rel" style="margin-top:14px;text-align:center">{M(3)}회원님의 아이디는<br><b style="font-size:16px">min***@ex***.com</b></div>
 <span class="btn p" style="display:block;text-align:center">로그인하기</span></div>'''),
 [(1,'이름 + 가입 이메일 입력, 인증번호 발송'),(2,'인증번호 6자리 입력, 남은 시간 표시'),(3,'마스킹된 아이디 표시')],
 ['인증번호 5분 유효, 5회 오입력 시 재발송 필요','일치 계정이 없어도 동일 문구로 안내(계정 존재 노출 방지)'])))

S.append(('auth', spec('AU-05','비밀번호 찾기','본인 확인 후 비밀번호를 재설정한다','/find-password','비회원',
 ['POST /api/auth/verification','POST /api/auth/verification/confirm','POST /api/auth/reset-password'],
 auth_shell('/find-password', f'''<div class="auth"><h3>비밀번호 찾기</h3>
 <div class="row rel" style="margin-top:14px">{M(1)}<div class="grow">{fld('아이디/이메일')}</div><span class="btn s" style="margin-top:18px">인증번호 받기</span></div>
 <div class="row rel" style="margin-top:10px">{M(2)}<div class="grow">{fld('인증번호')}</div><span class="btn s" style="margin-top:18px">본인 확인</span></div>
 <div class="col rel" style="margin-top:14px">{M(3)}{fld('새 비밀번호')}{fld('새 비밀번호 확인')}</div>
 <span class="btn p" style="display:block;text-align:center;margin-top:14px">비밀번호 재설정</span></div>'''),
 [(1,'아이디/이메일 입력 후 인증번호 발송'),(2,'인증번호 확인 → 일회용 확인 토큰 발급'),(3,'본인 확인 후 새 비밀번호 입력 영역 활성화')],
 ['재설정 시 기존 로그인 세션(리프레시 토큰) 전부 폐기','완료 후 AU-01로 이동'])))

S.append(('auth', spec('AD-00','관리자 로그인','관리자 전용 로그인','/admin/login','관리자',
 ['POST /api/admin/auth/login'],
 auth_shell('/admin/login', f'''<div class="auth"><h3>Daily Study 관리자</h3>
 <div class="col rel" style="margin-top:14px">{M(1)}{fld('아이디')}{fld('비밀번호')}</div>
 <span class="btn p rel" style="display:block;text-align:center;margin-top:16px">{M(2)}로그인</span>
 <p class="sub rel" style="margin-top:12px;text-align:center">{M(3)}비밀번호 분실 시 다른 관리자에게 초기화를 요청하세요.</p></div>'''),
 [(1,'아이디, 비밀번호'),(2,'ADMIN 역할만 로그인 → AD-01'),(3,'가입·찾기 링크 없음')],
 ['관리자 로그인은 감사 로그 기록','로그인 실패 잠금 정책은 AU-01과 동일'])))

# ---------------- 학생 ----------------
S.append(('student', spec('ST-01','학습 홈 · 오늘의 학습','오늘 배정된 학습을 확인하고 바로 시작한다','/student/home','학생',
 ['GET /api/user/student/today'],
 user_shell('ST-01','/student/home','학습 홈','김학생', f'''<div class="rel">{M(1)}<h3 class="t">오늘의 학습</h3><p class="sub">2026년 11월 13일 금요일 · 중학교 2학년</p></div>
 <div class="warn rel" style="margin-bottom:12px">{M(2)}11월 20일 기말고사가 시작됩니다. (학생 등록 일정)</div>
 <div class="rel">{M(3)}
 <div class="item"><span class="num">1</span><div class="grow"><b>수학 · 일차함수와 그래프</b><br><span class="sub">핵심 개념 정리 · 기본 10문제 · 심화 5문제</span></div><span class="bd g">완료 ✓</span></div>
 <div class="item"><span class="num">2</span><div class="grow"><b>과학 · 물질의 구성</b><br><span class="sub">핵심 개념 정리 · 기본 8문제 · 심화 3문제</span></div><span class="btn s">학습하기</span></div></div>
 <div class="row rel" style="margin-top:12px">{M(4)}<span class="btn p">오늘 학습 시작</span><span class="btn">과목 직접 선택</span></div>
 <div class="card rel" style="margin-top:20px;text-align:center;color:#6B7280;font-size:13px">{M(5)}[빈 상태] 오늘 편성된 학습이 없습니다.<br><span class="btn s" style="margin-top:8px">과목 선택</span></div>'''),
 [A_ITEM,(1,'제목·오늘 날짜·학교급/학년'),(2,'오늘의 학생 일정 안내(학교 휴일, 시험)'),(3,'오늘 학습 목록: 순서, 과목·챕터, 자료, 문제 수, 완료 체크'),(4,'오늘 학습 시작(첫 미완료 항목 ST-03), 과목 직접 선택(ST-02)'),(5,'스케줄이 없을 때 빈 상태')],
 ['게시(PUBLISHED)·공개 시간 경과·학생 학년 일치 항목만 표시','개인 학습일 조정(ST-08) 반영: 옮긴 항목 제외, 옮겨 온 항목 포함','사용 중지 콘텐츠는 목록에서 제외','완료 = 기본 문제 세트 1회 이상 제출','진도율·통계·최근 결과·이어하기 위젯 없음'])))

S.append(('student', spec('ST-02','과목·챕터 선택','과목과 챕터를 직접 골라 학습한다','/student/courses','학생',
 ['GET /api/user/student/subjects','GET /api/user/student/subjects/{id}/chapters'],
 user_shell('ST-02','/student/courses','과목·챕터 선택','김학생', f'''<h3 class="t">과목과 챕터 선택</h3><p class="sub">중학교 2학년</p>
 <div class="tabs rel">{M(1)}<span class="on">수학</span><span>국어</span><span>과학</span></div>
 <div class="rel">{M(2)}
 <div class="item"><span class="num">1</span><div class="grow"><b>유리수와 순환소수</b><br><span class="sub">유한소수와 순환소수의 구분 · 학습자료 1 · 문제 15</span></div><span class="btn s p">학습하기</span></div>
 <div class="item"><span class="num">2</span><div class="grow"><b>식의 계산</b><br><span class="sub">지수법칙과 다항식 계산 · 학습자료 1 · 문제 15</span></div><span class="btn s p">학습하기</span></div>
 <div class="item"><span class="num">3</span><div class="grow"><b>일차함수와 그래프</b><br><span class="sub">기울기와 y절편 · 학습자료 1 · 문제 15</span></div><span class="btn s p">학습하기</span></div></div>'''),
 [A_ITEM,(1,'학생 학년의 과목 탭'),(2,'공개 챕터 목록: 제목, 설명, 자료·문제 수, 학습하기 → ST-03')],
 ['승인된 현재 버전이 있는 챕터만 노출','완료 상태·진도 퍼센트 표시 안 함','과목이 없으면 "준비 중인 과목입니다" 빈 상태'])))

S.append(('student', spec('ST-03','챕터 학습','핵심 개념을 학습하고 기초 확인 문제를 푼다','/student/chapters/:chapterId','학생',
 ['GET /api/user/student/chapters/{id}','POST /api/user/student/chapters/{id}/check-answers'],
 user_shell('ST-03','/student/chapters/31','학습 홈','김학생', f'''<p class="sub">수학 · 중2</p><h3 class="t rel">{M(1)}일차함수와 그래프</h3>
 <div class="card rel" style="margin-top:12px">{M(2)}<h4>일차함수</h4><p style="font-size:13px;line-height:1.7">y = ax + b (a ≠ 0) 꼴로 나타나는 함수를 일차함수라고 한다. a는 기울기, b는 y절편이다.</p>
 <div class="ph" style="height:120px;margin-top:10px">그래프 이미지 (대체 텍스트 포함)</div><p class="sub" style="margin-top:8px">출처: Daily Study 자체 제작</p></div>
 <div class="card rel">{M(3)}<h4>기울기를 이해했는지 확인해 보세요</h4><p style="font-size:13px;margin-bottom:8px">y = 2x + 3 의 기울기는?</p>
 <div class="choice">① 3</div><div class="choice on">② 2</div><div class="choice">③ -2</div>
 <div class="note" style="margin-top:8px">정답이에요. y = ax + b의 기울기는 x의 계수 a입니다.</div></div>
 <div class="row rel">{M(4)}<span class="btn p">문제 풀기</span></div>'''),
 [A_ITEM,(1,'챕터 제목, 과목·학년'),(2,'핵심 학습 내용(마크다운·수식·그림), 출처'),(3,'기초 확인 문제: 선택 → 정답 확인 → 정오와 설명'),(4,'문제 풀기 → ST-04 (기초 확인 후 활성화)')],
 ['기초 확인 문제는 점수 미반영, 응답만 기록','정오와 관계없이 문제 풀기로 진행 가능','미공개 챕터 접근 시 404'])))

S.append(('student', spec('ST-04','문제 풀이','기본/심화 문제를 풀고 제출한다','/student/chapters/:id/quiz?type=BASIC|ADVANCED','학생',
 ['GET /api/user/student/chapters/{id}/questions?set=','POST /api/user/student/chapters/{id}/attempts'],
 user_shell('ST-04','/student/chapters/31/quiz?type=BASIC','학습 홈','김학생', f'''<h3 class="t">문제 풀이</h3><p class="sub">수학 · 일차함수와 그래프</p>
 <div class="tabs rel">{M(1)}<span class="on">기본 문제 10</span><span>심화 문제 5</span></div>
 <div class="row rel" style="margin-bottom:10px">{M(2)}<b style="font-size:13px">3 / 10</b><div class="grow" style="height:6px;background:#E5E7EB;border-radius:3px"></div></div>
 <div class="card rel">{M(3)}<p style="font-size:14px;margin-bottom:12px"><b>3.</b> 일차함수 y = -3x + 1 의 그래프가 지나지 않는 사분면은?</p>
 <div class="choice">① 제1사분면</div><div class="choice">② 제2사분면</div><div class="choice on">③ 제3사분면</div><div class="choice">④ 제4사분면</div></div>
 <div class="row rel">{M(4)}<span class="btn">이전</span><span class="btn">다음</span><div class="grow"></div><span class="btn p">답안 제출</span></div>'''),
 [A_ITEM,(1,'기본/심화 유형 탭과 문항 수. 전환 시 유형별 답안 유지'),(2,'현재 문항 번호(위치 표시용, 진도율 아님)'),(3,'문항 본문·자료, 선택지 또는 답 입력'),(4,'이전/다음, 답안 제출(유형별 세트 단위) → ST-05')],
 ['제출 전 정답·해설 숨김(API도 미포함)','미응답 문항이 있으면 제출 전 확인창, 미응답은 오답','이탈 시 확인창, 답안은 브라우저 임시 보관','중복 제출은 1건만 저장(Idempotency-Key)'])))

S.append(('student', spec('ST-05','풀이 결과','점수와 문항별 정오·해설을 확인한다','/student/results/:attemptId','학생',
 ['GET /api/user/student/attempts/{attemptId}'],
 user_shell('ST-05','/student/results/1024','학습 홈','김학생', f'''<h3 class="t">풀이 결과</h3><p class="sub">수학 · 일차함수와 그래프 · 기본 문제 · 2026.11.13</p>
 <div class="card row rel">{M(1)}<div style="font-size:40px;font-weight:800;color:#2563EB">80점</div><div class="sub" style="margin:0">맞힌 문항 8 / 전체 10</div></div>
 <div class="card rel">{M(2)}<h4>문항별 결과</h4><table class="g"><tr><th>번호</th><th>정오</th><th>내 답</th><th>정답</th><th>해설</th></tr>
 <tr><td>1</td><td><span class="bd g">정답</span></td><td>②</td><td>②</td><td>기울기는 x의 계수</td></tr>
 <tr><td>2</td><td><span class="bd r">오답</span></td><td>①</td><td>③</td><td>y절편은 x=0일 때 y값</td></tr>
 <tr><td>3</td><td><span class="bd g">정답</span></td><td>③</td><td>③</td><td>기울기 음수, y절편 양수</td></tr></table></div>
 <div class="row rel">{M(3)}<span class="btn p">같은 챕터 다시 풀기</span><span class="btn">다른 챕터 선택</span><span class="btn">학습 홈</span></div>'''),
 [A_ITEM,(1,'총점, 맞힌 수/전체 문항 수'),(2,'문항별 정오·내 답·정답·간단한 해설'),(3,'다시 풀기(ST-04), 다른 챕터(ST-02), 학습 홈(ST-01)')],
 ['점수 = 맞힌 수 ÷ 전체 × 100 (반올림)','제출 당시 콘텐츠 버전 기준으로 표시','본인 기록만 조회 가능','상세 분석 그래프 없음'])))

S.append(('student', spec('ST-06','내 학습 결과','지난 풀이 기록을 날짜순으로 본다','/student/results','학생',
 ['GET /api/user/student/attempts?page='],
 user_shell('ST-06','/student/results','내 학습 결과','김학생', f'''<h3 class="t">내 학습 결과</h3><p class="sub">풀이한 기록을 최신순으로 보여줍니다</p>
 <div class="card rel">{M(1)}<table class="g"><tr><th>풀이 날짜</th><th>과목</th><th>챕터</th><th>유형</th><th>점수</th></tr>
 <tr><td>2026.11.13</td><td>수학</td><td>일차함수와 그래프</td><td>기본</td><td>80점</td></tr>
 <tr><td>2026.11.12</td><td>과학</td><td>물질의 구성</td><td>심화</td><td>67점</td></tr>
 <tr><td>2026.11.11</td><td>수학</td><td>식의 계산</td><td>기본</td><td>90점</td></tr></table></div>
 <div class="row rel" style="justify-content:center">{M(2)}<span class="btn s">‹</span><span class="btn s p">1</span><span class="btn s">2</span><span class="btn s">›</span></div>'''),
 [A_ITEM,(1,'기록 목록(날짜·과목·챕터·유형·점수), 행 선택 → ST-05'),(2,'20건 단위 페이지')],
 ['같은 챕터 재풀이도 별도 행','기록이 없으면 학습 홈 이동 버튼과 빈 상태','통계·그래프 없음'])))

S.append(('student', spec('ST-07','학생 정보','학교·학년과 보호자 연결을 관리한다','/student/profile','학생',
 ['GET/PUT /api/user/student/profile','PUT /api/me/password','POST /api/user/student/link-code','GET /api/user/student/guardians','POST .../guardians/{id}/approve|reject','DELETE .../guardians/{id}'],
 user_shell('ST-07','/student/profile','학생 정보','김학생', f'''<h3 class="t">학생 정보</h3>
 <div class="card rel">{M(1)}<h4>학교 정보</h4><div class="row">{fld('이름','김학생')}<div class="grow">{fld('학교명','한빛중학교')}</div>{fld('학교급','중학교 ▾')}{fld('학년','2학년 ▾')}</div>
 <div class="row" style="margin-top:12px"><span class="btn p">저장</span><span class="btn rel">{M(2)}비밀번호 변경</span></div></div>
 <div class="card rel">{M(3)}<h4>보호자 연결</h4><div class="row"><div class="grow note">연결 코드 <b style="font-size:16px;letter-spacing:2px">K7M2Q9XA</b> · 23:41 남음</div><span class="btn">코드 재발급</span></div>
 <table class="g" style="margin-top:12px"><tr><th>보호자</th><th>상태</th><th></th></tr>
 <tr><td>이서연</td><td><span class="bd y">승인 대기</span></td><td><span class="btn s p">승인</span> <span class="btn s">거절</span></td></tr>
 <tr><td>김민수</td><td><span class="bd g">연결됨</span></td><td><span class="btn s">연결 해제</span></td></tr></table></div>'''),
 [A_ITEM,(1,'이름·학교명·학교급·학년 수정'),(2,'비밀번호 변경(현재 비밀번호 확인 모달)'),(3,'보호자 연결: 코드 발급(8자리·24시간), 요청 승인/거절, 연결 해제')],
 ['학년 변경 시 "오늘의 학습이 새 학년 기준으로 바뀝니다" 확인','재발급 시 이전 코드 무효','보호자 최대 2명','사용자 메뉴의 개인정보 수정도 이 화면으로 이동'])))

S.append(('student', spec('ST-08','학습 일정','학교 휴일·시험 일정과 개인 학습일을 관리한다','/student/calendar','학생',
 ['GET /api/user/student/calendar?month=','POST/PUT/DELETE /api/user/student/events','PUT/DELETE .../schedule-items/{id}/move'],
 user_shell('ST-08','/student/calendar','학습 일정','김학생', f'''<h3 class="t">학습 일정</h3>
 <div class="row" style="align-items:flex-start"><div class="card grow rel" style="flex:2">{M(1)}<div class="row" style="margin-bottom:8px"><span class="btn s">‹</span><b>2026년 11월</b><span class="btn s">›</span><div class="grow"></div><span class="btn s p">+ 일정 등록</span></div>
 <div class="cal"><div class="hd">일</div><div class="hd">월</div><div class="hd">화</div><div class="hd">수</div><div class="hd">목</div><div class="hd">금</div><div class="hd">토</div>
 <div class="h">8</div><div>9<em>수학</em></div><div>10<em>과학</em></div><div>11<em>수학</em></div><div>12<em>국어</em></div><div class="sel">13<em>수학</em><em>과학</em></div><div>14</div>
 <div class="h">15</div><div>16<em class="x">개교기념일</em></div><div>17<em>수학</em></div><div>18<em>과학</em></div><div>19<em>수학</em></div><div>20<em class="e">기말고사</em></div><div>21</div></div></div>
 <div class="col" style="flex:1"><div class="card rel">{M(2)}<h4>11월 13일 학습</h4><div class="item" style="font-size:12px">수학 · 일차함수 <span class="btn s">날짜 변경</span></div><div class="item" style="font-size:12px">과학 · 물질의 구성 <span class="bd b">17일에서 이동</span></div></div>
 <div class="card rel">{M(3)}<h4>학교 휴일 · 시험 일정</h4><div class="item" style="font-size:12px">개교기념일 11.16 <span class="btn s">수정</span></div><div class="item" style="font-size:12px">기말고사 11.20~11.24 · 수학, 과학 <span class="btn s">수정</span></div></div></div></div>'''),
 [A_ITEM,(1,'월간 달력: 배정 학습, 학교 휴일, 시험, 관리자 공휴일 표시'),(2,'선택 날짜 학습: 개인 학습일 변경·되돌리기'),(3,'학교 휴일·중간/기말고사 등록·수정·삭제(시험 과목 복수 선택)')],
 ['학습일 변경 가능: 오늘 이후 항목, 지난 7일 이내 미완료 항목 → 오늘 이후 날짜','변경해도 관리자 스케줄·콘텐츠는 바뀌지 않음','학교 휴일은 홈 안내만, 배정 학습 자동 이동 없음','시험 일정은 파일럿에서 표시용'])))

# ---------------- 학부모 ----------------
S.append(('parent', spec('PA-01','자녀 학습 결과','연결된 자녀의 풀이 기록을 확인한다','/parent/results','학부모',
 ['GET /api/user/parent/children','GET /api/user/parent/children/{id}/attempts'],
 user_shell('PA-01','/parent/results','자녀 학습 결과','이서연', f'''<h3 class="t">자녀 학습 결과</h3>
 <div class="row rel" style="margin-bottom:14px">{M(1)}<div style="width:200px">{fld('자녀','김학생 (중2) ▾')}</div><div class="row rel">{M(2)}{fld('기간','최근 30일 ▾')}{fld('과목','전체 ▾')}</div></div>
 <div class="card rel">{M(3)}<table class="g"><tr><th>풀이 날짜</th><th>과목</th><th>챕터</th><th>점수</th></tr>
 <tr><td>2026.11.13</td><td>수학</td><td>일차함수와 그래프</td><td>80점</td></tr>
 <tr><td>2026.11.12</td><td>과학</td><td>물질의 구성</td><td>67점</td></tr>
 <tr><td>2026.11.11</td><td>수학</td><td>식의 계산</td><td>90점</td></tr></table></div>
 <div class="card rel" style="text-align:center;font-size:13px;color:#6B7280">{M(4)}[빈 상태] 연결된 자녀가 없습니다. <span class="btn s">자녀 연결하기</span></div>'''),
 [A_ITEM,(1,'연결된 자녀 선택'),(2,'기간·과목 필터(선택 기능)'),(3,'풀이 목록: 날짜·과목·챕터·점수, 행 선택 → PA-02'),(4,'연결 자녀 없음 → PA-03')],
 ['LINKED 상태 자녀만 조회, 그 외 403','답안·문항별 정오 필드 미포함','진도율·학습시간 표시 없음'])))

S.append(('parent', spec('PA-02','결과 상세','선택 기록의 점수 요약을 본다','/parent/results/:attemptId','학부모',
 ['GET /api/user/parent/children/{id}/attempts/{attemptId}'],
 user_shell('PA-02','/parent/results/1024','자녀 학습 결과','이서연', f'''<h3 class="t">학습 결과 상세</h3><p class="sub">김학생 (중2)</p>
 <div class="card rel">{M(1)}<table class="g"><tr><th>과목</th><td>수학</td><th>챕터</th><td>일차함수와 그래프</td></tr><tr><th>유형</th><td>기본 문제</td><th>풀이 날짜</th><td>2026.11.13</td></tr></table></div>
 <div class="card row rel">{M(2)}<div style="font-size:40px;font-weight:800;color:#2563EB">80점</div><div class="sub" style="margin:0">맞힌 문항 8 / 전체 10</div></div>
 <div class="note rel">{M(3)}학생 답안과 문항별 결과는 보호자 화면에 표시하지 않습니다.</div>
 <div style="margin-top:14px"><span class="btn">목록으로</span></div>'''),
 [A_ITEM,(1,'과목·챕터·유형·풀이 날짜'),(2,'총점, 맞힌 수/전체'),(3,'노출 범위 안내')],
 ['연결되지 않은 자녀의 기록 ID 접근 시 403/404'])))

S.append(('parent', spec('PA-03','자녀 연결·계정 설정','자녀 연결과 보호자 계정을 관리한다','/parent/settings','학부모',
 ['POST /api/user/parent/links','DELETE .../links/{id}','POST .../links/{id}/consent','GET/PUT /api/user/parent/profile','PUT /api/me/password'],
 user_shell('PA-03','/parent/settings','계정 설정','이서연', f'''<h3 class="t">자녀 연결 및 계정 설정</h3>
 <div class="card rel">{M(1)}<h4>연결된 자녀</h4><div class="row"><div class="grow">{fld('자녀 연결 코드','8자리 코드 입력')}</div><span class="btn p" style="margin-top:18px">연결 요청</span></div>
 <table class="g" style="margin-top:12px"><tr><th>자녀</th><th>상태</th><th></th></tr>
 <tr><td>김학생 (중2)</td><td><span class="bd g">연결됨</span></td><td><span class="btn s">연결 해제</span></td></tr>
 <tr><td>김동생 (중1)</td><td><span class="bd y">학생 승인 대기</span></td><td></td></tr>
 <tr><td>박막내 (중1)</td><td><span class="bd r">가입 동의 필요</span></td><td><span class="btn s p rel">{M(2)}동의하기</span></td></tr></table></div>
 <div class="card rel">{M(3)}<h4>보호자 계정</h4><div class="row">{fld('이름','이서연')}<div class="grow">{fld('연락처','010-1234-5678')}</div></div>
 <div class="row" style="margin-top:12px"><span class="btn p">저장</span><span class="btn">비밀번호 변경</span></div></div>'''),
 [A_ITEM,(1,'연결 코드 입력 → 학생 승인 대기 → 연결됨, 연결 해제'),(2,'14세 미만 자녀 가입 동의 → 학생 계정 활성'),(3,'보호자 이름·연락처 수정, 비밀번호 변경')],
 ['만료·잘못된 코드는 오류 안내','보호자 1명당 자녀 최대 5명','로그아웃은 상단 사용자 메뉴에서만 제공'])))

# ---------------- 관리자 ----------------
S.append(('admin', spec('AD-01','학습 정보 목록','챕터별 콘텐츠 준비 상태를 한눈에 본다','/admin/contents','관리자',
 ['GET /api/admin/contents'],
 admin_shell('AD-01','/admin/contents', f'''<h3 class="t">학습 정보 관리</h3><p class="sub">과목·챕터별 학습자료와 문제, 준비 상태</p>
 <div class="row rel" style="margin-bottom:12px">{M(1)}{fld('학교급','중학교 ▾')}{fld('학년','2학년 ▾')}{fld('과목','수학 ▾')}<div class="grow"></div><span class="btn p rel" style="margin-top:18px">{M(2)}+ 과목·챕터 추가</span></div>
 <div class="card rel">{M(3)}<table class="g"><tr><th>챕터</th><th>학습자료</th><th>문항(기초/기본/심화)</th><th>AI 구성</th><th>검수</th><th>스케줄</th><th>수정일</th><th></th></tr>
 <tr><td>유리수와 순환소수</td><td>1</td><td>2 / 10 / 5</td><td><span class="bd g">완료</span></td><td><span class="bd g">승인</span></td><td><span class="bd b">가능</span></td><td>11.10</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>식의 계산</td><td>1</td><td>1 / 6 / 0</td><td><span class="bd y">생성 중</span></td><td><span class="bd">초안</span></td><td>불가</td><td>11.12</td><td><span class="btn s">상태 확인</span></td></tr>
 <tr><td>일차함수와 그래프</td><td>1</td><td>2 / 10 / 5</td><td><span class="bd g">완료</span></td><td><span class="bd y">검수 대기</span></td><td>불가</td><td>11.12</td><td><span class="btn s p">검수하기</span></td></tr></table></div>'''),
 [A_ITEM,(1,'학교급·학년·과목 필터'),(2,'과목·챕터 추가 → AD-02'),(3,'챕터별 수량, AI 구성·검수 상태, 스케줄 가능 여부, 편집(AD-03/04)·검수(AD-05) 이동')],
 ['스케줄 가능 = 필수 구성 COMPLETE + APPROVED','관리자 좌측 메뉴는 메뉴 권한(AD-10)에 따라 노출'])))

S.append(('admin', spec('AD-02','과목·챕터 편집','과목과 챕터를 등록·정렬·비활성화한다','/admin/subjects','관리자',
 ['GET/POST/PUT /api/admin/subjects','GET/POST/PUT /api/admin/subjects/{id}/chapters','PUT .../chapters/order'],
 admin_shell('AD-02','/admin/subjects', f'''<h3 class="t">과목·챕터 편집</h3>
 <div class="row" style="align-items:flex-start"><div class="card rel" style="width:260px">{M(1)}<h4>과목</h4>
 <div class="item">수학 · 중2 <span class="bd g">사용</span></div><div class="item">국어 · 중2 <span class="bd g">사용</span></div><div class="item">과학 · 중2 <span class="bd">미사용</span></div><span class="btn s">+ 과목 추가</span></div>
 <div class="col grow"><div class="card rel">{M(2)}<h4>과목 정보</h4><div class="row">{fld('과목명','수학')}{fld('학교급','중학교 ▾')}{fld('학년','2학년 ▾')}{fld('사용 여부','사용 ▾')}</div></div>
 <div class="card rel">{M(3)}<h4>챕터 (드래그로 순서 변경)</h4><table class="g"><tr><th>≡</th><th>순서</th><th>챕터명</th><th>설명</th><th>사용</th><th></th></tr>
 <tr><td>≡</td><td>1</td><td>유리수와 순환소수</td><td>유한소수와 순환소수</td><td>사용</td><td><span class="btn s">수정</span></td></tr>
 <tr><td>≡</td><td>2</td><td>식의 계산</td><td>지수법칙과 다항식</td><td>사용</td><td><span class="btn s">수정</span></td></tr>
 <tr><td>≡</td><td>3</td><td>일차함수와 그래프</td><td>기울기와 y절편</td><td>사용</td><td><span class="btn s">수정</span></td></tr></table>
 <div class="row" style="margin-top:10px"><span class="btn s">+ 챕터 추가</span><div class="grow"></div><span class="btn p">저장</span></div></div></div></div>'''),
 [A_ITEM,(1,'과목 목록·추가'),(2,'과목명·학교급·학년·사용 여부'),(3,'챕터 목록: 정렬(드래그), 이름·설명·사용 여부, 추가·수정')],
 ['학습 기록이 있는 과목·챕터는 삭제 불가, 비활성화만','비활성화 시 학생 화면에서 숨김'])))

S.append(('admin', spec('AD-03','학습자료 편집','챕터 핵심 학습 내용을 작성한다','/admin/chapters/:chapterId/materials','관리자',
 ['GET /api/admin/packages/{id}','POST/PUT/DELETE .../materials','POST /api/admin/files'],
 admin_shell('AD-03','/admin/chapters/31/materials', f'''<h3 class="t">학습자료 편집</h3><p class="sub">수학 · 일차함수와 그래프 · 버전 2 <span class="bd">초안</span></p>
 <div class="tabs rel">{M(1)}<span class="on">학습자료</span><span>문제은행</span><span>검수·AI</span></div>
 <div class="row" style="align-items:flex-start"><div class="card grow rel">{M(2)}{fld('제목','일차함수와 기울기')}
 <div class="fld" style="margin-top:10px">본문 (Markdown · LaTeX)<div class="inp" style="height:170px;align-items:flex-start;padding-top:8px">## 일차함수<br>$y = ax + b$ 에서 a는 기울기…</div></div>
 <div class="row rel" style="margin-top:10px">{M(3)}<span class="btn s">이미지 첨부</span><span class="sub" style="margin:0">graph.png · 대체 텍스트: 기울기 2인 직선</span></div>
 <div style="margin-top:10px">{fld('출처 (필수)','Daily Study 자체 제작')}</div></div>
 <div class="card rel" style="width:300px">{M(4)}<h4>미리보기</h4><p style="font-size:13px">일차함수 y = ax + b …</p><div class="ph" style="height:90px;margin-top:8px">그림</div></div></div>
 <div class="row rel">{M(5)}<div class="warn grow">누락: 심화 문제 3문항 부족</div><span class="btn">미리보기</span><span class="btn p">저장</span></div>'''),
 [A_ITEM,(1,'편집 탭: 학습자료(AD-03) / 문제은행(AD-04) / 검수·AI(AD-05)'),(2,'제목, 본문(마크다운·수식)'),(3,'이미지 첨부(5MB, 대체 텍스트 필수)'),(4,'학생 화면 미리보기'),(5,'필수 구성 누락 항목 표시, 저장')],
 ['DRAFT·REJECTED 버전만 편집 가능','승인본 편집 시 새 버전 생성 확인창','저장 시 필수 구성 자동 재계산'])))

S.append(('admin', spec('AD-04','문제은행 편집','챕터 문항과 정답·해설을 작성한다','/admin/chapters/:chapterId/questions','관리자',
 ['GET /api/admin/packages/{id}','POST/PUT/DELETE .../questions'],
 admin_shell('AD-04','/admin/chapters/31/questions', f'''<h3 class="t">문제은행 편집</h3><p class="sub">수학 · 일차함수와 그래프 · 버전 2</p>
 <div class="tabs"><span>학습자료</span><span class="on">문제은행</span><span>검수·AI</span></div>
 <div class="row" style="align-items:flex-start"><div class="card rel" style="width:280px">{M(1)}<h4>문항 목록</h4>
 <div class="tabs" style="margin-bottom:8px"><span>기초 2</span><span class="on">기본 10</span><span>심화 2</span></div>
 <div class="item" style="font-size:12px">1. 기울기 구하기</div><div class="item" style="font-size:12px;border-color:#2563EB">3. 지나지 않는 사분면</div><div class="item" style="font-size:12px">4. y절편</div><span class="btn s">+ 문항 추가</span></div>
 <div class="card grow rel">{M(2)}<div class="row">{fld('문항 구분','기본 ▾')}{fld('문항 유형','객관식 ▾')}{fld('난이도(선택)','보통 ▾')}</div>
 <div class="fld" style="margin-top:10px">문제 본문<div class="inp" style="height:60px">일차함수 y = -3x + 1 의 그래프가 지나지 않는 사분면은?</div></div>
 <div class="col rel" style="margin-top:10px">{M(3)}<div class="choice">○ ① 제1사분면</div><div class="choice">○ ② 제2사분면</div><div class="choice on">● ③ 제3사분면 (정답)</div><div class="choice">○ ④ 제4사분면</div></div>
 <div class="fld" style="margin-top:10px">해설 (필수)<div class="inp" style="height:50px">기울기가 음수이고 y절편이 양수이므로…</div></div>
 <div style="margin-top:10px">{fld('출처','Daily Study 자체 제작')}</div>
 <div class="row rel" style="margin-top:12px">{M(4)}<span class="btn">학생 화면 미리보기</span><div class="grow"></div><span class="btn p">저장</span></div></div></div>'''),
 [A_ITEM,(1,'구분별(기초 확인/기본/심화) 문항 목록, 추가'),(2,'구분·유형·난이도, 본문'),(3,'선택지 2~5개, 정답 1개 지정'),(4,'학생 화면 미리보기(ST-04 문항 뷰어 공용), 저장')],
 ['객관식은 정답이 정확히 1개','해설·출처 필수','파일럿은 객관식 우선, 단답형은 필요 시'])))

S.append(('admin', spec('AD-05','AI 학습 콘텐츠 준비','AI 생성·필수 구성 확인·검수·승인을 처리한다','/admin/ai-contents','관리자',
 ['POST /api/admin/chapters/{id}/ai-jobs','GET /api/admin/ai-jobs','POST /api/admin/packages/{id}/submit|approve|reject|suspend|resume','GET .../reviews'],
 admin_shell('AD-05','/admin/ai-contents', f'''<h3 class="t">AI 학습 콘텐츠 준비</h3><p class="sub">수학 · 일차함수와 그래프</p>
 <div class="card rel">{M(1)}<h4>AI 생성 요청</h4><div class="row">{fld('학습자료','1')}{fld('기초 확인','2')}{fld('기본','10')}{fld('심화','5')}<div class="grow">{fld('범위 메모','기울기, y절편, 그래프 평행이동')}</div><span class="btn p" style="margin-top:18px">생성 요청</span></div>
 <p class="sub" style="margin:8px 0 0">최근 작업: 11.12 14:02 <span class="bd g">생성 완료</span> · 모델 v1 · 프롬프트 v3</p></div>
 <div class="row" style="align-items:flex-start"><div class="card grow rel">{M(2)}<h4>필수 구성 확인</h4>
 <div class="item" style="font-size:12px">✓ 학습자료 1건</div><div class="item" style="font-size:12px">✓ 기초 확인 2 / 기본 10</div><div class="item" style="font-size:12px;color:#991B1B">✗ 심화 2 / 최소 3</div><div class="item" style="font-size:12px">✓ 정답·해설·출처</div></div>
 <div class="card grow rel">{M(3)}<h4>검수</h4><p style="font-size:12px">상태 <span class="bd y">검수 대기</span></p>
 <div class="fld" style="margin-top:8px">반려 사유<div class="inp" style="height:50px"></div></div>
 <div class="row" style="margin-top:10px"><span class="btn">미리보기</span><span class="btn">반려</span><span class="btn d">승인</span></div></div>
 <div class="card rel" style="width:220px">{M(4)}<h4>버전 이력</h4><p style="font-size:12px;line-height:1.8">v2 검수 대기<br>v1 승인 · 11.10<br>v1 반려 · 11.09</p><span class="btn s">사용 중지</span></div></div>'''),
 [A_ITEM,(1,'AI 생성 요청: 구분별 수량, 범위 메모 / 작업 상태(대기·생성 중·완료·실패, 재시도)'),(2,'필수 구성 자동 검사 결과와 누락 항목'),(3,'검수: 미리보기, 반려(사유 필수), 승인(필수 구성 완료 시 활성)'),(4,'버전·검수 이력, 사용 중지/재개')],
 ['AI 결과는 항상 DRAFT로 저장, 자동 게시 없음','승인 시 챕터의 현재 제공 버전 전환','사용 중지 시 학생 화면에서 즉시 숨김','승인·반려·중지는 감사 로그 기록'])))

S.append(('admin', spec('AD-06','일일 학습 스케줄','승인된 콘텐츠를 날짜별로 편성·게시한다','/admin/schedules','관리자',
 ['GET /api/admin/schedules?month=','PUT /api/admin/schedules/{date}','POST .../{id}/publish|cancel','GET /api/admin/schedulable-contents'],
 admin_shell('AD-06','/admin/schedules', f'''<h3 class="t">일일 학습 스케줄</h3>
 <div class="row rel" style="margin-bottom:10px">{M(1)}{fld('학교급','중학교 ▾')}{fld('학년','2학년 ▾')}{fld('과목','전체 ▾')}</div>
 <div class="row" style="align-items:flex-start"><div class="card rel" style="width:380px">{M(2)}<b style="font-size:13px">2026년 11월</b>
 <div class="cal" style="margin-top:8px"><div class="hd">일</div><div class="hd">월</div><div class="hd">화</div><div class="hd">수</div><div class="hd">목</div><div class="hd">금</div><div class="hd">토</div>
 <div class="h">8</div><div>9<em>게시</em></div><div>10<em>게시</em></div><div>11<em>게시</em></div><div>12<em>게시</em></div><div class="sel">13<em class="e">임시</em></div><div>14</div></div></div>
 <div class="col grow"><div class="card rel">{M(3)}<h4>11월 13일 금요일 편성 <span class="bd y">임시 저장</span></h4>
 <div class="item" style="font-size:12px"><span class="num">1</span><div class="grow">수학 · 일차함수와 그래프 · 기본10 심화5</div><span class="btn s">↑↓</span><span class="btn s">삭제</span></div>
 <div class="item" style="font-size:12px"><span class="num">2</span><div class="grow">과학 · 물질의 구성 · 기본8 심화3</div><span class="btn s">↑↓</span><span class="btn s">삭제</span></div>
 <div class="row">{fld('공개 시간','00:00')}<div class="grow"></div><span class="btn">학생 화면 미리보기</span><span class="btn">저장</span><span class="btn p">게시</span><span class="btn">게시 취소</span></div></div>
 <div class="card rel">{M(4)}<h4>배정 가능한 콘텐츠 (승인 완료만)</h4><table class="g"><tr><th>과목·챕터</th><th>자료</th><th>문항</th><th>버전</th><th></th></tr>
 <tr><td>수학 · 유리수와 순환소수</td><td>1</td><td>17</td><td>v1</td><td><span class="btn s p">배정</span></td></tr></table></div></div></div>'''),
 [A_ITEM,(1,'학교급·학년·과목 필터'),(2,'월간 달력: 편성 상태, 공휴일(AD-11) 표시'),(3,'선택 날짜 편성: 순서, 공개 시간, 미리보기·저장·게시·게시 취소'),(4,'스케줄 가능 콘텐츠만 검색·배정')],
 ['미승인 콘텐츠는 목록에 없음, API로 넣어도 409','공휴일은 표시만, 편성 차단 안 함','게시 취소 시 학생 홈에서 즉시 제외, 풀이 기록은 유지','게시·취소는 감사 로그 기록'])))

S.append(('admin', spec('AD-07','서비스 설정','공지·점검·기본 설정과 이력을 관리한다','/admin/settings','관리자',
 ['GET/PUT /api/admin/settings','GET /api/admin/settings/history','GET/POST/PUT /api/admin/notices','GET /api/admin/audit-logs'],
 admin_shell('AD-07','/admin/settings', f'''<h3 class="t">서비스 설정</h3>
 <div class="card rel">{M(1)}<div class="row"><h4 class="grow">공지 및 점검 안내</h4><span class="btn s p">+ 공지 작성</span></div>
 <table class="g"><tr><th>제목</th><th>기간</th><th>상태</th><th></th></tr><tr><td>서비스 점검 안내</td><td>11.14~11.15</td><td><span class="bd g">게시 중</span></td><td><span class="btn s">편집</span></td></tr></table></div>
 <div class="card rel">{M(2)}<h4>서비스 기본 설정</h4><table class="g"><tr><td>서비스 점검 모드</td><td>꺼짐 ◯</td><td>신규 가입 허용</td><td>켜짐 ●</td></tr>
 <tr><td>기본 시간대</td><td>Asia/Seoul</td><td>필수 문항 수(기초/기본/심화)</td><td>1 / 5 / 3</td></tr></table></div>
 <div class="card rel">{M(3)}<div class="tabs"><span class="on">설정 변경 이력</span><span>감사 로그</span></div><table class="g"><tr><th>일시</th><th>항목</th><th>변경자</th><th>내용</th></tr><tr><td>11.12 15:20</td><td>가입 허용</td><td>운영 관리자</td><td>꺼짐 → 켜짐</td></tr></table></div>'''),
 [A_ITEM,(1,'공지 작성·게시·종료(기간 지정), 로그인 후 상단 배너'),(2,'점검 모드, 가입 허용, 시간대, 콘텐츠 필수 구성 기준'),(3,'설정 변경 이력, 감사 로그 조회')],
 ['점검 모드 ON → 관리자 외 503 점검 화면','설정 변경 시 이력 자동 기록','학생 성적 노출 없음'])))

S.append(('admin', spec('AD-08','공통코드 관리','서비스 공통 코드를 관리한다','/admin/codes','관리자',
 ['GET/POST/PUT /api/admin/code-groups/{group}/codes'],
 admin_shell('AD-08','/admin/codes', f'''<h3 class="t">공통코드 관리</h3>
 <div class="row rel" style="margin-bottom:12px">{M(1)}{fld('그룹','전체 ▾')}{fld('상태','사용 ▾')}<div class="grow">{fld('검색','코드 또는 표시명')}</div><span class="btn p" style="margin-top:18px">+ 코드 등록</span></div>
 <div class="card rel">{M(2)}<table class="g"><tr><th>그룹 코드</th><th>그룹명</th><th>코드</th><th>표시명</th><th>정렬</th><th>상태</th><th></th></tr>
 <tr><td>USER_ROLE</td><td>사용자 역할</td><td>STUDENT</td><td>학생</td><td>1</td><td>사용</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>USER_ROLE</td><td>사용자 역할</td><td>PARENT</td><td>학부모</td><td>2</td><td>사용</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>REVIEW_STATUS</td><td>검수 상태</td><td>APPROVED</td><td>승인</td><td>3</td><td>사용</td><td><span class="btn s">편집</span></td></tr></table></div>'''),
 [A_ITEM,(1,'그룹·상태 필터, 검색, 코드 등록'),(2,'코드 목록: 그룹, 코드값, 표시명, 정렬, 사용 여부, 편집')],
 ['코드값은 생성 후 변경 불가, 비활성화만','시스템 필수 코드는 비활성화 불가 표시'])))

S.append(('admin', spec('AD-09','메뉴 관리','역할별 메뉴 계층과 경로를 관리한다','/admin/menus','관리자',
 ['GET/POST/PUT/DELETE /api/admin/menus'],
 admin_shell('AD-09','/admin/menus', f'''<h3 class="t">메뉴 관리</h3>
 <div class="tabs rel">{M(1)}<span class="on">관리자</span><span>학생</span><span>학부모</span></div>
 <div class="card rel">{M(2)}<div class="row"><div class="grow"></div><span class="btn s p">+ 메뉴 추가</span></div><table class="g"><tr><th>메뉴 코드</th><th>메뉴명</th><th>상위</th><th>경로</th><th>정렬</th><th>사용</th><th></th></tr>
 <tr><td>-</td><td>시스템 관리</td><td>없음</td><td>-</td><td>3</td><td>예</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>AD-08</td><td>　공통코드 관리</td><td>시스템 관리</td><td>/admin/codes</td><td>2</td><td>예</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>AD-09</td><td>　메뉴 관리</td><td>시스템 관리</td><td>/admin/menus</td><td>3</td><td>예</td><td><span class="btn s">편집</span></td></tr></table></div>'''),
 [A_ITEM,(1,'영역(관리자/학생/학부모) 탭'),(2,'메뉴 트리: 메뉴 코드(화면 ID), 이름, 상위, 경로, 정렬, 사용 여부')],
 ['초기 데이터는 메뉴구조도.md 기준','하위 메뉴가 있으면 삭제 불가'])))

S.append(('admin', spec('AD-10','메뉴 권한 관리','역할별 메뉴 접근·CRUD 권한을 설정한다','/admin/permissions','관리자',
 ['GET/PUT /api/admin/permissions?role='],
 admin_shell('AD-10','/admin/permissions', f'''<h3 class="t">메뉴 권한 관리</h3>
 <div class="row rel" style="margin-bottom:12px">{M(1)}<span class="btn p">관리자</span><span class="btn">학생</span><span class="btn">학부모</span></div>
 <div class="card rel">{M(2)}<table class="g"><tr><th>메뉴</th><th>접근</th><th>조회</th><th>등록</th><th>수정</th><th>삭제</th></tr>
 <tr><td>학습 정보</td><td>☑</td><td>☑</td><td>☑</td><td>☑</td><td>☑</td></tr><tr><td>일일 학습 스케줄</td><td>☑</td><td>☑</td><td>☑</td><td>☑</td><td>☑</td></tr>
 <tr><td>사용자 관리</td><td>☑</td><td>☑</td><td>☐</td><td>☑</td><td>☐</td></tr><tr><td>공통코드 관리</td><td>☑</td><td>☑</td><td>☑</td><td>☑</td><td>☐</td></tr></table>
 <div class="row rel" style="margin-top:10px">{M(3)}<span class="note grow">저장 후 해당 역할의 다음 요청부터 적용됩니다.</span><span class="btn p">권한 저장</span></div></div>'''),
 [A_ITEM,(1,'역할 선택'),(2,'메뉴별 접근·조회·등록·수정·삭제 체크'),(3,'저장 및 적용 안내')],
 ['프론트 버튼 노출과 서버 API 권한 검사에 동시 적용','권한 변경은 감사 로그 기록','자기 자신의 AD-10 접근 권한 해제는 차단'])))

S.append(('admin', spec('AD-11','공휴일 관리','공휴일과 임시 휴무일을 등록한다','/admin/holidays','관리자',
 ['GET/POST/PUT/DELETE /api/admin/holidays?year='],
 admin_shell('AD-11','/admin/holidays', f'''<h3 class="t">공휴일 관리</h3>
 <div class="row rel" style="margin-bottom:12px">{M(1)}<span class="btn p">2026년</span><span class="btn">2027년</span><div class="grow"></div><span class="btn p">+ 공휴일 등록</span></div>
 <div class="card rel">{M(2)}<table class="g"><tr><th>날짜</th><th>공휴일명</th><th>구분</th><th>운영 적용</th><th></th></tr>
 <tr><td>2026.01.01</td><td>신정</td><td>법정 공휴일</td><td>적용</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>2026.03.01</td><td>삼일절</td><td>법정 공휴일</td><td>적용</td><td><span class="btn s">편집</span></td></tr>
 <tr><td>2026.11.20</td><td>시스템 점검 휴무</td><td>임시 휴무</td><td>적용</td><td><span class="btn s">편집</span></td></tr></table></div>'''),
 [A_ITEM,(1,'연도 선택, 공휴일 등록'),(2,'날짜·이름·구분·운영 적용 여부, 편집·삭제')],
 ['AD-06·ST-08 달력에 표시','같은 날짜 중복 등록 불가'])))

S.append(('admin', spec('AD-12','사용자 관리','계정 상태·역할·연결 관계를 관리한다','/admin/users','관리자',
 ['GET /api/admin/users','PUT /api/admin/users/{id}/status|role','POST /api/admin/users/{id}/password-reset'],
 admin_shell('AD-12','/admin/users', f'''<h3 class="t">사용자 관리</h3>
 <div class="row rel" style="margin-bottom:12px">{M(1)}{fld('역할','전체 ▾')}{fld('상태','전체 ▾')}<div class="grow">{fld('검색','이름 또는 이메일')}</div></div>
 <div class="row" style="align-items:flex-start"><div class="card grow rel">{M(2)}<table class="g"><tr><th>이름</th><th>이메일</th><th>역할</th><th>상태</th><th>가입일</th></tr>
 <tr style="background:#EFF6FF"><td>김학생</td><td>min***@example.com</td><td>학생</td><td><span class="bd g">활성</span></td><td>2026.10.18</td></tr>
 <tr><td>이서연</td><td>seo***@example.com</td><td>학부모</td><td><span class="bd g">활성</span></td><td>2026.10.19</td></tr>
 <tr><td>박막내</td><td>mak***@example.com</td><td>학생</td><td><span class="bd y">동의 대기</span></td><td>2026.11.02</td></tr></table></div>
 <div class="card rel" style="width:280px">{M(3)}<h4>김학생</h4><p style="font-size:12px;line-height:1.8">한빛중학교 · 중2<br>연결 보호자: 이서연, 김민수</p>
 <div class="col" style="margin-top:10px">{fld('역할','학생 ▾')}{fld('상태','활성 ▾')}<span class="btn">비밀번호 초기화 메일</span><span class="btn p">저장</span></div></div></div>'''),
 [A_ITEM,(1,'역할·상태 필터, 이름/이메일 검색'),(2,'사용자 목록(이메일 마스킹)'),(3,'상세: 연결 관계, 역할 변경, 활성/정지, 비밀번호 초기화')],
 ['성적·학습 기록 표시 안 함','정지·역할 변경 시 해당 사용자 세션 폐기','역할 변경·정지는 감사 로그 기록'])))

# ---------------- cover ----------------
GROUP_LABEL = {'auth':'인증','student':'학생','parent':'학부모','admin':'관리자'}
rows = ''
import re
for g,h in S:
    sid = re.search(r'id="([A-Z]{2}-\d\d)"', h).group(1)
    nm = re.search(r'<h1>(.*?)</h1>', h).group(1)
    path = re.search(r'경로</td><td>(.*?)</td>', h).group(1)
    rows += f'<tr><td>{GROUP_LABEL[g]}</td><td><b>{sid}</b></td><td>{nm}</td><td>{path}</td></tr>'
cover = f'''<section class="cover" id="COVER"><h1>Daily Study 화면설계서</h1>
<p class="meta">파일럿 웹 · v1.0 · 2026-12-03 · 기준 문서: docs/11_화면컨텐츠.md, 메뉴구조도.md, 14_API목록.md</p>
<div class="grid"><div class="box"><h3>표기 규칙</h3>화면 ID: AU(인증) · ST(학생) · PA(학부모) · AD(관리자)<br><b class="n">1</b> 번호 마커 = 우측 "화면 요소" 설명과 대응<br><b class="n">A</b> = 상단 공통 영역</div>
<div class="box"><h3>공통 상태</h3>로딩 · 빈 목록 · 입력 오류 · 403 권한 없음 · 401 재로그인 · 서버 오류(재시도) · 미저장 이탈 확인</div>
<div class="box"><h3>파일럿 제외</h3>진도율 · 학습 통계 · 랭킹 · 배지 · 시험 대비 모드 · 오답 노트 — 어떤 화면에도 표시하지 않음</div></div>
<table><tr><th style="width:110px">영역</th><th style="width:110px">화면 ID</th><th>화면명</th><th>경로</th></tr>{rows}</table></section>'''

def page(body):
    return f'<!DOCTYPE html><html lang="ko"><head><meta charset="utf-8"><style>{CSS}</style></head><body>{body}</body></html>'

parts = {
 '1_cover_auth': cover + ''.join(h for g,h in S if g=='auth'),
 '2_student': ''.join(h for g,h in S if g=='student'),
 '3_parent_admin_a': ''.join(h for g,h in S if g=='parent') + ''.join(h for g,h in S if g=='admin')[:0],
}
admin = [h for g,h in S if g=='admin']
parts['3_parent_admin_a'] = ''.join(h for g,h in S if g=='parent') + ''.join(admin[:6])
parts['4_admin_b'] = ''.join(admin[6:])
os.makedirs(os.path.join(OUT, 'figma-import'), exist_ok=True)
for k,v in parts.items():
    with open(os.path.join(OUT, 'figma-import', k + '.html'), 'w', encoding='utf-8') as f:
        f.write(page(v))
with open(os.path.join(OUT, '화면설계서.html'), 'w', encoding='utf-8') as f:
    f.write(page(cover + ''.join(h for g,h in S)))
print(len(S), 'screens')
