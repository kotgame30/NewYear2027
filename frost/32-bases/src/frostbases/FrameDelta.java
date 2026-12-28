package frostbases;

import java.util.Arrays;

/**
 * Lossless, one-step difference of two RGB565 pictures. Each bit covers
 * sixteen adjacent pixels. An empty difference is a live identical frame;
 * null asks the sender for a full report or rejects an incomplete update.
 * No positions, player identifiers or entity metadata are encoded here.
 */
final class FrameDelta {
    private static final int RUN=32;
    private static final byte[] SAME=new byte[0];

    private FrameDelta(){}

    static boolean valid(byte[] frame,int width){
        return width>=64 && width<=128 && width%16==0 && frame.length==width*width*9/8;
    }

    static byte[] encode(byte[] prev,byte[] frame){
        if(frame.length!=prev.length || frame.length==0 || frame.length%RUN!=0)return null;
        if(Arrays.equals(frame,prev))return SAME;
        int runs=frame.length/RUN,header=(runs+7)/8;
        var mask=new byte[header];
        int bytes=header;
        for(int i=0,offset=0;i<runs;i++,offset+=RUN){
            if(Arrays.equals(frame,offset,offset+RUN,prev,offset,offset+RUN))continue;
            mask[i>>3]|=(byte)(1<<(i&7));
            bytes+=RUN;
            // A pan, full lighting change or heavy motion is better
            // served by an independently decodable, compressed keyframe.
            if(bytes>=frame.length*3/4)return null;
        }
        byte[] delta=Arrays.copyOf(mask,bytes);
        for(int i=0,n=header;i<runs;i++)if((mask[i>>3]&(1<<(i&7)))!=0){
            System.arraycopy(frame,i*RUN,delta,n,RUN);
            n+=RUN;
        }
        return delta;
    }

    static byte[] decode(byte[] prev,byte[] delta){
        if(prev.length==0 || prev.length%RUN!=0)return null;
        if(delta.length==0)return prev;
        int runs=prev.length/RUN,header=(runs+7)/8;
        if(delta.length<=header || delta.length>=prev.length || (delta.length-header)%RUN!=0)return null;
        int tail=runs&7;
        if(tail!=0 && ((delta[header-1]&255)>>>tail)!=0)return null;
        int set=0;
        for(int i=0;i<header;i++)set+=Integer.bitCount(delta[i]&255);
        if(delta.length!=header+set*RUN)return null;
        // Never patch the previous image in place. It can still be on
        // the display, and print requests must see a complete capture.
        byte[] frame=prev.clone();
        for(int i=0,n=header;i<runs;i++)if((delta[i>>3]&(1<<(i&7)))!=0){
            System.arraycopy(delta,n,frame,i*RUN,RUN);
            n+=RUN;
        }
        return frame;
    }
}
