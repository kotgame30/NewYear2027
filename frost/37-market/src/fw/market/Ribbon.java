package fw.market;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The paper is a receipt, never a loot container. One live serial per recipient.
 * A round, its price and all nine results are sealed in ONE inventory settlement.
 * Even returning without the paper can only resume the same serial. */
final class Ribbon {
    private static final String KIND="frostmarket:sealed_gift",KEY="frost_ribbon";
    private static final String LATE="Печать уже снята.";
    private static final int PRICE=2;
    private Ribbon(){}
    static final class Sealed extends Item {
        Sealed(){super(new Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            return Ribbon.use(player,hand,false);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            info.add(Component.translatable("tooltip.frostmarket.sealed_gift").withColor(0xe4b65d));
        }
    }
    private static CompoundTag read(CompoundTag root,ServerPlayer p){
        return root.getCompound("ribbons").getCompound(p.getStringUUID());
    }
    private static CompoundTag read(ServerPlayer p){return read(Ledger.data(),p);}
    private static boolean live(CompoundTag row){return row.hasUUID("serial")&&!row.contains("end");}
    private static int cost(CompoundTag row,long shift){
        if(!row.hasUUID("serial"))return 0;
        return row.contains("paid")&&row.getLong("paid")==shift?-1:PRICE;
    }
    static boolean hasParcel(ServerPlayer p){return live(read(p));}
    static String tab(ServerPlayer p){
        var row=read(p);
        return live(row)?"Мой свёрток":row.hasUUID("serial")?"Свёртки":"Подарок";
    }
    private static boolean receipt(ItemStack item,UUID serial){
        if(!Cash.id(item).equals(KIND))return false;
        var tag=item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID(KEY)&&tag.getUUID(KEY).equals(serial);
    }
    private static boolean same(CompoundTag row,UUID serial,int mask){
        return live(row)&&row.getUUID("serial").equals(serial)&&row.getInt("mask")==mask;
    }
    private static void remove(Bag bag,UUID serial){
        for(int i=0;i<37;i++)if(receipt(bag.get(i),serial)){bag.set(i,ItemStack.EMPTY);break;}
    }
    private static void put(CompoundTag root,ServerPlayer p,CompoundTag row){
        var book=root.getCompound("ribbons");
        book.put(p.getStringUUID(),row);root.put("ribbons",book);
    }
    static void counter(ServerPlayer p,Entity npc,int tab,String note){
        var role=ShopRole.identify(npc);
        if(!Market.near(p,npc)||role==null||!role.face.equals("grinch"))return;
        var row=read(p);
        long shift=Shops.active();
        int due=cost(row,shift),cash=Bag.of(p).balance();
        boolean open=live(row);
        var u=new Page("grinch","Почта Гринча","Отдел невостребованных подарков");u.skin("ribbon");
        var form=u.form();form.addProperty("mode","counter");form.addProperty("note",note);
        form.addProperty("open",open);form.addProperty("due",due);form.addProperty("cash",cash);
        if(open)u.primary(187,121,186,25,"Продолжить без доплаты",()->play(p,-1));
        else if(due<0)u.button(187,121,186,25,"Ждём новую смену",null);
        else u.primary(187,121,186,25,due==0?"Получить подарок":"Взять за "+PRICE+" мон.",
            cash>=due?()->start(p,npc,tab,shift,due):null);
        u.button(26,176,160,22,"Письма Гринча","Работа за награду",()->JobCounter.letters(p,npc,tab));
        u.button(26,201,160,22,"Собрать посылку","Припасы с одной оплатой",()->ParcelDesk.open(p,npc));
        u.button(208,201,165,22,"К прилавку",()->Shops.browse(p,npc,role,tab,0,"",false));
        u.show(p);
    }
    private static void start(ServerPlayer p,Entity npc,int tab,long shift,int price){
        String error=Ledger.commit(p,(root,b)->{
            var old=read(root,p);
            if(live(old)||shift!=Shops.active()||price!=cost(old,shift)||price<0)return "Гринч сменил мешок. Сверь цену.";
            if(!b.pay(price))return "Не хватает монет.";
            var serial=UUID.randomUUID();
            var ticket=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(KIND)));
            var id=new CompoundTag();id.putUUID(KEY,serial);
            ticket.set(DataComponents.CUSTOM_DATA,CustomData.of(id));
            int hand=p.getInventory().selected;
            var displaced=b.get(hand);
            b.set(hand,ticket);
            if(!b.add(displaced))return "Освободи ячейку. Посылка ждёт.";
            var row=new CompoundTag();
            row.putUUID("serial",serial);
            if(price>0)row.putLong("paid",shift);
            var contents=new ListTag();
            for(var stack:deal())contents.add(stack.isEmpty()?new CompoundTag():stack.save(p.registryAccess()));
            row.put("contents",contents);row.putIntArray("order",new int[0]);
            put(root,p,row);
            MarketEvents.record(root,serial,p.getUUID(),"gift_wrap","grinch",KIND,1,price==0?"gift":"sink",price,0);
            return null;
        });
        if(error!=null){counter(p,npc,tab,error);return;}
        MarketEvents.cue(p,"grinch","packed");sound(p,SoundEvents.BOOK_PUT,.92f);
        Page.close(p);
        p.swing(InteractionHand.MAIN_HAND,true);
    }
    /** The initial biscuit comes in the envelope. Two empty slots are the traps.
     * No coins, credit, containers, rare progression items or fixed buyback. */
    private static List<ItemStack> deal(){
        var r=ThreadLocalRandom.current();
        var pool=new ArrayList<>(List.of(
            new ItemStack(Items.SCAFFOLDING,12),new ItemStack(Items.GLOW_ITEM_FRAME,2),
            new ItemStack(Items.SOUL_LANTERN,2),new ItemStack(Items.NAME_TAG),
            new ItemStack(Items.CLOCK),new ItemStack(Items.HONEY_BLOCK,2),
            new ItemStack(Items.RABBIT_FOOT),new ItemStack(Items.PHANTOM_MEMBRANE,2),
            new ItemStack(Items.SPONGE),new ItemStack(Items.CYAN_CANDLE,6),
            new ItemStack(Items.SPECTRAL_ARROW,12),new ItemStack(Items.SLIME_BALL,3),
            new ItemStack(Items.LEAD,2),new ItemStack(Items.SNOW_BLOCK,12)));
        Collections.shuffle(pool,r);
        var out=new ArrayList<>(pool.subList(0,7));
        out.add(ItemStack.EMPTY);out.add(ItemStack.EMPTY);Collections.shuffle(out,r);
        out.add(new ItemStack(Items.COOKIE,6));return out;
    }
    static InteractionResultHolder<ItemStack> use(Player user,InteractionHand hand,boolean prank){
        ItemStack item=user.getItemInHand(hand);
        if(user instanceof ServerPlayer p){
            if(!Market.ready(p)||Page.busy(p)||prank&&!Keepsakes.exact(item))return InteractionResultHolder.fail(item);
            int slot=hand==InteractionHand.OFF_HAND?36:p.getInventory().selected;
            var copy=item.copy();
            Page.open(p,()->(slot==36||p.getInventory().selected==slot)&&ItemStack.matches(copy,p.getItemInHand(hand)),false,()->{
                if(prank)joke(p,slot,copy);
                else{
                    var row=read(p);
                    if(live(row)&&receipt(item,row.getUUID("serial")))play(p,-1);
                    else invalid(p,slot,copy);
                }
            });
        }
        return InteractionResultHolder.sidedSuccess(item,user.level().isClientSide);
    }
    private static Page parcel(String mode,String title,String subtitle){
        var u=new Page("grinch",title,subtitle);u.skin("ribbon");u.form().addProperty("mode",mode);return u;
    }
    private static void invalid(ServerPlayer p,int slot,ItemStack copy){
        var u=parcel("old","Чужая бирка","Эта печать тебе не подходит");
        u.button(65,185,126,25,"Оставить",()->Page.close(p));
        u.button(207,185,126,25,"Выбросить обёртку",()->{
            Ledger.commit(p,(root,b)->{
                if(!ItemStack.matches(copy,b.get(slot)))return LATE;
                b.set(slot,ItemStack.EMPTY);return null;
            });
            Page.close(p);
        });u.show(p);
    }
    private static void sound(ServerPlayer p,SoundEvent e,float pitch){
        p.playNotifySound(e,SoundSource.PLAYERS,.43f,pitch);
    }
    private static void joke(ServerPlayer p,int slot,ItemStack copy){
        var u=parcel("trick","Ценное вложение","Печать № 00 · шов наружу");
        u.primary(106,185,188,26,"Сорвать ленту",()->{
            String err=Ledger.commit(p,(root,b)->{
                if(!ItemStack.matches(copy,b.get(slot))||!Keepsakes.exact(copy))return LATE;
                b.get(slot).shrink(1);
                MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),"gift_open","grinch",
                    "frostmarket:grand_box",1,"use",0,0);
                return null;
            });
            if(err!=null){Page.close(p);return;}
            var w=p.serverLevel();Vec3 eye=p.getEyePosition();
            var hit=w.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(p.getLookAngle().scale(1.37)).add(0,-.22,0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            var at=eye.lerp(hit.getLocation(),.91);
            w.sendParticles(ParticleTypes.FIREWORK,at.x,at.y,at.z,18,.23,.09,.19,.05);
            w.sendParticles(ParticleTypes.HAPPY_VILLAGER,at.x,at.y,at.z,8,.31,.16,.17,.017);
            w.playSound(null,p.blockPosition(),SoundEvents.FIREWORK_ROCKET_TWINKLE,SoundSource.PLAYERS,.46f,.94f);
            sound(p,SoundEvents.CHICKEN_EGG,.66f);
            if(Foma.live!=null)Foma.live.voice.opened(Foma.live,p,"prank");
            var receipt=parcel("laugh","Ценный воздух","Шесть литров. Улетел весь.");
            receipt.button(106,185,188,26,"Это я запомню",()->Page.close(p));
            receipt.bind(()->true,null,false).show(p);
        });u.show(p);
    }

    private static void play(ServerPlayer p,int last){
        var row=read(p);
        if(!live(row)){Page.close(p);return;}
        if(!row.getBoolean("torn")){
            var u=parcel("box","Личная посылка","Печать № "+stamp(row)+" · вручено в руки");
            var id=row.getUUID("serial");
            u.primary(106,185,188,26,"Сорвать ленту",()->{
                String err=Ledger.commit(p,(root,b)->{
                    var letter=read(root,p);
                    if(!same(letter,id,0)||letter.getBoolean("torn"))return LATE;
                    letter.putBoolean("torn",true);return null;
                });
                if(err!=null){Page.close(p);return;}
                sound(p,SoundEvents.WOOL_BREAK,1.18f);
                board(p,9,"");
            });
            u.show(p);return;
        }
        board(p,last,"");
    }
    private static String stamp(CompoundTag row){
        return String.format(Locale.ROOT,"%04d",Math.floorMod(row.getUUID("serial").getLeastSignificantBits(),10000));
    }
    private static boolean intact(CompoundTag row){return row.getList("contents",Tag.TAG_COMPOUND).size()==10;}
    private static ItemStack prize(ServerPlayer p,CompoundTag row,int index){
        var cell=row.getList("contents",Tag.TAG_COMPOUND).getCompound(index);
        return cell.isEmpty()?ItemStack.EMPTY:ItemStack.parse(p.registryAccess(),cell).orElse(ItemStack.EMPTY);
    }
    private static List<ItemStack> bank(ServerPlayer p,CompoundTag row){
        var list=new ArrayList<ItemStack>();
        list.add(prize(p,row,9));
        for(int i:row.getIntArray("order"))list.add(prize(p,row,i));
        return list;
    }
    private static void board(ServerPlayer p,int last,String note){
        var row=read(p);
        if(!intact(row)||!row.getBoolean("torn")){Page.close(p);return;}
        UUID serial=row.getUUID("serial");
        String end=row.getString("end");
        boolean open=end.isEmpty(),paid=end.equals("collected");
        int mask=row.getInt("mask"),found=Integer.bitCount(mask);
        var u=new Page("grinch",open?"Ещё один?":paid?"Получено":"Попался!",stamp(row));
        u.skin("ribbon");
        var form=u.form();form.addProperty("mode","board");
        form.addProperty("end",end);form.addProperty("mask",mask);
        form.addProperty("last",last);form.addProperty("note",note);
        form.addProperty("snare",row.contains("snare")?row.getInt("snare"):-1);
        // Never put the layout, future rewards or the serial into the client packet.
        ClaimTray.describe(form,bank(p,row));
        var order=new com.google.gson.JsonArray();for(int i:row.getIntArray("order"))order.add(i);
        form.add("order",order);
        for(int i=0;i<9;i++){
            int cell=i;
            boolean select=open&&found<7&&(mask&(1<<i))==0;
            u.button(21+65*(i%3),42+61*(i/3),61,56,"Открыть № "+(i+1),
                select?"Рискнуть выигрышем": "",select?()->turn(p,serial,mask,cell):null);
        }
        if(open)u.primary(227,195,150,28,"Забрать всё",()->take(p,serial,mask));
        else{
            u.primary(227,195,150,28,paid?"Готово":"Эх, Гринч…",()->Page.close(p));
            u.bind(()->true,null,false);
        }
        u.show(p);
    }
    private static void turn(ServerPlayer p,UUID id,int mask,int i){
        String error=Ledger.commit(p,(root,b)->{
            var row=read(root,p);
            if(!same(row,id,mask)||!row.getBoolean("torn")||!intact(row)||i<0||i>8||
               (mask&(1<<i))!=0||Integer.bitCount(mask)>=7)return LATE;
            var cell=row.getList("contents",Tag.TAG_COMPOUND).getCompound(i);
            if(cell.isEmpty()){
                row.putString("end","lost");row.putInt("snare",i);remove(b,id);
                MarketEvents.record(root,id,p.getUUID(),"gift_open","grinch",KIND,1,"trap",0,0);
            }else{
                if(prize(p,row,i).isEmpty())return "Вложение на проверке.";
                var order=row.getIntArray("order");var next=Arrays.copyOf(order,order.length+1);
                next[order.length]=i;row.putIntArray("order",next);row.putInt("mask",mask|(1<<i));
            }
            return null;
        });
        if(error==null){
            boolean trap=!live(read(p));
            sound(p,trap?SoundEvents.TRIPWIRE_CLICK_ON:SoundEvents.ITEM_FRAME_ADD_ITEM,trap?.68f:1f);
            sound(p,trap?SoundEvents.FIRE_EXTINGUISH:SoundEvents.BUNDLE_DROP_CONTENTS,trap?1.26f:1.04f);
        }
        board(p,error==null?i:-1,error==null?"":error);
    }
    private static void take(ServerPlayer p,UUID id,int mask){
        String error=Ledger.commit(p,(root,b)->{
            var row=read(root,p);
            if(!same(row,id,mask)||!row.getBoolean("torn")||!intact(row))return LATE;
            remove(b,id);
            int total=0;
            for(var stack:bank(p,row)){
                if(stack.isEmpty())return "Вложение на проверке.";
                if(!b.add(stack))return "Призы ждут. Нужна ячейка.";
                total+=stack.getCount();
            }
            row.putString("end","collected");
            MarketEvents.record(root,id,p.getUUID(),"gift_open","grinch",KIND,total,"collected",0,0);
            return null;
        });
        if(error==null)sound(p,SoundEvents.BUNDLE_INSERT,.94f);
        board(p,-1,error==null?"":error);
    }
}
