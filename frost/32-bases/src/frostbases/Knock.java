package frostbases;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;

/** Optional two-height knock for the outside of an already authorized secret door.
 * Ephemeral progress is private to one player and never acts as a credential. */
final class Knock {
    private static final String[] OPTIONS = {"","101","010","110","001","1001","0110"};
    private record Attempt(int length,long at) {}
    private final Map<UUID,Attempt> attempts = new HashMap<>();
    private int index;
    int index() { return index; }
    void choose(int i) {
        index = i>=0 && i<OPTIONS.length ? i : 0;
        attempts.clear();
    }
    void cycle() { choose((index+1)%OPTIONS.length); }
    boolean accept(ServerPlayer p, boolean upper) {
        if (index==0) return true;
        var id=p.getUUID();
        long tick=p.serverLevel().getGameTime();
        Attempt prev=attempts.get(id);
        if (prev!=null && tick-prev.at()<5) {
            attempts.put(id,new Attempt(prev.length(),tick));
            return false;
        }
        attempts.values().removeIf(t->tick-t.at()>Rules.KNOCK_TIME.get());
        prev=attempts.get(id);
        int step=prev==null?0:prev.length();
        String pattern=OPTIONS[index];
        char stroke=upper?'1':'0';
        int matched=pattern.charAt(step)==stroke?step+1:pattern.charAt(0)==stroke?1:0;
        if (attempts.size()>=24) attempts.clear();
        // Very quiet, private feedback: neighbours do not learn the rhythm from chat or subtitles.
        p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(),SoundSource.BLOCKS,.38f,upper?1.31f:.69f);
        if (matched==pattern.length()) {
            attempts.clear();
            return true;
        }
        attempts.put(id,new Attempt(matched,tick));
        return false;
    }
}
