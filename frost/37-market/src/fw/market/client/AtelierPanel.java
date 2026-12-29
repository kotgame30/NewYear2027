package fw.market.client;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import static fw.market.client.MarketScreen.Part;

/** The public offer grid has the same arithmetic and mouse targets as the
 * campaign. This opt-in layer lays it out on the resident's own work surface. */
final class AtelierPanel {
    private static final int CREAM=0xffffeecc,INK=0xff38281e,GILT=0xffffca65,INK_BLUE=0xff172834;
    private static final Set<String> ready=Set.of("beaver","sable","crow","yeti","walrus","grinch");
    private static final ResourceLocation PENNY=ResourceLocation.fromNamespaceAndPath("frostmarket","textures/item/lucky_coin.png");
    private final String id,caption,subtitle;
    private final boolean list,steel,archive,boiler,valve,dock,galley,post,sack;
    private final Font font=Minecraft.getInstance().font;
    private final ResourceLocation texture,mount;
    private final boolean lathe,fitting;
    private final JsonObject model;
    private final int band,textile,bright;
    String hover="";
    static AtelierPanel make(String face,String skin,String title,String subtitle,List<Part> parts,JsonObject data){
        if(!ready.contains(face)||!Workshop.dressed(face))return null;
        return new AtelierPanel(face,title,subtitle,parts,data);
    }
    private AtelierPanel(String id,String title,String sub,List<Part> parts,JsonObject data){
        this.id=id;this.caption=title;this.subtitle=sub;
        model=data.has("form")?data.getAsJsonObject("form"):new JsonObject();
        steel=id.equals("beaver");archive=id.equals("crow");
        boiler=id.equals("yeti");dock=id.equals("walrus");
        post=id.equals("grinch");
        band=post?0xff7a2430:dock?0xff194b53:boiler?0xff853c20:archive?0xff483157:steel?0xff295b55:0xff83333d;
        textile=post?0xff142e2c:dock?0xff162d40:boiler?0xff32262b:archive?0xff342740:steel?0xff142e33:0xff283a54;
        bright=post?0xffa53a35:dock?0xff337477:boiler?0xffb25526:archive?0xff765077:steel?0xff458079:0xffb35853;
        list=parts.stream().anyMatch(a->a.button()&&a.x()==222&&a.y()==43);
        if(list)for(int i=0;i<parts.size();i++){
            Part a=parts.get(i);
            if(a.button()&&a.y()==43){
                int n=a.x()==222?3:a.x()==296?4:(a.x()-16)/68;
                if(n>=0&&n<=4)parts.set(i,n==4?a.at(-150,215,119,24):a.at(15+n*93,41,90,21));
            }
        }
        mount=MarketScreen.art("workshop/"+id+"_mount");
        String station=model.has("station")?model.get("station").getAsString():"";
        lathe=station.equals("drive");fitting=station.equals("fit");
        valve=station.equals("flue");
        galley=dock&&station.equals("galley");
        sack=post&&station.equals("parcel");
        if(valve)parts.removeIf(t->t.x()==35&&t.kind().equals("text"));
        if(lathe)parts.removeIf(t->!t.button());
        if(fitting)tailoring(parts);
        texture=MarketScreen.art("workshop/"+id+(list?"_rack":"_sheet"));
    }
    private String ellipsis(String s,int w){
        return font.width(s)<=w?s:font.plainSubstrByWidth(s,Math.max(1,w-font.width("…")))+"…";
    }
    private static void edge(GuiGraphics g,int x,int y,int w,int h,int q,int color){
        g.fill(x+q,y,x+w-q,y+h,color);
        for(int j=0;j<q;j++){
            g.fill(x+j,y+q-j,x+j+1,y+h-q+j,color);
            g.fill(x+w-j-1,y+q-j,x+w-j,y+h-q+j,color);
        }
    }
    private static void stitch(GuiGraphics g,int x,int y,int w,int color){
        for(int i=0;i+2<w;i+=4)g.fill(x+i,y,x+i+2,y+1,color);
    }
    private void centre(GuiGraphics g,int x,int y,String s,int color,boolean raised){
        g.drawString(font,s,x-font.width(s)/2,y,color,raised);
    }
    private String spoken(){
        var a=Workshop.byRole(id);
        String msg=a==null?"":a.caption();
        return switch(id){
            case "beaver" -> switch(msg){
                case "first_meeting"->"Руки, говоришь? А у меня четыре.";
                case "return_visit"->"Опять ты. Подержишь ключ?";
                case "service","measure"->"Сначала сверим метку.";
                case "accept"->"Запускай. Я за рычагом.";
                case "run"->"Вот теперь в ту сторону.";
                case "doubt"->"Назад пошёл! Смени зацепление.";
                case "decline","denied"->"Стоп машина. Оставим как есть.";
                case "completed","approved"->"Чистая работа. По лапам!";
                default->"";
            };
            case "grinch" -> switch(msg){
                case "first_meeting"->"У тебя товар или просто руки в карманах?";
                case "return_visit"->"Бирку ещё не выкинул. Твою.";
                case "service"->"Без тары. Бирку взвешу отдельно.";
                case "packed"->"Лично в руки. Руки твои?";
                case "approved"->"Содержимое почти невесомое.";
                case "completed"->"Пересчитал. В твою пользу.";
                case "denied","decline"->"Погоди. Тут что-то лишнее.";
                case "changed"->"Ведомость уже сменили.";
                default->"";
            };
            case "walrus" -> switch(msg){
                case "first_meeting"->"Суши вёсла. Ты на месте.";
                case "return_visit"->"А я уж селёдку подвинул.";
                case "service"->"В дорогу? С дымком бери.";
                case "denied","decline"->"Постой. Ещё разок пересчитаем.";
                case "changed"->"Прилив. Вчерашнее смыло.";
                case "completed"->"С попутным ветром!";
                case "approved"->"Теперь и до весны дотянешь.";
                default->"";
            };
            case "yeti" -> switch(msg){
                case "first_meeting"->"С мороза? У печи место есть.";
                case "return_visit"->"Узнал. На венике твой иней.";
                case "service","measure"->"Термометр у меня ручной.";
                case "accept"->"Хватит на всю парную.";
                case "doubt"->"Пар не тот. Сверь метку.";
                case "changed"->"Стрелка опять поползла.";
                case "decline","denied"->"Мешок неполный. Проверь.";
                case "completed"->"С лёгким паром, сосед!";
                case "approved"->"Вот теперь держит жар.";
                default->"";
            };
            case "crow" -> switch(msg){
                case "first_meeting"->"А это у тебя что блестит?";
                case "return_visit"->"Узнал. По отпечатку клюва.";
                case "service","measure"->"Секунду. Достану дело.";
                case "accept"->"Так и запишем.";
                case "doubt"->"В деле не хватает пары строк.";
                case "changed"->"Погоди. Перепишем дело.";
                case "decline","denied"->"Ни одной записи. Странно.";
                case "completed","approved"->"Нашёл. С печатью!";
                case "peck"->"Было ваше, стало моё.";
                default->"";
            };
            case "sable" -> switch(msg){
                case "first_meeting"->"Постой ровно. Я на глаз.";
                case "return_visit"->"А мерка-то у меня осталась.";
                case "service","measure"->"Слева тянет. Дай посмотрю.";
                case "accept"->"Нитку подобрал.";
                case "doubt"->"Тут бы ещё стежок.";
                case "decline","denied"->"Тогда не режу.";
                case "completed","approved"->"Сошлось. Даже полоска.";
                default->"";
            };
            default->"";
        };
    }
    private void actor(GuiGraphics g){
        // A live three-quarter view. The whole figure follows the same gesture
        // and speech clock as the character still visible in the world.
        g.blit(mount,-172,-7,165,226,0f,0f,330,452,330,452);
        boolean present=WorkRenderer.portrait(g,id,-90,post?185:168,post?49:dock?60:boiler?58:archive?71:steel?64:66);
        String phrase=spoken();
        if(phrase.isEmpty()){
            if(!present)phrase=post?"Экспедиция":dock?"Причал":boiler?"Котельная":archive?"Архив":steel?"Шахта":"Ателье";
            else return;
        }
        int x=-166,y=180,w=151;
        var lines=font.split(Component.literal(phrase),w-14);
        int h=12+10*Math.min(2,lines.size());
        edge(g,x+1,y+2,w,h,4,0xa8101415);
        edge(g,x,y,w,h,4,textile);
        g.fill(x+5,y+1,x+w-5,y+2,0xffd69a58);
        for(int i=0;i<Math.min(lines.size(),2);i++)
            g.drawString(font,lines.get(i),-91-font.width(lines.get(i))/2,y+7+10*i,CREAM,false);
    }
    void render(GuiGraphics g,int x,int y,String hint,boolean closing){
        hover="";
        actor(g);
        g.blit(texture,-32,-32,464,310,0f,0f,928,620,928,620);
        var pose=g.pose();
        String full=caption.replace("  ·  ","   /   ");
        boolean cash=subtitle.startsWith("Доступно ");
        String name=ellipsis(full,cash?174:217);
        pose.pushPose();pose.translate(46,cash?14:7,0);pose.scale(1.19f,1.19f,1);
        g.drawString(font,name,0,0,CREAM,true);pose.popPose();
        if(cash){
            String funds=subtitle.split(" · ",2)[0].replace("Доступно ","");
            int w=font.width(funds)+23,left=293-w;
            edge(g,left-2,10,w+2,18,3,steel?0xff142f2d:0xff4b2534);
            g.blit(PENNY,left+2,12,13,13,0,0,16,16,16,16);
            g.drawString(font,funds,left+18,15,GILT,false);
        }else g.drawString(font,ellipsis(subtitle,253),46,22,steel?0xffbfe0cf:0xffffcf9b,false);
        if(x>42&&x<365&&y<37&&y>=4)hover=caption+"\n"+subtitle;
        if(closing)hover="Закрыть · Esc";
        centre(g,378,16,"×",closing?GILT:CREAM,true);
        if(sack)manifest(g);
        if(galley)provisions(g);
        if(valve)flue(g,x,y);
        if(lathe)drive(g,x,y);
        if(fitting)fit(g,x,y);
        if(archive&&model.has("station")&&model.get("station").getAsString().equals("lens")){
            g.blit(CASE,20,41,360,112,0f,0f,720,224,720,224);
            boolean alert=model.get("failed").getAsBoolean();
            boolean read=model.get("read").getAsBoolean();
            int ink=alert?0xff8e3023:read?model.get("ok").getAsBoolean()?0xff286953:0xff9d5328:0xff734581;
            // Small inspection mark. The status also appears in accessible text.
            for(int j=0;j<3;j++){
                edge(g,115,74+j*12,6,6,1,0xff90623e);
                edge(g,116,75+j*12,4,4,1,j==(alert?2:read?0:1)?0xffffdc6f:0xff4a2d37);
            }
            if(read||alert)imprint(g,alert,model.get("ok").getAsBoolean(),ink);
        }
        String tail=list?hint.split(" · ",2)[0]:hint;
        if(tail.equals("Esc  ·  Закрыть"))tail="";
        if(!tail.isBlank()){
            int w=steel||boiler?295:335;
            g.drawString(font,ellipsis(tail,w),32,224,CREAM,false);
            if(y>=216&&x>=14&&x<380)hover=hint;
        }
    }
    private static final ResourceLocation LABEL=MarketScreen.art("workshop/packing_list");
    private static final ResourceLocation WAX=MarketScreen.art("workshop/wax");
    private void manifest(GuiGraphics g){
        g.blit(LABEL,15,40,370,131,0f,0f,740,262,740,262);
        if(!model.has("lots"))return;
        int n=model.get("lots").getAsInt();
        for(int i=0;i<4;i++){
            int y=82+i*18;
            edge(g,223,y,6,6,2,i<n?0xff963027:0xffc7aa71);
            if(i<n)g.fill(225,y+2,227,y+4,0xffffd168);
        }
        if(!model.get("wrapped").getAsBoolean())return;
        var a=Workshop.byRole(id);
        double t=a==null?88:a.actor.level().getGameTime()+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)-a.packAt;
        double hit=Workshop.pulse(t,0,3,7,10);
        var pose=g.pose();pose.pushPose();
        pose.translate(365,57,0);pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float)(-13+hit*7)));
        pose.scale((float)(.85+.22*hit),(float)(.85+.22*hit),1);
        g.blit(WAX,-19,-19,38,38,0f,0f,84,84,84,84);
        pose.popPose();
    }
    private static final ResourceLocation SMOKER=MarketScreen.art("workshop/smoker");
    private void provisions(GuiGraphics g){
        if(!model.has("need")||model.get("need").getAsInt()<=0)return;
        var a=Workshop.byRole(id);
        var mc=Minecraft.getInstance();
        double t=a==null?88:a.actor.level().getGameTime()+mc.getTimer().getGameTimeDeltaPartialTick(false)-a.packAt;
        boolean done=model.get("done").getAsBoolean();
        boolean fish=model.get("fish").getAsBoolean();
        g.blit(SMOKER,12,71,376,74,0,0,752,148,752,148);
        int requested=model.get("need").getAsInt();
        int have=model.get("have").getAsInt();
        for(int i=0;i<6;i++)edge(g,92+12*i,125,10,3,1,6L*have>=(i+1L)*requested?0xff32736c:0xffc7a86f);
        if(done){
            if(t<26&&fish)for(int j=0;j<3;j++){
                double v=Math.clamp((t-j*3)*.055,0,1);
                int y=93-(int)(v*19),x=234+j*11+(int)(Math.sin(v*6)*3);
                int n=(int)(230*Workshop.pulse(v,0,.16,.68,1));
                if(n>=8){edge(g,x,y,4,6,1,n<<24|0x826557);edge(g,x+3,y-3,3,4,1,n<<24|0x9d7763);}
            }
            int u=done&&t<12?(int)((1-Workshop.step(t/12))*14):0;
            edge(g,249,117-u,17,15,4,0xff325c50);edge(g,250,118-u,15,13,4,0xffe6d899);
            edge(g,251,119-u,13,11,3,0xff256649);
            g.fill(254,124-u,257,126-u,CREAM);g.fill(256,126-u,258,128-u,CREAM);
            for(int i=0;i<4;i++)g.fill(257+i,125-i-u,259+i,127-i-u,CREAM);
        }
    }
    private static final ResourceLocation CASE=MarketScreen.art("workshop/optics"),GEAR=MarketScreen.art("workshop/drive_gear"),
        SLATE=MarketScreen.art("workshop/lathe"),CUTTING=MarketScreen.art("workshop/fitting");
    private void imprint(GuiGraphics g,boolean alert,boolean ok,int ink){
        var a=Workshop.byRole(id);
        var mc=Minecraft.getInstance();
        double t=a==null||!ok||alert||!a.word.startsWith("yes")||
            !a.caption().equals("approved")?40:
            a.actor.level().getGameTime()+mc.getTimer().getGameTimeDeltaPartialTick(false)-a.started;
        // A small wax impression lands on the same tick as the strike on
        // the pad. The result and the stock are always visible immediately.
        if(t>=9){
            edge(g,334,84,29,25,6,ink);edge(g,335,85,27,23,6,0xfff1d29a);
            edge(g,336,86,25,21,6,ink);
            centre(g,348,92,alert?"×":ok?"✓":"…",CREAM,false);
        }
        if(t<18){
            double down=Workshop.pulse(t,4,9,10,17);
            var p=g.pose();p.pushPose();p.translate(348,99-(1-down)*20,0);
            float scale=(float)Workshop.pulse(t,-1,3,14,18);
            p.scale(scale,scale,1);
            edge(g,-14,-5,28,8,2,0xff4c241c);edge(g,-12,-6,24,7,2,0xffc2843a);
            edge(g,-9,-9,18,6,2,0xffefbb58);
            edge(g,-4,-17,8,11,1,0xff6a382e);
            edge(g,-7,-24,14,12,4,0xff7c1d29);edge(g,-5,-23,10,7,2,0xffb94a36);
            g.fill(-3,-22,0,-20,0xffffb274);p.popPose();
        }
    }
    private static final ResourceLocation GAUGE=MarketScreen.art("workshop/flue");
    private final long shown=net.minecraft.Util.getMillis();
    private void flue(GuiGraphics g,int x,int y){
        g.blit(GAUGE,17,38,150,117,0f,0f,300,234,300,234);
        float start=model.get("from").getAsFloat();
        int reading=model.get("reading").getAsInt(),n=model.get("notch").getAsInt();
        var time=net.minecraft.Util.getMillis();
        double t=Math.min(1,(time-shown)/390.);
        boolean cold=model.get("cold").getAsBoolean();
        double v=reading+(start-reading)*Math.cos(6.7*t)*Math.pow(1-t,3.8);
        var pose=g.pose();pose.pushPose();pose.translate(91,98,0);
        float angle=(float)(32*(v-3)+(cold?0:Math.sin(time*.021)*.66));
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angle));
        g.fill(-1,-33,2,9,0xff482835);g.fill(-1,-34,1,-2,0xffca3520);
        g.fill(-2,4,3,9,0xff29202a);
        pose.popPose();
        edge(g,86,93,11,11,3,0xff36232a);edge(g,88,95,7,7,2,0xffdc9344);
        g.fill(89,96,92,98,0xffffeca2);
        centre(g,91,115,(cold?"—":reading)+" / 6",reading==3?0xff8be1a6:0xffffb357,false);
        for(int i=0;i<6;i++)g.fill(72+i*7,134,77+i*7,137,i<n?0xff944220:0xffd7b78a);
        if(x>=23&&x<=161&&y>=42&&y<154)
            hover="Тяга   "+(cold?"—":reading)+" / 6    ·    норма 3\nЗаслонка   "+n+" / 6";
    }
    private void wheel(GuiGraphics g,int x,int y,int radius,float angle){
        var pose=g.pose();pose.pushPose();pose.translate(x,y,0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angle));
        g.blit(GEAR,-radius,-radius,2*radius,2*radius,0f,0f,192,192,192,192);
        pose.popPose();
    }
    private void pointer(GuiGraphics g,int x,int y,boolean forward,int light){
        for(int i=-4;i<=4;i++){
            int u=forward?Math.abs(i):-Math.abs(i);
            g.fill(x-u-1,y+i,x-u+1,y+i+1,light);
        }
        g.fill(forward?x-15:x,y-1,forward?x:x+15,y+1,light);
    }
    boolean hit(Part p,int x,int y){
        if(lathe&&p.button()&&p.x()==16&&x>=97&&x<304&&y>=78&&y<156)return true;
        if(fitting&&p.button()&&p.x()==265&&x>=266&&x<370&&y>=p.y()-2&&y<p.y()+p.h()+2)return true;
        return false;
    }
    void drive(GuiGraphics g,int x,int y){
        boolean target=model.get("target").getAsBoolean(),extra=model.get("idler").getAsBoolean();
        boolean hoverGear=x>=97&&x<304&&y>=78&&y<156;
        String note=model.get("note").getAsString();
        centre(g,200,45,"Метка на выходе   /   "+(target?"по часовой":"против часовой"),INK,false);
        g.blit(SLATE,20,60,360,98,0f,0f,720,196,720,196);
        long now=net.minecraft.Util.getMillis();
        float t=now%4800*.075f;
        boolean two=extra;
        int left=two?137:169,right=two?263:232;
        if(hoverGear)edge(g,108,76,184,68,6,0x35398986);
        wheel(g,left,109,36,t);
        if(two)wheel(g,200,109,36,15-t);
        wheel(g,right,109,36,two?t:15-t);
        pointer(g,left+8,69,true,0xfffecc79);
        pointer(g,right+(extra?8:-8),69,extra,0xffb6edd4);
        centre(g,68,98,"Вход",0xffffdf93,true);
        centre(g,68,112,"По часовой",CREAM,false);
        centre(g,332,94,"Выход",0xff9ee4c8,true);
        centre(g,332,110,two?"По часовой":"Против",CREAM,false);
        if(!two)centre(g,332,120,"часовой",CREAM,false);
        if(hoverGear)hover=extra?"Снять среднюю шестерню":"Поставить промежуточную шестерню";
        String copy=note.isBlank()?"Каждое зацепление меняет направление.":note;
        centre(g,200,167,ellipsis(copy,353),extra!=target&&note.startsWith("Крутится")?0xff963521:INK,false);
    }
    private final int[] thread=new int[3];
    private void tailoring(List<Part> parts){
        int choice=Math.clamp(model.get("option").getAsInt(),0,2);
        // Keep only a dye colour. The actual backpack and its contents never leave the server.
        String item="";
        for(var p:parts)if(p.kind().equals("fabric")){
            thread[Math.clamp((p.x()-58)/122,0,2)]=p.color();item=p.text();
        }
        parts.removeIf(p->p.kind().equals("fabric")||(!p.button()&&p.y()<168));
        for(int i=0;i<parts.size();i++){
            Part a=parts.get(i);
            if(a.button()&&a.y()==110){
                int n=(a.x()-19)/122;
                parts.set(i,a.at(265,65+n*25,101,20));
            }
        }
        int original=model.get("old").getAsInt();
        if(model.get("actual").getAsBoolean())parts.add(new Part(original<0?"icon":"fabric",57,74,45,45,item,"Рюкзак в руке",original,"",0,-1,""));
        parts.add(new Part("fabric",169,74,45,45,item,"Образец ткани",thread[choice],"",0,-1,""));
    }
    private void clothCorner(GuiGraphics g,int x,int y,int color){
        edge(g,x-1,y,16,19,2,0xff121e2c);
        edge(g,x,y,15,17,1,0xff000000|color);
        stitch(g,x+2,y+2,12,CREAM);stitch(g,x+2,y+14,12,CREAM);
        for(int i=1;i<5;i++)g.fill(x+15-i,y+i-1,x+15,y+i,0xffe6d3ac);
        g.fill(x+10,y-2,x+11,y+3,0xffb5c3c4);
        g.fill(x+9,y-2,x+12,y,0xffffba55);
    }
    void fit(GuiGraphics g,int x,int y){
        boolean actual=model.get("actual").getAsBoolean();
        int slots=model.get("slots").getAsInt(),used=model.get("filled").getAsInt();
        g.blit(CUTTING,20,41,360,115,0f,0f,720,231,720,231);
        centre(g,79,61,"Сейчас",CREAM,false);
        centre(g,191,61,"Примерка",CREAM,false);
        if(!actual)centre(g,79,94,"Нет рюкзака",CREAM,false);
        int old=model.get("old").getAsInt();
        if(actual)clothCorner(g,101,83,old<0?0x68351f:old);
        clothCorner(g,213,83,thread[Math.clamp(model.get("option").getAsInt(),0,2)]);
        pointer(g,143,96,true,GILT);
        String line=actual?"Занято "+used+(slots>0?" из "+slots:"")+"  ·  вещи на месте":"Возьми рюкзак в основную руку";
        centre(g,135,125,ellipsis(line,210),CREAM,false);
    }
    boolean swatch(GuiGraphics g,Part p,boolean hot,boolean disabled){
        if(!fitting||p.x()!=265)return false;
        int x=p.x()+5,y=p.y(),i=(y-65)/25;
        boolean selected=p.kind().equals("primary");
        int paint=0xff000000|thread[i];
        if(selected||hot)edge(g,x-4,y,p.w(),p.h(),2,selected?textile:0xffe6be84);
        edge(g,x+1,y+2,21,17,2,0xff633627);
        edge(g,x+1,y+1,21,17,2,paint);
        stitch(g,x+2,y+4,18,0xb0f9e3b2);
        g.drawString(font,p.text(),x+29,y+6,selected?CREAM:INK,false);
        if(selected)g.drawString(font,"✓",x+82,y+6,GILT,false);
        if(hot)hover="Примерить · бесплатно";
        return true;
    }
    void note(GuiGraphics g,Part p){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        if(!list){
            edge(g,x,y+1,w,h,2,0x33734222);
            edge(g,x,y,w,h,2,0x8afff6d4);
            g.fill(x+1,y+1,x+w-2,y+2,0x70ffffff);
            g.fill(x+2,y+1,x+4,y+h-1,band);
        }else if(p.key().equals("personal")){
            if(steel){
                g.fill(x,y+3,x+3,y+h-3,band);
                for(int i=1;i<4;i++)g.fill(x-1,y+i*7,x+4,y+i*7+2,0xfff0d091);
            }else{
                g.fill(x-1,y+2,x+3,y+h-4,band);
                g.fill(x+3,y+3,x+7,y+6,band);
            }
        }
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        if(swatch(g,p,hot,disabled))return;
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean primary=p.kind().equals("primary")||p.kind().equals("seal");
        boolean entry=x<0;
        boolean tab=list&&y==41;
        int label=INK;
        if(sack&&x==184){
            int c=p.text().equals("+")?0xff28564b:0xff90262c;
            if(disabled)c=p.text().isEmpty()?0xffddc99e:0xffa48155;
            edge(g,x+1,y+1,w-2,h,6,0xff724226);
            edge(g,x+1,y,w-2,h,6,hot?bright:c);
            edge(g,x+3,y+1,w-6,h-3,5,hot?0xfff9cd73:0xffefdcae);
            label=disabled?0xff715d44:hot?0xff451927:c;
        }else if(galley&&y==45){
            if(primary){
                edge(g,x,y,w,h,4,band);
                g.fill(x+5,y+1,x+w-5,y+2,0xff89b7b2);
                for(int q:new int[]{x+6,x+w-10})edge(g,q,y+h/2-2,4,4,1,GILT);
                label=CREAM;
            }else{
                if(hot)edge(g,x,y,w,h,4,0xffdfbd7e);
                g.fill(x+8,y+h-2,x+w-8,y+h,0xffcba167);
                label=band;
            }
        }else if(tab){
            if(primary||hot){
                edge(g,x,y+(primary?0:1),w,h,steel?3:1,primary?0xffeed09b:bright);
                g.fill(x+3,y+2,x+w-3,y+3,primary?0xffffedba:0x5affedca);
            }
            if(post){
                g.fill(x+5,y+h-3,x+w-5,y+h-2,primary?0xff862533:0xff66866b);
                if(primary)edge(g,x+w/2-4,y+h-5,8,5,2,0xff922927);
            }else if(dock){
                g.fill(x+3,y+h-3,x+w-3,y+h-2,primary?0xff863c24:0xff589892);
                if(primary)g.fill(x+w/2-5,y+h-5,x+w/2+5,y+h-2,0xffbf512f);
            }else if(boiler){
                g.fill(x+4,y+h-3,x+w-4,y+h-1,primary?0xff974322:0xff6d482f);
                if(primary)g.fill(x+w/2-3,y+h-6,x+w/2+3,y+h-3,0xffa25428);
            }else if(archive){
                g.fill(x+7,y-1,x+w-7,y+1,primary?0xffffefb8:0xff876b54);
                if(primary)g.fill(x+3,y+h-2,x+w-3,y+h,0xffeed09b);
            }else if(!steel){stitch(g,x+4,y+h-3,w-7,primary?0xff885234:0xffb09f7c);}
            label=disabled?0xff919697:primary?INK:CREAM;
        }else if(entry||primary&&!disabled){
            int base=entry?textile:band;
            edge(g,x,y+1,w,h,steel?3:4,0xff311f20);
            edge(g,x,y,w,h-1,steel?3:4,hot?bright:base);
            if(post){
                g.fill(x+5,y+1,x+w-5,y+2,0xffd78952);
                g.fill(x+4,y+h-4,x+w-4,y+h-3,0xff541d2a);
                for(int q:new int[]{x+5,x+w-8})edge(g,q,y+h/2-1,3,3,1,GILT);
            }else if(archive){
                g.fill(x+6,y+1,x+w-6,y+2,0xffbb875a);
                g.fill(x+6,y+h-4,x+w-6,y+h-3,0xff957454);
                for(int q:new int[]{x+4,x+w-8})edge(g,q,y+h/2-2,4,4,1,GILT);
            }else if(dock){
                g.fill(x+6,y+1,x+w-6,y+2,0xff8fbdac);
                for(int q:new int[]{x+6,x+w-10})edge(g,q,y+h/2-2,4,4,1,0xffdea356);
            }else if(steel||boiler){
                g.fill(x+3,y+1,x+w-3,y+2,hot?0xffffd783:boiler?0xffc47545:0xff699089);
                g.fill(x+2,y+h-3,x+w-2,y+h-1,0x86051319);
                for(int q:new int[]{x+5,x+w-8})g.fill(q,y+h/2-1,q+3,y+h/2+2,0xffcb9145);
            }else{
                stitch(g,x+4,y+2,w-8,0xc0e8b88b);stitch(g,x+4,y+h-4,w-8,0xaee8b88b);
            }
            label=hot?0xffffffda:entry?GILT:CREAM;
        }else{
            if(hot)edge(g,x,y+1,w,h-2,3,0xffddb373);
            else if(disabled)edge(g,x,y+2,w,h-4,3,0x247c6755);
            label=disabled?0xff796b5e:band;
            if(!disabled){
                int length=Math.min(w-8,font.width(p.text())+4);
                int l=x+w/2-length/2;
                if(boiler||steel||dock)g.fill(l,y+h-4,l+length,y+h-3,0x66834730);
                else stitch(g,l,y+h-4,length,0x896e3b39);
            }
        }
        String text=ellipsis(p.text(),w-(w<37?4:primary&&!tab?20:11));
        centre(g,x+w/2,y+(h-8)/2,text,label,entry);
        if(hot){
            String message=p.tip();
            if(message.isBlank()&&!text.equals(p.text()))message=p.text();
            if(!message.isBlank())hover=message;
        }
    }
}
