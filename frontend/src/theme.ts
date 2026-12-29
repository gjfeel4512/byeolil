export type Theme = 'auto' | 'light' | 'dark'
const KEY = 'theme' // index.html의 첫 스크립트도 같은 이름을 읽는다

export const savedTheme = (): Theme => {
  try {
    const t = localStorage.getItem(KEY)
    return t === 'light' || t === 'dark' ? t : 'auto'
  } catch {
    return 'auto'
  }
}
/** 화면 색을 바꾸고 이 기기에 기억한다. auto는 기기 설정을 따른다. */
export const applyTheme = (t: Theme) => {
  if (t === 'auto') delete document.documentElement.dataset.theme
  else document.documentElement.dataset.theme = t
  try {
    if (t === 'auto') localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, t)
  } catch { /* 저장이 막힌 브라우저에서는 이번에만 적용된다 */ }
}
