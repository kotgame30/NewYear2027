
const fs=require('node:fs'),zlib=require('node:zlib'),path=require('node:path'),A=require('node:assert/strict');
function nbt(b){
 let p=0; const u=()=>b[p++], i=()=>{const v=b.readInt32BE(p);p+=4;return v}, s=()=>{const n=b.readUInt16BE(p);p+=2;const v=b.toString('utf8',p,p+n);p+=n;return v};
 const array=(count,f)=>Array.from({length:count},f);
 function payload(t){
  let x;switch(t){
   case 1:return b.readInt8(p++);
   case 2:x=b.readInt16BE(p);p+=2;return x;
   case 3:return i();
   case 4:x=b.readBigInt64BE(p);p+=8;return x;
   case 5:x=b.readFloatBE(p);p+=4;return x;
   case 6:x=b.readDoubleBE(p);p+=8;return x;
   case 7:x=i();p+=x;return null;
   case 8:return s();
   case 9:{const t=u(), n=i();return array(n,()=>payload(t))}
   case 10:{const v=Object.create(null);let z;while((z=u())!==0){const k=s();v[k]=payload(z)}return v;}
   case 11:return array(i(),i);
   case 12:return array(i(),()=>payload(4));
   default:throw Error('NBT unsupported '+t+' at '+p);
  }
 }
 const t=u();s();return payload(t);
}
module.exports=nbt;