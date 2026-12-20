package fw.theatre;
public final class BossPhasesTest {
    private static void must(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var b=new BossPhases();
        must(b.phase()==1 && b.progress(84,84)==1 && b.progress(42,84)==.5f);
        must(b.drainFirst() && !b.drainFirst() && b.progress(1,84)==0);
        for(int i=0;i<11;i++)must(!b.tick() && b.phase()==1 && b.progress(1,84)==0);
        must(b.tick() && b.phase()==2 && b.progress(84,84)==1);
        must(!b.tick() && !b.drainFirst() && b.progress(0,84)==0);
        System.out.println("PASS BossPhases: 84+84, first empty 12 ticks, refill once, second empty");
    }
}
