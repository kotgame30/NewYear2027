package frostbases;

import java.util.Random;

/** Fictional 4 x 3 wind-up relay. Each turn rotates a brass track clockwise on the server. */
final class Relay {
    static final int E=1,S=2,W=4,N=8;
    static final int[] STEP={1,4,-1,-4};
    final int[] cells=new int[12];
    int moves;
    int lit;
    int turns;
    private static int adjacent(int i,int d) {
        if (d==0 && i%4==3 || d==2 && i%4==0) return -1;
        int j=i+STEP[d];
        return j>=0 && j<12?j:-1;
    }
    private static int rotate(int mask) { return (mask*2 & 15) | (mask>>3); }
    private boolean path(Random rng,int i,int visited) {
        if (i==11) {
            if (Integer.bitCount(visited)<8) return false;
            cells[11]|=E;
            return true;
        }
        int first=rng.nextInt(4);
        for (int k=0;k<4;k++) {
            int d=(first+k)%4;
            int j=adjacent(i,d);
            if (j<0 || (visited & (1<<j))!=0) continue;
            cells[j]=1<<((d+2)%4);
            if (path(rng,j,visited|(1<<j))) {
                cells[i]|=1<<d;
                return true;
            }
            cells[j]=0;
        }
        return false;
    }
    Relay(Random rng,boolean heavy,int extra) {
        for (int attempt=0;;attempt++) {
            java.util.Arrays.fill(cells,0);
            cells[0]=W;
            if (!path(rng,0,1)) throw new IllegalStateException("Incomplete relay");
            int needed=0;
            for (int i=0;i<12;i++) {
                if (cells[i]==0) { cells[i]=rng.nextBoolean()?3:5; }
                else {
                    int costs=rng.nextInt(cells[i]==5 || cells[i]==10 ? 2 : 4);
                    needed+=costs;
                    for (int k=0;k<costs;k++) cells[i]=rotate(rotate(rotate(cells[i])));
                    continue;
                }
                int spins=rng.nextInt(4);
                for (int j=0;j<spins;j++) cells[i]=rotate(cells[i]);
            }
            if (!connected() && (needed>=6 || attempt>=20)) {
                moves=needed+(heavy?3:6)+Math.clamp(extra,0,5);
                return;
            }
        }
    }
    boolean turn(int i) {
        if (i<0 || i>=12 || moves<=0) return false;
        cells[i]=rotate(cells[i]);
        moves--; turns++;
        return connected();
    }
    boolean connected() {
        lit=(cells[0]&W)==0?0:1;
        int pending=lit;
        while (pending!=0) {
            int i=Integer.numberOfTrailingZeros(pending);
            pending&=pending-1;
            for (int d=0;d<4;d++) {
                if ((cells[i]&(1<<d))==0) continue;
                int j=adjacent(i,d);
                if (j<0 || (lit&(1<<j))!=0 || (cells[j]&(1<<((d+2)%4)))==0) continue;
                lit|=1<<j;
                pending|=1<<j;
            }
        }
        return (lit & (1<<11))!=0 && (cells[11]&E)!=0;
    }
}
