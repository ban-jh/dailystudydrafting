/**
 * 폼 입력 검증. 통과하면 null, 아니면 화면에 보여줄 메시지를 돌려준다.
 * 규칙은 11_화면컨텐츠 "입력 규칙"을 따르고, 서버도 같은 규칙으로 다시 검사한다.
 */
export type Validator = (value: string) => string | null

export const required =
  (label: string): Validator =>
  (value) =>
    value.trim() ? null : `${label}을(를) 입력하세요.`

export const maxLength =
  (max: number): Validator =>
  (value) =>
    value.length <= max ? null : `${max}자 이하로 입력하세요.`

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/

/** 이메일 형식, 최대 100자 */
export const email: Validator = (value) => {
  if (value.length > 100) return '이메일은 100자 이하로 입력하세요.'
  return EMAIL_RE.test(value) ? null : '이메일 형식이 올바르지 않습니다.'
}

/** 비밀번호 8~64자, 영문·숫자·특수문자 중 2종 이상 */
export const password: Validator = (value) => {
  if (value.length < 8 || value.length > 64) return '비밀번호는 8~64자로 입력하세요.'
  const kinds = [/[A-Za-z]/, /\d/, /[^A-Za-z\d\s]/].filter((re) => re.test(value)).length
  return kinds >= 2 ? null : '영문·숫자·특수문자 중 2종 이상을 섞어 주세요.'
}

export const sameAs =
  (other: () => string, message = '비밀번호가 일치하지 않습니다.'): Validator =>
  (value) =>
    value === other() ? null : message

/** 인증번호 6자리 숫자 */
export const verificationCode: Validator = (value) =>
  /^\d{6}$/.test(value) ? null : '인증번호 6자리를 입력하세요.'

/** 앞에서부터 검사해 첫 번째 오류 메시지를 돌려준다. */
export function validate(value: string, ...validators: Validator[]): string | null {
  for (const v of validators) {
    const message = v(value)
    if (message) return message
  }
  return null
}
