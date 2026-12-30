package fw.aware;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import org.joml.Vector3f;
import static fw.aware.NorthArms.*;

/** Compact hand-authored quad meshes. No per-frame JSON parsing or baking. */
public final class IronDance {
    static final ResourceLocation PAPER=ResourceLocation.fromNamespaceAndPath("frosteye","textures/forge/ivory.png");
    static final ResourceLocation TEMPER=ResourceLocation.fromNamespaceAndPath("frosteye","textures/forge/temper.png");
    static final RenderType CUT=RenderType.entityCutoutNoCull(TEMPER);
    static final RenderType GHOST=RenderType.entityTranslucent(PAPER);
    static final int LIT=0xf000f0;
    static final Figure[] cache=new Figure[23];
    static final class Face{
        final int tint,emission;
        final float[] points=new float[12];
        final float nx,ny,nz;
        final int alloy;
        final float[] uv=new float[8];
        Face(DataInputStream s)throws IOException{
            int c=s.readInt();tint=c&0xffffff;emission=c>>>24;
            for(int i=0;i<points.length;i++)points[i]=s.readShort()/512f;
            float[] a=points;
            var n=new Vector3f(a[3]-a[0],a[4]-a[1],a[5]-a[2]).cross(a[6]-a[0],a[7]-a[1],a[8]-a[2]);
            if(n.lengthSquared()<1e-8)n.set(0,0,1);else n.normalize();
            nx=n.x;ny=n.y;nz=n.z;
            int r=tint>>16,g=(tint>>8)&255,b=tint&255;
            alloy=emission!=0?3:r>=g*1.1f&&g>b*.91f?(r>152?1:2):r>g*1.47f&&r<140?2:0;
            // Keep grain continuous across the halves of a polygon. Project in model
            // units, before any movement of the parent bone or the observer.
            int plane=n.maxComponent();
            for(int j=0;j<4;j++){
                float u=a[3*j+(plane==0?2:0)],v=a[3*j+(plane==1?2:1)];
                uv[2*j]=.5f*(alloy&1)+Mth.clamp(.25f+u*.0106f,.008f,.492f);
                uv[2*j+1]=.5f*(alloy>>1)+Mth.clamp((plane==1?.25f:.331f)-v*.0098f,.008f,.492f);
            }
        }
    }
    record Bone(String name,float x,float y,float z,Face[] faces){}
    record Figure(Bone[] parts,float cx,float cy,float radius){}
    static Figure model(int i){
        if(cache[i]!=null)return cache[i];
        try(var s=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(IronDance.class.getResourceAsStream(
                "/assets/frosteye/forge/"+key(i)+".mesh"))))){
            if(s.readInt()!=0x52494D45||s.readInt()!=i)throw new IOException("Wrong forge mesh "+i);
            var parts=new Bone[s.readInt()];float x0=999,y0=999,x1=-999,y1=-999;
            for(int k=0;k<parts.length;k++){
                String name=s.readUTF();float x=s.readFloat(),y=s.readFloat(),z=s.readFloat();
                Face[] f=new Face[s.readInt()];
                for(int n=0;n<f.length;n++){
                    f[n]=new Face(s);
                    for(int j=0;j<12;j+=3){
                        float u=f[n].points[j],v=f[n].points[j+1];
                        x0=Math.min(x0,u);x1=Math.max(x1,u);y0=Math.min(y0,v);y1=Math.max(y1,v);
                    }
                }
                parts[k]=new Bone(name,x,y,z,f);
            }
            return cache[i]=new Figure(parts,(x0+x1)*.5f,(y0+y1)*.5f,Math.max(x1-x0,y1-y0));
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static void turn(PoseStack pose,float x,float y,float z){
        if(x!=0)pose.mulPose(Axis.XP.rotationDegrees(x));
        if(y!=0)pose.mulPose(Axis.YP.rotationDegrees(y));
        if(z!=0)pose.mulPose(Axis.ZP.rotationDegrees(z));
    }
    static float clock(){
        var mc=Minecraft.getInstance();
        return mc.level==null?(System.nanoTime()/50000000L)%12000:
            (mc.level.getGameTime()%72000)+mc.getTimer().getGameTimeDeltaPartialTick(false);
    }
    static int stoneTint(int idx){
        return switch(idx){case 1->0x5ef3ff;case 2->0x74ff8b;case 3->0xc489ff;case 4->0xff3756;default->0x3e3341;};
    }
    static int mix(int a,int b,float f){
        int g=Math.clamp((int)(f*256),0,256);
        return ((((a&0xff00ff)*(256-g)+(b&0xff00ff)*g)&0xff00ff00)|(((a&65280)*(256-g)+(b&65280)*g)&0xff0000))>>>8;
    }
    static float wave(float a){return Mth.sin(a);}
    static int last(String s){return s.charAt(s.length()-1)-'0';}
    static void ribbon(PoseStack p,int j,float t,int id){
        float x=0,y=0,z=0;
        for(int k=0;k<j;k++){
            float a=.21f*wave(t*.145f-k*.47f+id);
            x+=1.1f*wave(a);y+=1.1f*(1-Mth.cos(a));z-=.11f*wave(t*.19f-k*.29f);
        }
        p.translate(x,y,z);
        turn(p,5.7f*wave(t*.19f-j*.29f),0,12.05f*wave(t*.145f-j*.47f+id));
    }
    static boolean show(String n,int i,boolean awake,int value,boolean shot){
        if(i==16){
            if(value==1)return n.equals("wolf")||awake&&n.equals("awClaw");
            if(value==3)return n.equals("bear")||awake&&n.equals("awMaul");
            if(n.equals("awClaw")||n.equals("awMaul"))return false;
        }
        if(n.startsWith("aw"))return awake;
        if(n.startsWith("extend"))return last(n)<=value;
        return switch(n){
            case "shot"->shot;
            case "spirit"->value==0;
            case "wolf"->value==1;
            case "raven"->value==2;
            case "bear"->value==3;
            default->true;
        };
    }
    static void motion(PoseStack p,Bone b,int id,float t,int value,int extra,float pull,float use,boolean sample){
        float l=wave(t*.1f),s=wave(t*.16f+id),q=wave(t*.22f+id);
        String n=b.name;
        if(n.startsWith("tassel")){ribbon(p,last(n),t,id);return;}
        if(n.startsWith("rune")){
            int k=last(n);
            turn(p,57+9*wave(t*.08f+k),0,t*(k==2?-1.8f:1.75f)+120*k+use*62);return;
        }
        if(n.startsWith("charge")){
            if(id==17)turn(p,0,0,t*1.17f);
            if(id==1){
                // The meniscus rises from the bottom of each of the three glass chambers.
                float h=last(n)<=value?1-.054f*(1+wave(t*.21f+last(n))):.055f;
                p.translate(0,-1.03f*(1-h),0);p.scale(1,h,1);return;
            }
            if(id==6)return;
            if(last(n)<=value&&id!=17){
                float sz=1+.1f*wave(t*.22f+last(n)*1.6f);p.scale(sz,sz,1.02f);
            }
            return;
        }
        switch(n){
            case "drop"->{p.translate(0,.35f*s+use*.7f,0);turn(p,0,t*3,0);}
            case "hammer"->turn(p,0,0,sample?q*12:0);
            case "chamber"->turn(p,t*3,0,0);
            case "whispers"->turn(p,0,0,t*(value>0?-4.3f:1.04f));
            case "mute","lock","eclipse","frost","awHalo","awBell","awGlyph","awTwins","awCrown","awSpirit","awFlare","awDawn"->
                turn(p,0,0,(n.equals("lock")?.16f:n.equals("eclipse")?.54f:n.equals("mute")?(value>=1?-3.15f:1.27f):.98f)*t+use*51);
            case "chime","lamp","tongue","mote"->turn(p,3*q,9*s,(id==9?10:5)*s+use*23);
            case "glass1","glass2"->p.translate(0,.12f*wave(t*.17f+b.x),0);
            case "leafL","leafR"->{
                int h=n.endsWith("L")?-1:1;
                float f=sample?.56f+.43f*l:Math.max(pull*((extra&2)!=0?1:.19f),use*.63f);
                p.translate(h*1.43f*f,0,-.17f*f);turn(p,0,h*(25-32*f),h*4*f);
            }
            case "awFins"->turn(p,0,0,-3*s-11*use);
            case "vents"->{if(id==6){float k=.87f+.18f*value*.01f+q*.07f;p.scale(k,k,1);}
                else p.scale(1+.07f*s,1,1);}
            case "furnace","awFire","awEmber","awBone","awAnvil","awPulse","awShade","awFang","awTail"->{
                float z=1+.061f*s+use*.14f;p.scale(z,z,1.03f);p.translate(0,q*.18f,0);
            }
            case "awAurora"->turn(p,31*wave(t*.045f),16,t*-1.94f-use*77);
            case "awCarillon"->turn(p,0,0,t*1.16f+use*72);
            case "vitals"->turn(p,0,0,t*1.6f+use*96);
            case "awSolstice"->turn(p,0,0,(id==22?-1:1)*(t*.96f+use*56));
            case "awMirror"->p.translate(.42f*l,.41f*s+use*.56f,.31f*q);
            case "jawL","jawR"->turn(p,0,0,(n.endsWith("L")?-1:1)*32*(1-pull));
            case "prodL","prodR"->turn(p,0,0,(n.endsWith("L")?1:-1)*10*pull);
            case "limbL","limbR"->turn(p,0,0,ConstellationRig.angle(n.endsWith("L")?-1:1,pull)*Mth.RAD_TO_DEG);
            case "cordL","cordR"->{
                int sign=n.endsWith("L")?-1:1;
                // Rotate both limb ends with the actual limbs, then fit each string from its tip to the nock.
                float a=id==20?ConstellationRig.angle(sign,pull):-10*Mth.DEG_TO_RAD*pull*sign;
                float px=id==20?0:1.66f*sign,py=id==20?ConstellationRig.HINGE*sign:9.71f;
                float dx=b.x-px,dy=b.y-py;
                float x=px+dx*Mth.cos(a)-dy*wave(a),y=py+dx*wave(a)+dy*Mth.cos(a);
                p.translate(x-b.x,y-b.y,0);
                if(id==20){
                    float vx=ConstellationRig.nock(pull)-x,vy=ConstellationRig.REST-y;
                    turn(p,0,0,(float)Math.toDegrees(Math.atan2(sign*vx,-sign*vy)));
                    p.scale(1,(float)Math.sqrt(vx*vx+vy*vy)/ConstellationRig.HALF,1);
                }else{
                    float vx=-x,vy=3.71f-3.63f*pull-y;
                    turn(p,0,0,(float)Math.toDegrees(Math.atan2(-sign*vy,-sign*vx)));
                    p.scale((float)Math.sqrt(vx*vx+vy*vy)/13.11f,1,1);
                }
            }
            case "shot"->{if(id==20)p.translate(-ConstellationRig.TRAVEL*pull,0,0);}
            case "cog"->turn(p,0,0,t*.84f+use*65);
            case "pupil"->p.translate(s*.74f,0,0);
            case "socket1","socket2"->{float k=1+.09f*s;p.scale(k,k,1);}
            case "spirit"->turn(p,0,0,t*1.28f);
            case "raven"->{p.translate(0,.33f*l+use*.52f,0);turn(p,3*q,9*l,3*s);}
            case "awClaw","awMaul"->{float k=1+.052f*s;p.scale(k,k,1);}
            case "bear","wolf"->turn(p,0,1.2f*l,1.3f*s);
            case "solar"->{turn(p,11*l,t*1.28f,s*6);float k=.59f+.15f*Math.min(3,value)+.045f*q+.08f*use;p.scale(k,k,k);}
            case "orbit0"->turn(p,61,23,t*1.9f);
            case "orbit1"->turn(p,-17,54,-t*1.63f);
            case "wingL","wingR"->turn(p,0,7*l,(n.endsWith("L")?-1:1)*(s*4.5f+use*17-6));
            case "awHelix"->turn(p,0,t*3.4f,0);
            case "bolt"->{if(sample)p.translate(-Math.max(0,4*q-2),0,0);}
            default->{}
        }
    }
    static int finish(int c,int alloy,Face f,org.joml.Matrix3f n){
        if(alloy==3)return c;
        float x=f.nx*n.m00()+f.ny*n.m10()+f.nz*n.m20();
        float y=f.nx*n.m01()+f.ny*n.m11()+f.nz*n.m21();
        float z=f.nx*n.m02()+f.ny*n.m12()+f.nz*n.m22();
        float k=1/Mth.sqrt(Math.max(1.e-6f,x*x+y*y+z*z));
        x*=k;y*=k;z*=k;
        float brush=Math.abs(x*-.336f+y*.614f+z*.713f);
        brush*=brush;brush*=brush;brush*=brush;brush*=brush;
        float rim=Mth.clamp(.68f-Math.abs(z),0,1);
        int warm=alloy==1?0xffdda1:0xc9f0ff;
        float strength=alloy==2?.048f:.294f;
        int pale=mix(c,warm,(brush+.52f*rim*rim)*strength);
        int r=pale>>16,g=pale>>8&255,b=pale&255;
        float v=alloy==2?1.13f:1.074f;
        return Math.min(255,(int)(r*v))<<16 | Math.min(255,(int)(g*v))<<8 | Math.min(255,(int)(b*v));
    }
    static void mesh(int id,PoseStack pose,VertexConsumer buf,int light,int overlay,float t,boolean awake,int value,
                     int extra,float pull,float use,boolean shot,boolean sample){
        Figure figure=model(id);
        float pulse=.14f+.126f*wave(t*.185f+id);
        for(Bone bone:figure.parts){
            String n=bone.name;
            if(!show(n,id,awake,value,shot))continue;
            boolean charge=n.startsWith("charge"),stone=n.startsWith("socket"),rune=n.startsWith("rune"),glass=n.startsWith("glass");
            if(n.equals("shadeGlass")&&!sample)continue;
            boolean animate=!"core".equals(n);
            int k=charge||stone||rune||glass?last(n):0;
            int shade=-1;
            if(id==6&&charge)k*=25;
            if(id==6&&n.equals("vents"))k=50;
            if(id==3&&n.equals("whispers"))k=1;
            if(stone)shade=stoneTint((extra>>((k-1)*4))&15);
            else if(rune)shade=((extra>>(k-1))&1)==1?0x53baff:0xffe6bc;
            else if(glass)shade=switch((extra>>((k-1)*4))&15){case 1->0xfd6270;case 2->0x65efef;case 3->0xff982e;case 4->0xda75f2;default->-1;};
            boolean on=stone?((extra>>((k-1)*4))&15)>0:glass?((extra>>((k-1)*4))&15)>0:value>=k;
            if(animate){
                pose.pushPose();
                if(id==20&&charge&&k!=3){
                    int side=k<3?1:-1;
                    pose.translate(0,ConstellationRig.HINGE*side,0);
                    turn(pose,0,0,ConstellationRig.angle(side,pull)*Mth.RAD_TO_DEG);
                    pose.translate(0,-ConstellationRig.HINGE*side,0);
                }
                pose.translate(bone.x,bone.y,bone.z);
                motion(pose,bone,id,t,value,extra,pull,use,sample);
                pose.translate(-bone.x,-bone.y,-bone.z);
            }
            var mat=pose.last();
            for(Face f:bone.faces){
                int c=f.tint;
                boolean glow=f.emission==1||f.emission==2&&on;
                if(id==6&&!glow)c=mix(c,0x231928,.52f*(1-value*.01f));
                if(id==6&&glow)c=mix(c,0xffd456,value*.006f);
                if(f.emission==2&&!on)c=mix(c,0x151b26,.81f);
                if(glow){
                    if(shade>=0&&f.emission==2)c=mix(shade,c,.17f);
                    c=mix(c,0xffffff,pulse+.15f*use);
                }else if(awake&&c==0xe6a24f)c=mix(c,0xffdb8b,.41f);
                if(!glow)c=finish(c,f.alloy,f,mat.normal());
                int rgba=0xff000000|c,lum=glow?LIT:light;
                float[] a=f.points;
                for(int l=0,u=0;l<12;l+=3,u+=2)buf.addVertex(mat.pose(),a[l],a[l+1],a[l+2])
                    .setColor(rgba).setUv(f.uv[u],f.uv[u+1]).setOverlay(overlay).setLight(lum)
                    .setNormal(mat,f.nx,f.ny,f.nz);
            }
            if(animate)pose.popPose();
        }
    }
    static void sample(PoseStack pose,MultiBufferSource src,int id,float size,float yaw,float tilt,boolean awake,float t){
        pose.pushPose();
        var fig=model(id);
        float s=size/fig.radius;
        pose.scale(s,-s,s);turn(pose,-8,yaw,tilt);
        pose.translate(-fig.cx,-fig.cy,0);
        int points=switch(id){case 16->(int)(t/57)%4;case 19->awake?3:2;case 20->5;default->3;};
        int b=switch(id){case 4->awake?0x21:1;case 14->awake?0x41:1;case 13->5;default->0;};
        float draw=(id==7||id==20)?Mth.clamp(.56f+.71f*wave(t*.091f),0,1):0;
        if(id==16&&points==1){
            pose.translate(-4.72,3.36,0);turn(pose,0,0,12);
            mesh(id,pose,src.getBuffer(CUT),LIT,OverlayTexture.NO_OVERLAY,t,awake,points,b,draw,0,false,true);
            turn(pose,0,0,-12);pose.translate(9.44,0,0);turn(pose,0,0,-12);
        }
        mesh(id,pose,src.getBuffer(CUT),LIT,OverlayTexture.NO_OVERLAY,t,awake,points,b,draw,0,draw>.06f,true);
        pose.popPose();
    }
    // A translucent bevel and a second pass that trails the wrist instead of mirroring it.
    static void reflection(PoseStack pose,MultiBufferSource src,float t,float use,AbstractClientPlayer carrier,int overlay){
        float swing=carrier==null?0:Mth.sin(Mth.PI*carrier.getAttackAnim(t%1));
        var b=src.getBuffer(GHOST);
        for(Bone bone:model(12).parts())if(bone.name().equals("shadeGlass")){
            for(int j=0;j<2;j++){
                pose.pushPose();
                if(j==0){
                    float drag=wave((t-3)*.131f);
                    pose.translate(.54+.45*drag+use*.78+swing*.91,.14*drag,-.26);
                    turn(pose,0,3.6f*drag,-4+2.35f*drag-9*use-14*swing);
                }
                var z=pose.last();
                for(var f:bone.faces()){
                    int rgb=j==0?0xaffbff:f.tint;
                    int c=((j==0?78:187)<<24)|rgb;
                    for(int l=0;l<12;l+=3){
                        b.addVertex(z.pose(),f.points[l],f.points[l+1],f.points[l+2]).setColor(c)
                         .setUv(.43f,.43f).setOverlay(overlay).setLight(LIT).setNormal(z,f.nx,f.ny,f.nz);
                    }
                }
                pose.popPose();
            }
        }
    }
    static AbstractClientPlayer owner(ItemStack s,boolean first){
        var mc=Minecraft.getInstance();if(mc.level==null)return null;
        if(first)return mc.player;
        for(var p:mc.level.players())if(p.getMainHandItem()==s||p.getOffhandItem()==s)return p;
        return null;
    }
    public static boolean render(ItemStack s,ItemDisplayContext view,boolean left,PoseStack pose,MultiBufferSource src,int light,int overlay){
        if(view==ItemDisplayContext.GUI||s.isEmpty()||s.getItem() instanceof com.tacz.guns.api.item.IGun)return false;
        int i=id(s);if(i==0)return false;
        boolean fp=view.firstPerson(),hand=fp||view==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||view==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var player=hand?(fp?owner(s,true):Carriage.actor(s)):null;
        if(player==null&&hand&&!fp)player=owner(s,false);
        var d=player==null?null:AuroraArms.status(player.getId(),primary(i));
        int value=d==null?0:d.value(),extra=d==null?0:d.extra();
        float t=clock(),use=player==null?0:AuroraArms.gesture(player.getId(),primary(i));
        var n=info(s);
        if(i==5&&d!=null)extra=d.flags();
        if(i==14)extra=n.getInt("stone0")|(n.getInt("stone1")<<4);
        boolean awake=n.getBoolean("awake");
        boolean drawn=player!=null&&player.isUsingItem()&&player.getUseItem().getItem()==s.getItem();
        boolean loaded=i==7&&CrossbowItem.isCharged(s);
        float pull=loaded?1:!drawn?0:Mth.clamp((player.getTicksUsingItem()+t%1)/(i==5?5f:i==7?CrossbowItem.getChargeDuration(s,player):20f),0,1);
        pose.pushPose();
        int side=left?-1:1;
        boolean fitted=hand&&!fp&&Carriage.place(s,i,value,pose,side,pull,use,t);
        if(!hand){
            Figure f=model(i);float scale=(view==ItemDisplayContext.GROUND?.85f:1.04f)/f.radius;
            pose.translate(0,view==ItemDisplayContext.GROUND?.26:0,0);pose.scale(scale,scale,scale);
            turn(pose,0,9,i==5?0:-27);
            pose.translate(-f.cx,-f.cy,0);
        }else if(!fitted){
            float scale=fp?switch(i){
                case 5->.028f;case 7->.028f;case 20->.0225f;case 6,8,13,15,16,18,19->.026f;
                case 3,4,9,14,17->.0285f;default->.0318f;
            }:.047f;
            if(fp){
                float foot=switch(i){
                case 5->.147f;case 7->.199f;case 20->.105f;case 6,14->.344f;case 19->.393f;
                case 8->.145f;case 15,18->.222f;case 16->.065f;case 9->.23f;case 17->.13f;case 3,22->.04f;default->.087f;
            };
                float inward=switch(i){case 5,7,9,17,19->.108f;case 6,14,18->.163f;case 8,15,16->.12f;case 20->.004f;default->.056f;};
                pose.translate(-inward*side,foot+.07*use,(i==7||i==20?-.25:-.122)-.14*use);
                if(i==5){pose.translate(side*(-.094-.24*pull),.165*pull,-.24*pull);turn(pose,3,side*(151+24*pull),side*(10-9*pull));}
                else if(i==7)turn(pose,-83,side*-6,0);
                else if(i==20){pose.translate(side*-.07*pull,.033*pull,-.08*pull);turn(pose,0,side*(14+48*pull),side*(-25+21*pull));}
                else{
                    turn(pose,0,side*(-41+4*wave(t*.05f)),side*((i==18?6:-14)-12*use));
                    if(i==8||i==15||i==16||i==18||i==19)pose.translate(0,-.076,0);
                }
            }else{
                pose.translate(0,.09,0);
                if(i==5)turn(pose,-21,side*64,0);
                else if(i==7)turn(pose,-83,0,0);
                else if(i==20)turn(pose,0,side*67,-19*side);
                else turn(pose,0,side*-89,side*(9-6*use));
            }
            pose.scale(scale,scale,scale);
        }
        if(!fitted&&i==16&&hand&&player!=null){
            float s0=1-.32f*use;pose.scale(s0,s0,s0);
        }
        if(i==16&&value==1&&hand&&fp){pose.translate(0,3.61,0);pose.scale(1.17f,1.17f,1.17f);}
        if(i==12)reflection(pose,src,t,use,player,overlay);
        var vc=ItemRenderer.getFoilBufferDirect(src,CUT,true,s.hasFoil());
        mesh(i,pose,vc,light,overlay,t,awake,value,extra,pull,use,loaded||i==20&&drawn,false);
        pose.popPose();return true;
    }
}
