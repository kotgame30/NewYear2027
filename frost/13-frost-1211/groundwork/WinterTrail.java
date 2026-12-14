package groundwork;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

final class WinterTrail {
    private static final String[] DIRECTIONS={"восток","юго-восток","юг","юго-запад","запад","северо-запад","север","северо-восток"};
    private static final DustParticleOptions RED=new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(0xff3048).toVector3f(),1.7f);
    private static final DustParticleOptions GREEN=new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(0x20ff98).toVector3f(),1.7f);
    private static final DustParticleOptions GOLD=new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(0xffc33b).toVector3f(),1.7f);
    private static final String[] ARROWS={"↑","↗","→","↘","↓","↙","←","↖"};

    static MutableComponent button(String label,String command) {
        return Component.literal("["+label+"]").withStyle(s->s.withColor(ChatFormatting.AQUA)
            .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/frost "+command)));
    }

    static Component guide(ServerPlayer p,BlockPos target,WinterEvents.Kind kind,double distance,Settings.Winter cfg) {
        double angle=Math.atan2(target.getZ()+.5-p.getZ(),target.getX()+.5-p.getX());
        int bearing=(int)Math.round((Math.toDegrees(angle)-90-p.getYRot())/45);
        String direction=ARROWS[Math.floorMod(bearing,8)]+" "+DIRECTIONS[Math.floorMod((int)Math.round(angle*4/Math.PI),8)];
        boolean rush=kind==WinterEvents.Kind.RUSH;
        int range=rush?cfg.zone():cfg.radius();
        double dy=target.getY()+1-p.getY();
        String clue;
        if (distance>range) {
            int step=distance>100?50:10;
            int near=(int)(distance/step)*step;
            clue=direction+" • "+near+"–"+(near+step)+" блоков до центра";
        } else if (rush) clue="Ты в золотой зоне. Ищи жёлтые блоки с вопросом.";
        else if (Math.abs(dy)>range) clue=dy>0?"След выше. ":"След ниже. ";
        else return Component.literal("❄ Ты у цели • /frost claim").withStyle(ChatFormatting.GREEN);
        return Component.literal(clue).withStyle(ChatFormatting.YELLOW);
    }

    static void show(ServerPlayer p,BlockPos target,WinterEvents.Kind kind) {
        var color=switch(kind) {
            case BAG -> RED;
            case LIGHTS -> GREEN;
            case RUSH -> GOLD;
        };
        double x=target.getX()+.5,y=target.getY()+1.6,z=target.getZ()+.5;
        var level=p.serverLevel();
        level.sendParticles(p,color,false,x,y,z,16,.44,.28,.44,0);
        level.sendParticles(p,ParticleTypes.END_ROD,false,x,y+1,z,5,.24,.48,.24,.015);
        double angle=level.getGameTime()*.08;
        for (int i=0;i<4;i++) {
            double a=angle+i*Math.PI/2;
            level.sendParticles(p,GOLD,false,x+.75*Math.cos(a),y+.45+.3*Math.sin(a+angle),z+.75*Math.sin(a),
                3,.035,.035,.035,0);
        }
    }

    static void chime(ServerPlayer p) {
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.55f,1.2f);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.75f,1.5f);
    }
}
