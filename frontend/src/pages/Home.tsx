import { useState } from 'react'
import { api, useAction, useApi, type Summary } from '../api'
import { day, dayTime, won } from '../format'
import { SpendChart } from '../SpendChart'

export function Home({ id }: { id: number }) {
  const { data, error, reload } = useApi<Summary>(`/customers/${id}/summary`)
  const action = useAction(reload)
  const [askHelp, setAskHelp] = useState(false)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const { activeCase: c, gap, customer } = data
  const notified = c?.status === 'GUARDIAN_NOTIFIED'
  const quiet = !c && !!gap && gap.days >= gap.threshold
  const tone = notified ? 'alert' : c ? 'warn' : 'ok'
  const title = notified ? '보호자에게 알렸어요' : c ? `${customer.name}님, 별일 없으신가요?` 
    : quiet ? '아직 결제가 없어요' : '오늘도 별일 없어요'

  return (
    <>
      <section className={`hero ${tone}`}>
        <h1>{title}</h1>
        <p>
          {c ? `${c.reason}.` : gap ? (gap.days === 0 ? '최근 하루 안에 결제가 있었어요.' : `결제 없이 ${gap.days}일이 지났어요.`) : '아직 평소 패턴을 배우는 중이에요.'}
          {c?.status === 'SELF_CHECK' && (c.code === 'GAP' || c.code === 'DROP') &&
            ` ${dayTime(c.dueAt)}까지 응답이 없으면 보호자에게 알려요.`}
        </p>
        <div className="hero-actions">
          {c && (
            <button className="big safe" disabled={action.busy}
              onClick={() => action.run(() => api(`/cases/${c.id}/safe`, 'POST'))}>
              별일 없어요
            </button>
          )}
          {!notified && !askHelp && (
            <button className="big help" disabled={action.busy} onClick={() => setAskHelp(true)}>도움이 필요해요</button>
          )}
        </div>
        {askHelp && !notified && (
          <div className="confirm">
            <p>등록된 보호자 모두에게 바로 알릴까요?</p>
            <button className="big help" disabled={action.busy} onClick={async () => {
              if (await action.run(() => api(`/customers/${id}/help`, 'POST'))) setAskHelp(false)
            }}>네, 알려 주세요</button>
            <button className="big plain" onClick={() => setAskHelp(false)}>취소</button>
          </div>
        )}
        {action.error && <p className="error" role="alert">{action.error}</p>}
      </section>

      <div className="columns">
        <section className="card">
          <h2>최근 30일 결제 횟수</h2>
          <SpendChart from={data.chartFrom} to={data.chartTo} daily={data.daily} />
          {gap && <p className="note">{customer.name}님은 {gap.threshold}일 이상 결제가 없으면 안부를 여쭤봐요.</p>}
        </section>
        <section className="card">
          <h2>최근 결제</h2>
          {data.recent.length === 0 && <p className="note">결제 내역이 없습니다.</p>}
          <ul className="tx">
            {data.recent.map((t) => (
              <li key={t.externalId}>
                <span><b>{t.merchant}</b><small>{day(t.occurredAt)} · {t.category}</small></span>
                <span className="num">{won(t.amount)}</span>
              </li>
            ))}
          </ul>
        </section>
      </div>
    </>
  )
}
