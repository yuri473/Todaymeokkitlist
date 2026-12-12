"""Initial decision only. Exact menu votes, unique-person family aggregation."""
import csv, json, random
from pathlib import Path
from collections import defaultdict
ROOT=Path(__file__).parent

def load_catalog():
    with (ROOT/'menu_catalog.tsv').open(encoding='utf-8',newline='') as f:
        return {r['menu_key']: r['family_id'] for r in csv.DictReader(f,delimiter='\t') if r['active']=='1'}

def tally(people, catalog):
    if not 2<=len(people)<=12 or len({p['id'] for p in people})!=len(people):
        raise ValueError('invalid participant count/ID')
    original=set().union(*(set(p['proposals']) for p in people))
    if not original<=catalog.keys(): raise ValueError('unknown menu')
    P,D,X=defaultdict(set),defaultdict(set),defaultdict(set)
    for p in people:
        pid=p['id']; own=p['proposals']; d=p.get('dislikes',[]); x=p.get('vetoes',[])
        if any(len(s)!=len(set(s)) for s in (own,d,x)): raise ValueError('duplicate menu')
        own,d,x=map(set,(own,d,x))
        if len(own)>3 or own&(d|x) or d&x or not (d|x)<=original: raise ValueError('invalid opinion')
        if not p.get('opinion_submitted',True) and (d or x): raise ValueError('unsubmitted opinion')
        for m in own:P[m].add(pid)
        for m in d:D[m].add(pid)
        for m in x:X[m].add(pid)
    rows={m:dict(family=catalog[m],proposals=len(P[m]),dislikes=len(D[m]),vetoes=len(X[m]),net=len(P[m])-len(D[m]),eligible=not X[m] and len(P[m])>=len(D[m])) for m in sorted(original)}
    grouped=defaultdict(list)
    for m,r in rows.items():
        if r['eligible']:grouped[r['family']].append(m)
    families={}
    for f,ms in sorted(grouped.items()):
        support=set().union(*(P[m] for m in ms))
        dislike=set.intersection(*(D[m] for m in ms))
        assert not support&dislike
        top=max(rows[m]['net'] for m in ms)
        families[f]=dict(menus=ms,support=len(support),dislike=len(dislike),net=len(support)-len(dislike),top_menus=[m for m in ms if rows[m]['net']==top])
    best=max((r['net'] for r in families.values()),default=None)
    winners=[f for f,r in families.items() if r['net']==best]
    return dict(N=len(people),menus=rows,families=families,top_families=winners)

def decide(t, rng=None):
    if not t['top_families']:return dict(status='FAILED',family=None,menu=None,method=None)
    rng=rng or random.SystemRandom()
    fs=t['top_families']; f=rng.choice(fs) if len(fs)>1 else fs[0]
    ms=t['families'][f]['top_menus']; m=rng.choice(ms) if len(ms)>1 else ms[0]
    return dict(status='DECIDED',family=f,menu=m,method='RANDOM' if len(fs)>1 or len(ms)>1 else 'SCORE')
