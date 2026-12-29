package studio.north.fpv;

import static java.lang.Math.*;

/** Shared 1280 x 720 layout. Drawing and input use the same logical coordinates. */
final class Hangar {
    static final int BG=0xff0a0f16,SURFACE=0xff141d28,TILE=0xff1b2734,EDGE=0xff30404d,
        WHITE=0xfff6f8fb,GRAY=0xffacbaca,ACCENT=0xffc5ff49,DARK=0xff111c0c;
    static final int[] colors={0xff2882ff,0xffff6633,0xff3be9a1,0xffa169ff,0xffdfe9f4,ACCENT};
    static final int EDIT=4,START=5,PREV=6,NEXT=7,CONTROLS=8,OPTIONS=9,SWITCH=10,QUIT=11,HOME=12,RESET=13;
    interface Draw {
        void box(int x,int y,int w,int h,int radius,int color);
        void text(String s,int x,int y,int size,int color,int style);
        void line(int x,int y,int u,int v,int w,int c);
        void image(String name,int x,int y,int w,int h);
    }
    final Dynamics.Build b;
    final boolean mobile;
    int lastMode,tab,px=-1,py=-1,drag=-1;
    Draw g;
    Hangar(Dynamics.Build build,boolean touch){b=build;mobile=touch;}
    void box(int x,int y,int w,int h,int r,int c){g.box(x,y,w,h,r,c);}
    void t(String v,int x,int y,int sz,int c){g.text(v,x,y,sz,c,1);}
    void note(String v,int x,int y,int sz,int c){g.text(v,x,y,sz,c,0);}
    void center(String v,int x,int y,int sz,int c){g.text(v,x,y,sz,c,2);}
    boolean over(int x,int y,int w,int h){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    void chevron(int x,int y,int d,int c){
        g.line(x-4*d,y-7,x+4*d,y,3,c);g.line(x+4*d,y,x-4*d,y+7,3,c);
    }
    void button(String s,int x,int y,int w,int h,boolean hot){
        box(x,y,w,h,10,hot?over(x,y,w,h)?0xffdaff8e:ACCENT:over(x,y,w,h)?EDGE:TILE);
        center(s,x+w/2,y+h/2,18,hot?DARK:WHITE);
    }
    void header(boolean editing,String input){
        box(0,0,1280,81,0,0xf50b1017);
        box(0,80,1280,1,0,0x45a5b6c6);
        for(int k=0;k<3;k++){
            int x=49+k*12;
            g.line(x+(k==1?11:0),54,x+(k==1?0:11),26,7,ACCENT);
        }
        t("NORTH",102,40,24,WHITE);t("FPV",198,40,24,ACCENT);
        String[] nav={"Fly","Workshop","Controls",mobile?"Switches":"Tuning",mobile?"Tuning":"Quit"};
        for(int i=0;i<nav.length;i++){
            int x=289+i*142;boolean active=i==(editing?1:0);
            center(nav[i],x+71,40,19,active?ACCENT:over(x,0,142,81)?WHITE:GRAY);
            if(active)box(x+29,77,84,4,2,ACCENT);
        }
        box(1060,22,1,36,0,EDGE);box(1092,36,9,9,5,ACCENT);
        t(input,1113,40,16,WHITE);
    }
    void dial(int x,int y,int radius){
        for(int i=0;i<120;i++){
            double a=i*PI/60;int r=radius+(i%5==0?10:4);
            g.line(x+(int)(cos(a)*radius),y+(int)(sin(a)*radius),x+(int)(cos(a)*r),y+(int)(sin(a)*r),1,i%5==0?0x85cce1ef:0x43cce1ef);
        }
    }
    int frame(int mode){return mode==3?b.type:mode==0?0:mode==1?2:3;}
    String art(int mode){return "d"+frame(mode)+(mode==3?b.v[10]:mode==0?5:mode==1?4:0);}
    String modeName(int mode){return new String[]{"FPV Acro","Hover","Rocket 350","Custom"}[mode];}
    void home(Draw draw,int mode,int region,String input,int mass,int angle,int gimbal){
        g=draw;lastMode=mode;
        g.image("b"+region,0,0,1280,720);
        dial(863,263,160);
        g.image(art(mode),532,81,661,374);
        header(false,input);
        box(54,134,36,3,1,ACCENT);
        int f=frame(mode);
        String[] desc={"MANUAL  /  RATE MODE","MANUAL  /  DUCTED","STABILIZED  /  POSITION HOLD","ASSISTED  /  PURSUIT"};
        t(desc[f],104,135,15,ACCENT);
        t(mode==3?Dynamics.Build.names[f]:modeName(mode),49,206,mode==3&&f==1?63:74,WHITE);
        String[] hint={"Full rotation on every axis.","Light frame with guarded props.","Release the sticks to brake and hold.","Carve wide turns at high speed."};
        note(hint[f],54,270,21,WHITE);
        String primary=f==3?(mode==3?b.value(0):"350 km/h"):(mode==3?b.v[11]:f==2?910:mass)+" g";
        t(f==3?"TARGET":"MASS",54,335,14,GRAY);t(primary,54,370,25,WHITE);
        box(212,323,1,61,0,0x55b6c7d7);
        t("CAMERA",240,335,14,GRAY);
        t((mode==3?b.v[5]:f==2?gimbal:f==3?0:angle)+"°",240,370,25,WHITE);
        if(mode==3)button("Edit build",365,325,144,55,false);
        for(int i=0;i<4;i++){
            int x=52+i*297;boolean active=i==mode;
            box(x,451,285,104,13,active?ACCENT:over(x,451,285,104)?0xff667e94:EDGE);
            box(x+2,453,281,100,11,active?0xff233127:0xff141d27);
            g.image(art(i),x+9,468,116,66);
            t(modeName(i),x+135,490,20,active?ACCENT:WHITE);
            note(i==3?Dynamics.Build.names[b.type]:i==0?"Freestyle":i==1?"Camera":"Speed",x+135,520,16,GRAY);
        }
        box(0,588,1280,132,0,0xff101822);box(0,588,1280,1,0,EDGE);
        g.image("m"+region,52,612,153,86);
        t("0"+(region+1)+"   /   04     "+Atlas.TAGS[region].toUpperCase(java.util.Locale.ROOT),230,635,14,GRAY);
        t(Atlas.NAMES[region],229,672,29,WHITE);
        for(int j=0;j<2;j++){
            int x=592+74*j;box(x,623,62,62,10,over(x,623,62,62)?EDGE:TILE);chevron(x+31,654,2*j-1,WHITE);
        }
        box(844,615,384,78,12,over(844,615,384,78)?0xffdaff8e:ACCENT);
        t("Start flight",878,654,25,DARK);
        g.line(1159,654,1191,654,3,DARK);chevron(1187,654,1,DARK);
    }
    void editor(Draw draw,String input){
        g=draw;box(0,0,1280,720,0,BG);header(true,input);
        box(47,109,532,560,19,SURFACE);
        center("CUSTOM   /   0"+(b.type+1)+"  OF  04",313,150,14,ACCENT);
        center(Dynamics.Build.names[b.type],313,202,40,WHITE);
        for(int i=0;i<2;i++){
            int x=67+436*i;
            box(x,171,54,57,10,over(x,171,54,57)?EDGE:TILE);chevron(x+27,200,2*i-1,WHITE);
        }
        dial(313,371,122);
        g.image(art(3),64,231,498,282);
        t("PAINT",77,538,14,GRAY);
        for(int i=0;i<6;i++){
            int x=180+i*62;
            if(i==b.v[10]){box(x-24,514,48,48,24,WHITE);box(x-21,517,42,42,21,SURFACE);}
            box(x-17,521,34,34,17,colors[i]);
        }
        box(76,579,470,1,0,EDGE);
        boolean rocket=b.type==3;
        t(rocket?"TARGET":"MASS",77,606,13,GRAY);
        t(rocket?b.value(0):b.value(11),77,637,22,WHITE);
        t(rocket?"BANK":"THRUST / WT",233,606,13,GRAY);
        t(rocket?b.value(3):String.format(java.util.Locale.ROOT,"%.1f ×",b.ratio()),233,637,22,!rocket&&b.ratio()<1.2?0xffff9764:WHITE);
        t("CAMERA",435,606,13,GRAY);t(b.value(5),435,637,22,WHITE);
        for(int j=0;j<3;j++){
            int x=619+204*j;
            box(x,110,197,58,9,tab==j?TILE:over(x,110,197,58)?SURFACE:BG);
            center(j==0?(rocket?"Power":"Airframe"):j==1?"Handling":"Camera",x+99,139,19,tab==j?ACCENT:GRAY);
        }
        int[] fields=b.fields(tab);
        for(int j=0;j<fields.length;j++){
            int i=fields[j],y=181+j*(fields.length==6?64:76);
            t(i==0&&b.type<2?"Speed assist":Dynamics.Build.labels[i],627,y+15,18,WHITE);
            center(b.value(i),1146,y+29,19,ACCENT);
            for(int k=0;k<2;k++){
                int x=1010+k*190;
                box(x,y+3,51,51,9,over(x,y+3,51,51)?EDGE:TILE);
                g.line(x+17,y+28,x+34,y+28,2,WHITE);
                if(k==1)g.line(x+25,y+20,x+25,y+36,2,WHITE);
            }
            int u=round(344f*(b.v[i]-b.low(i))/(b.high(i)-b.low(i)));
            box(630,y+45,344,5,3,EDGE);box(630,y+45,u,5,3,ACCENT);
            box(622+u,y+39,17,17,9,WHITE);
        }
        String[] hints={"Acro   /   Thrust and drag determine speed.","Acro   /   Prop guards add drag.","Hover   /   Center throttle to hold altitude.","Pursuit   /   Cruise speed depends on load."};
        note(b.type<2&&tab==1&&b.v[0]>0?"Speed assist reduces thrust. Leave room to coast.":!rocket&&b.ratio()<1.2?"Low thrust. Reduce mass or increase power.":hints[b.type],626,578,17,!rocket&&b.ratio()<1.2?0xffff9764:GRAY);
        button("Reset build",620,607,204,62,false);button("Use this drone",840,607,411,62,true);
    }
    void instruments(Draw draw,Dynamics f,int mode,float throttle,int width){
        g=draw;int c=width/2;
        String name=mode==3?Dynamics.Build.names[b.type]:modeName(mode);
        box(33,28,272,59,13,0xcb0a1016);
        box(52,53,9,9,5,f.cut?0xffff725a:ACCENT);
        t(name,75,57,19,WHITE);
        int sec=(int)f.time;
        center(sec/60+":"+(sec%60<10?"0":"")+sec%60,253,57,18,GRAY);
        double home=hypot(f.x,f.z);
        box(c-99,28,198,59,13,0xcb0a1016);
        double phi=atan2(-f.x,f.z)+f.heading();
        int x=c-67,y=57;
        if(home<2){box(x-7,y-7,14,14,7,ACCENT);box(x-3,y-3,6,6,3,BG);}
        else{
            int dx=(int)round(11*sin(phi)),dy=(int)round(-11*cos(phi));
            g.line(x-dx,y-dy,x+dx,y+dy,3,ACCENT);
            for(int side:new int[]{-1,1})g.line(x+dx,y+dy,x+side*dy*2/3,y-side*dx*2/3,3,ACCENT);
        }
        center(home<1000?round(home)+" m":(round(home*.01)/10f)+" km",c+16,57,20,WHITE);
        box(c-238,598,476,93,16,0xe00b121a);
        int v=(int)round(hypot(f.vx,f.vz)*3.6);
        for(int j=0;j<3;j++){
            int u=c+(j-1)*154;
            if(j>0)box(u-77,616,1,54,0,0x50aabbbc);
            center(j==0?"ALTITUDE":j==1?"GROUND SPEED":"THROTTLE",u,623,14,GRAY);
            center(j==0?(f.alt>99?round(f.alt)+"":round(f.alt*10)/10f+"")+" m":j==1?v+" km/h":round(throttle*100)+"%",u,657,26,j==2?ACCENT:WHITE);
        }
        box(c+104,679,100,4,2,EDGE);box(c+104,679,round(throttle*100),4,2,ACCENT);
        box(c-5,355,10,10,5,0x99091015);box(c-3,357,6,6,3,WHITE);
        if(f.race||mode==3){
            box(33,97,182,39,9,0xb90b1117);
            t("PEAK",52,116,14,ACCENT);t(round(f.peak*3.6)+" km/h",107,116,16,WHITE);
        }
    }
    int input(int x,int y,boolean editing,boolean move){
        px=x;py=y;
        if(move){if(drag<0)return -1;slide(x);return 14;}
        drag=-1;
        if(over(289,0,710,82))return new int[]{HOME,EDIT,CONTROLS,mobile?SWITCH:OPTIONS,mobile?OPTIONS:QUIT}[(x-289)/142];
        if(!editing){
            if(over(52,445,1188,116))return (x-52)/297;
            if(over(844,606,384,100))return START;
            if(over(579,605,158,100))return x<661?PREV:NEXT;
            if(lastMode==3&&over(365,325,144,55))return EDIT;
            return -1;
        }
        if(over(619,104,612,68)){tab=(x-619)/204;return 15;}
        if(over(55,158,82,87)||over(489,158,82,87)){b.select((b.type+(x<300?3:1))%4);return 14;}
        if(over(149,508,372,60)){b.v[10]=(x-149)/62;return 14;}
        if(over(620,603,204,74))return RESET;
        if(over(840,603,411,74))return HOME;
        int[] fields=b.fields(tab);
        for(int j=0;j<fields.length;j++){
            int top=181+(fields.length==6?64:76)*j,i=fields[j];
            if(over(611,top+19,380,45)){drag=i;slide(x);return 14;}
            if(over(997,top,75,65)||over(1191,top,76,65)){b.change(i,x<1100?-1:1);return 14;}
        }
        return -1;
    }
    void slide(int x){
        int step=b.increment(drag);
        b.set(drag,b.low(drag)+step*round((x-630)/344f*(b.high(drag)-b.low(drag))/step));
    }
}
