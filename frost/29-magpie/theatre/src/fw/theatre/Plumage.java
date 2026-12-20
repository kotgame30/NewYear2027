package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Textured cuboids in the same model coordinates as BoneMesh. */
final class Plumage {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(
        "frosttheatre","textures/entity/magpie_plumes.png");
    static final RenderType TYPE=RenderType.entityCutoutNoCull(ATLAS);
    private final Matrix4f frame=new Matrix4f();
    private final Vector3f normal=new Vector3f();

    // Vertex index bit order X Y Z. Opposite faces use opposite winding.
    private static final int[][] SIDE={
        {0,0,-1,0,2,3,1},{0,0,1,4,5,7,6},
        {-1,0,0,0,4,6,2},{1,0,0,5,1,3,7},
        {0,1,0,2,6,7,3},{0,-1,0,0,1,5,4}
    };
    void draw(PoseStack.Pose root, VertexConsumer out, FlightWings wings, int light,int overlay){
        for(int p=0;p<FlightWings.PANEL_COUNT;p++){
            Matrix4f side=wings.panel[p];
            root.pose().mul(side,frame);
            float[] b=FlightWings.SHAPE[p%3];
            for(int[] face:SIDE){
                side.transformDirection(face[0],face[1],face[2],normal);
                root.transformNormal(normal,normal);
                for(int o=0;o<b.length;o+=7) {
                    int tile=(int)b[o+6];
                    for(int i=0;i<4;i++){
                        int corner=face[p<3?6-i:3+i];
                        float x=b[o+((corner&1)==0?0:3)];
                        float y=b[o+((corner&2)==0?1:4)];
                        float z=b[o+((corner&4)==0?2:5)];
                        float u=(16*(tile%4)+(i==0||i==3?.5f:15.5f))/64;
                        float v=(16*(tile/4)+(i<2?15.5f:.5f))/32;
                        out.addVertex(frame.m00()*x+frame.m10()*y+frame.m20()*z+frame.m30(),
                            frame.m01()*x+frame.m11()*y+frame.m21()*z+frame.m31(),
                            frame.m02()*x+frame.m12()*y+frame.m22()*z+frame.m32(),
                            -1,u,v,overlay,light,normal.x,normal.y,normal.z);
                    }
                }
            }
        }
    }
}
