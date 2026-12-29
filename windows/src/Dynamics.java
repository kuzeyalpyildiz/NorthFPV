package studio.north.fpv;

import static java.lang.Math.*;
import java.util.Arrays;

/** Local East, Up, South coordinates in SI. Columns of R are right, thrust and tail.
 * Rotation is integrated with the exponential map of the body rate vector. */
final class Dynamics {
    static final double G=9.80665, DT=1.0/240;
    interface Surface {
        double ground(double x,double z);
        double support(double x,double y,double z);
        boolean strike(double x,double y,double z);
        boolean water(double x,double z);
    }
    final double[] r={1,0,0,0,1,0,0,0,1},rpm=new double[4],motors=new double[4],stepR=new double[9];
    final Surface surface;
    double x,y,z,vx,vy,vz,wx,wy,wz,speed,time,alt,heading,rateScale=1,tiltOffset;
    double thrust,sag,wash,windX,windZ,airSpeed,motorLoad,accumulator;
    double homeX,homeZ;
    double lockX,lockY,lockZ,brakeTime,biasX,biasZ;
    boolean braking,airborne,cut,hover,wait;
    String impact="";
    // Flight profile
    double mass=.68, maxNewtons=40.8, rate=640, expo=.53, tilt=15, gimbal=-12, fov=112, wind=1.5;
    double camPitch,translational,axialFlow;
    int volume=22;
    int weather;
    double breeze(){
        double gust=.62*sin(time*.49+x*.013)+.38*sin(time*1.93-z*.046);
        return wind*(weather==4?1.65+.48*gust:weather==5?1.18+.35*gust:weather==3?1.23+.19*gust:weather==2?.45:1.0);
    }
    Dynamics(Surface s){surface=s;}
    static double limit(double v,double min,double max){return max(min,min(max,v));}
    static double cap(double v,double n){return limit(v,-n,n);}
    static double square(double a){return a*a;}
    double height(){return .16;}
    double heading(){return race||hover?heading:atan2(r[2],r[8]);}
    void level(double angle){
        Arrays.fill(r,0);r[4]=1;r[0]=r[8]=cos(angle);r[2]=sin(angle);r[6]=-r[2];
    }
    void reset(boolean camera,boolean manual,boolean inhibit){
        homeX=homeZ=0;
        x=z=vx=vy=vz=wx=wy=wz=speed=time=alt=heading=thrust=sag=wash=airSpeed=motorLoad=accumulator=0;
        y=surface.ground(0,0)+height();level(0);
        bank=climb=drive=peak=lateral=translational=axialFlow=0;
        hover=camera;cut=manual;wait=inhibit;airborne=false;impact="";
        Arrays.fill(rpm,0);Arrays.fill(motors,0);
        biasX=biasZ=lockX=lockZ=brakeTime=0;lockY=y+2.5;braking=false;
        rateScale=1;tiltOffset=0;camPitch=race?baseTilt():hover?gimbal:tilt;
    }
    void platform(double px,double py,double pz){
        homeX=lockX=x=px;homeZ=lockZ=z=pz;
        y=py+height();lockY=y+2.5;
    }
    void setMode(boolean camera){
        if(hover==camera)return;
        heading=atan2(r[2],r[8]);hover=camera;tiltOffset=0;
        biasX=biasZ=0;lockX=x;lockZ=z;lockY=y+(airborne?0:2.5);braking=false;
    }
    boolean neutral(float t){return hover?abs(t-.5)<.055:t<.056;}
    boolean arm(boolean on,float t){
        if(on&&cut&&!neutral(t))return false;
        if(on&&cut){
            biasX=biasZ=0;lockX=x;lockZ=z;lockY=y+(airborne?0:2.5);braking=false;
            wait=false;
        }
        cut=!on;return true;
    }
    double response(double x){return x*(1-expo+expo*x*x)*toRadians(rate)*rateScale;}
    double hoverStick(){
        double need=G*mass/maxNewtons;
        return (sqrt(square(.18)+4*.812*(need-.008))-.18)/1.624;
    }
    private void integrate(){
        double u=wx*DT,v=wy*DT,w=wz*DT,k=u*u+v*v+w*w;
        if(k<1.e-24)return;
        double t=sqrt(k),s=sin(t)/t,c=k<1.e-10?.5:(1-cos(t))/k;
        double[] d=stepR;
        d[0]=1-c*(v*v+w*w);d[1]=c*u*v-s*w;d[2]=c*u*w+s*v;
        d[3]=c*u*v+s*w;d[4]=1-c*(u*u+w*w);d[5]=c*v*w-s*u;
        d[6]=c*u*w-s*v;d[7]=c*v*w+s*u;d[8]=1-c*(u*u+v*v);
        for(int i=0;i<9;i+=3){
            double a=r[i],b=r[i+1],f=r[i+2];
            r[i]=a*d[0]+b*d[3]+f*d[6];r[i+1]=a*d[1]+b*d[4]+f*d[7];r[i+2]=a*d[2]+b*d[5]+f*d[8];
        }
    }
    void advance(double elapsed,float[] stick){
        accumulator+=min(.18,max(0,elapsed));
        while(accumulator>=DT&&impact.isEmpty()){
            step(stick[0],stick[1],stick[2],stick[3]);accumulator-=DT;
        }
    }
    void step(double throttle,double yaw,double pitch,double roll){
        if(!impact.isEmpty())return;
        if(wait){if(!neutral((float)throttle))return;wait=false;}
        time+=DT;
        if(race){chaseStep(throttle,yaw,pitch,roll);return;}
        double floor=surface.support(x,y,z);
        alt=max(0,y-floor-height());
        int[] gear=build==null?null:build.v;
        boolean micro=build!=null&&build.type==1;
        double m=gear!=null?mass:hover?.91:mass;
        double span=gear!=null?gear[14]*.001:hover?.335:.225;
        double prop=gear!=null?gear[13]*.001:hover?.204:.127;
        double arm=span*.35355339,torque=prop*(micro?.09:.105);
        double ix=m*span*span*.078,iy=ix*1.74,iz=ix*.91;
        double areaScale=pow(span/(hover?.335:.225),1.75)*(gear==null?1:gear[18]*.01);
        // A light, spatially varying wind field. Zero wind is fully calm.
        double phase=time*.75+.021*x-.013*z;
        double wind=breeze();
        windX=wind*(.79+.16*sin(phase)+.075*sin(time*2.02+.03*z));
        windZ=wind*(.27*cos(phase*.81)+.09*sin(time*1.84));
        double windY=wind*.047*sin(.061*x+.087*z+time*1.75)*min(1,alt/3);
        double ax=vx-windX,ay=vy-windY,az=vz-windZ;
        double u=ax*r[0]+ay*r[3]+az*r[6],v=ax*r[1]+ay*r[4]+az*r[7],w=ax*r[2]+ay*r[5]+az*r[8];
        airSpeed=sqrt(ax*ax+ay*ay+az*az);
        double density=exp(-max(-500,y)/8500);
        // Disk loading sets induced velocity. Clean translational flow improves efficiency,
        // axial climb unloads the props. Filter the wake, never the pilot's stick.
        double disk=PI*prop*prop;
        double induced=sqrt(m*G/(2*1.225*density*disk));
        double plane=hypot(u,w);
        translational+=(plane*plane/(plane*plane+4*induced*induced)-translational)*(1-exp(-DT/.11));
        axialFlow+=(v-axialFlow)*(1-exp(-DT/.055));
        double advance=limit(axialFlow/(induced*9),-.055,.36);
        double maxT=(hover&&gear==null?25.2:maxNewtons)*.25*density*square(1-sag)
                *(1+.065*translational-advance);
        double desiredX=0,desiredY=0,desiredZ=0,collective=0;
        if(!cut&&hover){
            // Cascaded position, velocity and attitude loops. The camera is stabilized independently.
            double yawRate=-yaw*1.85*rateScale*(gear==null?1:gear[8]*.01);
            heading+=yawRate*DT;
            double ch=cos(heading),sh=sin(heading);
            double mag=hypot(roll,pitch),tx=0,tz=0;
            if(mag>.06){
                double scale=(gear==null?11:gear[0]/3.6)*rateScale*min(1,(mag-.06)/.94)/mag;
                tx=(roll*ch-pitch*sh)*scale;tz=(-pitch*ch-roll*sh)*scale;
                braking=true;brakeTime=0;
            }else{
                if(braking&&(hypot(vx,vz)<.30||(brakeTime+=DT)>3.2)){lockX=x;lockZ=z;braking=false;}
                if(!braking){tx=cap(1.32*(lockX-x),4);tz=cap(1.32*(lockZ-z),4);}
            }
            double up=gear==null?4.5:gear[4],down=gear==null?3.4:up*.75;
            double stick=throttle*2-1;
            if(abs(stick)>.11)lockY+=copySign((abs(stick)-.11)/.89*(stick>0?up:down),stick)*DT;
            lockY=limit(lockY,max(floor+height(),y-max(3.2,down*.65)),max(floor+height(),y+max(3.2,up*.65)));
            double lift=G+cap(3.5*(limit(2*(lockY-y),-down,up)-vy),5.5);
            double drag=(.24*1.28+.6125*.033*hypot(tx-windX,tz-windZ))/m;
            double dx=2.2*(tx-vx)+drag*(tx-windX)+biasX,dz=2.2*(tz-vz)+drag*(tz-windZ)+biasZ;
            // When horizontal thrust saturates, keep correcting cross-track drift.
            // Reject only the component that would wind up the saturated direction.
            double acc=hypot(dx,dz),bankLimit=gear==null?6.2:lift*tan(toRadians(gear[3]));
            if(airborne){
                double rx=tx-vx,rz=tz-vz;
                double speed2=tx*tx+tz*tz;
                if(acc>=bankLimit&&speed2<.01){rx=rz=0;}
                double outward=acc<bankLimit?0:max(0,(rx*tx+rz*tz)/max(.01,speed2));
                biasX=cap(biasX+DT*1.15*(rx-outward*tx),2.4);
                biasZ=cap(biasZ+DT*1.15*(rz-outward*tz),2.4);
            }
            double factor=min(1,bankLimit/(acc+1.e-9));dx*=factor;dz*=factor;
            double length=sqrt(dx*dx+lift*lift+dz*dz);dx/=length;dz/=length;
            double dy=lift/length;
            // Body error = local up cross commanded thrust direction.
            double ex=dx*r[2]+dy*r[5]+dz*r[8],ez=-(dx*r[0]+dy*r[3]+dz*r[6]);
            double dot=r[1]*dx+r[4]*dy+r[7]*dz;
            double gain=min(3.9,7*acos(cap(dot,1)))/max(1.e-7,hypot(ex,ez));
            desiredX=ex*gain;desiredZ=ez*gain;
            if(dot<-.98&&abs(ex)+abs(ez)<.001)desiredX=3.9;
            double diff=heading-atan2(r[2],r[8]);
            desiredY=cap(6*atan2(sin(diff),cos(diff))+yawRate,3.4);
            collective=m*lift/max(.68,r[4])*.25;
        }else if(!cut){
            desiredX=-response(pitch);desiredY=-(gear==null?.78:.01*gear[8])*response(yaw);desiredZ=-response(roll);
            collective=maxT*(.008+.18*throttle+.812*throttle*throttle);
            // Optional soft governor only cuts power when thrust is adding horizontal
            // speed. Coasting, dives and wind can overshoot the selected target.
            if(gear!=null&&gear[0]>0){
                double groundSpeed=hypot(vx,vz);
                double alongThrust=(vx*r[1]+vz*r[7])/max(.01,groundSpeed);
                if(alongThrust>.025){
                    double headroom=gear[0]/3.6-groundSpeed;
                    double available=m*(max(0,headroom)*2.5+.18)/(4*alongThrust);
                    collective=min(collective,available);
                }
            }
        }
        // Rate controller with gyroscopic compensation, X-frame mixer, air-mode desaturation.
        double motorTime=gear==null?(hover?.047:.021):gear[15]*.001;
        double k=min(hover?16:44,.82/motorTime);
        double mx=((desiredX-wx)*k*ix+(iz-iy)*wy*wz)/(4*arm);
        double my=((desiredY-wy)*k*iy+(ix-iz)*wx*wz)/(4*torque);
        double mz=((desiredZ-wz)*k*iz+(iy-ix)*wx*wy)/(4*arm);
        double[] q=motors;
        q[0]=mx+my-mz;q[1]=mx-my+mz;q[2]=-mx+my+mz;q[3]=-mx-my-mz;
        double high=max(max(q[0],q[1]),max(q[2],q[3])),low=min(min(q[0],q[1]),min(q[2],q[3]));
        double idle=maxT*.003,scale=min(1,(maxT-idle)/(high-low+1.e-9));
        collective=limit(collective,idle-scale*low,maxT-scale*high);
        // Descending through the rotor wake reduces lift and produces small differential disturbances.
        double inWake=limit((-v/induced-.42)/.7,0,1)*max(0,1-plane/induced)*limit(alt/(prop*9),0,1);
        wash+=(inWake-wash)*(1-exp(-DT/.096));
        double groundBoost=1+.08*exp(-alt/prop)*max(0,r[4]);
        thrust=0;double load=0;
        for(int j=0;j<4;j++){
            double target=cut?0:sqrt(limit((collective+q[j]*scale)/maxT,0,1));
            double tau=motorTime*(rpm[j]>target?1.34:1);
            rpm[j]+=(target-rpm[j])*(1-exp(-DT/tau));
            double f=rpm[j]*rpm[j];
            double loss=wash*(.128+.085*sin(time*(47+j*5.5)+2*j));
            // Local axial speed changes across the disk during fast body rotations.
            double dv=arm*((j<2?1:-1)*wx+(j==0||j==3?-1:1)*wz);
            loss+=cap(dv/(12*induced),.06);
            q[j]=maxT*f*(1-loss)*groundBoost;thrust+=q[j];load+=f*rpm[j]*.25;
        }
        // Reversible pack voltage sag. No artificial depletion timer.
        sag+=(.084*load-sag)*(1-exp(-DT/(.084*load>sag?.16:.71)));motorLoad=load;
        double px=wx,py=wy,pz=wz;
        wx+=DT*((arm*(q[0]+q[1]-q[2]-q[3])-(iz-iy)*py*pz)/ix-.48*px);
        wy+=DT*((torque*(q[0]-q[1]+q[2]-q[3])-(ix-iz)*px*pz)/iy-.62*py);
        wz+=DT*((arm*(-q[0]+q[1]+q[2]-q[3])-(iy-ix)*px*py)/iz-.48*pz);
        integrate();
        // Component drag keeps a shallow dive from acting like a deployed parachute.
        double rotor=(hover?.24:micro?.153:.073)*areaScale*(.12+sqrt(thrust/(G*m)));
        double rho=.6125*density*airSpeed*areaScale;
        double fx=-u*(rho*(hover?.034:micro?.025:.012)+rotor);
        double fy=thrust-v*(rho*(hover?.063:micro?.051:.024)+rotor*.35);
        double fz=-w*(rho*(hover?.032:micro?.024:.011)+rotor);
        vx+=DT*(fx*r[0]+fy*r[1]+fz*r[2])/m;
        vy+=DT*((fx*r[3]+fy*r[4]+fz*r[5])/m-G);
        vz+=DT*(fx*r[6]+fy*r[7]+fz*r[8])/m;
        speed=sqrt(vx*vx+vy*vy+vz*vz);
        peak=max(peak,hypot(vx,vz));
        int samples=max(1,(int)ceil(speed*DT/.085));
        for(int n=0;n<samples;n++){
        double oldY=y;
        x+=vx*DT/samples;y+=vy*DT/samples;z+=vz*DT/samples;
        floor=surface.support(x,oldY,z);
        if(y<=floor+height()){
            if(surface.water(x,z)&&floor<=surface.ground(x,z)+.001)impact="Water landing";
            else if(airborne&&(vy< -4.25||r[4]<.72||hypot(vx,vz)>7))impact="Hard landing";
            y=floor+height();vy=max(0,vy);
            double friction=max(0,1-.65*G*DT/max(.001,hypot(vx,vz)));
            vx*=friction;vz*=friction;airborne=false;
            if(!hover)heading=atan2(r[2],r[8]);
            wx=wy=wz=0;level(heading);
        }else if(y-floor>.22)airborne=true;
        if(impact.isEmpty()&&surface.strike(x,y,z))impact="Obstacle strike";
        if(!impact.isEmpty()||y<=floor+height())break;
        }
        alt=max(0,y-floor-height());
        camPitch+=(limit((hover?gimbal:tilt)+tiltOffset,-90,60)-camPitch)*(1-exp(-DT/.14));
    }
    static final class Build {
        static final String[] names={"Freestyle","Micro whoop","Camera","Rocket"};
        static final String[] labels={"Cruise target","Acceleration","Braking","Bank limit","Climb rate","Camera tilt","Field of view","Chase angle","Yaw response","Start view","Finish","Flight mass","Static thrust","Prop diameter","Wheelbase","Motor lag","Roll & pitch","Stick expo","Air drag","Power limit"};
        static final String[] units={" km/h"," m/s²"," m/s²","°"," m/s","°","°","°","%","",""," g"," N"," mm"," mm"," ms","°/s","%","%","%"};
        static final String[] paints={"Azure","Ember","Mint","Violet","Frost","Volt"};
        static final int[][] defaults={
          {0,18,16,55,12,24,114,12,85,0,5,680,440,127,225,20,700,48,100,100},
          {0,10,8,50,8,14,108,18,80,0,3,42,19,40,75,12,580,50,100,100},
          {40,6,6,34,5,-15,86,16,100,0,4,910,252,204,335,46,400,38,100,100},
          {140,18,16,55,12,0,110,10,100,0,1,0,0,0,0,0,0,0,100,100}
        };
        static final int[] lo={10,2,2,15,2,-75,70,0,25,0,0,280,140,95,185,8,180,0,50,40};
        static final int[] hi={500,50,50,80,50,60,135,50,200,1,5,1300,850,160,300,60,1200,85,180,100};
        static final int[] step={10,2,2,5,2,2,2,2,5,1,1,10,5,1,5,2,20,1,5,5};
        static final int[][] hardware={{11,12,13,14,15},{11,12,13,14,15},{11,12,13,14,15},{0,1,2,3,4}};
        static final int[][] controls={{16,17,8,19,18,0},{16,17,8,19,18,0},{0,3,4,8,18},{8,18}};
        static final int[] camera={5,6,7,9};
        final int[][] slots={defaults[0].clone(),defaults[1].clone(),defaults[2].clone(),defaults[3].clone()};
        int type=3;int[] v=slots[3];
        void select(int index){type=max(0,min(3,index));v=slots[type];}
        int[] fields(int tab){return tab==0?hardware[type]:tab==1?controls[type]:camera;}
        int low(int i){
            if(type<2&&i==0)return 0;
            if(type==1&&i>=11&&i<=15)return new int[]{22,8,30,65,6}[i-11];
            if(type==2&&i>=11&&i<=15)return new int[]{400,150,145,265,16}[i-11];
            if(type==2&&i==4)return 1;
            return lo[i];
        }
        int high(int i){
            if(type<2&&i==0)return type==0?200:90;
            if(type==1&&i>=11&&i<=15)return new int[]{110,55,55,100,32}[i-11];
            if(type==2&&i>=11&&i<=15)return new int[]{1800,520,265,450,80}[i-11];
            if(type==2){if(i==0)return 85;if(i==3)return 50;if(i==4)return 10;}
            return hi[i];
        }
        int increment(int i){
            if(type==1&&(i==11||i==12||i==14)||type==2&&i==4)return 1;
            if(type==2&&i==0)return 5;
            return step[i];
        }
        void set(int i,int value){
            if(type==3&&i>=11&&i<=17)return;
            v[i]=max(low(i),min(high(i),value));
            if(type!=3){
                if(i==14)v[13]=min(v[13],(int)(v[14]*.68));
                if(i==13)v[14]=max(v[14],(int)ceil(v[13]/.68));
            }
        }
        void change(int i,int d){set(i,v[i]+increment(i)*d);}
        void reset(){System.arraycopy(defaults[type],0,v,0,v.length);}
        double ratio(){return v[12]*.1*(type<2?v[19]*.01:1)/(v[11]*.001*G);}
        String value(int i){return i==0&&type<2&&v[0]==0?"Off":i==10?paints[v[10]]:i==9?(v[i]==0?"FPV":"Chase"):i==12?v[i]/10f+" N":v[i]+units[i];}
        interface Read{int get(String key,int fallback);}
        interface Write{void put(String key,int value);}
        void load(Read r){
            for(int t=0;t<4;t++){
                select(t);
                for(int i=0;i<v.length;i++)set(i,r.get("hangar-"+t+"-"+i,t==3&&i<11?r.get("build15-"+i,v[i]):v[i]));
            }
            select(r.get("airframe",r.get("build15-0",-1)<0?1:3));
        }
        void save(Write w){
            w.put("airframe",type);
            for(int i=0;i<v.length;i++)w.put("hangar-"+type+"-"+i,v[i]);
        }
    }
    void configure(Build selected){
        build=selected;
        if(build==null)return;
        int[] a=build.v;
        fov=a[6];tilt=gimbal=a[5];
        if(build.type!=3){
            mass=a[11]*.001;maxNewtons=a[12]*.1*(build.type<2?a[19]*.01:1);
            rate=a[16];expo=a[17]*.01;
        }
    }
    Build build;
    double baseTilt(){return build==null?0:build.v[5];}
    boolean race;
    double bank,climb,drive,peak,lateral;
    static final double VMAX=350/3.6;
    void chaseStep(double throttle,double yaw,double pitch,double roll){
        final double dt=DT;
        double floor=surface.support(x,y,z);
        double wind=breeze();
        windX=wind*(.72+.2*sin(.6*time+.019*x));
        windZ=wind*.26*cos(.75*time-.013*z);
        double s=sin(heading),c=cos(heading);
        double forward=-s*vx-c*vz,side=c*vx-s*vz;
        double along=forward+s*windX+c*windZ;
        double cross=side-c*windX+s*windZ;
        airSpeed=hypot(hypot(along,cross),vy);
        drive+=((cut?0:throttle)-drive)*(1-exp(-dt/.075));
        int[] spec=build==null?null:build.v;
        if(spec!=null)yaw*=spec[8]*.01;
        bank+=((cut?0:toRadians(spec==null?76:spec[3])*cap(roll*rateScale,1))-bank)*(1-exp(-dt/.135));
        double turn=G*tan(bank)+yaw*14*rateScale;
        lateral=cut?0:cap(turn,43);
        double yawRate=cut?0:cap(lateral/max(12,abs(forward))+yaw*.85*exp(-abs(forward)/18),2.3);
        double a=31.95*(drive-along*abs(along)/(VMAX*VMAX));
        a-=abs(forward)*(.23*square(sin(bank))+.09*abs(yaw));
        if(!cut)a-=min(18,max(0,forward)*.9)*max(0,1-4*drive);
        if(spec!=null&&!cut){
            // Horizontal speed controller with separate acceleration and braking limits.
            double target=drive*spec[0]/3.6;
            // Feed forward only enough thrust to offset the drag at the requested
            // cruise. Above target, aerodynamic drag must still remove energy.
            double Cd=.0034*spec[18]*.01;
            double drag=Cd*along*abs(along);
            double trim=Cd*square(limit(forward,0,target));
            double available=spec[1]+.0034*square(target);
            double command=limit(3*(target-forward),-spec[2],spec[1]);
            a=min(available,command+trim)-drag;
            a-=abs(forward)*(.15*square(sin(bank))+.05*abs(yaw));
        }
        double sideAccel=lateral-3.6*side-.25*cross;
        double vertical=-G;
        if(!cut){
            if(abs(pitch)>.035)lockY-=pitch*(spec==null?8+.43*abs(forward):spec[4])*dt;
            lockY=limit(lockY,y-16,y+16);
            vertical=cap((cap(3*(lockY-y),52)-vy)*4,31);
            if(!airborne&&time<1.5&&pitch<=0)vertical=max(vertical,9);
        }else{sideAccel=-.25*cross;vertical-=.012*vy*abs(vy);}
        // A common thrust budget for acceleration, bank and lift. The body must
        // divert thrust to turn or climb, and cannot create lift while disarmed.
        if(!cut){
            double maxForce=spec==null?37:hypot(spec[1],G)*1.25+7;
            double force=hypot(hypot(max(0,a),sideAccel),vertical+G);
            double mix=min(1,maxForce/max(.001,force));
            if(a>0)a*=mix;
            sideAccel*=mix;vertical=(vertical+G)*mix-G;
            motorLoad=min(1,force/maxForce);thrust=force*mix;
        }else{motorLoad=thrust=0;}
        if(spec!=null&&!cut){
            // Limit acceleration into the cruise target rather than resetting velocity.
            double ground=hypot(forward,side);
            if(ground>.1){
                double alongSpeed=(forward*a+side*sideAccel)/ground;
                double turnAccel=(forward*sideAccel-side*a)/ground;
                double request=(spec[0]/3.6-ground)*3-.5*dt*turnAccel*turnAccel/ground;
                double reduction=min(spec[2],max(0,alongSpeed-request));
                a-=reduction*forward/ground;sideAccel-=reduction*side/ground;
            }
        }
        vx+=(-s*a+c*sideAccel)*dt;vz+=(-c*a-s*sideAccel)*dt;
        vy+=vertical*dt;heading-=yawRate*dt;
        climb+=(atan2(vy,max(13,abs(forward)))-climb)*(1-exp(-dt/.115));
        camPitch+=(baseTilt()+tiltOffset-camPitch)*(1-exp(-dt/.12));
        for(int k=0;k<4;k++)rpm[k]+=((cut?0:.32+.68*sqrt(drive))-rpm[k])*.12;
        speed=hypot(hypot(vx,vz),vy);peak=max(peak,hypot(vx,vz));
        // Sample the path inside each physics tick so a thin pole cannot be skipped at speed.
        int steps=max(1,(int)ceil(speed*dt/.09));
        for(int i=0;i<steps;i++){
            double prev=y;
            x+=vx*dt/steps;z+=vz*dt/steps;y+=vy*dt/steps;
            floor=surface.support(x,prev,z);
            if(y<=floor+height()){
                if(surface.water(x,z)&&floor<=surface.ground(x,z)+.001)impact="Water landing";
                else if(airborne&&(vy< -4.25||hypot(vx,vz)>7))impact="Hard landing";
                y=floor+height();vy=max(0,vy);vx*=.7;vz*=.7;airborne=false;
                if(!cut)lockY=y;
            }else if(y-floor>.22)airborne=true;
            if(surface.strike(x,y,z))impact="Obstacle strike";
            if(!impact.isEmpty())break;
        }
        alt=max(0,y-floor-height());
    }
}
