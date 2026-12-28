import type { Tx } from './api'
import { day, won } from './format'

export function TxList({ items }: { items: Tx[] }) {
  if (items.length === 0) return <p className="note">결제 내역이 없습니다.</p>
  return (
    <ul className="tx">
      {items.map((t) => (
        <li key={t.externalId}>
          <span><b>{t.merchant}</b><small>{day(t.occurredAt)} · {t.category}</small></span>
          <span className="num">{won(t.amount)}</span>
        </li>
      ))}
    </ul>
  )
}
