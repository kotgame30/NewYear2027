package northatlas;

import net.minecraft.server.level.ServerPlayer;

/** Part of the existing atlas module. One quest receipt is already worth a
 * single spendable point. This does not change atlas packets or rank costs. */
public final class ExpeditionPoints {
    private ExpeditionPoints(){}
    public static boolean credit(ServerPlayer p,String key){
        if(!key.equals("theatre")&&!key.equals("watch")&&!key.equals("glass"))throw new IllegalArgumentException(key);
        SkillData db=SkillData.of(p);
        if(!db.player(p).quests.add("expedition/"+key))return false;
        db.setDirty();
        SkillPackets.send(p,0);
        return true;
    }
}
