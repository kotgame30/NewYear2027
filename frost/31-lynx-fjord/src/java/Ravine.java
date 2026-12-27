package trace;

import java.util.Random;
import net.minecraft.world.level.block.*;

/** A ledge grows only from existing masonry or rock. The air-only writer
 * deliberately leaves previous controls, surfaces, actors and inventories alone. */
final class Ravine {
    private final SignalWorks site;
    private static final Block[] STRATA={Blocks.DEEPSLATE,Blocks.COBBLED_DEEPSLATE,Blocks.TUFF,Blocks.DEEPSLATE,Blocks.ANDESITE};
    Ravine(SignalWorks site){this.site=site;}
    void build(){
        // D1. A break in the overhang frames the optional echo winch.
        ridge(4022,79,-175,-1,0,23,11,3307);
        // Unequal shores of the ambush, with a sheer drop below each first shelf.
        ridge(4097,96,-254,0,1,22,18,4841);
        ridge(4097,97,-232,0,-1,21,15,2591);
        ridge(4120,100,-251,-1,0,17,11,8491);
        // Narrower shoulders around D7 leave the south gate and wheel visible.
        ridge(4123,87,-196,1,0,19,10,7727);
        ridge(4149,87,-196,-1,0,18,10,4201);
        // D6. Finish the empty frame as a timber snow shed over the tracks.
        for(int x=4105;x<=4117;x++){
            for(int z=-241;z<=-237;z++){
                int y=99-Math.abs(z+239);
                if(z==-239)site.add(x,y,z,Fjord.parse("minecraft:spruce_log[axis=x]"));
                else site.add(x,y,z,Fjord.parse("minecraft:dark_oak_stairs[facing="+(z<-239?"south":"north")+"]"));
                if(z==-239||x%3==0)site.add(x,y+1,z,Blocks.SNOW);
                if((x==4106||x==4116)&&z!=-239)site.add(x,y-1,z,Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        for(int x:new int[]{4108,4114}){
            site.add(x,96,-239,Blocks.CHAIN);
            site.add(x,95,-239,Fjord.parse("minecraft:lantern[hanging=true]"));
        }
        for(int sign:new int[]{-1,1}){
            // Snow-dusted, buttressed jambs at A1.
            int x=3856+sign*6;
            for(int i=0;i<6;i++)site.add(x,124+i,-69,i==4?Blocks.WAXED_WEATHERED_CUT_COPPER:i==1?Blocks.CHISELED_DEEPSLATE:Blocks.DEEPSLATE_BRICKS);
            site.add(x,130,-69,Blocks.POLISHED_DEEPSLATE);
            site.add(x,131,-69,Blocks.SNOW);
        }
    }
    /** The south slope of B2 overtops the W11 parapet by two blocks. Keep
     * the five-wide roof stairs between the old fence lines entirely open.
     * Each wing steps back behind the old lanterns to retain their niches. */
    void rampart(){
        for(int i=-15;i<=15;i++){
            int d=Math.abs(i),x=3948+i;
            boolean post=d==3||d==6||d==12||d==15;
            int top=d<4?153:152;
            if(d>=3){
                for(int y=146;y<=top;y++){
                    Block front=y==148?Blocks.POLISHED_DEEPSLATE:
                        y==151?Blocks.WAXED_WEATHERED_CUT_COPPER:
                        post?Blocks.SPRUCE_LOG:y<149?Blocks.DEEPSLATE_BRICKS:Blocks.DARK_OAK_PLANKS;
                    site.add(x,y,-180,front);
                    if(y<=148||post)site.add(x,y,-179,y<148?Blocks.DEEPSLATE_BRICKS:
                        y==148?Blocks.CHISELED_DEEPSLATE:Blocks.STRIPPED_SPRUCE_LOG);
                }
                if(d!=3&&post)site.add(x,top+1,-180,Blocks.WAXED_WEATHERED_CUT_COPPER);
            }else{
                site.add(x,150,-180,Fjord.parse("minecraft:spruce_log[axis=x]"));
                site.add(x,151,-180,Blocks.WAXED_WEATHERED_CUT_COPPER);
                site.add(x,152,-180,Blocks.DARK_OAK_PLANKS);
                site.add(x,153,-180,Fjord.parse("minecraft:spruce_log[axis=x]"));
            }
            site.add(x,top+1+(d!=3&&post?1:0),-180,Blocks.SNOW);
        }
        // Reinforced cheeks along the rising sides. Stop before the east turn.
        for(int side:new int[]{-1,1})for(int n=0;n<9;n++){
            int x=3948+side*4,z=-179+n,h=152+n/4;
            for(int y=145;y<=h;y++){
                Block mat=n%4==0?Blocks.SPRUCE_LOG:y<h-2?Blocks.DEEPSLATE_BRICKS:Blocks.SPRUCE_PLANKS;
                site.add(x,y,z,mat);
            }
            site.add(x,h+1,z,Blocks.SNOW);
        }
    }
    /** West patrol gallery. Existing spruce railing is the sill, and only
     * the unwalkable sides are closed. The opening to B7 is left untouched. */
    void gallery(){
        // B2 sits in an open cut. High returns stop a drop from the ridge.
        // Leave the central seven-block lanes open under both lintels.
        for(int side:new int[]{-1,1}){
            int x=3948+side*15;
            for(int z=-196;z<=-180;z++){
                boolean through=z>=-195&&z<=-189;
                pane(x,z,through?151:146,155,z%4==0,true);
                if(through)site.add(x,150,z,Fjord.parse("minecraft:spruce_log[axis=z]"));
            }
        }
        // Avalanche rake across the narrow break in the northern ridge.
        // Leave the spruce crowns and snow above the archery targets visible.
        for(int x=3943;x<=3954;x++){
            boolean pile=x==3943||x==3947||x==3950||x==3954;
            for(int y=152;y<=157;y++){
                if(y==157)site.add(x,y,-205,Fjord.parse("minecraft:spruce_log[axis=x]"));
                else if(pile)site.add(x,y,-205,y==156?Blocks.WAXED_WEATHERED_CUT_COPPER:Blocks.SPRUCE_LOG);
                else site.add(x,y,-205,Fjord.parse("minecraft:iron_bars[east=true,west=true]"));
            }
            site.add(x,158,-205,pile?Blocks.SPRUCE_LOG:Blocks.SNOW);
            if(pile)site.add(x,159,-205,Blocks.SNOW);
        }
        // The outermost slopes run behind the houses, down to a ledge at 151.
        for(int x:new int[]{3943,3954})for(int z=-204;z<=-203;z++)
            pane(x,z,150,157,z!=-203,true);
        // Frame at the B4 end of the roof walk. Both roof grilles use the
        // signal release and cannot occlude the first step once it opens.
        for(int x=3981;x<=3987;x++){
            site.add(x,150,-153,Fjord.parse("minecraft:spruce_log[axis=x]"));
            site.add(x,151,-153,Blocks.WAXED_WEATHERED_CUT_COPPER);
            site.add(x,152,-153,Blocks.SNOW);
        }
        for(int x:new int[]{3981,3987})for(int z=-159;z<=-153;z++)
            pane(x,z,146,151,z==-153||z==-159,true);
        // B2 to B5. On the warehouse side the same drift overtops the
        // old plinth. The sealed sill stays on the unwalkable exterior row.
        for(int x=3964;x<=3984;x++){
            boolean upright=(x-3964)%5==0;
            pane(x,-188,145,154,upright,false);
            pane(x,-196,145,154,upright,false);
            if(!upright||x==3964)continue;
            for(int z=-195;z<=-189;z++)site.add(x,152,z,Fjord.parse("minecraft:spruce_log[axis=z]"));
            site.add(x,151,-192,Blocks.CHAIN);
            site.add(x,150,-192,Fjord.parse("minecraft:lantern[hanging=true]"));
        }
        // The D1 ravine cut out nineteen cells of the eastern curb of the
        // B4 bridge. Mirror the surviving ends. Keep the view of the gorge.
        for(int z=-173;z<=-155;z++){
            for(int y=141;y<=143;y++)site.add(4002,y,z,Blocks.DEEPSLATE_BRICKS);
            for(int y=144;y<=145;y++)site.add(4002,y,z,Fjord.parse("minecraft:spruce_fence[north=true,south=true]"));
        }
        // Wind screens stand outside the B5 exit and flank the short
        // approach to the portcullis. Leave the counterweight unobstructed.
        for(int z=-210;z<=-206;z++){
            boolean frame=z==-210||z==-206;
            for(int x:new int[]{3994,4002})pane(x,z,146,152,frame,true);
            if(frame)for(int x=3995;x<4002;x++){
                site.add(x,152,z,Fjord.parse("minecraft:spruce_log[axis=x]"));
                site.add(x,153,z,Blocks.SNOW);
            }
        }
        // Snow shelter over the B7 stair. Reuse its original railings.
        for(int x=3923;x<=3932;x++){
            for(int z=-189;z<=-184;z++){
                site.add(x,151,z,z==-189?Fjord.parse("minecraft:spruce_log[axis=x]"):
                    Blocks.DARK_OAK_PLANKS.defaultBlockState());
                site.add(x,152,z,Blocks.SNOW);
                if((x==3923||x==3929)&&z==-188)for(int y=146;y<=150;y++)
                    site.add(x,y,z,Blocks.SPRUCE_LOG);
            }
        }
        for(int z=-193;z<=-174;z++){
            int wing=z+193;
            pane(3911,z,144,152,wing%5==0||z>=-175,true);
            if(z>=-188)pane(3919,z,144,152,wing%5==0||z>=-175,true);
            if(z<=-188||wing%5!=0)continue;
            for(int x=3912;x<3919;x++)site.add(x,151,z,Fjord.parse("minecraft:spruce_log[axis=x]"));
            site.add(3915,150,z,Blocks.CHAIN);
            site.add(3915,149,z,Fjord.parse("minecraft:lantern[hanging=true]"));
        }
        // Chamfer at the junction with the northern cliff, not a way through.
        for(int x=3912;x<=3914;x++)pane(x,-193-(x-3912),144,152,true,false);
        for(int x=3915;x<=3924;x++)pane(x,-196,145,153,x%4==0,false);
        for(int x=3919;x<=3923;x++)pane(x,-188,145,153,x%4==0,false);
    }
    private void pane(int x,int z,int low,int high,boolean support,boolean along){
        for(int y=low;y<=high;y++){
            if(y==high)site.add(x,y,z,Fjord.parse("minecraft:spruce_log[axis="+(along?"z":"x")+"]"));
            else if(support)site.add(x,y,z,y==high-2?Blocks.WAXED_WEATHERED_CUT_COPPER:Blocks.SPRUCE_LOG);
            else if(y>=high-4&&y<high-1)site.add(x,y,z,Fjord.parse("minecraft:iron_bars["+
                    (along?"north=true,south=true":"east=true,west=true")+"]"));
            else site.add(x,y,z,y==high-1?Blocks.SPRUCE_PLANKS:y==high-5?Blocks.POLISHED_DEEPSLATE:Blocks.DEEPSLATE_BRICKS);
        }
        site.add(x,high+1,z,Blocks.SNOW);
    }
    private void ridge(int x,int y,int z,int dx,int dz,int length,int height,int seed){
        var rng=new Random(seed);
        for(int j=0;j<height-2;j+=3+rng.nextInt(3)){
            int top=y+j+2;
            for(int u=0;u<length;){
                int width=1+rng.nextInt(4);
                int depth=rng.nextInt(4);
                int h=top+rng.nextInt(3)-1;
                boolean glacier=rng.nextInt(6)==0;
                for(int i=u;i<Math.min(length,u+width);i++){
                    int ax=x+i*Math.abs(dz),az=z+i*Math.abs(dx);
                    if(!site.rock(ax,h,az))continue;
                    int d=depth+(rng.nextInt(3)==0?1:0);
                    for(int t=1;t<=d;t++){
                        int tx=ax+dx*t,tz=az+dz*t;
                        for(int k=0;k<=d-t;k++){
                            var block=glacier&&t==d?Blocks.PACKED_ICE:STRATA[rng.nextInt(STRATA.length)];
                            site.add(tx,h-k,tz,block);
                        }
                        if(t==d&&glacier)for(int drop=1;drop<=1+rng.nextInt(3);drop++)
                            site.add(tx,h-drop,tz,drop==1?Blocks.BLUE_ICE:Blocks.PACKED_ICE);
                        site.add(tx,h+1,tz,rng.nextInt(4)==0?Blocks.SNOW_BLOCK:Blocks.SNOW);
                    }
                }
                u+=width;
            }
        }
    }
}
