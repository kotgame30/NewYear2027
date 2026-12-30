package fw.aware;

import com.google.gson.Gson;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.gun.FireMode;
import java.io.*;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Book numbers are R11's one-based chapter numbers. Stored identities use permanent keys. */
@EventBusSubscriber(modid="frosteye")
public final class NorthArms {
    static final String SPACE="winterforge",DATA="fw_forge",LEDGER="weapons11";
    static final int NOON=22;
    // Each price belongs to the rarity of the book, not to its position in the Atlas.
    // The same shard price is paid once per operation, including replacement.
    private record Price(int iron,int shards,int diamonds,int gold,int skills,int ranks){}
    private static final Price UNCOMMON=new Price(6,1,1,2,2,4), RARE=new Price(8,2,1,4,2,5),
        EPIC=new Price(10,3,2,4,3,6), LEGENDARY=new Price(12,4,2,6,3,7);
    record Plan(int id,String key,String name,String type,String style,double damage,double speed,String tone,String light,
                String extra,int count,String passive,String tip,String awakening,String plus,String lore){
        int color(){return Integer.parseInt(light,16);}
        int dark(){return Integer.parseInt(tone,16);}
        Chapters.Book book(){return Chapters.books[id-1];}
        private Price price(){
            return switch(book().kind()){
                case "uncommon" -> UNCOMMON;
                case "rare" -> RARE;
                case "epic" -> EPIC;
                case "legendary" -> LEGENDARY;
                default -> throw new IllegalStateException("Unknown forge rarity "+book().kind());
            };
        }
        int iron(){return price().iron();}
        int shards(){return price().shards();}
        int diamonds(){return price().diamonds();}
        int gold(){return price().gold();}
        // Never raise the entry threshold of a previously usable four-skill weapon.
        int need(){return Math.min(price().skills(),(book().nodes().length+1)/2);}
        int requiredRanks(){return Math.min(price().ranks(),maximum());}
        int maximum(){int n=0;for(var a:book().nodes())n+=a.cost().length;return n;}
        int training(int learned,int ranks){
            return learned<need()?0:ranks>=requiredRanks()?2:1;
        }
        Item focus(){return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(extra));}
        boolean gun(){return id==2||id==10||id==21;}
        ResourceLocation gunKey(){return ResourceLocation.fromNamespaceAndPath(SPACE,key);}
    }
    static Plan[] read(){
        try(var in=NorthArms.class.getResourceAsStream("/assets/frosteye/forge/plans.json")){
            var data=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(in),java.nio.charset.StandardCharsets.UTF_8),Plan[].class);
            if(data.length!=21)throw new IllegalStateException("R11 arsenal incomplete");
            for(int i=1;i<=21;i++)if(data[i-1].id!=i)throw new IllegalStateException("Unexpected class order");
            return data;
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static final Plan[] plans=read();
    static final Map<Integer,DeferredItem<? extends Item>> items=new LinkedHashMap<>();
    static final DeferredItem<Item> ruby=Pierce.ITEMS.register("forge_ruby",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    static Plan plan(int id){return plans[(id==NOON?11:id)-1];}
    static int primary(int id){return id==NOON?11:id;}
    static String key(int id){return id==NOON?"high_noon":plan(id).key;}
    static String name(int id){return id==NOON?"Полдень":id==11?"Полночь":plan(id).name;}
    static final class Blade extends SwordItem {
        final int index;
        Blade(int i,Item.Properties p){super(Tiers.DIAMOND,p);index=i;}
    }
    static final class Gate extends ShieldItem {Gate(Item.Properties p){super(p);}}
    static final class Hound extends CrossbowItem {Hound(Item.Properties p){super(p);}}
    static final class Starbow extends BowItem {Starbow(Item.Properties p){super(p);}}
    static Item make(int id){
        var a=plan(id);
        var p=new Item.Properties().rarity(Rarity.RARE).fireResistant().durability(id==5?1030:id==7||id==20?870:1490);
        return switch(id){
            case 5->new Gate(p);
            case 7->new Hound(p);
            case 20->new Starbow(p);
            default->new Blade(id,p.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,a.damage-1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,a.speed-4,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND).build()));
        };
    }
    static void init(IEventBus bus){
        Bindings.init();
        for(int i=1;i<=NOON;i++)if(!plan(i).gun()){
            int k=i;items.put(i,Pierce.ITEMS.register(key(i),()->make(k)));
        }
        NightRelics.tabs.register("winter_forge",()->CreativeModeTab.builder()
            .title(Component.literal("Северная кузница")).icon(()->new ItemStack(items.get(15).get()))
            .displayItems((ctx,tab)->{for(var p:items.values())tab.accept(p.get());tab.accept(ruby.get());}).build());
        bus.addListener(ForgeWire::register);
    }
    static int gunId(ResourceLocation n){
        if(n==null||!n.getNamespace().equals(SPACE))return 0;
        return switch(n.getPath()){case "caliber_seven"->2;case "whiteout"->10;case "polar_night"->21;default->0;};
    }
    static int id(ItemStack s){
        if(s==null||s.isEmpty())return 0;
        Item x=s.getItem();
        if(x instanceof Blade b)return b.index;
        if(x instanceof Gate)return 5;
        if(x instanceof Hound)return 7;
        if(x instanceof Starbow)return 20;
        if(x instanceof IGun g)return gunId(g.getGunId(s));
        return 0;
    }
    static CompoundTag ledger(ServerPlayer p){
        var n=Alchemy.state(p);if(!n.contains(LEDGER))n.put(LEDGER,new CompoundTag());
        return n.getCompound(LEDGER);
    }
    static CompoundTag info(ItemStack s){return Alchemy.data(s).getCompound(DATA);}
    static void modify(ItemStack s,java.util.function.Consumer<CompoundTag> change){
        CustomData.update(DataComponents.CUSTOM_DATA,s,n->{
            if(!n.contains(DATA))n.put(DATA,new CompoundTag());
            change.accept(n.getCompound(DATA));
        });
    }
    static ItemStack create(ServerPlayer p,int id,UUID serial){
        Plan a=plan(id);
        ItemStack s;
        if(a.gun()){
            var b=GunItemBuilder.create().setId(a.gunKey()).setAmmoCount(0).setAmmoInBarrel(false)
                .setFireMode(id==10?FireMode.AUTO:FireMode.SEMI);
            if(id==21)b.putAttachment(AttachmentType.SCOPE,ResourceLocation.parse("tacz:scope_98k"));
            s=b.build(p.registryAccess());
            if(id(s)!=id)throw new IllegalStateException("Missing TaCZ entry "+a.key);
            // The telescopic sight is part of the issued rifle and cannot be farmed by dismantling it.
            if(id==21)((IGun)s.getItem()).setAttachmentLock(s,true);
        }else s=new ItemStack(items.get(id).get());
        modify(s,n->{
            n.putUUID("owner",p.getUUID());n.putUUID("stamp",serial);n.putString("identity",key(id));
            n.putString("smith",p.getGameProfile().getName());
            if(id==2)n.putInt("setting",1);
        });
        label(s,id,false);
        return s;
    }
    static void label(ItemStack s,int i,boolean awake){
        s.set(DataComponents.CUSTOM_NAME,Component.literal((awake?"✦ ":"")+name(i)).withColor(awake?0xffdb83:plan(i).color())
            .withStyle(st->st.withItalic(false)));
        if(awake)s.set(DataComponents.RARITY,Rarity.EPIC);
    }
    static void awaken(ItemStack s){
        int i=id(s);modify(s,n->n.putBoolean("awake",true));label(s,i,true);
        if(s.getItem() instanceof IGun g)g.setGunDisplayId(s,ResourceLocation.fromNamespaceAndPath(SPACE,key(i)+"_dawn"));
    }
    static boolean awake(ItemStack stack){return info(stack).getBoolean("awake");}
    static boolean stamped(ServerPlayer p,ItemStack s,int i){
        if(i<=0||i>22||s.getCount()!=1||id(s)!=i)return false;
        var n=info(s);String k=plan(i).key;
        var v=ledger(p);
        return n.hasUUID("owner")&&p.getUUID().equals(n.getUUID("owner"))&&n.hasUUID("stamp")&&
            v.hasUUID(k)&&v.getUUID(k).equals(n.getUUID("stamp"))&&key(i).equals(n.getString("identity"))&&
            (!n.getBoolean("awake")||v.getBoolean("aw."+k));
    }
    // The imprint is permanent. Active bonuses follow actual specialization ranks even
    // after a seasonal respec. Recovering a rank never asks for a second payment.
    static int training(ServerPlayer p,int raw){
        if(p.isCreative())return 2;
        if(raw<=0||raw>22)return 0;
        var a=plan(raw);
        if(!Codex.known(p,a.book().id()))return 0;
        int n=0,ranks=0;
        for(var node:a.book().nodes()){
            int k=Math.clamp(Chapters.rankOf(p,node.id()),0,node.cost().length);
            if(k>0)n++;
            ranks+=k;
        }
        return a.training(n,ranks);
    }
    static boolean empowered(ServerPlayer p,ItemStack s){
        return awake(s)&&training(p,id(s))==2;
    }
    static boolean usable(ServerPlayer p,ItemStack s,int raw){
        if(raw<=0||id(s)!=raw)return false;
        if(p.isCreative()&&!info(s).hasUUID("owner"))return true;
        return stamped(p,s,raw)&&training(p,raw)>0;
    }
    static int wield(ServerPlayer p){
        var s=p.getMainHandItem();int i=id(s);
        return i>0&&usable(p,s,i)?primary(i):0;
    }
    static boolean twins(ServerPlayer p){
        int a=id(p.getMainHandItem());if(a!=11&&a!=22)return false;
        return usable(p,p.getMainHandItem(),a)&&usable(p,p.getOffhandItem(),33-a);
    }
    static ItemStack shield(ServerPlayer p){
        for(var hand:List.of(p.getMainHandItem(),p.getOffhandItem()))if(usable(p,hand,5))return hand;
        return ItemStack.EMPTY;
    }
    static boolean isShield(ItemStack stack){return stack.is(Items.SHIELD)||gate(stack);}
    static boolean gate(ItemStack stack){return stack.getItem() instanceof Gate;}
    static String setting(int m){return switch(m){case 2->"Облегчённый барабан";case 3->"Компенсатор";default->"Усиленный боёк";};}
    static final String[] STONES={"Свободное гнездо","Алмаз","Изумруд","Аметист","Рубин"};
    static Item stone(int mode){return switch(mode){
        case 1->Items.DIAMOND;case 2->Items.EMERALD;case 3->Items.AMETHYST_SHARD;case 4->ruby.get();default->Items.AIR;};}
    @SubscribeEvent public static void describe(ItemTooltipEvent e){
        var s=e.getItemStack();
        if(s.is(ruby.get())){
            e.getToolTip().add(Component.literal("«Сердце горна»  ·  Аметист + 4 красной пыли").withColor(0xffac89));return;
        }
        int i=id(s);if(i==0)return;
        var a=plan(i);var n=info(s);
        var out=e.getToolTip();boolean plus=n.getBoolean("awake");
        out.add(Component.literal(a.book().name()+"  ·  "+a.passive).withColor(a.color()));
        if(plus)out.add(Component.literal("✦ "+a.awakening).withColor(0xffdb90));
        if(i==2)out.add(Component.literal(setting(n.getInt("setting"))).withColor(0xffcb76));
        if(i==14)for(int j=0;j<2;j++){int k=n.getInt("stone"+j);if(k>0&&k<STONES.length)out.add(Component.literal("◇ "+STONES[k]).withColor(0xc9f0e2));}
        if(n.hasUUID("owner")){
            boolean other=e.getEntity()!=null&&!e.getEntity().getUUID().equals(n.getUUID("owner"));
            out.add(Component.literal((other?"Чужое оружие  ·  ":"Клеймо  ·  ")+n.getString("smith")).withColor(other?0xff9292:0xb9cbdc));
        }else out.add(Component.literal("Образец  ·  для осмотра в творческом режиме").withColor(0xb9cbdc));
        out.add(Component.literal("Приёмы и ковка  ·  /frostforge "+a.id).withColor(0x9caec9));
    }
}
