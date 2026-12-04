import DOMPurify from 'dompurify'
import katex from 'katex'
import { marked } from 'marked'

/**
 * 학습자료·문항 본문(마크다운 + LaTeX)을 안전한 HTML 로 바꾼다.
 * $$...$$ 는 블록 수식, $...$ 는 문장 속 수식. 수식을 먼저 자리표시자로 빼서 마크다운이 건드리지 않게 한다.
 * 결과는 DOMPurify 로 정리한다(관리자 입력이라도 스크립트는 남기지 않는다).
 */
export function renderMarkdown(source: string | null | undefined): string {
  if (!source) return ''
  const formulas: string[] = []
  const stash = (tex: string, display: boolean) => {
    formulas.push(katex.renderToString(tex, { displayMode: display, throwOnError: false, output: 'htmlAndMathml' }))
    return `@@MATH${formulas.length - 1}@@`
  }
  let text = source.replace(/\$\$([\s\S]+?)\$\$/g, (_, tex: string) => stash(tex.trim(), true))
  text = text.replace(/(^|[^\\$])\$([^\n$]+?)\$/g, (_, before: string, tex: string) => before + stash(tex.trim(), false))
  let html = marked.parse(text, { async: false, gfm: true, breaks: true }) as string
  html = html.replace(/@@MATH(\d+)@@/g, (_, i: string) => formulas[Number(i)])
  return DOMPurify.sanitize(html, { USE_PROFILES: { html: true, mathMl: true } })
}
