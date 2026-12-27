package fw.orangery;
import java.util.*;
import static fw.orangery.NorthAssets.*;

public class GlassAssets {
    public static void main(String[] args)throws Exception{
        var models=load();
        var places=read(models);
        int pieces=0,joints=0,placements=0;
        var matrix=new org.joml.Matrix4f();
        for(Model m:models.values()){
            if(!m.name().startsWith("d03_"))continue;
            for(Part part:m.parts()){
                float[] a=part.quads();
                assert a.length%24==0;
                for(float x:a)assert Float.isFinite(x);
                for(int q=0;q<a.length;q+=24){
                    double n=a[q]*a[q]+a[q+1]*a[q+1]+a[q+2]*a[q+2];
                    assert Math.abs(n-1)<.00001;
                    for(int i=q+4;i<q+24;i+=5){
                        assert 0<a[i+3]&&a[i+3]<1&&0<a[i+4]&&a[i+4]<1;
                    }
                    pieces++;
                }
            }
            for(Motion clip:m.clips().values())for(int i=0;i<clip.samples();i++)for(int j=0;j<m.parts().length;j++){
                pose(matrix,m,clip,i,j);
                assert matrix.isFinite()&&Math.abs(matrix.determinant()-1)<.001:m.name();
                joints++;
            }
        }
        for(Place p:places)if(p.model().name().startsWith("d03_")){
            placements++;
            assert p.x()>2087&&p.x()<2295&&p.y()>=65&&p.y()<=180&&p.z()>-2880&&p.z()<-2675;
            if(p.model().name().startsWith("d03_pollen")){
                int i=Integer.parseInt(p.model().name().substring(10));
                assert p.motion().samples()==new int[]{92,78,66}[i]*3+1;
            }
        }
        Map<String,String[]> raw=new HashMap<>();
        for(String line:placementLines()){
            var row=line.replace("\ufeff","").split(",",-1);
            raw.put(row[0],row);
        }
        int fittings=0,emitters=0;
        for(var p:places)if(LampLight.fixture(p.model().name())){
            if(p.model().name().equals("dome_lantern"))continue; // glazed roof, no lamp inside
            assert !p.moving();
            String[] row=raw.get(p.id());
            assert p.x()==Double.parseDouble(row[2])&&p.y()==Double.parseDouble(row[3])&&p.z()==Double.parseDouble(row[4]);
            assert p.yaw()==Float.parseFloat(row[5])&&p.scale()==Float.parseFloat(row[9]);
            var sources=LampLight.sources(p);
            assert sources.size()==(p.model().name().equals("chandelier")?5:1):p.id();
            for(var source:sources){
                assert Math.hypot(source.x()-p.x(),source.z()-p.z())<p.scale();
                assert Math.abs(source.y()-p.y())<3*p.scale();
            }
            fittings++;emitters+=sources.size();
        }
        assert fittings==279&&emitters==443;
        System.out.println("PASS "+fittings+" original lamps, "+emitters+" sources aligned with their luminous panels");
        assert models.size()>=146&&places.size()==1766+placements;
        System.out.println("PASS "+models.size()+" models, "+places.size()+" anchors, "+pieces+" added faces, "+joints+" pose samples");
    }
}
