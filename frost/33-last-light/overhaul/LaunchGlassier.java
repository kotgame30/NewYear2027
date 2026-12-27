import java.net.*;
import java.util.*;
import java.security.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static java.nio.file.Files.*;

/** Launcher for a private copy already installed by stage.py + W11's installer. */
public class LaunchGlassier {
    static final String argsPath="libraries/net/neoforged/neoforge/21.1.268/win_args.txt";
    static final Path folder=Path.of("").toAbsolutePath().normalize();
    static final Path rt=folder.resolve("Server/runtime-return");
    static final Set<String> required=Set.of("server-ip=127.0.0.1","server-port=59313","online-mode=true",
            "enforce-secure-profile=true","level-name=Frost1211","enable-rcon=false","enable-query=false");
    static void need(boolean ok,String msg) {
        if(!ok)throw new IllegalStateException(msg);
    }
    static String hash(Path path)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        try(var in=new DigestInputStream(new java.io.BufferedInputStream(newInputStream(path)),digest)){
            in.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    static Path expected(String name)throws Exception{
        Path file=rt.resolve(name).normalize();
        need(file.startsWith(rt)&&file.toRealPath().equals(file),"Unexpected link or path "+file);
        return file;
    }
    static void check()throws Exception{
        need(Runtime.version().feature()==21&&"64".equals(System.getProperty("sun.arch.data.model")),"Use JDK 21 x64");
        need(isRegularFile(folder.resolve("D03-build.json"))&&isDirectory(rt),"Use the staged Glassier D03 folder");
        need(folder.toRealPath().equals(folder)&&rt.toRealPath().equals(rt),"Use a separate local folder");
        need(readString(expected("frost-1211.marker")).trim().equals("Frost1211"),"Expected W11 marker");
        need(readString(expected("Frost1211/fjord.campaign")).trim().equals("fjord-v1"),"Expected W11 campaign");
        need(isRegularFile(expected("Frost1211/level.dat"))&&!exists(rt.resolve("Frost1211/.lodge-only"))
                &&!exists(rt.resolve(".party-server")),"Expected prepared campaign world");
        Properties settings=new Properties();
        try(var reader=newBufferedReader(expected("server.properties"),StandardCharsets.UTF_8)){settings.load(reader);}
        for(String pair:required){
            String[] parts=pair.split("=",2);
            need(parts[1].equals(settings.getProperty(parts[0])),"Expected "+pair);
        }
        var eula=new Properties();
        try(var reader=newBufferedReader(expected("eula.txt"),StandardCharsets.UTF_8)){eula.load(reader);}
        need("true".equals(eula.getProperty("eula")),"W11 EULA not accepted");
        var locked=new HashSet<String>();
        for(String line:readAllLines(folder.resolve("D03-checksums.txt"))){
            String[] pair=line.split("  ",2);
            need(pair[1].equals(argsPath)||pair[1].matches("mods/[a-zA-Z0-9._+-]+[.]jar"),"Unexpected manifest entry");
            need(locked.add(pair[1])&&hash(expected(pair[1])).equals(pair[0]),"Changed file "+pair[1]);
        }
        need(locked.remove(argsPath)&&locked.size()==24&&locked.containsAll(List.of("mods/Nocturne.jar","mods/FrostLastLightDecor.jar")),"Expected 24 campaign mods");
        try(var mods=list(expected("mods"))){
            for(var f:mods.toList())if(f.toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                need(locked.remove("mods/"+f.getFileName()),"Unexpected mod "+f);
        }
        need(locked.isEmpty(),"Missing mods "+locked);
        try(var socket=new ServerSocket()){
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),59313));
        }
    }
    public static void main(String[] args)throws Exception{
        check();
        System.out.println("Glassier D03 | JDK 21 | 24 mods | 127.0.0.1:59313");
        if(args.length==1&&args[0].equalsIgnoreCase("--check"))return;
        need(args.length==0,"Start-Glassier.cmd [--check]");
        System.out.println("Type stop in this window to save and shut down.");
        var java=Path.of(System.getProperty("java.home"),"bin","java.exe");
        var game=new ProcessBuilder(java.toString(),"-Dfrost.lodge=false","-Dfrost.magpie=true","-Dfrost.snowTheatre=true",
            "-Dfrost.fjord=true","-Xms512m","-Xmx6g","-XX:ActiveProcessorCount=6","-Dfile.encoding=UTF-8",
            "-Dfrost.greenMerchant=true","-Dfrost.banya=true","-Dfrost.crowTower=true","-Dfrost.walrus=true",
            "-Dfrost.beaver=true","-Dfrost.expand5500=true","@"+argsPath,"nogui");
        System.exit(game.directory(rt.toFile()).inheritIO().start().waitFor());
    }
}
