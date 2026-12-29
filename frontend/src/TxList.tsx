import type { Entry } from './api'
import { day, minus, plus } from './format'

export const signed = (e: Entry) => e.kind === 'INCOME' ? plus(e.amount) : minus(e.amount)

export function TxList({ items }: { items: Entry[] }) {
  if (items.length === 0) return <p className="note">아직 내역이 없어요. 달력에서 지출과 수입을 적을 수 있어요.</p>
  return (
    <ul className="tx">
      {items.map((e) => (
        <li key={e.source + e.id}>
          <span><b>{e.title}</b><small>{day(e.at)} · {e.category}</small></span>
          <span className={`num ${e.kind === 'INCOME' ? 'income' : ''}`}>{signed(e)}</span>
        </li>
      ))}
    </ul>
  )
}
