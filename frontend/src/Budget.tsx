import type { Money } from './api'
import { won } from './format'

/** 이번 달 소비와 예산, 지난달 같은 날까지와의 비교. */
export function Budget({ money }: { money: Money }) {
  const { spent, previousSpent, budget } = money
  const diff = spent - previousSpent
  const over = budget !== null && spent > budget
  if (spent === 0 && previousSpent === 0 && budget === null) return <p>이번 달 지출이 아직 없어요.</p>
  return (
    <>
      <p className="amount">{won(spent)}</p>
      {budget !== null && (
        <>
          <div className={`meter ${over ? 'over' : ''}`} role="meter" aria-label="예산 사용" aria-valuemin={0}
            aria-valuemax={budget} aria-valuenow={Math.min(spent, budget)} aria-valuetext={`${won(budget)} 중 ${won(spent)} 사용`}>
            <i style={{ width: `${Math.min(100, (spent / budget) * 100)}%` }} />
          </div>
          <p>
            예산 {won(budget)} 중 {over ? <b className="bad">{won(spent - budget)} 넘었어요</b> : <b>{won(budget - spent)} 남았어요</b>}
          </p>
        </>
      )}
      <p className="note">
        지난달 같은 날까지보다 {diff === 0 ? '차이가 없어요' : `${won(Math.abs(diff))} ${diff > 0 ? '더' : '덜'} 썼어요`}.
      </p>
    </>
  )
}
