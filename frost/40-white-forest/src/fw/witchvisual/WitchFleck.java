package fw.witchvisual;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import static fw.witchvisual.WitchContact.Mark;

/** Airborne splinters last less than a second. Only the shield gives a warm glint. */
final class WitchFleck extends TextureSheetParticle {
    private static final boolean PROFILE=Boolean.getBoolean("fw.witch.fxqa");
    private static final java.util.EnumSet<Mark> seen=java.util.EnumSet.noneOf(Mark.class);
    private final float spin;
    private final boolean edge;
    WitchFleck(ClientLevel l,SpriteSet sprites,Mark kind,double x,double y,double z,double vx,double vy,double vz){
        super(l,x,y,z);
        pickSprite(sprites);
        edge=kind==Mark.GUARD;
        boolean fall=kind==Mark.SHED;
        boolean shatter=kind==Mark.FRACTURE;
        hasPhysics=true;
        setSize(.035f,.035f);
        xd=vx;zd=vz;yd=vy+(fall?.016:shatter?.057:.038);
        gravity=fall?.23f:shatter?.54f:.29f;
        friction=fall?.956f:.90f;
        quadSize=(edge?.106f:fall?.149f:shatter?.126f:.085f)*(.77f+random.nextFloat()*.46f);
        oRoll=roll=random.nextFloat()*6.28318f;
        spin=(random.nextBoolean()?1:-1)*(.13f+random.nextFloat()*.28f);
        lifetime=(edge?4:fall?13:shatter?10:6)+random.nextInt(4);
        if(PROFILE && seen.add(kind))System.out.println("WITCH_FLECK kind="+kind+" sprite="+sprite.contents().name());
    }
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override protected int getLightColor(float delta){return LightTexture.FULL_BRIGHT;}
    @Override public float getQuadSize(float delta) {
        float t=(age+delta)/lifetime;
        var camera=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float near=Mth.clamp((float)(camera.distanceToSqr(x,y,z)-.13)*1.7f,0,1);
        return quadSize*near*(edge?1.12f-.6f*t:1-.39f*t*t);
    }
    @Override public void tick(){
        super.tick();
        if(removed)return;
        oRoll=roll;
        if(!onGround)roll+=spin;
        alpha=Math.min(1,(lifetime-age)*.245f);
    }
}
