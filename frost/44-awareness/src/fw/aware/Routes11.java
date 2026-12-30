package fw.aware;

import fw.tracks.Tracks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static fw.aware.Pilgrimage.*;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye")
public final class Routes11 {
    // Two crossing lines, identical to ordinary server footprints. The decoy repeats a foot.
    static boolean snow(ServerPlayer p,Trial q){
        var r=q.run;Vec3 front=Steel.face(p);
        for(double rotate:new double[]{0,.32,-.32,.7,-.7}){
            var dir=front.yRot((float)rotate);var side=dir.cross(NorthIce.Y);
            var mid=p.position().add(dir.scale(4));
            boolean ok=true;
            for(int path=0;path<2&&ok;path++){
                Vec3 along=path==0?dir:side,across=along.cross(NorthIce.Y);
                for(int i=0;i<9;i++){
                    boolean left=(i%2==0)^(path==1&&(i==1||i==6));
                    Vec3 pt=mid.add(along.scale((i-4)*.79+(path==1?.36:0))).add(across.scale(left?-.14:.14));
                    Vec3 at=Aim.floor(p,pt,.85,1.3);
                    if(at==null||!Aim.dry(p,at,.48,1.75)||!Tracks.stamp(p.serverLevel(),at,along,path==0?r.right:r.wrong,left,path==1,4800)){
                        ok=false;break;
                    }
                    if(path==0)r.way.add(at);
                }
            }
            if(ok){
                Tracks.syncSkills(p);
                say(p,"§eУ подделки дважды повторяется одна и та же нога. Присядьте и нажмите ПКМ пустой рукой по трём разным отпечаткам подделки.");
                return true;
            }
            r.way.clear();Tracks.clearTrail(p.serverLevel(),r.right);Tracks.clearTrail(p.serverLevel(),r.wrong);
        }
        return Trials11.fail(p,"Нужна ровная снежная поляна шириной 8 блоков перед вами");
    }
    static boolean read(ServerPlayer p,Trial q,Tracks.Print f){
        var r=q.run;
        if(f==null){Cloak.msg(p,"Наведитесь точнее на отпечаток");return true;}
        if(q.progress>0)return true;
        if(!r.wrong.equals(f.chain())){r.checkedSteps.clear();Cloak.msg(p,"След не подходит · найдите поддельную дорожку");return true;}
        r.checkedSteps.add(f.id());
        ChapterFX.mark(p,FALSE_TRAIL,ChapterFX.TRACK,null,40,2,f.pos(),f.pos().add(Tracker11.dir(f)));
        if(r.checkedSteps.size()<3)Cloak.msg(p,"Проверено · "+r.checkedSteps.size()+" / 3");
        else{
            q.progress=1;r.slot=0;
            say(p,"§aПодделка найдена. Вернитесь к началу второй дорожки и пройдите до конца по её следам.");
        }
        return true;
    }
    static void walk(ServerPlayer p,Trial q,long t){
        if(q.progress==0)return;
        var r=q.run;var next=r.way.get(r.slot);
        if(t%6==0&&Melee.clear(p,p.getEyePosition(),next.add(0,.15,0)))
            ChapterFX.mark(p,THREAD,ChapterFX.TRACK,null,9,0,next,next.add(r.way.get(1).subtract(r.way.getFirst())));
        if(r.slot!=0&&(next.distanceToSqr(p.position())>7||t-r.started>80)){
            r.slot=0;Cloak.msg(p,"Цепочка потеряна · вернитесь к началу");return;
        }
        if(!p.onGround()||p.distanceToSqr(next)>.55||Tracks.near(p,1.15).stream().noneMatch(f->r.right.equals(f.chain())&&next.distanceToSqr(f.pos())<.05))return;
        r.started=t;
        if(++r.slot==r.way.size())step(p,q,2);
    }
    static BlockPos fire(ServerPlayer p,Vec3 at,int range){
        BlockPos best=null;double limit=range*range;var centre=BlockPos.containing(at);
        for(var pos:BlockPos.betweenClosed(centre.offset(-range,-2,-range),centre.offset(range,2,range))){
            double d=at.distanceToSqr(pos.getCenter());if(d>limit||!p.level().hasChunkAt(pos))continue;
            var state=p.level().getBlockState(pos);
            if(state.getBlock() instanceof CampfireBlock&&state.getValue(CampfireBlock.LIT)&&
                Melee.clear(p,at.add(0,1.08,0),pos.getCenter().add(0,.12,0))){best=pos.immutable();limit=d;}
        }
        return best;
    }
    public static boolean cooking(ServerPlayer p){return Trials11.active(p,14)!=null;}
    public static void start(ServerPlayer p,CampfireBlockEntity hearth,int i){
        var q=Trials11.active(p,14);if(q==null||i<0||i>=hearth.getItems().size())return;
        var r=q.run;var pos=hearth.getBlockPos();
        if(r.fire==null)winter(p,q,0);
        if(r.fire==null||!r.fire.equals(pos))return;
        var item=hearth.getItems().get(i);
        var recipe=p.level().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CAMPFIRE_COOKING,
            new net.minecraft.world.item.crafting.SingleRecipeInput(item),p.level());
        if(recipe.isPresent()&&recipe.get().value().getResultItem(p.registryAccess()).has(DataComponents.FOOD)){
            r.slot=i;r.weapon=item;
        }
    }
    public static void served(CampfireBlockEntity hearth,int i){
        for(var pair:trials.entrySet()){
            var q=pair.getValue();var p=pair.getKey();
            if(q.id!=14||p.level()!=hearth.getLevel())continue;
            var r=q.run;
            if(r.slot!=i||r.weapon!=hearth.getItems().get(i)||r.fire==null||!r.fire.equals(hearth.getBlockPos()))continue;
            if(!r.meal){r.meal=true;Cloak.msg(p,"Еда готова · встретьте рассвет у костра");}
            r.weapon=null;
        }
    }
    static void clear(Trials11.Run r){r.fire=null;r.weapon=null;r.meal=false;r.night=-1;r.poked=false;}
    static void chilled(ServerPlayer p,Trial q){
        if(q.run.fire!=null){clear(q.run);Cloak.msg(p,"Переохлаждение · начните стоянку заново");}
    }
    static void winter(ServerPlayer p,Trial q,long t){
        if(t%5!=0)return;
        var r=q.run;long day=p.level().getDayTime();long date=Math.floorDiv(day,24000);long hour=Math.floorMod(day,24000);
        if(r.fire!=null&&p.distanceToSqr(r.fire.getCenter())>25){
            boolean ok=r.poked&&r.meal&&r.biomes.add(r.biome);clear(r);
            if(ok)step(p,q,2);else Cloak.msg(p,"Вы покинули стоянку раньше времени");
            return;
        }
        var a=fire(p,p.position(),5);
        if(r.fire!=null&&(!r.fire.equals(a)||p.isPassenger())){
            clear(r);Cloak.msg(p,"Костёр потерян · начните стоянку заново");return;
        }
        if(a==null)return;
        if(r.fire==null){
            var h=p.level().getBiome(a);
            if(h.value().getPrecipitationAt(a)!=Biome.Precipitation.SNOW)return;
            var biome=h.unwrapKey().map(k->k.location().toString()).orElse(null);
            if(biome==null||r.biomes.contains(biome))return;
            r.biome=biome;r.fire=a;
            say(p,"§6Стоянка найдена · приготовьте еду на костре и останьтесь до утра.");
        }
        if(hour>=12500&&hour<=23200)r.night=date;
        if(!r.poked&&r.meal&&r.night>=0&&date>r.night){
            r.poked=true;Cloak.msg(p,"Рассвело · теперь отойдите на 6 блоков");
        }
    }

    static boolean patrol(ServerPlayer p,Trial q){
        var r=q.run;var origin=p.blockPosition();double best=Double.MAX_VALUE;
        for(var pos:BlockPos.betweenClosed(origin.offset(-18,-3,-18),origin.offset(18,3,18))){
            double d=pos.getCenter().distanceToSqr(p.position());if(d<45||d>324||!p.level().hasChunkAt(pos))continue;
            var b=p.level().getBlockState(pos);
            if(!b.is(BlockTags.DOORS)||b.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
            Vec3 dr=pos.getCenter().subtract(p.position()).normalize();
            var near=pos.getCenter().subtract(dr.scale(.82));
            double score=d-80*dr.dot(Steel.face(p));
            if(score<best&&Melee.clear(p,p.getEyePosition(),near)){r.door=pos.immutable();best=score;}
        }
        if(r.door==null)return Trials11.fail(p,"Встаньте в 7–18 блоках от видимой двери и посмотрите на неё");
        var delta=r.door.getBottomCenter().subtract(p.position());
        r.origin=p.position();r.side=delta.multiply(1,0,1).normalize().cross(NorthIce.Y);
        var m=Magic.of(p);
        for(int i=0;i<2;i++){
            boolean placed=false;
            for(double offset:new double[]{1.14,.73,1.65}){
                var pos=p.position().add(delta.scale(i==0?.33:.69)).add(r.side.scale(offset*(i==0?1:-1)));
                var at=Aim.floor(p,pos,1.1,1.6);
                if(Pilgrimage.guide(q,m,at)){placed=true;break;}
            }
            if(!placed)return Trials11.fail(p,"К двери нужна дорожка шириной хотя бы три блока");
        }
        say(p,"§eПройдите в приседе за спиной каждого часового на расстоянии до двух блоков. В конце коснитесь двери правой кнопкой.");
        return true;
    }
    static void stealth(ServerPlayer p,Trial q,long t){
        var r=q.run;var door=r.door.getCenter();
        if(t%12==0&&door.distanceToSqr(p.position())<400)
            ChapterFX.mark(p,GLOOM,ChapterFX.MARKER,null,16,1,door,door.add(0,.6,0));
        for(int i=0;i<2;i++){
            var guard=q.guides.get(i);long age=t-q.start;
            var normal=r.side.scale(i==0?1:-1).yRot((float)Math.sin(age*.047+i*2.7)*.79f);
            guard.face(guard.position().add(normal.scale(4)));
            var to=p.position().subtract(guard.position());double dist=to.lengthSqr();
            double cosine=to.multiply(1,0,1).normalize().dot(normal);
            boolean visible=dist<42&&Awareness.visible(guard,p);
            if(visible&&cosine<-.45&&dist<4.8&&p.isShiftKeyDown()&&r.checked.add(guard.getUUID())){
                step(p,q,3);ChapterFX.mark(p,GLOOM,ChapterFX.SIGHT,guard,22,1,p.getEyePosition(),guard.getEyePosition());
            }
            var eye=r.patrol.get(guard);
            if(visible&&age>12&&(cosine>.34||dist<.36||!p.isShiftKeyDown()&&dist<9)){
                if(eye==null){eye=new Awareness.Watch(p,t,false);r.patrol.put(guard,eye);}
                if(t-eye.start>=Awareness.TIME){
                    Awareness.send(guard,eye,1);r.patrol.remove(guard);say(p,"§cВас заметили · испытание окончено");Pilgrimage.stop(p);return;
                }
                if((t-eye.start)%5==0)Awareness.send(guard,eye,0);
            }else if(eye!=null){r.patrol.remove(guard);Awareness.send(guard,eye,-1);}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void touch(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var q=Trials11.active(p,18);
        if(q==null||q.progress<2||p.distanceToSqr(e.getPos().getCenter())>24||!p.level().getBlockState(e.getPos()).is(BlockTags.DOORS))return;
        if(e.getPos().equals(q.run.door)||e.getPos().equals(q.run.door.above()))step(p,q,3);
    }
    static void tick(ServerPlayer p,Trial q,long t){
        switch(q.id){
            case 13 -> walk(p,q,t);
            case 14 -> winter(p,q,t);
            case 18 -> stealth(p,q,t);
        }
    }
}
