package lynx.qa;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import fw.lynx.Lynx;

/** Synthetic multiplayer integration: each body occupies a slot in the
 * isolated server's player list so owner lookup on the Create crank is real.
 * We deliberately use fixture positions and test the complete interaction and
 * contribution pipeline here; travel and balance are checked by the client. */
final class Party {
    final FjordTest r;
    final ServerLevel w;
    final ServerPlayer a,b;
    ServerPlayer intruder;
    final Map<UUID,ServerPlayer> directory;
    final List<ServerPlayer> players;
    int won,hitA,hitB;
    @SuppressWarnings("unchecked")
    Party(FjordTest test)throws Exception{
        r=test;w=r.w;
        PlayerList l=w.getServer().getPlayerList();
        var dir=PlayerList.class.getDeclaredField("playersByUUID");dir.setAccessible(true);
        var list=PlayerList.class.getDeclaredField("players");list.setAccessible(true);
        directory=(Map<UUID,ServerPlayer>)dir.get(l);
        players=(List<ServerPlayer>)list.get(l);
        r.check(players.isEmpty(),"no network clients");
        for(var site:new int[][]{{3830,-171},{3997,-198},{3929,-169},{4019,-164},{4048,-244},{4136,-193},{4105,-112},{4105,-84}})
            r.load(site[0],site[1],1);
        // Fake players don't broadcast a normal client chunk radius. Include
        // every arena corner, its towers, jump endpoints and a ticking halo.
        if(!Boolean.getBoolean("lynx.shortrange"))r.load(4105,-84,3);
        a=add(11);b=add(12);
    }
    ServerPlayer add(int i){
        var p=r.player(i);
        directory.put(p.getUUID(),p);return p;
    }
    void remove(ServerPlayer p){
        directory.remove(p.getUUID());players.remove(p);p.discard();
    }
    // FakePlayer has no network channel. Only the server pre-tick handlers
    // need the player enumeration. Leave the vanilla time broadcaster alone.
    void expose(){
        for(ServerPlayer p:r.actors)if(!p.isRemoved()&&!players.contains(p))players.add(p);
    }
    void conceal(){players.removeAll(r.actors);}
    void close(){
        for(ServerPlayer p:r.actors){directory.remove(p.getUUID());players.remove(p);}
    }
    void check(boolean ok,String label){r.check(ok,label);}
    void press(ServerPlayer p,int... args){r.click(p,args);}
    void move(ServerPlayer p,double x,double y,double z){r.move(p,x,y,z);}
    Lynx boss(){
        Lynx active=null;
        for(var e:w.getAllEntities())if(e instanceof Lynx l&&l.isAlive()&&!l.isRemoved()){
            if(active!=null)throw new AssertionError("duplicate boss");
            active=l;
        }
        return active;
    }
    boolean admitted(ServerPlayer p){return p.getTags().contains("trace_admit");}
    boolean wind(ServerPlayer p){
        var a=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        return a.hasModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("bluetrace","crosswind"));
    }
    Duet bench;
    int skipped;
    boolean spar(ServerPlayer p,Lynx l,int round,int sign){
        Vec3 delta=l.position().subtract(p.position());
        if(l.getY()-p.getY()>3.3)return false;
        // Move at walking speed through collision-free positions. The fake body
        // does not simulate shield, health or item cooldown. Submit one fixed
        // melee damage request per 13 ticks only at actual reach/line of sight.
        double gap=delta.horizontalDistance();
        if(gap>2.32){
            Vec3 step=delta.multiply(1,0,1).normalize().scale(.212);
            for(double angle:new double[]{0,sign*.67,-sign*.67,sign*1.41,-sign*1.41}){
                Vec3 dest=p.position().add(step.yRot((float)angle));
                if(Math.abs(dest.x-4105.5)>19||Math.abs(dest.z+83.5)>20.6)continue;
                if(!w.noCollision(p,p.getBoundingBox().move(dest.subtract(p.position()))))continue;
                move(p,dest.x,72,dest.z);break;
            }
        }
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,l.getBoundingBox().getCenter());
        if(round%13!=(sign==1?1:7)||!p.canInteractWithEntity(l,0)||!p.hasLineOfSight(l)||l.clip().equals("brace"))return false;
        return l.hurt(w.damageSources().playerAttack(p),6f);
    }
    // Replay the last nine-block drop found by Cliff. Place the fake actor
    // on the lintel once. Resolve every subsequent displacement through the
    // server collision engine. This exercises the admission guard, not damage.
    double speedY;
    boolean below;
    void drop()throws Exception{
        int t=r.tick-10;
        if(t==0){
            r.load(3964,-192,1);
            move(a,3964.5,153,-191.5);
            check(!r.flags().containsKey("signal"),"unlit tower");
            return;
        }
        if(a.distanceToSqr(3856.5,124,-64.5)<2){
            check(below,"reached the upper gallery from the lintel");
            check(!admitted(a)&&!r.flags().containsKey("signal")&&!r.flags().containsKey("handle"),
                "unauthorized return after actual fall, no progress");
            close();r.done();return;
        }
        if(a.getY()<144.03&&!below){
            below=true;r.say("DROP landed "+a.position());
        }
        if(t>72)throw new AssertionError("drop test stopped at "+a.position());
        double dx=below?-.18:a.getX()<3965.56?.18:0;
        speedY=a.onGround()?-.0784:(speedY-.08)*.98;
        a.move(MoverType.PLAYER,new Vec3(dx,speedY,0));
        if(t%6==0)r.say("DROP "+a.position());
    }
    AwardsTest accounts;
    void play()throws Exception{
        int t=r.tick-10-skipped;
        var f=r.flags();
        if(t>=310&&r.mode.equals("awards")){
            if(accounts==null)accounts=new AwardsTest(this);
            accounts.step(t-310);return;
        }
        if(t>=366&&Set.of("duet","defend","trade").contains(r.mode)){
            if(t==366)bench=new Duet(this);
            bench.play(t-366);
            return;
        }
        if(r.mode.equals("conflict")){
            if(t==3){
                check(!f.containsKey("dl_works_exit_1"),"conflict did not stamp an install marker");
                check(w.getBlockEntity(new BlockPos(4052,73,-125)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"kept unexpected block entity");
                check(w.getBlockState(new BlockPos(4049,68,-87)).is(Blocks.SPRUCE_LOG)
                        &&w.getBlockState(new BlockPos(4045,67,-84)).isAir(),"no partial E3 writes");
            }
            if(t==268)move(a,4059.5,72,-83.5);
            if(t==271){
                check(a.distanceToSqr(4012.5,72,-139.5)<2&&!admitted(a)&&boss()==null,
                    "emergency D1 return without entry after conflict");
                close();r.done();return;
            }
        }
        if(t==3){
            if(f.containsKey("dl_works_3"))r.roof(true);
            move(a,4105.5,72,-84.5);move(b,4136.5,83,-189.5);
            check(!f.containsKey("weight"),"no gate by position");
        }
        if(t==6){
            check(!admitted(a)&&a.getX()<4077&&boss()==null,"E2 bypass via teleport excluded");
            press(a,3997,144,-195,3997,145,-198);
            press(b,4136,83,-187,4136,83,-190);
            check(!f.containsKey("handle")&&!f.containsKey("weight"),"out-of-order controls ignored");
        }
        if(t==7&&f.containsKey("dl_works_exit_1"))move(b,4059.5,72,-83.5);
        if(t==9&&f.containsKey("dl_works_exit_1"))
            check(b.distanceToSqr(3856.5,124,-64.5)<2,"E3 cannot bypass D7");
        if(t==8&&f.containsKey("dl_works_3")){
            check(a.distanceToSqr(3856.5,124,-64.5)<2,"B5 landing refused before A5");
            move(a,3948.5,144,-192.5);
        }
        if(t==10){
            if(f.containsKey("dl_works_3"))
                check(a.distanceToSqr(3856.5,124,-64.5)<2,"B2 landing refused before A5");
            press(a,3830,152,-168,3830,152,-171);
            check(f.containsKey("signal"),"signal by player one");
            var floor=new BlockPos(3830,151,-168);var old=w.getBlockState(floor);
            check(!a.gameMode.destroyBlock(floor)&&w.getBlockState(floor)==old,"protected floor");
            a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.COBBLESTONE));
            press(a,3830,152,-168,3830,151,-168);
            check(w.getBlockState(floor.above()).getBlock()!=Blocks.COBBLESTONE,"protected placement");
            a.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
        if(t==20){
            press(b,3997,144,-195,3997,145,-198);
            check(f.containsKey("handle"),"shared handle by player two");
        }
        if(t==23&&f.containsKey("dl_works_3")){
            check(b.distanceToSqr(3997.5,144,-194.5)<6,"B5 stays accessible after signal");
        }
        if(t==31){
            press(a,3934,77,-164,3934,78,-167);
            check(!f.containsKey("sluice"),"closed until pressure matches");
        }
        if(t==48&&f.containsKey("dl_works_3"))r.roof(false);
        if(t==42)press(a,3927,77,-167,3927,78,-169);
        if(t==64)press(b,3929,77,-167,3929,78,-169);
        if(t==86)press(a,3931,77,-167,3931,78,-169);
        if(t==103){
            check(f.getOrDefault("pressure_v1",0)==8,"cooperative pressure and hand crank");
            press(b,3934,77,-164,3934,78,-167);
            check(f.containsKey("sluice"),"sluice unlocked");
        }
        boolean custom=!r.mode.equals("guard")&&f.containsKey("dl_works_3");
        if(custom){
            if(t==110){
                if(w.getGameTime()%120>16){skipped++;return;}
                move(a,4048.5,102,-243.5);move(b,4047.5,102,-243.5);b.setShiftKeyDown(true);
            }
            if(t==116){
                check(wind(a)&&!wind(b),"wind respects crouching");
                move(a,4017.5,74,-164.5);b.setShiftKeyDown(false);
            }
            if(t==120){
                check(!wind(a),"leave D5 clears speed modifier");
                press(a,4017,74,-163,4019,75,-162);
                check(!f.containsKey("dl_echo"),"out-of-order echo resets");
            }
            if(t==130)press(a,4017,74,-165,4019,75,-166);
            if(t==132){
                press(b,4017,74,-163,4019,75,-162);
                check(f.getOrDefault("dl_echo",-1)==1,"no double relay in debounce window");
            }
            if(t==144||t==158)press(b,4017,74,-163,4019,75,-162);
            if(t==150&&r.mode.equals("rearm")){
                check(f.getOrDefault("dl_echo",0)==2,"two relay lamps before save");
                close();r.done();return;
            }
            if(t==173){
                press(a,4017,74,-165,4019,75,-166);
                check(f.containsKey("dl_calm")&&!f.containsKey("dl_echo"),"relay accepted from two players");
            }
        }
        if(t==186)press(b,4132,83,-190,4132,84,-193);
        if(t==188)press(a,4132,83,-190,4132,84,-193);
        if(t==203)press(a,4132,83,-190,4132,84,-193);
        if(t==219)press(b,4140,83,-190,4140,84,-193);
        if(t==236){
            press(b,4136,83,-187,4136,83,-190);
            check(f.containsKey("weight"),"counterweight cooperation with switch debounce");
        }
        if(t==248)press(a,4088,72,-137,4085,72,-137);
        if(t==286){
            check(f.containsKey("arena"),"route flags open arena");
            move(a,4105.5,90,-84.5);move(b,4077.5,72,-83.5);
        }
        if(t==288)move(a,4105.5,72,-84.5);
        if(t==292){
            check(!admitted(a)&&!admitted(b)&&boss()==null,"drop and E3 do not grant E1");
            move(a,4105.5,72,-118);a.setOnGround(false);
        }
        if(t>292&&t<=306){
            move(a,4105.5,72,-118+t-292);a.setOnGround(false);
        }
        if(t==309)check(!admitted(a)&&boss()==null,"ungrounded entry rejected");
        if(t>=315&&t<=329){
            move(a,4105.25,72,-118+t-315);
            move(b,4105.95,72,-118+t-315);
        }
        if(t==333){
            check(admitted(a)&&admitted(b)&&boss()!=null,"two E1 entries and one boss");
            intruder=add(13);
            move(intruder,4105.5,72,-84.5);
            check(!boss().hurt(w.damageSources().playerAttack(intruder),7),"late intruder cannot damage");
        }
        if(t==337){
            check(!admitted(intruder)&&intruder.getX()<4077&&boss()!=null,"late intruder excluded, fight preserved");
            remove(intruder);
            move(a,4076.5,72,-83.5);
        }
        if(t==345){
            check(!admitted(a)&&admitted(b)&&boss()!=null,"one participant left, fight preserved");
            move(b,4076.5,72,-83.5);
        }
        if(t==365){
            check(!admitted(b)&&boss()==null,"absent party reset");
            check(f.containsKey("weight")&&f.containsKey("return"),"D8 checkpoint retained");
        }
        if(t>=370&&t<=384){
            move(a,4105.25,72,-118+t-370);
            move(b,4105.95,72,-118+t-370);
        }
        if(t==388){
            check(admitted(a)&&admitted(b)&&boss()!=null&&boss().getHealth()==210,"legitimate re-entry at full boss health");
            if(r.mode.equals("party")||r.mode.equals("guard")){close();r.done();}
        }
        if(r.mode.equals("group")&&t>388){
            Lynx l=boss();
            if(won>0){
                if(t-won>58){
                    check(l==null,"no second boss after victory");
                    check(hitA>2&&hitB>2,"both players contributed "+hitA+"/"+hitB);
                    check(a.getTags().contains("trace_lynx_won")&&b.getTags().contains("trace_lynx_won"),"W11 counted both contributors");
                    close();r.done();
                }
                return;
            }
            if(l==null)throw new AssertionError("boss gone during group run");
            if(t%80==0)r.say("E2 "+l.clip()+" at="+l.position()+" age="+l.clipTicks()+" life="+l.tickCount+" hp="+l.getHealth()+" hits="+hitA+"/"+hitB);
            if(spar(a,l,t,1))hitA++;
            if(spar(b,l,t,-1))hitB++;
            if(l.clip().equals("defeat")){won=t;r.say("E2 defeated ticks="+(won-385));}
        }
    }
}
