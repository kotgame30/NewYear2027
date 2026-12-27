package fw.snowroot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Original sanctuary lighting, blended at the tree. Never replace the overworld effects registry. */
public final class Nights {
    private static Vec3 v=Vec3.ZERO;
    private static float weight;
    public static Vector3f sample(ClientLevel world,int block,int sky,Vector3f rgb) {
      // The vanilla light texture is filled in row-major order. Test the map once per rebuild.
      if(block==0&&sky==0){
          var m=Minecraft.getInstance();
          var eye=m.gameRenderer.getMainCamera().getPosition();
          weight=Site.ambience(world,eye);
          if(weight>0)v=Site.local(eye);
      }
      if(weight<=0)return rgb;
      float warm=Mth.clamp((float)((31.-Math.hypot(v.x-32,v.z+45))/13.),0,1)*Mth.clamp(1f-(float)Math.abs(v.y-79)/22,0,1);
      float bloom=Mth.clamp((float)((44.-Math.hypot(v.x-193,v.z+119))/23.),0,1);
      float l=block/15f,s=sky/15f;
      float b=l*(.27f+l*.58f),s2=s*s;
      float f=Math.max(.0f,s2-.62f);
      float r=.092f+b*.89f+.485f*s2+.50f*f;
      float g=.143f+b*.974f+.541f*s2+.179f*f;
      float k=.238f+b+.686f*s2-.18f*f;
      float u=warm*l*l;
      // Reflected candlelight, strongest around the writing table and the rings of the archive.
      float keeper=Mth.clamp((float)((17.-Math.hypot(v.x-16,v.z+44))/10.),0,1)*Mth.clamp(1f-(float)Math.abs(v.y-79)/9,0,1);
      float rings=Mth.clamp((float)((21.-Math.hypot(v.x-49,v.z+42))/14.),0,1)*Mth.clamp(1f-(float)Math.abs(v.y-77)/12,0,1);
      float c=(keeper*.62f+rings*.53f);
      r+=c*(.11f+.37f*b);g+=c*(.04f+.051f*b);k-=c*(.03f+.25f*b);
      float mouth=Mth.clamp((float)((30.-Math.hypot(v.x-3,v.z-111))/17.),0,1)*Mth.clamp(1f-(float)Math.abs(v.y-185)/12,0,1);
      k+=mouth*s2*.1f;r+=mouth*s2*.029f;
      float mist=Mth.clamp(1f-(float)Math.hypot(v.x-211,v.z-57)/57,0,1)*Mth.clamp(1f-(float)Math.abs(v.y-33)/49,0,1);
      r+=mist*.074f+bloom*.123f;g+=mist*.105f+bloom*.072f;k+=mist*.19f+bloom*.111f;
      float gain=weight*(1-.42f*s2);
      return rgb.set(Mth.lerp(gain,rgb.x,r+u*.36f+bloom*b*.33f),
              Mth.lerp(gain,rgb.y,g-u*.08f-bloom*b*.1f),Mth.lerp(gain,rgb.z,k-u*.48f+bloom*b*.17f));
    }
    private Nights(){}
}
