package fw.market;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Two real pull handles on the ice crossing. The flags belong to the stops,
 * not players. No reserved seats, summoning, global marker or paid skip. */
final class Semaphore {
    static final int LOW=0,RAISED=1,COMING=2,DOCKED=3,QUEUED=4,CLOSED=5;
    private static final String FLAGS="roadBells";
    private static final String[] DOCK={"yeti","walrus"};
    private static final String[] SIDE={"west","east"};
    private static final long LIFE=20*60*6;
    private final long[] seen={0,0};
    private final long[] pressed={-400,-400};
    private final int[] state={-1,-1};
    private boolean restored;

    static int index(String name){return "yeti".equals(name)?0:"walrus".equals(name)?1:-1;}
    static BlockPos base(SiteFrame f){return f.id().equals("yeti")?f.local(11,0,2):f.local(4,0,-3);}
    static boolean handle(SiteFrame f,BlockPos pos,BlockState block){
        if(f==null||!f.mode().equals("build")||!NorthHouses.street(f.design())||index(f.id())<0)return false;
        var a=base(f);
        return (a.equals(pos)&&block.is(Blocks.DEEPSLATE_BRICKS))||
            (a.above().equals(pos)&&block.is(f.id().equals("yeti")?Blocks.LANTERN:Blocks.STRIPPED_SPRUCE_LOG));
    }
    private static SiteFrame access(Course c,int i){
        var f=SiteBook.moved(DOCK[i]);
        if(f==null||!f.mode().equals("build")||!NorthHouses.street(f.design())||!SiteBook.visible(f.id()))return null;
        var pt=c.at(c.start(i));
        double dist=Vec3.atCenterOf(base(f)).distanceTo(pt.pos());
        return dist>=6&&dist<=72?f:null;
    }
    static boolean paired(Course c){
        return c!=null&&access(c,0)!=null&&access(c,1)!=null&&c.second>=164&&c.length-c.second>=164;
    }
    private static CompoundTag read(){return Ledger.data().getCompound(FLAGS);}
    private static long now(){return Ledger.now();}
    private static void write(CompoundTag t){
        Ledger.data().put(FLAGS,t);Ledger.background();
    }
    private static boolean up(int i){return read().getLong(SIDE[i])>now();}
    static boolean cooling(){return read().getLong("outbound")>now();}
    static void departed(){
        var t=read();t.putLong("outbound",now()+20*60*7);write(t);
    }
    static int wanted(){
        var r=read();long a=r.getLong(SIDE[0]),b=r.getLong(SIDE[1]),n=now();
        if(a<=n)return b>n?1:-1;
        return b<=n||a<=b?0:1;
    }
    private static void lower(int i){
        var t=read();
        if(!t.contains(SIDE[i]))return;
        t.remove(SIDE[i]);write(t);
    }
    private static boolean allowed(ServerPlayer p,SiteFrame f,BlockPos pos){
        var w=p.serverLevel();
        if(!Market.ready(p)||p.isPassenger()||p.isSpectator()||SiteBook.current==null||
            w!=SiteBook.current.level||SiteBook.moved(f.id())!=f||!SiteBook.visible(f.id())||
            !pos.closerToCenterThan(p.getEyePosition(),4.9)||!handle(f,pos,w.getBlockState(pos)))return false;
        var hit=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&handle(f,hit.getBlockPos(),w.getBlockState(hit.getBlockPos()));
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        var route=Journey.crossing();if(route==null)return false;
        var w=p.serverLevel();
        for(int i=0;i<2;i++){
            SiteFrame f=access(route,i);
            if(f==null||!handle(f,pos,w.getBlockState(pos)))continue;
            if(allowed(p,f,pos)&&!Page.busy(p)){
                int side=i;
                Page.open(p,()->allowed(p,f,pos)&&Journey.crossing()==route,false,
                    ()->{Page.locate(p,f.id());show(p,f,side,pos,route,false);});
            }
            return true;
        }
        return false;
    }

    private static int lamp(int i){
        int road=Journey.stopLamp(i);
        if(road!=LOW)return road;
        return up(i)?(Journey.onIceLine()?RAISED:QUEUED):LOW;
    }
    private static void show(ServerPlayer p,SiteFrame f,int i,BlockPos pos,Course route,boolean pull){
        if(!allowed(p,f,pos)||Journey.crossing()!=route){Page.close(p);return;}
        var box=Journey.lamps();int mode=lamp(i);
        boolean service=MarketEvents.service(p,f.id()+".ride")&&!p.isSleeping();
        var driver=Foma.live;
        if(!service||driver!=null&&(driver.dispute.banned(p)||driver.life.restricted(p)))mode=CLOSED;
        if(pull&&mode==LOW&&now()-box.pressed[i]>=160){
            box.pressed[i]=now();box.seen[i]=now();
            var t=read();t.putLong(SIDE[i],now()+LIFE);write(t);
            clickSound(p.serverLevel(),base(f),true);
            mode=lamp(i);
            box.relay(p.serverLevel(),f,i,mode);
        }
        var a=route.at(route.start(i)).pos().subtract(Vec3.atCenterOf(base(f)));
        var u=new Page(f.id(),"Ледовая переправа","Попутка");
        u.skin("semaphore");
        var data=u.form();
        data.addProperty("east",i==1);data.addProperty("lamp",mode);
        data.addProperty("turn",Math.floorMod((int)Math.round(Math.atan2(a.x,-a.z)*16/Math.PI),32));
        data.addProperty("steps",Math.max(5,Math.round(a.horizontalDistance()/5)*5));
        data.addProperty("snow",Life.atFront(p.serverLevel(),p.position()));
        data.addProperty("fare",Math.round((route.end(i)-route.start(i))/50)*50);
        boolean ready=mode==LOW&&now()-box.pressed[i]>=160;
        u.button(27,188,119,23,"Отойти",()->Page.close(p));
        u.primary(154,188,215,23,ready?"Поднять флажок":mode==DOCKED?"К машине":"Проверить сигнал",
            ready?()->show(p,f,i,pos,route,true):mode==DOCKED?()->Page.close(p):()->show(p,f,i,pos,route,false));
        u.show(p);
    }
    private static void clickSound(ServerLevel w,BlockPos b,boolean high){
        w.playSound(null,b,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.58f,high?.75f:.55f);
        w.playSound(null,b,high?SoundEvents.NOTE_BLOCK_CHIME.value():SoundEvents.NOTE_BLOCK_BELL.value(),
            SoundSource.BLOCKS,.59f,high?1.18f:.79f);
    }
    private void relay(ServerLevel w,SiteFrame f,int i,int mode){
        var b=base(f);if(!w.hasChunkAt(b))return;
        if(mode==DOCKED&&state[i]!=DOCKED&&state[i]!=-1)clickSound(w,b,false);
        state[i]=mode;
        String note=null;
        for(var p:w.players())if(!p.isSpectator()&&b.closerToCenterThan(p.position(),64)){
            if(note==null){
                var data=new JsonObject();data.addProperty("flag",i);data.addProperty("lamp",mode);
                data.addProperty("edition",f.revision());note=data.toString();
            }
            Wire.send(p,note);
        }
    }
    void tick(ServerLevel w,Course c){
        if(now()%20!=0||c==null)return;
        long n=now();
        for(int i=0;i<2;i++){
            SiteFrame f=access(c,i);if(f==null)continue;
            BlockPos pole=base(f);
            if(!restored)seen[i]=n;
            int mode=lamp(i);
            if(up(i)){
                var landing=c.at(c.start(i));
                if(w.players().stream().anyMatch(p->!p.isSpectator()&&Market.active(p)&&
                    (p.distanceToSqr(landing.pos())<72*72||pole.closerToCenterThan(p.position(),55))))seen[i]=n;
                if(mode==DOCKED||n-seen[i]>900){lower(i);mode=lamp(i);}
            }
            relay(w,f,i,mode);
        }
        restored=true;
    }
}
