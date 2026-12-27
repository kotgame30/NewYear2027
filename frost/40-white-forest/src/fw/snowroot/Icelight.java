package fw.snowroot;
import static java.lang.Math.*;
import static fw.snowroot.Drift.*;


/** A few hand-placed features can afford real perspective reprojection. The server sees
 * regular ice. Geometry is emitted directly into Drift's existing, depth-tested pass. */
final class Icelight {
    private static double clip(double x){return Math.clamp(x,0.,1.);}
    private static double mix(double a,double b,double r){return a+(b-a)*r;}
    private static final int COLD=0x5DF9FF;
    static void spine(String id,double x,double y,double z,double sx,double sy,double sz,boolean lake){
        var model=Timber.models.get(id);
        if(model==null||eye.z<z+.4)return;
        double span=hypot(eye.x-x,eye.z-z);
        double shore=lake?clip((span-9)/32.):clip((span-1)/13.);
        double fade=clip((lake?78:39)-span);
        if(fade==0)return;
        double power=(lake?.61:.55)+.35*shore+.05*sin(time*.042);
        power*=fade;
        for(var part:model.parts()) for(var skin:part.skins()) {
            if(skin.material()!=1)continue;
            var a=skin.faces();
            for(int i=0;i<a.length;i+=23){
                if(a[i+2]<.68)continue;
                // Recover the long edge of each of the authored, tilted quads.
                double uy=a[i+4]-a[i+9];
                boolean first=abs(uy)>abs(a[i+4]-a[i+19]);
                int f=i+3,g=first?i+8:i+18,k=i+13,l=first?i+18:i+8;
                double x0=x+sx*.5*(a[f]+a[l]),y0=y+sy*.5*(a[f+1]+a[l+1]);
                double x1=x+sx*.5*(a[g]+a[k]),y1=y+sy*.5*(a[g+1]+a[k+1]);
                double zm=z+a[f+2]*sz+.019;
                double radius=(lake?.064:.043)*(1+shore*.68);
                for(int side=-1;side<=1;side+=2){
                    for(int step=0;step<4;step++){
                        double m=radius*(step==0?0:step==1?.86:step==2?2.36:5.7);
                        double h=radius*(step==0?.86:step==1?2.36:step==2?5.7:14.);
                        double a1=power*(step==0?222:step==1?139:step==2?55:15);
                        double a2=power*(step==0?139:step==1?55:step==2?15:0);
                        int tint=step==0?0xB5FFFF:COLD;
                        put(x0+side*m,y0,zm,tint,a1);put(x1+side*m,y1,zm,tint,a1);
                        put(x1+side*h,y1,zm,COLD,a2);put(x0+side*h,y0,zm,COLD,a2);
                    }
                }
                if(!lake||eye.y<=-14.98||span<3)continue;
                // A vertical feature gets very long at grazing angles. Subdivide before projecting
                // to preserve falloff at shore and avoid a line that appears to telegraph a spell.
                double alt=eye.y+15;
                if(abs(y0-y1)<.01)continue;
                double t0=alt/(alt+max(.03,y0+15)),t1=alt/(alt+max(.03,y1+15));
                double u0=mix(eye.x,x0,t0),v0=mix(eye.z,zm,t0);
                double u1=mix(eye.x,x1,t1),v1=mix(eye.z,zm,t1);
                int slices=min(48,max(2,(int)ceil(hypot(u0-u1,v0-v1)*1.5)));
                double prevU=0,prevV=0,previous=0,w0=0;
                for(int j=0;j<=slices;j++){
                    double t=j/(double)slices, wx=mix(u0,u1,t),wz=mix(v0,v1,t);
                    double d=hypot(wx-eye.x,wz-eye.z);
                    double local=clip((23.35-hypot(wx-.5,wz-66.5))/2)*clip((d-2)/6.);
                    wx+=.028*sin(4*wz+time*.016)+.019*sin(21*wz);
                    double w=(.05+.125*shore)*mix(t0,t1,t)+.024;
                    double strength=local*(.44+.56*shore)*(.72+.28*sin(wz*2.7+time*.016))*(.36+.64*mix(t0,t1,t));
                    if(j>0&&(strength>.002||previous>.002)){
                        band(prevU,prevV,w0,previous,wx,wz,w,strength);
                    }
                    prevU=wx;prevV=wz;previous=strength;w0=w;
                }
            }
        }
    }
    static void band(double u,double v,double w,double a,double x,double z,double h,double b){
        double y=-14.989;
        for(int s=-1;s<=1;s+=2){
            put(u,y,v,0xCEFFFF,a*151);put(u+s*w,y,v,COLD,a*66);
            put(x+s*h,y,z,COLD,b*66);put(x,y,z,0xCEFFFF,b*151);
            put(u+s*w,y,v,COLD,a*66);put(u+s*w*4.4,y,v,COLD,0);
            put(x+s*h*4.4,y,z,COLD,0);put(x+s*h,y,z,COLD,b*66);
        }
    }
    static void hills(){
        if(!near(1,191,102,37))return;
        spine("Fissure",1.49,191,99.02,1,1,1,false);
        spine("Fissure",1.77,195,99.02,1,1,1,false);
        if(eye.z>98.6){
            shaft(.63,188.27,99.19,-1.23,-4.04,4.7,.54,1.9,0x42DBFF,72);
            glow(.5,186.63,98.72,2.7,0x1BD9FF,145);
            glow(.52,184.56,100.51,1.89,0x29CCFF,58);
        }
    }
    static void thaw(){
        if(!near(.5,-11,66,50))return;
        spine("LakeMonolith",.5,-15,40.78,1.66,2.38,1.13,true);
        // Keep the middle of the lake empty for the eight attacks.
        shaft(-19.1,2.28,56.5,-1.1,-19,4.16,2.15,4.31,0x80F7FF,116);
        shaft(-18.51,1.45,57.4,-2.14,-15,5.51,.67,1.74,0xCFFFFF,104);
        shaft(-20.69,1.24,56.1,-3.0,-17.35,2.4,.51,1.4,0xCFFFFF,93);
        shaft(25,-3.3,61.07,-2.85,-12,.57,.53,1.92,0x83FBFF,68);
        glow(-23.69,-13.1,60.89,4.6,0x79F0FF,65);
        glow(24.68,-12.1,61.1,3.54,0x44ECFF,57);
        for(int j=0;j<68;j++){
            double t=fract(rand(j+415)+time*(.008+.009*rand(j+1)));
            double x=-23.85+1.3*(1-t),z=56.36+8.71*rand(j+4);
            sprite(x,-14.91+1.39*sin(t*PI),z,.024,.044,0xADFAFF,130*sin(t*PI),t*3.1);
        }
    }
    // Reflect the vertices of each white pine. Clip to the actual basin and stop the
    // image in the snow. The reflected trees move parallax-correctly as the player walks.
    static void glass(){
        if(!near(0,98,-148,34)||eye.y<=94.03||eye.z>=-140.25)return;
        var model=Timber.models.get("GlassPine");
        if(model==null)return;
        double ca=cos(toRadians(164)),sa=sin(toRadians(164)),alt=eye.y-94;
        for(int p=-8;p<=6;p+=14){
            double center=p+1.79;
            double power=clip((-140.3-eye.z)/6.7)*clip((24.5-abs(eye.x-center))/8.5);
            if(power<.01)continue;
            for(var part:model.parts()) for(var skin:part.skins()){
                var a=skin.faces();
                for(int i=0;i<a.length;i+=23){
                    // Cull the back side in the virtual view below the ice.
                    double nx=(ca*a[i]+sa*a[i+2]),nz=(-sa*a[i]+ca*a[i+2]),ny=a[i+1];
                    if(nx*(eye.x-center)+nz*(eye.z+136.21)-ny*(alt+6)<0)continue;
                    int tint=ny<-.65?0xBFF3FF:(ny>.25?0x1B4980:0x568ABD);
                    for(int j=0;j<4;j++){
                        int k=i+3+j*5;
                        double dx=a[k]*2.25,dz=a[k+2]*2.15;
                        double r=alt/(alt+2.5+a[k+1]*2.22);
                        double x=mix(eye.x,center+ca*dx+sa*dz,r),z=mix(eye.z,-136.21-sa*dx+ca*dz,r);
                        double fade=clip((-140.57-z)*1.3)*clip((z+152.16)*.69)*clip(17-abs(x));
                        put(x+.028*sin(21*z+time*.009),94.009,z,tint,(ny<-.65?43:32)*power*fade);
                    }
                }
            }
            // Fine, broken streaks follow the outside of each glazed bay. No beams across the valid trail.
            for(int j=0;j<34;j++){
                double x=p-4.82+rand(j+10)*10.52;
                double z=-140.92-rand(j+57)*7.89;
                double f=.5+.5*sin(time*.027+3.46*j);
                double w=(.02+.4*rand(j+262))*(1.11-f*.66);
                put(x-w,94.011,z,SKY,0);put(x,94.011,z-.034,SKY,f*65*power);
                put(x+w,94.011,z,SKY,0);put(x,94.011,z+.018,MILK,f*32*power);
            }
            for(int j=0;j<2;j++){
                double x=p+.5+(j==0?-5.25:5.25);
                shaft(x,104.7,-140.31,.04,-10.51,.021,.67,1.18,0x3784CA,58*power);
            }
        }
    }
}
