package studio.north.fpv;
import static studio.north.fpv.WorldTest.*;
import static java.lang.Math.*;
import java.util.ArrayList;

public class FreestyleTest {
    static int samples;
    // Follow piecewise paths at <= 6 cm intervals, checking both contact and floor clearance.
    static void trace(Atlas a,double... pts){
        for(int j=3;j<pts.length;j+=3){
            double x=pts[j-3],y=pts[j-2],z=pts[j-1],dx=pts[j]-x,dy=pts[j+1]-y,dz=pts[j+2]-z;
            int n=max(1,(int)ceil(hypot(hypot(dx,dz),dy)/.06));
            for(int k=0;k<=n;k++){
                double t=(double)k/n,u=x+dx*t,v=y+dy*t,w=z+dz*t;
                if(a.strike(u,v,w)||a.support(u,v,w)+.16>=v)
                    throw new AssertionError("Blocked "+a.id+" "+u+" "+v+" "+w+" (leg "+j/3+")");
                samples++;
            }
        }
    }
    static void routes(Atlas a){
        switch(a.id){
        case 4:
            trace(a,0,3,0,0,3,-83);
            trace(a,-36,43,-35,-36,43,-48,-36,3,-48,-36,3,-60);
            trace(a,8,3,-4,8,3.2,-17,5.8,4.4,-31,8.3,2.65,-45,6,4.45,-59,6,3,-83);
            verify(a.strike(0,4.65,-34)&&a.strike(-36,27,-45)&&a.strike(10,3,-17),"foundry rim and wall");
            break;
        case 5:
            trace(a,0,3,0,0,3,-83);
            trace(a,-22,89,-34,-22,89,-45,-22,2.4,-45,-22,2.4,-20);
            for(int y=8;y<=56;y+=16){
                double z=y%32==8?-36:-55;
                trace(a,-13,y+1.6,z,13,y+1.6,z);
            }
            trace(a,42,2.5,-8,43.6,2.55,-23);
            for(int i=0;i<7;i++){
                double d=i%2==0?1.6:-1.6;
                trace(a,42+d,2.55,-23-6*i,42-d,2.55,-29-6*i);
            }
            verify(a.strike(-18,84,-45)&&a.strike(42,2.7,-23)&&a.strike(0,8,-36),"slab, brace, bridge");
            break;
        case 6:
            trace(a,0,1,0,0,1,-42,0,31,-42,0,31,-20);
            for(int j=0;j<6*1440;j++){
                double t=j/1440.,angle=-PI/2+t*2*PI;
                double x=14.5*cos(angle),z=-42+14.5*sin(angle);
                double y=t*4+1.7;
                verify(!a.strike(x,y,z)&&a.support(x,y,z)<y-.8,"helix clearance");
                samples++;
            }
            trace(a,38,1.2,-5,38,1.2,-13.5,38,5,-34.5,38,5,-38,39.5,5.7,-42,39.5,5.7,-46);
            verify(a.strike(0,24,-20)&&a.strike(38,3.6,-19)&&a.strike(38,2,-24),"deck, ceiling, ramp");
            break;
        case 7:
            trace(a,0,5,0,0,5,-77);
            trace(a,0,49,-34,0,49,-51,0,5,-51,0,5,-10);
            trace(a,22,3,29,20.6,3.9,15,24,6.7,2,20.6,3.9,-11,22,5,-23,22,5,-72);
            verify(a.strike(0,9.3,-23)&&a.strike(23.35,5,-33)&&a.strike(3.5,38,-51),"tunnel, grating, shaft");
            break;
        }
    }
    static void beam(Mesh mesh){
        for(int i=0;i<80;i++){
            Atlas.Beam b=new Atlas.Beam(.2,.7,1.2,3.2,.52,1.13,i*.419,i*.329);
            mesh.clear();b.draw(mesh,0,0,1,13);
            verify(mesh.count()==36,"six faces");
            for(int n=0;n<36;n+=3){
                double x=0,y=0,z=0;
                for(int j=0;j<3;j++){
                    int off=Mesh.STRIDE*(n+j);
                    x+=mesh.buf.getFloat(off)/3.;y+=mesh.buf.getFloat(off+4)/3.;z+=mesh.buf.getFloat(off+8)/3.;
                }
                int off=n*Mesh.STRIDE+12;
                double u=mesh.buf.get(off)/127.,v=mesh.buf.get(off+1)/127.,w=mesh.buf.get(off+2)/127.;
                verify(b.hit(x,y,z)&&!b.hit(x+.17*u,y+.17*v,z+.17*w),"rotated mesh contact");
                if(v>.02)verify(abs(b.floor(x,z)-y)<.0001,"sloped floor");
            }
        }
    }
    public static void main(String[] args){
        Mesh m=new Mesh();beam(m);
        for(int id=4;id<8;id++){
            for(int seed:new int[]{0,1,12001,392407,555555,999999}){
                Atlas a=new Atlas(id,seed);
                for(int mode=0;mode<3;mode++){
                    Dynamics f=new Dynamics(a);f.wind=0;f.reset(true,false,false);Freestyle.launch(f,id,mode);
                    verify(!a.strike(f.x,f.y,f.z)&&abs(a.support(f.x,f.y,f.z)+.16-f.y)<.01,"start contact");
                    fly(f,4,.5,0);verify(abs(f.alt-2.5)<.12,"spawn hold");
                }
                routes(a);
                ArrayList<Atlas.Body> parts=new ArrayList<>();
                m.clear();new Scenery(a,0,0,m,parts,0).build();
                verify(m.count()>9000&&m.count()<200000,"center detail budget");
                for(int i=0;i<m.buf.position();i+=Mesh.STRIDE)
                    verify(Float.isFinite(m.buf.getFloat(i)+m.buf.getFloat(i+4)+m.buf.getFloat(i+8)),"mesh");
                if(seed==0)System.out.println(Atlas.NAMES[id]+": "+parts.size()+" volumes, "+m.count()/3+" triangles");
                m.clear();new Scenery(a,12,-24,m,null,0).build();verify(m.count()>42,"streamed blocks");
            }
        }
        Hangar h=new Hangar(new Dynamics.Build(),true);h.section=1;h.begin(0);
        h.input(540,134,false,false);verify(h.site==4,"freestyle tab");
        for(int i=0;i<4;i++){
            h.input(104+i%2*329,258+i/2*248,false,false);verify(h.site==4+i,"site select");
        }
        h.activeRegion=h.site;h.section=0;
        for(int i=1;i<=3;i++){h.input(285+140*(i%3),638,false,false);verify(h.launch==i%3,"pad choice");}
        System.out.println("PASS 12 approaches, six seeds, "+samples+" path samples plus launch, beam and menu checks");
    }
}
