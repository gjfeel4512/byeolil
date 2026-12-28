import { won } from './format'

/** 금액 비교용 가로 막대. 값이 글자로 함께 적혀 있어 표를 따로 두지 않는다. */
export function BarList({ rows }: { rows: { label: string; note?: string; amount: number }[] }) {
  const max = Math.max(1, ...rows.map((r) => r.amount))
  return (
    <ul className="bars">
      {rows.map((r) => (
        <li key={r.label}>
          <span>{r.label}{r.note && <small> {r.note}</small>}</span>
          <span className="num">{won(r.amount)}</span>
          <i style={{ width: `${(r.amount / max) * 100}%` }} />
        </li>
      ))}
    </ul>
  )
}
