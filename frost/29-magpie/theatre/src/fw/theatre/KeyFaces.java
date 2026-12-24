package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;

/** Raised enamel and chased brass attached to the front of the copper keys.
 * The two pillars carry a three-beat counter. All input is on the backing
 * blocks. Rows are merged and packed once using the theatre's own materials. */
final class KeyFaces {
    private static final float[] ID={1,0,0,0,0,1,0,0,0,0,1,0};
    private static final String[][] MARK={
        {"...###...","..###....",".###.....",".##......",".##......",".###...#.","..######.","...####..","........."},
        {"......###","....#####","...###.##","..###.#..","..##.###.",".##.##...",".#.##....","..#......",".#......."},
        {"....#....","...###...","..#####..","..#####..","..#####..","..#####..",".#######.",".........","...###..."}
    };
    private static final int[] GROUND={29,13,28};
    private static final float[][][][][] PLATES=new float[3][2][][][];
    private static final float[][][][] BEAT=new float[5][][][];
    static{
        for(int i=0;i<3;i++)for(int lit=0;lit<2;lit++){
            var parts=new ArrayList<SnowRig.Box>();
            face(parts,-6,-6,6,6,0,1,lit==0?9:10);
            face(parts,-5,-5,5,5,1,2,GROUND[i]);
            for(int y=0;y<9;y++){
                var row=MARK[i][y];
                for(int x=0;x<9;){
                    if(row.charAt(x)=='.'){x++;continue;}
                    int start=x;
                    while(x<9&&row.charAt(x)=='#')x++;
                    face(parts,start-4.5f,3.5f-y,x-4.5f,4.5f-y,2,3,lit==1?17:y>5?26:25);
                }
            }
            PLATES[i][lit]=pack(parts);
        }
        for(int step=0;step<5;step++){
            var parts=new ArrayList<SnowRig.Box>();
            face(parts,-7,-4,7,4,0,1,9);
            face(parts,-6,-3,6,3,1,2,19);
            for(int i=-1;i<=1;i++){
                int tile=step==4?17:i+2<=step?16:6;
                face(parts,4*i-1, -1.5f,4*i+1,1.5f,2,3,tile);
            }
            BEAT[step]=pack(parts);
        }
    }
    private static void face(ArrayList<SnowRig.Box> out,float x0,float y0,float x1,float y1,int d,int end,int tile){
        out.add(new SnowRig.Box(x0/16,y0/16,.002f+d*.018f,x1/16,y1/16,.002f+end*.018f,tile,62));
    }
    private static float[][][] pack(ArrayList<SnowRig.Box> boxes){
        return SnowRenderer.pack(new SnowRig.Bone[]{new SnowRig.Bone("inlay",boxes.toArray(SnowRig.Box[]::new))});
    }
    static void draw(SnowRenderer renderer,SnowDecor.Prop prop,PoseStack ps,VertexConsumer pen,int light,int overlay){
        var level=prop.getLevel();
        var pos=prop.getBlockPos();
        int fill=LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light));
        if(prop.rig.code.equals("03_02")){
            if(!pos.equals(SnowPlay.at(56,18,61)))return;
            for(int i=0;i<3;i++){
                var key=pos.offset(i-1,-1,1);
                var b=level.getBlockState(key);
                int active=b.is(Blocks.SEA_LANTERN)?1:0;
                if(active==0&&!b.is(Blocks.WAXED_CHISELED_COPPER))continue;
                ps.pushPose();
                ps.translate(i-1,-.5,1.5);
                renderer.draw(ps.last(),pen,ID,PLATES[i][active],fill,overlay);
                ps.popPose();
            }
        }else{
            int x=pos.getY()==37?-2:-3;
            var key=pos.offset(x,1,0);
            if(!level.hasChunkAt(key)||!level.getBlockState(key).is(Blocks.CHISELED_COPPER))return;
            var b=level.getBlockState(key.above());
            int step=b.is(Blocks.RED_TERRACOTTA)?1:b.is(Blocks.ORANGE_TERRACOTTA)?2:
                b.is(Blocks.OCHRE_FROGLIGHT)?3:b.is(Blocks.SEA_LANTERN)?4:0;
            ps.pushPose();
            ps.translate(x,1.5,.5);
            renderer.draw(ps.last(),pen,ID,BEAT[step],fill,overlay);
            ps.popPose();
        }
    }
}
