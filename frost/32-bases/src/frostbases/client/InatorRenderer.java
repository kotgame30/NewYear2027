package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;

/** The server authorises one short performance via a block event. All movement,
 * clicks and puffs are local to the same visible fitting, with no scheduled world actions. */
final class InatorRenderer {
    private static final Map<String,ModelResourceLocation> PARTS = new HashMap<>();
    private static final Map<BlockEntity,Act> FIRED = new WeakHashMap<>();
    private static final int END=81;
    private static final Map<BlockEntity,Boolean> SEEN = new WeakHashMap<>();
    static void begin(BlockEntity n,boolean peek){FIRED.put(n,new Act(n,peek));}
    static boolean chatter(BlockEntity n){
        var act=FIRED.get(n);
        return act!=null && act.peek;
    }
    private static final class Act {
        // The server sends only the start. A clock correction during a
        // slow frame must not skip the following number, latch or reply.
        int elapsed;
        final int hold;
        int previous=-1;
        final boolean peek;
        boolean escaped;
        Act(BlockEntity n,boolean peek) {
            this.peek=peek;
            var fit=InatorButton.fitting(n);
            hold=fit==null || fit.gag()!=1?-1:n instanceof Node?66:51;
        }
        double phase(double age) {
            // Hold one readable card in place, never repeat the accompanying sound.
            return hold<0 || age<hold?age:Math.max(hold,age-18);
        }
    }

    static void register(ModelEvent.RegisterAdditional event) {
        for (String id:List.of("collar","button","one","two","three","tray","tray_grip",
                "return","cover","overcoat","mast","truce","missing","blind",
                "reel","tag_string","paper_drop","launch","flag","bench","cog","contact","stem","lit")) {
            var key=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"block/power/gag_"+id));
            PARTS.put(id,key);
            event.register(key);
        }
        InatorButton.onDisplay(be->{
            boolean alternate=be instanceof Node n && n.core() &&
                SEEN.compute(n,(key,value)->value!=null && !value);
            begin(be,alternate);
        });
    }

    private static void sound(ClientLevel level, Vec3 v, Signal signal, float pitch) {
        if(!TheatreCues.propsEnabled())return;
        var key=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,EquipmentSeries.PHINEAS.soundPath(signal));
        var sound=BuiltInRegistries.SOUND_EVENT.get(key);
        if (sound!=null) level.playLocalSound(v.x,v.y,v.z,sound,SoundSource.BLOCKS,.58f,pitch,false);
    }

    static void tick() {
        if (FIRED.isEmpty() || Minecraft.getInstance().isPaused()) return;
        var level=Minecraft.getInstance().level;
        if (level==null) { FIRED.clear(); return; }
        var entries=FIRED.entrySet().iterator();
        while (entries.hasNext()) {
            var e=entries.next();
            var n=e.getKey();
            var act=e.getValue();
            double age=act.phase(++act.elapsed);
            if (n==null || n.isRemoved() || n.getLevel()!=level || age>=END || age<0) {
                entries.remove();
                continue;
            }
            int t=(int)age;
            if (act.previous==t) continue;
            // The prop finishes "1", depresses the cap and pops its
            // trick. A drawer with the hat keeps both of its own cues.
            if(t==24 && TheatreCues.visibleProp(n) &&
                !(n instanceof Node root && root.core()))ActionVoices.act(n.getBlockPos(),"boom");
            act.previous=t;
            var fit=InatorButton.fitting(n);
            if (fit==null) { entries.remove(); continue; }
            // No replay of missed effects on re-entry. No sound from the server in parallel.
            if (t!=1 && t!=11 && t!=21 && t!=31 && t!=41 && t!=49 && t!=64 && t!=73) continue;
            if(!TheatreCues.visibleProp(n))continue;
            var face=InatorButton.facing(n);
            var horizontal=face.getAxis().isVertical()?Direction.WEST:face.getCounterClockWise();
            var vertical=face.getAxis().isVertical()?(face==Direction.UP?Direction.SOUTH:Direction.NORTH):Direction.UP;
            var side=Vec3.atLowerCornerOf(horizontal.getNormal());
            var v=Vec3.atCenterOf(n.getBlockPos())
                .add(Vec3.atLowerCornerOf(face.getNormal()).scale(.65-fit.z()/16))
                .add(side.scale((fit.x()-8)/16)).add(Vec3.atLowerCornerOf(vertical.getNormal()).scale((fit.y()-8)/16));
            if (t<=21) {
                sound(level,v,Signal.QUIET_TAP,.75f+t*.017f);
                continue;
            }
            boolean covers=fit.gag()==1;
            if (t==31) sound(level,v,covers || fit.gag()==2?Signal.CANOPY:Signal.SPRING,fit.gag()==4?1.32f:.95f);
            if (t==41 && covers) sound(level,v,Signal.CANOPY,.71f);
            if (t==41 && fit.gag()==2) sound(level,v,Signal.SPRING,1.56f);
            if (t==49 && (covers || fit.gag()==2 || fit.gag()==3))
                sound(level,v,Signal.QUIET_TAP,fit.gag()==2?1.63f:.66f);
            if (t==64 && fit.gag()==4) sound(level,v,Signal.QUIET_TAP,1.31f);
            if (t==73) sound(level,v,covers?Signal.QUIET_TAP:Signal.SPRING,covers?.88f:.79f);
            if (fit.gag()==3 || t!=31 && !(covers && t==41 || fit.gag()==2 && t==49)) continue;
            for (int i=0;i<4;i++) {
                var q=v.add(side.scale((i%2==0?1:-1)*(.18+.037*i)));
                level.addParticle(covers || fit.gag()==2?ParticleTypes.ELECTRIC_SPARK:ParticleTypes.POOF,
                        q.x,q.y+.017*i,q.z,side.x*.02,.028,side.z*.02);
            }
        }
    }

    private record Stage(BlockEntity node,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        void piece(String key) { piece(key,light); }
        void piece(String key,int packed) {
            FacingMesh.draw(node,PARTS.get(key),pose.last(),out,packed,overlay);
        }
        void move(double x,double y,double z) { pose.translate(x/16,y/16,z/16); }
        void pivot(Axis axis,double x,double y,double z,double angle) {
            move(x,y,z);
            pose.mulPose(axis.rotationDegrees((float)angle));
            move(-x,-y,-z);
        }
        void visitor(double t){
            // The cage comes out attached to the original drawer. A copper
            // latch flips, the gate rises and the visitor clears both posts.
            double out=ease((t-24)/7)-ease((t-68)/7);
            if(out<=0)return;
            double unlock=ease((t-36)/7)-ease((t-64)/5);
            double gate=ease((t-41)/6)-ease((t-61)/7);
            double leap=ease((t-45)/10),away=ease((t-51)/12);
            var s=new WorkshopTheatre.Stage(node,pose,this.out,light,overlay,t);
            pose.pushPose();
            move(0,.15*ring(t-31,1.03,.22),4.48*(1-out)-.43*ring(t-31,1.03,.22));
            s.piece("bird_frame");
            pose.pushPose();
            pivot(Axis.XP,8,10.74,.81,99*gate);
            s.piece("bird_gate");
            s.pivot(Axis.ZP,5.51,7.53,.61,64*unlock);
            s.piece("bird_lock");
            pose.popPose();
            if(t<64) {
                move(8-.51*unlock-6.64*away,6.74+(2.19+1.4*away)*Math.sin(leap*Math.PI)+.37*away,
                    2.71-4.77*leap+10.06*away);
                float size=.676f;
                pose.scale(size,size,size);
                s.pivot(Axis.YP,0,1.63,0,9-32*unlock+134*away);
                s.pivot(Axis.XP,0,1.63,0,leap*(1-away)*-24);
                move(-8,0,-8);
                s.piece("visitor");
                pose.pushPose();
                s.pivot(Axis.YP,8,1.13,9.42,83+13*Math.sin(.63*t));
                s.piece("paddle");
                pose.popPose();
                for(int sign:new int[]{-1,1}){
                    pose.pushPose();
                    s.move(1.47*sign,0,0);
                    s.pivot(Axis.XP,8,2.47,8,sign<0?105*unlock:91*leap);
                    s.piece("palm");
                    pose.popPose();
                }
                s.piece("bill");s.piece(t<38?"duck_eye":"duck_squint");s.piece("fedora");
            }
            pose.popPose();
        }
        void drawer(double t) {
            double run=ease((t-24)/7)-ease((t-68)/7);
            if (run<=0) return;
            double shake=ring(t-31,1.03,.22)+ring(t-73,1.31,.27);
            double distance=4.48*run+.43*shake;
            pose.pushPose();
            move(0,0,7.53);
            pose.scale(1,1,(float)(.1+run));
            move(0,0,-7.53);
            piece("return");
            pose.popPose();
            pose.pushPose();
            move(0,.15*shake,-distance);
            piece("tray");
            // Only the handle survives the dramatic countdown.
            pivot(Axis.XP,8,6.12,6.96,65*(1-run)+22*shake);
            piece("tray_grip");
            pose.popPose();
        }
        void lid(double t,boolean second) {
            double shut=second?ease((t-34)/7)-ease((t-58)/8):ease((t-24)/7)-ease((t-66)/7);
            if (shut<=0) return;
            double y=second?11.2:10.4, z=second?4.85:5.94;
            double bounce=ring(t-(second?41:31),1.24,.39);
            pose.pushPose();
            move(0,0,(1-shut)*1.62);
            pivot(Axis.XP,8,y,z,89*(1-shut)+bounce*12);
            move(0,y,0);
            pose.scale(1,(float)Math.max(.04,Math.min(1,shut*3)),1);
            move(0,-y,0);
            piece(second?"overcoat":"cover");
            pose.popPose();
        }
        void lastCover(double t) {
            double push=ease((t-43)/4)-ease((t-56)/4);
            if (push<=0)return;
            double open=ease((t-46)/3)-ease((t-54)/3);
            pose.pushPose();
            move(0,0,(1-push)*1.37);
            piece("missing");
            move(0,9.86,0);
            pose.scale(1,(float)(1-.982*open),1);
            move(0,-9.86,0);
            piece("blind");
            pose.popPose();
        }
        void label(double t) {
            double out=ease((t-24)/7)-ease((t-67)/8);
            if (out<=0)return;
            double lost=ease((t-45)/4)-ease((t-62)/7);
            double swing=ring(t-49,.79,.19);
            double fall=3.96*lost+.29*swing;
            pose.pushPose();
            move(0,0,(1-out)*3.76);
            piece("reel");
            if (fall>.005) {
                pose.pushPose();
                move(0,10.23,0);
                pose.scale(1,(float)(fall/4.45),1);
                move(0,-10.23,0);
                piece("tag_string");
                pose.popPose();
            }
            move(0,-fall,0);
            pivot(Axis.XP,5.6,10.11,4.24,-88*(1-out)+12*ring(t-31,1,.26));
            pivot(Axis.ZP,5.6,10.11,4.24,-17*lost+29*swing);
            piece("paper_drop");
            pose.popPose();
        }
        void fly(double t) {
            double pop=ease((t-26)/5)-ease((t-67)/7);
            if (pop<=0)return;
            pose.pushPose();
            move(0,0,7.53);
            pose.scale(1,1,(float)(.1+pop));
            move(0,0,-7.53);
            piece("return");
            pose.popPose();
            double up=ease((t-31)/6)-ease((t-63)/6);
            if (up<=0)return;
            pose.pushPose();
            move(0,7.72,0);
            pose.scale(1,(float)up,1);
            move(0,-7.72,0);
            piece("launch");
            pivot(Axis.YP,8,11,6,74*(1-up)+12*ring(t-37,.9,.16));
            move(8,0,0);
            pose.scale((float)up,1,1);
            move(-8,0,0);
            piece("flag");
            pose.popPose();
        }
        void invention(double t) {
            double out=ease((t-24)/7)-ease((t-67)/8);
            if (out<=0)return;
            double turn=ease((t-31)/11)-ease((t-60)/8);
            double up=ease((t-41)/8)-ease((t-58)/8);
            pose.pushPose();
            move(0,0,(1-out)*4.37);
            piece("bench");
            for (int i=-1;i<=1;i+=2) {
                pose.pushPose();
                move(1.59*i,0,0);
                pivot(Axis.ZP,8,8,5.1,i*292*turn+(i>0?22.5:0));
                piece("cog");
                pose.popPose();
            }
            pose.pushPose();
            pivot(Axis.ZP,8,6.47,4.05,52-97*turn+8*ring(t-41,1.33,.24));
            piece("contact");
            pose.popPose();
            if (up>0) {
                move(0,-3.15*(1-up),0);
                piece("stem");
                if (t>=49 && t<59)piece("lit",LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
        void surrender(double t) {
            double pop=ease((t-25)/6)-ease((t-69)/6);
            if (pop<=0) return;
            double wobble=ring(t-31,.77,.13);
            pose.pushPose();
            move(0,.32*wobble,1.39-2.52*pop);
            pivot(Axis.ZP,8,8,5.23,7*wobble);
            piece("mast");
            double opened=ease((t-30)/9)-.65*ease((t-60)/4)+.32*ease((t-64)/3)-.67*ease((t-67)/5);
            if (opened>.005) {
                // Fold on the pin. The little ratchet catches once on the way home.
                pivot(Axis.YP,8,8,5.1,-74*(1-opened)+wobble*16);
                move(8,0,0);
                pose.scale((float)opened,1,1);
                move(-8,0,0);
                piece("truce");
            }
            pose.popPose();
        }
    }

    private static double ease(double u) {
        u=Math.clamp(u,0,1);
        return u*u*(3-2*u);
    }
    private static double ring(double t,double rate,double decay) {
        return t<0?0:Math.sin(t*rate)*Math.exp(-t*decay);
    }

    static double age(BlockEntity n,double time) {
        var action=FIRED.get(n);
        return action==null?-1:action.phase(action.elapsed+time-Math.floor(time));
    }

    static void draw(BlockEntity n,float partial,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        var fit=InatorButton.fitting(n);
        if (fit==null) return;
        double t=age(n,(double)n.getLevel().getGameTime()+partial);
        var face=InatorButton.facing(n);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if (face.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(face==Direction.UP?90:-90));
        else pose.mulPose(Axis.YP.rotationDegrees(180f-face.toYRot()));
        pose.translate((8-fit.x())/16,(fit.y()-8)/16,(fit.z()-8)/16);
        float s=(float)fit.size();
        pose.scale(s,s,s);
        pose.translate(-.5,-.5,-.5);
        var stage=new Stage(n,pose,out,light,overlay);
        stage.piece("collar");
        pose.pushPose();
        boolean winding=t>=0 && t<25;
        if (t>=0) stage.move(0,0,.62*(ease(t/3)-ease((t-74)/4))+.96*(ease((t-22)/4)-ease((t-71)/4)));
        if (fit.gag()==5 && t>=26 && t<74) {
            double pop=ease((t-26)/5)-ease((t-67)/7);
            double wobble=ring(t-31,.94,.13);
            stage.move(0,0,-5.22*pop-.62*wobble);
            stage.pivot(Axis.ZP,8,8,6.7,14*wobble);
        }
        stage.piece("button",winding?LightTexture.FULL_BRIGHT:light);
        if (winding) stage.piece(t<10?"three":t<20?"two":"one",LightTexture.FULL_BRIGHT);
        pose.popPose();
        if (t>=24 && t<76) {
            switch(fit.gag()) {
                case 0 -> {
                stage.drawer(t);
                stage.visitor(t);
                var act=FIRED.get(n);
                if(act!=null && t>=54 && t<57 && !act.escaped){
                    act.escaped=true;
                    TheatreCues.beat("escape",n,true);
                }
            }
                case 1 -> {
                    if (n instanceof Node) {
                        // Keep the entire visitor's window in view next to the button.
                        pose.scale(.86f,.86f,.86f);
                        stage.move(1.3,1.3,1.3);
                    }
                    stage.lid(t,false);
                    stage.lid(t,true);
                    if (!(n instanceof Node))stage.lastCover(t);
                }
                case 2 -> stage.invention(t);
                case 3 -> stage.label(t);
                case 5 -> stage.fly(t);
                default -> stage.surrender(t);
            }
        }
        pose.popPose();
    }

    private InatorRenderer() {}
}
