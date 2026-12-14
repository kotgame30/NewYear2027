package luckyclientprobe;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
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

    // Keep the probe independent of the production mod's compile-time class path.
    private static Object atlasField(Screen screen,String name) throws ReflectiveOperationException {
        if(screen==null || !screen.getClass().getName().equals("groundwork.AtlasScreen"))
            throw new IllegalStateException("Atlas is closed");
        var field=screen.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(screen);
    }

    // Read the client's actual view. No server save or atlas contents are modified by this hook.
    private static void atlasSnapshot(Screen screen) throws Exception {
        var file=Path.of("atlas-view.json");
        if(screen==null || !screen.getClass().getName().equals("groundwork.AtlasScreen")){
            Files.writeString(file,"null");
            return;
        }
        var view=(CompoundTag)atlasField(screen,"view");
        var pins=view.getList("pins",Tag.TAG_COMPOUND).stream().map(t->(CompoundTag)t)
            .map(p->Map.of("x",p.getInt("x"),"z",p.getInt("z"),"kind",p.getInt("kind"),"label",p.getString("label")))
            .toList();
        Files.writeString(file,new Gson().toJson(Map.of("id",atlasField(screen,"id").toString(),
            "terrain",Base64.getEncoder().encodeToString(view.getByteArray("terrain")),"pins",pins)));
    }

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
                case "atlas-open" -> client.gameMode.useItem(client.player,InteractionHand.MAIN_HAND);
                case "atlas-copy" -> {
                    var player=client.player;
                    player.input.shiftKeyDown=true;
                    player.connection.send(new ServerboundPlayerCommandPacket(player,
                        ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                    try{client.gameMode.useItem(player,InteractionHand.MAIN_HAND);}
                    finally{
                        player.input.shiftKeyDown=false;
                        player.connection.send(new ServerboundPlayerCommandPacket(player,
                            ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
                    }
                }
                // Vanilla player inventory slot 45 holds the offhand.
                case "atlas-drop" -> client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                    45,0,ClickType.THROW,client.player);
                case "atlas-state" -> atlasSnapshot(client.screen);
                case "atlas-label" -> {
                    var input=(EditBox)atlasField(client.screen,"label");
                    input.setValue(new String(HexFormat.of().parseHex(args[1]),StandardCharsets.UTF_8));
                }
                case "atlas-save", "atlas-erase" -> {
                    var button=(Button)atlasField(client.screen,args[0].substring(6));
                    if(!button.active || !button.visible)throw new IllegalStateException("Inactive atlas button");
                    button.onPress();
                }
                case "atlas-close" -> client.screen.onClose();
                case "atlas-wide" -> client.screen.mouseScrolled(client.screen.width/2.0,client.screen.height/2.0,0,-1);
                case "atlas-photo" -> net.minecraft.client.Screenshot.grab(client.gameDirectory,"atlas.png",
                    client.getMainRenderTarget(),result -> System.out.println("FROST ATLAS PHOTO "+result.getString()));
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
