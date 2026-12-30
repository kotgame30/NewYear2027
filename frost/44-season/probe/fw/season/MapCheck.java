package fw.season;
import java.util.Random;

/** Vanilla border center is half a block. Movement tests use entity widths and feet. */
public final class MapCheck {
    public static void main(String[] args) {
        if(!MapCheck.class.desiredAssertionStatus())throw new IllegalStateException();
        int checks=0;
        var random=new Random(7507);
        for(int width:new int[]{1700,5500}){
            var box=new Limits(1680.5-width/2,1680.5+width/2,-1575.5-width/2,-1575.5+width/2,-64,320);
            for(double radius:new double[]{.3,.6875,.6982421875,1.1}){
                assert !box.covers(Double.NaN,0,radius)&&!box.covers(1680.5,Double.POSITIVE_INFINITY,radius);
                for(double y:new double[]{-64,-31,62,64,129,319.999}){
                    assert box.target(box.west()+radius,y,box.north()+radius,radius);
                    assert box.target(box.east()-radius,y,box.south()-radius,radius);
                    assert !box.target(box.west()+radius-.01,y,box.south()-radius,radius);
                    assert !box.target(box.east()-radius+.01,y,box.south()-radius,radius);
                    assert !box.target(box.east()-radius,y,box.north()+radius-.01,radius);
                    assert !box.target(box.east()-radius,y,box.south()-radius+.01,radius);
                    for(int i=0;i<2000;i++){
                        double x=1680+random.nextGaussian()*5400,z=-1576+random.nextGaussian()*5400;
                        boolean ok=x>=box.west()+radius&&x<=box.east()-radius&&z>=box.north()+radius&&z<=box.south()-radius;
                        assert ok==box.target(x,y,z,radius);
                        assert box.target(box.keepX(x,radius),y,box.keepZ(z,radius),radius);
                        checks++;
                    }
                }
                assert !box.target(1680,320,-1576,radius);
                assert !box.target(1680,-64.01,-1576,radius);
            }
        }
        System.out.println("OK W07 "+checks+" horizontal and landing cases");
    }
}
