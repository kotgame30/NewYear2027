package luckyclientprobe;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("luckyclientprobe")
public final class InputProbe {
    private static final Path INPUT=Path.of("probe-input.txt");
    private BlockPos mining;
    private int ticks;
    private int sprint;
    private int retreat;

    public InputProbe() { NeoForge.EVENT_BUS.addListener(this::tick); }

    private void tick(ClientTickEvent.Post ignored) {
        var client=Minecraft.getInstance();
        if (client.player==null || client.level==null || client.gameMode==null || client.getCurrentServer()==null
                || !client.getCurrentServer().ip.matches("127\\.0\\.0\\.1:[0-9]+")) return;
        if (retreat>0) client.options.keyUp.setDown(--retreat>0);
        if (sprint>0) {
            boolean run=--sprint>0 && client.level.dimension().location().toString().equals("luckygroundwork:arena");
            client.options.keyUp.setDown(run);
            client.options.keyJump.setDown(run && client.player.onGround());
            if (!run) sprint=0;
        }
        if (mining!=null) {
            if (--ticks<=0 || client.level.getBlockState(mining).isAir()) {
                client.gameMode.stopDestroyBlock();
                mining=null;
            } else client.gameMode.continueDestroyBlock(mining,Direction.UP);
        }
        if (!Files.isRegularFile(INPUT)) return;
        try {
            String[] args=Files.readString(INPUT).strip().split(" ");
            Files.delete(INPUT);
            switch (args[0]) {
                case "hide" -> client.options.hideGui=true;
                case "photo" -> net.minecraft.client.Screenshot.grab(client.gameDirectory,"frost-blocks.png",
                    client.getMainRenderTarget(),result -> System.out.println("FROST PHOTO "+result.getString()));
                case "show" -> client.options.hideGui=false;
                case "logout" -> client.level.disconnect();
                case "offer-pact" -> client.player.connection.sendCommand("pact invite LuckyLocal2");
                case "accept-pact" -> client.player.connection.sendCommand("pact accept LuckyLocal1");
                case "split-pact" -> client.player.connection.sendCommand("pact split");
                case "mine" -> {
                    mining=new BlockPos(Integer.parseInt(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
                    ticks=100;
                    client.gameMode.startDestroyBlock(mining,Direction.UP);
                }
                case "shop" -> {
                    var target=client.level.getEntitiesOfClass(Villager.class,client.player.getBoundingBox().inflate(5),
                        v -> v.getCustomName()!=null && v.getCustomName().getString().contains("Торговец")).stream().findFirst().orElseThrow();
                    client.gameMode.interact(client.player,target,InteractionHand.MAIN_HAND);
                }
                case "chest" -> {
                    var target=new BlockPos(Integer.parseInt(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
                    client.gameMode.useItemOn(client.player,InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(target),Direction.UP,target,false));
                }
                case "take" -> {
                    if (!(client.screen instanceof AbstractContainerScreen<?> s)) throw new IllegalStateException("Chest is closed");
                    client.gameMode.handleInventoryMouseClick(s.getMenu().containerId,0,0,ClickType.QUICK_MOVE,client.player);
                }
                case "buy" -> {
                    if (!(client.screen instanceof AbstractContainerScreen<?> s)) throw new IllegalStateException("Shop is closed");
                    int slot=Integer.parseInt(args[1]);
                    client.gameMode.handleInventoryMouseClick(s.getMenu().containerId,slot,0,ClickType.PICKUP,client.player);
                    if(args.length>2) client.gameMode.handleInventoryMouseClick(s.getMenu().containerId,slot,0,ClickType.PICKUP,client.player);
                }
                case "close" -> client.player.closeContainer();
                case "join-race" -> client.player.connection.sendCommand("race join");
                case "leave-race" -> client.player.connection.sendCommand("race leave");
                case "ready" -> client.player.connection.sendCommand("frost ready");
                case "run" -> sprint=360;
                case "retreat" -> retreat=42;
                case "respawn" -> {client.player.respawn();client.setScreen(null);}
                default -> throw new IllegalArgumentException(args[0]);
            }
            System.out.println("LUCKY CLIENT INPUT "+String.join(" ",args));
        } catch(Exception failure) { System.err.println("LUCKY CLIENT INPUT ERROR "+failure); }
    }
}
