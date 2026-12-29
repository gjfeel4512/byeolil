import { useState } from 'react'
import { api, useAction, useApi, type BankProduct, type BankStatus } from './api'
import { dayTime, TYPE_LABEL, won } from './format'

/** 은행을 고르고, 조회에 동의하고, 가져올 상품을 고른다. */
export function BankLink({ id, onChange, onManual, onClose }: {
  id: number; onChange: () => Promise<void>; onManual: (p: BankProduct, bank: string) => void; onClose: () => void
}) {
  const { data, error, reload } = useApi<BankStatus[]>(`/customers/${id}/banks`)
  const [picked, setPicked] = useState<string>()
  const [agreed, setAgreed] = useState(false)
  const bank = data?.find((b) => b.code === picked)
  const back = () => { setPicked(undefined); setAgreed(false) }
  return (
    <section className="card">
      <h2>{bank ? bank.name : '은행에서 불러오기'}</h2>
      <p className="note">시연용 가상 은행이에요. 실제 은행에 접속하지 않고, 금액도 지어낸 값이에요.</p>
      {error && <p className="error" role="alert">{error}</p>}
      {!bank ? (
        <>
          <ul className="tx">
            {data?.map((b) => (
              <li key={b.code}><button className="item" onClick={() => { setPicked(b.code); setAgreed(b.linked > 0) }}>
                <span><b>{b.name}</b><small>{b.syncedAt ? `${b.linked}개 연결됨 · ${dayTime(b.syncedAt)} 조회` : '연결 안 됨'}</small></span>
              </button></li>
            ))}
          </ul>
          <div className="actions"><button onClick={onClose}>닫기</button></div>
        </>
      ) : agreed ? (
        <Products id={id} bank={bank} onManual={(p) => onManual(p, bank.name)} onBack={back}
          onChange={async () => { await Promise.all([reload(), onChange()]) }} />
      ) : (
        <>
          <ul className="consent">
            <li>상품 이름, 가린 계좌번호, 잔액, 금리, 만기일을 읽어 와요.</li>
            <li>돈을 보내거나 옮기지는 못해요.</li>
            <li>언제든 연결을 끊을 수 있어요.</li>
          </ul>
          <div className="actions">
            <button className="primary" onClick={() => setAgreed(true)}>동의하고 조회하기</button>
            <button onClick={back}>뒤로</button>
          </div>
        </>
      )}
    </section>
  )
}

function Products({ id, bank, onChange, onManual, onBack }: {
  id: number; bank: BankStatus; onChange: () => Promise<void>; onManual: (p: BankProduct) => void; onBack: () => void
}) {
  const path = `/customers/${id}/banks/${bank.code}`
  const { data, error, reload } = useApi<{ product: BankProduct; linked: boolean }[]>(`${path}/products`)
  const action = useAction(async () => { await Promise.all([reload(), onChange()]) })
  const [skipped, setSkipped] = useState<string[]>([])
  const [leaving, setLeaving] = useState(false)
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">상품을 찾는 중…</p>

  const fresh = data.filter((f) => f.product.available && !f.linked).map((f) => f.product.key)
  const keys = fresh.filter((k) => !skipped.includes(k))
  return (
    <>
      <ul className="tx">
        {data.map(({ product: p, linked }) => {
          const about = <span><b>{p.name}</b><small>{TYPE_LABEL[p.type]} · <span className="num">{p.key}</span></small></span>
          return (
            <li key={p.key}>
              {!p.available ? (
                <>{about}<button onClick={() => onManual(p)} aria-label={`${p.name} 직접 입력`}>직접 입력</button></>
              ) : linked ? <>{about}<span className="badge warn">연결됨</span></> : (
                <label className="pick">
                  <input type="checkbox" checked={!skipped.includes(p.key)}
                    onChange={(e) => setSkipped(e.target.checked ? skipped.filter((k) => k !== p.key) : [...skipped, p.key])} />
                  {about}<span className="num">{won(p.balance ?? 0)}</span>
                </label>
              )}
            </li>
          )
        })}
      </ul>
      {data.some((f) => !f.product.available) && <p className="note">직접 입력으로 표시된 상품은 은행에서 금액을 알려 주지 않아요.</p>}
      {fresh.length > 0 && <p className="note">이미 직접 적어 둔 상품을 가져오면 두 번 더해져요. 그런 상품은 체크를 풀어 주세요.</p>}
      {action.error && <p className="error" role="alert">{action.error}</p>}
      <div className="actions">
        {fresh.length > 0 && <button className="primary" disabled={action.busy || !keys.length} onClick={() => action.run(() => api(path, 'POST', { keys }))}>{keys.length}개 가져오기</button>}
        {bank.linked > 0 && <button disabled={action.busy} onClick={() => action.run(() => api(`${path}/sync`, 'POST'))}>다시 조회</button>}
        {bank.linked > 0 && (leaving
          ? <button className="danger" disabled={action.busy} onClick={async () => { if (await action.run(() => api(path, 'DELETE'))) onBack() }}>정말 끊을게요</button>
          : <button onClick={() => setLeaving(true)}>연결 끊기</button>)}
        <button onClick={onBack}>뒤로</button>
      </div>
      {leaving && <p className="note">연결을 끊어도 가져온 자산은 남고, 그때부터 직접 고치거나 지울 수 있어요.</p>}
    </>
  )
}
