package fw.wander;

import java.util.Locale;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;

/** Collision hulls, gaze, fighting distance and stats. VFX and large decorative
 * accessories (tails, antlers, the moving blade) are deliberately outside the hull. */
public enum Kind {
    // Width, height, eyes, HP, armor, primary hit, speed, range, tint, bar, pre-balance HP and armor.
    CAPERCAILLIE(1.02,2.24,1.93,128,6,6,.306,19,0xC59AFF,BossBarColor.PURPLE,146,7),
    BELL        (1.54,2.91,2.34,164,9,9,.227,17,0xFFBD48,BossBarColor.YELLOW,211,12),
    DANCER      (.82,2.17,1.98,120,5,6,.338,22,0xD29BFF,BossBarColor.PURPLE,138,5),
    WIDOW       (.83,2.36,1.99,112,4,6,.302,20,0x90FFF2,BossBarColor.BLUE,124,5),
    LYNX        (1.53,1.78,1.13,136,7,7,.329,22,0x55B1FF,BossBarColor.BLUE,172,8),
    SMITH       (1.30,2.12,1.74,152,8,8,.259,18,0xFF8432,BossBarColor.RED,188,10),
    STAG        (1.43,2.95,2.73,132,5,5,.300,28,0x73FFDD,BossBarColor.GREEN,148,6),
    OWL         (1.05,1.96,1.61,116,4,8,.275,34,0xA1C7FF,BossBarColor.WHITE,122,5);

    public static final Kind[] ALL=values();
    public final String key;
    public final float width,height,eyes;
    public final int hp,armor,attack,range,color;
    final int oldHp,oldArmor;
    public final double speed;
    public final BossBarColor bar;
    Kind(double w,double h,double e,int hp,int armor,int attack,double speed,int range,int color,BossBarColor bar,int oldHp,int oldArmor){
        key=name().toLowerCase(Locale.ROOT);
        width=(float)w;height=(float)h;eyes=(float)e;this.hp=hp;this.armor=armor;
        this.attack=attack;this.speed=speed;this.range=range;this.color=color;this.bar=bar;
        this.oldHp=oldHp;this.oldArmor=oldArmor;
    }
    AttributeSupplier attributes(){
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH,hp).add(Attributes.ARMOR,armor)
            .add(Attributes.MOVEMENT_SPEED,speed).add(Attributes.ATTACK_DAMAGE,attack)
            .add(Attributes.FOLLOW_RANGE,Math.max(32,range+10)).add(Attributes.STEP_HEIGHT,1.1)
            .add(Attributes.KNOCKBACK_RESISTANCE,this==BELL?.84:this==SMITH?.67:.35).build();
    }
    public boolean archer(){return this==STAG||this==OWL;}
}
