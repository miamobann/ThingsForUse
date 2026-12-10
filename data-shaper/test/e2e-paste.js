// 붙여넣기로 열기 확인: 탭 구분 표, 따옴표 속 줄바꿈, 앞자리 0, 날짜, 열린 파일 교체 확인창, 표 아닌 글자 무시, 새로고침 복원
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const HTML = 'file://' + path.join(__dirname, '../data-shaper.html');
const SAMPLE = path.join(__dirname, 'samples');
const SHOTS = path.join(__dirname, 'shots');
const file = (p) => ({ name: path.basename(p), mimeType: 'application/octet-stream', buffer: fs.readFileSync(p) });
const assert = (ok, msg) => { if (!ok) { console.error('실패:', msg); process.exitCode = 1; } else console.log('통과:', msg); };

// 엑셀에서 복사한 것과 같은 모양 (CRLF, 끝 줄바꿈, 줄바꿈 든 칸은 따옴표)
const TSV = [
  '7월 매출 보고\t\t\t',
  '사번\t이름\t입사일\t매출',
  '001234\t김가짜\t2026-03-02\t1,234,000',
  '000777\t"이\r\n가짜"\t2026. 7. 1.\t52000',
  '010101\t박가짜\t2025-12-31\t',
].join('\r\n') + '\r\n';

async function paste(page, text) {
  await page.evaluate((t) => {
    const dt = new DataTransfer(); dt.setData('text/plain', t);
    document.dispatchEvent(new ClipboardEvent('paste', { clipboardData: dt, bubbles: true, cancelable: true }));
  }, text);
  await page.waitForTimeout(400);
}

(async () => {
  fs.mkdirSync(SHOTS, { recursive: true });
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const page = await ctx.newPage();
  const errors = [], net = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('request', (r) => { if (!/^(file|blob|data):/.test(r.url())) net.push(r.url()); });
  await page.goto(HTML);
  await page.screenshot({ path: `${SHOTS}/paste-0-start.png` });

  // 표가 아닌 글자는 무시
  await paste(page, '그냥 글자');
  assert(await page.evaluate(() => !S.wb), '표 아닌 글자는 안 열림');

  await paste(page, TSV);
  await page.waitForSelector('table.grid');
  const st = await page.evaluate(() => ({
    name: S.fileName, sheet: S.sheet, hdr: cur().read.headerStart, cols: S.out.cols,
    rows: S.out.rows.map((r) => r.map((v) => (v instanceof Date ? 'D:' + str(v) : typeof v + ':' + str(v)))),
  }));
  console.log(JSON.stringify(st));
  assert(/^붙여넣기_\d{4}-\d{4}\.tsv$/.test(st.name) && st.sheet === '붙여넣기', '파일 이름·시트 이름');
  assert(st.hdr === 1, '제목 줄 건너뛰고 2번째 줄을 머리글로');
  assert(st.cols.join('|') === '사번|이름|입사일|매출', '머리글');
  assert(st.rows[0][0] === 'string:001234', '앞자리 0 유지');
  assert(st.rows[0][3] === 'number:1234000', '쉼표 숫자 → 숫자');
  assert(st.rows[1][1] === 'string:이\r\n가짜' || st.rows[1][1] === 'string:이\n가짜', '따옴표 속 줄바꿈 한 칸으로');
  assert(st.rows[1][2] === 'D:2026-07-01', '2026. 7. 1. → 날짜');
  assert(st.rows.length === 3, '데이터 3줄');
  await page.screenshot({ path: `${SHOTS}/paste-1-opened.png` });

  // 새로고침해도 붙여넣은 표 그대로
  await page.reload(); await page.waitForSelector('table.grid'); await page.waitForTimeout(300);
  assert(await page.evaluate(() => S.sheet === '붙여넣기' && S.out.rows.length === 3 && S.out.rows[0][0] === '001234'), '새로고침 복원');

  // 입력칸 안에서 붙여넣기는 그대로 입력칸으로
  await page.click('#ruleName');
  await paste(page, 'a\tb\nc\td');
  assert(await page.evaluate(() => S.out.rows.length === 3), '입력칸 붙여넣기는 표로 안 엶');
  await page.evaluate(() => document.activeElement.blur());

  // 열린 상태: 확인창 취소 → 유지, 확인 → 교체
  page.once('dialog', (d) => d.dismiss());
  await paste(page, '가\t나\n1\t2\n');
  assert(await page.evaluate(() => S.out.cols[0] === '사번'), '확인창 취소하면 그대로');
  let msg = '';
  page.once('dialog', (d) => { msg = d.message(); d.accept(); });
  await paste(page, '가\t나\n1\t2\n3\t4\n');
  assert(await page.evaluate(() => S.out.cols.join('|') === '가|나' && S.out.rows.length === 2), '확인하면 새 표로 교체');
  console.log('확인창:', msg.replace(/\n/g, ' / '));

  // 파일 열기도 여전히 됨
  await page.evaluate(() => closeFile());
  await page.setInputFiles('#fileIn', file(`${SAMPLE}/가짜_직원_utf8.csv`));
  await page.waitForSelector('table.grid');
  assert(await page.evaluate(() => S.sheet === 'CSV' && S.out.rows.length > 0), 'CSV 파일 열기 그대로');

  assert(errors.length === 0, '페이지 오류 없음 ' + errors.join(' / '));
  assert(net.length === 0, '외부 요청 0건 ' + net.join(' '));
  await browser.close();
})();
