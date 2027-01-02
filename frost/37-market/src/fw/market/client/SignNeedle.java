package fw.market.client;

import fw.market.BoardBearing;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The red half of the postal compass swivels above the board you just used.
 * Each traveller sees their own choice. No markers follow anyone into the wild. */
final class SignNeedle extends Carving {
    private static final ResourceLocation BOARD=ResourceLocation.fromNamespaceAndPath("frostmarket","board");
    private static BlockPos base;
    private static long opened,changed,until;
    private static double start;
    private static BoardBearing selected;
    private double turn,lift,size;
    SignNeedle(WorkRenderer renderer){super(renderer);}
    static void clear(){base=null;selected=null;until=changed=0;start=0;}
    private static boolean board(Level world,BlockPos at){
        return world.hasChunkAt(at)&&BuiltInRegistries.BLOCK.getKey(world.getBlockState(at).getBlock()).equals(BOARD);
    }
    static void point(BoardBearing bearing){
        var game=Minecraft.getInstance();var p=game.player;var world=game.level;
        if(p==null||world==null||world.dimension()!=Level.OVERWORLD){clear();return;}
        long now=Util.getMillis();
        if(base==null||!base.closerToCenterThan(p.position(),6)||!board(world,base)||!board(world,base.above())){
            clear();double best=36;
            var at=p.blockPosition();
            for(var pos:BlockPos.betweenClosed(at.offset(-6,-6,-6),at.offset(6,6,6))){
                double d=pos.distToCenterSqr(p.position());
                if(d<best&&board(world,pos)&&board(world,pos.above())){
                    base=pos.immutable();best=d;
                }
            }
        }
        if(!bearing.equals(selected)||now>=until){
            boolean fresh=selected==null||now>=until;
            if(fresh)opened=now;
            start=fresh?BoardBearing.look(p.getYRot()):angle(now);
            changed=now;selected=bearing;
        }
        keep();
    }
    static void keep(){until=Util.getMillis()+22000;}
    static double angle(long stamp){
        return selected==null?0:selected.swing(start,stamp-changed);
    }
    boolean render(RenderLevelStageEvent event,Level level,Vec3 eye,MultiBufferSource buffers){
        if(selected==null||base==null)return false;
        long stamp=Util.getMillis();
        if(stamp>=until){clear();return false;}
        if(!base.closerToCenterThan(eye,22)||!board(level,base)||!board(level,base.above())||
           !level.getBlockState(base.above(2)).getCollisionShape(level,base.above(2)).isEmpty())return false;
        if(!event.getFrustum().isVisible(new AABB(base.above(2)).inflate(.78)))return false;
        var local=Vec3.atBottomCenterOf(base).subtract(eye);
        var pose=event.getPoseStack();
        lift=Math.min(1,Math.min((until-stamp)/510.,(stamp-opened)/350.));
        turn=angle(stamp);
        // The pavilion has a wall sign directly above the board and posts
        // behind it. Keep the entire sweep inside the cap, at the same azimuth.
        size=level.getBlockState(base.above(2)).isAir()?1:.54;
        var light=LevelRenderer.getLightColor(level,base.above(2));
        pose.pushPose();
        pose.translate(local.x,local.y+1.79,local.z);
        paint.begin(pose,buffers,LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light)),false);
        m.eye(-local.x,-local.y-1.79,-local.z);
        sculpt();paint.finish();pose.popPose();
        return true;
    }
    @Override void draw(){
        finish(METAL);
        m.push();m.scale(size,Math.max(.003,lift)*size,size);
        b(0,1.1,0,3.8,2.1,3.8,IRON);b(0,2,0,3.1,.95,3.1,LIGHT);
        b(0,6.6,0,1.25,9.3,1.25,BRASS);
        pivot(0,8.2,0,0,-turn,0);
        b(0,0,0,1.4,1.65,19,INK);b(0,0,-3.45,1.62,1.88,7.9,0xc43224);
        for(int i=0;i<5;i++){
            double w=1.6+i*1.6;double z=-12.3+i*1.2;
            b(0,0,z,w,1.7+i*.26,1.2,i==0?LIGHT:i==4?0x962418:0xe24320);
        }
        b(0,0,7.82,1.55,3.1,4.7,0x29716b);b(0,0,9.8,2,3.7,.74,LIGHT);
        b(0,0,0,2.4,2.28,2.5,COPPER);b(0,1.57,0,1.82,.81,1.83,LIGHT);
        end();m.pop();
    }
}
