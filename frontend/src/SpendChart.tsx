import { useState } from 'react'
import type { Daily } from './api'
import { day, won } from './format'

const W = 600
const H = 150
const TOP = 10
const BASE = 126

/** 날짜별 결제 횟수. 결제가 없던 날은 빈자리로 남아 공백이 그대로 보인다. */
export function SpendChart({ from, to, daily }: { from: string; to: string; daily: Daily[] }) {
  const [picked, setPicked] = useState<number>()
  const byDate = new Map(daily.map((d) => [d.spendDate, d]))
  const days: Daily[] = []
  for (let t = Date.parse(from); t <= Date.parse(to); t += 86_400_000) {
    const key = new Date(t).toISOString().slice(0, 10)
    days.push(byDate.get(key) ?? { spendDate: key, txCount: 0, amount: 0 })
  }
  const max = Math.max(4, ...days.map((d) => d.txCount))
  const step = max <= 4 ? 2 : Math.ceil(max / 3)
  const left = 26
  const band = (W - left) / days.length
  const y = (n: number) => BASE - (n / max) * (BASE - TOP)
  const ticks = Array.from({ length: Math.floor(max / step) + 1 }, (_, i) => i * step)
  const sel = picked === undefined ? undefined : days[picked]

  return (
    <figure className="chart">
      <p className="chart-read" aria-live="polite">
        {sel
          ? `${day(sel.spendDate)} · ${sel.txCount ? `${sel.txCount}건, ${won(sel.amount)}` : '결제 없음'}`
          : '막대를 누르거나 가리키면 그날 내역이 보입니다.'}
      </p>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="최근 30일 날짜별 결제 횟수. 자세한 값은 아래 표에 있습니다."
        onPointerLeave={(e) => e.pointerType === 'mouse' && setPicked(undefined)}>
        {ticks.map((n) => (
          <g key={n}>
            <line x1={left} x2={W} y1={y(n)} y2={y(n)} className="grid" />
            <text x={left - 8} y={y(n) + 4} textAnchor="end">{n}</text>
          </g>
        ))}
        {days.map((d, i) => {
          const x = left + i * band
          const w = Math.min(24, band - 4)
          const bx = x + (band - w) / 2
          const top = y(d.txCount)
          return (
            <g key={d.spendDate}>
              {picked === i && <rect x={x} y={TOP} width={band} height={BASE - TOP} className="hover" />}
              {d.txCount > 0 && (
                <path className="bar"
                  d={`M${bx} ${BASE}V${top + 4}q0-4 4-4h${w - 8}q4 0 4 4V${BASE}z`} />
              )}
              <rect x={x} y={0} width={band} height={H} fill="transparent"
                onPointerEnter={() => setPicked(i)} onPointerDown={() => setPicked(i)} />
            </g>
          )
        })}
        {[0, 10, 20, days.length - 1].map((i) => days[i] && (
          <text key={i} x={left + (i + 0.5) * band} y={H - 4}
            textAnchor={i === 0 ? 'start' : i === days.length - 1 ? 'end' : 'middle'}>
            {Number(days[i].spendDate.slice(5, 7))}/{Number(days[i].spendDate.slice(8))}
          </text>
        ))}
      </svg>
      <details>
        <summary>표로 보기</summary>
        <div className="scroll">
          <table>
            <thead><tr><th>날짜</th><th className="num">횟수</th><th className="num">금액</th></tr></thead>
            <tbody>
              {[...days].reverse().map((d) => (
                <tr key={d.spendDate}>
                  <td>{day(d.spendDate)}</td><td className="num">{d.txCount}</td><td className="num">{won(d.amount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  )
}
