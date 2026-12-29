package studio.north.fpv;
import static java.lang.Math.*;
/** Integration tests against actual landscapes, not a mock flat surface. */
public class WorldTest {
    static void verify(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void fly(Dynamics f,double sec,double th,double pitch){
        for(int i=0;i<round(sec/Dynamics.DT);i++){
            f.step(th,0,pitch,0);
            verify(f.impact.isEmpty(),f.impact);
        }
        verify(Double.isFinite(f.speed)&&Double.isFinite(f.y),"non-finite flight state");
    }
    static void mesh(Atlas a,Mesh m,int i,int j){
        m.clear();new Scenery(a,i,j,m,null,0).build();
        verify(m.count()%3==0&&m.count()>0,"incomplete triangles");
        for(int p=0;p<m.buf.position();p+=Mesh.STRIDE){
            float x=m.buf.getFloat(p),y=m.buf.getFloat(p+4),z=m.buf.getFloat(p+8);
            verify(Float.isFinite(x+y+z),"invalid vertex");
        }
        if(a.id==3)return;
        int start=(m.buf.get(19)==7?6:0);
        for(int t=0;t<32*32*6;t++){
            int off=(start+t)*Mesh.STRIDE;
            double x=i*192.+m.buf.getFloat(off),y=m.buf.getFloat(off+4),z=j*192.+m.buf.getFloat(off+8);
            verify(abs(y-a.terrain(x,z))<.0001,"mesh mismatch");
        }
    }
    public static void main(String[] args){
        Mesh m=new Mesh();
        for(int id=0;id<4;id++){
            Atlas a=new Atlas(id);
            Dynamics f=new Dynamics(a);f.wind=0;
            verify(!a.water(0,0)&&!a.strike(0,.16,0),"launch obstruction");
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)mesh(a,m,i,j);
            for(int j=-3;j<=3;j++)mesh(a,m,47+j,-38+j);
            f.reset(true,false,false);fly(f,5,.5,0);verify(abs(f.y-2.66)<.07,"takeoff");
            fly(f,138,1,0);verify(f.y>540,"climb limit");
            fly(f,182,.5,1);fly(f,7,.5,0);verify(-f.z>1850&&f.y>540&&f.speed<.1,"distance limit");
            double hoverY=f.y,hoverZ=-f.z;
            if(id==3){
                f.reset(true,false,false);f.wind=2;
                fly(f,5,.5,0);fly(f,203,.5,1);
                verify(f.z< -2000&&f.y>2.1&&f.y<3.2,"low altitude street flight");
                System.out.printf("Low city flight %.1f m out at %.2f m above road%n",-f.z,f.alt);
                f.wind=0;
            }
            f.reset(false,false,false);fly(f,46,.66,0);verify(f.y>430,"acro climb");
            double acroY=f.y;
            // Hold a fixed forward attitude for a long, continuous Acro pass.
            f.reset(false,false,false);f.y=620;f.airborne=true;
            f.r[4]=f.r[8]=cos(.74);f.r[5]=sin(.74);f.r[7]=-f.r[5];
            fly(f,77,.46,0);verify(-f.z>800,"acro range");
            System.out.printf("%s  Hover %.1f m up, %.1f m out   Acro %.1f m up, %.1f m out%n",
                Atlas.NAMES[id],hoverY,hoverZ,acroY,-f.z);
        }
        Atlas a=new Atlas(0);verify(!a.strike(0,3,-28)&&a.strike(4,3,-28),"gate");
        verify(!a.strike(0,10,-169)&&a.strike(0,24,-169),"bridge");
        verify(abs(a.support(-37,10,-65)-9.34)<.001,"hangar roof");
        a=new Atlas(1);verify(!a.strike(0,25,-150)&&a.strike(0,45,-150),"canyon bridge");
        a=new Atlas(2);verify(a.water(146,20)&&a.strike(21,10,-10),"channel / crane");
        Dynamics f=new Dynamics(a);f.reset(false,true,false);f.x=146;f.z=20;f.y=1;f.wind=0;
        for(int i=0;i<300;i++)f.step(0,0,0,0);
        verify(f.impact.equals("Water landing"),"water impact");
        a=new Atlas(3);verify(a.strike(54,24,-54)&&!a.strike(0,2,-54),"building / road");
        System.out.println("PASS scenery, mesh and flight tests");
    }
}
