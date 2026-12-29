package studio.north.fpv;
import static java.lang.Math.*;
public class StressTest {
 public static void main(String[] args){
  java.util.Random random=new java.util.Random(6);
  Dynamics rocket=new Dynamics(new DynamicsTest.Flat());rocket.build=new Dynamics.Build();rocket.race=true;rocket.wind=0;rocket.reset(false,false,false);
  int[] spec=rocket.build.v;spec[0]=500;spec[1]=50;spec[2]=2;spec[18]=50;
  for(int k=0;k<7200;k++)rocket.step(1,0,0,0);
  if(!(rocket.peak*3.6>499.9&&rocket.peak*3.6<500.1))throw new AssertionError("Low drag governor");
  for(int k=0;k<480;k++)rocket.step(0,0,0,0);
  if(!(rocket.speed<110))throw new AssertionError("Low drag braking");
  for(int i=0;i<4;i++){
   double maxV=0,maxR=0,maxE=0;
   for(int n=0;n<100;n++){
    Dynamics f=new Dynamics(new DynamicsTest.Flat());Dynamics.Build b=new Dynamics.Build();b.select(i);
    for(int j=0;j<20;j++)b.set(j,(n==0||n>=2&&random.nextBoolean())?b.low(j):b.high(j));
    f.configure(b);f.race=i==3;f.reset(i==2,false,false);f.y=f.lockY=1200;f.wind=11;f.airborne=true;
    for(int k=0;k<2400;k++){
      f.step(.55+.45*sin(k*.013),cos(k*.032),sin(k*.021),cos(k*.009));
      if(!Double.isFinite(f.speed+f.wx+f.wy+f.wz+f.bank)||!f.impact.isEmpty())throw new AssertionError("Build "+i+" at "+k+" "+java.util.Arrays.toString(b.v));
      maxV=max(maxV,f.speed);maxR=max(maxR,sqrt(f.wx*f.wx+f.wy*f.wy+f.wz*f.wz));
      maxE=max(maxE,abs(f.r[0]*f.r[0]+f.r[1]*f.r[1]+f.r[2]*f.r[2]-1));
    }
   }
   System.out.printf("PASS %s, 100 stress runs. Peak %.1f m/s, %.1f rad/s, basis drift %.8g%n",Dynamics.Build.names[i],maxV,maxR,maxE);
   if(maxE>1e-7||maxV>175||maxR>70)throw new AssertionError();
  }
 }
}
