package fw.market;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import static fw.market.SitePlan.*;

/** Server-thread move. A durable, reversible list of owned cell edits rather than a world
 * backup. The switch is between logical placements. A rollback cannot unwind a payment,
 * revert a mine roll, refund an advance, resell stock or restore an inventory. */
final class SiteMove {
    private SiteMove(){}
    static boolean harmless(ServerLevel level,BlockPos pos){
        var be=level.getBlockEntity(pos);
        if(be==null)return true;
        if(be instanceof SignBlockEntity)return true;
        if(be instanceof RandomizableContainerBlockEntity chest&&chest.getLootTable()!=null)return false;
        if(be instanceof Container c){
            if(be instanceof BaseContainerBlockEntity cupboard&&cupboard.hasCustomName())return false;
            return c.isEmpty();
        }
        if(be instanceof CampfireBlockEntity fire)return fire.getItems().stream().allMatch(s->s.isEmpty());
        return false;
    }
    static boolean similar(BlockState expected,BlockState observed){
        if(expected.equals(observed))return true;
        if(expected.isAir()&&observed.isAir())return true;
        if(!observed.is(expected.getBlock()))return false;
        if(expected.getBlock() instanceof DoorBlock)return expected.getValue(DoorBlock.FACING)==observed.getValue(DoorBlock.FACING)
            &&expected.getValue(DoorBlock.HALF)==observed.getValue(DoorBlock.HALF)
            &&expected.getValue(DoorBlock.HINGE)==observed.getValue(DoorBlock.HINGE);
        if(expected.getBlock() instanceof TrapDoorBlock)return expected.getValue(TrapDoorBlock.FACING)==observed.getValue(TrapDoorBlock.FACING)
            &&expected.getValue(TrapDoorBlock.HALF)==observed.getValue(TrapDoorBlock.HALF);
        return expected.is(Blocks.SNOW)||expected.is(Blocks.BARREL)||expected.is(Blocks.WATER_CAULDRON)
            ||expected.is(Blocks.CAMPFIRE)||expected.getBlock() instanceof CrossCollisionBlock;
    }
    private static BlockState state(ServerLevel world,CompoundTag row,String key)throws IOException{
        var tag=row.getCompound(key);
        if(!tag.contains("Name"))throw new IOException("Нет описания блока");
        var result=NbtUtils.readBlockState(world.registryAccess().lookupOrThrow(Registries.BLOCK),tag);
        if(!NbtUtils.writeBlockState(result).equals(tag))throw new IOException("Пропал вариант блока · "+tag.getString("Name"));
        return result;
    }
    static CompoundTag change(BlockPos pos,BlockState old,BlockState next){
        CompoundTag e=new CompoundTag();e.putLong("pos",pos.asLong());
        e.put("from",NbtUtils.writeBlockState(old));e.put("to",NbtUtils.writeBlockState(next));return e;
    }
    private static void set(ServerLevel level,BlockPos pos,BlockState next)throws IOException{
        if(level.getBlockState(pos).equals(next))return;
        if(!harmless(level,pos))throw SiteCheck.bad("Есть содержимое или чужие данные",pos);
        if(groundwork.Groundwork.protects(level,pos)){
            var prev=level.getBlockState(pos);
            if(!(prev.isAir()||prev.is(Market.BOARD.get())||prev.is(Blocks.LIGHT))||
               !(next.isAir()||next.is(Market.BOARD.get())||next.is(Blocks.LIGHT)))
                throw SiteCheck.bad("Защита площади",pos);
            try{
                Method put=groundwork.Groundwork.class.getDeclaredMethod("setMerchantDockBlock",ServerLevel.class,BlockPos.class,BlockState.class);
                put.setAccessible(true);put.invoke(null,level,pos,next);
            }catch(ReflectiveOperationException e){throw new IOException("Нет доступа к служебной опоре",e);}
        }else level.setBlock(pos,next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
        if(!level.getBlockState(pos).equals(next))throw SiteCheck.bad("Отказ записи",pos);
    }
    private static void writeSign(ServerLevel level,SiteFrame f){
        BlockPos at=switch(f.id()){
            case "crow"->f.local(0,0,3);
            case "beaver"->f.local(-3,0,3);
            case "yeti"->f.local(4,2,0);
            default->null;
        };
        if(at==null||!(level.getBlockEntity(at) instanceof SignBlockEntity sign))return;
        String[] lines=switch(f.id()){
            case "crow"->new String[]{"Ворон","Обмен наверху","По лестнице","к прилавку"};
            case "beaver"->new String[]{"Шахта бобра","Один выбор на мир","Поговори","с бобром у вагона"};
            default->new String[]{"","Баня Йети","Дверь открыта",""};
        };
        var side=sign.getFrontText();for(int i=0;i<lines.length;i++)side=side.setMessage(i,Component.literal(lines[i]));
        sign.setText(side,true);sign.setWaxed(true);sign.setChanged();
        level.sendBlockUpdated(at,level.getBlockState(at),level.getBlockState(at),Block.UPDATE_CLIENTS);
    }
    private static boolean gate(SitePlan h,BlockPos local){
        if(!h.id.equals("beaver")||local.getY()<0||local.getY()>3||local.getZ()!=0)return false;
        for(int x:new int[]{-7,0,7})if(Math.abs(x-local.getX())<=1)return true;
        return false;
    }
    private static boolean service(BlockState s){
        return s.is(Market.BOARD.get())||s.is(Blocks.LIGHT)||s.is(Blocks.BARRIER);
    }
    // Existing map decor was never ours. Release only matching, known service cells.
    private static void release(SiteBook book,SiteFrame f,ListTag edits,CompoundTag newRow)throws IOException{
        if(f.road()||f.mode().equals("off"))return;
        var level=book.level;var h=book.design(f);
        if(!f.mode().equals("build")){
            ListTag reserve=new ListTag();
            for(var e:h.cells.entrySet())if(service(e.getValue())&&!f.mode().equals("bind")){
                var p=f.anchor().offset(e.getKey().rotate(f.spin()));
                var expected=h.turn(e.getValue(),f);
                if(level.getBlockState(p).equals(expected)){
                    var delta=change(p,expected,Blocks.AIR.defaultBlockState());edits.add(delta);
                    reserve.add(delta.copy());
                }
            }
            if(!reserve.isEmpty())newRow.put("released",reserve);
            return;
        }
        var owned=book.document.getCompound("sites").getCompound(f.id()).getList("owned",Tag.TAG_COMPOUND);
        var bases=Territory.bases(level,true);
        for(int i=owned.size()-1;i>=0;i--){
            var edit=owned.getCompound(i);var pos=BlockPos.of(edit.getLong("pos"));
            var local=f.source(pos).subtract(f.origin());
            var prev=level.getBlockState(pos);var expected=state(level,edit,"to");
            boolean opened=gate(h,local)&&(prev.isAir()||prev.is(Blocks.RAIL))&&SiteActors.openLane(level,local.getX());
            boolean snow=Grove.active(f)&&expected.isAir()&&prev.is(Blocks.SNOW);
            if(!similar(expected,prev)&&!snow&&!opened&&!(expected.is(Blocks.SNOW)&&prev.isAir()))
                throw SiteCheck.bad("Изменилась служебная постройка. Ничего не удалено",pos);
            if(bases.blocked(pos)||!harmless(level,pos))throw SiteCheck.bad("Есть содержимое или право на участок",pos);
            BlockState original=state(level,edit,"from");
            if(!prev.equals(original))edits.add(change(pos,prev,original));
        }
    }
    private static void install(SiteBook book,SiteCheck.Candidate c,CompoundTag newRow,ListTag edits)throws IOException{
        var f=c.frame();var h=book.design(f);
        if(f.road()){
            if(!c.csv().isEmpty())newRow.putByteArray("course",c.csv().getBytes(StandardCharsets.UTF_8));
            return;
        }
        if(!f.mode().equals("build"))return;
        var placed=new ListTag();
        for(var e:h.cells.entrySet()){
            BlockPos local=e.getKey();var pos=f.anchor().offset(local.rotate(f.spin()));
            var prev=book.level.getBlockState(pos);
            var expected=h.turn(e.getValue(),f);
            if(SiteCheck.shore(f,local,book.level,pos,prev))continue;
            if(expected.equals(prev)||expected.isAir()&&prev.isAir())continue;
            var delta=change(pos,prev,expected);edits.add(delta);placed.add(delta.copy());
        }
        if(Grove.active(f)){
            // checkBuilding has just verified the complete footprint, including
            // every open square. Keep its original state in the same journal.
            for(BlockPos pos:BlockPos.betweenClosed(c.box().low(),c.box().high())){
                var local=f.source(pos).subtract(f.origin());
                if(h.cells.containsKey(local))continue;
                var was=book.level.getBlockState(pos);
                // Snow on twigs must come away with them instead of floating above the path.
                if(was.isAir()||local.getY()==-1&&SiteCheck.clear(was))continue;
                var cut=change(pos,was,Blocks.AIR.defaultBlockState());
                edits.add(cut);placed.add(cut.copy());
            }
        }
        newRow.put("owned",placed);
    }
    private static Path undo(SiteBook b){return b.dir.resolve("snapshot-"+b.edition+".nbt");}
    static CompoundTag undoData(SiteBook b)throws IOException{
        var path=undo(b);
        if(!Files.isRegularFile(path))throw new IOException("Снимка предыдущего размещения нет");
        return read(b,path);
    }
    static CompoundTag read(SiteBook b,Path path)throws IOException{
        var doc=NbtIo.readCompressed(path,NbtAccounter.create(98L*1024*1024));
        if(!doc.hasUUID("world")||!doc.getUUID("world").equals(b.token))throw new IOException("Снимок от другой карты");
        return doc;
    }
    static SiteCheck from(SiteBook b,Map<String,SiteFrame> map)throws IOException{
        var check=new SiteCheck(b);
        for(var f:map.values())check.add(f,b.survey(f));
        return check;
    }
    private static SiteFrame archived(SiteBook b,CompoundTag row,String id){
        var base=b.defaults.get(id);
        if(row.isEmpty())return new SiteFrame(id,base.origin(),base.origin(),0,b.edition+1,base.mode(),base.design());
        return new SiteFrame(id,base.origin(),BlockPos.of(row.getLong("anchor")),row.getInt("yaw"),b.edition+1,
            row.getString("mode"),row.getString("design"));
    }
    static SiteCheck rewind(SiteBook b,CompoundTag journal)throws IOException{
        var check=new SiteCheck(b);var prior=journal.getCompound("from").getCompound("sites");
        for(String id:journal.getCompound("changes").getAllKeys()){
            var old=prior.getCompound(id);
            check.add(archived(b,old,id),SiteBook.custom(old));
        }
        return check;
    }
    static CompoundTag plan(SiteCheck check,boolean rollback)throws IOException{
        var b=check.book;
        if(!b.issue.isEmpty()||Files.exists(b.journal))throw new IOException("Сначала sites recover");
        check.validate();
        var doc=new CompoundTag();var rows=new CompoundTag();doc.put("changes",rows);
        if(check.proposed.isEmpty())return doc;
        var next=b.next();
        CompoundTag last=rollback?undoData(b):null;
        for(var c:check.proposed.values()){
            String id=c.id();var frame=c.frame();
            var row=SiteBook.row(frame);ListTag edits=new ListTag();
            release(b,b.get(id),edits,row);
            if(last!=null){
                // Restore only the old placement template and map-owned cells. The ledgers
                // of both shops and quests stay current even after many shifts.
                var old=last.getCompound("from").getCompound("sites").getCompound(id);
                if(!old.isEmpty()){
                    row=old.copy();row.putLong("revision",frame.revision());
                }
                ListTag source=last.getCompound("changes").getList(id,Tag.TAG_COMPOUND);
                if(frame.mode().equals("build")){
                    for(Tag obj:row.getList("owned",Tag.TAG_COMPOUND)){
                        var v=(CompoundTag)obj;
                        var pos=BlockPos.of(v.getLong("pos"));var prev=b.level.getBlockState(pos);
                        if(!similar(state(b.level,v,"from"),prev))throw SiteCheck.bad("Прежняя опора изменилась",pos);
                        edits.add(change(pos,prev,state(b.level,v,"to")));
                    }
                }else if(frame.mode().equals("legacy")&&!frame.road()){
                    var box=b.design(frame).box(frame);
                    for(Tag obj:source){
                        var e=(CompoundTag)obj;var pos=BlockPos.of(e.getLong("pos"));
                        if(!box.has(pos))continue;
                        var prev=state(b.level,e,"from");
                        if(!service(prev))continue;
                        if(!b.level.getBlockState(pos).isAir())throw SiteCheck.bad("Занята прежняя опора",pos);
                        edits.add(change(pos,Blocks.AIR.defaultBlockState(),prev));
                    }
                }
            }else install(b,c,row,edits);
            next.getCompound("sites").put(id,row);rows.put(id,edits);
        }
        doc.put("from",b.document.copy());doc.put("to",next);if(b.token!=null)doc.putUUID("world",b.token);return doc;
    }
    private static void writeCells(SiteBook book,CompoundTag journal,boolean forward)throws IOException{
        var edits=journal.getCompound("changes");var level=book.level;
        var todo=new LinkedHashMap<BlockPos,BlockState>();
        for(String id:edits.getAllKeys()){
            var list=edits.getList(id,Tag.TAG_COMPOUND);
            for(int i=0;i<list.size();i++){
                var delta=list.getCompound(forward?i:list.size()-1-i);
                BlockPos pos=BlockPos.of(delta.getLong("pos"));
                var was=state(level,delta,forward?"from":"to");
                var next=state(level,delta,forward?"to":"from");
                var here=level.getBlockState(pos);
                if(here.equals(next))continue;
                if(!similar(here,was)||!harmless(level,pos))throw SiteCheck.bad("Конфликт блока. Данные не перезаписаны",pos);
                if(todo.put(pos,next)!=null)throw SiteCheck.bad("Двойная запись",pos);
            }
        }
        for(var pair:todo.entrySet())set(level,pair.getKey(),pair.getValue());
    }
    static String apply(SiteCheck check,boolean rollback)throws IOException{
        SiteBook b=check.book;
        if(check.proposed.isEmpty())return "Привязки уже совпадают. Мир не изменялся.";
        check.validate();
        b.authorize();
        var txn=plan(check,rollback);
        b.moving.addAll(check.proposed.keySet());
        try{
            close(b);
            Ledger.write(b.journal,txn);
            finish(b,txn,true);
            return "Применено · "+String.join(", ",check.proposed.keySet())+" · ревизия "+b.edition;
        }catch(Exception e){
            if(Files.exists(b.journal))b.issue="Остановлено · "+e.getMessage()+". Проверь площадку, затем sites recover.";
            else b.moving.clear();
            throw new IOException("Перенос не завершён. "+e.getMessage(),e);
        }
    }
    static String recover(SiteBook b,boolean warm)throws IOException{
        if(!Files.exists(b.journal))return "Незавершённых перемещений нет.";
        var txn=read(b,b.journal);
        var check=new SiteCheck(b);
        var changed=txn.getCompound("changes").getAllKeys();
        for(String id:changed){
            for(String side:List.of("from","to")){
                var row=txn.getCompound(side).getCompound("sites").getCompound(id);
                var f=archived(b,row,id);
                if(!f.road()&&!f.mode().equals("off"))SiteCheck.chunkRange(check.chunks,b.design(f).box(f),0);
            }
        }
        if(warm)return "Подгружаю чанки · "+check.warm();
        check.requireChunks();
        if(!Ledger.idle())throw new IOException("Касса занята");
        boolean forward=b.edition==txn.getCompound("to").getLong("edition");
        if(!forward&&b.edition!=txn.getCompound("from").getLong("edition"))throw new IOException("Разные ревизии. Нужна сверка.");
        b.moving.addAll(changed);close(b);
        finish(b,txn,forward);
        return (forward?"Завершено":"Восстановлено прежнее размещение")+" · ревизия "+b.edition;
    }
    private static void close(SiteBook b){
        for(String id:b.moving){
            Page.closeSite(id);
            if(id.equals(Journey.currentSite())&&Foma.live!=null)Foma.live.trunk.close();
            SiteActors.close(b,id);
        }
    }
    private static void finish(SiteBook b,CompoundTag txn,boolean forward)throws IOException{
        var changed=Set.copyOf(b.moving);
        var target=txn.getCompound(forward?"to":"from");
        writeCells(b,txn,forward);
        // Flush the changed chunks while the pending record still exists. Recovery before
        // live.nbt is published restores the earlier geometry. After it, complete forward.
        b.level.save(null,true,false);
        if(forward){
            Ledger.write(b.live,target);
            b.load(target);
        }else b.load(target);
        for(String id:changed){
            var f=b.get(id);
            if(f.mode().equals("build"))writeSign(b.level,f);
            if(!f.road())SiteActors.activate(b,f);
        }
        Journey.changeSites(changed,b.level);
        b.level.save(null,true,false);
        b.export();
        Path dst=forward?undo(b):b.dir.resolve("recovered-"+UUID.randomUUID()+".nbt");
        Files.move(b.journal,dst,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        b.issue="";b.moving.clear();SiteActors.syncAll(b);
    }
}
