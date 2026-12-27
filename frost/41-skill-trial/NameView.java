package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.client.*;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.network.chat.Component;
import com.mojang.authlib.GameProfile;

/** Isolated visual comparison. RemotePlayer is a client-side stand-in, not another account. */
final class NameView {
    static final String CACHE="com.github.cakilgan.keepitsecret.net.ClientRuleCache";
    static final BlockPos pad=new BlockPos(1696,244,-1568);
    static UUID npc;
    static RemotePlayer ally,rival;
    static ServerBossEvent bar;
    static RemotePlayer stand(Minecraft m,String nickname,double dx) {
        var p=new RemotePlayer(m.level,new GameProfile(UUID.nameUUIDFromBytes(nickname.getBytes(java.nio.charset.StandardCharsets.UTF_8)),nickname));
        p.setNoGravity(true);
        p.setId(nickname.equals("Scout")?214700001:214700002);
        p.moveTo(pad.getX()+.5+dx,244,pad.getZ()+8.5,180,0);
        p.setYHeadRot(180);p.setYBodyRot(180);
        m.level.addEntity(p);return p;
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        var server=m.getSingleplayerServer();
        if(t==34){
            m.setScreen(null);m.options.guiScale().set(2);m.resizeDisplay();
            m.options.hideGui=false;
            m.setWindowActive(true);
        }
        if(t==45||t==168||t==213||t==260||t==306)server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayers().getFirst();var w=p.serverLevel();
                boolean wall=t==168||t==213;
                if(t==45){
                    w.setDayTime(3500);w.setWeatherParameters(1200,0,false,false);
                    p.setGameMode(GameType.CREATIVE);
                    p.getInventory().clearContent();
                    for(var q:BlockPos.betweenClosed(pad.offset(-9,-1,-4),pad.offset(9,-1,12)))
                        w.setBlock(q,Blocks.DEEPSLATE_TILES.defaultBlockState(),3);
                    p.teleportTo(w,1696.5,244,-1567.5,0,0);
                    w.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,new net.minecraft.world.phys.AABB(pad.south(8)).inflate(1.0))
                       .stream().filter(v->v.isNoAi()&&v.hasCustomName()).forEach(Entity::discard);
                    var mob=EntityType.VILLAGER.create(w);mob.setNoAi(true);mob.setCustomName(Component.literal("Проводник"));
                    mob.setCustomNameVisible(true);mob.moveTo(1696.5,244,-1559.5,180,0);
                    w.addFreshEntity(mob);npc=mob.getUUID();
                    bar=new ServerBossEvent(Component.literal("Страж прохода  ·  проверка подписи"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
                    bar.addPlayer(p);bar.setProgress(.68F);
                }
                for(var q:BlockPos.betweenClosed(pad.offset(-5,0,4),pad.offset(5,3,4)))
                    w.setBlock(q,(wall?Blocks.STONE_BRICKS:Blocks.AIR).defaultBlockState(),3);
                for(var key:List.of("MOBS","PLAYERS")){
                    @SuppressWarnings("unchecked")
                    var id=(GameRules.Key<GameRules.BooleanValue>)field("com.github.cakilgan.keepitsecret.rules.KeepItSecretGameRules",key);
                    server.getGameRules().getRule(id).set(t==213||t==260,server);
                }
                if(t==306){
                    bar.removeAllPlayers();
                    if(w.getEntity(npc)!=null)w.getEntity(npc).discard();
                }
            }catch(Throwable failure){d.broken=failure;}
        });
        if(t==115){
            var board=m.level.getScoreboard();var team=board.addPlayerTeam("qa041");
            ally=stand(m,"Scout",2.4);rival=stand(m,"Ranger",-2.4);
            board.addPlayerToTeam(ally.getScoreboardName(),team);
            board.addPlayerToTeam(m.player.getScoreboardName(),team);
        }
        if(t==156||t==201||t==248||t==292){
            String key=t==156?"clear":t==201?"off":t==248?"on":"clear-on";
            row("namesAB","scene",key,"server",field(CACHE,"SERVER_RULES"),
                "mobs",field(CACHE,"HIDE_MOB_NAMES"),"players",field(CACHE,"HIDE_PLAYER_NAMES"),
                "allied",m.player.isAlliedTo(ally),"other",m.player.isAlliedTo(rival),
                "wall",!m.level.getBlockState(pad.offset(0,1,4)).isAir(),"sight",m.player.hasLineOfSight(ally),
                "valid",m.level.getEntity(ally.getId())==ally&&m.level.getEntity(rival.getId())==rival);
            Display.shot(m,key);
        }
        if(t==320){end();m.stop();}
    }
}
