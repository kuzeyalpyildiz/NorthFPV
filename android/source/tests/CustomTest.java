package studio.north.fpv;
import static java.lang.Math.*;
public class CustomTest {
 static void verify(boolean ok){if(!ok)throw new AssertionError();}
 static Dynamics run(int limit,int accel,int brake){
  Dynamics f=new Dynamics(new Atlas(3));f.build=new Dynamics.Build();f.race=true;f.wind=0;
  f.build.set(0,limit);f.build.set(1,accel);f.build.set(2,brake);f.build.set(5,-25);f.reset(false,false,false);
  verify(f.camPitch==-25);
  return f;
 }
 public static void main(String[] args){
  for(int limit:new int[]{10,140,500}){
   Dynamics f=run(limit,18,16);
   for(int i=0;i<240*14;i++)f.step(1,0,0,0);
   System.out.printf("Custom %d km/h: %.3f, %.2f m altitude%n",limit,f.peak*3.6,f.alt);
   verify(abs(f.peak*3.6-limit)<.01&&f.impact.isEmpty()&&abs(f.alt-2.5)<.05);
   f.wind=7;f.y=f.lockY=350;
   for(int i=0;i<720;i++)f.step(1,.6,-.5,1);
   verify(f.peak*3.6<=limit+.001&&f.y>350&&abs(toDegrees(f.bank)-55)<.1&&f.camPitch==-25);
  }
  Dynamics a=run(140,50,50),b=run(140,10,2);
  for(int i=0;i<240;i++){a.step(1,0,0,0);b.step(1,0,0,0);}
  verify(a.speed>b.speed*2);
  for(int i=0;i<1500;i++){a.step(1,0,0,0);b.step(1,0,0,0);}
  for(int i=0;i<360;i++){a.step(0,0,0,0);b.step(0,0,0,0);}
  verify(a.speed<2&&b.speed>30);
  a.build.reset();verify(a.build.v[5]==0&&a.build.v[10]==1);
  System.out.println("PASS Custom flight and defaults");
 }
}
