import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Account, type AccountType, type Money } from '../api'
import { won } from '../format'
import { MoneyInput } from '../MoneyInput'

const TYPES: [AccountType, string][] = [
  ['CHECKING', '입출금'], ['SAVING', '예금·적금'], ['INVEST', '투자'], ['LOAN', '빚'],
]
type Form = { id?: number; type: AccountType; name: string; balance: number | null }
const EMPTY: Form = { type: 'CHECKING', name: '', balance: null }

export function Assets({ id }: { id: number }) {
  const { data, error, reload } = useApi<Money>(`/customers/${id}/money`)
  const action = useAction(reload)
  const [form, setForm] = useState<Form>()
  const [removing, setRemoving] = useState(false)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const path = `/customers/${id}/accounts`
  const open = (f?: Form) => { setForm(f); setRemoving(false) }
  const save = async (e: FormEvent) => {
    e.preventDefault()
    if (!form) return
    const { id: aid, type, name, balance } = form
    if (await action.run(() => api(aid ? `${path}/${aid}` : path, aid ? 'PUT' : 'POST', { type, name, balance }))) open()
  }
  const editor = form && (
    <form className="card" onSubmit={save}>
      <h2>{form.id ? '자산 수정' : '자산 추가'}</h2>
      <label>종류
        <select value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value as AccountType })}>
          {TYPES.map(([t, label]) => <option key={t} value={t}>{label}</option>)}
        </select>
      </label>
      <label>이름
        <input required maxLength={30} autoFocus placeholder="예: 여행 적금" value={form.name}
          onChange={(e) => setForm({ ...form, name: e.target.value })} />
      </label>
      <label>{form.type === 'LOAN' ? '남은 금액 (원)' : '잔액 (원)'}
        <MoneyInput value={form.balance} onChange={(balance) => setForm({ ...form, balance })} />
      </label>
      {action.error && <p className="error" role="alert">{action.error}</p>}
      <div className="actions">
        <button className="primary" disabled={action.busy}>저장</button>
        <button type="button" onClick={() => open()}>취소</button>
        {form.id && (removing
          ? <button type="button" className="danger" disabled={action.busy} onClick={async () => {
              if (await action.run(() => api(`${path}/${form.id}`, 'DELETE'))) open()
            }}>정말 삭제할게요</button>
          : <button type="button" onClick={() => setRemoving(true)}>삭제</button>)}
      </div>
    </form>
  )

  return (
    <>
      <section className="card">
        <h1>내 순자산</h1>
        <p className="amount">{won(data.net)}</p>
        <p className="note">자산 {won(data.assets)} − 빚 {won(data.debts)}</p>
        {!form && <div className="actions"><button className="primary" onClick={() => open(EMPTY)}>자산 추가</button></div>}
      </section>
      {!form?.id && editor}
      <div className="columns">
        {TYPES.map(([type, label]) => {
          const list = data.accounts.filter((a) => a.type === type)
          if (!list.length) return null
          return (
            <section className="card" key={type}>
              <div className="row"><h2>{label}</h2><b className="num">{won(list.reduce((n, a) => n + a.balance, 0))}</b></div>
              <ul className="tx">
                {list.map((a: Account) => (
                  <li key={a.id}>{form?.id === a.id ? editor : (
                    <button className="item" onClick={() => open(a)} aria-label={`${a.name} ${won(a.balance)} 수정`}>
                      <b>{a.name}</b><span className="num">{won(a.balance)}</span>
                    </button>
                  )}</li>
                ))}
              </ul>
            </section>
          )
        })}
      </div>
      <p className="note">은행과 연결되어 있지 않아요. 항목을 눌러 잔액을 직접 고칠 수 있어요.</p>
    </>
  )
}
