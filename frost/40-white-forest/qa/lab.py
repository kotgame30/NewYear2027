"""Build the optional QA jars and routes in an empty directory outside the repo.
Pass a 0.9.13 setup as --base, and the newly compiled artifacts as --stage.
Never copy the output of this script to an installer or a live server.
"""
from pathlib import Path
import sys, argparse, json, os, tempfile, subprocess
QA=Path(__file__).resolve().parent
sys.path.insert(0,str(QA.parent/'tools'))
from build import classpath,entries,write
from relief import SITE,trail

def compile_test(args,mod,groups):
    with tempfile.TemporaryDirectory(dir=args.out)as temp:
        wd=Path(temp)
        opts=wd/'args'
        libs=[str((args.stage/f).resolve().as_posix())for f in ('Snowroot.jar','Rimewild.jar','FrostWitch.jar')]
        libs.append(classpath(args))
        files=[f for g in groups for f in (QA/g).glob('*.java')]
        opts.write_text('-cp "'+os.pathsep.join(libs)+'"\n'+'\n'.join('"'+f.as_posix()+'"'for f in sorted(files)),'utf8')
        subprocess.run([args.javac,'--release','21','-proc:none','-encoding','UTF-8','-d',wd/'classes','@'+str(opts)],check=True)
        data=entries(wd/'classes')
        data['META-INF/neoforge.mods.toml']=('modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All Rights Reserved"\n'
                '[[mods]]\nmodId="'+mod.lower()+'"\nversion="1.0"\ndisplayName="Private QA '+mod+'"\n').encode()
        write(args.out/(mod+'.jar'),data)
def routes(out):
    def world(v):
        return [float(a)+b for a,b in zip(v,SITE['origin'])]
    for key in ('steps','march'):
        path=[('switchback'if key=='steps'else '-',x+.5,y,z+.5)for x,z,y,dx,dz in reversed(trail())]
        if key=='march':path[0]=('trailhead',*path[0][1:])
        for line in (QA/'routes'/(key+'.txt')).read_text().splitlines():
            label,*v=line.split()
            path.append((label,*world(v)))
        (out/(key+'.txt')).write_text(''.join(' '.join(map(str,row))+'\n' for row in path),'ascii')
    cameras=json.loads((QA/'routes/cameras.json').read_text('utf8'))
    field=json.loads((QA/'routes/peaks.json').read_text('utf8'))
    for k in ['03','05','06','07','08','22','10','11','25','26','27','14','15']:
        source=next(name for name in cameras if name==k or name.startswith(k))
        eye,aim,fov,ticks=cameras[source]
        field[k]=[world(eye),world(aim),fov,ticks]
    (out/'views.txt').write_text(''.join(' '.join(map(str,[k,*p,*a,d,t]))+'\n'for k,(p,a,d,t) in field.items()),'ascii')
    (out/'shots').mkdir()
    (out/'battle-shots').mkdir()
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('kind',choices=['survey','client'])
    parser.add_argument('--out',type=Path,required=True)
    parser.add_argument('--stage',type=Path)
    for k in ('libraries','base'):parser.add_argument('--'+k,type=Path,required=True)
    parser.add_argument('--minecraft',type=Path,default=Path(os.environ.get('APPDATA','.'))/'.minecraft')
    parser.add_argument('--javac',default='javac')
    a=parser.parse_args()
    if a.kind=='client'and not a.stage:parser.error('Client checks require --stage')
    if a.kind=='survey':a.stage=a.base
    a.out.mkdir(parents=True,exist_ok=False)
    if a.kind=='survey':compile_test(a,'ForestSurvey',['terrain'])
    else:
        compile_test(a,'ForestProof',['client','march'])
        routes(a.out)
if __name__=='__main__':main()
