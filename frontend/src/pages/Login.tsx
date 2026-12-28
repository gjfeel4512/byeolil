import { useState, type FormEvent } from 'react'
import { login, useAction } from '../api'
import { Byeol } from '../Byeol'

export function Login({ onDone }: { onDone: () => Promise<void> }) {
  const [id, setId] = useState('')
  const [password, setPassword] = useState('')
  const action = useAction(() => {})
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (await action.run(() => login(id.trim(), password))) await onDone()
  }
  return (
    <main className="login">
      <form className="card" onSubmit={submit}>
        <div className="hero-head"><Byeol size={76} /><h1>별일</h1></div>
        <label>아이디
          <input required autoComplete="username" autoCapitalize="none" spellCheck={false} maxLength={30} value={id}
            onChange={(e) => setId(e.target.value)} />
        </label>
        <label>비밀번호
          <input required type="password" autoComplete="current-password" value={password}
            onChange={(e) => setPassword(e.target.value)} />
        </label>
        {action.error && <p className="error" role="alert">{action.error}</p>}
        <button className="primary" disabled={action.busy}>로그인</button>
        <p className="note">시연용 아이디는 README에 있어요.</p>
      </form>
    </main>
  )
}
