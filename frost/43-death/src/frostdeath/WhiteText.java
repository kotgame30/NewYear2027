package frostdeath;

import net.minecraft.network.chat.Component;

/** Display strings only. Never used as IDs, control flow, prices or server input. */
final class WhiteText {
    private WhiteText(){}
    static String label(String value){
        String key=switch(value){
            case "Гараж"->"garage";
            case "Уже забрали"->"history";
            case "Потери"->"history_short";
            case "Тишина"->"mute";
            case "Со звуком"->"voice";
            case "Дальше"->"skip";
            case "Скрыть след"->"hide";
            case "Скрыть"->"hide_short";
            case "К следам"->"to_trail";
            case "Закрыть"->"close";
            case "Назад"->"back";
            case "Понятно"->"ok";
            case "Готово"->"done";
            case "Подать заявку"->"apply";
            case "Отменить…"->"cancel_order";
            case "Отклонить"->"refuse";
            case "К списку"->"list";
            case "Взять сразу…"->"instant";
            case "Порция…"->"portion";
            case "Оставить здесь"->"leave";
            case "Убрать"->"remove";
            case "Изменить"->"change";
            case "Продать долю"->"sell";
            case "Вещи + деньги"->"mixed";
            case "Вещами"->"take_goods";
            case "Только пломба"->"only_fixed";
            case "Выбрать всё"->"all";
            case "Очистить"->"clear";
            case "Все"->"all_items";
            case "Выкупить"->"buy";
            case "Отработать…"->"sweat";
            case "Изменить выбор"->"edit";
            case "Проверить"->"preview";
            case "Передать…"->"give";
            case "Вернуть хозяину"->"owner";
            case "Спрятать"->"stash";
            case "Унести мешок"->"carry";
            case "К приёмке"->"destination";
            case "В инвентарь"->"items";
            case "Забрать в инвентарь"->"stow";
            case "Уже оплачено"->"paid";
            case "Забрать"->"collect";
            case "ДО ПРОДАЖИ"->"expiring";
            case "НА ДОСТАВКУ"->"on_road";
            case "В ПРОДАЖЕ"->"public";
            case "КВИТАНЦИЯ"->"receipt";
            case "СВЕРКА"->"check";
            case "ЛИЧНОЕ"->"owned";
            case "ВЫДАНО"->"granted";
            case "Огонь"->"lamp";
            case "Груз"->"seal";
            case "Чек"->"bill";
            case "Стойка"->"desk";
            case "Отработка"->"work";
            case "Начать работу"->"working";
            case "Подтвердить"->"accept";
            case "Нет открытых следов"->"empty";
            case "Пока ничего не забрали"->"empty_losses";
            case "Сейф пуст"->"empty_box";
            case "На стойке пока пусто"->"empty_counter";
            case "Рядом никого нет"->"empty_hand";
            case "Белый след"->"route";
            case "Трофеи"->"view_trophy";
            case "Мои вещи"->"own_items";
            case "Приёмка"->"counter";
            case "Личный выкуп"->"page_buy";
            case "Проверка сделки"->"page_check";
            case "Сделка завершена"->"page_done";
            case "Чужая могила"->"page_carry";
            case "Брошенный мешок"->"page_open";
            case "Твой груз"->"page_mine";
            case "Взять сразу"->"page_quick";
            case "Передача"->"page_gift";
            case "Вернуть на места"->"return";
            case "Открыть"->"open";
            case "К станку"->"resume";
            case "Закрыть · Esc"->"hide_tip";
            default->"";
        };
        return key.isEmpty()?value:Component.translatableWithFallback("ui.frostdeath."+key,value).getString();
    }
}
