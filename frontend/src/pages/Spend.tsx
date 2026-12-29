import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Money, type Summary } from '../api'
import { Flow } from '../Flow'
import { BarList } from '../BarList'
import { Budget } from '../Budget'
import { short } from '../format'
import { MonthBars } from '../MonthBars'
import { MoneyInput } from '../MoneyInput'
import { RiskCard } from '../RiskCard'
import { SpendChart } from '../SpendChart'

export function Spend({ id }: { id: number }) {
  const care = useApi<Summary>(`/customers/${id}/summary`)
  const money = useApi<Money>(`/customers/${id}/money`)
  const action = useAction(money.reload)
  const [budget, setBudget] = useState<number | null>()
  const error = care.error ?? money.error
  if (!care.data || !money.data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>
  const m = money.data
  const save = async (e: FormEvent) => {
    e.preventDefault()
    if (await action.run(() => api(`/customers/${id}/budget`, 'PUT', { amount: budget }))) setBudget(undefined)
  }
  return (
    <div className="panes lead">
      <section className="card stick">
        <h1>{Number(m.now.slice(5, 7))}월 지출</h1>
        <Budget money={m} />
        <Flow money={m} />
        {budget === undefined
          ? <div className="actions fill"><button onClick={() => setBudget(m.budget)}>{m.budget === null ? '예산 정하기' : '예산 바꾸기'}</button></div>
          : (
            <form onSubmit={save} className="inline">
              <label>한 달 예산 (원)<MoneyInput value={budget} onChange={setBudget} /></label>
              <div className="actions">
                <button className="primary" disabled={action.busy}>저장</button>
                <button type="button" onClick={() => setBudget(undefined)}>취소</button>
              </div>
            </form>
          )}
        {action.error && <p className="error" role="alert">{action.error}</p>}
      </section>
      <div className="stack">
        <RiskCard id={id} all guardians={care.data.customer.monitored} />
        <section className="card">
          <h2>어디에 썼나요</h2>
          {m.categories.length ? <BarList rows={m.categories.map((c) => ({ label: c.name, amount: c.amount }))} />
            : <p className="note">이번 달 결제가 아직 없어요.</p>}
        </section>
        <section className="card first">
          <h2>월별 지출</h2>
          <MonthBars months={m.months} />
        </section>
        {m.months.some((x) => x.income > 0) && (
          <section className="card">
            <h2>월별 수입과 지출</h2>
            <p className="note">수입을 적은 달만 차이를 보여 드려요.</p>
            <table>
              <thead><tr><th>월</th><th className="num">수입</th><th className="num">지출</th><th className="num">차이</th></tr></thead>
              <tbody>{m.months.map((x) => {
                const rest = x.income - x.amount
                return (
                  <tr key={x.month}><th>{Number(x.month.slice(5))}월</th>
                    <td className="num income">{x.income > 0 ? `+${short(x.income)}` : '·'}</td>
                    <td className="num">{x.amount > 0 && '−'}{short(x.amount)}</td>
                    <td className="num">{x.income > 0 ? <b>{rest > 0 ? '+' : rest < 0 && '−'}{short(Math.abs(rest))}</b> : '·'}</td></tr>
                )
              })}</tbody>
            </table>
          </section>
        )}
        <section className="card">
          <h2>최근 30일 결제 횟수</h2>
          <SpendChart from={care.data.chartFrom} to={care.data.chartTo} daily={care.data.daily} />
        </section>
      </div>
    </div>
  )
}
