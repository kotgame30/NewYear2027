package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** First shelter on a fresh lot. Empty inventory, survival crafting slots, real
 * click rays. Never present in the shipped jar or on a public server. */
final class GuideTrial {
    final PowerTrial t;
    final ReleaseTrial r;
    GuideTrial(PowerTrial t){this.t=t;r=new ReleaseTrial(t);}
    static void schedule(PowerTrial t,String mode){
        var m=new GuideTrial(t);
        if(mode.equals("guidebare"))m.start();else m.atYard();
    }
    void book(String ...names){
        for(String name:names)t.run(()->{shot="book-"+name;t.delay=1;});
    }
    void atYard(){
        t.run(()->{t.select(0);t.delay=28;});
        book("index","longread","lastline","closing","contents","shop","end","press","electric","remember","clutch","demo","demo-back",
            "shaft","native","native-back","energy","axle","brushes");
        t.run(()->{t.select(8);t.delay=5;});
        t.run(()->{
            t.p.gameMode.useItem(t.p,t.w,t.p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND);
            shot="guide";
        });
        t.run(()->{t.select(0);t.delay=3;});
    }
    final BlockPos entry=new BlockPos(168,76,45);
    final BlockPos contact=entry.above(2).south(),bell=contact.east(3),table=entry.south(2).west(2);
    void setup(){
        var w=t.w;
        for(int x=-4;x<8;x++)for(int z=-3;z<8;z++){
            w.setBlockAndUpdate(entry.offset(x,-1,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
            for(int y=0;y<5;y++){
                boolean beam=x==-2||x==5;
                var m=z==-1 && y==2?Blocks.STRIPPED_SPRUCE_LOG:z==0 && beam?Blocks.STRIPPED_DARK_OAK_LOG:
                    z==0 && (y<2 && x!=0 || y==2 && (x<0 || x>3) || y==3)?Blocks.SPRUCE_PLANKS:
                    z==0 && y==4?Blocks.DARK_OAK_SLAB:Blocks.AIR;
                w.setBlockAndUpdate(entry.offset(x,y,z),m.defaultBlockState());
            }
        }
        w.setBlockAndUpdate(table,Blocks.CRAFTING_TABLE.defaultBlockState());
        for(int i:new int[]{-2,5})w.setBlockAndUpdate(entry.offset(i,0,1),Blocks.LANTERN.defaultBlockState());
        w.setBlockAndUpdate(entry.east(4).south(),Blocks.BARREL.defaultBlockState());
        t.view(169.4,76,49.5,169,77,45.4);
    }
    void pick(String id){
        var a=t.p.getInventory();
        if(id.isEmpty()){
            for(int j=0;j<a.items.size();j++)if(a.getItem(j).isEmpty()){swap(j);return;}
        }else{
            var expected=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id.contains(":")?id:"frostbases:"+id));
            for(int j=0;j<a.items.size();j++)if(a.getItem(j).is(expected)){swap(j);return;}
        }
        throw new AssertionError("no slot for "+id);
    }
    void swap(int j){
        var a=t.p.getInventory();
        if(j<9)t.select(j);
        else{var old=a.getItem(0);a.setItem(0,a.getItem(j));a.setItem(j,old);t.select(0);}
        t.p.inventoryMenu.broadcastChanges();
    }
    void press(BlockPos pos,Vec3 relative){r.tap(r.pick(pos,relative));}
    void mount(String id,BlockPos pos){
        var x=pos.getX()+.5;
        t.view(x,76,49,x,78.5,pos.getZ());pick(id);
        var hit=r.pick(pos.north(),Vec3.ZERO);
        check(hit.getDirection()==Direction.SOUTH,"south face "+hit);
        var held=t.p.getMainHandItem().getCount();
        r.tap(hit);
        check(t.node(pos).type().id().equals(id) && t.p.getMainHandItem().getCount()==held-1,"mount "+id);
    }
    void probe(){
        t.view(168.5,76,49.2,168.5,78.5,46.2);pick("");
        var target=r.pick(contact,new Vec3(0,0,-.32));
        check(ControlFace.pick(t.node(contact),t.p.getEyePosition(),target)==null,"housing centre acts as switch "+target.getLocation());
        r.tap(target);
        check(t.p.containerMenu instanceof StationMenu && ((StationMenu)t.p.containerMenu).type==PowerType.TRIP,"open contact");
        check(t.p.containerMenu.clickMenuButton(t.p,StationMenu.TEST),"continuity button");
        t.delay=14;
    }
    void start(){
        t.run(()->{
            t.p.closeContainer();t.p.setGameMode(GameType.SURVIVAL);
            t.p.getInventory().clearContent();
            t.p.inventoryMenu.broadcastChanges();
            t.p.removeTag("frostbases_playground");t.p.removeTag("frostbases_flip");
            t.view(168.5,76,49,168.5,77,45.5);
            t.p.setNoGravity(true);t.delay=6;
        });
        t.run(()->{
            setup();t.p.setNoGravity(false);t.delay=27;
            check(!Boolean.getBoolean("frostbases.yard") && t.p.getInventory().isEmpty(),"empty unassisted survival");
        });
        book("index","longread","lastline","closing","contents","find","first","mount","inside","back","recipe","return");
        t.run(()->{
            StarterCraftQa.run(t.p,table);
            t.p.getInventory().add(new ItemStack(Items.SPRUCE_DOOR));
            t.view(168.5,76,48.4,168.5,76,45.5);pick("minecraft:spruce_door");
            press(entry.below(),new Vec3(0,.35,0));
            check(t.w.getBlockState(entry.above()).is(Blocks.SPRUCE_DOOR),"two high wooden door");
            t.delay=10;
        });
        for(int i=0;i<4;i++){final int j=i;t.run(()->mount("cable",entry.above(2).east(j)));}
        t.run(()->mount("trip",contact));
        t.run(()->mount("bell",bell));
        t.run(()->{
            pick("");t.view(171.5,76,48.9,171.5,78.62,46.44);
            press(bell,new Vec3(0,.11,-.11));
            check(t.p.containerMenu==t.p.inventoryMenu,"cup strike opened a menu");
            t.delay=6;
        });
        t.run(()->{
            check(t.node(bell).moving() && (t.node(bell).dial()&1)!=0,"manual strike "+t.node(bell).dial());
            t.delay=38;
        });
        t.run(()->{
            var obstacle=contact.below();
            // The test builder puts a solid plank directly under the finger.
            t.w.setBlockAndUpdate(obstacle,Blocks.OAK_PLANKS.defaultBlockState());
            t.delay=11;
        });
        t.run(this::probe);
        t.run(()->{
            var status=reading.getString("status");
            check(status.contains("Язычок"),"obstructed contact "+status);
            check(!t.node(bell).moving() && !t.w.hasNeighborSignal(contact),"no false signal");
            pass("obstructed probe: "+status);shot="ui-door-gap";
        });
        book("at-trip","symptom");
        t.run(()->{
            t.p.closeContainer();t.w.destroyBlock(contact.below(),true,t.p);
            t.delay=36;
        });
        t.run(this::probe);
        t.run(()->{
            String status=reading.getString("status");
            check(status.contains("Цепь исправна") && status.contains("1 из 1"),"ring "+status);
            check(!t.w.hasNeighborSignal(contact) && !t.node(bell).moving(),"test is not a real alarm");
            pass("no-power probe after removing obstacle: "+status);
            shot="ui-door-confirmed";
        });
        t.run(()->{
            t.view(169.5,76,49.8,169.7,77.8,46.12);
            pick("");t.delay=10;shot="guide-live";
        });
        t.run(()->{
            press(entry,new Vec3(0,0,-.45));
            check(t.w.getBlockState(entry).getValue(BlockStateProperties.OPEN),"owner opened door");
            t.delay=9;
        });
        t.run(()->{
            check(!t.node(bell).moving(),"owner's opening stays silent");
            t.view(171.5,76,49.05,171.5,78.46,46.5);
            t.p.getInventory().add(Part.ESCAPEMENT.stack());pick("escapement");
            press(bell,new Vec3(.20,-.18,-.16));
            check(t.p.getMainHandItem().isEmpty(),"installed cam on bell");
            t.delay=12;
        });
        t.run(()->{
            press(bell,new Vec3(-.292,-.283,.04));
            t.delay=5;
        });
        t.run(()->{
            check((t.node(bell).dial() & (3<<22))==(3<<22),"pull ring");
            pass("owner silence, real cam, ring drops");shot="bell-cam";
        });
    }
}
