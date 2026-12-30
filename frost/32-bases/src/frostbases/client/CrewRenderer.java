package frostbases.client;

import com.mojang.math.Axis;
import frostbases.client.WorkshopTheatre.Stage;

/** Shared skeleton. Local floor (8,0,8), sides +/-2.08 at the shoulder,
 * hip +/- .74. The brass tool socket rotates independently of the elbow. */
final class CrewRenderer {
    enum Role {
        CLASSIC("classic","","hand",""),
        PILOT("flight","flight_cap","guard",""),
        MAKER("maker","brow","guard","stylus_hand"),
        LOADER("feed","muffs","guard",""),
        ARC("arc","ceramic","gauntlet","reader"),
        ARCHIVIST("valet","visor","hand","punch"),
        SMITH("smith","bristles","hand","spanner"),
        ELECTRIC("electric","hardhat","guard","pencil"),
        SCIENCE("scientist","tuft","glove","flask"),
        SECURITY("security","patrol_cap","guard",""),
        RESCUE("rescue","firehat","gauntlet","megaphone"),
        PLUMBER("plumber","snorkel","guard",""),
        FILTER("operator","safety","glove",""),
        DISPATCH("classic","headset","hand","note"),
        COOK("chef","cook","glove",""),
        WINTER("classic","winter","gauntlet",""),
        SLEEP("sleep","nightcap","hand",""),
        HOLIDAY("festive","winter","gauntlet","");
        final String coat,hat,hand,tool;
        Role(String coat,String hat,String hand,String tool) {
            this.coat="coat_"+coat;
            this.hat=hat;
            this.hand=hand;
            this.tool=tool;
        }
    }

    /** Single-use pose, only constructed when the visible cab is close enough. */
    static final class Pose {
        final Role role;
        final Stage s;
        final int seed;
        final boolean solo;
        final double beat;
        double gaze,nod,lean,armsL,armsR,reach,stance,stride,jump,mask,turn,grip,wrist;
        double sightX,sightY,deflect,stage;
        boolean shut,smile,panic,frown,quiet,hideTool,touch,ready;

        Pose(Stage s,Role role,int seed,boolean powered) {
            this.role=role;
            this.s=s;
            this.seed=seed;
            this.solo=(seed&3)==1 || role==Role.DISPATCH || role==Role.SLEEP;
            double local=s.now()+((seed>>>4)&1023);
            beat=local*(.125+(seed&7)*.011);
            double blink=local%(69+((seed>>>8)&63));
            shut=blink<2.1;
            double look=local%(92+((seed>>>10)&127));
            if (!powered) {
                quiet=true;
                nod=-11;
                lean=-3;
                frown=true;
                armsR=3;
                armsL=5;
                hideTool=true;
                return;
            }
            if (look<32) {
                gaze=((seed&16)==0?1:-1)*19*WorkshopTheatre.pulse(look,1,7,23,31);
                nod=-4*WorkshopTheatre.pulse(look,7,12,22,28);
            }
            armsL=10;
            armsR=role.tool.isEmpty()?12:61;
            smile=(seed&8)==0;
            if (role==Role.SLEEP) {
                nod=-9+3*Math.sin(local*.063);
                quiet=true;
            }
        }

        void at(double x,double y,double z,double size) {
            var p=s.pose();
            p.pushPose();
            s.move(x,y+jump,z);
            double slim=(seed>>>9&3)==1?.92:1;
            double height=(seed>>>6&3)==3?.88:(seed>>>6&3)==0?1.032:1;
            if (role==Role.RESCUE) height=1;
            p.scale((float)(size*slim),(float)(size*height),(float)size);
            p.mulPose(Axis.YP.rotationDegrees((float)turn));
            s.move(-8,0,-8);
            for (int i=-1;i<=1;i+=2) {
                p.pushPose();
                s.move(i*.74,0,0);
                s.pivot(Axis.XP,8,1.18,8,stance+i*stride);
                s.piece("shoe");
                p.popPose();
            }
            s.pivot(Axis.XP,8,1.18,8,lean);
            s.piece(role.coat);
            if(role==Role.PILOT){
                p.pushPose();
                s.pivot(Axis.XP,9.73,3.2,6.51,-deflect);
                s.piece("kerchief");
                p.popPose();
            }
            arm(-1,armsR);
            arm(1,armsL);
            s.pivot(Axis.YP,8,3.42,8,gaze);
            double voice=ActionVoices.jaw(s.node(),seed,s.now());
            s.pivot(Axis.XP,8,3.42,8,nod-Math.max(0,voice)*5.5);
            s.piece("head");
            if (shut || quiet || !s.close()) {
                if (solo) s.piece(shut?"solo_wink":quiet?"solo_squint":"solo_clear");
                else s.piece(shut?"duo_wink":quiet?"duo_squint":"duo_clear");
            } else {
                // Both eyes track the same point. Normalise together to
                // keep the pupils within the round lenses at the corners.
                double dx=sightX-gaze*.026, dy=sightY+nod*.019;
                double travel=(solo?.332:.226)/Math.max(1,Math.sqrt(dx*dx+dy*dy));
                s.piece(solo?"socket_one":"socket_two");
                p.pushPose();
                s.move(dx*travel,dy*travel,0);
                s.piece(solo?"iris_one":"iris_two");
                p.popPose();
            }
            if(voice>=0){
                p.pushPose();
                s.move(0,-voice*.10,0);
                s.piece(voice>.66?"mouth_gasp":voice>.31?(panic || frown?"mouth_pout":"mouth_grin"):"mouth_lip");
                p.popPose();
            }else s.piece(panic?"mouth_gasp":frown?"mouth_pout":smile?"mouth_grin":"mouth_lip");
            if (role.hat.isEmpty() || role==Role.DISPATCH) {
                String hair=switch(seed>>>3&3) { case 0 -> "bristles"; case 1 -> "parting"; case 2 -> "tuft"; default -> ""; };
                if (!hair.isEmpty())s.piece(hair);
            }
            if (!role.hat.isEmpty())s.piece(role.hat);
            if (role==Role.MAKER) {
                p.pushPose();
                s.pivot(Axis.XP,8,5.79,5.99,91*(1-mask));
                s.piece("shade");
                p.popPose();
            }
            if (role==Role.ARC && ready)s.piece("ceramic_live",net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            if (role==Role.FILTER || role==Role.SCIENCE) {
                double d=1-mask;
                s.move(0,-d*.98,-.38*Math.sin(d*Math.PI));
                s.pivot(Axis.XP,8,3.64,6.45,-26*d);
                s.piece("respirator");
            }
            p.popPose();
        }

        void arm(int side,double angle) {
            var p=s.pose();
            p.pushPose();
            s.move(side*2.08,0,0);
            s.pivot(Axis.ZP,8,3.15,8,side*reach);
            s.pivot(Axis.XP,8,3.15,8,angle);
            s.piece(role.hand);
            if (side<0 && !role.tool.isEmpty() && !hideTool) {
                // Bend at the centre of the glove. Undo the elbow pitch at
                // this joint before pointing a pencil or angling the spanner.
                double pitch=(role==Role.RESCUE?0:-83)+grip;
                if (wrist==0) s.pivot(Axis.XP,8,1.36,8,pitch-angle);
                else {
                    s.pivot(Axis.XP,8,1.36,8,-angle);
                    s.pivot(Axis.ZP,8,1.36,8,wrist);
                    s.pivot(Axis.XP,8,1.36,8,pitch);
                }
                if (role==Role.RESCUE) {
                    s.move(.49,.19,0);
                    s.pivot(Axis.YP,8,1.36,8,-14);
                }
                s.piece(role.tool);
                if(role==Role.MAKER && touch)s.piece("touch",net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
                if(role==Role.ARC){
                    s.pivot(Axis.YP,8,1.65,9.16,56-112*stage);
                    s.piece("reader_pin");
                }
            }
            p.popPose();
        }
    }

    private CrewRenderer() {}
}
