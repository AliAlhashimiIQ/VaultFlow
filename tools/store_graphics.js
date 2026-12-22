// Builds the store pictures in store/ from the screens that the tests draw.
//   ./gradlew :app:testDirectDebugUnitTest -Proborazzi.test.record=true && node tools/store_graphics.js
const { chromium } = require('playwright')
const fs = require('fs')
const path = require('path')
const root = path.join(__dirname, '..')
const data = (file, type) => `data:${type};base64,${fs.readFileSync(path.join(root, file)).toString('base64')}`
const font = data('app/src/main/res/font/kufam_semibold.ttf', 'font/ttf')
const screen = name => data(`app/build/screens/${name}.png`, 'image/png')

const glazes = { lapis: ['#1F4390', '#2C509B'], turquoise: ['#0E645F', '#1B716B'], pomegranate: ['#7D1D38', '#8A2C46'], palm: ['#1F5B3F', '#2D684D'], bitumen: ['#26272C', '#34353B'] }
const shots = [
  ['today', 'lapis', 'Know what you can spend today', 'اعرف كم تقدر تصرف اليوم'],
  ['add', 'palm', 'Log it in a few taps', 'سجّل المصروف بكم ضغطة'],
  ['goals', 'turquoise', 'Build your savings brick by brick', 'ابنِ توفيرك طابوقة طابوقة'],
  ['debts', 'pomegranate', 'Remember who owes whom', 'لا تنسى منو يطلبك ومنو تطلبه'],
  ['reports', 'lapis', 'See where the money went', 'شوف وين راحت الفلوس'],
  ['bills', 'bitumen', 'Bills that log themselves', 'فواتير تتسجل وحدها']
]

/** Running-bond courses across the whole width, as in the app. */
function wall(width, top, courses, color, brick = 124, height = 46, gap = 10) {
  let out = ''
  for (let row = 0; row < courses; row++) for (let x = row % 2 ? -(brick + gap) / 2 : 0; x < width; x += brick + gap)
    out += `<rect x="${x}" y="${top + row * (height + gap)}" width="${brick}" height="${height}" rx="7" fill="${color}"/>`
  return `<svg width="${width}" height="${top + courses * (height + gap)}" style="position:absolute;left:0;top:0">${out}</svg>`
}
const page = (body, rtl, field) => `<!doctype html><meta charset="utf-8"><html dir="${rtl ? 'rtl' : 'ltr'}"><style>
@font-face{font-family:Kufam;src:url(${font})}
*{box-sizing:border-box;margin:0}body{font-family:Kufam;background:${field};color:#fff;overflow:hidden;position:relative;height:100vh}
h1{font-weight:600;letter-spacing:${rtl ? 0 : '-.01em'};text-wrap:balance}
.phone{position:absolute;background:#0B0F1C;box-shadow:0 0 0 2px rgba(255,255,255,.16)}.phone img{display:block;width:100%}
</style><body>${body}`

;(async () => {
  const browser = await chromium.launch()
  const take = async (html, width, height, file) => {
    const p = await browser.newPage({ viewport: { width, height } })
    await p.setContent(html)
    await p.evaluate(() => document.fonts.ready)
    await p.screenshot({ path: path.join(root, 'store', file) })
    await p.close()
  }
  fs.mkdirSync(path.join(root, 'store/screens'), { recursive: true })
  const jobs = []
  for (const lang of ['en', 'ar']) {
    const rtl = lang === 'ar'
    shots.forEach(([name, glaze, en, ar], i) => {
      const [field, brick] = glazes[glaze]
      jobs.push(take(page(`${wall(1080, 1080, 15, brick)}
        <h1 style="position:absolute;top:0;height:372px;inset-inline:80px;display:flex;align-items:center;font-size:${rtl ? 88 : 82}px;line-height:1.2">${rtl ? ar : en}</h1>
        <div class="phone" style="left:192px;top:372px;width:696px;padding:12px;border-radius:64px"><img style="border-radius:52px" src="${screen(`${lang}-${name}`)}"></div>`, rtl, field), 1080, 1920, `screens/${lang}-${i + 1}-${name}.png`))
    })
    const [field] = glazes.lapis
    const side = rtl ? 'left' : 'right'
    const colors = 'tttottottttttoty'
    let bricks = ''
    for (let i = 0; i < 24; i++) {
      const row = Math.floor(i / 8), x = (i % 8) * 64 + (row % 2 ? 32 : 0), fill = { t: '#6CC7BF', o: '#E78A5C', y: '#EFAE3A' }[colors[i]] || '#4560A0'
      bricks += fill === '#E78A5C'
        ? `<path d="M${x},${row * 31}h${32}l9,9l17,4v12h-58z" fill="${fill}"/>`
        : `<rect x="${x}" y="${row * 31}" width="58" height="25" rx="4" fill="${fill}"/>`
    }
    jobs.push(take(page(`
      <div style="position:absolute;inset-inline-start:56px;top:0;bottom:0;width:560px;display:flex;flex-direction:column;justify-content:center;gap:36px">
        <h1 style="font-size:${rtl ? 60 : 56}px;line-height:1.18">${rtl ? shots[0][3] : shots[0][2]}</h1>
        <svg width="544" height="90" style="${rtl ? 'transform:scaleX(-1)' : ''}">${bricks}</svg></div>
      <div class="phone" style="${side}:64px;top:52px;width:300px;padding:6px;border-radius:32px"><img style="border-radius:26px" src="${screen(`${lang}-today`)}"></div>`, rtl, field), 1024, 500, `feature-${lang}.png`))
  }
  await Promise.all(jobs)
  await browser.close()
})()
