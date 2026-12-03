// 미리보기 칸 수정 확인: 결과·원본 탭 편집, 단계 재계산, 되돌리기, 새로고침 복원
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const HTML = 'file://' + path.join(__dirname, '../data-shaper.html');
const SAMPLE = path.join(__dirname, 'samples');
const SHOTS = path.join(__dirname, 'shots');
const file = (p) => ({ name: path.basename(p), mimeType: 'application/octet-stream', buffer: fs.readFileSync(p) });

(async () => {
  fs.mkdirSync(SHOTS, { recursive: true });
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const page = await ctx.newPage();
  const errors = [], net = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('request', (r) => { if (!/^(file|blob|data):/.test(r.url())) net.push(r.url()); });
  await page.goto(HTML);
  await page.setInputFiles('#fileIn', file(`${SAMPLE}/가짜_매출_직원.xlsx`));
  await page.waitForSelector('table.grid');
  await page.selectOption('#sheetSel', '직원');
  await page.waitForTimeout(200);
  const cell = (r, c) => `table.grid tbody tr:nth-child(${r}) td:nth-child(${c + 1})`;
  const out = () => page.evaluate(() => ({ cols: S.out.cols, rows: S.out.rows.slice(0, 3).map((r) => r.map(str)) }));
  const toastText = () => page.evaluate(() => ($('toast').hidden ? '' : $('toast').textContent));
  console.log('처음', JSON.stringify(await out()));

  // 결과 탭: 더블클릭 → 입력 → Enter
  await page.dblclick(cell(1, 2));
  await page.keyboard.press('Control+a');
  await page.keyboard.type('홍길동수정');
  await page.keyboard.press('Enter');
  await page.waitForTimeout(100);
  console.log('결과 수정 후', JSON.stringify((await out()).rows[0]), '표시', await page.$$eval('td.ed', (x) => x.length), await page.textContent('#edits'));

  // 숫자 칸: F2로 편집 → 쉼표 숫자 입력
  const numCol = 5; // 기본급
  await page.click(cell(2, numCol + 1));
  await page.keyboard.press('F2');
  await page.keyboard.press('Control+a');
  await page.keyboard.type('1,234,567');
  await page.keyboard.press('Enter');
  await page.waitForTimeout(100);
  console.log('숫자 수정', await page.evaluate((j) => [typeof S.out.rows[1][j], S.out.rows[1][j]], numCol));

  // Esc 취소
  await page.dblclick(cell(3, 2));
  await page.keyboard.type('취소될값');
  await page.keyboard.press('Escape');
  console.log('Esc 후', (await out()).rows[2][1], '편집 중', await page.$$eval('td.editing', (x) => x.length));

  // 원본 탭에 반영됐는지
  await page.click('.tab[data-view="raw"]');
  await page.waitForTimeout(100);
  console.log('원본 고친 칸', await page.$$eval('td.ed', (x) => x.map((t) => t.textContent)));
  await page.screenshot({ path: `${SHOTS}/9-edit-raw.png` });
  // 원본 탭에서 직접 수정
  const r0 = await page.evaluate(() => S.base.hs + S.base.hn + 2); // 세 번째 데이터 줄
  await page.dblclick(cell(r0 + 1, 2));
  await page.keyboard.press('Control+a');
  await page.keyboard.type('원본에서수정');
  await page.keyboard.press('Enter');
  await page.waitForTimeout(100);
  await page.click('.tab[data-view="result"]');
  console.log('원본 탭 수정 → 결과', (await out()).rows[2][1]);

  // 정렬 단계 추가해도 수정 유지, 집계 결과 칸은 막힘
  const nameCol = await page.evaluate(() => S.out.cols[1]);
  await page.evaluate((c) => { cur().steps.push({ id: 's1', type: 'sort', keys: [{ col: c, dir: 'desc' }] }); refresh(true); }, nameCol);
  console.log('정렬 후 고친 칸 수', await page.$$eval('td.ed', (x) => x.length), JSON.stringify(await page.evaluate(() => S.out.rows.filter((r) => r.o != null).map((r) => str(r[1])).filter((s) => s.includes('수정')))));
  const deptCol = await page.evaluate(() => S.out.cols[2]);
  await page.evaluate((c) => { cur().steps.push({ id: 's2', type: 'group', by: [c], aggs: [{ col: '', fn: 'rows', name: '' }] }); refresh(true); }, deptCol);
  console.log('집계 단계', JSON.stringify(await page.evaluate(() => ({ cols: S.out.cols, info: S.stepInfo.at(-1) }))));
  await page.dblclick(cell(1, 1));
  await page.waitForTimeout(100);
  console.log('집계 칸 더블클릭', await toastText(), '편집 중', await page.$$eval('td.editing', (x) => x.length));
  await page.screenshot({ path: `${SHOTS}/9-edit-group.png` });
  await page.evaluate(() => { cur().steps = []; refresh(true); });

  // 새로고침 복원
  await page.waitForTimeout(700);
  await page.reload();
  await page.waitForSelector('table.grid');
  await page.waitForTimeout(300);
  console.log('새로고침 후 고친 칸', await page.evaluate(() => cur().edits.size), JSON.stringify((await out()).rows.map((r) => r[1])));

  // 되돌리기·모두 원래대로
  await page.click('#btnResetEdits');
  console.log('모두 원래대로', await page.evaluate(() => cur().edits.size), (await out()).rows[0][1]);
  await page.keyboard.press('Control+z');
  console.log('Ctrl+Z', await page.evaluate(() => cur().edits.size));
  // 원래 값으로 다시 입력하면 수정 기록 삭제
  const orig = await page.evaluate(() => str(cur().grid[S.out.rows[0].o][S.base.src[1]]));
  await page.dblclick(cell(1, 2));
  await page.keyboard.press('Control+a');
  await page.keyboard.type(orig);
  await page.keyboard.press('Enter');
  console.log('원래 값 입력', orig, '남은 수정', await page.evaluate(() => cur().edits.size));
  await page.screenshot({ path: `${SHOTS}/9-edit-result.png` });

  console.log('오류', errors, '외부 요청', net);
  await browser.close();
})();
