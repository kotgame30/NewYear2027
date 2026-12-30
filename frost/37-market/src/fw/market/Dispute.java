package fw.market;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import static fw.market.Foma.Act.*;

/** The only lasting consequences are personal grudges and a short roadside closure.
 * The trader carries no item entities and his cargo is always read from the same ledger. */
final class Dispute {
    private static final String NOTES="fomaGrudges", BREAK="fomaReturns";
    private final Foma f;
    private ServerPlayer attacker;
    private long warning,blow=-1,speakAfter;
    private int level;
    long lastHit=-200;
    boolean down;
    Dispute(Foma actor){f=actor;}
    static long until(){return Ledger.data().getLong(BREAK);}
    static boolean closed(){return Ledger.now()<until();}
    void arrival(){
        if(until()==0)return;
        if(closed()){
            // A reload mid-break resumes in a locked car, never in the sales pose.
            if(!f.travelling()){
                f.shutTrunk();f.routine.arriving();
                f.setHealth(Math.clamp(1+(1800-(until()-Ledger.now()))/60f,1,f.getMaxHealth()));
            }
            return;
        }
        reopen();
    }
    void reopen(){
        if(until()==0||closed()||down)return;
        f.setHealth(Math.max(f.getHealth(),f.getMaxHealth()*.6f));
        if(Ledger.update(r->{r.remove(BREAK);return null;})==null)f.voice.react(f,null,"return");
    }
    private CompoundTag record(ServerPlayer p){
        return Ledger.data().getCompound(NOTES).getCompound(p.getStringUUID());
    }
    int attitude(ServerPlayer p){
        var r=record(p);
        return r.getLong("remember")>Ledger.now()?-r.getInt("severity"):0;
    }
    static boolean suspended(ServerPlayer p){
        return Ledger.data().getCompound(NOTES).getCompound(p.getStringUUID()).getLong("until")>Ledger.now();
    }
    boolean banned(ServerPlayer p){return suspended(p);}
    boolean allow(ServerPlayer p){
        if(!banned(p))return !down;
        f.routine.scold();return false;
    }
    void hit(LivingEntity who){
        lastHit=Ledger.now();
        if(who instanceof ServerPlayer p)hit(p,false);
        else if(who instanceof Mob mob&&!down)f.guard.injured(mob);
    }
    void hit(ServerPlayer p,boolean brawl){
        long now=Ledger.now();
        // TaCZ can report the normal and armour-piercing portions of one shot separately.
        if(attacker==p&&now==blow&&(!down||level==3))return;
        attacker=p;blow=now;
        level=down?3:Math.min(3,1-attitude(p));
        warning=now+(level>1?94:38);
        long ban=now+switch(level){case 1->600;case 2->2400;default->6000;};
        var note=new CompoundTag();
        note.putInt("severity",level);note.putLong("until",ban);note.putLong("remember",ban+4800);
        Ledger.update(root->{
            var notes=root.getCompound(NOTES);
            for(String id:List.copyOf(notes.getAllKeys()))
                if(notes.getCompound(id).getLong("remember")<=now)notes.remove(id);
            notes.put(p.getStringUUID(),note);root.put(NOTES,notes);
            return null;
        });
        Gelik.eject(f,p);
        if(down)return;
        f.trunk.close();
        // A punch can arrive before an earlier warning has even reached its listener.
        if(now<speakAfter)return;
        speakAfter=now+(level==1?38:108);
        f.voice.interruptCall(f);
        f.voice.react(f,p,brawl?"brawl":level==1?"attack":"warn");
    }
    boolean reacting(){
        if(attacker==null)return false;
        if(Ledger.now()<=warning&&Market.active(attacker)&&f.guard.inRange(attacker))return true;
        attacker=null;
        return false;
    }
    boolean defend(){
        if(!reacting())return false;
        f.guard.respond(attacker,level);
        return true;
    }
    void defeat(){
        if(down)return;
        down=true;f.guard.reset();
        Ledger.update(root->{root.putLong(BREAK,Ledger.now()+1800);return null;});
        f.trunk.close();attacker=null;warning=0;
        Gelik.vacateDriver(f);
        f.routine.halt();
        f.voice.react(f,null,"defeat");
        // Finish a door stroke in place. Dropping out of a seat onto the road snaps
        // through a closed door, and ejecting passengers can drop them down a bank.
        if(!f.routine.crossing()){
            f.act(DOWN);f.setPose(Pose.DYING);
        }
    }
    void recover(){
        f.routine.halt();
        if(f.action()==DOWN){
            if(f.age(0)<67)return;
            f.setPose(Pose.STANDING);
            f.act(WAIT);
        }else if(f.action()==ENTER||f.action()==EXIT){
            f.routine.drive(false);return;
        }
        down=false;
        f.guard.reset();f.feet.cancel();
        Journey.withdraw(f);
    }
    void rest(){
        if(f.getHealth()<f.getMaxHealth()*.75f&&Ledger.now()%60==0)f.heal(1);
        f.routine.evacuate();
    }
}
