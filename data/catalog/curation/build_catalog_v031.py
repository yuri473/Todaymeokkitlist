import csv, collections, pathlib, zipfile, sys
out=pathlib.Path(__file__).resolve().parent
source=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else out.parent/'FOOD_CATALOG_v0.3.zip'
with zipfile.ZipFile(source) as z:
 def read(n): return list(csv.DictReader(z.read(n+'.tsv').decode('utf-8-sig').splitlines(),delimiter='\t'))
 M=read('menu_catalog'); F=read('menu_families'); A=read('existing_menu_audit'); L=read('menu_alias_suggestions'); prior=read('change_audit'); prior02=read('prior_v02_change_audit'); policy=z.read('NEXT_POLICY.md').decode()
old={m['menu_key']:m.copy() for m in M}; fam={f['family_id']:f for f in F}; audit=[]
def setv(m,k,v,why):
 v=str(v)
 if m.get(k,'')!=v: audit.append(dict(menu_key=m['menu_key'],name_ko=m['name_ko'],field=k,before=m.get(k,''),after=v,reason=why));m[k]=v
why='사용자 지정: 샌드위치 계열 기본 노출은 서브웨이 1개, 비빔밥 계열 기본 노출은 육회비빔밥 1개; 기존 메뉴 검색 보존'
for m in M:
 if m['family_id'] in ('sandwich','bibimbap'):
  keep=m['name_ko']=='육회비빔밥'
  for k,v in [('grid_eligible',int(keep)),('variant_weight',int(keep)),('expand_eligible',0),('expand_order','')]:setv(m,k,v,why)
fam['sandwich']['expand_enabled']='0'
n={k:'' for k in M[0]};n.update(menu_key='sandwich-05',family_id='sandwich',name_ko='서브웨이',name_en='Subway',display_category='치킨·버거',active='1',grid_eligible='1',mapping_status='NEW_REVIEW',suggested_legacy_category='WESTERN',image_status='PENDING',feature_status='PENDING_NEW',variant_weight='1',exposure_group=fam['sandwich']['exposure_group'],image_note='브랜드 예외; 샌드위치 계열 대표. 특정 제품 재료/특징으로 일반화 금지; 사진 권리 확인',expand_eligible='0',search_eligible='1')
assert n['menu_key'] not in old and all(m['name_ko']!='서브웨이' for m in M) and not any('서브웨이' in a['canonical_key'] for a in A)
M.append(n);audit.append(dict(menu_key=n['menu_key'],name_ko=n['name_ko'],field='new_menu',before='',after='1',reason=why))
L.append(dict(alias='써브웨이',menu_key=n['menu_key'],name_ko=n['name_ko'],existing_key_collision='NO',status='SUGGESTED'))
assert len(M)==223 and len(F)==135 and len(A)==726
assert len({m['menu_key'] for m in M})==len(M)==len({m['name_ko'] for m in M})
assert all(all(m[k]==old[m['menu_key']][k] for k in ['menu_key','family_id','name_ko','existing_db_id','existing_canonical_key']) for m in M if m['menu_key'] in old)
assert all(m['family_id'] in fam and m['display_category']==fam[m['family_id']]['display_category'] and m['exposure_group']==fam[m['family_id']]['exposure_group'] for m in M)
assert all((int(m['variant_weight'])>0)==(m['grid_eligible']=='1') and m['search_eligible']=='1' for m in M)
assert all((m['expand_eligible']=='1')==(fam[m['family_id']]['expand_enabled']=='1' and m['grid_eligible']=='1') for m in M)
assert all(a['menu_key'] in {m['menu_key'] for m in M} for a in L)
assert all([m['name_ko'] for m in M if m['family_id']==f and m['grid_eligible']=='1']==[name] for f,name in [('sandwich','서브웨이'),('bibimbap','육회비빔밥')])
assert all(m==old[m['menu_key']] for m in M if m['family_id'] not in ('sandwich','bibimbap'))
S=[];I=[];R=[];E=[]
for c in dict.fromkeys(f['display_category'] for f in F):
 fs=[f for f in F if f['display_category']==c];ms=[m for m in M if m['display_category']==c];avail=[f for f in fs if f['grid_available']=='1'];fixed=[f for f in fs if f['is_fixed']=='1'];assert len(fixed)==3 and all(f['grid_available']=='1' for f in fixed)
 counts=collections.Counter(f['exposure_group'] for f in avail);fixedcounts=collections.Counter(f['exposure_group'] for f in fixed);assert max(fixedcounts.values())<=2
 S.append(dict(category=c,families=len(fs),grid_families=len(avail),fixed=len(fixed),active_menus=len(ms),grid_eligible=sum(m['grid_eligible']=='1' for m in ms),search_only=sum(m['grid_eligible']=='0' for m in ms),expand_families=sum(f['expand_enabled']=='1' for f in fs),expand_menus=sum(m['expand_eligible']=='1' for m in ms),matched=sum(bool(m['existing_db_id']) for m in ms),new=sum(not m['existing_db_id'] for m in ms),max_cards=min(12,sum(min(2,n) for n in counts.values()))))
 for f in fs:
  a=[m for m in ms if m['family_id']==f['family_id']];g=[m for m in a if m['grid_eligible']=='1'];e=sorted([m for m in a if m['expand_eligible']=='1'],key=lambda m:int(m['expand_order']));s=[m for m in a if m['grid_eligible']=='0'];assert not e or 2<=len(e)<=4
  reason='주요 변형 선택창' if e else '기존 세부 ID 및 계열 유지; 검색 접근 보존'
  R.append(dict(category=c,family_id=f['family_id'],family_name=f['family_name_ko'],fixed=f['is_fixed'],exposure_group=f['exposure_group'],initial=' / '.join(f"{m['name_ko']}({m['variant_weight']})" for m in g),expand=' / '.join(m['name_ko'] for m in e),search_only=' / '.join(m['name_ko'] for m in s),review=reason))
  for m in e:E.append(dict(family_id=f['family_id'],menu_key=m['menu_key'],name_ko=m['name_ko'],display_order=m['expand_order']))
for m in M:
 I.append(dict(menu_key=m['menu_key'],name_ko=m['name_ko'],family_id=m['family_id'],display_category=m['display_category'],priority=('P1_FIXED' if fam[m['family_id']]['is_fixed']=='1' else 'P2_FAMILY') if m['grid_eligible']=='1' else 'P3_SEARCH',proposed_path=f"images/foods/{m['menu_key']}.webp",status='PENDING',source_url='',license='',attribution=''))
def write(n,rows):
 with (out/(n+'.tsv')).open('w',encoding='utf-8',newline='') as f:
  w=csv.DictWriter(f,fieldnames=list(rows[0]),delimiter='\t',lineterminator='\n');w.writeheader();w.writerows(rows)
for n,r in [('menu_catalog',M),('menu_families',F),('existing_menu_audit',A),('menu_alias_suggestions',L),('catalog_summary',S),('image_worklist',I),('change_audit',audit),('prior_v02_change_audit',prior02),('prior_v03_change_audit',prior),('family_review',R),('expand_candidates',E)]:write(n,r)
md=['# FOOD_CATALOG v0.3.1 — 전수 검수표','', '원본 v0.3 222개 보존 + 서브웨이 1개 신규. 가중치 괄호는 계열 내 조건부 추첨 상대값. 고정은 계열 고정이며 특정 음식 고정이 아님. 검색 전용은 기본/펼치기 미노출이지만 직접 검색 및 제안 가능.','', '| 카테고리 | 계열 | 전체 | 기본 | 검색 전용 | 펼치기 계열 | 기본 화면 최대 |','|---|---:|---:|---:|---:|---:|---:|']
for s in S:md.append('| '+' | '.join(str(s[k]) for k in ['category','families','active_menus','grid_eligible','search_only','expand_families','max_cards'])+' |')
for c in dict.fromkeys(r['category'] for r in R):
 md.extend(['',f'## {c}','','| 계열 | 기본 노출 (가중치) | 펼치기 | 검색 전용 |','|---|---|---|---|'])
 for r in R:
  if r['category']==c:md.append('| '+' | '.join([r['family_name']+(' (고정)' if r['fixed']=='1' else ''),r['initial'] or '—',r['expand'] or '—',r['search_only'] or '—'])+' |')
md.extend(['','## 검수 판단','- 샌드위치 계열은 서브웨이만 기본 노출, 비빔밥 계열은 육회비빔밥만 기본 노출. 두 계열 모두 펼치기 없음. 다른 세부 메뉴는 검색 전용으로 보존.','- 나머지 계열 및 가중치는 v0.3 그대로 유지. 브랜드 예외는 엽떡과 서브웨이.','- 검색 전용 자동 추천 포함 여부, 태그·이유·추천·사진·서버 통합 검증은 미완료.'])
(out/'CATALOG_REVIEW.md').write_text('\n'.join(md)+'\n',encoding='utf-8')
(out/'NEXT_POLICY.md').write_text(policy+'\n\n## v0.3.1 우선 변경 사항\n- 223개/135계열 기준. 샌드위치 기본 후보는 서브웨이만(신규 ID sandwich-05), 비빔밥은 육회비빔밥만. 기존 메뉴 삭제 없이 검색 전용. 두 계열 펼치기 없음. 브랜드 예외는 엽떡과 서브웨이.\n- 펼치기 6계열/17후보, 기본 후보 160개/검색 전용 63개. 21개 고정 계열 유지. 나머지 v0.3 정책 불변. 서브웨이의 구체적인 제품 재료는 추론하지 않는다.\n- 기존 특징 210개 대비 13개 메뉴 추가 작업 필요. 검색 전용 자동 추천 여부 미확정.\n',encoding='utf-8')
(out/'README.md').write_text('# FOOD_CATALOG v0.3.1\n\n원본 v0.3 기반 소규모 수정. 223개/135계열, 기본 160개/검색 전용 63개, 펼치기 6계열 17개. 기존 222개 ID/이름/DB 매핑/계열 보존. 서브웨이는 신규 DB 등록 후보이며 실제 삽입 아님. 각 TSV 및 CATALOG_REVIEW.md는 최신 집계. change_audit.tsv는 이번 변경, prior_v03_change_audit.tsv 및 prior_v02_change_audit.tsv는 이전 기록. build_catalog_v031.py는 원본 v0.3 ZIP 경로를 인자로 받는 재현 스크립트. NEXT_POLICY.md 마지막 절 우선. 태그·이유·추천·사진·서버 미변경.\n',encoding='utf-8')
assert sum(m['grid_eligible']=='1' for m in M)==160 and len(E)==17 and sum(f['expand_enabled']=='1' for f in F)==6
(out/'validation.txt').write_text('PASS: 223 unique IDs/names; original 222 ID/name/DB/family mappings unchanged; other families unchanged; 135 families; 726 DB audit rows; 21 fixed families available; 160 grid / 63 search-only; 6 expand families / 17 candidates; both requested families single grid candidate; all searchable, alias targets and weight/expand relationships valid.\n'+str(S)+'\n',encoding='utf-8')
print(S)
