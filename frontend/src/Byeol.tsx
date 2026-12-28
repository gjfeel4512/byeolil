export type Mood = 'happy' | 'worry' | 'alert' | 'think'

const MOUTH: Record<Mood, string> = {
  happy: 'M42 61q8 8 16 0', worry: 'M44 64q6-4 12 0', alert: 'M43 66q7-8 14 0', think: 'M46 63h8',
}

/** 마스코트 별이. 표정은 장식이라 화면 낭독기에는 읽히지 않는다. 상태는 항상 옆의 글로도 알린다. */
export function Byeol({ mood = 'happy', size = 72 }: { mood?: Mood; size?: number }) {
  return (
    <svg className={`byeol ${mood}`} viewBox="0 0 100 100" width={size} height={size} aria-hidden="true">
      <polygon className="body" strokeWidth="14" strokeLinejoin="round"
        points="50.0,15.0 63.5,34.4 86.1,41.3 71.9,60.1 72.3,83.7 50.0,76.0 27.7,83.7 28.1,60.1 13.9,41.3 36.5,34.4" />
      <g className="cheeks"><circle cx="31" cy="60" r="4.5" /><circle cx="69" cy="60" r="4.5" /></g>
      <g className="eyes"><circle cx="39" cy="51" r="4.5" /><circle cx="61" cy="51" r="4.5" /></g>
      {(mood === 'worry' || mood === 'alert') && <path className="line" d="M34 43l8-3M66 43l-8-3" />}
      <path className="line" d={MOUTH[mood]} />
    </svg>
  )
}
