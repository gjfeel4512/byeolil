import { useCallback, useEffect, useRef, useState } from 'react'

export type Customer = { id: number; name: string; birthYear: number; region: string; phone: string }
export type Guardian = { id: number; customerId: number; name: string; relation: string; phone: string }
export type Tx = { externalId: string; occurredAt: string; amount: number; category: string; merchant: string }
export type Daily = { spendDate: string; txCount: number; amount: number }
export type CaseStatus =
  | 'SELF_CHECK' | 'GUARDIAN_NOTIFIED' | 'RESOLVED_SAFE' | 'CLOSED_BY_GUARDIAN' | 'CLOSED_NO_RESPONSE'
export type RuleCode = 'HELP' | 'GAP' | 'DROP' | 'NIGHT' | 'SPIKE'
export type SafetyCase = {
  id: number; customerId: number; baseDate: string; code: RuleCode; reason: string; status: CaseStatus
  openedAt: string; dueAt: string; closedAt: string | null
}
export type Summary = {
  customer: Customer; now: string; gap: { days: number; threshold: number } | null
  chartFrom: string; chartTo: string; daily: Daily[]; recent: Tx[]; activeCase: SafetyCase | null
}
export type Notification = {
  id: number; recipient: string; phone: string; body: string; status: 'PENDING' | 'SENT' | 'FAILED'
  attempts: number; nextAttemptAt: string; sentAt: string | null; lastError: string | null
}
export type CaseDetail = {
  info: SafetyCase; events: { at: string; message: string }[]; notifications: Notification[]
}
export type BatchRun = {
  baseDate: string; status: string; customers: number; failures: number; detections: number; cases: number
}
export type AdminStatus = {
  now: string; nextBatchDate: string; dataEnd: string; evalStart: string; evalEnd: string; lastBatch: BatchRun | null
}
export type Score = {
  method: 'RULE' | 'ML'; tp: number; fp: number; fn: number; precision: number; recall: number; f1: number
  episodes: number; episodesDetected: number; avgDelayDays: number; falseAlertsPer30Days: number
  byType: Record<string, { detected: number; total: number }>
}

export type EntryKind = 'EXPENSE' | 'INCOME'
export type Entry = {
  source: 'CARD' | 'MANUAL'; id: number; kind: EntryKind; at: string; amount: number; category: string; title: string; memo: string | null
}
export type LedgerMonth = { month: string; today: string; expense: number; income: number; entries: Entry[] }
export type AccountType = 'CHECKING' | 'SAVING' | 'INVEST' | 'LOAN'
export type Account = { id: number; customerId: number; type: AccountType; name: string; balance: number }
export type Money = {
  now: string; accounts: Account[]; assets: number; debts: number; net: number; spent: number; previousSpent: number
  budget: number | null; categories: { name: string; amount: number }[]; months: { month: string; amount: number }[]; recent: Entry[]
}
export type AgentAction = 'CALL_119' | 'CALL_109' | 'HELP' | 'SAFE'
export type AgentReply = { text: string; actions: AgentAction[]; caseId: number | null }

export async function api<T = void>(path: string, method = 'GET', body?: unknown): Promise<T> {
  let res: Response
  try {
    res = await fetch('/api' + path, {
      method,
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error('서버에 연결할 수 없습니다.')
  }
  const text = await res.text()
  if (!res.ok) {
    let detail: string | undefined
    try {
      detail = JSON.parse(text).detail
    } catch {
      // 프록시 오류처럼 JSON이 아닌 응답
    }
    throw new Error(detail ?? '서버에 연결할 수 없거나 요청이 실패했습니다.')
  }
  return (text ? JSON.parse(text) : undefined) as T
}

/** 5초마다 다시 읽는다. path가 바뀐 뒤 늦게 도착한 이전 응답은 버린다. */
export function useApi<T>(path: string) {
  const [state, setState] = useState<{ path: string; data?: T; error?: string }>({ path })
  const latest = useRef(0)
  const reload = useCallback(async () => {
    const ticket = ++latest.current
    try {
      const data = await api<T>(path)
      if (ticket === latest.current) setState({ path, data })
    } catch (e) {
      if (ticket === latest.current) {
        setState((s) => ({ path, data: s.path === path ? s.data : undefined, error: (e as Error).message }))
      }
    }
  }, [path])
  useEffect(() => {
    void reload()
    const timer = setInterval(() => {
      if (!document.hidden) void reload()
    }, 5000)
    return () => {
      clearInterval(timer)
      latest.current++
    }
  }, [reload])
  return state.path === path ? { ...state, reload } : { path, data: undefined, error: undefined, reload }
}

/** 버튼 동작: 처리 중 중복 클릭을 막고 오류 문구를 보관한다. */
export function useAction(after: () => Promise<void> | void) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()
  const run = async (fn: () => Promise<unknown>) => {
    if (busy) return false
    setBusy(true)
    setError(undefined)
    try {
      await fn()
      return true
    } catch (e) {
      setError((e as Error).message)
      return false
    } finally {
      await after()
      setBusy(false)
    }
  }
  return { busy, error, run }
}
