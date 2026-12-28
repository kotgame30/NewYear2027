package frostfield;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import frostbases.EquipmentSeries;
import frostbases.PowerNode;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * An offline jig, local to the supplied throw-away test world. A drawing
 * contains only rectangular runs of block states. Never run commands, read
 * an external path or copy a block entity out of the player's working save.
 */
final class Plots {
    private Plots(){}
    record Line(BlockPos a,BlockPos b,String spec){}
    record Plan(String id,BlockPos a,BlockPos b,List<Line> lines){
        boolean has(BlockPos pos){return inside(pos,a,b);}
        AABB volume(){return new AABB(a.getX(),a.getY(),a.getZ(),b.getX()+1,b.getY()+1,b.getZ()+1);}
    }
    private record Piece(BlockState state,CompoundTag data){}
    static final Map<String,Plan> PLANS=load(false);
    private static final class StreetAtlas {static final Map<String,Plan> sheets=load(true);}
    private static BlockPos xyz(int x,int y,int z){return new BlockPos(144+x,y,z);}
    private static int i(String[] f,int n){return Integer.parseInt(f[n]);}
    private static boolean inside(BlockPos p,BlockPos a,BlockPos b){
        return p.getX()>=a.getX() && p.getX()<=b.getX() && p.getY()>=a.getY() &&
            p.getY()<=b.getY() && p.getZ()>=a.getZ() && p.getZ()<=b.getZ();
    }
    private static boolean root(Plan plan){
        for(int x:new int[]{0,4,5})if(plan.has(xyz(x,61,0)))return true;
        return false;
    }
    private static Map<String,Plan> load(boolean street){
        var plans=new LinkedHashMap<String,Plan>();
        Plan plan=null;
        try(var stream=Objects.requireNonNull(Plots.class.getResourceAsStream(street?"/street16-boards.txt":"/field15-boards.txt"));
            var r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String s;(s=r.readLine())!=null;){
                if(s.isBlank())continue;
                var f=s.split(" ",7);
                if(f[0].startsWith("#")){
                    var id=f[0].substring(1);
                    plan=new Plan(id,xyz(i(f,1),i(f,5),i(f,2)),xyz(i(f,3),i(f,6),i(f,4)),new ArrayList<>());
                    var min=xyz(-24,49,street?frostbases.PracticeBench.STREET_MIN:-24);
                    var max=xyz(24,77,street?frostbases.PracticeBench.STREET_MAX+2:24);
                    if(street && id.equals("road_front")){
                        min=xyz(-14,60,170);
                        max=xyz(4,68,184);
                    }
                    if(!inside(plan.a,min,max) || !inside(plan.b,plan.a,max) ||
                        street!=(id.startsWith("s_") || id.startsWith("road_")) ||
                        root(plan) && !id.equals("s_core") || plans.put(id,plan)!=null ||
                        street && (plan.volume().getXsize()>27 || plan.volume().getZsize()>26))
                        throw new IOException("Illegal plot "+id);
                }else{
                    var a=xyz(i(f,0),i(f,1),i(f,2));
                    var b=xyz(i(f,3),i(f,4),i(f,5));
                    if(plan==null || !plan.has(a) || !inside(b,a,plan.b))throw new IOException("Plot bounds");
                    plan.lines.add(new Line(a,b,f[6]));
                }
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return Map.copyOf(plans);
    }
    static Plan get(String id){
        boolean walk=id.startsWith("s_") || id.startsWith("road_");
        return Objects.requireNonNull((walk?StreetAtlas.sheets:PLANS).get(id),id);
    }
    private static boolean anchor(BlockPos at){
        int x=at.getX();
        return at.getZ()==0 && (at.getY()==61 || at.getY()==62) && (x==144 || x==148 || x==149);
    }
    private static void expand(ServerPlayer p,UUID home,EquipmentSeries series,boolean armed,boolean mob,
                               Plan plan,Map<BlockPos,Piece> result){
        // Bind the owner and parse each specification once for this drawing.
        // Final blocks get separate NBT copies. Nothing persists across bays,
        // registry reloads, firing modes, series changes or world visits.
        var compiled=new HashMap<String,Piece>();
        var owner=NbtUtils.createUUID(p.getUUID()).toString();
        for(var line:plan.lines){
            var item=compiled.get(line.spec);
            if(item==null){
                item=parse(p,home,series,armed,mob,plan,owner,line.spec);
                compiled.put(line.spec,item);
            }
            for(var at:BlockPos.betweenClosed(line.a,line.b)){
                if(anchor(at))throw new IllegalArgumentException("Protected anchor");
                result.put(at.immutable(),item);
            }
        }
    }
    private static final java.util.regex.Pattern SERIES=java.util.regex.Pattern.compile("series=[a-z]+");
    private static Piece parse(ServerPlayer p,UUID home,EquipmentSeries series,boolean armed,boolean mob,
                               Plan plan,String owner,String key){
        var registry=p.serverLevel().holderLookup(Registries.BLOCK);
        var spec=key.replace("%owner%",owner);
        if(spec.startsWith("frostbases:") && spec.contains("series=")){
            // Rotate a trio in place. The authored centre is series zero.
            EquipmentSeries style=series;
            if(plan.id.startsWith("s_compare_")){
                int step=spec.contains("series=despicable")?1:spec.contains("series=phineas")?2:0;
                style=EquipmentSeries.values()[(series.ordinal()+step)%3];
            }
            spec=SERIES.matcher(spec).replaceFirst("series="+style.getSerializedName());
        }
        try{
            var parsed=BlockStateParser.parseForBlock(registry,spec,true);
            var state=parsed.blockState();
            var tag=parsed.nbt();
            // Only these devices normally save a site latch. Restore it
            // against THIS registered shelter, not a copied UUID or player.
            if(!armed && tag!=null && spec.startsWith("frostbases:"))tag.putBoolean("enabled",false);
            if(tag!=null && tag.contains("post")){
                var post=tag.getCompound("post");
                String latch=plan.id.startsWith("s_") && spec.startsWith("frostbases:")?
                    spec.substring(11,spec.indexOf('[')):plan.id;
                switch(latch){
                    case "drop_floor","tines","shove","cut_gate","paint_jet"->{
                        post.putUUID("trapHome",home);post.putBoolean("on",armed);
                    }
                    case "snare","sentry"->{
                        post.putUUID("bound",home);post.putBoolean("on",armed);
                        if(mob && plan.id.startsWith("s_"))post.putInt("mode",0);
                    }
                    case "lancer","ratchet","squall","dummy","torchjet","railgun"->{
                        post.putInt("mountVersion",1);post.putUUID("mountBy",p.getUUID());post.putUUID("mountAt",home);
                        post.putBoolean("on",armed);
                        if(mob && !latch.equals("dummy"))post.putInt("mode",1);
                    }
                    default->{if(!armed)post.putBoolean("on",false);}
                }
            }
            return new Piece(state,tag);
        }catch(CommandSyntaxException e){throw new IllegalArgumentException(plan.id+" / "+spec,e);}
    }
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    static void set(ServerPlayer p,UUID home,EquipmentSeries series,boolean active,boolean mob,String id,String... layers){
        // Synchronous restoration only. Unmounting paid cladding, a cable
        // sleeve or a preloaded feed must not spray loose items at the visitor.
        var rule=p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean old=rule.get();
        try{
            if(old)rule.set(false,p.getServer());
            install(p,home,series,active,mob,id,layers);
        }finally{if(old)rule.set(true,p.getServer());}
    }
    private static void install(ServerPlayer p,UUID home,EquipmentSeries series,boolean active,boolean mob,String id,String... layers){
        var area=get(id);
        var w=p.serverLevel();
        boolean street=id.startsWith("s_") || id.startsWith("road_");
        if(street && (!Street.allowed(p) || !home.equals(frostbases.PracticeBench.shelter(p))))throw new IllegalStateException("Private street only");
        var drawing=new LinkedHashMap<BlockPos,Piece>();
        expand(p,home,series,active,mob,area,drawing);
        for(var layer:layers){
            var other=get(layer);
            if(!other.a.equals(area.a) || !other.b.equals(area.b))throw new IllegalArgumentException(layer);
            expand(p,home,series,active,mob,other,drawing);
        }
        // Only active bays have a returns counter. Initial street
        // construction has no kit to reclaim and never moves terrain drops.
        var returns=id.startsWith("s_") && !Street.BAKE?new StreetReturns(p,area):null;
        try{
            replace(w,drawing,area,street,returns);
        }finally{
            if(returns!=null)returns.deliver();
        }
        if(!street)for(var drop:w.getEntitiesOfClass(ItemEntity.class,area.volume()))drop.discard();
    }

    private static void replace(ServerLevel w,Map<BlockPos,Piece> drawing,Plan area,
                                boolean street,StreetReturns returns){
        // Don't keep an old machine on an equal state. An alarm, valve
        // timer or the last target could survive.
        // Leave the underground fill alone outside cells in this blueprint.
        for(int y=area.b.getY();y>=area.a.getY();--y){
            var a=area.a.atY(y);var b=area.b.atY(y);
            for(var at:BlockPos.betweenClosed(a,b)){
                var next=drawing.get(at);
                if(anchor(at) || next==null && (y<60 || street && y==60))continue;
                var state=w.getBlockState(at);
                if(state.isAir() || !state.hasBlockEntity() && next!=null && state==next.state)continue;
                if(state.hasBlockEntity()){
                    var be=w.getBlockEntity(at);
                    if(returns!=null && returns.before(be,next!=null && next.state.is(Blocks.BARREL),
                            next==null?null:next.data))continue;
                    Clearable.tryClear(be);
                }
                var empty=y==60 && next==null?Blocks.SMOOTH_STONE:Blocks.AIR;
                w.setBlock(at.immutable(),empty.defaultBlockState(),FLAGS);
            }
        }
        for(var it:drawing.entrySet()){
            var at=it.getKey();var piece=it.getValue();
            if(returns!=null && piece.state.is(Blocks.BARREL) && returns.kept(at))continue;
            if(w.getBlockState(at)!=piece.state)w.setBlock(at,piece.state,FLAGS);
            var be=piece.data!=null?w.getBlockEntity(at):null;
            if(be!=null){
                be.loadWithComponents(piece.data.copy(),w.registryAccess());
                be.setChanged();
            }
        }
        // Publish the completed wiring once the end caps, drive shaft,
        // upper sections and backplates all exist.
        for(var at:drawing.keySet()){
            var state=w.getBlockState(at);
            // Neighbour-sensitive cases such as ladders, shafts, ducts and
            // bars must see the completed structure, never a partial draw.
            if(street && !state.isAir() && (state.is(Blocks.LADDER) || state.is(Blocks.IRON_BARS) ||
                    state.is(Blocks.SCAFFOLDING) || state.is(Blocks.GLASS_PANE) ||
                    state.hasBlockEntity() && w.getBlockEntity(at) instanceof PowerNode node &&
                    node.type().airway())){
                var resolved=Block.updateFromNeighbourShapes(state,w,at);
                if(!resolved.isAir() && resolved!=state){w.setBlock(at,resolved,FLAGS);state=resolved;}
            }
            if(state.hasBlockEntity() || state.is(Blocks.LEVER) || state.is(Blocks.REDSTONE_LAMP)){
                w.updateNeighborsAt(at,state.getBlock());
                w.sendBlockUpdated(at,state,state,Block.UPDATE_CLIENTS);
            }
        }
    }
}
