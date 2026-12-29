package fw.market;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

/** Only the physical actors from the campaign, never a lookalike or a renamed villager. */
final class ShopRole {
    private static final List<ShopRole> ALL = new CopyOnWriteArrayList<>();
    private static final ShopRole GRINCH = new ShopRole("grinch", "Гринч", "luckygroundwork:green_merchant", "60a51382-ff0b-4009-9279-26ea873d755a",
        "Лавка под навесом", "Снегом сдачу не даю. Только звонкой!",
        "Постоянные товары в припасах.", "Сделка! Зайди ещё, пока не передумал."),
    CROW = new ShopRole("crow", "Ворон", "luckygroundwork:crow_hoarder", "6d27cfa0-574e-4798-b91c-3a80fe96bdd6",
        "Башня барахольщика", "Кар-р! Покажи, что в карманах блестит.",
        "Для обмена наугад подойди к прилавку с аметистом.", "Спрятал понадёжнее. Не подглядывай!"),
    BEAVER = new ShopRole("beaver", "Бобёр", "luckygroundwork:beaver_miner", "c87ef1b9-c79f-4773-8db6-31c8adaf8622",
        "Шахта", "Без крепи в штольню ни лапой.",
        "Шестерни и сплавы пригодятся для подъёмника.", "Будет держать. По лапам!"),
    SABLE = new ShopRole("sable", "Соболь", "luckygroundwork:sable_tailor", "65bb8988-cbf3-4f35-b006-427da9a0a23c",
        "Мастерская", "Нитку проверяю на разрыв. Привычка.",
        "Пошив и расширение у портного.", "Вот и сошлось, стежок к стежку."),
    WALRUS = new ShopRole("walrus", "Морж", "luckygroundwork:walrus_fisherman", "c65ba991-502b-4918-a732-8dea33d98982",
        "Рыбацкий причал", "На льдине некогда разводить огонь!",
        "Для походной кухни рыбу сначала приготовь в печи.", "Спасибо! Теперь можно и на дальнюю льдину."),
    YETI = new ShopRole("yeti", "Йети", "luckygroundwork:yeti_banschik", "6b7981ec-a013-4f16-80cc-c995c65ea344",
        "Баня", "Холодно? Садись к очагу, отогревайся.",
        "У горящего очага можно погреться и без монет.", "С лёгким паром, сосед!");

    private static final UUID COUNTER = UUID.fromString("288d123c-6967-408c-a74b-49440333e64c");
    private static final UUID OLD_GRINCH = UUID.fromString("ca10cf61-592a-4f69-bee0-8d362925f3fc");
    final String name, type, place, hello, hint, thanks, face;
    final UUID uuid;

    ShopRole(String key, String name, String type, String id, String place, String hello, String hint, String thanks) {
        this.name = name;
        this.type = type;
        this.uuid = UUID.fromString(id);
        this.face = key;
        this.place = place;
        this.hello = hello;
        this.hint = hint;
        this.thanks = thanks;
        synchronized (ALL) {
            if (!key.matches("[a-z0-9_]{1,32}") || ALL.stream().anyMatch(a -> a.face.equals(key) || a.uuid.equals(uuid)))
                throw new IllegalArgumentException("Invalid or duplicate merchant");
            ALL.add(this);
        }
    }

    boolean resident() {
        return this==GRINCH || this==CROW || this==BEAVER || this==SABLE || this==WALRUS || this==YETI;
    }
    static List<ShopRole> values() { return List.copyOf(ALL); }

    static ShopRole identify(Entity actor) {
        UUID id = actor.getUUID();
        String key = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()).toString();
        if (COUNTER.equals(id) && key.equals("luckygroundwork:crow_counter")) return CROW;
        if (OLD_GRINCH.equals(id) && key.equals("minecraft:villager")) return GRINCH;
        for (ShopRole role : ALL) if (role.uuid.equals(id) && role.type.equals(key)) return role;
        return null;
    }
}
