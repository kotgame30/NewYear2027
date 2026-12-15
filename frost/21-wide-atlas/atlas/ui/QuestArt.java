package northatlas;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class QuestArt {
    private static final ResourceLocation PORTRAITS=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/quest_portraits.png");
    private static final ResourceLocation QUESTS=ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/quest_illustrations.png");
    private static final int PW=1024, PH=1536, QW=1774, QH=887;
    private static ResourceLocation gui(String name){return ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/"+name+".png");}
    private static final ResourceLocation SABLE=gui("sable_portrait"), SABLE_MAP=gui("sable_map"),
        SABLE_SEAM=gui("sable_quest_seam"), SABLE_HAUL=gui("sable_quest_haul");
    private QuestArt(){}
    static void mapSable(GuiGraphics g,int x,int y,int width,int height){tile(g,SABLE_MAP,0,1,1,1,1024,1024,x,y,width,height);}
    static void portrait(GuiGraphics g,int npc,int x,int y,int width,int height){
        if(npc==5){tile(g,SABLE,0,1,1,1,1024,1024,x,y,width,height);return;}
        tile(g,PORTRAITS,npc,5,2,3,PW,PH,x,y,width,height);
    }
    static void quest(GuiGraphics g,int quest,int x,int y,int width,int height){
        if(quest==8||quest==9){tile(g,quest==8?SABLE_SEAM:SABLE_HAUL,0,1,1,1,1024,1024,x,y,width,height);return;}
        tile(g,QUESTS,quest,8,4,2,QW,QH,x,y,width,height);
    }
    private static final ResourceLocation[] SCENES={
        sceneId("grinch"),sceneId("yeti"),sceneId("crow"),sceneId("walrus"),sceneId("beaver"),sceneId("sable")
    };
    private static ResourceLocation sceneId(String name){
        return ResourceLocation.fromNamespaceAndPath("frostwar","textures/gui/dossier/"+name+".png");
    }
    static void scene(GuiGraphics g,int npc,int x,int y,int width,int height){
        if(npc<0||npc>=SCENES.length)return;
        tile(g,SCENES[npc],0,1,1,1,1774,887,x,y,width,height);
    }
    private static void tile(GuiGraphics g,ResourceLocation id,int n,int count,int cols,int rows,int tw,int th,int x,int y,int w,int h){
        if(n<0||n>=count||w<1||h<1)return;
        int col=n%cols,row=n/cols;
        int ix=col*tw/cols+3,iy=row*th/rows+3;
        int iw=(col+1)*tw/cols-3-ix,ih=(row+1)*th/rows-3-iy;
        // Center-crop to the frame instead of stretching square character art.
        int cropW=Math.min(iw,Math.max(1,(int)Math.round(ih*w/(double)h)));
        int cropH=Math.min(ih,Math.max(1,(int)Math.round(iw*h/(double)w)));
        float u=ix+(iw-cropW)*.5f,v=iy+(ih-cropH)*.5f;
        g.blit(id,x,y,w,h,u,v,cropW,cropH,tw,th);
    }
}
