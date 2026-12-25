const test = require('node:test'), assert = require('node:assert'), fs = require('node:fs'), path = require('node:path');
const html = fs.readFileSync(path.join(__dirname, '../www/index.html'), 'utf8');
const window = {};
new Function('window', html.match(/<script id="core">([\s\S]*?)<\/script>/)[1])(window);
const plan = window.Core.planReminders;
const SEMUA = [0,1,2,3,4,5,6], jam = (hour, minute = 0, days = SEMUA) => ({ hour, minute, days });
const pagi = new Date(2026, 11, 25, 8, 0), malam = new Date(2026, 11, 25, 21, 0);

test('30 jadwal ke depan pada jam dan menit pilihan', () => {
  const r = plan(pagi, jam(20, 45), false);
  assert.strictEqual(r.length, 30);
  assert.deepStrictEqual([r[0].at.getDate(), r[0].at.getHours(), r[0].at.getMinutes()], [25, 20, 45]);
  assert.deepStrictEqual([r[29].at.getMonth(), r[29].at.getDate()], [0, 23]);
});
test('hanya pada hari yang dipilih', () => {
  const r = plan(pagi, jam(20, 0, [1, 3]), false);
  assert.strictEqual(r.length, 30);
  assert.ok(r.every(n => [1, 3].includes(n.at.getDay())));
  assert.strictEqual(r[0].at.getDate(), 28);
});
test('tanpa hari terpilih tidak ada jadwal', () => {
  assert.strictEqual(plan(pagi, jam(20, 0, []), false).length, 0);
});
test('hari ini dilewati bila sudah mencatat', () => {
  assert.strictEqual(plan(pagi, jam(20), true)[0].at.getDate(), 26);
});
test('jam yang sudah lewat tidak dijadwalkan, menit ikut dihitung', () => {
  assert.strictEqual(plan(malam, jam(20), false)[0].at.getDate(), 26);
  assert.strictEqual(plan(malam, jam(21, 1), false)[0].at.getDate(), 25);
});
test('id unik dan berada di rentang yang dibatalkan', () => {
  const ids = plan(pagi, jam(20), false).map(n => n.id);
  assert.strictEqual(new Set(ids).size, 30);
  assert.ok(ids.every(i => i >= 100 && i < 130));
});
test('kalimat bervariasi dan tetap sama untuk tanggal yang sama', () => {
  const a = plan(pagi, jam(20), false), b = plan(pagi, jam(20), true);
  a.slice(0, 7).reduce((prev, n) => { assert.notStrictEqual(n.body, prev); return n.body; }, '');
  assert.strictEqual(a[1].body, b[0].body);
});
test('pengingat terakhir memberi tahu bahwa jadwal akan berhenti', () => {
  assert.match(plan(pagi, jam(20), false)[29].body, /Buka aplikasi/);
});
