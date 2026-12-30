package fw.market.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fw.market.WinchRig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import static java.lang.Math.*;

/** The receiving track, two axle boxes and a counterweighted hinged lid.
 * All measurements are in sixteenths of a block in the site's own frame. */
final class WinchRenderer extends EntityRenderer<WinchRig> {
    private final WorkRenderer painter=new WorkRenderer();
    private final Casting casting=new Casting(painter);
    WinchRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @Override public boolean shouldRender(WinchRig rig,net.minecraft.client.renderer.culling.Frustum view,double x,double y,double z){
        // The short loading branch belongs to the centre gauge even when that
        // gauge is behind the customer's camera. No separate invisible actor.
        return super.shouldRender(rig,view,x,y,z)||rig.panel()==1&&rig.shouldRender(x,y,z)
            &&view.isVisible(rig.getBoundingBox().inflate(4,2,4));
    }
    @Override public ResourceLocation getTextureLocation(WinchRig e){return WorkRenderer.grain();}
    @Override public void render(WinchRig rig,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var mc=Minecraft.getInstance();
        var camera=mc.gameRenderer.getMainCamera().getPosition().subtract(rig.getPosition(partial));
        pose.pushPose();
        painter.begin(pose,buffers,LightTexture.pack(max(7,LightTexture.block(light)),LightTexture.sky(light)),false);
        var m=painter.mesh;m.eye(camera.x,camera.y,camera.z);m.push();m.ry(-rig.getYRot());
        casting.rig=rig;casting.t=rig.age(partial);casting.travel=rig.reach(partial);
        casting.target=mc.crosshairPickEntity==rig&&mc.screen==null;
        casting.sculpt();casting.rig=null;
        m.pop();painter.finish();pose.popPose();
    }
    private static final class Casting extends Carving {
        static final int PINE=0x23535a,TEAL=0x377174,JADE=0x6bb2a0,FIRE=0xffac40,CRIMSON=0xbf3e24;
        boolean target;
        WinchRig rig;
        double t,travel;
        Casting(WorkRenderer renderer){super(renderer);}
        @Override void draw(){
            finish(METAL);
            if(rig.panel()>=0){
                if(rig.panel()==1)siding();
                gauge();
            }else if(rig.cart()){
                // Match the angle of the chord between the front and back axles.
                double turn=toDegrees(atan2(WinchRig.trackX(travel+.1)-WinchRig.trackX(travel-.1),.688));
                pivot(0,0,0,0,turn,0);wagon();end();
            }else controls();
        }
        int light(){
            if(rig.blocked())return 0xff4431;
            return rig.delivered()?0x89ffd5:rig.turning()||rig.returning()?0xff8144:target?0xffefb5:0xffbd4a;
        }
        // All offsets measured from the blue dial. The short rails are visual
        // details only, not harvestable blocks or a second set of loot slots.
        void siding(){
            pivot((WinchRig.trackX(0)-1.5)*16,-1.10*16,(1.13-2.14)*16,0,0,0);
            finish(WOOD);
            b(0,4.76,.18,18.42,4.99,2.77,0x684230);
            for(int d=-1;d<=1;d+=2){
                b(d*6.92,4,.28,2.55,8.06,2.26,IRON);
                b(d*6.92,5.3,1.53,2.9,3.8,1.35,FIRE);
                if(mid)pin(d*6.92,5.27,2.29,.58,.64,BLACK);
            }
            finish(METAL);end();
            int pieces=mid?14:7;
            // Pairs of rolled rails and cross ties through the points.
            double lx=0,lz=0,a=0;
            for(int i=0;i<=pieces;i++){
                double k=-.218+1.055*i/pieces;
                double x=(WinchRig.trackX(k)-1.5)*16,z=(WinchRig.trackZ(k)-2.14)*16;
                double turn=toRadians(WinchRig.heading(k));
                if(i<pieces&&k<.67&&(!mid||i%2==0)){
                    pivot(x,-17.16,z,0,toDegrees(turn),0);
                    b(0,0,0,17,.81,2.42,0x664532);
                    if(close)for(int d=-1;d<=1;d+=2)b(7.43*d,.55,0,.92,.62,.9,BRASS);
                    end();
                }
                if(i>0)for(int d=-1;d<=1;d+=2){
                    double gauge=d*6.64;
                    double x1=lx+cos(a)*gauge,z1=lz-sin(a)*gauge,x2=x+cos(turn)*gauge,z2=z-sin(turn)*gauge;
                    bar(x1,-16.44,z1,x2,-16.44,z2,1.34,.83,STEEL);
                    if(mid)bar(x1,-15.99,z1,x2,-15.99,z2,.93,.21,EDGE);
                }
                lx=x;lz=z;a=turn;
            }
        }
        void gauge(){
            int i=rig.panel();
            int dye=i==0?0x9acd48:i==1?0x61cfe9:0xba7ad9;
            int note=rig.echo();
            double ring=note==0?0:1-Workshop.step((t-21)/42);
            double thump=ring*Workshop.pulse(t,0,3,5,11);
            plate(0,6,-.87,11.8,12.12,2.62,.79,INK);
            plate(0,6,.22,11.35,11.69,1.36,.71,BRASS);
            plate(0,6,.98,10.48,10.81,.94,.71,PINE);
            if(mid)for(int a=-1;a<=1;a+=2)for(int b=-1;b<=1;b+=2)pin(4.41*a,6+b*4.4,1.59,.48,.42,LIGHT);
            pin(0,7,1.6,4.27,1,STEEL);pin(0,7,2.15,3.8,.34,BRASS);
            pin(0,7,2.36,3.46,.22,BLACK);
            m.glow(ring>0||target);
            for(int j=0;j<=i;j++)b((j-i*.5)*1.58,2.14,1.63,.88,1.76,.46,dye);
            b(0,11.98,1.62,5.58,.81,.39,ring>0?0xffefb4:dye);
            if(mid)for(int j=-4;j<=4;j++){
                pivot(0,7,2.5,0,0,20*j);
                b(0,2.94,0,.37,j%2==0?.93:.48,.16,j==-4?RED:j>2?dye:LIGHT);end();
            }
            m.glow(false);
            double reading=switch(note){
                case 1->146+8*sin(t*.71);
                case 2->75+51*sin(t*1.7);
                default->28+9*sin(t*.35);
            };
            pivot(0,6.45,2.63,0,0,76-ring*reading-(target?7:0));
            b(0,1.57,0,.33,3.18,.24,0xffcf69);end();
            pin(0,6.45,2.94,.84,.59,IRON);
            pivot(0,4,.72-thump*1.29,0,0,0);
            b(0,.27,2.6,.59,1.53,1.12,STEEL);
            pin(0,0,3.35,1.38,1.23,COPPER);pin(0,0,4.04,1.13,.53,target?LIGHT:dye);
            end();
        }
        void controls(){
            // The real hand and handle are attached to the seated mechanic.
            // Brass feed, a pressure gauge and cage remain fixed to the chair.
            b(.12,-1.7,-1,3.8,7.9,3.52,IRON);
            plate(.12,.48,-.88,5.43,3.55,3.83,.5,PINE);
            for(int i=-1;i<=1;i+=2){
                pin(1.48*i,.42,1.18,.44,.53,EDGE);
                bar(1.3*i,.28,-1,1.3*i,-5.43,-3.4,.74,.72,BRASS);
            }
            pivot(3.21,4.61,-2.36,0,0,0);
            b(-1.1,-2.37,0,2.4,4,1.05,BRASS);
            pin(0,0,0,2.92,1.39,IRON);
            pin(0,0,.65,2.64,.59,BRASS);
            pin(0,0,1.01,2.19,.25,INK);
            if(close){
                for(int i=-3;i<=3;i++){
                    pivot(0,0,1.198,0,0,i*31);b(0,1.75,0,.24,.46,.12,i< -1?RED:LIGHT);end();
                }
            }
            pivot(0,0,1.24,0,0,rig.turning()?49-110*travel+6*wave(t,0,6):rig.delivered()?-72:59);
            b(0,.77,0,.29,1.74,.22,FIRE);end();
            pin(0,0,1.48,.36,.33,EDGE);end();
            pivot(-.05,1.03,1.31,0,0,0);
            plate(0,0,0,5.12,1.65,.43,.45,BLACK);m.glow(true);
            b(0,.05,.22,4.45,.84,.22,light());
            m.glow(false);end();
            if(!Workshop.dressed("beaver")){
                b(0,5,-1.35,1.2,9,1.35,STEEL);
                plate(0,7,-.26,4.7,6,2,.56,PINE);
                pivot(0,7,.75,rig.turning()?42:-45,0,0);
                b(0,0,1.7,.67,.67,3.55,BRASS);b(0,0,3.4,3.7,1.2,1.23,CRIMSON);end();
            }
        }
        void wagon(){
            double roll=-travel*3.89*16*180/(PI*2.15);
            for(int d=-1;d<=1;d+=2){
                pivot(0,2.14,d*5.68,0,90,roll);
                pin(0,0,0,.79,15,BLACK);
                for(int s=-1;s<=1;s+=2){
                    pin(0,0,6.26*s,2.36,.3,IRON);
                    m.cyl(0,0,6.9*s,2.15,1.16,12,STEEL);
                    pin(0,0,7.51*s,1.4,.27,INK);
                    if(mid)for(int j=0;j<3;j++){b(0,0,7.66*s,.33,3.11,.22,COPPER);m.rz(60);}
                    pin(0,0,7.9*s,.72,.54,BRASS);
                }
                end();
            }
            double bounce=(rig.turning()||rig.returning())?wave(t,0,4)*.13*sin(PI*travel):0;
            pivot(0,bounce,0,0,0,0);
            b(0,4,0,15,1.86,17.6,BLACK);
            b(0,5.27,0,15.2,.89,18,BRASS);
            b(0,5.92,0,14.4,1.26,17.2,INK);
            double hinge=rig.delivered()?Workshop.step((t-1)/10):rig.returning()&&travel>.88?1-Workshop.step(t/7):0;
            if(hinge>0&&rig.delivered()){
                for(int j=0;j<4;j++)for(int i=0;i<3;i++){
                    int k=3*j+i;
                    int ore=(k%3==0?0xe2924c:k%3==1?0x80afa0:0xb44027);
                    double height=rig.full()?11.43:10.67;
                    pivot((i-1)*4.24,height+wave(k,2,7)*.91,(j-1.5)*3.76,16*k,47*k,21*k);
                    b(0,0,0,4.61,4.5,4.81,k%2==0?0x5b5753:0x413f41);
                    if(mid){b(.1,2.16,-.35,2.22,1.12,2.45,ore);b(-1.36,-1.44,.69,2.1,2,2.5,ore);}
                    end();
                    if(mid&&hinge>.76&&j>0&&j<3){
                        b((i-1)*4.06,height+2.42,(j-1.5)*3.76,1.71,.66,1.63,ore);
                        b((i-1)*4.06-.7,height+2.54,(j-1.5)*3.76+.61,.89,.53,.73,0xffcf85);
                    }
                }
            }
            for(int s=-1;s<=1;s+=2){
                b(7.23*s,9.52,0,1.15,8.35,17.27,PINE);
                for(int z=-7;z<=7;z+=7){
                    b(7.8*s,9.49,z,.64,8.52,1.51,IRON);
                    if(mid)for(int y=7;y<=12;y+=5)b(8.13*s,y,z,.24,.62,.62,BRASS);
                }
                b(7.5*s,13.43,0,1.51,.91,18.05,EDGE);
                b(0,9.54,8.54*s,14.77,8.42,.97,TEAL);
                b(0,13.43,8.75*s,15.45,.98,1.23,EDGE);
                b(0,11.86,9.14*s,15.03,1.02,.37,BRASS);
                b(0,8.09,9.13*s,15.06,.53,.42,IRON);
                b(0,4.14,9.27*s,5.24,1.71,1.26,IRON);
                if(close)for(int k=-1;k<=1;k+=2){
                    b(5.82*k,9.42,9.18*s,1.14,8.11,.41,STEEL);
                    for(int h=7;h<=12;h+=5)pin(5.82*k,h,9.46*s,.39,.29,BRASS);
                }
            }
            plate(0,9.62,9.31,7.24,4.26,.59,.65,BLACK);
            for(int i=0;i<3;i++){
                m.glow(true);b((i-1)*1.84,9.35,9.72,1.09,1.43,.34,rig.full()||i==1?light():0x523c2a);m.glow(false);
            }
            pivot(0,13.87,-8.31,-104*hinge,0,0);
            b(0,.38,8.37,15.21,1.15,17.04,IRON);
            for(int i=-1;i<=1;i+=2){
                b(i*4.75,.97,8.32,1.33,.81,16.9,COPPER);
                b(i*4.75,.23,.18,2.51,2.27,1.46,BRASS);
            }
            b(0,.9,8.39,8.02,.72,16.46,PINE);
            b(0,.07,17.08,3.78,1.77,1.31,BRASS);
            m.glow(target);b(0,.6,17.86,2.98,.51,.5,target?LIGHT:CRIMSON);m.glow(false);
            end();end();
        }
    }
}
