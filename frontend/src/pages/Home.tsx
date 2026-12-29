import { useApi, type Money, type Summary } from '../api'
import { Budget } from '../Budget'
import { CareCard } from '../CareCard'
import { Flow } from '../Flow'
import { RiskCard } from '../RiskCard'
import { TYPE_LABEL, TYPES, won } from '../format'
import { TxList } from '../TxList'

export function Home({ id }: { id: number }) {
  const care = useApi<Summary>(`/customers/${id}/summary`)
  const money = useApi<Money>(`/customers/${id}/money`)
  const error = care.error ?? money.error
  if (!care.data || !money.data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>
  const m = money.data
  const month = `${Number(m.now.slice(5, 7))}월 지출`
  // 안부를 확인하는 중에는 답하는 일이 먼저다. 돈은 두 줄로 줄인다
  if (care.data.activeCase) return (
    <div className="panes">
      <CareCard data={care.data} reload={care.reload} />
      <RiskCard id={id} guardians={care.data.customer.monitored} />
      <ul className="card tx">
        <li><a className="item" href="#assets"><span>내 순자산</span><b className="num">{won(m.net)}</b></a></li>
        <li><a className="item" href="#spend"><span>{month}</span><b className="num">{won(m.spent)}</b></a></li>
      </ul>
    </div>
  )
  return (
    <div className="panes">
      <div className="stack">
        {care.data.customer.monitored && <CareCard data={care.data} reload={care.reload} />}
        <RiskCard id={id} guardians={care.data.customer.monitored} />
        <div className="card split">
          <section>
            <div className="row"><h2>내 순자산</h2><a href="#assets">자산 보기</a></div>
            {m.accounts.length === 0 ? (
              <>
                <p>아직 등록한 자산이 없어요.</p>
                <p className="note">통장이나 예금을 적어 두면 순자산을 계산해 드려요. <a className="more" href="#assets">자산 등록하기</a></p>
              </>
            ) : (
              <>
                <p className="amount">{won(m.net)}</p>
                <dl className="facts">
                  {TYPES.map((t) => {
                    const list = m.accounts.filter((a) => a.type === t)
                    return list.length > 0 && (
                      <div key={t}><dt>{TYPE_LABEL[t]}</dt><dd className="num">{won(list.reduce((n, a) => n + a.balance, 0))}</dd></div>
                    )
                  })}
                </dl>
              </>
            )}
          </section>
          <section>
            <div className="row"><h2>{month}</h2><a href="#spend">지출 보기</a></div>
            <Budget money={m} />
            <Flow money={m} />
          </section>
        </div>
      </div>
      <section className="card">
        <div className="row"><h2>최근 내역</h2><a href="#calendar">달력 보기</a></div>
        <TxList items={m.recent} />
      </section>
    </div>
  )
}
