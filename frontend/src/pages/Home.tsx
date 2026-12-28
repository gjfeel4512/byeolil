import { useApi, type Money, type Summary } from '../api'
import { Budget } from '../Budget'
import { CareCard } from '../CareCard'
import { won } from '../format'
import { TxList } from '../TxList'

export function Home({ id }: { id: number }) {
  const care = useApi<Summary>(`/customers/${id}/summary`)
  const money = useApi<Money>(`/customers/${id}/money`)
  const error = care.error ?? money.error
  if (!care.data || !money.data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>
  const m = money.data
  return (
    <>
      {care.data.customer.monitored && <CareCard data={care.data} reload={care.reload} />}
      <div className="columns">
        <section className="card">
          <div className="row"><h2>내 순자산</h2><a href="#assets">자산 보기</a></div>
          <p className="amount">{won(m.net)}</p>
          <p className="note">자산 {won(m.assets)}{m.debts > 0 && ` · 빚 ${won(m.debts)}`}</p>
        </section>
        <section className="card">
          <div className="row"><h2>{Number(m.now.slice(5, 7))}월 소비</h2><a href="#spend">소비 보기</a></div>
          <Budget money={m} />
        </section>
      </div>
      <section className="card">
        <div className="row"><h2>최근 내역</h2><a href="#calendar">달력 보기</a></div>
        <TxList items={m.recent} />
      </section>
    </>
  )
}
