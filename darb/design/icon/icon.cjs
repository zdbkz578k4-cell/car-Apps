// node icon.cjs <folder> : icon.html's layers as pictures, 2160 px a side, what isn't drawn left clear (called by icon.py)
const {chromium} = require('playwright'), path = require('path');
(async () => {
  const b = await chromium.launch(), p = await b.newPage({viewport: {width: 1080, height: 1080}, deviceScaleFactor: 2});
  for (const layer of ['back', 'front', '']) {
    await p.goto('file://' + path.join(__dirname, 'icon.html') + (layer && '?layer=' + layer));
    await p.evaluate(() => document.fonts.ready); await p.waitForTimeout(200);
    await p.screenshot({path: path.join(process.argv[2], (layer || 'whole') + '.png'), omitBackground: true});
  }
  await b.close();
})();
