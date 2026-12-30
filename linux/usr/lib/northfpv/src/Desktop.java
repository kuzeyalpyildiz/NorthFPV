package studio.north.fpv;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;
import static studio.north.fpv.Screen.*;
import static studio.north.fpv.SwitchBank.*;
import static java.lang.Math.*;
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
        cam.seed=s.seed;cam.weather=f.weather=s.weather;f.wind=data[0]/10.;f.fov=data[1];f.tilt=data[2];f.gimbal=data[3];f.rate=data[4];f.expo=data[5]*.01;
        f.mass=data[6]*.001;f.maxNewtons=data[7]/10.;cam.quality=data[8];f.volume=data[9];
    }
    void menu(int n){
        id=Math.floorMod(n,Atlas.NAMES.length);page=0;cam.preview(id);f=new Dynamics(new Atlas(id,s.seed));tune();paused=false;toast="";sound.mute();
        prefs.putInt("map",id);
    }
    void choose(int mode){
        custom=mode==3;race=mode==2;hover=mode==1;syncBuild();if(custom)page=4;external=custom?build.v[9]==1:race;
        cam.preview(id);
    }
    void start(){
        syncBuild();tune();if(page!=1)external=custom?build.v[9]==1:race;
        f.configure(custom?build:null);
        f.fov=custom?build.v[6]:data[1];
        f.race=race;prefs.putBoolean("custom15",custom);prefs.putBoolean("rocket",race);
        Arrays.fill(keys,0);keys[0]=hover?.5f:0;
        page=1;paused=false;toast="";last=System.nanoTime();
        f.reset(hover,pad.active&&bank.manualArm(),pad.active);
        Freestyle.launch(f,id,hangar.launch);
        bank.rebase();prefs.putBoolean("hover",hover);
    }
    void message(String s){toast=s;until=System.nanoTime()+1800000000L;}
    void action(int a){
        if(page!=1)return;
        if(a==18){external=!external;return;}
        if(a==19){s.weather=(s.weather+1)%6;cam.weather=f.weather=s.weather;savePilot();message(Session.SKY[s.weather]);return;}
        if(a==17){menu(id);return;}
        if(a==9){start();return;}
        if(!f.impact.isEmpty())return;
        if(a>=6&&a<=8){paused=a==6||a==8&&!paused;return;}
        if(paused)return;
        if(a<=3){
            if(!f.arm(a==1||a==3&&f.cut,sticks()[0])){message(hover?"Center throttle first":"Lower throttle first");return;}
        }else if(a==4||a==5){
            if(race||custom){message("Select aircraft in the menu");return;}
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
        else if(page==0&&hangar.section!=0)hangar.section=hangar.section==4?2:hangar.section==2?3:0;
        else if(page==0)glfwSetWindowShouldClose(win,true);
        else menu(id);
    }
    void key(int code){
        if(page==0&&hangar.section==4&&hangar.listen>=0){
            if(code==GLFW_KEY_ESCAPE)hangar.listen=-1;
            else if(s.bind(hangar.listen,code)){hangar.listen=-1;savePilot();}
            return;
        }
        if(code==GLFW_KEY_ESCAPE)back();
        else if(code==GLFW_KEY_F11){
            long monitor=glfwGetPrimaryMonitor();GLFWVidMode v=glfwGetVideoMode(monitor);full=!full;
            if(full)glfwSetWindowMonitor(win,monitor,0,0,v.width(),v.height(),v.refreshRate());
            else glfwSetWindowMonitor(win,0,60,60,1120,630,GLFW_DONT_CARE);
        }else if(page==0){
            if(code==GLFW_KEY_ENTER&&hangar.section==0)start();
            if(hangar.section==0&&(code==GLFW_KEY_LEFT||code==GLFW_KEY_RIGHT))menu(id+(code==GLFW_KEY_LEFT?-1:1));
        }else if(page==1){
            if(code==GLFW_KEY_SPACE)action(8);
            for(int i=8;i<16;i++)if(code==s.keys[i]){
                action(new int[]{18,19,9,3,16,hover?4:5,13,14}[i-8]);break;
            }
        }else if(page==2&&code==GLFW_KEY_ENTER&&(pad.step>=0||pad.row>=0))pad.capture();
    }
    int down(int k){return glfwGetKey(win,k)==GLFW_PRESS?1:0;}
    void update(double dt){
        boolean disconnected=pad.poll(page==1,this::action);
        if(disconnected&&page==1){menu(id);message("Controller disconnected");}
        if(page!=1){sound.mute();return;}
        if(!paused&&f.impact.isEmpty()&&world.loaded(id,s.seed)){
            if(!pad.active){
                int t=down(s.keys[0])-down(s.keys[1]);
                keys[0]=hover?.5f+.5f*t:(float)max(0,min(1,keys[0]+t*dt*(down(GLFW_KEY_LEFT_SHIFT)>0?.12:.49)));
                keys[1]=(down(s.keys[3])-down(s.keys[2]))*.48f;
                keys[2]=(down(s.keys[4])-down(s.keys[5]))*(hover||race?1:.38f);
                keys[3]=(down(s.keys[7])-down(s.keys[6]))*(hover||race?1:.38f);
            }else f.rateScale=bank.output(3,(float)(f.rateScale*100))*.01;
            f.advance(dt,sticks());
            if(!f.wait&&f.impact.isEmpty())sound.tick(f);else sound.mute();
        }else sound.mute();
        cam.follow(f,external);
        if(pad.active){
            if(!external)cam.tilt(toRadians(bank.output(1,(float)f.camPitch)-f.camPitch));
            if(!external)cam.fov=toDegrees(2*atan(tan(toRadians(cam.fov*.5))/bank.output(2,1)));
        }
    }
    void button(String s,int x,int y,int width,boolean on,Runnable fn){ui.btn(s,x,y,width,48,on,fn);}
    void text(String s,int x,int y,int size,int c){ui.text(s,x,y,size,c);}
    final Hangar hangar=new Hangar(build,false);
    final Session s=hangar.s;
    void savePilot(){s.save(prefs::putInt);}
    float[] sticks(){return s.apply(pad.active?pad.sticks:keys,hover,pad.active);}
    int mode(){return custom?3:race?2:hover?1:0;}
    void hangar(boolean editPage){
        hangar.raw=pad.active?pad.sticks:keys;hangar.hovering=hover;hangar.radio=pad.active;
        hangar.px=ui.mx;hangar.py=ui.my;
        String input=pad.active?"Radio":"Keyboard";
        if(editPage)hangar.editor(ui,input);else hangar.home(ui,mode(),id,input,data[6],data[2],data[3]);
        boolean pressed=glfwGetMouseButton(win,GLFW_MOUSE_BUTTON_LEFT)==GLFW_PRESS;
        if(ui.clicked||pressed&&hangar.drag>=0){
            int action=hangar.input(ui.mx,ui.my,editPage,!ui.clicked);
            ui.clicked=false;
            if(action>=0&&action<4)choose(action);
            switch(action){
                case Hangar.START:start();break;
                case Hangar.PREV:menu(id-1);break;
                case Hangar.NEXT:menu(id+1);break;
                case Hangar.CONTROLS:page=2;edit=-1;break;
                case Hangar.OPTIONS:hangar.section=3;page=0;break;
                case Hangar.DEFAULTS:hangar.resetCategory(defaults);saveTune();message("Category reset");break;
                case Hangar.TUNED:saveTune();break;
                case Hangar.QUIT:glfwSetWindowShouldClose(win,true);break;
                case Hangar.PLACES:hangar.begin(id);hangar.section=1;page=0;break;
                case Hangar.INPUTS:hangar.section=2;page=0;break;
                case Hangar.APPLY:savePilot();hangar.section=0;menu(hangar.site);break;
                case Hangar.PROFILE:savePilot();break;
                case Hangar.HOME:hangar.section=0;menu(id);break;
                case Hangar.EDIT:hangar.section=0;choose(3);break;
                case Hangar.RESET:build.reset();syncBuild();saveBuild();break;
                case 14:syncBuild();saveBuild();break;
            }
        }
        if(!pressed)hangar.drag=-1;
    }
    void syncBuild(){
        if(custom){hover=build.type==2;race=build.type==3;}
    }
    void flight(){
        if(paused||!f.impact.isEmpty()){
            ui.box(0,0,1280,720,0,0x84081018);ui.box(362,206,556,294,18,0xfa101821);
            text(Atlas.NAMES[id]+"    /    "+(custom?"Custom":race?"Rocket 350":hover?"Hover":"Acro"),397,266,19,LIME);
            ui.text(f.impact.isEmpty()?"Paused":f.impact,397,316,41,WHITE,1);
            ui.text((int)f.time+" s in flight     /     "+round(f.peak*3.6)+" km/h peak",397,359,17,DIM,0);
            button("Menu",397,393,134,false,()->menu(id));button("Reset",543,393,135,false,this::start);
            if(f.impact.isEmpty())button("Resume",690,393,190,true,()->paused=false);
            return;
        }
        if(hud)hangar.instruments(ui,f,mode(),sticks()[0],1280);
        button((external?"FPV   ":"Chase   ")+hangar.keyLabel(s.keys[8]),951,31,164,false,()->external=!external);
        button("Pause",1128,31,120,false,()->paused=true);
        if(!world.loaded(id,s.seed)||f.wait||f.cut){
            ui.rect(470,95,340,44,INK);
            text(!world.loaded(id,s.seed)?"Loading terrain…":f.wait?(hover?"Center throttle":"Lower throttle"):"Disarmed  /  "+hangar.keyLabel(s.keys[11])+" or Arm switch",492,124,17,LIME);
        }
    }
    void panel(String s){
        ui.box(0,0,W,H,0,Hangar.BG);ui.box(93,35,1094,650,18,Hangar.SURFACE);
        ui.text(s,128,89,30,WHITE,1);button("Back",1026,65,120,false,this::back);
    }
    void saveBuild(){build.save(prefs::putInt);}
    void saveTune(){tune();for(int i=0;i<10;i++)prefs.putInt("tune"+i,data[i]);}
    String source(int row){
        Binding b=bank.bindings[row];if(b==null)return "Learn";
        return b.axis>=0?"A"+(b.axis+1):"B"+(b.keys[0]-63);
    }
    void controls(){
        if(edit>=0&&edit<6){
            panel(NAME[edit]+"    /    "+(edit<4?POS[slot]:"Press"));
            for(int i=0;i<ACTION.length;i++){
                int a=i;button(ACTION[i],132+i%3*336,140+i/3*73,318,bank.actions[edit][slot]==i,()->{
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
        if(pad.jid>=0)text(pad.axisCount+" axes    /    "+pad.keyCount+" buttons",860,151,16,DIM);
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
        text(pad.named(),131,641,15,DIM);
    }
    void learn(int row){
        if(!pad.ready){message("Calibrate sticks first");return;}
        pad.row=row;pad.stage=0;pad.msg="";pad.binary=false;edit=-1;
    }
    final int[] ww={0},wh={0};
    void frame(){
        glfwPollEvents();glfwGetFramebufferSize(win,w,h);
        long now=System.nanoTime();double dt=min(.18,(now-last)*1e-9);last=now;
        if(w[0]<=0||h[0]<=0){glfwWaitEventsTimeout(.1);return;}
        update(dt);if(page==0)cam.seconds=System.nanoTime()*1e-9;if(page==1||page==0&&hangar.section==0||!world.loaded(id,s.seed))world.render(cam,w[0],h[0]);
        if(page!=1&&(page!=0||hangar.section!=0)){
            glClearColor(.055f,.063f,.075f,1);glClear(GL_COLOR_BUFFER_BIT);
        }
        glfwGetWindowSize(win,ww,wh);ui.begin(max(1,ww[0]),max(1,wh[0]),w[0],h[0]);
        switch(page){case 0:hangar(false);break;case 1:flight();break;case 2:controls();break;case 4:hangar(true);break;}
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
    void freestyleTest()throws Exception{
        hangar.section=0;hangar.launch=0;
        choose(0);s.weather=0;data[8]=1;data[9]=0;
        double[][] views={{1.5,4.6,-22,.08,.07},{-19,92,-38,.19,-1.02},{1.6,14,-37,.27,-.23},{.4,5,-15,.06,.04}};
        for(int id=4;id<8;id++){
            s.seed=392407;menu(id);
            for(int j=0;j<65&&!world.loaded(id,s.seed);j++)frame();
            if(!world.loaded(id,s.seed))throw new IllegalStateException("Missing map "+id);
            for(int j=0;j<7;j++)frame();
            screenshot("freestyle"+id);
            world.render(cam,w[0],h[0]);screenshot("tech"+id);
            double[] v=views[id-4];cam.x=v[0];cam.y=v[1];cam.z=v[2];cam.aim(v[3],v[4]);cam.fov=106;
            world.render(cam,w[0],h[0]);screenshot("inside"+id);
            for(int h=0;h<3;h++){
                hangar.launch=h;choose(1);start();
                for(int j=0;j<860;j++)f.step(.5,0,0,0);
                if(!f.impact.isEmpty()||f.alt<1.6)throw new IllegalStateException("Spawn "+id+" / "+h+" "+f.impact);
                frame();screenshot("start"+id+"-"+h);
            }
            hangar.launch=1;choose(0);menu(id);frame();screenshot("high"+id);hangar.launch=0;
            System.out.println("PASS terrain, ground and high starts on "+Atlas.NAMES[id]);
        }
        hangar.begin(4);hangar.section=1;frame();screenshot("freestyleWorld");
    }
    void testPad() throws Exception{
        Pad probe=new Pad();
        java.util.prefs.Preferences tmp=java.util.prefs.Preferences.userRoot().node("studio/north/test-"+java.util.UUID.randomUUID());
        try{
            probe.prefs=tmp;
            int[] ids={7,2,6,0};
            for(int id:ids)probe.bank.axis(id,0);
            probe.step=0;probe.capture();
            for(int id:ids){
                probe.bank.axis(id,-.55f);probe.capture();
                probe.bank.axis(id,.42f);probe.capture();probe.bank.axis(id,0);
            }
            if(!probe.ready||!probe.active||!Arrays.equals(ids,probe.map))throw new AssertionError("Pad calibration");
            probe.bank.seen[7]=false;probe.restore();
            if(probe.ready)throw new AssertionError("Stale layout");
            probe.bank.seen[7]=true;probe.restore();
            if(!probe.ready)throw new AssertionError("Pad restore");
            probe.row=4;probe.capture();probe.bank.key(111,true);probe.bank.key(111,false);probe.capture();
            if(probe.row!=-1||probe.bank.bindings[4]==null)throw new AssertionError("Short press");
            System.out.println("PASS desktop radio calibration, changed layout, restore and pulse");
        }finally{tmp.removeNode();}
    }
    void test()throws Exception{
        testPad();
        if(Boolean.getBoolean("north.technical")){freestyleTest();return;}
        s.seed=s.weather=hangar.section=0;data[9]=0;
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
            build.select(i);choose(3);menu(i);frame();screenshot("customMenu"+i);
            page=4;frame();screenshot("customEditor"+i);hangar.tab=1;frame();screenshot("handling"+i);hangar.tab=2;frame();screenshot("camera"+i);hangar.tab=0;back();
            start();if(f.build!=build||f.fov!=build.v[6])throw new Exception("Build not applied");
            keys[0]=hover?.5f:race?.7f:.53f;for(int k=0;k<500;k++)f.step(keys[0],0,0,0);
            frame();screenshot("customFlight"+i);external=true;frame();screenshot("customView"+i);
            if(!f.impact.isEmpty()||race&&f.peak*3.6>build.v[0]+.001)throw new Exception("Custom flight invalid");
            System.out.println("PASS "+Atlas.NAMES[i]);
        }
        menu(0);page=2;frame();screenshot("win-controls");edit=6;frame();screenshot("win-knobs");
        page=0;hangar.section=3;frame();screenshot("win-tuning");hangar.section=0;if(!Atlas.nativeMaps)throw new Exception("Rust JNI did not load");
        s.seed=471923;choose(0);data[8]=2;
        for(int i=0;i<4;i++){
            s.weather=new int[]{1,0,4,5}[i];menu(i);
            for(int k=0;k<28;k++)frame();
            if(!world.loaded(i,s.seed))throw new Exception("Seeded map failed");
            screenshot("home3-"+i);
            for(int j=0;j<(i==0?6:1);j++){
                if(i==0)cam.weather=j;
                world.render(cam,w[0],h[0]);screenshot("valley"+i+"-"+j);
            }
        }
        hangar.section=1;hangar.begin(id);frame();screenshot("places3");
        hangar.section=4;frame();screenshot("keyboard3");hangar.section=2;hangar.axis=2;s.curves[0][2][1]=65;frame();screenshot("input3");
        freestyleTest();
        page=0;hangar.section=3;
        for(int[] size:new int[][]{{800,600,1},{1120,480,2},{1024,640,3},{640,360,0}}){
            glfwSetWindowSize(win,size[0],size[1]);hangar.category=size[2];frame();frame();
            if(w[0]!=size[0]||h[0]!=size[1]||Math.abs(ui.vw*9-ui.vh*16)>9||
               ui.pointer(ww[0]/2.,ww[0],w[0],ui.left,ui.vw,1280)!=640)throw new AssertionError("UI resize");
            screenshot("settings"+size[0]);
        }
        System.out.println("Desktop checks passed");
    }
    void run(boolean test)throws Exception{
        GLFWErrorCallback.createPrint().set();if(!glfwInit())throw new IOException("GLFW startup failed");
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);
        glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
        GLFWVidMode screen=glfwGetVideoMode(glfwGetPrimaryMonitor());
        int width=max(640,min(1280, min(screen.width()-100,(screen.height()-110)*16/9)));
        win=glfwCreateWindow(width,width*9/16,"NorthFPV hotfix",0,0);
        if(win==0)throw new IOException("OpenGL 3.3 required. Install your graphics driver.");
        glfwSetWindowSizeLimits(win,640,360,GLFW_DONT_CARE,GLFW_DONT_CARE);
        glfwMakeContextCurrent(win);glfwSwapInterval(1);org.lwjgl.opengl.GL.createCapabilities();glBindVertexArray(glGenVertexArrays());
        world.init();ui.init(win);
        glfwSetKeyCallback(win,(w,k,s,a,m)->{if(a==GLFW_PRESS)key(k);});
        glfwSetWindowFocusCallback(win,(w,focused)->{if(!focused&&page==1)paused=true;});
        for(int i=0;i<10;i++)data[i]=prefs.getInt("tune"+i,defaults[i]);
        hangar.setup(data,low,high,inc);build.load(prefs::getInt);s.load(prefs::getInt);
        custom=prefs.getBoolean("custom15",false);race=custom||prefs.getBoolean("rocket",false);hover=!race&&prefs.getBoolean("hover",false);syncBuild();menu(prefs.getInt("map",0));
        if(test)test();else while(!glfwWindowShouldClose(win)){
            long begin=System.nanoTime();frame();glfwSwapBuffers(win);
            long budget=(page==1&&!paused?8:32)-(System.nanoTime()-begin)/1000000;
            if(budget>1)Thread.sleep(budget);
        }
        sound.close();org.lwjgl.glfw.Callbacks.glfwFreeCallbacks(win);glfwDestroyWindow(win);glfwTerminate();
    }
    public static void main(String[] args)throws Exception{new Desktop().run(args.length>0&&args[0].equals("--test"));}
}
