import { useState } from 'react'
import { useApi, type AgentLogs as Logs, type Route } from '../api'
import { dayTime } from '../format'

const ROUTE: Record<Route, string> = {
  MODEL: 'AI 답변', SHORT: '짧은 정해진 답', EMERGENCY: '응급 안내', CRISIS: '위기 상담 안내', SCAM: '사기 예방 안내',
  MEDICAL: '의료 안내', INVEST: '투자 안내', SETTING: '설정 안내', OUTSIDE: '모르는 내용 안내', FAILED: '답하지 못함',
}
const TOOL: Record<string, string> = {
  get_status: '안부 조회', get_spending: '소비 조회', get_money: '자산 조회', get_guardians: '보호자 조회',
  propose_safe: '별일 없어요 버튼', propose_help: '보호자 알림 버튼',
}
const seconds = (ms: number) => `${(ms / 1000).toFixed(1)}초`

/** 별이가 받은 질문과 답. 누구의 대화인지는 서버가 보내지 않는다. */
export function AgentLogs() {
  const [route, setRoute] = useState<Route | ''>('')
  const { data, error } = useApi<Logs>('/admin/agent-logs' + (route ? `?route=${route}` : ''))
  return (
    <section className="card">
      <div className="row">
        <h2>별이 대화 분석</h2>
        <a className="button" href="/api/admin/agent-logs.csv" download>엑셀용 CSV 받기</a>
      </div>
      <p className="note">이름과 긴 번호는 가리고 저장하며 90일 뒤 지웁니다. 화면에는 최근 100개, CSV에는 전부 담깁니다.</p>
      {error && <p className="error" role="alert">{error}</p>}
      {data && data.stats.length > 0 && (
        <table>
          <thead><tr><th>답한 방법</th><th className="num">질문 수</th><th className="num">평균 시간</th></tr></thead>
          <tbody>
            {data.stats.map((s) => (
              <tr key={s.route}><th scope="row">{ROUTE[s.route]}</th><td className="num">{s.count}</td><td className="num">{seconds(s.avgMillis)}</td></tr>
            ))}
          </tbody>
        </table>
      )}
      <label className="inline">
        <span className="note">답한 방법으로 골라 보기</span>
        <select value={route} onChange={(e) => setRoute(e.target.value as Route | '')}>
          <option value="">모두</option>
          {(Object.keys(ROUTE) as Route[]).map((r) => <option key={r} value={r}>{ROUTE[r]}</option>)}
        </select>
      </label>
      {data?.rows.length === 0 && <p className="note">아직 대화가 없습니다.</p>}
      <ul className="logs">
        {data?.rows.map((r) => (
          <li key={r.id}>
            <b>{r.question}</b>
            <p>{r.answer}</p>
            <small>
              {dayTime(r.askedAt)} · {ROUTE[r.route]} · {seconds(r.millis)}
              {r.tools && ` · ${r.tools.split(' ').map((t) => TOOL[t] ?? t).join(', ')}`} · 대화 {r.conversation.slice(0, 6)}
            </small>
          </li>
        ))}
      </ul>
    </section>
  )
}
