package groundwork;

/** Shared geometry for the in-game screen and compact-window regression checks. */
record AtlasLayout(int size,int x,int y,int side,int panelWidth,int panelHeight,int panelX,int panelY) {
    record Rect(int x,int y,int width,int height){
        boolean overlaps(Rect that){
            return x<that.x+that.width && that.x<x+width && y<that.y+that.height && that.y<y+height;
        }
        boolean contains(Rect that){
            return that.x>=x && that.y>=y && that.x+that.width<=x+width && that.y+that.height<=y+height;
        }
    }

    /** Coordinates shared by registered widgets and the rendered dungeon grid. */
    record Dungeon(Rect panel,Rect grid,int cell,int toolbarX,int toolbarWidth,int footerY){
        boolean compact(){return panel.height<188;}
        int rowHeight(){return panel.height<164?12:panel.height<188?14:16;}
        int hintWidth(){return compact()?grid.width:panel.width-24;}
        int toolbarRow(int row){return compact()?(panel.height<164?81+row*12:80+row*16):switch(row){case 0->81;case 1->97;case 2->116;default->136;};}
        Rect tool(int row){return new Rect(toolbarX,panel.y+toolbarRow(row),toolbarWidth,rowHeight());}
        int right(){return panel.x+panel.width-12;}
        Rect find(){return new Rect(right()-49,panel.y+34,49,16);}
        Rect survey(){return new Rect(toolbarX,panel.y+34,toolbarWidth-53,16);}
        Rect fit(){return new Rect(panel.x+panel.width-105,panel.y+2,77,16);}
        Rect course(){return new Rect(toolbarX,panel.y+toolbarRow(3),(toolbarWidth-4)/2,rowHeight());}
        Rect jump(){
            int split=(toolbarWidth-4)/2+4;
            return new Rect(toolbarX+split,panel.y+toolbarRow(3),toolbarWidth-split,rowHeight());
        }
        Rect previous(){return new Rect(toolbarX,panel.y+64,24,16);}
        Rect next(){return new Rect(right()-24,panel.y+64,24,16);}
        Rect back(){return new Rect(panel.x+panel.width-94,footerY,82,16);}
        Rect actionAt(int dx,int width){return new Rect(panel.x+dx,footerY,width,16);}
    }

    Dungeon dungeon(int sideCells){
        int unit=Math.clamp((panelHeight-62)/sideCells,3,5);
        var panel=new Rect(panelX,panelY,panelWidth,panelHeight);
        int extent=Math.max(70,Math.min(panelHeight-67,panelWidth-171));
        var grid=new Rect(panelX+12,panelY+31,extent,extent);
        int right=panelX+panelWidth-12,tools=grid.x+grid.width+10;
        return new Dungeon(panel,grid,unit,tools,right-tools,panelY+panelHeight-23);
    }

    static int visibleSearchRows(int height){return Math.clamp(1+(height-23-62-16)/18,1,5);}
    static int copyOptionsY(int height){return Math.min(126,height-51);}
    static int copyHintY(int height){return height-(height<188?34:40);}

    static AtlasLayout forWindow(int width,int height){return forWindow(width,height,false);}
    static AtlasLayout forWindow(int width,int height,boolean folded){
        int size=Math.max(140,Math.min(384,Math.min(width-156,height-54)));
        int x=(width-size-146)/2+9;
        int y=(height-size-46)/2+22;
        if(folded){
            size=Math.max(108,Math.min(450,Math.min(width-20,height-50)));
            x=(width-size)/2;
            y=(height-size-44)/2+22;
        }
        int pw=Math.min(326,width-16),ph=Math.min(206,height-8);
        return new AtlasLayout(size,x,y,x+size+11,pw,ph,(width-pw)/2,(height-ph)/2);
    }
}
