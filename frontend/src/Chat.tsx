import { useEffect, useRef, useState, type FormEvent } from 'react'
import { api, type AgentAction, type AgentReply } from './api'
import { Byeol } from './Byeol'

type Line = { role: 'user' | 'assistant'; content: string; actions?: AgentAction[]; caseId?: number | null }
const ASK = ['이번 달 얼마 썼어?', '내 자산 알려줘', '예산 얼마 남았어?', '나 별일 없어']

/** 별이와의 대화. 서버에 저장하지 않으며 화면을 새로 열면 사라진다. */
export function Chat({ id, name, onChange }: { id: number; name: string; onChange: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const end = useRef<HTMLDivElement>(null)
  const [lines, setLines] = useState<Line[]>([
    { role: 'assistant', content: `안녕하세요, ${name}님! 저는 별이예요. 소비나 자산이 궁금하면 물어보세요.` },
  ])
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()
  useEffect(() => {
    // 최신 브라우저는 Promise를 돌려주므로, 정리 함수로 오해받지 않게 반환하지 않는다
    void end.current?.scrollIntoView({ block: 'end' })
  }, [lines, busy])

  const send = async (content: string) => {
    if (busy || !content.trim()) return
    const next: Line[] = [...lines.map((l) => ({ ...l, actions: undefined })), { role: 'user', content: content.trim() }]
    setLines(next)
    setText('')
    setError(undefined)
    setBusy(true)
    try {
      const messages = next.slice(-11).map((l) => ({ role: l.role, content: l.content.slice(0, 1000) }))
      const r = await api<AgentReply>(`/customers/${id}/agent`, 'POST', { messages })
      setLines([...next, { role: 'assistant', content: r.text, actions: r.actions, caseId: r.caseId }])
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }
  const act = async (path: string, done: string) => {
    if (busy) return
    setBusy(true)
    setError(undefined)
    try {
      await api(path, 'POST')
      setLines((l) => [...l.map((x) => ({ ...x, actions: undefined })), { role: 'assistant', content: done }])
      onChange()
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }
  const button = (a: AgentAction, line: Line) => {
    if (a === 'CALL_119') return <a key={a} className="button danger" href="tel:119">119에 전화하기</a>
    if (a === 'CALL_109') return <a key={a} className="button" href="tel:109">109 상담전화</a>
    if (a === 'HELP') return (
      <button key={a} className="danger" disabled={busy}
        onClick={() => act(`/customers/${id}/help`, '보호자에게 알렸어요. 안부 화면에서 확인할 수 있어요.')}>보호자에게 지금 알리기</button>
    )
    return line.caseId && (
      <button key={a} className="primary" disabled={busy}
        onClick={() => act(`/cases/${line.caseId}/safe`, '확인했어요. 별일 없으시다니 다행이에요!')}>별일 없어요</button>
    )
  }

  return (
    <>
      <button className="fab" onClick={() => dialog.current?.showModal()}>
        <Byeol size={46} /><span>별이에게 묻기</span>
      </button>
      <dialog ref={dialog} className="chat" aria-label="별이와 대화">
        <header>
          <Byeol size={44} mood={busy ? 'think' : 'happy'} />
          <h2>별이</h2>
          <button onClick={() => dialog.current?.close()}>닫기</button>
        </header>
        <div className="lines" aria-live="polite">
          {lines.map((l, i) => (
            <div key={i} className={`line ${l.role}`}>
              <p>{l.content}</p>
              {!!l.actions?.length && <div className="actions">{l.actions.map((a) => button(a, l))}</div>}
            </div>
          ))}
          {busy && <p className="note">별이가 생각하고 있어요…</p>}
          {error && <p className="error" role="alert">{error}</p>}
          <div ref={end} />
        </div>
        {lines.length === 1 && (
          <div className="actions ask">{ASK.map((q) => <button key={q} onClick={() => send(q)}>{q}</button>)}</div>
        )}
        <form onSubmit={(e: FormEvent) => { e.preventDefault(); void send(text) }}>
          <input aria-label="별이에게 할 말" placeholder="무엇이든 물어보세요" maxLength={500} value={text}
            onChange={(e) => setText(e.target.value)} />
          <button className="primary" disabled={busy || !text.trim()}>보내기</button>
        </form>
        <p className="note">AI라서 틀릴 수 있어요. 위급하면 119에 전화하세요.</p>
      </dialog>
    </>
  )
}
