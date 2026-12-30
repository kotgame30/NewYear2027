package fw.aware;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import static fw.aware.Mastery.*;
import static fw.aware.Alchemy.data;
import static fw.aware.Alchemy.plain;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
public final class Gear11 {
    static boolean iron(ItemStack s){
        return s.is(Items.IRON_SWORD)||s.is(Items.IRON_AXE)||s.is(Items.IRON_CHESTPLATE)||
            s.is(Items.IRON_BOOTS)||s.is(Items.IRON_LEGGINGS)||s.is(Items.IRON_HELMET);
    }
    static boolean ordinary(ItemStack s){return !s.has(DataComponents.CUSTOM_NAME)&&s.getOrDefault(DataComponents.LORE,ItemLore.EMPTY).lines().isEmpty()&&
        !s.has(DataComponents.UNBREAKABLE)&&!s.has(DataComponents.CUSTOM_MODEL_DATA)&&!s.has(DataComponents.ITEM_NAME);}
    public static ItemStack dropped(ItemStack s){
        if(iron(s)&&ordinary(s)&&!s.has(DataComponents.CUSTOM_DATA))
            CustomData.update(DataComponents.CUSTOM_DATA,s,d->d.putBoolean("fwLoot",true));
        return s;
    }
    static boolean chest(ItemStack s){return s.getItem() instanceof ArmorItem a&&a.getEquipmentSlot()==EquipmentSlot.CHEST;}
    static boolean partner(ItemStack s){return chest(s)&&Relics.quiet(s)||NorthArms.isShield(s)&&Relics.mark(s)>1000;}
    static int value(ItemStack s,String key){return !s.has(DataComponents.CUSTOM_DATA)?0:data(s).getInt(key);}
    static void put(ItemStack s,String key,int n){
        CustomData.update(DataComponents.CUSTOM_DATA,s,d->{if(n>0)d.putInt(key,n);else d.remove(key);});
    }
    static boolean matching(ItemStack a,ItemStack b){
        return a.getItem()==b.getItem()||Melee.sword(a)&&Melee.sword(b)||a.getItem() instanceof ArmorItem s&&b.getItem() instanceof ArmorItem t&&s.getEquipmentSlot()==t.getEquipmentSlot();
    }
    static String kind(ItemStack s){return Melee.sword(s)?"sword":NorthArms.isShield(s)?"shield":
        s.getItem() instanceof ArmorItem a?a.getEquipmentSlot().name():"";}
    static void clean(ItemStack item){
        if(!item.has(DataComponents.CUSTOM_DATA))return;
        CustomData.update(DataComponents.CUSTOM_DATA,item,d->{d.remove("fwPair");d.remove("fwMirror");d.remove("fwCopper");});
    }
    static String fittings(ItemStack s){
        if(!(s.getItem() instanceof IGun gun))return "";
        var text=new StringBuilder(gun.getGunId(s).toString());
        for(var type:Firearms.SOCKETS)if(type!=AttachmentType.NONE)text.append('|').append(gun.getAttachmentId(s,type));
        return text.toString();
    }
    record Inspect(String model,long until){}
    static final Map<ServerPlayer,Inspect> seen=new IdentityHashMap<>();
    static void inspect(ServerPlayer p){
        var s=p.getMainHandItem();
        if(AtlasPoints.canUse(p)&&Firearms.model(s)!=null&&Firearms.skill(p,38)>0&&Firearms.fitted(s)){
            seen.put(p,new Inspect(fittings(s),now(p)+2400));
        }
    }
    static boolean tuned(ItemStack s){
        if(value(s,"fwZero")<1)return false;
        return data(s).getString("fwParts").equals(fittings(s));
    }
    static void removeZero(ItemStack s){
        CustomData.update(DataComponents.CUSTOM_DATA,s,d->{d.remove("fwParts");d.remove("fwZero");});
    }
    static String validate(ServerPlayer p,BlockState st,int id,ItemStack a,ItemStack b){
        if(a.isEmpty()||a.getCount()!=1)return "Нужна одна вещь";
        int mark=Relics.mark(a);
        boolean part=b.is(Supplies.PART.get()),smith=st.is(Blocks.SMITHING_TABLE);
        switch(id){
            case SALVAGE:
                if(!st.is(BlockTags.ANVIL)||!iron(a)||!ordinary(a)||!data(a).getBoolean("fwLoot")||data(a).getAllKeys().size()!=1||!a.isDamaged()||!b.isEmpty())
                    return "Только повреждённые железные трофеи из добычи";
                break;
            case HONE:if(!st.is(Blocks.GRINDSTONE)||!Melee.sword(a)||!part)return "Нужны меч и одна деталь";break;
            case RIVET:if(!st.is(BlockTags.ANVIL)||!chest(a)||!part||b.getCount()<2)return "Нужны нагрудник и две детали";break;
            case ZERO:{
                if(!Workshop.station(st.getBlock())||!part||Firearms.model(a)==null||!Firearms.fitted(a))return "Нужны оружие с обвесом и деталь";
                var v=seen.get(p);
                if(Firearms.skill(p,38)<1||v==null||v.until<now(p)||!v.model.equals(fittings(a)))return "Осмотрите эти обвесы в меню M";
                break;
            }
            case SETTING:{
                if(st.is(Blocks.CRAFTING_TABLE)){
                    if(!plain(b,Items.QUARTZ)||mark!=5&&mark!=6&&mark<1000||kind(a).isEmpty())return "Образец снимается с именной вещи за кварц";
                }else if(smith&&b.is(Supplies.SAMPLE.get())){
                    int m=value(b,"sample");
                    if(!kind(a).equals(data(b).getString("type"))||m==mark||m!=5&&m!=6&&m<1000)return "Нужна другая вещь того же типа";
                    if(m>=1000&&(!has(p,HALLMARK)||rankOf(p,HALLMARK)<2||!Relics.wards(m-1000)))return "Нужна гравировка II ранга";
                    if(!Workshop.needs(p,Items.AMETHYST_SHARD,m>=1000?2:1,false))return "Не хватает осколков аметиста";
                    if(a.getOrDefault(DataComponents.LORE,ItemLore.EMPTY).lines().size()>=255)return "Слишком длинное описание";
                }else return "Нужны кварц на верстаке или образец у кузнечного стола";
                break;
            }
            case TEMPER:if(!smith||!plain(b,Items.COPPER_INGOT)||mark<=0||!a.isDamageableItem())return "Нужны вещь с меткой и медный слиток";break;
            case MIRROR:if(!smith||!NorthArms.isShield(a)||!plain(b,Items.QUARTZ)||!a.isEnchanted()||!Relics.wards(mark-1000))return "Зачаруйте щит и нанесите метку заклинания";break;
            case MASTERWORK:if(!smith||!Melee.sword(a)||mark<1||!partner(b)||!Workshop.needs(p,Items.GOLD_INGOT,2,false))return "Нужны меч и нагрудник или щит с метками, два слитка золота";break;
            default:return "Нет такой операции";
        }
        return "";
    }
    static void finish(ServerPlayer p,int id,ItemStack a,ItemStack b){
        int lv=rankOf(p,id);
        switch(id){
            case SALVAGE->{a.shrink(1);Workshop.give(p,new ItemStack(Supplies.PART.get()));}
            case HONE->{b.shrink(1);put(a,"fwEdge",lv>1?20:12);}
            case RIVET->{b.shrink(2);put(a,"fwPlate",lv>1?6000:4000);}
            case ZERO->{
                String signature=fittings(a);
                CustomData.update(DataComponents.CUSTOM_DATA,a,d->{d.putString("fwParts",signature);d.putInt("fwZero",40);});
                b.shrink(1);seen.remove(p);
            }
            case SETTING->{
                if(b.is(Items.QUARTZ)){
                    int m=Relics.mark(a);var sample=Alchemy.label(new ItemStack(Supplies.SAMPLE.get()),"Образец · "+a.getHoverName().getString(),Relics.detail(m));
                    CustomData.update(DataComponents.CUSTOM_DATA,sample,d->{d.putInt("sample",m);d.putString("type",kind(a));});
                    clean(a);b.shrink(1);Workshop.give(p,sample);
                }else{
                    int m=value(b,"sample");int old=Relics.mark(a);
                    var lines=new ArrayList<>(a.getOrDefault(DataComponents.LORE,ItemLore.EMPTY).lines());
                    if(old>0)lines.removeIf(x->x.getString().equals("✧ "+Relics.detail(old)));
                    lines.add(Component.literal("✧ "+Relics.detail(m)).withStyle(net.minecraft.ChatFormatting.AQUA));
                    Workshop.needs(p,Items.AMETHYST_SHARD,m>=1000?2:1,true);b.shrink(1);clean(a);put(a,"fwEtching",m);
                    a.set(DataComponents.LORE,new ItemLore(lines));
                }
            }
            case TEMPER->{put(a,"fwCopper",lv==1?12:20);b.shrink(1);}
            case MIRROR->{put(a,"fwMirror",3);b.shrink(1);}
            case MASTERWORK->{
                var idPair=UUID.randomUUID();Workshop.needs(p,Items.GOLD_INGOT,2,true);
                for(var s:List.of(a,b))CustomData.update(DataComponents.CUSTOM_DATA,s,d->d.putUUID("fwPair",idPair));
            }
        }
    }
    public static int durability(LivingEntity x,ItemStack s,int points){
        if(points<=0||!(x instanceof ServerPlayer p)||!AtlasPoints.canUse(p))return points;
        int n=value(s,"fwCopper");
        if(n>0){int use=Math.min(n,points);put(s,"fwCopper",n-use);points-=use;
            if(n==use)ChapterFX.hit(p,TEMPER,p);
        }
        return points>0?Oaths.splint(p,s,points):0;
    }
    static boolean pair(ItemStack a,ItemStack b){
        return partner(b)&&data(a).hasUUID("fwPair")&&data(b).hasUUID("fwPair")&&data(a).getUUID("fwPair").equals(data(b).getUUID("fwPair"));
    }
    static void parry(ServerPlayer p){
        var s=p.getMainHandItem();
        if(!Melee.sword(s)||Relics.mark(s)<1||!AtlasPoints.canUse(p)||left(p,MASTERWORK)>0||
            !pair(s,p.getOffhandItem())&&!pair(s,p.getItemBySlot(EquipmentSlot.CHEST)))return;
        Melee.energy(p,Melee.energy(p)+8);start(p,MASTERWORK);ChapterFX.hit(p,MASTERWORK,p);
    }
    static void mirror(ServerPlayer p,int spell){
        if(!AtlasPoints.canUse(p)||left(p,MIRROR)>0)return;
        for(var s:List.of(p.getMainHandItem(),p.getOffhandItem())){
            int n=value(s,"fwMirror");
            if(n>0&&NorthArms.isShield(s)&&s.isEnchanted()&&Relics.mark(s)==1000+spell){
                put(s,"fwMirror",n-1);Vitals.setMana(p,Math.min(100,Vitals.mana(p)+5));
                start(p,MIRROR);ChapterFX.at(p,MIRROR,ChapterFX.GUARD,p.position(),18,spell);break;
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void shot(GunShootEvent e){
        if(!(e.getShooter() instanceof ServerPlayer p)||!AtlasPoints.canUse(p))return;
        var s=e.getGunItemStack();
        if(!tuned(s))return;int n=value(s,"fwZero");
        if(n==1)removeZero(s);else put(s,"fwZero",n-1);
    }
    record Edge(ItemStack item,long swing){}
    static final Map<ServerPlayer,Edge> swings=new IdentityHashMap<>();
    @SubscribeEvent(priority=EventPriority.LOW) public static void hit(LivingDamageEvent.Pre e){
        if(e.getNewDamage()<=0)return;
        var src=e.getSource();int family=DefenseDamage.kind(src);
        if(family==northatlas.DefenseSkills.SKIN&&src.getDirectEntity() instanceof ServerPlayer p&&AtlasPoints.canUse(p)&&Melee.valid(p,e.getEntity())){
            var s=p.getMainHandItem();var last=swings.get(p);
            boolean same=last!=null&&last.item==s&&last.swing==now(p);
            int charges=value(s,"fwEdge");
            if((same||charges>0)&&Melee.sword(s)){
                if(!same){put(s,"fwEdge",charges-1);swings.put(p,new Edge(s,now(p)));}
                e.setNewDamage(e.getNewDamage()*1.06f);ChapterFX.hit(p,HONE,e.getEntity());
            }
        }
        if(!(e.getEntity() instanceof ServerPlayer p)||!AtlasPoints.canUse(p))return;
        if(src instanceof Runes.SpellHit s&&!s.residue&&family==northatlas.DefenseSkills.SPELL)mirror(p,s.spell);
        if(family!=northatlas.DefenseSkills.SKIN&&family!=northatlas.DefenseSkills.SHOT)return;
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);int n=value(chest,"fwPlate");
        if(n==0||!chest(chest))return;
        float used=Math.min(e.getNewDamage(),Math.min(1,n*.001f));
        e.setNewDamage(e.getNewDamage()-used);put(chest,"fwPlate",n-Math.max(1,Math.round(used*1000)));
        ChapterFX.at(p,RIVET,n<=used*1000?ChapterFX.BREAK:ChapterFX.GUARD,p.position(),12,n);
    }
    static void tick(ServerPlayer p,long t){
        if((t&3)!=0)return;
        var s=p.getMainHandItem();if(value(s,"fwZero")>0&&!tuned(s))removeZero(s);
    }
    static void forget(ServerPlayer p){swings.remove(p);seen.remove(p);}
    @SubscribeEvent public static void info(ItemTooltipEvent e){
        var s=e.getItemStack();if(!s.has(DataComponents.CUSTOM_DATA))return;
        var d=data(s);var lines=e.getToolTip();
        if(d.getBoolean("fwLoot")&&iron(s)&&ordinary(s))lines.add(Component.literal("§6Трофей §7· Разбор на наковальне"));
        for(var kv:List.of("fwEdge:Заточка","fwMirror:Зеркальная грань","fwCopper:Медь","fwZero:Пригонка"))
            if(d.getInt(kv.substring(0,kv.indexOf(':')))>0)lines.add(Component.literal("§b"+kv.substring(kv.indexOf(':')+1)+" §f· "+d.getInt(kv.substring(0,kv.indexOf(':')))));
        if(d.getInt("fwPlate")>0)lines.add(Component.literal("§bНакладка §f· "+(d.getInt("fwPlate")/1000f)+" HP"));
        if(d.hasUUID("fwPair"))lines.add(Component.literal("§6Застёжка §7· "+d.getUUID("fwPair").toString().substring(0,4)));
    }
}
