import { useState } from 'react'
import { api, useAction, useApi, type RiskAlert, type RiskStatus } from './api'
import { day } from './format'
import { signed } from './TxList'

const LABEL: Record<RiskStatus, [string, string]> = { OPEN: ['확인 필요', 'warn'], SUSPECT: ['모르는 거래', 'alert'], SAFE: ['아는 거래', ''] }

/** 금융사기 위험 알림. 홈에는 답이 필요한 것만, 지출 화면(all)에는 답한 것까지 보인다. */
export function RiskCard({ id, all, guardians }: { id: number; all?: boolean; guardians: boolean }) {
  const { data, error, reload } = useApi<RiskAlert[]>(`/customers/${id}/risks`)
  const list = (data ?? []).filter((r) => all || r.status !== 'SAFE')
  if (error && !data) return <p className="error" role="alert">{error}</p>
  if (!list.length) return null
  const shown = all ? list : list.slice(0, 3)
  return (
    <section className="card">
      <div className="head">
        <h2>{all ? '금융사기 위험 확인' : '아는 거래가 맞나요?'}</h2>
        <p className="note">평소와 다른 내역이에요. 사기라는 뜻은 아니에요. 최근 30일을 살펴봐요.</p>
      </div>
      <ul className="tx">{shown.map((r) => <Risk key={r.key} id={id} risk={r} reload={reload} guardians={guardians} />)}</ul>
      {list.length > shown.length && <p><a className="more" href="#spend">{list.length - shown.length}개 더 보기</a></p>}
    </section>
  )
}

function Risk({ id, risk: r, reload, guardians }: { id: number; risk: RiskAlert; reload: () => Promise<void>; guardians: boolean }) {
  const action = useAction(reload)
  const [telling, setTelling] = useState<'ask' | 'done'>()
  const answer = (status: RiskStatus) => action.run(() => api(`/customers/${id}/risks/${r.key}`, 'PUT', { status }))
  const [label, tone] = LABEL[r.status]
  const income = r.entry.kind === 'INCOME'
  return (
    <li>
      <div className="card risk">
        <div className="row">
          <span><b>{r.entry.title}</b> <span className={`badge ${tone}`}>{label}</span><small>{day(r.entry.at)} · {r.entry.category}</small></span>
          <b className={`num ${income ? 'income' : ''}`}>{signed(r.entry)}</b>
        </div>
        {r.status !== 'SAFE' && <div>{r.reasons.map((x) => <p key={x}>{x}</p>)}<p className="note">{r.advice}</p></div>}
        {r.status === 'SUSPECT' && (
          <>
            <ol className="steps">
              <li>상대와 연락을 멈추고, 돈이나 번호를 더 보내지 마세요.</li>
              <li>돈이 나갔다면 보낸 은행에 바로 전화해 <b>지급정지</b>를 요청하세요.</li>
              <li>112에 신고하세요. 상담은 금융감독원 1332에서도 받아요.</li>
            </ol>
            <div className="actions">
              <a className="button danger" href="tel:112">112에 전화하기</a>
              <a className="button" href="tel:1332">1332 상담전화</a>
              {guardians && !telling && <button onClick={() => setTelling('ask')}>보호자에게 알리기</button>}
            </div>
            {telling === 'ask' && (
              <div className="confirm">
                <p>등록된 보호자 모두에게 도움을 요청할까요? 거래 내용은 보내지 않아요.</p>
                <div className="actions">
                  <button className="danger" disabled={action.busy} onClick={async () => { if (await action.run(() => api(`/customers/${id}/help`, 'POST'))) setTelling('done') }}>네, 알려 주세요</button>
                  <button onClick={() => setTelling(undefined)}>취소</button>
                </div>
              </div>
            )}
            {telling === 'done' && <p className="result" role="status">보호자에게 알렸어요.</p>}
          </>
        )}
        {action.error && <p className="error" role="alert">{action.error}</p>}
        <div className="actions">
          {r.status === 'OPEN' && <button className="primary" disabled={action.busy} onClick={() => answer('SAFE')}>{income ? '아는 돈이에요' : '내가 했어요'}</button>}
          {r.status === 'OPEN' && <button disabled={action.busy} onClick={() => answer('SUSPECT')}>{income ? '모르는 돈이에요' : '모르겠어요'}</button>}
          {r.status === 'SUSPECT' && <button className="link" disabled={action.busy} onClick={() => answer('SAFE')}>확인해 보니 아는 거래예요</button>}
          {r.status === 'SAFE' && <button className="link" disabled={action.busy} onClick={() => answer('OPEN')}>답 되돌리기</button>}
        </div>
      </div>
    </li>
  )
}
