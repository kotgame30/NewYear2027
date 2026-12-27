package lynx.qa;

import java.nio.file.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import fw.lynx.Lynx;

/**
 * Two survival bodies walk the whole installed map. Real ServerPlayers and
 * actual mob AI. Only input and the packet sinks are local to the test.
 * No sharing of health, position corrections or pre-set quest flags.
 */
@Mod("lynxsurvey")
public final class Expedition {
    private static final class Sink extends ServerGamePacketListenerImpl {
        Sink(ServerPlayer p){
            super(p.serverLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),p,
                  CommonListenerCookie.createInitial(p.getGameProfile(),false));
        }
        // Local sink, no Netty transport or optional channel for time sync.
        @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id){return false;}
        @Override public void send(Packet<?> packet){}
        @Override public void send(Packet<?> packet,PacketSendListener callback){}
    }
    private static void require(boolean value,String what){
        if(!value)throw new AssertionError(what);
    }
    record Node(String name,BlockPos end,BlockPos target){
        static Node parse(String s){
            String[] v=s.split(",");
            return new Node(v[0],pos(v,1),v.length>4?pos(v,4):null);
        }
        static BlockPos pos(String[] a,int i){
            return new BlockPos(Integer.parseInt(a[i]),Integer.parseInt(a[i+1]),Integer.parseInt(a[i+2]));
        }
    }
    static Object meta(Entity e,String k){
        try{
            var f=e.getClass().getDeclaredField(k);f.setAccessible(true);
            return e.getEntityData().get((EntityDataAccessor<?>)f.get(null));
        }catch(Exception x){throw new RuntimeException(x);}
    }
    final boolean trial="icebench".equals(System.getProperty("lynx.qa"));
    // Optional repeat of the same pair test. Only the starting pack
    // differs. No golden food, no enchantments and no resupply by the test.
    final boolean camp=!trial&&"camp".equals(System.getenv("LYNX_KIT"));
    final List<Node> route;
    final List<Pilot> team=new ArrayList<>();
    ServerLevel w;
    Map<UUID,ServerPlayer> directory;
    List<ServerPlayer> connected;
    int tick,index,started,delay,loot,firstBoth,lastBoth,shared;
    Node goal;
    boolean finished;
    public Expedition() throws Exception{
        require((trial||"convoy".equals(System.getProperty("lynx.qa")))&&Files.isRegularFile(Path.of(".lys-owned"))&&
                Files.isRegularFile(Path.of("Frost1211/.lys-owned")),"QA in a private copy only");
        route=Files.readAllLines(Path.of("route.csv")).stream().map(Node::parse).toList();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e)->{
            if(e.getEntity() instanceof ServerPlayer p){
                var source=e.getSource().getEntity();
                say("IMPACT "+p.getScoreboardName()+" "+e.getSource().getMsgId()+" "+
                    (source==null?"world":source.getType().toShortString())+" "+e.getNewDamage()+" "+e.getBlockedDamage());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e)->{
            var who=e.getEntity();var meta=who.getPersistentData();
            if(meta.contains("spot")){
                String killer=e.getSource().getEntity() instanceof ServerPlayer p?p.getScoreboardName():"other";
                say("POST "+meta.getString("spot")+" "+who.getType().toShortString()+" "+killer+
                    " lead="+meta.getBoolean("dlOfficer")+" special="+meta.getBoolean("dlAnswered"));
            }
        });
    }
    void say(String s){System.out.println("LYS "+tick+" "+(goal==null?"_":goal.name)+" "+s);}
    @SuppressWarnings("unchecked")
    void begin() throws Exception{
        var list=w.getServer().getPlayerList();
        var dir=PlayerList.class.getDeclaredField("playersByUUID");dir.setAccessible(true);
        var all=PlayerList.class.getDeclaredField("players");all.setAccessible(true);
        directory=(Map<UUID,ServerPlayer>)dir.get(list);
        connected=(List<ServerPlayer>)all.get(list);
        require(connected.isEmpty()&&w.getDifficulty()==Difficulty.NORMAL,"Empty normal server required");
        if(trial)w.getChunk(3913>>4,-242>>4);
        else w.getChunk(3863>>4,22>>4);
        for(int i=1;i<=2;i++)team.add(new Pilot(i));
        started=tick+(trial?170:30);
        goal=route.get(0);
        say("BEGIN "+w.getDifficulty()+" stages="+route.size());
    }
    void stop(){
        finished=true;
        for(var pilot:team){
            ServerPlayer p=pilot.p;
            connected.remove(p);directory.remove(p.getUUID());p.discard();
        }
    }
    record Threat(LivingEntity e,boolean shield,boolean hold,boolean leap){}
    final class Pilot {
        final ServerPlayer p;
        final int number;
        int attacks,landed,blocking,puzzle,foodAt,recorded,jumpTicks;
        boolean admitted;
        float low=20;
        Vec3 prev;
        double maxStep,length;
        List<BlockPos> path=List.of();
        int replan,cursor,stuck;
        double approach=1e6;
        Pilot(int n){
            number=n;
            p=new ServerPlayer(w.getServer(),w,new GameProfile(new UUID(159311L,100+n),"TrailFoot"+n),ClientInformation.createDefault());
            p.connection=new Sink(p);
            p.setGameMode(GameType.SURVIVAL);
            p.addTag("aurora_init");
            if(trial)p.moveTo(n==1?3913.5:3907.5,99,-241.5,180,4);
            else p.moveTo(3863.5+(n==1?0:1.55),114,22.5,180,4);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
            var inv=p.getInventory();
            if(camp){
                inv.setItem(1,new ItemStack(Items.COOKED_BEEF,24));
                inv.setItem(3,new ItemStack(Items.IRON_SWORD));
                inv.setItem(9,new ItemStack(Items.SHIELD));
            }else{
                inv.setItem(1,new ItemStack(Items.GOLDEN_CARROT,48));
                inv.setItem(2,new ItemStack(Items.GOLDEN_APPLE,3));
                for(int i=3;i<7;i++)inv.setItem(i,new ItemStack(Items.IRON_SWORD));
                for(int i=9;i<=12;i++)inv.setItem(i,new ItemStack(Items.SHIELD));
            }
            w.addNewPlayer(p);connected.add(p);directory.put(p.getUUID(),p);
            require(!p.isCreative()&&!p.isInvulnerable()&&!p.isSpectator(),"Survival required");
            prev=p.position();
            say("ARM "+n+" "+p.position()+" "+p.gameMode.getGameModeForPlayer());
            if(camp)supplies("start");
        }
        void supplies(String when){
            var inv=p.getInventory();
            int swords=0,shields=0,armor=0;
            for(int i=0;i<inv.getContainerSize();i++){
                var item=inv.getItem(i);
                if(item.isEmpty()||!item.isDamageableItem())continue;
                int left=item.getMaxDamage()-item.getDamageValue();
                if(item.is(Items.IRON_SWORD))swords+=left;
                else if(item.is(Items.SHIELD))shields+=left;
                else if(i>=36&&i<40&&item.getItem() instanceof ArmorItem)armor+=left;
            }
            say("KIT "+number+" "+when+" steak="+inv.countItem(Items.COOKED_BEEF)+
                " gold="+(inv.countItem(Items.GOLDEN_APPLE)+inv.countItem(Items.GOLDEN_CARROT))+
                " sword="+swords+" shield="+shields+" armor="+armor+" food="+p.getFoodData().getFoodLevel());
        }
        void face(Vec3 b){
            Vec3 d=b.subtract(p.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
            p.setYRot(yaw);p.setYHeadRot(yaw);p.setYBodyRot(yaw);
            p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
        }
        void use(InteractionHand h){
            p.gameMode.useItem(p,w,p.getItemInHand(h),h);
        }
        void jump(){if(p.onGround()){p.setJumping(true);jumpTicks++;}}
        void reset(){path=List.of();stuck=0;replan=0;cursor=0;approach=1e6;}
        void press(BlockPos b){
            var shape=w.getBlockState(b).getShape(w,b);
            var point=shape.isEmpty()?Vec3.atCenterOf(b):shape.bounds().getCenter().add(Vec3.atLowerCornerOf(b));
            // The hatch lies flush with the floor. A ray aimed halfway
            // down its block can hit the neighbouring floorboards first.
            if(goal.name.equals("hatch")&&!shape.isEmpty())
                point=new Vec3(point.x,b.getY()+shape.bounds().maxY-.015,point.z);
            face(point);
            Vec3 eye=p.getEyePosition();
            var hit=w.clip(new ClipContext(eye,eye.add(point.subtract(eye).normalize().scale(p.blockInteractionRange())),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            require(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().distManhattan(b)<=1,"No line of sight "+b+" from "+p.position());
            boolean stock=Set.of("arsenal","hatch","locker","closet","floe","relic").contains(goal.name);
            if(stock)require(hit.getBlockPos().equals(b),"Missed container "+b+" at "+hit.getBlockPos());
            var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            if(stock)require(p.containerMenu instanceof ChestMenu,"No server screen for "+goal.name+" "+b);
            p.swing(InteractionHand.MAIN_HAND);puzzle++;
            say("PRESS "+number+" "+hit.getBlockPos().toShortString()+" "+result);
        }
        boolean eat(){
            var inv=p.getInventory();
            if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND)return true;
            if(p.getOffhandItem().isEmpty()){
                for(int i=9;i<=12;i++)if(inv.getItem(i).is(Items.SHIELD)){
                    p.inventoryMenu.clicked(i,40,net.minecraft.world.inventory.ClickType.SWAP,p);
                    break;
                }
            }
            for(int i:new int[]{0,3,4,5,6})if(inv.getItem(i).is(Items.IRON_SWORD)){inv.selected=i;break;}
            var fd=p.getFoodData();
            boolean apple=!camp&&p.getHealth()<8&&inv.getItem(2).is(Items.GOLDEN_APPLE);
            if(camp&&!inv.getItem(1).is(Items.COOKED_BEEF))return false;
            if(tick>foodAt&&(apple||fd.needsFood()&&(fd.getFoodLevel()<19||p.getHealth()<19))){
                if(p.isUsingItem())p.releaseUsingItem();
                inv.selected=apple?2:1;
                use(InteractionHand.MAIN_HAND);
                foodAt=tick+55;
                return p.isUsingItem();
            }
            return false;
        }
        Threat risk(LivingEntity e){
            boolean guard=false,hold=false,leap=false;
            if(e instanceof Lynx l){
                int t=l.clipTicks();
                String c=l.clip();
                if(c.equals("defeat"))return null;
                hold=c.equals("brace")&&t<19;
                guard=switch(c){
                    case "rush","retrace"->t>=4&&t<27||c.equals("retrace")&&t>=34&&t<45;
                    case "arc","pendulum"->t>=2&&t<=16;
                    case "riposte"->t<=15;
                    case "vault"->t>=16&&t<=31;
                    case "bell"->t>=14&&t<43;
                    case "volley","draw_ice"->t<=14;
                    case "plunge","flurry"->t>=16&&t<=35;
                    case "pounce","stalk"->true;
                    default->false;
                };
                if(c.equals("toll")){
                    double travel=p.position().subtract(l.attackOrigin()).horizontalDistance()/1.12;
                    for(int j=0;j<3;j++)if(Math.abs(t+5-22-j*28-travel)<2)leap=true;
                }
            }else{
                var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                if(e.distanceToSqr(p)>80||Math.abs(e.getY()-p.getY())>3.4||!p.hasLineOfSight(e))return null;
                if(id.getNamespace().equals("frostlynxlab")){
                    String c=(String)meta(e,"CLIP");
                    if(c.equals("hang_idle")||c.equals("defeat"))return null;
                    if(id.getPath().equals("snow_hound")){
                        int t=(int)w.getGameTime()-(int)meta(e,"START");
                        guard=c.equals("bite")&&t<=10||c.equals("dash")&&t>=7&&t<=19;
                    }else{
                        int t=(int)(float)meta(e,"FRAME");
                        guard=switch(c){
                            case "sweep"->t>=11&&t<=38;
                            case "ward"->t>=20&&t<=57;
                            case "bash"->t<=29;
                            case "swipe"->t<=32;
                            case "spit"->t>=28&&t<83;
                            case "claw"->t<=54;
                            case "ambush"->t>12&&t<=115;
                            case "pollen"->t>=28&&t<=91;
                            default->false;
                        };
                    }
                }else if(!(e instanceof Enemy))return null;
            }
            return new Threat(e,guard,hold,leap);
        }
        boolean fight(){
            Threat foe=null;
            double best=1e6;
            for(var e:w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(goal.name.equals("E2")?54:10))){
                if(e instanceof ServerPlayer||!e.isAlive()||e.isRemoved())continue;
                var t=risk(e);
                if(t==null)continue;
                boolean boss=e instanceof Lynx;
                if(boss&&!p.getTags().contains("trace_admit"))continue;
                double score=p.distanceTo(e)-(t.shield?2.45:0)-(boss?100:0);
                if(score<best){best=score;foe=t;}
            }
            if(foe==null||!foe.shield){if(p.isUsingItem())p.releaseUsingItem();}
            if(foe==null)return false;
            reset();
            var e=foe.e;face(e.getBoundingBox().getCenter());
            if(foe.leap)jump();
            if(foe.shield){if(!p.isUsingItem())use(InteractionHand.OFF_HAND);}
            else if(!foe.hold){
                if(e.invulnerableTime<=10&&p.canInteractWithEntity(e,0)&&p.hasLineOfSight(e)&&p.getAttackStrengthScale(.25f)>.97){
                    float old=e.getHealth();
                    p.attack(e);p.swing(InteractionHand.MAIN_HAND);attacks++;
                    if(e.getHealth()<old||e instanceof Lynx l&&l.clip().equals("defeat")){
                        landed++;
                        if(e instanceof Lynx)recorded++;
                    }
                }
                double r=p.position().subtract(e.position()).horizontalDistance();
                if(r>2.28&&e.getY()<p.getY()+3){
                    p.zza=.98f;
                    if(p.horizontalCollision&&r>3.35)jump();
                }
            }
            if(tick%160==0)say("DUEL "+number+" "+e.getType()+" hp="+e.getHealth()+" dist="+e.distanceTo(p));
            return true;
        }
        void walk(BlockPos dest,boolean drop){
            var v=Vec3.atBottomCenterOf(dest);
            double distance=v.distanceTo(p.position());
            if(distance<approach-.18){stuck=0;approach=distance;}else stuck++;
            if(stuck>820)throw new AssertionError("No progress "+number+" from "+p.position()+" toward "+dest);
            if(tick>=replan||cursor>=path.size()&&replan<=tick+24){
                path=new Walk(w,drop).path(p.blockPosition(),dest);cursor=0;replan=tick+33;
            }
            if(path.isEmpty()||cursor>=path.size()){
                if(tick%120==0)say("NOPATH "+number+" "+p.position()+" -> "+dest);
                return;
            }
            while(cursor+1<path.size()&&Vec3.atBottomCenterOf(path.get(cursor)).subtract(p.position()).horizontalDistance()<.61)cursor++;
            var aim=path.get(cursor);
            if(cursor+1<path.size()){
                var q=path.get(cursor+1);
                if(aim.getX()==q.getX()&&Math.abs(p.getX()-aim.getX()-.5)<.48||
                        aim.getZ()==q.getZ()&&Math.abs(p.getZ()-aim.getZ()-.5)<.48)aim=q;
            }
            face(Vec3.atBottomCenterOf(aim).add(0,p.getEyeHeight()-.09,0));
            p.zza=.98f;
            var ground=w.getBlockState(aim.below()).getBlock();
            boolean step=ground instanceof StairBlock||ground instanceof SlabBlock;
            if(p.horizontalCollision||aim.getY()>p.getY()+.65&&!step||stuck>30)jump();
            if(stuck>54&&stuck%45<14)p.xxa=.98f;
            if(stuck>54&&stuck%45>=24&&stuck%45<38)p.xxa=-.98f;
        }
        final IceRoute iceRoute=new IceRoute();
        void glide(Vec3 aim,double precision){
            face(p.getEyePosition().add(aim.x,-.8,aim.z));
            if(aim.horizontalDistance()>precision)p.zza=.98f;
            if(p.getY()<98.95||p.horizontalCollision)jump();
        }
        boolean ice(){
            BlockPos dest=goal.end;
            if(w.getBlockState(dest.below()).is(Blocks.CHEST)){
                if(p.getEyePosition().distanceTo(Vec3.atCenterOf(dest.below()))<=4.2){press(dest.below());return true;}
                glide(IceRoute.aim(p,Vec3.atBottomCenterOf(dest)),.16);
            }else glide(iceRoute.input(p,dest,tick),.16);
            return false;
        }
        boolean prepare(){
            p.zza=0;p.xxa=0;p.setJumping(false);
            if(p.containerMenu instanceof ChestMenu menu){
                int occupied=0;
                for(int i=0;i<27;i++)if(menu.getSlot(i).hasItem())occupied++;
                say("MENU "+number+" filled="+occupied);p.closeContainer();loot++;
            }
            if(tick<started)return false;
            if(eat()||fight())return false;
            return true;
        }
        void update(){
            p.doTick();
            w.getChunkSource().move(p);
            var d=p.position().subtract(prev);
            p.checkMovementStatistics(d.x,d.y,d.z);
            prev=p.position();
            length+=d.length();maxStep=Math.max(maxStep,d.length());low=Math.min(low,p.getHealth());
            if(p.isBlocking())blocking++;
            admitted|=p.getTags().contains("trace_admit");
            if(tick%160==0)say("FOOT "+number+" "+p.position()+" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+
                " hits="+landed+" shield="+p.getOffhandItem().getDamageValue()+" cooldown="+stuck);
            require(maxStep<3.0,"Unexpected displacement "+number+" "+d+" new="+p.position());
            require(p.isAlive(),"Death "+number+" "+p.position());
        }
        boolean won(){return p.getTags().contains("trace_lynx_won");}
        void report(){
            say("PILOT "+number+" hp="+p.getHealth()+" low="+low+" length="+length+" peak="+maxStep+" landed="+landed+
                " swings="+attacks+" blockedTicks="+blocking+" jumps="+jumpTicks+" contacts="+puzzle+
                " entered="+admitted+" bossHits="+recorded+" won="+won());
            require(admitted&&won()&&recorded>0&&landed>10&&blocking>0&&puzzle>0,"Incomplete contribution "+number);
        }
    }
    void drive(){
        // Split the controls. Both walkers visit every sector. Give the
        // operating player space at the hatch, levers and pressure plates.
        boolean second=Set.of("cellar","handle","wheel","crank","east","echo2","echo3","left1","left2","short").contains(goal.name);
        Pilot a=team.get(second?1:0),b=team.get(second?0:1);
        boolean main=a.prepare(),support=b.prepare();
        if(tick<started||tick<delay)return;
        require(tick-started<4000,"Stage timed out "+goal.name);
        double da=Vec3.atBottomCenterOf(goal.end).distanceTo(a.p.position());
        double db=Vec3.atBottomCenterOf(goal.end).distanceTo(b.p.position());
        boolean boss=goal.name.equals("E2"),exit=goal.name.equals("E3"),ice=goal.name.equals("floe");
        boolean step=goal.name.equals("runout");
        if(support&&ice){
            b.glide(IceRoute.standby(b.p,goal.end),.62);
        }else if(support&&db>(exit||step?1.87:2.72)){
            if(!boss||!b.p.getTags().contains("trace_admit")||b.won())b.walk(goal.end,step);
        }
        if(!main)return;
        if(boss&&!a.won()&&a.p.getTags().contains("trace_admit"))return;
        if(ice){
            if(!a.ice())return;
        }else{
            if(da>=(goal.target==null?1.1:.51)){a.walk(goal.end,step);return;}
            if(boss&&(!a.won()||!b.won()))return;
            if(db>(step?2.45:3.85)||!support)return;
            if(goal.target!=null)a.press(goal.target);
        }
        say("PAIR_POINT "+index+" "+a.p.position()+" "+b.p.position()+" hp="+a.p.getHealth()+"/"+b.p.getHealth()+" actor="+a.number);
        if(camp&&Set.of("A6","B8","C7","threshold","E2","D1exit").contains(goal.name))
            for(var pilot:team)pilot.supplies(goal.name);
        if(++index==route.size()){
            if(trial){
                require(loot==1,"ice chest menu missing");
                stop();System.out.println("LYS COMPLETE icebench");return;
            }
            require(loot==6,"Opened "+loot+" menus");for(var pilot:team)pilot.report();
            stop();System.out.println("LYS COMPLETE convoy");return;
        }
        delay=tick+(ice||goal.target!=null?24:8);
        started=tick;
        goal=route.get(index);
        for(var pilot:team)pilot.reset();
    }
    // A mob hit briefly lifts the feet above y=98. A single sample at
    // tick 150 can thus misreport a repaired tile. Read each cell and the
    // two actual collision boxes every tick through the repair deadline.
    void occupied(){
        int settled=0;
        for(var pilot:team){
            var p=pilot.p;
            var center=new BlockPos(pilot.number==1?3913:3907,98,-242);
            var volume=new AABB(center).inflate(1,0,1).expandTowards(0,.23,0);
            boolean inside=p.getBoundingBox().intersects(volume);
            int empty=0;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                if(w.isEmptyBlock(center.offset(x,0,z)))empty++;
            if(tick%20==0||tick==150)say("ICE2 "+pilot.number+" empty="+empty+" inside="+inside+" feet="+p.position());
            if(firstBoth!=0&&inside)require(empty==9,"Occupied plate refroze "+pilot.number);
            if(inside&&empty==9&&p.getY()<=98.1)settled++;
        }
        if(settled==2){
            if(firstBoth==0)firstBoth=tick;
            lastBoth=tick;shared++;
        }
        if(tick==started-1){
            say("ICE2 shared="+shared+" first="+firstBoth+" last="+lastBoth);
            require(firstBoth>0&&firstBoth<=70&&shared>=65&&lastBoth>=150,"Two broken plates beyond repair interval");
            say("OK both plates collapsed");
        }
    }
    void tick(ServerTickEvent.Post e){
        if(finished)return;
        w=e.getServer().overworld();tick++;
        try{
            if(tick==12)begin();
            if(tick<=12)return;
            if(trial&&tick<started)occupied();
            require(tick<48000,"Budget exceeded");
            drive();if(finished)return;
            for(var pilot:team)pilot.update();
        }catch(Throwable failure){
            stop();
            failure.printStackTrace();System.out.println("LYS FAILED convoy at "+tick+" "+failure);
        }
    }
}
