package groundwork;
import java.io.*;
import java.util.*;
import java.util.zip.ZipFile;
import static groundwork.CampaignOdds.*;
import static groundwork.ScatterRules.*;

public final class FieldCheck {
    private static double pct(int n,int d){return n*100d/d;}
    public static void main(String[] args)throws Exception{
        if(!FieldCheck.class.desiredAssertionStatus())throw new IllegalStateException();
        var props=new Properties();
        try(var z=new ZipFile(args[0]);var in=z.getInputStream(z.getEntry("lucky-integrated.properties"))){
            props.load(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8));
            for(String name:List.of("LuckySignal","ExpandedLuck","LuckyTable","WildLuck"))
                assert z.getEntry("groundwork/"+name+".class")!=null;
        }
        if(args.length>1)try(var in=new FileReader(args[1],java.nio.charset.StandardCharsets.UTF_8)){props.load(in);}
        int firework=Integer.parseInt(props.getProperty("firework.percent"));
        assert firework==15;
        var list=LuckyTable.load(props,key->64);
        var odds=new CampaignOdds(list,key->64);
        var plain=new CampaignOdds(list,key->key.startsWith("create:")?0:64);
        assert area(1680,-1576,1680,-1576,5500)==Area.NEAR;
        assert area(820,-1500,1680,-1576,5500)==Area.RIDGE;
        assert area(3500,-1500,1680,-1576,5500)==Area.REMOTE;
        for(int x=-2750;x<=2750;x++){
            var nativeBand=area(x,0,0,0,5500);
            assert nativeBand==area(10*x-832111,999,-832111,999,55000);
            assert nativeBand==area(72,x-444,72,-444,59999968);
            assert nativeBand==area(1680+x,-1576,1680,-1576,5500);
        }
        assert area(Integer.MIN_VALUE,0,Integer.MAX_VALUE,0,5500)==Area.REMOTE;
        assert area(-1,425,-1,0,2750)==Area.RIDGE && area(-1,875,-1,0,2750)==Area.REMOTE;
        int total=0,loud=0;
        double previous=0;
        for(int category=0;category<3;category++){
            int x=1680+category*960,z=-1600;
            var zone=area(x,z,1680,-1576,5500);
            var tab=odds.at(zone);
            int per=60000,rich=0;
            int[] danger={0,0,0};
            var count=new HashMap<String,Integer>();
            for(int tier=0;tier<3;tier++){
                Random loot=new Random(12240+category*10+tier);
                Random fireworks=new Random(21988+category*10+tier);
                int flare=0,unsafeFlare=0,parts=0;
                for(int k=0;k<per;k++){
                    boolean wild=category==0&&k%6==0;
                    var row=tab.pick(tier,wild,k%3!=0,id->count.getOrDefault(id,0),loot::nextInt);
                    boolean noisy=alert(firework,fireworks.nextInt(100));
                    if(noisy)flare++;
                    if(danger(row.effect())){danger[tier]++;if(noisy)unsafeFlare++;}
                    if(row.id().equals("fw_batch")||row.id().equals("fw_rivet")||row.id().equals("fw_spares")){
                        parts++;rich+=row.max()+row.min();
                    }
                    int seen=count.merge(row.id(),1,Integer::sum);
                    assert row.limit()==0||seen<=row.limit();
                    assert !row.items().stream().anyMatch(id->id.contains("gun")||id.contains("lucky"));
                }
                total+=per;loud+=flare;
                assert Math.abs(pct(flare,per)-15)<.75;
                assert Math.abs(pct(unsafeFlare,danger[tier])-15)<1.9;
                System.out.printf(Locale.ROOT,"%s/%d hazards %.2f supplies %.2f fireworks %.2f%n",
                    Area.values()[category],tier,pct(danger[tier],per),pct(parts,per),pct(flare,per));
            }
            assert danger[2]>danger[0]&&danger[0]>danger[1];
            assert rich>previous;previous=rich;
            assert count.get("star")==4;
            assert count.get("signal")>0;
            assert count.get("fw_lunch")>0&&count.get("fw_parade")>0;
            assert plain.at(zone).rows().stream().flatMap(v->v.items().stream()).noneMatch(k->k.startsWith("create:"));
        }
        for(String item:List.of("luckygroundwork:lucky_block","luckygroundwork:aurora_block","luckygroundwork:eclipse_block",
                "tacz:modern_kinetic_gun","tacz:ammo","tacz:attachment","gun_mods:gun","minecraft:shulker_box",
                "minecraft:elytra","minecraft:shulker_shell","minecraft:chorus_fruit","minecraft:respawn_anchor",
                "minecraft:ender_chest","minecraft:totem_of_undying","minecraft:ancient_debris","minecraft:heavy_core",
                "minecraft:trial_key","minecraft:ominous_trial_key","minecraft:mace","minecraft:enchanted_golden_apple",
                "minecraft:bedrock","minecraft:barrier","minecraft:structure_block","minecraft:light","minecraft:vault",
                "minecraft:wither_skeleton_skull","minecraft:debug_stick","minecraft:dragon_head","minecraft:jigsaw",
                "minecraft:end_crystal","minecraft:nether_star","minecraft:netherite_sword","minecraft:netherite_upgrade_smithing_template")){
            var copy=new Properties();copy.putAll(props);
            copy.setProperty("lucky.outcome.bad","1,1,1|any|none|"+item+"|1-1|0|yes");
            boolean refused=false;
            try{new CampaignOdds(LuckyTable.load(copy,id->64),id->64);}
            catch(IllegalArgumentException expected){refused=true;}
            assert refused;
        }
        for(float hp=.25f;hp<=40;hp+=.25f)for(int t=WARN;t<WARN+150;t++){
            float normal=damage(true,true,t,hp);
            assert footing(normal,true,true)<=normal;
            assert footing(normal,false,true)==normal;
            assert footing(normal,true,false)==normal;
            if(t<WARN+50&&hp>2)assert normal<hp;
        }
        assert footing(10,true,true)==6;
        assert !directed(.12,0)&&directed(.13,0)&&!directed(Double.NaN,1);
        assert !gap(.25,.25,1,1)&&!gap(2,2,0,0);
        for(int direction=0;direction<360;direction+=3)for(int radius=1;radius<=24;radius++){
            double a=Math.toRadians(direction);
            double ux=.6*Math.cos(a),uz=.6*Math.sin(a);
            int open=0;
            for(int angle=-180;angle<180;angle++){
                double b=a+Math.toRadians(angle+.5);
                boolean safe=gap(radius*Math.cos(b),radius*Math.sin(b),ux,uz);
                assert safe==(angle>=-30&&angle<30);
                if(safe)open++;
            }
            assert open==60;
        }
        for(int r=0;r<=24;r++){
            int hits=0,phase=-1;
            for(int t=0;t<limit(true,false);t++){
                if(cross(t,r)&&phase!=(t-WARN)/50){hits++;phase=(t-WARN)/50;}
            }
            assert hits==3;
        }
        for(int i=1;i<=REACH;i++){
            int charge=-1,shots=0;float hp=20;
            for(int t=0;t<limit(false,true);t++){
                if(snap(t))charge=t;
                if(!fire(t))continue;
                assert t>=WARN&&t-charge==LOCK;
                assert blast(i,0,0,i,0,0);
                assert !blast(i,0,2,i,0,0);
                assert !blast(-i,0,0,i,0,0);
                assert damage(false,true,WARN,2)==0;
                hp-=damage(false,true,t,hp);shots++;
            }
            assert shots==5&&hp<0;
        }
        System.out.printf(Locale.ROOT,"OK %d draws %.2f%% flashes, finite rewards, 5501 locations, 1036800 wind angles, 25 ring distances, 32 charges%n",total,pct(loud,total));
    }
}
