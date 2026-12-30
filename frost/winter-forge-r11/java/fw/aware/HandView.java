package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import java.io.IOException;
import java.nio.file.*;

/** Local framing only. No FOV change, key binding, server option, damage or reach modifier. */
public final class HandView {
    private static Path file(){
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("frosteye-weapon-view.txt");
    }
    private static int read(){
        try{
            Path f=file();
            if(Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)&&Files.size(f)<12){
                int v=Integer.parseInt(Files.readString(f).trim());
                if(v>=1&&v<=3)return v;
            }
        }catch(IOException|NumberFormatException ignored){}
        return 2;
    }
    private static int size=read();
    static int size(){return size;}
    static boolean choose(int next){
        if(next<1||next>3||next==size)return true;
        size=next;
        try{
            var dest=file();
            Files.createDirectories(dest.getParent());
            if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(dest,LinkOption.NOFOLLOW_LINKS))return false;
            var tmp=Files.createTempFile(dest.getParent(),"frosteye-weapon-view-",".tmp");
            try{
                Files.writeString(tmp,Integer.toString(next)+"\n");
                try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                catch(AtomicMoveNotSupportedException ignored){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}
            }finally{Files.deleteIfExists(tmp);}
            return true;
        }catch(IOException err){return false;}
    }
    static float depth(){return switch(size){case 1->.341f;case 2->.116f;default->0;};}
    static void shift(PoseStack pose,int side){
        float depth=depth();
        pose.translate(.41f*depth*side,-.41f*depth,-depth);
    }
    public static void gun(PoseStack pose,LocalPlayer p,BedrockGunModel gun,float dt){
        if(p==null||gun==null)return;
        var b=gun.getIndexBones();
        boolean shortGun=b.containsKey("winter_socket_2");
        if(!shortGun&&!b.containsKey("winter_socket_10")&&!b.containsKey("winter_socket_21"))return;
        var view=Minecraft.getInstance().getWindow();
        float narrow=Mth.clamp((1.72f-(float)view.getWidth()/Math.max(1,view.getHeight()))*.46f,0,.4f);
        float d=depth()*(shortGun?1.46f:1.97f)+narrow;
        if(d<=0)return;
        // Aiming and the attachment editor each have their own calibrated optical axis.
        float aim=IClientPlayerGunOperator.fromLocalPlayer(p).getClientAimingProgress(dt);
        float a=d*(1-WinterHands.ease(aim))*(1-WinterHands.ease(RefitTransform.getOpeningProgress()));
        if(a>0)pose.last().pose().translateLocal(-.35f*a,-.318f*a,a);
    }
}
