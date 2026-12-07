const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const { readFileSync } = require('node:fs');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { chromium, webkit } = require('playwright');

const prototype = path.join(__dirname, 'prototype.html');
const engines = [
  ['chromium', chromium, process.env.CHROMIUM_EXECUTABLE],
  ['webkit', webkit, process.env.WEBKIT_EXECUTABLE],
];
const fieldSelectors = ['#query', '#subject', '#sort', '#newTitle', '#newSubject', '#newDate', '#newTime', '#newRoom'];

function luminance(color) {
  const match = /^rgb\((\d+),\s*(\d+),\s*(\d+)\)$/.exec(color);
  assert.ok(match, 'expected opaque RGB: ' + color);
  const [r, g, b] = match.slice(1).map(value => {
    const c = Number(value) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return r * 0.2126 + g * 0.7152 + b * 0.0722;
}

function contrast(a, b) {
  const l1 = luminance(a);
  const l2 = luminance(b);
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
}

(async () => {
  const results = [];
  let failed = false;
  for (const [name, engine, executablePath] of engines) {
    if (process.env.DESIGN_BROWSER && process.env.DESIGN_BROWSER !== name) continue;
    const browser = await engine.launch(executablePath ? { executablePath } : {});
    try {
      for (const theme of ['light', 'dark']) {
        for (const width of [320, 390]) {
          const page = await browser.newPage({ viewport: { width, height: 710 }, colorScheme: theme });
          page.setDefaultTimeout(5000);
          await page.goto(pathToFileURL(prototype).href);
          const initial = await page.evaluate(() => document.documentElement.dataset.theme || 'light');
          if (initial !== theme) await page.locator('#theme').click();
          assert.equal(await page.evaluate(() => document.documentElement.dataset.theme || 'light'), theme);
          await page.locator('#searchBtn').click();
          await page.locator('#filterBtn').click();
          const fields = [];
          for (const selector of fieldSelectors) {
            if (selector === '#newTitle') await page.locator('#addBtn').click();
            const colors = await page.locator(selector).evaluate(node => {
              const field = getComputedStyle(node);
              const surface = getComputedStyle(node.closest('dialog') || document.querySelector('.shell'));
              return [field.borderTopColor, field.backgroundColor, surface.backgroundColor];
            });
            const min = Math.min(contrast(colors[0], colors[1]), contrast(colors[0], colors[2]));
            if (min < 3) failed = true;
            fields.push({ field: selector, contrast: Number(min.toFixed(2)) });
          }
          await page.close();
          results.push({ browser: name, version: browser.version(), theme, width, fields });
        }
      }
    } finally {
      await browser.close();
    }
  }
  assert.ok(results.length > 0, 'choose chromium or webkit');
  console.log(JSON.stringify({
    sha256: createHash('sha256').update(readFileSync(prototype)).digest('hex'),
    minimumRequired: 3,
    results,
  }, null, 2));
  if (failed) process.exitCode = 1;
})().catch(error => { console.error(error); process.exitCode = 1; });
