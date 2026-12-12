import unittest, random,json
from pathlib import Path
from collections import Counter
from recommend import Catalog,Config
from flow import run_flow,retry_vote
from decision import tally,decide
C=Catalog();F={k:r['family_id'] for k,r in C.menus.items()};R=Path(__file__).parent/'results'
def ps(n):return json.loads((R/f'{n}_input.json').read_text())['people']
class Flow(unittest.TestCase):
 def test_success_no_recommend(self):self.assertEqual(run_flow(C,ps('family_split'),{'a':'RETRY'})['stage'],'INITIAL_DECIDED')
 def test_missing_retry(self):self.assertEqual(run_flow(C,ps('light_desire'))['stage'],'RETRY_VOTE')
 def test_no_vote(self):self.assertEqual(run_flow(C,ps('light_desire'),{})['stage'],'ENDED')
 def test_tied_retry(self):self.assertEqual(retry_vote(ps('light_desire'),{'a':'RETRY','b':'END'}),'RETRY')
 def test_end_majority(self):self.assertEqual(retry_vote(ps('light_desire'),{'a':'END'}),'END')
 def test_failure_no_candidates(self):self.assertEqual(run_flow(C,ps('no_proposals'),{'a':'RETRY'},room_key='test-room')['stage'],'NO_CANDIDATES')
 def test_medical(self):self.assertEqual(run_flow(C,ps('allergy_independent'),{'a':'RETRY'},room_key='test-room')['stage'],'MEDICAL_CONFIRMATION_REQUIRED')
 def test_accept(self):
  p=ps('light_desire');cfg=Config(family_search_exception=True,tie_seed='room-1');v={'a':'RETRY'};r=run_flow(C,p,v,config=cfg);self.assertEqual(r['stage'],'ACCEPTANCE');a=r['candidates'];self.assertGreaterEqual(len(a),3)
  for votes,status in [({'a':a[:3],'b':a[:3]},'UNANIMOUS'),({'a':a[:1]},'PARTIAL'),({'a':[],'b':[]},'FAILED')]:
   z=run_flow(C,p,v,votes,config=cfg)['acceptance'];self.assertEqual(z['status'],status);self.assertEqual(z['N'],2);self.assertLessEqual(len(z['selected']),2)
  with self.assertRaises(ValueError):run_flow(C,p,v,{'a':['forged']},config=cfg)
 def test_full_catalog_random(self):
  rng=random.Random(17);seen=set();menus=sorted(F)
  for _ in range(1000):
   p=[{'id':i,'proposals':rng.sample(menus,rng.randrange(4)),'dislikes':[],'vetoes':[]} for i in range(rng.randint(2,12))];orig=set(m for x in p for m in x['proposals']);seen|=orig
   for x in p:
    for m in sorted(orig-set(x['proposals'])):
     a=rng.randrange(5)
     if a==1:x['dislikes'].append(m)
     if a==2:x['vetoes'].append(m)
   t=tally(p,F);d=decide(t,rng);self.assertEqual(t,tally(list(reversed(p)),F));self.assertTrue(all(0<=f['net']<=f['support']<=len(p) for f in t['families'].values()))
   if d['menu']:self.assertTrue(t['menus'][d['menu']]['eligible']);self.assertIn(d['family'],t['top_families'])
   else:self.assertFalse(any(m['eligible'] for m in t['menus'].values()))
  self.assertEqual(seen,set(menus))
if __name__=='__main__':unittest.main()
