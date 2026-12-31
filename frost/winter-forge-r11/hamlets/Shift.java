import java.util.*;
import java.util.zip.*;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

public class Shift {
 static final Map<String,int[]> shifts=new LinkedHashMap<>();
 static String site(String c,String m,double v){
   if(c.equals("MerchantDock"))return m.equals("<clinit>")?"grinch":"";
   if(c.equals("BathHouse")||c.equals("SkillEffects"))return "yeti";
   if(c.equals("CrowTower"))return "crow";
   if(c.equals("FishingPier"))return "walrus";
   if(c.equals("BeaverMine"))return "beaver";
   if(c.startsWith("Sable"))return "sable";
   if(c.equals("NpcBuildGuard")||c.equals("Sites")){
     for(var e:shifts.entrySet()){
       int[] p=e.getValue();
       if(c.equals("NpcBuildGuard")&&e.getKey().equals("grinch"))continue;
       if(c.equals("Sites")){
         if(v==p[4]||v==p[5])return e.getKey();
       }else if(Math.abs(v-p[0])<=8||Math.abs(v-p[1])<=6)return e.getKey();
     }
   }
   return "";
 }
 static double shift(String c,String m,double v){
   if(c.equals("MerchantDock")&&v==-1568)return v;
   if(c.equals("BeaverMine")&&m.equals("tick")){
      if(v==99||v==100)return v+shifts.get("beaver")[2]/16;
      if(v==-101||v==-102)return v+shifts.get("beaver")[3]/16;
   }
   var p=shifts.get(site(c,m,v));if(p==null)return v;
   double range=c.equals("MerchantDock")?3:20;
   return Math.abs(v-p[0])<=range?v+p[2]:Math.abs(v-p[1])<=range?v+p[3]:v;
 }
 static Object replace(String c,String m,Object a){
   if(a instanceof Integer i)return (int)shift(c,m,i);
   if(a instanceof Double d)return shift(c,m,d);
   if(a instanceof Float f)return (float)shift(c,m,f);
   if(c.equals("Sites")&&a instanceof String s)return s.replace("у спавна","на лесной высоте").replace("У здешней площади","На заснеженном тракте");
   return a;
 }
 public static void main(String[] args)throws Exception{
   for(String line:Files.readAllLines(Path.of("routes.txt"))){
     String[] w=line.split(" ");shifts.put(w[0],Arrays.stream(w).skip(1).mapToInt(Integer::parseInt).toArray());
   }
   try(ZipFile jar=new ZipFile(args[0])){
    for(String f:Collections.list(jar.entries()).stream().map(ZipEntry::getName).toList()){
     String c=f.substring(f.lastIndexOf('/')+1).replace(".class","");
     if(!(f.startsWith("groundwork/")||f.startsWith("northatlas/"))||!Set.of("MerchantDock","BathHouse","CrowTower","FishingPier","BeaverMine","SableWorkshop","SableTailor","SableWorkshopClient","NpcBuildGuard","Sites","SkillEffects","Groundwork").contains(c))continue;
     var reader=new ClassReader(jar.getInputStream(jar.getEntry(f)));
     var out=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
     reader.accept(new ClassVisitor(ASM8,out){
      public FieldVisitor visitField(int access,String name,String desc,String sig,Object v){
       return super.visitField(access,name,desc,sig,replace(c,"field",v));
      }
      public MethodVisitor visitMethod(int access,String m,String desc,String sig,String[] ex){
       return new MethodVisitor(ASM8,super.visitMethod(access,m,desc,sig,ex)){
        public void visitIntInsn(int op,int v){
         int n=op==NEWARRAY?v:(int)shift(c,m,v);
         if(n!=v)System.out.println(c+" "+m+" "+v+" "+n);
         super.visitIntInsn(n==v?op:SIPUSH,n);
        }
        public void visitLdcInsn(Object a){
         Object next=replace(c,m,a);
         if(!next.equals(a))System.out.println(c+" "+m+" "+a+" "+next);
         super.visitLdcInsn(next);
        }
        public void visitMethodInsn(int op,String owner,String name,String d,boolean itf){
         if (c.equals("SableWorkshop") && name.equals("hasChunkAt")){
           super.visitMethodInsn(INVOKESTATIC,"groundwork/Waystation","ready","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z",false);
           return;
         }
         super.visitMethodInsn(op,owner,name,d,itf);
         if(c.equals("Groundwork")&&m.equals("protects")&&name.equals("inSquare")){
           super.visitVarInsn(ALOAD,1);
           super.visitMethodInsn(INVOKESTATIC,"groundwork/Waystation","contains","(Lnet/minecraft/core/BlockPos;)Z",false);
           super.visitInsn(IOR);
         }
        }
       };
      }
     },0);
     Path dest=Path.of("classes",f);Files.createDirectories(dest.getParent());Files.write(dest,out.toByteArray());
    }
   }
 }
}
