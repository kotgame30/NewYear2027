package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** The manifold is a physical connection through adjacent steel cases. It
 * never follows signal links, FE cables or a foreign machine. Top is an
 * optional clean-water inlet. No extraction capability into other networks. */
final class Hydraulics implements IFluidHandler {
    static final int B=1000;
    private static final int MAX_CASES=96;
    private final Station f;
    private int water;
    private long lastIn=-80;
    private void incoming(ServerPlayer player){
        if(f.type!=CISTERN)return;
        long t=f.level().getGameTime();
        if(t-lastIn>=60){
            if(player!=null)WorkshopBeat.tell(f.n,player,WorkshopBeat.Moment.FILLING);
            else WorkshopBeat.operator(f,WorkshopBeat.Moment.FILLING);
        }
        lastIn=t;
    }
    private boolean pipe;
    private long runUntil;
    private UUID serving;
    private record Hold(BlockPos valve,int mB){}
    // Water already delivered to a room still owns its space in the tank.
    private final Map<UUID,Hold> holds=new LinkedHashMap<>();
    Hydraulics(Station station){f=station;}
    int capacity(){return f.type==BOOSTER?0:(f.type==CISTERN?Rules.CISTERN_CAP:Rules.FLOOD_CAP).get()*B;}
    int stored(){return water;}
    boolean pipe(){return pipe;}
    boolean running(){return f.type==BOOSTER && serving!=null && runUntil>=f.clock();}
    private int held(){
        int total=0;
        for(var h:holds.values())total+=h.mB();
        return total;
    }
    private int free(){return Math.max(0,capacity()-held()-water);}
    private void reconcile(){
        if(holds.isEmpty())return;
        if(holds.entrySet().removeIf(e->{
            var at=e.getValue().valve();
            if(!f.here(at))return false;
            return !(f.level().getBlockEntity(at) instanceof PowerNode node) || node.type()!=SLUICE ||
                !node.station.sluice.claims(e.getKey());
        }))f.n.persist();
    }
    void save(CompoundTag t){
        if(water>0)t.putInt("tank",water);
        if(pipe)t.putBoolean("intake",true);
        if(!holds.isEmpty()){
            ListTag reservations=new ListTag();
            holds.forEach((key,h)->{
                var a=new CompoundTag();a.putUUID("cycle",key);a.putLong("valve",h.valve().asLong());
                a.putInt("room",h.mB());reservations.add(a);
            });
            t.put("reserved",reservations);
        }
    }
    void load(CompoundTag t){
        holds.clear();
        restore(t.getInt("tank"));
        pipe=t.getBoolean("intake") && capacity()>0;
        for(Tag item:t.getList("reserved",Tag.TAG_COMPOUND)){
            if(holds.size()>=MAX_CASES)break;
            var a=(CompoundTag)item;
            int volume=a.getInt("room");
            var at=BlockPos.of(a.getLong("valve"));
            if(a.hasUUID("cycle") && volume>0 && volume<=free() && at.distManhattan(f.at)<=MAX_CASES)
                holds.put(a.getUUID("cycle"),new Hold(at,volume));
        }
    }
    void restore(int mB){water=Math.clamp(mB,0,capacity());gauge();}
    void gauge(){
        if(f.type==BOOSTER)return;
        f.charge=(water+B-1)/B;
        f.angle=Math.clamp((int)Math.ceil(water*31d/capacity()),0,31);
        f.pitch=(f.sluice==null?0:Math.min(3,f.sluice.rows()))|(pipe?4:0);
    }
    private void changed(){
        gauge();
        f.n.persist();
    }
    void intake(ServerPlayer p){
        if(capacity()==0)return;
        pipe=!pipe;
        changed();f.n.sound(CONTACT);
        f.hint(p,pipe?"Впуск сверху открыт":"Впуск сверху закрыт");
    }
    private boolean port(){
        if(!pipe || !f.enabled || !(f.n.getLevel() instanceof ServerLevel w) || !w.getServer().isSameThread() ||
            !f.n.livePort() || f.n.owner()==null || f.type==SLUICE && (!f.live || f.jam) ||
            f.service().reserved(f.at) || w.dimensionType().ultraWarm())return false;
        var where=f.at.above();
        var owner=w.getServer().getPlayerList().getPlayer(f.n.owner());
        var base=f.service().store.at(f.at);
        if(owner==null || base==null && !f.service().player(owner) || base!=null && (!base.owner().equals(f.n.owner()) ||
                base.detached() || !f.service().online(base)))return false;
        return f.here(where) && !RaidPolicy.held(w,where) && !f.service().reserved(where) &&
            f.service().store.at(where)==base;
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
        if(!isFluidValid(0,s) || !port())return 0;
        int n=Math.min(free(),s.getAmount());
        if(n>0 && action.execute()){water+=n;changed();incoming(null);}
        return n;
    }
    @Override public FluidStack drain(int amount,FluidAction action){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack stack,FluidAction action){return FluidStack.EMPTY;}

    static String amount(int mB){
        return mB/B+(mB%B==0?"":","+String.format(Locale.ROOT,"%03d",mB%B).replaceFirst("0+$",""));
    }
    static String volume(int count){
        int n=count%10,teens=count%100;
        return count+(teens>=11 && teens<=14?" вёдер":n==1?" ведро":n>=2 && n<=4?" ведра":" вёдер");
    }
    String stock(){return amount(water)+" / "+volume(capacity()/B);}
    boolean bucket(ServerPlayer p,ItemStack held){
        if(capacity()==0 || !held.is(Items.WATER_BUCKET) && !held.is(Items.BUCKET))return false;
        if(!f.owner(p))return true;
        boolean add=held.is(Items.WATER_BUCKET);
        if(!ItemStack.isSameItemSameComponents(held,held.getItem().getDefaultInstance())){
            f.hint(p,"Нужно обычное ведро");return true;
        }
        reconcile();
        if(add && free()<B || !add && water<B){
            f.hint(p,!add?"В баке меньше ведра":held()>0?"Оставь место для возврата воды":"Бак полон");return true;
        }
        InteractionHand hand=held==p.getMainHandItem()?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        if(p.getItemInHand(hand)!=held)return true;
        water+=add?B:-B;
        if(!p.hasInfiniteMaterials()){
            var out=new ItemStack(add?Items.BUCKET:Items.WATER_BUCKET);
            held.shrink(1);
            if(held.isEmpty())p.setItemInHand(hand,out);
            else if(!p.addItem(out))p.drop(out,false);
        }
        changed();
        f.level().playSound(null,f.at,add?SoundEvents.BUCKET_EMPTY:SoundEvents.BUCKET_FILL,SoundSource.BLOCKS,.64f,1);
        if(add)incoming(p);
        f.hint(p,stock());return true;
    }

    void tick(){
        if(f.type==BOOSTER){
            f.lit=running() && f.live && !f.jam && f.n.allocated>=Rules.PUMP_RUN.get();
            if(!running())serving=null;
        }else if(!holds.isEmpty() && (f.clock()+f.at.asLong())%80==0)reconcile();
    }
    private boolean request(UUID id){
        if(!f.enabled || running() && !id.equals(serving))return false;
        serving=id;runUntil=f.clock()+4;
        return f.live && !f.jam && f.n.allocated>=Rules.PUMP_RUN.get();
    }
    private int available(Station valve,UUID key){
        var record=holds.get(key);
        return (record==null?holds.size()<MAX_CASES:record.valve().equals(valve.at))?water:0;
    }
    private int reserved(Station valve,UUID key){
        var record=holds.get(key);
        return record!=null && record.valve().equals(valve.at)?record.mB():0;
    }
    private void withdraw(Station valve,UUID key,int amount){
        holds.put(key,new Hold(valve.at,reserved(valve,key)+amount));
        water-=amount;
        changed();
    }
    private void settle(Station valve,UUID key,int amount,boolean recover){
        int left=reserved(valve,key)-amount;
        if(left==0)holds.remove(key);
        else holds.put(key,new Hold(valve.at,left));
        if(recover)water+=amount;
        changed();
    }
    String status(){
        if(!f.enabled)return "Отсечён от коллектора";
        if(f.type==BOOSTER)return !running()?"В ожидании":f.lit?"Нагнетание":"Нет питания под нагрузкой";
        return pipe?"Впуск сверху открыт":"Впуск сверху закрыт";
    }
    void read(CompoundTag t){
        var rack=new Rack(f);
        t.putString("stock",stock());
        t.putBoolean("pipe",pipe);
        t.putInt("water",water);t.putInt("tank",capacity());
        t.putInt("held",held()/B);t.putString("occupied",amount(held()));
        t.putInt("power",Rules.PUMP_RUN.get());
        rack.describe(t);
    }

    /** Short-lived view. Check topology again at the next water transfer.
     * A valve houses its own local reserve. Only the extra tanks are shared. */
    static final class Rack {
        private final Station root;
        private final List<Hydraulics> tanks=new ArrayList<>(),pumps=new ArrayList<>();
        private int outlets;
        Rack(Station root){
            this.root=root;
            Base at=root.service().store.at(root.at);
            ArrayDeque<BlockPos> queue=new ArrayDeque<>();
            HashSet<BlockPos> visited=new HashSet<>();
            queue.add(root.at);visited.add(root.at);
            while(!queue.isEmpty() && tanks.size()+pumps.size()+outlets<MAX_CASES){
                var pos=queue.removeFirst();
                if(!root.here(pos) || !(root.level().getBlockEntity(pos) instanceof PowerNode n) || n.station==null ||
                    n.station.water==null || !Objects.equals(root.n.owner(),n.owner()))continue;
                var s=n.station;
                if(s!=root && (!s.enabled || !n.livePort() || s.service().reserved(pos) ||
                    RaidPolicy.held(root.level(),pos) || at!=s.service().store.at(pos)))continue;
                if(s.type==SLUICE)outlets++;
                if(s.type!=SLUICE || s==root)(s.type==BOOSTER?pumps:tanks).add(s.water);
                // The mouth of the valve is free. Other cases mate through all six faces.
                for(var face:PowerGrid.SIDES){
                    if(s.type==SLUICE && face==s.n.front())continue;
                    var next=pos.relative(face);
                    if(visited.contains(next) || !root.here(next))continue;
                    if(root.level().getBlockEntity(next) instanceof PowerNode adjacent && adjacent.type()==SLUICE &&
                            adjacent.front()==face.getOpposite())continue;
                    visited.add(next);queue.addLast(next);
                }
            }
        }
        int head(){return Math.min(Sluice.MAX_ROWS,3+pumps.size());}
        int water(){int total=0;for(var tank:tanks)total+=tank.water;return total;}
        int buckets(){return water()/B;}
        int volume(){int total=0;for(var tank:tanks)total+=tank.capacity()/B;return total;}
        int tanks(){return tanks.size();}
        boolean room(UUID key){
            int free=0;
            for(var tank:tanks){
                free+=tank.reserved(root,key)+tank.free();
                if(free>=B)return true;
            }
            return false;
        }
        int run(UUID key){
            int count=0;
            for(int i=0;i<Math.min(pumps.size(),Sluice.MAX_PUMPS);i++)if(pumps.get(i).request(key))count++;
            return count;
        }
        void stop(UUID key){
            for(var p:pumps)if(key.equals(p.serving)){p.runUntil=0;p.serving=null;}
        }
        // A pipe can split the last bucket across several cases. First
        // prove the whole transfer fits, then settle the same mB exactly.
        // A short counterflow is consumed at the breach. It never acquires
        // a reservation and cannot move an old claim between two tanks.
        boolean compensate(){
            if(water()<B)return false;
            int left=B;
            for(var t:tanks){
                int take=Math.min(left,t.water);
                if(take==0)continue;
                t.water-=take;t.changed();
                if((left-=take)==0)return true;
            }
            return false;
        }
        boolean debit(UUID key){
            int available=0;
            for(var t:tanks){
                available+=t.available(root,key);
                if(available>=B)break;
            }
            if(available<B)return false;
            int left=B;
            for(var t:tanks){
                int take=Math.min(left,t.available(root,key));
                if(take==0)continue;
                t.withdraw(root,key,take);
                if((left-=take)==0)break;
            }
            return true;
        }
        boolean credit(UUID key,boolean recover){
            if(recover && !room(key))return false;
            int left=B;
            for(var t:tanks){
                int pay=Math.min(left,t.reserved(root,key));
                if(pay==0)continue;
                t.settle(root,key,pay,recover);
                if((left-=pay)==0)return true;
            }
            // A disconnected tank can be replaced. A leak only releases
            // reservations; it must never add water to a new case.
            if(!recover)return false;
            for(var t:tanks){
                int pay=Math.min(left,t.free());
                if(pay==0)continue;
                t.water+=pay;t.changed();
                if((left-=pay)==0)return true;
            }
            return false;
        }
        void describe(CompoundTag t){
            t.putInt("boosters",pumps.size());t.putInt("cisterns",tanks.size()-(root.type==SLUICE?1:0));
            t.putInt("depth",head());t.putInt("outlets",outlets);
            t.putInt("reserve",buckets());t.putString("quantity",amount(water()));t.putInt("volume",volume());
            t.putInt("boostCost",Rules.PUMP_RUN.get());
        }
    }
}
