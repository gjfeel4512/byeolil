import { useState } from 'react'
import { api, useAction, useApi, type AdminStatus, type BatchRun, type Customer, type SafetyCase, type Score } from '../api'
import { CODE, day, dayTime, LABEL_TYPE, percent, STATUS } from '../format'

const ROWS: [string, string, (s: Score) => string][] = [
  ['정밀도', '알림 중 실제 이상 비율', (s) => percent(s.precision)],
  ['재현율', '이상한 날 중 잡아낸 비율', (s) => percent(s.recall)],
  ['F1', '정밀도와 재현율의 균형', (s) => s.f1.toFixed(2)],
  ['잡아낸 이상 구간', '구간 중 한 번이라도 알림', (s) => `${s.episodesDetected}/${s.episodes}`],
  ['평균 감지 지연', '시작일부터 첫 알림까지', (s) => `${s.avgDelayDays.toFixed(1)}일`],
  ['오탐', '1인당 30일 기준', (s) => `${s.falseAlertsPer30Days.toFixed(1)}회`],
]

export function Admin({ customers, id, onSelect }: { customers: Customer[]; id: number; onSelect: (id: number) => void }) {
  const status = useApi<AdminStatus>('/admin/status')
  const cases = useApi<SafetyCase[]>('/admin/cases')
  const scores = useApi<Score[]>('/admin/evaluation')
  const [result, setResult] = useState<string>()
  const [asking, setAsking] = useState(false)
  const action = useAction(async () => {
    await Promise.all([status.reload(), cases.reload()])
  })
  const s = status.data
  if (!s) return status.error ? <p className="error" role="alert">{status.error}</p> : <p className="loading">불러오는 중…</p>

  const name = (id: number) => customers.find((c) => c.id === id)?.name ?? `고객 ${id}`
  const finished = s.nextBatchDate > s.dataEnd
  const [rule, ml] = scores.data ?? []
  const mlReady = !!ml && ml.tp + ml.fp > 0
  const nextDay = () => action.run(async () => {
    const r = await api<BatchRun>('/admin/next-day', 'POST')
    setResult(`${day(r.baseDate)} 배치 완료: ${r.customers}명 검사, 감지 ${r.detections}건, 새 확인 요청 ${r.cases}건` +
      (r.failures ? `, 실패 ${r.failures}명` : ''))
  })
  const advance = (h: number) => action.run(async () => {
    await api(`/admin/advance?hours=${h}`, 'POST')
    setResult(`${h}시간이 지났습니다.`)
  })

  return (
    <>
      <h1>시연 관리</h1>
      <section className="card">
        <h2>사용자 화면으로 볼 사람</h2>
        <div className="actions">
          <select aria-label="사용자 선택" value={id} onChange={(e) => onSelect(Number(e.target.value))}>
            {customers.map((c) => <option key={c.id} value={c.id}>{c.name} ({c.birthYear}년생)</option>)}
          </select>
          <a className="button" href="#home">사용자 화면 열기</a>
        </div>
      </section>
      <section className="card">
        <h2>시연 시계</h2>
        <p className="clock">{dayTime(s.now)}</p>
        <p className="note">가상 데이터는 {day(s.dataEnd)}까지 있습니다. 매일 아침 8시에 전날 배치가 돕니다.</p>
        <div className="actions">
          <button className="primary" disabled={action.busy || finished} onClick={nextDay}>다음 날로</button>
          <button disabled={action.busy} onClick={() => advance(1)}>1시간 뒤</button>
          <button disabled={action.busy} onClick={() => advance(6)}>6시간 뒤</button>
          {asking ? (
            <>
              <button className="danger" disabled={action.busy} onClick={() => action.run(async () => {
                await api('/admin/reset', 'POST')
                setAsking(false)
                setResult('시연을 처음으로 되돌렸습니다.')
              })}>확인 기록을 모두 지울게요</button>
              <button onClick={() => setAsking(false)}>취소</button>
            </>
          ) : <button onClick={() => setAsking(true)}>처음부터</button>}
        </div>
        {result && <p className="result" aria-live="polite">{result}</p>}
        {action.error && <p className="error" role="alert">{action.error}</p>}
      </section>

      <div className="columns">
        <section className="card">
          <h2>확인 요청 현황</h2>
          {cases.data?.length === 0 && <p className="note">아직 없습니다. ‘다음 날로’를 눌러 보세요.</p>}
          <ul className="cases">
            {cases.data?.map((c) => (
              <li key={c.id}>
                <a href="#care" onClick={() => onSelect(c.customerId)}>
                  <span><b>{name(c.customerId)}</b><small>{CODE[c.code]} · {dayTime(c.openedAt)}</small></span>
                  <span className={`badge ${STATUS[c.status].tone}`}>{STATUS[c.status].label}</span>
                </a>
              </li>
            ))}
          </ul>
        </section>

        <section className="card">
          <h2>탐지 방식 비교</h2>
          <p className="note">
            {day(s.evalStart)}~{day(s.evalEnd)}, 가상 고객 {customers.length}명. 직접 만든 데이터로 잰 값이라 실제 성능이 아닙니다.
          </p>
          {rule && (
            <table className="compare">
              <thead><tr><th>지표</th><th className="num">규칙</th><th className="num">ML</th></tr></thead>
              <tbody>
                {ROWS.map(([label, hint, f]) => (
                  <tr key={label}>
                    <th scope="row">{label}<small>{hint}</small></th>
                    <td className="num">{f(rule)}</td><td className="num">{mlReady ? f(ml) : '–'}</td>
                  </tr>
                ))}
                {Object.entries(rule.byType).map(([type, r]) => (
                  <tr key={type}>
                    <th scope="row">{LABEL_TYPE[type] ?? type}<small>유형별 잡아낸 구간</small></th>
                    <td className="num">{r.detected}/{r.total}</td>
                    <td className="num">{mlReady ? `${ml.byType[type].detected}/${r.total}` : '–'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <p className="note">ML은 Isolation Forest이며 비교용입니다. 실제 확인 요청은 이유를 설명할 수 있는 규칙으로만 보냅니다.</p>
        </section>
      </div>
    </>
  )
}
