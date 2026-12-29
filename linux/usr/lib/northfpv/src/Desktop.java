package studio.north.fpv;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;
import static studio.north.fpv.Screen.*;
import static studio.north.fpv.SwitchBank.*;
import static java.lang.Math.*;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import java.util.prefs.Preferences;
import javax.imageio.ImageIO;
import org.lwjgl.glfw.*;

public class Desktop {
    final Landscape world=new Landscape();
    final Landscape.Lens cam=new Landscape.Lens();
    final Screen ui=new Screen();
    final Pad pad=new Pad();
    final SwitchBank bank=pad.bank;
    final Preferences prefs=Preferences.userRoot().node("studio/north/fpv/pilot");
    final float[] keys=new float[4];
    final int[] w={1280},h={720};
    long win,last,until;
    final Dynamics.Build build=new Dynamics.Build();boolean custom;boolean race,external=true,hover,paused,hud=true,full;
    Dynamics f;
    int id,page,edit=-1,slot;
    String toast="";
    final String[] labels={"Wind  m/s","Field of view","FPV pitch","Gimbal pitch","Rate  °/s","Expo  %","Mass  g","Peak thrust  N","Graphics","Sound  %"};
    final int[] defaults={15,112,15,-12,640,53,680,408,1,22},data=defaults.clone();
    final int[] low={0,75,0,-90,180,0,300,180,0,0},high={110,135,60,35,1120,88,1200,660,2,100},inc={5,3,3,3,20,3,20,12,1,5};
    final Sound sound=new Sound();
    void tune(){
        f.wind=data[0]/10.;f.fov=data[1];f.tilt=data[2];f.gimbal=data[3];f.rate=data[4];f.expo=data[5]*.01;
        f.mass=data[6]*.001;f.maxNewtons=data[7]/10.;cam.quality=data[8];f.volume=data[9];
    }
    void menu(int n){
        id=(n+4)%4;page=0;if(race){cam.exhibit(id);cam.paint=custom?build.v[10]:0;}else cam.preview(id);f=new Dynamics(new Atlas(id));tune();paused=false;toast="";sound.mute();
        prefs.putInt("map",id);
    }
    void choose(int mode){
        custom=mode==3;race=mode>=2;hover=mode==1;external=!custom||build.v[9]==1;
        if(race){cam.exhibit(id);cam.paint=custom?build.v[10]:0;}else cam.preview(id);
    }
    void start(){
        if(page!=1&&race)external=!custom||build.v[9]==1;
        f.build=custom?build:null;
        f.fov=custom?build.v[6]:data[1];
        f.race=race;prefs.putBoolean("custom15",custom);prefs.putBoolean("rocket",race);
        Arrays.fill(keys,0);keys[0]=hover?.5f:0;
        page=1;paused=false;toast="";last=System.nanoTime();
        f.reset(hover,pad.active&&bank.manualArm(),pad.active);
        bank.rebase();prefs.putBoolean("hover",hover);
    }
    void message(String s){toast=s;until=System.nanoTime()+1800000000L;}
    void action(int a){
        if(page!=1)return;
        if(a==17){menu(id);return;}
        if(a==9){start();return;}
        if(!f.impact.isEmpty())return;
        if(a>=6&&a<=8){paused=a==6||a==8&&!paused;return;}
        if(paused)return;
        if(a<=3){
            if(!f.arm(a==1||a==3&&f.cut,pad.active?pad.sticks[0]:keys[0])){message(hover?"Center throttle first":"Lower throttle first");return;}
        }else if(a==4||a==5){
            if(race){message("Select aircraft in the menu");return;}
            hover=a==5;f.setMode(hover);f.wait=!f.airborne;
            if(!pad.active)keys[0]=hover?.5f:(float)f.hoverStick();
        }else if(a<=12)f.rateScale=a==10?.58:a==11?1:1.28;
        else if(a<=15){double b=race?f.baseTilt():hover?f.gimbal:f.tilt;f.tiltOffset=a==15?0:Dynamics.limit(b+f.tiltOffset+(a==13?5:-5),-90,60)-b;}
        else if(a==16)hud=!hud;
        message(ACTION[a]);
    }
    void back(){
        if(page==1&&!paused&&f.impact.isEmpty())paused=true;
        else if(page==2&&(pad.step>=0||pad.row>=0||edit>=0)){pad.cancel();edit=-1;}
        else if(page==0)glfwSetWindowShouldClose(win,true);
        else menu(id);
    }
    void key(int code){
        if(code==GLFW_KEY_ESCAPE)back();
        else if(code==GLFW_KEY_F11){
            long monitor=glfwGetPrimaryMonitor();GLFWVidMode v=glfwGetVideoMode(monitor);full=!full;
            if(full)glfwSetWindowMonitor(win,monitor,0,0,v.width(),v.height(),v.refreshRate());
            else glfwSetWindowMonitor(win,0,60,60,1120,630,GLFW_DONT_CARE);
        }else if(page==0){
            if(code==GLFW_KEY_ENTER)start();
            if(code==GLFW_KEY_LEFT||code==GLFW_KEY_RIGHT)menu(id+(code==GLFW_KEY_LEFT?-1:1));
        }else if(page==1){
            switch(code){
                case GLFW_KEY_SPACE:action(8);break;
                case GLFW_KEY_R:action(9);break;
                case GLFW_KEY_H:action(16);break;
                case GLFW_KEY_C:if(race)external=!external;break;
                case GLFW_KEY_M:action(hover?4:5);break;
                case GLFW_KEY_B:action(3);break;
                case GLFW_KEY_PAGE_UP:action(13);break;
                case GLFW_KEY_PAGE_DOWN:action(14);break;
            }
        }else if(page==2&&code==GLFW_KEY_ENTER&&(pad.step>=0||pad.row>=0))pad.capture();
    }
    int down(int k){return glfwGetKey(win,k)==GLFW_PRESS?1:0;}
    void update(double dt){
        boolean disconnected=pad.poll(page==1,this::action);
        if(disconnected&&page==1){menu(id);message("Controller disconnected");}
        if(page!=1){sound.mute();return;}
        if(!paused&&f.impact.isEmpty()&&world.ready==id){
            if(!pad.active){
                int t=down(GLFW_KEY_W)-down(GLFW_KEY_S);
                keys[0]=hover?.5f+.5f*t:(float)max(0,min(1,keys[0]+t*dt*(down(GLFW_KEY_LEFT_SHIFT)>0?.12:.49)));
                keys[1]=(down(GLFW_KEY_D)-down(GLFW_KEY_A))*.48f;
                keys[2]=(down(GLFW_KEY_UP)-down(GLFW_KEY_DOWN))*(hover||race?1:.38f);
                keys[3]=(down(GLFW_KEY_RIGHT)-down(GLFW_KEY_LEFT))*(hover||race?1:.38f);
            }else f.rateScale=bank.output(3,(float)(f.rateScale*100))*.01;
            f.advance(dt,pad.active?pad.sticks:keys);
            if(!f.wait&&f.impact.isEmpty())sound.tick(f);else sound.mute();
        }else sound.mute();
        if(race)cam.chase(f,external);else cam.flight(f);
        if(pad.active){
            if(!race||!external)cam.tilt(toRadians(bank.output(1,(float)f.camPitch)-f.camPitch));
            if(!race||!external)cam.fov=toDegrees(2*atan(tan(toRadians(cam.fov*.5))/bank.output(2,1)));
        }
    }
    void button(String s,int x,int y,int width,boolean on,Runnable fn){ui.btn(s,x,y,width,48,on,fn);}
    void text(String s,int x,int y,int size,int c){ui.text(s,x,y,size,c);}
    void home(){
        ui.g.setPaint(new GradientPaint(0,0,new Color(8,18,30,252),755,0,new Color(8,18,30,0)));
        ui.g.fillRect(0,0,W,H);
        text("NORTH",54,65,26,WHITE);text("FPV",159,65,26,LIME);
        text("1.5    /    LINUX",54,97,14,DIM);
        button("Controls",820,32,140,false,()->{page=2;edit=-1;});
        button("Tuning",973,32,130,false,()->page=3);button("Quit",1116,32,110,false,()->glfwSetWindowShouldClose(win,true));
        text(pad.active?"TX12    /    RADIO":"KEYBOARD    /    MODE 2",55,149,16,LIME);
        text("FREE FLIGHT",51,214,70,WHITE);
        for(int i=0;i<4;i++){
            int y=230+i*81;boolean hold=i==1;int mode=i;boolean selected=custom?i==3:race?i==2:i<2&&hover==hold;
            ui.rect(54,y,387,74,selected?LIME:CARD);ui.rect(56,y+2,383,70,0xff132532);
            text(i==3?"Custom":i==2?"Rocket 350":hold?"Hover":"FPV Acro",79,y+35,23,WHITE);text(i==3?build.value(0)+"   /   Edit settings":i==2?"F1 chase   /   350 km/h":hold?"Brake and hold position":"Manual throttle and rates",79,y+60,16,DIM);
            ui.rect(399,y+33,14,14,selected?LIME:DIM);
            ui.hit.add(new Screen.Hit(new Rectangle(54,y,387,74),()->{choose(mode);if(mode==3)page=4;}));
        }
        ui.btn("Start flight     /     Enter",54,565,387,66,true,this::start);
        text("F11   Full screen      •      Esc   Back",54,660,16,DIM);
        ui.rect(767,546,459,112,0xea0e1a27);
        button("<",779,579,51,false,()->menu(id-1));button(">",1162,579,51,false,()->menu(id+1));
        text("0"+(id+1)+" / 04    "+Atlas.TAGS[id].toUpperCase(Locale.ROOT),850,585,15,LIME);
        text(Atlas.NAMES[id],850,631,40,WHITE);
    }
    void flight(){
        if(paused||!f.impact.isEmpty()){
            ui.rect(365,215,550,275,0xf90e1924);
            text(Atlas.NAMES[id]+"    /    "+(custom?"Custom":race?"Rocket 350":hover?"Hover":"Acro"),397,266,19,LIME);
            text(f.impact.isEmpty()?"Paused":f.impact,397,341,58,WHITE);
            button("Menu",397,393,134,false,()->menu(id));button("Reset",543,393,135,false,this::start);
            if(f.impact.isEmpty())button("Resume",690,393,190,true,()->paused=false);
            return;
        }
        if(hud){
            ui.rect(28,26,302,50,0xd90e1d2a);text((custom?"CUSTOM":race?"ROCKET":hover?"HOVER":"FPV ACRO")+"    /    "+(pad.active?"RADIO":"KEYBOARD"),47,58,18,LIME);
            ui.rect(485,26,310,50,0xdc10212e);
            text("HOME   "+round(hypot(f.x,f.z))+" m      "+(int)f.time+" s",555,58,17,WHITE);
            Graphics2D g=ui.g;java.awt.geom.AffineTransform old=g.getTransform();g.translate(519,51);g.rotate(atan2(-f.x,f.z)+f.heading());g.setColor(new Color(LIME));g.fillPolygon(new int[]{0,9,0,-9},new int[]{-13,10,5,10},4);g.setTransform(old);
            ui.rect(353,614,574,64,0xda10202c);
            text("AGL   "+(round(f.alt*10)*.1f>100?String.valueOf(round(f.alt)):String.valueOf(round(f.alt*10)/10f))+" m",378,653,19,WHITE);
            text(round((custom?hypot(f.vx,f.vz):f.speed)*3.6)+" km/h",580,653,20,WHITE);
            text("THR   "+round((pad.active?pad.sticks:keys)[0]*100)+"%",765,653,19,LIME);
            ui.rect(637,357,6,6,WHITE);
        }
        if(race){
            button(external?"FPV   C":"Chase   C",951,26,164,false,()->external=!external);
            if(hud){ui.rect(28,88,250,43,0xd90e1d2a);text("PEAK    "+round(f.peak*3.6)+" km/h",47,117,17,WHITE);}
        }
        button("Pause",1128,26,120,false,()->paused=true);
        if(world.ready!=id||f.wait||f.cut){
            ui.rect(470,95,340,44,INK);
            text(world.ready!=id?"Loading terrain…":f.wait?(hover?"Center throttle":"Lower throttle"):"Disarmed    /    B or Arm switch",492,124,17,LIME);
        }
    }
    void panel(String s){
        ui.rect(93,35,1094,650,0xfa101e2a);
        text(s,128,104,42,WHITE);button("Back",1026,65,120,false,this::back);
    }
    void saveBuild(){for(int i=0;i<build.v.length;i++)prefs.putInt("build15-"+i,build.v[i]);}
    void workshop(){
        panel("CUSTOM DRONE");
        button("Paint / "+build.value(10),620,65,215,false,()->{build.v[10]=(build.v[10]+1)%5;saveBuild();});
        button("Defaults",854,65,156,false,()->{build.reset();saveBuild();});
        for(int i=0;i<10;i++){
            final int n=i;int x=127+(i/5)*520,y=155+i%5*88;
            ui.rect(x,y,495,75,CARD);text(Dynamics.Build.labels[i],x+16,y+45,18,WHITE);
            text(build.value(i),x+299,y+46,17,LIME);
            for(int d:new int[]{-1,1})button(d<0?"−":"+",x+(d<0?219:425),y+13,55,false,()->{build.change(n,d);saveBuild();});
        }
        text("Auto-saved    /    Assisted flight    •    Horizontal speed limit    •    FPV view sets horizontal FOV",130,645,17,DIM);
    }
    void tuning(){
        panel("FLIGHT TUNING");button("Defaults",854,65,156,false,()->{System.arraycopy(defaults,0,data,0,10);saveTune();});
        for(int i=0;i<10;i++){
            final int n=i;int x=127+(i/5)*520,y=155+i%5*88;
            ui.rect(x,y,495,75,CARD);text(labels[i],x+16,y+45,18,WHITE);
            String value=i==8?new String[]{"Eco","Medium","High"}[data[i]]:i==0||i==7?String.valueOf(data[i]/10f):String.valueOf(data[i]);
            text(value,x+311,y+46,18,LIME);
            for(int d:new int[]{-1,1})button(d<0?"−":"+",x+(d<0?235:419),y+13,55,false,()->{data[n]=min(high[n],max(low[n],data[n]+d*inc[n]));saveTune();});
        }
        text("Acro hover estimate   "+round(f.hoverStick()*100)+"%     /     Changes are saved automatically.",130,645,18,DIM);
    }
    void saveTune(){tune();for(int i=0;i<10;i++)prefs.putInt("tune"+i,data[i]);}
    String source(int row){
        Binding b=bank.bindings[row];if(b==null)return "Learn";
        return b.axis>=0?"A"+(b.axis+1):"B"+(b.keys[0]-63);
    }
    void controls(){
        if(edit>=0&&edit<6){
            panel(NAME[edit]+"    /    "+(edit<4?POS[slot]:"Press"));
            for(int i=0;i<ACTION.length;i++){
                int a=i;button(ACTION[i],132+i%3*336,146+i/3*82,318,bank.actions[edit][slot]==i,()->{
                    bank.actions[edit][slot]=a;pad.save();edit=-1;
                });
            }
            return;
        }
        if(edit>=6){
            int k=edit-6;Knob n=bank.knobs[k];
            panel(NAME[edit]+"    /    "+source(edit));
            float fraction=bank.fraction(edit);
            text(Float.isNaN(fraction)?"Learn both endpoints to activate this knob.":(bank.bindings[edit].axis<0?"Two states":"Analog")+"     "+round(fraction*100)+"%    /    Output  "+round(n.apply(fraction)*10)/10f,130,165,18,DIM);
            button("Learn",819,134,150,false,()->learn(edit));
            button("Clear",979,134,170,false,()->{bank.bindings[edit]=null;pad.save();});
            for(int i=0;i<4;i++){
                int target=i;
                button(Knob.TARGET[i],130+i*258,228,242,n.target==i,()->{
                    if(target>0&&bank.knobs[1-k].target==target)bank.knobs[1-k].set(0);
                    n.set(target);pad.save();
                });
            }
            if(n.target==0)return;
            for(int j=0;j<3;j++){
                int line=j;
                text(new String[]{"Minimum","Maximum","Sensitivity %"}[j],170,354+76*j,20,DIM);
                text(""+(j==0?n.lo:j==1?n.hi:n.curve),700,354+76*j,20,LIME);
                for(int sign:new int[]{-1,1})button(sign<0?"−":"+",sign<0?540:830,322+76*j,100,false,()->{
                    int t=n.target,d=sign*Knob.STEP[t];
                    if(line==0)n.lo=max(Knob.LOW[t],min(n.hi-Knob.STEP[t],n.lo+d));
                    if(line==1)n.hi=min(Knob.HIGH[t],max(n.lo+Knob.STEP[t],n.hi+d));
                    if(line==2)n.curve=max(25,min(200,n.curve+sign*25));
                    pad.save();
                });
            }
            button(n.invert?"Inverted":"Normal direction",167,565,360,n.invert,()->{n.invert=!n.invert;pad.save();});return;
        }
        panel("CONTROLS");
        text(pad.name,130,151,19,LIME);
        text(pad.live(),130,187,15,WHITE);text(pad.buttons(),130,215,15,DIM);
        if(pad.row>=0||pad.step>=0){
            int r=pad.row;
            String prompt=pad.step>=0?Pad.STEPS[pad.step]:NAME[r]+"    /    "+(r>=6?(pad.stage==0?"Fully left":"Fully right"):r>=4?(pad.stage==0?"Release":"Hold pressed"):POS[pad.binary&&pad.stage==1?2:pad.stage]);
            text(prompt,145,331,38,WHITE);
            text("Hold this position and capture it. Keep all other controls still.",145,380,18,DIM);
            text(pad.msg,145,430,17,LIME);
            button("Capture    /    Enter",144,504,275,true,pad::capture);
            if(r>=0&&r<4)button(pad.binary?"Use three states":"Use two states",444,504,235,false,()->{pad.binary=!pad.binary;pad.stage=0;pad.msg="";});
            if(r>=0)button("Clear signal",750,504,209,false,()->{bank.bindings[r]=null;pad.save();pad.cancel();});
            return;
        }
        button("Next device",480,65,160,false,()->pad.pick(pad.jid));
        button("Calibrate",655,65,150,false,()->{if(pad.jid>=0){pad.step=0;pad.msg="";}else message("Connect a joystick first");});
        button(pad.active?"Use keyboard":"Use radio",820,65,182,pad.active,()->{if(pad.ready)pad.active=!pad.active;else message("Calibrate sticks first");});
        for(int i=0;i<6;i++){
            int row=i,x=i==5?641:130,y=245+min(i,4)*60;
            text(NAME[i],x,y+32,20,LIME);
            button(source(i),x+60,y,124,false,()->learn(row));
            for(int j=0;j<(i<4?3:1);j++){
                if(bank.binary(i)&&j==1)continue;
                int n=j;
                button((i<4?POS[j]:"Press")+"   /   "+ACTION[bank.actions[i][j]],x+195+j*277,y,263,bank.index(i)==(i<4?j:1),()->{edit=row;slot=n;});
            }
        }
        for(int j=6;j<8;j++){
            int n=j;button(NAME[j]+"   /   "+Knob.TARGET[bank.knobs[j-6].target]+"   /   "+source(j),130+(j-6)*514,547,485,false,()->edit=n);
        }
        text("W S   Throttle      A D   Yaw      Arrows   Pitch / roll      Space   Pause      R   Restart      M   Mode",131,641,17,DIM);
    }
    void learn(int row){
        if(!pad.ready){message("Calibrate sticks first");return;}
        pad.row=row;pad.stage=0;pad.msg="";pad.binary=false;edit=-1;
    }
    void frame(){
        glfwPollEvents();glfwGetFramebufferSize(win,w,h);
        long now=System.nanoTime();double dt=min(.18,(now-last)*1e-9);last=now;
        if(w[0]<=0||h[0]<=0){glfwWaitEventsTimeout(.1);return;}
        update(dt);world.render(cam,w[0],h[0]);
        glfwGetWindowSize(win,w,h);ui.begin(max(1,w[0]),max(1,h[0]));
        switch(page){case 0:home();break;case 1:flight();break;case 2:controls();break;case 3:tuning();break;case 4:workshop();break;}
        if(now<until&&!toast.isEmpty()){ui.rect(415,116,450,47,INK);text(toast,442,146,18,LIME);}
        ui.end();
    }
    void screenshot(String file)throws Exception{
        int[] data=new int[w[0]*h[0]];
        glReadPixels(0,0,w[0],h[0],GL_BGRA,GL_UNSIGNED_BYTE,data);
        BufferedImage image=new BufferedImage(w[0],h[0],BufferedImage.TYPE_INT_RGB);
        image.setRGB(0,0,w[0],h[0],data,(h[0]-1)*w[0],-w[0]);
        ImageIO.write(image,"png",new File(System.getProperty("java.io.tmpdir"),file+".png"));
        if(glGetError()!=0)throw new Exception("OpenGL test failed");
    }
    void test()throws Exception{
        data[9]=0;
        for(int i=0;i<4;i++){
            choose(0);menu(i);
            for(int k=0;k<110&&world.ready!=i;k++)frame();
            if(world.ready!=i)throw new Exception("Streaming failed");
            for(int k=0;k<8;k++)frame();
            screenshot("win-map"+i);
            for(int mode=0;mode<2;mode++){
                hover=mode==1;start();if(!hover)keys[0]=.46f;
                for(int k=0;k<510;k++)f.step(keys[0],0,0,0);
                frame();if(f.alt<1||!f.impact.isEmpty())throw new Exception("Flight test failed");
                screenshot("win-flight"+i+"-"+mode);
                key(GLFW_KEY_SPACE);frame();key(GLFW_KEY_R);frame();
            }
            choose(2);menu(i);frame();screenshot("rocketMenu"+i);
            start();keys[0]=.7f;
            for(int k=0;k<320;k++)f.step(.7,0,0,0);
            external=true;frame();screenshot("chase"+i);
            external=false;frame();screenshot("rocketFpv"+i);
            if(!f.impact.isEmpty())throw new Exception(f.impact);
            choose(3);menu(i);frame();screenshot("customMenu"+i);
            page=4;frame();screenshot("customEditor"+i);back();
            start();if(f.build!=build||f.fov!=build.v[6])throw new Exception("Build not applied");
            for(int k=0;k<500;k++)f.step(1,0,0,0);
            frame();screenshot("customFlight"+i);
            if(!f.impact.isEmpty()||f.peak*3.6>build.v[0]+.001)throw new Exception("Custom flight invalid");
            System.out.println("PASS "+Atlas.NAMES[i]);
        }
        menu(0);page=2;frame();screenshot("win-controls");edit=6;frame();screenshot("win-knobs");
        page=3;frame();screenshot("win-tuning");System.out.println("Desktop checks passed");
    }
    void run(boolean test)throws Exception{
        GLFWErrorCallback.createPrint().set();if(!glfwInit())throw new IOException("GLFW startup failed");
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);
        glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
        GLFWVidMode screen=glfwGetVideoMode(glfwGetPrimaryMonitor());
        int width=max(800,min(1280, min(screen.width()-100,(screen.height()-110)*16/9)));
        win=glfwCreateWindow(width,width*9/16,"North FPV 1.5 Linux",0,0);
        if(win==0)throw new IOException("OpenGL 3.3 required. Install your graphics driver.");
        glfwSetWindowAspectRatio(win,16,9);glfwSetWindowSizeLimits(win,800,450,GLFW_DONT_CARE,GLFW_DONT_CARE);
        glfwMakeContextCurrent(win);glfwSwapInterval(1);org.lwjgl.opengl.GL.createCapabilities();glBindVertexArray(glGenVertexArrays());
        world.init();ui.init(win);
        glfwSetKeyCallback(win,(w,k,s,a,m)->{if(a==GLFW_PRESS)key(k);});
        glfwSetWindowFocusCallback(win,(w,focused)->{if(!focused&&page==1)paused=true;});
        for(int i=0;i<10;i++)data[i]=prefs.getInt("tune"+i,defaults[i]);
        for(int i=0;i<build.v.length;i++)build.set(i,prefs.getInt("build15-"+i,build.v[i]));
        custom=prefs.getBoolean("custom15",false);race=custom||prefs.getBoolean("rocket",false);hover=!race&&prefs.getBoolean("hover",false);menu(prefs.getInt("map",0));
        if(test)test();else while(!glfwWindowShouldClose(win)){
            long begin=System.nanoTime();frame();glfwSwapBuffers(win);
            long budget=(page==1&&!paused?8:32)-(System.nanoTime()-begin)/1000000;
            if(budget>1)Thread.sleep(budget);
        }
        sound.close();org.lwjgl.glfw.Callbacks.glfwFreeCallbacks(win);glfwDestroyWindow(win);glfwTerminate();
    }
    public static void main(String[] args)throws Exception{new Desktop().run(args.length>0&&args[0].equals("--test"));}
}
