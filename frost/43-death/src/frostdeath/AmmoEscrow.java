package frostdeath;

import java.util.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Optional C. Carve out the actual magazine before any owner can take the rifle.
 * Unknown weapon data or a missing provider always keeps the unmodified gun with the owner. */
final class AmmoEscrow {
    private AmmoEscrow(){}
    static final String SKS="tacz:modern_kinetic_gun@tacz:sks_tactical",AMMO="tacz:ammo@tacz:762x39";
    record Split(ItemStack empty,ItemStack rounds){}
    static Terms prepare(Lot l,Rates rates,Terms t,int percent){
        if(!rates.route.sks()||percent!=100||t.cap()<2||Dispatch.raid(l)||Dispatch.spent(l)!=0||
            !ModList.get().isLoaded("tacz")||l.size()>=41+240)return t;
        int target=-1;
        for(var e:t.rows().entrySet()){
            var q=e.getValue();
            if(q.money())continue;
            if(q.cost()<=t.cap()||q.special())return t;
            if(SKS.equals(q.key())){
                if(target!=-1||q.cost()!=6)return t;
                target=e.getKey();
            }
        }
        if(target<0)return t;
        int root=Pockets.root(target);
        ItemStack replacement;
        Split made;
        Assay ammo;
        try{
            var input=l.stock(target);
            made=TaCZMagazine.split(input);
            if(made==null)return t;
            ammo=Assay.assess(made.rounds(),rates);
            if(!ammo.key().equals(AMMO)||ammo.price(7)>t.cap()||made.rounds().getCount()!=7)return t;
            replacement=made.empty();
            if(Pockets.inside(target)){
                boolean tools=Pockets.tool(target);
                replacement=l.item(root).copy();
                var slots=new ArrayList<>(TravelBags.contents(replacement,tools));
                slots.set(Pockets.position(target),made.empty());TravelBags.replace(replacement,tools,slots);
                if(!ItemStack.matches(TravelBags.contents(replacement,tools).get(Pockets.position(target)),made.empty()))return t;
            }
        }catch(RuntimeException|LinkageError failure){return t;}
        var rows=new LinkedHashMap<Integer,Assay>();
        t.rows().forEach((k,v)->{if(v.money())rows.put(k,v);});
        // Only the detached fresh record is changed. The proof, both stacks and the owner
        // origin are written in one death transaction. No later inventory search.
        int slot=l.append(made.rounds(),Outfit.Place.loose());
        if(root<36)l.death.getMainInventory().set(root,replacement);
        else if(root<40)l.death.getArmorInventory().set(root-36,replacement);
        else if(root==40)l.death.getOffHandInventory().set(0,replacement);
        else l.death.getAdditionalItems().set(root-41,replacement);
        rows.put(slot,ammo);
        var p=l.policy;p.putBoolean("magazine",true);p.putUUID("mag_origin",l.id);
        p.putInt("mag_slot",target);p.putInt("mag_rounds",7);p.putString("mag_model",SKS);
        return t.withRows(rows);
    }
}
