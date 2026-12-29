import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Account, type AccountType, type Money } from '../api'
import { AccountDetail } from '../AccountDetail'
import { BankLink } from '../BankLink'
import { date, minus, percent, TYPE_LABEL, TYPES, won } from '../format'
import { MoneyInput } from '../MoneyInput'

type Form = { id?: number; type: AccountType; name: string; balance: number | null; institution: string; rate: string; maturesOn: string }
const EMPTY: Form = { type: 'CHECKING', name: '', balance: null, institution: '', rate: '', maturesOn: '' }
const hasTerm = (t: AccountType) => t === 'SAVING' || t === 'LOAN' // 금리와 만기가 있는 종류

export function Assets({ id }: { id: number }) {
  const { data, error, reload } = useApi<Money>(`/customers/${id}/money`)
  const action = useAction(reload)
  const [form, setForm] = useState<Form>()
  const [removing, setRemoving] = useState(false)
  const [picked, setPicked] = useState<number>()
  const [linking, setLinking] = useState(false)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const shares = TYPES.filter((type) => type !== 'LOAN')
    .map((type) => ({ label: TYPE_LABEL[type], amount: data.accounts.reduce((n, a) => n + (a.type === type ? a.balance : 0), 0) }))
    .filter((s) => s.amount > 0).sort((a, b) => b.amount - a.amount)
  const path = `/customers/${id}/accounts`
  const edit = (a: Account) => open({ ...a, institution: a.institution ?? '', rate: a.rate === null ? '' : String(a.rate), maturesOn: a.maturesOn ?? '' })
  const about = (a: Account) => [a.institution, a.bankCode && '은행 조회', a.rate !== null && `연 ${a.rate}%`, a.maturesOn && `${date(a.maturesOn)} 만기`,
    !a.institution && a.type !== 'LOAN' && data.assets > 0 && `전체 자산의 ${percent(a.balance / data.assets)}`].filter(Boolean).join(' · ')
  const open = (f?: Form) => { setForm(f); setRemoving(false); if (f) setLinking(false) }
  const save = async (e: FormEvent) => {
    e.preventDefault()
    if (!form) return
    const { id: aid, type, name, balance, institution } = form
    const term = hasTerm(type)
    const body = { type, name, balance, institution, rate: term && form.rate ? Number(form.rate) : null, maturesOn: (term && form.maturesOn) || null }
    if (await action.run(() => api(aid ? `${path}/${aid}` : path, aid ? 'PUT' : 'POST', body))) open()
  }
  const editor = form && (
    <form className="card" onSubmit={save}>
      <h2>{form.id ? '자산 수정' : '자산 추가'}</h2>
      <label>종류
        <select value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value as AccountType })}>
          {TYPES.map((t) => <option key={t} value={t}>{TYPE_LABEL[t]}</option>)}
        </select>
      </label>
      <label>이름
        <input required maxLength={30} autoFocus placeholder="예: 여행 적금" value={form.name}
          onChange={(e) => setForm({ ...form, name: e.target.value })} />
      </label>
      <label>{form.type === 'LOAN' ? '남은 금액 (원)' : '잔액 (원)'}
        <MoneyInput value={form.balance} onChange={(balance) => setForm({ ...form, balance })} />
      </label>
      <label>은행·기관 (선택)
        <input maxLength={30} value={form.institution} onChange={(e) => setForm({ ...form, institution: e.target.value })} />
      </label>
      {hasTerm(form.type) && (
        <>
          <label>연 금리 % (선택)
            <input type="number" inputMode="decimal" min="0" max="99.99" step="0.01" placeholder="예: 3.5" value={form.rate}
              onChange={(e) => setForm({ ...form, rate: e.target.value })} />
          </label>
          <label>만기일 (선택)
            <input type="date" value={form.maturesOn} onChange={(e) => setForm({ ...form, maturesOn: e.target.value })} />
          </label>
        </>
      )}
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
    <div className="panes lead">
      <div className="stack stick">
        <section className="card">
          <h1>내 순자산</h1>
          {data.accounts.length === 0 ? <p>아직 등록한 자산이 없어요. 통장, 예금, 투자, 빚을 적어 보세요.</p> : (
            <>
              <p className="amount">{won(data.net)}</p>
              <dl className="facts">
                <div><dt>자산</dt><dd className="num">{won(data.assets)}</dd></div>
                <div><dt>빚</dt><dd className="num">{minus(data.debts)}</dd></div>
              </dl>
            </>
          )}
          {shares.length > 1 && (
            <div className="shares">
              <div aria-hidden="true">{shares.map((s) => <i key={s.label} style={{ flexGrow: s.amount / data.assets }} />)}</div>
              <ul>{shares.map((s) => (
                <li key={s.label}><i aria-hidden="true" />{s.label} {s.amount / data.assets < .01 ? '1% 미만' : percent(s.amount / data.assets)}</li>
              ))}</ul>
            </div>
          )}
          {!form && !linking && (
            <div className="actions fill">
              <button className="primary" onClick={() => { setPicked(undefined); open(EMPTY) }}>자산 추가</button>
              <button onClick={() => { setPicked(undefined); setLinking(true) }}>은행에서 불러오기</button>
            </div>
          )}
          <p className="note">항목을 누르면 상세를 볼 수 있어요. 직접 적은 자산은 거기서 고쳐요.</p>
        </section>
        {!form?.id && editor}
        {linking && <BankLink id={id} onChange={reload} onClose={() => setLinking(false)}
          onManual={(p, institution) => open({ ...EMPTY, type: p.type, name: p.name, institution })} />}
      </div>
      <div className="stack">
        {TYPES.map((type) => {
          const list = data.accounts.filter((a) => a.type === type)
          if (!list.length) return null
          return (
            <section className="card" key={type}>
              <div className="row total"><h2>{TYPE_LABEL[type]}</h2><b className="num">{won(list.reduce((n, a) => n + a.balance, 0))}</b></div>
              <ul className="tx">
                {list.map((a: Account) => (
                  <li key={a.id}>{form?.id === a.id ? editor : picked === a.id ? (
                    <AccountDetail account={a} assets={data.assets} now={data.now} onEdit={() => edit(a)} onSync={reload} onClose={() => setPicked(undefined)} />
                  ) : (
                    <button className="item" onClick={() => { open(); setPicked(a.id) }} aria-label={`${a.name} ${won(a.balance)} 상세`}>
                      <span><b>{a.name}</b><small>{about(a)}</small></span><span className="num">{won(a.balance)}</span>
                    </button>
                  )}</li>
                ))}
              </ul>
            </section>
          )
        })}
      </div>
    </div>
  )
}
