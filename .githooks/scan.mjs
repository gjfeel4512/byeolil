// 커밋에 새로 들어가는 줄에서 비밀번호, API 키, 개인정보를 찾으면 커밋을 막는다.
// 찾은 값은 화면에 찍지 않는다. 문제없는 줄이면 줄 끝에 secret-ok 라고 적는다.
import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'

const git = (...a) => execFileSync('git', ['-c', 'core.quotepath=off', ...a], { encoding: 'utf8', maxBuffer: 1 << 28 })
const found = []

const saved = existsSync('.env') ? readFileSync('.env', 'utf8').split(/\r?\n/).filter(l => /^\w+=/.test(l))
  .map(l => l.slice(l.indexOf('=') + 1).trim()).filter(v => v.length >= 6) : []
const RULES = [
  ['API 키나 개인 키', /\bsk-[\w-]{16,}|\bgh[pousr]_\w{20,}|\bgithub_pat_\w{20,}|\bAKIA[A-Z0-9]{16}\b|\bAIza[\w-]{30,}|\bxox[abprs]-[\w-]{10,}|-----BEGIN [A-Z ]*PRIVATE KEY/],
  ['이메일', /[\w.+-]+@(?!example\.|users\.noreply\.github\.com|anthropic\.com)[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}\b/i],
  ['내부 주소', /\b(100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])|192\.168|10\.\d{1,3})\.\d{1,3}\.\d{1,3}\b|\.ts\.net\b/],
  ['휴대폰 번호', /\b01[016789]-(?!0000-)\d{3,4}-\d{4}\b/],
]
const NAME = '(?:password|passwd|secret|api[_-]?key|token)'
const QUOTED = new RegExp(NAME + `["']?\\s*[:=]\\s*["'][^"'\${}\\s]{6,}["']`, 'i')
const PLAIN = new RegExp(NAME + `\\s*[:=]\\s*[^"'\${}\\s#]{6,}`, 'i')

for (const f of git('diff', '--cached', '--name-only', '--diff-filter=ACMR').split('\n')) {
  if (/(^|\/)\.env(\.(?!example$)[^/]*)?$/.test(f)) found.push(`${f}  .env 파일`)
}
let file = '', line = 0
for (const l of git('diff', '--cached', '-U0', '--no-color', '--no-ext-diff', '--diff-filter=ACMR').split('\n')) {
  if (l.startsWith('+++ ')) file = l.slice(4).replace(/^b\//, '').trim()
  else if (l.startsWith('@@')) line = Number(l.match(/\+(\d+)/)[1]) - 1
  else if (l.startsWith('+')) {
    line++
    const t = l.slice(1)
    if (file.endsWith('package-lock.json') || t.includes('secret-ok')) continue
    const kinds = RULES.filter(([, re]) => re.test(t)).map(([k]) => k)
    if (saved.some(v => t.includes(v))) kinds.push('.env에 적힌 값')
    const bare = t.replace(/\$\{[^}]*\}/g, '${}') // ${변수}는 값이 아니다
    if (QUOTED.test(bare) || (/\.(ya?ml|properties|toml|ini|env\.example|sh)$/.test(file) && PLAIN.test(bare))) kinds.push('비밀번호로 보이는 값')
    for (const k of kinds) found.push(`${file}:${line}  ${k}`)
  }
}
// 이미 적용된 DB 변경 파일을 고치면 기존 DB에서 앱이 켜지지 않는다
for (const f of git('diff', '--cached', '--name-only', '--diff-filter=MDR', '--', 'backend/src/main/resources/db/migration').split('\n').filter(Boolean)) {
  found.push(`${f}  이미 적용된 DB 변경 파일. 고치지 말고 다음 번호로 새로 추가`)
}
if (found.length) {
  console.error('커밋을 막았습니다.\n' + [...new Set(found)].map(x => '  ' + x).join('\n'))
  process.exit(1)
}
