package fw.lynx;

/**
 * Clip the existing attack mesh to raised floor planes, in world X/Z.
 * A convex quad clipped by a rectangle has at most eight vertices.
 * Buffers are per draw, reused by every face.
 */
final class TopProjection {
 record Face(double left,double north,double right,double south,double h) {}
 private final double[] x=new double[12],z=new double[12];
 private final double[] tempX=new double[12],tempZ=new double[12];
 private final double[] baseX=new double[4],baseZ=new double[4];
 private double minX,maxX,minZ,maxZ;
 void corner(int i,double a,double b){
  baseX[i]=a;baseZ[i]=b;
  if(i==0){minX=maxX=a;minZ=maxZ=b;}
  else{minX=Math.min(minX,a);minZ=Math.min(minZ,b);maxX=Math.max(maxX,a);maxZ=Math.max(maxZ,b);}
 }
 double x(int i){return x[i];}
 double z(int i){return z[i];}
 private static int trim(int n,double[] ax,double[] az,double[] bx,double[] bz,
                         boolean axisX,double edge,int direction){
  if(n<3)return 0;
  int m=0;
  for(int j=n-1,i=0;i<n;j=i++){
   double prev=((axisX?ax[j]:az[j])-edge)*direction;
   double curr=((axisX?ax[i]:az[i])-edge)*direction;
   if((prev<0&&curr>0)||(prev>0&&curr<0)){
    double t=prev/(prev-curr);
    bx[m]=axisX?edge:ax[j]+t*(ax[i]-ax[j]);
    bz[m]=axisX?az[j]+t*(az[i]-az[j]):edge;m++;
   }
   if(curr>=0){bx[m]=ax[i];bz[m]=az[i];m++;}
  }
  return m;
 }
 int clip(Face f){
  if(minX>=f.right||minZ>=f.south||maxX<=f.left||maxZ<=f.north)return 0;
  int count=trim(4,baseX,baseZ,tempX,tempZ,true,f.left,1);
  count=trim(count,tempX,tempZ,x,z,true,f.right,-1);
  count=trim(count,x,z,tempX,tempZ,false,f.north,1);
  return trim(count,tempX,tempZ,x,z,false,f.south,-1);
 }
}