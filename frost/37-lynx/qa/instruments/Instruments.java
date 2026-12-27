package trace;
import fw.trials.Rotation;

/** Read the actual transition tables from the release JAR, without a world. */
public final class Instruments {
    public static void main(String[] args) {
        for(int s=0;s<8;s++){
            System.out.printf("pressure %d %d %d %d%n",s,Headworks.rotate(s,-1),Headworks.rotate(s,0),Headworks.rotate(s,1));
        }
        for(int s=-3;s<=3;s++){
            System.out.printf("balance %d %d %d%n",s,Counterpoise.step(s,-1),Counterpoise.step(s,1));
        }
        for(int r=1;r<=4;r++){
            System.out.printf("round %d %d %d%n",r,Rotation.pressure(r),Rotation.offset(r));
            for(int s=0;s<4;s++){
                int lamp=SignalWorks.pulse(r,s);
                int a=SignalWorks.step(r,s,-1),b=SignalWorks.step(r,s,1);
                System.out.printf("echo %d %d %d %d %d%n",r,s,lamp,a,b);
            }
        }
    }
}
