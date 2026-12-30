// node shot.cjs <page.html> <out.png> [scale] : one look as a picture of a 1280x720 car screen
const {chromium} = require('playwright'), path = require('path');
(async () => {
  const [, , page, out, scale] = process.argv, b = await chromium.launch();
  const p = await b.newPage({viewport: {width: 1280, height: 720}, deviceScaleFactor: +(scale || 2)});
  p.on('pageerror', e => { console.log('page error', e.message); process.exitCode = 1; });
  const [file, query] = page.split('?'); await p.goto('file://' + path.resolve(file) + (query ? '?' + query : '')); await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(500);
  const cut = await p.evaluate(() => [...document.querySelectorAll('.t1')].filter(e => e.scrollWidth > e.clientWidth + 1).map(e => e.textContent));
  if (cut.length) console.log('text cut:', cut);
  await p.screenshot({path: out}); await b.close();
})();
