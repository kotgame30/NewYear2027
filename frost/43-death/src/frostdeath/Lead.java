package frostdeath;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static frostdeath.Blocking.*;
import static frostdeath.LeadParts.*;
import static java.lang.Math.*;
import static frostdeath.ShopView.Paint;

/** A single articulated actor. Speech, gaze and gestures can overlap walking.
 * Only metre-space targets are interpolated. The elbow is solved after the blend. */
final class Lead {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final Vec3 TOWEL=new Vec3(.06,1.08,-.13);
    private enum Grip { FREE, WRENCH, RAG, SEAL, POINT, BOTTLE, KEY, STOP, HANDLE, CAP, RING }
    private final Vec3[] palm={Vec3.ZERO,Vec3.ZERO};
    private final Grip[] grip={Grip.FREE,Grip.FREE};
    private final double[] roll=new double[2],pitch=new double[2];
    private double gaze,vertical,lean,prior,bodyY,breath,step,tilt,eyeX,eyeY;
    private int current;
    private boolean fresh;
    private Pose motion;
    private Scene scene;
    double drawer,switchTurn,hood,door,rightDoor,rev,throttle,spin,chair,jar,drink,seal,lip,lookAt;
    double age;
    private double breakTime,gripHeight,deskReach;
    private boolean parked,opened,capHeld;
    boolean bottleOnDesk(){return parked&&grip[1]!=Grip.BOTTLE;}
    boolean bottleInCase(){return !parked&&grip[1]!=Grip.BOTTLE;}
    boolean capOnDesk(){return (parked||opened)&&!capHeld;}
    boolean keysOnDesk(){return grip[1]!=Grip.RING;}
    boolean emptySeal(){return grip[0]!=Grip.SEAL;}
    private final Print[] shoes=new Print[2];
    private final Print[] interrupted=new Print[2];
    private long walkStart=Long.MIN_VALUE;
    private double blendStart;
    private Scene walkTask;
    private void plant(Path path,double time){
        boolean changed=path.time()!=walkStart||scene!=walkTask;
        if(changed||fresh){
            // A new customer can interrupt a walk. Start the new stride at the
            // last rendered shoe positions for a few frames, without delaying UI.
            boolean recover=!fresh&&motion.age()<0&&shoes[0]!=null&&shoes[0].pos().distanceToSqr(feet)<.63;
            interrupted[0]=recover?shoes[0]:null;interrupted[1]=recover?shoes[1]:null;
            walkStart=path.time();walkTask=scene;blendStart=time;
        }
        for(int i=0;i<2;i++){
            int side=2*i-1;
            Print print;
            if(motion.age()<0)print=path.shoe(motion.stride(),side);
            else if(CabVisit.door(scene)){
                var landing=CabVisit.shoe(scene,CabVisit.phase(scene,age),side);
                double lift=landing.pos().y/.104;
                print=new Print(landing.pos(),landing.yaw(),lift,-11*lift);
            }else{
                // The shoulders and hips lean into the order. The boots stay
                // where they landed when he reaches for the seal, chair or keys.
                var stand=motion.feet().add(rot(new Vec3(.147*side,0,.049*side),motion.yaw()));
                print=new Print(stand,motion.yaw()+8*side,0,0);
            }
            if(interrupted[i]!=null){
                var old=interrupted[i];double f=ease(0,4.7,time-blendStart);
                if(f>=1)interrupted[i]=null;
                else{
                    double y=old.pos().distanceTo(print.pos())*.12*sin(PI*f);
                    print=new Print(old.pos().lerp(print.pos(),f).add(0,y,0),turn(old.yaw(),print.yaw(),f),
                        Mth.lerp(f,old.lift(),print.lift()),Mth.lerp(f,old.tilt(),print.tilt()));
                }
            }
            shoes[i]=print;
        }
    }
    private double hipDrop(){
        if(age>=0)return 0;
        double drop=0;
        for(int i=0;i<2;i++){
            var foot=actor(shoes[i].pos());
            double side=foot.x-.117*(2*i-1);
            double possible=foot.y+.134+sqrt(max(.438,.803*.803-side*side-foot.z*foot.z));
            drop=max(drop,.927-possible);
        }
        return min(.121,drop);
    }
    private Vec3 feet;
    private double angle,ratchetYaw,ratchetPitch,releaseSwivel;
    private Vec3 operate(double work,double age,PitStop repair){
        double swivel=repair.swivel(age);
        if(repair==PitStop.STOW)swivel+=releaseSwivel*(1-ease(0,6,age));
        else releaseSwivel=swivel+24;
        double r=toRadians(swivel);
        // Pose from the nut outwards, not a random sine on the wrist.
        Vec3 end=actor(car(-.587-.245*cos(r),.952,1.59+.245*sin(r)));
        ratchetYaw=work*(CAR_YAW-angle+swivel);
        ratchetPitch=-92*(1-work);
        return new Vec3(-.338,.86,.036).lerp(end,work).add(-.052*sin(PI*work),.345*sin(PI*work),0);
    }

    private static double approach(double old,double target,double dt){
        if(dt>=10)return target;
        return Mth.lerp(1-exp(-Math.max(0,dt)*.45),old,target);
    }
    private Vec3 actor(Vec3 v){return rot(v.subtract(feet),-angle);}
    private Vec3 torso(double x,double y,double z){
        return new Vec3(x,y,z).xRot((float)-toRadians(lean)).add(0,bodyY+breath,0);
    }
    void tick(BayProp e,Path path,Pose at,double time){
        var target=e.level().getEntity(e.watcher());
        advance(path,at,time,e.getId(),e.glassResting(),
            target==null?null:e.relative(target.getEyePosition()),Booth.jaw(e,time),Booth.pause(e,time),
            DirectionView.applies(e),DirectionView.applies(e)?DirectionView.look(e):0);
    }
    // At a change of task we have the exact last frame the player saw. Do
    // not blend two world-space paths through the coachwork. Find that same
    // phase on the exit curve, then absorb packet delay over the next steps.
    private double brace;
    private Link link;
    private final class Link {
        final double when=prior;
        final double shift,settle;
        final boolean release;
        final Vec3 base=feet;
        final double yaw=angle,hip=bodyY,breathing=breath,bend=lean,head=gaze,nod=vertical,tip=tilt,
            pole=brace,tray=deskReach,bonnet=hood,left=door,right=rightDoor,shelf=drawer,stool=chair,
            swivel=ratchetYaw,socket=ratchetPitch,ignition=switchTurn,book=seal;
        final Vec3[] from=palm.clone();
        final double[] spin=roll.clone(),incline=pitch.clone();
        final Print[] soles=shoes.clone();
        Link(Scene next,double elapsed){
            double match=elapsed;
            if(CabVisit.escape(next)&&CabVisit.door(scene))
                match=next.duration-CabVisit.phase(scene,age)/CabVisit.RELEASE_SPEED;
            else if(next==Scene.RETURN_GLASS||next==Scene.SHELVE)
                match=abs(breakTime-BenchBreak.OPEN)/BenchBreak.SPEED;
            else if(next==Scene.TUCK)match=next.duration-age;
            else if(next==Scene.PUSH_IN)match=max(0,age-81)/1.3;
            else if(next==Scene.LOWER_SLOW||next==Scene.LOWER_FAST)
                match=next.duration-age;
            else if(next==Scene.PACK_SLOW||next==Scene.PACK_FAST)
                match=next.duration-(scene.duration-age)/1.5;
            release=CabVisit.escape(next)||BenchBreak.finishing(next)||PitStop.finishing(next)
                ||next==Scene.TUCK||next==Scene.PUSH_IN;
            shift=release?Math.clamp(elapsed-max(0,match),-1.,6.):0.;
            // Even if only a few server ticks remain, never compress a late
            // packet's correction into a single wrist or door movement.
            settle=release?13+1.6*abs(shift):5;
        }
        Pose sample(Path path,Pose at,double time){
            if(!release)return at;
            double dt=time-when,brake=.85*(1-exp(-dt/1.1));
            return path.sample(time-(shift+brake)*(1-ease(2,settle,dt)));
        }
        // Residual sub-tick differences and a change of expression are small.
        // Solve elbows *after* this blend; do not interpolate joint matrices.
        void bridge(double time){
            double dt=time-when;
            if(dt>=settle)link=null;
            if(dt>=4)return;
            double f=release?1-pow(1-dt/4,4):ease(0,4,dt);
            feet=base.lerp(feet,f);
            angle=turn(yaw,angle,f);
            bodyY=Mth.lerp(f,hip,bodyY);breath=Mth.lerp(f,breathing,breath);
            lean=Mth.lerp(f,bend,lean);brace=Mth.lerp(f,pole,brace);deskReach=Mth.lerp(f,tray,deskReach);
            gaze=turn(head,gaze,f);vertical=turn(nod,vertical,f);tilt=turn(tip,tilt,f);
            hood=Mth.lerp(f,bonnet,hood);
            door=Mth.lerp(f,left,door);rightDoor=Mth.lerp(f,right,rightDoor);
            drawer=Mth.lerp(f,shelf,drawer);chair=Mth.lerp(f,stool,chair);
            switchTurn=Mth.lerp(f,ignition,switchTurn);seal=Mth.lerp(f,book,seal);
            ratchetYaw=turn(swivel,ratchetYaw,f);ratchetPitch=turn(socket,ratchetPitch,f);
            for(int i=0;i<2;i++){
                palm[i]=from[i].lerp(palm[i],f);
                roll[i]=turn(spin[i],roll[i],f);pitch[i]=turn(incline[i],pitch[i],f);
                if(interrupted[i]==null&&soles[i]!=null){
                    var a=soles[i];var b=shoes[i];
                    shoes[i]=new Print(a.pos().lerp(b.pos(),f),turn(a.yaw(),b.yaw(),f),
                        Mth.lerp(f,a.lift(),b.lift()),Mth.lerp(f,a.tilt(),b.tilt()));
                }
            }
        }
    }
    void advance(Path path,Pose at,double time,int id,boolean atRest,Vec3 target,
                 double talking,boolean pause,boolean directed,double facing){
        fresh=current!=id||time<prior||time-prior>10;
        if(fresh||motion==null)link=null;
        else if(path.time()!=walkStart||path.task()!=walkTask)
            link=new Link(path.task(),at.age()-(time-prior));
        if(link!=null)at=link.sample(path,at,time);
        current=id;
        double dt=fresh?20:time-prior;prior=time;
        motion=at;feet=motion.feet();angle=at.yaw();
        scene=path.task();age=motion.age();
        double t=PitStop.phase(scene,age),w=motion.speed();
        boolean cab=CabVisit.door(scene);
        boolean garage=scene.byEngine()&&!cab;
        double phase=CabVisit.phase(scene,t);
        double pulling=CabVisit.approachPhase(scene,t);
        double crouch=CabVisit.leanIn(phase);
        brace=cab?crouch*CabVisit.side(scene):0;
        PitStop repair=PitStop.of(scene);
        boolean fitting=repair!=null;
        double working=fitting?repair.tool(t):0;
        double carry=fitting?repair.carry(t):0;
        double edge=fitting?repair.edge(t):0;
        double listening=repair==PitStop.TUNE?hold(149,164,188,198,t):0;
        double aside=scene==Scene.RECEIVE||scene==Scene.INSPECT||scene==Scene.HAND?hold(0,13,scene==Scene.RECEIVE?67:35,scene==Scene.RECEIVE?82:55,t):0;
        double gesture=scene==Scene.WIPE?hold(0,16,61,83,t):0;
        double open=fitting?repair.open(t):0;
        hood=fitting?open:approach(hood,0,dt);
        if(fresh||!fitting)releaseSwivel=0;
        if(fitting)feet=feet.add(rot(new Vec3(max(.073*edge,.012*working),0,0),CAR_YAW));
        // The hinge angle and handle position share one curve. The listener and
        // mechanical vibration are functions of this path's server tick.
        var swing=CabVisit.amount(scene,t);
        door=CabVisit.side(scene)<0?swing:0;
        rightDoor=CabVisit.side(scene)>0?swing:0;
        rev=CabVisit.torque(scene,t);
        throttle=CabVisit.throttle(scene,t);
        drawer=CabVisit.drawer(scene,phase);
        switchTurn=CabVisit.power(scene)?hold(CabVisit.KEY-1,CabVisit.KEY+4,CabVisit.STOP,CabVisit.STOP+3,t):0;
        spin=(spin+(fresh?0:dt)*121*rev)%360;
        double seatTime=BenchBreak.seat(scene,t);
        double seatReach=hold(1,16,92,109,seatTime);
        chair=hold(18,34,81,98,seatTime);
        if(seatTime>=0){
            feet=feet.add(-.211*seatReach+.142*chair,0,.196*chair);
            angle+=12*seatReach;
        }
        breakTime=BenchBreak.phase(scene,t);
        opened=breakTime>=BenchBreak.OPEN;
        capHeld=breakTime>=BenchBreak.OPEN&&breakTime<62;
        parked=breakTime>=BenchBreak.DOWN||breakTime<0&&atRest;
        jar=hold(26,43,110,128,breakTime);
        gripHeight=.132+.076*hold(0,5,30,44,breakTime);
        deskReach=breakTime>=0?hold(2,12,136,149,breakTime):
            scene==Scene.CLOSE?hold(0,12,40,52,t):
            scene==Scene.RECEIVE||scene==Scene.HAND||scene==Scene.SHOW||scene==Scene.INSPECT?
                hold(0,11,scene==Scene.RECEIVE?66:34,scene==Scene.RECEIVE?82:54,t):0;
        drink=hold(54,75,88,110,breakTime);
        seal=scene==Scene.RECEIVE?hold(20,25,57,65,t):0;
        double collect=hold(4,26,32,45,breakTime);
        double settle=hold(105,126,133,149,breakTime);
        double returnKey=scene==Scene.CLOSE?hold(0,14,39,54,t):0;
        double liftJar=collect+settle+returnKey;
        if(scene==Scene.SHOW||scene==Scene.HAND||scene==Scene.RECEIVE||scene==Scene.INSPECT)
            feet=feet.add(0,0,.077*hold(0,17,scene==Scene.RECEIVE?61:31,scene==Scene.RECEIVE?82:55,t));
        if(liftJar>0)feet=feet.add(.104*collect+.105*settle+.133*returnKey,0,.089*collect+.052*settle+.067*returnKey);
        double bend=3*w+max(25*working,edge*(29-16*open))+9*listening+15*aside+gesture*7+open*(1-working)*3+seatReach*23+liftJar*18;
        // A kneeling actor must pass under the roof, not through its edge.
        lean=cab?(33-16*ease(19,34,phase))*pulling+62*crouch-7*CabVisit.straighten(phase):fitting?bend:approach(lean,bend,dt);
        step=sin(motion.stride())*w;
        plant(path,time);
        bodyY=.927-hipDrop()-CabVisit.contactHeight(phase)-.069*edge*(1-open);
        breath=.006*sin(time*.109)+.003*cos(time*.059);
        double y=0,p=0;
        if(target!=null){
            var v=actor(target).subtract(torso(0,.847,.111));
            y=Math.clamp(toDegrees(atan2(v.x,v.z)),-56,56);
            p=Math.clamp(-toDegrees(atan2(v.y,max(.05,v.horizontalDistance()))),-24,28);
        }
        lip=approach(lip,talking,dt*2);
        double focus=target!=null?1:0;
        if(garage)focus*=max(.52*hold(27,39,61,76,Math.floorMod((long)time,147)+time-floor(time)),
            pause?.94:0);
        if(directed){
            double to=facing;
            focus=1;p=0;y=Double.isFinite(to)?Math.clamp(Mth.wrapDegrees(to-angle),-56.,56.):0;
        }
        if(cab||breakTime>=0)focus=0;
        // Keep his eyes on the fastener while the socket is seated.
        if(working>0)focus*=1-working*.82;
        double which=scene==Scene.DIRECT?hold(10,23,48,68,t):0;
        double aim=(y*focus+(1-focus)*sin(.068*time)*11)*(1-aside)-22*which+8*listening;
        // Eyes move before the hand. Once the hand arrives, let him steal
        // a glance back to his customer rather than nodding on a fixed loop.
        double take=hold(0,10,26,41,breakTime);
        double cap=hold(29,40,52,62,breakTime);
        double coaster=hold(102,116,130,148,breakTime);
        double keys=scene==Scene.CLOSE?hold(0,8,42,52,t):0;
        double slip=scene==Scene.RECEIVE?hold(1,11,26,39,t)+hold(47,54,67,81,t):0;
        double lock=max(max(max(take,coaster),max(keys,cap)),slip);
        double down=4*(1-focus)+p*focus+working*13+aside*13+gesture*13-lean*.46+
            (scene==Scene.GREET?9*hold(12,18,19,29,t):0)-17*drink;
        if(!directed){
            aim=aim*(1-lock)+17*take+18*coaster+37*keys-17*slip-3*cap;
            down=down*(1-lock)+16*take+19*coaster+21*keys+22*slip+22*cap;
            aim*=1-.88*drink;
        }
        gaze=approach(gaze,aim,dt);
        vertical=approach(vertical,down,dt);
        if(cab){
            double motorLook=CabVisit.power(scene)?hold(117,131,207,231,t):0;
            vertical=-3*crouch+3*pulling;
            gaze=CabVisit.side(scene)*(5*crouch+15*motorLook);
        }
        // Saccade first, then let the neck catch up. Read the slip or the tool
        // during a gesture instead of staring straight ahead through the work.
        double seek=cab?0:Math.clamp((aim-gaze)*.00057,-.009,.009);
        double glance=directed?0:hold(5,7,17,21,t);
        double point=(scene==Scene.DIRECT?-1:scene==Scene.REFUSE?.65:0)*glance;
        double sideLook=target==null&&!directed?.0027*hold(45,48,59,64,(time+13)%109):0;
        eyeX=approach(eyeX,Math.clamp(seek+sideLook+.006*point,-.011,.011),dt*2.7);
        eyeY=approach(eyeY,Math.clamp((vertical-p*focus-4*(1-focus))*.00017
            -.0055*aside-.004*working-.0022*gesture-.0025*pulling-(directed?0:.006*lock),-.004,.003),dt*2.5);
        tilt=approach(tilt,-3*listening+2*which-3*keys-2*coaster+3*take+1.6*cap+sin(.061*time)*1.2,dt);
        for(int i=0;i<2;i++){
            int side=2*i-1;
            var hand=new Vec3((.347+.011*cos(time*.064+side))*side,.856+.013*side+.007*cos(time*.126),.086+.026*side+.207*step*side);
            Grip action=Grip.FREE;
            double rx=12,rz=0;
            if(garage){
                if(fitting){
                    if(side<0){
                        hand=hand.lerp(operate(working,t,repair),carry);
                        if(carry>.16){action=Grip.WRENCH;rz=-36*working;}
                    }else{
                        double brace=repair.brace(t);
                        hand=hand.lerp(actor(car(-.842,.977,1.086)),brace).add(0,.122*sin(PI*brace),0);
                        if(brace>.3){action=Grip.HANDLE;rz=39;}
                        if(edge>0){
                            double r=toRadians(48*hood);
                            var latch=car(-.737,.866+.642*sin(r)+.103*cos(r),.675+.642*cos(r)-.103*sin(r));
                            hand=hand.lerp(actor(latch),edge).add(0,.144*sin(PI*edge),0);
                            if(edge>.33)action=Grip.HANDLE;
                        }
                    }
                }
                if(gesture>0){
                    hand=hand.lerp(new Vec3(.026*side+.054*sin(t*.37),1.103+.028*side+.023*cos(t*.27),.401),gesture).add(.094*side*sin(PI*gesture),0,.136*sin(PI*gesture));
                    if(side>0&&gesture>.16)action=Grip.RAG;
                    rz=-side*39;
                }
            }
            if(cab){
                int outer=CabVisit.side(scene);
                if(side==outer){
                    // The heavy door finishes the arc under its own momentum. He lets
                    // go before the rear edge can stretch his arm beyond reach.
                    double guide=hold(2,12,22,34,phase);
                    hand=hand.lerp(actor(CabVisit.grip(outer,swing,phase)),guide);
                    hand=hand.add(0,.067*hold(22,31,34,49,phase),0);
                    double gasChange=CabVisit.holdCable(scene,t);
                    var contact=outer<0?CabVisit.glove(drawer):
                        CabVisit.ignition(scene)?CabVisit.SWITCH.lerp(CabVisit.choke(throttle),gasChange):
                        CabVisit.BRAKE;
                    if(outer>0)contact=contact.add(rot(new Vec3(.012,0,CabVisit.ignition(scene)?-.069:-.057),CAR_YAW));
                    var tucked=torso(.415*side,.288,.324);
                    hand=hand.lerp(tucked,ease(39,59,phase));
                    double touch=ease(55,78,phase);
                    if(touch>0){
                        // Place the wrist in the final cab pose, then turn the
                        // body with it. An early world-space lerp cuts the chest.
                        var arrived=CabVisit.body(scene,CabVisit.escape(scene)?0:86);
                        var key=rot(contact.subtract(arrived.feet()),-arrived.yaw());
                        hand=hand.lerp(key,touch);
                        double lift=sin(PI*touch);
                        double entry=outer>0&&!CabVisit.ignition(scene)?.017:.052;
                        hand=hand.add(-side*entry*lift,.057*lift,-.048*lift);
                    }
                    if(guide>.23||touch>.4)action=touch>.65?Grip.KEY:Grip.HANDLE;
                    rz=-8*outer+throttle*36+switchTurn*(1-gasChange)*47+drawer*37;
                }else{
                    hand=hand.lerp(new Vec3(.336*side,.628,.163),hold(1,11,45,57,phase));
                    hand=hand.lerp(torso(.325*side,.170,.192),ease(37,54,phase));
                    hand=hand.lerp(actor(car(outer*.865,.472,-.395)),ease(61,76,phase));
                }
            }
            if(scene==Scene.GREET&&side<0){
                hand=hand.lerp(new Vec3(-.365,1.255,.32),hold(10,22,32,52,t));rz=-12;
            }
            if(scene==Scene.REFUSE&&side<0){
                double refusal=hold(1,11,30,45,t);
                hand=hand.lerp(new Vec3(-.192,1.44,.446),refusal);rz=-12;
                if(refusal>.60)action=Grip.STOP;
            }
            if(scene==Scene.INSPECT||scene==Scene.RECEIVE||scene==Scene.HAND||scene==Scene.SHOW){
                var lead=hold(0,18,scene==Scene.RECEIVE?64:32,scene==Scene.RECEIVE?82:54,t);
                var contact=actor(Blocking.SEAL.add(side<0?0:.547,side<0?.067:.146,side<0?0:-.132));
                if(side<0&&scene==Scene.RECEIVE){
                    contact=contact.add(.17*seal,.218*seal,-.16*seal);
                    if(lead>.68)action=Grip.HANDLE;
                    if(t>=20&&t<65){action=Grip.SEAL;rx=0;}
                }else if(side<0){
                    contact=contact.add(-.037,.091,-.062);
                    if(lead>.67)action=Grip.HANDLE;
                }else if(side>0&&scene==Scene.SHOW){
                    contact=contact.add(.08,.14,-.04);action=lead>.5?Grip.POINT:Grip.FREE;
                }
                hand=hand.lerp(contact,lead).add(0,.271*sin(lead*PI),0);
            }
            if((scene==Scene.DIRECT||scene==Scene.TEACH)&&side<0){
                var extension=hold(5,20,scene==Scene.DIRECT?55:82,scene==Scene.DIRECT?76:107,t);
                hand=hand.lerp(new Vec3(-.475,1.31,.474),extension);
                if(extension>.43)action=Grip.POINT;
                rz=-20;
            }
            if(seatTime>=0&&side<0){
                var backrest=BenchBreak.chair(chair).add(rot(new Vec3(.164,.97,.217),BenchBreak.yaw(chair)));
                hand=hand.lerp(actor(backrest),seatReach);
                if(seatReach>.83)action=Grip.HANDLE;
                rz=21;
            }
            if(breakTime>=0){
                if(side>0){
                    var dock=breakTime<75?BenchBreak.CASE:BenchBreak.GLASS;
                    var pickup=actor(dock.add(0,gripHeight,0));
                    rx=-drink*104;
                    var lipLocal=new Vec3(0,.034,.206).xRot((float)-toRadians(vertical)).yRot((float)toRadians(gaze));
                    var mouth=torso(lipLocal.x,.719+lipLocal.y,.023+lipLocal.z);
                    var tip=new Vec3(0,.244-gripHeight,0).xRot((float)-toRadians(rx));
                    var raised=new Vec3(.022,1.382,.410).lerp(mouth.subtract(tip),drink);
                    double extend=hold(2,24,130,148,breakTime);
                    // Clear the rim with the base first. The wrist follows
                    // the neck before he slides his palm onto the body.
                    double hoist=hold(26,32,34,43,breakTime);
                    double turn=hold(31,43,110,128,breakTime);
                    var up=pickup.lerp(raised,turn).add(0,.151*hoist+.059*sin(turn*PI),0);
                    hand=hand.lerp(up,extend).add(0,.286*sin(extend*PI),-.035*sin(extend*PI));
                    if(extend>.77)action=Grip.HANDLE;
                    if(breakTime>=BenchBreak.CATCH&&breakTime<BenchBreak.DOWN)action=Grip.BOTTLE;
                }else if(breakTime>33&&breakTime<71){
                    // The hand turns the cap before the bottle can reach his mouth.
                    var neck=new Vec3(-.018,1.515,.403);
                    var away=actor(BenchBreak.CAP.add(0,.088,0));
                    double put=ease(50,62,breakTime);
                    double reach=hold(33,43,62,71,breakTime);
                    hand=hand.lerp(neck.lerp(away,put).add(0,.09*sin(PI*put),0),reach)
                        .add(-.109*sin(PI*reach),(breakTime<50?.173:.260)*sin(PI*reach),.048*sin(PI*reach));
                    rz=37*hold(43,49,50,59,breakTime);rx=0;
                    if(breakTime>40&&breakTime<66)action=capHeld?Grip.CAP:Grip.HANDLE;
                }
            }
            if(scene==Scene.CLOSE&&side>0){
                // Pick the key ring up where it actually rests. It used to
                // appear in the palm before he had even reached the counter.
                double over=hold(1,14,40,52,t);
                double inspect=hold(15,24,29,39,t);
                var contact=actor(BenchBreak.KEYS.add(0,.064,0));
                var lift=contact.lerp(new Vec3(.304,1.359,.437),inspect);
                hand=hand.lerp(lift,over).add(0,sin(over*PI)*.173,0);
                rx=0;
                if(over>.72)action=Grip.HANDLE;
                if(t>=15&&t<39)action=Grip.RING;
            }
            if(!fresh&&!fitting&&(!cab||phase<5)&&breakTime<0&&action!=Grip.SEAL&&scene!=Scene.CLOSE&&deskReach==0)hand=palm[i].lerp(hand,1-exp(-dt*(jar>0?.97:.61)));
            palm[i]=hand;grip[i]=action;roll[i]=rz;pitch[i]=rx;
        }
        if(link!=null)link.bridge(time);
    }
    static Vec3 joint(Vec3 start,Vec3 finish,double a,double b,Vec3 ref){
        var dir=finish.subtract(start);
        double length=Math.max(.08,dir.length());
        dir=dir.scale(1./length);
        var center=(a*a+length*length-b*b)/(2*length);
        var bend=ref.subtract(dir.scale(dir.dot(ref))).normalize();
        return start.add(dir.scale(center)).add(bend.scale(sqrt(max(0,a*a-center*center))));
    }
    private static void segment(Paint p,Metal part,Vec3 from,Vec3 to,double size){
        p.push().at(from).aim(from,to).scale(1,from.distanceTo(to)/size,1).add(part).pop();
    }
    void draw(Paint p,BayProp e,double now,float partial,double dist){
        p.push().at(feet).y(angle).add(ShopDecor.STEP);
        p.push().at(0,bodyY,0).add(HIPS).pop();
        for(int i=0;i<2;i++){
            int s=i*2-1;
            var shoe=shoes[i];
            var sole=actor(shoe.pos());
            p.push().at(sole).y(shoe.yaw()-angle).x(shoe.tilt()).add(BOOT).pop();
            var ankle=sole.add(0,.134,0);
            var hip=new Vec3(.117*s,bodyY,0);
            var knee=joint(hip,ankle,.418,.387,new Vec3(s*.23,0,1));
            segment(p,SHIN,ankle,knee,.38);segment(p,THIGH,knee,hip,.422);
        }
        p.push().at(0,bodyY+breath,0).x(lean);
        p.add(TANK);
        p.push().at(0,.378,.216).x(-lean*.92).z(2*step+1.6*sin(.091*now)).add(CROSS).pop();
        p.push().at(0,.719,.023).y(gaze).x(vertical).z(tilt);
        face(p,now,dist);
        p.pop().pop();
        for(int i=0;i<2;i++)arm(p,i);
        p.pop();
    }
    private void face(Paint p,double now,double dist){
        p.add(HEAD);
        if(dist>22){p.add(DISTANT);return;}
        double period=(now+7.13)%98;
        double shut=max(hold(0,.94,1.55,3.8,period),hold(0,1.1,1.6,3.6,(now+4)%161));
        double alert=scene==Scene.GREET?hold(5,13,25,45,age):0;
        double smile=scene==Scene.SEAT||scene==Scene.GREET?hold(15,26,38,53,age):0;
        for(int i=0;i<2;i++){
            int s=i*2-1;
            p.push().at(.068*s,.155,0).add(i==0?RIGHT:LEFT);
            if(shut<.96)p.push().at(eyeX-.0012*s,.0017+eyeY,0).add(IRIS).pop();
            double rest=.454-.066*alert+.041*smile+.020*lip-1.6*eyeY+.007*s;
            p.push().at(0,.026,0).scale(1,rest+(1-rest)*shut,1).add(i==0?LID_R:LID_L).pop();
            double crease=.034+.008*alert-.0026*shut+(i==0?.0027*smile+.0013:0)+.0013*sin(now*.105);
            p.push().at(0,crease,0).add(i==0?BROW_R:BROW_L).pop();
            p.pop();
        }
        double opening=.0021+lip*.024;
        p.push().at(0,.038,0).add(UPPER);
        if(smile>.01)p.push().at(0,0,-.021*(1-smile)).add(SMIRK).pop();
        if(opening>.004)p.push().scale(1,opening,1).add(INNER).pop();
        p.at(0,-opening,0).add(LOWER).pop();
    }
    // Each elbow runs on a circle about the line from shoulder to grip.
    // Where a hand reaches across his torso, rotate along that circle until
    // the inside of the biceps clears the seam. Never displace the held prop.
    private static Vec3 untangle(Vec3 shoulder,Vec3 centre,Vec3 candidate,int side,double clearance){
        if(candidate.x*side>clearance)return candidate;
        var axis=centre.subtract(shoulder).normalize();
        var foot=shoulder.add(axis.scale(axis.dot(candidate.subtract(shoulder))));
        var bend=candidate.subtract(foot);
        double radius=bend.length();
        var out=new Vec3(side,0,0).subtract(axis.scale(side*axis.x));
        if(radius<1e-5||out.lengthSqr()<1.e-5)return candidate;
        double want=(clearance-foot.x*side)/out.length(),min=bend.dot(out.normalize());
        if(want<=min)return candidate;
        var u=out.normalize();
        var v=bend.subtract(u.scale(min));
        if(v.lengthSqr()<1e-8)return candidate;
        // Round the last few degrees near full extension.
        double rest=radius-want,dx=rest>.025?want:radius-.025*exp((rest-.025)*40);
        dx=clamp(dx,min,radius);
        return foot.add(u.scale(dx)).add(v.normalize().scale(sqrt(max(0,radius*radius-dx*dx))));
    }
    record Reach(Vec3 shoulder,Vec3 elbow,Vec3 wrist,Vec3 centre){}
    Reach solve(int i){
        int s=2*i-1;
        var shoulder=torso(.307*s,.519,.004);
        var dir=palm[i].subtract(shoulder);
        var centre=shoulder.add(dir.normalize().scale(Math.min(.696,dir.length())));
        // Rotate the bend plane with the rib cage. A fixed world-down pole
        // folds the elbow through the vest as soon as the wrist crosses the chest.
        var local=dir.xRot((float)toRadians(lean));
        double cross=ease(.03,.262,-s*local.x);
        double stretch=ease(-.56,-.175,local.y);
        double reach=max(cross,stretch);
        var pole=new Vec3(s*(.29+.79*reach),-.72,-.754+.901*reach);
        var guide=pole.xRot((float)-toRadians(lean));
        if(deskReach>0){
            // A low reach over the lip of the tray needs the elbow out.
            // At his mouth the arm hangs from the shoulder instead.
            double rail=deskReach*(1-ease(1.197,1.418,centre.y));
            guide=guide.lerp(new Vec3(.78*s,-.14,-.94),rail);
        }
        double clearance=.337;
        if(brace!=0){
            boolean support=s*brace<0;
            clearance-=(support?.032:.009)*abs(brace);
            guide=guide.lerp(support?new Vec3(-.26*s,-1,-.60):new Vec3(-.18*s,-1,.04),abs(brace));
        }
        var elbow=untangle(shoulder,centre,joint(shoulder,centre,.322,.375,guide),s,clearance);
        var wrist=centre.add(elbow.subtract(centre).normalize().scale(.076));
        return new Reach(shoulder,elbow,wrist,centre);
    }
    private void arm(Paint p,int i){
        int s=2*i-1;
        Reach pose=solve(i);
        var shoulder=pose.shoulder;var elbow=pose.elbow;var wrist=pose.wrist;var centre=pose.centre;
        p.push().at(shoulder).x(lean).add(SHOULDER).pop();
        segment(p,UPPER_ARM,elbow,shoulder,.303);
        segment(p,FOREARM,wrist,elbow,.288);
        // Keep the glass upright until the cuff clears the neighbouring bottles.
        boolean glass=i==1&&breakTime>=0&&(grip[i]==Grip.BOTTLE||grip[i]==Grip.HANDLE);
        double radius=glass?.568+.432*ease(29,38,breakTime):1;
        double label=glass?-angle*(1-ease(32,44,breakTime))-5*ease(109,127,breakTime):0;
        if(glass){
            p.push().at(centre).x(pitch[i]).y(label).scale(radius,1,radius).add(CUP_HAND).pop();
        }else{
            p.push().at(centre);
            if(grip[i]==Grip.POINT)p.x(-65).z(-20*s);
            else if(grip[i]==Grip.STOP)p.z(177).x(9);
            else p.aim(centre,wrist);
            p.z(roll[i]);
            p.add(grip[i]==Grip.POINT?POINT[i]:grip[i]==Grip.FREE||grip[i]==Grip.STOP?FINGERS[i]:FIST[i]);
            p.pop();
        }
        if(grip[i]==Grip.WRENCH){
            p.push().at(centre).y(ratchetYaw).z(ratchetPitch).add(WRENCH).pop();
            return;
        }
        p.push().at(centre).x(pitch[i]).z(roll[i]);
        switch(grip[i]){
            case RAG -> p.add(RAG);
            case SEAL -> p.at(0,-.067,0).x(-90+107*seal).add(LeadParts.SEAL);
            case BOTTLE -> p.y(label).at(0,-gripHeight,0).add(opened?ShopSet.UNCORKED:ShopSet.BOTTLE);
            case CAP -> p.at(.038*(1-ease(50,60,breakTime)),-.021-.067*ease(50,62,breakTime),.007*(1-ease(50,60,breakTime))).add(ShopSet.CROWN);
            case RING -> p.at(0,-.064,0).x(-71*hold(15,24,29,39,age)).add(ShopSet.KEYRING);
            default -> {}
        }
        p.pop();
    }
}
