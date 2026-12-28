import type { CaseStatus, RuleCode } from './api'

const WEEK = '일월화수목금토'
const parts = (iso: string) => {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number)
  return { m, d, w: WEEK[new Date(y, m - 1, d).getDay()] }
}
export const day = (iso: string) => {
  const { m, d, w } = parts(iso)
  return `${m}월 ${d}일 (${w})`
}
export const dayTime = (iso: string) => `${day(iso)} ${iso.slice(11, 16)}`
export const won = (n: number) => `${n.toLocaleString('ko-KR')}원`
export const percent = (n: number) => `${Math.round(n * 100)}%`

export const STATUS: Record<CaseStatus, { label: string; tone: string }> = {
  SELF_CHECK: { label: '본인 응답 대기', tone: 'warn' },
  GUARDIAN_NOTIFIED: { label: '보호자에게 알림', tone: 'alert' },
  RESOLVED_SAFE: { label: '본인 안전 확인', tone: 'ok' },
  CLOSED_BY_GUARDIAN: { label: '보호자 확인 완료', tone: 'ok' },
  CLOSED_NO_RESPONSE: { label: '무응답 종료', tone: 'muted' },
}
export const CODE: Record<RuleCode, string> = {
  HELP: '도움 요청', GAP: '무소비', DROP: '소비 급감', NIGHT: '심야 결제', SPIKE: '고액 결제',
}
export const LABEL_TYPE: Record<string, string> = {
  STOP: '소비 중단', DROP: '소비 급감', NIGHT: '심야 결제', SPIKE: '고액 결제',
}
