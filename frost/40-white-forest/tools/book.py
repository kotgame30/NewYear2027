"""Small, checked overlay for the released 33-last-light Northern Atlas UI.
Leaves the existing private atlas, map codec, pins, quests, NPC discovery and skills intact.
"""
from pathlib import Path
import json
D=Path(__file__).resolve().parents[1]
def screen(work):
    s=(D.parent/'33-last-light/src/atlas/AtlasScreen.java').read_text('utf8')
    def splice(begin,end,piece):
        nonlocal s
        start=s.index(begin)
        stop=s.index(end,start+len(begin))
        s=s[:start]+piece+s[stop:]
    def sub(a,b):
        nonlocal s
        assert s.count(a)==1,a
        s=s.replace(a,b)
    splice('        else {\n            g.fill(x+24,top+18','        for(int i=0;i<5;i++)if(tabHit',
           '        else forest.draw(g,font,x+14,top+9,w-28,h-42,px,py);\n')
    sub('    private final int[][] entrances=', '    private final ForestPage forest=new ForestPage();\n    private final int[][] entrances=')
    sub('{2168,141,-2783}};', '{2168,141,-2783},ForestRecord.ENTRY};')
    sub('"Рысь","Сорока","Стекольщик"','"Рысь","Сорока","Стекольщик","Морозная ведьма"')
    sub('"Оранжерея последнего света · Вход"','"Оранжерея последнего света · Вход","Белый лес · Вход под корнями"')
    sub('{-99,-99},{-99,-99},{-99,-99}','{-99,-99},{-99,-99},{-99,-99},{-99,-99}')
    splice('            int left=i==2?right:', '            int[] p=badges[i];',
           '''            int left=right+(i%2)*(dungeonWidth()+3);
            int top=my+ms-(i>=2?70:53);
            if(ms>=112 && hit(a,b,left,top,left+dungeonWidth(),top+14))return i;
''')
    sub('i==1?0xffffb3ac:0xff9affd4','i==1?0xffffb3ac:i==2?0xff9affd4:0xffe6f4ff')
    sub('i==1?0xff522438:0xff143d3d','i==1?0xff522438:i==2?0xff143d3d:0xff273059')
    sub('String[] glyph=i==0?', '''String[] glyph=i==3?new String[]{".##.##.","###.###",".##.##.","...#...","#.##..#",".##.##.","..###.."}:i==0?''')
    sub('            u=tx;r=tz;break;', '''            for(int prior=0;prior<i;prior++)if(Math.abs(badges[prior][0]-tx)<14&&Math.abs(badges[prior][1]-tz)<14)continue search;
                u=tx;r=tz;break;''')
    sub('my+ms-(ms>=130?72:54)','my+ms-72')
    sub('private int legendHeight(){return ms>=184?81:ms>=163?69:59;}',
        'private int legendHeight(){return ms>=195?81:ms>=181?69:ms>=171?59:ms>=163?51:Math.min(40,ms-75);}')
    sub('portrait(g,Sites.GRINCH,a,t+12,1,true);','if(legendHeight()>=51)portrait(g,Sites.GRINCH,a,t+12,1,true);')
    sub('g.drawString(font,font.plainSubstrByWidth("Знакомый НПС",remaining-28)','if(legendHeight()>=51)g.drawString(font,font.plainSubstrByWidth("Знакомый НПС",remaining-28)')
    # Keep manual pins and NPC navigation; adapt the legend to narrow windows.
    sub('g.drawString(font,font.plainSubstrByWidth("Ты на карте",remaining-28)', 'if(legendHeight()>=59)g.drawString(font,font.plainSubstrByWidth("Ты на карте",remaining-28)')
    sub('playerArrow(g,a+4,t+29,0,-1);','if(legendHeight()>=59)playerArrow(g,a+4,t+29,0,-1);')
    splice('            if(i==2){\n                if(ms>=130){','        mapButton(g,right,b-36',
           '''            int left=right+(i%2)*(dungeonWidth()+3),yy=b-(i>=2?70:53);
            int size=dungeonWidth();
            String shortName=i==3?"Ведьма":bosses[i];
            mapButton(g,left,yy,size,"",px,py,true);
            boolean icon=size>=font.width(shortName)+23;
            if(icon)dungeonIcon(g,i,left+9,yy+7,dungeonAt(px,py)==i);
            ForestPage.fit(g,font,shortName,left+(icon?17:3),yy+3,size-(icon?20:6),0xffffebc2,true);
        }
''')
    sub('if(tab==0&&button==0&&dungeonAt(a,b)>=0){\n            int[] site=entrances[dungeonAt(a,b)];',
        '''if(button==0 && (tab==2&&forest.link(a,b)||tab==0&&!editing&&dungeonAt(a,b)>=0)){
            int[] site=entrances[tab==2?3:dungeonAt(a,b)];tab=0;editing=false;''')
    # At Minecraft's smallest logical size the legend can be just 70 pixels wide.
    for title,short in [('Точка интереса','Точка'), ('Знакомый НПС','Житель'),
                        ('Ты на карте','Игрок'), ('Твоя метка','Метка')]:
        sub('"'+title+'",remaining-28',
            'font.width("'+title+'")>remaining-28?"'+short+'":"'+title+'",remaining-28')
    sub('g.drawString(font,"Пока нет меток",a,start+3,FAINT,false);',
        'ForestPage.fit(g,font,remaining>=105?"Пока нет меток":"Нет меток",right+6,start+3,remaining-12,FAINT,true);')
    sub('g.renderComponentTooltip(font,info,px,py);','ForestPage.tip(g,font,info,px,py);')
    sub('info.add(Component.literal("§eЛКМ §7· Приблизить вход"));',
        '''if(dungeon==3){
                int[] trail=ForestRecord.APPROACH;
                info.add(Component.literal("§7Начало тропы   §fX "+trail[0]+"  Z "+trail[2]));
                info.add(Component.literal("§7Достижения   §b"+ForestPage.count()+" / "+ForestRecord.IDS.length));
            }
            info.add(Component.literal("§eЛКМ §7· Приблизить вход"));''')
    (work/'AtlasScreen.java').write_text(s,'utf8')
    marks=json.loads((D/'design/marks.json').read_text('utf8'))
    site=json.loads((D/'design/site.json').read_text('utf8'))
    text='package northatlas;\nfinal class ForestRecord {\n'
    for k,i in [('entrance','ENTRY'),('approach','APPROACH')]:
        text+='    static final int[] '+i+'={'+','.join(map(str,site[k]))+'};\n'
    for k,i in [('id','IDS'),('title','LABEL'),('goal','GOAL')]:
        text+='    static final String[] '+i+'={'+','.join(json.dumps(a[k],ensure_ascii=False) for a in marks)+'};\n'
    (work/'ForestRecord.java').write_text(text+'}\n','utf8')
