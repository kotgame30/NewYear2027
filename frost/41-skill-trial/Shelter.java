package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.util.HitboxHelper;
import com.tacz.guns.entity.EntityKineticBullet;
import java.nio.file.*;
import net.minecraft.nbt.*;

final class Shelter implements Trial.Extra {
    static final List<String> IDS=List.of("glock_17","sks_tactical","m870");
    static final boolean FORT=name.startsWith("fort-");
    static final List<String> MODES=FORT?List.of("armour_glass","composite","blast_panel","concrete","retired"):List.of("glass","tinted","pane","ice","gate","solid","team","enemy","swap","retired");
    String mode,gun,outcome;
    int index=0,frame,shots,bullets,impacts;
    ItemStack held;
    Trial t;
    IGunOperator op;
    PlayerTeam team;
    Block wall;
    void blast(GunFireEvent e){if(e.getShooter()==t.a)shots++;}
    void bullet(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(e.getEntity() instanceof EntityKineticBullet b&&b.getOwner()==t.a)bullets++;
    }
    void impact(com.tacz.guns.api.event.server.AmmoHitBlockEvent e){if(e.getAmmo().getOwner()==t.a)impacts++;}
    void setup()throws Exception{
        mode=MODES.get(index%MODES.size());gun=IDS.get(index/MODES.size());
        shots=bullets=impacts=0;outcome="-";
        t.clearDeck();t.a.ready();t.c.ready();t.a.getInventory().clearContent();t.c.getInventory().clearContent();
        var board=t.w.getScoreboard();
        if(mode.equals("team")){
            team=board.addPlayerTeam("qa_shelter");
            team.setAllowFriendlyFire(false);
            for(var p:List.of(t.a,t.c))board.addPlayerToTeam(p.getScoreboardName(),team);
        }
        wall=switch(mode){
            case "glass"->Blocks.GLASS;
            case "pane"->Blocks.GLASS_PANE;
            case "tinted"->Blocks.BLUE_STAINED_GLASS;
            case "solid"->Blocks.DEEPSLATE;
            case "armour_glass","composite","blast_panel","concrete"->net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:"+mode));
            case "ice"->Blocks.PACKED_ICE;
            case "gate"->Blocks.BARRIER;
            default->Blocks.AIR;
        };
        for(int x=-1;x<=1;x++)for(int y=0;y<3;y++)t.w.setBlock(Trial.SITE.offset(x,y,2),wall.defaultBlockState(),3);
        held=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+gun)).setAmmoCount(2)
            .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
        if(mode.equals("retired")){
            // A legacy stack is not the same as a failed builder call. Keep its saved payload.
            var bad=List.of("taurus_943","ak47","rpg7").get(index/MODES.size());
            var path=Path.of("Frost1211","qa-synthetic-"+bad+".nbt");
            if(!Files.exists(path)){
                ((IGun)held.getItem()).setGunId(held,ResourceLocation.parse("tacz:"+bad));
                var tag=new CompoundTag();tag.put("item",held.save(t.w.registryAccess()));
                NbtIo.writeCompressed(tag,path);
            }
            var disk=NbtIo.readCompressed(path,NbtAccounter.unlimitedHeap());
            held=ItemStack.parseOptional(t.w.registryAccess(),disk.getCompound("item"));
            row("legacyStack","expect",bad,"empty",held.isEmpty(),"gun",held.getItem() instanceof IGun g?g.getGunId(held).toString():"none");
        }
        t.a.setItemInHand(InteractionHand.MAIN_HAND,held);
        op=IGunOperator.fromLivingEntity(t.a);op.initialData();op.draw(t.a::getMainHandItem);
    }
    void hold(){
        var pos=Trial.SITE.getBottomCenter();
        t.a.setPos(pos);t.c.setPos(pos.add(0,0,4));t.b.setPos(pos.add(-4,0,0));
        t.a.setDeltaMovement(Vec3.ZERO);t.c.setDeltaMovement(Vec3.ZERO);
        t.a.setXRot(8);t.a.setYRot(0);t.c.setYRot(180);
        t.a.setOnGround(true);t.c.setOnGround(true);
    }
    public boolean run(Trial trial,int tick)throws Exception{
        if(tick==0){
            t=trial;t.clear(t.a);t.clear(t.c);
            var bus=NeoForge.EVENT_BUS;bus.addListener(this::blast);bus.addListener(this::bullet);bus.addListener(this::impact);
        }
        if(tick<40)return false;
        frame=(tick-40)%34;
        if(frame==0)setup();
        hold();t.a.doTick();t.c.doTick();hold();HitboxHelper.onPlayerTick(t.c);
        if(frame==10)op.aim(true);
        if(frame==23&&mode.equals("swap")){
            t.setSword(t.a,Items.IRON_SWORD);op.draw(t.a::getMainHandItem);
        }
        if(FORT&&frame==11&&mode.equals("retired")){
            t.a.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            t.b.setItemInHand(InteractionHand.MAIN_HAND,held);
            IGunOperator other=IGunOperator.fromLivingEntity(t.b);
            other.initialData();other.draw(t.b::getMainHandItem);
            other.unloadAmmo();
        }
        if(FORT&&frame==21&&mode.equals("retired")){
            t.b.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var contents=t.b.getInventory();
            int cargo=0;
            for(int j=0;j<contents.getContainerSize();j++)cargo+=contents.getItem(j).getCount();
            t.a.setItemInHand(InteractionHand.MAIN_HAND,held);
            op.initialData();op.draw(t.a::getMainHandItem);
            op.unloadAmmo();
            row("handOff","kept",!held.isEmpty(),"salvage",cargo);
        }
        if(frame==25)outcome=op.shoot(()->8f,()->0f).name();
        if(frame==33){
            int destroyed=0;
            for(int x=-1;x<=1;x++)for(int y=0;y<3;y++){
                var pos=Trial.SITE.offset(x,y,2);
                if(!t.w.getBlockState(pos).is(wall))destroyed++;
                t.w.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            }
            var h=t.a.getMainHandItem();
            row("shelter","mode",mode,"wall",wall.toString(),"weapon",gun,"outcome",outcome,"spawn",bullets,"fire",shots,"impacts",impacts,
                "lost",destroyed,"hp",20-t.c.getHealth(),"allied",t.a.isAlliedTo(t.c),"canHarm",t.a.canHarmPlayer(t.c),
                "item",h.getItem() instanceof IGun g?g.getGunId(h).toString():h.toString(),
                "ammo",held.getItem() instanceof IGun g?g.getCurrentAmmoCount(held)+(g.hasBulletInBarrel(held)?1:0):-1);
            if(team!=null){t.w.getScoreboard().removePlayerTeam(team);team=null;}
            op.aim(false);index++;
        }
        return index>=IDS.size()*MODES.size();
    }
}
