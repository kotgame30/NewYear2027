import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.*;

/** Original, editable 16 px sprites. From the module root, java tools/SouvenirIcons.java */
public final class SouvenirIcons {
    static final String ink="#nNwWiItTgGrRbsSvVyYa";
    static final int[] colors={0x211c29,0x353048,0x59516c,0xe9d5af,0xfffae6,0x86c8c0,0xc0ebe1,
        0x15404a,0x266964,0xaa6531,0xf5bd4a,0x7d263a,0xd54739,0x5c312a,0x78859c,0xb7c9d4,
        0x174968,0x4275a0,0xF9D995,0xffdb63,0x4e272d};
    static void sprite(String id,String... rows)throws Exception{
        BufferedImage image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        if(rows.length!=16)throw new IllegalArgumentException(id);
        for(int y=0;y<16;y++){
            if(rows[y].length()!=16)throw new IllegalArgumentException(id+" "+y+" "+rows[y].length());
            for(int x=0;x<16;x++){
                char p=rows[y].charAt(x);
                if(p!='.')image.setRGB(x,y,0xff000000|colors[ink.indexOf(p)]);
            }
        }
        Path file=Path.of("resources/assets/frostmarket/textures/item/"+id+".png");
        Files.createDirectories(file.getParent());ImageIO.write(image,"PNG",file.toFile());
    }
    public static void main(String[] args)throws Exception{
        sprite("rainy_pack",
            ".......###......",
            "...###.#Gg####..",
            "...#Gg##YW#Gg#..",
            "...#yW#GgW#yW#..",
            "..##WW#yWWWwS##.",
            "..#WINwWWWwSNb#.",
            "..#RRrNSWNrrab#.",
            "..#RGRRnrRrrab#.",
            "..#RRRYRYrYGgb#.",
            "..#RRrYgrgggab#.",
            "..#RrRRRrrraab#.",
            "..#RWWWWWGggab#.",
            "..#rwSSSwwwNab#.",
            "..#GgGgggGGgg#..",
            "...##########...",
            "................");
        sprite("paper_case",
            "................",
            "......###.......",
            ".....#WwSN###...",
            ".....#wSNNwSN#..",
            "...##NNn#NnsN#..",
            "..#WN#######n##.",
            "..#wWwSsNnNnab#.",
            "..#RRRNNnnrrab#.",
            "..#RRRYRYrYGgb#.",
            "..#RrrYgrgggab#.",
            "..#NrRrrrraaab#.",
            "...#wwWwwGggab#.",
            "..#SwSNNSwsNab#.",
            "..#gGgggGgggg#..",
            "...##########...",
            "................");
        sprite("cigarette",
            "................",
            "............###.",
            "...........#swN#",
            "..........#WWSN#",
            ".........#WWSN#.",
            "........#WWSN#..",
            ".......#WWSN#...",
            "......#WWSN#....",
            ".....#WWSN#.....",
            "....#GWSN#......",
            "...#yGbN#.......",
            "..#GYgb#........",
            ".#yGgb#.........",
            ".#wgb#..........",
            "..###...........",
            "................");
        sprite("house_reserve",
            "......####......",
            ".....#wYGg#.....",
            ".....#RRRr#.....",
            "......#It#......",
            "......#ItR#.....",
            ".....#iITT#.....",
            "....#TIitTt#....",
            "...#iIttTtTt#...",
            "...#iTTYgGgt#...",
            "...#IwWRrWwg#...",
            "...#IWryGRwy#...",
            "...#iwRrrwwg#...",
            "...#iGgggTTt#...",
            "...#TiiTttTt#...",
            "....#TiiTtt#....",
            ".....######.....");
        if(args.length>0&&args[0].equals("pocket"))return;
        sprite("grand_box",
            "................",
            "...###....###...",
            "..#YgG#..#GYG#..",
            "..#G#yG##G#yg#..",
            "...#GgYYGygG#...",
            ".###gggGGggg###.",
            "#WRRRRYWyRRRRRr#",
            "#RrRrRgYGrRrRrr#",
            ".#rrrrbGgrrrra#.",
            ".#ITiTGWyTiiTt#.",
            ".#IiiTGYGiTTTt#.",
            ".#ITTTgGgTTTTt#.",
            ".#iTTtGygttttt#.",
            ".#TtttgGgttttn#.",
            "..############..",
            "................");
        sprite("claim_stamp",
            "......####......",
            ".....#gYyG#.....",
            "....#gYRrrb#....",
            "....#gRRrra#....",
            ".....#rRra#.....",
            "......#bg#......",
            "......#gb#......",
            ".....#YyGg#.....",
            "....#GgbbgG#....",
            "..##NSSSSssN##..",
            ".#SWWSSSSSSsss#.",
            ".#sNsnNsnNsnNn#.",
            ".#NRRrrRRrrRRn#.",
            "..#rrraaaaaaa#..",
            "...##########...",
            "................");
    }
}
