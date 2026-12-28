package shelterchecks;

import frostbases.*;
import frostbases.api.ShelterEvents;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import static frostbases.RaidPolicy.Action.READ_CONTROLLER;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;

/** Dedicated, empty loopback copy only. Neither player respawns during
 * the test. Check range and, on the second copy, a real intervening wall. */
final class SealPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private static final BlockPos CONSOLE=CORE.west(4).south(3), LANE=CONSOLE.east(10);
    private static final BlockPos COVER=CONSOLE.east(2),NEAR=CONSOLE.east(4),KEEP=LANE.offset(2,3,1);
    private final boolean veto="collapseVeto".equals(System.getProperty("frostbases.check"));
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer owner,visitor;
    private int ignition=-1,delayed=-1,candidates,applied,removals;
    private UUID operation;
    private boolean stood;
    SealPair(Scenario q,ServerLevel w){
        this.q=q;this.w=w;owner=q.owner;visitor=q.guest;
    }
    private void power(){
        for(int i=2;i>=0;i--){
            var at=CONSOLE.west(i).below();
            w.removeBlock(at,false);w.setBlockAndUpdate(at.below(),Blocks.STONE_BRICKS.defaultBlockState());
            q.position(owner,at.above());
            if(i==2){
                var pack=q.recipe("battery_standard");
                CustomData.update(DataComponents.CUSTOM_DATA,pack,t->t.putInt("remaining_fe",150000));
                q.hand(owner,pack);
                var foot=at.below();
                owner.gameMode.useItemOn(owner,w,pack,InteractionHand.MAIN_HAND,
                    new BlockHitResult(foot.getCenter().add(0,.5,0),Direction.UP,foot,false));
                check(w.getBlockEntity(at) instanceof PowerNode node && node.charge()>0,"charged battery");
            }else q.place(owner,at,"cable_standard");
        }
        q.position(owner,CONSOLE);q.place(owner,CONSOLE,"last_seal_standard");
    }
    private void wall(BlockPos at){
        var stack=new ItemStack(Items.BRICKS);
        owner.setPos(at.getX()+.5,at.getY(),at.getZ()-2.35);
        owner.setShiftKeyDown(true);
        q.hand(owner,stack);
        var foot=at.below();
        try{
            owner.gameMode.useItemOn(owner,w,stack,InteractionHand.MAIN_HAND,
                new BlockHitResult(foot.getCenter().add(0,.5,0),Direction.UP,foot,false));
        }finally{owner.setShiftKeyDown(false);}
        check(w.getBlockState(at).is(Blocks.BRICKS),"witnessed structure "+at);
    }
    private void key(int button){
        check(owner.containerMenu instanceof StationMenu m && m.clickMenuButton(owner,button),"owner button "+button);
    }
    @SubscribeEvent public void loss(ShelterEvents.Dissolve event){
        if(event.owner.equals(owner.getUUID()) && event.position.getX()>=LANE.getX()-2 &&
            event.position.getX()<=LANE.getX()+2){
            removals++;
            if(veto && event.position.equals(KEEP)){event.setCanceled(true);stood=true;}
        }
    }
    @SubscribeEvent public void pressure(ShelterEvents.Defence event){
        if(event.cause!=ShelterEvents.Hazard.COLLAPSE || !event.owner.equals(owner.getUUID()))return;
        if(operation==null)operation=event.operation;
        check(operation.equals(event.operation),"original operation");
        if(event.target.equals(owner.getUUID()) && event.applied)ignition=q.ticks;
        if(!event.target.equals(visitor.getUUID()))return;
        if(event.applied){applied++;delayed=q.ticks;}
        else{
            candidates++;
            check(ignition>=0 && !owner.isAlive(),"visitor outside first wave");
            if(veto || candidates>1)event.setCanceled(true);
        }
    }
    private boolean standing(){
        return stood && w.getBlockState(KEEP).is(Blocks.BRICKS) && w.getBlockState(COVER).is(Blocks.STONE_BRICKS);
    }
    void step(){
        switch(q.phase){
            case 1->{
                q.place(owner,CORE,"core_standard");q.use(owner,CORE);
                check(panel(owner).view().title().equals("Новое убежище"),"registration");q.next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,CORE,READ_CONTROLLER))return;
                check(!owner.isCreative() && !visitor.isCreative() && owner.getArmorValue()==0 && visitor.getArmorValue()==0 &&
                    owner.getHealth()>=20 && visitor.getHealth()>=20,"two healthy survival players");
                NeoForge.EVENT_BUS.register(this);
                q.position(visitor,CORE.west(7));power();
                for(int y=0;y<4;y++)for(int x=-2;x<=2;x++)wall(LANE.offset(x,y,1));
                if(veto)for(int y=0;y<3;y++)for(int z=-1;z<=1;z++){
                    var pos=COVER.offset(0,y,z);
                    check(w.isEmptyBlock(pos) && w.setBlockAndUpdate(pos,Blocks.STONE_BRICKS.defaultBlockState()),"existing masonry");
                }
                var start=veto?NEAR:LANE;
                visitor.teleportTo(w,start.getX()+.5,start.getY(),start.getZ()+.5,180,0);
                q.position(owner,CONSOLE);q.next(26);
            }
            case 3->{
                q.hand(owner,Part.CASSETTE.stack());q.use(owner,CONSOLE);
                check(owner.getMainHandItem().isEmpty() && owner.containerMenu instanceof StationMenu,"seated cassette");
                q.next(10);
            }
            case 4->{key(CENSUS);q.next(11);}
            case 5->{
                key(ACCEPT);owner.closeContainer();
                double squared=visitor.distanceToSqr(CONSOLE.getCenter());
                check(veto?squared<4.5*4.5:squared>8.5*8.5,"exposure geometry "+squared);
                q.next(904);
            }
            case 6->{
                check(ignition>=0 && !owner.isAlive() && visitor.isAlive() && applied==0,
                    "ignition kills the exposed owner only, owner="+owner.getHealth()+" guest="+visitor.getHealth());
                check(visitor.getHealth()==20 && candidates==0,"no hidden damage behind the wall or beyond ignition radius");
                pass("owner died at console on tick "+ignition+", second player healthy "+(veto?"in adjacent room":"outside first wave"));
                if(veto)visitor.teleportTo(w,LANE.getX()+.5,LANE.getY(),LANE.getZ()+.5,180,0);
                q.next(180);
            }
            case 7->{
                int destroyed=0;
                for(int y=0;y<4;y++)for(int x=-2;x<=2;x++)if(!w.getBlockState(LANE.offset(x,y,1)).is(Blocks.BRICKS))destroyed++;
                System.out.println("FROSTBASES COLLAPSE owner="+owner.getHealth()+" remains online="+
                    (w.getServer().getPlayerList().getPlayer(owner.getUUID())!=null)+" walls="+destroyed+
                    " veto checks="+removals+" guest="+visitor.getHealth()+" candidates="+candidates+" applied="+applied);
                check(removals>=12 && destroyed>=12,"real later wall failure");
                if(veto){
                    check(standing() && visitor.isAlive() && visitor.getHealth()==20 && candidates==1 && applied==0,
                        "both protection events honored through final contact");
                    pass("cover, structural veto, victim veto, no replay");
                }else{
                    check(applied==1 && delayed>ignition && visitor.getHealth()<20 && candidates<=2,
                        "authorised structural impact survives owner's death");
                    pass("same operation, later local impact, no replay after death");
                }
                NeoForge.EVENT_BUS.unregister(this);q.finish();
            }
            default->throw new IllegalStateException("unknown collapse pair phase "+q.phase);
        }
    }
}
