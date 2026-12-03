# 21_화면설계서

Daily Study 파일럿 웹의 화면설계서다. 표지 1장과 화면 29장(인증 6, 학생 8, 학부모 3, 관리자 12)으로 구성된다.

- Figma: [Daily Study 화면설계서 (파일럿)](https://www.figma.com/design/MYb7Avx53m5iyabATDzMjl)
- 기준 문서: [11_화면컨텐츠.md](../11_화면컨텐츠.md), [메뉴구조도.md](../메뉴구조도.md), [14_API목록.md](../14_API목록.md)

## 파일

| 파일 | 설명 |
|---|---|
| `화면설계서.html` | 전체 화면설계서. 브라우저로 열어 본다 |
| `gen_spec.py` | 화면설계서 HTML 생성 스크립트. 화면 내용은 이 파일에서 고친다 |
| `figma-import/*.html` | Figma 가져오기용 분할본(한 번에 20개 프레임 제한 때문에 4개로 나눔) |

## 화면 장 구성

- 상단: 화면 ID, 화면명, 목적, 경로, 사용자
- 왼쪽: 와이어프레임. 빨간 번호 마커는 오른쪽 "화면 요소" 번호와 대응하고, `A`는 상단 공통 영역이다
- 오른쪽: 화면 요소, 업무 규칙·예외, 관련 API

## 수정 방법

1. `gen_spec.py`의 해당 화면 `spec(...)` 블록을 고친다.
2. 다시 생성한다.

```powershell
python gen_spec.py
```

3. 변경한 화면이 들어 있는 `figma-import/` 분할본을 Figma MCP `html_to_figma`(cssSelector `.cover, .spec`)로 다시 가져오고, 이전 프레임과 바꾼다.

화면 기획 문서(11_화면컨텐츠.md)가 바뀌면 이 설계서도 함께 갱신한다.
