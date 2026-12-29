import { useCallback, useEffect, useState } from 'react'
import { api, SIGNED_OUT, type Me } from './api'
import { Chat } from './Chat'
import { Admin } from './pages/Admin'
import { Assets } from './pages/Assets'
import { Calendar } from './pages/Calendar'
import { Cards } from './pages/Cards'
import { Care } from './pages/Care'
import { Home } from './pages/Home'
import { Login } from './pages/Login'
import { Spend } from './pages/Spend'
import { ThemeSelect } from './ThemeSelect'

const TABS = [
  { id: 'home', label: '홈', icon: 'M3 11.5 12 4l9 7.5M5.5 9.8V20h13V9.8', Page: Home },
  { id: 'calendar', label: '달력', icon: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4', Page: Calendar },
  { id: 'assets', label: '자산', icon: 'M4 7h16v12H4zM4 7l11-3v3M15 13h2', Page: Assets },
  { id: 'spend', label: '지출', icon: 'M5 20v-7M12 20V5M19 20v-10', Page: Spend },
  { id: 'cards', label: '카드', icon: 'M3 6h18v13H3zM3 10.5h18M7 15h4', Page: Cards },
  { id: 'care', label: '안부', icon: 'M12 20 4.5 12.5a4.6 4.6 0 0 1 6.5-6.5l1 1 1-1a4.6 4.6 0 0 1 6.5 6.5z', Page: Care },
]
const current = () => location.hash.slice(1)

export default function App() {
  const [view, setView] = useState(current)
  const [version, setVersion] = useState(0)
  const [me, setMe] = useState<Me | null>() // undefined: 확인 중, null: 로그인 필요
  const [error, setError] = useState<string>()

  const load = useCallback(async () => {
    try {
      setMe(await api<Me>('/me'))
      setError(undefined)
    } catch (e) {
      setError((e as Error).message)
    }
  }, [])
  useEffect(() => {
    const onHash = () => {
      setView(current())
      scrollTo(0, 0)
    }
    const onSignedOut = () => setMe(null)
    addEventListener('hashchange', onHash)
    addEventListener(SIGNED_OUT, onSignedOut)
    void load()
    return () => {
      removeEventListener('hashchange', onHash)
      removeEventListener(SIGNED_OUT, onSignedOut)
    }
  }, [load])
  const logout = async () => {
    try {
      await api('/logout', 'POST')
      location.hash = ''
      setMe(null)
    } catch (e) {
      setError((e as Error).message)
    }
  }

  if (me === null) return <Login onDone={load} />
  if (!me) return (
    <main className="login">{error ? <p className="error" role="alert">{error} 백엔드가 실행 중인지 확인해 주세요.</p> : <p className="loading">불러오는 중…</p>}</main>
  )
  const { customer } = me
  const tabs = TABS.filter((t) => t.id !== 'care' || customer?.monitored)
  const tab = tabs.find((t) => t.id === view) ?? tabs[0]

  return (
    <div className={`app ${customer ? '' : 'admin'}`}>
      <header className="top">
        <a className="brand" href="#home">
          <img src="/icon.svg" alt="" width="32" height="32" />
          별일{!customer && ' 관리자'}
        </a>
        <span className="who">{customer && `${customer.name}님`}<ThemeSelect /><button onClick={logout}>로그아웃</button></span>
      </header>
      {customer && (
        <nav className="nav" aria-label="주 메뉴">
          {tabs.map((t) => (
            <a key={t.id} href={'#' + t.id} aria-current={tab === t ? 'page' : undefined}>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d={t.icon} /></svg>
              {t.label}
            </a>
          ))}
        </nav>
      )}
      <main>
        {error && <p className="error" role="alert">{error}</p>}
        {customer ? <tab.Page key={`${customer.id}-${tab.id}-${version}`} id={customer.id} /> : <Admin />}
      </main>
      {customer && (
        <Chat key={customer.id} id={customer.id} name={customer.name} onChange={() => setVersion((v) => v + 1)} />
      )}
    </div>
  )
}
