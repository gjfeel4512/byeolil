// node checks/run.mjs check  테스트, 타입, 코드 검사와 브라우저 검사
// node checks/run.mjs ask    별이에게 물어보고 답을 비교 (Ollama가 켜져 있어야 한다)
import { spawn } from 'node:child_process'
import { existsSync, mkdirSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join, resolve } from 'node:path'

const ROOT = resolve(import.meta.dirname, '..'), HERE = import.meta.dirname
const SHOTS = join(tmpdir(), 'byeolil-check')
const mode = process.argv[2] ?? 'check'
const started = Date.now()
const COPY = 'docker compose -p byeolil-check -f compose.yaml -f checks/compose.check.yaml'
const MVNW = process.platform === 'win32' ? '.\\mvnw.cmd' : './mvnw'

const sh = (cmd, cwd = ROOT, limit = 300) => new Promise(done => {
  const p = spawn(cmd, { cwd, shell: true, windowsHide: true, timeout: limit * 1000 })
  let out = ''
  p.stdout.on('data', d => out += d); p.stderr.on('data', d => out += d)
  p.on('close', code => done({ ok: code === 0, out }))
})
let failed = false
const step = async (name, work) => {
  const t = Date.now(), r = await work
  if (!r.ok) failed = true
  console.log(`${r.ok ? '통과' : '실패'}  ${name} (${Math.round((Date.now() - t) / 1000)}초)${r.note ? ' ' + r.note : ''}`)
  if (!r.ok) console.log(r.out.trim().split('\n').slice(-40).join('\n'))
  return r.ok
}
const backend = async () => {
  const r = await sh(MVNW + ' -q -B test', join(ROOT, 'backend'))
  const dir = join(ROOT, 'backend/target/surefire-reports')
  const n = existsSync(dir) ? readdirSync(dir).filter(f => f.endsWith('.xml') && statSync(join(dir, f)).mtimeMs >= started)
    .reduce((s, f) => s + Number(readFileSync(join(dir, f), 'utf8').match(/<testsuite [^>]*\btests="(\d+)"/)?.[1] ?? 0), 0) : 0
  return { ...r, ok: r.ok && n > 0, note: `테스트 ${n}개` }
}
const browser = name => step('브라우저 ' + name, sh(`node "${join(HERE, name + '.mjs')}"`, SHOTS, 110))

if (!existsSync(join(ROOT, '.env'))) { console.log('.env가 없습니다. .env.example을 .env로 복사하고 비밀번호를 정해 주세요.'); process.exit(1) }
if (!existsSync(join(HERE, 'node_modules'))) await step('검사 도구 설치', sh('npm ci', HERE))
if (!existsSync(join(ROOT, 'frontend/node_modules'))) await step('화면 패키지 설치', sh('npm ci', join(ROOT, 'frontend')))
mkdirSync(SHOTS, { recursive: true })
await sh(COPY + ' down -v') // 지난번에 중간에 멈춘 복사본이 있으면 치운다

try {
  const build = step('이미지 만들기', sh(COPY + ' build backend seed frontend'))
  const code = Promise.all(mode === 'check' ? [
    step('백엔드', backend()),
    step('화면 타입 검사', sh('npx tsc -b', join(ROOT, 'frontend'))),
    step('화면 코드 검사', sh('npx oxlint', join(ROOT, 'frontend'))),
  ] : [])
  const up = await build && await step('복사본 켜기', sh(COPY + ' up -d --no-build backend seed frontend'))
  await code // 브라우저 검사는 컴퓨터가 한가할 때 시작한다
  if (up) {
    for (let i = 0; i < 30 && !(await fetch('http://127.0.0.1:5174/api/me').catch(() => null)); i++) await new Promise(r => setTimeout(r, 1000))
    if (mode === 'ask') {
      // 모델은 쓰던 앱의 것을 빌린다. 별칭 없이 붙여야 쓰던 화면이 복사본의 백엔드로 가지 않는다
      if (await step('모델 연결', sh('docker network connect byeolil_default byeolil-check-backend-1'))) {
        const r = await sh(`node "${join(HERE, 'ask.mjs')}"`, SHOTS, 200)
        console.log(r.out); failed ||= !r.ok
      }
    } else {
      await Promise.all(['cards', 'cal', 'widths'].map(browser))
      await browser('flow') // 시연 시계를 초기화하므로 따로 돌린다
    }
  }
} finally {
  await step('복사본 지우기', sh(COPY + ' down -v --rmi local'))
}
console.log(`${failed ? '문제가 있습니다' : '모두 통과'} (${Math.round((Date.now() - started) / 1000)}초). 화면 사진: ${SHOTS}`)
process.exit(failed ? 1 : 0)
