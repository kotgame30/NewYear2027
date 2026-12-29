package frostdeath;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;
import static frostdeath.Blocking.hold;

/** Bench in the same authored coordinate system as the working blocks.
 * The armature, workpiece, clock and chips are visuals. Only a server receipt
 * can start the next operation, also when a player walks away or relogs. */
final class Machining {
    private static final int CARBON=0x253339,BLACKENED=0x192023,RED=0xae3e24,OFF=0x4b3932,
        IRON=0x838981,BRASS=0xd59132,TIN=0xc4c7b9,SEA=0x24645c,YELLOW=0xfccb5e,WHITE=0xeee3bc;
    private static Wire.Cycle order;
    private static Object world;
    private static long last;
    static void receive(Wire.Cycle state){
        order=state.tool()<0||state.tool()>2?null:state;
        world=Minecraft.getInstance().level;
        last=state.at();
    }
    static void tick(Minecraft mc){
        if(order!=null&&(mc.level==null||world!=mc.level||mc.player==null||!mc.player.isAlive()||
            mc.level.getGameTime()-last>85||!(mc.level.getEntity(order.root()) instanceof BayProp))){
            order=null;world=null;
        }else if(mc.level==null)world=null;
    }
    private static void piece(Forge b,int tag){
        b.mat(STEEL);
        switch(tag){
            case 0->{
                b.disk(0xd38c34,0,.045,0,.073,.092,10);
                b.disk(0xf6be58,0,.104,0,.099,.034,10);
                b.disk(0xa0662e,0,.123,0,.068,.011,10);
                b.disk(0x392c1f,0,.130,0,.048,.009,10);
                b.disk(0xdba247,0,.013,0,.084,.023,10);
            }
            case 1->{
                b.disk(IRON,0,.056,0,.117,.107,12);
                b.disk(0x33474d,0,.103,0,.104,.026,12);
                b.disk(TIN,0,.078,0,.079,.084,12);
                b.disk(BLACKENED,0,.12,0,.056,.005,12);
                for(int i=0;i<8;i++){
                    b.save().y(45*i);
                    b.disk(0xe4cf89,.093,.119,0,.013,.024,6);
                    b.back();
                }
            }
            case 2->{
                b.disk(0x895025,0,.041,0,.106,.08,12);
                b.disk(0xe18442,0,.084,0,.098,.017,12);
                b.disk(0x9a4421,0,.089,0,.073,.012,12);
                b.disk(0xe8a361,0,.106,0,.048,.035,8);
                b.disk(CARBON,0,.127,0,.027,.014,8);
                for(int i=0;i<10;i++){
                    b.save().y(36*i);
                    b.box(0xd4793a,0,.048,.111,.038,.084,.039);
                    b.back();
                }
            }
        }
    }
    private static final Metal[] STOCK={cast(b->piece(b,0)),cast(b->piece(b,1)),cast(b->piece(b,2))};
    private static final Metal PLANT=cast(b->{
        // A red shop press, handle below the tooling, hydraulic ram and travel stops.
        b.save().at(-4,0,0).mat(PAINT);
        for(int s:new int[]{-1,1}){
            b.box(BLACKENED,.39*s,.043,0,.174,.086,.74);
            b.bevel(RED,.38*s,.571,-.139,.122,1.12,.311,.027);
            b.box(0x77261d,.38*s,.562,.026,.057,.921,.03);
            b.mat(STEEL);b.disk(TIN,.297*s,.802,-.028,.023,.54,8);
            for(int i=0;i<4;i++)b.circle(IRON,.38*s,.529+i*.167,.055,.024,.044,6);
            b.mat(PAINT);
        }
        b.bevel(RED,0,1.147,-.093,.924,.157,.503,.046);
        b.box(0x70231c,0,1.064,.113,.632,.058,.045);
        b.box(0xdfae40,-.144,1.163,.165,.391,.059,.022);
        b.mat(STEEL);
        b.circle(BLACKENED,.212,1.157,.19,.107,.079,12);
        b.circle(IRON,.212,1.157,.234,.099,.02,12);
        b.circle(WHITE,.212,1.157,.247,.087,.015,12);
        b.box(RED,.27,1.191,.256,.023,.029,.009);
        b.box(IRON,0,.526,-.091,.845,.089,.51);
        b.box(BLACKENED,0,.579,-.075,.545,.044,.34);
        b.disk(0xb9a893,0,.61,-.064,.154,.034,12);
        b.disk(BLACKENED,0,.987,-.064,.169,.179,12);
        b.disk(0xd78535,0,.974,-.064,.178,.028,12);
        b.disk(TIN,0,.897,-.064,.123,.039,10);
        b.back();
        // Pattern tray separate from the pressed part. Its three thirds match hit() on the server.
        b.save().at(-3,1.009,0).mat(STEEL);
        b.box(CARBON,0,.021,.054,.998,.045,.821);
        b.box(0x4b3324,0,.049,.043,.958,.035,.747);
        for(int i=-1;i<=2;i++)b.box(IRON,-.157+i*.318,.071,.052,.022,.132,.793);
        for(int s:new int[]{-1,1})b.box(IRON,0,.139,.043+s*.392,.997,.14,.026);
        b.box(SEA,0,.198,-.368,.988,.351,.089);
        b.mat(LAMP);b.plate(128,238,93,18,0,.26,-.318,.944,.175);
        b.mat(PAINT);
        for(int i=0;i<3;i++){
            b.save().at((i-1)*.321,.069,.061).x(-29);piece(b,i);b.back();
            b.mat(LEATHER);b.box(0x79502c,(i-1)*.321,-.162,.527,.292,.292,.048);
            b.save().at((i-1)*.321,-.168,.557).x(90).scale(.78,.78,.78);piece(b,i);b.back();
        }
        b.back();
        // Jaw, guides and projecting guard over the first two vanilla machines.
        for(int j=0;j<2;j++){
            b.save().at(j-6,0,0).mat(PAINT);
            for(int s:new int[]{-1,1}){
                b.box(j==0?SEA:0x96432f,.423*s,.63,-.31,.067,.971,.154);
                b.box(CARBON,.423*s,1.053,-.14,.073,.112,.44);
            }
            b.box(j==0?SEA:RED,0,1.117,-.177,.938,.132,.321);
            b.mat(STEEL);
            for(int s:new int[]{-1,1})b.box(TIN,.172*s,1.049,-.05,.03,.107,.156);
            b.box(IRON,0,.12,.485,.907,.136,.092);
            b.box(BLACKENED,0,.156,.54,.678,.075,.045);
            b.back();
        }
    });
    private static final Metal PISTON=cast(b->{
        b.mat(STEEL);
        b.disk(TIN,0,.134,0,.084,.207,8);
        b.disk(CARBON,0,.036,0,.137,.067,10);
        b.disk(0x965630,0,.006,0,.133,.018,10);
    });
    private static final Metal CRANK=cast(b->{
        b.mat(STEEL);b.bar(TIN,0,0,0,.156,.06,.018,.041,.039);
        b.circle(IRON,0,0,0,.056,.052,8);
        b.circle(BLACKENED,0,0,.037,.025,.039,6);
        b.mat(PAINT);b.box(0xc7822d,.234,.065,.028,.176,.103,.08);
        b.box(YELLOW,.225,.075,.061,.159,.059,.044);
        b.box(CARBON,.325,.065,.028,.026,.097,.083);
    });
    private static final Metal FRAME=cast(b->{
        b.mat(STEEL);
        b.box(0x59261f,0,.269,0,.76,.39,.584);
        b.box(RED,0,.273,.295,.644,.287,.097);
        b.box(0x8c3324,0,.284,.347,.521,.18,.041);
        b.box(BLACKENED,-.083,.255,.376,.159,.148,.037);
    });
    private static final Metal NEEDLE=cast(b->{b.box(0x302721,0,.028,0,.011,.078,.01);});
    private static final Metal CLAMP=cast(b->{
        b.mat(STEEL);b.box(IRON,.017,.024,0,.056,.067,.195);
        b.box(BRASS,.064,.021,0,.051,.041,.09);
        b.disk(BLACKENED,.02,.065,0,.027,.026,6);
    });
    private static final Metal[] SIGNAL=new Metal[3];
    static {
        int[] color={OFF,YELLOW,0x86e5b9};
        for(int i=0;i<3;i++){
            int n=i;
            SIGNAL[i]=cast(b->{
                b.mat(n==0?STEEL:LAMP);b.box(color[n],0,0,0,.057,.046,.023);
            });
        }
    }
    private static final Metal POINTER=cast(b->{
        b.mat(PAINT);b.box(0x793720,0,0,0,.623,.137,.042);
        b.mat(LAMP);b.box(0xffc777,0,0,.029,.553,.063,.029);
        b.save().at(0,-.116,0).z(45);
        b.box(0xffc777,0,0,.01,.101,.101,.03);b.back();
    });
    private static final Metal CHIP=cast(b->{b.mat(LAMP);b.box(0xffb547,0,0,0,.014,.032,.012);});
    static void draw(Paint p,BayProp base,double t,double dist){
        p.lamp(-5,1.12,-.1,10);
        p.add(PLANT);
        var step=order!=null&&order.root()==base.getId()?order:null;
        int tool=step==null?-1:step.tool(),jig=step==null?0:Math.clamp(step.jig(),0,2);
        double elapsed=step==null?0:Math.max(0,t-step.at()+step.duration()-step.left());
        boolean running=step!=null&&step.duration()>0&&elapsed<step.duration();
        double progress=running?elapsed/step.duration():0;
        double phase=elapsed%64;
        double stroke=running&&tool==2?hold(5,31,37,59,phase):0;
        if(base.level().getBlockState(net.minecraft.core.BlockPos.containing(base.local(new Vec3(-4,.39,0)))).is(FrostDeath.PRESS.get())){
            p.push().at(-4,0,0).add(FRAME).pop();
            p.push().at(-4.083,.255,.411).z(24-63*stroke).add(CRANK).pop();
        }
        double depth=stroke*(jig==1?.121:.103);
        p.push().at(-4,.874-depth,-.064).add(PISTON).pop();
        p.push().at(-3.788,1.157,.265).z(57-118*stroke).add(NEEDLE).pop();
        if(dist>18)return;
        for(int i=0;i<3;i++){
            boolean active=i==tool;
            double x=i-6;
            if(active){
                p.push().at(x,1.798+.032*sin(t*.126),-.207).add(POINTER).pop();
                if(i==2)p.push().at(-3+(jig-1)*.321,1.236,.362).scale(.34,.45,1).add(POINTER).pop();
            }
            if(dist<15){
                for(int s=0;s<9;s++){
                    int light=active?(running?(s<progress*9?2:0):(s==Math.floorMod((int)(t/4),9)?1:0)):
                        step!=null&&i<tool?2:0;
                    p.push().at(x+(s-4)*.074,1.245,-.272).add(SIGNAL[light]).pop();
                }
            }
        }
        // One moving physical blank. The three pattern samples never enter inventory.
        if(tool<0)return;
        double spin=running?elapsed:0;
        if(tool==2){
            double theta=jig==2?floor(elapsed/64)*36+jig*4:14;
            p.push().at(-4,.629,-.064).y(theta).scale(1,1.-.094*stroke,1).add(STOCK[jig]).pop();
            for(int s:new int[]{-1,1}){
                double pressure=jig==1?.064*stroke:.013*stroke;
                p.push().at(-4+s*(.164-pressure),.641,-.064).y(s<0?180:0).add(CLAMP).pop();
            }
        }else{
            // The polishing pass rolls the hot rim across the face of the stone.
            double x=tool==1?-5+sin(spin*.093)*.123:-5.747;
            double y=tool==1?.814:.627+.022*cos(spin*.13);
            double z=tool==1?.448:.318;
            p.push().at(x,y,z).x(tool==1?66:0).y(spin*(tool==1?18:8)).add(STOCK[jig]).pop();
            if(running)for(int i=0;i<6;i++){
                double q=((i*3+elapsed)%18)/18.;
                p.push().at(x+.11+q*(i%2==0?.23:-.35),y+.023+q*.17-q*q*.49,z+.304*q)
                    .z(q*114).scale(1-q,1-q,1-q).add(CHIP).pop();
            }
        }
    }
}
