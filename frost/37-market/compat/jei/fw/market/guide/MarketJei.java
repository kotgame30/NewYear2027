package fw.market.guide;

import fw.market.CatalogIcon;
import fw.market.client.SlipHint;
import mezz.jei.api.constants.VanillaTypes;
import fw.market.Cash;
import fw.market.guide.MarketBook.Card;
import fw.market.guide.MarketBook.Good;
import fw.market.guide.MarketBook.Row;
import java.util.List;
import java.util.ArrayList;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Client-only. JEI never resolves a transaction and knows no shop action. */
@JeiPlugin
public final class MarketJei implements IModPlugin {
    private static final RecipeType<Card> TYPE=RecipeType.create("frostmarket","sources",Card.class);
    private static final List<String> VANILLA=List.of("ender_chest");
    private final List<RecipeHolder<CraftingRecipe>> hidden=new ArrayList<>();
    private MarketBook book;
    private IRecipeManager manager;
    private int removed=-1;
    @Override public ResourceLocation getPluginUid(){
        return ResourceLocation.fromNamespaceAndPath("frostmarket","source_guide");
    }
    @Override public void registerItemSubtypes(ISubtypeRegistration reg){
        // This is the exact LuckyGroundwork token. Do not mix U on a minted
        // coin with ordinary nugget crafting. TaCZ owns the ammo interpreter.
        reg.registerSubtypeInterpreter(Items.GOLD_NUGGET,new ISubtypeInterpreter<ItemStack>(){
            @Override public Object getSubtypeData(ItemStack stack,UidContext context){
                return Cash.isCoin(stack)?"frostmarket:coin":null;
            }
            @Override public String getLegacyStringSubtypeInfo(ItemStack stack,UidContext context){
                return Cash.isCoin(stack)?"frostmarket:coin":"";
            }
        });
    }
    @Override public void registerExtraIngredients(IExtraIngredientRegistration reg){
        reg.addExtraItemStacks(List.of(Cash.coin(1)));
    }
    @Override public void registerCategories(IRecipeCategoryRegistration reg){
        reg.addRecipeCategories(new Category(reg.getJeiHelpers().getGuiHelper()));
    }
    @Override public void onRuntimeAvailable(IJeiRuntime runtime){
        if(manager!=runtime.getRecipeManager()){
            manager=runtime.getRecipeManager();book=new MarketBook();hidden.clear();removed=-1;
        }
        SlipHint.clear();
        var recipes=runtime.getRecipesGui();
        if(recipes instanceof net.minecraft.client.gui.screens.Screen screen)
            SlipHint.attach(screen,()->recipes.getIngredientUnderMouse(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY));
        GuideCache.bind(this::publish);
    }
    @Override public void onRuntimeUnavailable(){
        SlipHint.clear();
        GuideCache.unbind();
        if(book!=null)book.apply(Long.MAX_VALUE,List.of());
        manager=null;book=null;hidden.clear();removed=-1;
    }
    private static boolean suppressed(RecipeHolder<CraftingRecipe> holder,int mask){
        for(int i=0;i<VANILLA.size();i++)if((mask&(1<<i))!=0
            &&holder.id().equals(ResourceLocation.withDefaultNamespace(VANILLA.get(i))))return true;
        return false;
    }
    private void reconcile(int mask){
        if(mask==removed)return;
        var back=hidden.stream().filter(r->!suppressed(r,mask)).toList();
        if(!back.isEmpty()){
            manager.unhideRecipes(RecipeTypes.CRAFTING,back);
            hidden.removeAll(back);
        }
        if(mask!=0){
            var off=manager.createRecipeLookup(RecipeTypes.CRAFTING).get()
                .filter(r->suppressed(r,mask)).toList();
            if(!off.isEmpty()){
                manager.hideRecipes(RecipeTypes.CRAFTING,off);
                hidden.addAll(off);
            }
        }
        removed=mask;
    }
    private void publish(long sequence,List<Row> rows){
        var client=Minecraft.getInstance();
        if(!client.isSameThread()){
            var expected=manager;int mask=GuideCache.removed();
            client.execute(()->{if(expected!=null&&expected==manager)apply(sequence,rows,mask);});
            return;
        }
        apply(sequence,rows,GuideCache.removed());
    }
    private long applied=-1;
    private void apply(long sequence,List<Row> rows,int mask){
        if(sequence<=applied||manager==null)return;
        applied=sequence;
        var valid=new ArrayList<Row>();
        for(var r:rows){
            try{
                if(!icon(r.route().cost()).isEmpty()&&!icon(r.route().result()).isEmpty())valid.add(r);
            }catch(RuntimeException|LinkageError unsupported){
                // Optional mod component absent on this client.
            }
        }
        var delta=book.apply(sequence,valid);
        SlipHint.refresh(valid);
        if(!delta.hide().isEmpty())manager.hideRecipes(TYPE,delta.hide());
        if(!delta.add().isEmpty())manager.addRecipes(TYPE,delta.add());
        if(!delta.show().isEmpty())manager.unhideRecipes(TYPE,delta.show());
        reconcile(mask);
    }
    private static ItemStack icon(Good good){
        ItemStack sample=CatalogIcon.stack(good.icon()).copy();
        if(!sample.isEmpty())sample.setCount(good.qty()<=sample.getMaxStackSize()?good.qty():1);
        return sample;
    }
    static final class Category implements IRecipeCategory<Card> {
        private static final int WIDTH=154, HEIGHT=72;
        private static final ResourceLocation PAPER=ResourceLocation.fromNamespaceAndPath("frostmarket","textures/gui/supply_slips.png");
        private static final List<String> FACES=List.of("crow","beaver","walrus","yeti","sable","grinch","foma");
        private static final List<String> PLACES=List.of("Башня","Шахта","Пристань","Баня","Ателье","Почта","Багажник");
        private final IDrawable icon;
        private Category(IGuiHelper helper){
            icon=helper.createDrawableItemStack(Cash.coin(1));
        }
        @Override public RecipeType<Card> getRecipeType(){return TYPE;}
        @Override public Component getTitle(){return Component.literal("Frost War · Поставки");}
        @Override public IDrawable getIcon(){return icon;}
        @Override public int getWidth(){return WIDTH;}
        @Override public int getHeight(){return HEIGHT;}
        private static void place(IRecipeLayoutBuilder b,RecipeIngredientRole role,int x,Good good){
            b.addSlot(role,x,29).addItemStack(icon(good)).addRichTooltipCallback((slot,tip)->
                tip.add(Component.literal((role==RecipeIngredientRole.INPUT?"Отдать  × ":"Получить  × ")+good.qty())
                    .withStyle(net.minecraft.ChatFormatting.GOLD)));
        }
        @Override public void setRecipe(IRecipeLayoutBuilder b,Card c,IFocusGroup focus){
            if(!c.visible())return;
            place(b,RecipeIngredientRole.INPUT,14,c.route.cost());
            place(b,RecipeIngredientRole.OUTPUT,124,c.route.result());
        }
        private void line(GuiGraphics g,String value,int x,int y,int width,int color){
            var font=Minecraft.getInstance().font;
            float scale=Math.min(1,(float)width/Math.max(1,font.width(value)));
            if(scale<.76f){
                value=font.plainSubstrByWidth(value,(int)(width/.76f)-font.width("…"))+"…";
                scale=.76f;
            }
            var pose=g.pose();pose.pushPose();
            pose.translate(Math.round(x-font.width(value)*scale*.5f),y+Math.round(4*(1-scale)),0);
            pose.scale(scale,scale,1);g.drawString(font,value,0,0,color,false);pose.popPose();
        }
        // The text carries the whole condition. The small pilot windows also
        // differ in shape, so colour isn't needed to find a working source.
        private static int status(GuiGraphics g,Card c){
            boolean ready=switch(c.state()){
                case CURRENT,REPEAT,ALLOWANCE->true;
                default->false;
            };
            boolean soon=c.state()==MarketBook.State.ROTATING||c.state()==MarketBook.State.CHECK_LOCAL;
            int tone=ready?0xffabffcb:soon?0xffffd888:0xffff947d;
            for(int x:new int[]{10,143}){
                if(ready){
                    g.fill(x-2,58,x+2,62,tone);
                    g.fill(x-3,59,x+3,61,tone);
                    g.fill(x-1,58,x+1,60,0xffffffff);
                }else if(soon){
                    for(int i=-2;i<=2;i++)g.fill(x+i,57+Math.abs(i),x+1+i,63-Math.abs(i),tone);
                    g.fill(x,59,x+1,61,0xff5d3b28);
                }else g.fill(x-3,59,x+3,61,tone);
            }
            return ready?0xffefffe6:soon?0xffffdf9b:0xffffc5ad;
        }
        private static String condition(Card c){
            return switch(c.state()){
                case REPEAT->c.route.coins()?"Всегда в продаже":"Повторный обмен";
                case CURRENT->c.left()<1?"В этой смене":"Осталось партий · "+c.left();
                case SOLD_OUT->"Завоз разобрали";
                case ROTATING->"Бывает в продаже";
                case CHECK_LOCAL->c.route.id().startsWith("foma.")?"Торговля на паузе":"Уточнить на месте";
                case ALLOWANCE->c.route.coins()?"В одни руки · ещё "+c.left():"Твоих партий · "+c.left();
                case WAIT->"Снова в новой смене";
                case LIMIT->"Уже взял две · зайди позже";
            };
        }
        @Override public void draw(Card c,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
            var route=c.route;int i=Math.max(0,FACES.indexOf(route.id().split("\\.",2)[0]));
            g.blit(PAPER,0,0,WIDTH,HEIGHT,0,i*HEIGHT*2,WIDTH*2,HEIGHT*2,WIDTH*2,HEIGHT*2*FACES.size());
            line(g,route.vendor()+"  ·  "+PLACES.get(i),81,7,103,0xffffedc5);
            if(!c.visible()){
                g.fill(4,21,150,68,0xff332729);
                line(g,"Предложение снято",77,33,134,0xffffc39b);return;
            }
            line(g,route.fixedPrice(c.state())?"Припасы":route.coins()?"Базовая цена":"Обмен",77,24,76,0xff4a3125);
            line(g,"×"+route.cost().qty(),56,40,31,0xff352118);
            line(g,"×"+route.result().qty(),99,40,31,0xff352118);
            line(g,condition(c),77,56,120,status(g,c));
        }
        @Override public void getTooltip(mezz.jei.api.gui.builder.ITooltipBuilder tip,Card c,IRecipeSlotsView slots,double mx,double my){
            if(!c.visible())return;
            var state=c.state();
            if(my<20){
                String how=c.route.fixedPrice(state)?"У Гринча → Припасы":
                    c.route.id().startsWith("foma.")?"На стоянке, у багажника":
                    c.route.coins()?"В лавке → Купить":"В лавке → Обменять";
                tip.add(Component.literal(how).withStyle(net.minecraft.ChatFormatting.GOLD));
                if(!c.route.id().startsWith("foma."))
                    tip.add(Component.literal("Направление от площади · доска → Куда идти"));
                if(!c.route.coins()&&!c.route.id().startsWith("foma."))
                    tip.add(Component.literal("С предметом в руке нужный обмен будет выше."));
            }
            if(my>51&&state==MarketBook.State.CURRENT&&c.left()>0)
                tip.add(Component.literal("Доступных тебе партий сейчас · "+c.left()));
            if(my>51&&state==MarketBook.State.SOLD_OUT)
                tip.add(Component.literal("Общий запас кончился. Следующий завоз — в другую смену."));
            if(my>51&&state==MarketBook.State.ROTATING)
                tip.add(Component.literal("В этом завозе нет. Загляни в другую смену."));
            if(my>51&&(state==MarketBook.State.LIMIT||state==MarketBook.State.ALLOWANCE&&c.route.coins())){
                tip.add(Component.literal("В начале смены по две партии в руки."));
                tip.add(Component.literal("Остаток общий. Позже ограничение снимается."));
            }else if(my>51&&(state==MarketBook.State.ALLOWANCE||state==MarketBook.State.WAIT))
                tip.add(Component.literal("На обе лавки один личный запас за смену."));
            if(mx>=37&&mx<117&&my>19&&my<53)
                tip.add(Component.literal(c.route.fixedPrice(state)?"Цена за партию. Без торга.":
                    c.route.coins()?"Цена за партию до скидок. Итог у продавца.":"Одна партия за указанное количество."));
        }
    }
    @Override public void registerRecipes(mezz.jei.api.registration.IRecipeRegistration reg){AcquisitionInfo.register(reg);}
}
