package fw.theatre;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Destructive attempts run against QA fixtures only. Uses actual player game mode hooks. */
final class Bounds {
    private static RoomActor chase;
    private static Vec3 far;
    private static float hp;
    private static void test(boolean ok,String name){if(!ok)throw new IllegalStateException(name);log("verified "+name);}
    private static void go(BlockPos b){p.stopUsingItem();p.teleportTo(b.getX()+.5,b.getY(),b.getZ()+.5);stop();p.fallDistance=0;}
    private static boolean maySpawn(EntityType<?> mob,MobSpawnType why,BlockPos pos){
        var e=new net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck(
            mob,w,why,pos,net.minecraft.util.RandomSource.create(42),true);
        SnowWild.check(e);return e.getPlacementCheckResult();
    }
    private static void perimeter(){
        var walk=at(42,31,16);
        test(w.getBlockState(walk).isAir()&&w.getBlockState(walk.below()).is(Blocks.STRIPPED_DARK_OAK_WOOD),"new balcony air");
        test(!maySpawn(EntityType.ZOMBIE,MobSpawnType.NATURAL,walk),"ambient monster blocked on new balcony");
        test(maySpawn(EntityType.ZOMBIE,MobSpawnType.SPAWNER,walk)&&maySpawn(EntityType.FOX,MobSpawnType.NATURAL,walk),
              "mob sources and friendly fauna unaffected");
        test(maySpawn(EntityType.ZOMBIE,MobSpawnType.NATURAL,new BlockPos(-349,25,-3271)),"natural cave unaffected");
        test(!SnowPlay.inside(new BlockPos(-349,25,-3271))&&!SnowPlay.inside(new BlockPos(1662,68,-1597)),"outside untouched");
        var tile=at(0,67,0);
        var original=w.getBlockState(tile);
        test(!p.gameMode.destroyBlock(tile)&&w.getBlockState(tile)==original,"floor protected");
        face(tile.getCenter());
        var h=new BlockHitResult(tile.getCenter().add(0,.5,0),Direction.UP,tile,false);
        var hand=InteractionHand.MAIN_HAND;
        var sword=p.getMainHandItem();
        for(Item item:List.of(Items.LAVA_BUCKET,Items.WATER_BUCKET,Items.COBBLESTONE,Items.FLINT_AND_STEEL)){
            p.setItemInHand(hand,new ItemStack(item));
            var face=NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,hand,tile,h));
            test(face.isCanceled(),item.toString()+" on face");
            if(item instanceof BucketItem){
                var use=NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p,hand));
                test(use.isCanceled(),item.toString()+" as item");
            }
        }
        p.setItemInHand(hand,sword);
        var p2=Theatre.ORIGIN;
        var pearl=new EntityTeleportEvent.EnderPearl(p,p2.x,p2.y,p2.z,null,5,h);
        test(NeoForge.EVENT_BUS.post(pearl).isCanceled(),"pearl blocked");
        test(NeoForge.EVENT_BUS.post(new EntityTeleportEvent.ChorusFruit(p,p2.x,p2.y,p2.z)).isCanceled(),"chorus blocked");
        test(!NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p,InteractionHand.OFF_HAND)).isCanceled(),"shield available");
        go(Theatre.SITE);
    }
    static void step(){
        if(t==45){go(at(0,68,0));perimeter();return;}
        if(t==47){
            test(p.getY()>46&&Theatre.fight==null,"cannot enter finale with locked gates");
            go(at(15,47,51));return;
        }
        if(t<55)return;
        if(t<180&&chase==null){
            Vec3 door=Vec3.atBottomCenterOf(at(25,47,51));
            var moved=w.getEntitiesOfClass(RoomActor.class,new AABB(at(15,47,51)).inflate(15,4,15),a->
                a.isAlive()&&a.slot!=null&&a.slot.room.id.equals("check")&&a.pursuing()&&p.canInteractWithEntity(a,0)&&
                !a.slot.room.box.contains(a.position())&&a.eligible(p)&&p.hasLineOfSight(a));
            if(!moved.isEmpty()){
                chase=moved.getFirst();
                log("pursuit outside door actor="+chase.position()+" target="+p.position());
                if(p.canInteractWithEntity(chase,0))strike(chase);
                hp=chase.getHealth();
                far=chase.position();
                go(at(0,68,0));
                return;
            }
            if(approach(door,.35,false))stop();
            return;
        }
        if(t==180)test(chase!=null,"chase across door");
        if(t==254){
            log("return diagnostics "+chase.position()+" alive="+chase.isAlive()+" removed="+chase.isRemoved()+" target="+chase.pursuing()+" hp="+chase.getHealth()+" home="+chase.slot.mark+" wake="+chase.slot.room.running);
            test(chase.isAlive()&&!chase.pursuing()&&chase.slot.room.box.contains(chase.position())&&chase.position().distanceToSqr(far)>.02,"return to mark");
            test(hp<chase.getMaxHealth()&&chase.getHealth()==hp,"no free healing");
            go(at(15,47,51));
        }
        if(t==267){
            test(chase.pursuing(),"reacquire on return");
            p.hurt(w.damageSources().fellOutOfWorld(),9999);
        }
        if(t==269){
            test(!p.isAlive()&&!chase.pursuing(),"release on death");
            w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            try{p=spawn(0,at(0,68,0));}catch(Exception e){throw new RuntimeException(e);}
        }
        if(t==305){
            test(p.isAlive()&&!SnowPlay.done("jump")&&!SnowPlay.done("victory"),"re-enter after death");
            exit(true,"perimeter");
        }
    }
}
