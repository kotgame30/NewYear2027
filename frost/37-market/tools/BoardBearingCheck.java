package fw.market;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Compile with BoardBearing.java on Java 21. Optional input is the world's
 * exported current.tsv. No world library, profile or fixed coordinates. */
public final class BoardBearingCheck {
    private static final List<String> HOMES=List.of("grinch","sable","beaver","crow","yeti","walrus");
    private record Point(int x,int z){}
    private static double distance(double heading,int dx,int dz){
        double rad=Math.toRadians(heading);
        return Math.abs(Math.cos(rad)*dx+Math.sin(rad)*dz);
    }
    private static double oldAngle(int dx,int dz){
        int tick=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*32/Math.PI),64);
        return tick*5.625;
    }
    private static void require(boolean valid,String message){
        if(!valid)throw new AssertionError(message);
    }
    private static void check(int dx,int dz,String label){
        var b=BoardBearing.to(dx,dz);
        // Independent formula, measured from the east axis.
        double expected=Math.toDegrees(Math.atan2(dz,dx))+90;
        double before=oldAngle(dx,dz);
        double after=Double.parseDouble(Double.toString(b.degrees()));
        double error=Math.abs(Math.IEEEremainder(after-expected,360));
        require(error<1e-10,"direction "+label);
        for(double origin:new double[]{-179,180,359,0,719,-1800}){
            require(b.swing(origin,0)==BoardBearing.wrap(origin),"start");
            require(b.swing(origin,650)==after&&b.swing(origin,5000)==after,"drift");
            double previous=b.swing(origin,0);
            for(int t=8;t<=652;t+=8){
                double a=b.swing(origin,t);
                require(Math.abs(Math.IEEEremainder(a-previous,360))<12,"jump");
                previous=a;
            }
        }
        // The last float boundary is the GPU quaternion and the player's yaw.
        // Test the local vector (0,-1) through JOML's rotation formula.
        double half=Math.toRadians(after)*.5;
        float z=(float)Math.sin(half),w=(float)Math.cos(half);
        double gui=Math.toDegrees(Math.atan2(2*z*w,w*w-z*z));
        float yaw=(float)Math.IEEEremainder(expected-180,360);
        require(Math.abs(b.error(yaw))<.000008,"look "+label);
        require(b.error(yaw-.03f)>0&&b.error(yaw+.03f)<0,"turn direction");
        require(Math.abs(Math.IEEEremainder(gui-expected,360))<.000012,"gui precision");
        if(label!=null){
            System.out.printf(Locale.ROOT,
                "%-8s %8.2f  %11.7f %10.7f  %9.2g %9.2g  %10.7f %10.7f%n",
                label,Math.hypot(dx,dz),Math.abs(Math.IEEEremainder(before-expected,360)),
                distance(before,dx,dz),error,distance(after,dx,dz),
                Math.abs(Math.IEEEremainder(gui-expected,360)),distance(gui,dx,dz));
        }
    }
    public static void main(String[] args)throws Exception{
        int cases=0;
        for(int dx=-32;dx<=32;dx++)for(int dz=-32;dz<=32;dz++){
            if(dx==0&&dz==0)continue;
            check(dx,dz,null);cases++;
        }
        require(BoardBearing.to(0,-1).wind()==0&&BoardBearing.to(1,0).wind()==2
            &&BoardBearing.to(0,1).wind()==4&&BoardBearing.to(-1,0).wind()==6,"cardinals");
        require(BoardBearing.look(0)==-180&&BoardBearing.look(-90)==90
            &&BoardBearing.look(180)==0&&BoardBearing.look(90)==-90,"yaw");
        require(Math.abs(BoardBearing.to(-1,-1000).swing(359,18))<1.1,"short arc");
        System.out.println("OK "+cases+" bearings, yaw, short arcs, endpoint and float precision");
        if(args.length==0)return;
        var sites=new HashMap<String,Point>();
        for(String row:Files.readAllLines(Path.of(args[0]))){
            String l=row.replace("\uFEFF","").split("#",-1)[0].strip();
            if(l.isEmpty())continue;
            var f=l.split("\\s+");
            if(!f[0].equals("board")&&!HOMES.contains(f[0]))continue;
            require("minecraft:overworld".equals(f[1])&&!"off".equals(f[6]),"inactive "+f[0]);
            var p=new Point(Integer.parseInt(f[2]),Integer.parseInt(f[4]));
            require(sites.put(f[0],p)==null,"duplicate "+f[0]);
        }
        require(sites.size()==7,"need board and six registered workshops");
        var origin=sites.get("board");
        System.out.println("site      distance   old(deg)    old(m)     now(deg)   now(m)    GUI(deg)     GUI(m)");
        for(String id:HOMES){
            var p=sites.get(id);
            check(p.x-origin.x,p.z-origin.z,id);
        }
    }
}
