
package northatlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

public enum Sites {
    GRINCH("green_merchant", "Гринч",1685,-1570,"Когда-то Гринч вёз на север целую телегу подарков. У здешней площади сломалась ось, и он решил, что дешевле открыть лавку, чем чинить колесо. С тех пор фонари на его телеге горят даже в метель."),
    YETI("yeti_banschik","Йети-банщик",1659,-1567,"Первую баню Йети сложил из брёвен, которые вытащил из-под снега голыми лапами. Он почти не разговаривает, зато всегда держит лавку свободной для тех, кого застала метель."),
    CROW("crow_hoarder","Ворон-барахольщик",1679,-1602,"Раньше ворон таскал блестящие пуговицы с чужих плащей. Теперь он живёт под крышей старой вышки и принимает за находки аметистовые осколки, золотые слитки и лазурит. До сих пор не понимает, почему некоторые считают пуговицы плохой наградой."),
    WALRUS("walrus_fisherman","Морж-рыбак",1736,-1500,"Морж пришёл к озеру на одну рыбалку и остался на много зим. Он знает, где лёд поёт, а где лучше не наступать. Иногда вытаскивает из проруби вещи, которых там точно не оставлял."),
    BEAVER("beaver_miner","Бобёр-шахтёр",1603,-1610,"Бобёр начинал с деревянных мостков, а закончил целой шахтой. Он сам проложил три ветки под горой, но старые записи о выработках куда-то пропали. Теперь он доверяет выбор гостю, а рельсы проверяет сам."),
    SABLE("sable_tailor","Соболь-портной",1704,-1547,"Соболь открыл мастерскую у спавна. Он шьёт крепкие рюкзаки для тех, кто не боится уйти с пустой дороги в зимний лес. Под его рукой даже старый лоскут становится полезным.");
    public final String name,bio;
    public final int x,z;
    public final ResourceLocation type;
    Sites(String id,String name,int x,int z,String bio){this.type=ResourceLocation.fromNamespaceAndPath("luckygroundwork",id);this.name=name;this.x=x;this.z=z;this.bio=bio;}
    public int bit(){return 1<<ordinal();}
    static Sites match(Entity e){
        ResourceLocation id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        for(var s:values())if(s.type.equals(id))return s;return null;
    }
}
