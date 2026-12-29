// Claude가 작업을 마칠 때: 커밋하지 않은 화면 코드와 DB 변경 파일만 확인한다
import { exec, execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { join, resolve } from 'node:path'

const ROOT = resolve(import.meta.dirname, '../..'), FRONT = join(ROOT, 'frontend')
const input = JSON.parse(readFileSync(0, 'utf8') || '{}')
const git = (...a) => execFileSync('git', a, { cwd: ROOT, encoding: 'utf8', windowsHide: true }).trim()
const run = cmd => new Promise(done => exec(cmd, { cwd: FRONT, windowsHide: true, timeout: 60000 },
  (e, out, err) => done(e ? `${cmd}\n${(out + err).trim().slice(0, 3000)}` : null)))

const problems = []
const old = git('diff', 'HEAD', '--name-only', '--diff-filter=MDR', '--', 'backend/src/main/resources/db/migration')
if (old) problems.push(`이미 적용된 DB 변경 파일이 바뀌었다. 되돌리고 다음 번호의 파일로 새로 추가한다.\n${old}`)
if (existsSync(join(FRONT, 'node_modules')) && git('status', '--porcelain', '--', 'frontend')) {
  problems.push(...(await Promise.all([run('npx tsc -b'), run('npx oxlint')])).filter(Boolean))
}
if (problems.length) {
  const text = problems.join('\n\n')
  // 한 번은 고치게 하고, 그래도 남으면 멈추지 않게 사용자에게 알리기만 한다
  console.log(JSON.stringify(input.stop_hook_active ? { systemMessage: '남은 문제:\n' + text } : { decision: 'block', reason: text }))
}
