package fw.lynx;
public class ProjectionSmoke {
 public static void main(String[] args) {
  var p=new TopProjection();
  int tests=0;
  for(double center:new double[]{229.5,269.5}){
   var f=new TopProjection.Face(center-2.5,15,center+1.5,19,1);
   for(int a=0;a<360;a++){
    double r=Math.toRadians(a),c=Math.cos(r),s=Math.sin(r);
    for(int q=0;q<4;q++){
     double x=(q<2?-1:1)*3,z=(q==0||q==3?-1:1)*3;
     p.corner(q,center-.5+x*c-z*s,17+x*s+z*c);
    }
    int n=p.clip(f);double area=0;
    for(int j=n-1,i=0;i<n;j=i++){
     assert p.x(i)>=f.left()&&p.x(i)<=f.right()&&p.z(i)>=f.north()&&p.z(i)<=f.south();
     area+=p.x(j)*p.z(i)-p.x(i)*p.z(j);
    }
    assert Math.abs(Math.abs(area)/2-16)<1e-8; tests++;
   }
  }
  System.out.println("PASS: "+tests+" rectangular raised-surface projection checks");
 }
}