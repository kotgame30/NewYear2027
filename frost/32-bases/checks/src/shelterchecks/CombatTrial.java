package shelterchecks;

import frostbases.*;
import java.util.function.IntConsumer;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import frostbases.api.ShelterEvents;
import static shelterchecks.PowerTrial.check;
import static shelterchecks.PowerTrial.pass;

/** Private, disposable courtyard only. No private combat methods. The guns,
 * feeds, board dials, role, armour and hurt calls use the live game paths. */
final class CombatTrial {
    private static final BlockPos HUB=new BlockPos(145,72,19);
    private final PowerTrial t;
    private float healthy,before,damage;
    private int starts,done,aborts,hits;
    private long lastHit=-1;
    private boolean observed;
    private CombatTrial(PowerTrial t){this.t=t;}
    // Measure real changes at the two damage callbacks. The courtyard can
    // naturally regenerate a heart between the two scheduled checks.
    @SubscribeEvent public void before(LivingDamageEvent.Pre e){
        if(e.getEntity()==t.p && e.getSource().getMsgId().equals("frostbases.turret"))before=t.p.getHealth();
    }
    @SubscribeEvent public void after(LivingDamageEvent.Post e){
        if(e.getEntity()!=t.p || !e.getSource().getMsgId().equals("frostbases.turret"))return;
        float delta=before-t.p.getHealth();
        if(delta>0){
            long now=t.w.getGameTime();
            if(lastHit>=0)check(now-lastHit>=10,"ordinary hurt window, ticks between hits "+(now-lastHit));
            hits++;damage+=delta;lastHit=now;
        }
        System.out.println("FROSTBASES HEALTH "+before+" -> "+t.p.getHealth()+" cumulative "+damage);
    }
    private static boolean tested(ShelterEvents.Hazard cause){
        return cause==ShelterEvents.Hazard.LANCER || cause==ShelterEvents.Hazard.RATCHET || cause==ShelterEvents.Hazard.GUST;
    }
    @SubscribeEvent public void defence(ShelterEvents.Defence e){
        if(!e.target.equals(t.p.getUUID()) || !tested(e.cause))return;
        if(e.applied)done++;else starts++;
    }
    @SubscribeEvent public void abort(ShelterEvents.DefenceAborted e){
        if(e.target.equals(t.p.getUUID()) && tested(e.cause))aborts++;
    }
    static void schedule(PowerTrial t,String mode){
        var test=new CombatTrial(t);
        NeoForge.EVENT_BUS.register(test);
        t.run(test::floor);
        switch(mode){
            case "combat" -> test.lancer();
            case "combatguard" -> test.ratchet();
            case "combatmore" -> test.squall();
            default -> throw new IllegalArgumentException(mode);
        }
        t.run(()->{
            NeoForge.EVENT_BUS.unregister(test);
            check(test.starts>0 && test.starts==test.done+test.aborts,
                "one settlement per cycle "+test.starts+" / "+test.done+" / "+test.aborts);
            pass("defence API, starts "+test.starts+", applied "+test.done+", aborts "+test.aborts);
        });
    }
    private void floor(){
        t.select(0);
        healthy=t.p.getHealth();
        check(healthy>=16 && t.p.getArmorValue()==0,"healthy unarmoured survival holder");
        for(int x=-5;x<=5;x++)for(int z=-12;z<=3;z++){
            var p=HUB.offset(x,-1,z);
            check(t.w.hasChunkAt(p) && t.w.getBlockState(p).isAir() && t.w.getBlockState(p.above()).isAir(),"empty rig "+p);
            t.w.setBlockAndUpdate(p,Blocks.POLISHED_TUFF.defaultBlockState());
        }
        behind(HUB);
        t.delay=14;
    }
    private ItemStack item(String id){
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:"+id)));
        check(!stack.isEmpty(),"registered "+id);return stack;
    }
    private void put(BlockPos pos,String name){
        var stack=item(name);
        var block=((BlockItem)stack.getItem()).getBlock();
        var state=block.defaultBlockState();
        if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        if(name.equals("cell"))CustomData.update(DataComponents.CUSTOM_DATA,stack,n->n.putInt("remaining_fe",64000));
        check(t.w.setBlockAndUpdate(pos,state),"mount "+name);
        block.setPlacedBy(t.w,pos,state,t.p,stack);
        check(t.node(pos).type().id().equals(name),"node "+name);
    }
    private void mount(String kind){
        var supply=HUB.below().west(3);
        t.w.removeBlock(supply,false);
        var battery=item("battery");
        CustomData.update(DataComponents.CUSTOM_DATA,battery,n->n.putInt("remaining_fe",150000));
        t.view(supply.getX()+.5,72,supply.getZ()+2.45,supply.getX()+.5,71.5,supply.getZ()+.5);
        var floor=supply.below();
        check(t.w.getBlockState(floor).isAir(),"floor of power cabinet");
        t.w.setBlockAndUpdate(floor,Blocks.POLISHED_TUFF.defaultBlockState());
        t.hand(battery);
        var result=t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
        check(result.consumesAction() && t.node(supply).charge()>0,"real charged battery");
        for(int i=-2;i<=2;i++)put(HUB.below().offset(i,0,0),"cable");
        put(HUB,kind);
        behind(HUB);t.delay=14;
    }
    private void behind(BlockPos at){
        t.view(at.getX()+.68,72,at.getZ()+2.77,at.getX()+.68,72.34,at.getZ()+.875);
    }
    private void lane(double range){
        t.view(145.5,72,19.5-range,145.5,72.64,19.5);
    }
    private void click(BlockPos at,ItemStack held){
        t.hand(held);
        Vec3 dest=at.getCenter().add(.18,-.16,.36);
        var hit=t.w.clip(new ClipContext(t.p.getEyePosition(),dest,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,t.p));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(at),"actual rear ray "+hit.getLocation());
        var result=t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction(),"use "+at+" with "+held);
        t.delay=9;
    }
    private void button(BlockPos at,int button){
        behind(at);
        click(at,Part.SPANNER.stack());
        check(t.p.containerMenu instanceof StationMenu,"cabinet opens "+at);
        check(t.p.containerMenu.clickMenuButton(t.p,button),"button "+button+" "+at+" "+post(at));
        t.p.closeContainer();
    }
    private void button(int id){t.run(()->button(HUB,id));}
    private void mode(int id){button(SettingDial.FUNCTION+id);button(StationMenu.SWITCH);}
    private CompoundTag post(BlockPos at){
        return t.node(at).saveWithoutMetadata(t.w.registryAccess()).getCompound("post");
    }
    private int stock(BlockPos at){return t.node(at).dial()>>4&7;}
    private int phase(){return t.node(HUB).dial()>>7&7;}
    private int scar(){return t.node(HUB).dial()>>27&7;}
    private void feed(BlockPos at,int amount){
        behind(at);
        check((t.node(at).dial()&1)==0 && stock(at)==0,"unarmed fresh magazine");
        click(at,Part.ROUND.stack().copyWithCount(amount+2));
        check(t.p.getMainHandItem().getCount()==2 && post(at).getInt("stock")==amount,"paid rear feed, two left "+post(at));
        pass("rear feed "+amount+", two retained");
        t.delay=22;
    }
    private void monitor(int count,IntConsumer action){
        for(int k=0;k<count;k++){
            final int tick=k;
            t.run(()->{t.delay=0;action.accept(tick);});
        }
    }
    private void retreat(){
        behind(HUB);t.delay=94;
    }

    private void lancer(){
        t.run(()->mount("lancer"));
        t.run(()->{
            lane(2.4);
            click(HUB,Part.ROUND.stack().copyWithCount(6));
            check(t.p.getMainHandItem().getCount()==6 && post(HUB).getInt("stock")==0,"front refuses feed");
        });
        t.run(()->feed(HUB,4));
        button(StationMenu.SWITCH);
        t.run(()->{button(HUB,StationMenu.PUFF);t.delay=58;});
        t.run(()->{
            check(stock(HUB)==4 && scar()==0,"free practice");
            pass("dry run keeps four charges and no combat trace");
            button(HUB,SettingDial.FUNCTION+2);
        });
        button(StationMenu.SWITCH);
        t.run(()->{
            lane(8);t.hand(ItemStack.EMPTY);
            t.w.setBlockAndUpdate(HUB.north(11),Blocks.STONE_BRICKS.defaultBlockState());
            t.delay=54;
        });
        t.run(()->{
            check(stock(HUB)==4 && phase()==0 && t.p.getHealth()==healthy,"own passage");
            t.badge(true);t.delay=0;
        });
        int[] warned=new int[8];
        monitor(36,k->{
            warned[phase()]++;
            // The allocator runs just before the device advances. The
            // first FIXED tick still carries the SEEK receipt, by design.
            if(!observed && phase()==2 && t.node(HUB).localRate()==19){
                observed=true;
                pass("19 FE paid during the fixed interval, before launch");
                t.view(147.3,72,11.5,145.5,72.63,19.5);
            }
        });
        t.run(()->{
            check(warned[1]>=11 && warned[2]==5 && warned[3]>0,
                "visible lead, fixed warning and flight "+java.util.Arrays.toString(warned));
            check(observed && stock(HUB)==3 && t.p.getHealth()==healthy && scar()==1,"dodge to wall "+post(HUB));
            pass("fixed direction, one paid miss, masonry trace");
            retreat();observed=false;
        });
        t.run(()->{lane(8);t.delay=0;});
        monitor(53,k->{
            if(!observed && phase()==3){
                observed=true;
                t.w.setBlockAndUpdate(HUB.north(4),Blocks.GLASS.defaultBlockState());
            }
        });
        t.run(()->{
            check(observed && t.p.getHealth()==healthy && stock(HUB)==2 && scar()==1,"glass intercepted a live shot "+post(HUB));
            pass("glass closed during flight");
            t.w.removeBlock(HUB.north(4),false);
            retreat();
        });
        t.run(()->{lane(8);t.delay=30;});
        t.run(()->{
            check(stock(HUB)==1 && hits==1 && damage==11,"one real hit on survival player "+damage+" "+post(HUB));
            pass("single impact 11, no previous invulnerability reset");
            t.badge(false);
            behind(HUB);
            t.delay=4;
        });
        t.run(()->{
            var node=t.node(HUB);
            var state=t.w.getBlockState(HUB);
            var data=node.saveWithoutMetadata(t.w.registryAccess());
            long until=post(HUB).getLong("return");
            var list=Block.getDrops(state,t.w,HUB,node,t.p,Part.SPANNER.stack());
            check(list.size()==1,"only one dropped kit");
            var packed=list.getFirst().get(DataComponents.CUSTOM_DATA).copyTag().getCompound("supply");
            check(packed.getInt("stock")==1 && until>0 && packed.getLong("return")==until,
                "dismantle preserves the remaining charge and active cooldown");
            t.w.removeBlock(HUB,false);
            t.w.setBlockAndUpdate(HUB,state);
            t.node(HUB).loadWithComponents(data,t.w.registryAccess());
            check(post(HUB).getInt("stock")==1 && post(HUB).getLong("return")==until,"reload retains charge and cooldown");
            t.delay=10;
        });
        t.run(()->{
            check(phase()==0 && stock(HUB)==1,"no replay from saved state");
            pass("owner salvage, single remaining charge, no flight replay");
        });
    }
    private void ratchet(){
        t.run(()->mount("ratchet"));
        t.run(()->feed(HUB,3));
        mode(3);
        t.run(()->{t.hand(ItemStack.EMPTY);lane(5);t.badge(true);t.delay=39;});
        t.run(()->{
            check(t.p.getHealth()==healthy && stock(HUB)==3 && phase()==0,"strict refuses plain movement");
            t.badge(false);behind(HUB);t.delay=13;
        });
        mode(2);
        t.run(()->{
            lane(5);t.badge(true);
            t.hand(new ItemStack(Items.SHIELD));
            PowerTrial.pointer=true;
            PowerTrial.useHeld=true;
            t.delay=38;
        });
        t.run(()->{
            check(stock(HUB)==2 && t.p.isBlocking() && t.p.getHealth()==healthy && scar()==2,
                "shield holds against pair, hp "+t.p.getHealth()+" blocking "+t.p.isBlocking()+" "+post(HUB));
            pass("front shield success against both shots, one charge");
            PowerTrial.useHeld=false;
            // Return starts on the first launch. Let the next pair finish
            // before testing the 80-tick lockout, leaving time to re-arm.
            t.p.stopUsingItem();t.hand(ItemStack.EMPTY);t.delay=43;
        });
        t.run(()->{
            PowerTrial.pointer=false;
            check(stock(HUB)==1 && hits==2 && damage==12 && (t.node(HUB).dial()&(1<<26))!=0,
                "two real vanilla hurts and heat, hp "+t.p.getHealth()+" loss "+damage+" "+post(HUB));
            pass("second pair, real damage 6 + 6 through normal hurt window, cooling");
            t.badge(false);behind(HUB);t.delay=4;
        });
        button(StationMenu.SWITCH);
        t.run(()->{
            check((t.node(HUB).dial()&(1<<26))!=0,"disarm cannot clear heat");
            button(HUB,StationMenu.SWITCH);
        });
        t.run(()->{
            t.hand(ItemStack.EMPTY);lane(5);t.badge(true);t.delay=12;
        });
        t.run(()->{
            check(stock(HUB)==1 && damage==12 && (t.node(HUB).dial()&(1<<26))!=0,"cooling across rearm");
            behind(HUB);t.delay=90;
            t.p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            t.p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            t.p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            t.p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
        });
        t.run(()->{
            check(t.p.getArmorValue()==15,"ordinary iron armour, no enchantments");
            lane(5);t.delay=0;
        });
        monitor(46,k->{
            if(!observed && hits==3){
                observed=true;
                t.w.setBlockAndUpdate(HUB.north(3),Blocks.STONE_BRICKS.defaultBlockState());
            }
        });
        t.run(()->{
            float iron=damage-12;
            check(observed && stock(HUB)==0 && hits==3 && Math.abs(iron-3.12f)<.02f && (t.node(HUB).dial()&(1<<30))!=0,
                "second half cancelled, hp "+t.p.getHealth()+" "+post(HUB));
            pass("iron reduces the first hit from 6 to "+iron+", wall cuts the pair, dry feed flag, no refund");
            t.badge(false);behind(HUB);
        });
    }

    private void squall(){
        // A cell can track the target (7 FE/t), but cannot meet the
        // stock 19 FE/t peak. Keep all charges through a full retry period.
        var shortLine=HUB.east(4);
        t.run(()->{
            put(shortLine.below(),"cable");put(shortLine.below().east(),"cell");
            put(shortLine,"lancer");
            t.delay=10;
        });
        t.run(()->feed(shortLine,4));
        t.run(()->button(shortLine,StationMenu.SWITCH));
        t.run(()->{button(shortLine,StationMenu.PUFF);t.delay=41;});
        t.run(()->{
            check((t.node(shortLine).dial()&8)!=0 && stock(shortLine)==4,"peak failure indicated, no debit");
            t.delay=114;
        });
        t.run(()->{
            check((t.node(shortLine).dial()&15)==9 && stock(shortLine)==4 && t.node(shortLine).localRate()==0,
                "finite retry, latched request "+t.node(shortLine).dial());
            pass("standby and tracking fit, launch rejected, peak demand waits without repeated cycles");
            button(shortLine,StationMenu.SWITCH);
        });
        t.run(()->mount("dummy"));
        button(StationMenu.SWITCH);
        t.run(()->{
            t.w.setBlockAndUpdate(HUB.east(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            t.delay=6;
        });
        t.run(()->{
            check(phase()==6 && stock(HUB)==0 && ((t.node(HUB).dial()>>>11)&255)>128 &&
                (t.node(HUB).dial()&(1<<26))==0,"ordinary dummy spring motion "+t.node(HUB).dial());
            t.delay=26;
        });
        t.run(()->{
            check(phase()==0 && scar()==0,"dummy returns once under constant signal");
            t.w.removeBlock(HUB.east(),false);t.delay=29;
        });
        t.run(()->{button(HUB,StationMenu.PUFF);t.delay=6;});
        t.run(()->{
            check(phase()==6 && (t.node(HUB).dial()&(1<<26))!=0,"manual dummy opens the flag");
            t.delay=27;
        });
        t.run(()->{
            check(phase()==0 && (t.node(HUB).dial()&(1<<26))==0 && scar()==0,"flag returned, no target memory");
            t.w.removeBlock(HUB,false);put(HUB,"squall");t.delay=12;
            pass("dummy one real powered motion, flag on manual test only");
        });
        mode(4);
        t.run(()->{
            button(HUB,StationMenu.PUFF);lane(3);t.hand(ItemStack.EMPTY);
            t.delay=44;
        });
        t.run(()->{
            check(Math.abs(t.p.getZ()-16.5)<.05 && t.p.getHealth()==healthy && (t.node(HUB).dial()&(1<<26))!=0,"maintenance puff never shoves");
            pass("maintenance clears on demand without displacement");
            retreat();t.delay=136;
        });
        mode(2);
        t.run(()->{
            lane(3);t.hand(ItemStack.EMPTY);t.badge(true);t.delay=46;
        });
        t.run(()->{
            double d=16.5-t.p.getZ();
            check(d>.4 && d<1.2 && t.p.getHealth()==healthy && Math.abs(t.p.getY()-72)<.06,
                "real bounded shove "+t.p.position()+" "+post(HUB));
            pass("flat-floor gust moved "+d+" with no vertical lift or damage");
            retreat();t.delay=149;
        });
        t.run(()->{
            t.w.removeBlock(HUB.north(4).below(),false);lane(3);t.delay=45;
        });
        t.run(()->{
            check(Math.abs(t.p.getZ()-16.5)<.05 && t.p.getHealth()==healthy,"drop interrupts gust "+t.p.position());
            pass("no push over a ledge");
            t.badge(false);behind(HUB);
            t.w.setBlockAndUpdate(HUB.north(4).below(),Blocks.POLISHED_TUFF.defaultBlockState());
            t.w.removeBlock(HUB,false);
            put(HUB,"lancer");put(HUB.east(2),"lancer");t.delay=14;
        });
        t.run(()->feed(HUB,4));
        t.run(()->feed(HUB.east(2),4));
        mode(2);
        t.run(()->button(HUB.east(2),SettingDial.FUNCTION+2));
        t.run(()->button(HUB.east(2),StationMenu.SWITCH));
        t.run(()->{
            lane(8);t.hand(ItemStack.EMPTY);
            t.badge(true);t.delay=51;
        });
        t.run(()->{
            check(stock(HUB)+stock(HUB.east(2))==7 && hits==1 && damage==11,
                "one cycle across two heads "+post(HUB)+" other "+post(HUB.east(2)));
            pass("two live posts share one victim window");
            t.badge(false);behind(HUB);
        });
    }
}
