package shelterchecks;

import frostbases.*;
import frostbases.api.ShelterEvents;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;

/** Two connected survival players on the marked, fresh loopback server only.
 * All access changes go through the public menus. No combat state is injected. */
final class CombatPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private static final BlockPos A=CORE.east(4).south(2), B=A.east(4), BANK=A.west(2).below();
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer owner,visitor;
    private PlayerTeam allies;
    private int since,damageStat,xp,starts,applied,aborted;
    private UUID pending;
    private boolean veto,clientSeated;
    private float before,impactHealth,loss;
    private long releaseAt=-1,impactAt=-1;

    CombatPair(Scenario q,ServerLevel w){
        this.q=q;this.w=w;
        owner=q.owner;visitor=q.guest;
    }
    private PowerNode node(BlockPos at){return (PowerNode)w.getBlockEntity(at);}
    private int stock(BlockPos at){return node(at).dial()>>4&7;}
    private int phase(BlockPos at){return node(at).dial()>>7&7;}
    private int damageStat(){return owner.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT));}
    private void closed(){
        check(!RaidPolicy.permits(visitor,CORE,CONFIGURE) && !RaidPolicy.permits(visitor,CORE,READ_CONTROLLER),
            "no cabinet or controller right for the visitor");
    }
    private void untouched(){
        check(visitor.getHealth()==before && loss==0 && stock(A)==4 && stock(B)==4,
            "no debit or injury "+stock(A)+" / "+stock(B)+" hp "+visitor.getHealth());
    }
    private void next(int wait){since=q.ticks;q.next(wait);}
    private boolean await(BlockPos at,int phase){
        check(q.ticks-since<65,"timed out waiting for stage "+phase+" at "+at+" dial "+node(at).dial()+
            " operator "+owner.position()+" direction "+owner.getLookAngle()+" visitor "+visitor.position());
        return phase(at)==phase;
    }
    private void rear(ServerPlayer p,BlockPos at){
        p.teleportTo(w,at.getX()+.68,at.getY(),at.getZ()+2.77,180,33);
        p.lookAt(Anchor.EYES,at.getCenter().add(.18,-.16,.36));
    }
    private void lane(double right,double forward){
        visitor.teleportTo(w,A.getX()+.5+right,A.getY(),A.getZ()+.5-forward,0,9);
    }
    private void useRear(ServerPlayer p,BlockPos at,ItemStack held){
        q.hand(p,held);
        var hit=w.clip(new ClipContext(p.getEyePosition(),at.getCenter().add(.18,-.16,.36),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(at),"physical rear tray "+hit);
        var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(r.consumesAction(),"rear interaction "+r);
    }
    private void key(int id){
        check(owner.containerMenu instanceof StationMenu m && m.clickMenuButton(owner,id),"owner key "+id);
    }
    private void cabinet(BlockPos at,int id){
        rear(owner,at);useRear(owner,at,Part.SPANNER.stack());
        key(id);
        if(id!=DRIVE && owner.containerMenu!=owner.inventoryMenu)owner.closeContainer();
    }
    private void invite(){
        rear(owner,A);useRear(owner,A,Part.SPANNER.stack());
        key(PERMIT);
    }
    private void place(){
        for(int x=0;x<=6;x++){
            var at=BANK.east(x);
            w.removeBlock(at,false);
            w.setBlockAndUpdate(at.below(),Blocks.STONE_BRICKS.defaultBlockState());
            q.position(owner,at.above());
            if(x==0){
                var pack=q.recipe("battery_standard");
                CustomData.update(DataComponents.CUSTOM_DATA,pack,t->t.putInt("remaining_fe",150000));
                q.hand(owner,pack);
                var foot=at.below();
                owner.gameMode.useItemOn(owner,w,pack,InteractionHand.MAIN_HAND,
                    new BlockHitResult(foot.getCenter().add(0,.5,0),Direction.UP,foot,false));
                check(node(at)!=null && node(at).charge()>0,"real charged battery");
            }else q.place(owner,at,"cable_standard");
        }
        for(var at:new BlockPos[]{A,B}){
            q.position(owner,at);q.place(owner,at,"lancer_standard");
            check(node(at).front()==Direction.NORTH,"north guide "+at);
        }
    }
    private void operate(){
        cabinet(A,DRIVE);
        check(owner.containerMenu==owner.inventoryMenu,"operator physically at the post");
        sight();
    }
    private void sight(){
        // The real client can acknowledge the previous teleport *after* the
        // panel closes. Give it the precise camera angle of the held sight.
        var aim=visitor.getBoundingBox().getCenter().subtract(owner.getEyePosition());
        owner.teleportTo(w,owner.getX(),owner.getY(),owner.getZ(),(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),
            (float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
    }
    private boolean holdSight(){
        owner.lookAt(Anchor.EYES,visitor.getBoundingBox().getCenter());
        return await(A,2);
    }
    private void trigger(){
        check(owner.gameMode.useItem(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),
            "spanner trigger");
    }
    private void cut(){
        var aim=A.getCenter().add(-.20,-.16,.36);
        visitor.lookAt(Anchor.EYES,aim);
        var hit=w.clip(new ClipContext(visitor.getEyePosition(),aim,ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE,visitor));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(A),"exposed terminal");
        visitor.gameMode.useItemOn(visitor,w,visitor.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    @SubscribeEvent public void confirm(ShelterEvents.Defence e){
        if(e.cause!=ShelterEvents.Hazard.LANCER)return;
        check(e.target.equals(visitor.getUUID()) && e.owner.equals(owner.getUUID()) && e.shelter!=null,"real identities");
        if(!e.applied){
            check(pending==null,"no duplicate start");
            starts++;pending=e.operation;
            if(veto)e.setCanceled(true);
            else releaseAt=w.getGameTime();
        }else{
            check(e.operation.equals(pending),"settled the started shot");
            applied++;pending=null;
        }
    }
    @SubscribeEvent public void cancelled(ShelterEvents.DefenceAborted e){
        if(e.cause!=ShelterEvents.Hazard.LANCER)return;
        check(e.operation.equals(pending),"cancelled the started shot");
        aborted++;pending=null;
    }
    @SubscribeEvent public void wound(LivingDamageEvent.Pre e){
        if(e.getEntity()==visitor && e.getSource().getMsgId().equals("frostbases.turret"))impactHealth=visitor.getHealth();
    }
    @SubscribeEvent public void hurt(LivingDamageEvent.Post e){
        if(!e.getSource().getMsgId().equals("frostbases.turret"))return;
        check(e.getEntity()==visitor && e.getSource().getEntity()==null && e.getSource().getDirectEntity()==null,
            "no credited player, no substitute shooter");
        impactAt=w.getGameTime();
        loss=impactHealth-visitor.getHealth();
    }

    void step(){
        switch(q.phase){
            case 1->{
                q.place(owner,CORE,"core_standard");q.use(owner,CORE);
                check(panel(owner).view().title().equals("Новое убежище"),"registration");
                next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,CORE,READ_CONTROLLER))return;
                check(!owner.isCreative() && !visitor.isCreative() && visitor.getArmorValue()==0 && visitor.getHealth()>12,
                    "two survival players and no armour");
                NeoForge.EVENT_BUS.register(this);
                before=visitor.getHealth();
                q.position(visitor,CORE.west(7));place();
                rear(owner,A);lane(-1.6,-2.27);next(17);
            }
            case 3->{invite();next(3);}
            case 4->{key(ASSIGN);next(3);}
            case 5->{
                key(DELIVERY+7);owner.closeContainer();closed();
                rear(owner,B);rear(visitor,A);next(9);
            }
            case 6->{
                useRear(visitor,A,Part.ROUND.stack().copyWithCount(2));
                check(stock(A)==2 && visitor.getMainHandItem().isEmpty(),"agreed delivery");
                next(9);
            }
            case 7->{
                useRear(visitor,A,Part.ROUND.stack());
                check(stock(A)==2 && visitor.getMainHandItem().getCount()==1,"second delivery refused");
                q.hand(visitor,ItemStack.EMPTY);lane(-1.6,-2.27);next(9);
            }
            case 8->{
                useRear(owner,B,Part.ROUND.stack().copyWithCount(4));
                rear(owner,A);next(9);
            }
            case 9->{
                useRear(owner,A,Part.ROUND.stack().copyWithCount(2));untouched();
                pass("one rear delivery, no second deposit, both magazines paid");
                next(22);
            }
            case 10->{cabinet(A,SettingDial.FUNCTION+2);next(9);}
            case 11->{cabinet(A,SWITCH);next(9);}
            case 12->{cabinet(B,SettingDial.FUNCTION+2);next(9);}
            case 13->{cabinet(B,SWITCH);next(9);}
            case 14->{
                check((node(A).dial()&3)==3 && (node(B).dial()&3)==3,"two live posts");
                invite();next(3);
            }
            case 15->{key(ASSIGN);lane(0,2.4);next(3);}
            case 16->{
                if(!await(A,2))return;
                key(DELIVERY+8);owner.closeContainer();next(12);
            }
            case 17->{
                untouched();closed();
                check(phase(A)==0 && starts==0,"new right cancels a real fixed lock before launch");
                rear(owner,B);rear(visitor,A);next(9);
            }
            case 18->{
                useRear(visitor,A,Part.SPANNER.stack());
                check(visitor.containerMenu==visitor.inventoryMenu,"pass does not open a station");
                q.hand(visitor,ItemStack.EMPTY);lane(2,6);next(52);
            }
            case 19->{
                untouched();
                check(phase(A)==0 && phase(B)==0,"shared route in overlap");
                cabinet(A,SWITCH);next(49);
            }
            case 20->{
                untouched();
                check(phase(B)==0,"other post respects live permit with issuing post disarmed");
                lane(4,4);next(0);
            }
            case 21->{
                if(!await(B,1))return;
                lane(2,6);next(19);
            }
            case 22->{
                untouched();check(phase(B)==0,"back inside the marked lane");
                pass("active lock withdrawn, marked sector on both posts, no permission outside the sector or at the controls");
                cabinet(B,SWITCH);next(9);
            }
            case 23->{cabinet(A,SWITCH);lane(0,7);next(11);}
            case 24->{cabinet(A,PERMIT);next(22);}
            case 25->{
                untouched();check(phase(A)==0,"withdrawal gives a short exit window");
                next(0);
            }
            case 26->{
                if(!await(A,2))return;
                var board=w.getScoreboard();
                allies=board.addPlayerTeam("qa_combat");
                board.addPlayerToTeam(owner.getScoreboardName(),allies);
                board.addPlayerToTeam(visitor.getScoreboardName(),allies);
                check(owner.isAlliedTo(visitor),"real allies");
                next(51);
            }
            case 27->{
                untouched();check(phase(A)==0 && starts==0,"new allies suppress a fixed lock");
                w.getScoreboard().removePlayerTeam(allies);
                pass("revoked route gives an exit, then new warning and live alliance protection");
                cabinet(A,SettingDial.FUNCTION+4);next(9);
            }
            case 28->{cabinet(A,SWITCH);next(48);}
            case 29->{
                untouched();check(phase(A)==0,"manual post does not track automatically");
                operate();next(0);
            }
            case 30->{
                if(!holdSight())return;
                next(14);
            }
            case 31->{
                untouched();check(phase(A)==2,"held on target but no fire without a click");
                q.hand(owner,ItemStack.EMPTY);next(11);
            }
            case 32->{
                untouched();check(phase(A)==0 && starts==0,"changing tool aborts the lease");
                veto=true;
                owner.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.COMPASS));
                rear(owner,A);useRear(owner,A,Part.SPANNER.stack());
                check(owner.containerMenu instanceof StationMenu,"front-page manual controls open");
                next(0);
            }
            case 33->{
                if(owner.containerMenu!=owner.inventoryMenu){
                    check(q.ticks-since<105,"the native client did not take the levers");return;
                }
                if(!clientSeated){clientSeated=true;sight();since=q.ticks;return;}
                if(!holdSight())return;
                trigger();next(16);
            }
            case 34->{
                untouched();check(starts==1 && aborted==1 && applied==0 && pending==null,"defence veto precedes debit");
                pass("manual hold, loss of tool and a pre-launch veto cost no ammunition");
                veto=false;next(0);
            }
            case 35->{
                if(!holdSight())return;
                damageStat=damageStat();xp=owner.totalExperience;
                owner.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.CLOCK));
                owner.inventoryMenu.broadcastChanges();
                next(15);
            }
            case 36->{
                if(q.ticks-since<50 && (starts<2 || pending!=null))return;
                check(starts==2 && aborted==1 && applied==1 && pending==null,"one committed event after one veto");
                check(loss==11 && stock(A)==3 && stock(B)==4,"one real manual hit, health delta "+loss);
                check(releaseAt>=0 && impactAt-releaseAt==5,
                    "seven-block manual shot has a real five-tick flight, got "+(impactAt-releaseAt));
                check(owner.totalExperience==xp && damageStat()==damageStat && visitor.getLastHurtByMob()!=owner,
                    "no operator damage credit, aggro or experience");
                owner.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                q.hand(owner,ItemStack.EMPTY);closed();
                pass("client lever and native use key, five ticks of flight, 11 HP lost, no player credit, XP or extra rights");
                cabinet(B,SettingDial.FUNCTION+3);lane(4,6);next(9);
            }
            case 37->{cabinet(B,SWITCH);next(76);}
            case 38->{
                check(phase(B)==0 && stock(B)==4 && starts==2,"ordinary visitor ignored by the strict head");
                visitor.teleportTo(w,A.getX()+.30,A.getY(),A.getZ()+2.77,180,33);
                q.hand(visitor,Part.CUTTERS.stack());cut();
                check((node(A).dial()&1)==1,"one tap cannot cut a terminal");
                next(3);
            }
            case 39->{
                check(q.ticks-since<=60,"repeated physical contact with the same terminal");
                cut();
                if(visitor.getMainHandItem().getDamageValue()==0){q.delay=3;return;}
                check(visitor.getMainHandItem().getDamageValue()==1,"one cut paid");
                next(9);
            }
            case 40->{
                check((node(A).dial()&3)==0 && (node(A).dial()>>27&7)==4 && stock(A)==3,
                    "severed terminal, visible trace, no magazine handed out");
                q.hand(visitor,ItemStack.EMPTY);lane(4,6);
                q.position(owner,CORE.west(7));next(0);
            }
            case 41->{
                if(!await(B,1))return;
                lane(4,1.1);next(45);
            }
            case 42->{
                check(starts==2 && phase(B)==0 && stock(B)==4 && stock(A)==3,"dead zone stops the acquisition");
                closed();
                pass("strict post ignores transit, sees the actual cutter, loses them at the pedestal");
                NeoForge.EVENT_BUS.unregister(this);
                q.finish();
            }
            default->throw new IllegalStateException("unknown combat pair stage "+q.phase);
        }
    }
}
