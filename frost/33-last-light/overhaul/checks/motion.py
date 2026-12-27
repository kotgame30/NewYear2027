"""Audit built clips, not in-memory targets. Report straight-line sole slip per planted interval."""
from pathlib import Path as P
import sys,json
sys.path.insert(0,str(P(__file__).resolve().parents[1]))
from rigging import ZipFile,limbs,unpack,stance,np,strides
def measure(rt,patch):
    result={'stance':[],'rigidClips':0,'jointPoses':0,'maxSegmentChange':0.,'maxHeightChange':0.,'maxLocalAlignmentError':0.}
    with ZipFile(rt/'mods/Nocturne.jar') as old,ZipFile(patch/'Nocturne.jar') as new:
        for i in range(6):
            name=f'assets/fwnocturne/{i}.bin'
            raw=old.read(name);edited=new.read(name)
            if i in (2,3):assert raw==edited
            if i==3:continue
            g,c=unpack(raw);gg,cc=unpack(edited)
            assert c.keys()==cc.keys() and list(g)==list(gg)
            assert all(np.array_equal(g[b],gg[b]) for b in g)
            for k,(n,motion,sockets) in c.items():
                frames,newmotion,anchors=cc[k]
                assert frames==n and np.array_equal(sockets,anchors)
                result['rigidClips']+=1
                if k not in strides.get(i,{}):
                    assert np.array_equal(motion,newmotion)
                    continue
                oldmotion=motion.reshape(n,len(g),3,4)
                pose=newmotion.reshape(n,len(g),3,4)
                length=strides[i][k]
                modified=set()
                for chain in limbs(i):
                    modified.update(chain)
                    idx=[list(g).index(b) for b in chain]
                    before=oldmotion[:,idx];after=pose[:,idx]
                    prev=before[:,:,:3,3];updated=after[:,:,:3,3]
                    seg=np.diff(prev,axis=1);seg2=np.diff(updated,axis=1)
                    error=np.abs(np.linalg.norm(seg,axis=2)-np.linalg.norm(seg2,axis=2))
                    result['maxSegmentChange']=max(result['maxSegmentChange'],float(np.max(error)))
                    local=np.linalg.solve(before[:,:-1,:,:3],seg[...,None])
                    pivot=(after[:,:-1,:,:3]@local)[...,0]
                    result['maxLocalAlignmentError']=max(result['maxLocalAlignmentError'],float(np.max(np.linalg.norm(seg2-pivot,axis=2))))
                    result['jointPoses']+=int(error.size)
                    d,h,_=stance(g[chain[-1]],oldmotion,idx[-1])
                    dd,hh,_=stance(g[chain[-1]],pose,idx[-1])
                    result['maxHeightChange']=max(result['maxHeightChange'],float(np.max(np.abs(h-hh))))
                    # Normalize by the same real distance for both sets of keyframes.
                    # Values describe a prescribed straight stride, not every in-game turn.
                    a=float(np.mean(abs(1-d/length)));b=float(np.mean(abs(1-dd/length)))
                    assert b<a and b<.055,(i,k,chain,b)
                    result['stance'].append(dict(mob=i,clip=k,bone=chain[-1],stride=length,intervals=len(d),old=round(a,6),new=round(b,6)))
                unchanged=[j for j,b in enumerate(g) if b not in modified]
                assert np.array_equal(oldmotion[:,unchanged],pose[:,unchanged])
        for k in ('actions.txt','tips.txt','root.txt','timing.txt','bird.txt','posts.txt','glass.txt'):
            path='assets/fwnocturne/'+k
            assert old.read(path)==new.read(path)
    for k in ('maxSegmentChange','maxHeightChange','maxLocalAlignmentError'):assert result[k]<1e-6,(k,result[k])
    assert len(result['stance'])==36
    for side in ('old','new'):
        result[side+'Mean']=float(np.mean([row[side] for row in result['stance']]))
    return result
if __name__=='__main__':
    result=measure(P(sys.argv[1]),P(sys.argv[2]))
    if len(sys.argv)>3:P(sys.argv[3]).write_text(json.dumps(result,indent=2)+'\n','utf8')
    print('PASS 36 sole tracks, all FX and attack samples unchanged')
    print({k:v for k,v in result.items() if k!='stance'})
