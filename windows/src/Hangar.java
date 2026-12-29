package studio.north.fpv;

import static java.lang.Math.*;

/** Shared 1280 x 720 layout. Drawing and input use the same logical coordinates. */
final class Hangar {
    static final int BG=0xff0e1013,SURFACE=0xff181c21,TILE=0xff262b31,EDGE=0xff383e45,
        WHITE=0xfff6f8fb,GRAY=0xffacb5c1,ACCENT=0xffff734b,DARK=0xff130f0d;
    static final int[] colors={0xff2882ff,0xffff6633,0xff3be9a1,0xffa169ff,0xffdfe9f4,0xffc5ff49};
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
        box(x,y,w,h,6,hot?over(x,y,w,h)?0xffff9e80:ACCENT:over(x,y,w,h)?EDGE:TILE);
        center(s,x+w/2,y+h/2,18,hot?DARK:WHITE);
    }
    final Session s=new Session();
    static final int PLACES=20,INPUTS=21,APPLY=22,PROFILE=23;
    int section,axis,draft,site,climate,activeRegion;
    float[] raw;
    boolean hovering,radio;int launch;
    void begin(int region){
        draft=s.seed;site=region;climate=s.weather;
    }
    String code(int v){return Integer.toString(1000000+v).substring(1);}
    void header(boolean editing,String input){
        box(0,0,1280,78,0,BG);box(0,77,1280,1,0,EDGE);
        for(int k=0;k<3;k++){
            int x=39+k*12;
            g.line(x+(k==1?10:0),51,x+(k==1?0:10),27,6,ACCENT);
        }
        t("NORTH",92,39,23,WHITE);t("FPV",183,39,23,ACCENT);
        String[] nav=mobile?new String[]{"Fly","World","Workshop","Settings"}:new String[]{"Fly","World","Workshop","Settings","Exit"};
        for(int i=0;i<nav.length;i++){
            int x=261+i*133;
            boolean active=i==(editing?2:section>=2?3:section);
            center(nav[i],x+66,39,18,active?WHITE:over(x,0,133,78)?ACCENT:GRAY);
            if(active)box(x+30,73,72,4,0,ACCENT);
        }
        box(1082,22,1,33,0,EDGE);box(1112,35,8,8,4,radio?0xff63e0bd:WHITE);
        t(input,1132,39,16,WHITE);
    }
    void weatherIcon(int w,int x,int y,int c){
        if(w<2){
            box(x-8,y-8,16,16,8,c);
            for(int i=0;i<8;i++){
                double a=i*PI/4;
                g.line(x+(int)round(12*cos(a)),y+(int)round(12*sin(a)),x+(int)round(16*cos(a)),y+(int)round(16*sin(a)),2,c);
            }
            if(w==1)box(x-17,y+5,34,3,1,c);
        }else if(w==2){
            for(int j=-1;j<=1;j++)box(x-14+(j==0?4:0),y+j*7,26,3,1,c);
        }else{
            box(x-14,y-6,28,12,6,c);box(x-8,y-13,16,16,8,c);
            if(w>3)for(int j=-1;j<=1;j++){
                int u=x+8*j;
                if(w==4)g.line(u,y+10,u-2,y+15,2,c);
                else box(u-2,y+(j==0?13:9),4,4,2,c);
            }
        }
    }
    int frame(int mode){return mode==3?b.type:mode==0?0:mode==1?2:3;}
    String art(int mode){return "d"+frame(mode)+(mode==3?b.v[10]:mode==0?5:mode==1?4:0);}
    String modeName(int mode){return new String[]{"FPV Acro","Hover","Rocket 350","Custom"}[mode];}
    void home(Draw draw,int mode,int region,String input,int mass,int angle,int gimbal){
        g=draw;lastMode=mode;if(activeRegion!=region)launch=0;activeRegion=region;
        if(section==3){tuning(input);return;}
        if(section==4){layout(input);return;}
        if(section==1){places(input);return;}
        if(section==2){controls(input);return;}
        header(false,input);
        for(int i=0;i<90;i++)box(0,720-4*(i+1),852,4,0,((int)(237*pow(1-i/90.,1.5))<<24)|0x070a10);
        box(0,78,852,1,0,0x49445055);
        box(38,110,224,50,7,0xdf11151a);
        weatherIcon(s.weather,67,135,WHITE);
        t(Session.SKY[s.weather],95,135,17,WHITE);chevron(240,135,1,GRAY);
        box(708,110,106,50,7,0xdf11151a);
        center("0"+(region+1)+"  /  08",761,135,16,WHITE);
        if(region>=4){
            box(35,431,775,47,7,0xd3101418);
            box(49,445,4,19,1,ACCENT);
            t(Freestyle.LINE[region-4][launch],67,454,18,WHITE);
            box(273,110,164,50,7,0xdf11151a);
            center("SEED   "+code(s.seed),355,135,15,WHITE);
            String[] pads={"Ground",Freestyle.HIGH[region-4],"Precision"};
            for(int j=0;j<3;j++)button(pads[j],245+140*j,615,132,61,j==launch);
        }
        box(43,500,28,4,0,ACCENT);
        t(Atlas.TAGS[region].toUpperCase(java.util.Locale.ROOT),85,502,15,WHITE);
        t(Atlas.NAMES[region],38,555,53,WHITE);
        button("Change world",41,615,190,61,false);
        if(region<4)t("SEED   "+code(s.seed),254,645,16,WHITE);
        for(int j=0;j<2;j++){
            int x=678+68*j;
            box(x,615,60,61,7,over(x,615,60,61)?EDGE:TILE);chevron(x+30,645,j*2-1,WHITE);
        }
        box(852,78,428,642,0,0xf8121519);
        t("AIRCRAFT",883,114,15,GRAY);t("0"+(mode+1),1218,114,15,ACCENT);
        int f=frame(mode);
        g.image(art(mode),871,119,390,221);
        t(f==3?mode==3?b.value(0):"350 km/h":(mode==3?b.v[11]:f==2?910:mass)+" g",886,338,18,WHITE);
        note("Camera   "+(mode==3?b.v[5]:f==2?gimbal:f==3?0:angle)+"°",1111,338,17,GRAY);
        for(int i=0;i<4;i++){
            int y=369+55*i;boolean on=i==mode;
            if(on||over(880,y,372,51))box(878,y,375,50,6,on?0xff393332:TILE);
            if(on)box(878,y+8,4,34,2,ACCENT);
            t(modeName(i),897,y+25,19,on?WHITE:GRAY);
            note(i==3?Dynamics.Build.names[b.type]:i==0?"Freestyle":i==1?"Stabilized":"Pursuit",1084,y+25,16,on?WHITE:GRAY);
            if(i==3)chevron(1225,y+25,1,ACCENT);
        }
        box(878,610,375,71,7,over(878,610,375,71)?0xffff9774:ACCENT);
        t("Start flight",903,645,24,DARK);
        g.line(1187,645,1218,645,3,DARK);chevron(1214,645,1,DARK);
    }
    void places(String input){
        box(0,0,1280,720,0,BG);header(false,input);
        int offset=site<4?0:4;
        button("Open world",40,101,309,58,offset==0);
        button("Freestyle",369,101,312,58,offset==4);
        for(int i=0;i<4;i++){
            int x=42+(i%2)*329,y=177+(i/2)*248;
            boolean on=i+offset==site;
            box(x-3,y-3,316,226,5,on?ACCENT:over(x,y,310,220)?GRAY:TILE);
            g.image("m"+(offset+i),x,y,310,174);box(x,y+174,310,46,0,on?ACCENT:TILE);
            t(Atlas.NAMES[offset+i],x+14,y+197,18,on?DARK:WHITE);
            if(on)chevron(x+284,y+197,1,DARK);
        }
        note(Atlas.TAGS[site],42,674,18,WHITE);
        if(offset==4)t("3 LAUNCH POINTS",477,674,15,ACCENT);
        box(714,114,522,570,12,SURFACE);
        t("Conditions",741,155,24,WHITE);
        for(int i=0;i<6;i++){
            int x=740+(i%2)*239,y=192+(i/2)*62;
            boolean on=i==climate;
            box(x,y,229,53,6,on?WHITE:over(x,y,229,53)?EDGE:TILE);
            weatherIcon(i,x+34,y+26,on?DARK:GRAY);
            t(Session.SKY[i],x+66,y+26,18,on?DARK:WHITE);
        }
        t("Map seed",742,408,22,WHITE);
        if(Atlas.nativeMaps){
            button("Classic",949,385,125,46,false);button("Random",1084,385,125,46,false);
            String digits=code(draft);
            for(int i=0;i<6;i++){
                int x=742+79*i;
                box(x,448,70,126,6,TILE);
                for(int j=0;j<2;j++){
                    int y=471+80*j,d=j*2-1;
                    g.line(x+28,y-d*3,x+35,y+d*3,2,ACCENT);
                    g.line(x+35,y+d*3,x+42,y-d*3,2,ACCENT);
                }
                center(digits.substring(i,i+1),x+35,511,31,WHITE);
            }
        }else note("Classic terrain only. Native map library missing.",742,510,17,GRAY);
        button("Use this world",741,597,469,62,true);
    }
    void curveSlide(int x){
        int j=drag-50;
        s.curves[s.pilot][axis][j]=Session.MIN[j]+round(max(0,min(1,(x-693)/485f))*(Session.MAX[j]-Session.MIN[j]));
    }
    float normal(float v){return axis==0?v:v*.5f+.5f;}
    float curve(float u){return normal(s.channel(axis,axis==0?u:2*u-1,hovering,radio));}
    void controls(String input){
        box(0,0,1280,720,0,BG);header(false,input);
        t("Stick response",46,130,33,WHITE);
        for(int i=0;i<3;i++)button(Session.PROFILE[i],673+i*189,104,180,52,i==s.pilot);
        for(int i=0;i<4;i++)button(Session.CHANNEL[i],46+299*i,181,289,56,i==axis);
        box(45,261,568,342,10,SURFACE);
        t("RESPONSE",72,296,14,GRAY);
        float val=normal(raw[axis]);
        t("IN   "+round(raw[axis]*100)+"%",276,296,17,WHITE);
        t("OUT   "+round(s.channel(axis,raw[axis],hovering,radio)*100)+"%",425,296,17,ACCENT);
        int x=80,y=561,w=500,h=222;
        for(int j=0;j<=10;j++){
            int c=j==5?0xff56606b:EDGE;
            box(x+w*j/10,y-h,1,h,0,c);box(x,y-h*j/10,w,1,0,c);
        }
        g.line(x,y,x+w,y-h,1,GRAY);
        for(int j=1;j<=100;j++)g.line(x+5*j-5,y-round(h*curve((j-1)*.01f)),x+5*j,y-round(h*curve(j*.01f)),3,ACCENT);
        int ux=x+round(val*w),uy=y-round(curve(val)*h);
        box(ux-9,uy-9,18,18,9,WHITE);box(ux-5,uy-5,10,10,5,DARK);
        int[] v=s.curves[s.pilot][axis];
        for(int j=0;j<3;j++){
            int top=287+j*82;
            t(j==0?"Dead zone":j==1?"Expo":"Sensitivity",661,top,19,WHITE);
            center(v[j]+"%",1193,top,19,ACCENT);
            int a=round(485f*(v[j]-Session.MIN[j])/(Session.MAX[j]-Session.MIN[j]));
            box(693,top+36,485,5,2,EDGE);box(693,top+36,a,5,2,ACCENT);box(683+a,top+29,20,20,10,WHITE);
            center("−",661,top+37,25,GRAY);center("+",1210,top+37,25,GRAY);
        }
        button(v[3]==1?"Inverted":"Normal direction",656,533,276,56,v[3]==1);
        button("Reset axis",945,533,285,56,false);
        button(mobile?"Touch layout":"Keyboard",46,622,199,61,false);
        note(axis==0?"Throttle invert is radio only.":"Before aircraft rates and expo.",270,652,16,GRAY);
        button(mobile?"Calibrate radio":"Radio & switches",656,622,276,61,false);
        button("Done",945,622,285,61,true);
    }
    static final int TUNED=24,DEFAULTS=25;
    static final String[] SETTINGS={"Graphics","Motor sound","Base wind","Field of view","FPV angle","Hover gimbal","Acro rate","Acro expo","Quad mass","Peak thrust"};
    static final int[] PHONE={1,2,0,3,4,5,6,7,8,9},PC={8,9,0,1,2,3,4,5,6,7};
    int[] values,low,upper,step,order;
    void setup(int[] v,int[] minval,int[] maxval,int[] inc){
        values=v;low=minval;upper=maxval;step=inc;order=mobile?PHONE:PC;
    }
    void adjust(int i,int x,int dir){
        int n=order[i],a=low[n],z=upper[n];
        int u=dir==0?a+step[n]*round((z-a)*(x-666)/(376f*step[n])):values[n]+step[n]*dir;
        values[n]=max(a,min(z,u));
    }
    int category;
    static final String[] categories={"Graphics","Sound","Camera","Flight","Controls","Switches"};
    static final int[][] rows={{0},{1},{3,4,5},{2,6,7,8,9}};
    static final String[] tips={"High adds real-time reflections. Choose Eco for slower devices.",
        "Set motor volume to zero to mute the motors.",
        "Adjust the onboard view for FPV and the gimbal for Hover.",
        "Set wind to zero for calm air. Custom aircraft use Workshop tuning."};
    static final String[] quality={"Eco","Medium","High"};
    void tuning(String input){
        box(0,0,1280,720,0,BG);header(false,input);
        t("Settings",46,136,36,WHITE);
        button("Reset "+categories[category],802,106,239,58,false);
        button("Done",1056,106,178,58,true);
        for(int i=0;i<(mobile?6:5);i++){
            int y=194+77*i;
            boolean on=category==i;
            box(46,y,282,65,8,on?ACCENT:over(46,y,282,65)?EDGE:SURFACE);
            t(categories[i],69,y+32,21,on?DARK:WHITE);
            if(i>=4)chevron(295,y+32,1,GRAY);
        }
        for(int j=0;j<rows[category].length;j++){
            int i=rows[category][j],y=194+87*j,n=order[i],v=values[n];
            if(i==0){
                t("Render quality",380,y+21,22,WHITE);
                for(int k=0;k<3;k++)button(quality[k],380+k*288,y+61,275,85,v==k);
                continue;
            }
            box(380,y,854,78,7,SURFACE);
            t(SETTINGS[i],404,y+39,20,WHITE);
            String val=i==1||i==7?v+"%":i==2?v/10f+" m/s":i==9?v/10f+" N":i==8?v+" g":v+(i==6?"°/s":"°");
            center(val,1163,y+39,19,ACCENT);
            int u=round(376f*(v-low[n])/(upper[n]-low[n]));
            box(666,y+37,376,5,2,EDGE);box(666,y+37,u,5,2,ACCENT);box(656+u,y+29,20,20,10,WHITE);
            button("−",592,y+11,54,56,false);button("+",1062,y+11,54,56,false);
        }
        note(tips[category],380,665,18,GRAY);
    }
    void resetCategory(int[] defaults){
        for(int i:rows[category])values[order[i]]=defaults[order[i]];
    }
    int tuningClick(int x,int y){
        if(over(802,106,239,58))return DEFAULTS;
        if(over(1056,106,178,58))return HOME;
        for(int i=0;i<(mobile?6:5);i++)if(over(46,194+77*i,282,65)){
            if(i>=4)return i==4?INPUTS:SWITCH;
            category=i;return 15;
        }
        if(category==0){
            for(int k=0;k<3;k++)if(over(380+k*288,255,275,85)){
                values[order[0]]=k;return TUNED;
            }
        }else for(int j=0;j<rows[category].length;j++){
            if(over(592,194+87*j,524,78)){
                int i=rows[category][j],dir=x<646?-1:x>=1062?1:0;
                if(dir==0)drag=100+i;
                adjust(i,x,dir);return TUNED;
            }
        }
        return -1;
    }
    static final String[] MODES={"Mode 1","Mode 2","Mode 3","Mode 4"};
    static final String[] keyLabels={"Throttle up","Throttle down","Yaw left","Yaw right","Pitch forward","Pitch back","Roll left","Roll right","Camera","Weather","Reset flight","Arm","Show HUD","Flight mode","Tilt up","Tilt down"};
    int listen=-1;
    String keyLabel(int v){
        switch(v){
            case 262:return "Right";case 263:return "Left";case 264:return "Down";case 265:return "Up";
            case 266:return "PgUp";case 267:return "PgDn";default:return Character.toString((char)v);
        }
    }
    void layout(String input){
        box(0,0,1280,720,0,BG);header(false,input);
        t(mobile?"Touch layout":"Keyboard bindings",43,130,33,WHITE);
        button("Reset",857,105,171,55,false);button("Done",1043,105,187,55,true);
        if(mobile){
            for(int i=0;i<4;i++){
                int x=45+300*i;
                box(x,190,285,243,8,i==s.layout?ACCENT:TILE);
                int c=i==s.layout?DARK:WHITE;
                center(MODES[i],x+142,229,24,c);
                for(int j=0;j<2;j++){
                    int a=x+76+132*j;
                    center(Session.CHANNEL[Session.LAYOUT[i][j*2]],a,284,16,c);
                    g.line(a-24,330,a+24,330,2,c);g.line(a,306,a,354,2,c);
                    box(a-7,323,14,14,7,c);
                    center(Session.CHANNEL[Session.LAYOUT[i][j*2+1]],a,379,16,c);
                }
            }
            for(int i=0;i<2;i++){
                int y=473+82*i;
                t(i==0?"Stick travel":"Pad opacity",52,y+30,20,WHITE);
                for(int j=0;j<3;j++)button(i==0?new String[]{"Short","Standard","Long"}[j]:new String[]{"Low","Standard","High"}[j],343+j*300,y,286,60,(i==0?s.reach:s.opacity)==j);
            }
            note("Each diagram shows the vertical control above the stick and the horizontal control below it.",47,666,17,GRAY);
        }else{
            for(int i=0;i<16;i++){
                int x=45+600*(i/8),y=187+56*(i%8);
                box(x,y,582,51,6,SURFACE);t(keyLabels[i],x+24,y+25,18,WHITE);
                button(listen==i?"Press a key":keyLabel(s.keys[i]),x+380,y+3,196,45,listen==i);
            }
            note("Select a binding and press A–Z, 0–9, an arrow or Page Up / Down. A key already in use swaps assignments.",45,668,17,GRAY);
        }
    }
    int layoutClick(int x,int y){
        listen=-1;
        if(over(1043,102,187,63)){section=2;return 15;}
        if(over(857,102,171,63)){s.resetLayout();return PROFILE;}
        if(mobile){
            if(over(45,190,1185,243))s.layout=(x-45)/300;
            if(over(343,473,890,60))s.reach=(x-343)/300;
            if(over(343,555,890,60))s.opacity=(x-343)/300;
            return PROFILE;
        }
        if(over(45,187,1182,448))listen=(x-45)/600*8+(y-187)/56;
        return 15;
    }
    void editor(Draw draw,String input){
        g=draw;box(0,0,1280,720,0,BG);header(true,input);
        box(47,109,532,560,9,SURFACE);
        center("AIRFRAME     /     0"+(b.type+1)+"   OF   04",313,150,14,ACCENT);
        center(Dynamics.Build.names[b.type],313,202,40,WHITE);
        for(int i=0;i<2;i++){
            int x=67+436*i;
            box(x,171,54,57,10,over(x,171,54,57)?EDGE:TILE);chevron(x+27,200,2*i-1,WHITE);
        }
        for(int i=0;i<4;i++)box(184+66*i,497,58,3,1,b.type==i?ACCENT:EDGE);
        g.image(art(3),64,221,498,282);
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
        double home=hypot(f.x-f.homeX,f.z-f.homeZ);
        box(c-99,28,198,59,13,0xcb0a1016);
        double phi=atan2(f.homeX-f.x,f.z-f.homeZ)+f.heading();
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
        if(move){if(drag<0)return -1;if(drag>=100){adjust(drag-100,x,0);return TUNED;}if(drag>=50){curveSlide(x);return PROFILE;}slide(x);return 14;}
        drag=-1;listen=-1;
        if(over(261,0,mobile?532:665,78))return new int[]{HOME,PLACES,EDIT,OPTIONS,QUIT}[(x-261)/133];
        if(!editing){
            if(section==3)return tuningClick(x,y);
            if(section==4)return layoutClick(x,y);
            if(section==1){
                if(over(40,98,309,65)){site%=4;return 15;}
                if(over(369,98,312,65)){site=4+site%4;return 15;}
                if(over(39,174,645,474)){site=4*(site/4)+(x-39)/329+2*((y-174)/248);return 15;}
                if(over(740,192,469,180)){climate=(x-740)/239+2*((y-192)/62);return 15;}
                if(over(741,597,469,64)){s.seed=draft;s.weather=climate;return APPLY;}
                if(Atlas.nativeMaps){
                    if(over(949,382,125,56))draft=0;
                    if(over(1084,382,125,56))draft=Atlas.randomSeed(draft);
                    if(over(742,448,468,126)){
                        int place=(int)pow(10,5-(x-742)/79),n=draft/place%10;
                        draft+=(((n+(y<511?1:9))%10)-n)*place;
                    }
                }
                return 15;
            }
            if(section==2){
                int[] v=s.curves[s.pilot][axis];
                if(over(673,99,567,64)){s.pilot=(x-673)/189;return PROFILE;}
                if(over(46,175,1196,69)){axis=(x-46)/299;return 15;}
                if(over(656,531,276,61)){v[3]=1-v[3];return PROFILE;}
                if(over(945,531,285,61)){s.reset(axis);return PROFILE;}
                if(over(46,619,199,67)){section=4;return 15;}
                if(over(656,619,276,67))return CONTROLS;
                if(over(945,619,285,67))return OPTIONS;
                for(int j=0;j<3;j++)if(over(634,301+j*82,610,51)){
                    if(x<684||x>1189)v[j]=max(Session.MIN[j],min(Session.MAX[j],v[j]+(x<684?-1:1)));
                    else {drag=50+j;curveSlide(x);}
                    return PROFILE;
                }
                return -1;
            }
            if(activeRegion>=4&&over(245,614,412,64)){launch=(x-245)/140;return 15;}
            if(over(878,369,375,220))return (y-369)/55;
            if(over(878,610,375,75))return START;
            if(over(678,613,128,65))return x<742?PREV:NEXT;
            if(over(38,110,activeRegion>=4?399:224,50)||over(41,612,190,67))return PLACES;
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
