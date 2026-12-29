package frostdeath;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

/** Operates only on the scenery journal. Never rewinds a player or a lot. All commands are on the
 * same server thread as purchases. World saves bracket the small, replayable placement intent. */
final class GarageMove {
    private final Shipping road;
    private final ServerLevel level;
    private final Path folder,active,redo,backup,exclusions;
    private GarageLayout current,previous;
    private boolean changing,blocked;
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    GarageMove(Shipping shipping){
        road=shipping;level=road.game.server.overworld();
        folder=road.game.server.getWorldPath(LevelResource.ROOT).resolve("frost-death");
        active=folder.resolve("garage.nbt");redo=folder.resolve("garage-pending.nbt");
        backup=folder.resolve("garage-before.nbt");exclusions=folder.resolve("garage-exclusions.txt");
    }
    boolean blocked(){return blocked||changing;}
    GarageLayout current(){return current;}
    GarageLayout previous(){return previous;}
    String info(){
        return current==null?"Гараж пока не привязан. Подготовьте пустую площадку 19 × 17, высота 9.":
            current.describe()+" · ревизия "+road.placement+(blocked?" · обслуживание приостановлено":"");
    }
    boolean protectedAt(ServerLevel world,BlockPos pos){
        return !changing&&level==world&&current!=null&&current.area().contains(pos.getCenter());
    }
    boolean protectedBox(ServerLevel world,AABB region){
        return !changing&&level==world&&current!=null&&current.area().intersects(region);
    }
    void startup()throws IOException {
        if(Campaign.DEMO)return;
        if(Files.exists(redo))finish(Integrity.read(redo));
        if(Files.exists(active)){
            var record=Integrity.read(active);
            if(!record.getString("key").equals(GarageLayout.KEY))throw new IOException("Другой гараж в сохранении.");
            var layout=GarageLayout.read(record.getCompound("active"));
            var old=record.contains("previous")?GarageLayout.read(record.getCompound("previous")):null;
            loadStored(layout);
            export(layout);
            install(layout,old,record.getLong("revision"));
            try{interactions(layout);}
            catch(IllegalArgumentException ex){
                blocked=true;
                System.err.println("[FrostDeath] Приёмка приостановлена: "+ex.getMessage());
            }
        }
        TrailEvents.subscribe(road.game.server,road.actor::fact,false);
    }
    private void install(GarageLayout plan,GarageLayout old,long revision){
        if(road.partner==null)Contraband.register(road.game.server,new Reception(road,plan.site()));
        else if(road.partner instanceof Reception rx)rx.move(plan.site());
        else throw new IllegalStateException("Другая приёмка уже зарегистрирована.");
        previous=old;current=plan;road.placement=revision;
        road.workshop.bind(plan.sleeve(),plan.press(),plan.lever());
        road.actor.relocate(plan);road.floor.bind(plan);road.garage.relocate();road.desk.invalidate();
        road.game.relocate();
        blocked=false;
    }
    private void loadStored(GarageLayout p){
        var box=p.area();
        for(int x=(int)box.minX>>4;x<=((int)box.maxX-1)>>4;x++)
            for(int z=(int)box.minZ>>4;z<=((int)box.maxZ-1)>>4;z++)level.getChunk(x,z);
    }
    private static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    private static void stop(String reason,BlockPos at){
        throw new IllegalArgumentException(reason+" · "+at.toShortString());
    }
    private void interactions(GarageLayout p){
        var desk=level.getBlockState(p.counter());
        if(!desk.is(p.bind()?Blocks.SMITHING_TABLE:FrostDeath.COUNTER.get()))stop("Нет стойки",p.counter());
        if(!level.getBlockState(p.sleeve()).is(Blocks.STONECUTTER))stop("Нужен камнерез",p.sleeve());
        if(!level.getBlockState(p.press()).is(Blocks.GRINDSTONE))stop("Нужно точило",p.press());
        var input=level.getBlockState(p.lever());
        if(!input.is(Blocks.LEVER)&&!Arbor.has(input,Arbor.Part.PRESS))stop("Нужен пресс или рычаг",p.lever());
    }
    // Optional server-to-server compatibility file. Coordinates never enter a player payload.
    private void export(GarageLayout plan)throws IOException{
        var b=plan.area();
        String box="garage "+(int)b.minX+" "+(int)b.minY+" "+(int)b.minZ+" "+
            ((int)b.maxX-1)+" "+((int)b.maxY-1)+" "+((int)b.maxZ-1)+"\n";
        var to=folder.resolve("garage-bounds.txt");
        if(Files.exists(to)&&Files.readString(to).equals(box))return;
        var tmp=folder.resolve("garage-bounds.txt.new");
        Files.writeString(tmp,box);
        Files.move(tmp,to,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    boolean intact(){
        if(current==null||blocked())return false;
        // Never load a remote chunk to find the counter. Locks survive chunk unload.
        if(!level.hasChunkAt(current.counter())||!level.hasChunkAt(current.sleeve())||
           !level.hasChunkAt(current.press())||!level.hasChunkAt(current.lever()))return true;
        try{interactions(current);return true;}
        catch(IllegalArgumentException ex){
            blocked=true;road.desk.invalidate();road.game.relocate();
            System.err.println("[FrostDeath] Приёмка приостановлена: "+ex.getMessage());
            return false;
        }
    }
    private void checkSpaces(GarageLayout plan)throws IOException{
        exclude(plan,exclusions);
        var market=level.getServer().getWorldPath(LevelResource.ROOT).resolve("frost-market-sites");
        require(!Files.exists(market.resolve("pending.nbt")),"Сначала завершите перенос рынка. Его границы могут измениться.");
        exclude(plan,market.resolve("bounds.txt"));
    }
    private void exclude(GarageLayout plan,Path file)throws IOException{
        if(!Files.exists(file))return;
        int n=0;
        for(var raw:Files.readAllLines(file)){
            n++;String s=raw.split("#",2)[0].strip();
            if(s.isEmpty())continue;
            var fields=s.split("\\s+");
            require(fields.length==7,"Проверьте "+file.getFileName()+", строка "+n);
            int[] p=Arrays.stream(fields).skip(1).mapToInt(Integer::parseInt).toArray();
            if(AABB.encapsulatingFullBlocks(new BlockPos(p[0],p[1],p[2]),new BlockPos(p[3],p[4],p[5])).intersects(plan.area()))
                throw new IllegalArgumentException("Занятая зона "+fields[0]+".");
        }
    }
    private void checkSpace(GarageLayout plan,boolean original)throws IOException {
        var box=plan.area();
        require(box.minY>=level.getMinBuildHeight()&&box.maxY<=level.getMaxBuildHeight(),"Не хватает высоты.");
        require(level.getWorldBorder().isWithinBounds(BlockPos.containing(box.minX,box.minY,box.minZ))&&
            level.getWorldBorder().isWithinBounds(BlockPos.containing(box.maxX-1,box.maxY-1,box.maxZ-1)),"За границей мира.");
        for(int x=(int)box.minX>>4;x<=((int)box.maxX-1)>>4;x++)
            for(int z=(int)box.minZ>>4;z<=((int)box.maxZ-1)>>4;z++)
                require(level.hasChunk(x,z),"Чанки площадки ещё не загружены. Подойдите к краю участка и повторите.");
        require(level.getEntities((net.minecraft.world.entity.Entity)null,box,
            e->e.isAlive()&&!e.isSpectator()&&!(e instanceof net.minecraft.world.entity.ExperienceOrb)
                &&!(original&&e instanceof BayProp part&&road.floor.owns(part))).isEmpty(),
            "Уберите игроков, предметы, транспорт и других обитателей с площадки.");
        for(var l:road.store.all())if(Dispatch.anchor(l)&&box.contains(l.place.getCenter()))
            throw new IllegalArgumentException("В зоне остался огонь или тайник. Он не переносится.");
        if(!original)checkSpaces(plan);
        var query=ShelterFootprint.in(level);
        for(int x=-9;x<=9;x++)for(int z=-6;z<=10;z++)for(int y=-1;y<=8;y++){
            var at=plan.at(x,y,z);
            var state=level.getBlockState(at);
            if(!state.getFluidState().isEmpty())stop("Вода или лава",at);
            if(state.hasBlockEntity()||level.getBlockEntity(at)!=null)stop("Блок с хранилищем или данными",at);
            if(state.is(FrostDeath.CAIRN.get()))stop("Огонь или тайник",at);
            try{
                if(query.occupied(at))stop("Граница базы",at);
            }catch(ReflectiveOperationException|LinkageError e){throw new IllegalArgumentException("Не удалось проверить реестр баз.");}
            if(original)continue;
            if(y==-1&&!plan.bind()&&!state.isFaceSturdy(level,at,Direction.UP))stop("Нужен сплошной фундамент",at);
            if(!plan.bind()&&y>=0&&!state.isAir())stop("Площадка занята, проверьте высоту и потолок",at);
            if(plan.bind()){
                boolean actorLine=x>=-5&&x<=0&&z>=-2&&z<=-1;
                boolean approach=x>=-6&&x<=6&&z>=1&&z<=10;
                boolean lane=approach||actorLine||(x>=2&&x<=6&&z>=-2&&z<=0);
                if(lane&&y==0&&!state.isFaceSturdy(level,at,Direction.UP)){
                    // The last four metres may be an outside path one step lower.
                    if(z<7||!state.getCollisionShape(level,at).isEmpty()||
                        !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP))stop("Нет пола в проходе",at);
                }
                if(lane&&y>0&&y<=(actorLine?2:3)&&!state.getCollisionShape(level,at).isEmpty())stop("Закрыт проход",at);
                if(state.is(FrostDeath.COUNTER.get()))stop("Для привязки используйте кузнечный стол",at);
            }
        }
        if(plan.bind())interactions(plan);
        if(original)for(var e:plan.blocks().entrySet())
            if(!level.getBlockState(e.getKey()).equals(e.getValue()))stop("Прежняя сцена изменена, посторонний блок сохранён",e.getKey());
    }
    private void payments(){
        for(var l:road.store.all())if(Dispatch.pending(l)){
            var invoice=Invoice.read(l.policy.getCompound("pending"));
            if(!GarageLayout.KEY.equals(invoice.ticket().site()))continue;
            var port=CashPort.get(level.getServer());
            var reply=CashPort.Reply.PENDING;
            if(port!=null&&invoice.request().contains("cash28"))
                try{reply=port.call(invoice,CashPort.Step.CHECK);}catch(RuntimeException|LinkageError ignored){}
            require(reply==CashPort.Reply.HELD&&Workshop.held(l),
                "Есть неподтверждённый чек. Сначала завершите сверку у стойки.");
        }
    }
    String check(GarageLayout plan)throws IOException{
        require(!Campaign.DEMO&&road.store.ready()&&(road.partner==null||road.partner instanceof Reception),
            "Нужна отдельная копия кампании без учебной стойки.");
        require(plan!=null,"Нет предыдущего размещения.");
        if(plan.equals(current)){interactions(plan);return "Это размещение уже активно. "+info();}
        require(current==null||!current.area().intersects(plan.area()),"Старая и новая площадки пересекаются.");
        if(current!=null){loadStored(current);checkSpace(current,true);}
        checkSpace(plan,false);payments();
        return plan.describe()+" · можно применить. Блоков шаблона "+plan.blocks().size()+".";
    }
    void move(GarageLayout plan)throws IOException{
        require(!changing&&!Files.exists(redo),"Есть незавершённый перенос.");
        changing=true;
        try{
            check(plan);
            if(plan.equals(current)){export(plan);blocked=false;return;}
            var tx=new CompoundTag();
            tx.putString("key",GarageLayout.KEY);tx.putLong("revision",road.placement+1);
            tx.put("active",plan.tag());
            if(current!=null)tx.put("previous",current.tag());
            // Only module-owned positions are recorded. The accepted new substrate is air.
            var before=new CompoundTag();
            before.putLong("revision",road.placement);
            if(current!=null)before.put("active",current.tag());
            if(previous!=null)before.put("previous",previous.tag());
            Integrity.atomic(backup,before);
            Integrity.atomic(redo,tx);
            finish(tx);
            install(plan,current,tx.getLong("revision"));
        }finally{
            changing=false;
            if(Files.exists(redo))blocked=true;
        }
    }
    private void finish(CompoundTag tx)throws IOException{
        var plan=GarageLayout.read(tx.getCompound("active"));
        var old=tx.contains("previous")?GarageLayout.read(tx.getCompound("previous")):null;
        loadStored(plan);
        if(old!=null)loadStored(old);
        var build=plan.blocks();
        Map<BlockPos,BlockState> retire=old==null?Map.of():old.blocks();
        // Full validation before the first write, including a possibly interrupted replay.
        for(var edits:List.of(build,retire))for(var e:edits.entrySet()){
            var existing=level.getBlockState(e.getKey());
            if(!existing.isAir()&&!existing.equals(e.getValue())||level.getBlockEntity(e.getKey())!=null)
                throw new IOException("Обнаружена посторонняя постройка. Сохраните оба размещения и журнал переноса.");
        }
        if(!plan.bind())for(var e:build.entrySet())write(e.getKey(),e.getValue());
        interactions(plan);
        // Reverse placement order so that every support is removed after its fitting.
        var positions=new ArrayList<>(retire.keySet());
        Collections.reverse(positions);
        for(var at:positions)if(level.getBlockState(at).equals(retire.get(at)))write(at,Blocks.AIR.defaultBlockState());
        if(!build.isEmpty()||!retire.isEmpty())level.getChunkSource().save(true);
        var image=tx.copy();Integrity.atomic(active,image);export(plan);Files.delete(redo);
    }
    private void write(BlockPos p,BlockState s)throws IOException{
        if(!level.getBlockState(p).equals(s))level.setBlock(p,s,FLAGS);
        if(!level.getBlockState(p).equals(s))throw new IOException("Не удалось записать деталь гаража.");
    }
}
