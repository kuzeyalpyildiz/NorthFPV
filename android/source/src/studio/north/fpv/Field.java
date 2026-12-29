package studio.north.fpv;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.Arrays;
import static java.lang.Math.*;

/** Standalone Android canvas practice field for devices without working WebGL. */
final class Field extends View {
    private static final int LIME=0xffc6fc43, INK=0xff111e29, WHITE=0xfff8fcff;
    private final MainActivity activity;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final Typeface bold;
    private final double[] rotation=new double[9],cam=new double[9];
    private final float[] axes=new float[4],raw=new float[64],mid=new float[64],pos=new float[4],neg=new float[4];
    private final int[] map=new int[4],pointer={-1,-1};
    private final double[] cx=new double[8],cy=new double[8],cz=new double[8];
    private final String[] prompts={"Center both sticks, including throttle","Throttle fully up","Throttle fully down","Yaw right","Yaw left","Pitch forward","Pitch back","Roll right","Roll left"};
    private int page=0,step=0;
    private boolean cut,freeze,showHud=true;
    private double rateScale=1,camAdjust;
    private String flash="";
    private long flashUntil=0;
    private boolean crashed;
    private void announce(String text){flash=text;flashUntil=System.nanoTime()+1600000000L;}
    void action(int a){
        if(!radio)return;
        if(page==0&&crashed&&a==9){reset();page=1;invalidate();return;}
        if(page!=1)return;
        String msg=SwitchBank.ACTION[a];
        if(a==17){back();return;}
        if(a==9){reset();invalidate();return;}
        if(a>=6&&a<=8){
            freeze=a==8?!freeze:a==6;last=System.nanoTime();invalidate();return;
        }
        if(freeze)return;
        if(a<=3){
            boolean arm=a==1||a==3&&cut;
            if(arm&&!cut)return;
            if(arm&&((hover&&abs(axes[0]-.5)>.05)||(!hover&&axes[0]>.055))){
                announce(hover?"Center throttle, then arm":"Lower throttle, then arm");invalidate();return;
            }
            cut=!arm;lift=0;
            if(arm&&hover){lockX=x;lockZ=z;lockY=airborne?y:2.6;}
            msg=arm?"Armed":"Disarmed";
        }else if(a==4||a==5){
            if(hover==(a==5))return;
            heading=atan2(rotation[2],rotation[8]);
            hover=a==5;pitchRate=rollRate=yawRate=camAdjust=0;
            if(hover){lockX=x;lockZ=z;lockY=airborne?y:2.6;}
            else lift=airborne?9.80665:0;
            wait=!airborne;
        }else if(a>=10&&a<=12)rateScale=a==10?.58:a==11?1:1.28;
        else if(a>=13&&a<=15){
            double base=hover?-.2:.19;
            double tilt=a==15?base:base+camAdjust+(a==13?1:-1)*PI/36;
            camAdjust=max(-PI/2,min(PI/3,tilt))-base;
            msg="Tilt "+round(toDegrees(camAdjust+base))+"°";
        }else if(a==16)showHud=!showHud;
        announce(msg);invalidate();
    }
    private boolean hover,available,radio,wait,airborne;
    private float w,h;
    private long last;
    private double x,y,z,vx,vy,vz,pitchRate,rollRate,yawRate,heading,lift,lockX,lockY,lockZ,seconds;
    private String message="";
    private Canvas canvas;
    Field(MainActivity a){
        super(a);activity=a;bold=Typeface.createFromAsset(a.getAssets(),"Inter_700Bold.ttf");
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        reset();
    }
    private void reset(){
        x=z=vx=vy=vz=pitchRate=rollRate=yawRate=heading=lift=lockX=lockZ=seconds=0;
        cut=radio&&activity.bank.manualArm();freeze=false;flashUntil=0;crashed=false;
        y=.16;lockY=2.6;airborne=false;
        Arrays.fill(rotation,0);rotation[0]=rotation[4]=rotation[8]=1;
        if(!radio){Arrays.fill(axes,0);axes[0]=hover?.5f:0;}
        wait=radio;message="";pointer[0]=pointer[1]=-1;last=System.nanoTime();
    }
    void back(){if(page==0)activity.finish();else{page=0;reset();invalidate();}}
    void suspend(){if(page==1){page=0;reset();invalidate();}}
    void lost(){available=false;if(radio||page==2){radio=false;page=0;reset();message="Radio disconnected";}invalidate();}
    void input(int axis,float v){if(axis>=0&&axis<64)raw[axis]=v;}
    void packet(){
        available=true;
        if(radio){
            for(int i=0;i<4;i++){
                float d=raw[map[i]]-mid[map[i]],a=pos[i]-mid[map[i]],b=neg[i]-mid[map[i]];
                float u=max(-1,min(1,d*a>=0?d/a:-d/b));
                axes[i]=i==0?(u+1)*.5f:abs(u)<.035?0:u;
            }
        }
        if(page!=1)invalidate();
    }
    private void capture(){
        if(step==0)System.arraycopy(raw,0,mid,0,64);
        else {
            int n=(step-1)/2;
            if(step%2==1){
                float best=.23f;int id=-1;
                for(int k=0;k<64;k++){
                    boolean taken=false;
                    for(int j=0;j<n;j++)if(map[j]==k)taken=true;
                    if(!taken&&abs(raw[k]-mid[k])>best){id=k;best=abs(raw[k]-mid[k]);}
                }
                if(id<0){message="Hold the requested stick at the end of its travel";return;}
                map[n]=id;pos[n]=raw[id];
            }else{
                int id=map[n];
                if((raw[id]-mid[id])*signum(pos[n]-mid[id])>-.23f){message="Move the same stick the opposite way";return;}
                neg[n]=raw[id];
            }
        }
        message="";
        if(++step==9){radio=true;page=0;activity.reserveSticks(map);packet();}
    }
    private static double clamp(double d,double limit){return max(-limit,min(limit,d));}
    private double rate(double a){return rateScale*a*(.47+.53*a*a)*11.17;}
    private static void rotate(double[] m,int a,int b,double t){
        double c=cos(t),s=sin(t);
        for(int n=0;n<9;n+=3){
            double u=m[n+a],v=m[n+b];m[n+a]=c*u+s*v;m[n+b]=c*v-s*u;
        }
    }
    private void physics(double dt){
        if(wait){wait=hover?abs(axes[0]-.5)>.05:axes[0]>.055;if(wait)return;}
        double t=axes[0],yaw=axes[1],pitch=axes[2],roll=axes[3];
        seconds+=dt;
        double ax,ay,az;
        if(cut){
            lift=0;ax=-.125*vx;ay=-9.80665-vy*(.05+.035*abs(vy));az=-.125*vz;
        }else if(hover){
            heading-=yaw*1.85*rateScale*dt;
            double c=cos(heading),s=sin(heading),dx=0,dz=0;
            if(hypot(roll,pitch)>.063){
                dx=(roll*c-pitch*s)*9*rateScale;dz=(-roll*s-pitch*c)*9*rateScale;
                lockX=x+vx*.55;lockZ=z+vz*.55;
            }else{dx=clamp(lockX-x,4);dz=clamp(lockZ-z,4);}
            if(abs(t-.5)>.055)lockY=max(.16,min(240,lockY+(t-.5)*8*dt));
            ax=clamp((dx-vx)*2.5,5.8);az=clamp((dz-vz)*2.5,5.8);
            ay=clamp((clamp((lockY-y)*1.7,4)-vy)*3.4,5);
            Arrays.fill(rotation,0);rotation[4]=1;rotation[0]=rotation[8]=c;rotation[2]=s;rotation[6]=-s;
        }else{
            double lag=1-exp(-dt/.032);
            rollRate+=(rate(roll)-rollRate)*lag;pitchRate+=(rate(pitch)-pitchRate)*lag;yawRate+=(rate(yaw)*.78-yawRate)*lag;
            if(airborne){
                rotate(rotation,1,2,-pitchRate*dt);rotate(rotation,2,0,-yawRate*dt);rotate(rotation,0,1,-rollRate*dt);
            }
            lift+=((.008+.18*t+.812*t*t)*60-lift)*(1-exp(-dt/.044));
            double drag=.125+.016*sqrt(vx*vx+vy*vy+vz*vz);
            ax=rotation[1]*lift-drag*vx;ay=rotation[4]*lift-9.80665-vy*(.06+.035*abs(vy));az=rotation[7]*lift-drag*vz;
        }
        vx+=ax*dt;vy+=ay*dt;vz+=az*dt;
        x+=vx*dt;y+=vy*dt;z+=vz*dt;
        if(y<.16){
            if(airborne&&(vy< -4.3||rotation[4]<.77||hypot(vx,vz)>6)){end("Hard landing");return;}
            y=.16;vy=0;vx*=.92;vz*=.92;airborne=false;
        }else if(y>.21)airborne=true;
        if(hypot(x,z)>450||y>285){end("Outside field");return;}
        for(int j=1;j<=6;j++)if(abs(z+35*j)<.44&&y<6.4){
            double offset=abs(x-gateX(j));
            if(abs(offset-4)<.42||(y>5.75&&offset<4.4)){end("Gate strike");return;}
        }
    }
    private void end(String msg){message=msg;page=0;crashed=true;}
    private double gateX(int j){return j<3?0:(j%2==0?-9:9);}
    // Project convex polygons, clipping against the camera near plane.
    private void face(int color,double... pts){
        int n=pts.length/3;boolean seen=false;
        for(int i=0;i<n;i++){
            double a=pts[3*i]-x,b=pts[3*i+1]-y-.06,c=pts[3*i+2]-z;
            cx[i]=a*cam[0]+b*cam[3]+c*cam[6];cy[i]=a*cam[1]+b*cam[4]+c*cam[7];cz[i]=-(a*cam[2]+b*cam[5]+c*cam[8]);
            if(cz[i]>.09)seen=true;
        }
        if(!seen)return;
        path.rewind();boolean first=true;
        for(int i=0;i<n;i++){
            int j=(i+n-1)%n;
            if((cz[i]>.09)!=(cz[j]>.09)){
                double f=(.09-cz[j])/(cz[i]-cz[j]);
                point(cx[j]+(cx[i]-cx[j])*f,cy[j]+(cy[i]-cy[j])*f,.09,first);first=false;
            }
            if(cz[i]>.09){point(cx[i],cy[i],cz[i],first);first=false;}
        }
        path.close();pen.setColor(color);canvas.drawPath(path,pen);
    }
    private void point(double a,double b,double depth,boolean first){
        float u=(float)(w*.5+w*.39*a/depth),v=(float)(h*.5-w*.39*b/depth);
        if(first)path.moveTo(u,v);else path.lineTo(u,v);
    }
    private void ground(double a,double b,double r,double l,int color){
        face(color,a,0,b,a+r,0,b,a+r,0,b+l,a,0,b+l);
    }
    private void scenery(){
        System.arraycopy(rotation,0,cam,0,9);rotate(cam,1,2,(hover?-.2:.19)+camAdjust);
        canvas.drawColor(0xff8dd1f2);
        for(int i=0;i<36;i++){
            double a=i*PI/18,b=(i+1)*PI/18,peak=150+85*sin(i*7.8);
            face(i%2==0?0xff638ca1:0xff6e9bb1,720*cos(a),-2,720*sin(a),720*cos(b),-2,720*sin(b),690*cos(b),peak,690*sin(b),690*cos(a),150+85*sin((i-1)*7.8),690*sin(a));
        }
        ground(-780,-780,1560,1560,0xff82ad5e);
        for(int i=-12;i<=12;i++){
            ground(i*40,-530,20,1060,0xff85b461);
            ground(i*40,-530,.32,1060,0xff689b53);
            ground(-530,i*40,1060,.32,0xff689b53);
        }
        ground(-6,-246,12,268,0xff4c5b63);
        for(int i=-24;i<2;i++)ground(-.18,i*10,.36,4,WHITE);
        for(int k:new int[]{-1,1}){
            ground(k*5.65,-246,.14,268,WHITE);
            for(int j=-6;j<=10;j++){
                double a=(38+7*sin(j*9))*k,b=-26*j,r=10+3*cos(j*6.7);
                face(0xff705744,a-.55,0,b,a+.55,0,b,a+.55,5,b,a-.55,5,b);
                face(0xff246348,a-4,2,b,a+4,2,b,a,r,b);
                face(0xff398355,a-3,5,b,a+3,5,b,a,r+3,b);
            }
        }
        for(int i=1;i<=6;i++){
            int j=cam[8]>0?7-i:i;double a=gateX(j),b=-35*j;
            for(int k:new int[]{-1,1}){
                double u=a+4*k;
                face(0xffff5728,u-.25,0,b,u+.25,0,b,u+.25,6,b,u-.25,6,b);
                face(WHITE,u-.26,3,b,u+.26,3,b,u+.26,3.65,b,u-.26,3.65,b);
            }
            face(0xffff5728,a-4.25,6,b,a+4.25,6,b,a+4.25,6.5,b,a-4.25,6.5,b);
        }
    }
    private void text(String s,float a,float b,float size,int color){
        pen.setColor(color);pen.setTextSize(h*size);pen.setTypeface(bold);pen.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(s,w*a,h*b,pen);
    }
    private void rect(float a,float b,float r,float l,int color){
        pen.setColor(color);canvas.drawRoundRect(w*a,h*b,w*r,h*l,h*.026f,h*.026f,pen);
    }
    private void button(String s,float a,float b,float r,float l,boolean primary){
        rect(a,b,r,l,primary?LIME:0xef233545);text(s,(a+r)/2,(b+l)/2+.014f,.039f,primary?INK:WHITE);
    }
    @Override protected void onDraw(Canvas c){
        canvas=c;w=getWidth();h=getHeight();
        if(w<h){c.drawColor(INK);text("Rotate to landscape",.5f,.5f,.03f,WHITE);return;}
        if(page==1&&!freeze){
            long now=System.nanoTime();double delta=min(.09,(now-last)*1e-9);last=now;
            while(delta>0&&page==1){physics(min(delta,1./180));delta-=1./180;}
        }
        scenery();
        if(page==0||page==2){
            c.drawColor(0x88091622);
            rect(.205f,.09f,.795f,.91f,0xf4111e29);
            text("NORTH FPV    /    LITE",.5f,.191f,.036f,LIME);
            text(page==0?"Practice field":prompts[step],.5f,.303f,.052f,WHITE);
            if(page==0){
                text(radio?"Radio   ·   Throttle "+round(100*axes[0])+"%":available?"Joystick detected":"Touch controls   ·   Move USB sticks to detect",.5f,.395f,.03f,WHITE);
                button("FPV Acro",.247f,.45f,.49f,.6f,true);button("Hover",.51f,.45f,.753f,.6f,true);
                button(radio?"Use touch":"Calibrate",.247f,.65f,.407f,.775f,false);
                button("Switches",.418f,.65f,.581f,.775f,false);
                button("Alpine Lake",.592f,.65f,.753f,.775f,false);
            }else{
                text("Step "+(step+1)+" of 9",.5f,.421f,.036f,WHITE);
                text("Hold the position, then tap Capture",.5f,.52f,.03f,WHITE);
                button("Cancel",.247f,.65f,.49f,.775f,false);button("Capture",.51f,.65f,.753f,.775f,true);
            }
            text(message,.5f,.852f,.028f,LIME);return;
        }
        if(showHud){rect(.035f,.047f,.5f,.153f,0xcc111e29);
        text((hover?"HOVER":"ACRO")+"   "+round(axes[0]*100)+"%    "+round(y-.16)+" m    "+round(hypot(vx,vz)*3.6)+" km/h",.267f,.114f,.035f,WHITE);}
        button(freeze?"Resume":"Reset",.705f,.047f,.828f,.153f,false);button("Menu",.84f,.047f,.96f,.153f,false);
        if(freeze||cut||System.nanoTime()<flashUntil){
            rect(.28f,.19f,.72f,.28f,0xcc111e29);
            text(freeze?"Paused":System.nanoTime()<flashUntil?flash:wait?(hover?"Center throttle to arm":"Lower throttle to arm"):"Disarmed  ·  use your arm switch",.5f,.248f,.036f,LIME);
        }else if(wait||seconds<3)text(wait?(hover?"Center throttle":"Lower throttle fully"):(hover?"Center to hold position":"Lift off near 35%"),.5f,.234f,.037f,INK);
        pen.setColor(WHITE);c.drawCircle(w/2,h/2,h*.006f,pen);
        if(!radio)for(int i=0;i<2;i++){
            float a=(i==0?.17f:.83f)*w,b=.71f*h,r=h*.164f;
            pen.setColor(0x60111e29);c.drawCircle(a,b,r,pen);
            pen.setColor(0xccffffff);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2);
            c.drawCircle(a,b,r,pen);c.drawLine(a-r,b,a+r,b,pen);c.drawLine(a,b-r,a,b+r,pen);
            pen.setStyle(Paint.Style.FILL);pen.setColor(LIME);
            c.drawCircle(a+axes[i==0?1:3]*r,b-(i==0?axes[0]*2-1:axes[2])*r,.20f*r,pen);
        }
        if(!freeze)postInvalidateOnAnimation();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked(),index=e.getActionIndex();
        float a=e.getX(index)/w,b=e.getY(index)/h;
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
            if(page!=1){
                if(a<.247||a>.753)return true;
                if(page==0&&b>.45&&b<.60){hover=a>.50;camAdjust=0;rateScale=1;showHud=true;reset();page=1;}
                else if(b>.65&&b<.775){
                    if(page==2){if(a<.5){page=0;message="";}else capture();}
                    else if(a>.585)activity.tryFull();
                    else if(a>.412)activity.openBindings();
                    else if(radio){radio=false;activity.reserveSticks(null);reset();}
                    else if(!available)message="Connect USB HID and move both sticks";
                    else{page=2;step=0;message="";}
                }
                invalidate();return true;
            }
            if(b<.19&&a>.68){if(freeze&&a<=.835){action(7);return true;}if(a>.835)page=0;reset();invalidate();return true;}
            if(!radio&&b>.42){int i=a>.5?1:0;if(pointer[i]<0)pointer[i]=e.getPointerId(index);}
        }
        for(int i=0;i<2;i++){
            int k=e.findPointerIndex(pointer[i]);if(k<0)continue;
            if(action==MotionEvent.ACTION_CANCEL||((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)&&k==index)){
                pointer[i]=-1;
                if(i==0){axes[1]=0;if(hover)axes[0]=.5f;}else axes[2]=axes[3]=0;
            }else{
                float u=(float)clamp((e.getX(k)-(i==0?.17:.83)*w)/(.164*h),1);
                float v=(float)clamp((.71*h-e.getY(k))/(.164*h),1);
                axes[i==0?1:3]=abs(u)<.07?0:u;axes[i==0?0:2]=i==0?(v+1)/2:abs(v)<.06?0:v;
            }
        }
        return true;
    }
}
