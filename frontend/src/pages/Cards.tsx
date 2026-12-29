import { useState, type FormEvent, type ReactNode } from 'react'
import { api, useAction, useApi, type CardKind, type CardOverview, type SharedCard } from '../api'
import { Byeol } from '../Byeol'
import { dayTime, won } from '../format'
import { MoneyInput } from '../MoneyInput'

const KINDS: Record<CardKind, { label: string; about: string; invite: string }> = {
  FAMILY: {
    label: '가족 카드',
    about: '부모님이 미성년 자녀의 카드를 함께 관리해요. 자녀가 성인이 되면 관리 권한은 저절로 끝나요.',
    invite: '자녀의 아이디',
  },
  COUPLE: {
    label: '연인 카드',
    about: '함께 쓰는 카드의 내역만 같이 보고 반씩 정산해요. 서로의 개인 결제는 보이지 않아요.',
    invite: '연인의 아이디',
  },
}
const CONSENT: Record<CardKind, string[]> = {
  FAMILY: ['부모님이 이 카드의 결제 내역을 볼 수 있어요.', '부모님이 한 달 한도를 정하고 사용을 중지할 수 있어요.', '바꾼 기록은 나에게도 보여요.'],
  COUPLE: ['이 카드로 쓴 내역이 서로에게 보여요.', '개인 카드와 자산은 보이지 않고, 서로의 카드를 멈출 수 없어요.', '언제든 혼자서 연결을 끝낼 수 있어요.'],
}
const CATEGORIES = ['식당', '카페', '편의점', '마트', '교통', '병원/약국', '온라인쇼핑', '선물/모임', '기타']

type Action = ReturnType<typeof useAction>
type Props = { card: SharedCard; path: string; action: Action }

export function Cards({ id }: { id: number }) {
  const path = `/customers/${id}/cards`
  const { data, error, reload } = useApi<CardOverview>(path)
  const action = useAction(reload)
  const [picked, setPicked] = useState<CardKind>()
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const kind = picked ?? data.cards[0]?.kind ?? (data.minor ? 'FAMILY' : 'COUPLE')
  const cards = data.cards.filter((c) => c.kind === kind)
  const canInvite = !data.minor && (kind === 'FAMILY' || !cards.some((c) => c.status === 'ACTIVE' || c.owner))
  return (
    <>
      <section className="group titled">
        <div className="switch" role="group" aria-label="카드 종류">
          {(Object.keys(KINDS) as CardKind[]).map((k) => (
            <button key={k} aria-pressed={k === kind} onClick={() => setPicked(k)}>
              {KINDS[k].label}
            </button>
          ))}
        </div>
        <div className="head"><h1>{KINDS[kind].label}</h1><p>{KINDS[kind].about}</p></div>
      </section>
      {action.error && <p className="error" role="alert">{action.error}</p>}
      {cards.map((card) => {
        const props = { card, path: `${path}/${card.id}`, action }
        if (card.status === 'PENDING') return <Invitation key={card.id} {...props} />
        if (card.grownUp && card.owner) return <GrownUp key={card.id} {...props} />
        return card.kind === 'FAMILY' ? <Family key={card.id} {...props} /> : <Couple key={card.id} {...props} />
      })}
      {canInvite && <Invite key={kind} kind={kind} path={path} action={action} />}
      {!canInvite && !cards.length && (
        <p className="card">{kind === 'FAMILY' ? '부모님이 초대하면 여기에 보여요.' : '연인 카드는 성인만 쓸 수 있어요.'}</p>
      )}
    </>
  )
}

function Invite({ kind, path, action }: { kind: CardKind; path: string; action: Action }) {
  const [loginId, setLoginId] = useState('')
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (await action.run(() => api(path, 'POST', { kind, loginId }))) setLoginId('')
  }
  return (
    <form className="card" onSubmit={submit}>
      <h2>{kind === 'FAMILY' ? '자녀 초대' : '연인 초대'}</h2>
      <div className="inline">
        <label>{KINDS[kind].invite}
          <input required maxLength={30} autoCapitalize="none" spellCheck={false} value={loginId}
            onChange={(e) => setLoginId(e.target.value)} />
        </label>
        <p className="note">상대가 수락해야 연결돼요.</p>
        <div className="actions"><button className="primary" disabled={action.busy}>초대하기</button></div>
      </div>
    </form>
  )
}

function Invitation({ card, path, action }: Props) {
  const end = () => action.run(() => api(`${path}/end`, 'POST'))
  if (card.owner) return (
    <section className="card">
      <h2>{card.other}님의 수락을 기다리고 있어요</h2>
      <div className="actions"><button disabled={action.busy} onClick={end}>초대 취소</button></div>
    </section>
  )
  return (
    <section className="card">
      <h2>{card.other}님이 {KINDS[card.kind].label}에 초대했어요</h2>
      <ul className="consent">{CONSENT[card.kind].map((t) => <li key={t}>{t}</li>)}</ul>
      <div className="actions">
        <button className="primary" disabled={action.busy} onClick={() => action.run(() => api(`${path}/accept`, 'POST'))}>동의하고 수락</button>
        <button disabled={action.busy} onClick={end}>거절</button>
      </div>
    </section>
  )
}

function GrownUp(props: Props) {
  return (
    <section className="card">
      <h2>{props.card.other}님의 카드</h2>
      <p>자녀가 성인이 되어 내역을 보거나 관리할 수 없어요.</p>
      <End {...props} />
    </section>
  )
}

function Family(props: Props) {
  const { card, path, action } = props
  const [limit, setLimit] = useState<number | null>()
  const control = (suspended: boolean, monthlyLimit: number | null) =>
    action.run(() => api(`${path}/control`, 'PUT', { suspended, monthlyLimit }))
  const left = card.monthlyLimit === null ? 0 : card.monthlyLimit - card.spent
  const editing = limit !== undefined
  return (
    <div className="panes lead">
      <div className="stack stick">
        <section className="card">
          <div className={`plate ${card.suspended ? 'off' : ''}`} aria-hidden="true">
            <span>체크카드<b>{card.owner ? card.other : '내 카드'}</b></span><Byeol size={56} />
          </div>
          <div className="row">
            <h2>{card.owner ? `${card.other}님의 카드` : '내 카드'}</h2>
            <span className={`badge ${card.suspended ? 'alert' : 'warn'}`}>{card.suspended ? '사용 중지됨' : '사용 중'}</span>
          </div>
          <div className="head">
            <p className="note">이번 달 쓴 돈</p>
            <p className="amount">{won(card.spent)}</p>
            {card.monthlyLimit !== null ? (
              <>
                <div className={`meter ${left < 0 ? 'over' : ''}`}><i style={{ width: `${Math.min(100, card.spent / card.monthlyLimit * 100)}%` }} /></div>
                <p>한도 {won(card.monthlyLimit)} 중 {won(Math.max(0, left))} 남았어요</p>
              </>
            ) : <p className="note">한 달 한도가 없어요.</p>}
          </div>
          {card.owner && !editing && (
            <div className="actions fill">
              <button className={card.suspended ? 'primary' : 'danger'} disabled={action.busy}
                onClick={() => control(!card.suspended, card.monthlyLimit)}>{card.suspended ? '다시 사용하게 하기' : '카드 사용 중지'}</button>
              <button onClick={() => setLimit(card.monthlyLimit)}>한도 바꾸기</button>
            </div>
          )}
          {card.owner && editing && (
            <form className="inline" onSubmit={async (e) => {
              e.preventDefault()
              if (await control(card.suspended, limit)) setLimit(undefined)
            }}>
              <label>한 달 한도 (원)<MoneyInput value={limit} onChange={setLimit} /></label>
              <div className="actions">
                <button className="primary" disabled={action.busy}>저장</button>
                <button type="button" onClick={() => setLimit(undefined)}>취소</button>
                {card.monthlyLimit !== null && (
                  <button type="button" disabled={action.busy} onClick={async () => {
                    if (await control(card.suspended, null)) setLimit(undefined)
                  }}>한도 없애기</button>
                )}
              </div>
            </form>
          )}
          {!card.owner && !card.grownUp && <p className="note">{card.other}님이 이 카드의 내역을 보고 한도와 사용 중지를 정할 수 있어요.</p>}
        </section>
        {!card.owner && <Pay {...props} />}
      </div>
      <div className="stack">
        <Payments card={card} />
        <Log {...props}>{(card.owner || card.grownUp) && <End {...props} />}</Log>
      </div>
    </div>
  )
}

function Couple(props: Props) {
  const { card, path, action } = props
  const s = card.settlement!
  return (
    <div className="panes lead">
      <div className="stack stick">
        <section className="card">
          <h2>{card.other}님과 함께 쓰는 카드</h2>
          <div className="columns">
            <div className="head"><p className="note">이번 달 함께 쓴 돈</p><p className="amount">{won(card.spent)}</p></div>
            <div className="head">
              <p className="note">{s.amount === 0 ? '정산할 돈' : s.receive ? `${card.other}님에게 받을 돈` : `${card.other}님에게 줄 돈`}</p>
              <p className="amount">{won(s.amount)}</p>
            </div>
          </div>
          {s.count > 0 && (s.receive || s.amount === 0
            ? <div className="actions"><button className="primary" disabled={action.busy}
                onClick={() => action.run(() => api(`${path}/settle`, 'POST', { amount: s.amount }))}>{s.amount ? '받았어요, 정산 끝내기' : '정산 끝내기'}</button></div>
            : <p className="note">돈을 보낸 뒤 {card.other}님이 받았다고 확인하면 정산이 끝나요.</p>)}
        </section>
        <Pay {...props} />
      </div>
      <div className="stack">
        <Payments card={card} />
        <Log {...props}><End {...props} /></Log>
      </div>
    </div>
  )
}

function Pay({ path, action }: Props) {
  const [open, setOpen] = useState(false)
  const [amount, setAmount] = useState<number | null>(null)
  const [merchant, setMerchant] = useState('')
  const [category, setCategory] = useState(CATEGORIES[0])
  const [result, setResult] = useState<{ ok: boolean; text: string }>()
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    await action.run(async () => {
      const { declined } = await api<{ declined: string | null }>(`${path}/payments`, 'POST', { amount, merchant, category })
      setResult({ ok: !declined, text: declined ? `결제가 거절됐어요: ${declined}` : `${won(amount ?? 0)}을 결제했어요.` })
      setAmount(null)
      setMerchant('')
      setOpen(false)
    })
  }
  return (
    <section className="card">
      <div className="row">
        <h2>모의 결제</h2>
        {!open && <button onClick={() => { setResult(undefined); setOpen(true) }}>결제해 보기</button>}
      </div>
      {result && <p className={result.ok ? 'result' : 'error'} role="status">{result.text}</p>}
      {!open && !result && <p className="note">실제 돈은 나가지 않아요.</p>}
      {open && (
        <form className="inline" onSubmit={submit}>
          <label>금액 (원)<MoneyInput value={amount} onChange={setAmount} /></label>
          <label>가게<input required maxLength={60} value={merchant} onChange={(e) => setMerchant(e.target.value)} /></label>
          <label>분류
            <select value={category} onChange={(e) => setCategory(e.target.value)}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select>
          </label>
          <div className="actions">
            <button className="primary" disabled={action.busy}>결제</button>
            <button type="button" onClick={() => setOpen(false)}>취소</button>
          </div>
        </form>
      )}
    </section>
  )
}

function Payments({ card }: { card: SharedCard }) {
  return (
    <section className="card">
      <h2>결제 내역</h2>
      {card.payments.length === 0 && <p className="note">아직 결제가 없어요.</p>}
      <ul className="tx">
        {card.payments.map((p) => (
          <li key={p.id}>
            <span>
              <b>{p.merchant}</b>
              <small>{dayTime(p.paidAt)} · {p.category}{card.kind === 'COUPLE' && ` · ${p.mine ? '내가' : `${p.payer}님이`} 결제${p.settled ? ' · 정산 끝' : ''}`}</small>
              {p.declined && <small className="bad">거절: {p.declined}</small>}
            </span>
            <span className="num">{p.declined ? <s>{won(p.amount)}</s> : won(p.amount)}</span>
          </li>
        ))}
      </ul>
    </section>
  )
}

function Log({ card, children }: Props & { children: ReactNode }) {
  return (
    <section className="card">
      <h2>변경 기록</h2>
      <p className="note">두 사람 모두에게 똑같이 보여요.</p>
      {card.events.length > 0 && (
        <ol className="timeline">
          {card.events.map((e, i) => <li key={i}><time>{dayTime(e.at)}</time>{e.actor}님: {e.message}</li>)}
        </ol>
      )}
      {children}
    </section>
  )
}

function End({ card, path, action }: Props) {
  const [asking, setAsking] = useState(false)
  if (!asking) return <div className="actions"><button onClick={() => setAsking(true)}>연결 끝내기</button></div>
  return (
    <div className="confirm">
      <p>{card.settlement?.count ? '아직 정산하지 않은 결제가 있어요. ' : ''}끝내면 이 카드를 쓸 수 없고 이 화면의 기록도 볼 수 없어요.</p>
      <div className="actions">
        <button className="danger" disabled={action.busy} onClick={() => action.run(() => api(`${path}/end`, 'POST'))}>끝낼게요</button>
        <button onClick={() => setAsking(false)}>취소</button>
      </div>
    </div>
  )
}
