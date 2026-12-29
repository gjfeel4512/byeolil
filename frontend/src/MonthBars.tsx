import { short, won } from './format'

/** 월별 지출. 막대는 모두 같은 바닥선에서 시작하고, 마지막 칸이 진행 중인 이번 달이다. */
export function MonthBars({ months }: { months: { month: string; amount: number }[] }) {
  const max = Math.max(1, ...months.map((m) => m.amount))
  return (
    <ol className="months">
      {months.map((m, i) => {
        const label = `${Number(m.month.slice(5))}월`
        const now = i === months.length - 1
        return (
          <li key={m.month} className={now ? 'now' : undefined}>
            <div role="img" aria-label={`${label}${now ? ' (진행 중)' : ''} ${won(m.amount)}`}>
              <span>{short(m.amount)}</span>
              <i style={{ height: (m.amount / max) * 136 }} />
            </div>
            <small aria-hidden="true">{label}{now && <><br />진행 중</>}</small>
          </li>
        )
      })}
    </ol>
  )
}
