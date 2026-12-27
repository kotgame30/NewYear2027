package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import static qa.skills.Trial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.*;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;

/** Test the installed gates without completing an adventure. Captures a genuine
 * TaCZ projectile for calls to each damage handler, never substitutes a mob kill. */
@SuppressWarnings("unchecked")
final class Gates implements Trial.Extra {
    static final String TRAIL="trace.Trace$Trail", GLASS="fw.ll.GlassThreshold", SNOW="fw.theatre.SnowPlay",
        RITUAL="fw.snowroot.Ritual", CHRON="fw.snowroot.Chronicle", FIELD="fw.snowroot.Site";
    static final Class<?> D=double.class,B=boolean.class;
    static final Class<?>[] SNAP={D,D,D,B,B,B}, STEP={long.class,D,D,D,B};
    static final List<String> IDS=List.of("frosttheatre:magpie","frostlynx:lamplighter","fwnocturne:glazier",
        "frostwitchvisual:frost_witch","frostwitchvisual:ice_reflection","minecraft:husk");
    static final List<String> GUNS=List.of("glock_17","sks_tactical","m870");
    Trial t;
    IGunOperator op;
    int fired,current;
    LivingEntity mirror;
    int deaths,drops,experience;
    EntityKineticBullet bullet;
    String model;
    void spawned(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(t!=null&&e.getEntity() instanceof EntityKineticBullet b&&b.getOwner()==t.a){
            if(bullet==null)bullet=b;
            fired++;
        }
    }
    void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e){if(mirror!=null&&e.getEntity()==mirror)deaths++;}
    void drop(net.neoforged.neoforge.event.entity.living.LivingDropsEvent e){if(mirror!=null&&e.getEntity()==mirror)drops++;}
    void xp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent e){if(mirror!=null&&e.getEntity()==mirror)experience++;}
    String feed(boolean ready,boolean grounded,int skip)throws Exception{
        Object session=construct(TRAIL,NONE);Object ans=null;
        for(int z=-22;z<=-9;z++){
            if(skip!=0&&z>-19&&z< -11)continue;
            ans=call(session,"sample",SNAP,249.5,72.,z+.2,true,ready,grounded);
        }
        return ans.toString();
    }
    boolean glass(boolean feet,boolean gap)throws Exception{
        Object g=construct(GLASS,NONE);boolean result=false;
        for(int j=0;j<=7;j++)
            result|=(boolean)call(g,"cross",STEP,(long)(j+(gap&&j>=5?3:0)),2204.5-j,65.,-2831.5,feet);
        return result;
    }
    void paths()throws Exception{
        var book=field(SNOW,"book");
        var done=(Set<String>)field(book,"finished");
        var previous=new HashSet<>(done);
        List<Integer> theatre=new ArrayList<>(),lynx=new ArrayList<>(),forest=new ArrayList<>();
        try{
            for(int mask=0;mask<16;mask++){
                done.clear();var flags=new HashMap<String,Integer>();
                for(int bit=0;bit<4;bit++)if((mask&(1<<bit))!=0){
                    done.add(List.of("jump","lights","masks","guard").get(bit));
                    flags.put(List.of("signal","handle","sluice","weight").get(bit),1);
                }
                if((boolean)call(SNOW,"allowed",NONE))theatre.add(mask);
                if((boolean)call(TRAIL,"stage",new Class[]{Map.class},flags))lynx.add(mask);
            }
        }finally{done.clear();done.addAll(previous);}
        for(int mask=0;mask<8;mask++){
            var state=construct(RITUAL+"$State",NONE);
            for(int j=0;j<3;j++)if((mask&(1<<j))!=0)
                call(state,"start",new Class[]{String.class,long.class},List.of("lock2","apprentice","night").get(j),100L);
            if((boolean)call(RITUAL,"ready",new Class[]{state.getClass(),String.class,long.class},state,"vigil",140L))forest.add(mask);
        }
        row("gates","stage",theatre,"lynx",lynx,"witch",forest,"walk",feed(true,true,0),"skip",feed(true,true,1),
            "sealed",feed(false,true,0),"above",feed(true,false,0),"glass",glass(true,false),"glassGap",glass(true,true),
            "glassAir",glass(false,false),"lake",((Vec3)field(FIELD,"LAKE")).toString());
    }
    DamageSource shot(String id){
        var k=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("tacz:"+id));
        return new DamageSource(t.w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(k),bullet,t.a);
    }
    void test()throws Exception{
        if(bullet==null)throw new IllegalStateException("Projectile missing");
        var origin=t.a.position();
        for(String id:IDS){
            var obj=(LivingEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id)).create(t.w);
            if(obj==null)throw new IllegalStateException(id);
            if(id.endsWith("ice_reflection"))mirror=obj;
            boolean gate=false;
            obj.setPos(origin.add(0,0,2));
            if(id.endsWith("frost_witch")){
                var lake=(Vec3)field(FIELD,"LAKE");var p=BlockPos.containing(lake);
                t.w.getChunkAt(p);
                obj.setPos(lake);
                obj.setUUID(UUID.fromString("e8dbe678-9716-5e7d-9b25-be375f1c2882"));
                obj.addTag("whiteforest");obj.addTag("mistress");
                gate=call(CHRON,"guardian",new Class[]{LivingEntity.class},obj)!=null &&
                    (boolean)call(FIELD,"here",new Class[]{Level.class,BlockPos.class},t.w,p);
                if(!gate)throw new IllegalStateException("Forest marker unavailable");
            }
            obj.setInvulnerable(false);
            float hp=obj.getHealth();
            boolean response=obj.hurt(shot("bullet"),model.equals("glock_17")?4:model.equals("m870")?12:7);
            float hit=hp-obj.getHealth();
            row("protected","key",id,"gun",model,"spawned",fired,"result",response,"loss",hit,
               "removed",obj.isRemoved(),"guardian",gate,"death",deaths,"drops",drops,"xp",experience,
               "owned",bullet.getOwner()==t.a);
            // Never insert detached actors or award campaign credit. No duplicate UUID is added to the world.
        }
    }
    public boolean run(Trial trial,int tick)throws Exception{
        if(tick==0){
            t=trial;t.clear(t.a);t.clear(t.c);t.clearDeck();paths();
            var bus=NeoForge.EVENT_BUS;bus.addListener(this::spawned);bus.addListener(this::death);
            bus.addListener(this::drop);bus.addListener(this::xp);op=IGunOperator.fromLivingEntity(t.a);
        }
        if(tick<50)return false;
        int now=(tick-50)%40;
        t.a.setPos(SITE.getBottomCenter());t.a.ready();t.a.setXRot(-12);t.a.setYRot(0);
        if(now==0){
            model=GUNS.get(current);bullet=null;fired=0;
            var gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+model)).setAmmoCount(2)
                .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
            t.a.setItemInHand(InteractionHand.MAIN_HAND,gun);
            op.initialData();op.draw(t.a::getMainHandItem);
        }
        t.a.doTick();
        if(now==30&&op.shoot(()->-12f,()->0f)!=ShootResult.SUCCESS)throw new IllegalStateException("No shot");
        if(now==32){test();current++;if(current==GUNS.size())return true;}
        return false;
    }
}
