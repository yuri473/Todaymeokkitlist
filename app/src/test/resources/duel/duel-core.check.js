// node duel-core.check.js <duel-core.js> <duel-cases.json> : 화면용 채점이 서버(DuelRules)와 같은지 검사
'use strict';
const core = require(process.argv[2]);
const cases = require(process.argv[3]);
let failed = 0;
for (const c of cases.score) {
  const taps = c.taps.map(([t, n]) => ({ t, n }));
  const got = core.score(c.game, { signalMs: c.signalMs || 0, layout: [] }, taps);
  if (got !== c.expected) { failed++; console.log('FAIL score', c.name, 'expected', c.expected, 'got', got); }
}
for (const c of cases.format) {
  const got = core.format(c.unit, c.value, (k, v) => v.v);
  if (got !== c.text) { failed++; console.log('FAIL format', c.unit, c.value, 'expected', c.text, 'got', got); }
}
console.log(failed ? failed + ' failed' : 'ok ' + (cases.score.length + cases.format.length));
process.exit(failed ? 1 : 0);
