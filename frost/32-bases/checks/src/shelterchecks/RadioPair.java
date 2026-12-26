package shelterchecks;

import frostbases.*;
import static shelterchecks.Scenario.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Dedicated loopback only, fresh disposable world + two ordinary connected clients.
 * This exercises the far path without forcing the intervening chunks to load. */
final class RadioPair {
    private static final BlockPos SITE=new BlockPos(96,10,96), POST=SITE.east(), SENSOR=SITE.east(2),
        DOOR=SENSOR.north(),FAR=SITE.east(512),MID=SITE.east(256),COIL=DOOR.north(3).west(2);
    private final Scenario q;
    private final ServerLevel w;
    private int before;
    private int cap(ItemStack s){return s.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored();}
    RadioPair(Scenario q,ServerLevel w){this.q=q;this.w=w;}
    private void part(ServerPlayer p,BlockPos at,String name){
        q.position(p,at);q.place(p,at,name+"_standard");
    }
    private void handset(ServerPlayer p){
        var rx=q.recipe("finder");
        var pack=Part.PACK.stack();q.hand(p,pack);
        var cell=pack.getCapability(Capabilities.EnergyStorage.ITEM);
        int start=cell.receiveEnergy(24000,false);
        var inv=p.getInventory();inv.setItem(20,rx);
        var menu=open(p);
        check(menu.page()==ReceiverMenu.POWER && menu.charge()==start,"field battery");
        action(p,ReceiverMenu.SELECT+20);action(p,ReceiverMenu.TRANSFER);
        check(!menu.clickMenuButton(p,ReceiverMenu.TRANSFER),"no second transfer when full");
        check(cap(rx)>0 && cap(rx)+cap(pack)==start && menu.room()==0,"charge conservation");
        p.closeContainer();inv.setItem(21,pack);q.hand(p,inv.removeItemNoUpdate(20));
    }
    private ReceiverMenu open(ServerPlayer p){
        p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
        check(p.containerMenu instanceof ReceiverMenu,"receiver panel "+p.containerMenu);
        return (ReceiverMenu)p.containerMenu;
    }
    private void action(ServerPlayer p,int key){
        check(p.containerMenu instanceof ReceiverMenu m && m.clickMenuButton(p,key),"receiver key "+key);
    }
    private FieldPing signal(ServerPlayer p,int band,boolean antenna)throws Exception{
        var listen=Class.forName("frostbases.Radio").getDeclaredMethod("listen",ServerPlayer.class,int.class,boolean.class);
        listen.setAccessible(true);
        return (FieldPing)listen.invoke(null,p,band,antenna);
    }
    private void quiet(){
        check(!w.hasChunkAt(MID),"intervening chunk unexpectedly loaded");
    }
    void step()throws Exception{
        var owner=q.owner;var carrier=q.guest;
        switch(q.phase){
            case 1->{
                for(var at:BlockPos.betweenClosed(FAR.offset(-4,-1,-5),FAR.offset(4,-1,2)))
                    w.setBlockAndUpdate(at,Blocks.STONE_BRICKS.defaultBlockState());
                q.position(carrier,SITE.west(7));
                var battery=q.recipe("battery_standard");
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    battery,t->t.putInt("remaining_fe",382000));
                q.position(owner,SITE.south());q.hand(owner,battery);
                var foot=SITE.south().below();
                owner.gameMode.useItemOn(owner,w,battery,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(foot).add(0,.5,0),Direction.UP,foot,false));
                check(w.getBlockEntity(SITE.south()) instanceof PowerNode,"battery");
                part(owner,POST.south(),"cable");part(owner,SENSOR.south(),"cable");
                part(owner,POST,"dispatch");part(owner,SENSOR,"trip");
                w.setBlockAndUpdate(DOOR,Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
                part(carrier,COIL,"moth");
                q.next(18);
            }
            case 2->{
                var src=w.getCapability(Capabilities.EnergyStorage.BLOCK,SITE.south(),Direction.DOWN);
                check(src.receiveEnergy(500,false)==48,"active charging");
                q.position(owner,POST);q.hand(owner,Part.AERIAL.stack());q.use(owner,POST);
                int selected=owner.getInventory().selected;
                check(owner.containerMenu instanceof FittingMenu m && m.clickMenuButton(owner,FittingMenu.INSERT+selected),"mast installed");
                owner.closeContainer();
                check(((PowerNode)w.getBlockEntity(POST)).mast(),"mast state");
                q.next(1);
            }
            case 3->{
                var inv=owner.getInventory();
                inv.setItem(12,new ItemStack(Items.DIAMOND_PICKAXE));q.hand(owner,q.recipe("mark"));
                open(owner);action(owner,ReceiverMenu.SELECT+12);action(owner,ReceiverMenu.FIT);
                check(owner.getMainHandItem().isEmpty(),"tag consumed");
                carrier.getInventory().setItem(12,inv.removeItemNoUpdate(12));
                handset(owner);handset(carrier);
                inv.setItem(13,Part.AERIAL.stack());
                var menu=open(owner);
                action(owner,ReceiverMenu.BAND+1);action(owner,ReceiverMenu.ALERTS);
                check(menu.alert() && !menu.antenna(),"listening without extender");
                owner.closeContainer();
                q.position(owner,FAR);q.position(carrier,DOOR);
                q.next(53);
            }
            case 4->{
                quiet();
                check(signal(owner,2,false).bars()==0,"stock antenna too far for tag");
                check(signal(owner,1,false).bars()>0 && signal(carrier,1,true).bars()==0,"512-block private mast");
                check(signal(carrier,2,true).bars()==0,"no recipient metadata");
                var other=open(carrier);
                action(carrier,ReceiverMenu.BAND+1);action(carrier,ReceiverMenu.QUERY);
                check(other.measured() && other.pages()==0,"no use of another player's transmitter");carrier.closeContainer();
                var m=open(owner);
                int initial=cap(owner.getMainHandItem());
                action(owner,ReceiverMenu.QUERY);
                var idle=m.row(0);
                check(m.pages()==1 && idle.getInt("ready")==1 && idle.getInt("alarm")==0 && idle.contains("seconds") &&
                    initial-cap(owner.getMainHandItem())==m.cost() && !m.clickMenuButton(owner,ReceiverMenu.QUERY) &&
                    !m.clickMenuButton(owner,ReceiverMenu.SELECT+13),"paid private summary, stale click ignored "+idle);
                quiet();
                action(owner,ReceiverMenu.PARTS);action(owner,ReceiverMenu.ANTENNA);
                action(owner,ReceiverMenu.AIR);action(owner,ReceiverMenu.BAND+2);
                check(m.antenna() && m.used(2) && m.range()>=1000,"tag tuned");
                before=cap(owner.getMainHandItem());owner.closeContainer();
                q.use(carrier,DOOR);
                check(w.getBlockState(DOOR).getValue(BlockStateProperties.OPEN),"actual trigger");
                q.next(32);
            }
            case 5->{
                var wave=signal(owner,2,true);
                check(wave.bars()>0 && wave.sector()>=0 && wave.sector()<8,"long-range bearing "+wave);
                check(signal(owner,1,true).text().contains("сигнал"),"real contact reaches mast");
                check(cap(owner.getMainHandItem())<before,"one paid push to hotbar");
                var m=open(owner);action(owner,ReceiverMenu.BAND+1);action(owner,ReceiverMenu.QUERY);
                var event=m.row(0);
                check(event.getInt("alarm")==1 && event.getString("event").contains("дверь"),"source on alert "+event);
                pass("paid status over sparse terrain, actual door and remaining power seen only by owner");
                action(owner,ReceiverMenu.BAND+2);action(owner,ReceiverMenu.LISTEN);
                pass("one private activated post and directional tag at 512, gaps unloaded");
                q.next(55);
            }
            case 6->{
                q.position(carrier,COIL);q.use(carrier,COIL);q.next(16);
            }
            case 7->{
                check(signal(owner,2,true).bars()==0,"active jammer silences bearing");
                carrier.getInventory().setItem(14,carrier.getMainHandItem());q.hand(carrier,Part.CUTTERS.stack());
                q.use(carrier,COIL);q.next(12);
            }
            case 8->{
                check(signal(owner,2,true).bars()>0,"signal resumes without history");
                carrier.getInventory().setItem(15,carrier.getMainHandItem());q.hand(carrier,carrier.getInventory().removeItemNoUpdate(14));
                var m=open(carrier);action(carrier,ReceiverMenu.BAG);action(carrier,ReceiverMenu.SCAN);
                check(m.found(12),"contraband scan");
                action(carrier,ReceiverMenu.REMOVE);carrier.closeContainer();q.next(15);
            }
            case 9->{
                check(!carrier.getInventory().getItem(12).has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"only signal moved");
                check(signal(owner,2,true).bars()>0,"decoy indistinguishable");
                int clip=-1;
                for(int i=0;i<36;i++)if(carrier.getInventory().getItem(i).is(q.recipe("mark").getItem())){clip=i;break;}
                check(clip>=0,"one housing");
                var loose=carrier.drop(carrier.getInventory().removeItemNoUpdate(clip),false);
                check(loose!=null,"real dropped lure");
                loose.setNeverPickUp();q.next(19);
            }
            case 10->{
                quiet();
                check(signal(owner,2,true).bars()>0 && signal(carrier,2,true).bars()==0,"live dropped decoy");
                var m=open(owner);
                check(!m.clickMenuButton(owner,ReceiverMenu.CONFIRM),"no blind release");
                action(owner,ReceiverMenu.RELEASE);action(owner,ReceiverMenu.CONFIRM);
                check(!m.used(2) && signal(owner,2,true).bars()==0,"frequency freed in server ledger");
                pass("jam, restore, inspection, drop and release across two live sessions");
                q.finish();
            }
        }
    }
}
