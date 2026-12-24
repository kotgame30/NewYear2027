"""Check the materialized P01 data offline. Optional --qa <root> also corrupts in-memory copies of events."""
import argparse
from copy import deepcopy
import json
from pathlib import Path
import tempfile
import unittest

import report
import verify

BASE = report.AUDIT
SNAPSHOT = json.loads((BASE / 'results.json').read_bytes())
OBSERVATIONS = None


def xp_run(data, live=False):
    return {'_run':{'label':data['label']}, ('liveXp' if live else 'deathXp'):data['kills' if live else 'deaths']}


class Snapshot(unittest.TestCase):
    def test_tables(self):
        tables = report.validate(SNAPSHOT)
        self.assertEqual(len(tables['coverage']),127)
        self.assertEqual(len(tables['mods']),24)
        self.assertEqual(len(tables['legacy']),16)
        self.assertEqual(len(tables['choices']),8)
        self.assertEqual(len(tables['special']),16)

    def test_xp(self):
        xp = SNAPSHOT['experience']
        for before in ('before','after'):
            for run in xp[before].values():
                verify.check_finishes(xp_run(run), before=='after')
            verify.live_kills(xp_run(xp['live'][before],True), before=='after')
        for side in ('before','after'):
            broken = deepcopy(xp_run(xp[side]['pilot']))
            broken['deathXp'][0]['orbs'] += 1
            with self.assertRaises(ValueError):
                verify.check_finishes(broken,side=='after')
        double = deepcopy(xp_run(xp['live']['after'],True))
        double['liveXp'][-1]['events'] = 2
        with self.assertRaises(ValueError):
            verify.live_kills(double,True)
        with self.assertRaises(ValueError):
            verify.check_finishes(xp_run(xp['before']['control']),True)

    def test_profiles(self):
        for k,r in SNAPSHOT['profiles'].items():
            guarded = SNAPSHOT['pins']['profiles'][k]['guard']
            self.assertEqual(r['owner']['levels'],verify.CAPS)
            self.assertEqual(r['owner']['machine'],[0]*16 if guarded else verify.CAPS)
            self.assertEqual(r['robot']['axeSpeed'],10 if guarded else 13)
            for u in r['ui']:
                self.assertEqual(u['remaining'],48)
                self.assertEqual(u['ranks'],[1]*16)
                self.assertEqual(u['repeat'],2)
                self.assertTrue(u['serverRanks'])
                self.assertEqual(u['geometry'],[373,83] if u['scale'][0]==454 else [404,104])
            config = SNAPSHOT['pins']['profiles'][k]
            main = int('VhIOvcXP' not in config['both'] or bool(config.get('config')))
            self.assertEqual([v['ally'] for v in r['sweep']],[main,0])
        self.assertEqual([v['after'] for v in SNAPSHOT['transition']],[1,4,4,4])
        for r in SNAPSHOT['transition']:
            self.assertEqual(r['otherAfter'],0)
            self.assertEqual(r['ranks'],SNAPSHOT['transition'][0]['ranks'])
        self.assertEqual(SNAPSHOT['transition'][1]['gains'],[1,1,1])
        self.assertTrue(all(not any(v['gains']) for v in SNAPSHOT['transition'][2:]))

    def test_broken_snapshot(self):
        for problem in ['rank','ui','confirmation','saved','geometry','profile','pin','mapping','guard']:
            data=deepcopy(SNAPSHOT)
            if problem=='rank':
                data['profiles']['orig']['ui'][0]['ranks'][3]=2
            elif problem=='ui':
                data['profiles']['control']['ui'].pop()
            elif problem=='confirmation':
                data['profiles']['orig']['ui'][0]['serverRanks']=False
            elif problem=='saved':
                data['profiles']['guard']['saveCheck']['levels'][2]=0
            elif problem=='geometry':
                data['experience']['ui'][1]['geometry']=[400,100]
            elif problem=='profile':
                del data['profiles']['dual']
            elif problem=='mapping':
                data['keys']['combat'].pop('key.keyboard.x')
            elif problem=='pin':
                data['pins']['packages']['VhIOvcXP']['sha512']='0'*128
            else:
                data['profiles']['pilot']['robot']['active']=True
            with self.assertRaises(ValueError,msg=problem):
                report.validate(data)

    def test_drills(self):
        self.assertEqual(len(SNAPSHOT['drills']),4)
        for group in SNAPSHOT['drills'].values():
            verify.drills(dict(pair=group['outcomes'],_run=group['run'],pairedHit=group['hits'],next=group['geometry']))
        with self.assertRaises(ValueError):
            verify.drills(dict(pair=group['outcomes'][1:]))

    def test_books(self):
        for v in SNAPSHOT['books'].values():
            send=dict(folio=v['folio'],_run=v['sessions'][0])
            read=dict(readback=v['readback'],_run=v['sessions'][1])
            self.assertEqual(verify.folios(send,read),v)
            for x in ('single','noFreeRanks','privateSeal','paused'):
                altered=deepcopy(send)
                altered['folio'][1][x]=False
                with self.assertRaises(ValueError):
                    verify.folios(altered,read)
            altered=deepcopy(read)
            altered['readback'][0]['known'][2]=True
            with self.assertRaises(ValueError):
                verify.folios(send,altered)

    def test_incomplete(self):
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp)/'attempt.log'
            for text in ('P01 END attempt','All dimensions are saved',
                         'P01 END attempt\nP01 FAIL\nAll dimensions are saved'):
                file.write_text(text,'utf8')
                with self.assertRaisesRegex(ValueError,'did not complete'):
                    verify.recorded(Path(tmp), '.', 'attempt')


class Raw(unittest.TestCase):
    def setUp(self):
        if OBSERVATIONS is None:
            self.skipTest('Raw QA folder not supplied')

    def test_controlled_changes(self):
        for k in ('control','pilot','combat'):
            run=SNAPSHOT['profiles'][k]
            raw=verify.recorded(OBSERVATIONS,'srv-'+k,run['server']['label'])
            settings=SNAPSHOT['pins']['profiles'][k]
            verify.skills(raw,settings)
            for key,prop in [('persistence','duplicate'), ('create','active'), ('private','sameMarks')]:
                bad=deepcopy(raw)
                bad[key][0][prop]=not bad[key][0][prop]
                with self.assertRaises(ValueError):
                    verify.skills(bad,settings)
            for ui in run['ui']:
                view=verify.recorded(OBSERVATIONS,'ui-'+k,ui['label'])
                observed=verify.interface(view)
                for field in ('ranks','remaining','repeat','scale','geometry','serverRanks'):
                    self.assertEqual(observed[field],ui[field],field)
                for key in ('extra-input','packet','layout','authoritative'):
                    bad=deepcopy(view)
                    if key=='extra-input':
                        bad[key]=[{}]
                    elif key=='packet':
                        next(p for p in bad[key] if p['phase']=='repeat')['points']-=1
                    elif key=='layout':
                        bad[key][0]['w']+=1
                    else:
                        bad[key]=[]
                    with self.assertRaises(ValueError):
                        verify.interface(bad)


if __name__ == '__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('--qa',type=Path)
    OBSERVATIONS=args.parse_args().qa
    unittest.main(argv=['selftest'],verbosity=2)
