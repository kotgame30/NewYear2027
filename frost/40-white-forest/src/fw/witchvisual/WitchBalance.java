package fw.witchvisual;

/** Dungeon-boss tuning. Timelines/hit geometry intentionally remain the authored originals. */
public final class WitchBalance {
    private WitchBalance(){}
    public static final float BOSS_HP=500f, CRYSTAL_HP=12f;
    public static final double MOVE_SPEED=.265, KNOCKBACK_RESISTANCE=.82;
    public static float attack(WitchBrain.Spell spell,int phase){
        boolean p2=phase==2;
        return switch(spell){
            case SLASH -> p2?15:12;
            case FAN -> p2?8:7;
            case ROOTS -> p2?12:10;
            case DASH -> p2?16:13;
            case ABYSS -> p2?14:11;
            case CRYSTALS -> 6;
            default -> 0;
        };
    }
    /** A visible vulnerable boss, not an invulnerability gate. Crystals grant only 6% per survivor. */
    public static float incoming(int phase,String state,float frame,int commit,int destroyed){
        if(state.equals("DETECT"))return .65f;
        if(state.equals("TRANSITION"))return .45f;
        float crystals=phase==2?1f-.06f*(3-Integer.bitCount(destroyed&7)):1f;
        if(state.equals("CAST")&&frame<commit)return crystals*(phase==2?.70f:.80f);
        return crystals;
    }
    public static int recovery(int phase){return phase==2?10:14;}
    /** Extra room to counter the committed lunges. The curse releases the caster
     * when the gesture ends. Its stationary field continues independently. */
    public static final int CURSE_RELEASE=40;
    public static int recovery(WitchBrain.Spell spell,int phase){
        if(spell==null)return recovery(phase);
        return recovery(phase)+switch(spell){
            case DASH -> 7;
            case ABYSS,CRYSTALS -> 4;
            case ROOTS -> 2;
            case SILENCE -> 22;
            default -> 0;
        };
    }
    public static int cooldown(int base,int phase){return phase==2?Math.max(1,(int)Math.round(base*.82)):base;}
    public static float phaseProgress(float health,float max,int phase){float half=max*.5f;return Math.max(0,Math.min(1,phase==1?(health-half)/half:health/half));}
}
