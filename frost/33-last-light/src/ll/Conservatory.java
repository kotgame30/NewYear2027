package fw.ll;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static fw.ll.Nocturne.*;

/** Optional upper gallery. Each plate can be played once, by any party member, in any order.
 * Only per-visit progress lives on the scoreboard. A failed timing never closes the main route. */
final class Conservatory {
    static final Vec3[] beds={new Vec3(2154.5,150,-2815.5),new Vec3(2168.5,150,-2812.5),new Vec3(2182.5,150,-2815.5)};
    static final int[] periods={92,78,66};
    static final String[] petals={"sunWest","sunSouth","sunEast"};
    static final String OBJ="llglass";
    private static final WeakHashMap<ServerPlayer,Guide> visitors=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,Conservatory> worlds=new WeakHashMap<>();
    private static final class Guide {
        String last="";
        long until,ambient,steamHit=-100,inBoiler=Long.MAX_VALUE;
        boolean crouching;
        double height;
    }
    private int vent,heat,left,right,solved;
    // The W11 discharge stops all auxiliary vents. A full hiss must precede each hit.
    private static final Vec3[] vents={new Vec3(2127.5,103.04,-2840.5),new Vec3(2133.5,103.04,-2833.5),new Vec3(2134.5,103.04,-2845.5)};
    final long[] warned={-100,-100,-100};
    long lastPulse=-1;
    private void pressure(ServerLevel w){
        long now=w.getGameTime();
        if(get(w,OBJ,"drain")>0||get(w,OBJ,"purge")>0||lastPulse!=now-1){
            Arrays.fill(warned,-100);
            lastPulse=now;return;
        }
        lastPulse=now;
        if(get(w,OBJ,"clock")==6&&w.players().stream().anyMatch(p->near(p,2112.5,103,-2821.5,14)))
            Chimes.cue(w,new Vec3(2112.5,103.5,-2821.5),"whistle",.72f,1);
        if(heat==0)return;
        for(int i=0;i<vents.length;i++){
            int t=Math.floorMod(now-i*33,100);
            if(t>36)continue;
            Vec3 v=vents[i];
            if(w.players().stream().noneMatch(p->p.distanceToSqr(v)<16*16))continue;
            if(t==0){warned[i]=now;Chimes.cue(w,v,"whistle",.56f,1);}
            if(now-warned[i]!=t)continue;
            boolean hot=t>=24;
            if(t%3==0)w.sendParticles(hot?net.minecraft.core.particles.ParticleTypes.CLOUD:net.minecraft.core.particles.ParticleTypes.SMOKE,
                v.x,v.y+(hot?.43:.11),v.z,hot?6:2,i==0?.48:.12,hot?.24:.04,i==0?.12:.48,hot?.05:.01);
            if(!hot)continue;
            for(var p:w.players()){
                if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.isPassenger()||!p.getTags().contains("aurora_init"))continue;
                double x=Math.abs(p.getX()-v.x),z=Math.abs(p.getZ()-v.z),h=p.getY()-v.y;
                if(h<-.1||h>.69||x>(i==0?1.31:.42)||z>(i==0?.42:1.31))continue;
                var g=visitors.get(p);
                if(g==null||g.steamHit>=warned[i]||g.inBoiler>now-24)continue;
                g.steamHit=now;
                boolean hurt=p.hurt(w.damageSources().hotFloor(),2);
                if(QA)System.out.println("D03 STEAM vent="+i+" phase="+t+" hurt="+hurt);
            }
        }
    }
    private Conservatory(ServerLevel w){
        vent=get(w,OBJ,"vent");heat=get(w,OBJ,"heat");
        left=get(w,OBJ,"mirror1");right=get(w,OBJ,"mirror2");solved=get(w,OBJ,"solved");
    }
    static void register(){NeoForge.EVENT_BUS.addListener(Conservatory::tick);}
    static boolean window(long now,int i){
        int n=periods[i],f=Math.floorMod(now,n);
        return f<12||f>=n-12;
    }
    static int aligned(ServerLevel w){
        return get(w,OBJ,petals[0])+get(w,OBJ,petals[1])+get(w,OBJ,petals[2]);
    }
    static void hint(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal(text),true);
    }
    static void note(ServerPlayer p,Guide g,long now,String text){
        if(now<g.until||g.last.equals(text)&&now<g.until+145)return;
        hint(p,text);g.until=now+68;g.last=text;
    }
    static boolean near(ServerPlayer p,double x,double y,double z,double r){return p.distanceToSqr(x,y,z)<r*r;}
    private static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel w)||w!=w.getServer().overworld()||w.players().isEmpty()||get(w,OBJ,"nocturne")!=1)return;
        long now=w.getGameTime();
        Conservatory room=null;
        for(var p:w.players()){
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||!Zone.in(p.blockPosition()))continue;
            if(room==null){
                room=worlds.computeIfAbsent(w,Conservatory::new);
                room.mechanisms(w);
                room.pressure(w);
            }
            Guide g=visitors.computeIfAbsent(p,key->new Guide());
            if(near(p,2129,103,-2841,23))g.inBoiler=Math.min(g.inBoiler,now);else g.inBoiler=Long.MAX_VALUE;
            if(p.getY()>148&&p.getY()<152&&p.getZ()>-2823)room.gallery(w,p,g,now);
            if(Math.abs(g.height-p.getY())>30&&g.height!=0&&near(p,2195.5,p.getY(),-2831.5,3)){
                Chimes.local(p,"lift",.62f,p.getY()>130?1.15f:.83f);
                g.until=now+12;
            }
            g.height=p.getY();g.crouching=p.isShiftKeyDown();
            if(now%10==0)room.signs(w,p,g,now);
        }
    }
    private void mechanisms(ServerLevel w){
        int round=fw.trials.Returns.round(w,fw.trials.Dungeon.GLASS);
        if(get(w,OBJ,"sunRound")!=round){
            for(String flag:petals)set(w,OBJ,flag,0);
            set(w,OBJ,"sunRound",round);
        }
        int cleared=get(w,"llposts","cleared");
        if(get(w,OBJ,"bloom")!=cleared)set(w,OBJ,"bloom",cleared);
        int v=get(w,OBJ,"vent"),h=get(w,OBJ,"heat"),a=get(w,OBJ,"mirror1"),b=get(w,OBJ,"mirror2"),s=get(w,OBJ,"solved");
        if(vent==0&&v==1)Chimes.cue(w,new Vec3(2255.28,147.27,-2839.82),"ratchet",.87f,1);
        if(heat==0&&h==1)Chimes.cue(w,new Vec3(2122.5,104,-2847),"furnace",1,.94f);
        if(h==1&&(a!=left||b!=right))Chimes.cue(w,new Vec3(2234,b!=right?106:104,b!=right?-2832:-2822),"rack",.7f,b!=right?.87f:1.13f);
        if(solved==0&&s==1)Chimes.cue(w,new Vec3(2243,106,-2832),"bloom",1.14f,.87f);
        vent=v;heat=h;left=a;right=b;solved=s;
    }
    private void gallery(ServerLevel w,ServerPlayer p,Guide g,long now){
        for(int i=0;i<3;i++){
            double d=p.position().distanceToSqr(beds[i]);
            if(d>11||get(w,OBJ,petals[i])!=0)continue;
            if(d>1.55){note(p,g,now,"Встань в розетку под стеклянным бутоном");return;}
            boolean open=window(now,i);
            if(p.isShiftKeyDown()&&!g.crouching&&p.onGround()&&!p.isPassenger()&&!p.getAbilities().flying){
                g.until=now+40;
                if(!open){
                    hint(p,"Рано · отпусти приседание и дождись белой дуги");
                    Chimes.local(p,"rack",.32f,.68f);return;
                }
                set(w,OBJ,petals[i],1);
                int n=aligned(w);
                Chimes.cue(w,beds[i],"bloom",.91f,.86f+.12f*i);
                hint(p,n==3?"Три бутона раскрылись · свет сорвёт первую смену фазы":"Свет пойман · "+n+" из 3 · ищи следующий бутон на балконе");
                if(QA)System.out.println("D03 PETAL "+i+" total="+n+" time="+now);
                return;
            }
            if(Math.floorMod(now,periods[i])==periods[i]-12)Chimes.local(p,"bloom",.32f,1.42f);
            if(now%5==0)hint(p,open?"◆ Сейчас · присядь!":"◇ Дождись белой дуги · затем присядь");
            return;
        }
    }
    private void signs(ServerLevel w,ServerPlayer p,Guide g,long now){
        double x=p.getX(),y=p.getY(),z=p.getZ();
        if(y>63&&y<80&&p.getTags().contains("aurora_arena")){
            if(get(w,"llposts","cleared")==1)note(p,g,now,"К южной арке · присядь на выходе");
            return;
        }
        if(now>=g.ambient&&p.getTags().contains("aurora_init")){
            Chimes.local(p,y>126||y<85?"dome":"pipe",.19f,(float)(.9+.03*Math.floorMod(now/10,7)));
            g.ambient=now+280+Math.floorMod(p.getId()*31,87);
        }
        if(now<g.until)return;
        // The beam and the moving detents teach the workshop. Do not solve it on the HUD.
        if(near(p,2168.5,141,-2807,6))note(p,g,now,"Оранжерея последнего света · под стеклом тянутся корни мёртвого дерева");
        else if(near(p,2168.5,141,-2840,6)&&aligned(w)<3)note(p,g,now,"На балконе спят три зимних бутона");
        else if(near(p,2195.5,141,-2831.5,3))note(p,g,now,vent==1?"Лифт готов · присядь в центре":"Лифт обесточен · нужна вентиляция питомника");
        else if(near(p,2256,146,-2838,3)&&vent==1)note(p,g,now,"Жалюзи открылись · лифт снова работает");
        else if(near(p,2195.5,103,-2831.5,3)&&heat==0)note(p,g,now,"Лёд запечатал проход в мастерскую · котельная на западе");
        else if(near(p,2126,103,-2846,4)&&heat==1)note(p,g,now,"Лёд у лифта оттаял");
        else if(near(p,2110,103,-2827,4)&&heat==1&&get(w,OBJ,"purge")==0&&get(w,OBJ,"drain")==0)note(p,g,now,"Паровая линия · крути привод и следуй за бегущим огнём");
        else if(near(p,2202.5,103,-2831.5,2)&&solved==1)note(p,g,now,"Срез к воротам · присядь");
    }
}
