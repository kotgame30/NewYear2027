// Short detection SFX: rising metallic scrape with damped, inharmonic bell tail.
const fs=require('fs'),N=44100,b=Buffer.alloc(N*2);let seed=32,prev=0
for(let i=0;i<N;i++){
 const t=i/N,w=Math.PI*2,tap=t-.085
 seed=seed*16807%2147483647
 let n=seed/1073741824-1
 let x=(n-prev)*.13*Math.exp(-32*t)+.18*Math.sin(w*(390*t+3920*t*t))*Math.exp(-((t-.05)**2)/.0012)
 prev=n
 if(tap>=0)for(let [f,a,k] of [[1090,.48,7],[1764,.22,10],[2770,.13,15],[610,.29,14],[3660,.05,30]]){
 x+=a*Math.sin(w*(f*tap+3*(1-Math.exp(-45*tap))))*Math.min(1,tap*330)*Math.exp(-k*tap)
 }
 b.writeInt16LE(Math.round(27200*Math.tanh(x)*Math.min(1,t*900,(1-t)*10)),2*i)
}
fs.writeFileSync(process.argv[2],b)
