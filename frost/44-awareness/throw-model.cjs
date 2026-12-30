const fs=require('fs'),sharp=require('sharp')
const els=[],base='res/assets/frosteye/',palette=['182236','344569','6889aa','acdaea','efffff','764328','bc7534','ffd078','431f38','883547','da5350','fff0af','1f939d','72fafa','301c33','ed9b42']
function box(x,y,z,w,h,d,c,rot=0){
 let e={from:[8+x-w/2,y,8+z-d/2],to:[8+x+w/2,y+h,8+z+d/2],faces:{}}
 for(let [i,k] of ['north','south','east','west','up','down'].entries()){
 let t=Array.isArray(c)?c[i]:c,u=(t%4)*4,v=Math.floor(t/4)*4
 e.faces[k]={uv:[u+.1,v+.1,u+3.9,v+3.9],texture:'#skin'}
 }
 if(rot)e.rotation={origin:[8+x,y,8+z],axis:'z',angle:rot}
 els.push(e)
}
// Full tang and central ridge, two stepped cutting edges
box(0,5.75,0,1.26,8.35,.76,[2,2,1,1,3,1])
for(let i of [-1,1]){
 box(.68*i,6.35,0,.68,5.28,.6,i<0?3:2)
 box(.99*i,6.88,0,.32,4.35,.38,i<0?4:3)
 box(.65*i,11.12,0,.39,1.75,.52,i<0?4:3)
 box(.48*i,12.79,0,.28,1.22,.42,i<0?4:3)
 box(0,6.3,i*.42,.32,7.36,.18,i>0?3:1)
 box(0,6.62,i*.53,.13,2.4,.08,12)
 box(0,6.7,i*.59,.12,.65,.06,13)
}
box(0,13.95,0,.73,1.02,.52,[3,2,2,4,4,1])
box(0,14.95,0,.36,.82,.31,4)
box(0,1.26,0,.92,4.45,.94,14)
for(let i=0;i<6;i++)box(0,1.65+i*.62,0,1.1,.42,1.06,[9,8,8,9,10,14])
box(0,5.19,0,1.54,.48,1.32,6)
box(0,5.6,0,3.8,.56,1.21,[6,6,5,5,7,5])
for(let i of [-1,1]){
 box(1.86*i,5.7,0,.54,1.12,.84,7,-22.5*i)
 box(0,5.27,.68*i,1.16,1.16,.22,7)
 box(0,5.46,.83*i,.74,.77,.13,0)
 box(0,5.62,.92*i,.39,.45,.09,13)
 box(.65*i,.39,0,.37,1.06,.7,6)
}
box(0,.15,0,1.38,.38,.72,7)
box(0,1.27,0,1.54,.42,1.08,7)
const pose=(rotation,translation,scale)=>({rotation,translation,scale:[scale,scale,scale]})
fs.writeFileSync(base+'models/item/throwing_knife.json',JSON.stringify({textures:{skin:'frosteye:item/throwing_knife',particle:'#skin'},gui_light:'front',elements:els,display:{gui:pose([12,-24,39],[0,0,0],1.13),firstperson_righthand:pose([0,24,-22],[1,1,0],.85),firstperson_lefthand:pose([0,-24,22],[1,1,0],.85),thirdperson_righthand:pose([0,90,0],[0,3,0],.85),ground:pose([0,0,90],[0,2,0],.52)}},null,1))
let a=Buffer.alloc(32*32*3)
for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let c=palette[(y>>3)*4+(x>>3)],b=(x%8===1?10:0)+(y%8===7?-13:0)+((x*13+y*7)%7-3)
 for(let i=0;i<3;i++)a[(y*32+x)*3+i]=Math.min(255,Math.max(0,parseInt(c.slice(2*i,2*i+2),16)+b))
}
sharp(a,{raw:{width:32,height:32,channels:3}}).png().toFile(base+'textures/item/throwing_knife.png')
console.log(els.length)
