package fw.aware.mixin;
import fw.aware.DefenseTargets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.*;

/** The combat AI's internal target must change along with vanilla Mob.target. */
@Pseudo @Mixin(targets="fw.rimewild.Denizen",remap=false)
abstract class Den implements DefenseTargets.ForestLink {
    @Unique private DefenseTargets.Scripted frosteye$link;
    @Unique private boolean frosteye$grounded;
    public void frosteye$brain(DefenseTargets.Scripted controller){frosteye$link=controller;}
    public boolean frosteye$canHear(ServerPlayer p){return frosteye$link!=null&&frosteye$link.frosteye$canHear(p);}
    public ServerPlayer frosteye$target(){
        if(frosteye$link!=null&&frosteye$link.frosteye$target()!=null)return frosteye$link.frosteye$target();
        return ((Mob)(Object)this).getTarget() instanceof ServerPlayer p?p:null;
    }
    public void frosteye$face(ServerPlayer p){if(frosteye$link!=null)frosteye$link.frosteye$face(p);}
    public void frosteye$ground(boolean on){frosteye$grounded=on;}
    public boolean frosteye$area(){return frosteye$grounded;}
}
