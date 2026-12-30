package frostfield;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import static frostfield.Exercises.*;

/** Loan tools, not an inventory reset. Swapping the next useful tool into
 * reach never erases a pass, a removed machine, a coin, or a handwritten book. */
final class StreetKit {
    private final ServerPlayer p;
    private String problem="";
    private boolean changed;
    private StreetKit(ServerPlayer p){this.p=p;}

    private void swap(int from,int preferred){
        if(from==preferred)return;
        var bag=p.getInventory();
        var tool=bag.getItem(from);
        bag.setItem(from,bag.getItem(preferred));
        bag.setItem(preferred,tool);
        changed=true;
    }
    private void missing(ItemStack want){
        if(problem.isEmpty())problem="Для предмета «"+want.getHoverName().getString()+
            "» нет места. Личный сундук у нечётных ворот.";
    }
    // Never consume an inscription, tuned key, photo, seal or attached
    // transmitter to make room. Only exact plain supplies can be topped
    // up. Repair wear on ordinary loan tools instead of stockpiling them.
    private boolean provision(ItemStack held,ItemStack sample){
        if(!ItemStack.isSameItem(held,sample))return false;
        if(!ItemStack.isSameItemSameComponents(held,sample)){
            if(!held.isDamaged() || sample.isDamaged())return false;
            var fresh=held.copy();
            fresh.setDamageValue(0);
            if(!ItemStack.isSameItemSameComponents(fresh,sample))return false;
            held.setDamageValue(0);
            changed=true;
        }
        int minimum=Math.min(sample.getCount(),held.getMaxStackSize());
        if(held.getCount()<minimum){held.setCount(minimum);changed=true;}
        return true;
    }
    private void place(int preferred,ItemStack sample){
        if(sample.isEmpty())return;
        var bag=p.getInventory();
        var before=bag.getItem(preferred);
        if(provision(before,sample))return;
        int empty=-1;
        for(int i=35;i>=0;i--){
            ItemStack s=bag.getItem(i);
            if(i!=preferred && provision(s,sample)){swap(i,preferred);return;}
            if(s.isEmpty() && i>=9)empty=i;
        }
        if(!before.isEmpty()){
            if(empty<0)empty=bag.getFreeSlot();
            if(empty<0){missing(sample);return;}
            bag.setItem(empty,before);
        }
        bag.setItem(preferred,sample);
        changed=true;
    }

    // The test street can lend a charged tool. Fill an existing one
    // through its FE capability so a tuned receiver keeps its channel,
    // aerial and watch mode, even when its charge has reached zero.
    private void ready(int preferred,ItemStack tool,String key){
        var bag=p.getInventory();
        int best=-1,bestKind=-1,energy=-1;
        for(int i=0;i<36;i++){
            int where=i==0?preferred:i==preferred?0:i;
            ItemStack s=bag.getItem(where);
            if(!ItemStack.isSameItem(s,tool) || s.getCount()!=1)continue;
            var custom=s.get(DataComponents.CUSTOM_DATA);
            if(custom==null)continue; // leave blank classroom specimens for 71
            var data=custom.getUnsafe();
            if(!data.contains(key))continue;
            var bank=s.getCapability(Capabilities.EnergyStorage.ITEM);
            if(bank==null || !bank.canReceive())continue;
            int kind=data.contains("aerial")?2:data.contains("band")?1:0;
            int value=bank.getEnergyStored();
            if(kind>bestKind || kind==bestKind && value>energy){
                bestKind=kind;energy=value;best=where;
            }
        }
        if(best<0){place(preferred,tool);return;}
        var current=bag.getItem(best);
        var bank=current.getCapability(Capabilities.EnergyStorage.ITEM);
        int minimum=key.equals("charge")?4000:frostbases.Part.PACK.is(tool)?7600:128;
        if(bank!=null && bank.getEnergyStored()<minimum){
            int goal=tool.get(DataComponents.CUSTOM_DATA).getUnsafe().getInt(key);
            if(bank.receiveEnergy(goal-bank.getEnergyStored(),false)>0)changed=true;
        }
        swap(best,preferred);
    }

    // A translated loan label is distinct from a literal anvil name, even
    // when the player chose the same visible text. Only a pristine loan can
    // receive a new school clip, and only on an explicit replay.
    private static final net.minecraft.network.chat.Component EXPEDITION=
        net.minecraft.network.chat.Component.translatableWithFallback(
            "frostbases_field.street.expedition_shovel","Лопата из экспедиции");
    static final String LOAN="s16_loan_";
    private String hint="";

    // Entering again is not a request for another uncharged drill, blank
    // radio or second spyglass. Once borrowed, it may be lying by a target.
    private void lessonItem(int preferred,ItemStack sample,boolean issue,String reminder){
        if(!issue){
            var bag=p.getInventory();
            for(int i=0;i<36;i++){
                int where=i==0?preferred:i==preferred?0:i;
                if(ItemStack.isSameItemSameComponents(bag.getItem(where),sample)){
                    swap(where,preferred);
                    return;
                }
            }
            if(hint.isEmpty())hint=reminder;
        }else place(preferred,sample);
    }

    private void specimen(boolean issue,boolean retry){
        var bag=p.getInventory();
        var custom=DataComponents.CUSTOM_NAME;
        var legacy=net.minecraft.network.chat.Component.literal("Лопата из экспедиции");
        var sample=new ItemStack(Items.IRON_SHOVEL);
        sample.set(custom,EXPEDITION);
        int clean=-1;
        for(int i=0;i<36;i++){
            var stack=bag.getItem(i);
            if(!stack.is(Items.IRON_SHOVEL))continue;
            var label=stack.get(custom);
            if(!EXPEDITION.equals(label) && !legacy.equals(label))continue;
            if(frostbases.PracticeBench.liveSchoolSample(p,stack)){
                swap(i,4);
                return;
            }
            if(stack.getCount()==1 && ItemStack.isSameItemSameComponents(stack,sample))clean=i;
        }
        if(!issue || clean>=0 && !retry){
            if(clean>=0)swap(clean,4);
            hint=clean>=0?"Лопата чиста · «Повтор» поставит метку":"Для новой лопаты нажми «Повтор»";
            return;
        }
        if(clean<0 && !bag.getItem(4).isEmpty() && bag.getFreeSlot()<0){
            missing(sample);
            return;
        }
        var shovel=clean<0?sample:bag.getItem(clean);
        // Keep the original, identity-checked loan in its own slot. The
        // counter accepts only a vanilla blank and supplies the real token.
        boolean fitted;
        var label=shovel.remove(custom);
        try{
            fitted=frostbases.PracticeBench.fitSchoolSample(p,shovel,item("mark",1));
        }finally{
            shovel.set(custom,label);
        }
        if(!fitted){
            if(problem.isEmpty())problem=p.getX()<138?"Подойди к стойке за лопатой.":
                "Метка на лопате не отвечает. Вернись к воротам и нажми «Повтор».";
            return;
        }
        if(clean<0)place(4,shovel);
        else{changed=true;swap(clean,4);}
    }
    private void select(int slot){
        if(p.getInventory().selected==slot || p.isUsingItem())return;
        p.getInventory().selected=slot;
        p.connection.send(new ClientboundSetCarriedItemPacket(slot));
    }
    private void freeHand(){
        var bag=p.getInventory();
        if(p.isUsingItem() || p.getMainHandItem().isEmpty())return;
        int empty=bag.getFreeSlot();
        if(empty<0){
            if(problem.isEmpty())problem="Нужна свободная рука. Оставь вещь в личном сундуке у нечётных ворот.";
            return;
        }
        if(empty>=9){swap(0,empty);empty=0;}
        select(empty);
    }
    private String done(){
        if(changed){
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
        }
        return problem;
    }
    static void start(ServerPlayer p){
        if(!Street.allowed(p) || p.getTags().contains("street16_bag"))return;
        var bag=new StreetKit(p);
        bag.initial();
        if(bag.done().isEmpty())p.addTag("street16_bag");
        else p.displayClientMessage(net.minecraft.network.chat.Component.literal(bag.problem),true);
    }
    private void initial(){
        place(1,new ItemStack(Items.SHIELD));
        place(2,item("spanner",1));place(3,item("tester",1));place(4,receiver());
        place(5,new ItemStack(Items.BREAD,12));place(6,item("cutters",1));
        place(7,item("repair_kit",2));place(8,key());
        place(27,new ItemStack(Items.IRON_HELMET));
        place(28,new ItemStack(Items.IRON_CHESTPLATE));
        place(29,new ItemStack(Items.IRON_LEGGINGS));
        place(30,new ItemStack(Items.IRON_BOOTS));
        select(0);
    }
    static String equip(ServerPlayer p,Street.Bay b,boolean retry){
        if(!Street.allowed(p))return "Закрой инвентарь и нажми «Повтор».";
        var bag=new StreetKit(p);
        boolean tracked=switch(b.kit()){case "mobile","tag","search"->true;default->false;};
        String ticket=tracked?LOAN+b.id():"";
        boolean issue=tracked && (retry || !p.getTags().contains(ticket));
        bag.equipment(b,issue,retry);
        if(tracked){
            if(issue && bag.problem.isEmpty())p.addTag(ticket);
            if(!bag.problem.isEmpty() && retry)p.removeTag(ticket);
            Street.lessonHint(b,bag.hint);
        }
        return bag.done();
    }
    private void equipment(Street.Bay b,boolean issue,boolean retry){
        switch(b.kit()){
            case "guard" ->{
                // Keep a raised shield in the chosen hand when crossing
                // the threshold. In particular do not break a sprint test.
                if(!p.getMainHandItem().is(Items.SHIELD) && !p.getOffhandItem().is(Items.SHIELD))
                    place(1,new ItemStack(Items.SHIELD));
            }
            case "joint" ->place(4,new ItemStack(Items.GOLD_NUGGET));
            case "radio" ->{
                ready(1,receiver(),"fe");
                if(b.key().equals("viewer") || b.key().equals("lens") || b.key().equals("periscope"))
                    place(7,new ItemStack(Items.PAPER,2));
            }
            case "tag" ->{
                ready(1,receiver(),"fe");
                lessonItem(4,new ItemStack(Items.SPYGLASS),issue,"Ищи трубу по сигналу · «Повтор» выдаст новую");
                lessonItem(7,item("mark",1),issue,"Новый маячок выдаёт «Повтор»");
            }
            case "search" ->{
                ready(1,receiver(),"fe");place(6,item("cutters",1));specimen(issue,retry);
            }
            case "boring" ->{
                ready(1,bore(),"charge");place(4,item("wedge",4));place(7,item("repair_kit",4));
            }
            case "solder" ->{
                place(1,item("repair_kit",6));place(4,item("wedge",4));ready(7,bore(),"charge");
            }
            case "breach" ->{
                place(1,item("tuner",1));place(4,item("spanner",1));place(7,item("pass",1));
            }
            case "wire" ->{
                place(1,item("tester",1));place(4,item("cutters",1));place(7,item("spanner",1));
            }
            case "mobile" ->{
                var pack=item("pack",1);
                net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,
                    pack,t->{t.putInt("fe",24000);t.putInt("capacity",72000);});
                ready(1,pack,"fe");
                lessonItem(4,item("drill",1),issue,"Для пустого бура нажми «Повтор»");
                lessonItem(7,item("finder",1),issue,"Для пустого приёмника нажми «Повтор»");
            }
            case "keys","secure" ->{
                if(b.key().equals("hatch")){
                    place(1,item("mechanical_seal",4));place(4,item("spanner",1));
                }else{
                    if(b.kit().equals("keys"))place(2,item("spanner",1));
                    place(1,item("lock_probe",1));ready(4,bore(),"charge");place(7,item("pass",1));
                }
            }
            case "air" ->{
                place(1,new ItemStack(Items.PAPER,24));place(4,item("respirator",1));
                place(7,item("air_filter",2));
            }
            case "water" ->place(1,new ItemStack(Items.BUCKET,4));
            case "press" ->{
                place(1,new ItemStack(Items.COPPER_INGOT,18));
                place(4,item("create:wrench",1));
            }
            case "shop","seal" ->{
                // The two benches start with their jobs and a supply
                // barrel. A written book in the hand would block the tray.
                if(b.key().equals("shredder") || b.key().equals("notices") || b.kit().equals("seal"))place(1,draft(p));
                if(b.key().equals("notices"))place(7,new ItemStack(Items.PAPER,12));
            }
            default ->{}
        }
        boolean school=b.row()>=32 && b.row()<36 || b.tour() && (b.key().equals("solder") ||
            b.key().equals("boring") || b.key().equals("tag"));
        if(b.comparison() || b.tour() && !school || b.key().equals("crank") || b.key().equals("fabricator")
            || b.key().equals("charger") || b.key().equals("core") && !frostbases.PracticeBench.visitor(p))
            freeHand();
        else if((school || b.key().equals("core") || b.key().equals("shredder")) && problem.isEmpty()
                && !p.getInventory().getItem(1).isEmpty())select(1);
    }
}
