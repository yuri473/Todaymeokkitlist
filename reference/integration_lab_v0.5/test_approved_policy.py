import csv,json,unittest
from pathlib import Path
from recommend import Catalog,approved_config,recommend,collect
from flow import run_flow
C=Catalog();R=Path(__file__).parent/'results'
def ps(n):return json.loads((R/f'{n}_input.json').read_text())['people']
def key(n):return next(k for k,r in C.menus.items() if r['name_ko']==n)
class ApprovedPolicy(unittest.TestCase):
 def test_exact_audit(self):
  with (R/'absence_change_audit.tsv').open(encoding='utf-8') as f: rows=list(csv.DictReader(f,delimiter='\t'))
  self.assertEqual(len(rows),186);self.assertEqual(len({(r['menu_key'],r['tag_id']) for r in rows}),186)
  for r in rows:self.assertEqual((r['before'],r['after'],C.state(r['menu_key'],r['tag_id'])),('UNKNOWN','TYPICAL_ABSENT','TYPICAL_ABSENT'))
 def test_absence_not_safety(self):
  self.assertFalse(C.absent(key('닭볶음탕'),'eating_effort'));self.assertFalse(C.absent(key('갈비탕'),'eating_effort'));self.assertFalse(C.absent(key('삼계탕'),'eating_effort'))
  self.assertEqual(sum(C.absent(m,'crustacean') for m in C.menus),0)
 def test_absence_groups(self):
  for n,t in [('odor_only','odor_transfer'),('cook_only','self_cooking'),('creamy_only','creamy')]:
   r=recommend(C,ps(n),approved_config(n));g=next(g for g in r['groups'] if g['tag']==t and g['kind']=='d');self.assertTrue(all(C.absent(m['menu_key'],t) for m in g['menus']))
 def test_eating_effort(self):
  m=key('간장게장');o=key('물냉면');p=[dict(id='a',proposals=[m],vetoes=[o]),dict(id='b',proposals=[o],vetoes=[m],answers={m:['eating_effort_negative']})];r=recommend(C,p,approved_config('effort-room'));g=next(g for g in r['groups'] if g['tag']=='eating_effort' and g['kind']=='d');self.assertTrue(all(C.absent(x['menu_key'],'eating_effort') for x in g['menus']));(R/'eating_effort_targeted.json').write_text(json.dumps({'people':p,'groups':r['groups']},ensure_ascii=False,indent=2))
 def test_policy_key_and_repeat(self):
  for k in (None,'',' '):
   with self.assertRaises(ValueError):approved_config(k)
  p=ps('creamy_only');cfg=approved_config('creamy_only');self.assertTrue(cfg.family_search_exception);self.assertFalse(cfg.search_only)
  a=run_flow(C,p,{'a':'RETRY'},room_key='creamy_only');b=run_flow(C,list(reversed(p)),{'a':'RETRY'},room_key='creamy_only');self.assertEqual(a['candidates'],b['candidates']);self.assertIn(key('알리오올리오'),a['candidates'])
  with self.assertRaises(ValueError):run_flow(C,p,{'a':'RETRY'})
 def test_recent_and_search_exception(self):
  for n,allowed in [('creamy_only',True),('creamy_recent',False)]:
   r=recommend(C,ps(n),approved_config(n));self.assertEqual(not r['candidate_audit'][key('알리오올리오')]['excluded'],allowed)
  for n in ['allergy_independent','allergy_combined','allergy_general']:
   r=recommend(C,ps(n),approved_config(n));self.assertEqual(r['status'],'MEDICAL_CONFIRMATION_REQUIRED');self.assertFalse(r['groups'])
