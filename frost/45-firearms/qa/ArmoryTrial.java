package fw.aware;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import com.tacz.guns.api.*;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.inventory.GunSmithTableMenu;
import com.tacz.guns.resource.pojo.data.gun.*;
import com.tacz.guns.util.AttachmentDataUtils;
import com.tacz.guns.util.HitboxHelper;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid="frosteye")
public final class ArmoryTrial {
    static final String MODE=System.getProperty("fw.armory","");
    static final StringBuilder trace=new StringBuilder();
    static final TreeSet<String> parts=new TreeSet<>();
    static int tick,pass,fail;
    static boolean done;
    static ServerLevel level;
    static MinecraftServer server;
    static JsonObject cfg,guns;
    static int counter;
    static void expect(boolean ok, String key, Object state) {
        if(ok)pass++;else fail++;
        trace.append(ok?"OK ":"FAIL ").append(key).append(" = ").append(state).append('\n');
    }
    static void finish() {
        done=true;trace.append("TOTAL pass="+pass+" fail="+fail+"\n");
        try {Files.writeString(Path.of(System.getProperty("fw.summary")),trace);} catch(Exception e){throw new RuntimeException(e);}
    }
    static ServerPlayer actor(int number,double x,double z) throws Exception {
        var profile=new GameProfile(UUID.nameUUIDFromBytes(("R8-armory-"+number).getBytes()),"Armory"+number);
        var cookie=CommonListenerCookie.createInitial(profile,false);
        var p=new ServerPlayer(server,level,profile,cookie.clientInformation());
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p,cookie) {
            public void send(Packet<?> packet,PacketSendListener callback){}
            public void send(Packet<?> packet){}
        };
        p.moveTo(x,124,z,0,0);level.addNewPlayer(p);p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.setOnGround(true);p.getFoodData().setFoodLevel(13);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(160);p.setHealth(160);
        return p;
    }
    static ResourceLocation id(String key) {return ResourceLocation.parse("tacz:"+key);}
    static List<String> list(JsonObject obj,String key) {
        return obj.getAsJsonArray(key).asList().stream().map(JsonElement::getAsString).toList();
    }
    static ItemStack part(String key) {return AttachmentItemBuilder.create().setId(id(key)).build();}
    static GunData data(String key) {return TimelessAPI.getCommonGunIndex(id(key)).orElseThrow().getGunData();}
    static ItemStack gun(String key,FireMode mode,boolean equipped,boolean loaded) {
        var d=data(key);boolean chambered=d.getBolt()!=Bolt.OPEN_BOLT;
        var item=GunItemBuilder.create().setId(id(key))
           .putAllVirtualAttachment(com.tacz.guns.util.DefaultGunAttachments.defaults(id(key)))
           .setAmmoCount(loaded?d.getAmmoAmount()-(chambered?1:0):0)
           .setAmmoInBarrel(loaded&&chambered).setFireMode(mode).build(level.registryAccess());
        if(equipped)for(String i:list(guns.getAsJsonObject(key),"kit")) {
            ((IGun)item.getItem()).installAttachment(level.registryAccess(),item,part(i));
        }
        if(loaded)((IGun)item.getItem()).setCurrentAmmoCount(item,AttachmentDataUtils.getAmmoCountWithAttachment(item,d)-(chambered?1:0));
        return item;
    }
    static String label(ItemStack s) {
        if(s.getItem() instanceof IGun g)return "gun/"+g.getGunId(s).getPath();
        if(s.getItem() instanceof IAmmo a)return "ammo/"+a.getAmmoId(s).getPath();
        if(s.getItem() instanceof IAttachment p)return "attachments/"+p.getAttachmentId(s).getPath();
        return s.getItem().toString();
    }
    static void craft(ServerPlayer player, String table, String key, boolean pay, int expected){
        var bag=player.getInventory();bag.clearContent();
        if(pay) {
            int slot=9;
            for(var material:List.of(Items.IRON_INGOT,Items.COPPER_INGOT,Items.GOLD_INGOT,Items.LAPIS_LAZULI,
                    Items.DIAMOND,Items.GLASS,Items.REDSTONE,Items.LEATHER,Items.AMETHYST_SHARD,Items.QUARTZ,
                    Items.IRON_NUGGET,Items.SPRUCE_LOG,Items.GUNPOWDER))
                bag.setItem(slot++,new ItemStack(material,64));
        }
        int before=0,after=0,n=0;
        for(int i=9;i<36;i++)before+=bag.getItem(i).getCount();
        var menu=new GunSmithTableMenu(3,bag,id(table));
        boolean visible=menu.canSelectRecipe(id(key),level.getRecipeManager());
        var area=new AABB(player.blockPosition()).inflate(4);
        var beforeItems=Set.copyOf(level.getEntitiesOfClass(ItemEntity.class,area));
        menu.doCraft(id(key),player);
        var drops=level.getEntitiesOfClass(ItemEntity.class,area,it->!beforeItems.contains(it));
        for(var e:drops) {
            n+=label(e.getItem()).equals(key)?e.getItem().getCount():-1000;
            if(e.getItem().getItem() instanceof IGun)checkProducedGun(e.getItem());
            e.discard();
        }
        for(int i=0;i<36;i++){
            var item=bag.getItem(i);
            if(label(item).equals(key)){
                n+=item.getCount();
                if(item.getItem() instanceof IGun)checkProducedGun(item);
            }
            else after+=item.getCount();
        }
        expect(visible==(expected>0)&&n==(pay?expected:0)&&(expected>0&&pay?before>after:before==after),
            "craft "+table+" "+key+" paid="+pay,"menu="+visible+" received="+n+" cost="+(before-after));
        bag.clearContent();
    }
    static void checkProducedGun(ItemStack stack) {
        var gun=(IGun)stack.getItem();
        String key=gun.getGunId(stack).getPath();
        com.tacz.guns.util.DefaultGunAttachments.defaults(id(key)).forEach((slot,part)->
            expect(part.equals(gun.getAttachmentId(stack,slot)),"factory "+key+" "+slot,gun.getAttachmentId(stack,slot)));
        expect(data(key).getFireModeSet().contains(gun.getFireMode(stack))&&!gun.hasAttachmentLock(stack),
            "crafted gun "+key,gun.getFireMode(stack)+" locked="+gun.hasAttachmentLock(stack));
    }
    static void export(String kind,String name,ItemStack item) throws Exception {
        var reg=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var id=reg.getKey(item.getItem());
        if(kind.equals("gun")) {
            // Empty factory guns fit the chat limit even with an OEM stock. Keep the correct fire mode.
            var nbt=item.get(DataComponents.CUSTOM_DATA).copyTag();
            nbt.remove("GunCurrentAmmoCount");nbt.remove("HasBulletInBarrel");
            item.set(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(nbt));
        }
        var custom=item.has(DataComponents.CUSTOM_DATA)?"[custom_data="+item.get(DataComponents.CUSTOM_DATA).copyTag()+"]":"";
        var value=id+custom;
        var parser=new net.minecraft.commands.arguments.item.ItemParser(level.registryAccess());
        var input=new com.mojang.brigadier.StringReader(value);
        var parsed=parser.parse(input);
        var decoded=new ItemStack(parsed.item(),item.getCount(),parsed.components());
        var line="give @s "+value+" "+item.getCount();
        expect(!input.canRead()&&ItemStack.isSameItemSameComponents(item,decoded)&&(kind.equals("kit")||line.length()<256),
            "item command "+kind+"/"+name,line.length());
        if(kind.equals("gun")){
            var api=(IGun)decoded.getItem();var def=com.tacz.guns.util.DefaultGunAttachments.defaults(id(name));
            expect(api.getCurrentAmmoCount(decoded)==0&&!api.hasBulletInBarrel(decoded)&&
                api.getFireMode(decoded)==data(name).getFireModeSet().getFirst()&&
                def.entrySet().stream().allMatch(e->api.getAttachmentId(decoded,e.getKey()).equals(e.getValue())),
                "chat factory "+name,api.getFireMode(decoded));
        }
        trace.append("ITEM ").append(kind).append('/').append(name).append(' ').append(line).append('\n');
    }
    static ItemStack grid(int width, int height, ItemStack... items) {
        var input=CraftingInput.of(width,height,Arrays.asList(items));
        var pick=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,level).orElseThrow();
        return pick.value().assemble(input,level.registryAccess());
    }
    static void catalog() throws Exception {
        var actual=new TreeSet<String>();
        for(var e:TimelessAPI.getAllCommonGunIndex())actual.add(e.getKey().getPath());
        expect(actual.equals(guns.keySet()),"12 gun ids",actual);
        var rounds=cfg.getAsJsonObject("ammo_batches");actual.clear();
        for(var e:TimelessAPI.getAllCommonAmmoIndex())actual.add(e.getKey().getPath());
        expect(actual.equals(rounds.keySet()),"5 calibres",actual);
        actual.clear();
        for(var e:TimelessAPI.getAllCommonAttachmentIndex())
            if(!e.getKey().getPath().startsWith("oem_"))actual.add(e.getKey().getPath());
        expect(actual.equals(parts),"20 non-OEM attachments",actual);
        var buyer=actor(99,168.5,168.5);
        var recipes=level.getRecipeManager();
        var benches=List.of("gun_smith_table","ammo_workbench","attachment_workbench");
        expect(recipes.byKey(ResourceLocation.parse("northatlas:parts_bench")).isPresent(),"station fallback",recipes.byKey(id("attachment_workbench")).isPresent());
        var grid=CraftingInput.of(3,3,List.of(Items.GLASS,Items.REDSTONE_TORCH,Items.GLASS,
            Items.IRON_INGOT,Items.AIR,Items.IRON_INGOT,Items.GLASS,Items.CHEST,Items.GLASS)
                .stream().map(t->t==Items.AIR?ItemStack.EMPTY:new ItemStack(t)).toList());
        var recipe=recipes.getRecipeFor(RecipeType.CRAFTING,grid,level).orElseThrow();
        var bench=recipe.value().assemble(grid,level.registryAccess());
        expect(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(bench.getItem()).equals(id("workbench_c"))&&
            bench.has(DataComponents.CUSTOM_DATA)&&bench.get(DataComponents.CUSTOM_DATA).copyTag().getString("BlockId").equals("tacz:attachment_workbench"),
            "assembled parts station",bench+" "+recipe.id());
        var pl=new ItemStack(Items.SPRUCE_PLANKS);var log=new ItemStack(Items.SPRUCE_LOG);
        var iron=new ItemStack(Items.IRON_INGOT);var copper=new ItemStack(Items.COPPER_INGOT);
        var box=grid(3,3,pl,iron,pl,pl,ItemStack.EMPTY,pl,pl,pl,pl);
        var ammoTable=grid(2,2,copper,copper,iron,box);
        var gunTable=grid(3,3,log,log,log,iron,new ItemStack(Items.IRON_BLOCK),iron,iron,ItemStack.EMPTY,iron);
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        expect(registry.getKey(box.getItem()).equals(id("ammo_box"))&&registry.getKey(ammoTable.getItem()).equals(id("workbench_a"))&&
            ammoTable.get(DataComponents.CUSTOM_DATA).copyTag().getString("BlockId").equals("tacz:ammo_workbench"),
            "assembled ammo station",box+" => "+ammoTable);
        expect(registry.getKey(gunTable.getItem()).equals(id("gun_smith_table")),"assembled gun station",gunTable);
        export("bench","gun_smith_table",gunTable);
        export("bench","ammo_workbench",ammoTable);
        export("bench","attachment_workbench",bench);
        for(var e:rounds.entrySet())export("ammo",e.getKey(),AmmoItemBuilder.create().setId(id(e.getKey())).setCount(e.getValue().getAsInt()).build());
        for(String addon:parts)export("part",addon,part(addon));
        expect(recipes.byKey(id("gun_smith_table")).isPresent()&&recipes.byKey(id("ammo_workbench")).isPresent(),"standard benches",true);
        var keys=new TreeSet<String>();
        for(var r:recipes.getRecipes())if(r.value() instanceof GunSmithTableRecipe)keys.add(r.id().getPath());
        var wanted=new TreeMap<String,Integer>();
        guns.keySet().forEach(k->wanted.put("gun/"+k,1));
        rounds.entrySet().forEach(e->wanted.put("ammo/"+e.getKey(),e.getValue().getAsInt()));
        parts.forEach(k->wanted.put("attachments/"+k,1));
        expect(keys.equals(wanted.keySet()),"exactly 37 recipes",keys);
        for(var row:wanted.entrySet()){
            var k=row.getKey();String correct=benches.get(k.startsWith("gun/")?0:k.startsWith("ammo/")?1:2);
            for(String unit:benches)craft(buyer,unit,k,true,unit.equals(correct)?row.getValue():0);
            craft(buyer,correct,k,false,row.getValue());
        }
        for(String invalid:List.of("gun/m107","gun/rpg7","ammo/50bmg","attachments/ammo_mod_he"))
            for(String unit:benches)craft(buyer,unit,invalid,true,0);
        for(String name:guns.keySet()){
            JsonObject info=guns.getAsJsonObject(name);
            var allowed=new HashSet<>(list(info,"kit"));allowed.addAll(list(info,"options"));
            var item=gun(name,data(name).getFireModeSet().getFirst(),false,false);
            var api=(IGun)item.getItem();var d=data(name);
            expect(d.getAmmoId().equals(id(info.get("ammo").getAsString())),"ammo "+name,d.getAmmoId());
            expect(d.getFireModeSet().stream().map(f->f.name().toLowerCase(Locale.ROOT)).toList().equals(list(info,"modes")),"modes "+name,d.getFireModeSet());
            for(String part:parts) {
                ItemStack addon=part(part);var slot=((IAttachment)addon.getItem()).getType(addon);
                boolean pass=api.allowAttachment(item,addon)&&api.allowAttachmentType(item,slot);
                expect(pass==allowed.contains(part),"fit "+name+"/"+part,pass);
                if(!pass)continue;
                var copy=item.copy();
                api.installAttachment(level.registryAccess(),copy,addon);
                var serialized=ItemStack.parseOptional(level.registryAccess(),(net.minecraft.nbt.CompoundTag)copy.save(level.registryAccess()));
                expect(api.getAttachmentId(serialized,slot).equals(id(part)),"install/save "+name+"/"+part,api.getAttachmentId(serialized,slot));
                if(part.contains("extended_mag"))
                    expect(AttachmentDataUtils.getAmmoCountWithAttachment(serialized,d)==d.getExtendedMagAmmoAmount()[0],"capacity "+name,AttachmentDataUtils.getAmmoCountWithAttachment(serialized,d));
                api.unloadAttachment(level.registryAccess(),serialized,slot);
                expect(!id(part).equals(api.getAttachmentId(serialized,slot)),"unmount "+name+"/"+part,api.getAttachmentId(serialized,slot));
            }
            var fitted=gun(name,d.getFireModeSet().getFirst(),true,true);
            export("gun",name,gun(name,d.getFireModeSet().getFirst(),false,false));
            export("kit",name,fitted);
            for(String accessory:list(info,"kit")) {
                var part=part(accessory);var slot=((IAttachment)part.getItem()).getType(part);
                expect(id(accessory).equals(api.getAttachmentId(fitted,slot)),"kit "+name+"/"+accessory,api.getAttachmentId(fitted,slot));
            }
        }
        buyer.discard();
    }

    static void setup() throws Exception {
        level=server.overworld();level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,server);
        try(var in=ArmoryTrial.class.getResourceAsStream("/r8-fixture.json")){
            cfg=JsonParser.parseReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        guns=cfg.getAsJsonObject("guns");
        for(String name:guns.keySet()){
            var g=guns.getAsJsonObject(name);parts.addAll(list(g,"kit"));parts.addAll(list(g,"options"));
        }
        level.setChunkForced(10,10,true);level.getChunk(10,10);
        for(var e:level.getEntitiesOfClass(ItemEntity.class,new AABB(160,0,160,176,160,176)))e.discard();
    }
    @SubscribeEvent public static void onTick(ServerTickEvent.Post e) {
        if(done||MODE.isBlank()||!e.getServer().isDedicatedServer())return;
        try{
            server=e.getServer();tick++;
            if(tick==16)setup();
            if(tick==60&&MODE.equals("catalog")){catalog();finish();}
            if(tick>16&&!done&&!MODE.equals("catalog"))range();
        }catch(Throwable bad){bad.printStackTrace();expect(false,"exception",bad);finish();}
    }
    static final List<Lane> lanes=new ArrayList<>();
    static final String[] tests={"bare","kit","shield","wall","iron","near","far","semi","burst","pace","refill","approach","head","wrong_ammo"};
    static int step=-1,frame=0;
    @SubscribeEvent public static void onSpawn(EntityJoinLevelEvent e){
        if(!done&&e.getEntity() instanceof EntityKineticBullet b){
            for(var lane:lanes)if(lane.a==b.getOwner())lane.spawned++;
        }
    }
    @SubscribeEvent public static void onFire(GunFireEvent e){
        if(!done)for(var lane:lanes)if(lane.a==e.getShooter())lane.timing.add(frame);
    }
    static class Lane {
        final ServerPlayer a,b;
        final double x;
        final double z=168.5;
        final String key;
        final GunData d;
        final IGunOperator op;
        final JsonObject spec;
        final ArrayList<Integer> timing=new ArrayList<>();
        ItemStack weapon,ammo;
        IGun api;
        FireMode mode;
        int initial,spawned,threshold,reserve;
        double distance;
        float pitch;
        String what;
        boolean skip;
        ShootResult result;
        Lane(int i,String name)throws Exception{
            x=168.5+5*i;key=name;
            a=actor(i*2,x,z);b=actor(i*2+1,x,z+3);
            d=data(name);spec=guns.getAsJsonObject(name);
            op=IGunOperator.fromLivingEntity(a);
        }
        void locate(){
            pitch=(float)Math.toDegrees(Math.atan2("head".equals(what)?.018:.72,distance));
            a.setPos(x,124,z);a.setYRot(0);a.setYHeadRot(0);a.setXRot(pitch);
            b.setPos(x,124,z+distance);b.setYRot(180);b.setYHeadRot(180);b.setXRot(0);
            for(ServerPlayer p:List.of(a,b)){p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);}
            HitboxHelper.onPlayerTick(b);
        }
        int rounds(){return api.getCurrentAmmoCount(weapon)+(api.hasBulletInBarrel(weapon)?1:0);}
        void reset(String current){
            what=current;skip=false;result=null;timing.clear();spawned=0;threshold=-1;
            distance=switch(what){case "near","approach"->10;case "far"->25;default->3;};
            mode=switch(what){case "semi"->FireMode.SEMI;case "burst"->FireMode.BURST;default->d.getFireModeSet().getFirst();};
            boolean refill=what.equals("refill")||what.equals("wrong_ammo");
            a.stopUsingItem();b.stopUsingItem();
            a.getInventory().clearContent();b.getInventory().clearContent();
            for(var p:List.of(a,b)){p.setHealth(160);p.invulnerableTime=0;p.hurtTime=0;p.removeAllEffects();p.getFoodData().setFoodLevel(13);}
            locate();
            for(int y=124;y<=126;y++)for(int dx=-1;dx<=1;dx++)
                level.setBlock(BlockPos.containing(x+dx,y,z+1), (what.equals("wall")?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
            if(!d.getFireModeSet().contains(mode)){skip=true;return;}
            if(what.equals("shield")){
                b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHIELD));
                b.startUsingItem(InteractionHand.MAIN_HAND);
            }else if(what.equals("iron")){
                b.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                b.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                b.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
                b.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            }
            weapon=gun(key,mode,!what.equals("bare"),!refill);
            api=(IGun)weapon.getItem();initial=rounds();
            var ammoId=what.equals("wrong_ammo")?id(d.getAmmoId().equals(id("9mm"))?"12g":"9mm"):d.getAmmoId();
            reserve=Set.of("12g","792x57").contains(ammoId.getPath())?36:56;
            ammo=AmmoItemBuilder.create().setId(ammoId).setCount(reserve).build();
            a.setItemInHand(InteractionHand.MAIN_HAND,weapon);a.getInventory().setItem(10,ammo);
            op.initialData();op.draw(a::getMainHandItem);
        }
        void cycle(){
            if(!skip&&what.equals("approach")&&frame>=30)distance=Math.max(2.8,10-(frame-30)*.28);
            locate();a.doTick();b.doTick();locate();
            if(skip)return;
            if(frame==15&&!what.equals("refill")&&!what.equals("wrong_ammo"))op.aim(true);
            if(what.equals("refill")||what.equals("wrong_ammo")){
                if(frame==30)op.reload();
                if(frame==181&&d.getBolt()==Bolt.MANUAL_ACTION&&!api.hasBulletInBarrel(weapon))op.bolt();
                if(frame==217)result=op.shoot(()->pitch,()->0f);
                return;
            }
            boolean pace=what.equals("pace"), moving=what.equals("approach");
            if(frame==30||(frame>30&&(pace&&frame<108&&timing.size()<12&&threshold<0||moving&&frame<56&&threshold<0))){
                if(d.getBolt()==Bolt.MANUAL_ACTION&&!api.hasBulletInBarrel(weapon)&&!op.getSynIsBolting())op.bolt();
                var res=op.shoot(()->pitch,()->0f);
                if(result==null||res==ShootResult.SUCCESS)result=res;
            }
            if(threshold==-1&&160-b.getHealth()>=19.998)threshold=frame-30;
        }
        void examine(){
            if(skip)return;
            var delta=160-b.getHealth();
            String row=what+"/"+key;
            String detail=String.format(Locale.ROOT,"mode=%s result=%s balance=%s/%s projectiles=%s HP=%.3f armor=%d shield=%s 20HP=%d ticks=%s",
                    mode,result,rounds(),ammo.getCount(),spawned,delta,b.getArmorValue(),b.isBlocking(),threshold,timing);
            boolean many=what.equals("pace")||what.equals("approach");
            int expected=mode==FireMode.BURST?3:1;
            int pellets=spec.has("pellets")?spec.get("pellets").getAsInt():1;
            if(what.equals("wrong_ammo")){
                expect(spawned==0&&rounds()==0&&ammo.getCount()==reserve&&result!=ShootResult.SUCCESS&&delta==0,row,detail);
                return;
            }
            boolean ok=spawned>0&&spawned%pellets==0&&result==ShootResult.SUCCESS;
            if(!many)ok&=spawned==pellets*expected;
            if(what.equals("refill")){
                ok&=ammo.getCount()<reserve&&rounds()+ammo.getCount()+spawned/pellets==reserve;
            }else ok&=(initial-rounds()==spawned/pellets);
            if(what.equals("wall")||what.equals("shield"))ok&=delta==0;
            if(what.equals("shield"))ok&=b.isBlocking();
            if(what.equals("iron"))ok&=b.getArmorValue()==15;
            if(!Set.of("wall","shield","near","far","approach").contains(what))ok&=delta>0;
            if(what.equals("kit")||what.equals("bare")){
                double nominal=spec.getAsJsonArray("falloff").get(0).getAsJsonArray().get(1).getAsDouble()*expected;
                ok&=delta<=nominal+.025&&(pellets>1||delta>=nominal-.025);
            }
            if(what.equals("pace"))ok&=spawned>=2*pellets;
            if(what.equals("head")){
                double cap=spec.getAsJsonArray("falloff").get(0).getAsJsonArray().get(1).getAsDouble()*expected*spec.get("head").getAsDouble();
                ok&=delta<=cap+.025&&delta<20&&(pellets>1||delta>=cap-.025);
            }
            expect(ok,row,detail);
        }
    }
    static void range()throws Exception {
        if(tick==17){
            for(int x=10;x<=14;x++)for(int z=10;z<=12;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
            for(int x=167;x<=225;x++)for(int z=167;z<=196;z++)
                level.setBlock(new BlockPos(x,123,z),Blocks.SNOW_BLOCK.defaultBlockState(),2);
        }
        if(tick<56)return;
        if(tick==56){
            for(var name:guns.keySet())lanes.add(new Lane(lanes.size(),name));
        }
        if(tick<136){
            for(var lane:lanes){lane.a.doTick();lane.b.doTick();}
            return;
        }
        if(frame==0){
            if(++step==tests.length){
                for(var lane:lanes){lane.a.discard();lane.b.discard();}
                for(int x=10;x<=14;x++)for(int z=10;z<=12;z++)level.setChunkForced(x,z,false);
                finish();return;
            }
            for(var lane:lanes)lane.reset(tests[step]);
        }
        for(var lane:lanes)lane.cycle();
        int cutoff=switch(tests[step]){
            case "refill","wrong_ammo"->239;case "pace"->125;case "approach"->76;default->53;
        };
        if(++frame>cutoff){
            for(var lane:lanes)lane.examine();
            System.out.println("R8 tested "+tests[step]+", pass "+pass+" fail "+fail);
            frame=0;
        }
    }
}
