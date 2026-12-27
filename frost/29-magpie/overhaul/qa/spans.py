"""Two public walks across the previously closed viewing void. Local x, absolute y, north."""
class Span:
    def __init__(self,id,left,right,d,y,endpoints,changes):
        self.id,self.left,self.right,self.d=id,left,right,d
        self.landings=endpoints
        self.steps=changes
        self.heights={}
        # Each height is the air coordinate over the higher edge of the tread.
        for x in range(left-2,right+3):
            self.heights[x]=y+sum(rise for at,rise in changes.items() if at<x or at==x and rise>0)
    def way(self):
        for d in range(self.landings[0]+1,self.d,-1):yield self.left,self.heights[self.left],d
        for x in range(self.left,self.right):yield x,self.heights[x],self.d
        for d in range(self.d,self.landings[1]+2):yield self.right,self.heights[self.right],d
    def surface(self,w):
        return {(x+i,d+k) for x,y,d in self.way() for i in range(-w,w+1) for k in range(-w,w+1)
                if d+k<=self.landings[0 if x<(self.right+self.left)/2 else 1]}
    def portal(self,x,y,d):
        for u,v in zip((self.left,self.right),self.landings):
            if abs(u-x)<2 and v-2<=d<=v and 0<=y-self.heights[u]<4:return True
        return False

spans=(Span("gallery",60,112,9,31,(16,31),{68:-1,71:-1,75:-1,88:1,91:1,94:1,97:1,100:1,103:1,106:1}),
       Span("flyrail",26,54,7,3,(16,15),{31:1,34:1,37:1,43:-1,46:-1,49:-1}))
def portal(x,y,d):
    return any(s.portal(x,y,d) for s in spans)

def edges(dest):
    """Outward normals of the two three-board decks, except the open landings."""
    from boxwalk import deck as regie,perimeter
    landing=regie()
    trials=[]
    for span in spans:
        deck=span.surface(1)
        rail=span.surface(2)-deck
        for x,d in sorted(deck):
            for dx,dd in ((1,0),(-1,0),(0,1),(0,-1)):
                a,b=x+dx,d+dd
                if (a,b) not in rail or b>=span.landings[int(a>(span.left+span.right)//2)]:continue
                if span.id=="flyrail" and (a,b) in landing:continue
                trials.append(f"{span.id} {x} {span.heights[x]} {d} {dx} {dd}")
    assert len(trials)==246
    trials.extend(f"regie {x} {y} {d} {dx} {dd}" for x,y,d,dx,dd in perimeter())
    assert len(trials)==406
    dest.write_text('\n'.join(trials)+'\n','ascii')
