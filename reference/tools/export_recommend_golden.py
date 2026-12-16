"""Export the reference recommendation results as one compact golden file for the Java port test.

Runs integration_lab_v0.5/recommend.py on each scenario input (results/*_input.json) with the three
configs whose outputs run_integration.py records (basic, all, hybrid_seeded), and writes
app/src/test/resources/recommend/golden.json.gz (gzip: the audit is large). Read-only use of the reference package.

    python3 -I reference/tools/export_recommend_golden.py
"""
import gzip, json, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
LAB = HERE.parent / 'integration_lab_v0.5'
sys.path.insert(0, str(LAB))
from recommend import Catalog, Config, recommend, approved_config  # noqa: E402

OUT = HERE.parent.parent / 'app' / 'src' / 'test' / 'resources' / 'recommend' / 'golden.json.gz'


def compact(r):
    audit = r['candidate_audit']
    return {
        'status': r['status'],
        'original': r['original'],
        'eligible_count': r['eligible_count'],
        'groups': r['groups'],
        'unselected_reasons': r['unselected_reasons'],
        'unconfirmed_strong_tags': r['unconfirmed_strong_tags'],
        'notice': r['notice'],
        # Every menu's exclusion reasons and score, so a wrong filter shows even when it changes no card.
        'audit': {m: [a['score'], a['strong_people'], a['unknown_people'], a['positive_people'],
                      a['family_exception'], a['excluded']] for m, a in audit.items()},
    }


def main():
    c = Catalog()
    cases = []
    for f in sorted((LAB / 'results').glob('*_input.json')):
        name = f.stem.removesuffix('_input')
        people = json.loads(f.read_text(encoding='utf-8'))['people']
        runs = {}
        for label, cfg in [('basic', Config()), ('all', Config(search_only=True)),
                           ('hybrid_seeded', approved_config(name))]:
            runs[label] = compact(recommend(c, people, cfg))
        cases.append({'name': name, 'people': people, 'runs': runs})
    text = json.dumps({'source': 'reference/integration_lab_v0.5/recommend.py', 'cases': cases},
                      ensure_ascii=False, separators=(',', ':'))
    OUT.write_bytes(gzip.compress(text.encode('utf-8'), mtime=0))
    print(len(cases), 'cases ->', OUT)


if __name__ == '__main__':
    main()
