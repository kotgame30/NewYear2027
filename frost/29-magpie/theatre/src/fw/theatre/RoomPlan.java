package fw.theatre;

import java.util.List;

/** Immutable encounter score. Positions are offsets from the middle floor tile, never world positions. */
final class RoomPlan {
    enum Type {
        RAG("Лоскутник"), THREAD("Катушечник"), PROMPT("Суфлёр"),
        CURTAIN("Занавесник"), JUMPER("Прыгун"), GUARD("Сторож");
        final String name;
        Type(String name){this.name=name;}
        boolean elite(){return this==JUMPER || this==GUARD;}
    }
    record Part(Type type,int delay,int left,int back) {}
    static List<Part> formation(String kind){
        return switch(kind){
            case "rag" -> List.of(new Part(Type.RAG,0,-1,-1),new Part(Type.RAG,9,1,-1),new Part(Type.RAG,18,0,1));
            case "thread" -> List.of(new Part(Type.THREAD,0,0,-1));
            case "prompt" -> List.of(new Part(Type.PROMPT,0,0,-1));
            case "curtain" -> List.of(new Part(Type.CURTAIN,0,1,-1));
            case "duet" -> List.of(new Part(Type.THREAD,0,-1,-1),new Part(Type.PROMPT,15,1,-1));
            case "jumper" -> List.of(new Part(Type.JUMPER,0,-1,-1));
            case "guard" -> List.of(new Part(Type.GUARD,0,1,-1));
            default -> throw new IllegalArgumentException("Invalid theatre cast: "+kind);
        };
    }
    static String hint(String kind){
        return switch(kind){
            case "rag" -> "Лоскутники · шаг вбок перед прыжком. В упор берегись когтей.";
            case "thread" -> "Катушечник · отойди вбок, когда нить натянется.";
            case "prompt" -> "Суфлёр · обойди рупор, пока он набирает воздух.";
            case "curtain" -> "Занавесник · отступи при замахе, бей по открытым стежкам.";
            case "duet" -> "Суфлёр и нить · не стой на одной линии с обоими.";
            case "jumper" -> "Прыгун · уклонись от выпада и бей на посадке.";
            case "guard" -> "Сторож · выйди из круга и бей после удара.";
            default -> throw new IllegalArgumentException(kind);
        };
    }
    private final int rx,rz;
    RoomPlan(int rx,int rz){
        if(rx<2||rz<2||rx>40||rz>40)throw new IllegalArgumentException("Room radius: "+rx+"/"+rz);
        this.rx=rx;this.rz=rz;
    }
    boolean contains(double x,double y,double z){
        return y>=-.18 && y<2.8 && Math.abs(x)<rx+.5 && Math.abs(z)<rz+.5;
    }
    boolean fits(double x,double z,double margin){
        return Math.abs(x)+margin<rx+.5 && Math.abs(z)+margin<rz+.5;
    }
    double dx(double x,double amount,double margin){
        return Math.clamp(x+amount,-rx-.5+margin,rx+.5-margin)-x;
    }
    double dz(double z,double amount,double margin){
        return Math.clamp(z+amount,-rz-.5+margin,rz+.5-margin)-z;
    }
}
