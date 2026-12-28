package shelterchecks;

import frostbases.*;
import frostbases.api.ShelterEvents;
import frostbases.api.ShelterEvents.Hazard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static frostbases.TrapGeometry.*;
import static shelterchecks.Scenario.*;

/** Disposable two-client lab. A normal optical trip wire drives two floor
 * leaves. The same guest walks the same line three times. No injection of
 * trap states, server-side key motion, synthetic sounds or simulated logout. */
final class AmbushPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    static final BlockPos LEFT=CORE.east(4).below(),RIGHT=LEFT.east(),
        BEAM=LEFT.west(2).above(),TEETH=BEAM.north(2),MOTOR=TEETH.west();
    private static final BlockPos FAR=MOTOR.east(640);
    private static final BlockPos PASS=RIGHT.south(3).above(),CELL=PASS.east().below();
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer owner,guest;
    private int since,pairs,pricks,warning;
    private UUID pending,site;
    private float touched;
    private Vec3 impact;
    private String problem;
    private long idle;

    AmbushPair(Scenario q,ServerLevel w){
        this.q=q;this.w=w;owner=q.owner;guest=q.guest;
        NeoForge.EVENT_BUS.addListener(this::defence);
        NeoForge.EVENT_BUS.addListener(this::abort);
    }
    private void defence(ShelterEvents.Defence e){
        if(q.done || e.cause!=Hazard.DROP_FLOOR && e.cause!=Hazard.TINES)return;
        if(!owner.getUUID().equals(e.owner) || !guest.getUUID().equals(e.target) || e.device==null ||
            e.shelter==null || site!=null && !site.equals(e.shelter) || RaidPolicy.frozen(w,LEFT)){
            problem="wrong target, home or offline operation";return;
        }
        site=e.shelter;
        if(!e.applied){
            if(pending!=null)problem="overlapping trap operations";
            pending=e.operation;
        }else{
            if(!e.operation.equals(pending))problem="unmatched trap commit";
            pending=null;
            if(e.cause==Hazard.DROP_FLOOR)pairs++;
            else{
                // Damage may knock a standing player off the tread. Check
                // the actual contact at commit, not 52 ticks after impact.
                pricks++;
                impact=guest.position();
                var teeth=new AABB(98.077,10,94.33,98.923,10.393,94.67);
                if(!teeth.intersects(guest.getBoundingBox()))problem="remote threshold hit "+impact;
            }
        }
    }
    private void abort(ShelterEvents.DefenceAborted e){
        if(!q.done && (e.cause==Hazard.DROP_FLOOR || e.cause==Hazard.TINES))
            problem="unexpected hazard debit before a cancelled movement";
    }
    private void next(int wait){since=q.ticks;q.next(wait);}
    private void deadline(int limit,String what){
        check(q.ticks-since<limit,what+" at "+guest.position()+" hand "+guest.getMainHandItem());
    }
    private PowerNode node(BlockPos p){return (PowerNode)w.getBlockEntity(p);}
    private int stroke(BlockPos p){return TrapGeometry.phase(node(p).dial());}
    private boolean beam(){return (node(BEAM).dial()&4)!=0;}
    private void paired(int stage){
        int a=stroke(LEFT),b=stroke(RIGHT);
        check(a==stage && b==stage,"pair "+a+"/"+b+" expected "+stage+" at "+guest.position());
    }
    private void intact(){
        paired(REST);
        check(pairs==0 && pricks==0 && owner.getHealth()==20 && guest.getHealth()==20 &&
            guest.onGround() && Math.abs(guest.getY()-10)<.02 && !RaidPolicy.permits(guest,CORE,CONFIGURE) &&
            !RaidPolicy.permits(guest,CORE,READ_CONTROLLER),"no fall, injury, or controller grant");
    }
    private void use(BlockPos pos,Direction side,ItemStack held){
        q.hand(owner,held);
        var hit=new BlockHitResult(pos.getCenter().relative(side,.5),side,pos,false);
        var r=owner.gameMode.useItemOn(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(r.consumesAction(),"use "+pos+" "+r);
    }
    private void key(int id){
        check(owner.containerMenu instanceof StationMenu m && m.stillValid(owner) &&
            m.clickMenuButton(owner,id),"control "+id+" at "+owner.position());
    }
    private void openPanel(BlockPos pos){
        owner.teleportTo(w,pos.getX()+.5,10,pos.getZ()-2.35,0,37);
        use(pos,Direction.UP,ItemStack.EMPTY);
    }
    private void onLine(BlockPos pos){
        if(!(owner.containerMenu instanceof StationMenu m) || m.type!=PowerType.DROP_FLOOR){
            openPanel(pos);key(MODE);q.delay=3;return;
        }
        key(SWITCH);owner.closeContainer();next(5);
    }
    private void permit(){
        owner.teleportTo(w,101.5,10,101.4,180,25);
        use(PASS,Direction.SOUTH,Part.SPANNER.stack());
        key(PERMIT);
    }
    private void build(){
        // The entire pit and the step out to the north belong to this lab.
        // Each leaf is installed on a temporary scaffold from above.
        for(var p:new BlockPos[]{LEFT,RIGHT,LEFT.west(),BEAM.below(),BEAM.north().below(),
                TEETH.below(),RIGHT.south(),RIGHT.south(2),PASS.below(),CELL}){
            w.removeBlock(p,false);
            w.setBlockAndUpdate(p.below(),Blocks.STONE_BRICKS.defaultBlockState());
            q.position(owner,p.above());
            if(p.equals(CELL)){
                var battery=q.recipe("battery_standard").copyWithCount(1);
                CustomData.update(DataComponents.CUSTOM_DATA,battery,t->t.putInt("remaining_fe",150000));
                use(p.below(),Direction.UP,battery);
                check(node(CELL).charge()>0,"charged battery");
            }else if(p.equals(LEFT) || p.equals(RIGHT)){
                q.place(owner,p,"drop_floor_standard");
                w.setBlockAndUpdate(p.below(2),Blocks.STONE_BRICKS.defaultBlockState());
                w.removeBlock(p.below(),false);
            }else q.place(owner,p,"cable_standard");
        }
        w.removeBlock(LEFT.north(),false);
        w.setBlockAndUpdate(LEFT.north().below(),Blocks.STONE_BRICKS.defaultBlockState());
        w.setBlockAndUpdate(RIGHT.east(2).above(),Blocks.POLISHED_ANDESITE.defaultBlockState());
        owner.teleportTo(w,100.5,10,96.5,90,25);
        q.place(owner,BEAM,"beam_standard");
        q.position(owner,TEETH);q.place(owner,TEETH,"tines_standard");
        q.position(owner,PASS);q.place(owner,PASS,"squall_standard");
        check(node(BEAM).front()==Direction.EAST && node(PASS).front()==Direction.NORTH &&
            node(LEFT).front()==node(RIGHT).front(),"wired beam across both leaves and a north sector");
        q.position(owner,CORE);
    }
    private void hand(Item item){q.hand(guest,item==Items.AIR?ItemStack.EMPTY:new ItemStack(item));}
    private void park(){
        hand(Items.AIR);
        guest.teleportTo(w,100.5,10,98.05,180,23);
    }
    private void observe(){owner.teleportTo(w,102.5,10,97.68,120,31);}
    private void stepOnFloor(){hand(Items.CYAN_DYE);}
    private boolean centred(){
        deadline(160,"walking across the beam");
        return guest.getZ()<96.79 && guest.getZ()>96.24 && guest.onGround();
    }
    private void approachTeeth(){
        hand(Items.AIR);
        guest.teleportTo(w,98.5,10,92.63,0,20);
    }
    private void checkTeeth(){
        check(Math.abs(guest.getX()-98.5)<.2 && Math.abs(guest.getZ()-94.5)<.36 &&
            guest.isAlive() && guest.onGround(),"guest still over the real threshold "+guest.position());
    }
    private void receipt(ServerPlayer p,Item marker){
        check(p.containerMenu==p.inventoryMenu && p.getOffhandItem().isEmpty(),"empty receipt hand");
        q.hand(p,new ItemStack(marker));
    }
    private void setMotor(){
        // The guest is outside the registered hut, behind a three-high wall,
        // but just within the stock engine radius. Only the guest travels out
        // of chunk range, so no change of server power can explain the silence.
        for(int x=96;x<=98;x++)for(int y=10;y<=12;y++)
            w.setBlockAndUpdate(new BlockPos(x,y,88),Blocks.STONE_BRICKS.defaultBlockState());
        for(var centre:new BlockPos[]{new BlockPos(97,10,79),FAR})
            for(var p:BlockPos.betweenClosed(centre.offset(-1,-1,-1),centre.offset(1,-1,1)))
                w.setBlockAndUpdate(p,Blocks.STONE_BRICKS.defaultBlockState());
        guest.teleportTo(w,97.5,10,79.7,0,4);
        q.position(owner,MOTOR);
        q.place(owner,MOTOR,"generator_despicable");
    }
    private void toggleMotor(boolean start){
        q.position(owner,MOTOR);
        q.hand(owner,Part.SPANNER.stack());q.use(owner,MOTOR);
        check(owner.containerMenu instanceof PowerMenu && node(MOTOR).armed()!=start,"generator control");
        var panel=(PowerMenu)owner.containerMenu;
        if(start){
            owner.getInventory().setItem(8,new ItemStack(Items.COAL));
            panel.clicked(36,0,ClickType.QUICK_MOVE,owner);
            check(panel.getSlot(0).getItem().getCount()==1,"one real coal at the fuel hatch");
        }
        check(panel.clickMenuButton(owner,0),"owner generator switch");
        owner.closeContainer();
    }
    private void witness(Item marker){
        q.hand(owner,new ItemStack(marker));hand(marker);
    }
    private boolean confirmed(Item marker,boolean both){
        deadline(420,"motor source receipt "+marker+" (see client logs)");
        return guest.getOffhandItem().is(marker) && (!both || owner.getOffhandItem().is(marker));
    }
    void step(){
        check(problem==null && pending==null && pairs<=1 && pricks<=1,
            "defence transactions "+pairs+"/"+pricks+" "+problem);
        switch(q.phase){
            case 1->{
                q.place(owner,CORE,"core_standard");q.use(owner,CORE);
                check(panel(owner).view().title().equals("Новое убежище"),"registration");next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,CORE,READ_CONTROLLER))return;
                check(!owner.isCreative() && !guest.isCreative() && !owner.isSpectator() && !guest.isSpectator() &&
                    w.getServer().isPvpAllowed(),"two survival clients with normal protection");
                q.position(guest,CORE.west(5));build();next(18);
            }
            case 3->onLine(LEFT);
            case 4->onLine(RIGHT);
            case 5->{openPanel(TEETH);key(SWITCH);owner.closeContainer();park();observe();next(22);}
            case 6->{
                for(var p:new BlockPos[]{LEFT,RIGHT,BEAM,TEETH})
                    check((node(p).dial()&15)==3,"armed, paid and idle "+p+" dial "+node(p).dial());
                check((node(LEFT).dial()>>18&3)==1 && (node(RIGHT).dial()>>18&3)==1,"line mode on both leaves");
                owner.teleportTo(w,101.5,10,96.5,90,46);next(13);
            }
            case 7->{
                check(owner.onGround() && !beam(),"owner is not a beam target");
                stepOnFloor();next(0);
            }
            case 8->{if(!centred())return;hand(Items.AIR);next(18);}
            case 9->{
                intact();
                check(beam() && owner.onGround() && owner.blockPosition().equals(RIGHT.above()),
                    "a valid beam request with the owner on the other leaf");
                pass("live beam, intruder on one leaf and owner on the second, both leaves veto the fall");
                observe();guest.teleportTo(w,100.5,10,101.4,180,14);next(56);
            }
            case 10->{check(!beam(),"line reset");permit();next(4);}
            case 11->{key(ASSIGN);next(4);}
            case 12->{key(DELIVERY+8);owner.closeContainer();park();next(12);}
            case 13->{stepOnFloor();next(0);}
            case 14->{if(!centred())return;hand(Items.AIR);next(21);}
            case 15->{
                intact();check(!beam(),"the real white passage silences this detector");
                permit();owner.closeContainer();next(17);
            }
            case 16->{
                intact();check(!beam(),"grace to leave after revocation");
                pass("sector permit protects the same guest without granting control, then exit grace");
                park();observe();next(54);
            }
            case 17->{check(!beam(),"no held signal before crossing");stepOnFloor();next(0);}
            case 18->{
                deadline(155,"fresh alarm after revocation");
                if(stroke(LEFT)==REST)return;
                paired(WIND_UP);check(beam(),"optical request");warning=q.ticks;next(0);
            }
            case 19->{
                deadline(18,"matching strokes");
                if(stroke(LEFT)==WIND_UP){paired(WIND_UP);return;}
                paired(STRIKE);
                check(q.ticks-warning==lead(PowerType.DROP_FLOOR) && pairs==1,"one paid fall after full warning");
                hand(Items.AIR);next(56);
            }
            case 20->{
                paired(WAIT);
                check(guest.onGround() && Math.abs(guest.getY()-8)<.03 && guest.getHealth()==20 &&
                    w.noCollision(guest,guest.getBoundingBox()),"shaft remains open for its occupant "+guest.position());
                hand(Items.LIME_DYE);next(0);
            }
            case 21->{
                deadline(185,"two real jumps to leave the pit");
                if(guest.getZ()>=94.85 || guest.getY()<9.99 || !guest.onGround())return;
                hand(Items.AIR);next(24);
            }
            case 22->{
                paired(REST);check(pairs==1 && guest.getHealth()==20 && owner.getHealth()==20,"one safe landing");
                pass("after revocation one beam opens both leaves, shared latch and spring wait for a real exit");
                approachTeeth();owner.teleportTo(w,96.5,10,93.7,-68,34);next(13);
            }
            case 23->{hand(Items.ORANGE_DYE);next(0);}
            case 24->{
                deadline(165,"positive control for threshold");
                if(pricks==0)return;
                check(stroke(TEETH)==STRIKE && guest.getHealth()<20 && owner.getHealth()==20,
                    "the armed threshold only affects the guest");
                touched=guest.getHealth();hand(Items.AIR);next(52);
            }
            case 25->{
                check(stroke(TEETH)==REST && pricks==1 && impact!=null && guest.isAlive() &&
                    guest.onGround() && guest.position().distanceToSqr(impact)<6.25 &&
                    w.noCollision(guest,guest.getBoundingBox()),"one actual strike, free footing after recoil");
                System.out.println("FROSTBASES TINES contact="+impact+" after="+guest.position());
                receipt(owner,Items.CLOCK);receipt(guest,Items.CLOCK);next(0);
            }
            case 26->{
                deadline(210,"both local sound receipts (see client logs)");
                if(!owner.getOffhandItem().is(Items.CLOCK) || !guest.getOffhandItem().is(Items.CLOCK))return;
                pass("both independent clients decoded the six trap samples, guest health "+touched);
                setMotor();next(34);
            }
            case 27->{
                toggleMotor(true);
                witness(Items.LAPIS_LAZULI);next(46);
            }
            case 28->{
                if(!confirmed(Items.LAPIS_LAZULI,true))return;
                check(node(MOTOR).moving() && node(MOTOR).localRate()>0,"real generator load");
                pass("one real starter at the panel and outside the opaque wall, no decorative leak");
                guest.teleportTo(w,FAR.getX()+.5,10,FAR.getZ()+.5,180,4);
                hand(Items.AMETHYST_SHARD);next(28);
            }
            case 29->{
                if(!confirmed(Items.AMETHYST_SHARD,false))return;
                check(node(MOTOR).moving(),"owner keeps the same machine running while the guest unloads");
                approachTeeth();hand(Items.QUARTZ);next(37);
            }
            case 30->{
                if(!confirmed(Items.QUARTZ,false))return;
                check(node(MOTOR).moving() && node(MOTOR).localRate()>0,"loaded return");
                toggleMotor(false);witness(Items.REDSTONE);next(38);
            }
            case 31->{
                if(!confirmed(Items.REDSTONE,true))return;
                check(!node(MOTOR).moving() && !node(MOTOR).armed() && node(MOTOR).localRate()==0,
                    "generator switch stopped the source");
                pass("guest chunk unloaded and reloaded, motor resumed without a starter, both clients silent after cut");
                owner.teleportTo(w,99.5,10,93.64,55,32);
                approachTeeth();next(26);
            }
            case 32->{hand(Items.ORANGE_DYE);next(0);}
            case 33->{
                deadline(165,"same threshold rewound");
                if(stroke(TEETH)==REST)return;
                check(stroke(TEETH)==WIND_UP && !RaidPolicy.frozen(w,TEETH),"second warning while online");
                warning=q.ticks;next(3);
            }
            case 34->{
                check(stroke(TEETH)==WIND_UP && q.ticks-warning<lead(PowerType.TINES),"withdraw before contact");
                touched=guest.getHealth();
                System.out.println("FROSTBASES SWITCH · owner leaves, only guest remains");
                owner.connection.disconnect(Component.literal("End local trap shift"));next(38);
            }
            case 35->{
                checkTeeth();hand(Items.AIR);
                check(w.getServer().getPlayerList().getPlayer(owner.getUUID())==null && RaidPolicy.frozen(w,TEETH) &&
                    stroke(TEETH)==REST && guest.getHealth()>=touched && pricks==1,"no delayed strike after logout");
                idle=node(CELL).charge();approachTeeth();next(121);
            }
            case 36->{hand(Items.ORANGE_DYE);next(0);}
            case 37->{
                deadline(165,"offline threshold approach");
                if(guest.getZ()<94.24)return;
                next(42);
            }
            case 38->{
                checkTeeth();paired(REST);
                check(guest.getHealth()>=touched && pricks==1 && pairs==1 && RaidPolicy.frozen(w,LEFT) &&
                    stroke(TEETH)==REST && node(CELL).charge()==idle,"same path, no new energy debit or harm offline");
                q.hand(guest,new ItemStack(Items.COMPASS));next(0);
            }
            case 39->{
                deadline(200,"visitor confirms final cancelled catch (see client log)");
                if(!guest.getOffhandItem().is(Items.COMPASS))return;
                pass("owner leaves during warning, no impact, injury, restart or FE loss on a fresh offline crossing");
                q.finish();
            }
            default->throw new IllegalStateException("unknown pair phase "+q.phase);
        }
    }
}
