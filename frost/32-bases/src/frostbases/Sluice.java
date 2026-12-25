package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static frostbases.EquipmentSeries.Signal.*;

/** One closed room. The valve knows no coordinates until a local, bounded
 * survey. Only air can be filled. Only the exact cell issued by this valve
 * in this cycle can be credited. Recovery needs gravity, never a live FE line. */
final class Sluice implements IFluidHandler {
    static final int BUCKET=1000;
    private static final int IDLE=0, PRIME=1, FILL=2, FULL=3, DRAIN=4;
    private final Station f;
    private final List<BlockPos> plan=new ArrayList<>();
    private int water,rows=1,phase,placed;
    private UUID cycle;
    private boolean sampled,previous,pipe,automatic;
    private long next,hold,lock,report;
    private String note="";
    Sluice(Station f){this.f=f;}
    private int capacity(){return Rules.FLOOD_CAP.get()*BUCKET;}
    int stored(){return water;}
    int rows(){return rows;}
    boolean pipe(){return pipe;}
    boolean busy(){return phase!=IDLE;}
    boolean draining(){return phase==DRAIN;}
    boolean owns(BlockPos at,UUID token){
        int i=plan.indexOf(at);
        return token!=null && token.equals(cycle) && i>=0 && i<placed;
    }
    void save(CompoundTag t){
        t.putInt("tank",water);t.putInt("levels",rows);t.putBoolean("intake",pipe);t.putLong("relief",lock);
        if(placed>0 && cycle!=null){
            t.putUUID("cycle",cycle);
            t.putLongArray("recover",plan.stream().limit(placed).mapToLong(BlockPos::asLong).toArray());
        }
    }
    void load(CompoundTag t){
        water=Math.clamp(t.getInt("tank"),0,capacity());
        rows=Math.clamp(t.getInt("levels"),1,3);
        pipe=t.getBoolean("intake");lock=t.getLong("relief");
        // Never replay the rising edge or spend another bucket after a reload.
        if(t.hasUUID("cycle")){
            cycle=t.getUUID("cycle");
            for(long raw:t.getLongArray("recover")){
                var pos=BlockPos.of(raw);
                if(plan.size()>=128 || !near(pos) || plan.contains(pos))continue;
                plan.add(pos);
            }
            placed=plan.size();
            if(placed>0)phase=DRAIN;
        }
        gauge();
    }
    void restore(int remaining){water=Math.clamp(remaining,0,capacity());gauge();}
    private void gauge(){
        f.charge=(water+BUCKET-1)/BUCKET;
        f.angle=Math.clamp((int)Math.ceil(water*31d/capacity()),0,31);
        f.pitch=rows|(pipe?4:0);
    }
    String stock(){
        int units=water/BUCKET;
        return units+(water%BUCKET==0?"":","+String.format(Locale.ROOT,"%03d",water%BUCKET).replaceFirst("0+$",""))+
            " / "+volume(Rules.FLOOD_CAP.get());
    }
    private static String volume(int count){
        int n=count%10,teens=count%100;
        return count+(teens>=11 && teens<=14?" вёдер":n==1?" ведро":n>=2 && n<=4?" ведра":" вёдер");
    }
    private int holdSeconds(){
        return rows==1?Rules.FLOOD_HOLD.get():Math.max(4,Rules.DEEP_HOLD.get()-(rows==3?2:0));
    }
    // A broad room gets a front of several adjoining cells per step instead
    // of a trickle lasting half a minute. Even the largest layer has a cap.
    private int wave(){return Math.clamp((plan.size()/rows+9)/10,1,8);}
    String status(){
        if(phase==DRAIN)return "Осушение · "+placed;
        if(!f.enabled)return "Отсечено";
        if(!f.live)return "Нет тока";
        if(f.clock()<lock)return "Сброс · "+((lock-f.clock()+19)/20)+" с";
        if(f.jam)return "Помеха · проверь сигнал";
        if(phase==PRIME)return "Отойди от затвора";
        if(phase==FILL)return "Залив · "+placed+" из "+plan.size();
        if(phase==FULL)return "До слива "+Math.max(1,(hold-f.clock()+19)/20)+" с";
        return water<BUCKET?"Налей воду":f.mode==0?"Готов · вентиль":f.mode==1?"Жду редстоун":"Жду тревогу";
    }
    void read(CompoundTag tag){
        tag.putString("stock",stock());tag.putInt("hold",holdSeconds());
        tag.putInt("water",water);tag.putInt("tank",capacity());tag.putInt("height",rows);
        tag.putBoolean("pipe",pipe);tag.putBoolean("flood",busy());tag.putBoolean("drain",draining());
        tag.putInt("wet",placed);tag.putInt("planned",plan.size());
        tag.putString("result",report>f.clock()?note:"");
        tag.putInt("power",Rules.FLOOD_RUN.get());
    }
    private void report(String text,ServerPlayer p){
        note=text;report=f.clock()+140;
        if(p!=null)f.hint(p,text);
    }
    private String unavailable(){
        var s=f.service();
        if(s==null || s.paused())return "Кампания на паузе";
        if(!f.enabled)return "Включи затвор";
        if(f.level().dimensionType().ultraWarm())return "Здесь вода испаряется";
        if(f.jam)return "Убери помеху";
        if(!f.live || !f.n.active || !f.n.livePort())return f.n.diagnosis();
        if(s.reserved(f.at))return "Участок зарезервирован";
        if(f.n.owner()==null)return "Затвор без владельца";
        var owner=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
        if(owner==null || !s.player(owner))return "Владелец вне мира";
        if(s.protectedPlayer(owner))return "Дождись конца защиты";
        var b=s.store.at(f.at);
        if(b!=null && (!b.owner().equals(f.n.owner()) || !s.online(b) || b.detached()))return "Нет доступа к участку";
        return null;
    }
    boolean safe(){return unavailable()==null;}
    private boolean port(){
        if(!pipe || busy() || !(f.n.getLevel() instanceof ServerLevel w) || !w.getServer().isSameThread() || !safe())return false;
        var top=f.at.above();
        return f.here(top) && !RaidPolicy.held(w,top) && !f.service().reserved(top) &&
            f.service().store.at(top)==f.service().store.at(f.at);
    }
    @Override public int getTanks(){return 1;}
    @Override public FluidStack getFluidInTank(int i){
        return i==0 && port() && water>0?new FluidStack(Fluids.WATER,water):FluidStack.EMPTY;
    }
    @Override public int getTankCapacity(int i){return i==0?capacity():0;}
    @Override public boolean isFluidValid(int i,FluidStack s){
        return i==0 && !s.isEmpty() && s.getFluid()==Fluids.WATER && s.getComponentsPatch().isEmpty();
    }
    @Override public int fill(FluidStack s,FluidAction action){
        if(!port() || !isFluidValid(0,s))return 0;
        int n=Math.min(capacity()-water,s.getAmount());
        if(n>0 && action.execute()){water+=n;gauge();f.n.persist();}
        return n;
    }
    @Override public FluidStack drain(int amount,FluidAction action){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack stack,FluidAction action){return FluidStack.EMPTY;}
    // In winter one packed snow block stands for a bucket of meltwater.
    // The intake uses the real free volume. Never split the last block or
    // accept a shulker/custom item. No transformation without a live pump.
    boolean snow(ServerPlayer p,ItemStack held){
        if(!held.is(Items.SNOW_BLOCK))return false;
        if(!f.owner(p) || busy()){f.hint(p,"Подожди до окончания слива");return true;}
        if(!ItemStack.isSameItemSameComponents(held,held.getItem().getDefaultInstance())){
            f.hint(p,"Нужен обычный блок снега");return true;
        }
        var why=unavailable();
        if(why!=null){report(why,p);return true;}
        int count=Math.min((capacity()-water)/BUCKET,held.getCount());
        if(count==0){f.hint(p,"Для снега нужно место хотя бы на ведро");return true;}
        water+=count*BUCKET;
        if(!p.hasInfiniteMaterials())held.shrink(count);
        f.n.persist();gauge();
        f.level().playSound(null,f.at,SoundEvents.SNOW_BREAK,SoundSource.BLOCKS,.74f,.85f);
        f.n.sound(FUEL);report("Талый снег · "+stock(),p);return true;
    }
    boolean bucket(ServerPlayer p,ItemStack held){
        if(!held.is(Items.WATER_BUCKET) && !held.is(Items.BUCKET))return false;
        if(!f.owner(p) || busy()){f.hint(p,"Подожди до конца слива");return true;}
        boolean add=held.is(Items.WATER_BUCKET);
        if(!ItemStack.isSameItemSameComponents(held,held.getItem().getDefaultInstance())){
            f.hint(p,"Нужно обычное ведро");return true;
        }
        if(add && water>capacity()-BUCKET || !add && water<BUCKET){f.hint(p,add?"Бак полон":"В баке меньше ведра");return true;}
        InteractionHand hand=held==p.getMainHandItem()?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        if(p.getItemInHand(hand)!=held)return true;
        water+=add?BUCKET:-BUCKET;
        if(!p.hasInfiniteMaterials()){
            var out=new ItemStack(add?Items.BUCKET:Items.WATER_BUCKET);
            held.shrink(1);
            if(held.isEmpty())p.setItemInHand(hand,out);
            else if(!p.addItem(out))p.drop(out,false);
        }
        f.n.persist();gauge();
        f.level().playSound(null,f.at,add?SoundEvents.BUCKET_EMPTY:SoundEvents.BUCKET_FILL,SoundSource.BLOCKS,.64f,1);
        report(stock()+" · медь покажет границы",p);return true;
    }
    boolean relief(ServerPlayer p,ItemStack shears){
        if(!busy() || draining() || !f.cuttable(p,shears))return false;
        startReturn("Перерезана тяга");lock=f.clock()+180;
        f.cut(p,shears);f.hint(p,"Запущен слив · клапан закрыт на 9 с");return true;
    }
    void height(ServerPlayer p){
        if(busy()){f.hint(p,"Сначала осуши помещение");return;}
        rows=rows%3+1;gauge();f.n.persist();f.n.sound(CONTACT);
        review(p,false);
    }
    void intake(ServerPlayer p){
        if(busy()){f.hint(p,"Кран закрыт до конца слива");return;}
        pipe=!pipe;gauge();f.n.persist();f.n.sound(CONTACT);
        report(pipe?"Труба с водой · сверху":"Подача из трубы закрыта",p);
    }
    private boolean near(BlockPos pos){return pos.getY()>=f.at.getY() && pos.getY()<=f.at.getY()+2 &&
        Math.abs((long)pos.getX()-f.at.getX())<=8 && Math.abs((long)pos.getZ()-f.at.getZ())<=8;}
    private boolean within(Base b,BlockPos pos){
        return f.here(pos) && !f.level().isOutsideBuildHeight(pos) && f.level().getWorldBorder().isWithinBounds(pos) &&
            f.service().store.at(pos)==b && (b==null || !b.anchor(pos)) && !f.service().reserved(pos);
    }
    private boolean mine(BlockPos pos){
        return f.level().getBlockEntity(pos) instanceof FloodWater.Cell cell && cell.from(f.at,cycle);
    }
    private boolean rim(BlockPos pos){
        if(pos.equals(f.at))return f.level().getBlockEntity(pos)==f.n;
        var s=f.level().getBlockState(pos);
        if(!s.getFluidState().isEmpty())return false;
        if(s.getBlock() instanceof GateBlock || s.getBlock() instanceof GateLeaf)return !GateBlock.open(s);
        if(WallCover.lined(s))return f.level().getBlockEntity(pos) instanceof PowerNode n &&
            Objects.equals(n.owner(),f.n.owner()) && n.type()!=PowerType.SLUICE;
        if(s.getBlock() instanceof DoorBlock)return !s.getValue(DoorBlock.OPEN);
        return !s.hasBlockEntity() && !(s.getBlock() instanceof FallingBlock) &&
            !(s.getBlock() instanceof Rubble) && s.isCollisionShapeFullBlock(f.level(),pos);
    }
    private boolean protectedHere(BlockPos pos){
        for(var who:f.level().players()){
            if(who.isSpectator() || !who.getBoundingBox().intersects(new AABB(pos)))continue;
            if(!f.service().player(who) || f.service().protectedPlayer(who))return true;
            if(who.getUUID().equals(f.n.owner()))continue;
            var master=f.n.owner()==null?null:f.level().getServer().getPlayerList().getPlayer(f.n.owner());
            if(master==null || !f.service().player(master) || !who.getServer().isPvpAllowed() ||
               who.isInvulnerable() || who.getAbilities().invulnerable || master.isAlliedTo(who) ||
               !master.canHarmPlayer(who) || !who.canHarmPlayer(master))return true;
        }
        return false;
    }
    private static final Direction[] DIRECTIONS={Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST};
    private String problem;
    private BlockPos leak;
    private boolean issue(BlockPos where,String reason){leak=where;problem=reason;return false;}
    private boolean survey(List<BlockPos> out){
        leak=null;problem=null;
        var b=f.service().store.at(f.at);
        if(b!=null && (!b.owner().equals(f.n.owner()) || !f.service().online(b) || b.detached()))return issue(f.at,"Нет доступа к участку");
        var first=f.at.relative(f.n.front());
        var q=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        q.add(first);seen.add(first);
        while(!q.isEmpty()){
            var pos=q.removeFirst();
            if(!within(b,pos))return issue(f.at,"Нужна комната в одной зоне");
            if(!near(pos))return issue(pos,"Не вижу стены · до 8 блоков");
            var s=f.level().getBlockState(pos);
            if(!s.isAir() && !mine(pos))return issue(pos,"Освободи устье у пола");
            if(!within(b,pos.below()) || !rim(pos.below()) || !f.level().getBlockState(pos.below()).isFaceSturdy(
                    f.level(),pos.below(),Direction.UP))return issue(pos,"Нужен цельный сухой пол");
            for(int y=0;y<rows;y++){
                var cell=pos.above(y);
                if(!within(b,cell))return issue(f.at,"Нужна комната в одной зоне");
                if(!f.level().getBlockState(cell).isAir() && !mine(cell))return issue(cell,"Убери преграду над водой");
                if(protectedHere(cell))return issue(f.at,"Защищённый игрок внутри");
            }
            var head=pos.above(rows);
            if(!within(b,head) || !f.level().getFluidState(head).isEmpty() ||
                    !f.level().getBlockState(head).getCollisionShape(f.level(),head).isEmpty())
                return issue(pos,"Нужен воздух над водой");
            out.add(pos);
            if(out.size()*rows>Rules.FLOOD_CAP.get())return issue(pos,"Хватит на "+(Rules.FLOOD_CAP.get()/rows)+" клеток пола · проверь стены");
            for(var side:DIRECTIONS){
                var near=pos.relative(side);
                if(seen.contains(near))continue;
                if(!within(b,near))return issue(f.at,"Оставь стены внутри участка");
                if(f.level().getBlockState(near).isAir() || mine(near)){
                    seen.add(near);q.add(near);continue;
                }
                for(int y=0;y<rows;y++){
                    var wall=near.above(y);
                    if(!within(b,wall) || !rim(wall))return issue(wall,"Закрой проём или щель в стене");
                }
            }
        }
        int width=out.size();
        for(int y=1;y<rows;y++)for(int i=0;i<width;i++)out.add(out.get(i).above(y));
        return true;
    }
    private void mark(ServerPlayer p,BlockPos at,boolean pass){
        if(p==null || !f.here(at))return;
        f.level().sendParticles(p,pass?ParticleTypes.SPLASH:ParticleTypes.ANGRY_VILLAGER,false,
            at.getX()+.5,at.getY()+.38,at.getZ()+.5,pass?5:3,.2,.13,.2,.014);
    }
    void review(ServerPlayer p,boolean start){
        if(busy()){
            if(start && !draining()){startReturn("Ручной слив");if(p!=null)f.hint(p,"Закрыто · вода уходит в бак");}
            else if(p!=null)f.hint(p,status()+" · "+stock());
            return;
        }
        if(start){
            var reason=unavailable();
            if(reason!=null){report(reason,p);return;}
            if(f.clock()<lock){report("Идёт сброс · "+((lock-f.clock()+19)/20)+" с",p);return;}
        }
        var survey=new ArrayList<BlockPos>();
        if(!survey(survey)){
            mark(p,leak,false);report(problem,p);return;
        }
        // Private survey. Highlight floor and waterline without a column
        // of packets for every interior block of a large chamber.
        if(p!=null){
            int footprint=survey.size()/rows;
            for(int i=0;i<footprint;i+=Math.max(1,(footprint+35)/36)){
                var at=survey.get(i);mark(p,at.above(rows-1),true);
                if(rows>1 && i%4==0)mark(p,at,true);
            }
        }
        int requested=survey.size();
        if(!start || requested*BUCKET>water){
            report(requested*BUCKET>water?"Долей "+volume(requested-water/BUCKET)+" · всего "+volume(requested):
                "Пол "+(requested/rows)+" × "+rows+" по высоте · "+volume(requested),p);return;
        }
        automatic=p==null;
        plan.clear();plan.addAll(survey);cycle=UUID.randomUUID();placed=0;phase=PRIME;
        next=f.clock()+Rules.FLOOD_WARN.get();
        f.n.sound(TRIP_WARNING);f.n.persist();
        report("Подача воды · вентиль вернёт её в бак",p);
        SignalLine.report(f,"Затвор · "+f.zone());
    }
    private boolean matches(){
        List<BlockPos> found=new ArrayList<>();
        if(!survey(found) || !found.equals(plan))return false;
        for(int i=0;i<placed;i++)if(!mine(plan.get(i)))return false;
        return true;
    }
    private boolean fillOne(){
        if(placed>=plan.size() || water<BUCKET || cycle==null)return false;
        var pos=plan.get(placed);
        var w=f.level();
        if(!w.getBlockState(pos).isAir() || !w.setBlock(pos,FrostBases.BASIN.get().defaultBlockState(),Dissolve.FLAGS))return false;
        if(!(w.getBlockEntity(pos) instanceof FloodWater.Cell cell)){FloodWater.recede(w,pos);return false;}
        cell.sign(f.at,cycle);
        placed++;water-=BUCKET;gauge();f.n.persist();
        w.sendParticles(ParticleTypes.SPLASH,pos.getX()+.5,pos.getY()+.86,pos.getZ()+.5,11,.27,.11,.27,.031);
        if(placed%Math.max(3,wave())==1)w.playSound(null,pos,SoundEvents.BUCKET_EMPTY,SoundSource.BLOCKS,.56f,1.14f);
        return true;
    }
    private void turbulence(long t){
        if(placed==0 || phase==DRAIN || t%5!=0)return;
        // A rolling column at the mouth and an occasional second one on the
        // floor. Never turn either into a jet block or push an entity.
        int feet=Math.min(placed,plan.size()/rows);
        var w=f.level();
        var pos=plan.get(t%10==0?0:w.random.nextInt(feet));
        if(!w.hasChunkAt(pos) || !mine(pos))return;
        w.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,pos.getX()+.5,pos.getY()+.17,pos.getZ()+.5,
            6,.2,.05,.22,.025);
        if(t%40==0)w.playSound(null,f.at,SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,SoundSource.BLOCKS,.56f,1.08f);
    }
    private void startReturn(String why){
        if(!busy() || draining())return;
        phase=DRAIN;next=0;
        f.n.persist();f.n.sound(ESCAPE_TRIP);
        report(why,null);
    }
    void suspend(){
        sampled=false;
        if(busy() && !draining()){phase=DRAIN;next=0;f.n.persist();}
    }
    private void returnOne(){
        if(placed<=0){finish();return;}
        var pos=plan.get(placed-1);
        // Losing a cell to replacement or chunk separation can lose a bucket.
        // Never credit a missing, foreign, unloaded or independently supplied fluid.
        if(f.level().hasChunkAt(pos) && mine(pos) && FloodWater.recede(f.level(),pos)){
            water=Math.min(capacity(),water+BUCKET);
            if(placed%Math.max(3,wave())==1)f.level().playSound(null,pos,SoundEvents.BUCKET_FILL,SoundSource.BLOCKS,.58f,.81f);
        }
        placed--;gauge();f.n.persist();
        if(placed==0)finish();
    }
    private void finish(){
        if(f.n.getLevel() instanceof ServerLevel && !f.n.isRemoved())f.n.sound(LATCH);
        phase=IDLE;plan.clear();cycle=null;placed=0;hold=0;
        f.lit=false;f.severity=0;
        f.n.persist();
    }
    void failSafe(){
        if(!busy())return;
        suspend();
        while(placed>0)returnOne();
        if(busy())finish();
    }
    private boolean input(){
        if(!f.live || f.group==null || f.jam)return false;
        var desk=f.group.desk(f);
        return switch(f.mode){
            case 1->f.input();
            case 2->SignalLine.request(f);
            case 3->SignalLine.hits(f)>=2 && (desk==null || desk.live && desk.mode!=3 && desk.mode!=2);
            default->false;
        };
    }
    void step(){
        long t=f.clock();
        boolean signal=input();
        if(!draining() && busy() && (!safe() || automatic && f.mode==1 && !signal))startReturn("Слив по защите");
        if(!busy() && signal && !previous && sampled && t>=lock)review(null,true);
        previous=signal;sampled=f.live && !f.jam;
        if(busy() && !draining() && (t%6==0 || phase==FILL && t>=next || phase==PRIME && t>=next)){
            if(!matches())startReturn(problem==null?"Слив · изменился контур":"Слив · "+problem);
        }
        if(phase==PRIME && t>=next){phase=FILL;f.n.sound(ROTOR);}
        if(phase==FILL && t>=next){
            next=t+3;
            int layer=plan.size()/rows;
            int count=Math.min(wave(),layer-placed%layer);
            for(int i=0;i<count && phase==FILL;i++)if(!fillOne())startReturn("Слив · потеря воды");
            if(phase==FILL && placed==plan.size()){
                phase=FULL;hold=t+holdSeconds()*20L;
                f.n.sound(LATCH);
            }
        }
        if(phase==FILL || phase==FULL)turbulence(t);
        if(phase==FULL && t>=hold)startReturn("Вода возвращена");
        if(draining() && t>=next){
            int count=Math.max(2,wave());
            for(int i=0;i<count && draining();i++)returnOne();
            next=t+2;
        }
        f.lit=busy();f.severity=phase;
    }
}
