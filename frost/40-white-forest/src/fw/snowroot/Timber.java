package fw.snowroot;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static fw.snowroot.Snowroot.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Timber{
    static final ResourceLocation FIR=ResourceLocation.fromNamespaceAndPath(ID,"textures/fir.png");
    static final int[] opacity={255,255,255,255,150,207,29,84,117};
    record Skin(int material,float[] faces){}
    record Part(String name,float x,float y,float z,Skin[] skins){}
    record Model(Part[] parts,AABB box){}
    record Grid(int x,int y,int z){}
    static final Map<String,Model> models=new HashMap<>();
    static final ArrayList<VertexBuffer> gpu=new ArrayList<>();
    static List<Batch> batches=new ArrayList<>();
    static ClientLevel scene=null;
    static boolean broken;
    static long vertices;
    static int visible;
    static void assets()throws IOException{
        try(DataInputStream s=stream("models.bin")){
            for(int i=s.readInt();i>0;i--){
                String id=s.readUTF();Part[] parts=new Part[s.readInt()];
                double x0=1e4,y0=x0,z0=x0,x1=-x0,y1=x1,z1=x1;
                for(int j=0;j<parts.length;j++){
                    String name=s.readUTF();float x=s.readFloat(),y=s.readFloat(),z=s.readFloat();
                    Skin[] ss=new Skin[s.readInt()];
                    for(int k=0;k<ss.length;k++){
                        int m=s.readInt();float[] v=new float[s.readInt()*23];
                        for(int t=0;t<v.length;t++)v[t]=s.readFloat();
                        for(int t=0;t<v.length;t+=23)for(int a=t+3;a<t+23;a+=5){
                            x0=Math.min(x0,v[a]);x1=Math.max(x1,v[a]);
                            y0=Math.min(y0,v[a+1]);y1=Math.max(y1,v[a+1]);
                            z0=Math.min(z0,v[a+2]);z1=Math.max(z1,v[a+2]);
                        }
                        ss[k]=new Skin(m,v);
                    }
                    parts[j]=new Part(name,x,y,z,ss);
                }
                models.put(id,new Model(parts,new AABB(x0,y0,z0,x1,y1,z1)));
            }
        }
    }
    static final class Place{
        final String mode,key;
        final Model model,alt;
        final float x,y,z,yaw,sx,sy,sz;
        final int lum,offset;
        final Map<Part,VertexBuffer[]> motion=new IdentityHashMap<>();
        boolean initial=true;
        float mix=0;double last=-1;
        Place(String row){
            var v=row.split("\\|",-1);
            model=Objects.requireNonNull(models.get(v[0]));alt=models.get(v[11]);
            x=Site.X+f(v[1]);y=Site.Y+f(v[2]);z=Site.Z+f(v[3]);yaw=(float)Math.toRadians(f(v[4]));sx=f(v[5]);sy=f(v[6]);sz=f(v[7]);lum=i(v[8]);key=v[9];mode=v[10];offset=i(v[12]);
        }
        boolean moving(){return !mode.isEmpty();}
        void matrix(Matrix4f a,double x0,double y0,double z0){
            a.translation((float)(x-x0),(float)(y-y0),(float)(z-z0)).rotateY(yaw).scale(sx,sy,sz);
        }
        float weight(double clock){
            int t=value(scene,key);float v=t/15f;
            if(initial||clock-last>45||clock<last){mix=v;initial=false;}
            else {
                float rate=(float)(clock-last)*(mode.equals("chest")?.145f:.105f);
                mix+=Mth.clamp(v-mix,-rate,rate);
            }
            last=clock;return mix;
        }
        boolean pose(Part p,Matrix4f v,float r,double t){
            String a=p.name;
            if(mode.equals("gate")){
                if(a.equals("Stone_L"))v.translate(-1.917f*r,0,0);
                if(a.equals("Stone_R"))v.translate(1.917f*r,0,0);
            }
            if(mode.equals("book")&&a.equals("Heartwood"))v.translate(5.6f*r,0,0);
            if(mode.equals("chest")&&a.equals("Lid")){
                float g=r*r*(3-2*r);
                v.translate(p.x,p.y,p.z).rotateX(-1.74533f*g).translate(-p.x,-p.y,-p.z);
            }
            if(mode.equals("sluice")&&a.equals("Slide"))v.translate(0,.776f*r,0);
            if(mode.equals("crook")&&a.endsWith("Shard")){
                v.translate(0,.05f*(float)Math.sin(t*.09+offset)+r*.26f,0);
                v.translate(p.x,p.y,p.z).rotateY((float)(t*.024+offset)).translate(-p.x,-p.y,-p.z);
            }
            if(mode.equals("chime")&&a.contains("Voice_")){
                int qi=a.charAt(a.length()-1)-48;
                float theta=(float)((.025+.095*r)*Math.sin(t*.121+qi*.83));
                v.translate(p.x,p.y,p.z).rotateX(theta).translate(-p.x,-p.y,-p.z);
            }
            if(mode.equals("chime")&&a.contains("Striker"))v.translate(p.x,p.y,p.z).rotateY((float)((.031+r*.06)*Math.sin(t*.15))).translate(-p.x,-p.y,-p.z);
            return true;
        }
        VertexBuffer part(Part p,RenderType type,int pass){
            VertexBuffer[] ptr=motion.get(p);
            if(ptr==null){
                ptr=new VertexBuffer[2];motion.put(p,ptr);
                for(int i=0;i<2;i++){
                    boolean present=false;for(Skin s:p.skins)if((s.material>=4?1:0)==i)present=true;
                    if(!present)continue;
                    try(ByteBufferBuilder data=new ByteBufferBuilder(16384)){
                        BufferBuilder b=new BufferBuilder(data,type.mode(),type.format());
                        write(b,p,new Matrix4f(),lum,i,sy<0);
                        ptr[i]=upload(b);
                    }
                }
            }
            return ptr[pass];
        }
    }
    static final class Batch{
        final Grid grid;
        final List<Place> fixed=new ArrayList<>(),animated=new ArrayList<>();
        final VertexBuffer[] meshes=new VertexBuffer[2];
        final boolean[] baked=new boolean[2];
        AABB bounds;
        Batch(Grid g){grid=g;}
        void add(Place p){
            Matrix4f tx=new Matrix4f();p.matrix(tx,0,0,0);
            AABB b=p.model.box;
            for(int j=0;j<8;j++){
                Vector3f u=tx.transformPosition((float)((j&1)==0?b.minX:b.maxX),(float)((j&2)==0?b.minY:b.maxY),(float)((j&4)==0?b.minZ:b.maxZ),new Vector3f());
                double m=p.mode.equals("book")?6:p.moving()?2:.05;
                AABB e=new AABB(u.x-m,u.y-m,u.z-m,u.x+m,u.y+m,u.z+m);
                bounds=bounds==null?e:bounds.minmax(e);
            }
            (p.moving()?animated:fixed).add(p);
        }
        void bake(RenderType type,int pass){
            if(baked[pass]||fixed.isEmpty())return;
            baked[pass]=true;
            try(ByteBufferBuilder data=new ByteBufferBuilder(65536)){
                var bb=new BufferBuilder(data,type.mode(),type.format());
                Matrix4f tx=new Matrix4f();int count=0;
                for(Place p:fixed){
                    p.matrix(tx,grid.x,grid.y,grid.z);
                    for(Part a:p.model.parts)count+=write(bb,a,tx,p.lum,pass);
                }
                if(count>0)meshes[pass]=upload(bb);else bb.build();
            }
        }
    }
    static VertexBuffer upload(BufferBuilder bb){
        VertexBuffer b=new VertexBuffer(VertexBuffer.Usage.STATIC);
        b.bind();b.upload(bb.buildOrThrow());gpu.add(b);return b;
    }
    static int write(BufferBuilder bb,Part p,Matrix4f m,int lum,int pass){return write(bb,p,m,lum,pass,false);}
    static int write(BufferBuilder bb,Part p,Matrix4f m,int lum,int pass,boolean mirror){
        int count=0;Vector3f n=new Vector3f();Vector3f point=new Vector3f();
        boolean reverse=(m.determinant3x3()<0)^mirror;
        var normal=m.normal(new org.joml.Matrix3f());
        for(Skin s:p.skins){
            int k=s.material;
            if((k>=4?1:0)!=pass)continue;
            boolean bright=k>=1&&k<=3;
            int light=bright?LightTexture.FULL_BRIGHT:LightTexture.pack(k==5?15:lum,Math.max(7,lum-2));
            float[] a=s.faces;
            for(int i=0;i<a.length;i+=23){
                normal.transform(a[i],a[i+1],a[i+2],n).normalize();
                int shade=bright?255:Math.round(235+13*n.y);
                int alpha=k==4&&p.name.equals("SilverPane")?91:opacity[k];
                int color=mirror?(alpha<<24|0x6799be):(alpha<<24|shade<<16|Math.min(255,shade+6)<<8|Math.min(255,shade+12));
                for(int q=0;q<4;q++){
                    int u=i+3+(reverse?3-q:q)*5;
                    m.transformPosition(a[u],a[u+1],a[u+2],point);
                    bb.addVertex(point.x,point.y,point.z,color,a[u+3],a[u+4],OverlayTexture.NO_OVERLAY,light,n.x,n.y,n.z);
                    count++;
                }
            }
        }
        vertices+=count;return count;
    }
    static void clean(){
        for(VertexBuffer b:gpu)b.close();
        gpu.clear();batches.clear();scene=null;vertices=0;broken=false;
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){clean();}
    static void init(ClientLevel next)throws IOException{
        clean();scene=next;
        if(models.isEmpty())assets();
        Map<Grid,Batch> sectors=new LinkedHashMap<>();
        for(String row:rows("scene.txt")){
            Place p=new Place(row);Grid grid=new Grid(Mth.floor(p.x)&-16,Mth.floor(p.y)&-16,Mth.floor(p.z)&-16);
            sectors.computeIfAbsent(grid,Batch::new).add(p);
        }
        batches.addAll(sectors.values());
        LogUtils.getLogger().info("SNOWROOT READY {} meshes, {} cells",models.size(),batches.size());
    }
    static final Matrix4f modelView=new Matrix4f(),partPose=new Matrix4f();
    static void draw(VertexBuffer v,RenderLevelStageEvent e){
        v.bind();v.drawWithShader(modelView,e.getProjectionMatrix(),RenderSystem.getShader());visible++;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        int pass=e.getStage()==RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES?0:e.getStage()==RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS?1:-1;
        if(pass<0||broken)return;
        ClientLevel world=Minecraft.getInstance().level;
        Vec3 eye=e.getCamera().getPosition();
        if(!Site.visible(world,eye))return;
        RenderType type=pass==0?RenderType.entityCutout(FIR):RenderType.entityTranslucentCull(FIR);
        try{
            if(world!=scene)init(world);
            double t=scene.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
            if(pass==0)visible=0;
            type.setupRenderState();
            for(Batch b:batches){
                Grid g=b.grid;
                if(b.bounds.distanceToSqr(eye)>128*128||!e.getFrustum().isVisible(b.bounds)||!world.hasChunk(g.x>>4,g.z>>4))continue;
                b.bake(type,pass);
                if(b.meshes[pass]!=null){
                    modelView.set(e.getModelViewMatrix()).translate((float)(g.x-eye.x),(float)(g.y-eye.y),(float)(g.z-eye.z));
                    draw(b.meshes[pass],e);
                }
                for(Place a:b.animated){
                    float raw=a.weight(t);
                    boolean swap=a.alt!=null&&((a.mode.equals("gate")||a.mode.equals("sluice"))?raw>=.999f:raw>.5);
                    Model show=swap?a.alt:a.model;
                    if(a.mode.equals("dial")&&raw>.3f&&raw<.82f)show=models.get("Seal2");
                    for(Part p:show.parts){
                        VertexBuffer mesh=a.part(p,type,pass);
                        if(mesh==null)continue;
                        a.matrix(partPose,eye.x,eye.y,eye.z);
                        if(!swap&&!a.pose(p,partPose,raw,t))continue;
                        e.getModelViewMatrix().mul(partPose,modelView);draw(mesh,e);
                    }
                }
            }
        }catch(Exception err){broken=true;LogUtils.getLogger().error("SNOWROOT DRAW FAILURE",err);}
        finally{VertexBuffer.unbind();type.clearRenderState();}
    }
}
