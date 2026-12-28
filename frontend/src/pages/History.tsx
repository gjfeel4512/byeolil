import { api, useAction, useApi, type CaseDetail, type Notification } from '../api'
import { CODE, dayTime, STATUS } from '../format'

const sendState = (n: Notification) =>
  n.status === 'SENT' ? `발송 완료${n.attempts > 1 ? ` (${n.attempts}번째 시도)` : ''}`
    : n.status === 'FAILED' ? `발송 실패: ${n.lastError}`
      : n.attempts ? `재시도 예정 ${dayTime(n.nextAttemptAt)}` : '발송 대기'

export function History({ id }: { id: number }) {
  const { data, error, reload } = useApi<CaseDetail[]>(`/customers/${id}/cases`)
  const action = useAction(reload)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>
  return (
    <section className="group">
      <h2>안부 확인 기록</h2>
      {action.error && <p className="error" role="alert">{action.error}</p>}
      {data.length === 0 && (
        <p className="card">아직 기록이 없어요. 평소와 다른 점이 보이면 여기에 남겨 둘게요.</p>
      )}
      {data.map(({ info, events, notifications }) => (
        <article className="card" key={info.id}>
          <div className="row">
            <h3>{CODE[info.code]}</h3>
            <span className={`badge ${STATUS[info.status].tone}`}>{STATUS[info.status].label}</span>
          </div>
          <ol className="timeline">
            {events.map((e, i) => (
              <li key={i}><time>{dayTime(e.at)}</time>{e.message}</li>
            ))}
          </ol>
          {notifications.length > 0 && (
            <details>
              <summary>보낸 문자 {notifications.length}건 (모의 발송)</summary>
              <ul className="messages">
                {notifications.map((n) => (
                  <li key={n.id}>
                    <b>{n.recipient}</b> <small>{n.phone} · {sendState(n)}</small>
                    <p>{n.body}</p>
                  </li>
                ))}
              </ul>
            </details>
          )}
          {info.status === 'GUARDIAN_NOTIFIED' && (
            <button className="primary" disabled={action.busy}
              onClick={() => action.run(() => api(`/customers/${id}/cases/${info.id}/ack`, 'POST'))}>
              보호자: 안부를 확인했어요
            </button>
          )}
        </article>
      ))}
    </section>
  )
}
