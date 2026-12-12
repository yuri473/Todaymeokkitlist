"""Pure reference state transitions; no server/session persistence."""
from collections import Counter
from decision import tally,decide
from recommend import recommend,approved_config

def retry_vote(people,votes):
    ids={p['id'] for p in people}
    if not set(votes)<=ids or any(v not in ('RETRY','END') for v in votes.values()):raise ValueError('invalid retry vote')
    counts=Counter(votes.values())
    return 'RETRY' if counts['RETRY'] and counts['RETRY']>=counts['END'] else 'END'

def acceptance(c,candidate_ids,people,votes):
    ids={x['id'] for x in people}
    if len(candidate_ids)!=len(set(candidate_ids)) or not set(candidate_ids)<=c.menus.keys() or not set(votes)<=ids or not all(len(v)==len(set(v)) and set(v)<=set(candidate_ids) for v in votes.values()):raise ValueError('invalid acceptance')
    n=len(ids);counts=Counter(m for v in votes.values() for m in v)
    ranked=sorted((m for m in candidate_ids if counts[m]>0),key=lambda m:(-counts[m],c.menus[m]['name_ko'],m));unanimous=[m for m in ranked if counts[m]==n];selected=(unanimous or ranked)[:2]
    return {'status':'UNANIMOUS' if unanimous else 'PARTIAL' if selected else 'FAILED','selected':selected,'N':n,'submitted':len(votes),'counts':{m:counts[m] for m in candidate_ids}}

def run_flow(c,people,retry_votes=None,accept_votes=None,config=None,rng=None,room_key=None):
    f={k:r['family_id'] for k,r in c.menus.items() if r['active']=='1'}
    result=decide(tally(people,f),rng)
    if result['status']=='DECIDED':return {'stage':'INITIAL_DECIDED','decision':result}
    if retry_votes is None:return {'stage':'RETRY_VOTE'}
    if retry_vote(people,retry_votes)=='END':return {'stage':'ENDED'}
    r=recommend(c,people,config if config is not None else approved_config(room_key))
    if r['status']!='CANDIDATES':return {'stage':r['status'],'recommendation':r}
    ids=[x['menu_key'] for g in r['groups'] for x in g['menus']]
    if accept_votes is None:return {'stage':'ACCEPTANCE','recommendation':r,'candidates':ids}
    return {'stage':'FINAL','acceptance':acceptance(c,ids,people,accept_votes)}
