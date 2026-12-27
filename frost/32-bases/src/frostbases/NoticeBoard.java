package frostbases;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import static frostbases.StationMenu.*;

/** Voluntary paper slips on a single physical board. No server-wide search,
 * pricing, reputation, escrow, private coordinates or rights are computed here. */
final class NoticeBoard {
    private static final String[] HEAD={"Товар","Услуга","Ищу","Предлагаю"};
    private record Note(UUID author,int kind,String by,String body,long expires){}
    private final Station f;
    private final List<Note> notes=new ArrayList<>();
    private final Map<UUID,Long> cooldown=new HashMap<>();
    private long flap;
    private static final int EACH=3;
    NoticeBoard(Station f){this.f=f;}
    boolean nearby(ServerPlayer p){
        return f.service()!=null && f.service().player(p) && f.n.editableFootprint() && f.n.inReach(p)
            && !f.service().reserved(f.at) && f.n.livePort();
    }
    private void trim(){
        boolean changed=notes.removeIf(row->row.expires()<=f.clock());
        cooldown.values().removeIf(t->t<=f.clock());
        if(changed)f.n.persist();
    }
    void step(long t){
        if(t%40==0)trim();
        f.charge=notes.size();f.lit=f.clock()<flap;
    }
    void save(CompoundTag root){
        ListTag list=new ListTag();
        for(var note:notes){
            var n=new CompoundTag();n.putUUID("author",note.author());n.putInt("kind",note.kind());
            n.putString("by",note.by());n.putString("body",note.body());n.putLong("expires",note.expires());
            list.add(n);
        }
        root.put("notices",list);
        var limits=new ListTag();
        cooldown.forEach((id,until)->{
            var t=new CompoundTag();t.putUUID("author",id);t.putLong("until",until);limits.add(t);
        });
        root.put("postDelay",limits);
    }
    void load(CompoundTag root){
        notes.clear();cooldown.clear();
        for(Tag raw:root.getList("notices",Tag.TAG_COMPOUND)){
            if(notes.size()>=24)break;
            CompoundTag n=(CompoundTag)raw;
            if(!n.hasUUID("author"))continue;
            String text=Station.clean(n.getString("body"),48);
            if(!text.isBlank())notes.add(new Note(n.getUUID("author"),n.getInt("kind")&3,
                Station.clean(n.getString("by"),16),text,n.getLong("expires")));
        }
        for(Tag raw:root.getList("postDelay",Tag.TAG_COMPOUND)){
            if(cooldown.size()>=64)break;
            var t=(CompoundTag)raw;
            if(t.hasUUID("author"))cooldown.put(t.getUUID("author"),t.getLong("until"));
        }
    }
    private static String words(ItemStack stack){
        if(!stack.is(Items.PAPER) || !stack.has(DataComponents.CUSTOM_NAME))return "";
        for(var e:stack.getComponentsPatch().entrySet())if(e.getKey()!=DataComponents.CUSTOM_NAME &&
            e.getKey()!=DataComponents.REPAIR_COST)return "";
        String text=stack.get(DataComponents.CUSTOM_NAME).getString().strip();
        // Keep only inert text. All publishers see the exact final result before pinning it.
        return Station.clean(text,48);
    }
    final class Browse {
        private int page,kind,revision;
        private boolean signed;
        private String expected="",feedback="";
        private int slot=-1;
        private Note offered;
        private Note mine(ServerPlayer p){
            for(var n:notes)if(n.author().equals(p.getUUID()))return n;
            return null;
        }
        private int pages(){return Math.max(1,(notes.size()+EACH-1)/EACH);}
        private String author(ServerPlayer p){return signed?Station.clean(p.getGameProfile().getName(),16):"";}
        void read(CompoundTag out,ServerPlayer p){
            trim();
            page=Math.clamp(page,0,pages()-1);
            out.putInt("page",page+1);out.putInt("pages",pages());
            out.putInt("limit",Rules.BOARD_SLOTS.get());
            out.putInt("minutes",Rules.BOARD_TTL.get());
            out.putInt("posted",notes.size());
            out.putString("head",HEAD[kind]);out.putString("author",author(p));
            out.putBoolean("signed",signed);out.putString("tip",feedback);
            out.putBoolean("blank",InventoryPaper.find(p.getInventory())>=0);
            out.putInt("revision",revision);out.putInt("topic",kind);
            expected=words(p.getMainHandItem());slot=p.getInventory().selected;
            out.putString("draft",expected);
            offered=mine(p);out.putBoolean("mine",offered!=null);
            out.putInt("wait",(int)Math.max(0,(cooldown.getOrDefault(p.getUUID(),0L)-f.clock()+19)/20));
            for(int i=0;i<EACH && i+page*EACH<notes.size();i++){
                Note n=notes.get(i+page*EACH);
                out.putString("who"+i,HEAD[n.kind()]+" · "+(n==offered?(n.by().isEmpty()?"Ваша · Без подписи":"Ваша · "+n.by()):n.by().isEmpty()?"Без подписи":n.by()));
                out.putInt("left"+i,(int)((n.expires()-f.clock()+1199)/1200));
                out.putString("msg"+i,n.body());
            }
        }
        boolean publish(ServerPlayer p,String text,int category,boolean signature,int version){
            if(!nearby(p) || version!=revision || category!=kind || signature!=signed)return false;
            trim();
            String clean=Station.clean(text,48);
            if(clean.isEmpty() || !text.equals(clean)){feedback="Проверь текст";return false;}
            int slot=InventoryPaper.find(p.getInventory());
            if(slot<0){feedback="Нужен чистый лист";return false;}
            return attach(p,p.getInventory().getItem(slot),clean);
        }
        private boolean attach(ServerPlayer p,ItemStack sheet,String text){
            if(cooldown.getOrDefault(p.getUUID(),0L)>f.clock() || cooldown.size()>=64){feedback="Подождите немного";return false;}
            Note old=mine(p);
            if(offered!=old)return false;
            if(old==null && notes.size()>=Rules.BOARD_SLOTS.get()){feedback="На доске пока нет места";return false;}
            if(old!=null)notes.remove(old);
            notes.add(0,new Note(p.getUUID(),kind,author(p),text,f.service().store.until(1200L*Rules.BOARD_TTL.get())));
            cooldown.put(p.getUUID(),f.service().store.until(20L*Rules.BOARD_COOL.get()));
            sheet.consume(1,p);p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            signed=false;page=0;flap=f.clock()+16;f.n.persist();f.n.sound(EquipmentSeries.Signal.PAPER_PIN);
            feedback="Приколото · одна записка на человека";
            revision++;return true;
        }
        boolean button(ServerPlayer p,int key){
            if(!nearby(p))return false;
            trim();feedback="";
            switch(key){
                case PERIOD -> page=(page+1)%pages();
                case CATEGORY -> kind=(kind+1)%HEAD.length;
                case SIGN -> signed=!signed;
                case REMOVE -> {
                    if(offered==null || offered!=mine(p))return false;
                    notes.remove(offered);
                    flap=f.clock()+10;f.n.persist();f.n.sound(EquipmentSeries.Signal.LATCH);
                    feedback="Ваша записка снята";revision++;
                }
                case PIN -> {
                    var sheet=p.getMainHandItem();
                    if(expected.isBlank() || p.getInventory().selected!=slot || !expected.equals(words(sheet))){
                        feedback="Возьмите переименованную бумагу";return false;
                    }
                    return attach(p,sheet,expected);
                }
                default -> {return false;}
            }
            return true;
        }
    }
}
