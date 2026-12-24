package qa.skills;

import static qa.skills.Probe.*;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.*;
import northatlas.SkillEffects;
import weather2.ServerTickHandler;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;

@Mod("skillcheck")
@SuppressWarnings({"unchecked","deprecation","rawtypes"})
public class Trial {
    static final String DATA = "northatlas.SkillData";
    static final String ATLAS = "northatlas.AtlasMod";
    static final Class<?>[] SP = {ServerPlayer.class}, NONE = {};
    static final BlockPos SITE = new BlockPos(1696, 244, -1568);
    ServerLevel w;
    int tick;
    boolean finished;
    final List<Guest> guests = new ArrayList<>();
    final List<ChunkPos> tickets = new ArrayList<>();
    Guest a,b,c;
    Object db;
    int[] caps;
    String action="";
    List<String> flow = new ArrayList<>();
    int pre,post,arrows,attempts;
    float dealt;

    public Trial() {
        if (!armed()) return;
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,this::server);
        bus.addListener(EventPriority.LOWEST,this::incoming);
        bus.addListener(EventPriority.LOWEST,this::damage);
        bus.addListener(EventPriority.LOWEST,this::arrow);
        bus.addListener(EventPriority.LOWEST,this::attack);
        bus.addListener(EventPriority.LOWEST,this::observeXp);
    }

    LivingEntity exitTarget;
    int firstDrop,finalDrop,dropCount;
    String lastSource;
    void observeXp(LivingExperienceDropEvent event) {
        if(exitTarget!=null && exitTarget==event.getEntity() && a==event.getAttackingPlayer()){
            var prior=event.getEntity().getLastDamageSource();
            lastSource=prior==null?"none":prior.getEntity()==a?"A":prior.getEntity()==b?"B":"other";
            firstDrop=event.getOriginalExperience();
            finalDrop=event.getDroppedExperience();
            dropCount++;
        }
    }

    final class Guest extends FakePlayer {
        final List<String> ui = new ArrayList<>();
        Guest(int i) throws Exception {
            super(w,new GameProfile(new UUID(360119L,i),"SkillTest"+i));
            setGameMode(GameType.SURVIVAL);
            setInvulnerable(false);
            // FakePlayer.tick is empty. Expire vanilla join protection only on this body.
            var spawnTime=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            spawnTime.setAccessible(true);
            spawnTime.setInt(this,0);
            setPos(Vec3.atBottomCenterOf(SITE.offset(i*3,0,0)));
            setOnGround(true);
            w.addNewPlayer(this);
            addTag("aurora_init");
            guests.add(this);
        }
        // NeoForge's synthetic body normally ignores all incoming hits.
        @Override public boolean isInvulnerableTo(DamageSource source) {return isInvulnerable();}
        // Model a player on the test rig. A real Deployer used below keeps NeoForge's fake marker.
        @Override public boolean isFakePlayer() {return false;}
        @Override public boolean canHarmPlayer(Player other) {
            return w.getServer().isPvpAllowed() && (getTeam()==null || !getTeam().isAlliedTo(other.getTeam())
                    || getTeam().isAllowFriendlyFire());
        }
        @Override public void displayClientMessage(Component msg,boolean bar) {
            if(ui!=null)ui.add(msg.getString());
        }
        void updateEffects() {tickEffects();}
        void faceShield() {
            setYRot(180);
            setXRot(0);
            setYHeadRot(180);
            held(Items.SHIELD);
            startUsingItem(InteractionHand.MAIN_HAND);
            useItemRemaining-=8;
        }
        void wear(EquipmentSlot slot, Item item) {
            var old=getItemBySlot(slot);
            old.forEachModifier(slot,(attribute,modifier)->{
                var inst=getAttribute(attribute);
                if(inst!=null)inst.removeModifier(modifier.id());
            });
            var stack=new ItemStack(item);
            setItemSlot(slot,stack);
            stack.forEachModifier(slot,(attribute,modifier)->{
                var inst=getAttribute(attribute);
                if(inst!=null){
                    inst.removeModifier(modifier.id());
                    inst.addTransientModifier(modifier);
                }
            });
        }
        void armor(boolean full) {
            wear(EquipmentSlot.HEAD, full?Items.DIAMOND_HELMET:Items.AIR);
            wear(EquipmentSlot.CHEST, full?Items.DIAMOND_CHESTPLATE:Items.AIR);
            wear(EquipmentSlot.LEGS, full?Items.DIAMOND_LEGGINGS:Items.AIR);
            wear(EquipmentSlot.FEET, full?Items.DIAMOND_BOOTS:Items.AIR);
        }
        void readyForAttack() {attackStrengthTicker=100;}
        void ready() {
            setHealth(getMaxHealth());
            invulnerableTime=0;
            hurtTime=0;
            attackStrengthTicker=100;
            setOnGround(true);
            setSprinting(false);
            setDeltaMovement(Vec3.ZERO);
        }
        void held(Item i) {setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(i));}
    }

    void begin(String name) {
        action=name;
        attempts=pre=post=arrows=0;
        dealt=0;
        flow.clear();
    }
    void incoming(LivingIncomingDamageEvent e) {
        if(action.isEmpty()||!tracked(e.getEntity(),e.getSource()))return;
        pre++;
        var src=e.getSource();
        var direct=src.getDirectEntity();
        var owner=src.getEntity();
        flow.add(src.typeHolder().getRegisteredName()+"/"+(direct==null?"-":direct.getType().toString())+
            "/"+(owner==a?"A":owner==b?"B":owner instanceof ServerPlayer?"player":"other"));
    }
    void attack(AttackEntityEvent e) {if(!action.isEmpty())attempts++;}
    void arrow(ArrowLooseEvent e) {if(!action.isEmpty())arrows++;}
    boolean tracked(LivingEntity victim,DamageSource source) {
        return guests.contains(source.getEntity()) || (action.startsWith("fall-") && guests.contains(victim));
    }
    void damage(LivingDamageEvent.Post e) {
        if(action.isEmpty()||!tracked(e.getEntity(),e.getSource()))return;
        post++;
        dealt+=e.getNewDamage();
    }
    void trace() {
        row("trace","action",action,"attack",attempts,"loose",arrows,"incoming",pre,
                "post",post,"total",dealt,"source",flow);
        action="";
    }

    void clearDeck() {
        // Refresh the lane before each trial, even after the initial entity-loading window.
        w.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(SITE).inflate(16,3,14))
                .forEach(Entity::discard);
    }

    void start() throws Exception {
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            var chunk=new ChunkPos((SITE.getX()>>4)+i,(SITE.getZ()>>4)+j);
            if(w.setChunkForced(chunk.x,chunk.z,true))tickets.add(chunk);
            w.getChunk(chunk.x,chunk.z);
        }
        for(var pos:BlockPos.betweenClosed(SITE.offset(-5,-1,-5),SITE.offset(15,-1,6)))
            w.setBlock(pos,Blocks.SEA_LANTERN.defaultBlockState(),2);
        // Old QA runs may have left naturally generated mobs on the test deck.
        w.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(SITE).inflate(17,5,10))
            .forEach(Entity::discard);
        a=new Guest(1);
        b=new Guest(2);
        c=new Guest(3);
        db=call(DATA,"of",SP,a);
        var all=(Object[])field("northatlas.Skill","ALL");
        caps=new int[all.length];
        for(int i=0;i<all.length;i++)caps[i]=(int)call(all[i],"max",NONE);
        row("env","active",active(a),"pvp",w.getServer().isPvpAllowed(),"caps",caps,
                "modules",ModList.get().getMods().stream().map(m->m.getModId()).sorted().toList());
        if(!active(a)||!active(b)||caps.length!=16)throw new IllegalStateException("Check campaign and saved ranks");
    }

    Object skills(Guest p)throws Exception{return call(db,"player",SP,p);}
    int[] ranks(Guest p)throws Exception{return (int[])field(skills(p),"levels");}
    boolean active(Guest p)throws Exception{return (boolean)call(DATA,"active",SP,p);}
    boolean buy(Guest p,int id,int expected)throws Exception {
        return (boolean)call(db,"buy",new Class[]{ServerPlayer.class,int.class,int.class},p,id,expected);
    }
    void max(Guest p)throws Exception{System.arraycopy(caps,0,ranks(p),0,caps.length);}
    void clear(Guest p)throws Exception{Arrays.fill(ranks(p),0);}
    void persistent() throws Exception {
        // The extra UUID never participates in the combat simulations.
        var p=new Guest(4);
        var profile=skills(p);
        var quests=(Set<String>)field(profile,"quests");
        var prior=ranks(p)[5];
        var poor=buy(p,5,0);
        for(int i=0;i<3;i++)quests.add("qa.skill."+i);
        var first=buy(p,5,0);
        var repeat=buy(p,5,0);
        var second=buy(p,5,1);
        var cap=buy(p,5,2);
        var invalid=buy(p,-1,0)||buy(p,16,0)||buy(p,0,-1);
        row("persistence","prior",prior,"insufficient",poor,"accepted",first,"duplicate",repeat,
                "next",second,"cap",cap,"invalid",invalid,"final",ranks(p)[5],"quests",quests.size(),
                "other",ranks(b)[5]);
        for(var mode:List.of(GameType.CREATIVE,GameType.SPECTATOR,GameType.ADVENTURE,GameType.SURVIVAL)){
            p.setGameMode(mode);
            row("mode","mode",mode.getName(),"active",active(p),"charge",SkillEffects.bonus(p,5));
        }
        var where=p.position();
        p.setPos(300000,240,300000);
        row("border","outside",!w.getWorldBorder().isWithinBounds(p.blockPosition()),"bonus",SkillEffects.bonus(p,5));
        p.setPos(where);
    }

    interface Extra {
        // Return true after all pending events for this extension have resolved.
        boolean run(Trial trial,int tick) throws Exception;
    }
    Queue<Extra> extra=new ArrayDeque<>();
    int phase;
    void install(String id,String simpleName) throws Exception {
        if(ModList.get().isLoaded(id))extra.add((Extra)construct("qa.skills."+simpleName,NONE));
    }

    void finish() {
        finished=true;
        for(var p:guests)p.discard();
        tickets.forEach(q->w.setChunkForced(q.x,q.z,false));
        end();
    }
    void server(ServerTickEvent.Post e) {
        if(finished||++tick<14)return;
        try{
            w=e.getServer().overworld();
            if(!e.getServer().isDedicatedServer()||!"127.0.0.1".equals(e.getServer().getLocalIp())
                    ||e.getServer().getPlayerCount()!=0)
                throw new IllegalStateException("Empty loopback dedicated server required");
            if(tick==14){
                start();
                if(name.startsWith("finishes-")){
                    Interactions.finishes(this);
                    finish();
                    return;
                }
                if(name.startsWith("books-")){
                    int base=8+4*Integer.parseInt(name.split("-")[1]);
                    if(base<8||base>40)throw new IllegalArgumentException("Invalid test series");
                    new Books(this,base).run(name.contains("-read-"));
                    finish();
                    return;
                }
                if(name.startsWith("mods-")){
                    Interactions.run(this);
                    finish();
                    return;
                }
                if(name.startsWith("lifecycle-")){
                    campaign();
                    finish();
                    return;
                }
                if(name.startsWith("bridge-")){
                    Handover.run(this);
                    finish();
                    return;
                }
                if(name.startsWith("kills-")){
                    if(!ModList.get().isLoaded("tacz")||!ModList.get().isLoaded("ars_nouveau")
                            ||!ModList.get().isLoaded("bettercombat"))throw new IllegalArgumentException("Need combat profile");
                    install("tacz","FinalBlow");
                }else{
                    core();
                }
            }
            if(tick>3200) throw new IllegalStateException("Scenario timeout");
            if(extra.isEmpty()){
                clear(a);clear(b);clear(c);
                finish();
            }else if(extra.peek().run(this,phase++)){
                extra.remove();
                phase=0;
            }
        }catch(Throwable failure){finished=true;fail(failure);}
    }

    void core() throws Exception {
        persistent();
        clear(a);clear(b);clear(c);
        suite();
        if(name.startsWith("pairs-")){
            if(!ModList.get().isLoaded("tacz")||!ModList.get().isLoaded("ars_nouveau")
                    ||!ModList.get().isLoaded("bettercombat"))throw new IllegalArgumentException("Need combat profile");
            install("tacz","Pairs");
        }else{
            install("bettercombat","Melee");
            install("ars_nouveau","Spells");
            install("tacz","Shots");
        }
    }

    int use(Guest p,Item item){
        p.stopUsingItem();
        p.held(item);
        p.getFoodData().setFoodLevel(12);
        p.startUsingItem(InteractionHand.MAIN_HAND);
        int n=p.getUseItemRemainingTicks();
        p.stopUsingItem();
        return n;
    }
    void skillTick(Guest p) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
    }
    void outsideCombat() throws Exception {
        var p=a;
        var pos=p.blockPosition().east();
        for(int level=0;level<=3;level++){
            ranks(p)[0]=level;
            int radius=(int)call(ATLAS,"radius",SP,p);
            row("scout","rank",level,"radius",radius);
        }
        max(p);
        var page=call(call(ATLAS,"data",SP,p),"page",new Class[]{UUID.class},p.getUUID());
        var other=call(call(ATLAS,"data",SP,p),"page",new Class[]{UUID.class},b.getUUID());
        row("private","samePage",page==other,"sameCells",field(page,"cells")==field(other,"cells"),
                "sameMarks",field(page,"marks")==field(other,"marks"));
        row("food","plain",use(b,Items.BREAD),"buffed",use(a,Items.BREAD),
                "golden",use(a,Items.GOLDEN_APPLE),"enchanted",use(a,Items.ENCHANTED_GOLDEN_APPLE),
                "potion",use(a,Items.POTION));
        p.setOnGround(true);
        p.setSprinting(true);
        p.getFoodData().setExhaustion(0);
        p.checkMovementStatistics(1.,0.,0.);
        float cold=p.getFoodData().getExhaustionLevel();
        p.setSprinting(false);
        w.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(),3);
        for(int step=1;step<=10;step++){p.tickCount=20*step;skillTick(p);}
        p.setSprinting(true);
        p.getFoodData().setExhaustion(0);
        p.checkMovementStatistics(1.,0.,0.);
        float warm=p.getFoodData().getExhaustionLevel();
        p.setSprinting(false);
        w.removeBlock(pos,false);
        row("winter","sprint1m",cold,"warmed1m",warm,"ratio",cold>0?warm/cold:-1,
                "notice",p.ui.stream().anyMatch(x->x.contains("Зимовщик")));
        p.tickCount=201;
        p.setTicksFrozen(0);
        p.isInPowderSnow=true;
        for(int i=1;i<=100;i++){p.setTicksFrozen(p.getTicksFrozen()+1);skillTick(p);}
        row("freeze","gains",100,"result",p.getTicksFrozen());
        p.isInPowderSnow=false;
        p.setTicksFrozen(0);
        skillTick(p);
        var standing=p.blockPosition();
        w.setBlock(standing,Blocks.FIRE.defaultBlockState(),3);
        p.setRemainingFireTicks(200);
        skillTick(p);
        int during=p.getRemainingFireTicks();
        w.removeBlock(standing,false);
        skillTick(p);
        int after=p.getRemainingFireTicks();
        skillTick(p);
        row("fire","inFire",during,"afterExit",after,"afterSecond",p.getRemainingFireTicks());
        p.setRemainingFireTicks(0);
        var manager=ServerTickHandler.getWeatherManagerFor(w);
        if(manager==null) {row("weather","manager",false);return;}
        var snow=new WeatherObjectParticleStorm(manager);
        snow.setType(WeatherObjectParticleStorm.StormType.SNOWSTORM);
        snow.initFirstTime();
        snow.pos=p.position().add(155,0,0);
        manager.addStormObject(snow);
        int messages=p.ui.size();
        try{
            p.tickCount=240;skillTick(p);
            int still=p.ui.size()-messages;
            snow.pos=snow.pos.add(-8,0,0);
            p.tickCount=280;skillTick(p);
            int approach=p.ui.size()-messages;
            snow.pos=snow.pos.add(-8,0,0);
            p.tickCount=320;skillTick(p);
            row("weather","manager",true,"stormSize",snow.getSize(),"still",still,"approach",approach,
                    "withRepeat",p.ui.size()-messages,"east",p.ui.stream().anyMatch(x->x.contains("востока")));
        }finally{manager.removeStormObject(snow.ID);}
    }

    int shield(Guest p) {
        p.stopUsingItem();
        p.held(Items.SHIELD);
        var cd=p.getCooldowns();
        cd.removeCooldown(Items.SHIELD);
        p.startUsingItem(InteractionHand.MAIN_HAND);
        p.disableShield();
        int n=0;
        while(cd.isOnCooldown(Items.SHIELD)&&n<150){cd.tick();n++;}
        return n;
    }
    void protection() throws Exception {
        for(var p:List.of(b,a)){
            p.ready();
            begin("fall-"+ranks(p)[3]);
            float hp=p.getHealth();
            boolean fall=p.hurt(w.damageSources().fall(),10);
            float drop=hp-p.getHealth();
            trace();
            p.ready();
            boolean generic=p.hurt(w.damageSources().generic(),10);
            row("protection","rank",ranks(p)[3],"fall",fall,"amount",drop,"generic",generic,
                    "control",hp-p.getHealth(),"shieldTicks",shield(p),"breadInCombat",use(p,Items.BREAD));
            p.ready();
        }
    }

    int wear(Guest p,Item item) {
        int lost=0;
        for(int i=0;i<100;i++){
            var stack=new ItemStack(item);
            stack.hurtAndBreak(50,w,p,unused->{});
            lost+=stack.getDamageValue();
        }
        return lost;
    }
    int cook(Block block) {
        var q=SITE.east(3).north(2);
        w.setBlock(q,block.defaultBlockState(),3);
        var be=(AbstractFurnaceBlockEntity)w.getBlockEntity(q);
        be.setItem(0,new ItemStack(Items.RAW_IRON));
        be.setItem(1,new ItemStack(Items.COAL));
        int ticks=0;
        while (be.getItem(2).isEmpty()&&ticks<240){
            AbstractFurnaceBlockEntity.serverTick(w,q,w.getBlockState(q),be);
            ticks++;
        }
        be.clearContent();
        w.removeBlock(q,false);
        return ticks;
    }
    void work() throws Exception {
        a.getRandom().setSeed(9329321L);
        row("wear","incoming",5000,"plain",wear(b,Items.DIAMOND_PICKAXE),
            "pick",wear(a,Items.DIAMOND_PICKAXE),"shovel",wear(a,Items.DIAMOND_SHOVEL),
            "hoe",wear(a,Items.DIAMOND_HOE),"axe",wear(a,Items.DIAMOND_AXE),
            "nullPlayer",wear(null,Items.DIAMOND_PICKAXE));
        a.held(Items.DIAMOND_AXE);
        var log=Blocks.SPRUCE_LOG.defaultBlockState();
        float speed=EventHooks.getBreakSpeed(a,log,10,a.blockPosition());
        float planks=EventHooks.getBreakSpeed(a,Blocks.SPRUCE_PLANKS.defaultBlockState(),10,a.blockPosition());
        a.held(Items.DIAMOND_PICKAXE);
        row("wood","input",10,"log",speed,"planks",planks,"wrongTool",EventHooks.getBreakSpeed(a,log,10,a.blockPosition()));
        clear(a);
        int normal=cook(Blocks.FURNACE);
        max(a);
        int one=cook(Blocks.FURNACE);
        max(b);
        int two=cook(Blocks.FURNACE);
        clear(b);
        var old=a.position();
        a.setPos(old.add(0,0,12));
        int away=cook(Blocks.FURNACE);
        a.setPos(old);
        row("smelt","plain",normal,"one",one,"two",two,"blast",cook(Blocks.BLAST_FURNACE),"away",away);
        for(var p:List.of(b,a)){
            var anvil=new AnvilMenu(2,p.getInventory());
            var sword=new ItemStack(Items.DIAMOND_SWORD);
            sword.set(DataComponents.REPAIR_COST,4);
            anvil.getSlot(0).set(sword);
            anvil.setItemName("QA");
            anvil.createResult();
            var oldMenu=p.containerMenu;
            p.containerMenu=new EnchantmentMenu(3,p.getInventory());
            p.experienceLevel=30;
            p.onEnchantmentPerformed(sword,3);
            int spent=30-p.experienceLevel;
            p.experienceLevel=30;
            p.onEnchantmentPerformed(sword,2);
            row("enchant","rank",ranks(p)[14],"anvil",anvil.getCost(),"table3",spent,"table2",30-p.experienceLevel);
            p.containerMenu=oldMenu;
        }
    }

    void luck() throws Exception {
        int hits=0;
        for(int i=0;i<100;i++)if((boolean)call(groundwork.SkillBridge.class,"pointRoll",new Class[]{int.class},i))hits++;
        var result=new ArrayList<Integer>();
        for(int level=0;level<=3;level++){
            ranks(a)[15]=level;
            result.add(groundwork.SkillBridge.value(a,15));
        }
        row("luck","bridge",result,"pointRollHits",hits,"outOf",100,"other",groundwork.SkillBridge.value(b,15));
    }
    void experience() {
        for(var why:List.of(MobSpawnType.COMMAND,MobSpawnType.NATURAL,MobSpawnType.SPAWNER,MobSpawnType.TRIAL_SPAWNER)){
            var zombie=EntityType.ZOMBIE.create(w);
            zombie.setPos(SITE.getCenter());
            EventHooks.finalizeMobSpawn(zombie,w,w.getCurrentDifficultyAt(SITE),why,null);
            boolean added=w.addFreshEntity(zombie);
            boolean hit=zombie.hurt(w.damageSources().playerAttack(a),2);
            row("xpSource","reason",why.name(),"active",SkillEffects.bonus(a,13),"added",added,"hit",hit,
                    "credited",zombie.getLastDamageSource()!=null && zombie.getLastDamageSource().getEntity()==a);
            row("xp","reason",why.name(),"base",10,"drop",EventHooks.getExperienceDrop(zombie,a,10),
                    "other",EventHooks.getExperienceDrop(zombie,c,10),
                    "tagged",zombie.getPersistentData().getBoolean("frost_skill_spawner"));
            zombie.discard();
        }
    }
    void ranged() throws Exception {
        for(var p:List.of(b,a)){
            p.ready();
            p.held(Items.BOW);
            p.setYRot(0);
            p.setXRot(0);
            var bow=p.getMainHandItem();
            int charge=EventHooks.onArrowLoose(bow,w,p,10,true);
            int wrong=EventHooks.onArrowLoose(new ItemStack(Items.CROSSBOW),w,p,10,true);
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,8));
            begin("bow-"+ranks(p)[5]);
            Items.BOW.releaseUsing(bow,w,p,bow.getUseDuration(p)-10);
            trace();
            var arrows=w.getEntitiesOfClass(Arrow.class,p.getBoundingBox().inflate(3),x->x.getOwner()==p);
            double speed=arrows.isEmpty()?0:arrows.getFirst().getDeltaMovement().length();
            arrows.forEach(Entity::discard);
            int left=p.getOffhandItem().getCount();
            p.held(Items.CROSSBOW);
            var cross=p.getMainHandItem();
            int draw=CrossbowItem.getChargeDuration(cross,p);
            cross.set(DataComponents.CHARGED_PROJECTILES,
                    net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            begin("crossbow-"+ranks(p)[5]);
            ((CrossbowItem)Items.CROSSBOW).performShooting(w,p,InteractionHand.MAIN_HAND,cross,3.15f,0,null);
            trace();
            var bolts=w.getEntitiesOfClass(Arrow.class,p.getBoundingBox().inflate(3),x->x.getOwner()==p);
            bolts.forEach(Entity::discard);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            row("ranged","rank",ranks(p)[5],"input",10,"charge",charge,"speed",speed,"arrows",arrows.size(),
                    "consumed",8-left,"otherEvent",wrong,"crossbowDraw",draw,"bolts",bolts.size());
        }
    }
    void setSword(Guest p,Item item) {
        p.held(item);
        // A fake has no inventory tick, so refresh the vanilla hand modifiers now.
        p.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND,(attribute,modifier)->{
            var inst=p.getAttribute(attribute);
            if(inst==null)return;
            inst.removeModifier(modifier.id());
            inst.addTransientModifier(modifier);
        });
    }
    void swing() throws Exception {
        Object current=field("groundwork.Integrated","current");
        var store=field(current,"store");
        var root=(CompoundTag)call(store,"view",NONE);
        var list=root.getCompound("pacts");
        var original=list.copy();
        boolean existed=root.contains("pacts");
        var pact=new CompoundTag();
        pact.putString("a",a.getStringUUID());
        pact.putString("b",b.getStringUUID());
        pact.putLong("until",Long.MAX_VALUE);
        list.put("qa-only",pact);
        root.put("pacts",list);
        try{
            a.setPos(SITE.getBottomCenter());
            b.setPos(a.position().add(.65,0,1.8));
            c.setPos(a.position().add(-.65,0,1.8));
            var enemy=EntityType.COW.create(w);
            enemy.setPos(a.position().add(0,0,1.8));
            enemy.setNoAi(true);
            w.addFreshEntity(enemy);
            setSword(a,Items.DIAMOND_SWORD);
            a.setYRot(0);
            a.setXRot(0);
            for(int rank=0;rank<=1;rank++){
                ranks(a)[11]=rank;
                a.ready();b.ready();c.ready();
                enemy.setHealth(enemy.getMaxHealth());
                enemy.invulnerableTime=0;
                enemy.setDeltaMovement(Vec3.ZERO);
                begin("sword-"+rank);
                a.attack(enemy);
                trace();
                row("sweep","rank",rank,"paired",groundwork.SkillBridge.paired(a,b),
                        "primary",enemy.getMaxHealth()-enemy.getHealth(),"ally",20-b.getHealth(),
                        "other",20-c.getHealth(),"allyMotion",b.getDeltaMovement().length());
            }
            enemy.discard();
            a.ready();b.ready();c.ready();
            begin("direct-ally");
            a.attack(b);
            trace();
            row("direct","ally",20-b.getHealth());
        } finally{
            if(existed)root.put("pacts",original);else root.remove("pacts");
        }
    }

    void automation() throws Exception {
        var owner=a;
        var pos=SITE.north(3);
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:deployer"));
        w.setBlock(pos,block.defaultBlockState(),3);
        var machine=w.getBlockEntity(pos);
        CompoundTag tag=machine.saveWithoutMetadata(w.registryAccess());
        tag.putUUID("Owner",owner.getUUID());
        machine.loadWithComponents(tag,w.registryAccess());
        call(machine,"initialize",NONE);
        var d=(ServerPlayer)call(machine,"getPlayer",NONE);
        d.setPos(Vec3.atCenterOf(pos));
        var logs=Blocks.SPRUCE_LOG.defaultBlockState();
        d.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_AXE));
        max(owner);
        int fakeBonus=SkillEffects.bonus(d,8);
        var ownerRanks=new ArrayList<Integer>();
        var fakeRanks=new ArrayList<Integer>();
        for(int i=0;i<caps.length;i++){
            ownerRanks.add(SkillEffects.level(owner,i));
            fakeRanks.add(SkillEffects.level(d,i));
        }
        row("owner","levels",ownerRanks,"machine",fakeRanks,"luck",
                groundwork.SkillBridge.value(d,15),"ownerLuck",groundwork.SkillBridge.value(owner,15));
        var dummy=EntityType.COW.create(w);
        dummy.setPos(b.position());
        dummy.hurt(w.damageSources().playerAttack(d),1);
        row("create","type",d.getClass().getSimpleName(),"gameMode",d.gameMode.getGameModeForPlayer().getName(),
            "fake",d.isFakePlayer(),"active",call(DATA,"active",SP,d),"ownerId",owner.getUUID().equals(d.getUUID()),
            "ownerBonus",SkillEffects.bonus(owner,8),"machineBonus",fakeBonus,
            "axeSpeed",EventHooks.getBreakSpeed(d,logs,10,d.blockPosition()),
            "machineXp",EventHooks.getExperienceDrop(dummy,d,10));
        w.removeBlock(pos,false);
        dummy.discard();

        var backpack=BuiltInRegistries.ITEM.get(ResourceLocation.parse("travelersbackpack:standard"));
        var pack=new ItemStack(backpack);
        var book=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostwar:northern_atlas"));
        var atlas=new ItemStack(book);
        com.tiviacz.travelersbackpack.inventory.BackpackWrapper.initializeSize(pack);
        var wrap=com.tiviacz.travelersbackpack.inventory.BackpackWrapper.fromStack(pack);
        var slots=wrap.getStorage();
        int remaining=slots.insertItem(0,atlas,false).getCount();
        a.setItemInHand(InteractionHand.MAIN_HAND,pack);
        a.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        boolean nested=(boolean)call(ATLAS,"holdingAtlas",SP,a);
        var saved=ItemStack.parseOptional(w.registryAccess(),(CompoundTag)pack.save(w.registryAccess()));
        var copy=com.tiviacz.travelersbackpack.inventory.BackpackWrapper.fromStack(saved);
        var first=copy.getStorage().extractItem(0,1,false);
        var second=copy.getStorage().extractItem(0,1,false);
        a.setItemInHand(InteractionHand.MAIN_HAND,first);
        row("backpack","size",slots.getSlots(),"rejected",remaining,"nestedUse",nested,
            "saved",first.is(book),"inHand",call(ATLAS,"holdingAtlas",SP,a),
            "second",second.getCount(),"rank",SkillEffects.level(a,0),"other",SkillEffects.level(b,0));
    }

    void vanillaExtras() {
        var pos=a.blockPosition().west();
        w.setBlock(pos,Blocks.OAK_LOG.defaultBlockState(),3);
        begin("block");
        var click=new PlayerInteractEvent.LeftClickBlock(a,pos,Direction.UP,PlayerInteractEvent.LeftClickBlock.Action.START);
        NeoForge.EVENT_BUS.post(click);
        trace();
        row("mining","cancelled",click.isCanceled(),"block",click.getUseBlock().toString());
        w.removeBlock(pos,false);
        var stealth=net.minecraft.world.effect.MobEffects.INVISIBILITY;
        var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        a.addEffect(new net.minecraft.world.effect.MobEffectInstance(stealth,100,0));
        a.addEffect(new net.minecraft.world.effect.MobEffectInstance(slow,100,0));
        a.updateEffects();
        double visible=a.getVisibilityPercent(b);
        a.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
        a.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
        a.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
        a.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
        double armored=a.getVisibilityPercent(b);
        boolean beforeMilk=a.isInvisible();
        Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET),w,a);
        row("alchemy","wasInvisible",beforeMilk,"visibilityBare",visible,"visibilityArmored",armored,
                "invisibleAfterMilk",a.hasEffect(stealth),"slowAfterMilk",a.hasEffect(slow),
                "scoutAfterMilk",SkillEffects.bonus(a,0));
        for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))
            a.setItemSlot(slot,ItemStack.EMPTY);
    }

    void crafting(){
        var namespaces=Set.of("frostbases","create","ars_nouveau","tacz","securitycraft","betterbrewing",
                "simplyswords","frostwar","windswept","travelersbackpack","minecraft","curios");
        var counts=new TreeMap<String,Integer>();
        var recipes=new TreeMap<String,Integer>();
        var gates=new TreeMap<String,Integer>();
        for(var item:BuiltInRegistries.ITEM.keySet()){
            if(namespaces.contains(item.getNamespace()))counts.merge(item.getNamespace(),1,Integer::sum);
        }
        var checks=Set.of("minecraft:blaze_rod","minecraft:blaze_powder","minecraft:nether_wart",
                "minecraft:netherite_ingot","minecraft:ancient_debris","minecraft:shulker_shell",
                "minecraft:dragon_breath","minecraft:chorus_fruit","minecraft:nether_star");
        var examples=new TreeMap<String,List<String>>();
        for(var recipe:w.getServer().getRecipeManager().getRecipes()){
            String namespace=recipe.id().getNamespace();
            if(!namespaces.contains(namespace))continue;
            recipes.merge(namespace,1,Integer::sum);
            for(var ingredient:recipe.value().getIngredients()){
                var items=ingredient.getItems();
                if(items.length>0&&Arrays.stream(items).allMatch(it->checks.contains(
                        BuiltInRegistries.ITEM.getKey(it.getItem()).toString()))){
                    gates.merge(namespace,1,Integer::sum);
                    var sample=examples.computeIfAbsent(namespace,k->new ArrayList<>());
                    if(sample.size()<3)sample.add(recipe.id().getPath()+" / "+BuiltInRegistries.ITEM.getKey(items[0].getItem()));
                    break;
                }
            }
        }
        row("registry","items",counts,"recipes",recipes,"gatedIngredients",gates,"examples",examples);
    }
    void brew(){
        var brewing=w.potionBrewing();
        var awkward=net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                net.minecraft.world.item.alchemy.Potions.AWKWARD);
        for(var item:List.of(Items.SUGAR,Items.AMETHYST_SHARD,Items.BLAZE_POWDER)){
            var stack=new ItemStack(item);
            boolean valid=brewing.hasMix(awkward,stack);
            var result=brewing.mix(stack,awkward.copy());
            var effects=new ArrayList<String>();
            var contents=result.get(DataComponents.POTION_CONTENTS);
            if(contents!=null)contents.forEachEffect(e->effects.add(e.getEffect().getRegisteredName()));
            row("brew","item",BuiltInRegistries.ITEM.getKey(item).toString(),"valid",valid,"effects",effects);
        }
        var slow=net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                net.minecraft.world.item.alchemy.Potions.SLOW_FALLING);
        row("levitate","requiresShell",brewing.hasMix(slow,new ItemStack(Items.SHULKER_SHELL)));
    }
    void defenses(){
        var q=SITE.north(3);
        a.held(Items.DIAMOND_PICKAXE);
        for(var id:List.of("minecraft:stone","frostbases:composite","frostbases:battery","frostbases:generator",
                "create:mechanical_press","securitycraft:reinforced_stone","securitycraft:keypad","securitycraft:sentry")){
            var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            if(block==Blocks.AIR)continue;
            w.setBlock(q,block.defaultBlockState(),3);
            var state=w.getBlockState(q);
            var be=w.getBlockEntity(q);
            var left=new PlayerInteractEvent.LeftClickBlock(a,q,Direction.UP,PlayerInteractEvent.LeftClickBlock.Action.START);
            NeoForge.EVENT_BUS.post(left);
            var fe=new ArrayList<String>();
            for(var face:Direction.values())
                if(w.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,q,face)!=null)
                    fe.add(face.getName());
            row("defense","block",id,"placed",state.is(block),"hardness",state.getDestroySpeed(w,q),
                    "solid",state.isCollisionShapeFullBlock(w,q),"fe",fe,
                    "component",be!=null?be.getClass().getSimpleName():"-","clickCancelled",left.isCanceled());
            w.removeBlock(q,false);
        }
    }

    void campaign() throws Exception {
        // Only inside an empty QA world. Exercise the real read paths with two synthetic credits
        // and a temporary paused flag on the same thread. Neither fixture reaches the next tick.
        var state=field("groundwork.Integrated","current");
        var arena=field(state,"arena");
        var root=(CompoundTag)call(field(state,"store"),"view",NONE);
        var key="skillLuckyPoints";
        var points=root.getCompound(key);
        boolean existed=root.contains(key);
        var original=points.copy();
        boolean paused=(boolean)field(arena,"paused");
        if(paused||groundwork.SkillBridge.paused(a))throw new IllegalStateException("Start while idle");
        Arrays.fill(ranks(a),0);
        ((Set<String>)field(skills(a),"quests")).clear();
        Handover.set(skills(a),"seen",0);
        Handover.set(skills(a),"legacySpent",0);
        try{
            points.putInt(a.getStringUUID(),2);
            root.put(key,points);
            int before=Handover.balance(this,a);
            int neighbor=groundwork.SkillBridge.luckyPoints(b);
            boolean valid=buy(a,5,0);
            Handover.set(arena,"paused",true);
            boolean frozen=groundwork.SkillBridge.paused(a);
            boolean accepted=buy(a,0,0);
            int buff=SkillEffects.bonus(a,5);
            int arrow=EventHooks.onArrowLoose(new ItemStack(Items.BOW),w,a,20,true);
            Handover.set(arena,"paused",false);
            int normal=EventHooks.onArrowLoose(new ItemStack(Items.BOW),w,a,20,true);
            int restored=SkillEffects.bonus(a,5);
            a.setHealth(0);
            boolean down=active(a);
            boolean paid=buy(a,0,0);
            int dead=SkillEffects.bonus(a,5);
            a.ready();
            row("campaign","balance",before,"neighbor",neighbor,"buy",valid,"frozen",frozen,
                    "pauseBuy",accepted,"pauseBonus",buff,"pausedArrow",arrow,"normalArrow",normal,
                    "restored",restored,"deadActive",down,"deadBuy",paid,"deadBonus",dead,
                    "remaining",Handover.balance(this,a),"recovered",SkillEffects.bonus(a,5));
        } finally{
            Handover.set(arena,"paused",paused);
            if(existed)root.put(key,original);else root.remove(key);
            clear(a);
        }
    }

    void points()throws Exception{
        Object[] defs=(Object[])field("northatlas.QuestDef","ALL");
        Object ledger=construct(DATA,NONE);
        Object page=call(ledger,"player",SP,b);
        int expected=0,accepted=0,duplicates=0;
        var signature=new Class[]{page.getClass(),defs[0].getClass()};
        for(var def:defs){
            int points=(int)call(def,"points",NONE);
            if(points==0)continue;
            expected+=points;
            if((boolean)call(ledger,"recordQuest",signature,page,def))accepted++;
            if((boolean)call(ledger,"recordQuest",signature,page,def))duplicates++;
        }
        row("quests","total",defs.length,"paying",accepted,"expected",expected,"duplicates",duplicates,
                "granted",call(page,"points",new Class[]{int.class},0));
    }

    void suite() throws Exception {
        outsideCombat();protection();work();
        luck();experience();ranged();swing();
        automation();vanillaExtras();
        points();crafting();brew();defenses();
        // CASES
    }
}
