// Compare the native skill costs, prerequisites and clip order against the ported data.
// Run with --write only when deliberately updating the generated catalogue.
const fs=require('node:fs'), u=__dirname+'/', p=u+'..', d=p+'/src/fw/aware/', utf='utf8';
const T=Object.fromEntries(JSON.parse(fs.readFileSync(p+'/res/assets/frosteye/textures/skills/tree.json',utf)).map(x=>[x.nativeIndex,x]));
const obj=JSON.parse(fs.readFileSync(u+'tuning.json',utf)), list=obj.all;
const fx=JSON.parse(fs.readFileSync(u+'Magic-FX-47.json',utf));
const ext=[0,3,5,8,106,107],ids=[...Array(36)].map((_,i)=>40+i).concat([152,153,154,155,156,157,158],ext);
const Q=JSON.stringify, arr=x=>JSON.stringify(x).replaceAll('[','{').replaceAll(']','}');
let txt='package fw.aware;\n\n/** Server rules extracted from the approved Atlas. Keys, not display indices, are saved. */\nfinal class Arcana {\n';
txt+=' static final String[] SCHOOL='+arr(Object.values(obj.magic).map(x=>x[0]))+', BONUS='+arr(Object.values(obj.magic).map(x=>x[2]))+';\n';
txt+=' static final int[] TRACKED='+arr(ids)+';\n';
txt+=' static final int[] ACTIVE='+arr(ids.filter(i=>['active','attack'].includes(T[i].type)))+';\n';
txt+=' static final int[] CLIPS='+arr(fx.list.map(x=>ids.find(i=>T[i].name===x.name||list[i].mastery?.title===x.name)??-1))+';\n';
txt+=' record Spell(int id,String key,String name,int school,String type,int price,int prep,int cooldown,int group,int range,int[] costs,int gate,int[][] needs,int[][] extra){}\n';
txt+=' static final Spell[] spells=new Spell[159];\n static void add(Spell s){spells[s.id]=s;}\n static {\n';
for(let i of ids){
 const s=list[i],t=T[i],b=s.rankData?.[0]??{},m=s.mastery,key=s.id;
 if(t.req.length>1)throw Error('More than one route '+i);
 const school=m?[1,1,0,2,3,4,5][i-152]:t.school;
 const group=m?[24,0,120,120,24,24,120][i-152]:s.group==='defense'?120:s.group==='assault'?24:0;
 const vals=[i,Q(key),Q(s.name),school,Q(t.type),m?.mana??b.mana??0,i===152?7:(b.prepMs??0)/50,m?m.cd*20:(b.cooldownMs??0)/50,group,m?[3,0,6,6,10,9,10][i-152]:b.range??0,'new int[]'+arr(t.cost),t.gate,'new int[][]'+arr(t.req[0]||[]),'new int[][]'+arr(t.extra||[])];
 txt+='  add(new Spell('+vals.join(',')+'));\n';
}
txt+=' }\n static Spell at(int i){return i>=0&&i<spells.length?spells[i]:null;}\n static boolean managed(int i){return at(i)!=null;}\n static boolean magic(int i){return i>=40&&i<=75||i>=152&&i<=158;}\n static boolean attack(int i){return i==42||i==48||i==60||i==66;}\n static boolean active(int i){return magic(i)&&(attack(i)||at(i).type.equals("active"));}\n static int clip(int id){for(int i=0;i<CLIPS.length;i++)if(CLIPS[i]==id)return i;return -1;}\n static String[] keys(){return java.util.Arrays.stream(ACTIVE).mapToObj(i->at(i).key).toArray(String[]::new);}\n}\n';
if(!ids.every(i=>T[i].name===list[i].name)||ids.length!==49||fx.list.length!==43)throw Error('Missing or inconsistent record');
if(process.argv.includes('--write'))fs.writeFileSync(d+'Arcana.java',txt);
else if(fs.readFileSync(d+'Arcana.java',utf).replaceAll('\r\n','\n').trim()!==txt.trim())throw Error('Arcana.java and the tuning table differ');
console.log('Arcana OK. 36 skills, 7 specializations, 6 linked prerequisites, '+fx.list.length+' clips.');
