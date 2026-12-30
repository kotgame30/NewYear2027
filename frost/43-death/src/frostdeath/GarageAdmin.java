package frostdeath;

import java.util.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static net.minecraft.commands.Commands.*;

/** One operator, one short-lived preview. All conditions are checked again on application. */
final class GarageAdmin {
    private GarageAdmin(){}
    private record Preview(GarageLayout plan,long version,int until){}
    private static final Map<String,Preview> previews=new HashMap<>();
    static void stop(){previews.clear();}
    static void setup(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("frost.death.copy")||Campaign.DEMO)return;
        var voice=literal("frostvoice");
        for(String verb:List.of("skip","off","on"))voice.then(literal(verb).executes(c->{
            ServerVoice.set(c.getSource().getPlayerOrException(),verb);
            return 1;
        }));
        event.getDispatcher().register(voice);
        var root=literal("frostgarage").requires(source->source.hasPermission(2));
        for(String mode:List.of("build","bind")){
            root.then(literal(mode).then(argument("rotation",IntegerArgumentType.integer(0,270))
                .then(argument("anchor",BlockPosArgument.blockPos()).executes(c->handle(c.getSource(),mode,
                    BlockPosArgument.getBlockPos(c,"anchor"),IntegerArgumentType.getInteger(c,"rotation"))))));
        }
        for(String mode:List.of("info","apply","undo"))root.then(literal(mode).executes(c->handle(c.getSource(),mode,null,0)));
        event.getDispatcher().register(root);
    }
    private static final class ServerVoice {
        static void set(net.minecraft.server.level.ServerPlayer p,String verb){
            if(FrostDeath.current==null)return;
            if(verb.equals("skip"))GarageCues.skip(p);else GarageCues.mute(p,verb.equals("off"));
            p.displayClientMessage(Component.literal(switch(verb){
                case "skip"->"До следующего визита Доминик занят делом.";
                case "off"->"Разговоры в гараже выключены.";
                default->"Разговоры в гараже включены.";
            }),true);
        }
    }
    private static int handle(CommandSourceStack src,String mode,net.minecraft.core.BlockPos pos,int turn){
        var service=FrostDeath.current;
        if(!src.hasPermission(2)||service==null||src.getServer()!=service.server||src.getLevel()!=service.server.overworld())return 0;
        var move=service.shipping.move;
        int now=service.server.getTickCount();
        String key=src.getEntity()==null?"console":src.getEntity().getUUID().toString();
        GarageLayout planned=null;
        try{
            String message;
            if(mode.equals("info"))message=move.info();
            else if(mode.equals("apply")){
                var prev=previews.remove(key);
                if(prev==null||prev.version()!=service.shipping.placement||now>prev.until())
                    throw new IllegalArgumentException("Сначала проверьте площадку. Предпросмотр действует две минуты.");
                planned=prev.plan();move.move(planned);
                message="Готово. "+move.info();
            }else{
                previews.remove(key);
                planned=mode.equals("undo")?move.previous():new GarageLayout(pos,turn,mode.equals("bind"));
                message=move.check(planned)+" Для подтверждения /frostgarage apply";
                previews.put(key,new Preview(planned,service.shipping.placement,now+2400));
            }
            src.sendSuccess(()->Component.literal(message),false);return 1;
        }catch(Exception e){
            src.sendFailure(Component.literal((planned==null?"":planned.describe()+" · ")+
                (e instanceof IllegalArgumentException?e.getMessage():"Не удалось применить. Проверьте резервное размещение и доступ к журналу.")));
            return 0;
        }
    }
}
