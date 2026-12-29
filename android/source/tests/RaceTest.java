package studio.north.fpv;
public class RaceTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
    Dynamics f=new Dynamics(new Atlas(3));f.race=true;f.wind=0;
    f.reset(false,false,false);
    double at=0;
    for(int i=0;i<240*18;i++){
        f.step(1,0,0,0);if(at==0&&-f.vz*3.6>=300)at=f.time;
    }
    System.out.printf("0-300 %.3f s, 18s %.3f km/h, altitude %.2f m, distance %.1f m %s%n",at,-f.vz*3.6,f.alt,-f.z,f.impact);
    check(at>3.9&&at<4.1&&Math.abs(-f.vz*3.6-350)<.1&&f.impact.isEmpty());
    f.y=f.lockY=350;
    for(int i=0;i<480;i++)f.step(1,0,0,1);
    System.out.printf("Full bank 2s heading %.1f degrees, speed %.1f km/h%n",Math.toDegrees(f.heading),f.speed*3.6);
    check(f.vx>20&&f.heading<-.5&&f.speed<96);
    for(int i=0;i<1200;i++)f.step(0,0,0,0);
    check(f.speed<2);
    f.reset(false,true,true);f.step(1,0,0,0);check(f.wait&&!f.arm(true,1));check(f.arm(true,0));
    for(int i=0;i<700;i++)f.step(0,0,0,0);
    check(Math.abs(f.alt-2.5)<.05);
    f.reset(false,false,false);f.x=13.8;f.y=f.lockY=3;f.vz=-97;f.airborne=true;
    for(int i=0;i<100;i++)f.step(1,0,0,0);
    check(f.impact.equals("Obstacle strike"));
    for(int id=0;id<4;id++){
        f=new Dynamics(new Atlas(id));f.race=true;f.reset(false,false,false);
        for(int i=0;i<750;i++)f.step(0,0,0,0);
        check(f.impact.isEmpty()&&Math.abs(f.alt-2.5)<.1);
    }
    System.out.println("PASS Rocket 350");
 }
}
