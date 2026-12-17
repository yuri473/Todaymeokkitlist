const L = require('./lib');
(async () => {
  const b = await L.launch(); const p = await L.player(b, 'x');
  await p.page.goto(L.BASE + '/duels'); const before = await p.page.textContent('.ac-logo small');
  await Promise.all([p.page.waitForNavigation(), p.page.click('.lang-link')]);
  const after = await p.page.textContent('.ac-logo small');
  await Promise.all([p.page.waitForNavigation(), p.page.click('.lang-link')]);
  const back = await p.page.textContent('.ac-logo small');
  console.log(JSON.stringify({ before, after, back, url: p.page.url() }), L.errors); await b.close();
})();
