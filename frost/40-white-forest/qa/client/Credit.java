package fw.forestproof;

import static fw.forestproof.ForestProof.*;
import static fw.forestproof.Probe.*;
import static fw.forestproof.Checks.*;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** One real local player. Vary who deals the last damage without emulating logins.
 * All directed attacks and the extra dummy live exclusively in a disposable copy. */
final class Credit {
    static LivingEntity guardian(String id) {
        for (var e:l.getAllEntities()) {
            if (e instanceof LivingEntity a && a.isAlive() && a.getTags().contains(id)
                    && a.getTags().contains("whiteforest")) return a;
        }
        throw new IllegalStateException(id);
    }
    static void assist(String k) {
        jump(k.equals("mistress")?at(.5,-15,87.5):at(218.5,44,-38.5),true);
        add(15,()->{
            var who=guardian(k);
            var bot=FakePlayerFactory.get(l,new GameProfile(
                UUID.fromString("021eea51-a45c-414f-8045-24996a2a380a"),"FakeHelper"));
            bot.moveTo(p.position());
            float hp=who.getHealth();
            ck(!who.hurt(l.damageSources().playerAttack(bot),4f) && who.getHealth()==hp,"no automated attack "+k);
            boolean wounded=who.hurt(l.damageSources().playerAttack(p),5f);
            ck(wounded && who.getHealth()<hp && who.isAlive(),"contribution "+k);
            ck(!marked().contains(k),"no premature victory "+k);
        });
        add(120,()->{
            var who=guardian(k);
            ck(who.hurt(l.damageSources().generic(),12000f) && !who.isAlive(),"other final damage "+k);
        });
        checkMark(k,true);
    }
    static void sequence(){
        jump(at(-2.5,184,104.5),true); checkMark("threshold",true);
        area("lock1");pass("lock1",42);pass("lock2",87);
        jump(at(143.5,72,-39.5),true);checkMark("cascade",true);
        jump(at(153.5,48,-14.5),true);
        add(28,()->{
            var hart=guardian("hart");
            ck(hart.hurt(l.damageSources().generic(),12000f)&&!hart.isAlive(),"inactive observer witnessed hart death");
        });
        checkMark("hart",false);
        assist("apprentice");
        area("crown");
        for(String v:STAVES)pass(v,18);
        add(54,()->{});
        jump(at(48.5,7,135.5),true);checkMark("vigil",true);
        jump(at(.5,-15,87.5),true);
        add(36,()->{
            var who=guardian("mistress");
            var copy=(LivingEntity)who.getType().create(l);
            copy.addTag("whiteforest");copy.addTag("mistress");
            copy.moveTo(who.position().add(3,0,0));l.addFreshEntity(copy);
            ck(!who.getUUID().equals(copy.getUUID()) && copy.hurt(l.damageSources().playerAttack(p),12000f)
                &&!copy.isAlive(),"doppelganger with the same type and tags");
        });
        checkMark("mistress",false);
        add(1,()->testPos("mistress",0));
        assist("mistress");
        add(1,()->testPos("mistress",15));
        checkMark("memory",false);
        add(1,()->ck(marked().size()==5,"only earned marks "+marked()));
    }
    private Credit(){}
}
