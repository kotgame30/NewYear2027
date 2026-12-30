package groundwork;

import java.util.*;
import java.util.function.ToIntFunction;
import static groundwork.LuckyTable.*;

/** Preserve the campaign's finite sites and custom assortment. Keep each area's own immutable draw. */
final class CampaignOdds {
    enum Area { NEAR, RIDGE, REMOTE }
    private final EnumMap<Area,LuckyTable> byArea=new EnumMap<>(Area.class);
    static Area area(int x,int z,int originX,int originZ,double width) {
        long r=Math.max(Math.abs((long)x-originX),Math.abs((long)z-originZ));
        // Preserve the proportions on bounded maps and the walking distances on unbounded ones.
        double scale=Double.isFinite(width)&&width>0&&width<59_000_000?width/5500.0:1;
        return r<850*scale?Area.NEAR:r<1750*scale?Area.RIDGE:Area.REMOTE;
    }
    static boolean alert(int pct,int draw){return draw<pct;}
    static boolean danger(Effect effect){return effect==Effect.ECHO||effect==Effect.FROST;}
    static boolean extra(String key){return switch(key){
        case "fw_box","fw_spares","fw_batch","fw_parade","fw_lunch","fw_rivet"->true;
        default->false;
    };}
    private static void validate(Row row){
        for(String id:row.items()){
            // A profile may add food, apparel, components and ordinary expedition supplies.
            // Registered blocks, weapons, mod containers and portable items never enter the pool implicitly.
            boolean allowed=id.startsWith("minecraft:")||
                Set.of("create:iron_sheet","create:brass_sheet","create:precision_mechanism","create:electron_tube").contains(id);
            if(!allowed || Set.of("minecraft:elytra","minecraft:shulker_shell","minecraft:chorus_fruit",
                "minecraft:chorus_flower","minecraft:end_crystal","minecraft:respawn_anchor","minecraft:nether_star",
                "minecraft:dragon_egg","minecraft:dragon_breath","minecraft:dragon_head","minecraft:ender_chest",
                "minecraft:ancient_debris","minecraft:trial_key","minecraft:ominous_trial_key","minecraft:heavy_core",
                "minecraft:mace","minecraft:wither_skeleton_skull","minecraft:enchanted_golden_apple",
                "minecraft:bedrock","minecraft:barrier","minecraft:end_gateway","minecraft:debug_stick","minecraft:light",
                "minecraft:structure_block","minecraft:structure_void","minecraft:jigsaw","minecraft:reinforced_deepslate",
                "minecraft:vault","minecraft:knowledge_book","minecraft:command_block_minecart").contains(id)
                ||id.equals("minecraft:totem_of_undying")&&(!row.id().equals("star")||row.effect()!=Effect.STAR||row.bonus()||row.max()!=1)
                ||id.startsWith("minecraft:netherite_")||id.contains("spawn_egg")||id.contains("command_block")||id.contains("shulker_box")||
                id.contains("bundle")||id.contains("spawner")||id.contains("_portal")||id.contains("lucky"))
                throw new IllegalArgumentException("Invalid field drop");
        }
    }
    CampaignOdds(LuckyTable original,ToIntFunction<String> stackSize) {
        for(var area:Area.values()){
            int k=area.ordinal();
            var rows=new ArrayList<Row>();
            var ids=new HashSet<String>();
            for(var row:original.rows()){
                validate(row);
                if(extra(row.id())||!ids.add(row.id()))throw new IllegalArgumentException("Reserved field id");
                int limit=row.limit();
                if(row.id().equals("star"))limit=limit==0?4:Math.min(4,limit);
                var w=new ArrayList<Integer>();
                for(int weight:row.weights()){
                    int mul=danger(row.effect())?90+30*k:row.effect()==Effect.STAR?65+145*k:100;
                    int adjusted=weight==0?0:Math.max(1,(weight*mul+50)/100);
                    w.add(adjusted);
                }
                rows.add(new Row(row.id(),List.copyOf(w),row.place(),row.effect(),row.items(),row.min(),row.max(),limit,row.bonus()));
            }
            Properties add=new Properties();
            add.setProperty("lucky.outcome.fw_box","10,12,8|any|none|minecraft:cooked_beef,minecraft:bread,minecraft:baked_potato|2-4|0|no");
            add.setProperty("lucky.outcome.fw_parade","4,4,4|any|none|minecraft:rabbit_hide|1-2|0|no");
            add.setProperty("lucky.outcome.fw_lunch","5,5,4|any|none|minecraft:egg|1-2|0|no");
            String materials=stackSize.applyAsInt("create:iron_sheet")>=4&&stackSize.applyAsInt("create:brass_sheet")>=4?
                "create:iron_sheet,create:brass_sheet":"minecraft:copper_ingot,minecraft:iron_ingot";
            String clock=stackSize.applyAsInt("create:precision_mechanism")>=1?"create:precision_mechanism":"minecraft:spyglass";
            int supply=4+3*k,batch=1+3*k,tool=2*k;
            add.setProperty("lucky.outcome.fw_spares",supply+","+(supply+2)+","+(supply+3)+"|any|none|"+materials+"|1-"+(k+2)+"|0|no");
            add.setProperty("lucky.outcome.fw_batch",batch+","+(batch+k)+","+(batch+2*k)+"|original|none|minecraft:golden_apple,minecraft:experience_bottle|1-"+(1+k)+"|0|no");
            add.setProperty("lucky.outcome.fw_rivet",tool+","+tool+","+(tool+k)+"|original|star|"+clock+"|1-1|12|no");
            rows.addAll(LuckyTable.load(add,stackSize).rows());
            byArea.put(area,new LuckyTable(List.copyOf(rows)));
        }
    }
    LuckyTable at(Area area){return byArea.get(area);}
}
