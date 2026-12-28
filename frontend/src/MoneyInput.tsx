export function MoneyInput({ value, onChange }: { value: number | null; onChange: (v: number | null) => void }) {
  return (
    <input required inputMode="numeric" placeholder="0" value={value === null ? '' : value.toLocaleString('ko-KR')}
      onChange={(e) => {
        const digits = e.target.value.replace(/\D/g, '').slice(0, 11)
        onChange(digits ? Number(digits) : null)
      }} />
  )
}
