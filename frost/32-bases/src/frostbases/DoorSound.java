package frostbases;

import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** Follows one real stroke. The moving OGG contains no end stop. A blocked or reversed
 * stroke replaces this short schedule and therefore cannot leave a delayed thud. */
final class DoorSound {
    private long start,end;
    private boolean motor;

    void open(PowerNode node,long now,boolean granted){
        boolean read=granted && node.type().electric();
        if(read)node.sound(ACCESS_GRANTED);
        start=now+(read?2:0);
        end=now+GateBlock.duration(node.type());
        motor=false;
        tick(node,now);
    }

    void tick(PowerNode node,long now){
        if(end==0 || now<start)return;
        if(now>=end){
            if(motor && now==end)stop(node);
            reset();
        }else if(!motor){
            motor=true;
            move(node,true);
        }
    }

    void close(PowerNode node){
        reset();
        move(node,false);
    }

    private void move(PowerNode node,boolean open){
        node.sound(switch(node.type()){
            case SHUTTER -> SEAL;
            case SECRET -> SHELF_SLIDE;
            default -> open?OPEN:CLOSE;
        });
    }

    void stop(PowerNode node){ node.sound(node.type()==SHUTTER?SEAL_STOP:DOOR_STOP); }
    void reset(){end=0;motor=false;}
}
