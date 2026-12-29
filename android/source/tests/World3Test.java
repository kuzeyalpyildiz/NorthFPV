package studio.north.fpv;
import java.util.HashMap;
import static java.lang.Math.*;
import static studio.north.fpv.WorldTest.*;
public class World3Test {
    public static void main(String[] args){
        verify(Atlas.nativeMaps,"native map generator unavailable");
        Mesh m=new Mesh();
        int count=0;
        for(int region=0;region<4;region++){
            for(int code:new int[]{1,12001,471923,900909,999999,560714,753014,32767}){
                Atlas a=new Atlas(region,code),b=new Atlas(region,code),other=new Atlas(region,code-1);
                verify(a.seed==code&&a.tile(-4,8)!=other.tile(-4,8),"seed");
                verify(!a.water(0,0)&&!a.strike(0,.16,0),"spawn "+region+" / "+code);
                for(int j=-1;j<=1;j++)mesh(a,m,j,j);
                mesh(a,m,43,-57);
                int n=0;
                for(int j=0;j<1011;j++){
                    double x=j*.731-240,z=sin(j*1.24)*11000;
                    verify(a.terrain(x,z)==b.terrain(x,z)&&a.tile(4,j)==b.tile(4,j),"determinism");
                    if(a.height(x,z)!=other.height(x,z))n++;
                    count++;
                }
                verify(region==3||n>0,"terrain variation "+region+" / "+code);
                Dynamics d=new Dynamics(a);d.weather=4;d.reset(true,false,false);fly(d,4,.5,0);
                verify(d.y>1,"launch");
            }
        }
        System.out.println("PASS seeded meshes, collisions and launches. Matched "+count+" repeat terrain samples.");
        Hangar h=new Hangar(new Dynamics.Build(),false);Session s=h.s;
        h.begin(2);h.section=1;
        h.input(1041,343,false,false);
        h.input(754,453,false,false);
        h.input(1176,552,false,false);
        verify(h.input(888,614,false,false)==Hangar.APPLY&&s.seed==100009&&s.weather==5,"world controls");
        h.section=2;h.input(903,129,false,false);
        h.input(807,203,false,false);h.input(700,408,false,false);h.input(1120,409,false,true);
        verify(s.pilot==1&&s.curves[1][2][1]>60&&s.curves[0][2][1]==0,"independent profiles");
        h.input(727,554,false,false);
        verify(s.channel(2,1,false,true)==-1,"direction");
        s.curves[1][0][3]=1;verify(s.channel(0,0,false,true)==1&&s.channel(0,0,false,false)==0,"throttle reversal");
        s.reset(0);
        for(int k=0;k<=100;k++){
            float u=k/100f;
            verify(abs(s.channel(0,u,false,true)-u)<.00001,"manual throttle");
        }
        verify(s.channel(0,.5f,true,true)==.5f,"hover midpoint");
        HashMap<String,Integer> prefs=new HashMap<>();s.save(prefs::put);
        Session t=new Session();t.load(prefs::getOrDefault);
        verify(t.pilot==1&&t.seed==100009&&t.weather==5&&t.channel(2,.7f,false,true)==s.channel(2,.7f,false,true),"persistence");
        int last=0;
        for(int i=0;i<150;i++){
            int next=Atlas.randomSeed(last);
            verify(next>=1&&next<=999999&&last!=next,"random world");last=next;
        }
        verify(t.bind(0,'C')&&t.keys[8]=='W'&&t.keys[0]=='C'&&!t.bind(0,32),"swap keys");
        t.save(prefs::put);s.load(prefs::getOrDefault);verify(s.keys[8]=='W',"saved binding");
        for(int[] mode:Session.LAYOUT){
            int bits=0;for(int i:mode)bits|=1<<i;verify(bits==15,"layout");
        }
        for(int i=0;i<4;i++){
            int[] knobs=t.curves[t.pilot][i];
            for(int v=0;v<3;v++)knobs[v]=Session.MAX[v];
            for(int j=0;j<=100;j++){
                float a=t.channel(i,i==0?j*.01f:j*.02f-1,true,true);
                verify(Float.isFinite(a)&&a>=(i==0?0:-1)&&a<=1,"range");
            }
        }
        int[] tuning=new int[10],hi=new int[10],inc=new int[10];
        java.util.Arrays.fill(hi,100);java.util.Arrays.fill(inc,1);
        h.setup(tuning,new int[10],hi,inc);h.section=3;
        h.input(740,290,false,false);
        verify(tuning[8]==1&&tuning[1]==0,"desktop graphics preset");
        h=new Hangar(new Dynamics.Build(),true);h.setup(tuning,new int[10],hi,inc);h.section=3;
        h.input(740,290,false,false);
        verify(tuning[1]==1&&tuning[0]==0,"mobile graphics preset");
        verify(h.input(720,35,false,false)==Hangar.OPTIONS,"single settings entry");
        verify(h.input(140,605,false,false)==Hangar.SWITCH,"switches");
        verify(h.input(140,526,false,false)==Hangar.INPUTS,"controls");
        for(int tab=1;tab<=3;tab++){
            h.input(120,222+77*tab,false,false);
            verify(h.category==tab,"settings navigation");
            for(int j=0;j<Hangar.rows[tab].length;j++){
                int n=h.order[Hangar.rows[tab][j]];
                h.input(854,231+87*j,false,false);verify(tuning[n]==50,"slider");
                h.input(1042,231+87*j,false,true);verify(tuning[n]==100,"drag");
                h.input(615,231+87*j,false,false);verify(tuning[n]==99,"minus");
            }
            h.resetCategory(new int[10]);verify(tuning[1]==1,"keep graphics");
        }
        System.out.println("PASS native random seed range, keyboard swaps, touch modes, curve clipping, tuning");
        Dynamics f=new Dynamics(new DynamicsTest.Flat());
        f.weather=4;verify(f.breeze()>f.wind,"gusts");f.wind=0;verify(f.breeze()==0,"calm override");
        System.out.println("PASS World and Controls screens, profile roundtrip, throttle endpoints, weather gusts");
    }
}
