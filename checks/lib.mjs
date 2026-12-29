import { chromium } from 'playwright-core'
import { readFileSync } from 'node:fs'

// 검사는 데이터를 바꾸고 시연 시계를 초기화한다. 쓰던 앱(5173)이 아니라 복사본(5174)에만 접속한다
export const U = 'http://localhost:5174'
const env = Object.fromEntries(readFileSync(new URL('../.env', import.meta.url), 'utf8').split(/\r?\n/)
  .filter(l => /^\w+=/.test(l)).map(l => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1).trim()]))
const password = id => id === 'admin' ? env.BYEOLIL_ADMIN_PASSWORD : env.BYEOLIL_DEMO_PASSWORD

export const errs = []
let browser
export const launch = async () => browser ??= await chromium.launch({ channel: 'msedge' })
export const req = (id, path, method = 'GET', body) => fetch('http://127.0.0.1:5174/api' + path, {
  method,
  headers: { Authorization: 'Basic ' + Buffer.from(id + ':' + password(id)).toString('base64'), 'Content-Type': 'application/json' },
  body: body && JSON.stringify(body),
})
export const get = async (id, path) => {
  const r = await req(id, path)
  if (!r.ok) throw new Error(`${path} ${r.status}`)
  return r.json()
}
export const open = async (w, h, hash = '', o = {}, id = 'user1') => {
  const c = await (await launch()).newContext({ viewport: { width: w, height: h }, ...o })
  const r = await c.request.post(U + '/api/login', { form: { username: id, password: password(id) } })
  if (r.status() !== 204) throw new Error('login ' + r.status())
  const p = await c.newPage(); p.setDefaultTimeout(8000)
  p.on('pageerror', e => errs.push(e.message)); p.on('console', m => m.type() === 'error' && errs.push(m.text()))
  await p.goto(U + '/' + hash); return p
}
export const fillLogin = async (p, id) => {
  await p.getByLabel('아이디').fill(id); await p.getByLabel('비밀번호').fill(password(id))
  await p.getByRole('button', { name: '로그인' }).click()
}
