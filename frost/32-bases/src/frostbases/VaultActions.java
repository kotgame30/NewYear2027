package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.ShelterService.*;
import static frostbases.api.ShelterEvents.Stage.*;

/** Expiring sessions are deliberately not restored. Confirmed loot and the shared budget always are. */
final class VaultActions {
    private final ShelterService s;
    private final Set<Node> moving = new HashSet<>();
    private final Map<UUID, Attempt> attempts = new HashMap<>();
    VaultActions(ShelterService s) { this.s = s; }

    static boolean depositable(ItemStack stack) {return VaultStock.refusal(stack)==null;}

    void open(ServerPlayer p, Node n, Base b) {
        Attempt a = attempts.get(n.id());
        if (a != null) {
            if (a.player != p) hint(p, "Замок занят. Прервите вскрытие, чтобы вернуть доступ.");
            else if (a.open && valid(a)) loot(a, a.version);
            else hint(p, "Не отходи от сейфа, держи инструмент");
            return;
        }
        boolean deposit = RaidPolicy.allows(s, p, n, b, DEPOSIT);
        boolean withdraw = RaidPolicy.allows(s, p, n, b, WITHDRAW);
        if (deposit || withdraw) {
            // The custom panel has no vanilla slots. Resync *all* personal items on entry,
            // including slots cleared by a kit change while another menu was on screen.
            if (deposit && !(p.containerMenu instanceof Panel panel && panel.view().style() == Panel.Style.GRID))
                p.inventoryMenu.sendAllDataToRemote();
            inventory(p, n, b, deposit, withdraw);
            return;
        }
        if(RaidSeal.route()&&!b.vault().metered(s.store.now)){
            hint(p,"Идёт прежнее окно рейда. Дождись его окончания.");return;
        }
        if (!RaidPolicy.allows(s, p, n, b, BREACH)) {
            signal(n, EquipmentSeries.Signal.ACCESS_DENIED);
            hint(p, "Замок сейчас недоступен"); return;
        }
        offer(p, n, b);
    }

    private void inventory(ServerPlayer p, Node n, Base b, boolean deposit, boolean withdraw) {
        var slots = b.vault().slots();
        String note = b.detached() ? "Ядро снято. Заберите вещи или установите рядом новое ядро." :
            deposit && withdraw ? "ЛКМ — вся стопка      ПКМ — одна вещь" :
            withdraw ? "Доступ на выдачу. ЛКМ — стопка, ПКМ — одна вещь." :
            "Пропуск на вклад. Содержимое закрыто.";
        boolean appraise = deposit && withdraw && b.owner().equals(p.getUUID()) && !p.isCreative() && RaidSeal.enabled();
        if (withdraw && b.owner().equals(p.getUUID())) {
            int coins = slots.stream().filter(VaultStock::standardCoin).mapToInt(ItemStack::getCount).sum();
            note = "Монеты · " + coins + (appraise ? "   Оценка · что могут унести" : "") + "\n" + note;
        }
        var page = new Panel.Page(p, n, () -> !busy(b) && s.live(p, n, b) && b.matches(n) &&
            (!deposit || RaidPolicy.allows(s, p, n, b, DEPOSIT)) && (!withdraw || RaidPolicy.allows(s, p, n, b, WITHDRAW)),
            b.detached() ? "Личный резерв" : "Защищённый сейф",
            deposit ? "Ваш инвентарь" : "Только выдача", note);
        page.style = Panel.Style.GRID;
        if (withdraw) {
            page.cells = slots.size();
            for (int i = 0; i < slots.size(); i++) {
                final int slot = i;
                var stack = slots.get(i);
                page.add(Panel.Mark.BOX, "Забрать", VaultStock.icon(stack),
                    stack.isEmpty() ? null : () -> take(p, n, b, slot, null, false),
                    stack.isEmpty() ? null : () -> take(p, n, b, slot, null, true));
            }
        }
        if (deposit) {
            // The shortcut and the pack use exactly the same server-side validation.
            addDeposit(page, p, n, b, p.getInventory().selected, true, withdraw);
            if (!withdraw && RaidPolicy.allows(s, p, n, b, BREACH) && tool(p.getMainHandItem()))
                page.option(Panel.Mark.PICK, "Вскрыть силой", () -> offer(p, n, b));
            if (appraise) page.option(Panel.Mark.EYE, "Оценка", () -> {
                // Panel revalidates the live assembly, exact revision, rights and cursor.
                // Close the inventory before sending the separate read-only report.
                if (!RaidPolicy.allows(s,p,n,b,WITHDRAW) || !RaidSeal.enabled() || p.isCreative()) return;
                var v=b.vault();
                p.closeContainer();
                RaidSeal.inspect(p,v.slots(),v.quote(s.store.now),v.budget(s.store.now),v.metered(s.store.now));
            });
            page.pack = page.lines.size();
            for (int i = 0; i < 36; i++) addDeposit(page, p, n, b, (i + 9) % 36, false, withdraw);
        }
        page.open();
    }

    private void addDeposit(Panel.Page page, ServerPlayer p, Node n, Base b, int source, boolean shortcut, boolean visible) {
        var stack = p.getInventory().getItem(source).copy();
        String refusal=VaultStock.refusal(stack);
        boolean allowed=refusal==null;
        // Blind deposits never provide a capacity probe for the contents. Only a real attempt can fail.
        int room = !visible || !allowed ? stack.getCount() : capacity(b.vault(), stack);
        String hint = stack.isEmpty() ? "Пусто" : !allowed ? refusal :
            room == 0 ? "Нет места в сейфе" : room < stack.getCount() ? "ПКМ — вложить одну вещь" : "Вложить";
        // Personal icons already exist on the client. Never echo arbitrary stack components into this packet.
        page.add(Panel.Mark.ADD, shortcut ? "Вложить из руки" : hint, ItemStack.EMPTY,
            allowed && room >= stack.getCount() ? () -> deposit(p, n, b, source, stack, shortcut, false) : null,
            allowed && room > 0 ? () -> deposit(p, n, b, source, stack, shortcut, true) : null);
    }
    private int capacity(Base.Vault vault, ItemStack stack) {
        int room = 0;
        for (var slot : vault.slots()) {
            if (slot.isEmpty()) room += stack.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(stack, slot)) room += slot.getMaxStackSize() - slot.getCount();
        }
        return room;
    }
    private void deposit(ServerPlayer p, Node n, Base b, int source, ItemStack expected, boolean shortcut, boolean single) {
        if (!RaidPolicy.allows(s, p, n, b, DEPOSIT) || shortcut && source != p.getInventory().selected ||
                !ItemStack.matches(p.getInventory().getItem(source), expected) || !depositable(expected)) {
            hint(p, "Предмет изменился. Откройте сейф снова."); return;
        }
        if(!RaidSeal.ownerCanStore(expected,b.owner())){ hint(p,"Образец можно хранить только в сейфе владельца.");return; }
        int amount = single ? 1 : expected.getCount();
        Base.Vault v = b.vault();
        if (capacity(v, expected) < amount) {
            hint(p, "Недостаточно места. Предмет остался у вас."); return;
        }
        // Merge only into matching stacks, then consume empty cells. Publish the entire operation once.
        int left = amount;
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < v.slots().size() && left > 0; i++) {
                ItemStack target = v.slots().get(i);
                if (target.isEmpty() != empty || !empty && !ItemStack.isSameItemSameComponents(expected, target)) continue;
                int moved = Math.min(left, expected.getMaxStackSize() - target.getCount());
                if (moved <= 0) continue;
                v = v.updated(i, expected.copyWithCount(target.getCount() + moved), false, s.store.now);
                left -= moved;
            }
        }
        if (left != 0) throw new IllegalStateException("Vault capacity changed during deposit");
        Base next = b.withVault(v);
        UUID op = s.store.transfer(p, source, expected, expected.copyWithCount(expected.getCount() - amount), next);
        committed(p, n, next, DEPOSITED, op);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        if (RaidPolicy.allows(s, p, n, next, WITHDRAW)) open(p, n, next);
        else hint(p, "Вклад сохранён");
    }

    private void take(ServerPlayer p, Node n, Base b, int index, Attempt a, boolean single) {
        boolean raid = a != null;
        if(raid&&RaidSeal.route())return;
        if (!RaidPolicy.allows(s, p, n, b, raid ? BREACH : WITHDRAW) ||
            raid && (!a.open || !valid(a) || !a.offers.contains(index))) return;
        ItemStack source = b.vault().slots().get(index);
        if (source.isEmpty() || raid && !depositable(source)) return;
        ItemStack take = source.copyWithCount(raid || single ? 1 : source.getCount());
        int dest = destination(p, take);
        if (dest == -1) {
            hint(p, "Нужно место для всей выдачи. Ничего не списано.");
            return;
        }
        var previous = p.getInventory().getItem(dest).copy();
        ItemStack result = take.copyWithCount(take.getCount() + previous.getCount());
        ItemStack left = source.getCount() == take.getCount() ? ItemStack.EMPTY :
            source.copyWithCount(source.getCount() - take.getCount());
        Base next = b.withVault(b.vault().updated(index, left, raid, s.store.now));
        UUID op = s.store.transfer(p, dest, previous, result, next);
        committed(p, n, next, raid ? RAID_TAKEN : WITHDRAWN, op);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        if (raid) {
            a.version = next;
            a.expires = Math.min(a.expires, next.vault().until());
            if (!valid(a) || a.offers.stream().allMatch(i -> next.vault().slots().get(i).isEmpty())) {
                attempts.remove(n.id());
                hint(p, "Добыча получена. Замок закрылся.");
            } else loot(a, next);
        } else if (next.released()) hint(p, "Все вещи у вас. Пустой сейф можно снять.");
        else open(p, n, next);
    }

    private static int destination(ServerPlayer p, ItemStack take) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack slot = inv.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, take)
                && slot.getCount() + take.getCount() <= slot.getMaxStackSize()) return i;
        }
        return inv.getFreeSlot();
    }

    private static int seconds(ItemStack held){
        int work=Rules.BREACH.get();
        return held.is(FrostBases.DRILL.get())?(work*Rules.BORING.get()+99)/100:work;
    }
    private static int energy(ItemStack held){return seconds(held)*20*Rules.DRILL_RATE.get();}
    private boolean tool(ItemStack stack) {
        if(stack.is(FrostBases.DRILL.get()))return new Part.Charge(stack).getEnergyStored()>=energy(stack);
        return Part.LOCK_PROBE.is(stack) && stack.isDamageableItem() &&
            stack.getMaxDamage() - stack.getDamageValue() > Rules.WEAR.get();
    }
    private boolean readyToBreach(ServerPlayer p, Base b) {
        if (!RaidSeal.connected()) return true;
        var vault = b.vault();
        long now = s.store.now;
        if (!RaidSeal.route() || !vault.metered(now)) {
            hint(p, "Вскрытие недоступно до подключения приёмки или конца прежнего рейда.");
            return false;
        }
        String problem = RaidSeal.refusal(p);
        if (!problem.isEmpty()) {
            hint(p, problem);
            return false;
        }
        // Only a committed sample is public to raiders. Never reveal what is
        // inside a fresh vault or let a preview choose the cells for a new raid.
        if (now >= vault.until()) return true;
        var quote = vault.quote(now);
        int left = vault.budget(now);
        for (int i = 0; i < vault.slots().size(); i++) {
            var stack = vault.slots().get(i);
            if (!depositable(stack) || !RaidSeal.ownerCanStore(stack, b.owner())) continue;
            int price = quote.cost(i, 1);
            if (price > 0 && price <= left) return true;
        }
        long minutes = 1 + (vault.until() - now - 1) / 1200;
        hint(p, "В этом рейде больше нечего забрать. Новый выбор через " + minutes + " мин.");
        return false;
    }
    private void offer(ServerPlayer p, Node n, Base b) {
        if (!readyToBreach(p, b)) return;
        var held = p.getMainHandItem().copy();
        boolean power=held.is(FrostBases.DRILL.get());
        var page = new Panel.Page(p, n, () -> RaidPolicy.allows(s, p, n, b, BREACH),
            "Механический замок", power||Part.LOCK_PROBE.is(held)?(power?"Силовой бур":"Тихий резонатор")+" · "+seconds(held)+" с":"Требуется инструмент",
            power?"Бур слышен датчикам. Урон и отход прервут работу.":Part.LOCK_PROBE.is(held)?"Резонатор не выдаёт шум бура. Не отходи и не меняй инструмент.":"Кирка не подходит. Возьми ручной резонатор или заряженный бур.");
        page.style = Panel.Style.BREACH;
        page.option(Panel.Mark.BOX, b.vault().metered(s.store.now)?"Доля на всех · отнести в гараж":
            "До " + b.vault().budget(s.store.now) + " шт. на всех", null);
        page.option(power?Panel.Mark.PICK:Panel.Mark.KEY, power?"Расход бура · "+energy(held)+" FE":"Износ резонатора · " + Rules.WEAR.get() + " ед.", null);
        page.option(Panel.Mark.LOCK, "Начать вскрытие", tool(held) ? () -> begin(p, n, b, held) : null);
        if(!tool(held))page.option(power && energy(held)<=Rules.DRILL_CAP.get()?"Заряди бур или возьми резонатор":
            power?"Буру не хватит заряда":Part.LOCK_PROBE.is(held)?"Резонатор изношен":"Нужен резонатор или бур",null);
        page.open();
    }
    private void begin(ServerPlayer p, Node n, Base b, ItemStack held) {
        if (!RaidPolicy.allows(s, p, n, b, BREACH) || attempts.containsKey(n.id()) ||
            !tool(held) || !ItemStack.matches(held, p.getMainHandItem())) return;
        if (!readyToBreach(p, b)) return;
        interrupt(p.getUUID(), false);
        RaidSeal.breach(p);
        if(!held.is(FrostBases.DRILL.get()))p.getMainHandItem().hurtAndBreak(Rules.WEAR.get(),p,EquipmentSlot.MAINHAND);
        var a = new Attempt(p, n, b, s.store.now);
        attempts.put(n.id(), a);
        ToolPulse.lock(p,n,a.rate>0,0);
        signal(n, held.is(FrostBases.DRILL.get())?EquipmentSeries.Signal.ALARM:EquipmentSeries.Signal.CONTACT);
        post(p, n, b, BREACH_STARTED);
        hint(p, held.is(FrostBases.DRILL.get())?"Бур работает. Оставайся у сейфа.":"Резонатор работает. Оставайся у сейфа.");
    }

    private static final class Attempt {
        final ServerPlayer player;
        final Node node;
        final Vec3 start;
        ItemStack pick;
        final int rate;
        final ToolPulse.Contact bit=new ToolPulse.Contact();
        long paidThrough;
        final int hand;
        final long begun,finish;
        int notch;
        final List<Integer> offers = new ArrayList<>();
        Base version;
        long expires,finishBy;
        boolean open;
        RaidSeal tariff;
        Attempt(ServerPlayer p, Node n, Base b, long now) {
            player = p; node = n; version = b; start = p.position();
            pick = p.getMainHandItem().copy();
            hand = p.getInventory().selected;
            begun=now;finish=now+seconds(pick)*20L;
            paidThrough=now;rate=pick.is(FrostBases.DRILL.get())?Rules.DRILL_RATE.get():0;
        }
    }

    private boolean valid(Attempt a) {
        if (attempts.get(a.node.id()) != a) return false;
        // A power switch, unrelated pass or controller damage must not reset the timer.
        // Keep the offer only while the *same immutable* stock and budget are bound.
        Base live = s.store.at(a.node.getBlockPos());
        if (live == null || live.vault() != a.version.vault() || !live.id().equals(a.version.id())
                || !live.owner().equals(a.version.owner())) return false;
        a.version = live;
        return a.hand == a.player.getInventory().selected &&
            ItemStack.matches(a.pick, a.player.getMainHandItem()) &&
            a.start.distanceToSqr(a.player.position()) <= Rules.MOVEMENT.get() * Rules.MOVEMENT.get() && (!a.open || s.store.now < a.expires) &&
            (RaidPolicy.allows(s, a.player, a.node, a.version, BREACH)||finishing(a));
    }

    // Grant no area permit. Only this in-memory attempt keeps its final seconds.
    // The usual stock identity, tool, movement and expiry checks above still apply.
    private boolean finishing(Attempt a) {
        Base b=a.version;
        UUID actor=a.player.getUUID();
        return a.finishBy>s.store.now && s.signedOut(b.owner()) &&
            !b.detached() && !a.node.core() && b.matches(a.node) &&
            !a.player.isCreative() && !actor.equals(b.owner()) && s.near(a.player,a.node) &&
            !b.permit(actor,a.node.id(),Base.Access.WITHDRAW,s.store.now) && b.vault().budget(s.store.now)>0;
    }
    void logout(UUID who) {
        for(Attempt a:List.copyOf(attempts.values())){
            if(who.equals(a.player.getUUID())){cancel(a);continue;}
            if(!who.equals(a.version.owner()))continue;
            int seconds=Rules.FINISH.get();
            if(seconds==0||a.player.isCreative()||!s.near(a.player,a.node)){cancel(a);continue;}
            // A disconnect event can be posted after the socket has closed. Only begin()
            // creates an attempt and requires a live owner. A preview is not an attempt.
            long deadline=s.store.now+seconds*20L;
            if(a.finishBy==0)a.finishBy=deadline;
            else a.finishBy=Math.min(a.finishBy,deadline);
            if(a.finishBy<=s.store.now)cancel(a);
        }
    }
    boolean resume(ServerPlayer p,Node node){
        if(node==null)return false;
        Attempt a=attempts.get(node.id());
        if(a==null||a.player!=p||a.node!=node||!a.open||!valid(a)||!finishing(a))return false;
        loot(a,a.version);
        return true;
    }
    private boolean advance(Attempt a){
        long through=Math.min(a.finish,s.store.now);
        if(through<=a.paidThrough)return true;
        var held=a.player.getMainHandItem();
        if(a.rate>0){
            // Charge exactly the completed work. Disconnecting or taking a
            // hit stops consumption, without refunding the work already done.
            if(!FieldTools.spend(held,(int)(through-a.paidThrough)*a.rate))return false;
            a.pick=held.copy();
            a.player.getInventory().setChanged();
        }
        a.paidThrough=through;
        int notch=(int)((through-a.begun)*LockTravel.STEPS/Math.max(1L,a.finish-a.begun));
        if (notch!=a.notch) {
            a.notch=notch;
            LockTravel.send(s,a.node,notch);
            ToolPulse.lock(a.player,a.node,a.rate>0,notch);
        }
        long left=a.finish-through;
        if(left%(a.rate>0?12:24)==0){
            a.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
            if(a.rate>0){
                var pos=a.node.getBlockPos();
                PowerGrid.boring(s.world(),pos,a.player);
                if(left>0)a.bit.stroke(s.world(),pos,a.node.series(),.55f);
                var pt=Vec3.atCenterOf(pos);
                var face=a.version.vault().facing();
                if(face!=null)pt=pt.add(Vec3.atLowerCornerOf(face.getNormal()).scale(.54))
                    .add(Vec3.atLowerCornerOf(face.getCounterClockWise().getNormal()).scale(.5)).add(0,.39,0);
                s.world().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    pt.x,pt.y,pt.z,6,.12,.08,.12,.037);
            }else signal(a.node,EquipmentSeries.Signal.CONTACT);
        }
        return true;
    }
    private void offerStock(Attempt a,Base.Vault v){
        // No "first three stacks" decoy wall. All raiders see the same
        // sampled cells for a stock and time window. Reopening won't reroll.
        int max=Rules.OFFERS.get();
        a.tariff=v.quote(s.store.now);
        for(int i=0;i<v.slots().size();i++)if(depositable(v.slots().get(i)) && RaidSeal.ownerCanStore(v.slots().get(i),a.version.owner()) &&
                (a.tariff==null || a.tariff.cost(i,1)>0))a.offers.add(i);
        if(a.offers.size()>max){
            long span=Rules.WINDOW.get()*1200L;
            long period=(v.until()>s.store.now?Math.max(0,v.until()-span):s.store.now)/span;
            Collections.shuffle(a.offers,new Random(v.id().getMostSignificantBits()^v.id().getLeastSignificantBits()^period));
            a.offers.subList(max,a.offers.size()).clear();
        }
        // Persist just the sampled rows with the first sealed withdrawal. A depleted
        // or replaced slot cannot bring another stack into view on the next breach.
        // Leave the cap and already running windows intact. An aborted preview writes nothing.
        if(a.tariff!=null && s.store.now>=v.until()){
            for(int i=0;i<v.slots().size();i++)if(!a.offers.contains(i))a.tariff=a.tariff.exclude(i);
        }
        Collections.sort(a.offers);
    }
    void tick() {
        for (Attempt a : List.copyOf(attempts.values())) {
            if (!valid(a)) { cancel(a); continue; }
            if (a.open) continue;
            Combat.breach(a.player,a.version);
            if(!advance(a)){cancel(a);continue;}
            long left = a.finish - s.store.now;
            if (left > 0) {
                if (left%20==0)hint(a.player,"Вскрытие  ·  "+left/20+" с"+(a.rate==0?"":"  ·  "+new Part.Charge(a.pick).getEnergyStored()+" FE"));
                continue;
            }
            a.bit.lift();
            a.open = true;
            a.expires = s.store.now + Rules.CHOICE.get() * 20L;
            Base.Vault v = a.version.vault();
            if (v.until() > s.store.now) a.expires = Math.min(a.expires, v.until());
            offerStock(a,v);
            signal(a.node, EquipmentSeries.Signal.BREACHED);
            post(a.player, a.node, a.version, BREACHED);
            int available=v.budget(s.store.now);
            if (a.offers.isEmpty() || a.tariff!=null && a.offers.stream().noneMatch(i->a.tariff.cost(i,1)<=available)) {
                attempts.remove(a.node.id());
                hint(a.player, a.offers.isEmpty()?"Доступной добычи нет":"На эти вещи оставшейся доли не хватит.");
            } else loot(a, a.version);
        }
    }
    private void paid(Attempt a, Base.Vault expected, int i, int qty) {
        ServerPlayer p=a.player;
        if(!a.open || !valid(a) || a.version.vault()!=expected || !a.offers.contains(i) || a.tariff==null ||
            p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty()) {
            RaidSeal.finish(p,"Окно вскрытия закрыто");
            return;
        }
        // valid() re-reads RaidPolicy and the immutable vault, even after an unrelated core update.
        var b=a.version;
        var source=expected.slots().get(i);
        int price=a.tariff.cost(i,qty);
        if(!depositable(source) || qty<1 || qty>source.getCount() || price<=0 || price>expected.budget(s.store.now)) {
            priced(a,b,"Проверь количество и общий лимит.");
            return;
        }
        var take=source.copyWithCount(qty);
        String problem=RaidSeal.refusal(p);
        if(!problem.isEmpty()){priced(a,b,problem);return;}
        var left=qty==source.getCount()?ItemStack.EMPTY:source.copyWithCount(source.getCount()-qty);
        Base next=b.withVault(expected.spend(i,left,a.tariff,price,s.store.now));
        int before=expected.budget(s.store.now);
        UUID op=s.store.dispatch(p,next,key->a.tariff.seal(p,b.owner(),expected.id(),key,i,take,before));
        if(op==null){priced(a,b,"Не удалось опечатать груз. Вещи остались в сейфе.");return;}
        a.version=next;
        a.expires=Math.min(a.expires,next.vault().until());
        committed(p,a.node,next,RAID_TAKEN,op);
        signal(a.node,EquipmentSeries.Signal.ACCESS_GRANTED);
        RaidSeal.dispatched(p,op);
        String receipt="Под печатью · "+qty+" шт. Отнеси мешок в гараж.";
        int limit=next.vault().budget(s.store.now);
        if(!valid(a) || !RaidSeal.refusal(p).isEmpty() ||
                a.offers.stream().noneMatch(k -> !next.vault().slots().get(k).isEmpty()
                && a.tariff.cost(k,1)>0 && a.tariff.cost(k,1)<=limit)) {
            attempts.remove(a.node.id(),a);
            RaidSeal.finish(p,receipt+" Замок закрыт.");
        } else priced(a,a.version,receipt+" Можно продолжить.");
    }
    private void priced(Attempt a,Base b,String note) {
        var stock=b.vault();
        a.tariff.show(a.player,stock.slots(),a.offers,stock.budget(s.store.now),
            (int)((finishing(a)?Math.min(a.finishBy,a.expires):a.expires)-s.store.now),note,(i,q)->paid(a,stock,i,q));
    }
    private void loot(Attempt a, Base b) {
        if(a.tariff!=null){priced(a,b,"");return;}
        if(RaidSeal.route()){cancel(a);return;}
        var page = new Panel.Page(a.player, a.node, () -> valid(a) && a.version.vault() == b.vault(),
            "Замок вскрыт", "Осталось на всех  ·  " + b.vault().budget(s.store.now) + " шт.",
            "Выберите предмет. Одно нажатие — 1 шт.");
        page.style = Panel.Style.RAID;
        for (int i : a.offers) {
            var stack = b.vault().slots().get(i);
            if (!stack.isEmpty()) page.add(Panel.Mark.BOX, "Взять одну штуку", VaultStock.icon(stack).copyWithCount(1), () -> take(a.player, a.node, a.version, i, a, true), null);
        }
        page.cells = page.lines.size();
        page.ticks = (int) (a.expires - s.store.now);
        page.open();
    }
    // Reconcile only active views. Closing and reopening a page in one tick never slams the door.
    void animate() {
        if (moving.isEmpty() && attempts.isEmpty() && s.world().getServer().getPlayerList().getPlayers().stream()
                .noneMatch(p -> p.containerMenu instanceof Panel)) return;
        Map<Node, Node.Display> next = new HashMap<>();
        for (var p : s.world().getServer().getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof Panel m && m.view().style() == Panel.Style.GRID && m.view().cells() > 0)
                next.put(m.device(), Node.Display.OPEN);
        }
        for (Attempt a : attempts.values()) {
            next.put(a.node, a.open ? Node.Display.BREACHED : Node.Display.ALARM);
            BlockPos at = a.version.origin();
            if (s.world().hasChunkAt(at) && s.world().getBlockEntity(at) instanceof Node core && a.version.matches(core)
                && !a.version.disabled() && !a.version.switchedOff()) next.put(core, Node.Display.ALARM);
        }
        for (Node n : moving) if (!next.containsKey(n) && !n.isRemoved()) {
            if (n.open()) signal(n, EquipmentSeries.Signal.SAFE_CLOSE);
            n.indicate(s.rest(n));
        }
        next.forEach((n, state) -> {
            if (state == Node.Display.OPEN && !n.open()) signal(n, EquipmentSeries.Signal.SAFE_UNLOCK);
            n.indicate(state);
        });
        moving.clear(); moving.addAll(next.keySet());
    }
    boolean busy(Base b) { return b.vault() != null && attempts.containsKey(b.vault().id()); }
    void detach(UUID shelter) {
        for (Attempt a : List.copyOf(attempts.values())) if (a.version.id().equals(shelter)) cancel(a);
    }
    void clear() {
        for (Attempt a:attempts.values()) {
            a.bit.lift();
            if (a.notch>0 && !a.open) LockTravel.send(s,a.node,0);
        }
        attempts.clear();
    }
    void interrupt(UUID who, boolean ownerToo) {
        for (Attempt a : List.copyOf(attempts.values()))
            if (a.player.getUUID().equals(who) || ownerToo && a.version.owner().equals(who)) cancel(a);
    }
    private void cancel(Attempt a) {
        if (attempts.remove(a.node.id(), a)) {
            a.bit.lift();
            if(a.open && a.tariff!=null)RaidSeal.finish(a.player,"Замок закрылся");
            if(!a.open)ToolPulse.lock(a.player,a.node,a.rate>0,-1);
            if (a.notch>0) LockTravel.send(s,a.node,0);
            hint(a.player, a.open ? "Замок закрылся" : "Вскрытие прервано");
            post(a.player, a.node, a.version, BREACH_ABORTED);
        }
    }
}
