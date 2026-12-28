import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Money, type Summary } from '../api'
import { BarList } from '../BarList'
import { Budget } from '../Budget'
import { MoneyInput } from '../MoneyInput'
import { SpendChart } from '../SpendChart'
import { TxList } from '../TxList'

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
    <>
      <section className="card">
        <h1>{Number(m.now.slice(5, 7))}월 소비</h1>
        <Budget money={m} />
        {budget === undefined
          ? <div className="actions"><button onClick={() => setBudget(m.budget)}>{m.budget === null ? '예산 정하기' : '예산 바꾸기'}</button></div>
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
      <div className="columns">
        <section className="card">
          <h2>어디에 썼나요</h2>
          {m.categories.length ? <BarList rows={m.categories.map((c) => ({ label: c.name, amount: c.amount }))} />
            : <p className="note">이번 달 결제가 아직 없어요.</p>}
        </section>
        <section className="card">
          <h2>월별 소비</h2>
          <BarList rows={m.months.map((x, i) => ({
            label: `${Number(x.month.slice(5))}월`, note: i === m.months.length - 1 ? '(진행 중)' : undefined, amount: x.amount,
          }))} />
        </section>
        <section className="card">
          <h2>최근 30일 결제 횟수</h2>
          <SpendChart from={care.data.chartFrom} to={care.data.chartTo} daily={care.data.daily} />
        </section>
        <section className="card">
          <h2>최근 결제</h2>
          <TxList items={care.data.recent} />
        </section>
      </div>
    </>
  )
}
