import { api, useAction, useApi, type Account, type AccountChange } from './api'
import { date, dayTime, minus, percent, plus, TYPE_LABEL, won } from './format'

const left = (now: string, until: string) => Math.round((Date.parse(until) - Date.parse(now.slice(0, 10))) / 86_400_000)

/** 자산 하나의 상세: 적어 둔 정보와 잔액을 고친 기록. */
export function AccountDetail({ account: a, assets, now, onEdit, onSync, onClose }: {
  account: Account; assets: number; now: string; onEdit: () => void; onSync: () => Promise<void>; onClose: () => void
}) {
  const { data, error, reload } = useApi<AccountChange[]>(`/customers/${a.customerId}/accounts/${a.id}/changes`)
  const action = useAction(async () => { await Promise.all([reload(), onSync()]) })
  const days = a.maturesOn ? left(now, a.maturesOn) : 0
  return (
    <div className="card detail">
      <h3>{a.name}</h3>
      <p className="amount">{won(a.balance)}</p>
      <dl className="facts">
        <div><dt>종류</dt><dd>{TYPE_LABEL[a.type]}</dd></div>
        {a.type !== 'LOAN' && assets > 0 && <div><dt>전체 자산 중</dt><dd>{percent(a.balance / assets)}</dd></div>}
        {a.institution && <div><dt>은행·기관</dt><dd>{a.institution}</dd></div>}
        {a.bankKey && <div><dt>계좌번호</dt><dd>{a.bankKey}</dd></div>}
        {a.rate !== null && <div><dt>금리</dt><dd>연 {a.rate}%</dd></div>}
        {a.maturesOn && <div><dt>만기</dt><dd>{date(a.maturesOn)} ({days > 0 ? `${days}일 남음` : days === 0 ? '오늘' : '지남'})</dd></div>}
        {a.syncedAt && <div><dt>마지막 조회</dt><dd>{dayTime(a.syncedAt)}</dd></div>}
      </dl>
      {!a.institution && a.rate === null && !a.maturesOn && (
        <p className="note">수정을 눌러 은행{a.type === 'SAVING' || a.type === 'LOAN' ? ', 금리, 만기일' : ''}을 적어 두면 여기에 보여요.</p>
      )}
      <h3>{a.bankCode ? '잔액이 바뀐 기록' : '잔액을 고친 기록'}</h3>
      {error && <p className="error" role="alert">{error}</p>}
      {data && (data.length === 0 ? <p className="note">아직 {a.bankCode ? '바뀐' : '고친'} 적이 없어요.</p> : (
        <dl className="facts">
          {data.map((c, i) => (
            <div key={i}><dt>{dayTime(c.at)}</dt>
              <dd className="num">{won(c.after)}<small>{c.after > c.before ? plus(c.after - c.before) : minus(c.before - c.after)}</small></dd></div>
          ))}
        </dl>
      ))}
      {a.bankCode && <p className="note">가상 은행에서 불러온 자산이라 직접 고칠 수 없어요. 고치거나 지우려면 '은행에서 불러오기'에서 연결을 끊어 주세요.</p>}
      {action.error && <p className="error" role="alert">{action.error}</p>}
      <div className="actions">
        {a.bankCode
          ? <button className="primary" disabled={action.busy} onClick={() => action.run(() => api(`/customers/${a.customerId}/banks/${a.bankCode}/sync`, 'POST'))}>다시 조회</button>
          : <button className="primary" onClick={onEdit}>수정</button>}
        <button onClick={onClose}>닫기</button>
      </div>
    </div>
  )
}
