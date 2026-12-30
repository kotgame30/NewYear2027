package fw.aware;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Crouch {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("frosteye","crouch");
    static void set(ServerPlayer p,int rank){
        p.removeTag("fw_crouch1");
        p.removeTag("fw_crouch2");
        if(rank>0)p.addTag("fw_crouch"+rank);
        apply(p);
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(literal("frostcrouch").requires(s->s.hasPermission(2))
          .then(argument("rank",integer(0,2)).executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            int r=getInteger(c,"rank");
            set(p,r);
            p.displayClientMessage(Component.literal("Крадущийся шаг · "+(r==0?"выключено":"+"+r*10+"%")),false);
            return 1;
          })));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p)apply(p);
    }
    static void apply(ServerPlayer p){
        var a=p.getAttribute(Attributes.SNEAKING_SPEED);
        if(a==null)return;
        int r=Stealth.effect(p,77);
        var old=a.getModifier(ID);
        if(old==null&&r==0)return;
        // Top up the vanilla sneak multiplier. Never replace a stronger external bonus.
        double base=a.getBaseValue();
        double target=Math.min(.5,base*(1+.1*r));
        double other=a.getValue()/(1+(old==null?0:old.amount()));
        double bonus=r==0||other<=0?0:Math.max(0,target/other-1);
        if(Math.abs(bonus-(old==null?0:old.amount()))<1e-7)return;
        if(old!=null)a.removeModifier(ID);
        if(bonus>0)a.addTransientModifier(new AttributeModifier(ID,bonus,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
