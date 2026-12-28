package shelterchecks;

import frostbases.*;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static shelterchecks.PowerTrial.*;

/** One-time flat world assembly and render coverage. This class belongs to the
 * isolated authoring fixture. Neither finished JAR needs it to load the save. */
final class FieldTrial {
    private static final Set<String> MODES=Set.of("field14","browse14","listen14","sound14",
        "relay14","compare14","items14","shows14","photos14","lanes14","run14","hands14",
        "quilt14","lab14","bench14","assembly14","final14","film14","arrival14","field15live","field15cash","field15cover","field15water","field15photo","field15views");
    private static final BlockPos HUB=at(0,61,0), SAFE=at(5,61,0);
    private final PowerTrial t;
    private final ReleaseTrial r;
    private final ServerPlayer p;
    private final List<Stand> rows;
    private record Stand(String kind,int x,int y,int z) {
        BlockPos at(int offset){return FieldTrial.at(x+offset,y,z);}
        boolean wide(){return Set.of("generator","turbo","bank","vault","shutter").contains(kind);}
        boolean high(){return Set.of("core","vault","bank","shutter","hatch","battery","wind","secret","lock").contains(kind);}
    }
    static boolean accepts(String mode){return MODES.contains(mode);}
    private static BlockPos at(int dx,int y,int z){return new BlockPos(dx+144,y,z);}
    FieldTrial(PowerTrial t){
        this.t=t;p=t.p;r=new ReleaseTrial(t);
        check(Boolean.getBoolean("frostbases.field14") && p.getTags().contains("field14"),"only a disposable field");
        try{
            rows=Files.readAllLines(t.save.resolve("field14.plan")).stream().map(line->{
                var a=line.split(" ");
                return new Stand(a[0],Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
            }).toList();
        }catch(java.io.IOException e){throw new AssertionError(e);}
        check(rows.size()==(Boolean.getBoolean("frostbases.field15")?62:60),"field index");
    }

    void schedule(String mode){
        if(mode.equals("field14")){assemble();return;}
        t.run(()->{t.select(0);t.delay=28;});
        switch(mode){
            case "field15live"->live15();
            case "field15cash"->cash15();
            case "field15cover"->range15();
            case "field15water"->water15();
            case "field15photo"->photo15();
            case "field15views"->{
                if(Boolean.getBoolean("frostbases.reviewEntry")){
                    bench("quick1-start",20);
                    t.run(()->{
                        check(p.getHealth()==20 && t.w.getFluidState(at(7,60,16)).isEmpty(),"safe dry entrance");
                        shot="field-hot-door";
                    });
                    var point=at(5,61,16);
                    t.run(()->{hit(point,Direction.WEST,.5,false);t.delay=35;});
                    t.run(()->{
                        var tap=t.w.getFluidState(at(7,60,16));
                        check(tap.is(net.minecraft.tags.FluidTags.WATER) && tap.isSource() &&
                            t.w.getFluidState(at(9,60,16)).is(net.minecraft.tags.FluidTags.WATER) &&
                            t.w.getFluidState(at(8,60,17)).isEmpty(),"tread stays dry next to trench");
                        t.view(149.25,61,17.57,152.1,60.9,16.6);t.delay=5;
                    });
                    t.run(()->{shot="field-tap-water";});
                    t.run(()->{hit(point,Direction.WEST,.5,false);t.delay=38;});
                    t.run(()->{
                        check(t.w.getFluidState(at(7,60,16)).isEmpty() && t.w.getFluidState(at(9,60,16)).isEmpty(),"recover the same water");
                        pass("working blue button, enclosed trench filled and drained by one bucket");
                    });
                    bench("pathWET-start",16);
                    t.run(()->{shot="field-hot-water";});
                    bench("quick2-start",45);
                    t.run(()->{shot="field-vent-handle";});
                    t.run(()->{pointer=true;tap=true;t.delay=20;});
                    t.run(()->{
                        pointer=false;
                        var pos=at(13,62,-1);
                        var state=t.w.getBlockState(pos);
                        check(state.is(Blocks.LEVER) && state.getValue(net.minecraft.world.level.block.LeverBlock.POWERED),
                            "real gear lever directly under the reticle");
                        pass("shaft reversed from initial view with one regular use");
                    });
                    bench("quick0-start",15);
                    t.run(()->check(PracticeBench.visitor(p) && (PracticeBench.guard(p,false)>>>9)==5,"back at live beam"));
                }else vault15();
            }
            case "browse14"->survey(false);
            case "compare14"->survey(true);
            case "quilt14"->details(4,"nii-",false);
            case "photos14"->details(0,"gru-",false);
            case "items14"->details(-4,"doof-",false);
            case "bench14"->details(0,"service-",true);
            case "assembly14"->details(-4,"bench-",true);
            case "lanes14"->visits();
            case "listen14"->directory();
            case "shows14"->scenes();
            case "run14"->alarm();
            case "sound14"->audition();
            case "hands14"->{
                for(String name:"drill-26 moon-38 greet-12 briquette-10 gnome-62 fizz-26 welcome-30 backup-30 snow-11 air-49 paper-25 scope-40 weight-66 keeper-25 chime-39 rebound-8 helper-21 stamp-20 escape-56 laundry-34 gallery-52 office-43 ridge-24 filter-36 idea-21 pit-17 spring-46 curtain-42".split(" "))
                    t.run(()->{shot="show14-"+name;});
                audition();
                t.photo("gen-high",162.63,61,-42.35,162,61.53,-39.55);
                t.photo("gen-common",162.63,61,-34.35,162,61.53,-31.55);
            }
            case "relay14"->drive();
            case "film14"->ReelTrial.schedule(t);
            case "arrival14"->{
                t.run(()->{t.delay=27;});
                t.run(()->{shot="dir14-tab0-group0-read1";});
                t.run(()->{shot="dir14-tab0-group0";});
                t.run(()->{t.delay=12;});
                t.run(()->{
                    check(Math.abs(p.getX()-149.5)<.2 && Math.abs(p.getZ()+2.5)<.2,"catalogue points at active vault");
                    shot="field-vault-example";
                });
                t.run(()->{t.use(SAFE);shot="ui-hope";});
                t.run(()->{p.closeContainer();t.select(0);t.delay=4;});
                t.run(()->{shot="dir14-tab0-group4";});
                t.run(()->{shot="dir14-tab2-group6";});
                t.run(()->{shot="dir14-tab1-group0";});
                t.run(()->{shot="dir14-tab3";});
                highlights();
                optics();
                t.photo("workbench",103.5,61,-24.63,103.5,61.62,-17.5);
                t.photo("aisle",144.5,61,-49.4,144.5,61.83,-39.55);
            }
            case "final14"->{
                directory();
                highlights();
                visits();
                optics();
                for(var row:rows) {
                    int col=switch(row.kind){
                        case "ratchet","lancer","shredder","vault" -> 4;
                        case "generator","periscope","shove","blower" -> -4;
                        case "turbo","charger","lens","crank" -> 0;
                        default -> 99;
                    };
                    if(col==99)continue;
                    double x=144+row.x+col+(row.wide()?0:.5),z=row.z+.5,y=row.y+(row.high()?1.02:.52);
                    double d=row.high()?2.92:row.wide()?2.59:2.02;
                    t.run(()->{t.view(x+.72,61.11,z-d,x,y,z);t.delay=6;});
                    t.run(()->{shot="exhibit-"+row.kind;});
                    if(!Set.of("charger","crank","turbo").contains(row.kind))continue;
                    t.run(()->{t.view(x-.54,61.07,z+d-.22,x,y,z);t.delay=6;});
                    t.run(()->{shot="exhibit-back-"+row.kind;});
                }
                for(var id:List.of("dir14-tab2-group0-show0","dir14-tab2-group5-show0",
                    "dir14-tab4-sections","dir14-tab4-sections-section10","dir14-tab4-still-still"))
                    t.run(()->{shot=id;});
                t.run(()->{t.delay=14;});
                t.run(()->{
                    check(Math.abs(p.getX()-126.5)<.2 && Math.abs(p.getZ()+66.05)<.2,"projection leads to matching NII distributor "+p.position());
                    shot="booth-destination";
                });
            }
            case "lab14"->{
                for(String name:"reel-44 pivot-38 clutch-31".split(" "))t.run(()->{shot="show14-"+name;});
                workshop();
                highlights();
                visits();
            }
            default->highlights();
        }
    }

    private void prefab(String name){
        var drops=t.w.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean old=drops.get();
        try{drops.set(false,t.w.getServer());t.prefab(name);}
        finally{drops.set(old,t.w.getServer());}
    }
    private void fit(BlockPos pos,String id){
        t.facing(pos);t.hand(t.kit(id));
        var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false);
        p.setShiftKeyDown(true);
        try{p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);}
        finally{p.setShiftKeyDown(false);}
        check(t.w.getBlockEntity(pos) instanceof Node,"placed "+id);
        t.hand(ItemStack.EMPTY);t.use(pos);
    }
    private void assemble(){
        t.run(()->{
            p.setGameMode(GameType.SURVIVAL);
            t.select(0);p.getInventory().clearContent();
            t.view(144.5,61,-1,144.5,62,0);t.delay=112;
        });
        t.run(()->{prefab("common");t.delay=31;});
        t.run(()->{
            check(t.w.getBlockState(at(0,60,1)).is(Blocks.POLISHED_TUFF),"field foundation");
            VaultCoins.finishes(t.w);
            fit(HUB,"core_despicable");Scenario.click(p,"49");Scenario.click(p,"Закрепить");p.closeContainer();t.delay=12;
        });
        t.run(()->{
            fit(SAFE,"vault_despicable");Scenario.click(p,"Закрепить");p.closeContainer();
            check(RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW),"field ownership");
            t.hand(new ItemStack(Items.DIAMOND,3));t.use(SAFE);Scenario.click(p,"Вложить");p.closeContainer();
            check(p.getMainHandItem().isEmpty(),"secured sample");
            t.hand(VaultCoins.sample(Boolean.getBoolean("frostbases.field15")?40:11));t.use(SAFE);Scenario.click(p,"Вложить");
            check(p.getMainHandItem().isEmpty() && ItemStack.matches(Scenario.panel(p).view().lines().get(1).icon(),
                VaultCoins.sample(Boolean.getBoolean("frostbases.field15")?40:11)),"physical coins stored in a separate stack");
            p.closeContainer();
            t.view(144.5,61,-2.5,144.5,62,0);t.delay=10;
        });
        t.run(()->{prefab("finishing");t.delay=55;});
        t.run(()->{
            int count=0;
            for(var row:rows)for(int col:new int[]{4,0,-4}){
                var pos=row.at(col);
                var state=t.w.getBlockState(pos);
                var name=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                var series=col==0?"despicable":col>0?"standard":"phineas";
                check(name.equals(row.kind) && state.toString().contains("series="+series),row.kind+" "+pos+" "+state);
                if(t.w.getBlockEntity(pos) instanceof PowerNode n){
                    check(n.type().id().equals(row.kind),"device family "+name);
                }
                check(t.w.isEmptyBlock(pos.north(3)) || pos.getY()==60,"observation lane "+name);
                count++;
            }
            pass("field "+count+" physical exhibits and accessible viewing positions");
            if(Boolean.getBoolean("frostbases.field15")){
                t.hand(ItemStack.EMPTY);t.delay=5;
                return;
            }
            for(int x:new int[]{18,6,-6,-18}){
                var a=t.node(at(x,61,21));
                System.out.println("FROSTBASES MOUNT "+a.type()+" "+a.dial()+" "+a.status());
            }
            t.hand(ItemStack.EMPTY);
            t.delay=8;
        });
        if(Boolean.getBoolean("frostbases.field15")){
            t.run(()->{
                prefab("tools");
                p.getInventory().setItem(22,t.kit("mechanics_journal"));
                p.getInventory().setItem(26,VaultCoins.sample(7));
                p.inventoryMenu.broadcastChanges();t.select(0);t.delay=61;
            });
            t.run(()->{
                check(p.getTags().contains("field15_built"),"authorised field 15 host");
                check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(8).is(Items.COMPASS),"field 15 kit");
                check(p.getX()>132 && p.getX()<134 && p.getZ()>2 && p.getZ()<3,"alarm start");
                check((t.node(at(-13,62,5)).dial()&7)==3,"live quiet horn");
                pass("one registered owner, survival visitor and active, silent alarm at arrival");
                shot="field15-start";
            });
            if(Boolean.getBoolean("frostbases.reviewShelf"))
                t.run(()->{shot="dir14-tab2-replies-group1";});
            return;
        }
        for(int x:new int[]{18,6,-6,-18}){
            var pos=at(x,61,21);
            t.run(()->{t.view(pos.getX()+.67,61,22.64,pos.getX()+.5,61.32,21.8);t.delay=4;});
            t.run(()->{r.operation(pos,new Vec3(0,.15,0),StationMenu.SWITCH);t.delay=6;});
            t.run(()->{var n=t.node(pos);check((n.dial()&3)==3,"live "+n.type()+" "+n.dial()+" "+n.status());});
        }
        for(var pos:List.of(at(18,60,-18),at(18,60,-17),at(8,61,-17),at(0,61,-17),at(-10,61,-17),at(-18,61,-17))){
            var low=pos.getY()==60;
            var wall=pos.getX()==152 || pos.getX()==134;
            t.run(()->{
                t.view(pos.getX()+(wall?1.9:.5),61,low?-19.42:wall?-16.6:-18.63,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);t.delay=4;
            });
            t.run(()->{
                var n=t.node(pos);
                var aim=switch(n.type()){
                    case DROP_FLOOR->new Vec3(0,.445,0);
                    case CUT_GATE->new Vec3(.463,0,0);
                    case TINES->new Vec3(0,-.478,0);
                    default->Vec3.ZERO;
                };
                r.operation(pos,aim,StationMenu.SWITCH);t.delay=6;
            });
            t.run(()->{var n=t.node(pos);check((n.dial()&3)==3,"live "+n.type()+" "+n.dial()+" "+n.status());});
        }
        t.run(()->{
            pass("one working shelter, five separate trap lanes and four live shooting lanes");
            for(var pos:List.of(at(-20,63,-6),at(18,62,5)))check(t.rpm(pos)==0,"power off at rest "+pos);
            for(var pos:List.of(at(16,61,-4),at(18,61,-4),at(-18,62,6),at(-21,62,5),at(-15,62,5),at(-13,62,5))){
                var n=t.node(pos);
                System.out.println("FROSTBASES CONNECTED "+pos+" "+n.type()+" "+n.status()+" "+n.dial());
                check((n.dial()&2)!=0 && (n.dial()&8)==0,"ready "+n.type()+" "+n.status());
            }
            prefab("tools");
            p.getInventory().setItem(22,t.kit("mechanics_journal"));
            p.inventoryMenu.broadcastChanges();t.select(0);t.delay=43;
        });
        t.run(()->{
            check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(8).is(Items.COMPASS),"field navigation");
            check(p.getInventory().getItem(22).is(Items.WRITTEN_BOOK),"survival handbook in bag");
            check(p.getInventory().getItem(23).is(t.kit("lock_probe").getItem()) &&
                ItemStack.matches(p.getInventory().getItem(24),new ItemStack(Items.GOLD_NUGGET,3)),
                "resonator and three ordinary nuggets next to handbook");
            check(p.getZ() < -36 && p.getZ()>-39,"arrival");
            shot="field-arrival";
        });
    }

    static volatile int calls,voices;
    static volatile long sirenTime,replyTime;
    private void alarm(){
        var beam=at(-15,62,5);var desk=at(-16,62,6);var horn=at(-13,62,5);
        t.run(()->{
            p.setGameMode(GameType.SURVIVAL);
            t.view(131.5,61,1.8,131.5,62.5,5.4);t.delay=40;
        });
        t.run(()->{
            check((t.node(horn).dial()&7)==3,"quiet before crossing "+t.node(horn).dial());
            t.view(129.5,61,2.4,131.5,62.5,5.4);t.delay=18;
        });
        t.run(()->{
            check((t.node(horn).dial()&7)==3 && calls==0,"installer is authorised");
            t.view(131.5,61,1.8,131.5,62.5,5.4);
            p.addTag("frostbases_flip");t.delay=25;
        });
        t.run(()->{
            t.view(149.5,61,-2,149.5,62,.4);t.delay=6;
        });
        t.run(()->{
            check(!RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW) &&
                RaidPolicy.permits(p,SAFE,RaidPolicy.Action.BREACH),"visitor can only try to breach");
            t.view(131.5,61,1.8,131.5,62.5,5.4);t.delay=15;
        });
        t.run(()->{
            t.view(129.5,61,2.4,131.5,62.5,5.4);t.delay=21;
        });
        t.run(()->{
            for(var at:List.of(beam,desk,horn))pass("signal "+t.node(at).type()+" "+t.node(at).dial()+" "+t.node(at).status());
            int bits=t.node(horn).dial();
            check((bits&7)==7 && (bits>>>11&7)==2,"single beam arms an audible alarm");
            t.delay=23;
        });
        t.run(()->{shot="live-watch";});
        t.run(()->{t.delay=35;});
        t.run(()->{
            double gap=(replyTime-sirenTime)/1e9;
            pass("watch calls="+calls+" voices="+voices+" gap="+gap);
            check(calls==1 && voices==1 && gap>=1.47,"one reply only after first siren");
            t.view(149.5,61,-2,149.5,62,.4);
            p.addTag("frostbases_flip");t.delay=17;
        });
        t.run(()->{
            check(RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW) &&
                !RaidPolicy.permits(p,SAFE,RaidPolicy.Action.BREACH),"return to owner");
            pass("owner, visitor and owner again at the actual vault");
        });
    }

    private void bench(String keys,int ticks){
        t.run(()->{shot="bench15-"+keys;});
        t.run(()->{t.delay=ticks;});
    }
    private void cross(int n,boolean silent,boolean detection){
        var horn=at(-13,62,5);
        t.run(()->{
            pass("standby "+n+" at "+p.position()+" guard="+PracticeBench.guard(p,false)+" visitor="+PracticeBench.visitor(p));
            t.view(129.5,61,2.4,131.5,62.5,5.4);t.delay=21;
        });
        t.run(()->{
            int flags=PracticeBench.guard(p,false);
            int dial=t.node(horn).dial();
            pass("cross "+n+" guard="+flags+" horn="+dial+" "+t.node(horn).status()+" calls="+calls+" overlay="+voices);
            check(((flags&8)!=0)==detection,"alarm detector "+n);
            check(((dial&7)==7)==!silent,"real horn switch "+n);
            if(!silent)check((dial>>>11&7)==2,"entry severity");
            if(n==1)shot="field-alarm-live";
            t.delay=26;
        });
        t.run(()->check(calls==Math.min(n,2) && voices==0,"one spatial notification, no voice overlay"));
    }
    private void cash15(){
        check(net.neoforged.fml.ModList.get().isLoaded("frostmarket"),"frozen market loaded");
        var factory=VaultCoins.sample(1);
        var nugget=new ItemStack(Items.GOLD_NUGGET);
        var wallet=new ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("frostmarket:wallet")));
        bench("group2-next-start",22);
        t.run(()->{
            check(RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW),"owner only");
            check(!wallet.isEmpty() && VaultCoins.quantity(p,factory)==7 && VaultCoins.quantity(p,nugget)==3,"7 loose + three ordinary");
            t.select(0);t.hand(wallet);t.delay=5;
        });
        t.run(()->{
            t.use(SAFE);
            var menu=Scenario.panel(p);
            VaultCoins.stock(menu,factory,40);
            check(!menu.clickMenuButton(p,menu.code(menu.view().cells())) && p.getMainHandItem()==wallet,"wallet excluded");
            p.closeContainer();t.delay=4;
        });
        t.run(()->{
            p.gameMode.useItem(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
            shot="wallet15-deposit";
        });
        t.run(()->{t.delay=13;});
        t.run(()->{
            check(VaultCoins.quantity(p,factory)==0 && VaultCoins.quantity(p,nugget)==3,"market kept ordinary gold");
            shot="wallet15-withdraw";
        });
        t.run(()->{t.delay=13;});
        t.run(()->{
            check(VaultCoins.quantity(p,factory)==7 && VaultCoins.quantity(p,nugget)==3,"genuine market cash withdrawn");
            shot="wallet15-done";
        });
        t.run(()->{t.delay=10;});
        t.run(()->{
            t.use(SAFE);
            var page=Scenario.panel(p);
            int k=p.getInventory().findSlotMatchingItem(factory);
            check(k>=0,"factory stack");
            int button=page.code(page.view().pack()+((k+27)%36));
            check(page.clickMenuButton(p,button),"all seven from inventory");
            VaultCoins.stock(Scenario.panel(p),factory,47);
            check(VaultCoins.quantity(p,factory)==0 && VaultCoins.quantity(p,nugget)==3,"stored once");
            p.closeContainer();t.delay=4;
        });
        t.run(()->{t.use(SAFE);shot="ui-vault47";});
        t.run(()->{
            var menu=Scenario.panel(p);
            check(menu.clickMenuButton(p,menu.code(1,true)),"one coin from slot two");
            VaultCoins.stock(Scenario.panel(p),factory,46);
            check(VaultCoins.quantity(p,factory)==1 && VaultCoins.quantity(p,nugget)==3,"one loose coin");
            p.closeContainer();pass("FrostMarket c9247ce wallet > 7 loose > 40+7 > 46+1, 3 ordinary, no pouch deposit");
        });
        bench("guest-start",21);
        t.run(()->{
            check(!RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW) && RaidPolicy.permits(p,SAFE,RaidPolicy.Action.BREACH),"visitor sees lock only");
            t.select(1);t.use(SAFE);shot="ui-vault-drill";
        });
        t.run(()->{p.closeContainer();t.select(0);t.delay=4;});
        bench("host-start",21);
        t.run(()->{
            check(RaidPolicy.permits(p,SAFE,RaidPolicy.Action.WITHDRAW) && !RaidPolicy.permits(p,SAFE,RaidPolicy.Action.BREACH),"back to lawful owner");
            t.use(SAFE);VaultCoins.stock(Scenario.panel(p),factory,46);
            check(VaultCoins.quantity(p,factory)==1 && VaultCoins.quantity(p,nugget)==3,"survives role and kit");
            p.closeContainer();pass("guest/host permission boundary, intact after role change");
        });
    }

    private void live15(){
        t.run(()->{
            check(PracticeBench.visitor(p) && calls==0 && p.getX()>132 && p.getX()<134,"loaded as unauthorised visitor next to quiet beam");
            shot="field-entrance";
        });
        cross(1,false,true);
        bench("repeat",28);
        cross(2,false,true);
        bench("host-beam",24);
        cross(3,true,false);
        bench("guest-beam",22);
        bench("horn",22);
        cross(4,true,true);
        bench("reset",25);
        bench("battery",30);
        cross(5,true,false);
        bench("reset",25);
        bench("call",43);
        t.run(()->{
            pass("call on duty "+PracticeBench.guard(p,false)+" voice channels="+voices+" sirens="+calls);
            check(calls==3 && PracticeBench.visitor(p),"manual call via actual powered desk");
        });
        bench("quick2-start",60);
        var blower=at(15,61,-1);
        t.run(()->{
            pass("FAN "+t.node(blower).dial()+" "+t.node(blower).status()+" "+t.node(at(11,61,-1)).status());
            shot="field-blower";
        });
        t.run(()->{
            t.view(157.4,61,1.3,157.5,62.4,-.5);
            t.select(0);t.use(at(13,62,-1));t.delay=36;
        });
        t.run(()->{
            pass("REV "+t.node(blower).dial()+" "+t.node(blower).status()+" "+t.w.getBlockState(at(13,62,-1)));
            shot="field-drive";
        });
        range15();
    }
    private void hit(BlockPos at,Direction face,double height,boolean sneak){
        var point=Vec3.atBottomCenterOf(at).add(0,height,0).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5));
        t.select(0);
        p.setShiftKeyDown(sneak);
        try{
            p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(point,face,at,false));
        }finally{p.setShiftKeyDown(false);}
    }
    private StationMenu service(BlockPos pos,boolean sluice){
        double y=sluice?ControlFace.REAR_Y/16:.86;
        t.view(pos.getX()+.5,61,pos.getZ()+2.65,pos.getX()+.5,pos.getY()+y,pos.getZ()+1);
        hit(pos,Direction.SOUTH,y,true);
        check(p.containerMenu instanceof StationMenu,"cabinet "+pos+" "+p.containerMenu);
        return (StationMenu)p.containerMenu;
    }
    private int liquid(){
        int n=0;
        for(var cell:BlockPos.betweenClosed(at(14,61,-8),at(19,63,-5)))
            if(!t.w.getFluidState(cell).isEmpty())n++;
        return n;
    }
    private void water15(){
        var pump=at(16,61,-4);var door=at(13,61,-7);var fan=at(15,61,-1);
        bench("group6-start",35);
        t.run(()->{
            var menu=service(pump,true);
            pass("fill start "+t.node(pump).status());
            check(menu.clickMenuButton(p,StationMenu.FLOOD),"inlet");
            p.closeContainer();t.delay=153;
        });
        t.run(()->{pass("fill "+liquid()+" "+t.node(pump).status());shot="snap-water-ready";});
        bench("viewside",15);
        t.run(()->{
            pass("at door "+p.position()+" wet="+liquid()+" "+t.w.getBlockState(door));
            hit(door,Direction.WEST,.74,false);t.delay=145;
        });
        t.run(()->{
            pass("open "+t.w.getBlockState(door)+" retained="+liquid()+" "+t.node(pump).status());
            hit(door,Direction.WEST,.74,false);t.delay=9;
        });
        bench("viewfill",10);
        t.run(()->{
            service(pump,true);t.delay=7;
        });
        t.run(()->{
            var menu=(StationMenu)p.containerMenu;
            pass("return "+liquid()+" "+t.node(pump).status()+" lost="+reading.getInt("loss")+" reserve="+reading.getInt("reserve"));
            check(menu.clickMenuButton(p,StationMenu.FLOOD),"return");
            p.closeContainer();t.delay=73;
        });
        t.run(()->pass("dry "+liquid()+" "+t.node(pump).status()));
        bench("quick2-start",49);
        t.run(()->{
            service(fan,false);t.delay=7;
        });
        t.run(()->{
            var m=(StationMenu)p.containerMenu;
            pass("branch drive "+reading.getString("airDrive")+" "+reading.getString("airRoute"));
            check(m.clickMenuButton(p,SettingDial.FUNCTION+1),"dose");
            p.closeContainer();t.delay=32;
        });
        t.run(()->{
            service(fan,false);t.delay=7;
        });
        t.run(()->{
            pass("dose "+reading.getInt("airCells")+" marked="+reading.getInt("airCount")+" "+reading.getString("airRoute"));
            p.closeContainer();
        });
        bench("viewchamber",9);
        t.run(()->{pass("under glass "+p.position());shot="snap-gas-sight";});
        bench("viewfan",7);
        t.run(()->{
            t.view(157.4,61,1.3,157.5,62.4,-.5);
            t.select(0);t.use(at(13,62,-1));t.delay=50;
        });
        t.run(()->{
            service(fan,false);t.delay=7;
        });
        t.run(()->{
            pass("reverse "+reading.getString("airDrive")+" "+reading.getInt("airCells")+" marked="+reading.getInt("airCount")
                +" "+reading.getString("airRoute")+" "+t.node(fan).status());p.closeContainer();
        });
        bench("quick1-lane2-pathADVANCE-start",175);
        bench("lane1-start",46);
        t.run(()->{shot="snap-bridge-player";t.delay=72;});
        bench("group2-prev-host-start",29);
        t.run(()->{
            pass("seal "+p.position()+" "+t.node(at(-17,61,-7)).status());
            hit(at(-17,61,-7),Direction.SOUTH,.57,true);
            if(p.containerMenu instanceof StationMenu)shot="ui-fuse-preview";
        });
        t.run(()->p.closeContainer());
        bench("quick0-start",15);
    }
    private void session(boolean returning){
        // Apply just the mod's real lifecycle handlers to this private copy.
        // No network change, no global event dispatch and no edits to an ACL.
        check(Boolean.getBoolean("frostbases.clientCheck") && Boolean.getBoolean("frostbases.field15")
            && p.getServer().isSingleplayerOwner(p.getGameProfile()) && !p.getServer().isPublished(),"private rehearsal");
        try{
            var type=Class.forName("frostbases.ShelterService");
            var service=type.getDeclaredMethod("forLevel",net.minecraft.world.level.Level.class);
            service.setAccessible(true);
            Object event=returning?new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p)
                :new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p);
            var method=type.getDeclaredMethod(returning?"join":"logout",event.getClass());
            method.setAccessible(true);
            method.invoke(service.invoke(null,t.w),event);
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private void vault15(){
        var coin=VaultCoins.sample(1);
        var diamond=new ItemStack(Items.DIAMOND);
        var pick=RaidPolicy.Action.BREACH;
        for(int turn=0;turn<2;turn++){
            bench(turn==0?"group2-next-guest-start":"guest-start",21);
            t.run(()->{
                check(RaidPolicy.permits(p,SAFE,pick),"drill with owner present");
                t.select(2);t.use(SAFE);
                Scenario.click(p,"Начать вскрытие");
                t.delay=316; // Wait for the ordinary 15-second drill, not an instant-open flag.
            });
            if(turn==0)t.run(()->{
                var old=Scenario.panel(p);
                int where=VaultCoins.receipt(old,coin);
                int code=old.code(where);
                check(!old.clickMenuButton(p,old.code(where,true)),"no shortcut for full stack");
                Scenario.click(p,where);
                check(VaultCoins.quantity(p,coin)==8 && !old.clickMenuButton(p,code),"one coin, stale menu rejected");
                var choice=Scenario.panel(p);
                int other=choice.code(VaultCoins.receipt(choice,diamond));
                session(false);
                try{
                    check(!RaidPolicy.permits(p,SAFE,pick) && !choice.stillValid(p) &&
                        !choice.clickMenuButton(p,other) && VaultCoins.quantity(p,diamond)==0 &&
                        PracticeBench.shelter(p)==null,"offline stops current and future loot");
                }finally{session(true);}
                check(!choice.clickMenuButton(p,other) && VaultCoins.quantity(p,coin)==8,"old offer dead after join");
                p.closeContainer();t.select(0);
                pass("one coin, logout interrupted live loot, stale click also refused on join");
            });
            else t.run(()->{
                Scenario.click(p,VaultCoins.receipt(Scenario.panel(p),diamond));
                check(VaultCoins.quantity(p,diamond)==1 && !RaidPolicy.permits(p,SAFE,pick),"remaining pick spent only once");
                p.closeContainer();t.select(0);
            });
        }
        bench("host-start",18);
        t.run(()->{
            t.use(SAFE);
            VaultCoins.stock(Scenario.panel(p),coin,39);
            VaultCoins.stock(Scenario.panel(p),diamond,2);
            check(VaultCoins.quantity(p,coin)==8 && VaultCoins.quantity(p,diamond)==1,"conserved 47 and 3");
            p.closeContainer();pass("shared two-pick cap survived join and second drill: 39 + 8, 2 + 1");
        });
    }
    private void gallery15(){
        t.run(()->{
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying=true;p.onUpdateAbilities();
            t.w.setDayTime(1800);
        });
        for(var row:rows){
            if(!Set.of("cistern","blower","booster","torchjet","railgun","paint_jet").contains(row.kind))continue;
            double x=144+row.x+.5,y=row.y+.52,z=row.z+.5;
            double dist=Set.of("torchjet","railgun").contains(row.kind)?5.29:6.45;
            t.run(()->{t.view(x+.06,61.4,z-dist,x,y,z);t.delay=12;});
            t.run(()->{shot="family-"+row.kind;t.delay=1;});
            if(Set.of("torchjet","railgun").contains(row.kind)){
                t.run(()->{t.view(x+1.12,61.33,z-2.36,x,61.65,z);t.delay=4;});
                t.run(()->{shot="snap-profile-"+row.kind;t.delay=0;});
            }
        }
        bench("quick0-start",19);
    }
    private void photo15(){
        // The release field itself, not a reconstruction for the camera.
        bench("group2-prev-prev-host-start",22);
        var panel=at(-7,61,-6);
        t.run(()->{
            pass("facade "+p.position()+" "+t.w.getBlockState(panel)+" "+t.node(panel).status());
            t.view(138.65,61,-9.6,137.53,62,-5.7);t.delay=5;
        });
        t.run(()->{shot="snap-facade-shut";});
        t.run(()->{t.select(0);t.use(panel);t.delay=12;});
        t.run(()->{
            pass("open cedar "+t.w.getBlockState(panel));shot="snap-facade-open";
        });
        bench("quick2-style2-start",54);
        t.run(()->{
            t.view(157.84,61,1.66,159.88,61.68,-.58);t.delay=4;
        });
        t.run(()->{shot="snap-bearing";});
        t.run(()->{
            // A view from the aisle and a higher cutaway over the same line.
            t.view(155.12,61,4.52,159.62,62.15,-.41);t.delay=5;
        });
        t.run(()->{shot="profile-day";});
        t.run(()->{t.w.setDayTime(12750);t.delay=35;});
        t.run(()->{shot="profile-dusk";});
        t.run(()->{
            t.w.setDayTime(1800);
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            t.view(149.1,65.65,2.52,161,62.14,-.94);t.delay=19;
        });
        t.run(()->{shot="profile-line";});
        t.run(()->{t.view(159.42,63.83,1.08,162.55,62.8,-.4);t.delay=6;});
        t.run(()->{shot="snap-joint";});
        // Let the same scene selector return the host to survival.
        gallery15();
        vault15();
    }
    private void range15(){
        // Use the ordinary menu routes and see the actual entries in RangeRun.
        bench("quick1-lane2-start",101);
        bench("pathADVANCE-armour-start",185);
        bench("next-pathCROSS-start",108);
        bench("pathADVANCE-armour-start",185);
        bench("lane1-start",47);
        t.run(()->{shot="snap-bridge-player";t.delay=144;});
        bench("lane0-pathCROSS-armour-start",140);
        bench("quick0-start",25);
        t.run(()->{
            check(PracticeBench.visitor(p) && PracticeBench.guard(p,false)>0 && (calls==3 || calls==0),"range to alarm, no stale signal");
            pass("entry restored after real menu transitions");
        });
    }
    private void scenes(){
        for(String name:"helper-22 gallery-48 taste-18 misfire-23 mishap-30 laundry-26 proof-30 pair-37 curtain-24 pennant-12 watch-23 salute-44 stamp-15 winter-24 load-22 evac-27 stroke-14 cover-40 gauge-22 idea-20 nap-26 filter-49 turbo-24 warning-31 drawer-37 peek-30 escape-56 office-32 ridge-19 revenge-22 spring-46 clockwork-49 coverup-62 note-52 truce-47 antenna-26 drum-34 step-14 bolt-16 pump-29 shreds-29 screen-23 turn-31 barrel-24 pit-30 push-22 gate-40 paint-17 teeth-20 drill-26 moon-38 greet-12 briquette-10 gnome-62 fizz-26 welcome-30 backup-30 snow-11 air-49 paper-25 scope-40 weight-66 keeper-25 chime-39 rebound-8 reel-44 pivot-38 clutch-31 branches-34 paperout-43 refill-39".split(" "))
            t.run(()->{shot="show14-"+name;});
    }
    private void audition(){
        for(var id:List.of("dir14-tab4","dir14-tab4-sections","dir14-tab4-sections-section7","dir14-tab2-group0-show0","dir14-tab2-group0-row0",
                "dir14-tab2-group2-row0","dir14-tab2-group3-row0","dir14-tab2-group5-row0","dir14-tab3"))
            t.run(()->{shot=id;});
    }
    private void directory(){
        t.run(()->{t.select(8);shot="dir14-tab0-group0";});
        t.run(()->{t.delay=13;});
        t.run(()->{
            check(Math.abs(p.getX()-148.5)<.2 && Math.abs(p.getZ()+34.05)<.2,"close comparison "+p.position());
            check(p.getMainHandItem().isEmpty(),"compass automatically gives way to empty hand");
            shot="field-core";
        });
        t.run(()->{shot="dir14-tab1-group2";});
        t.run(()->{t.delay=12;});
        t.run(()->{
            check(Math.abs(p.getZ()-11.5)<.3,"jump to range "+p.position());
            shot="field-cover";
        });
        for(var id:List.of("dir14-tab2-group0-row0","dir14-tab2-group3-row0","dir14-tab2-group5-row0","dir14-tab3"))
            t.run(()->{shot=id;});
    }
    private void details(int offset,String prefix,boolean rear){
        t.run(()->{p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();});
        for(var row:rows){
            var x=144+row.x+offset+(row.wide()?0:.5);
            var y=row.y+(row.kind.equals("wind")?2.22:row.kind.equals("cut_gate")?.84:row.high()?1.02:.52);
            var z=row.z+.5;
            var dz=row.kind.equals("wind")?5.3:row.high() || row.kind.equals("cut_gate")?2.92:row.wide()?2.6:Set.of("trip","cable","snare","moth").contains(row.kind)?1.59:2.17;
            t.run(()->{t.view(x+(rear?-.81:.77),61.19,z+(rear?dz:-dz),x,y,z);t.delay=5;});
            t.run(()->{shot=prefix+row.kind;t.delay=0;});
        }
    }

    private void optics(){
        t.photo("floor-camera",96.14,61,2.22,96.5,61.56,.5);
        t.photo("fixed-scope",108.2,61,2.38,108.5,61.56,.5);
        t.photo("rear-optics",103.9,61.36,8.93,103.5,61.45,.5);
    }
    private void workshop(){
        t.run(()->{p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();});
        for(int i=0;i<3;i++){
            int shift=i==0?4:i==1?0:-4;
            String group=i==0?"nii":i==1?"gru":"doof";
            for(var row:rows){
                boolean polar=i==0;
                if(!(polar?Set.of("core","vault","bell","sluice","periscope","lens","squall","ratchet","lancer","grille","blower",
                    "shredder","crank","turbo","generator","viewer","bank","lock","charger","booster"):
                    Set.of("viewer","moth","patrol","crank","cell","generator","charger","booster","solar","wind","turbo"))
                    .contains(row.kind))continue;
                double x=144+row.x+shift+(row.wide()?0:.5);
                double y=row.y+(row.high()?1.02:.52),z=row.z+.5;
                double distance=row.high()?2.88:row.wide()?2.59:row.kind.equals("moth")?1.39:2.06;
                t.run(()->{t.view(x+(polar?.66:-.69),61.02,z+(polar?-1:1)*distance,x,y,z);t.delay=5;});
                t.run(()->{shot="shop-"+group+"-"+row.kind;t.delay=0;});
            }
            t.photo("rear-lens-"+group,96.5+shift/2.-.3,61,2.38,96.5+shift/2.,61.56,.5);
            t.photo("rear-scope-"+group,110.5+shift/2.-.3,61,2.38,110.5+shift/2.,61.56,.5);
        }
        t.photo("three-lenses",95.96,61,4.87,96.5,61.57,.5);
        t.photo("three-reels",100.5,61, -49.81,100.5,61.53,-55.5);
    }
    private void survey(boolean rear){
        t.run(()->{p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();});
        for(var row:rows){
            var x=144+row.x+(row.wide()?0:.5);
            var y=row.y+(row.high()?1.05:.52);
            var z=row.z+.5;
            t.run(()->{t.view(x+.06,61.4,z+(rear?5.9:-6.45),x,y,z);t.delay=6;});
            t.run(()->{shot=(rear?"back-":"family-")+row.kind;t.delay=1;});
        }
    }
    private void visits(){
        t.photo("view-press",129,61,-2,125,62.15,-6);
        t.photo("view-air",157,61.4,1,162,62,5.5);
        t.photo("view-alarm",127,61,1,126,62,6);
        t.photo("view-pool",161,61,-.3,161,62,-4.5);
        t.photo("view-entrance",144.5,61,-10,144,62,-6);
        t.photo("view-parts",179.5,61,-22,179,62,-18);
        t.photo("view-breech",137.5,61,23.5,138.5,62,21);
        t.photo("view-fire",138.5,61,14.4,138.5,62,21);
        t.photo("view-pit",162.5,61,-21.5,162,60.9,-17);
        t.photo("view-spikes",125.6,61,-20.4,126,61,-17);
        t.photo("view-push",153.5,61,-20.4,152.5,61.5,-17);
        t.photo("view-ink",135.5,61,-20.4,134.5,61.5,-17);
        t.photo("view-gate",144.5,61,-20.4,144.5,61.8,-17);
        t.photo("view-pylon",145.3,61,-3,144.5,62,0);
    }
    private void highlights(){
        t.run(()->{p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();});
        t.photo("overhead",145,104,-55,144,60,0);
        t.photo("stand-comparison",144.5,61,-38.12,144.5,61.86,-31.5);
        t.photo("core-office",141.17,61,-33.5,140.5,62,-31.5);
        t.photo("core-staff",145.21,61,-33.5,144.5,62,-31.5);
        t.photo("core-polar",149.13,61,-33.5,148.5,62,-31.5);
    }
    private void toggle(BlockPos at,boolean down){
        var n=t.node(at);
        var c=at.getCenter();
        var face=n.front();
        Vec3 contact=c.relative(face,.5-(at.getY()==61?.43:1.43)/16)
                .add(0,(at.getY()==61?(down?5.84:4.65):(down?13.26:11.05))/16-.5,0);
        var dest=c.relative(face,2.7);
        t.view(dest.x,61,dest.z,contact.x,contact.y,contact.z);
        t.hand(ItemStack.EMPTY);
        var h=r.pick(at,contact.subtract(c));
        var target=ControlFace.pick(n,p.getEyePosition(),h);
        check(target!=null && target.button()==2,"central moving lever "+at);
        r.tap(h);
        check(p.containerMenu==p.inventoryMenu,"works by hand without a menu");
    }
    private void drive(){
        var cut=at(-18,61,-6);
        var fan=at(13,62,5);
        var forge=at(-20,63,-6);
        var prop=at(18,62,5);
        t.run(()->{toggle(cut,false);t.delay=42;});
        t.run(()->{check(Math.abs(t.rpm(forge))>=16,"moving press "+t.rpm(forge));toggle(cut,true);t.delay=28;});
        t.run(()->{toggle(fan,false);t.delay=38;});
        t.run(()->{check(Math.abs(t.rpm(prop))>=16,"fan "+t.rpm(prop));toggle(fan,true);t.delay=52;});
        t.run(()->{check(t.rpm(forge)==0 && t.rpm(prop)==0,"no idle Create drives");pass("two independent physical drives");});
    }
}
