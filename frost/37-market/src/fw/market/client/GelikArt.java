package fw.market.client;

/**
 * Winter W463. All lengths are blocks, axle line X, rear +Z. One set of geometry
 * for the client and the modelling turntable. No loot, tile entities or textures.
 */
final class GelikArt {
    private static final int PAINT=0x202730, SHADOW=0x12171e, SEAM=0x090d14, EDGE=0x384556;
    private static final int RUBBER=0x18191e, BRIGHT=0xc4cbd0, STEEL=0x7d8992, CHROME=0xa9b8c5;
    private static final int VINYL=0x2d3037, LEATHER=0x403631;
    private static final int[] SIDES={-1,1};
    private static final double AXLE=1.416, TRACK=.817, CENTRE=.39;
    private static final double[] C=new double[17], S=new double[17];
    static {
        for(int i=0;i<=16;i++) {
            double a=(i-.5)*Math.PI/8;
            C[i]=Math.cos(a); S[i]=Math.sin(a);
        }
    }

    private final Mesh m;
    private int hover=-1,locked=-1;
    private final double door;
    private final boolean lamps,close,detail;
    private final int stock;

    private static final double[] PARKED={0,0,0,0};
    private final double[] doors;
    private final double horn,time;
    private final boolean dome;
    private final int radio;
    private double steer,speed,lid;
    record Suspension(double pitch,double bank,double[] contact,double[] travel){}
    private Suspension suspension;
    private boolean brake,hazard,reverse;

    private GelikArt(Mesh m,double door,boolean lights,int mask,double time,double[] doors,int radio,boolean dome,double horn){
        this.m=m;this.door=Math.clamp(door,0.0,1.0);lamps=lights;stock=mask;
        this.time=time;this.doors=doors;this.radio=radio;this.dome=dome;this.horn=horn;
        // Keep the silhouette, door motion and signalling at every distance.
        close=m.near(12);detail=m.near(26);
    }
    static void draw(Mesh m,double door,boolean lights,int mask,double time){
        drawCabin(m,door,lights,mask,time,PARKED,0,false,0,0,0,0,false,false,false,0,-1,false,false,-1);
    }
    static void drawCabin(Mesh m,double door,boolean lights,int mask,double time,double[] doors,int radio,boolean dome,
                          double horn,double roll,double steer,double speed,boolean brake,boolean hazard,boolean reverse,double lid,int hover,
                          boolean ice,boolean dark,int locked){
        drawCabin(m,door,lights,mask,time,doors,radio,dome,horn,roll,steer,speed,brake,hazard,reverse,lid,
            hover,ice,dark,locked,new Suspension(0,0,PARKED,new double[]{roll,roll,roll,roll}));
    }
    static void drawCabin(Mesh m,double door,boolean lights,int mask,double time,double[] doors,int radio,boolean dome,
                          double horn,double roll,double steer,double speed,boolean brake,boolean hazard,boolean reverse,double lid,int hover,
                          boolean ice,boolean dark,int locked,Suspension suspension){
        var model=new GelikArt(m,door,lights,mask,time,doors,radio,dome,horn);
        model.hover=hover;model.locked=locked;
        model.suspension=suspension;model.steer=steer;model.speed=speed;model.lid=lid;
        model.brake=brake;model.hazard=hazard&&time%17<8;model.reverse=reverse;
        try {
            model.ground(ice,dark);
            model.runningGear();
            m.push();m.rx(suspension.pitch);m.rz(suspension.bank);
            model.frame();
            model.salon();
            model.front();
            model.cargo();
            model.gate();
            for(int side:SIDES)model.coachwork(side);
            model.glass();
            m.pop();
        } finally {m.endView();}
    }
    private void b(double x,double y,double z,double w,double h,double l,int color){
        m.box(x,y,z,w,h,l,color);
    }
    // Surface details: avoid extrusion for printed ink, enamel and hidden rotor faces.
    private void rect(double x,double y,double z,double w,double h,int color){
        double l=x-.5*w,r=x+.5*w,t=y+.5*h,d=y-.5*h;
        m.quad(l,d,z,r,d,z,r,t,z,l,t,z,color);
    }
    private void disc(double r,double z,int color){
        for(int i=0;i<16;i+=2)
            m.quad(0,0,z,r*C[i],r*S[i],z,r*C[i+1],r*S[i+1],z,r*C[i+2],r*S[i+2],z,color);
    }

    // Tinted rubber and paint highlights are part of the same faceted silhouette.
    private void ring(double r1,double z1,double r2,double z2,int color){
        for(int i=0;i<16;i++){
            int n=i+1;
            m.quad(r1*C[i],r1*S[i],z1, r2*C[i],r2*S[i],z2,
                r2*C[n],r2*S[n],z2, r1*C[n],r1*S[n],z1,color);
        }
    }
    private void ground(boolean ice,boolean dark){
        // Keep only contact patches and the reflected lights on clear ice.
        for(int i=0;!ice&&i<3;i++){
            double x=.96-i*.095,z=2.28-i*.16,y=.005+i*.001;
            m.quad(-x,y,-z,-x,y,z,x,y,z,x,y,-z,0x3210131a);
        }
        for(int s:SIDES){
            for(int t:SIDES){
                double x=s*TRACK,z=t*AXLE;
                double floor=.009+suspension.contact[(t<0?0:2)+(s<0?0:1)];
                m.quad(x-.152,floor,z-.23,x-.152,floor,z+.23,x+.152,floor,z+.23,x+.152,floor,z-.23,0x8c10141c);
            }
            if(!dark)continue;
            if(brake){
                m.glow(true);
                for(int i=0;i<5;i++){
                    double x=s*.77,y=.013+i*.0015,r=.73-i*.13;
                    m.quad(x-r,y,2.18,x-r*.63,y,2.52+r,x+r*.63,y,2.52+r,x+r,y,2.18,0x24ee2414);
                }
                m.glow(false);
            }
            if(!lamps)continue;
            // Small, diffuse ground pools, not a pair of solid suspended beams.
            m.glow(true);
            for(int i=0;i<6;i++) {
                double x=(.83-.016*i)*s,z=-4.25+.103*i,r=1.2-i*.133,y=.012+i*.0016;
                for(int j=0;j<16;j+=2){
                    m.quad(x,y,z,x+r*C[j+2],y,z+1.85*r*S[j+2],
                        x+r*C[j+1],y,z+1.85*r*S[j+1],x+r*C[j],y,z+1.85*r*S[j],ice?0x2cffedbd:0x1fffdd92);
                }
            }
            m.glow(false);
        }
    }
    // Axles follow their two contacts while the sprung body tilts independently.
    private void runningGear(){
        for(int t:SIDES){
            int first=t<0?0:2;
            double left=suspension.contact[first],right=suspension.contact[first+1];
            m.push();m.move(0,.375+.5*(left+right),AXLE*t);
            m.rz(Math.toDegrees(Math.atan2(right-left,2*TRACK)));m.ry(90);
            b(0,0,0,.105,.098,1.452,0x1b2024);
            m.cyl(0,0,0,.132,.201,8,0x23252c);
            m.pop();
            for(int s:SIDES){
                int i=first+(s<0?0:1);
                m.push();m.move(TRACK*s,CENTRE+suspension.contact[i],AXLE*t);
                if(t<0)m.ry(steer*(1-.09*s*Math.signum(steer)));
                m.ry(s*90);
                wheel(Math.toDegrees(s*suspension.travel[i]/CENTRE),t*s);m.pop();
            }
        }
    }
    private void frame(){
        b(0,.477,0,1.28,.208,4.24,SEAM);
        b(0,.568,.02,1.312,.224,4.34,SHADOW);
        b(0,.647,.11,1.42,.077,4.16,0x26272b);
        for(int s:SIDES){
            b(.477*s,.372,0,.117,.127,4.256,0x171b22);
            b(.853*s,.414,.008,.221,.095,1.904,0x13181f);
            b(.907*s,.447,.008,.142,.023,1.891,STEEL);
            b(.969*s,.411,.008,.019,.032,1.845,CHROME);
            for(int i=0;i<3;i++)b(s*(.868+i*.042),.463,.008,.024,.009,1.818,SEAM);
            for(int t:SIDES)arch(s,t*AXLE);
        }
        m.cyl(.59,.293,2.1,.053,.40,10,STEEL);
        m.push();m.move(.59,.293,2.302);disc(.041,0,0x111016);m.pop();
        b(0,.383,-2.015,1.155,.066,.329,0x454954);
        for(int i=-3;i<=3;i++){
            m.push();m.move(i*.145,.343,-2.086);m.rx(29);
            b(0,0,0,.073,.039,.266,STEEL);
            b(0,-.021,0,.041,.007,.176,SHADOW);m.pop();
        }
    }

    private void wheel(double roll,int caliperSide){
        // Tyre section. A flat of the 16-sided tyre meets the ground exactly.
        double outer=CENTRE/C[0];
        boolean outside=m.outsideWheel();
        if(close&&outside){
            // The calliper is bolted to the upright, never to the rotating hub.
            b(.142*caliperSide,.006,.12,.064,.175,.026,0x9e3432);
            rect(.142*caliperSide,.006,.134,.029,.116,0x782824);
        }
        m.rz(roll);
        m.push();m.ry(180);disc(.353,.133,SEAM);m.pop();
        ring(outer,.101,outer,-.103,RUBBER);
        ring(outer,-.103,.352,-.133,0x111319);
        ring(.36,.139,outer,.101,0x24262d);
        if(!outside||!detail){
            disc(.36,.139,0x191b21);
            if(outside){
                disc(.245,.141,STEEL);
                disc(.21,.144,0x282f38);
                for(int i=0;i<5;i++){
                    m.push();m.rz(72*i);rect(0,.122,.147,.072,.192,CHROME);m.pop();
                }
                disc(.069,.15,STEEL);
            }
            return;
        }
        ring(.249,.13,.28,.144,0x101217);
        ring(.28,.144,.335,.142,0x212329);
        ring(.335,.142,.36,.139,0x17191e);
        if(close)for(int i=0;i<16;i++){
            // Shallow, staggered all-terrain grooves, aligned to the tread faces.
            m.push();m.rz(i*22.5);
            m.quad(.391,-.055,-.107,.391,-.023,.024,.391,-.043,.113,.391,-.065,.104,0x0e1016);
            m.pop();
        }
        disc(.268,.109,0x282f38);
        ring(.221,.112,.228,.136,0x63707b);
        ring(.228,.136,.248,.136,BRIGHT);
        ring(.248,.136,.258,.125,STEEL);
        disc(.166,.114,STEEL);
        for(int i=0;i<5;i++){
            m.push();m.rz(72*i);
            // Cast spokes taper out into a darker rim lip.
            m.quad(-.048,.052,.149,.048,.052,.149,.033,.229,.137,-.033,.229,.137,CHROME);
            m.quad(.048,.052,.149,.048,.052,.112,.033,.229,.112,.033,.229,.137,0x626e7a);
            m.quad(-.048,.052,.112,-.048,.052,.149,-.033,.229,.137,-.033,.229,.112,0x90949a);
            m.quad(-.036,.074,.150,-.017,.074,.150,-.011,.227,.139,-.025,.227,.139,0xe2e3dd);
            m.pop();
        }
        disc(.093,.152,BRIGHT);
        disc(.052,.154,0x393e47);
        star(.041,.162,.009);
        if(close)for(int i=0;i<5;i++){
            m.push();m.rz(72*i+36);
            rect(0,.073,.154,.022,.022,0x414956);
            rect(0,.074,.155,.014,.014,STEEL);
            rect(0,.078,.156,.014,.004,0xdeebf2);
            m.pop();
        }
    }
    private void star(double r,double z,double thickness){
        for(int i=0;i<3;i++){
            m.push();m.rz(120*i);
            m.quad(-thickness,0,z, 0,-thickness,z, thickness,0,z, 0,r,z,BRIGHT);
            m.pop();
        }
    }

    private void arch(int s,double z){
        // No solid wheelhouse through the tyre. Curved tops are built from three flats.
        b(.789*s,.91,z,.221,.118,1.02,PAINT);
        b(.86*s,.902,z,.222,.081,.651,EDGE);
        b(.958*s,.899,z,.028,.087,.657,0x242d39);
        b(.968*s,.931,z,.023,.013,.644,STEEL);
        b(.931*s,.945,z,.094,.008,.645,0x3c5061);
        for(int d:SIDES){
            m.push();m.move(.861*s,.713,z+d*.408);m.rx(-d*23);
            b(0,0,0,.219,.463,.078,PAINT);
            b(s*.099,.009,0,.027,.422,.073,0x323d4a);
            b(s*.11,.008,d*.028,.014,.417,.008,STEEL);
            m.pop();
            b(.786*s,.698,z+d*.516,.182,.433,.042,SHADOW);
            // Body beyond the arch follows the same slope.
            side(s,.888,z+d*.314,.936,z+d*.518,.936,z+d*.518,.522,z+d*.49,.522,PAINT);
        }
        b(.824*s,.39,z+.502,.212,.231,.034,RUBBER);
        b(.824*s,.475,z+.522,.197,.025,.014,0x292f39);
    }
    // Side quads accept either winding to keep mirrored bodywork outward-facing.
    private void side(int s,double x,double z1,double y1,double z2,double y2,
                      double z3,double y3,double z4,double y4,int color){
        double area=(z2-z1)*(y3-y1)-(y2-y1)*(z3-z1);
        x*=s;
        if(area*s<0)m.quad(x,y1,z1,x,y2,z2,x,y3,z3,x,y4,z4,color);
        else m.quad(x,y4,z4,x,y3,z3,x,y2,z2,x,y1,z1,color);
    }

    private void coachwork(int s){
        // Fixed wings and rocker panel; the opening behind a door contains no painted slab.
        b(.806*s,.719,-2.059,.192,.439,.267,PAINT);
        b(.85*s,.721,2.053,.104,.441,.277,PAINT);
        b(.85*s,1.095,-1.538,.109,.309,1.325,PAINT);
        b(.85*s,1.095,1.608,.109,.309,1.14,PAINT);
        b(.789*s,.563,.002,.22,.186,1.852,SHADOW);
        b(.738*s,.661,.006,.165,.019,1.834,STEEL);
        b(.896*s,.527,-.012,.025,.024,1.747,EDGE);
        b(.848*s,1.135,.098,.089,.982,.074,0x15191e);
        b(.847*s,1.197,1.045,.082,.942,.073,SEAM);
        b(.897*s,.961,.095,.013,.563,.031,EDGE);
        b(.89*s,.87,-.894,.035,.689,.048,SEAM);
        belt(s,-1.36,.964);
        belt(s,1.607,1.127);
        for(int i=0;i<5;i++){
            double z=-1.053-i*.055;
            side(s,.908,z-.014,1.057,z+.014,1.057,z+.014,1.156,z-.014,1.156,SEAM);
            side(s,.91,z-.014,1.061,z-.008,1.061,z-.008,1.154,z-.014,1.154,0x474f5c);
        }
        b(.843*s,1.575,2.129,.105,.719,.166,PAINT);
        b(.847*s,1.591,.108,.086,.713,.081,PAINT);
        b(.85*s,1.587,1.06,.08,.696,.118,PAINT);
        b(.867*s,1.264,1.601,.044,.064,1.068,SEAM);
        b(.857*s,1.901,.703,.039,.06,2.872,SEAM);
        b(.849*s,1.575,1.591,.097,.638,.035,0x151b21);
        b(.861*s,1.264,1.591,.038,.009,.824,STEEL);
        m.push();m.move(.823*s,1.58,-.804);m.rx(16);
        b(0,0,0,.117,.713,.115,PAINT);
        b(.043*s,0,-.045,.038,.692,.028,0x4d5966);
        b(.016*s,0,.066,.042,.7,.027,SEAM);m.pop();
        side(s,.862,1.091,1.283,2.088,1.283,2.088,1.884,1.091,1.884,0xb023394c);
        shine(s,1.2);
        leaf(s,false);
        leaf(s,true);
    }
    private void belt(int s,double z,double width){
        b(.906*s,1.014,z,.026,.057,width,SEAM);
        b(.923*s,1.021,z,.016,.017,width,STEEL);
        side(s,.93,z-width*.5,1.028,z+width*.5,1.028,z+width*.5,1.035,z-width*.5,1.035,BRIGHT);
        b(.906*s,1.223,z,.014,.023,width,EDGE);
    }
    private void shine(int s,double z){
        side(s,.866,z,1.85,z+.111,1.85,z+.296,1.31,z+.19,1.31,0x268ab1c1);
        side(s,.866,z+.161,1.85,z+.193,1.85,z+.38,1.31,z+.345,1.31,0x268ab1c1);
    }
    private void leaf(int s,boolean rear){
        int i=(rear?2:0)+(s<0?0:1);
        double z=rear?.095:-.873,mid=z+.477;
        m.push();m.move(.896*s,0,z);m.ry(s*(rear?62:68)*doors[i]);m.move(-.896*s,0,-z);
        // Rolled metal and recessed warm leather card. The rear cut-out follows the wheel arch.
        double low=rear?.79:.951,at=z+.5*low;
        b(.85*s,1.087,mid,.109,.323,.945,PAINT);
        b(.836*s,.713,at,.123,.427,low,PAINT);
        b(.827*s,.873,mid,.122,.115,.944,PAINT);
        side(s,.898,z+.017,.542,z+low-.01,.542,z+low-.01,.695,z+.017,.648,0x283441);
        side(s,.9,z+.02,.638,z+low-.015,.685,z+low-.015,.7,z+.02,.654,0x435361);
        side(s,.906,z+.022,1.121,z+.022,1.195,z+.931,1.21,z+.931,1.162,0x283440);
        b(.907*s,.73,at,.023,.023,low-.027,0x36434d);
        b(.914*s,.743,at,.015,.006,low-.049,0x556474);
        b(.896*s,.531,at,.027,.02,low-.021,0x344055);
        if(close||doors[i]>.01)card(s,z,at,mid,low,i);
        belt(s,mid,.941);
        b(.912*s,.877,z,.026,.72,.013,SEAM);
        if(detail)hardware(s,z,i);
        else b(.942*s,1.10,z+.81,.04,.05,.19,EDGE);
        b(.863*s,1.26,mid,.051,.056,.941,SEAM);
        b(.871*s,1.285,mid,.025,.011,.926,STEEL);
        b(.865*s,1.567,z+.932,.052,.662,.043,PAINT);
        if(rear){
            b(.871*s,1.57,.138,.048,.654,.044,PAINT);
            b(.865*s,1.873,.581,.05,.045,.926,PAINT);
            b(.853*s,1.58,.806,.048,.599,.031,0x151b21);
            side(s,.862,.153,1.283,1.024,1.283,1.024,1.858,.153,1.858,0x64374c60);
            shine(s,.212);
        }else{
            m.push();m.move(.865*s,1.575,-.721);m.rx(16);
            b(0,0,0,.054,.623,.044,PAINT);m.pop();
            b(.865*s,1.873,-.294,.05,.045,.735,PAINT);
            side(s,.86,-.809,1.282,.069,1.282,.069,1.855,-.636,1.855,0x60415b71);
            side(s,.862,-.637,1.85,-.409,1.85,-.205,1.283,-.305,1.283,0x2a9fbac9);
            side(s,.862,-.319,1.85,-.27,1.85,-.086,1.283,-.135,1.283,0x1db1c3d6);
            mirror(s);
        }
        m.pop();
    }
    private void card(int s,double z,double at,double mid,double low,int i){
        b(.774*s,.841,at,.054,.324,low-.046,0x24242c);
        b(.782*s,1.089,mid,.052,.271,.903,0x332e2c);
        b(.755*s,1.083,mid,.023,.148,.825,0x614235);
        b(.745*s,1.148,mid,.014,.012,.82,0xb07d4f);
        b(.719*s,1.004,mid,.106,.064,.519,0x413731);
        b(.709*s,1.041,mid,.074,.014,.312,0x29272b);
        b(.682*s,1.042,mid-.131,.024,.016,.052,STEEL);
        b(.734*s,1.104,z+.218,.025,.046,.179,SHADOW);
        b(.714*s,1.106,z+.216,.026,.022,.111,CHROME);
        b(.724*s,.789,at,.064,.112,low-.117,0x373234);
        b(.721*s,.846,at,.034,.009,low-.156,0x191b22);
        for(int j=0;j<4;j++)b(.689*s,.763+j*.018,z+.19,.006,.009,.111,0x191b22);
        if(doors[i]>.04){
            // White footwell light on the card, red marker on its trailing edge.
            m.glow(true);
            b(.771*s,.62,z+low-.115,.018,.036,.105,0xffd69a);
            b(.845*s,.88,z+.951,.055,.078,.013,0xff3924);
            m.glow(false);
        }
    }
    private void hardware(int s,double z,int i){
        for(int j=0;j<2;j++){
            double y=.614+j*.506;
            b(.922*s,y,z,.034,.064,.086,SHADOW);
            b(.934*s,y,z,.028,.078,.025,EDGE);
            b(.944*s,y+.019,z,.014,.006,.02,STEEL);
        }
        double catchZ=z+.81;
        b(.916*s,1.098,catchZ,.032,.066,.192,SHADOW);
        // Amber latch and a small lit lock for an occupied seat. A denied latch
        // blinks red. On the road the mechanical pin stays down.
        boolean taken=locked==8+i,red=locked==i&&((int)time/4&1)==0;
        m.glow(hover==i||red||taken);
        b(.95*s,1.101,catchZ,.031,.034,.16,red?0xe53928:taken?0xe98617:hover==i?0xbe864b:0x303947);
        side(s,.968,catchZ-.077,1.114,catchZ+.077,1.114,catchZ+.077,1.12,catchZ-.077,1.12,red?0xff8167:taken?0xffd24b:hover==i?0xffe0a4:STEEL);
        if(taken){
            // Recessed plate just below the pull, big enough to read from the running board.
            b(.934*s,.998,catchZ,.032,.123,.119,0x141d27);
            for(int d:SIDES){
                b(.969*s,1.1,catchZ+d*.036,.008,.021,.015,0xffefb4);
                b(.952*s,1.017,catchZ+d*.024,.012,.043,.012,0xffd66e);
            }
            b(.952*s,1.038,catchZ,.012,.012,.052,0xffe399);
            b(.955*s,.981,catchZ,.015,.05,.083,0xffb52c);
            b(.965*s,.986,catchZ,.008,.014,.017,0x55391c);
            b(.965*s,.973,catchZ,.008,.016,.009,0x55391c);
        }
        m.glow(false);
        if(Math.abs(speed)>.015)b(.931*s,1.278,catchZ,.041,.018,.036,STEEL);
        for(int d:SIDES)b(.931*s,1.098,catchZ+d*.071,.058,.039,.024,PAINT);
        b(.942*s,1.098,catchZ+.108,.019,.027,.02,CHROME);
    }
    private void mirror(int s){
        // Mirrors have their own triangular gussets, cantilever arms and reflected inner face.
        b(.887*s,1.373,-.735,.078,.174,.144,SEAM);
        b(.964*s,1.378,-.716,.19,.045,.061,0x1f242d);
        m.push();m.move(1.047*s,1.457,-.722);m.ry(-s*14);
        b(0,0,0,.164,.155,.091,SHADOW);
        b(0,.081,0,.146,.015,.08,EDGE);
        b(0,-.011,.046,.138,.119,.012,0x7f9aa9);
        b(0,.026,.053,.131,.035,.005,0xb5c4c9);
        b(0,.021,-.042,.149,.063,.029,PAINT);
        m.pop();
    }

    private void salon(){
        // Roof and rain channels.
        b(0,1.945,.703,1.766,.077,3.008,PAINT);
        b(0,1.992,.708,1.703,.036,2.94,EDGE);
        b(0,2.01,.708,1.609,.018,2.832,PAINT);
        b(0,1.9,.738,1.605,.045,2.911,0x393336);
        for(int s:SIDES){
            b(.888*s,1.933,.706,.045,.036,2.99,SHADOW);
            b(.899*s,1.957,.706,.032,.012,2.97,STEEL);
            b(.714*s,2.014,.71,.023,.017,2.767,0x35414b);
            if(!close){
                b(.401*s,.802,-.249,.527,.158,.494,LEATHER);
                m.push();m.move(.401*s,1.131,-.044);m.rx(9.5);
                b(0,0,0,.517,.595,.149,LEATHER);
                b(0,.439,.011,.351,.2,.153,LEATHER);
                for(int j:SIDES)b(.123*j,.323,0,.029,.135,.029,STEEL);
                m.pop();continue;
            }
            b(.748*s,.649,.097,.097,.018,1.745,0x262730);
            b(.4*s,.686,-.638,.531,.017,.399,0x252327);
            for(int j=0;j<5;j++)b(.4*s,.696,-.753+.043*j,.477,.004,.014,0x313139);
            for(int j=0;j<2;j++)b((.209+j*.365)*s,.704,-.241,.057,.05,.465,0x141820);
            b(.716*s,.869,.124,.06,.372,.059,0x20232b);
            b(.78*s,1.41,.108,.032,.776,.048,0x161921);
            b(.776*s,1.674,.106,.056,.055,.059,STEEL);
            b(.153*s,.902,-.065,.044,.097,.056,SEAM);
            b(.153*s,.953,-.065,.037,.011,.045,0xbd4438);
            // Leather front seats.
            m.push();m.move(.401*s,.802,-.249);
            b(0,0,0,.527,.158,.494,LEATHER);
            b(.264*s,-.039,-.027,.023,.078,.344,0x302c30);
            b(.281*s,-.037,-.104,.022,.021,.111,0x63676b);
            b(.281*s,-.029,.041,.016,.034,.035,0x8c8a83);
            b(0,.072,-.015,.399,.052,.455,0x59483c);
            for(int j=0;j<4;j++)b(0,.097,-.165+j*.098,.377,.009,.009,0x826957);
            m.move(0,.329,.205);m.rx(9.5);
            for(int j=0;j<4;j++)b(0,-.139+j*.082,-.087,.353,.011,.011,0x957664);
            b(0,0,0,.517,.595,.149,LEATHER);
            b(0,.017,-.071,.379,.533,.026,0x56473d);
            // When the seated player looks back, the eye rotates in place.
            // Let them see over their own shoulder while all other seats stay intact.
            boolean local=m.atSeat(s<0?0:1);
            for(int j=-1;j<=1;j+=2){
                b(.223*j,.029,-.071,.067,.5,.097,0x403331);
                if(!local)b(.123*j,.323,0,.029,.135,.029,STEEL);
            }
            if(!local){
                b(0,.439,.011,.351,.2,.153,LEATHER);
                b(0,.458,-.06,.317,.153,.031,0x544238);
                // Rear leather panel, folded piping and two ferrules on the posts.
                b(0,.444,.087,.313,.163,.012,0x513f36);
                b(0,.444,.093,.293,.142,.008,0x483931);
                b(0,.526,.023,.321,.031,.136,0x55453c);
                b(0,.366,.093,.292,.005,.005,0x856958);
                for(int j:SIDES){
                    b(.157*j,.443,.087,.008,.157,.007,0x705347);
                    b(.123*j,.302,0,.048,.022,.047,0x282524);
                    b(.123*j,.315,0,.038,.007,.038,0xa6937c);
                }
                if(m.atSeat(2)||m.atSeat(3)){
                    for(int j=-7;j<=7;j++)rect(j*.018,.504,.0977,.010,.0032,0xa3876b);
                    for(int j:SIDES)rect(j*.135,.442,.0977,.002,.121,0x745a48);
                }
            }
            m.pop();
        }
        // Rear bench, backrest, three head restraints and cargo divider.
        b(0,.823,.709,1.396,.189,.481,LEATHER);
        b(0,1.076,.956,1.453,.582,.153,LEATHER);
        b(0,1.02,1.038,1.433,.548,.046,0x323642);
        b(0,1.171,1.063,1.423,.176,.035,0x28272a);
        rect(.224,1.018,1.082,.014,.532,0x181b24);
        rect(0,.801,1.063,1.415,.016,0x20232b);
        for(int s:SIDES){
            double x=s*.511;
            rect(x,.84,1.064,.093,.074,0x20232b);
            rect(x,.845,1.066,.062,.009,STEEL);
            for(int j=0;j<4;j++)rect(x-.045+j*.029,1.183,1.082,.011,.115,0x343238);
        }
        for(int i=-1;i<=1;i++){
            if(i!=0&&m.atSeat(i<0?2:3))continue;
            b(.467*i,1.398,.971,.037,.111,.038,STEEL);
            b(.467*i,1.497,.968,.33,.162,.135,LEATHER);
            b(.467*i,1.499,1.038,.298,.14,.018,0x28272b);
        }
        if(detail){
            for(int i=-7;i<=7;i++)rect(.096*i,1.573,1.107,.007,.503,0x22252c);
            for(int i=0;i<=6;i++)rect(0,1.348+.08*i,1.11,1.442,.008,0x2f343b);
        }
        b(0,1.325,1.105,1.476,.043,.039,STEEL);
        // Kick panels, walnut dash and thick steering wheel. Dials face the driver's eyes.
        b(0,1.121,-.965,1.586,.246,.361,VINYL);
        b(0,1.235,-.955,1.536,.075,.335,0x353942);
        if(close)dashboard();
        else{
            b(-.424,1.273,-.817,.44,.177,.142,0x20232b);
            m.push();m.move(-.424,1.15,-.63);m.rx(-27);
            ring(.152,.021,.184,.023,0x423e3d);
            b(0,0,0,.326,.047,.039,0x343b44);
            m.pop();
        }
        b(0,1.815,-.652,.029,.15,.053,SHADOW);
        b(0,1.76,-.643,.276,.082,.043,VINYL);
        rect(0,1.759,-.62,.251,.068,0x667783);
        rect(0,1.778,-.619,.243,.017,0x9caeb3);
        b(0,1.864,.012,.387,.041,.177,0x252327);
        m.glow(dome);
        for(int s:SIDES)b(.081*s,1.838,.012,.144,.012,.113,dome?0xffdda7:0x716864);
        if(dome&&close){
            m.quad(-.676,.924,-.496,.676,.924,-.496,.676,.924,.199,-.676,.924,.199,0x13ffba6f);
            rect(0,1.131,-.747,1.319,.193,0x11ffc879);
        }
        m.glow(false);
    }
    private void dashboard(){
        b(0,1.117,-.774,1.447,.101,.04,0x6a4830);
        b(0,1.18,-.778,1.497,.023,.024,0x24252a);
        b(0,1.057,-.771,1.43,.006,.02,CHROME);
        b(.419,.963,-.806,.456,.167,.067,0x393435);
        b(.413,.997,-.763,.116,.027,.02,STEEL);
        // Rolled leather lip and a pair of press studs below the latch.
        b(.419,.901,-.709,.296,.016,.114,0x231b1c);
        b(.419,.922,-.659,.298,.05,.014,0x59322b);
        for(int s:SIDES){
            b(.419+s*.144,.922,-.714,.01,.05,.103,0x532c24);
            b(.419+s*.124,.927,-.65,.011,.011,.006,0xcb9764);
        }
        for(int i=0;i<9;i++)b(.315+i*.026,.937,-.65,.011,.002,.004,0xc19371);
        b(.387,1.154,-.735,.377,.032,.04,0x22242a);
        for(int i=0;i<2;i++)b(.233+i*.308,1.154,-.754,.035,.038,.061,CHROME);
        for(int s:SIDES){
            double x=.671*s;
            b(x,1.217,-.771,.126,.094,.038,SEAM);
            for(int j=0;j<4;j++)rect(x,1.187+j*.02,-.749,.117,.009,0x5c6366);
            b(x,.837,-.714,.122,.309,.047,0x342f2c);
        }
        m.push();m.move(-.424,1.273,-.743);m.rx(-18);
        b(0,0,-.074,.44,.177,.142,0x20232b);
        b(0,.096,-.033,.434,.022,.086,0x24262c);
        rect(0,0,0,.423,.157,0x161b22);
        // The bulbs light the scales, never drive the needles. The left dial
        // reads engine load and the right reads absolute ground speed in reverse too.
        dial(-.107,m.engine()?-.245-2.5*speed-.008*Math.sin(time*1.1):0);
        dial(.108,-1.7*speed);
        m.glow(lamps);rect(.001,.036,.004,.02,.007,lamps?0x8dd0f6:0x233141);
        m.glow(hazard);rect(.001,.021,.004,.02,.006,hazard?0xffc246:0x392c21);
        m.glow(brake);rect(.001,-.034,.004,.027,.016,brake?0xff4332:0x452726);
        m.glow(reverse);rect(.001,.002,.004,.018,.006,reverse?0xf9f3db:0x343536);
        m.glow(false);m.pop();
        m.push();m.move(-.677,1.105,-.735);
        disc(.054,.002,SEAM);disc(.039,.008,STEEL);disc(.032,.01,0x272b30);
        m.glow(lamps);rect(.008,.015,.013,.008,.019,lamps?0x80e0ff:0x9ca5ae);
        m.glow(false);m.pop();
        b(-.529,1.174,-.746,.165,.015,.016,0x141923);
        b(-.61,1.174,-.745,.056,.031,.034,0x30383d);
        for(int i=0;i<2;i++){
            m.push();m.move(-.462+i*.159,.757,-.688);m.rx(-23);
            b(0,.063,-.021,.028,.171,.025,STEEL);
            b(0,0,0,i==0?.104:.061,.098,.021,SEAM);
            for(int j=-1;j<=1;j++)rect(0,.026*j,.013,i==0?.092:.046,.009,0x373c42);
            m.pop();
        }
        m.push();m.move(-.424,1.15,-.63);m.rx(-27);m.rz(steer*1.92);
        b(0,0,-.073,.086,.084,.176,0x242729);
        ring(.152,.021,.184,.023,0x423e3d);
        ring(.184,.023,.184,-.011,0x262427);
        ring(.184,-.011,.152,-.011,0x171719);
        ring(.152,-.011,.152,.021,0x302a2b);
        b(0,0,0,.326,.047,.039,0x343b44);
        for(int j=0;j<9;j++){
            m.push();m.rz(22.5*(j-4));
            rect(0,.161,.025,.014,.0025,0x987964);m.pop();
        }
        b(0,-.083,0,.045,.152,.031,0x41424b);
        for(int s:SIDES){
            b(.118*s,.001,.02,.053,.041,.013,0x181b1e);
            rect(.118*s,.004,.027,.025,.005,CHROME);
        }
        m.move(0,0,.012-.01*horn);
        m.cyl(0,0,0,.075,.052,12,0x1b1e22);
        ring(.041,.032,.044,.031,STEEL);
        star(.041,.033,.006);m.pop();
        stereo();
        b(0,.803,-.156,.248,.239,.722,0x323339);
        b(0,.794,-.612,.259,.246,.31,0x292b31);
        b(0,.921,-.514,.229,.011,.123,0x37302d);
        b(0,.916,-.312,.164,.022,.185,0x80563c);
        b(0,.923,-.311,.092,.02,.182,0x1b2025);
        b(0,.99,-.311,.045,.15,.043,SHADOW);
        b(0,1.072,-.311,.073,.043,.074,STEEL);
        b(0,.963,.027,.217,.089,.362,0x504139);
        b(0,.998,.026,.186,.035,.326,0x615044);
    }
    private void dial(double x,double reading){
        m.push();m.move(x,0,.003);
        disc(.078,0,0x7d817f);
        disc(.071,.002,0x11151c);
        m.glow(lamps||dome);
        for(int i=0;i<15;i++){
            m.push();m.rz(126-18*i);
            rect(0,.058,.004,.0035,i%2==0?.014:.007,i>11?0xd77547:0xe7dcbf);m.pop();
        }
        m.push();m.rz(126+reading*108);
        rect(0,.023,.005,.004,.061,0xff4633);m.pop();
        disc(.009,.007,0x7f8484);
        rect(.004,-.034,.004,.028,.009,0xbe9063);
        m.glow(false);m.pop();
    }
    private void stereo(){
        m.push();m.move(0,1.087,-.677);m.rx(-14);
        b(0,0,-.049,.324,.359,.123,SHADOW);
        b(0,.04,.011,.293,.165,.021,0x44464a);
        rect(0,.041,.023,.273,.136,0x101715);
        int color=radio==0?0x755c42:radio==1?0xffaf47:0x76e7db;
        m.glow(radio!=0);
        digit(-.081,radio==0?0:9,color);
        digit(-.039,radio==1?6:radio==2?8:0,color);
        rect(-.014,.024,.024,.005,.006,color);
        digit(.011,radio==1?5:radio==2?2:0,color);
        for(int k=0;k<8;k++){
            double h=radio==0?.005:.018+.029*(1+Math.sin(k*1.35+.47*time));
            rect(.046+.01*k,.019+h*.5,.024,.006,h,color);
        }
        rect(0,-.007,.024,.238,.003,color);
        for(int i=-3;i<=3;i++)rect(.034*i,.093,.024,.023,.006,color);
        m.glow(false);
        for(int i=-2;i<=2;i++)b(.043*i,-.063,.02,.03,.021,.015,i==0?0xb14831:STEEL);
        for(int s:SIDES){
            m.push();m.move(.127*s,-.067,.023);
            m.cyl(0,0,0,.026,.037,10,CHROME);
            disc(.021,.021,0x26262b);
            rect(0,.012,.022,.003,.008,color);
            m.pop();
        }
        b(0,-.13,.018,.267,.026,.014,0x0d1115);
        rect(0,-.13,.026,.196,.007,0x8e8f91);
        m.pop();
    }
    private static final int[] SEGMENTS={63,6,91,79,102,109,125,7,127,111};
    private void digit(double x,int value,int color){
        int bits=SEGMENTS[value];
        for(int i=0;i<7;i++)if((bits&(1<<i))!=0){
            if(i%3==0)rect(x,i==0?.077:i==3?.021:.049,.026,.022,.004,color);
            else rect(x+(i>3?-.012:.012),i==1||i==5?.063:.035,.026,.004,.023,color);
        }
    }

    private void front(){
        // Tall square bonnet with a slight crown between raised wings.
        b(0,1.012,-1.558,1.584,.446,1.329,PAINT);
        b(0,.762,-2.131,1.677,.392,.161,SEAM);
        b(0,1.237,-1.566,1.073,.104,1.223,0x293340);
        b(0,1.271,-1.527,.986,.056,1.163,0x303d49);
        b(0,1.254,-2.173,1.025,.043,.037,EDGE);
        b(0,1.212,-2.207,1.775,.039,.037,0x3f4b5c);
        b(0,.998,-2.219,.944,.346,.081,SEAM);
        b(0,.809,-2.232,.936,.034,.054,0x222b37);
        // Keep a gap between the centre grille slats and the three-pointed star.
        for(int i=-3;i<=3;i++){
            b(0,.996+.044*i,-2.267,.973,.024,.027,0x333e47);
            double y=1.008+.044*i;
            m.quad(.487,y,-2.281,-.487,y,-2.281,-.487,y+.005,-2.281,.487,y+.005,-2.281,STEEL);
        }
        m.push();m.move(0,.989,-2.291);m.ry(180);
        disc(.109,.01,SEAM);
        ring(.086,.021,.104,.022,BRIGHT);
        ring(.104,.022,.107,.002,STEEL);
        star(.092,.026,.008);m.pop();

        b(0,.606,-2.186,1.844,.209,.191,SHADOW);
        b(0,.691,-2.241,1.829,.054,.091,0x202935);
        b(0,.577,-2.266,.83,.112,.05,SEAM);
        for(int i=-1;i<=1;i++)b(0,.568+i*.033,-2.298,.802,.011,.021,EDGE);
        b(0,.488,-2.261,1.899,.051,.056,CHROME);
        b(0,.508,-2.288,1.885,.008,.009,0xe5e4d7);
        b(0,1.18,-2.292,1.779,.033,.044,BRIGHT);
        b(0,.839,-2.294,1.779,.028,.048,CHROME);
        b(0,.741,-2.278,.696,.119,.086,SHADOW);
        for(int s:SIDES){
            b(s*.535,1.264,-1.556,.02,.063,1.202,SEAM);
            b(s*.753,1.237,-1.554,.269,.046,1.255,0x303c49);
            b(s*.877,1.25,-1.558,.03,.021,1.261,0x687685);
            b(s*.758,1.268,-2.045,.16,.037,.19,SEAM);
            b(s*.758,1.29,-2.045,.149,.015,.17,CHROME);
            m.glow(hazard);
            b(s*.758,1.313,-2.045,.141,.034,.161,hazard?0xffbe29:0xba652a);
            b(s*.758,1.313,-2.127,.106,.022,.012,hazard?0xffefa0:0xf6daba);
            if(hazard)b(s*.758,1.331,-2.045,.116,.005,.137,0xffdb63);
            m.glow(false);
            b(s*.51,.845,-2.301,.059,.695,.063,SHADOW);
            b(s*.526,.846,-2.332,.023,.67,.011,EDGE);
            b(s*.904,1.01,-2.284,.029,.293,.042,CHROME);
            for(int j:SIDES){
                m.push();m.move(.89*s,1.009+j*.159,-2.288);m.rz(45*s*j);
                b(0,0,0,.03,.046,.048,CHROME);m.pop();
                b(.844*s,1.009+j*.166,-2.249,.063,.029,.069,STEEL);
            }
            b(s*.686,.983,-2.191,.377,.36,.065,0x161b22);

            // Protectors sit proud of recessed lenses. The warm fog lamps and blue-white
            // main beams have different reflector sizes and apparent colour temperatures.
            m.push();m.move(s*.686,.977,-2.213);m.ry(180);
            disc(.151,.019,0x171b22);
            ring(.108,.054,.128,.043,BRIGHT);
            ring(.128,.043,.142,.019,0x626e74);
            if(lamps)m.glow(true);
            disc(.11,.054,lamps?0xffe6ae:0x9caab5);
            disc(.087,.057,lamps?0xfffced:0x778387);
            rect(0,.018,.062,.141,.026,lamps?0xfffff8:BRIGHT);
            if(lamps&&detail){
                ring(.108,.066,.136,.049,0x68fff1c7);
                ring(.136,.049,.166,.035,0x22ffcf89);
                disc(.127,.091,0x69fff8de);
                disc(.179,.093,0x19ffda8b);
                disc(.232,.095,0x0effcf70);
            }
            m.glow(false);m.pop();
            for(int j=0;j<4;j++)b(s*.71,.895+j*.062,-2.285,.386,.011,.015,0x75808a);
            b(s*.675,.604,-2.289,.208,.119,.047,SEAM);
            b(s*.675,.605,-2.309,.178,.097,.022,STEEL);
            if(lamps)m.glow(true);
            b(s*.675,.604,-2.323,.144,.069,.014,lamps?0xffde90:0x8e9397);
            b(s*.675,.613,-2.331,.114,.036,.006,lamps?0xffffeb:BRIGHT);
            m.glow(false);
        }
        plate(.739,-2.323,180);
    }
    private void plate(double y,double z,int angle){
        m.push();m.move(0,y,z);m.ry(angle);
        b(0,0,0,.598,.132,.022,SEAM);
        rect(0,0,.013,.574,.113,0xe3e1d9);
        if(!detail){m.pop();return;}
        // O111OO 77. Geometry works at both ends without mirrored digits.
        for(int i=0;i<6;i++) {
            double x=-.239+i*.067;
            if(i==0||i>3){
                rect(x-.018,0,.017,.011,.068,0x232938);
                rect(x+.018,0,.017,.011,.068,0x232938);
                rect(x,.033,.017,.038,.011,0x232938);
                rect(x,-.033,.017,.038,.011,0x232938);
            } else {
                rect(x,0,.017,.013,.082,0x232938);
                rect(x-.012,.028,.017,.013,.014,0x232938);
                rect(x,-.037,.017,.042,.009,0x232938);
            }
        }
        rect(.149,0,.017,.006,.112,0x232938);
        for(int i=0;i<2;i++){
            double x=.188+.052*i;
            rect(x,.036,.017,.035,.01,0x232938);
            m.push();m.move(x,.011,.018);m.rz(-21);
            rect(0,0,0,.011,.059,0x232938);m.pop();
        }
        rect(.228,-.028,.017,.054,.007,0x285590);
        rect(.228,-.036,.017,.054,.008,0xb73f42);
        m.pop();
    }

    private void glass(){
        m.push();m.move(0,1.58,-.804);m.rx(16);
        b(0,.316,-.019,1.582,.052,.059,SHADOW);
        b(0,-.303,-.023,1.531,.067,.067,SHADOW);
        b(0,.344,-.039,1.584,.017,.024,EDGE);
        m.quad(.79,-.289,-.015,-.79,-.289,-.015,-.79,.306,-.015,.79,.306,-.015,0x2949657a);
        m.quad(-.36,-.271,-.018,-.565,-.271,-.018,-.759,.263,-.018,-.51,.263,-.018,0x218eacc3);
        m.quad(.622,-.271,-.018,.572,-.271,-.018,.422,.263,-.018,.483,.263,-.018,0x2483abb5);
        double sweep=m.wipe(time);
        for(int s:SIDES){
            // Both linkages are fixed to the scuttle. The tips sweep the glass
            // without reaching the roof trim or crossing the opposite A-pillar.
            m.push();m.move(s*.364-.321,-.312,-.045);
            b(0,0,0,.048,.041,.045,SHADOW);
            m.rz(sweep);
            m.push();m.rz(16.2);
            b(.175,0,0,.354,.019,.016,SEAM);
            if(close)b(.175,.008,-.009,.279,.004,.004,EDGE);
            m.pop();
            m.move(.336,.098,.014);m.rz(8);
            b(0,0,-.005,.047,.029,.03,SHADOW);
            b(0,0,0,.466,.018,.019,SEAM);
            if(detail)b(0,.007,-.009,.449,.004,.004,STEEL);
            m.pop();
        }
        m.pop();
    }

    private void cargo(){
        // Bumper, step and tail light guards remain fixed to the chassis.
        b(0,.485,2.24,1.861,.162,.204,SHADOW);
        b(0,.453,2.349,1.761,.024,.021,EDGE);
        b(0,.568,2.203,1.839,.036,.159,STEEL);
        b(0,.58,2.277,1.273,.074,.169,RUBBER);
        for(int j=0;j<3;j++)b(0,.617,2.261+.031*j,1.235,.009,.012,0x353942);
        plate(.501,2.35,0);
        b(0,.649,1.787,1.747,.107,.899,SHADOW);
        b(0,.695,1.66,1.609,.074,1.201,0x32353b);
        b(0,.71,2.248,1.643,.031,.086,CHROME);
        b(0,.735,2.241,1.595,.012,.022,SEAM);
        for(int j=-4;j<=4;j++){
            double x=.111*j;
            m.quad(x-.012,.733,1.105,x-.012,.733,1.939,x+.012,.733,1.939,x+.012,.733,1.105,0x252731);
        }
        for(int s:SIDES){
            b(.79*s,.648,2.212,.27,.12,.112,SEAM);
            if(lamps||brake)m.glow(true);
            b(.797*s,.642,2.273,.179,.077,.022,brake?0xff2a16:lamps?0xae251e:0x632026);
            if(brake)b(.797*s,.643,2.287,.155,.037,.008,0xff7965);
            m.glow(false);
            m.glow(hazard);
            b(.739*s,.681,2.275,.076,.031,.024,hazard?0xffed72:0xbd6223);
            m.glow(reverse);
            b(.849*s,.68,2.275,.061,.029,.024,reverse?0xffffeb:0x96a2a3);
            m.glow(false);
            b(.552*s,.483,2.345,.127,.039,.013,0xa72723);
            for(int i=0;i<3;i++)b(.814*s,.593+i*.053,2.305,.24,.012,.02,CHROME);
            b(.918*s,.645,2.27,.023,.121,.081,STEEL);
            b(.851*s,1.319,2.173,.102,1.204,.125,PAINT);
            b(.807*s,1.327,2.224,.017,1.184,.038,SEAM);
            b(.878*s,1.324,2.234,.022,1.156,.009,EDGE);
            b(.781*s,1.013,1.404,.141,.434,.696,0x39383a);
            b(.711*s,.824,1.459,.215,.252,.71,VINYL);
            b(.534*s,.735,1.328,.078,.016,.372,0x151821);
            b(.534*s,.749,1.453,.046,.023,.058,STEEL);
            b(.747*s,1.389,1.558,.076,.078,.592,0x2d2f36);
            b(.76*s,1.413,1.818,.096,.054,.034,STEEL);
            b(.744*s,1.26,1.813,.034,.291,.031,0x483a30);
            b(.732*s,1.218,1.84,.041,.067,.017,CHROME);
            b(.763*s,1.19,2.105,.056,.134,.042,0x393d43);
        }
        for(int i=0;i<2;i++)b(-.86,.879+i*.747,2.244,.065,.09,.056,EDGE);
        b(0,1.864,1.879,.594,.034,.151,SEAM);
        boolean on=door>.09;
        m.glow(on);
        b(0,1.838,1.879,.487,.024,.106,on?0xffdc9a:0x696768);
        m.glow(false);
        // Only the reflected light changes with the door. The stands never float or slide.
        if(on){
            m.glow(true);
            for(int i=0;i<3;i++){
                double w=.33+i*.135,h=1.83-.001*i,y=.735+i*.001;
                int alpha=(int)(door*(32-8*i));
                m.quad(-w,h,1.72,w,h,1.72,w,h,2.114,-w,h,2.114,alpha<<24|0xffcd80);
                m.quad(-w,y,1.28,-w,y,2.223,w,y,2.223,w,y,1.28,(1+alpha/2)<<24|0xffad59);
                rect(0,1.052,1.085+i*.001,2*w,.423,Math.max(1,alpha/3)<<24|0xffb66b);
            }
            m.glow(false);
        }
        if(door>.001||close){
            for(int i=0;i<3;i++)tray(i);
            rack();
        }
    }

    private void rack(){
        // Fold-out aluminium rack, lashing straps fixed to the cargo divider.
        b(0,1.321,1.95,1.53,.042,.46,0x2a2a2c);
        b(0,1.348,1.95,1.49,.013,.444,0x574837);
        b(0,1.317,2.179,1.528,.04,.019,0x596371);
        b(0,1.335,2.19,1.532,.009,.01,0x8e9ba1);
        for(int s:SIDES){
            b(s*.738,1.539,1.878,.032,.428,.079,0x352a26);
            b(s*.738,1.432,1.93,.031,.067,.028,0xb58a4c);
            rect(s*.738,1.432,1.95,.016,.034,0x63422c);
            b(s*.259,1.36,1.947,.019,.082,.441,0x3e4148);
            for(double x:new double[]{.277,.724})rect(s*x,1.317,2.192,.02,.016,0xbac7c7);
        }
        if((stock&8)!=0){
            // A leather pouch behind the ammunition.
            b(-.542,1.492,1.932,.375,.264,.14,0x542f24);
            rect(-.542,1.49,2.004,.34,.202,0x72472e);
            rect(-.542,1.578,2.006,.30,.015,0x995937);
            for(int j=0;j<2;j++)rect(-.657+.224*j,1.476,2.008,.022,.211,0xb88046);
            b(-.53,1.364,2.165,.418,.04,.023,0x58543b);
            for(int j=0;j<4;j++)rect(-.706+j*.041,1.366,2.179,.027,.02,0xc98d40);
        }
        if((stock&16)!=0){
            b(0,1.494,1.82,.38,.28,.05,0x806344);
            rect(0,1.494,1.848,.36,.25,0xc79964);
            rect(0,1.598,1.851,.35,.017,0x2d6356);
            b(0,1.36,2.165,.45,.026,.014,0x2f665d);
            for(int s:SIDES){
                rect(0,1.325+s*.008,2.192,.098,.006,0xd4e7ca);
                rect(s*.051,1.325+s*.011,2.192,.008,.012,0xd4e7ca);
            }
        }
        if((stock&32)!=0){
            // A request clipped to a pad rather than laid out for sale.
            b(.543,1.51,2.004,.321,.302,.038,0x523025);
            rect(.543,1.505,2.025,.294,.282,0xf5dfaa);
            rect(.543,1.642,2.027,.109,.036,STEEL);
            rect(.543,1.384,2.027,.242,.009,0x9c5e40);
            rect(.612,1.403,2.027,.109,.008,0x9c5e40);
        }
        if(door>.1){
            m.glow(true);
            b(0,1.291,2.112,1.245,.009,.022,0xd4a263);
            m.glow(false);
        }
    }

    private void tray(int i){
        // The three top planes end at exactly .91. The item renderer owns their contents.
        boolean full=(stock&(1<<i))!=0;
        int rim=i==0?0x8e552b:i==1?0x4e6272:0xb79553;
        int face=i==0?0xa57443:i==1?0x2e414a:0x5c2f31;
        int felt=i==0?0x503722:i==1?0x1e2d38:0x321f2a;
        double w=i==1?.51:.445;
        m.push();m.move(.56*(i-1),.732,2.04);m.scale(1,1,.715);
        b(0,.011,-.008,w+.009,.019,.41,0x1d1b20);
        b(0,.073,-.015,w,.145,.364,face);
        b(0,.157,-.006,w-.035,.039,.324,full?felt:0x211e21);
        if(i==0){
            for(int n=0;n<3;n++) {
                b(0,.024+n*.05,.17,w-.02,.041,.014,n==1?rim:0xc38d51);
                rect(n==0?-.049:.063,.018+n*.05,.178,.105,.006,0x8e552b);
            }
            for(int s:SIDES)b(s*.158,.074,.185,.045,.147,.021,0x976138);
            for(int s:SIDES)for(int j=0;j<2;j++)rect(s*.158,.025+j*.09,.197,.012,.012,0x47474a);
        } else {
            b(0,.079,.17,w,.017,.024,rim);
            b(0,.063,.193,.153,.031,.024,SEAM);
            b(0,.057,.206,.116,.017,.013,STEEL);
            for(int s:SIDES){
                b(.33*s*w,.1,.187,.041,.064,.023,i==2?0xcdaf69:CHROME);
                rect(.33*s*w,.088,.2,.018,.012,0x353639);
                rect(.33*s*w,.126,.2,.046,.006,i==2?0xffdc97:BRIGHT);
            }
        }
        for(int s:SIDES){
            b(0,.161,s*.177,w,.034,.027,rim);
            b(s*(w-.027)/2,.161,0,.027,.034,.345,rim);
            b(s*(w-.024)/2,.08,.173,.027,.16,.025,i==0?0x80502a:STEEL);
        }
        if(i==2){
            m.push();m.move(0,.181,-.171);m.rx(-104*(1-lid));
            b(0,0,.172,.439,.026,.356,rim);
            b(0,.015,.17,.400,.012,.315,face);
            b(0,-.013,.17,.397,.012,.311,felt);
            for(int s:SIDES)b(s*.147,.021,.17,.022,.012,.341,0xc49953);
            m.pop();
            b(0,.177,0,.293,.002,.22,full?0x844330:0x643a42);
            for(int s:SIDES){
                b(.18*s,.072,.191,.013,.124,.014,rim);
                rect(0,.058+s*.033,.185,w-.044,.008,rim);
                rect(s*.187,.026,.201,.054,.037,0xaf8b52);
            }
            if(!full)m.quad(-.098,.1785,0,0,.1785,.079,.098,.1785,0,0,.1785,-.079,0x371c25);
        }
        if(door>.1){
            double half=.5*w-.011,h=.179;
            int bright=(int)((full?22:14)*door);
            m.glow(true);
            m.quad(-half,h,-.176,-half,h,.18,half,h,.18,half,h,-.176,bright<<24|0xffba70);
            rect(0,.086,.211,w-.04,.153,Math.max(1,bright/2)<<24|0xff9b58);
        }
        m.glow(full&&door>.14);
        b(0,.129,.19,.076,.016,.018,full?0xffce73:0x483a33);
        m.glow(false);
        m.pop();
    }

    private void gate(){
        // Physical pivot is also used server-side for the hand track and sound source.
        m.push();m.move(-.86,0,2.27);m.ry(-100*door);m.move(.86,0,-2.27);
        b(0,.991,2.253,1.594,.501,.074,PAINT);
        b(0,1.224,2.247,1.603,.028,.093,EDGE);
        b(0,1.254,2.248,1.605,.039,.075,SEAM);
        b(0,1.887,2.238,1.601,.062,.086,PAINT);
        b(0,1.854,2.246,1.513,.025,.066,SEAM);
        m.glow(brake);b(0,1.868,2.285,.414,.027,.014,brake?0xff3926:0x492125);m.glow(false);
        for(int s:SIDES){
            b(s*.752,1.57,2.241,.097,.634,.081,PAINT);
            b(s*.701,1.573,2.242,.028,.608,.073,SEAM);
            b(s*.519,1.024,2.292,.545,.063,.023,SEAM);
            b(s*.522,1.035,2.304,.544,.015,.013,STEEL);
        }
        m.quad(-.694,1.263,2.249,.694,1.263,2.249,.694,1.851,2.249,-.694,1.851,2.249,0xaf263746);
        m.quad(-.655,1.822,2.25,-.499,1.286,2.25,-.365,1.286,2.25,-.516,1.822,2.25,0x358fa7b4);
        for(int i=0;i<5;i++)rect(0,1.333+i*.101,2.251,1.367,.004,0x49392f);
        m.push();m.move(.285,1.883,2.289);m.rz(110.8);
        b(0,.222,0,.019,.46,.022,SHADOW);m.pop();
        m.push();m.move(-.142,1.721,2.283);m.rz(7);
        b(0,0,0,.56,.026,.027,SEAM);
        rect(0,.007,.015,.534,.004,0x566270);m.pop();
        // Inboard panel and grab strap, mounted on the reverse of the hatch.
        b(0,.988,2.217,1.54,.456,.022,0x2c3037);
        b(0,.981,2.201,1.414,.313,.011,0x5b3931);
        b(0,1.127,2.195,1.414,.017,.015,0x856052);
        b(.469,1.047,2.166,.222,.032,.023,SHADOW);
        for(int s:SIDES)b(.469+s*.102,1.049,2.187,.031,.041,.041,SHADOW);
        b(.655,.954,2.187,.047,.048,.024,STEEL);
        m.push();m.move(0,.983,2.194);m.ry(180);
        rect(0,-.116,0,1.359,.007,0x916957);
        rect(0,-.128,0,1.359,.005,0x33262b);
        for(int s:SIDES)rect(s*.676,0,.001,.005,.238,0x996c58);
        rect(.087,.029,.001,.528,.133,0x49302a);
        rect(.087,.089,.002,.532,.016,0x32242a);
        rect(.087,.07,.002,.527,.012,0x865446);
        rect(.087,-.02,.002,.487,.004,0x76504a);
        m.pop();
        for(int i=0;i<2;i++){
            b(-.813,.879+i*.747,2.251,.116,.082,.062,EDGE);
            b(-.86,.879+i*.747,2.27,.055,.098,.043,SHADOW);
        }
        b(.715,1.038,2.307,.147,.076,.043,SEAM);
        m.glow(hover==4||locked==4);
        b(.72,1.04,2.34,.138,.034,.031,locked==4?0xe53928:hover==4?0xbe864b:EDGE);
        b(.72,1.056,2.354,.124,.006,.008,locked==4?0xff8167:hover==4?0xffe0a4:CHROME);
        m.glow(false);
        rect(.603,1.041,2.321,.027,.027,STEEL);
        rect(.603,1.041,2.322,.006,.017,SHADOW);
        // Separate shell, chrome surround and rear centre cap, all rigidly attached.
        m.push();m.move(-.078,1.177,2.302);
        b(0,0,.028,.217,.217,.129,SEAM);
        m.push();m.ry(180);disc(.399,-.087,RUBBER);m.pop();
        ring(.399,.136,.399,.087,CHROME);
        ring(.399,.303,.399,.136,0x222a37);
        ring(.397,.333,.399,.303,BRIGHT);
        ring(.365,.36,.397,.333,STEEL);
        ring(.342,.365,.365,.36,0x303a49);
        disc(.344,.364,PAINT);
        b(0,.002,.363,.649,.066,.007,0x343d4a);
        b(0,.034,.368,.621,.006,.008,0x556374);
        disc(.08,.386,SEAM);
        ring(.061,.392,.078,.39,STEEL);
        star(.062,.393,.008);
        m.pop();m.pop();
    }
}
