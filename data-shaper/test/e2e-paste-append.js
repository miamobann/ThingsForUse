// 붙여넣기 더하기 확인: 토글, 머리글 이름 맞춤(순서 다름·새 열), 머리글 없이 열 순서, 되돌리기, 새로고침 복원, xlsx 시트에 더하기
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const HTML = 'file://' + path.join(__dirname, '../data-shaper.html');
const SAMPLE = path.join(__dirname, 'samples');
const SHOTS = path.join(__dirname, 'shots');
const file = (p) => ({ name: path.basename(p), mimeType: 'application/octet-stream', buffer: fs.readFileSync(p) });
const assert = (ok, msg) => { if (!ok) { console.error('실패:', msg); process.exitCode = 1; } else console.log('통과:', msg); };

async function paste(page, text) {
  await page.evaluate((t) => {
    const dt = new DataTransfer(); dt.setData('text/plain', t);
    document.dispatchEvent(new ClipboardEvent('paste', { clipboardData: dt, bubbles: true, cancelable: true }));
  }, text);
  await page.waitForTimeout(400);
}
const out = (page) => page.evaluate(() => ({ cols: S.out.cols, rows: S.out.rows.map((r) => r.map(str)) }));

(async () => {
  fs.mkdirSync(SHOTS, { recursive: true });
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const page = await ctx.newPage();
  const errors = [], net = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('request', (r) => { if (!/^(file|blob|data):/.test(r.url())) net.push(r.url()); });
  await page.goto(HTML);

  await paste(page, '보고서\t\t\n사번\t이름\t매출\n001\t김가짜\t100\n002\t이가짜\t200\n');
  await page.waitForSelector('table.grid');
  assert(await page.isVisible('#pasteAppend') && !(await page.isChecked('#pasteAppend')), '토글 보임, 기본 꺼짐');
  await page.check('#pasteAppend');
  await page.evaluate(() => document.activeElement.blur());

  // 이름 전부 기존 열(순서 다름) → 아래로
  await paste(page, '이름\t사번\n박가짜\t003\n');
  let o = await out(page);
  assert(o.cols.join('|') === '사번|이름|매출' && o.rows[2].join('|') === '003|박가짜|', '이름 전부 같으면 아래로, 순서 달라도 제자리');

  // 같은 이름 열(사번) + 새 이름(부서, 비고) → 옆으로, 사번 값으로 줄 맞춤 (순서 섞음, 없는 사번 하나)
  await paste(page, '부서\t사번\t비고\n영업\t003\t신규\n총무\t001\t\n개발\t999\t없음\n');
  o = await out(page);
  console.log(JSON.stringify(o), await page.evaluate(() => $('toast').textContent));
  assert(o.cols.join('|') === '사번|이름|매출|부서|비고', '새 이름 열만 오른쪽에');
  assert(o.rows[0].join('|') === '001|김가짜|100|총무|' && o.rows[2].join('|') === '003|박가짜||영업|신규' && o.rows[1][3] === '', '사번으로 줄 맞춤, 없는 줄은 빈 칸');
  assert(o.rows.length === 3, '줄 수 그대로');

  // 같은 이름 열 없음 → 줄 순서대로 옆으로
  await paste(page, '점수\n10\n20\n30\n40\n');
  o = await out(page);
  assert(o.cols[5] === '점수' && o.rows.map((r) => r[5]).join('|') === '10|20|30', '공통 열 없으면 줄 순서대로, 남는 줄 버림');
  console.log('토스트:', await page.evaluate(() => $('toast').textContent));

  // 아래로 하나 더 (새로고침 확인용)
  await paste(page, '사번\t이름\t매출\n004\t최가짜\t400\n005\t정가짜\t500\n');
  o = await out(page);
  assert(o.rows.length === 5 && o.rows[4].join('|') === '005|정가짜|500|||', '아래로 두 줄');

  // 더한 줄 칸 수정 후 새로고침 → 그대로
  await page.evaluate(() => { const sh = cur(); setEdit(sh, `${S.out.rows[4].o},1`, '정진짜'); refresh(false); });
  await page.waitForTimeout(600);
  await page.reload(); await page.waitForSelector('table.grid'); await page.waitForTimeout(400);
  o = await out(page);
  assert(o.rows.length === 5 && o.cols.length === 6 && o.rows[2][4] === '신규' && o.rows[4][1] === '정진짜', '새로고침 뒤 더한 줄·새 열·수정 유지');
  assert(await page.isChecked('#pasteAppend'), '토글 상태 유지');

  // 되돌리기는 새로고침 전 기록이라 새로 더한 뒤 확인
  await paste(page, '사번\t이름\t매출\t부서\t비고\n006\t한가짜\t600\t인사\t-\n');
  assert((await out(page)).rows.length === 6, '한 줄 더함');
  await page.keyboard.press('Control+z'); await page.waitForTimeout(300);
  o = await out(page);
  assert(o.rows.length === 5 && o.cols.length === 6, 'Ctrl+Z로 방금 더한 줄만 빠짐');
  await page.screenshot({ path: `${SHOTS}/paste-append.png` });

  // 토글 끄면 기존처럼 확인창 후 새로 열기
  await page.uncheck('#pasteAppend');
  await page.evaluate(() => document.activeElement.blur());
  page.once('dialog', (d) => d.accept());
  await paste(page, '가\t나\n1\t2\n');
  assert((await out(page)).cols.join('|') === '가|나', '토글 끄면 새로 열기');

  // xlsx 시트에 더하기 (머리글 2줄 시트)
  await page.evaluate(() => closeFile());
  await page.setInputFiles('#fileIn', file(`${SAMPLE}/가짜_매출_직원.xlsx`));
  await page.waitForSelector('table.grid');
  await page.check('#pasteAppend'); await page.evaluate(() => document.activeElement.blur());
  const b = await out(page);
  // 머리글 순서를 뒤집어 붙여도 제자리로 (값은 첫 줄 복사, 앞 두 칸만 바꿈)
  const rev = b.cols.map((_, i) => b.cols.length - 1 - i);
  const vals = b.rows[0].slice(); vals[0] = '추가부서'; vals[1] = '추가담당';
  await paste(page, rev.map((i) => b.cols[i]).join('\t') + '\n' + rev.map((i) => vals[i]).join('\t') + '\n');
  o = await out(page);
  console.log('xlsx 머리글', b.cols.slice(0, 3), '줄', b.rows.length, '→', o.rows.length);
  assert(o.rows.length === b.rows.length + 1 && o.rows.some((r) => r[0] === '추가부서' && r[1] === '추가담당' && r[2] === b.rows[0][2]) && o.cols.length === b.cols.length, 'xlsx 시트에 이름으로 더함');

  assert(errors.length === 0, '페이지 오류 없음 ' + errors.join(' / '));
  assert(net.length === 0, '외부 요청 0건 ' + net.join(' '));
  await browser.close();
})();
