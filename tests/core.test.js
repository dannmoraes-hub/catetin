const test = require('node:test'), assert = require('node:assert'), fs = require('node:fs'), path = require('node:path');
const html = fs.readFileSync(path.join(__dirname, '../www/index.html'), 'utf8');
const window = {};
new Function('window', html.match(/<script id="core">([\s\S]*?)<\/script>/)[1])(window);
const C = window.Core;

test('tahun footer: satu tahun di 2026, rentang setelahnya', () => {
  assert.strictEqual(C.copyright(2026), '© 2026 Catetin');
  assert.strictEqual(C.copyright(2027), '© 2026–2027 Catetin');
  assert.strictEqual(C.copyright(2030), '© 2026–2030 Catetin');
});
test('rata-rata harian tidak menghitung pengeluaran bertanggal ke depan', () => {
  const tx = [['2026-12-05', 100000], ['2026-12-30', 900000]].map(([date, amount]) => ({ date, amount, type: 'out' }));
  assert.strictEqual(C.dailyAverage(tx, '2026-12-10'), 10000);
});
test('CSV memakai titik koma', () => {
  assert.match(C.toCSV([], []), /^"Tanggal";"Jenis";"Kategori";"Jumlah";"Catatan"$/);
});
test('cadangan bertanda catetin diterima, penanda lama ditolak', () => {
  const file = app => JSON.stringify({ app, v: 1, tx: [], cats: [], budgets: {} });
  assert.strictEqual(C.parseBackup(file('catetin')).app, 'catetin');
  assert.throws(() => C.parseBackup(file('sortir-keuangan')), /Catetin/);
});
