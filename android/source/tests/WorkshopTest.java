package studio.north.fpv;
import java.util.HashMap;
import static java.lang.Math.*;
public class WorkshopTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static Dynamics quad(int type,int index,int value){
   Dynamics f=new Dynamics(new DynamicsTest.Flat());
   Dynamics.Build b=new Dynamics.Build();b.select(type);
   if(index>=0)b.set(index,value);
   f.configure(b);f.race=type==3;f.wind=0;f.reset(type==2,false,false);
   return f;
 }
 static void run(Dynamics f,int ticks,double t,double pitch,double roll){
    for(int i=0;i<ticks;i++){
        f.step(t,0,pitch,roll);
        check(Double.isFinite(f.speed)&&f.impact.isEmpty(),"Invalid flight "+f.impact);
    }
 }
 public static void main(String[] a){
  Dynamics.Build b=new Dynamics.Build();HashMap<String,Integer> prefs=new HashMap<>();
  prefs.put("build15-0",270);b.load(prefs::getOrDefault);
  check(b.type==3&&b.v[0]==270,"Old Rocket import");
  for(int i=0;i<4;i++){b.select(i);b.set(5,10*i);b.save(prefs::put);}
  b=new Dynamics.Build();b.load(prefs::getOrDefault);
  for(int i=0;i<4;i++){b.select(i);check(b.v[5]==10*i,"Per-frame camera");}
  Hangar h=new Hangar(b,true);
  h.input(530,200,true,false);check(b.type==0,"airframe");
  h.input(656,233,true,false);int start=b.v[11];h.input(952,233,true,true);
  check(b.v[11]>start,"drag");h.input(915,127,true,false);check(h.tab==1,"tab");
  for(int kind=0;kind<2;kind++){
   Dynamics f=quad(kind,-1,0);
   run(f,480,.57,0,0);
   check(f.alt>3,"Failed ascent");f.y=150;
   double vy=f.vy;
   run(f,15,0,0,0);
   check(f.vy>0,"Momentum after cutoff");
   run(f,42,.27,0,1);
   run(f,95,.27,0,0);
   System.out.printf("Frame %d  2s climb %.2f m/s  roll %.1f degrees%n",kind,vy,toDegrees(acos(f.r[4])));
   check(f.r[4]<-.05,"Acro self leveled");
  }
  Dynamics limited=quad(0,0,30),free=quad(0,0,0);
  for(Dynamics q:new Dynamics[]{limited,free}){q.y=150;q.airborne=true;q.r[4]=q.r[8]=cos(.65);q.r[5]=sin(.65);q.r[7]=-q.r[5];run(q,480,.61,0,0);}
  check(-limited.vz<9&&free.vz<limited.vz-5,"Speed assist");
  limited.vz=-20;limited.step(.6,0,0,0);check(-limited.vz>19,"No velocity clipping");
  Dynamics light=quad(0,11,480),heavy=quad(0,11,900);
  run(light,240,.6,0,0);run(heavy,240,.6,0,0);
  check(light.vy>heavy.vy*1.5,"Mass effect");
  System.out.printf("60%% stick at 1s, 480g %.2f m/s, 900g %.2f m/s%n",light.vy,heavy.vy);
  Dynamics slow=quad(0,15,60),fast=quad(0,15,8);
  run(slow,10,.8,0,0);run(fast,10,.8,0,0);
  check(fast.rpm[0]>slow.rpm[0]*1.5,"Motor delay");
  Dynamics small=quad(0,13,96),large=quad(0,13,147);
  run(small,300,.61,0,0);run(large,300,.61,0,0);
  check(abs(small.vy-large.vy)>.1,"Propeller loading");
  Dynamics cam=quad(2,-1,0);
  run(cam,5*240,.5,0,0);run(cam,8*240,.5,1,0);double dist=-cam.z;
  run(cam,8*240,.5,0,0);check(cam.speed<.2&&-cam.z>dist+2&&abs(cam.alt-2.5)<.2,"Hover braking");
  Dynamics coast=quad(0,-1,0);coast.airborne=true;coast.y=100;coast.vx=20;coast.cut=true;
  run(coast,240,0,0,0);
  check(coast.vx>10&&coast.vx<20&&coast.vy< -7,"Coast");
  System.out.println("PASS controls, workshop, profile migration and independent flight behavior");
 }
}
