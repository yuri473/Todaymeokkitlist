"""Independent, deterministic recommendation prototype. No server or external dependencies."""
import csv, json, argparse, hashlib
from pathlib import Path
from collections import Counter, defaultdict
from dataclasses import dataclass

ROOT=Path(__file__).parent
PRESENT={'TYPICAL_PRESENT','DERIVED_PRESENT'}
@dataclass(frozen=True)
class Config:
    positive:int=2
    dislike:int=3
    strong:int=6
    category:int=1
    cap:int=2
    guarded:bool=True
    evidence_first:bool=True
    coverage:bool=True
    ordinary_balance:bool=True
    search_only:bool=False
    family_search_exception:bool=False
    tie_seed:str=""

def approved_config(room_key):
    """Use the persisted room/round key, never a new random key on refresh."""
    if not isinstance(room_key,str) or not room_key.strip():raise ValueError('stable room/round key required')
    return Config(family_search_exception=True,tie_seed=room_key)

class Catalog:
    def __init__(self,path=ROOT/'data'):
        def rows(name):
            with open(path/name,encoding='utf-8',newline='') as f:return list(csv.DictReader(f,delimiter='\t'))
        self.menus={r['menu_key']:r for r in rows('menu_catalog_source.tsv')}
        self.tags={r['tag_id']:r['name_ko'] for r in rows('feature_dictionary.tsv')}
        self.strict_tags={r['tag_id'] for r in rows('feature_dictionary.tsv') if r.get('strict_avoidance_enabled')=='1'}
        self.states={(r['menu_key'],r['tag_id']):r['state'] for r in rows('menu_features.tsv')}
        self.reasons={r['reason_id']:r for r in rows('reason_dictionary.tsv')}
        self.option_rows={(r['menu_key'],r['polarity'],r['reason_id']):r for r in rows('menu_reason_options.tsv')}
        self.options=set(self.option_rows)
        self.questionable={(m,p) for m,p,r in self.options}
        self.meal_tags={r['tag_id'] for r in self.reasons.values() if any(o['reason_id']==r['reason_id'] and o['priority_class']=='MEAL_DESIRE' for o in self.option_rows.values())}
        self.policy={r['menu_key']:r for r in rows('menu_feature_policy.tsv')}
        self.independent={(r['menu_key'],r['option_id']):r for r in rows('menu_independent_options.tsv')}
        self.questionable |= {(m,'negative') for m,o in self.independent}
        self.meal_tags |= {'light','hearty'}
        self.strict_options={(r['menu_key'],r['reason_id']) for r in rows('menu_reason_options.tsv') if r.get('strict_eligible')=='1'}
        self.parents=defaultdict(set); self.related=set()
        for r in rows('tag_relations.tsv'):
            a,b=r['from_tag'],r['to_tag']; self.related.add(frozenset((a,b)))
            if r['relation']=='IS_A':self.parents[a].add(b)
        # Transitive ancestry (e.g. raw fish -> fish -> seafood).
        for t in self.tags:
            todo=list(self.parents[t]);seen=set(todo)
            while todo:
                z=todo.pop()
                for q in self.parents[z]-seen:seen.add(q);todo.append(q)
            self.parents[t]=seen
        assert len(self.states)==len(self.menus)*len(self.tags)
    def state(self,m,t):return self.states[m,t]
    def present(self,m,t):return self.policy[m]['spicy_operational']=='1' if t=='spicy' else self.state(m,t) in PRESENT
    def absent(self,m,t):return not self.present(m,t) and self.state(m,t)=='TYPICAL_ABSENT'
    def compact(self,tags):
        # Parent and child in one person's matched set contribute once, keeping specific child.
        tags=set(tags);return tags-{p for t in tags for p in self.parents[t] if p in tags}
    def count(self,tags,cap,guarded):
        tags=self.compact(tags)
        if guarded:
            # Only aroma redundancy collapsed; fry/oily and other independent attributes stay distinct.
            if {'strong','spice'}<=tags:tags.remove('strong')
        return min(cap,len(tags))

def question_plan(c, own, d, v, counts):
    ranked=sorted(v,key=lambda m:(-counts[m],m))+sorted(d,key=lambda m:(-counts[m],m))+sorted(own,key=lambda m:(-counts[m],m))
    return [m for m in ranked if (m,'positive' if m in own else 'negative') in c.questionable][:3]

def collect(c,people):
    # Validate the same vote contract as the initial decision.
    from decision import tally
    tally(people,{k:r['family_id'] for k,r in c.menus.items() if r['active']=='1'})
    original={m for p in people for m in p['proposals']}
    counts=Counter(m for p in people for m in p['proposals'])
    signals=[];negative=defaultdict(list)
    for p in people:
        own=set(p['proposals']);d=set(p.get('dislikes',[]));v=set(p.get('vetoes',[]))
        questions=question_plan(c,own,d,v,counts);answers=p.get('answers',{});ind=p.get('independent_answers',{});strict=p.get('strict_answers',{})
        if not set(answers)|set(ind)<=set(questions):raise ValueError('unassigned question')
        if not set(strict)<=v or not set(strict)<=set(answers):raise ValueError('invalid strict source')
        if p.get('hard'):raise ValueError('unverified legacy hard input; use actual independent option')
        s={'id':p['id'],'p':set(),'d':set(),'v':set(),'c':{c.menus[m]['display_category'] for m in own},'hard':set(),'recent':set(),'medical':set()}
        for m,rs in strict.items():
            if len(rs)!=len(set(rs)) or not set(rs)<=set(answers[m]) or not all((m,r) in c.strict_options for r in rs):raise ValueError('invalid extra checkbox')
        for m,rs in ind.items():
            if m not in d|v or len(rs)!=len(set(rs)) or not all((m,r) in c.independent for r in rs):raise ValueError('invalid independent option')
            for r in rs:s['medical'].add(c.independent[m,r]['effect_tag_id'])
        for m in d|v:negative[m].append((m in v,answers.get(m,[])))
        for m,rs in answers.items():
            pol='positive' if m in own else 'negative'
            if len(rs)!=len(set(rs)):raise ValueError('duplicate reason')
            for r in rs:
                if (m,pol,r) not in c.options:raise ValueError('unavailable reason')
                opt=c.option_rows[m,pol,r];direction=opt['effect_direction'];tag=opt['effect_tag_id']
                if direction=='RECENT_FAMILY':s['recent'].add(c.menus[m]['family_id']);continue
                if m in v and (opt['veto_effect']=='DIRECT' or r in strict.get(m,[])):s['v'].add(opt['strict_target_tag'])
                elif direction=='PREFER':s['p'].add(tag)
                elif direction=='AVOID':s['d'].add(tag)
                else:raise ValueError('unknown effect')
        s['d']-=s['v'];s['d']={t for t in s['d'] if not c.parents[t]&s['v']}
        signals.append(s)
    return original,negative,signals

def recommend(c,people,config=Config()):
    original,negative,signals=collect(c,people)
    orig_fams=defaultdict(set)
    for m in original:orig_fams[c.menus[m]['family_id']].add(m)
    audit={};eligible=[]
    for m,row in c.menus.items():
        why=[];fam=row['family_id'];exception=False
        if row['active']!='1':why.append('inactive')
        if not config.search_only and row['grid_eligible']!='1':why.append('search_only')
        if any(fam in s['recent'] for s in signals):why.append('recent_family')
        if any(s['medical'] for s in signals):
            why.append('medical_known_conflict' if c.present(m,'crustacean') else 'medical_safety_unverified')
        if m in original:why.append('original_id')
        elif fam in orig_fams:
            # Conservative exception: every original in family has negative feedback, each negative respondent gives only concrete reasons,
            # and candidate has explicit typical absence for ALL those reasons. No inference from unknown, no "today" exception.
            evidence=[];allowed=True
            for old in orig_fams[fam]:
                if not negative[old]:allowed=False
                for _,rs in negative[old]:
                    if not rs:allowed=False
                    for r in rs:
                        o=c.option_rows[old,'negative',r];direction=o['effect_direction'];t=o['effect_tag_id']
                        if direction not in ('PREFER','AVOID'):allowed=False;continue
                        evidence.append((direction,t))
            exception=bool(evidence) and allowed and all(c.present(m,t) if direction=='PREFER' else c.absent(m,t) for direction,t in evidence)
            if not exception:why.append('original_family')
            elif config.family_search_exception and 'search_only' in why:why.remove('search_only')
        # Dataset only has recipe-dependent typical absence, not verified absence. Explicit hard restriction cannot be cleared by it.
        if any(s['hard'] for s in signals):why.append('hard_condition_unverified_or_conflict')
        details=[]
        for s in signals:
            p={t for t in s['p'] if c.present(m,t)};v={t for t in s['v'] if c.present(m,t)};d={t for t in s['d'] if c.present(m,t)}
            # avoid charging the same parent/child match at two intensities
            d={t for t in d if not any(t in c.parents[z] for z in v)}
            pu=c.count(p,config.cap,config.guarded);du=c.count(d,config.cap,config.guarded);vu=c.count(v,config.cap,config.guarded)
            unknown={t for t in s['v'] if t!='spicy' and not c.present(m,t) and not c.absent(m,t)}
            cat=int(row['display_category'] in s['c'])
            details.append(dict(id=s['id'],P=pu,D=du,V=vu,C=cat,p=sorted(p),d=sorted(d),v=sorted(v),unknown=sorted(unknown),score=config.positive*pu-config.dislike*du-config.strong*vu+config.category*cat))
        score=sum(x['score'] for x in details);strong_people=sum(bool(x['V']) for x in details);unknown_people=sum(bool(x['unknown']) for x in details);positive_people=sum(bool(x['P']) for x in details)
        if config.guarded and strong_people:why.append('known_strong_conflict')
        a=dict(menu_key=m,name=row['name_ko'],family=fam,category=row['display_category'],score=score,strong_people=strong_people,unknown_people=unknown_people,positive_people=positive_people,details=details,excluded=why,family_exception=exception)
        audit[m]=a
        if not why:eligible.append(a)
    # If at least three distinct families have documented typical absence of ALL strong avoidance tags,
    # do not fill other slots with unknowns just to reach nine. Otherwise allow unknowns only as unconfirmed alternatives.
    known_families={a['family'] for a in eligible if not a['unknown_people']}
    if config.evidence_first and any(s['v'] for s in signals) and len(known_families)>=3:
        for a in eligible:
            if a['unknown_people']:a['excluded'].append('strong_unknown_sufficient_documented_alternatives')
        eligible=[a for a in eligible if not a['excluded']]
    # Actual reason signals, not post-hoc labels. Negative reason needs explicit typical absence.
    groups=[];strength={'v':3,'p':2,'d':2,'c':1}
    for kind in ('v','p','d','c'):
        votes=defaultdict(set)
        for s in signals:
            for t in s[kind]:votes[t].add(s['id'])
        for t,who in votes.items():
            matches=[a for a in eligible if (a['category']==t if kind=='c' else c.present(a['menu_key'],t) if kind=='p' else c.absent(a['menu_key'],t))]
            groups.append(dict(kind=kind,tag=t,people=sorted(who),priority=len(who)*(3 if kind=='p' and t in c.meal_tags else strength[kind]),pool=matches))
    # Strong avoidance gets first chance if there is grounded candidate evidence; no fabricated absent group.
    groups.sort(key=lambda g:(-(g['kind']=='v' and config.guarded),-g['priority'],-strength[g['kind']],g['tag']))
    used=set();selected=[];rejected_groups=[];covered=set()
    while groups:
        if config.coverage and selected:
            # Strong reasons retain priority. Among remaining reasons, prefer representing new people,
            # then use the original evidence priority. Never fabricate a reason for coverage.
            # If no shown card addresses an ordinary avoidance, give a grounded alternative group a chance.
            # This is not a veto: the original positive groups remain eligible.
            def unmet_ordinary(g):
                return config.ordinary_balance and g['kind']=='d' and bool(g['pool']) and not any(c.absent(x['menu_key'],g['tag']) for prev in selected for x in prev['menus'])
            groups.sort(key=lambda g:(-(g['kind']=='v' and config.guarded),-int(unmet_ordinary(g)),-len(set(g['people'])-covered),-g['priority'],-strength[g['kind']],g['tag']))
        g=groups.pop(0)
        kind,t=g['kind'],g['tag'];pool=g['pool']; keys={a['menu_key'] for a in pool}
        if not pool:rejected_groups.append({'kind':kind,'tag':t,'reason':'no_grounded_candidates'});continue
        if len(selected)>=3:rejected_groups.append({'kind':kind,'tag':t,'reason':'group_limit'});continue
        if config.guarded and any(kind==old['kind'] and (frozenset((t,old['tag'])) in c.related or len(keys&old['_pool'])/len(keys|old['_pool'])>=.8) and set(g['people'])==set(old['people']) for old in selected):
            rejected_groups.append({'kind':kind,'tag':t,'reason':'redundant_signal'});continue
        ranked=sorted(pool,key=lambda a:((a['unknown_people'] if config.guarded else 0),-a['score'],-a['positive_people'], (hashlib.sha256((config.tie_seed+'|'+a['menu_key']).encode()).hexdigest() if config.tie_seed else a['name']),a['menu_key']))
        chosen=[]
        for a in ranked:
            if a['family'] in used:continue
            used.add(a['family']);chosen.append({**{k:a[k] for k in ('menu_key','name','score','strong_people','unknown_people','positive_people','family_exception')}, 'unconfirmed_strong_tags':sorted({t for d in a['details'] for t in d['unknown']}), 'requires_confirmation':bool(a['unknown_people']), 'confirmation_label':'피하고 싶은 특징 확인 필요' if a['unknown_people'] else ''})
            if len(chosen)==3:break
        if not chosen:rejected_groups.append({'kind':kind,'tag':t,'reason':'families_already_used'});continue
        label=c.tags[t] if kind!='c' else t
        title={'c':f'{label} 메뉴','p':f'{label} 선호를 반영한 메뉴','d':f'{label} 회피를 반영한 메뉴','v':f'{label} 회피를 반영한 메뉴'}[kind]
        if t=='spicy' and kind in ('d','v'):title='대표 매운 메뉴를 제외한 대안'
        if t=='soup' and kind=='p':title='국물 요리'
        if t=='spice' and kind in ('d','v'):title='향신료 향을 피한 메뉴'
        explanation={'c':'처음 제안된 음식과 다른 같은 카테고리의 메뉴예요.','p':'일반적인 음식 특징 데이터에서 해당 특징이 확인된 메뉴예요.','d':'일반적인 조리 형태에서 해당 특징이 없다고 기록된 메뉴예요.','v':'일반적인 조리 형태에서 해당 특징이 없다고 기록된 메뉴예요.'}[kind]
        if kind in ('d','v') and t in ('odor_transfer','self_cooking','creamy','eating_effort'):
            title,explanation={
                'odor_transfer':('직접 구이 연기 부담이 적은 메뉴','보통 완성된 요리로 제공되는 후보예요. 식당의 환기나 옷에 남는 냄새는 보장할 수 없어요.'),
                'self_cooking':('직접 조리하지 않아도 되는 메뉴','보통 완성된 상태로 제공되는 후보예요. 식당별 제공 방식은 다를 수 있어요.'),
                'creamy':('크림소스가 중심이 아닌 메뉴','일반적인 조리 형태 기준이에요. 실제 소스나 재료는 다를 수 있어요.'),
                'eating_effort':('뼈나 껍질을 발라 먹는 부담이 적은 메뉴','일반적인 손질 및 제공 형태 기준이에요. 개인차와 조리법 차이가 있어요.')
            }[t]
        if t=='spicy' and kind in ('d','v'):explanation='대표 매운 메뉴 목록에서 제외되고 일반적인 비매운 특성이 기록된 후보예요. 실제 맵기는 확인이 필요해요.'
        covered.update(g['people'])
        selected.append(dict(kind=kind,tag=t,people=g['people'],priority=g['priority'],title=title,explanation=explanation,menus=chosen,_pool=keys))
    for g in selected:g.pop('_pool')
    return dict(config=config.__dict__,original=sorted(original),groups=selected,unselected_reasons=rejected_groups,eligible_count=len(eligible),candidate_audit=audit,notice='일반적인 조리 특성 기반 후보입니다. 실제 재료와 조리법은 다를 수 있으며 섭취 안전을 보장하지 않습니다.',unconfirmed_strong_tags=sorted({t for g in selected for x in g['menus'] for d in audit[x['menu_key']]['details'] for t in d['unknown']}),status='MEDICAL_CONFIRMATION_REQUIRED' if any(s['medical'] for s in signals) else 'CANDIDATES' if selected else 'NO_CANDIDATES')

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('scenario',type=Path);p.add_argument('--baseline',action='store_true');p.add_argument('--room-key');p.add_argument('--out',type=Path);a=p.parse_args()
    if not a.baseline and not a.room_key:p.error('--room-key is required for approved recommendation')
    case=json.loads(a.scenario.read_text());result=recommend(Catalog(),case['people'],Config(guarded=False,evidence_first=False,coverage=False) if a.baseline else approved_config(a.room_key));text=json.dumps(result,ensure_ascii=False,indent=2)
    if a.out:a.out.write_text(text,encoding='utf-8')
    else:print(text)
