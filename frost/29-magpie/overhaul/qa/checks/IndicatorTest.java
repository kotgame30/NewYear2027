package fw.theatre;

public final class IndicatorTest {
    private static void must(boolean value){
        if(!value)throw new AssertionError();
    }
    static int[] floor(int step){
        int[] f=new int[22];
        f[0]=2;
        if(step>0)f[(step+1)/2]=step%2==0?2:1;
        return f;
    }
    private static int read(int[] f){
        return LiftIndicator.deck(y->f[y+19]);
    }
    public static void main(String[] args){
        for(int i=0;i<=42;i++){
            int[] f=floor(i);
            must(read(f)==i);
            for(int j=0;j<f.length;j++){
                int old=f[j];f[j]=-1;
                must(read(f)<0);f[j]=old;
                if(j>0&&i>0&&old==0){
                    f[j]=1;must(read(f)<0);f[j]=0;
                }
            }
        }
        LiftIndicator dial=new LiftIndicator();
        int n=0;
        for(int dir:new int[]{1,-1}){
            double t=0;
            int start=dir==1?0:42;
            double prior=dial.sample(start,t);
            must(prior==start);
            for(int i=1;i<=42;i++){
                for(int h=0;h<36;h++){
                    t=3*i+h/12.;
                    int step=start+dir*i;
                    double z=dial.sample(step,t);
                    must(z>=0&&z<=42&&Math.abs(z-step)<=1.00001);
                    must(dir*(z-prior)>=-1.e-6&&Math.abs(z-prior)<=.028);
                    must(dial.sample(step,t)==z);
                    prior=z;n++;
                }
            }
            must(dial.sample(42-start,t+3)==42-start);
            must(dial.sample(-1,t+4)<0);
            must(dial.sample(18,t+5)==18);
            must(dial.sample(start,t+100)==start);
        }
        System.out.println("PASS 43 lift positions, invalid bases and double rows, "+n+" bidirectional pointer samples");
    }
}
