package fw.rimewild;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.*;

enum Kin {
    RUSTLE(.73f,.78f,23,.32,.05,12),
    SPINNER(.87f,1.98f,39,.249,.15,16),
    WINDFALL(1.34f,2.77f,83,.227,.7,16),
    HUSHBELL(.88f,1.77f,30,.257,.16,17),
    INVERSE(.73f,2.35f,40,.285,.15,15),
    SNOWOWL(.79f,1.20f,28,.32,.08,18),
    WHITEHART(1.78f,3.54f,222,.297,.8,23),
    PUPIL(.72f,2.03f,157,.333,.39,23),
    SNOWHARE(.40f,.51f,6,.318,0,9);
    final String id;
    final float width,height;
    final int hp,notice;
    final double speed,poise;
    final Map<String,Score.Act> book;
    Kin(float w,float h,int hp,double speed,double poise,int notice){
        this.id=name().toLowerCase(Locale.ROOT);
        this.width=w; this.height=h; this.hp=hp; this.speed=speed; this.poise=poise; this.notice=notice;
        book=Score.data.get(id);
    }
    boolean large(){return this==PUPIL||this==WHITEHART;}
    boolean flying(){return this==HUSHBELL||this==SNOWOWL;}
    AttributeSupplier stats(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,hp)
            .add(Attributes.MOVEMENT_SPEED,speed).add(Attributes.FOLLOW_RANGE,notice)
            .add(Attributes.KNOCKBACK_RESISTANCE,poise).add(Attributes.STEP_HEIGHT,width>1?1.05:.65).build();
    }
    String idle(){
        return switch(this){
            case SNOWOWL -> "perch";
            case RUSTLE -> "nose";
            case SPINNER -> "weave";
            case SNOWHARE -> "forage";
            default -> "idle";
        };
    }
    Score.Act get(String id){return book.get(id);}
}
