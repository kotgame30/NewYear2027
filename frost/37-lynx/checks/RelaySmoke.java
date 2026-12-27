package trace;
public final class RelaySmoke {
    public static void main(String[] args){
        for(int round=1;round<100;round++){
            int successes=0;
            for(int code=0;code<16;code++){
                int progress=0;
                for(int i=0;i<4;i++)progress=SignalWorks.step(round,progress,(code>>i&1)*2-1);
                if(progress==4)successes++;
            }
            assert successes==1;
        }
        assert SignalWorks.pulse(1,0)==-1 && SignalWorks.pulse(1,1)==1;
        assert SignalWorks.exposed(4048,102,-244);
        assert !SignalWorks.exposed(4048,75,-244);
        assert !SignalWorks.exposed(4107,92,-243);
        assert !SignalWorks.exposed(4048,101,-186);
        System.out.println("PASS: D1 signal sequence, 99 runs, no spill from D5 onto lower paths");
    }
}
