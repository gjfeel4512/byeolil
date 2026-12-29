import { useState } from 'react'
import { applyTheme, savedTheme, type Theme } from './theme'

const ICON: Record<Theme, string> = {
  auto: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 3a9 9 0 0 1 0 18z',
  light: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6 19 19M5 19l1.4-1.4M17.6 6.4 19 5',
  dark: 'M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z',
}

/** 화면 색 고르기. 휴대폰에서는 아이콘만 보이고, 누르면 기기의 선택창이 열린다. */
export function ThemeSelect() {
  const [theme, setTheme] = useState(savedTheme)
  return (
    <span className="theme">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path className={theme} d={ICON[theme]} /></svg>
      <select aria-label="화면 색" value={theme} onChange={(e) => {
        const t = e.target.value as Theme
        applyTheme(t)
        setTheme(t)
      }}>
        <option value="auto">자동</option>
        <option value="light">밝게</option>
        <option value="dark">어둡게</option>
      </select>
    </span>
  )
}
