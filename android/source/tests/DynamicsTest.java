package studio.north.fpv;

import static java.lang.Math.*;
public class DynamicsTest {
    static class Flat implements Dynamics.Surface {
        public double ground(double x,double z){return 0;}
        public double support(double x,double y,double z){return 0;}
        public boolean water(double x,double z){return false;}
        public boolean strike(double x,double y,double z){return false;}
    }
    static Dynamics f=new Dynamics(new Flat());
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void run(double seconds,double t,double yaw,double p,double r){
        for(int i=0;i<round(seconds/Dynamics.DT);i++)f.step(t,yaw,p,r);
        System.out.printf("t %.2f  pos %.2f %.2f %.2f  speed %.3f  %s%n",f.time,f.x,f.y,f.z,f.speed,f.impact);
    }
    public static void main(String[] args){
        f.wind=0;f.reset(false,true,false);f.y=60;f.step(0,0,0,0);
        check(abs(f.vy/Dynamics.DT+9.80665)<1e-6);
        run(.6,0,0,0,0);check(f.vy< -5.2&&f.vy> -6);
        f.reset(false,false,false);run(1,0,0,0,0);check(f.y==.16);
        run(1.4,.53,0,0,0);double at=f.y;run(.3,0,0,0,0);check(at>4&&f.y>at);
        run(7,0,0,0,0);check(f.impact.equals("Hard landing"));
        f.reset(false,false,false);f.y=50;run(.28,0,0,0,1);check(f.r[4]<-.85);run(.3,0,0,0,0);check(f.r[4]<-.85);
        f.reset(true,false,false);run(5,.5,0,0,0);check(abs(f.y-2.66)<.06);
        run(4,.5,0,1,0);double brake=f.z;run(6,.5,0,0,0);check(f.speed<.1&&brake-f.z>2&&brake-f.z<18);
        for(int wind:new int[]{4,9}){
            f.wind=wind;run(3,.5,0,.6,0);run(8,.5,0,0,0);double x=f.x,z=f.z;run(12,.5,0,0,0);
            check(hypot(f.x-x,f.z-z)<.5&&!f.braking);
        }
        f.wind=0;run(118,1,0,0,0);check(f.y>440);
        run(180,.5,0,1,0);check(f.z< -1500&&f.impact.isEmpty());
        f.reset(false,false,false);f.y=600;f.vx=10;f.x=8000;run(1,.45,0,0,0);check(f.impact.isEmpty());
        System.out.println("PASS physics");
    }
}
