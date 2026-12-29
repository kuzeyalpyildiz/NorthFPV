package studio.north.fpv;
import static java.lang.Math.*;
/** Chase-view quad in body axes. The frame and blades use actual metric sizes. */
final class Quad {
 static void build(Mesh m,int type,int color,double phase,double span,double diameter){
    m.clear();
    int accent=Rocket.coats[color],carbon=0x212635,black=0x0c1219,silver=0xb3c3d0,body=type==2?0xe1ebef:carbon;
    double k=span/.225,arm=span*.353553;
    for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
        double x=i*arm,z=j*arm;
        int first=m.count();m.box(span*.125,0,0,span*.51,.009*k,.013*k,body,0);
        Rocket.rotate(m,first,i*.7071,j*.7071,0);
        m.prism(x,-.007*k,z,.013*k,.013*k,.014*k,12,accent,0,0);
        m.prism(x,.007*k,z,.011*k,.012*k,.011*k,12,carbon,0,0);
        m.prism(x,.018*k,z,.009*k,.004*k,.007*k,10,silver,0,0);
        if(type==1)for(int a=0;a<20;a++){
            double rad=a*PI/10,rr=diameter*.523;
            int n=m.count();m.box(rr,.008*k,0,.003*k,.021*k,rr*.32,carbon,0);
            m.box(rr,.019*k,0,.004*k,.003*k,rr*.32,accent,0);
            shift(m,n,x,z,rad);
        }
        int blades=type==2?2:3;
        for(int a=0;a<blades;a++){
            int n=m.count();
            m.box(diameter*.25,.021*k,0,diameter*.49,.0018*k,.009*k,type==0?accent:black,0);
            shift(m,n,x,z,i*j*phase+2*PI*a/blades);
        }
    }
    m.box(0,.009*k,0,.054*k,.036*k,.119*k,body,0);
    m.box(0,.031*k,0,.041*k,.021*k,.081*k,type==2?body:black,0);
    for(int s=-1;s<=1;s+=2){
        m.box(0,.032*k,s*.029*k,.043*k,.023*k,.008*k,accent,0);
        m.prism(s*.021*k,.009*k,.049*k,.0015*k,.0016*k,.054*k,6,carbon,0,0);
        m.prism(s*.021*k,.05*k,.049*k,.004*k,.004*k,.014*k,8,black,0,0);
        m.box(s*.02*k,.009*k,.060*k,.011*k,.006*k,.003*k,0xff4631,0);
    }
    m.box(0,.003*k,-.061*k,.038*k,.033*k,.021*k,black,0);
 }
 static void shift(Mesh m,int first,double x,double z,double angle){
    Rocket.rotate(m,first,cos(angle),sin(angle),0);
    for(int i=first;i<m.count();i++){
        int a=i*Mesh.STRIDE;
        m.buf.putFloat(a,(float)(m.buf.getFloat(a)+x));m.buf.putFloat(a+8,(float)(m.buf.getFloat(a+8)+z));
    }
 }
}
