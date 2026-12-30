package groundwork;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** A physical, sustained inspection. All witnesses see the actual box, never a private objective. */
final class SignalScene {
    private static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.70f,.18f),1.6f);
    private static final DustParticleOptions TEAL=new DustParticleOptions(new Vector3f(.24f,.89f,.96f),1.25f);
    private final CampaignLine line;
    // The hearth belongs to this signal. The projected stove cannot be looted or left on a base.
    private final Map<UUID,Latch> tools=new LinkedHashMap<>();
    private final Map<UUID,Progress> priming=new HashMap<>();
    private final int[] smoke={0,0};
    private final Prop[] furnaces=new Prop[2];
    private final BlockPos[] vents=new BlockPos[2];
    private final boolean[] bright=new boolean[2];

    void reset(){
        clear();
        tools.clear();
        Arrays.fill(smoke,0);
        Arrays.fill(vents,null);
    }
    void read(CompoundTag s)throws java.io.IOException{
        var data=s.getCompound("implements");
        if(data.getAllKeys().size()>64)throw new java.io.IOException("Event capacity");
        for(var id:data.getAllKeys()){
            try{tools.put(UUID.fromString(id),Latch.valueOf(data.getString(id)));}
            catch(IllegalArgumentException ex){throw new java.io.IOException("Event gear");}
        }
        for(int i=0;i<2;i++){
            smoke[i]=s.getInt("heat"+i);
            if(smoke[i]<0||smoke[i]>3700)throw new java.io.IOException("Invalid event time");
            if(s.contains("stove"+i)){
                var pos=BlockPos.of(s.getLong("stove"+i));
                if(pos.distSqr(line.block(i))>12)throw new java.io.IOException("Event fixture");
                vents[i]=pos;
            }
        }
    }
    void write(CompoundTag s){
        var data=new CompoundTag();
        tools.forEach((id,gear)->data.putString(id.toString(),gear.name()));
        s.put("implements",data);
        for(int i=0;i<2;i++){
            s.putInt("heat"+i,smoke[i]);
            if(vents[i]!=null)s.putLong("stove"+i,vents[i].asLong());
        }
    }
    private void unlight(int i){
        if(furnaces[i]!=null)furnaces[i].discard();
        furnaces[i]=null;
    }
    private boolean clearStove(BlockPos p){
        var w=line.world();
        if(!w.getChunkSource().hasChunk(p.getX()>>4,p.getZ()>>4))return false;
        return w.getFluidState(p).isEmpty() && w.getFluidState(p.above()).isEmpty() &&
            (w.getBlockState(p).getCollisionShape(w,p).isEmpty() || w.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SNOW))
            && w.getBlockState(p.above()).getCollisionShape(w,p.above()).isEmpty()
            && !w.getBlockState(p.below()).getCollisionShape(w,p.below()).isEmpty()
            && w.getFluidState(p.below()).isEmpty();
    }
    private BlockPos findStove(int i){
        BlockPos at=line.block(i);
        for(int[] step:new int[][]{{2,0},{-2,0},{0,2},{0,-2},{2,2},{-2,2},{2,-2},{-2,-2}})
            for(int dy:new int[]{0,1,-1}){
                var p=at.offset(step[0],dy,step[1]);
                if(clearStove(p))return p;
            }
        return null;
    }
    private boolean lit(int i){return Latch.warm(smoke[i],line.elapsed());}
    private void hearth(int i,int tick){
        var w=line.world();
        if(w.players().stream().noneMatch(p->line.live(p)&&p.distanceToSqr(line.at(i))<80*80)){
            unlight(i);return;
        }
        if(vents[i]==null){
            if(tick%20!=0)return;
            vents[i]=findStove(i);
            if(vents[i]!=null)line.record();
        }
        var point=vents[i];
        if(point==null||!clearStove(point)){unlight(i);return;}
        boolean burn=lit(i);
        if(furnaces[i]==null||!furnaces[i].isAlive()||bright[i]!=burn){
            unlight(i);
            bright[i]=burn;
            furnaces[i]=new Prop(w,point,burn?"furnace_on":"furnace",.95f,.06);
            if(!w.addFreshEntity(furnaces[i])){unlight(i);return;}
        }
        if(burn&&tick%10==0){
            Vec3 v=Vec3.atBottomCenterOf(point);
            Vec3 draft=line.flow(point).scale(.52);
            if(draft.length()>1)draft=draft.normalize();
            w.sendParticles(ParticleTypes.FLAME,v.x,v.y+.96,v.z,6,.22,.07,.22,.014);
            if(tick%70==0)w.playSound(null,point,SoundEvents.FURNACE_FIRE_CRACKLE,SoundSource.BLOCKS,1,.92f);
            for(var p:w.players())if(line.live(p)&&p.distanceToSqr(v)<88*88){
                w.sendParticles(p,ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,true,v.x,v.y+1.1,v.z,2,.07,.3,.07,.018);
                w.sendParticles(p,ParticleTypes.CAMPFIRE_COSY_SMOKE,true,v.x+draft.x,v.y+1.8,v.z+draft.z,
                    0,draft.x*.12,.063,draft.z*.12,1);
                if(p.distanceToSqr(v)<2.75*2.75 && p.getTicksFrozen()>0 && !p.isInPowderSnow && visible(p,v.add(0,.52,0)))
                    p.setTicksFrozen(Latch.thaw(p.getTicksFrozen()));
            }
        }
    }
    private boolean visible(ServerPlayer p,Vec3 v){
        return line.world().clip(new ClipContext(p.getEyePosition(),v,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            .getType()==HitResult.Type.MISS;
    }
    private boolean tend(ServerPlayer p,int tick){
        UUID id=p.getUUID();
        for(int i=0;i<2;i++)if(furnaces[i]!=null&&furnaces[i].isAlive()){
            Vec3 v=Vec3.atCenterOf(vents[i]);
            if(p.distanceToSqr(v)>3.2*3.2 || p.getLookAngle().dot(v.subtract(p.getEyePosition()).normalize())<.967||
                p.isPassenger() || p.isSleeping() || p.hurtTime>0 || !p.onGround() || !visible(p,v))continue;
            if(tools.containsKey(id) || !line.unclaimed(2)){
                if(tick%20==0)p.displayClientMessage(Component.literal(lit(i)?"Очаг выдаёт место дымом":"У очага больше нечего готовить"),true);
                break;
            }
            if(!p.isShiftKeyDown()||!p.getMainHandItem().isEmpty()||p.isUsingItem()||p.containerMenu!=p.inventoryMenu){
                if(tick%20==0)p.displayClientMessage(Component.literal("Прогреть ломик  •  присядь с пустой рукой на 4 с. Дым видно издалека"),true);
                priming.remove(id);
                return true;
            }
            Progress before=priming.get(id);
            int next=before==null||before.actor!=p||before.slot!=i?1:before.ticks+1;
            if(next>=80){
                if(tools.size()>=64)break;
                tools.put(id,Latch.STEAM);
                smoke[i]=Latch.unlock(line.elapsed());
                line.record();
                priming.remove(id);
                line.world().playSound(null,vents[i],SoundEvents.FIRECHARGE_USE,SoundSource.BLOCKS,.96f,.86f);
                p.displayClientMessage(Component.literal("Ломик готов. Центральный замок откроется быстрее."),true);
            }else{
                priming.put(id,new Progress(i,next,p));
                if(next%5==1)p.displayClientMessage(Component.literal("Печь  •  дым заметят    "+"▰".repeat(next/10)+"▱".repeat(8-next/10)),true);
            }
            return true;
        }
        priming.remove(id);
        return false;
    }
    /** Unloading can pause on a weather change. An already lit stove uses its remaining
     * fuel and stays visible. No new ignition, tool progression or payout during retreat. */
    void embers(int tick){
        if(tick%5!=0)return;
        for(int i=0;i<2;i++){
            if(lit(i)&&vents[i]!=null)hearth(i,tick);
            else if(furnaces[i]!=null)unlight(i);
        }
    }
    void retreat(){
        boolean changed=false;
        for(int i=0;i<2;i++)if(lit(i)){
            smoke[i]--;
            int left=smoke[i]-line.elapsed();
            if(left%5==0)changed=true;
            if(left==0)unlight(i);
        }
        if(changed)line.record();
        for(var p:line.world().players())if(line.live(p)&&p.distanceToSqr(line.at(2))<140*140){
            int near=p.distanceToSqr(line.at(0))<p.distanceToSqr(line.at(1))?0:1;
            int side=line.approach(near)?near:line.approach(1-near)?1-near:-1;
            String hint=side<0?"Фронт на подходах. Пережди под укрытием, груз останется.":
                "К тюку вне фронта  "+arrow(p,line.at(side).subtract(p.position()))+"   •   погрузка остановлена";
            int hot=lit(near)?near:1-near;
            if(lit(hot)&&furnaces[hot]!=null&&p.distanceToSqr(furnaces[hot])<30*30){
                int left=smoke[hot]-line.elapsed();
                hint=(side<0?"Ищи укрытие":"Отход "+arrow(p,line.at(side).subtract(p.position())))+
                    "   •   очаг "+arrow(p,Vec3.atCenterOf(vents[hot]).subtract(p.position()))+" ещё "+left+" с";
            }
            p.displayClientMessage(Component.literal(hint),true);
        }
    }

    private static final int QUICK=40;
    private final Map<UUID,Progress> opening=new HashMap<>();
    private final Set<UUID> watching=new HashSet<>();
    private final Prop[] props=new Prop[3],lights=new Prop[3];
    private record Progress(int slot,int ticks,ServerPlayer actor){}
    SignalScene(CampaignLine line){this.line=line;}

    private static final class Prop extends Display.BlockDisplay {
        private static ListTag values(float... ns){
            ListTag v=new ListTag();for(float n:ns)v.add(FloatTag.valueOf(n));return v;
        }
        Prop(ServerLevel level,BlockPos where,String id,float scale,double y){
            super(EntityType.BLOCK_DISPLAY,level);
            var state=new CompoundTag();
            var block=new CompoundTag();boolean fire=id.equals("furnace_on");
            block.putString("Name","minecraft:"+(fire?"furnace":id));
            if(fire){
                var lit=new CompoundTag();lit.putString("lit","true");lit.putString("facing","north");
                block.put("Properties",lit);
                var light=new CompoundTag();light.putInt("block",15);light.putInt("sky",12);
                state.put("brightness",light);
            }
            if(id.equals("barrel")){
                var props=new CompoundTag();
                props.putString("facing","up");props.putString("open","false");
                block.put("Properties",props);
            }
            var transform=new CompoundTag();
            transform.put("translation",values(0,0,0));
            transform.put("left_rotation",values(0,0,0,1));
            transform.put("right_rotation",values(0,0,0,1));
            transform.put("scale",values(scale,scale,scale));
            state.put("transformation",transform);state.put("block_state",block);
            state.putFloat("view_range",1.3f);state.putFloat("shadow_radius",scale*.3f);
            readAdditionalSaveData(state);
            Vec3 at=Vec3.atBottomCenterOf(where);
            moveTo(at.x-scale/2,at.y+y,at.z-scale/2,0,0);
            setInvulnerable(true);setNoGravity(true);addTag("fw_signal");
        }
        @Override public boolean shouldBeSaved(){return false;}
    }
    void track(ServerPlayer p){watching.add(p.getUUID());guide(p);}
    void forget(ServerPlayer p){opening.remove(p.getUUID());priming.remove(p.getUUID());watching.remove(p.getUUID());}
    private static String arrow(ServerPlayer p,Vec3 aim){
        int side=Math.floorMod((int)Math.round((Math.atan2(-aim.x,aim.z)-Math.toRadians(p.getYRot()))*4/Math.PI),8);
        return switch(side){case 0->"↑";case 1->"↗";case 2->"→";case 3->"↘";case 4->"↓";case 5->"↙";case 6->"←";default->"↖";};
    }
    private void guide(ServerPlayer p){
        Vec3 aim=line.at(2).subtract(p.position());
        double d=aim.horizontalDistance();
        int slot=2;
        for(int i=0;i<2;i++)if(line.unclaimed(i)){
            Vec3 a=line.at(i).subtract(p.position());
            if(a.horizontalDistance()<d && a.horizontalDistance()<82){aim=a;d=a.horizontalDistance();slot=i;}
        }
        String label=slot==2?(line.unclaimed(2)?"Центр":"Штабель пуст"):"Тюк";
        String face=arrow(p,aim);
        p.displayClientMessage(Component.literal(label+"   "+face+"   "+
            (d<4?"рядом":d<25?"совсем близко":d<90?"ищи свет":d<300?"недалеко":"далеко")),true);
    }
    private void remove(int i){
        if(props[i]!=null){props[i].discard();props[i]=null;}
        if(lights[i]!=null){lights[i].discard();lights[i]=null;}
    }
    void clear(){
        for(int i=0;i<3;i++)remove(i);
        for(int i=0;i<2;i++)unlight(i);
        priming.clear();opening.clear();watching.clear();
    }
    private void mark(int i,int tick){
        ServerLevel w=line.world();
        BlockPos at=line.block(i);
        if(!line.unclaimed(i)||!w.getChunkSource().hasChunk(at.getX()>>4,at.getZ()>>4)||
            w.players().stream().noneMatch(p->line.live(p)&&p.distanceToSqr(line.at(i))<80*80)){
            remove(i);return;
        }
        if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty()&&!w.getBlockState(at).is(net.minecraft.world.level.block.Blocks.SNOW)||
            !w.getBlockState(at.above()).getCollisionShape(w,at.above()).isEmpty()||
            w.getBlockState(at.below()).getCollisionShape(w,at.below()).isEmpty()||!w.getFluidState(at).isEmpty()){
            remove(i);return;
        }
        boolean center=i==2;
        if(props[i]==null||!props[i].isAlive()||lights[i]==null||!lights[i].isAlive()){
            remove(i);
            float scale=center?1.12f:.73f;
            props[i]=new Prop(w,at,"barrel",scale,.05);
            lights[i]=new Prop(w,at,center?"lantern":"soul_lantern",.91f,scale+.05);
            if(!w.addFreshEntity(props[i])||!w.addFreshEntity(lights[i])){remove(i);return;}
        }
        Vec3 v=line.at(i);
        if(tick%20==0)w.sendParticles(center?GOLD:TEAL,v.x,v.y+1.25,v.z,6,.22,.38,.22,.02);
        if(center&&tick%120<30){
            for(var p:w.players())if(line.live(p)&&p.distanceToSqr(v)<80*80){
                double h=2+tick%120*1.35;
                w.sendParticles(p,ParticleTypes.FIREWORK,true,v.x,v.y+h,v.z,4,.15,.55,.15,.03);
                if(tick%120==25)w.sendParticles(p,GOLD,true,v.x,v.y+h,v.z,55,1.9,1,1.9,.34);
            }
        }
    }
    private boolean inspect(ServerPlayer p,int slot){
        if(props[slot]==null||!props[slot].isAlive()||!line.here(p,slot)||p.containerMenu!=p.inventoryMenu||
            !p.isShiftKeyDown()||p.isUsingItem()||!p.onGround()||p.isPassenger()||p.isSleeping()||p.hurtTime>0)return false;
        Vec3 v=line.at(slot),eyes=p.getEyePosition();
        if(p.getLookAngle().dot(v.subtract(eyes).normalize())<.90)return false;
        return line.world().clip(new ClipContext(eyes,v,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            .getType()==HitResult.Type.MISS;
    }
    private void attempt(ServerPlayer p,int tick){
        UUID id=p.getUUID();
        if(tend(p,tick)){opening.remove(id);return;}
        for(int slot=0;slot<3;slot++){
            if(!inspect(p,slot))continue;
            if(!line.can(p,slot)){
                if(tick%20==0)p.displayClientMessage(Component.literal(line.age()<0?"Выгрузка ещё идёт":
                    slot==2&&line.age()<105?"Замок ещё держит":"Твоя доля уже выдана"),true);
                break;
            }
            Progress before=opening.get(id);
            int next=before==null||before.actor!=p||before.slot!=slot?1:before.ticks+1;
            if(slot==2&&!tools.containsKey(id)&&tools.size()<64){
                tools.put(id,Latch.choose(ThermalKit.insulated(p),p.getTicksFrozen()));
                line.record();
            }
            var method=tools.getOrDefault(id,Latch.PLAIN);
            int max=slot==2?method.ticks:QUICK;
            if(slot==2&&next%method.noise==1){
                var pos=line.block(slot);
                line.world().playSound(null,pos,SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,1.45f,.86f+.05f*(next/method.noise));
                Vec3 at=line.at(slot);
                line.world().sendParticles(ParticleTypes.WAX_OFF,at.x,at.y+1,at.z,18,.38,.26,.38,.13);
            }
            if(next>=max){
                opening.remove(id);
                if(line.complete(p,slot))remove(slot);
            }else{
                opening.put(id,new Progress(slot,next,p));
                if(next%4==1){
                    int bars=12*next/max;
                    p.displayClientMessage(Component.literal((slot==2?"Скобы   ":"Узел   ")+
                        "▰".repeat(bars)+"▱".repeat(12-bars)+"    "+((max-next+19)/20)+" с"),true);
                }
            }
            return;
        }
        opening.remove(id);
        if(tick%20==0&&watching.contains(id))guide(p);
    }
    void tick(){
        int t=line.world().getServer().getTickCount();
        for(int i=0;i<3;i++)if(t%5==0||props[i]!=null&&t%2==0)mark(i,t);
        if(t%5==0)for(int i=0;i<2;i++)hearth(i,t);
        priming.entrySet().removeIf(entry->!line.live(entry.getValue().actor));
        opening.entrySet().removeIf(entry->!line.live(entry.getValue().actor));
        for(var p:line.world().players())if(line.live(p))attempt(p,t);
    }
}
