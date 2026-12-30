package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.*;
import com.tacz.guns.compat.iris.IrisCompat;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** All TaCZ positioning, FOV, scope transitions and weapon poses remain native.
 * The two wrist locators have model-space pivots, so a moving magazine can be followed directly. */
public final class RifleHands {
    public static boolean attach(BedrockAnimatedModel model,PoseStack pose,MultiBufferSource source,int side){
        if(!(model instanceof BedrockGunModel gun)||!gun.getRenderHand())return false;
        var bones=gun.getIndexBones();
        int i=bones.containsKey("winter_socket_2")?2:bones.containsKey("winter_socket_10")?10:
            bones.containsKey("winter_socket_21")?21:0;
        if(i==0)return false;
        int weapon=i;
        var p=Minecraft.getInstance().player;
        if(p==null||p.isInvisible()||p.isSpectator())return true;
        var matrix=new Matrix4f(pose.last().pose());
        gun.delegateRender((root,buf,display,light,overlay)->{
            Vector3f grip=matrix.getTranslation(new Vector3f());
            float k=matrix.transformDirection(new Vector3f(0,0,1)).length()*.061f;
            boolean cradle=side<0&&weapon==21;
            Vector3f axis=matrix.transformDirection(cradle?new Vector3f(0,-.09f,1):
                new Vector3f(0,-1,side>0?.24f:weapon==2?.4f:.21f));
            if(k<.0005f||axis.lengthSquared()<.0001f||!matrix.isFinite())return;
            // The Bedrock model pass faces +Z. Convert to the same eye space as the other grips.
            var camera=new PoseStack();
            camera.scale(-1,1,-1);
            grip.mul(-1,1,-1);axis.mul(-1,1,-1);
            Mitten.hand(p,camera,source,light,side,grip,axis,side>0?"point":"hold",
                k*(weapon==2?.94f:weapon==10?1.04f:.97f),NorthArms.plan(weapon).color(),
                side<0&&weapon!=2?new Vector3f(-.53f,-1.67f,-.45f):
                    new Vector3f(side*.88f,-.96f,-.13f));
            if(!IrisCompat.endBatch(source))RenderHelper.endBatch(source);
        });
        return true;
    }
}
