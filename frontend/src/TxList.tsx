import type { Entry } from './api'
import { day, won } from './format'

export const signed = (e: Entry) => (e.kind === 'INCOME' ? '+' : '') + won(e.amount)

export function TxList({ items }: { items: Entry[] }) {
  if (items.length === 0) return <p className="note">내역이 없습니다.</p>
  return (
    <ul className="tx">
      {items.map((e) => (
        <li key={e.source + e.id}>
          <span><b>{e.title}</b><small>{day(e.at)} · {e.category}</small></span>
          <span className="num">{signed(e)}</span>
        </li>
      ))}
    </ul>
  )
}
