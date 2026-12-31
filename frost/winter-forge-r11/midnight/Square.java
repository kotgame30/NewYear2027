import java.nio.file.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Only changes the board's placement coordinates and the existing pavilion boundary. */
public class Square {
 public static void main(String[] args)throws Exception{
  boolean market=args[1].equals("fw/market/Market.class");
  try(var z=new ZipFile(args[0])){
   var in=new ClassReader(z.getInputStream(z.getEntry(args[1])));
   var out=new ClassWriter(in,0);
   int[] hits=new int[4];
   in.accept(new ClassVisitor(ASM8,out){
    public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){
     var mv=super.visitMethod(a,n,d,s,e);
     return new MethodVisitor(ASM8,mv){
      public void visitIntInsn(int op,int v){
       if(market && n.equals("place") && v==1680 && ++hits[0]==2)v=1662;
       if(!market && n.equals("protects") && v==13){v=26;hits[2]++;}
       super.visitIntInsn(op,v);
      }
      public void visitFieldInsn(int op,String owner,String prop,String desc){
       if(market && n.equals("place") && owner.equals("net/minecraft/core/Direction") && prop.equals("SOUTH")){prop="EAST";hits[1]++;}
       super.visitFieldInsn(op,owner,prop,desc);
      }
      public void visitLdcInsn(Object v){
       if(!market && "LUCKY SHELTER ACTIVE radius=13".equals(v)){v="LUCKY SHELTER ACTIVE radius=26";hits[3]++;}
       super.visitLdcInsn(v);
      }
     };
    }
   },0);
   if(market ? hits[0]!=2||hits[1]!=1 : hits[2]!=1||hits[3]!=1) throw new IllegalStateException(java.util.Arrays.toString(hits));
   Files.write(Path.of(args[2]),out.toByteArray());
  }
 }
}
