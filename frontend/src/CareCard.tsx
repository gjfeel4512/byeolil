import { useState } from 'react'
import { api, useAction, type Summary } from './api'
import { Byeol } from './Byeol'
import { dayTime } from './format'

/** 안부 상태와 응답 버튼. 홈과 안부 화면에서 함께 쓴다. */
export function CareCard({ data, reload }: { data: Summary; reload: () => Promise<void> }) {
  const action = useAction(reload)
  const [askHelp, setAskHelp] = useState(false)
  const { activeCase: c, gap, customer } = data
  const notified = c?.status === 'GUARDIAN_NOTIFIED'
  const quiet = !c && !!gap && gap.days >= gap.threshold
  const tone = notified ? 'alert' : c ? 'warn' : 'ok'
  const title = notified ? '보호자에게 알렸어요' : c ? `${customer.name}님, 별일 없으신가요?`
    : quiet ? '아직 결제가 없어요' : '오늘도 별일 없어요'

  return (
    <section className={`hero ${tone} ${c ? 'asking' : ''}`}>
      <div className="hero-head">
        <Byeol mood={notified ? 'alert' : c || quiet ? 'worry' : 'happy'} size={c ? 112 : 76} />
        <div>
          <h1>{title}</h1>
          <p>
            {c ? `${c.reason}.` : gap ? (gap.days === 0 ? '최근 하루 안에 결제가 있었어요.' : `결제 없이 ${gap.days}일이 지났어요.`) : '아직 평소 패턴을 배우는 중이에요.'}
            {c?.status === 'SELF_CHECK' && (c.code === 'GAP' || c.code === 'DROP') &&
              ` ${dayTime(c.dueAt)}까지 응답이 없으면 보호자에게 알려요.`}
          </p>
        </div>
      </div>
      <div className="hero-actions">
        {c && (
          <button className="big safe" disabled={action.busy}
            onClick={() => action.run(() => api(`/customers/${customer.id}/cases/${c.id}/safe`, 'POST'))}>별일 없어요</button>
        )}
        {!notified && !askHelp && (
          <button className={c ? 'big help' : undefined} disabled={action.busy} onClick={() => setAskHelp(true)}>도움이 필요해요</button>
        )}
      </div>
      {askHelp && !notified && (
        <div className="confirm">
          <p>등록된 보호자 모두에게 바로 알릴까요?</p>
          <button className="big help" disabled={action.busy} onClick={async () => {
            if (await action.run(() => api(`/customers/${customer.id}/help`, 'POST'))) setAskHelp(false)
          }}>네, 알려 주세요</button>
          <button className="big plain" onClick={() => setAskHelp(false)}>취소</button>
        </div>
      )}
      {action.error && <p className="error" role="alert">{action.error}</p>}
    </section>
  )
}
