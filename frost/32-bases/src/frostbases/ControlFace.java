package frostbases;

import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.*;

/** Front-view model space, in sixteenths. Both halves of a machine use its root.
 * The hit on a vanilla selection cube is projected onto the actual depth of the
 * control. This matters when standing close, below a mounted set or off to one side. */
public final class ControlFace {
    private ControlFace() {}
    public static final double ENGINE_X=16, ENGINE_Y=1.87;
    public static final double LAB_X=25, LAB_Y=8;
    /** Unmodified use while holding the machine, a pick, etc. must still hit
     * the starter. Dedicated raid tools and crouch-placement keep their own paths. */
    public static boolean acceptsHand(PowerType type,ItemStack held) {
        return held.isEmpty() || type.engine() && !(held.getItem() instanceof FieldTools);
    }
    // A held battery, ration or paper is not a request for the service
    // panel. Preserve tool, naming and building actions on the same face.
    public static boolean canGrip(ItemStack held){
        if(held.isEmpty())return true;
        var item=held.getItem();
        return !(item instanceof net.minecraft.world.item.BlockItem || item instanceof FieldTools ||
            item instanceof Finder || held.is(net.minecraft.world.item.Items.NAME_TAG) ||
            Part.wrench(held) || Part.TESTER.is(held) || Part.CUTTERS.is(held) ||
            Part.REPAIR_KIT.is(held) || SabotageMenu.tool(held));
    }
    public static boolean canFlush(int mode,ItemStack held){
        // Other trip modes retain deliberate empty-hand use.
        return held.isEmpty() || mode==Escape.WASH && canGrip(held);
    }
    public static float angle(EquipmentSeries series,float on) {
        return series==PHINEAS ? (1-on)*58f : (on*2-1)*49f;
    }
    public static PowerNode root(Level w,BlockPos pos) {
        if (!w.hasChunkAt(pos)) return null;
        var state=w.getBlockState(pos);
        if (state.getBlock() instanceof PowerFoot) return PowerFoot.resolve(w,state,pos);
        if (state.getBlock() instanceof GateLeaf) return GateBlock.root(w,pos);
        return state.getBlock() instanceof PowerBlock && w.getBlockEntity(pos) instanceof PowerNode n ? n:null;
    }

    /** x and y match the author's front-view drawing, z grows away from the player. */
    public record Point(double x,double y) {
        boolean disc(double cx,double cy,double radius) {
            return (x-cx)*(x-cx)+(y-cy)*(y-cy)<=radius*radius;
        }
    }
    public static Point project(BlockPos pos,Direction face,Vec3 eye,Vec3 hit,double depth) {
        Vec3 centre=Vec3.atCenterOf(pos), front=Vec3.atLowerCornerOf(face.getNormal());
        Vec3 delta=hit.subtract(centre),toward=hit.subtract(eye);
        double slope=-toward.dot(front);
        if (slope>1e-5) {
            double past=((depth-8)/16+delta.dot(front))/slope;
            delta=delta.add(toward.scale(past));
        }
        if (face.getAxis().isVertical()) return new Point(8-16*delta.x,8+16*delta.z*face.getStepY());
        return new Point(8-16*delta.dot(Vec3.atLowerCornerOf(face.getClockWise().getNormal())),8+16*delta.y);
    }

    /** Area is the visible part to pick out on the client. The selector and master switch
     * have separate ids even where both sit on the bottom edge of one instrument. */
    public record Target(int button,double x,double y,double z,double width,double height,float rotation) {
        private boolean contains(Point p) {
            double a=Math.toRadians(rotation), c=Math.cos(a),s=Math.sin(a);
            double u=(p.x-x)*c-(p.y-y)*s, v=(p.x-x)*s+(p.y-y)*c;
            return Math.abs(u)<=width*.5+.32 && Math.abs(v)<=height*.5+.32;
        }
    }
    private static Target pad(int button,double x,double y,double z,double w,double h) {
        return new Target(button,x,y,z,w,h,0);
    }
    private static boolean on(Target t,PowerNode n,Vec3 eye,BlockHitResult hit) {
        return t.contains(project(n.getBlockPos(),n.front(),eye,hit.getLocation(),t.z));
    }
    public static Target lever(EquipmentSeries series,float on) {
        boolean lab=series==PHINEAS;
        float angle=angle(series,on);
        double a=Math.toRadians(angle),length=lab?4.04:2.86;
        return new Target(0,(lab?LAB_X:ENGINE_X)+Math.sin(a)*length,
            (lab?LAB_Y:ENGINE_Y)+Math.cos(a)*length,lab?.79:.19,lab?4.58:3.64,lab?2.16:1.88,angle);
    }
    private static Target engine(PowerNode n,boolean armed,Vec3 eye,BlockHitResult hit) {
        var series=n.series();
        var grip=lever(series,armed?1:0);
        if (on(grip,n,eye,hit)) return grip;
        boolean lab=series==PHINEAS;
        var p=project(n.getBlockPos(),n.front(),eye,hit.getLocation(),lab?1.39:.45);
        double x=lab?LAB_X:ENGINE_X,y=lab?LAB_Y:ENGINE_Y;
        double a=Math.toRadians(grip.rotation),c=Math.cos(a),s=Math.sin(a);
        double u=(p.x-x)*c-(p.y-y)*s,v=(p.x-x)*s+(p.y-y)*c;
        if (p.disc(x,y,lab?1.54:1.17) || Math.abs(u)<(lab?1.13:.89) &&
                v>=0 && v<=(lab?4.04:2.86)) return grip;
        return null;
    }
    private static Target breaker(PowerNode n,Vec3 eye,BlockHitResult hit) {
        for (int i=0;i<3;i++) {
            boolean armed=(n.contacts() & (1<<i))!=0;
            Target pad=switch (n.series()) {
                case STANDARD -> pad(i+1,4.35+i*3.65,armed?5.84:4.65,.43,2.77,3.52);
                case DESPICABLE -> pad(i+1,3.41+i*4.59,armed?13.26:11.05,1.43,3.58,4.76);
                case PHINEAS -> pad(i+1,i==0?2.38:i==1?8:13.62,i==1?13.54:7.51,1.17,3.62,3.74);
            };
            if (on(pad,n,eye,hit)) return pad;
        }
        return null;
    }
    // The small butterfly above the glass is independent of the discharge wheel.
    // Keep the entire swept area clickable even during the short quarter turn.
    public static final int FILL=6,SPRAY=7;
    private static final Target VALVE=pad(SPRAY,10.95,8.2,2.77,5.04,5.04);
    public static final int TAP_OPEN=1<<19, PARTIAL=1<<20, COOLING=1<<21;
    public static final double TAP_X=4.84, TAP_Y=12.78;
    private static final Target TAP=pad(FILL,TAP_X,TAP_Y,1.63,4.76,4.76);
    public static final double WHEEL_X=9.95, WHEEL_Y=7.65;
    public static final int RETURN=10;
    public static final double REAR_X=8,REAR_Y=11.38;
    private static final Target BYPASS=pad(RETURN,REAR_X,REAR_Y,.07,6.91,6.91);
    private static final Target WHEEL=pad(FILL,WHEEL_X,WHEEL_Y,1.14,6.8,6.8);
    // The pilot is a physically separate pushbutton. Coordinates also drive
    // the generator for all three finishes in tools/engineering_shop.py.
    private static final Target[] READY=new Target[PowerType.values().length];
    private static final Target[] RECESSED=new Target[PowerType.values().length];
    private static void bind(PowerType type,double x,double y,double z,double w,double h){
        double width=Math.max(3.41,w+1.16),height=Math.max(2.83,h+.96);
        // Preserve the centre of the housing above a lintel when seen from below.
        if(type==TRIP)height=h+.12;
        READY[type.ordinal()]=pad(9,x+w*.5,y+h*.5,z-.53,width,height);
        RECESSED[type.ordinal()]=pad(9,x+w*.5,y+h*.5,z-.53-type.insetShift(),width,height);
    }
    static {
        bind(TRIP,7.28,5.4,11.43,1.38,1.38);
        bind(BEAM,6.79,4.51,10.03,2.29,0.89);
        bind(WATCH,6.6,3.43,9.33,2.8,1.48);
        bind(GEOPHONE,6.46,3.23,10.66,3.11,1.32);
        bind(BELL,4.04,2.54,10.6,1.7,1.7);
        bind(HORN,6.33,1.82,9.84,3.39,1.94);
        bind(PATROL,11.14,2.03,1.06,2.15,2.15);
        bind(PERISCOPE,7.04,2.19,4.76,1.87,1.74);
        bind(DISPATCH,8.13,2.34,9.23,3.8,1.25);
        bind(SEQUENCER,6.11,2.34,3.47,3.78,1.31);
        bind(SENTRY,6.33,1.62,5.32,3.34,1.47);
        bind(LENS,7.04,2.19,4.76,1.87,1.74);
    }
    public static float handleOffset(boolean down){return down?-2.21f:2.21f;}
    public static boolean pilot(PowerType type){return READY[type.ordinal()]!=null;}
    private static Target button(PowerNode n){
        return (n.lined()?RECESSED:READY)[n.type().ordinal()];
    }
    public static Target pick(PowerNode n,Vec3 eye,BlockHitResult hit) {
        if(n.type()==SLUICE && hit.getDirection()==n.front().getOpposite()){
            var pt=project(n.getBlockPos(),hit.getDirection(),eye,hit.getLocation(),BYPASS.z);
            return pt.disc(REAR_X,REAR_Y,3.83)?BYPASS:null;
        }
        if (hit.getDirection()!=n.front()) return null;
        var type=n.type();
        boolean armed=n.getLevel().isClientSide?n.armed():n.enabled();
        if (pilot(type)){
            var switchCap=button(n);
            return on(switchCap,n,eye,hit)?switchCap:null;
        }
        if (type==ESCAPE){
            // The grab bar follows the two mechanical stops, shared with the renderer.
            var bar=pad(11,8,8+handleOffset((n.dial()&4)!=0),1.36,12.25,3.8);
            return on(bar,n,eye,hit)?bar:null;
        }
        if (type==FABRICATOR){
            var tray=pad(8,8,3.54,.23,8.64,3.31);
            return on(tray,n,eye,hit)?tray:null;
        }
        if (type==SLUICE) return on(WHEEL,n,eye,hit)?WHEEL:null;
        if (type==DIFFUSER) return on(TAP,n,eye,hit)?TAP:on(VALVE,n,eye,hit)?VALVE:null;
        if (type.engine()) return engine(n,armed,eye,hit);
        if (type==DISTRIBUTOR) return breaker(n,eye,hit);
        if (type==INLET) {
            var knob=pad(5,5.36,3.54,.59,4.36,4.6);
            if (on(knob,n,eye,hit)) return knob;
            var knife=pad(0,10.26,armed?4.23:2.61,.39,3.94,2.13);
            if (on(knife,n,eye,hit)) return knife;
        }
        if (type==METER) {
            double x=switch(n.series()){case STANDARD->6.01;case DESPICABLE->7;case PHINEAS->8.29;};
            var relay=pad(5,x+.87,2.09,9.96-(n.lined()?type.insetShift():0),4.12,2.9);
            if (on(relay,n,eye,hit)) return relay;
        }
        if (type.storage() || type==WIND || type==SOLAR) {
            var rocker=pad(0,type==BANK?16:8,1.32,.19,4.96,2.54);
            if (on(rocker,n,eye,hit)) return rocker;
            if (n.series()==STANDARD && (type==BATTERY || type==BANK)) {
                var old=type==BATTERY?pad(0,11.94,armed?27:26.34,.33,1.85,1.66)
                    :pad(0,6.02,armed?4.18:3.24,.15,3.66,1.93);
                if (on(old,n,eye,hit)) return old;
            }
        }
        return null;
    }
}
