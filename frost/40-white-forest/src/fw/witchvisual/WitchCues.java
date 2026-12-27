package fw.witchvisual;

import java.util.List;
import static fw.witchvisual.WitchSpellGeometry.*;

/** The 20 Hz cue sheet is also read by the offline film editor.
 * A projectile launch requires a successful addFreshEntity in a live cast.
 * Locked ground cues follow the target chosen at the beginning of the cast.
 */
final class WitchCues {
    private WitchCues() {}
    enum Source { ACTOR, GROUND, PROJECTILE }
    record Cue(int clip,int tick,String sound,float volume,float pitch,Source origin) {}
    private static Cue at(int clip,int tick,String asset,float gain,float pitch) {
        return new Cue(clip,tick,asset,gain,pitch,Source.ACTOR);
    }
    private static Cue ground(int clip,int tick,String asset,float gain,float pitch) {
        return new Cue(clip,tick,asset,gain,pitch,Source.GROUND);
    }
    private static Cue shot(int id, int index, float gain, float pitch) {
        return new Cue(id,launch(id==17,index),"quill",gain,pitch,Source.PROJECTILE);
    }

    private static final List<Cue> CASTS=List.of(
        at(6,7,"mirror",.47f,.84f),
        at(7,1,"edge",.32f,.72f),
        at(8,3,"creak",.58f,.91f), at(8,20,"rupture",.92f,1), at(8,48,"mirror",.52f,.89f),
        at(9,3,"hush",.53f,.78f), at(9,23,"splinter",.55f,.81f), at(9,49,"staff",.53f,.82f),
        at(10,1,"edge",.67f,.94f), at(10,SLASH-1,"slice",.82f,1.05f),
        at(11,3,"mirror",.43f,1.17f), shot(11,0,.68f,.89f),
        at(12,5,"staff",.49f,.95f), ground(12,17,"creak",.58f,1.13f),
        ground(12,ROOTS,"splinter",.74f,.85f),
        at(13,1,"vanish",.69f,1.08f), at(13,22,"edge",.62f,.72f), at(13,DASH-1,"slice",.86f,.86f),
        at(14,3,"hush",.37f,1.2f), at(14,REFLECTION-1,"mirror",.79f,.97f),
        at(15,1,"creak",.61f,1.31f), at(15,ABYSS,"heave",.89f,.91f),
        at(16,3,"vanish",.4f,.79f), ground(16,SILENCE,"hush",.54f,.89f),
        at(17,4,"edge",.43f,1.14f),
        shot(17,0,.49f,1.08f), shot(17,1,.49f,.94f), shot(17,2,.49f,1.03f)
    );

    // At most one foot can land in a tick. Reverse travel across the lateral
    // cycle swaps the two contact edges. No ticks accumulate while stationary.
    static Cue step(int id,float before,float after,int sign){
        if(!WitchStride.moving(id)||after<=before)return null;
        int period=WitchStride.period(id);
        for(int leg=0;leg<2;leg++){
            float zero=WitchStride.offset(id,leg==1);
            float contact=id==4&&sign<0?-(zero+WitchStride.duty(id)-.069f):zero+.078f;
            if(Math.floor(before/period-contact)<Math.floor(after/period-contact)){
                float pitch=(id==3?1.06f:id==5?.9f:.96f)+(leg==0?-.036f:.036f);
                return at(id,(int)Math.ceil(after),"tread",id==3?.37f:.25f,pitch);
            }
        }
        return null;
    }

    static final List<Cue> EVENTS;
    static {
        var all=new java.util.ArrayList<>(CASTS);
        for(int id=2;id<=5;id++)for(int t=1;t<=WitchStride.ticks(id);t++){
            Cue step=step(id,t-1,t,1);
            if(step!=null)all.add(step);
        }
        EVENTS=List.copyOf(all);
    }

    static int base(int clip){return clip<18?clip:clip-(clip<=21?8:7);}
    static Cue cue(int clip,int tick) {
        int base=base(clip);
        if(base<2||tick<1||tick>72)return null;
        for(int i=0;i<EVENTS.size();i++) {
            var c=EVENTS.get(i);
            if(c.clip==base && c.tick==tick)return c;
        }
        return null;
    }
}
