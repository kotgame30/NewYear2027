"""Pin every before/after pair to an actual in-game shot and the same camera plan."""
from common import *
import re,csv,math
from PIL import Image,ImageStat
from telemetry import source
from verify import digest

def report(before='baseline4',after='viewsCourt'):
    plan={r[0]:r[1:]for f in ('shots.csv','study.csv')for r in csv.reader((HERE/f).read_text('utf8').splitlines())if r}
    assert len(plan)==70
    records={};summary={};issues={}
    for tag in (before,after):
        log=source(tag)
        assert 'LYS DONE'in log and 'All dimensions are saved'in log
        assert 'NORTH aborting'not in log and 'NORTH GLASS paused'not in log
        issues[tag]=sorted(s.split(']: ')[-1]for s in log.splitlines()if '/ERROR]'in s or '/FATAL]'in s)
        shots=re.findall(r'^LYS SHOT (\w+) \(([^)]+)\) fps=(\d+)$',log,re.M)
        assert [s[0]for s in shots]==list(plan)
        summary[tag]=dict(log_sha256=digest((RUN/(tag+'.log')).read_bytes()),captures=len(shots))
        for key,pos,fps in shots:
            xyz=[float(x)for x in pos.split(',')]
            expected=[float(x)for x in plan[key][:3]]
            assert math.dist(xyz,expected)<1.e-4,(tag,key,xyz,expected)
            path=RUN/tag/(key+'.png')
            assert path.stat().st_size>10000
            with Image.open(path)as im:
                assert im.size==(1280,720)
                stats=ImageStat.Stat(im.convert('L'))
                assert stats.stddev[0]>9 and 7<stats.mean[0]<249,(tag,key,stats.mean)
            values=dict(measured_xyz=xyz,mean_luma=round(stats.mean[0],3),
                        sd_luma=round(stats.stddev[0],3),sha256=digest(path.read_bytes()))
            row=records.setdefault(key,dict(yaw=float(plan[key][3]),pitch=float(plan[key][4])))
            row[tag]=values
    equal=[]
    for key,row in records.items():
        assert row[before]['measured_xyz']==row[after]['measured_xyz']
        if row[before]['sha256']==row[after]['sha256']:equal.append(key)
    # Keep upstream problems in the report even if they are common to both.
    assert not set(issues[after])-set(issues[before]),'new client error'
    out=dict(versions=summary,client_errors=issues,same_png=equal,angles='requested camera values in degrees',positions='measured client feet positions',pairs=records)
    (RUN/'photos.json').write_text(json.dumps(out,indent=2)+'\n','ascii')
    print('PASS',len(plan),'calibrated pairs at the planned client coordinates. Identical images',equal)
if __name__=='__main__':report(*sys.argv[1:])
