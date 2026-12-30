package frostbases.client;

import frostbases.FieldPing;
import frostbases.FrostBases;
import frostbases.LineKey;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Two tiny, independent operator-side states. Never infer work from a foreign sound
 * or a nearby vault. The only sustained inputs are the user's own stack, a private
 * instrument reading and confirmed tool strokes. All times are level ticks. */
final class FieldKitMotion {
    private static final long PAST=-1_000_000;
    final InteractionHand hand;
    String item="";
    int slot=-1;
    private String previous="";
    private long dropped=PAST;
    private ItemStack lastUnit=ItemStack.EMPTY;
    private ItemStack turnedFrom=ItemStack.EMPTY;
    private int badge;
    long flip=PAST;
    long equipped=PAST,stroke=PAST,wear=PAST,transfer=PAST,signal=PAST,route=PAST;
    private long chargingUntil=PAST,cutUntil=PAST;
    private int stored,damage;
    int amount,maximum,bars,sector=-1,band;
    private float chargeGoal,angleGoal;
    float oldCell,cell,oldAzimuth,azimuth;
    boolean array,watch,tagged,linked;
    float oldDrive,drive,angle,oldLid,lid,oldNeedle,needle,oldLift,lift;
    private float needleRate;
    private float coilStart;
    private BlockPos job,dustSite;
    private boolean ended;

    FieldKitMotion(InteractionHand hand){this.hand=hand;}

    static String id(ItemStack stack){
        if(stack.isEmpty())return "";
        var key=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(FrostBases.ID) && FieldKitRenderer.handled(key.getPath())?key.getPath():"";
    }
    private static int value(ItemStack stack,String key){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?0:Math.max(0,data.getUnsafe().getInt(key));
    }
    private int index(Minecraft mc){
        return hand==InteractionHand.MAIN_HAND?mc.player.getInventory().selected:40;
    }
    private static int energy(String id,ItemStack s){
        return switch(id){
            case "drill" -> value(s,"charge");
            case "finder","pack" -> value(s,"fe");
            default -> 0;
        };
    }
    private static float fraction(int n,int d){
        return d<=0?0:Mth.clamp((float)n/d,0,1);
    }
    static float bars(ItemStack stack,String item,int steps){
        float charge=fraction(energy(item,stack),value(stack,"capacity"));
        return Mth.ceil(charge*steps)/(float)steps;
    }
    static boolean antenna(ItemStack stack){return value(stack,"aerial")>0;}
    private static int face(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return data==null?0:data.value();
    }
    private void equip(String name,ItemStack stack,int index,long now){
        if(name.equals(item) && index==slot)return;
        previous=index==slot?item:"";
        dropped=now;
        item=name;
        slot=index;
        equipped=now;
        lastUnit=ItemStack.EMPTY;
        turnedFrom=ItemStack.EMPTY;
        flip=PAST;
        badge=face(stack);
        job=dustSite=null;
        signal=stroke=wear=chargingUntil=cutUntil=transfer=route=PAST;
        amount=maximum=bars=band=0;
        sector=-1;
        oldLift=lift=oldNeedle=needle=needleRate=oldDrive=drive=angle=oldLid=lid=0;
        oldAzimuth=azimuth=angleGoal=0;
        coilStart=0;
        ended=array=watch=tagged=linked=false;
        stored=energy(item,stack);
        oldCell=cell=chargeGoal=fraction(stored,value(stack,"capacity"));
        damage=stack.getDamageValue();
    }
    /** A consumed last item can leave the hand between the inventory update and the
     * server confirmation. Remember the old slot briefly, never cover a new item. */
    boolean accept(Minecraft mc,String key,BlockPos pos,int current,int max,long now){
        var stack=mc.player.getItemInHand(hand);
        var name=id(stack);
        boolean single=key.equals("wedge") || key.equals("repair_kit");
        if(!name.equals(key)){
            if(!single || !stack.isEmpty() || slot!=index(mc) ||
                !(key.equals(item) || key.equals(previous) && now-dropped<=8))return false;
            lastUnit=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,key)).getDefaultInstance();
            item=key;
        }else{
            equip(key,stack,index(mc),now);
            if(single)lastUnit=stack.copyWithCount(1);
        }
        if(key.equals("repair_kit"))coilStart=coil(now);
        stroke=now;
        amount=current;
        maximum=max;
        job=pos.immutable();
        ended=current<0 || max>0 && current>=max;
        if(key.equals("drill"))dustSite=ended?null:job;
        if(!single && !key.equals("tester") && current<0){
            cutUntil=PAST;
            job=null;
        }
        return true;
    }
    void sample(Minecraft mc,FieldPing ping,long now){
        var s=mc.player.getItemInHand(hand);
        if(!id(s).equals("finder"))return;
        equip("finder",s,index(mc),now);
        signal=now;
        bars=Mth.clamp(ping.bars(),0,4);
        sector=ping.sector();
        if(sector>=0 && sector<8)angleGoal=azimuth+Mth.wrapDegrees(-45f*sector-azimuth);
    }
    private int lifetime(){return item.equals("wedge")?14:28;}
    boolean finishing(Minecraft mc,long now){
        return !lastUnit.isEmpty() && index(mc)==slot && mc.player.getItemInHand(hand).isEmpty()
            && now>=stroke && now-stroke<lifetime();
    }
    ItemStack lastUnit(){return lastUnit;}
    float coil(double now){
        if(stroke==PAST)return 0;
        float feed=Mth.clamp((float)((now-stroke-3)/10),0,1);
        return (coilStart-56*feed*feed*(3-2*feed))%360;
    }
    ItemStack pass(Minecraft mc,double now){
        return now-flip<4 && !turnedFrom.isEmpty()?turnedFrom:mc.player.getItemInHand(hand);
    }
    private void chips(Minecraft mc,long now,boolean drilling){
        if(!mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity()!=mc.player || mc.screen!=null)return;
        long age=now-stroke;
        boolean solder=item.equals("repair_kit") && (age==7 || age==13 || age==18);
        if(!solder && (!drilling || now%3!=0))return;
        if(!(mc.hitResult instanceof BlockHitResult bh) || bh.getType()!=HitResult.Type.BLOCK)return;
        var pos=bh.getBlockPos();
        if(!pos.equals(solder?job:dustSite) || !mc.level.hasChunkAt(pos))return;
        var state=mc.level.getBlockState(pos);
        if(state.isAir())return;
        var n=Vec3.atLowerCornerOf(bh.getDirection().getNormal());
        var at=bh.getLocation().add(n.scale(.046));
        if(solder){
            mc.level.addParticle(ParticleTypes.SMOKE,at.x,at.y,at.z,0,.026,0);
        }else{
            var chip=new BlockParticleOption(ParticleTypes.BLOCK,state).setPos(pos);
            for(int i=0;i<2;i++){
                double spin=((now*37+i*127)%360)*Math.PI/180;
                mc.level.addParticle(chip,at.x,at.y,at.z,n.x*.08+Math.sin(spin)*.07,
                    n.y*.09+.044,n.z*.08+Math.cos(spin)*.07);
            }
        }
    }

    void tick(Minecraft mc,long now){
        var held=mc.player.getItemInHand(hand);
        if(finishing(mc,now)){chips(mc,now,false);return;}
        equip(id(held),held,index(mc),now);
        if(item.isEmpty())return;
        int fe=energy(item,held);
        if(fe!=stored){
            chargeGoal=fraction(fe,value(held,"capacity"));
            transfer=now;
            if(fe>stored){
                chargingUntil=now+5;
                cutUntil=PAST;
                dustSite=null;
            }else if(item.equals("drill") && mc.screen==null){
                // A vault step supplies its own contact. For an ordinary bore pin
                // the first paid hit until the stream of drilling debits stops.
                if((job==null || ended) && now>=cutUntil){
                    dustSite=mc.hitResult instanceof BlockHitResult bh && bh.getType()==HitResult.Type.BLOCK
                        ?bh.getBlockPos().immutable():null;
                }
                cutUntil=now+3;
                chargingUntil=PAST;
            }
            stored=fe;
        }
        if(held.getDamageValue()>damage)wear=now;
        damage=held.getDamageValue();
        oldCell=cell;
        cell=Mth.approach(cell,chargeGoal,.14f);
        oldDrive=drive;
        oldLid=lid;
        oldLift=lift;
        oldNeedle=needle;
        float read=0;
        boolean raised=false;
        long age=now-stroke;
        // The slowest permitted vault attempt is 600 s with twelve notches.
        boolean lock=job!=null && !ended && age>=0 && age<1040 && job.closerToCenterThan(mc.player.position(),10);
        switch(item){
            case "drill" -> {
                boolean cutting=lock || now<cutUntil;
                angle=(angle+drive*53)%360;
                drive=Mth.approach(drive,cutting?1:0,cutting?.29f:.159f);
                lid=Mth.approach(lid,now<chargingUntil?.995f:0,.16f);
                raised=cutting || now<chargingUntil;
                chips(mc,now,cutting);
            }
            case "repair_kit" -> chips(mc,now,false);
            case "tester" -> {
                raised=age>=0 && age<100 && ProbeRenderer.tracing();
                if(raised){
                    int sample=ProbeRenderer.localReading(mc);
                    if(sample!=Integer.MIN_VALUE)amount=sample;
                }
                if(raised && amount>=0)read=fraction(amount,maximum);
            }
            case "cutters" -> raised=hand==InteractionHand.MAIN_HAND && WorkshopAim.pressingCutters() &&
                now-wear>6;
            case "lock_probe" -> {
                raised=lock || job!=null && ended && age<12;
                if(raised)read=fraction(amount,maximum);
            }
            case "pack" -> read=chargeGoal;
            case "finder" -> {
                oldAzimuth=azimuth;
                azimuth=Mth.approach(azimuth,angleGoal,27f);
                raised=now-signal<=21 && now>=signal;
                array=antenna(held);
                watch=value(held,"watch")>0;
                band=value(held,"band");
            }
            case "mark" -> {
                var t=held.get(DataComponents.CUSTOM_DATA);
                tagged=t!=null && t.getUnsafe().hasUUID("frostbases_tuning");
            }
            case "spanner" -> {
                boolean note=hand==InteractionHand.MAIN_HAND && LineKey.note()!=null;
                if(note!=linked){route=now;linked=note;}
            }
            case "pass" -> {
                int next=face(held);
                if(next!=badge){
                    if((next==81 && badge==82) || (next==82 && badge==81)){
                        turnedFrom=held.getItem().getDefaultInstance();
                        turnedFrom.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(badge));
                        flip=now;
                    }
                    badge=next;
                }
                if(now-flip>8)turnedFrom=ItemStack.EMPTY;
            }
        }
        // Light damping deliberately leaves a single small overshoot on a large step.
        needleRate=(needleRate+(read-needle)*.35f)*.56f;
        needle=Mth.clamp(needle+needleRate,0,1);
        if(Math.abs(needle-read)<.00025f && Math.abs(needleRate)<.00025f){needle=read;needleRate=0;}
        lift=Mth.approach(lift,raised?1:0,raised?.22f:.15f);
    }
}
