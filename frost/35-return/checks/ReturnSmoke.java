package fw.trials;

import java.util.*;

public class ReturnSmoke {
    public static void main(String[] args){
        long now=2_000_000;
        int n=60;
        for(var d:Dungeon.values()){
            assert d.delay()==n*60_000L;
            n+=15;
            var r=new Round();
            assert !r.mayTurn(now,false);
            assert r.close(now+d.delay())&&!r.close(1)&&r.number==1;
            assert r.seconds(now)==d.minutes*60;
            for(int i=0;i<300;i++)assert !r.mayTurn(now+d.delay()-1,false);
            assert r.seconds(now+d.delay()-1)==1;
            assert r.mayTurn(now+d.delay(),false);
            assert !r.mayTurn(Long.MAX_VALUE,true);
            for(int i=1;i<200;i++)assert !r.mayTurn(Long.MAX_VALUE,false);
            assert !r.mayTurn(Long.MAX_VALUE,true);
            for(int i=1;i<200;i++)assert !r.mayTurn(Long.MAX_VALUE,false);
            assert r.mayTurn(now+d.delay(),false);
            r.reopen();
            assert r.number==2&&!r.closed()&&r.seconds(now)==0;
            assert !r.mayTurn(Long.MAX_VALUE,false);
            try{r.reopen();throw new AssertionError();}catch(IllegalStateException expected){}
        }
        // A nearby idle body, illegal observer and a trivial hit must not siphon a share.
        UUID first=new UUID(0,1),equal=new UUID(0,2),helper=new UUID(0,3),
            last=new UUID(0,4),idle=new UUID(0,5),tag=new UUID(0,6),out=new UUID(0,7);
        var p=new Participation();
        p.hit(first,20,1);p.hit(first,10,2);p.hit(equal,30,3);
        p.hit(idle,Float.NaN,4);p.hit(idle,0,4);p.hit(idle,Float.POSITIVE_INFINITY,4);
        for(int i=0;i<20;i++)p.assist(helper,6);
        p.hit(tag,2.9f,8);p.hit(out,60,8);p.hit(last,1,9);p.present(idle,10);
        var normal=List.of(first,equal,helper,last);
        assert p.rank(last,10,id->!id.equals(out),id->false).equals(normal);
        p.present(first,30);
        assert p.rank(last,430,id->id.equals(last),id->true).equals(List.of(first,last));
        assert p.rank(last,431,id->id.equals(last),id->true).equals(List.of(last));
        assert p.rank(last,431,id->false,id->false).isEmpty();
        var solo=new Participation();
        assert solo.rank(last,40,id->true,id->false).equals(List.of(last));
        solo.hit(helper,3,41);
        assert solo.rank(last,42,id->true,id->false).equals(List.of(helper,last));
        var page=new RunLedger.Page();
        page.clears=1;
        assert Spoils.draw(page,false)==3&&Spoils.draw(page,true)==2;
        page.learned=true; // Already studied a gift. Still entitled to find a copy.
        page.clears++;
        assert Spoils.draw(page,false)==2&&Spoils.draw(page,true)==1;
        page.clears++;
        assert Spoils.draw(page,false)==1;
        page.edition=first;
        assert Spoils.draw(page,false)==0;
        page.spent=true;
        assert Spoils.draw(page,true)==0; // Giving it away doesn't mint a replacement.
        for(int post=0;post<250;post++){
            assert !Rotation.change(1,post);
            int replacements=0;
            for(int run=2;run<=6;run++)if(Rotation.change(run,post))replacements++;
            assert replacements==1;
        }
    }
}
