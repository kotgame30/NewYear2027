package fw.theatre;

/** Time in game ticks vs the actual samples of the delivered Ragling rig. */
public final class CompressionTest {
    private static void same(double a,double b){
        if(Math.abs(a-b)>.00001)throw new AssertionError(a+" != "+b);
    }
    public static void main(String[] args){
        int steps=0,locks=0,hits=0;
        int finish=RagRules.DONE+RagRules.LOAD;
        for(int tick=0;tick<=finish;tick++){
            int age=RagRules.frame(tick);
            float pose=RagRules.pose(tick);
            if(age==RagRules.LOCK){locks++;same(tick,5);same(pose,5);}
            if(RagRules.moves(age)){
                steps++;
                same(tick,8+steps);
                same(pose,age);
            }
            if(RagRules.contact(age)){
                hits++;
                same(tick,RagRules.IMPACT);
                same(tick,14);same(pose/16,.75);
            }
            if(tick>5&&tick<9){
                var s=AttackStrideRules.plan(AttackStrideRules.Move.POUNCE,age,5,12,20,-1,0,1,0,1);
                same(s.x(),0);same(s.z(),0);
            }
        }
        same(steps,6);same(locks,1);same(hits,1);
        same(RagRules.pose(finish)/16,1.25);
        same(finish-RagRules.IMPACT,8);
        same(RagRules.IMPACT-RagRules.LOCK,9);
        float prev=0;
        for(int i=1;i<=finish*64;i++){
            float pos=RagRules.pose(i/64f);
            float rate=(pos-prev)*64;
            if(rate<.249f||rate>1.001f)throw new AssertionError("Discontinuous "+i+" rate "+rate);
            prev=pos;
        }
        System.out.println("PASS crouch lock 5, release 9, impact 14, six steps, 1408 continuous poses");
    }
}
