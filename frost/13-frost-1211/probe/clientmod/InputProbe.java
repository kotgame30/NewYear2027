package luckyclientprobe;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("luckyclientprobe")
public final class InputProbe {
    private static final Path INPUT=Path.of("probe-input.txt");
    private BlockPos mining;
    private int ticks;
    private int sprint;
    private int retreat;

    public InputProbe() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::birdAudio);
        NeoForge.EVENT_BUS.addListener(this::notice);
    }

    private void notice(net.neoforged.neoforge.client.event.ClientChatReceivedEvent event) {
        if(Files.exists(Path.of("privacy-probe")))
            System.out.println("FROST NOTICE "+event.getMessage());
    }

    private static boolean loopback(Minecraft client) {
        var server=client.getCurrentServer();
        return server!=null && server.ip.matches("127\\.0\\.0\\.1:[0-9]+");
    }

    // Observe client playback requests, including their network-quantized positions.
    private void birdAudio(PlaySoundEvent event) {
        var sound=event.getSound();
        if(sound==null || sound.getSource()!=SoundSource.RECORDS || !loopback(Minecraft.getInstance()))return;
        var id=sound.getLocation().toString();
        if(id.equals("minecraft:block.note_block.flute") || id.equals("minecraft:block.chest.open")
                || (id.startsWith("minecraft:block.") && id.endsWith(".step")))
            System.out.println("FROST BIRD AUDIO "+id+" "+sound.getX()+" "+sound.getY()+" "+sound.getZ());
    }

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
            "terrain",Base64.getEncoder().encodeToString(view.getByteArray("terrain")),"pins",pins,
            "stage",view.getInt("stage"),"stages",view.getInt("stages"),"pending",view.contains("pending"),
            "firstX",atlasField(screen,"firstX"),"firstZ",atlasField(screen,"firstZ"),"span",atlasField(screen,"span"))));
    }

    private static void atlasClick(Screen screen,double x,double y) {
        if(!screen.mouseClicked(x,y,0))throw new IllegalStateException("Atlas missed click at "+x+", "+y);
        screen.mouseReleased(x,y,0);
    }

    // Observe the last bearing actually delivered to the client, without sending navigation packets.
    private static void checkCompass(String[] args) throws ReflectiveOperationException {
        var target=Class.forName("groundwork.AtlasCompass").getDeclaredField("target");
        target.setAccessible(true);
        var bearing=target.get(null);
        if(args[1].equals("off")){
            if(bearing!=null)throw new IllegalStateException("Compass did not stop");
            return;
        }
        if(bearing==null)throw new IllegalStateException("No compass bearing");
        String[] fields={"n","total","dx","dz","label"};
        for(int i=0;i<fields.length;i++){
            var field=bearing.getClass().getDeclaredField(fields[i]);
            field.setAccessible(true);
            String expected=i==4?new String(HexFormat.of().parseHex(args[i+1]),StandardCharsets.UTF_8):args[i+1];
            if(!expected.equals(String.valueOf(field.get(bearing))))
                throw new IllegalStateException("Unexpected compass "+fields[i]+": "+field.get(bearing));
        }
    }

    private static Map<String,Object> talismanItem(ItemStack stack) {
        return Map.of("id",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
            "count",stack.getCount(),"name",stack.getHoverName().getString(),
            "damage",stack.getDamageValue(),"enchanted",stack.isEnchanted());
    }

    // Sample the synchronised client menu, without linking the test client against the game mod.
    private static void talismanSnapshot(Screen screen) throws Exception {
        var file=Path.of("talisman-view.json");
        if (!(screen instanceof AbstractContainerScreen<?> s)
                || !s.getMenu().getClass().getName().equals("groundwork.TalismanMenu")) {
            Files.writeString(file,"null");
            return;
        }
        var menu=s.getMenu();
        var type=menu.getClass();
        var saved=type.getMethod("saved",int.class);
        Files.writeString(file,new Gson().toJson(Map.of(
            "hand",talismanItem((ItemStack)type.getMethod("hand").invoke(menu)),
            "left",talismanItem((ItemStack)saved.invoke(menu,0)),
            "right",talismanItem((ItemStack)saved.invoke(menu,1)),
            "capacity",type.getMethod("capacity").invoke(menu),
            "wait",type.getMethod("waitTicks").invoke(menu),
            "reason",type.getMethod("reason").invoke(menu),
            "accepts",type.getMethod("acceptsHand").invoke(menu))));
    }

    // Sample only the current participant's synchronised trial screen.
    private static void trustSnapshot(Screen screen) throws Exception {
        var file=Path.of("trust-view.json");
        if(!(screen instanceof AbstractContainerScreen<?> s)
                || !s.getClass().getName().equals("groundwork.ui.TrustScreen")) {
            Files.writeString(file,"null");
            return;
        }
        var menu=s.getMenu();
        var type=menu.getClass();
        Files.writeString(file,new Gson().toJson(Map.of(
            "title",s.getTitle().getString(),
            "phase",type.getMethod("phase").invoke(menu),
            "choice",type.getMethod("choice").invoke(menu),
            "paused",type.getMethod("paused").invoke(menu),
            "seconds",type.getMethod("seconds").invoke(menu),
            "reward",type.getMethod("reward").invoke(menu),
            "outcome",type.getMethod("outcome").invoke(menu))));
    }

    private void tick(ClientTickEvent.Post ignored) {
        var client=Minecraft.getInstance();
        if (client.player==null || client.level==null || client.gameMode==null || !loopback(client)) return;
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
                case "trust-state" -> trustSnapshot(client.screen);
                case "privacy-toast" -> System.out.println("FROST TOAST "+(client.getToasts().getToast(
                    net.minecraft.client.gui.components.toasts.AdvancementToast.class,
                    net.minecraft.client.gui.components.toasts.Toast.NO_TOKEN)!=null));
                case "privacy-page" -> client.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(
                    client.player.connection.getAdvancements()));
                case "privacy-death" -> {
                    if(!(client.screen instanceof net.minecraft.client.gui.screens.DeathScreen screen))
                        throw new IllegalStateException("Expected private death screen");
                    var field=screen.getClass().getDeclaredField("causeOfDeath");
                    field.setAccessible(true);
                    System.out.println("FROST PRIVATE DEATH "+field.get(screen));
                }
                case "trust-press" -> {
                    var screen=client.screen;
                    if(screen==null || !screen.getClass().getName().equals("groundwork.ui.TrustScreen"))
                        throw new IllegalStateException("Trust screen is closed");
                    int x=(screen.width-312)/2+Integer.parseInt(args[1]);
                    int y=(screen.height-224)/2+Integer.parseInt(args[2]);
                    screen.mouseClicked(x,y,0);
                    screen.mouseReleased(x,y,0);
                }
                case "trust-packet" -> {
                    var menu=client.player.containerMenu;
                    if(!menu.getClass().getName().equals("groundwork.TrustMenu"))
                        throw new IllegalStateException("Trust menu is closed");
                    int action=Integer.parseInt(args[1]);
                    client.gameMode.handleInventoryButtonClick(menu.containerId,action);
                    client.gameMode.handleInventoryButtonClick(menu.containerId,action);
                }
                case "trust-photo" -> {
                    if(!args[1].matches("[a-zA-Z0-9_-]+"))throw new IllegalArgumentException("Invalid screenshot name");
                    net.minecraft.client.Screenshot.grab(client.gameDirectory,args[1]+".png",
                        client.getMainRenderTarget(),result -> System.out.println("FROST TRUST PHOTO "+result.getString()));
                }
                case "trust-bell" -> {
                    var bell=new BlockPos(-48,102,-3);
                    if(!client.level.getBlockState(bell).is(net.minecraft.world.level.block.Blocks.BELL))
                        throw new IllegalStateException("Missing gathering bell");
                    client.gameMode.useItemOn(client.player,InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(bell),Direction.SOUTH,bell,false));
                }
                case "trust-desk" -> {
                    var desk=client.player.blockPosition().north(4);
                    if(!client.level.getBlockState(desk).is(net.minecraft.world.level.block.Blocks.LECTERN))
                        throw new IllegalStateException("Missing trial lectern");
                    client.gameMode.useItemOn(client.player,InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(desk),Direction.SOUTH,desk,false));
                }
                case "trust-chat" -> client.player.connection.sendChat(String.join(" ",args).substring("trust-chat ".length()));
                case "trust-msg" -> client.player.connection.sendCommand("msg "+args[1]+" privateabc");
                case "talisman-open" -> client.player.connection.sendCommand("talisman");
                case "talisman-key" -> net.minecraft.client.KeyMapping.click(
                    com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K));
                case "talisman-clean" -> {
                    client.gui.getChat().clearMessages(false);
                    client.getToasts().clear();
                }
                case "talisman-state" -> talismanSnapshot(client.screen);
                case "talisman-press" -> {
                    if(client.screen==null || !client.screen.getClass().getName().equals("groundwork.ui.TalismanScreen"))
                        throw new IllegalStateException("Talisman is closed");
                    var buttons=client.screen.children().stream().filter(c->c instanceof Button button
                        && button.getWidth()>45).map(c->(Button)c).toList();
                    if(buttons.size()!=2)throw new IllegalStateException("Expected two talisman buttons");
                    var button=buttons.get(Integer.parseInt(args[1]));
                    if(!button.active || !button.visible)throw new IllegalStateException("Inactive talisman button");
                    button.onPress();
                }
                case "talisman-click" -> {
                    var menu=client.player.containerMenu;
                    if(!menu.getClass().getName().equals("groundwork.TalismanMenu"))
                        throw new IllegalStateException("Talisman is closed");
                    int action=Integer.parseInt(args[1]);
                    // Send even for disabled buttons: the server must enforce every restriction.
                    client.gameMode.handleInventoryButtonClick(menu.containerId,action);
                    if(args.length>2 && args[2].equals("twice"))
                        client.gameMode.handleInventoryButtonClick(menu.containerId,action);
                }
                case "talisman-photo" -> {
                    client.gui.getChat().clearMessages(false);
                    net.minecraft.client.Screenshot.grab(client.gameDirectory,"talisman.png",
                        client.getMainRenderTarget(),result -> System.out.println("FROST TALISMAN PHOTO "+result.getString()));
                }
                case "crouch" -> client.options.keyShift.setDown(true);
                case "stand" -> client.options.keyShift.setDown(false);
                case "leaf" -> {
                    // Exercise Weather2's real particle constructor even with no wind.
                    var leaf=Class.forName("extendedrenderer.particle.entity.ParticleTexLeafColor");
                    var player=client.player;
                    var sprite=client.getBlockRenderer().getBlockModelShaper()
                        .getParticleIcon(net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState());
                    leaf.getConstructors()[0].newInstance(client.level,player.getX(),player.getY()-1,player.getZ(),
                        0d,0d,0d,sprite);
                }
                case "crow" -> {
                    var target=client.level.getEntities(client.player,client.player.getBoundingBox().inflate(4),
                        e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("luckygroundwork:crow_counter"))
                        .stream().findFirst().orElseThrow();
                    client.gameMode.interact(client.player,target,InteractionHand.MAIN_HAND);
                }
                case "atlas-grid","bird-grid" -> {
                    boolean bird=args[0].equals("bird-grid");
                    var recipe=ResourceLocation.parse(bird?"luckygroundwork:mockingbird":"luckygroundwork:field_atlas");
                    if(client.level.getRecipeManager().byKey(recipe).isEmpty())
                        throw new IllegalStateException("Missing client recipe for "+recipe);
                    var menu=client.player.inventoryMenu;
                    if(client.player.containerMenu!=menu || !menu.getCarried().isEmpty())
                        throw new IllegalStateException("Expected an idle player inventory");
                    int target=InventoryMenu.CRAFT_SLOT_START;
                    var ingredients=bird?java.util.List.of(Items.COPPER_INGOT,Items.AMETHYST_SHARD,Items.FEATHER,Items.REDSTONE)
                        :java.util.List.of(Items.BOOK,Items.PAPER,Items.INK_SAC);
                    int count=bird?1:2;
                    for(var item:ingredients){
                        int source=InventoryMenu.INV_SLOT_START;
                        while(source<InventoryMenu.USE_ROW_SLOT_END && !menu.getSlot(source).getItem().is(item))source++;
                        if(source==InventoryMenu.USE_ROW_SLOT_END || menu.getSlot(source).getItem().getCount()!=count)
                            throw new IllegalStateException("Expected "+count+" of "+item);
                        client.gameMode.handleInventoryMouseClick(menu.containerId,source,0,ClickType.PICKUP,client.player);
                        client.gameMode.handleInventoryMouseClick(menu.containerId,target++,0,ClickType.PICKUP,client.player);
                    }
                }
                case "atlas-result","bird-take" -> {
                    boolean bird=args[0].equals("bird-take");
                    String expected=bird?"luckygroundwork:mockingbird":"luckygroundwork:field_atlas";
                    var menu=client.player.inventoryMenu;
                    var result=menu.getSlot(InventoryMenu.RESULT_SLOT).getItem();
                    if(result.getCount()!=1 || !BuiltInRegistries.ITEM.getKey(result.getItem()).toString().equals(expected))
                        throw new IllegalStateException("Expected one "+expected+" in the crafting result, found "+result);
                    int dest=!bird && args[1].equals("off")?InventoryMenu.SHIELD_SLOT:
                        InventoryMenu.USE_ROW_SLOT_START+client.player.getInventory().selected;
                    if(menu.getSlot(dest).hasItem())throw new IllegalStateException("Expected empty hand");
                    client.gameMode.handleInventoryMouseClick(menu.containerId,InventoryMenu.RESULT_SLOT,0,ClickType.PICKUP,client.player);
                    client.gameMode.handleInventoryMouseClick(menu.containerId,dest,0,ClickType.PICKUP,client.player);
                }
                case "bird-menu" -> {
                    // Hover the selected hotbar slot for a repeatable vanilla tooltip screenshot.
                    int selected=InventoryMenu.USE_ROW_SLOT_START+client.player.getInventory().selected;
                    client.setScreen(new InventoryScreen(client.player) {
                        @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
                            var slot=getMenu().getSlot(selected);
                            super.render(graphics,leftPos+slot.x+8,topPos+slot.y+8,partialTick);
                        }
                    });
                }
                case "atlas-open","bird-use" -> client.gameMode.useItem(client.player,InteractionHand.MAIN_HAND);
                case "atlas-copy","bird-decoy" -> {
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
                case "atlas-bearing" -> checkCompass(args);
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
                case "atlas-check-count" -> {
                    int count=Integer.bitCount((int)atlasField(client.screen,"mask"));
                    if(count!=Integer.parseInt(args[1]))throw new IllegalStateException("Selected atlas notes: "+count);
                }
                case "atlas-button" -> {
                    var button=(Button)atlasField(client.screen,args[1]);
                    if(!button.active || !button.visible)throw new IllegalStateException("Inactive atlas button "+args[1]);
                    atlasClick(client.screen,button.getX()+button.getWidth()/2.,button.getY()+button.getHeight()/2.);
                }
                case "atlas-cell" -> {
                    int col=Integer.parseInt(args[1])-(int)atlasField(client.screen,"firstX");
                    int row=Integer.parseInt(args[2])-(int)atlasField(client.screen,"firstZ");
                    int span=(int)atlasField(client.screen,"span");
                    if(col<0 || row<0 || col>=span || row>=span)throw new IllegalArgumentException("Cell outside view");
                    double step=(int)atlasField(client.screen,"size")/(double)span;
                    atlasClick(client.screen,(int)atlasField(client.screen,"x")+(col+.5)*step,
                        (int)atlasField(client.screen,"y")+(row+.5)*step);
                }
                case "atlas-compact" -> client.screen.init(client,320,240);
                case "atlas-normal" -> client.screen.init(client,client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());
                case "atlas-spot" -> {
                    int x=(int)atlasField(client.screen,"x"),y=(int)atlasField(client.screen,"y");
                    int size=(int)atlasField(client.screen,"size"),span=(int)atlasField(client.screen,"span");
                    double mx=x+size*(.5+2.5/span),my=y+size*(.5-1.5/span);
                    client.screen.mouseClicked(mx,my,0);
                    client.screen.mouseReleased(mx,my,0);
                }
                case "atlas-swap" -> client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                    45,client.player.getInventory().selected,ClickType.SWAP,client.player);
                case "atlas-kind" -> {
                    int x=(int)atlasField(client.screen,"side")+10+24*(Integer.parseInt(args[1])-1);
                    int y=(int)atlasField(client.screen,"y")+20;
                    client.screen.mouseClicked(x,y,0);
                    client.screen.mouseReleased(x,y,0);
                }
                case "atlas-wide","atlas-zoom" -> {
                    int x=(int)atlasField(client.screen,"x"),y=(int)atlasField(client.screen,"y");
                    int half=(int)atlasField(client.screen,"size")/2;
                    client.screen.mouseScrolled(x+half,y+half,0,args[0].equals("atlas-wide")?-1:1);
                }
                case "atlas-photo","atlas-near" -> net.minecraft.client.Screenshot.grab(client.gameDirectory,
                    args[0].equals("atlas-photo")?"atlas.png":"atlas-near.png",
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
