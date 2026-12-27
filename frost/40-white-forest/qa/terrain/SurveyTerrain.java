package fw.forestsurvey;

import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// Offline pre-generation of the *unmodified* terrain in a disposable reference save.
// No command, force-load ticket, active player, custom block or update on the live save.
@Mod("forestsurvey")
public final class SurveyTerrain {
    private static final int X0=-20,Z0=24,NX=46,NZ=46;
    private int index;
    public SurveyTerrain(){
        if(Boolean.getBoolean("survey.whiteforest") && Files.isRegularFile(Path.of("allow-survey.txt")))
            NeoForge.EVENT_BUS.addListener(this::tick);
    }
    void tick(ServerTickEvent.Post event){
        var s=event.getServer();
        if(!s.isDedicatedServer()||s.getPlayerCount()!=0||index>=NX*NZ)return;
        long start=System.nanoTime();
        do {
            int z=Z0+index/NX, a=index%NX;
            int x=X0+((z&1)==0?a:NX-1-a);
            var chunk=s.overworld().getChunk(x,z);
            if(chunk.getPos().x!=x||chunk.getPos().z!=z)throw new IllegalStateException("Mismatch");
            chunk.setUnsaved(true);
            index++;
            if(index%NX==0)System.out.println("FOREST PATROL "+index+" / "+(NX*NZ));
        }while(index<NX*NZ && System.nanoTime()-start<34000000L);
        if(index==NX*NZ){
            System.out.println("FOREST SURVEY COMPLETE");
            s.halt(false);
        }
    }
}
