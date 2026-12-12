import unittest, random, json
from collections import Counter
from pathlib import Path
from decision import tally,decide,load_catalog
C=load_catalog()
A,B,H='chicken-03','chicken-02','chicken-04'
Z='pizza-06'

def p(i, own=(), d=(), x=(), submitted=True):return dict(id=i,proposals=list(own),dislikes=list(d),vetoes=list(x),opinion_submitted=submitted)
def t(*ps):return tally(ps,C)
class Tests(unittest.TestCase):
    def test_split(self):
        r=t(p(1,[A]),p(2,[B]),p(3,[H]),p(4,[Z]),p(5,[Z]));self.assertEqual(r['top_families'],['chicken']);self.assertEqual(r['families']['chicken']['support'],3)
    def test_duplicate_family_support(self):
        r=t(p(1,[A,B,H]),p(2,[Z]),p(3,[Z]));self.assertEqual(r['families']['chicken']['support'],1);self.assertEqual(r['top_families'],['pizza'])
    def test_veto(self):
        r=t(p(1,[A]),p(2,[B]),p(3,[Z],x=[A]));self.assertNotIn(A,r['families']['chicken']['menus']);self.assertEqual(r['families']['chicken']['support'],1)
    def test_negative(self):
        r=t(p(1,[A]),p(2,[B],d=[A]),p(3,[Z],d=[A]));self.assertFalse(r['menus'][A]['eligible']);self.assertEqual(r['families']['chicken']['support'],1)
    def test_zero(self):
        r=t(p(1,[A]),p(2,[B],d=[A]),p(3,[H]),p(4,[Z]),p(5,[Z]));self.assertTrue(r['menus'][A]['eligible']);self.assertEqual(r['families']['chicken']['support'],3);self.assertNotIn(A,r['families']['chicken']['top_menus'])
    def test_partial_dislike(self):
        r=t(p(1,[A]),p(2,[B]),p(3,[Z],d=[A]));self.assertEqual(r['families']['chicken']['dislike'],0)
    def test_all_dislike(self):
        r=t(p(1,[A]),p(2,[B]),p(3,[Z],d=[A,B]));self.assertEqual(r['families']['chicken']['net'],1);self.assertEqual(set(r['top_families']),{'chicken','pizza'})
    def test_singleton_same_as_old(self):
        r=t(p(1,[A]),p(2,[A]),p(3,[Z],d=[A]),p(4,[Z]));self.assertEqual(r['top_families'],['pizza'])
    def test_no_proposals(self):self.assertEqual(decide(t(p(1),p(2)))['status'],'FAILED')
    def test_all_veto(self):self.assertEqual(decide(t(p(1,[A],x=[Z]),p(2,[Z],x=[A])))['status'],'FAILED')
    def test_missing(self):
        r=t(p(1,[A]),p(2,[B],submitted=False),p(3,submitted=False));self.assertEqual(r['N'],3);self.assertEqual(r['families']['chicken']['dislike'],0)
    def test_no_exposure_group_merge(self):
        r=t(p(1,['jeyuk-01']),p(2,['bulgogi-01']));self.assertEqual(len(r['families']),2)
    def test_invalid_self_dislike(self):
        with self.assertRaises(ValueError):t(p(1,[A],d=[A]),p(2,[Z]))
    def test_invalid_overlap(self):
        with self.assertRaises(ValueError):t(p(1,[A]),p(2,[Z],d=[A],x=[A]))
    def test_unknown(self):
        with self.assertRaises(ValueError):t(p(1,['unknown']),p(2))
    def test_duplicate_vote(self):
        with self.assertRaises(ValueError):t(p(1,[A,A]),p(2))
    def test_invalid_missing(self):
        with self.assertRaises(ValueError):t(p(1,[A]),p(2,d=[A],submitted=False))
    def test_random_family_not_variant_weighted(self):
        r=t(p(1,[A,B]),p(2,[Z]));rng=random.Random(9);counts=Counter(decide(r,rng)['family'] for _ in range(10000));self.assertTrue(4800<counts['chicken']<5200,counts)
    def test_order_independent(self):
        ps=[p(1,[A,B]),p(2,[Z]),p(3,[H],d=[A])];self.assertEqual(t(*ps),t(*reversed(ps)))
    def test_never_select_veto(self):
        r=t(p(1,[A,B]),p(2,[Z],x=[A]));self.assertTrue(all(decide(r,random.Random(i))['menu']!=A for i in range(100)))
    def test_winner_is_exact_menu(self):
        r=t(p(1,[A]),p(2,[B]),p(3,[B]),p(4,[Z]));self.assertEqual(decide(r)['menu'],B)
    def test_custom_unique(self):
        cc={**C,'local-1':'room:local-1','local-2':'room:local-2'};r=tally([p(1,['local-1']),p(2,['local-2'])],cc);self.assertEqual(len(r['families']),2)
    def test_randomized_invariants(self):
        rng=random.Random(42);ms=[A,B,H,Z,'pasta-03','pasta-07'];
        for _ in range(1000):
            ps=[p(i,rng.sample(ms,rng.randint(0,3))) for i in range(rng.randint(2,12))];orig=set().union(*(set(x['proposals']) for x in ps))
            for q in ps:
                for m in sorted(orig-set(q['proposals'])):
                    v=rng.randrange(4)
                    if v==1:q['dislikes'].append(m)
                    if v==2:q['vetoes'].append(m)
            r=t(*ps);res=decide(r,rng)
            for f in r['families'].values():self.assertTrue(0<=f['net']<=f['support']<=r['N'])
            if res['menu']:self.assertTrue(r['menus'][res['menu']]['eligible']);self.assertIn(res['family'],r['top_families'])
            else:self.assertFalse(any(m['eligible'] for m in r['menus'].values()))
if __name__=='__main__':unittest.main(verbosity=2)
