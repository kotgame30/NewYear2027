package groundwork;

import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Temporary equipment state; only the physical book retains visited contour pixels. */
@EventBusSubscriber(modid="luckygroundwork")
public final class AtlasSurveyRun {
    private record Run(UUID id,int ax,int az,int startTick,int lastScan,BlockPos last) {}
    private static final WeakHashMap<ServerPlayer,Run> ACTIVE=new WeakHashMap<>();

    static int[] active(ServerPlayer p,UUID id){
        var run=ACTIVE.get(p);
        return run!=null && run.id.equals(id)?new int[]{run.ax,run.az}:new int[0];
    }
    static String toggle(ServerPlayer p,AtlasLibrary pages,UUID id,long revision,int ax,int az){
        var run=ACTIVE.get(p);
        if(run!=null && run.id.equals(id) && run.ax==ax && run.az==az){
            ACTIVE.remove(p);
            return "Съёмка остановлена. Контуры остались в книге.";
        }
        if(p.isSpectator() || !p.isAlive() || p.getAbilities().flying || !p.onGround())
            return "Для съёмки встань на пол у входа.";
        if(!pages.canSurvey(id,revision,ax,az,p.getBlockX(),p.getBlockY(),p.getBlockZ()))
            return "Для съёмки подойди к входу с меткой.";
        ACTIVE.put(p,new Run(id,ax,az,p.tickCount,p.tickCount,null));
        tick(p,pages,id,true);
        return ACTIVE.containsKey(p)?"Съёмка началась. Иди с Атласом в основной руке.":"Не удалось начать съёмку.";
    }
    @SubscribeEvent public static void onTick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var run=ACTIVE.get(p);
        if(run!=null && (!run.id.equals(AtlasItem.id(p.getMainHandItem())) || !p.isAlive()
                || p.level().dimension()!=Level.OVERWORLD || AtlasBurn.active(p)))
            ACTIVE.remove(p);
    }
    static void tick(ServerPlayer p,AtlasLibrary pages,UUID id,boolean force){
        var run=ACTIVE.get(p);
        if(run==null || !run.id.equals(id))return;
        if(!id.equals(AtlasItem.id(p.getMainHandItem())) || p.isSpectator() || !p.isAlive()
                || p.level().dimension()!=Level.OVERWORLD || p.tickCount-run.startTick>20*60*8){
            ACTIVE.remove(p);
            return;
        }
        if(!p.onGround() || p.getAbilities().flying)return;
        var pos=p.blockPosition();
        // Opening a door while standing still may reveal new floor. Retry gently without
        // making a stationary player raycast every tick.
        if(!force && pos.equals(run.last) && p.tickCount-run.lastScan<40)return;
        var level=p.serverLevel();
        if(!pages.canSurvey(id,-1,run.ax,run.az,pos.getX(),pos.getY(),pos.getZ())){
            ACTIVE.remove(p);
            p.displayClientMessage(Component.literal("Съёмка остановлена: ты вышел за пределы схемы."),true);
            return;
        }
        var coords=AtlasSight.sampleVisible(level,pos,p.getEyePosition(),CollisionContext.of(p),
            at->chunkAndBorder(level,pos,at));
        int size=pages.addSurvey(id,run.ax,run.az,pos.getX(),pos.getY(),pos.getZ(),coords,coords.length);
        if(size>=AtlasSurvey.LIMIT){
            ACTIVE.remove(p);
            p.displayClientMessage(Component.literal("Лист заполнен: контуры сохранены."),true);
            return;
        }
        ACTIVE.put(p,new Run(id,run.ax,run.az,run.startTick,p.tickCount,pos));
        if(force || p.tickCount%60<10)
            p.displayClientMessage(Component.literal("Съёмка · "+size+" блоков. ПКМ — посмотреть план."),true);
    }
    private static boolean chunkAndBorder(ServerLevel level,BlockPos from,BlockPos at){
        if(!level.getWorldBorder().isWithinBounds(at))return false;
        for(int cx=Math.min(from.getX(),at.getX())>>4;cx<=(Math.max(from.getX(),at.getX())>>4);cx++)
            for(int cz=Math.min(from.getZ(),at.getZ())>>4;cz<=(Math.max(from.getZ(),at.getZ())>>4);cz++)
                if(!level.hasChunk(cx,cz))return false;
        return true;
    }
    private AtlasSurveyRun(){}
}
