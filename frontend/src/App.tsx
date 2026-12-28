import { useEffect, useState } from 'react'
import { useApi, type Customer } from './api'
import { Chat } from './Chat'
import { Admin } from './pages/Admin'
import { Assets } from './pages/Assets'
import { Calendar } from './pages/Calendar'
import { Care } from './pages/Care'
import { Home } from './pages/Home'
import { Spend } from './pages/Spend'

const TABS = [
  { id: 'home', label: '홈', icon: 'M3 11.5 12 4l9 7.5M5.5 9.8V20h13V9.8', Page: Home },
  { id: 'calendar', label: '달력', icon: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4', Page: Calendar },
  { id: 'assets', label: '자산', icon: 'M4 7h16v12H4zM4 7l11-3v3M15 13h2', Page: Assets },
  { id: 'spend', label: '소비', icon: 'M5 20v-7M12 20V5M19 20v-10', Page: Spend },
  { id: 'care', label: '안부', icon: 'M12 20 4.5 12.5a4.6 4.6 0 0 1 6.5-6.5l1 1 1-1a4.6 4.6 0 0 1 6.5 6.5z', Page: Care },
]
const current = () => {
  const hash = location.hash.slice(1)
  return hash === 'admin' || TABS.some((t) => t.id === hash) ? hash : 'home'
}

export default function App() {
  const [view, setView] = useState(current)
  const [version, setVersion] = useState(0)
  const [customerId, setCustomerId] = useState(() => Number(localStorage.getItem('customerId')) || 1)
  const { data: customers, error } = useApi<Customer[]>('/customers')

  useEffect(() => {
    const onHash = () => {
      setView(current())
      scrollTo(0, 0)
    }
    addEventListener('hashchange', onHash)
    return () => removeEventListener('hashchange', onHash)
  }, [])
  const select = (id: number) => {
    localStorage.setItem('customerId', String(id))
    setCustomerId(id)
  }
  const customer = customers?.find((c) => c.id === customerId) ?? customers?.[0]
  const admin = view === 'admin'
  const Page = TABS.find((t) => t.id === view)?.Page

  return (
    <div className={`app ${admin ? 'admin' : ''}`}>
      <header className="top">
        <a className="brand" href="#home">
          <img src="/icon.svg" alt="" width="32" height="32" />
          별일{admin && ' 관리자'}
        </a>
        {admin ? <a href="#home">사용자 화면으로</a> : customer && <span>{customer.name}님</span>}
      </header>
      {!admin && (
        <nav className="nav" aria-label="주 메뉴">
          {TABS.map((t) => (
            <a key={t.id} href={'#' + t.id} aria-current={view === t.id ? 'page' : undefined}>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d={t.icon} /></svg>
              {t.label}
            </a>
          ))}
        </nav>
      )}
      <main>
        {error && !customers && <p className="error" role="alert">{error} 백엔드가 실행 중인지 확인해 주세요.</p>}
        {customers?.length === 0 && <p className="card">아직 데이터가 없습니다. README의 데이터 적재 방법을 확인해 주세요.</p>}
        {customers && customer && (admin
          ? <Admin customers={customers} id={customer.id} onSelect={select} />
          : Page && <Page key={`${customer.id}-${version}`} id={customer.id} />)}
        {!admin && <p className="foot"><a href="#admin">시연용 관리자 화면</a></p>}
      </main>
      {!admin && customer && (
        <Chat key={customer.id} id={customer.id} name={customer.name} onChange={() => setVersion((v) => v + 1)} />
      )}
    </div>
  )
}
