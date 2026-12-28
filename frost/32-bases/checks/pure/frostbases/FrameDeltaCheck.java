package frostbases;

import java.util.Arrays;
import java.util.Random;

/** Run with javac and the single FrameDelta source. No game or saves. */
public final class FrameDeltaCheck {
    private static void expect(boolean good){
        if(!good)throw new AssertionError();
    }
    public static void main(String[] args){
        var rng=new Random(19);
        int count=0;
        for(int w=64;w<=128;w+=16){
            byte[] old=new byte[w*w*9/8];
            rng.nextBytes(old);
            byte[] copy=old.clone();
            expect(FrameDelta.valid(old,w) && !FrameDelta.valid(old,w+1));
            expect(FrameDelta.encode(old,old).length==0);
            expect(FrameDelta.decode(old,new byte[0])==old);
            byte[] full=old.clone();
            for(int i=0;i<full.length;i+=32)full[i]^=31;
            expect(FrameDelta.encode(old,full)==null);
            for(int trial=0;trial<48;trial++){
                var next=old.clone();
                int at=trial==0?0:trial==1?old.length-1:rng.nextInt(old.length);
                next[at]^=127;
                for(int n=0;n<trial;n++)next[rng.nextInt(old.length)]^=(byte)rng.nextInt(256);
                var delta=FrameDelta.encode(old,next);
                expect(delta!=null && delta.length!=0);
                expect(Arrays.equals(next,FrameDelta.decode(old,delta)));
                expect(Arrays.equals(copy,old));
                expect(FrameDelta.decode(old,Arrays.copyOf(delta,delta.length-1))==null);
                expect(FrameDelta.decode(old,Arrays.copyOf(delta,delta.length+32))==null);
                if((old.length/32&7)!=0){
                    delta[old.length/32>>3]|=(byte)128;
                    expect(FrameDelta.decode(old,delta)==null);
                }
                count++;
            }
        }
        System.out.println("RGB565 checks passed: "+count+" sparse changes, five sizes, still and full frames");
    }
}
