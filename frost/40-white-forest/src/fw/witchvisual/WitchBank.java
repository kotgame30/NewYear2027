package fw.witchvisual;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Real original GLTF geometry, per-tick world transforms and local vertex morph deltas.
 *  FWM1/FWC1, big endian. Visual-only: no gameplay or damage in this renderer.
 */
public final class WitchBank {
    public static final String[] CLIPS={"01_idle","02_walk","03_run","04_strafe","05_retreat","06_detect","07_hit","08_transition","09_death","10_ice_slash","11_needle_fan","12_frozen_roots","13_polar_dash","14_false_reflection","15_white_abyss","16_curse_of_silence","17_crystals_of_eternal_frost","14a_reflection_ice_slash","14b_reflection_needle_fan","14c_reflection_frozen_roots","14d_reflection_polar_dash","14e_reflection_white_abyss","14f_reflection_curse_of_silence","14g_reflection_crystals_of_eternal_frost"};
    public static final String RES="/assets/frostwitchvisual/animation/";
    static final class Delta {
        final int[] ix; final float[] pos,norm;
        private final int[] runs;
        Delta(DataInputStream s)throws IOException {
            int n=checked(s.readInt(),0,1_000_000);
            ix=ints(s,n);pos=floats(s,n*3);norm=floats(s,n*3);
            // Preserve the exact order of the sparse FWM1 deltas. Most cloth
            // targets are long consecutive spans, including all three axes.
            int count=0;
            for(int i=0;i<n;i++)if(i==0||ix[i]!=ix[i-1]+1)count++;
            runs=new int[count*2];
            for(int i=0,j=0;i<n;){
                runs[j++]=3*ix[i++];
                while(i<n&&ix[i]==ix[i-1]+1)i++;
                runs[j++]=3*i;
            }
        }
        private static void add(float[] dst,float[] src,float weight,int start,int end,int offset){
            for(int i=start;i<end;i++)dst[offset+i]+=src[i]*weight;
        }
        void apply(float[] p,float[] n,float weight) {
            for(int i=0,k=0;i<runs.length;i+=2){
                int end=runs[i+1],offset=runs[i]-k;
                add(p,pos,weight,k,end,offset);
                add(n,norm,weight,k,end,offset);
                k=end;
            }
        }
    }
    static final class Primitive {
        final int n,flags,color; final int[] idx;
        final float[] baseP,baseN,uv,p,nr,worldP,worldN;
        final Delta[] deltas;
        Primitive(DataInputStream s,int nt)throws IOException {
            n=checked(s.readInt(),1,1_000_000);int ni=checked(s.readInt(),0,9_000_000);flags=s.readInt();color=s.readInt();
            baseP=floats(s,n*3);baseN=floats(s,n*3);uv=floats(s,n*2);idx=quads(ints(s,ni));
            if(ni%3!=0)throw new IOException("Non-triangle primitive");
            for(int i:idx)if(i<0||i>=n)throw new IOException("Index out of range");
            deltas=new Delta[nt];for(int i=0;i<nt;i++){deltas[i]=new Delta(s);for(int k:deltas[i].ix)if(k<0||k>=n)throw new IOException("Morph index out of range");}
            p=nt==0?baseP:new float[n*3];nr=nt==0?baseN:new float[n*3];worldP=new float[n*3];worldN=new float[n*3];
        }
        // Minecraft splits a quad into (a,b,c) + (c,d,a). Pack only adjacent triangles
        // sharing the exact same diagonal, with UV seams and morph indices preserved.
        static int[] quads(int[] t) throws IOException {
            if(t.length%3!=0)throw new IOException("Non-triangle primitive");
            int[] out=new int[t.length/3*4];int count=0;
            for(int i=0;i<t.length;i+=3) {
                int a=t[i],b=t[i+1],c=t[i+2],d=c;
                if(i+5<t.length&&t[i+3]==a&&t[i+4]==c){d=t[i+5];i+=3;}
                out[count++]=a;out[count++]=b;out[count++]=c;out[count++]=d;
            }
            return count==out.length?out:Arrays.copyOf(out,count);
        }
        void solve(Instance x){
            solve(x.tmp,x.cof,x.w);
            if(x.arm!=null)x.arm.fit(x.tmp,worldP,worldN);
        }
        // Morph evaluation is linear in the key weights. Cache the two adjacent local
        // samples per actor. Six slots cover the real caster and both copies without
        // baking extra frames, skipping a key or sharing animated state across actors.
        private static final class Sample {
            int frame;long stamp;
            float[] track;
            final float[] p,n;
            Sample(int size){p=new float[size];n=new float[size];}
        }
        private Sample[] memo;
        private long stamp;
        private Sample sample(float[] track,int frame){
            if(memo==null)memo=new Sample[6];
            int oldest=0;
            for(int i=0;i<memo.length;i++){
                Sample s=memo[i];
                if(s==null){
                    if(i>=2&&stamp-memo[oldest].stamp>4)break;
                    memo[i]=new Sample(p.length);
                    oldest=i;
                    break;
                }
                if(s.track==track&&s.frame==frame){s.stamp=++stamp;return s;}
                if(s.stamp<memo[oldest].stamp)oldest=i;
            }
            Sample s=memo[oldest];s.stamp=++stamp;
            s.frame=frame;s.track=track;
            deform(s.p,s.n,track,frame*deltas.length);
            return s;
        }
        private static void lerp(float[] out,float[] a,float[] b,float t) {
            for(int i=0;i<out.length;i++)out[i]=a[i]+(b[i]-a[i])*t;
        }
        void solve(Instance x,int frame,int next,float t,float blend){
            // During a transition follow the mixed weights, including corrective cloth.
            if(!x.actor||blend>0||deltas.length<3||n<64){solve(x);return;}
            Sample a=sample(x.weights,frame), b=sample(x.weights,next);
            lerp(p,a.p,b.p,t);lerp(nr,a.n,b.n,t);
            world(x.tmp,x.cof);
        }
        void solve(float[] mat,float[] cof,float[] weight){
            if(deltas.length!=0)deform(p,nr,weight,0);
            world(mat,cof);
        }
        private void deform(float[] pos,float[] normal,float[] weight,int offset){
            System.arraycopy(baseP,0,pos,0,baseP.length);
            System.arraycopy(baseN,0,normal,0,baseN.length);
            for(int i=0;i<deltas.length;i++){
                float w=weight[offset+i];
                if(Math.abs(w)>=1e-7f)deltas[i].apply(pos,normal,w);
            }
        }
        private void world(float[] mat,float[] cof){
            for(int a=0;a<p.length;a+=3){
                float x=p[a],y=p[a+1],z=p[a+2];worldP[a]=mat[0]*x+mat[1]*y+mat[2]*z+mat[3];worldP[a+1]=mat[4]*x+mat[5]*y+mat[6]*z+mat[7];worldP[a+2]=mat[8]*x+mat[9]*y+mat[10]*z+mat[11];
                x=nr[a];y=nr[a+1];z=nr[a+2];float xx=cof[0]*x+cof[1]*y+cof[2]*z,yy=cof[3]*x+cof[4]*y+cof[5]*z,zz=cof[6]*x+cof[7]*y+cof[8]*z;
                float len=(float)Math.sqrt(xx*xx+yy*yy+zz*zz);if(len<1e-15f){worldN[a]=0;worldN[a+1]=1;worldN[a+2]=0;}else{worldN[a]=xx/len;worldN[a+1]=yy/len;worldN[a+2]=zz/len;}
            }
        }
        void draw(VertexConsumer buf,PoseStack.Pose pose,int light){draw(buf,pose,light,false);}
        void draw(VertexConsumer buf,PoseStack.Pose pose,int light,boolean extinguish){draw(buf,pose,light,extinguish,1);}
        void draw(VertexConsumer buf,PoseStack.Pose pose,int light,boolean extinguish,float alpha){
            if(alpha<=.005f)return;
            int l=(flags&2)!=0&&!extinguish?LightTexture.FULL_BRIGHT:light;
            int argb=color;
            if(extinguish&&(flags&2)!=0){
                int r=((color>>>16)&255)*35/255, g=((color>>>8)&255)*48/255, b=(color&255)*65/255;
                argb=(color&0xff000000)|(r<<16)|(g<<8)|b;
            }
            if(alpha<1)argb=argb&0xffffff | Math.round((argb>>>24)*alpha)<<24;
            // Same ARGB and transformed attributes as the chained VertexConsumer API.
            // One scratch vector per draw avoids two temporaries for each mesh vertex.
            var vector=new Vector3f();
            for(int k=0;k<idx.length;k+=4){
                if(!Float.isFinite(worldP[idx[k]*3+1])||!Float.isFinite(worldP[idx[k+1]*3+1])||
                   !Float.isFinite(worldP[idx[k+2]*3+1])||!Float.isFinite(worldP[idx[k+3]*3+1]))continue;
                for(int j=k;j<k+4;j++){
                    int p=idx[j]*3,u=idx[j]*2;
                    pose.pose().transformPosition(worldP[p],worldP[p+1],worldP[p+2],vector);
                    float x=vector.x,y=vector.y,z=vector.z;
                    pose.transformNormal(worldN[p],worldN[p+1],worldN[p+2],vector);
                    buf.addVertex(x,y,z,argb,uv[u],uv[u+1],OverlayTexture.NO_OVERLAY,l,vector.x,vector.y,vector.z);
                }
            }
        }
    }
    static final class Mesh {final int id,targets;final Primitive[] prim;final boolean opaque,translucent;
        Mesh(DataInputStream s)throws IOException{id=s.readInt();targets=checked(s.readInt(),0,2048);int n=checked(s.readInt(),1,2048);prim=new Primitive[n];boolean a=false,b=false;for(int i=0;i<n;i++){prim[i]=new Primitive(s,targets);if((prim[i].flags&1)!=0)b=true;else a=true;}opaque=a;translucent=b;}
    }
    public static final class Instance{
        Instance parent;
        WitchArm arm;
        int attachedThrough=Integer.MAX_VALUE;
        String alternate;
        boolean actor,satellite,hair,solved,visible,upper,head,free;
        float ax,ay,az;
        float[] socket;
        public final String name;final Mesh mesh;final float[] mat,weights,tmp=new float[12],cof=new float[9],w;
        Instance(DataInputStream s,int frames,Map<Integer,Mesh> meshes)throws IOException{
            name=s.readUTF();int mid=s.readInt(),morph=s.readInt();mesh=meshes.get(mid);
            if(mesh==null||mesh.targets!=morph)throw new IOException("Mesh/morph mismatch: "+name);
            mat=floats(s,frames*12);weights=floats(s,frames*morph);w=new float[morph];
        }
        void rotateBasis(org.joml.Quaternionf rotation){for(int j=0;j<3;j++){var v=rotation.transform(new org.joml.Vector3f(tmp[j],tmp[4+j],tmp[8+j]));tmp[j]=v.x;tmp[4+j]=v.y;tmp[8+j]=v.z;v=rotation.transform(new org.joml.Vector3f(cof[j],cof[3+j],cof[6+j]));cof[j]=v.x;cof[3+j]=v.y;cof[6+j]=v.z;}}
        boolean pose(int frame,int next,float t){
            for(int k=0;k<12;k++)tmp[k]=mat[12*frame+k]+(mat[12*next+k]-mat[12*frame+k])*t;
            return finish(frame,next,t,null,0,0,0,0);
        }
        boolean finish(int frame,int next,float t,Instance prev,int pk,int pn,float pu,float mix){
            float a=tmp[0],b=tmp[1],c=tmp[2],d=tmp[4],e=tmp[5],f=tmp[6],g=tmp[8],h=tmp[9],i=tmp[10];
            float max=Math.max(a*a+b*b+c*c,Math.max(d*d+e*e+f*f,g*g+h*h+i*i));if(max<1e-8f)return false;
            cof[0]=e*i-f*h;cof[1]=f*g-d*i;cof[2]=d*h-e*g;cof[3]=c*h-b*i;cof[4]=a*i-c*g;cof[5]=b*g-a*h;cof[6]=b*f-c*e;cof[7]=c*d-a*f;cof[8]=a*e-b*d;
            float det=a*cof[0]+b*cof[1]+c*cof[2];if(Math.abs(det)<1e-15f)return false;if(det<0)for(int k=0;k<9;k++)cof[k]=-cof[k];
            for(int k=0;k<w.length;k++){w[k]=weights[frame*w.length+k]+(weights[next*w.length+k]-weights[frame*w.length+k])*t;if(prev!=null&&prev.mesh==mesh&&mix>0){float v=prev.weights[pk*w.length+k]+(prev.weights[pn*w.length+k]-prev.weights[pk*w.length+k])*pu;w[k]+=(v-w[k])*mix;}}
            return true;
        }
    }
    public static final class Clip{
        // entityTranslucent sorts submitted quads on upload. Build each pass once, not once per
        // draw, and never search/sort an entire witch clip to find one tracked projectile.
        private static final java.util.regex.Pattern SATELLITE=java.util.regex.Pattern.compile("(?:P2[.])(?:reflect_(?:left|right)[.])?crystal[0-2][.]geo");
        private final WitchPose rig = new WitchPose();
        void reaction(float time,boolean shoulders,int sign) {rig.reaction(time,shoulders,sign);}
        private final Instance[] solidPass, glassPass;
        private final Instance[][] needles = new Instance[5][];
        public final String name;public final int phase,ticks,frames;final Instance[] nodes; final Map<String,Instance> byName=new HashMap<>();
        Clip(DataInputStream s,Map<Integer,Mesh> meshes)throws IOException{
            if(s.readInt()!=0x46574331)throw new IOException("Invalid animation");
            name=s.readUTF();phase=s.readInt();ticks=s.readInt();frames=s.readInt();
            if(ticks<1||frames!=ticks+1)throw new IOException("Invalid samples");
            int n=checked(s.readInt(),0,50000);nodes=new Instance[n];for(int i=0;i<n;i++){nodes[i]=new Instance(s,frames,meshes);byName.put(nodes[i].name,nodes[i]);}
            ArrayList<Instance> solid = new ArrayList<>(), glass = new ArrayList<>();
            for (Instance x : nodes) {
                if (!WitchEffects.keepAuthored(x.name)) continue;
                WitchPose.link(x,byName);
                x.hair=x.actor&&(x.name.contains(".finehair_")||x.name.contains(".temple_lock_")||
                    x.name.contains(".scalp_lock_")||x.name.endsWith(".tucked_hair_cap.geo"));
                x.satellite=phase==2 && x.name.contains(".crystal") && SATELLITE.matcher(x.name).matches();
                // An imitation carries the same three moving sockets as its owner.
                // Strip local root travel once and crossfade with the rest of the pose.
                if(x.satellite){x.actor=true;x.alternate=x.name;}
                if (x.mesh.opaque) solid.add(x);
                if (x.mesh.translucent) glass.add(x);
            }
            for(Instance x:nodes)WitchArm.link(x,byName);
            solidPass = solid.toArray(Instance[]::new);
            glassPass = glass.toArray(Instance[]::new);
            if (name.startsWith("11_") || name.startsWith("17_")) {
                boolean crystal = name.startsWith("17_");
                for (int i = 0; i < (crystal ? 3 : 5); i++) {
                    String prefix = "P"+phase+".eternal_c"+i+"_";
                    Instance tip = byName.get(crystal ? prefix+"needle_main.geo" : "P"+phase+".needle_main_"+i+".geo");
                    Instance core = crystal ? byName.get(prefix+"polish_needle_core.geo") : null;
                    if (tip != null) needles[i] = core == null ? new Instance[]{tip} : new Instance[]{tip, core};
                }
            }
            if(s.read()!=-1)throw new IOException("Animation trailing bytes");
        }
        boolean fadesCopies(float f){
            return name.startsWith("14_") && (f>=20 && f<26 || f>155 && f<=161);
        }
        public int instances(){return nodes.length;}
        public int movingMorphs(float at){int f0=(int)Math.max(0,Math.min(ticks,at)),n=0;for(var q:nodes){for(int j=0;j<q.mesh.targets;j++)if(Math.abs(q.weights[f0*q.mesh.targets+j])>1e-6f){n++;break;}}return n;}
        public long morphSignature(float at){int f0=(int)Math.max(0,Math.min(ticks,at));long v=0xcbf29ce484222325L;for(var q:nodes)for(int j=0;j<q.mesh.targets;j++){v^=Float.floatToIntBits(q.weights[f0*q.mesh.targets+j]);v*=1099511628211L;}return v;}
        public void render(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int destroyedMask,int role){
            render(consumer,pose,at,light,blend,destroyedMask,role,0,0,null,0,0,0,0); }
        public void render(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int destroyedMask,int role,float rootX,float rootZ,Clip prev,float previousAt,float px,float pz,float mix){render(consumer,pose,at,light,blend,destroyedMask,role,rootX,rootZ,prev,previousAt,px,pz,mix,null);}
        public void render(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int destroyedMask,int role,float rootX,float rootZ,Clip prev,float previousAt,float px,float pz,float mix,WitchAttackLayout layout){render(consumer,pose,at,light,blend,destroyedMask,role,rootX,rootZ,prev,previousAt,px,pz,mix,layout,false);}
        public void render(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int destroyedMask,int role,float rootX,float rootZ,Clip prev,float previousAt,float px,float pz,float mix,WitchAttackLayout layout,boolean separateCrystals){
            render(consumer,pose,at,light,blend,destroyedMask,role,rootX,rootZ,prev,previousAt,px,pz,mix,layout,separateCrystals,1,null);
        }
        void render(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int destroyedMask,int role,float rootX,float rootZ,Clip prev,float previousAt,float px,float pz,float mix,WitchAttackLayout layout,boolean separateCrystals,float opacity,WitchFooting support){float f=Math.max(0,Math.min(ticks,at));int k=(int)f,next=Math.min(ticks,k+1);float u=f-k;int pk=prev==null?0:(int)Math.max(0,Math.min(prev.ticks,previousAt));int pn=prev==null?0:Math.min(prev.ticks,pk+1);float pu=prev==null?0:Math.max(0,Math.min(1,previousAt-pk));
            rig.begin(this,k,next,u,rootX,rootZ,prev,pk,pn,pu,px,pz,mix);
            for(Instance x:nodes)x.solved=false;
            if(support!=null)support.solve(this,rig);
            boolean split=name.startsWith("14_");
            for(Instance x:blend ? glassPass : solidPass){
                boolean left=x.name.contains(".reflect_left."),right=x.name.contains(".reflect_right.");if(((role==1||role==4)&&(left||right))||(role==2&&!left)||(role==3&&!right))continue;
                if(separateCrystals&&(x.name.equals("P2.crystal0.geo")||x.name.equals("P2.crystal1.geo")||x.name.equals("P2.crystal2.geo")))continue;
                if(destroyedMask!=0&&hiddenCrystal(x.name,destroyedMask))continue;
                boolean fx = layout != null && WitchEffects.usesLayout(x.name);
                if (fx && layout.hide(x.name)) continue;
                if(!rig.solve(x))continue;
                float alpha=1;
                if(x.actor||x.satellite) {
                    alpha=split&&(left||right)?WitchVeil.reflection(f,right):opacity;
                    if(alpha<=.005f)continue;
                }
                if (fx) layout.retarget(x.name,f,x.tmp);
                for (Primitive q:x.mesh.prim) {
                    if (((q.flags&1)!=0)!=blend) continue;
                    q.solve(x,k,next,u,mix);
                    if (fx && layout.terrain != null) layout.terrain.apply(x.name,q.worldP);
                    q.draw(consumer,pose,x.hair?LightTexture.pack(Math.max(11,LightTexture.block(light)),Math.max(14,LightTexture.sky(light))):light,(role==4 || left || right) && x.name.endsWith(".mask.geo"),alpha);
                }
            }
        }
        public void renderCrystal(VertexConsumer consumer,PoseStack.Pose pose,float[] source,int index,int light,boolean blend){
            renderCrystal(consumer,pose,source,index,light,blend,1);
        }
        void renderCrystal(VertexConsumer consumer,PoseStack.Pose pose,float[] source,int index,int light,boolean blend,float alpha){
            Instance x=byName.get("P2.crystal"+index+".geo");if(x==null)return;
            float[] mat=source.clone();mat[3]=mat[7]=mat[11]=0;float a=mat[0],b=mat[1],c=mat[2],d=mat[4],e=mat[5],f=mat[6],g=mat[8],h=mat[9],i=mat[10];
            float[] cof={e*i-f*h,f*g-d*i,d*h-e*g,c*h-b*i,a*i-c*g,b*g-a*h,b*f-c*e,c*d-a*f,a*e-b*d};
            float det=a*cof[0]+b*cof[1]+c*cof[2];if(Math.abs(det)<1e-12)return;if(det<0)for(int j=0;j<9;j++)cof[j]=-cof[j];
            for(Primitive q:x.mesh.prim){if(((q.flags&1)!=0)!=blend)continue;q.solve(mat,cof,new float[x.mesh.targets]);q.draw(consumer,pose,light,false,alpha);}
        }
        public void renderNeedle(VertexConsumer consumer,PoseStack.Pose pose,float at,int light,boolean blend,int index,org.joml.Quaternionf rotation){
            float f=Math.max(0,Math.min(ticks,at));int k=(int)f,next=Math.min(ticks,k+1);float u=f-k;
            if (needles[index] == null) return;
            for (Instance x:needles[index]){
                if((blend?!x.mesh.translucent:!x.mesh.opaque)||!x.pose(k,next,u))continue;
                if (rotation != null) x.rotateBasis(rotation);
                // The tracked entity has already applied the authoritative segment transform.
                x.tmp[3] = x.tmp[7] = x.tmp[11] = 0;
                for(Primitive q:x.mesh.prim){if(((q.flags&1)!=0)!=blend)continue;q.solve(x.tmp,x.cof,x.w);q.draw(consumer,pose,light);}
            }
        }
        static boolean hiddenCrystal(String n,int mask){
            return (mask&1)!=0&&(n.endsWith(".crystal0.geo")||n.contains("eternal_c0_"))
                || (mask&2)!=0&&(n.endsWith(".crystal1.geo")||n.contains("eternal_c1_"))
                || (mask&4)!=0&&(n.endsWith(".crystal2.geo")||n.contains("eternal_c2_"));
        }
    }
    volatile Map<Integer,Mesh> all=new HashMap<>();
    private volatile boolean partial;
    static WitchBank opening()throws IOException {
        var bank=new WitchBank(true);
        bank.clip(1,1);
        bank.clip(6,1);
        return bank;
    }
    private synchronized void remaining()throws IOException{
        if(!partial)return;
        // Never mutate a mesh map visible to a client drawing an idle/detection pose.
        Map<Integer,Mesh> complete=new HashMap<>(all);
        if(!WitchPages.load(complete,WitchPages.Range.REST))throw new IOException("Missing continuation");
        all=complete;
        partial=false;
    }
    // Independent attacks and clones share a small set of immutable tracks.
    // Re-inflating an evicted multi-MB bank on the render thread caused impact-time stalls.
    private final Map<Integer,Clip> combat=new java.util.concurrent.ConcurrentHashMap<>();
    private final LinkedHashMap<Integer,Clip> shows=new LinkedHashMap<>(4,0.75f,true) {
        protected boolean removeEldestEntry(Map.Entry<Integer,Clip> e){return size()>2;}
    };
    private final java.util.concurrent.atomic.AtomicBoolean requested=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean retired;
    void retire(){retired=true;}
    void prefetch() {
        if(!requested.compareAndSet(false,true))return;
        java.util.concurrent.CompletableFuture.runAsync(()->{
            long start=System.nanoTime();
            try {
                if(retired)return;
                if(partial)remaining();
                for(int phase=1;phase<=2;phase++)for(int id:new int[]{1,6,2,4,5,3,7,10,11,12,13,14,15,8,16,17,9}){
                    if(retired)return;
                    if(phase==1&&(id==8||id>=16))continue;
                    clip(id,phase);
                }
                WitchRender.LOG.debug("Witch combat banks ready in {} ms",(System.nanoTime()-start)/1000000);
            } catch(IOException ex) {
                WitchRender.LOG.warn("Witch prefetch failed. Visible clips will be retried on demand",ex);
            }
        });
    }
    public WitchBank()throws IOException {this(false);}
    private WitchBank(boolean first)throws IOException {
        if(first&&WitchPages.load(all,WitchPages.Range.FIRST)){partial=true;return;}
        if(WitchPages.load(all,WitchPages.Range.ALL))return;
        try(DataInputStream s=resource("mesh.bin.gz")){if(s.readInt()!=0x46574d31)throw new IOException("Invalid mesh bank");int n=checked(s.readInt(),1,30000);for(int i=0;i<n;i++){Mesh m=new Mesh(s);if(all.put(m.id,m)!=null)throw new IOException("Duplicate mesh");}if(s.read()!=-1)throw new IOException("Bank trailing bytes");}
    }
    public Clip clip(int id,int phase)throws IOException {
        if(id<1||id>CLIPS.length||phase<1||phase>2)throw new IOException("Invalid clip or phase");
        if(partial&&(phase!=1||id>6))remaining();
        int key=id*2+phase;
        var map=id<=17?combat:shows;
        Clip c=map.get(key);
        if(c!=null)return c;
        String file=CLIPS[id-1]+"_p"+phase+".bin.gz";
        // Never hold the cache lock while waiting for disk/deflate. A rare racing
        // decode is safe: the loader builds private instances and never writes a mesh.
        try(DataInputStream s=resource(file)) {
            c=new Clip(s,all);
            if(!c.name.equals(CLIPS[id-1])||c.phase!=phase)throw new IOException("Wrong clip "+file);
            Clip existing=map.putIfAbsent(key,c);
            return existing==null?c:existing;
        }
    }
    public String validateAll()throws IOException {
        int banks=0,instances=0,morphInstances=0;long frameSamples=0;
        for(int id=1;id<=CLIPS.length;id++)for(int phase=1;phase<=2;phase++){
            Clip c=clip(id,phase);if(!c.name.equals(CLIPS[id-1])||c.phase!=phase)throw new IOException("Wrong clip identifier");
            banks++;instances+=c.nodes.length;frameSamples+=c.frames;for(Instance n:c.nodes)if(n.mesh.targets>0)morphInstances++;
        }
        return "FROST WITCH ALL BANKS VALIDATED variants="+banks+" uniqueMeshes="+all.size()+" instances="+instances+" morphInstances="+morphInstances+" frameSamples="+frameSamples;
    }
    static DataInputStream resource(String name)throws IOException {InputStream in=WitchBank.class.getResourceAsStream(RES+name);if(in==null)throw new IOException("Missing "+name);return new DataInputStream(new BufferedInputStream(new GZIPInputStream(in,65536),65536));}
    static int checked(int n,int min,int max)throws IOException{if(n<min||n>max)throw new IOException("Invalid count "+n);return n;}
    private static final float[] NO_F=new float[0];
    private static final int[] NO_I=new int[0];
    private static final ThreadLocal<java.nio.ByteBuffer> BULK=ThreadLocal.withInitial(()->java.nio.ByteBuffer.allocate(65536));
    static float[] floats(DataInputStream s,int n)throws IOException {
        if(n==0)return NO_F;
        float[] a=new float[n];
        if(n<36) {for(int i=0;i<n;i++)a[i]=s.readFloat();return a;}
        var b=BULK.get();
        var view=b.asFloatBuffer();
        for(int i=0;i<n;i+=view.capacity()) {
            int m=Math.min(n-i,view.capacity());
            s.readFully(b.array(),0,4*m);view.get(0,a,i,m);
        }
        return a;
    }
    static int[] ints(DataInputStream s,int n)throws IOException {
        if(n==0)return NO_I;
        int[] a=new int[n];
        if(n<36){for(int i=0;i<n;i++)a[i]=s.readInt();return a;}
        var b=BULK.get();
        var view=b.asIntBuffer();
        for(int i=0;i<n;i+=view.capacity()){
            int m=Math.min(n-i,view.capacity());
            s.readFully(b.array(),0,4*m);view.get(0,a,i,m);
        }
        return a;
    }
}
