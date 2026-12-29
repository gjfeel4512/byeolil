import type { Money } from './api'
import { minus, plus, won } from './format'

/** 이번 달 수입과, 지출을 빼고 남은 돈. 수입을 적지 않았으면 남은 돈을 말할 수 없다. */
export function Flow({ money: { income, spent } }: { money: Money }) {
  if (income === 0) return (
    <p className="note">수입을 적으면 남은 돈도 볼 수 있어요. <a className="more" href="#calendar">수입 적기</a></p>
  )
  return (
    <dl className="facts">
      <div><dt>수입</dt><dd className="num income">{plus(income)}</dd></div>
      <div><dt>지출</dt><dd className="num">{minus(spent)}</dd></div>
      <div><dt>{income >= spent ? '남은 돈' : '수입보다 더 쓴 돈'}</dt><dd className="num">{won(Math.abs(income - spent))}</dd></div>
    </dl>
  )
}
