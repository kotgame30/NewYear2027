package fw.theatre;
import net.minecraft.world.phys.AABB;
import static fw.theatre.Theatre.*;

/** Shared collision/steering adapter used by the live fight and the offline rehearsal. */
class RakedStage implements Duel.Board {
 private final Apron.Aisles aisles = new Apron.Aisles();
 public boolean guest(Duel.Target p){return Math.abs(p.x())<=15.5 && p.z()>=-13.5&&p.z()<=36.5;}
 public double pursuitX(Duel.Target p,double x){return Apron.x(p,x);}
 public double pursuitZ(Duel.Target p,double z){return Apron.z(p,z);}
 public Duel.Cell bypass(double x,double z,double tx,double tz){return aisles.around(this,x,z,tx,tz);}

 public boolean clear(double x,double z){return free(x,z,.58);}
 public boolean visible(double x,double z){return free(x,z,.10);}
 boolean free(double x,double z,double r){
  if(Math.abs(x)>15.5||z>36.5||z< -13.5)return false;
  double xx=x+ORIGIN.x,zz=z+ORIGIN.z,y=ORIGIN.y+Apron.floor(x,z,r);
  return world.noCollision(new AABB(xx-r,y+.002,zz-r,xx+r,y+2.81,zz+r));
 }
}
