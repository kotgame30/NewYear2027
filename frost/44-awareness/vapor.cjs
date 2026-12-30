// Bake billowing smoke from a warped density field. Four distinct soft alpha sprites.
const sharp=require("sharp"),N=256,b=Buffer.alloc(N*N*16)
const sat=x=>Math.max(0,Math.min(1,x)),sm=x=>sat(x)**2*(3-2*sat(x))
function h(x,y){let s=Math.imul(x,73856093)^Math.imul(y,19349663);s=Math.imul(s^s>>>16,0x45d9f3b);return ((s^s>>>16)>>>0)/4294967296}
function noise(x,y){let a=Math.floor(x),c=Math.floor(y),u=sm(x-a),v=sm(y-c);return (1-v)*((1-u)*h(a,c)+u*h(a+1,c))+v*((1-u)*h(a,c+1)+u*h(a+1,c+1))}
function field(x,y){let u=x+.35*(noise(3*x,3*y)-.5),v=y+.35*(noise(3*y,3*x+9)-.5),f=0;for(let i=0,k=2.7,w=.55;i<7;i++,k*=2.1,w*=.51)f+=w*noise(u*k,v*k);return f}
for(let j=0;j<4;j++)for(let y=0;y<N;y++)for(let x=0;x<N;x++){
 let X=x/128-1,Y=y/128-1,r=Math.hypot(X,Y),u=X+j*15+9,v=Y+81,d=field(u,v)
 let a=sm((.73-r+.65*(d-.48))/.37+.42)*sm((.99-r)*7)*(.48+.52*d)
 let c=Math.round(255*sat(.5+.48*d+.76*(d-field(u-.055,v-.075))-.10*Y))
 let i=4*((y+(j>>1)*N)*512+x+(j%2)*N);b[i]=b[i+1]=b[i+2]=c;b[i+3]=Math.round(255*a)
}
sharp(b,{raw:{width:512,height:512,channels:4}}).png().toFile('vapor.png')
