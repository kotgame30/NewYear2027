package fw.market.client;

import static java.lang.Math.*;

/**
 * Foma, modelled in millimetres. Positive Z is the face, so his right is negative X.
 * Only pose controls cross the scene boundary. No reference images or game assets are required.
 */
final class FomaArt {
    private static final int LEATHER=0x212932, BLACK=0x12161d, TRIM=0x677381, THREAD=0x434e5a;
    private static final int TEE=0x171a20, JEAN=0x446786, WORN=0x6385a0, SEAM=0x293f5b;
    private static final int SKIN=0xc58b66, SHADOW=0x966147, BONE=0xdfa47a, STUBBLE=0x735444;
    private static final int GOLD=0xd49d48, EDGE=0xf5d58a, METAL=0xb3bfbb, DARK=0x10161c;
    private static final int[] SIDES={-1,1};

    private record P(double x,double y,double z){
        P add(P p){return new P(x+p.x,y+p.y,z+p.z);}
        P sub(P p){return new P(x-p.x,y-p.y,z-p.z);}
        P mul(double k){return new P(x*k,y*k,z*k);}
        P mix(P b,double t){return new P(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t);}
        double dot(P p){return x*p.x+y*p.y+z*p.z;}
        double len(){return sqrt(dot(this));}
        P unit(){return mul(1/max(.0001,len()));}
        P rx(double a){
            a=toRadians(a);
            return new P(x,y*cos(a)-z*sin(a),y*sin(a)+z*cos(a));
        }
        P ry(double a){
            a=toRadians(a);
            return new P(x*cos(a)+z*sin(a),y,-x*sin(a)+z*cos(a));
        }
        P rz(double a){
            a=toRadians(a);
            return new P(x*cos(a)-y*sin(a),x*sin(a)+y*cos(a),z);
        }
    }

    private final Mesh m;
    private final double walk,phone,reach,glasses,tilt,point,smile,surprise,breath;
    private final double neckYaw,neckPitch,neckRoll,blink,opening;
    private final double seat,gun,flash,strike,cuff,fall,angry;
    private final double guard;
    private final boolean jab;
    private final double wheel,gaze,lookDown,seconds;
    private final boolean portrait,fine,near,far;
    private final double hipY,hipZ,twist,lean,dip,crossing,bank;
    private final double count,tap,next,loading,fetch,insert,magazine;
    private final double altitude,muzzleYaw,muzzlePitch,muzzleRoll,charge;
    private final double grabGun,raiseGun,present,lower,kick,brace,shove;
    private final double rest,ledge,shade,stepX,stepZ,swing,inspect,probe;
    private final boolean customGun,measured;
    private final double[] grip;
    private final P chin;
    private final boolean reveal;
    private final Activity job;
    private final double pocket,carry,raise,bite,chew,sip,tiltCup,clean,wave,hello;
    private final double propPitch,propYaw;
    private final P prop;
    private final double offer,palmOut,chest;

    // Auxiliary body movement independent of the line, its mouth envelope and the seat.
    // Reach to the door sill is measured in metres. Stride components are body-relative.
    record Motion(double low,double recoil,double brace,double push,double rest,double ledge,
                  double shade,double scan,double phase,double side,double forward,double tyre,double fists,boolean jab){
        static final Motion STILL=new Motion(0,0,0,0,0,.56,0,0,0,0,0,0,0,false);
    }

    // Positions for the cloth are in car space. The door does not move with the actor's shoulders.
    enum Task { NONE, EAT, DRINK, CLEAN, WAVE, CURB }
    record Activity(Task task,double age,double x,double y,double z,double yaw,double returning){
        Activity(Task task,double age,double x,double y,double z,double yaw){this(task,age,x,y,z,yaw,0);}
        static final Activity NONE=new Activity(Task.NONE,0,0,0,0,0);
    }

    // Timings refer to the supplied takes in game ticks. The gesture follows a
    // word or a pause, while jaw aperture comes only from the speaker's curve.
    static final class Expression {
        static final Expression NONE=new Expression();
        private double nod,roll,aside,lean,brow,smirk,frown,blink;
        private double offer,palm,chest,point;
        private static double beat(double t,double peak,double width){
            return pulse(t,peak-width,peak-.5,peak+.5,peak+width);
        }
        private void refuse(double t,double when){
            aside=-12*beat(t,when-3,5)+9*beat(t,when+3,5);
            frown=.56*beat(t,when,10);
        }
        private void claxon(double t){
            brow=.78*pulse(t,1,7,17,25);
            nod=6*beat(t,15,7)+7*beat(t,39,9);
            point=.93*pulse(t,21,30,44,55);
            frown=.78*beat(t,36,19);
        }
        private void office(double t){
            nod=7*beat(t,13,9)+5*beat(t,33,8);
            roll=-4*beat(t,26,13);
            brow=.58*beat(t,15,10);
        }
        static Expression at(String id,double t,int end,double visitorOnCall,boolean driver){
            if(id.isEmpty()||t<0||t>=end)return NONE;
            var e=new Expression();
            double phrase=pulse(t,0,min(5,end*.32),end-min(6,end*.35),end);
            switch(id){
                case "hello","go_ahead","bye" -> {
                    e.nod=6*beat(t,5,5);
                    e.smirk=.5*phrase;
                }
                case "guys","who_talk","leader","know_half","help","no_all" -> {
                    boolean leader=id.equals("leader");
                    double question=leader?24:id.equals("who_talk")?17:11;
                    e.brow=.82*beat(t,question,10);
                    e.nod=-6*beat(t,question,9)+4*beat(t,end-9,6);
                    if(leader||id.equals("who_talk"))e.offer=pulse(t,5,15,30,48);
                    else if(id.equals("know_half"))e.smirk=.67*beat(t,31,16);
                    else if(id.equals("no_all"))e.refuse(t,18);
                }
                case "mask_question" -> {
                    e.brow=beat(t,13,12)+.62*beat(t,48,13);
                    e.roll=-10*pulse(t,8,18,35,51);
                    e.lean=5*beat(t,29,25);
                    e.point=.72*pulse(t,32,42,49,60);
                }
                case "car_comment","japanese" -> {
                    // Same first breath and glance down at the visitor's ride.
                    e.roll=-6*beat(t,19,17);
                    e.brow=.68*beat(t,12,10);
                    e.nod=9*beat(t,31,11);
                    if(id.equals("japanese")){
                        e.smirk=.86*pulse(t,47,58,74,84);
                        e.nod+=6*beat(t,71,11);
                        e.blink=.71*beat(t,54,4);
                    }
                }
                case "peaceful","in_peace","peace","let_go","no_offense" -> {
                    e.palm=.8*beat(t,12,12);
                    e.nod=5*beat(t,end-10,9);
                    e.smirk=.46*beat(t,end-14,13);
                }
                case "profit","so_what","what","what_want","deal_q","another","first_name","table","rescue","what_price" -> {
                    e.roll=6*phrase;
                    e.brow=.9*beat(t,end*.48,min(end*.52,12));
                    e.nod=-5*beat(t,end*.5,7);
                    if(end>=20)e.offer=.7*phrase;
                }
                case "mistake","why_so","business","explain","not_proven","no_letdown" -> {
                    boolean why=id.equals("why_so");
                    e.roll=-7*phrase;
                    e.lean=4*beat(t,why?27:13,13);
                    e.brow=.84*beat(t,why?26:9,10);
                    e.nod=6*beat(t,end-8,8);
                    if(why||id.equals("explain"))e.offer=pulse(t,6,16,27,38);
                    if(id.equals("business"))e.nod+=12*beat(t,14,13);
                }
                case "not_good","no","no_way","too_big","no_options","no_flattery","dont_push" -> {
                    e.refuse(t,id.equals("no_flattery")?25:10);
                    if(id.equals("too_big"))e.nod=12*beat(t,9,10);
                    if(id.equals("no_flattery"))e.chest=pulse(t,0,9,15,26);
                    if(id.equals("dont_push"))e.palm=.87*pulse(t,2,11,18,31);
                }
                case "deal_talk" -> {
                    // The bargaining stance relaxes, then the open hand accepts.
                    e.lean=-5*pulse(t,2,11,22,32);
                    e.nod=8*beat(t,15,8)+4*beat(t,24,7);
                    e.smirk=.73*pulse(t,6,14,26,33);
                    e.offer=.91*pulse(t,4,14,21,32);
                }
                case "understood" -> {
                    e.nod=6*beat(t,8,7);
                    e.lean=-5*beat(t,17,11);
                    e.roll=-5*beat(t,19,9);
                    e.frown=.54*beat(t,17,10);
                }
                case "agree","fine","clear","also_works","okay","buy","solved","as_is" -> {
                    e.nod=7*beat(t,8,7);
                    if(end>27)e.nod+=5*beat(t,end-11,7);
                    if(id.equals("clear"))e.nod+=4*beat(t,20,6);
                    if(id.equals("fine"))e.nod=-5*beat(t,13,9)+7*beat(t,33,7);
                    if(id.equals("also_works")||id.equals("fine"))e.brow=.61*beat(t,10,9);
                    e.smirk=(id.equals("fine")?.82:.52)*phrase;
                }
                case "take_it","take_two","get_in_easy","come","lets_go","depart" -> {
                    e.nod=7*beat(t,6,6);
                    e.offer=.84*pulse(t,0,6,9,18);
                    if(id.equals("take_two"))e.smirk=.83*pulse(t,19,30,44,57);
                }
                case "bold","pupok","not_loud","name_it","kidding","laugh","ignored" -> {
                    double accent=id.equals("bold")?19:min(end-6,13);
                    e.smirk=.85*beat(t,accent,12);
                    e.roll=-6*beat(t,accent+2,11);
                    e.brow=.56*phrase;
                    e.blink=.71*beat(t,accent-3,3);
                    if(id.equals("bold"))e.point=pulse(t,5,17,25,39);
                }
                case "nose" -> {
                    e.blink=.84*beat(t,7,4);
                    e.nod=6*beat(t,8,7)-4*beat(t,43,11)+5*beat(t,83,9);
                    e.brow=.79*beat(t,44,15);
                    e.roll=5*beat(t,52,22);
                    e.lean=4*pulse(t,21,34,53,67);
                }
                case "apology_one","apology_pair","apology_full","apology_scene" -> {
                    double shift=id.equals("apology_scene")?80.8:0;
                    double a=t-shift;
                    e.blink=.87*beat(a,id.equals("apology_one")?12:48,3);
                    e.nod=6*beat(a,104,10)-5*beat(a,121,7)+6*beat(a,164,9);
                    e.offer=.88*pulse(a,104,118,124,141);
                    e.chest=.91*pulse(a,146,158,168,181);
                    e.roll=8*beat(a,134,15);
                    e.brow=.78*beat(a,119,10);
                    if(a>188){
                        e.nod+=7*beat(a,198,7)+4*beat(a,208,6);
                        e.smirk=.48*beat(a,242,17);
                    }
                    if(shift>0&&t>477){e.brow=.75*beat(t,529,15);e.roll=6*beat(t,538,13);}
                }
                case "problem","advice","think","names","rough_day" -> {
                    e.aside=-12*beat(t,17,13);
                    e.blink=.87*beat(t,15,3);
                    e.roll=-6*beat(t,end-14,13);
                    e.nod=8*beat(t,15,11)-5*beat(t,end-11,10);
                    e.brow=.71*beat(t,end-13,12);
                }
                case "forgot","wait","check_only" -> {
                    boolean check=id.equals("check_only");
                    e.nod=(check?10:5)*beat(t,check?12:9,8);
                    if(id.equals("forgot"))e.smirk=.74*phrase;
                    if(id.equals("wait"))e.palm=.78*beat(t,10,10);
                }
                case "nobody" -> {
                    e.nod=-5*beat(t,8,8);
                    e.aside=-13*beat(t,12,11)+14*beat(t,26,11);
                    e.brow=.6*beat(t,22,10);
                }
                case "gelik" -> {
                    e.brow=.76*beat(t,18,14);
                    e.point=.88*pulse(t,2,12,21,32);
                    e.chest=pulse(t,32,42,49,61);
                    e.smirk=.86*pulse(t,33,40,52,63);
                    e.nod=8*beat(t,43,8);
                }
                case "my_car","hands","hands_plural","last_warning","warning","warning_loud","back_off","busy" -> {
                    boolean car=id.equals("my_car");
                    e.lean=5*phrase;
                    e.frown=(car?.59:1)*phrase;
                    e.brow=car?.68*beat(t,11,10):0;
                    e.nod=7*beat(t,car?24:11,7);
                    if(car)e.offer=phrase;
                    else e.palm=pulse(t,0,6,end*.66,end);
                }
                case "look_around","run_guys","in_the_car","sit_down","step_away","dangerous","all_of_them","reckless" -> {
                    e.brow=.81*beat(t,8,7);
                    e.frown=.84*phrase;
                    e.nod=-5*beat(t,10,7);
                    e.palm=.93*pulse(t,1,8,14,25);
                }
                case "crowd","instigator","team","understand" -> {
                    e.frown=.75*phrase;
                    e.nod=7*beat(t,12,9)+6*beat(t,id.equals("team")?42:26,8);
                    if(id.equals("crowd"))e.refuse(t,12);
                    if(id.equals("team"))e.aside=-14*beat(t,21,17);
                    if(id.equals("understand"))e.lean=6*beat(t,26,12);
                }
                case "won_it","got_him","riot","report" -> {
                    e.nod=7*beat(t,end-10,8);
                    e.smirk=.47*beat(t,end-12,11);
                    if(id.equals("report"))e.point=.82*pulse(t,19,33,42,55);
                }
                case "olegevgen" -> {
                    e.chest=.81*pulse(t,2,13,21,30);
                    e.brow=.63*beat(t,37,8);
                    e.nod=8*beat(t,39,8);
                }
                case "whats_up","all_good","pickup","on_my_way","phone_glitch","call_back","you_must","cover" -> {
                    e.nod=6*beat(t,id.equals("all_good")?13:end-10,8);
                    e.roll=-5*beat(t,11,10);
                    if(id.equals("phone_glitch"))e.frown=.53*phrase;
                    else if(id.equals("call_back"))e.point=.71*pulse(t,4,14,22,31);
                }
                case "horn","horn_full","horn_pair","office" -> {
                    double start=id.equals("horn_full")?86.2:0;
                    if(id.equals("horn"))e.claxon(t);
                    else if(start>0&&t<start){
                        e.roll=-5*beat(t,31,16);
                        e.nod=8*beat(t,73,9);
                    }else if(t<start+45.6)e.office(t-start);
                    else e.claxon(t-start-45.6);
                }
                case "belt","escort","dont_distract","armored","each_alone" -> {
                    e.roll=4*phrase;
                    e.nod=5*beat(t,end-10,8);
                    e.brow=.62*beat(t,12,9);
                    if(id.equals("dont_distract")){
                        e.smirk=.54*beat(t,10,8);
                        e.frown=.47*beat(t,24,8);
                    }
                    if(id.equals("escort"))e.offer=.79*pulse(t,9,22,33,47);
                }
                case "lift_home" -> {
                    e.nod=4*beat(t,6,6)+5*beat(t,13,6)-5*beat(t,28,10);
                    e.brow=.71*beat(t,27,10);
                    e.roll=5*beat(t,29,11);
                }
                case "no_rush" -> {
                    e.nod=7*beat(t,9,8);
                    e.roll=5*beat(t,31,16);
                    e.aside=-12*beat(t,53,17);
                    e.smirk=.63*beat(t,70,12);
                }
                case "lineup","window","statement" -> {
                    e.nod=6*beat(t,end-10,9);
                    e.point=id.equals("statement")?0:.83*beat(t,end-14,13);
                }
                // In the manual scenes leave room for the second speaker and
                // the car stereo. Only his own lines get an answering gesture.
                case "teacher" -> {
                    e.frown=pulse(t,29,33,45,51);
                    e.nod=8*beat(t,44,7);
                }
                case "argue" -> {
                    e.nod=4*beat(t,10,5)+6*beat(t,42,5)+8*beat(t,61,5);
                    e.brow=.76*beat(t,61,5);
                }
                case "friend","car_radio_scene" -> {
                    double a=t-(id.equals("friend")?0:294);
                    e.nod=5*beat(a,12,8)+7*beat(a,30,7)+6*beat(a,107,9);
                    e.chest=.9*pulse(a,46,61,70,83);
                    e.roll=-5*beat(a,66,21);
                }
                case "journal","fart","lose_grace" -> {
                    e.aside=-10*beat(t,13,10);
                    if(id.equals("journal")){e.nod=12*beat(t,27,11);e.frown=.54*phrase;}
                    if(id.equals("fart"))e.brow=.84*beat(t,10,9);
                    if(id.equals("lose_grace"))e.smirk=.74*beat(t,50,13);
                }
                case "oath","temper" -> {
                    e.frown=phrase;
                    e.point=.94*pulse(t,5,14,22,32);
                    e.lean=6*beat(t,end-9,9);
                    e.nod=7*beat(t,13,9)+7*beat(t,end-8,8);
                }
                case "boom_dead" -> {
                    e.brow=.86*beat(t,26,6);
                    e.nod=-8*beat(t,26,6)+7*beat(t,51,7);
                    e.blink=.71*beat(t,51,4);
                }
                default->{return NONE;}
            }
            if(visitorOnCall>0){
                double wait=visitorOnCall*pulse(t,max(0,end-21),end-12,end-7,end);
                e.palm=max(wait,e.palm);
                e.offer*=1-wait;e.chest*=1-wait;e.point*=1-wait;
            }
            // Keep the original route gaze and both hands on the steering wheel.
            if(driver){
                e.nod*=.55;e.roll*=.55;e.lean=e.aside=e.palm=e.offer=e.chest=e.point=0;
            }
            double settle=pulse(t,0,2,end-3,end);
            e.nod*=settle;e.roll*=settle;e.aside*=settle;e.lean*=settle;
            e.brow*=settle;e.smirk*=settle;e.frown*=settle;e.blink*=settle;
            e.palm*=settle;e.offer*=settle;e.chest*=settle;e.point*=settle;
            return e;
        }
    }

    static void draw(Mesh m,double time,double walk,double phone,double reach,double glasses,
                     double tilt,double point,double look,double smile,double surprise,boolean reveal){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,0);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,0,0,0,0,0,0,0);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,
              flash,strike,cuff,fall,angry,"",0,0,false,null,0);
    }

    // Clip time is in ticks. Reload is the normalised phase of a single magazine change.
    // Grip, if supplied, receives the palm in blocks from the soles and Y,X,Z angles in degrees.
    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,
              flash,strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,0);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation,double steering){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,
            flash,strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,steering,Motion.STILL);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation,double steering,Motion move){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,
            flash,strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,steering,move,Activity.NONE);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation,double steering,Motion move,Activity job){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,flash,
              strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,steering,move,job,Expression.NONE);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation,double steering,Motion move,Activity job,Expression cue){
        speak(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,mouth,seat,gun,flash,
            strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,steering,move,job,cue,0);
    }

    static void speak(Mesh m,double time,double walk,double phone,double reach,double glasses,
                      double tilt,double point,double look,double smile,double surprise,
                      boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                      double cuff,double fall,double angry,String id,double speech,double reload,
                      boolean customGun,double[] grip,double elevation,double steering,Motion move,Activity job,Expression cue,double distanceSq){
        var actor=new FomaArt(m,time,walk,phone,reach,glasses,tilt,point,look,smile,surprise,reveal,
            mouth,seat,gun,flash,strike,cuff,fall,angry,id,speech,reload,customGun,grip,elevation,move,job,cue,steering,distanceSq);
        actor.pose();
    }

    private static double ease(double t,double a,double b){
        double x=max(0,min(1,(t-a)/(b-a)));
        return x*x*(3-2*x);
    }
    private static double pulse(double t,double a,double b,double c,double d){
        return ease(t,a,b)*(1-ease(t,c,d));
    }

    private FomaArt(Mesh m,double time,double walk,double phone,double reach,double glasses,
                    double tilt,double point,double look,double smile,double surprise,
                    boolean reveal,double mouth,double seat,double gun,double flash,double strike,
                    double cuff,double fall,double angry,String id,double speech,double reload,
                    boolean customGun,double[] grip,double elevation,Motion move,Activity activity,Expression cue,
                    double steering,double distanceSq){
        this.m=m;
        wheel=toRadians(steering*1.92);
        seconds=time*.05;
        // A portrait is cropped above the waist. Even a distant driver keeps
        // his steering contacts, sunglasses and pose; just drop subpixel trim.
        portrait=distanceSq<0;
        fine=distanceSq<36;
        near=distanceSq<144;
        far=distanceSq>=576;
        this.fall=fall;
        this.seat=seat*(1-fall);
        this.gun=gun*(1-fall)*(1-seat);
        this.strike=strike*(1-fall)*(1-seat)*(1-gun);
        this.flash=flash*this.gun;
        this.angry=max(angry,cue.frown)*(1-fall);
        grabGun=ease(this.gun,0,.245);
        guard=move.fists*(1-grabGun)*(1-seat)*(1-fall);
        jab=move.jab;
        raiseGun=ease(this.gun,.25,.56);
        present=ease(this.gun,.47,1);
        double free=(1-grabGun)*(1-strike)*(1-fall);
        this.customGun=customGun;
        this.grip=grip;
        loading=this.gun*pulse(reload,0,.18,.84,1);
        fetch=pulse(reload,.16,.34,.40,.62);
        insert=pulse(reload,.52,.65,.71,.83);
        charge=pulse(reload,.71,.79,.83,.92);
        magazine=this.gun*pulse(reload,.31,.36,.63,.69);
        lower=move.low*(1-loading);
        brace=move.brace*present;
        shove=move.push*present;
        kick=max(this.flash*.22,move.recoil*this.gun);
        altitude=max(-53,min(55,elevation))*(1-loading)*(1-lower);
        muzzleYaw=(-17*loading-12*lower)*(1-brace)-23*brace-7*raiseGun*(1-present);
        double angle=(44*lower-altitude-12*kick-9*loading)*(1-brace)+58*brace;
        muzzlePitch=89*(1-raiseGun)+63*raiseGun*(1-present)+angle*present;
        muzzleRoll=25*loading-7*insert*loading+4*brace-6*raiseGun*(1-present)-3*kick;

        // The three longer cuts share an exchange, with a lead-in in the uncut scene.
        // Bring the eyes back to the customer in the original gaps between the questions.
        boolean shortCut="apology_one".equals(id);
        boolean uncut="apology_scene".equals(id);
        double t=speech-(uncut?80.8:0);
        double story=id!=null&&id.startsWith("apology_")?free*(1-phone)*(1-seat):0;
        // In the long manual cut there is time to listen, straighten a sleeve
        // in the silence after the group exchange and wait for an answer.
        double listen=uncut?story*pulse(speech,8,19,45,73):0;
        double sleeve=uncut?story*pulse(speech,338,352,368,388):0;
        double closing=uncut?story*pulse(speech,456,481,530,544):0;
        double away=story*(shortCut?pulse(t,0,4,9,16):pulse(t,0,7,13,22));
        double glance=story*(shortCut?pulse(t,4,9,14,20)
            :pulse(t,12,23,36,45)+pulse(t,54,60,67,75));
        double answer=story*(shortCut?pulse(t,16,20,23,28)
            :pulse(t,39,45,51,59)+pulse(t,68,76,86,93));
        double nickname=story*pulse(t,128,146,197,215);
        double company=story*pulse(t,213,225,238,257);
        count=story*(shortCut?pulse(t,1,9,17,27):pulse(t,7,21,71,87));
        tap=shortCut?pulse(t,9,13,14,18):pulse(t,22,29,33,40)+pulse(t,56,62,65,71);
        next=shortCut?0:ease(t,46,56);
        double spare=free*(1-phone)*(1-seat)*(1-count)*(1-away);
        job=story>0||spare<.99||guard>.1?Activity.NONE:activity;
        double age=job.age;
        boolean eating=job.task==Task.EAT,drinking=job.task==Task.DRINK,wiping=job.task==Task.CLEAN;
        int end=eating?92:drinking?82:wiping?104:0;
        // A visitor can interrupt an idle at any phase. Release contact first,
        // then tuck the prop away and finally let the hand leave the pocket.
        double release=1-ease(job.returning,0,.39);
        pocket=end>0?pulse(age,0,10,end-10,end)*(1-ease(job.returning,.62,1)):0;
        carry=end>0?pulse(age,8,14,end-14,end-8)*(1-ease(job.returning,.52,.78)):0;
        raise=end>0?pulse(age,10,23,end-23,end-10)*(1-ease(job.returning,0,wiping?.42:.67)):0;
        bite=eating?pulse(age,27,38,43,53)*release:0;
        chew=eating?pulse(age,43,48,70,77)*(.51+.49*sin(age*.86+.46*sin(age*.23)))*release:0;
        sip=drinking?pulse(age,24,33,48,59)*release:0;
        tiltCup=drinking?pulse(age,30,39,45,54)*release:0;
        clean=wiping?raise:0;
        wave=job.task==Task.WAVE?pulse(age,0,9,23,33)*(1-ease(job.returning,0,.77)):0;
        hello=wave*sin((age-9)*.69);
        double busy=max(pocket,wave);
        this.rest=move.rest*spare*(1-busy);
        this.ledge=min(700,max(420,move.ledge*1000));
        this.shade=move.shade*spare;
        this.inspect=pulse(move.tyre,1,18,47,63)*spare;
        this.probe=pulse(move.tyre,17,23,26,32)+pulse(move.tyre,33,38,41,46);
        double scan=move.scan*spare;
        double hands=1-max(busy,max(max(count,away),max(inspect,max(rest,shade))));
        double moving=hypot(move.side,move.forward);
        measured=moving>.001;
        double weight=(1-seat)*(1-fall)*(1-rest)*(1-inspect)*(1-strike);
        double stride=sin(move.phase)*weight;
        stepX=move.side*stride;
        stepZ=move.forward*stride;
        swing=cos(move.phase)*moving*weight;
        this.walk=(measured?stepZ+.25*stepX:walk)*free*(1-seat);
        this.phone=phone*free;
        this.reach=reach*free*(1-phone)*(1-seat)*hands;
        this.glasses=glasses*free*hands;
        this.cuff=max(sleeve,cuff*free*(1-phone)*(1-glasses)*(1-seat)*hands);
        this.tilt=tilt*free*hands;
        double gesture=free*(1-guard)*(1-seat)*hands*(1-max(max(this.reach,this.cuff),this.glasses));
        this.point=max(point,cue.point)*gesture;
        offer=cue.offer*gesture*(1-this.point);
        palmOut=cue.palm*gesture*(1-this.point);
        chest=cue.chest*gesture*(1-this.point);
        this.smile=max(max(max(smile,cue.smirk)*hands,.55*nickname+.22*company),.55*wave+.19*chew)*(1-this.angry)*(1-fall);
        this.surprise=max(max(surprise,cue.brow)*hands,.56*answer+.37*closing)*(1-fall);
        this.reveal=reveal;
        double jaw=eating?pulse(age,30,36,39,43)*release+.42*chew:drinking?.21*sip:0;
        opening=max(0,min(1,max(mouth,jaw)));
        breath=3*sin(time*.071)+1.4*sin(time*.039+.8);
        // A planted pelvis lets the shoulder lead the punch. The eyes keep their target.
        // Duck under the door frame before straightening up in the seat.
        crossing=4*this.seat*(1-this.seat);
        dip=16*max(abs(this.walk),hypot(stepX,stepZ))+this.strike*34+this.gun*31+52*crossing
                +35*shove+rest*13+143*inspect+21*guard*(1-strike);
        hipY=856+24*this.seat-417*fall-dip;
        hipZ=-155*fall;
        double wipe=clean*sin(wipeAngle(age));
        twist=5*this.walk+(jab?-15:19)*this.strike+6*this.gun-5*this.cuff-23*shove+3*stepZ-8*rest+scan*.21
                +clean*6-7*wipe+3.5*wave-4*offer-4*palmOut+3*chest;
        lean=47*fall+4*this.seat+8*this.strike+4*this.gun+2*this.cuff+9*crossing+9*shove-2.7*kick+shade
                +27*inspect+11*clean+3*bite-2*tiltCup+cue.lean*gesture;
        bank=rest*8.4+1.65*swing-3.5*stepX-2*shove+2*wipe+1.8*wave;
        double expressive=(1-busy)*(1-inspect)*(1-fall)*(1-this.reach);
        // A short glance at the gauges between bends. The eyes lead the chin
        // down and return to the road first. Don't compete with a visitor or cue.
        double quiet=this.seat*(1-crossing)*(1-this.phone)*(1-this.angry)
                *(1-ease(abs(look),3,13))*(1-ease(abs(steering),3,12))*(1-opening);
        double check=time%287;
        double dash=quiet*pulse(check,68,73,76,82);
        double eyes=quiet*pulse(check,66,69,75,79);
        double calm=free*(1-guard)*(1-crossing)*(1-busy)*(1-this.phone)*(1-this.reach);
        double drift=calm*(.85*sin(time*.063)+.51*sin(time*.113+.4));
        neckYaw=drift+look*(1-.62*this.phone)*(1-.66*this.glasses)*(1-.63*this.reach)*(1-fall)*(1-.92*pocket)
            *(1-.8*glance)-twist*.85-24*away+10*glance+6*nickname*sin(t*.31)+18*company
            +15*listen-6*closing+scan-12*wipe-8*clean-11*pocket*(1-raise)+cue.aside*expressive;
        neckPitch=2+6*dash+5*this.tilt-5*this.surprise+7*this.reach+.12*breath-.7*opening
            +6*this.angry+6*this.cuff-lean*.74+21*fall+4*away+18*glance-2*answer
            +6*story*pulse(t,80,84,86,91)+13*loading-.74*altitude*this.gun-6*shade
            +5*raiseGun*(1-present)+31*inspect+14*pocket-12*raise+6*bite-13*tiltCup
            +4*wave*pulse(age,6,9,12,16)+1.4*chew-10*clean*cos(wipeAngle(age))+cue.nod*expressive;
        neckRoll=1.2*drift-3.4-6*this.smile+6*this.phone-2*this.tilt+3*this.angry+10*fall
            +6*away-4*answer+4*listen-5*closing-.62*bank+2.5*shade+cue.roll*expressive;
        // A quick closure, then a slower release. Vary the interval without
        // a per-frame random source so the menu and the actor blink together.
        double eyelid=time%283;
        double blinkCycle=max(pulse(eyelid,29,30.4,30.75,33.2),
            max(pulse(eyelid,135,136.45,136.7,139.4),pulse(eyelid,213,214.2,214.65,216.8)));
        blink=max(max(fall*.91,cue.blink),blinkCycle*(1-this.surprise));
        gaze=max(-9,min(9,neckYaw*.17+drift+2*eyes));
        lookDown=4*eyes+3*glance+2*pocket;
        chin=new P(-13*this.gun+3*chew,1490+breath-9*this.angry+3*tiltCup,28+this.reach*46+23*this.angry);
        // One rigid prop drives both hands. The near crust / rim meets the animated
        // lip even during a nod or a turn, then returns to the jacket pocket.
        propPitch=eating?8*raise-3*bite:drinking?-4*sip-31*tiltCup:0;
        propYaw=eating?-12*raise*(1-bite):0;
        prop=carriedObject();
    }

    private void pose(){
        m.push();m.scale(.001,.001,.001);
        if(!portrait)legs();
        m.push();m.move(0,hipY,hipZ);m.rz(bank);m.rx(lean);m.ry(twist);
        m.scale(1,1-.104*seat,1);m.move(0,-856,0);
        jacket();
        if(seat>.82)seatBelt();
        m.push();at(chin);m.ry(neckYaw);m.rx(neckPitch);m.rz(neckRoll);
        face();
        m.pop();
        arm(-1);
        arm(1);
        if(carry>.001)drawObject();
        m.pop();
        m.pop();
    }

    private void at(P p){m.move(p.x,p.y,p.z);}
    private P headWorld(P p){return chin.add(p.rz(neckRoll).rx(neckPitch).ry(neckYaw));}
    private void b(double x,double y,double z,double w,double h,double d,int c){
        m.box(x,y,z,w,h,d,c);
    }
    private void q(P a,P b,P c,P d,int color){
        m.quad(a.x,a.y,a.z,b.x,b.y,b.z,c.x,c.y,c.z,d.x,d.y,d.z,color);
    }
    private void bar(double x0,double y0,double z0,double x1,double y1,double z1,
                     double width,double depth,int color){
        double dx=x1-x0,dy=y1-y0,dz=z1-z0;
        double l=sqrt(dx*dx+dy*dy+dz*dz);
        if(l<.01)return;
        m.push();
        m.move((x0+x1)*.5,(y0+y1)*.5,(z0+z1)*.5);
        m.ry(toDegrees(atan2(dx,dz)));m.rx(-toDegrees(asin(dy/l)));
        b(0,0,0,width,depth,l+1,color);
        m.pop();
    }

    /** Twelve-sided sections with a broad front plane for expressive, blocky features. */
    private static P[] ring(double y,double r,double front,double back,double flat){
        double z=front-back;
        return new P[]{
            new P(-r*flat,y,front),new P(r*flat,y,front),
            new P(.876*r,y,front-z*.105),new P(r,y,front-z*.31),
            new P(r,y,back+z*.32),new P(.84*r,y,back+z*.115),
            new P(.52*r,y,back),new P(-.52*r,y,back),
            new P(-.84*r,y,back+z*.115),new P(-r,y,back+z*.32),
            new P(-r,y,front-z*.31),new P(-.876*r,y,front-z*.105)};
    }
    private void skin(P[] bottom,P[] top,int c){
        for(int i=0;i<bottom.length;i++){
            int next=(i+1)%bottom.length;
            q(bottom[i],bottom[next],top[next],top[i],c);
        }
    }
    private void lid(P[] v,int c,boolean top){
        for(int i=1;i<v.length-1;i+=2){
            int k=min(i+2,v.length-1);
            if(top)q(v[0],v[i],v[i+1],v[k],c);
            else q(v[k],v[i+1],v[i],v[0],c);
        }
    }
    // Immutable sections. Scale vertices straight into the mesh for sleeves,
    // wrists, trousers etc. No point objects or arrays per tapered section.
    private static final P[] UNIT=ring(0,.5,.5,-.5,.68);
    private void cap(double y,double width,double depth,int c,boolean top){
        m.push();m.move(0,y,0);m.scale(width,1,depth);
        lid(UNIT,c,top);
        m.pop();
    }
    private void cut(double bottom,double top,double widthB,double widthT,double depthB,
                     double depthT,int c){
        for(int i=0;i<UNIT.length;i++){
            P a=UNIT[i],b=UNIT[(i+1)%UNIT.length];
            m.quad(a.x*widthB,bottom,a.z*depthB,b.x*widthB,bottom,b.z*depthB,
                   b.x*widthT,top,b.z*depthT,a.x*widthT,top,a.z*depthT,c);
        }
        cap(bottom,widthB,depthB,c,false);
        cap(top,widthT,depthT,c,true);
    }
    private static final class Shape {
        static final P[] base=ring(1,81,143,-64,.61);
        static final P[] jaw=ring(25,114,164,-107,.58);
        static final P[] beard=ring(61,140,159,-123,.63);
        static final P[] lip=ring(102,148,162,-139,.64);
        static final P[] mid=ring(145,157,154,-153,.66);
        static final P[] cheek=ring(180,164,154,-164,.69);
        static final P[] sockets=ring(217,167,145,-174,.69);
        static final P[] brow=ring(256,170,156,-176,.65);
        static final P[] temple=ring(296,170,155,-170,.62);
        static final P[] forehead=ring(350,160,142,-162,.56);
        static final P[] crown=ring(396,131,113,-140,.53);
        static final P[] cap=ring(430,92,76,-95,.46);
        static final P[] dome=ring(444,45,38,-57,.44);
        static final P[] n0=ring(126,21,181,143,.62);
        static final P[] n1=ring(145,30,217,142,.56);
        static final P[] n2=ring(163,24,213,143,.66);
        static final P[] n3=ring(208,17,182,140,.68);
        static final P[] n4=ring(245,22,166,140,.65);
        static final P[] waist=ring(862,209,127,-129,.79);
        static final P[] rib=ring(919,218,139,-139,.78);
        static final P[] zip=ring(1130,224,145,-145,.78);
        static final P[] chest=ring(1290,260,158,-151,.78);
        static final P[] yoke=ring(1391,263,147,-127,.73);
        static final P[] top=ring(1437,183,118,-101,.77);
    }

    // Only the narrow strip between rigid jaw and upper lip deforms during speech.
    private void cheekStrip(){
        if(opening==0){skin(Shape.beard,Shape.lip,0xa5765d);return;}
        double angle=toRadians(5.5*opening),s=sin(angle),c=cos(angle);
        int n=Shape.beard.length;
        P a=Shape.beard[n-1];
        double y=154+(a.y-154)*c-(a.z+53)*s,z=-53+(a.y-154)*s+(a.z+53)*c;
        for(int i=0;i<n;i++){
            P b=Shape.beard[i],u=Shape.lip[i],v=Shape.lip[(i+n-1)%n];
            double by=154+(b.y-154)*c-(b.z+53)*s,bz=-53+(b.y-154)*s+(b.z+53)*c;
            m.quad(a.x,y,z,b.x,by,bz,u.x,u.y,u.z,v.x,v.y,v.z,0xa5765d);
            a=b;y=by;z=bz;
        }
    }
    private void lowerJaw(){
        m.push();m.move(0,154,-53);m.rx(5.5*opening);m.move(0,-154,53);
    }

    private void face(){
        lowerJaw();
        lid(Shape.base,0x563e34,false);
        skin(Shape.base,Shape.jaw,0x624a3d);
        skin(Shape.jaw,Shape.beard,0x876453);
        m.pop();
        cheekStrip();
        skin(Shape.lip,Shape.mid,0xb98565);
        skin(Shape.mid,Shape.cheek,SKIN);
        skin(Shape.cheek,Shape.sockets,0xb27b58);
        skin(Shape.sockets,Shape.brow,0xc18964);
        skin(Shape.brow,Shape.temple,0xd39872);
        skin(Shape.temple,Shape.forehead,0xdba37c);
        skin(Shape.forehead,Shape.crown,0xd9a078);
        skin(Shape.crown,Shape.cap,0xd69e78);
        skin(Shape.cap,Shape.dome,0xdba882);lid(Shape.dome,0xe2ad85,true);

        if(near){
            // A small angular reflection off the close shave, broken by the temple.
            m.push();m.move(-52,363,134);m.rx(-31);
            b(0,0,2,19,17,3,0xe2af88);
            b(17,8,1.5,8,9,3,0xe7b994);m.pop();
            double crease=287+surprise*9-3*angry;
            bar(-67,crease-4,157,-21,crease,157,2,2,0xbc825d);
            bar(-21,crease,157,30,crease+2,157,3,2,0xbb825d);
            bar(31,crease+2,157,75,crease+1,157,2,2,0xbf8460);
            bar(-42,crease+13,157,48,crease+15,156,2,2,0xcc916b);
        }
        for(int s:SIDES){
            // Ears, tragus, ridge of cheek and the edge of the beard.
            b(s*169,176,-4,36,82,42,0xba7c5c);
            if(!near){
                if(reveal||tilt>.1)b(s*66,205,158,56,max(3,18*(1-blink)),9,0x684639);
                bar(s*27,234-6*angry,171,s*100,243+13*surprise,161,10,12,0x634534);
                continue;
            }
            b(s*175,199,-4,31,45,40,SKIN);
            b(s*181,182,10,15,45,24,SHADOW);
            b(s*187,185,7,6,29,18,0x77442f);
            b(s*189,202,4,4,8,26,0xcd8c68);
            b(s*189,180,15,7,11,12,0xd18c66);
            b(s*172,177,23,13,16,6,0xc68565);
            b(s*172,143,3,23,23,27,0xd09169);
            bar(s*156,141,28,s*142,75,14,7,16,0x97644c);
            bar(s*149,126,59,s*137,77,52,5,13,0x9c6a51);
            bar(s*99,182,155,s*138,192,129,9,10,0xcf9870);
            bar(s*104,168,152,s*133,157,131,5,6,0xad7557);
            bar(s*95,129,159,s*125,108,134,9,7,0xa46b51);
            eye(s);
        }
        // Furrow between the eyebrows and long, slightly crooked bridge.
        bar(-15,249,159,-24-5*angry,274+3*angry,157,4+angry,4,0x965e46);
        bar(11,249,159,18+3*angry,271,158,4,3,0xae7350);
        skin(Shape.n0,Shape.n1,0x9a6249);skin(Shape.n1,Shape.n2,0xd5946f);skin(Shape.n2,Shape.n3,0xd89a73);
        skin(Shape.n3,Shape.n4,0xc48b66);lid(Shape.n0,0x86563d,false);lid(Shape.n4,SKIN,true);
        b(-5,153,216,16,10,5,BONE);
        for(int s:SIDES){
            b(s*27,143,176,27,20,34,0xbc7c58);
            b(s*27,136,188,16,6,13,0x5c362a);
            if(!far){
                bar(s*37,139,168,s*62,105+5*smile-7*angry,167,5,4,0x976048);
                bar(s*37,145,166,s*67,108+5*smile-7*angry,165,3,3,0xe09a75);
                bar(s*8,124,165,s*19,113,166,5,6,SHADOW);
            }
        }
        mouth();
        if(!reveal)aviators();
    }
    private void eye(int s){
        double arch=surprise*(s==1?1:.73)+smile*(s==1?1.12:.08)+(s==1?.16:0);
        double squint=.55*tilt+.45*smile+.61*angry;
        double lid=217+surprise*11-squint*3.5-blink*14;
        double iris=s*65+gaze,eyeY=206-lookDown*(1-blink);
        b(s*70,208,148,87,38,12,0x956043);
        b(s*70,204,154,75,23+surprise*10,7,0x694433);
        if(blink<.83){
            double span=(19+surprise*14-3*squint)*(1-blink);
            b(s*69,206,159,63,span,6,0xddd0b6);
            b(s*68,208,160,49,span+2,6,0xe0d4be);
            b(iris,eyeY,163,24,min(span+4,25),5,0x325052);
            b(iris,eyeY,165,18,min(span+3,23),4,0x598381);
            b(iris,eyeY+1,167,12,min(span,18),4,0x152428);
            if(span>7)b(iris-5,eyeY+2+surprise*4,170,5,4,3,0xc4e4dc);
        }
        // Upward sweep at the outside corner, the inner edge nearly touches the bridge.
        bar(s*33,lid-6+blink*6-2*angry,166,s*98,lid+4-blink*3,166,10,6,0x63402f);
        bar(s*33,lid+2+blink*6-2*angry,165,s*99,lid+12-blink*3,165,14,11,0xab704f);
        bar(s*36,198+squint*2-4*surprise,162,s*98,197+squint*2-5*surprise,162,15,7,0x8d573f);
        bar(s*46,188,158,s*91,185,158,4,5,0x965d46);
        bar(s*90,185,158,s*116,194,153,4,5,SHADOW);
        bar(s*100,206,156,s*122,209,151,3,4,0x89563c);
        double f=230+14*arch-5*tilt-8*angry;
        double k=241+21*arch+3*angry;
        bar(s*19,f+3,160,s*92,k+4,157,30,23,0xba7f56);
        bar(s*23,f,174,s*91,k,171,10,12,0x644333);
        bar(s*25,f-2,177,s*68,k-7,175,9,9,0x51372b);
        bar(s*89,k,169,s*121,k-8,144,10,9,0x76513b);
        if(s==1){
            // A pale break in his left eyebrow, visible when he peers over the rims.
            bar(92,k+15,168,89,k+4,173,4,4,0x9a634d);
            bar(90,k+8,177,81,k-8,179,4,4,0xe1ad86);
            bar(81,k-8,177,77,k-15,173,3,3,0xbf8866);
        }
    }
    private void mouth(){
        double a=smile*9,bias=smile*22;
        double low=85-20*opening+2*angry,depth=172-4*opening;
        // The characteristic downturned corners, with an asymmetric smirk.
        for(int s:SIDES){
            double lipEnd=87+(s>0?bias:a*.35)-angry*(s>0?11:7);
            if(near){
                bar(s*4,109+a*.3,169,s*45,101+a*.4,167,9,9,0x875745);
                bar(0,94,172,s*32,93+a*.3,173,12,11,0xab6956);
            }
            bar(s*32,93+a*.3,173,s*56,lipEnd,168,10,8,0x965447);
            bar(0,92+a*.3,179,s*30,91+a*.4,179,6,5,0x59322b);
            bar(s*30,91+a*.4,179,s*58,lipEnd-1,174,5,6,0x56342a);
            if(near){
                bar(s*60,lipEnd+4,168,s*64,lipEnd-6,168,5,6,0x86513d);
                bar(s*69,lipEnd+11,162,s*78,lipEnd-14,163,4,7,0x855a45);
            }
            if(opening>0){
                P bottom=new P(0,low+1,depth+1);
                P side=new P(s*26,low+3,depth+1);
                P corner=new P(s*57,lipEnd-1,172);
                P mid=new P(s*31,91+a*.4,177);
                P top=new P(0,92+a*.3,177);
                if(s>0){
                    q(bottom,side,mid,top,0x462526);
                    q(side,corner,mid,side,0x572d29);
                }else{
                    q(side,bottom,top,mid,0x462526);
                    q(corner,side,mid,corner,0x572d29);
                }
                bar(s*23,low+1,depth,s*55,lipEnd-2,169,8,7,0x9f6251);
            }
            lowerJaw();
            if(near){
                bar(s*71,66,163,s*111,81,144,11,12,0x88624d);
                bar(s*85,42,154,s*122,65,136,10,12,0x745342);
            }
            if(fine)for(int i=0;i<32;i++){
                double x=(i*43+i*i*9+7*s+110)%105,y=25+(i*29+3*s+31+i*i/4)%43;
                if(x>75)y+=19;
                double z=164-min(36,y-25)*.14+max(0,y-61)*.073;
                double rim=65+min(36,y-25)*.64+max(0,y-61)*.15;
                z-=max(0,x-rim)*.85;
                // A fleck hugs the chin instead of six faces on a 3 mm box.
                double left=s*x-2,right=left+3+(i%3),top=y+4+(i%2);
                m.quad(left,y,z+3,right,y,z+3,right,top,z+2,left,top,z+2,
                       (i&1)==0?0x644431:0x956a53);
            }
            m.pop();
            if(fine)for(int i=0;i<6;i++)b(s*(12+6*i),111-i*1.6,173,3,5,3,0x72513f);
        }
        if(opening>.17){
            double teeth=min(6,(opening-.17)*14);
            b(0,90+a*.3-teeth*.5,178,49,teeth,3,0xd8bc9d);
        }
        b(1,low,depth,54,9,10,0xc27f69);
        b(-7,low-2,depth+6,27,4,3,0xd09478);
        lowerJaw();
        b(-2,72,164,38,7,6,STUBBLE);
        b(2,56,162,44,12,8,0x9c6f58);
        b(-1,46,167,13,9,3,0x6d4d40);
        m.pop();
    }

    private static final int[][] LENS={{11,19},{23,-16},{52,-43},{82,-51},{109,-47},
        {127,-31},{134,2},{130,30},{115,43},{78,48},{40,44},{19,36}};
    private void aviators(){
        m.push();m.move(0,203-tilt*60,201+tilt*31);m.rx(tilt*8);
        bar(-21,32,1,21,32,1,5,5,0x8a8071);
        bar(-21,16,7,0,22,8,6,6,0x756957);
        bar(0,22,8,21,16,7,6,6,0x756957);
        for(int s:SIDES){
            m.push();m.ry(s*12);
            for(int i=0;i<LENS.length;i++){
                int[] u=LENS[i],v=LENS[(i+1)%LENS.length];
                int[] a=s>0?u:v,b=s>0?v:u;
                int shade=i>=6?0x101b23:i==0||i==5?0x0d151e:0x0a1018;
                m.quad(72*s,0,1,a[0]*s,a[1],0,b[0]*s,b[1],0,72*s,0,1,shade);
                if(near)bar(a[0]*s,a[1],0,b[0]*s,b[1],0,4.6,4.6,i>6?0x92816d:0x443f3a);
            }
            // The sweep is shared between both lenses, independent of the frame.
            double reflect=s*78-max(-23,min(23,neckYaw*.53));
            double height=29-max(-6,min(13,neckPitch*.55+tilt*6));
            bar(s*32,height-1,3,s*74,height+7,4,5,6,0x374b56);
            bar(s*74,height+7,4,s*111,height+1,3,5,6,0x263e49);
            b(reflect,height-1,5,13,14,4,0x546d79);
            b(reflect-4,height-12,4,6,11,3,0x344c5a);
            b(reflect+8,height-4,5,4,13,3,0x78888b);
            b(reflect-4,height+3,8,7,4,3,0xb4bbb1);
            bar(s*54,-31,3,s*79,-39,3,4,4,0x232e36);
            if(flash>0){
                m.glow(true);
                b(s*55,-11,6,16*flash,14*flash,5,0xffcb65);
                b(s*68,-7,7,5*flash,8*flash,4,0xff8a31);
                m.glow(false);
            }
            b(s*133,23,1,17,10,12,0x73684e);
            m.pop();
        }
        m.pop();
        for(int s:SIDES){
            bar(s*132,226-60*tilt,173+tilt*31,s*164,223-46*tilt,125+tilt*16,6,7,0x564f46);
            bar(s*164,223-46*tilt,125+tilt*16,s*178,225,2,7,6,0x403931);
            bar(s*178,225,2,s*176,212,-19,8,8,0x2b2a2a);
            bar(s*176,212,-19,s*167,188,-25,7,8,0x2b2a2a);
        }
    }

    // The driver's left shoulder is on the door side. Feed the belt from
    // there into the inboard catch once he clears the bolster, reverse on exit.
    private void seatBelt(){
        double fed=ease(seat,.82,.998);
        double x=234,y=1457,z=119;
        for(int i=1;i<=8;i++){
            double t=fed*i/8;
            double u=234-492*t,v=1457-533*t;
            double w=119+79*sin(PI*t)+22*t+21*sin(2*PI*t);
            // Width across the diagonal, with a woven highlight on the outer edge.
            m.quad(x-19,y+17,z,u-19,v+17,w,u+19,v-17,w,x+19,y-17,z,0x15191e);
            m.quad(x-18,y+16,z+1,u-18,v+16,w+1,u-15,v+13,w+1,x-15,y+13,z+1,0x3a424a);
            x=u;y=v;z=w;
        }
        m.push();m.move(x,y,z);m.rz(-42);
        b(0,0,0,49,32,14,0x6a7377);
        b(0,4,8,39,9,5,BLACK);
        if(fed>.97){
            b(0,-29,-6,57,51,42,BLACK);
            b(0,-13,15,37,11,7,0xb44032);
        }
        m.pop();
    }

    private void jacket(){
        // Fitted waist, two raised breast pockets, shoulder seams and hand-warmer pockets.
        m.push();m.move(0,breath*.35,0);
        skin(Shape.waist,Shape.rib,BLACK);lid(Shape.waist,BLACK,false);
        skin(Shape.rib,Shape.zip,LEATHER);skin(Shape.zip,Shape.chest,0x1d2630);
        skin(Shape.chest,Shape.yoke,0x28323b);skin(Shape.yoke,Shape.top,0x394550);
        lid(Shape.top,BLACK,true);
        m.push();m.move(0,1434,0);cut(-35,124,224,192,209,178,0xa96d4d);m.pop();
        b(0,876,128,334,13,8,0x36404a);
        b(0,884,131,313,3,7,0x49535e);
        b(0,885,-133,218,8,6,0x384652);
        b(0,1387,-129,266,10,8,0x192331);
        b(0,1380,-132,263,4,8,THREAD);
        b(0,1302,-150,264,13,11,0x202c36);
        b(0,1295,-153,258,4,8,0x4a5560);
        b(0,1079,-144,6,317,5,0x1e2732);
        // Dark tee behind the open zipper. V-shaped collar rises behind the jaw.
        q(new P(-15,1138,156),new P(15,1138,156),new P(110,1280,167),new P(-110,1280,167),TEE);
        q(new P(-110,1280,167),new P(110,1280,167),new P(140,1428,136),new P(-140,1428,136),TEE);
        b(0,1448,-107,282,92,55,0x1d2630);
        b(0,1494,-109,292,22,57,0x384553);
        b(0,1390,148,183,14,9,0x0f141f);
        double dogTagX=1-13*walk-23*strike+12*fall;
        double dogTagZ=182+49*fall+4*abs(walk)+18*strike;
        for(int s:SIDES){
            double pull=s<0?cuff:0;
            m.push();m.move(151*s-13*pull,1449+14*pull,5+18*pull);m.rz(-14*s+9*pull);m.ry(-7*s);
            b(0,0,0,53,113,220,0x1e2a35);
            b(0,54,0,56,11,223,0x46525b);
            b(s*25,-2,31,9,98,21,0x36414c);
            b(0,3,110,52,93,13,0x2d3b47);
            m.pop();
            bar(151*s-13*pull,1462+14*pull,116+18*pull,100*s-12*pull,1302+14*pull,171+22*pull,44,21,BLACK);
            bar(144*s-13*pull,1439+14*pull,130+18*pull,99*s-12*pull,1302+14*pull,183+22*pull,16,6,0x46525c);
            bar(102*s-12*pull,1305+14*pull,179+22*pull,11*s,1145,161,13,11,0x43515b);
            bar(97*s-12*pull,1295+14*pull,187+22*pull,11*s,1145,169,3.8,5,0xaab4b1);
            bar(97*s-12*pull,1295+14*pull,187+22*pull,140*s-13*pull,1439+14*pull,147+18*pull,4,5,0x758087);
            bar(151*s,1395,142,239*s,1373,128,17,26,0x1d2730);
            bar(164*s,1398,151,228*s,1381,134,7,9,TRIM);
            if(near){
                bar(160*s,1381,151,200*s,1369,147,3,5,THREAD);
                bar(167*s,1402,151,189*s,1396,147,4,6,0x879193);
                bar(218*s,1367,141,235*s,1333,136,9,8,0x596573);
                bar(182*s,1330,156,217*s,1341,145,5,7,0x424e5b);
                b(181*s,1357,151,49,12,8,0x414d58);
                b(144*s,1338,155,33,5,10,0x46505a);
            }
            m.push();m.move(s*165,1258,162);m.rz(-s*5);
            b(0,-29,-3,119,76,15,0x212933);
            b(0,-20,5,117,53,6,0x29343e);
            b(0,0,9,123,27,11,0x111823);
            b(0,8,16,109,9,5,0x445260);
            b(31*s,9,20,37,4,4,0x6e7c85);
            b(0,-3,18,104,4,4,0x6a7377);
            b(46*s,-12,22,11,21,8,0x9ca6a6);
            b(46*s,-13,27,5,9,3,0x32353a);
            b(0,-62,3,111,8,9,0x19222d);m.pop();
            if(near){
                bar(219*s,1315,126,207*s,1266,142,7,7,0x54606b);
                bar(209*s,1299,143,214*s,1325,136,9,7,0x3a4b57);
                bar(185*s,1082,135,110*s,948,145,27,17,0x101822);
                bar(187*s,1084,144,114*s,948,155,7,6,0x61707c);
                bar(194*s,1073,136,128*s,945,151,5,4,0x424e5b);
                b(181*s,1068,151,9,24,7,0xa1a3a0);
                // Highlights terminate in the bent seam rather than wrapping around the whole torso.
                bar(198*s,1195,148,88*s,1132,149,20,9,0x19252c);
                bar(187*s,1195,157,117*s,1146,152,8,6,0x43505c);
                bar(172*s,1112,145,72*s,1130,149,10,9,0x38454f);
                bar(99*s,1125,151,40*s,1134,154,6,7,0x52606c);
                bar(143*s,1068,144,61*s,1098,150,13,8,0x111921);
                bar(152*s,1008,144,51*s,1071,146,11,7,0x394653);
                bar(127*s,957,141,52*s,1024,141,12,8,BLACK);
                bar(147*s,944,144,89*s,980,147,8,7,0x485360);
                bar(93*s,928,144,58*s,939,146,7,5,0x505c67);
                // The rear seams turn at the edges of the broad back panel.
                bar(134*s,1386,-128,220*s,1360,-94,13,9,0x1c2732);
                bar(131*s,1302,-150,213*s,1293,-118,13,11,0x202c36);
                bar(129*s,1295,-153,211*s,1287,-121,9,4,0x4a5560);
                bar(132*s,1288,-151,115*s,949,-140,8,8,0x151f2a);
                bar(188*s,1272,-126,131*s,1170,-142,14,10,0x37434d);
                bar(168*s,1214,-130,125*s,1190,-147,10,7,0x1b2531);
                bar(125*s,1190,-147,83*s,1166,-147,8,7,0x1b2531);
                bar(163*s,969,-118,116*s,907,-135,17,10,0x344352);
                bar(114*s,969,-140,57*s,946,-142,10,10,0x3e4955);
                bar(95*s,937,-140,34*s,928,-140,8,11,0x1b2531);
            }
            // Chain segments and dog tag follow the front plane of the jacket.
            bar(94*s,1435,143,74*s,1372,164,5,5,0xc0ad8e);
            bar(74*s,1372,164,dogTagX+8*s,1254,dogTagZ,4.2,5,0xcfc1a6);
            bar(87*s,1411,151,61*s,1379,160,6,7,0xbb8345);
            bar(61*s,1379,160,0,1369,161,6,6,GOLD);
            b(31*s,1374,165,9,5,4,EDGE);
            if(fine)for(int i=1;i<6;i++){
                double f=i/6.;
                b(s*(74-66*f)+dogTagX*f,1372-118*f,165+(dogTagZ-164)*f,6,7,4,METAL);
            }
        }
        m.push();m.move(dogTagX,1233,dogTagZ);m.rz(-6+breath*.28+dogTagX*.26);m.rx(-24*fall);
        b(0,24,1,16,15,7,0xbcb19a);
        b(0,0,1,34,44,8,METAL);
        b(-5,5,6,19,29,4,0xe7d8b8);
        b(4,-11,6,19,3,3,0x76807c);m.pop();
        bar(0,866,139,0,1144,153,29,17,DARK);
        bar(0,866,149,0,1144,165,8,6,0x73808a);
        if(fine)for(int i=0;i<15;i++)b(0,889+16*i,151+.95*i,12,4,6,0x9ca7aa);
        b(0,1139,170,22,19,8,0x979e9a);
        m.push();m.move(0,1131,172);m.rx(-50*cuff);m.rz(28*cuff);
        b(0,-14,0,13,26,9,METAL);b(1,-20,5,6,11,3,0x30353b);m.pop();
        m.pop();
    }

    /** Frame with local -Y pointing at the next joint, local X across the sleeve. */
    private double bone(P start,P end){
        P d=end.sub(start);double length=max(.001,d.len());
        m.push();at(start);
        m.rz(toDegrees(atan2(d.x,-d.y)));m.rx(-toDegrees(asin(d.z/length)));
        return length;
    }

    // Keep the outside seam pointing outwards as the thigh rolls from vertical to horizontal.
    private double trouser(P start,P end){
        P d=end.sub(start);double length=max(.001,d.len());
        m.push();at(start);
        m.rx(-toDegrees(atan2(d.z,-d.y)));m.rz(toDegrees(asin(d.x/length)));
        return length;
    }

    // Closed leather on the right hip conceals the sidearm until the palm wraps
    // over the grip. The flap pivots back instead of scaling up a gun in the air.
    private void holster(){
        m.push();m.move(-245,hipY-14,70);
        b(23,26,0,45,95,119,0x151b26);
        b(0,-29,0,79,124,111,0x141920);
        b(-4,-88,0,75,14,106,0x262b31);
        b(-39,-28,0,7,111,101,0x282e37);
        b(-43,-32,45,3,106,4,0x585453);
        b(-44,21,0,4,9,92,0x3e4148);
        b(0,27,51,74,14,9,0x454954);
        m.move(12,33,-53);m.rx(-109*ease(gun,.08,.28));
        b(-10,6,47,83,15,106,0x242830);
        b(-52,-5,50,12,43,33,0x171b22);
        b(-60,-17,50,4,10,10,0x837566);
        m.pop();
    }

    private void legs(){
        m.push();m.move(0,hipY-856,hipZ-8);cut(758,907,406,416,239,247,0x334b66);
        b(0,825,110,47,83,10,SEAM);
        b(16,820,116,5,71,7,0x926f48);
        m.pop();
        if(seat+fall<.01)holster();
        boolean stitched=near&&seat<.999;
        for(int s:SIDES){
            double step=measured?0:-s*walk;
            double lift=max(0,-s*swing);
            P hip=new P(109*s,hipY,hipZ-3);
            double fold=4*fall*(1-fall);
            P ankle=new P(162*s+s*(strike*49+gun*36-(53+37*gun)*stepX),102+max(0,step)*26+max(0,-step)*24+53*lift,
                          202*step+s*(39+75*strike+39*gun-174*stepZ)+(s==1?85:0)*shove)
                .mix(s<0?new P(-175,102,-75):new P(154,102,168),rest)
                .mix(new P(s*115,563,485+s*19),seat)
                .add(new P(0,(s<0?144:-72)*crossing,0))
                .mix(s<0?new P(-183,226,-361):new P(202,102,205),fall);
            P knee=new P(140*s-59*s*stepX,459+max(0,step)*31-dip*.47+44*lift,
                        106*step+31+abs(step)*46+dip*1.52-86*s*stepZ+36*lift+(s==1?67:0)*rest)
                .mix(new P(s*136,903,358),seat)
                .mix(s<0?new P(-188,103,7):new P(217,476,228),fall)
                .add(new P(0,(s<0?61:-42)*crossing,66*fold+46*crossing));
            double len=trouser(hip,knee);
            cut(-len-14,6,162,210,187,234,JEAN);
            if(stitched){
                b(s*88,-94,32,8,119,12,0x4f7593);
                b(0,-45,116,135,6,5,0x6991a8);
                b(-28*s,-112,110,69,55,9,0x557799);
                b(s*47,-94,109,52,31,9,0x5c82a0);
                bar(-61*s,-89,113,57*s,-60,114,10,9,SEAM);
                bar(-59*s,-94,114,28*s,-77,114,7,6,WORN);
                bar(56*s,-141,107,9*s,-180,107,9,7,0x6786a2);
                bar(11*s,-185,103,-39*s,-308,99,15,7,0x547899);
                bar(s*103,-14,-13,s*80,-len,1,8,6,SEAM);
                bar(s*104,-13,-5,s*81,-len,9,3,5,0x9b7c54);
                bar(s*22,-305,99,-44*s,-327,98,13,6,WORN);
                b(0,-len+38,95,113,29,8,WORN);
                b(0,-144,-109,109,91,13,0x3c5a77);
                b(0,-104,-116,116,10,9,SEAM);
                b(0,-112,-117,105,4,8,0x827364);
                bar(-49,-145,-116,0,-166,-116,6,6,SEAM);
                bar(49,-145,-116,0,-166,-116,6,6,SEAM);
            }
            m.pop();
            double shin=trouser(knee,ankle);
            cut(-shin+3,13,149,168,173,195,0x3c6080);
            b(0,1,90,137,42,26,WORN);
            if(stitched){
                bar(-72*s,-10,105,66*s,-49,100,16,11,SEAM);
                bar(-67*s,-17,106,32*s,-47,107,7,6,0x7192a9);
                bar(21*s,-50,95,-64*s,-89,94,15,9,0x365370);
                bar(34*s,-59,98,-29*s,-80,98,8,6,0x5e7d9a);
                b(14*s,-162,94,56,74,6,0x486d8c);
                b(-18*s,-186,93,15,51,3,0x547a98);
                bar(s*84,0,4,s*74,-shin+8,7,6,6,SEAM);
                bar(-61*s,-shin+83,87,53*s,-shin+56,90,13,9,SEAM);
                bar(-39*s,-shin+83,94,49*s,-shin+64,94,7,7,0x58819f);
                bar(58*s,-shin+46,91,8*s,-shin+29,90,13,10,0x527596);
                b(0,-shin+16,3,168,33,192,SEAM);
                b(0,-shin+11,101,142,6,7,0x8e7962);
            }
            m.pop();

            // Cloth folds over both ends of a bent knee instead of leaving a notch.
            if(fall+seat>.001){
                m.push();at(knee);
                double bend=(atan2(knee.z-hip.z,hip.y-knee.y)+atan2(ankle.z-knee.z,knee.y-ankle.y))*.5;
                m.rx(-toDegrees(bend));
                double stretch=min(1,(seat+fall)*2);
                var lo=ring(-83,74,63*stretch,-61,.62);
                var mid=ring(1,85,101*stretch,-87,.65);
                var top=ring(79,75,68*stretch,-57,.64);
                skin(lo,mid,JEAN);skin(mid,top,0x54789a);
                bar(-53*s,5,100*stretch,38*s,12,97*stretch,8,7,WORN);
                m.pop();
            }

            m.push();at(ankle);m.ry(12*s*(1-seat)-5*stepX);m.rx(-7*step+(s<0?57*fall:0)-8*seat+7*lift);
            b(0,-78,51,171,24,287,0x151619);
            b(0,-90,-37,167,24,104,0x131519);
            b(0,-94,122,162,13,147,0x15171b);
            b(0,-75,197,143,20,16,0x181a1d);
            b(0,-59,57,170,9,284,0x524135);
            b(0,-35,31,167,68,227,0x191c20);
            b(0,-39,149,162,37,96,0x242930);
            b(0,-48,199,139,23,13,0x181d22);
            if(!stitched){m.pop();continue;}
            b(0,-20,158,121,6,26,0x4c5155);
            b(-31,-16,164,28,5,13,0x777a74);
            b(0,-10,104,98,12,58,0x171b21);
            for(int i=0;i<3;i++)b(0,-5,98+i*12,68,6,6,0x454749);
            m.pop();
        }
    }

    /** Inverse torso transform for contacts fixed to the car, ground or raised knee. */
    private P contact(P point){
        P p=point.sub(new P(0,hipY,hipZ)).rz(-bank).rx(-lean).ry(-twist);
        return new P(p.x,p.y/(1-.104*seat)+856,p.z);
    }

    // Both hands reference one gun frame. Pull in the right hand while the left
    // breaks away to the belt, seats a fresh magazine and returns under the grip.
    private P gunHand(boolean right){
        P sight=new P(-76+3*swing,1474+36*kick+breath*.36,75)
            .add(new P(0,0,588-53*kick).rx(-altitude));
        P aim=sight.mix(new P(-156+15*swing,1127+breath*1.4-dip*.43,415+9*stepZ),lower)
                .mix(new P(-312,1137-36*shove,292),brace)
                .mix(new P(-116,1259+17*insert,382-16*charge),loading);
        P palm=new P(-268,hipY+74,13)
                .mix(new P(-312,hipY+278,144),raiseGun).mix(aim,present);
        if(right)return contact(palm);
        P support=new P(67,-39,-25).mix(new P(23,-213+96*insert,6),loading)
                .mix(new P(49,42,29),charge)
                .rz(muzzleRoll).rx(muzzlePitch).ry(muzzleYaw);
        P hand=new P(178,1151,233).mix(palm.add(support),ease(gun,.53,.94))
            .mix(new P(255,903,202),fetch)
            .mix(new P(155-44*shove,1316+43*shove,368+406*shove),brace);
        return contact(hand);
    }

    private static double wipeAngle(double age){
        return (age-22)*.285+.19*sin((age-22)*.16);
    }

    private P onGlass(double at){
        double a=wipeAngle(at);
        // The driver mirror occupies the front corner. Keep the cloth inside the rubber seal.
        P p=new P(-.876,1.565+.125*cos(a)+.03*sin(a*.47),-.302+.195*sin(a));
        return contact(p.sub(new P(job.x,job.y,job.z)).ry(-job.yaw).mul(1000));
    }

    private P carriedObject(){
        if(pocket<=0)return null;
        P start=new P(-174,1005,174);
        return switch(job.task){
            case EAT->start.mix(new P(-19,1237+breath*1.6,381),raise)
                .mix(headWorld(new P(0,79,177)).sub(new P(0,0,-66).rx(propPitch)),bite);
            case DRINK->start.mix(new P(-86,1243+breath*1.2,396),raise)
                .mix(headWorld(new P(0,85,180)).sub(new P(0,93,-62).rx(propPitch)),sip);
            case CLEAN->start.mix(onGlass(job.age),clean);
            default->null;
        };
    }

    private P handle(boolean right){
        P offset=job.task==Task.EAT?new P(right?-101:103,-24,23):right?new P(-106,0,0):new P(81,-41,10);
        return offset.rx(propPitch).ry(propYaw);
    }

    private double holding(boolean right){
        if(job.task==Task.CLEAN)return 0;
        if(right)return pocket;
        return raise*(job.task==Task.DRINK?1-pulse(job.age,24,31,53,60):1);
    }

    private P occupiedHand(P hand,boolean right){
        if(wave>0&&right){
            P palm=new P(-481+69*hello,1661+20*hello,283+14*hello);
            return hand.mix(palm,wave).add(new P(-409,0,547).mul(wave*(1-wave)));
        }
        if(prop==null)return hand;
        if(job.task==Task.CLEAN){
            if(!right)return hand.mix(new P(246,995,157),clean);
            // Cloth and hand share the same plane even when the actor arrived a little off the mark.
            P away=new P(-56,-19,0).ry(-job.yaw).rz(-bank).rx(-lean).ry(-twist);
            return hand.mix(prop.add(new P(-25,-8,3).mix(away,clean)),pocket);
        }
        P hold=prop.add(handle(right));
        double amount=holding(right);
        return hand.mix(hold,amount).add(new P(right?-66:133,0,263).mul(amount*(1-amount)));
    }

    private void drawObject(){
        m.push();at(prop);
        if(carry<1&&job.task!=Task.CLEAN)at(handle(true).mul(1-carry));
        m.scale(carry,carry,carry);
        if(job.task==Task.CLEAN){
            m.ry(-twist);m.rx(-lean);m.rz(-bank);
            m.ry(IEEEremainder(90-job.yaw,360)*clean);
            m.rz(-8+13*sin(wipeAngle(job.age)-.9)*clean);
            cloth();
        }else{
            m.ry(propYaw);m.rx(propPitch);
            if(job.task==Task.DRINK)flask();else sandwich();
        }
        m.pop();
        if(job.task==Task.DRINK)steam();
        if(job.task==Task.EAT&&job.returning==0)crumbs();
    }

    // Bread and fillings share the stepped bite, visible on the near edge after the jaw closes.
    private void sandwich(){
        double bitten=ease(job.age,40,43);
        for(int i=-3;i<=3;i++){
            double x=i*27,corner=abs(i)==3?9:0;
            double cut=max(0,43-abs(i)*17)*bitten+corner;
            double z=(cut-corner)*.5,d=143-cut-corner;
            b(x,-25,z,27,19,d,0xb9682d);
            b(x,-19,z,27,10,d+1,0xf5c884);
            b(x,-10,z,27,8,d-3,0x6a8a32);
            b(x,0,z,27,12,d-2,0xa44939);
            b(x,9,z,27,7,d+4,0xffbb39);
            b(x,19,z,27,12,d+1,0xf4ca83);
            b(x,29-corner*.2,z,27,10,d,0xcc803b);
        }
        for(int i=0;i<8;i++){
            m.push();m.move(-73+(i*61)%147,35,-14+(i*23)%74);m.ry(i*37);
            b(0,0,0,4,3,11,0xfde5b3);m.pop();
        }
        b(-7,-8,73,157,8,11,0x8ba943);
        b(64,-2,74,31,9,7,0xde7e65);
        b(11,-1,74,48,9,8,0xd66c5a);
        // A folded paper sleeve supports the bottom. One piece of cheese hangs over it.
        b(0,-38,15,186,7,116,0xeee4c6);
        b(0,-29,75,179,25,6,0xe4d8b8);
        b(0,-25,79,178,4,3,0x996543);
        for(int s:SIDES){
            m.push();m.move(82*s,-17,52);m.rz(-18*s);
            b(0,0,0,20,38,64,0xd0c3a9);
            b(0,17,0,22,6,65,0xffefd1);m.pop();
        }
        m.push();m.move(-36,3,79);m.rx(29);m.rz(-12);
        b(0,0,0,39,7,27,0xf4ac2b);m.pop();
    }

    private void crumbs(){
        for(int i=0;i<4;i++){
            double t=job.age-42-i*1.27;
            if(t<=0||t>=8.5)continue;
            P origin=headWorld(new P(0,66,213));
            double size=(7+i)*(1-ease(t,6,8.5));
            b(origin.x+sin(7*i)*6*t,origin.y-6*t*t,origin.z+12*t,size,size*.8,size*.9,0xedbe6a);
        }
    }

    private void flask(){
        // Brushed steel lip and foot, insulated dark band and a copper snowflake badge.
        m.push();m.rx(-90);
        m.cyl(0,0,0,62,171,14,0x929eab);
        m.cyl(0,0,-83,64,12,14,0x495663);
        m.cyl(0,0,-72,64,11,14,0xc0cacd);
        m.cyl(0,0,0,64,104,14,0x273c44);
        m.cyl(0,0,-53,65,6,14,0xb47c43);
        m.cyl(0,0,53,65,6,14,0xdca25f);
        m.cyl(0,0,74,63,18,14,0xc2cbcf);
        m.cyl(0,0,86,66,15,14,0xf0f0d8);
        m.cyl(0,0,94,58,3,14,0x4c3525);
        m.cyl(0,0,96,50,2,14,0x714225);
        m.pop();
        m.push();m.move(0,0,64);
        for(int i=0;i<6;i++){
            m.rz(60);b(0,12,0,5,25,4,0xe5ae65);
            bar(0,12,0,7,18,0,4,4,0xe5ae65);
            bar(0,12,0,-7,18,0,4,4,0xe5ae65);
        }
        m.pop();
        b(-86,44,0,65,18,26,0x9ca9b3);
        b(-86,-44,0,65,18,26,0x838d98);
        b(-114,0,0,20,95,26,0x64707d);
    }

    private void steam(){
        double plume=raise*(1-.83*sip);
        if(plume<.05)return;
        P top=prop.add(new P(0,104,0).rx(propPitch));
        for(int i=0;i<3;i++){
            double t=(job.age*.057+i/3.)%1;
            int alpha=(int)(125*plume*sin(PI*t));
            if(alpha<4)continue;
            double x=top.x+(i-1)*23+16*sin(t*7+i),y=top.y+178*t,z=top.z+39*t;
            double w=9+19*t;
            int c=alpha<<24|0xdce9ee;
            bar(x,y,z,x+7,y+16,z,w,w*.69,c);
            bar(x+7,y+16,z,x-3,y+35,z+4,w*.85,w*.6,c);
        }
    }

    private void cloth(){
        b(0,0,0,193,142,24,0x3c7883);
        b(0,0,-11,185,133,9,0x5199a2);
        for(int i=-1;i<=1;i+=2){
            b(85*i,0,-13,7,137,8,0x9cc7c0);
            b(77*i,0,-13,4,137,7,0x255365);
            b(0,63*i,-14,183,6,8,0x9cc7c0);
        }
        m.push();m.move(46,-64,-11);m.rx(23+9*cos(wipeAngle(job.age)));
        b(0,-23,0,94,48,11,0x367382);
        b(0,-39,-6,94,6,4,0x7db0b4);
        b(21,-47,-7,24,17,5,0xe3ce98);m.pop();
    }

    private void arm(int s){
        boolean right=s<0;
        // One brief beckon inside the driver's glass. Keep the opposite
        // hand exactly on the turned wheel. The arm uses the same elbow IK.
        double beckon=!right&&job.task==Task.CURB?seat*pulse(job.age,2,10,20,31):0;
        double flick=beckon*sin((job.age-10)*.59);
        double call=right?phone:0,grab=right?reach:0,adjust=right?0:glasses,give=right?0:point;
        double bid=right?0:offer,holdUp=right?0:palmOut,mine=right?0:chest;
        double visor=right?shade:0;
        double lift=max(visor,max(call,adjust));
        boolean lead=right!=jab;
        double high=(right?gun:0)+(lead?strike:0);
        P shoulder=new P(s*(293-30*seat),1381+breath+lift*28+high*14,
                         20+grab*53+lift*17+high*47);
        P hand=new P(s*(314+lift*37),735+breath+abs(walk)*31,80+s*walk*154);
        // Match GelikArt's 168 mm wheel at -27 degrees. After the actor's
        // half turn X and Z change sign. Fingers stay on the rim through turns.
        if(seat>0){
            double rim=93*cos(wheel)-s*140*sin(wheel);
            P grip=contact(new P(23+s*140*cos(wheel)+93*sin(wheel),1153+.891*rim,375+.454*rim));
            if(beckon>0){
                P up=contact(new P(282+16*flick,1453+9*flick,315-18*flick));
                grip=grip.mix(up,beckon).add(new P(105,0,-94).mul(beckon*(1-beckon)));
            }
            hand=hand.mix(grip,seat).add(new P(0,0,350*seat*(1-seat)));
        }
        if(give>0)hand=hand.mix(new P(468,1250,572),give);
        if(grab>0)hand=hand.mix(new P(-290,1040,690),grab);
        if(adjust>0)hand=hand.mix(headWorld(new P(177,145-tilt*58,235+tilt*31)),adjust);
        if(call>0)hand=hand.mix(headWorld(new P(-223,132,120)),call);
        if(lift>0)hand=hand.add(new P(s*61*4*lift*(1-lift),0,146*4*lift*(1-lift)));
        if(cuff>0)hand=hand.mix(right?new P(-139,1331+breath,251):new P(48,1107,242),cuff)
                 .add(new P(0,0,375*cuff*(1-cuff)));
        if(rest>0)hand=hand.mix(right?contact(new P(-ledge,1312,114)):new P(214,971,147),rest)
                .add(new P(s*76,0,195).mul(rest*(1-rest)));
        if(visor>0)hand=hand.mix(headWorld(new P(-54,246,267)),visor)
                .add(new P(-398,0,608).mul(visor*(1-visor)));
        if(inspect>0)hand=hand.mix(contact(right?new P(-73,629+38*probe,539+50*probe)
            :new P(144,490,267)),inspect).add(new P(0,0,347*inspect*(1-inspect)));
        hand=occupiedHand(hand,right);
        // The left palm opens towards a customer, then turns back towards
        // the jacket to indicate ownership. The right hand keeps the phone.
        if(bid+holdUp+mine>0){
            hand=hand.mix(new P(345,1178+breath,486),bid)
                     .mix(new P(271,1408+breath,449),holdUp)
                     .mix(new P(112,1322+breath,227),mine);
            hand=hand.add(new P(115,0,323).mul(bid*(1-bid)+holdUp*(1-holdUp)+mine*(1-mine)));
        }
        if(count>0){
            // Index to index, then across to the next finger with a small lift in between.
            P palm=right?new P(-94+25*next+38*tap,1348-41*tap,398-30*tap)
                :new P(107,1199+3*breath-6*tap,361);
            hand=hand.mix(palm,count).add(new P(s*76,0,494).mul(count*(1-count)));
        }
        if(gun>0){
            double reachGun=right?grabGun:ease(gun,.08,.52);
            hand=hand.mix(gunHand(right),reachGun)
                .add(new P(s*156,0,right?8:198).mul(reachGun*(1-reachGun)));
        }
        if(guard>0)hand=hand.mix(new P(s*185,(right?1340:1415)+breath*2,right?309:363),guard)
                 .add(new P(s*62,0,350).mul(guard*(1-guard)));
        if(strike>0)hand=hand.mix(lead?new P(s*245,1370,763):new P(s*196,1355,274),strike)
                 .add(new P(s*158,91,100).mul(strike*(1-strike)));
        if(fall>0)hand=hand.mix(contact(right?new P(-301,97,347):new P(217,621,245)),fall);

        // Two-link inverse kinematics. The pole steers the elbow away from the jacket and
        // folds it forward as the phone rises to the ear.
        P delta=hand.sub(shoulder);
        double length=max(.001,delta.len());
        P d=delta.mul(1/length);
        P hint=new P(s*(59+67*lift+39*grab+66*cuff+65*strike),-194,-114+322*lift)
            .mix(new P(s*31,-223,-56),seat*(1-call))
            .mix(new P(s*112,-211,-79),max(max(gun,count),max(mine,holdUp)))
            .mix(new P(s*74,-114,-210),rest)
            .mix(new P(s*177,-169,67),right?max(wave,pocket):raise);
        P bend=hint.sub(d.mul(hint.dot(d))).unit();
        double upper=325,lower=394;
        double proj=max(-upper,min(upper,(upper*upper-lower*lower+length*length)/(2*length)));
        P elbow=shoulder.add(d.mul(proj)).add(bend.mul(sqrt(max(0,upper*upper-proj*proj))));
        P wrist=hand.mix(elbow,78/max(1,hand.sub(elbow).len()));

        double l=bone(shoulder,elbow);
        cut(-l+18,20,147,189,167,213,0x1e2731);
        cut(16,54,190,154,214,177,0x313b47);
        cut(50,66,156,94,180,118,0x46525c);
        b(0,68,4,86,8,66,THREAD);
        if(near){
            b(s*32,71,22,17,7,23,0x778389);
            b(s*64,49,32,14,9,38,TRIM);
            bar(s*88,4,23,s*78,-174,16,6,9,BLACK);
            bar(s*94,18,4,s*90,-53,8,7,9,0x63717b);
            bar(s*88,32,31,s*89,12,35,7,9,0x95a2a3);
            bar(s*88,-37,37,s*81,-117,39,9,7,0x434d5b);
            bar(s*82,-132,18,s*84,-127,-35,7,12,0x53616b);
            bar(s*79,-175,-45,s*83,-164,-19,7,11,0x47535d);
            bar(s*51,-13,102,s*61,-134,91,9,5,0x4f5c64);
            b(s*63,-40,87,20,31,9,0x3e4c57);
            bar(-41,-117,95,41,-136,93,13,9,0x36434c);
            bar(s*52,-161,92,s*4,-181,94,10,7,0x606a6d);
            bar(-58*s,-202,86,s*49,-183,93,16,9,BLACK);
            bar(-52*s,-212,89,s*40,-194,95,6,5,0x4d5b66);
        }
        cut(-l-44,-l+52,137,156,148,174,BLACK);
        // Rolled sleeves: brighter narrow creases on the outside of each bend.
        if(near)for(int i=0;i<3;i++){
            m.push();m.move(0,-l+99-32*i,0);m.rz(s*(i%2==0?8:-10));
            cut(-14,12,164-i*3,161-i*3,189-i*5,187-i*5,i==1?BLACK:0x313e48);
            b(s*13,8,94-2*i,80,5,6,i==1?0x303d48:0x5b6468);m.pop();
        }
        m.pop();

        double a=bone(elbow,wrist);
        cut(-a+1,-24,87,128,95,131,SKIN);
        cut(-75,37,151,154,167,156,0x172129);
        cut(-52,-25,159,153,176,168,0x2a3640);
        cut(-89,-64,145,152,158,167,0x394550);
        b(0,-77,83,81,6,7,TRIM);
        bar(-31,-102,57,-15,-a+81,51,9,5,0xdc9e76);
        if(!near){
            cut(-a+2,-a+28,107,107,111,113,right?GOLD:0x42322a);
        }else if(right){
            // Short tattoo strokes, kept on the exposed plane of the right forearm.
            for(int i=0;i<4;i++){
                double t=-116-19*i;
                bar(-33,t,61-i,3,t-5,61-i,4,5,0x745a45);
                bar(9,t-6,61-i,26-3*i,t-9,61-i,5,4,0x785e48);
            }
            cut(-a+49,-a+62,105,110,110,115,GOLD);
            b(0,-a+54,56,69,8,8,EDGE);
            b(-51,-a+47,12,12,25,26,GOLD);
            cut(-a-9,-a+28,107,107,111,113,0x8d5f30);
            b(0,-a+10,56,67,23,7,0xb78748);
            for(int j=0;j<4;j++)b(-26+j*17,-a+10,61,12,25,5,0xd4a15b);
            m.push();m.move(-46,-a+11,46);m.ry(-43);
            m.cyl(0,0,0,38,16,12,GOLD);
            m.cyl(0,0,10,31,7,12,EDGE);
            m.cyl(0,0,15,25,6,12,0x986129);
            for(int i=0;i<4;i++){m.rz(90);b(0,21,19,4,6,3,0xecc379);}
            b(-7,1,20,15,4,5,0xffe6a3);
            // Mechanical sweep, independent of render FPS and game pauses.
            m.push();m.rz(-6*(seconds%60));
            b(0,8,21,2,24,2,0xec6b42);
            b(0,-6,21,4,3,2,GOLD);m.pop();
            m.push();m.rz(-6*(seconds/60%60));
            b(0,9,20,4,19,4,0xffe6a3);m.pop();
            b(0,0,22,7,7,5,0x7f4d24);
            m.pop();
        }else{
            cut(-a+4,-a+17,99,102,108,109,0x42322a);
            for(int i=0;i<11;i++){
                m.push();m.ry(360.0*i/11);
                b(0,-a+14,52,22,23,16,i==2?GOLD:0x4a2d23);
                b(-3,-a+19,61,11,8,4,i==2?EDGE:0x855634);m.pop();
            }
        }
        m.pop();

        if(call>.01){
            // Screen faces inward as the phone is raised. At the end of the arc its
            // speaker rests against the right ear, independent of the head's inclination.
            P mobile=hand.add(new P(49-24*call,33*call,-59*call)
                    .rz(neckRoll*call).rx(neckPitch*call).ry(neckYaw*call));
            m.push();at(mobile);m.ry(neckYaw*call);m.rx(neckPitch*call);m.rz(neckRoll*call);
            m.rx(-24*call);
            double visible=min(1,call*4);
            m.scale(visible,visible,visible);
            b(0,0,0,23,197,92,0x111618);
            b(0,1,0,21,202,84,0x262831);
            b(0,2,0,22,187,97,0x202730);
            b(1,12,47,19,87,5,0x7d8480);
            b(12,1,0,3,179,73,0x223342);
            b(13,62,0,3,18,31,0x78949a);
            b(13,-63,-15,3,11,13,0xa54537);
            b(13,-63,15,3,11,13,0x438975);
            b(-12,73,-17,4,29,25,0x080e13);
            b(-15,77,-19,3,9,9,0x5d8490);m.pop();
        }
        // Knuckles follow the palm while the fingers turn independently toward the prop.
        double handLength=bone(wrist,hand);
        cut(-handLength-23,9,100,86,105,92,0xc68a64);
        m.pop();
        if(right&&gun>=.235)pistol(hand);
        if(!right&&magazine>0){
            m.push();at(hand);
            m.ry(-twist);m.rx(-lean);m.rz(-bank);m.ry(muzzleYaw);m.rx(muzzlePitch);m.rz(muzzleRoll-21*fetch);
            m.scale(magazine,magazine,magazine);
            b(0,37,15,37,138,53,0x151d27);
            b(0,-32,15,43,14,57,0x313d48);
            b(0,107,15,16,11,45,GOLD);
            m.pop();
        }
        double stop=right?0:brace;
        double hold=right?grabGun:ease(gun,.1,.76)*(1-stop);
        double salute=right?wave:0;
        double flat=right?clean:0;
        double meal=holding(right);
        m.push();at(hand);
        if(salute>0)m.rz(-15*hello);
        if(flat>0){
            m.ry(-twist*flat);m.rx(-lean*flat);m.rz(-bank*flat);
            m.ry(IEEEremainder(90-job.yaw,360)*flat);
        }
        double onWheel=seat*(1-lift)*(1-beckon);
        if(onWheel>0){
            m.rx((27-lean)*onWheel);
            m.rz(-toDegrees(wheel)*onWheel);
        }
        m.ry(neckYaw*lift);m.rx(neckPitch*lift);m.rz(neckRoll*lift);
        double turned=ease(bid,.08,.91),inwardHand=ease(mine,.07,.87);
        m.ry(54*adjust+17*give-16*cuff*s+(right?0:-90)*(count+stop)+muzzleYaw*hold
            +(right?28:-19)*rest+90*(salute+flat)-76*beckon+meal*(propYaw-s*21)+108*turned-90*holdUp-90*inwardHand);
        m.rx(-91*grab-84*give-205*adjust-160*call-107*onWheel
            -(right?181:95)*cuff-(lead?93:125)*strike-133*guard*(1-strike)+(-(right?87:99)+muzzlePitch)*hold
            -(right?87:29)*rest-(right?12:29)*inspect+(-91+propPitch)*meal-101*inwardHand-7*holdUp-9*flick);
        m.rz(s*8*(1-count)-3*adjust+56*call+41*strike*s+seat*s*15*(1-lift)-s*32*cuff
            +(right?90:180)*count+muzzleRoll*hold
            +156*beckon+12*flick+98*visor+170*stop-(right?12:17)*rest+188*(salute+flat)-78*turned+168*holdUp);
        b(0,-4,0,85,96,98,SKIN);
        if(far){
            b(s*6,-61,0,66,61,87,0xc08665);
            b(-s*36,3,38,36,49,54,0xd69972);
            if(give>.01)b(s*15,-86-31*give,34,32,66*give,21,SKIN);
            m.pop();return;
        }
        b(s*40,1,6,12,69,77,0xd39872);
        for(int i=0;i<4;i++){
            double z=34-23*i;
            if(salute>0)z+=(1.5-i)*6*salute;
            z+=(1.5-i)*(4*holdUp+6*turned+3*inwardHand);
            double n=(i==3?43:53)+(i==0?give*68+adjust*24:-16*adjust);
            double extend=right?(i==0?count:0):(i==0?count:(i==1?count*next:0));
            n+=55*extend-18*(count-extend)+(32-abs(i-1)*6)*(visor+stop)+17*visor
                +(45-abs(i-1)*7)*salute+(39-abs(i-1)*7)*(holdUp+1.35*turned+inwardHand+beckon)-10*flick;
            double inward=i==0?give:0;
            b(s*15,-26-n*.5,z,48-21*extend,n,21-3*extend,i==3?0xb97e5d:0xd59972);
            b(s*12,-26-n,z,43-19*extend,12,20-3*extend,0xc08765);
            b(-s*(8+inward*6-18*extend),-21-n,z,32-9*extend,24,19-2*extend,i==0?SKIN:0xb77955);
            b(s*40,-38,z,7,13,16,0xe3aa80);
        }
        b(-s*(36-4*adjust),9-19*adjust,38,36,37+16*adjust,54,0xd69972);
        m.push();m.move(-s*(41-25*adjust),-12-32*adjust,51);m.rz(33*adjust);
        b(0,0,0,37,44,28,SKIN);m.pop();
        b(-s*(39-27*adjust),-24-30*adjust,66,22,15,4,0xe0b28f);
        if(right)b(s*14,-47,-13,50,12,24,GOLD);
        m.pop();
    }

    /** Same transform for the item renderer and for the no-TaCZ fallback. */
    private void pistol(P hand){
        if(grip!=null&&grip.length>=6){
            P world=new P(hand.x,(hand.y-856)*(1-.104*seat),hand.z)
                .ry(twist).rx(lean).rz(bank).add(new P(0,hipY,hipZ)).mul(.001);
            grip[0]=world.x;grip[1]=world.y;grip[2]=world.z;
            grip[3]=muzzleYaw;grip[4]=muzzlePitch;grip[5]=muzzleRoll;
            if(grip.length>6)grip[6]=1;
        }
        if(customGun&&flash<=.02)return;
        m.push();at(hand);
        m.ry(-twist);m.rx(-lean);m.rz(-bank);
        m.ry(muzzleYaw);m.rx(muzzlePitch);m.rz(muzzleRoll);
        if(!customGun)pistolModel();
        if(flash>.02)flash();
        m.pop();
    }

    private void pistolModel(){
        b(15,-9,24,52,159,71,0x151921);
        b(15,-83,24,59,16,76,0x262b35);
        b(14,47,83,56,35,194,0x101521);
        b(14,69,76-flash*16,64,43,222,0x28313c);
        b(14,90,68-flash*16,53,6,216,0x4c5967);
        b(14,98,161-flash*16,11,13,16,0x151921);
        b(14,97,-22-flash*16,51,13,17,0x151921);
        for(int s:SIDES){
            for(int i=0;i<4;i++)b(14+s*32,71,-20+9*i-flash*16,4,27,4,0x10151c);
            b(14+s*31,82,108-flash*16,5,4,127,0x647281);
        }
        b(14,67,189,46,43,10,0x151b21);
        m.cyl(14,68,195,13,6,8,0x06080c);
        b(8,29,79,43,18,57,SKIN);
        b(24,28,102,24,16,18,BONE);
    }

    private void flash(){
        m.move(14,68,199);m.scale(flash,flash,flash);
        m.glow(true);
        b(0,0,63,61,57,126,0xffad39);
        b(0,0,96,39,39,192,0xfff6d2);
        for(int i=0;i<7;i++){
            m.rz(51);m.push();m.rx(-29);
            b(0,0,54,17,19,108,0xffc258);
            b(0,0,143+i%3*28,9,10,22,0xffdb76);
            m.pop();
        }
        m.glow(false);
    }
}
