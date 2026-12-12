from recommend import *
from decision import tally,decide
import copy, random, hashlib
C=Catalog();F={k:r['family_id'] for k,r in C.menus.items()};R=ROOT/'results';R.mkdir(exist_ok=True)
key=lambda n:next(k for k,m in C.menus.items() if m['name_ko']==n)
def p(i,own=(),d=(),v=(),answers=None,strict=None,ind=None):return dict(id=i,proposals=[key(m) for m in own],dislikes=[key(m) for m in d],vetoes=[key(m) for m in v],answers={key(m):r for m,r in (answers or {}).items()},strict_answers={key(m):r for m,r in (strict or {}).items()},independent_answers={key(m):r for m,r in (ind or {}).items()})
def two(m,r=(),strict=(),ind=(),veto=True,other='물냉면',reverse_veto=True):return [p('a',[m],v=[other] if reverse_veto else []),p('b',[other],v=[m] if veto else [],d=[] if veto else [m],answers={m:list(r)} if r else {},strict={m:list(strict)} if strict else {},ind={m:list(ind)} if ind else {})]
cases={};changes=[];rejected=[]
for f in sorted((ROOT/'legacy'/'results').glob('*_input.json')):
 name=f.stem.removesuffix('_input');ps=json.loads(f.read_text())['people'];counts=Counter(m for x in ps for m in x['proposals'])
 if any(x.get('hard') for x in ps):rejected.append(name);continue
 for x in ps:
  plan=question_plan(C,set(x['proposals']),set(x.get('dislikes',[])),set(x.get('vetoes',[])),counts);new={};strict={}
  for m,rs in x.get('answers',{}).items():
   pol='positive' if m in x['proposals'] else 'negative'
   for r in rs:
    if m not in plan or (m,pol,r) not in C.options:changes.append((name,x['id'],m,r,'removed_unavailable'));continue
    new.setdefault(m,[]).append(r)
    if r in x.get('strict_answers',{}).get(m,[]):
     if (m,r) in C.strict_options:strict.setdefault(m,[]).append(r)
     else:changes.append((name,x['id'],m,r,'removed_extra_checkbox'))
  x['answers']=new;x['strict_answers']=strict
 cases['old_'+name]=ps
cases.update({
'light_desire':two('삼겹살',['hearty_negative','self_cooking_negative','odor_transfer_negative']),
'hearty_desire':two('샐러드',['light_negative']),
'creamy_recent':two('크림파스타',['creamy_negative','recent_negative']),
'creamy_only':two('크림파스타',['creamy_negative']),
'spicy_hotpot_checked':two('훠궈',['spicy_negative'],['spicy_negative']),
'spicy_hotpot_unchecked':two('훠궈',['spicy_negative']),
'spicy_yeop_checked':two('엽떡',['spicy_negative'],['spicy_negative']),
'raw_beef':two('육회비빔밥',['raw_beef_negative']),
'raw_fish':two('사시미',['raw_fish_negative']),
'raw_seafood':two('양념게장',['raw_other_seafood_negative']),
'offal':two('곱창구이',['offal_negative']),
'lamb':two('양꼬치',['lamb_negative'],['lamb_negative']),
'allergy_independent':two('깐쇼새우',ind=['crustacean_allergy']),
'allergy_combined':two('양념게장',['raw_other_seafood_negative'],ind=['crustacean_allergy']),
'allergy_general':two('깐쇼새우',ind=['crustacean_allergy'],veto=False),
'odor_only':two('삼겹살',['odor_transfer_negative']),
'cook_only':two('훠궈',['self_cooking_negative']),
'no_proposals':[p('a'),p('b')],
'no_reasons':two('후라이드치킨'),
'new_subway':two('서브웨이',['bread_negative','recent_negative']),
'new_rose_jjimdak':two('로제찜닭',['creamy_negative']),
'fry_family_exception':two('후라이드치킨',['fry_negative']),
'family_recent_blocks_exception':two('후라이드치킨',['fry_negative','recent_negative']),
'cheese_family_exception':two('치즈돈가스',['cheese_negative']),
'family_split':[p('a',['양념치킨']),p('b',['후라이드치킨']),p('c',['간장치킨']),p('d',['불고기피자']),p('e',['불고기피자'])],
'family_partial_dislike':[p('a',['양념치킨']),p('b',['후라이드치킨']),p('c',['간장치킨'],d=['양념치킨']),p('d',['불고기피자']),p('e',['불고기피자'])],
})
def flat(r):return [x for g in r['groups'] for x in g['menus']]
def verify(r,cfg):
 f=flat(r);assert len(r['groups'])<=3 and len(f)<=9 and all(len(g['menus'])<=3 for g in r['groups']);assert len({F[x['menu_key']] for x in f})==len(f);assert not set(r['original'])&{x['menu_key'] for x in f}
 for g in r['groups']:
  for x in g['menus']:
   m=x['menu_key'];assert not r['candidate_audit'][m]['excluded'];assert not x['strong_people'];assert x['requires_confirmation']==bool(x['unknown_people']);assert cfg.search_only or C.menus[m]['grid_eligible']=='1' or (cfg.family_search_exception and x['family_exception']);assert C.menus[m]['display_category']==g['tag'] if g['kind']=='c' else C.present(m,g['tag']) if g['kind']=='p' else C.absent(m,g['tag'])
def acceptance(candidate_ids,people,votes):
 ids={x['id'] for x in people};assert set(votes)<=ids;assert all(len(v)==len(set(v)) and set(v)<=set(candidate_ids) for v in votes.values());n=len(ids);counts=Counter(m for v in votes.values() for m in v);ranked=sorted((m for m in candidate_ids if counts[m]>0),key=lambda m:(-counts[m],C.menus[m]['name_ko'],m));unanimous=[m for m in ranked if counts[m]==n];selected=(unanimous or ranked)[:2];return {'status':'UNANIMOUS' if unanimous else 'PARTIAL' if selected else 'FAILED','selected':selected,'N':n,'submitted':len(votes),'counts':{m:counts[m] for m in candidate_ids}}
rows=[];results={};decisions={}
for name,ps in cases.items():
 t=tally(ps,F);d=decide(t,random.Random(42));decisions[name]={'tally':t,'decision':d};(R/f'{name}_input.json').write_text(json.dumps({'people':ps},ensure_ascii=False,indent=2))
 for label,cfg in [('basic',Config()),('all',Config(search_only=True)),('basic_D2',Config(dislike=2)),('basic_D4',Config(dislike=4)),('hybrid_seeded',approved_config(name))]:
  r=recommend(C,ps,cfg);verify(r,cfg);assert r['groups']==recommend(C,list(reversed(ps)),cfg)['groups'];f=flat(r)
  rows.append(dict(case=name,config=label,initial=d['status'],status=r['status'],cards=len(f),eligible=r['eligible_count'],search_cards=sum(C.menus[x['menu_key']]['grid_eligible']=='0' for x in f),unknown=sum(x['requires_confirmation'] for x in f),groups=' | '.join(g['kind']+':'+g['tag'] for g in r['groups']),menus=' | '.join(x['name'] for x in f)))
  if label in ('basic','all','hybrid_seeded'):
   (R/f'{name}_{label}.json').write_text(json.dumps(r,ensure_ascii=False,indent=2))
  if label=='basic':results[name]=r
# Targeted assertions for effects, not just structural output.
sig=lambda n:collect(C,cases[n])[2][1]
assert sig('light_desire')['p']=={'light'} and sig('light_desire')['d']=={'self_cooking','odor_transfer'}
assert sig('hearty_desire')['p']=={'hearty'} and not sig('hearty_desire')['d']
assert sig('creamy_recent')['recent']=={'pasta'} and sig('creamy_recent')['d']=={'creamy'}
assert all('recent_family' in a['excluded'] for a in results['creamy_recent']['candidate_audit'].values() if a['family']=='pasta')
assert sig('spicy_hotpot_checked')['v']=={'spicy'} and sig('spicy_hotpot_unchecked')['d']=={'spicy'}
assert sum(C.present(m,'spicy') for m in C.menus)==11
for n in ('spicy_hotpot_checked','spicy_yeop_checked'):
 assert all('known_strong_conflict' in results[n]['candidate_audit'][m]['excluded'] for m in C.menus if C.present(m,'spicy'))
 assert all('spicy' not in d['unknown'] for a in results[n]['candidate_audit'].values() for d in a['details'])
for n in ('allergy_independent','allergy_combined','allergy_general'):
 assert sig(n)['medical']=={'crustacean'} and results[n]['status']=='MEDICAL_CONFIRMATION_REQUIRED' and not flat(results[n])
 assert all(any(e.startswith('medical_') for e in a['excluded']) for a in results[n]['candidate_audit'].values())
for n,t in [('raw_beef','raw_beef'),('raw_fish','raw_fish'),('raw_seafood','raw_other_seafood'),('offal','offal'),('lamb','lamb')]:assert sig(n)['v']=={t}
for n,t in [('odor_only','odor_transfer'),('cook_only','self_cooking'),('creamy_only','creamy')]:
 assert any(g['tag']==t and g['kind']=='d' for g in results[n]['groups']),n
assert all(C.absent(x['menu_key'],g['tag']) for g in results['light_desire']['groups'] if g['kind']=='d' for x in g['menus'])
assert decisions['family_split']['decision']['family']=='chicken' and decisions['family_partial_dislike']['decision']['menu']!=key('양념치킨')
assert results['no_proposals']['status']=='NO_CANDIDATES'
for n,food,permitted in [('fry_family_exception','오븐구이치킨',True),('family_recent_blocks_exception','오븐구이치킨',False),('cheese_family_exception','돈가스',True)]:
 a=recommend(C,cases[n],Config(family_search_exception=True))['candidate_audit'][key(food)];assert (not a['excluded'])==permitted,(n,a)
# Verify unsupported hard input is rejected rather than silently discarded as a medical response.
for n in rejected:
 ps=json.loads((ROOT/'legacy'/'results'/f'{n}_input.json').read_text())['people']
 try:collect(C,ps)
 except (ValueError,AssertionError):pass
 else:raise AssertionError('untrusted hard input')
# Run real failure -> recommend -> exact ID acceptance, and check missing vs zero.
ps=cases['light_desire'];r=results['light_desire'];assert decisions['light_desire']['decision']['status']=='FAILED';ids=[x['menu_key'] for x in flat(r)];assert len(ids)>=3
assert acceptance(ids,ps,{'a':ids[:3],'b':ids[:3]})['selected']==sorted(ids[:3],key=lambda m:(C.menus[m]['name_ko'],m))[:2]
assert acceptance(ids,ps,{'a':ids[:1]})['status']=='PARTIAL';assert acceptance(ids,ps,{'a':[]})['submitted']==1;assert acceptance(ids,ps,{'a':[],'b':[]})['status']=='FAILED'
# Forged input rejection.
for n,mut in [('light_desire',lambda x:x[1]['strict_answers'].update({key('삼겹살'):['hearty_negative']})),('allergy_independent',lambda x:x[0]['independent_answers'].update({key('깐쇼새우'):['crustacean_allergy']})),('spicy_hotpot_unchecked',lambda x:x[1]['strict_answers'].update({key('훠궈'):['recent_negative']}))]:
 ps=copy.deepcopy(cases[n]);mut(ps)
 try:collect(C,ps)
 except ValueError:pass
 else:raise AssertionError(n)
for name,arr in [('summary.tsv',rows),('fixture_changes.tsv',[dict(zip(['case','person','menu','reason','change'],x)) for x in changes])]:
 if arr:
  with (R/name).open('w',encoding='utf-8',newline='') as f:w=csv.DictWriter(f,fieldnames=list(arr[0]),delimiter='\t');w.writeheader();w.writerows(arr)
(R/'decision_results.json').write_text(json.dumps(decisions,ensure_ascii=False,indent=2));(R/'acceptance_examples.json').write_text(json.dumps({'unanimous':acceptance(ids,cases['light_desire'],{'a':ids[:3],'b':ids[:3]}),'missing':acceptance(ids,cases['light_desire'],{'a':ids[:1]}),'zero':acceptance(ids,cases['light_desire'],{'a':[],'b':[]})},ensure_ascii=False,indent=2))
print('PASS',len(cases),'cases',len(rows),'runs and reverse input checks;',len(changes),'fixture adaptations; legacy hard fixtures not replayed:',rejected)
for label in ['basic','all','basic_D2','basic_D4','hybrid_seeded']:
 rr=[r for r in rows if r['config']==label];print(label,{k:sum(r[k] for r in rr) for k in ['cards','search_cards','unknown']},Counter(r['status'] for r in rr))
for r in rows:
 if r['config']=='basic' and not r['case'].startswith('old_'): print(r['case'],r['initial'],r['status'],r['groups'],r['menus'])
