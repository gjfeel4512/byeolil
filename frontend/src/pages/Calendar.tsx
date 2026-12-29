import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Entry, type EntryKind, type LedgerMonth } from '../api'
import { day, minus, plus, short, won } from '../format'
import { MoneyInput } from '../MoneyInput'
import { signed } from '../TxList'

const CATEGORIES: Record<EntryKind, string[]> = {
  EXPENSE: ['식당', '카페', '편의점', '마트', '교통', '병원/약국', '온라인쇼핑', '주거/통신', '선물/모임', '기타'],
  INCOME: ['급여', '연금', '용돈', '이자', '기타'],
}
const KINDS: [EntryKind, string][] = [['EXPENSE', '지출'], ['INCOME', '수입']]
type Form = {
  source: Entry['source']; id?: number; kind: EntryKind; date: string; amount: number | null; category: string; title: string; memo: string
}
const pad = (n: number) => String(n).padStart(2, '0')
const shift = (month: string, by: number) => {
  const [y, m] = month.split('-').map(Number)
  const d = new Date(y, m - 1 + by, 1)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}`
}
export function Calendar({ id }: { id: number }) {
  const path = `/customers/${id}/ledger`
  const [month, setMonth] = useState<string>()
  const [picked, setPicked] = useState<string>()
  const [form, setForm] = useState<Form>()
  const [removing, setRemoving] = useState(false)
  const { data, error, reload } = useApi<LedgerMonth>(path + (month ? `?month=${month}` : ''))
  const action = useAction(reload)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const [y, m] = data.month.split('-').map(Number)
  const current = data.today.slice(0, 7)
  const selected = picked?.startsWith(data.month) ? picked : data.month === current ? data.today : `${data.month}-01`
  const byDay = new Map<string, Entry[]>()
  for (const e of data.entries) {
    const key = e.at.slice(0, 10)
    byDay.set(key, [...(byDay.get(key) ?? []), e])
  }
  const total = (list: Entry[] | undefined, kind: EntryKind) =>
    (list ?? []).reduce((n, e) => n + (e.kind === kind ? e.amount : 0), 0)
  const open = (f?: Form) => { setForm(f); setRemoving(false) }
  const move = (by: number) => { setMonth(shift(data.month, by)); setPicked(undefined); open() }
  const edit = (e: Entry) => open({ ...e, date: e.at.slice(0, 10), memo: e.memo ?? '' })

  const save = async (ev: FormEvent) => {
    ev.preventDefault()
    if (!form) return
    const { source, id: eid, kind, date, amount, category, title, memo } = form
    const ok = await action.run(() => source === 'CARD'
      ? api(`${path}/card/${eid}`, 'PUT', { category, memo })
      : api(eid ? `${path}/${eid}` : path, eid ? 'PUT' : 'POST', { kind, date, amount, category, title, memo }))
    if (!ok) return
    if (source === 'MANUAL') { setMonth(date.slice(0, 7)); setPicked(date) }
    open()
  }
  const options = form && [...new Set([...CATEGORIES[form.kind], form.category])]
  const list = byDay.get(selected) ?? []

  return (
    <div className="panes">
      <section className="card wide">
        <div className="month">
          <button aria-label="이전 달" onClick={() => move(-1)}>‹</button>
          <h1>{y}년 {m}월</h1>
          <button aria-label="다음 달" disabled={data.month >= current} onClick={() => move(1)}>›</button>
        </div>
        <p className="totals"><span>수입 <b className="income">{plus(data.income)}</b></span><span>지출 <b>{minus(data.expense)}</b></span></p>
        <div className="calendar">
          {[...'일월화수목금토'].map((w) => <span key={w}>{w}</span>)}
          {Array.from({ length: new Date(y, m, 0).getDate() }, (_, i) => {
            const date = `${data.month}-${pad(i + 1)}`
            const out = total(byDay.get(date), 'EXPENSE')
            const income = total(byDay.get(date), 'INCOME')
            return (
              <button key={date} style={i === 0 ? { gridColumnStart: new Date(y, m - 1, 1).getDay() + 1 } : undefined}
                disabled={date > data.today} aria-pressed={date === selected}
                aria-label={`${day(date)}${out ? `, 지출 ${won(out)}` : ''}${income ? `, 수입 ${won(income)}` : ''}`}
                onClick={() => { setPicked(date); open() }}>
                <span className={date === data.today ? 'today' : undefined}>{i + 1}</span>
                <span>
                  {out > 0 && <small>{short(out)}</small>}
                  {income > 0 && <small className="income">+{short(income)}</small>}
                </span>
              </button>
            )
          })}
        </div>
      </section>

      <section className="card stick">
        <div className="row">
          <h2>{day(selected)}</h2>
          {!form && (
            <button className="primary" onClick={() => open({
              source: 'MANUAL', kind: 'EXPENSE', date: selected, amount: null, category: CATEGORIES.EXPENSE[0], title: '', memo: '',
            })}>내역 추가</button>
          )}
        </div>
        {form && options && (
          <form onSubmit={save} className="inline">
            {form.source === 'CARD' ? (
              <p><b>{form.title}</b> {won(form.amount ?? 0)}<br /><small>카드 결제는 분류와 메모만 바꿀 수 있어요.</small></p>
            ) : (
              <>
                <div className="switch" role="group" aria-label="종류">
                  {KINDS.map(([kind, label]) => (
                    <button key={kind} type="button" aria-pressed={form.kind === kind}
                      onClick={() => setForm({ ...form, kind, category: CATEGORIES[kind][0] })}>{label}</button>
                  ))}
                </div>
                <label>날짜
                  <input type="date" required max={data.today} value={form.date} onChange={(e) => setForm({ ...form, date: e.target.value })} />
                </label>
                <label>금액 (원)<MoneyInput value={form.amount} onChange={(amount) => setForm({ ...form, amount })} /></label>
                <label>내용
                  <input required maxLength={60} placeholder={form.kind === 'INCOME' ? '예: 11월 월급' : '예: 시장에서 과일'} value={form.title}
                    onChange={(e) => setForm({ ...form, title: e.target.value })} />
                </label>
              </>
            )}
            <label>분류
              <select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
                {options.map((c) => <option key={c}>{c}</option>)}
              </select>
            </label>
            <label>메모 (선택)
              <input maxLength={100} value={form.memo} onChange={(e) => setForm({ ...form, memo: e.target.value })} />
            </label>
            {action.error && <p className="error" role="alert">{action.error}</p>}
            <div className="actions">
              <button className="primary" disabled={action.busy}>저장</button>
              <button type="button" onClick={() => open()}>취소</button>
              {form.source === 'MANUAL' && form.id && (removing
                ? <button type="button" className="danger" disabled={action.busy} onClick={async () => {
                    if (await action.run(() => api(`${path}/${form.id}`, 'DELETE'))) open()
                  }}>정말 삭제할게요</button>
                : <button type="button" onClick={() => setRemoving(true)}>삭제</button>)}
            </div>
          </form>
        )}
        {!form && (list.length === 0 ? <p className="note">이날은 내역이 없어요.</p> : [...KINDS].reverse().map(([kind, label]) => total(list, kind) > 0 && (
          <div className="stack kind" key={kind}>
            <div className="row total"><h3>{label}</h3><b className={`num ${kind === 'INCOME' ? 'income' : ''}`}>{(kind === 'INCOME' ? plus : minus)(total(list, kind))}</b></div>
            <ul className="tx">
              {list.filter((e) => e.kind === kind).map((e) => (
                <li key={e.source + e.id}>
                  <button className="item" disabled={e.source === 'SHARED'} onClick={() => edit(e)}
                    aria-label={`${e.title} ${signed(e)}${e.source === 'SHARED' ? '' : ' 수정'}`}>
                    <span><b>{e.title}</b><small>{e.source === 'MANUAL' ? '직접 적음' : e.at.slice(11, 16)} · {e.category}{e.memo && ` · ${e.memo}`}</small></span>
                    <span className={`num ${kind === 'INCOME' ? 'income' : ''}`}>{signed(e)}</span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        )))}
      </section>
    </div>
  )
}
