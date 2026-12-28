import { useEffect, useState } from 'react'
import { useApi, type Customer } from './api'
import { Admin } from './pages/Admin'
import { Guardians } from './pages/Guardians'
import { History } from './pages/History'
import { Home } from './pages/Home'

const TABS = [
  { id: 'home', label: '홈', icon: 'M3 11.5 12 4l9 7.5M5.5 9.8V20h13V9.8' },
  { id: 'history', label: '기록', icon: 'M6 4h12v16H6zM9 9h6M9 13h6' },
  { id: 'guardians', label: '보호자', icon: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20a7.5 7.5 0 0 1 15 0' },
  { id: 'admin', label: '관리', icon: 'M5 20v-7M12 20V5M19 20v-10' },
]

const currentTab = () => TABS.find((t) => '#' + t.id === location.hash)?.id ?? 'home'

export default function App() {
  const [tab, setTab] = useState(currentTab)
  const [customerId, setCustomerId] = useState(() => Number(localStorage.getItem('customerId')) || 1)
  const { data: customers, error } = useApi<Customer[]>('/customers')

  useEffect(() => {
    const onHash = () => {
      setTab(currentTab())
      scrollTo(0, 0)
    }
    addEventListener('hashchange', onHash)
    return () => removeEventListener('hashchange', onHash)
  }, [])
  const select = (id: number) => {
    localStorage.setItem('customerId', String(id))
    setCustomerId(id)
  }
  const known = customers?.some((c) => c.id === customerId)
  const id = known === false && customers?.length ? customers[0].id : customerId

  return (
    <div className="app">
      <header className="top">
        <a className="brand" href="#home">
          <img src="/icon.svg" alt="" width="28" height="28" />
          별일
        </a>
        {tab !== 'admin' && !!customers?.length && (
          <label className="picker">
            <span className="sr">사용자 선택</span>
            <select value={id} onChange={(e) => select(Number(e.target.value))}>
              {customers.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name} ({c.birthYear}년생)
                </option>
              ))}
            </select>
          </label>
        )}
      </header>
      <nav className="nav" aria-label="주 메뉴">
        {TABS.map((t) => (
          <a key={t.id} href={'#' + t.id} aria-current={tab === t.id ? 'page' : undefined}>
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d={t.icon} />
            </svg>
            {t.label}
          </a>
        ))}
      </nav>
      <main>
        {error && !customers && <p className="error" role="alert">{error} 백엔드가 실행 중인지 확인해 주세요.</p>}
        {customers?.length === 0 && (
          <p className="card">아직 데이터가 없습니다. VS Code에서 “2. 데이터 적재” 작업을 실행해 주세요.</p>
        )}
        {!!customers?.length && (
          <>
            {tab === 'home' && <Home key={id} id={id} />}
            {tab === 'history' && <History key={id} id={id} />}
            {tab === 'guardians' && <Guardians key={id} id={id} />}
            {tab === 'admin' && <Admin customers={customers} onSelect={select} />}
          </>
        )}
      </main>
    </div>
  )
}
