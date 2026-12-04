# Daily Study

매일 내 교과서에 맞춘 학습 콘텐츠와 문제를 제공하는 파일럿 서비스.
기획·설계 문서는 [docs](docs/)에, 개발 기준은 [docs/12_개발기준.md](docs/12_개발기준.md)에 있다.

## 구조

한 저장소에서 개발하고, 배포는 서비스 3개로 나눠 띄운다.

```text
backend/            api        Spring Boot 4 · Java 17 · MyBatis · Flyway (학생·학부모·관리자 통합 API)
frontend/           npm workspaces
  shared/                      API 클라이언트·세션·라우터 가드·디자인 토큰(A안)·공통 컴포넌트
  user-web/         user-web   학생·학부모 화면 (Vue 3 · Vite · Tailwind)
  admin-web/        admin-web  관리자 화면
infra/              docker-compose, nginx 설정
docs/               기획·화면·데이터·API 문서, 디자인 시안(23_디자인시안)
```

| 서비스 | 로컬 개발 | Docker (infra) | API 경로 |
|---|---|---|---|
| api | http://localhost:8080 (Swagger: `/swagger-ui.html`) | :8080 | `/api/auth`, `/api/user/**`, `/api/admin/**`, `/api/public/**` |
| user-web | http://localhost:5173 | :8081 | Nginx가 `/api/admin/**` 차단 |
| admin-web | http://localhost:5174/admin/login | :8082 | Nginx가 `/api/user/**` 차단 |

## 로컬 실행

준비물: Java 17, Maven 3.9, Node 24, Docker.

```bash
# 1) Redis·메일(Mailpit) 띄우기 (로컬 DB 도 쓰려면 mariadb 를 함께)
cd infra && docker compose up -d redis mailpit

# 2) API (local 프로필, Flyway가 스키마 생성)
#    DB 등 접속 정보는 backend/.env 에 적는다(커밋 안 됨). OS 환경변수가 있으면 그 값이 우선.
cp backend/.env.example backend/.env
cd backend && mvn spring-boot:run

# 3) 프론트 (frontend 폴더에서)
cd frontend && npm install
npm run dev:user     # http://localhost:5173
npm run dev:admin    # http://localhost:5174
```

API 목록과 구현 현황은 [docs/14_API목록.md](docs/14_API목록.md), [docs/개발/API개발체크리스트.md](docs/개발/API개발체크리스트.md)에 있다.
로컬 첫 관리자 계정은 `backend/.env` 의 `ADMIN_INITIAL_EMAIL`·`ADMIN_INITIAL_PASSWORD` 로 기동 시 만들어진다.
AI 콘텐츠 생성을 쓰려면 `backend/.env` 에 `AI_API_KEY`(Claude API 키)를 넣는다. 없으면 생성 요청은 실패로 기록된다.

화면이 API 에 연결되기 전에 화면만 보려면 `frontend/user-web/.env.development.local`에
`VITE_DEV_MOCK_ROLE=STUDENT`(또는 `PARENT`), `frontend/admin-web/.env.development.local`에 `VITE_DEV_MOCK_ROLE=ADMIN`을 넣는다. 개발 서버에서만 동작한다.

## 배포 (서비스별)

```bash
cd infra && cp .env.example .env   # 값 채우기 (JWT_SECRET 필수)
docker compose --profile app up -d --build             # 전체
docker compose --profile app up -d --build admin-web   # 관리자 화면만 다시 배포
```

## 검사

```bash
cd backend && mvn verify      # 통합 테스트가 Testcontainers 로 MariaDB·Redis 를 띄운다(Docker 필요)
cd frontend && npm run typecheck && npm test && npm run build
```

CI(`.github/workflows/ci.yml`)가 같은 검사를 PR마다 실행한다.
