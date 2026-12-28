import { useState, type FormEvent } from 'react'
import { api, useAction, useApi, type Guardian } from '../api'

type Form = { id?: number; name: string; relation: string; phone: string }
const EMPTY: Form = { name: '', relation: '', phone: '' }

const hyphenate = (v: string) => {
  const n = v.replace(/\D/g, '').slice(0, 11)
  if (n.length < 4) return n
  if (n.length < 8) return `${n.slice(0, 3)}-${n.slice(3)}`
  const mid = n.length === 11 ? 7 : 6
  return `${n.slice(0, 3)}-${n.slice(3, mid)}-${n.slice(mid)}`
}

export function Guardians({ id }: { id: number }) {
  const path = `/customers/${id}/guardians`
  const { data, error, reload } = useApi<Guardian[]>(path)
  const action = useAction(reload)
  const [form, setForm] = useState<Form>()
  const [removing, setRemoving] = useState<number>()
  if (!data) return error ? <p className="error" role="alert">{error}</p> : <p className="loading">불러오는 중…</p>

  const save = async (e: FormEvent) => {
    e.preventDefault()
    if (!form) return
    const { id: gid, ...body } = form
    if (await action.run(() => api(gid ? `${path}/${gid}` : path, gid ? 'PUT' : 'POST', body))) setForm(undefined)
  }
  return (
    <section className="group">
      <div className="head">
        <h2>보호자</h2>
        <p className="note">응답이 없거나 도움을 요청하면 아래 분들에게 알립니다. 결제 내역은 보내지 않습니다.</p>
      </div>
      {action.error && <p className="error" role="alert">{action.error}</p>}
      <ul className="people">
        {data.map((g) => (
          <li className="card" key={g.id}>
            <div><b>{g.name}</b> <small>{g.relation}</small><p>{g.phone}</p></div>
            <div className="actions">
              {removing === g.id ? (
                <>
                  <button className="danger" disabled={action.busy} onClick={async () => {
                    await action.run(() => api(`${path}/${g.id}`, 'DELETE'))
                    setRemoving(undefined)
                  }}>삭제할게요</button>
                  <button onClick={() => setRemoving(undefined)}>취소</button>
                </>
              ) : (
                <>
                  <button onClick={() => setForm(g)}>수정</button>
                  <button onClick={() => setRemoving(g.id)}>삭제</button>
                </>
              )}
            </div>
          </li>
        ))}
      </ul>
      {!form && <button onClick={() => setForm(EMPTY)}>보호자 추가</button>}
      {form && (
        <form className="card" onSubmit={save}>
          <h3>{form.id ? '보호자 수정' : '보호자 추가'}</h3>
          <label>이름
            <input required maxLength={50} autoFocus value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })} />
          </label>
          <label>관계
            <input required maxLength={20} placeholder="예: 자녀, 이웃" value={form.relation}
              onChange={(e) => setForm({ ...form, relation: e.target.value })} />
          </label>
          <label>전화번호
            <input required type="tel" inputMode="numeric" placeholder="010-0000-0000" value={form.phone}
              onChange={(e) => setForm({ ...form, phone: hyphenate(e.target.value) })} />
          </label>
          <div className="actions">
            <button className="primary" disabled={action.busy}>저장</button>
            <button type="button" onClick={() => setForm(undefined)}>취소</button>
          </div>
        </form>
      )}
    </section>
  )
}
