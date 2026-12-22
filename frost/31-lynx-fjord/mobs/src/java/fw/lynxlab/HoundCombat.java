package fw.lynxlab;
enum HoundCombat {
 BITE("bite",5f,9,5,18,24,27),
 DASH("dash",7.5f,18,11,27,36,40);
 final String clip;final float damage;final int contact,lock,done,hitCooldown,missCooldown;
 HoundCombat(String clip,float damage,int contact,int lock,int done,int hitCooldown,int missCooldown){
   this.clip=clip;this.damage=damage;this.contact=contact;this.lock=lock;this.done=done;
   this.hitCooldown=hitCooldown;this.missCooldown=missCooldown;
 }
 static HoundCombat forClip(String s){return "bite".equals(s)?BITE:"dash".equals(s)?DASH:null;}
 static HoundCombat choose(double d){return d<=1.65?BITE:d>2.05&&d<=4.5?DASH:null;}
 double step(int t){
   if(this==BITE)return t<6?.026:t<=9?.116:t<15?-.055:0;
   return t<11?.012:t<=15?.195:t<=18?.39:t<=23?.117:t<=26?.035:0;
 }
 double rise(int t){
   if(this==BITE||t<11||t>20)return 0;
   return .32*Math.sin((t-11)*Math.PI/9);
 }
 boolean clearAt(int t,boolean spent,boolean wall,boolean visible,boolean mouthClear){
   return t==contact&&!spent&&!wall&&visible&&mouthClear;
 }
 static boolean damaged(boolean success,float before,float after){return success&&after<before;}
 boolean contact(double x,double y,double z,double fx,double fz){
   double f=x*fx+z*fz,side=Math.abs(x*fz-z*fx);
   return f>=-.04&&f<=(this==BITE?1.37:1.28)&&side<=(this==BITE?.64:.78)&&Math.abs(y)<1.17;
 }
 boolean swept(double x,double y,double z,double sx,double sz,double fx,double fz){
   for(int i=0;i<=4;i++)if(contact(x-sx*i/4,y,z-sz*i/4,fx,fz))return true;
   return false;
 }
}
