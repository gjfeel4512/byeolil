import { launch, errs, open } from './lib.mjs'
const b = await launch()
let bad = 0
await Promise.all([[320, 640], [390, 844], [768, 1024], [1280, 800]].map(async ([w, h]) => {
  for (const v of ['home', 'calendar', 'assets', 'spend', 'care', 'cards', 'admin']) {
    const p = await open(w, h, '#' + v, w === 768 ? { colorScheme: 'dark' } : {}, v === 'admin' ? 'admin' : v === 'cards' ? 'yujin' : 'user1'); await p.locator('main .card').nth(1).waitFor()
    const o = await p.evaluate(() => document.documentElement.scrollWidth - innerWidth); if (o > 0) { bad++; console.log('OVERFLOW', w, v, o) }
    if (w >= 768 && (v === 'home' || v === 'calendar' || v === 'cards')) await p.screenshot({ path: `w${w}-${v}.png`, fullPage: true })
    if (v === 'home') { await p.locator('.fab').click(); await p.locator('dialog input').waitFor(); const r = await p.locator('dialog').boundingBox(); if (r.x < 0 || r.x + r.width > w || r.height > h) { bad++; console.log('CHAT', w, r) } if (w === 1280) await p.screenshot({ path: 'w1280-chat.png' }) }
    await p.context().close()
  }
}))
await b.close()
if (bad || errs.length) { console.log('화면 폭 문제', bad, errs); process.exit(1) }
console.log('화면 폭 320·390·768·1280 통과')
