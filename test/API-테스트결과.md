# 백엔드 API 검증 결과

2026-12-04 15:55 KST · Windows · Maven Surefire 3.5.6 · 실행 명령 `mvn -o test` (backend 디렉터리).

## 검증 결론

문서와 컨트롤러의 HTTP 메서드·경로 118개가 모두 일치했다. 비교할 때 쿼리 문자열은 제외하고 경로 변수 이름은 같은 자리표시자로 취급했다. 정상 응답까지 확인한 API는 공개 파일 조회 1개다. 나머지 117개는 이번 실행에서 업무 결과를 확인하지 못했다.

| 인수 케이스 | 상태 | 관찰한 결과 |
|---|---|---|
| API-017 / FILE-01 | 통과 | 임시 저장소에 기록한 PNG의 발급 URL을 MockMvc로 조회했다. HTTP 200, image/png, 응답 바이트가 입력과 일치했다. |
| API-017 / FILE-02 | 통과 | 없는 파일을 조회해 HTTP 404, success=false, error=NOT_FOUND를 확인했다. |
| API-001~016, API-018~118 | 업무 동작 미확인 | 통합 테스트용 MariaDB·Redis 준비 단계에서 중단되어 이 API들의 정상 응답을 입증할 실행 기록이 없다. |

공개 파일 테스트는 실제 컨트롤러·예외 처리기·파일 저장소를 사용하는 독립 MockMvc 테스트다. 인증 필터, 관리자 업로드 및 배포 서버까지의 경로는 이번 실행 범위에서 검증되지 않았다.

## 자동 테스트 집계

전체 빌드 결과는 **BUILD FAILURE**다. Surefire가 기록한 48건은 통과한 검증 39건과 테스트 클래스 초기화 오류 9건이다. 초기화가 중단된 9개 클래스에 선언된 테스트 메서드는 50개다.

| 테스트 클래스 | 통과 | 초기화 차단으로 미실행 |
|---|---:|---:|
| AiJobIntegrationTest | 0 | 6 |
| ContentIntegrationTest | 0 | 7 |
| ContentRulesTest | 17 | 0 |
| ScheduleIntegrationTest | 0 | 3 |
| MasterDataIntegrationTest | 0 | 3 |
| SystemIntegrationTest | 0 | 5 |
| AuthIntegrationTest | 0 | 12 |
| LogMaskingTest | 6 | 0 |
| ApiPermissionCoverageTest | 0 | 1 |
| PageQueryTest | 2 | 0 |
| ErrorResponseFormatTest | 1 | 0 |
| PublicFileApiTest | 2 | 0 |
| ParentIntegrationTest | 0 | 5 |
| StudentIntegrationTest | 0 | 8 |
| StudyRulesTest | 11 | 0 |
| **합계** | **39** | **50** |

## 차단 원인과 재실행

Docker 클라이언트는 설치되어 있지만 이 실행 환경에서 Docker Desktop Linux 엔진의 named pipe 연결이 permission denied로 거부되었다. Testcontainers는 `Could not find a valid Docker environment`를 기록했고 후속 클래스에서도 공통 테스트 기반 초기화가 실패했다. 이 오류는 API 요청을 보내기 전에 발생했다.

Docker 엔진에 접근할 수 있는 환경에서 아래 명령으로 동일한 테스트를 다시 실행한다. 각 검증 결과는 `backend/target/surefire-reports/TEST-*.xml`에 생성된다. 이전 개발 체크리스트의 통과 기록은 위 집계에서 제외했다.

```powershell
cd backend
docker info
mvn test
```

## 통과한 검증 상세

| 테스트 클래스 | 실행된 케이스 |
|---|---|
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[1] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[2] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[3] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[4] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[5] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[6] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[7] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[8] |
| ContentRulesTest | 규칙을_벗어난_전이는_INVALID_STATE(Action, String)[9] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[1] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[2] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[3] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[4] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[5] |
| ContentRulesTest | 허용된_상태_전이(Action, String)[6] |
| ContentRulesTest | 정답_없음_선택지_중복_출처_없음을_찾는다 |
| ContentRulesTest | 기준을_모두_채우면_COMPLETE |
| LogMaskingTest | Bearer_토큰과_JWT를_가린다 |
| LogMaskingTest | 비슷한_이름의_다른_키는_가리지_않는다 |
| LogMaskingTest | 비밀번호와_토큰_키의_값을_가린다 |
| LogMaskingTest | 관계없는_숫자와_문장은_그대로_둔다 |
| LogMaskingTest | 이메일은_앞_두_글자만_남긴다 |
| LogMaskingTest | 휴대전화_가운데를_가린다 |
| PageQueryTest | 기본값과_최대값을_적용한다 |
| PageQueryTest | 전체_페이지_수를_계산한다 |
| ErrorResponseFormatTest | 업무_예외는_오류_코드와_상태로_바뀐다 |
| PublicFileApiTest | reportsMissingFile |
| PublicFileApiTest | returnsStoredPng |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[1] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[2] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[3] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[4] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[5] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[6] |
| StudyRulesTest | 점수는_맞힌_수_나누기_전체_곱하기_100_반올림(int, int, int)[7] |
| StudyRulesTest | 연결_코드는_8자리_혼동_문자_제외 |
| StudyRulesTest | 객관식은_정답_선택지일_때만_맞다 |
| StudyRulesTest | 옮길_수_있는_항목은_오늘_이후_또는_지난_7일_안의_미완료 |
| StudyRulesTest | 단답형은_공백과_대소문자를_무시한다_미응답은_오답 |
