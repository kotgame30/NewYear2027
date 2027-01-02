package fw.market;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.Blocks;
import static fw.market.SiteActors.*;

/** The three glass colours and the notch count always travel with the gate.
 * These are observations, never a second quest, gate key or loot source. */
final class Sounding {
    private static final String LOG="beaverEchoes";
    private static final WinchRig[] dials=new WinchRig[3];
    private static final WeakHashMap<ServerPlayer,Long> cooldown=new WeakHashMap<>();
    private Sounding(){}
    static void stop(){
        for(int i=0;i<3;i++){if(dials[i]!=null)dials[i].discard();dials[i]=null;}
        cooldown.clear();
    }
    static int marks(ServerPlayer p){return Ledger.data().getCompound(LOG).getInt(p.getStringUUID())&7;}
    static void tick(ServerLevel w,SiteFrame f){
        if(w.getGameTime()%5!=0)return;
        for(int i=0;i<3;i++){
            var d=dials[i];
            if(d!=null&&(!d.isAlive()||d.level()!=w||!f.same(d.frame))){
                d.discard();dials[i]=null;d=null;
            }
            if(d!=null)continue;
            var panel=f.local((i-1)*7+1,1,1);
            if(!w.hasChunkAt(panel)||!w.getBlockState(panel).is(Blocks.SPRUCE_PLANKS))continue;
            d=Foma.HANDLE.get().create(w);
            if(d==null)continue;
            d.gauge(f,i);
            if(w.addFreshEntity(d))dials[i]=d;
        }
        // Match the native walk-up marks even when the player doesn't use a mouse.
        for(var p:w.players()){
            if(!p.blockPosition().closerThan(f.anchor(),13)||!Market.ready(p))continue;
            int visited=marks(p);
            if(visited==7)continue;
            int i=groundwork.QuestBridge.beaverEntrance(p);
            if(i>=0&&i<3&&(visited&(1<<i))==0&&dials[i]!=null)read(p,dials[i]);
        }
    }
    static void listen(ServerPlayer p,WinchRig d){
        int i=d.panel();
        if(i<0||i>2||dials[i]!=d||!Market.ready(p)||!Market.near(p,d)||p.distanceToSqr(d)>16||
            !d.frame.same(SiteBook.here("beaver"))||!SiteBook.visible("beaver"))return;
        read(p,d);
    }
    private static void read(ServerPlayer p,WinchRig d){
        if(!Ledger.idle()||!d.isAlive()||Ledger.now()<cooldown.getOrDefault(p,-1L))return;
        var mine=SiteActors.mine();
        var data=mine==null?null:access(mine,"current");
        Object round=data==null?null:access(data,"round");
        if(round==null)return;
        int i=d.panel();
        cooldown.put(p,Ledger.now()+12);
        // Keep only the three discoveries. If the server stops before the next
        // normal save the instruments can be heard again, free of charge.
        var notes=Ledger.data().getCompound(LOG);
        notes.putInt(p.getStringUUID(),marks(p)|(1<<i));Ledger.data().put(LOG,notes);
        var type=invoke(round,"outcome",new Class<?>[]{int.class},i).toString();
        int response=switch(type){case "VEIN"->1;case "SPIDERS"->2;default->3;};
        d.strike(response);
        var w=p.serverLevel();
        var at=d.blockPosition();
        var point=d.position();
        w.sendParticles(ParticleTypes.WAX_OFF,point.x,point.y+.62,point.z,2,.1,.05,.1,.003);
        if(!Settlement.sounds("beaver"))return;
        w.playSound(null,at,SoundEvents.ANVIL_HIT,SoundSource.BLOCKS,.24f,response==1?1.32f:.57f);
        if(response==2)w.playSound(null,at,SoundEvents.SPIDER_AMBIENT,SoundSource.HOSTILE,.39f,.92f);
        if(response==3)w.playSound(null,at,SoundEvents.STONE_HIT,SoundSource.BLOCKS,.57f,.54f);
    }
}
