import { launch, errs, open } from './lib.mjs'
const b = await launch()
let bad = 0
await Promise.all([[320, 640], [390, 844], [768, 1024], [1100, 800], [1280, 800]].map(async ([w, h]) => {
  for (const v of ['home', 'calendar', 'assets', 'spend', 'care', 'cards', 'family', 'admin']) {
    const p = await open(w, h, '#' + (v === 'family' ? 'cards' : v), w === 768 ? { colorScheme: 'dark' } : {}, v === 'admin' ? 'admin' : v === 'cards' ? 'yujin' : v === 'family' ? 'parent' : 'user1'); await p.locator('main .card').nth(1).waitFor()
    const o = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth); if (o > 0) { bad++; console.log('OVERFLOW', w, v, o) }
    if (w >= 768 && v !== 'admin') await p.screenshot({ path: `w${w}-${v}.png`, fullPage: true })
    // 1100px부터 2단, 그보다 좁으면 1단
    if (v !== 'admin') { const [a, c] = await p.locator('.panes > *').evaluateAll(l => l.slice(0, 2).map(e => e.getBoundingClientRect())); if ((c.x >= a.right) !== (w >= 1100)) { bad++; console.log('PANES', w, v) } }
    // 손가락으로 누르는 것은 높이 44px 이상
    const small = await p.locator('button:visible, a:visible, select:visible, summary:visible').evaluateAll(l => l.filter(e => e.getBoundingClientRect().height < 43.5).map(e => e.textContent.trim())); if (small.length) { bad++; console.log('SMALL', w, v, small) }
    if (v === 'home') { await p.locator('.fab').click(); await p.locator('dialog input').waitFor(); const r = await p.locator('dialog').boundingBox(); if (r.x < 0 || r.x + r.width > w || r.height > h) { bad++; console.log('CHAT', w, r) } if (w === 1280) await p.screenshot({ path: 'w1280-chat.png' }) }
    await p.context().close()
  }
}))
// 눕힌 휴대폰에서도 대화가 읽혀야 한다: 머리말과 입력칸을 뺀 높이가 200px 이상이고, 대화가 잘리지 않는다
const land = await open(844, 390, '', { hasTouch: true, isMobile: true })
await land.locator('.fab').tap(); await land.locator('dialog input').waitFor()
const room = await land.evaluate(() => { const [h, f, l] = ['header', 'form', '.lines'].map(s => document.querySelector('.chat ' + s)); return l.scrollHeight > l.clientHeight + 1 ? 0 : document.querySelector('.chat').clientHeight - h.offsetHeight - f.offsetHeight })
if (room < 200) { bad++; console.log('CHAT 가로', room) }
await land.screenshot({ path: 'land-chat.png' })
// 화면 색: 기기는 밝아도 고른 색이 이기고, 새로 고쳐도 남고, 자동으로 되돌아간다
const t = await open(390, 844, '', { colorScheme: 'light' }), bg = () => t.evaluate(() => getComputedStyle(document.documentElement).backgroundColor)
const light = await bg(); await t.getByLabel('화면 색').selectOption('dark'); const dark = await bg(); await t.reload(); await t.getByLabel('화면 색').waitFor(); const kept = await bg()
await t.getByLabel('화면 색').selectOption('auto'); if (light === dark || kept !== dark || await bg() !== light) { bad++; console.log('THEME', light, dark, kept) }
// 빈 계정은 0원 대신 안내가 나온다
const e = await open(390, 844, '', {}, 'parent'); await e.getByText('아직 등록한 자산이 없어요.').waitFor(); await e.screenshot({ path: 'empty.png', fullPage: true })
await b.close()
if (bad || errs.length) { console.log('화면 폭 문제', bad, errs); process.exit(1) }
console.log('화면 폭 320·390·768·1100·1280 통과')
