package fw.wander;

/** Server time in ticks. Client animation, audio cues and contact all read the same phase. */
public enum Move {
    IDLE(0,0), CUT(11,28), WARD(7,38), CRUSH(17,38), TOLL(14,78),
    CROSS(13,51), RIPOSTE(8,24), FADE(8,46), STAB(9,24),
    SCRIPT(24,52), LEAP(8,30), FORGE(19,43), INLAY(12,30),
    DRAW(22,39), FAN(30,55), SCOPE(39,70), BUTT(9,30);
    public static final Move[] ALL=values();
    public final int impact,length;
    Move(int hit,int duration){impact=hit;length=duration;}
    public boolean aims(){return this==SCOPE||this==DRAW||this==FAN;}
    public int lock(){return impact-(this==SCOPE?12:aims()?6:5);}
}
