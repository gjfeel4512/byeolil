import assert from 'node:assert'
import { launch, errs, open, get, req, fillLogin, U } from './lib.mjs'
const b = await launch()
const phone = { hasTouch: true, isMobile: true, deviceScaleFactor: 2 }
const B = (p, n) => p.getByRole('button', { name: n, exact: true })
const pay = async (p, amount, shop) => { await B(p, '결제해 보기').click(); await p.getByLabel('금액').fill(String(amount)); await p.getByLabel('가게').fill(shop); await B(p, '결제').click() }
// 로그인 화면
const c = await b.newContext({ viewport: { width: 390, height: 844 }, ...phone }); const l = await c.newPage(); l.setDefaultTimeout(8000); await l.goto(U)
await l.getByLabel('아이디').fill('child'); await l.getByLabel('비밀번호').fill('wrong'); await B(l, '로그인').click(); await l.getByText('아이디나 비밀번호가 맞지 않습니다.').waitFor(); await l.screenshot({ path: 'login.png' })
await fillLogin(l, 'child'); await l.locator('.who', { hasText: '한서준님' }).waitFor(); assert.equal(await l.locator('.nav', { hasText: '안부' }).count(), 0)
await l.locator('.nav a', { hasText: '카드' }).click()
// 가족: 중지 → 거절 → 해제 → 승인 → 한도
const par = await open(390, 844, '#cards', phone, 'parent')
await B(par, '카드 사용 중지').click(); await par.getByText('사용 중지됨').waitFor()
await pay(l, 1000, '검사분식'); await l.getByText('결제가 거절됐어요: 사용 중지된 카드').waitFor(); await l.screenshot({ path: 'child.png', fullPage: true })
await B(par, '다시 사용하게 하기').click(); await par.getByText('사용 중', { exact: true }).waitFor()
await pay(l, 1000, '검사분식'); await l.getByText('1,000원을 결제했어요.').waitFor()
await B(par, '한도 바꾸기').click(); await par.getByLabel('한 달 한도').fill('60000'); await B(par, '저장').click(); await par.getByText(/한도 60,000원/).waitFor()
await pay(l, 50000, '검사게임'); await l.getByText('결제가 거절됐어요: 한 달 한도 초과').waitFor()
await par.getByText('거절: 한 달 한도 초과').first().waitFor(); await par.screenshot({ path: 'parent.png', fullPage: true })
assert.equal(await B(l, '카드 사용 중지').count(), 0); assert.equal(await B(l, '연결 끝내기').count(), 0)
await B(par, '한도 바꾸기').click(); await par.getByLabel('한 달 한도').fill('100000'); await B(par, '저장').click(); await par.getByText(/한도 100,000원/).waitFor()
await l.goto(U + '/#calendar'); await l.getByRole('button', { name: /^11월 26일.*6,500원/ }).click(); await l.getByRole('button', { name: /골목분식 −6,500원/ }).waitFor()
// 연인
const yu = await open(390, 844, '#cards', phone, 'yujin'), ja = await open(390, 844, '#cards', phone, 'jaemin')
await yu.getByText('신재민님에게 받을 돈').waitFor(); await ja.getByText('오유진님에게 줄 돈').waitFor(); assert.equal(await yu.getByText('중지', { exact: false }).count(), 0)
await yu.screenshot({ path: 'couple.png', fullPage: true })
// 연인 초대부터 해지까지 (user6, user8)
const u6 = await open(390, 844, '#cards', phone, 'user6'), u8 = await open(390, 844, '#cards', phone, 'user8')
await u6.getByLabel('연인의 아이디').fill('nobody'); await B(u6, '초대하기').click(); await u6.getByText(/초대할 수 없는 아이디/).waitFor()
await u6.getByLabel('연인의 아이디').fill('user8'); await B(u6, '초대하기').click(); await u6.getByText('user8님의 수락을').waitFor()
await u8.getByText('임지우님이 연인 카드에 초대했어요').waitFor(); await u8.screenshot({ path: 'invite.png', fullPage: true }); await B(u8, '동의하고 수락').click()
await u8.getByText('임지우님과 함께 쓰는 카드').waitFor(); await pay(u8, 3000, '검사카페'); await B(u8, '받았어요, 정산 끝내기').click(); await u8.getByText(/정산 끝/).first().waitFor()
await u6.getByText('정하은님과 함께 쓰는 카드').waitFor(); await B(u6, '연결 끝내기').click(); await B(u6, '끝낼게요').click(); await u6.getByLabel('연인의 아이디').waitFor()
assert.equal((await get('user8', '/customers/8/cards')).cards.length, 0)
await B(l, '로그아웃').click(); await B(l, '로그인').waitFor(); assert.equal((await c.request.get(U + '/api/customers/102/cards')).status(), 401)
await b.close(); assert.deepEqual(errs.filter(e => !e.includes('404')), []) // 404는 없는 아이디를 초대해 본 것
console.log('카드: 가족·연인, 로그인 통과')
