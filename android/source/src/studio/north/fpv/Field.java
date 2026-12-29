package studio.north.fpv;

import android.graphics.*;
import android.content.SharedPreferences;
import android.view.MotionEvent;
import android.view.View;
import java.util.Arrays;
import java.util.Locale;
import static java.lang.Math.*;

/** Native flight deck and touch / radio control. All simulation and input live on the UI thread. */
final class Field extends View {
    static final int LIME=0xffff734b,INK=0xff0e1013,WHITE=0xfff5f9fc,MUTED=0xffb7c9d7,GLASS=0xdd10202d;
    static final int MENU=0,FLY=1,RADIO=2,CAL=4,BUILD=5;
    final MainActivity host;final Landscape world;final Landscape.Lens camera=new Landscape.Lens();
    final SharedPreferences prefs;
    final Rotors sound=new Rotors();
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final Typeface bold,regular,display;
    final float[] axes=new float[4],raw=new float[64],mid=new float[64],pos=new float[4],neg=new float[4];
    final int[] map=new int[4],pointer={-1,-1};
    final String[] prompts={"Center both sticks, including throttle","Throttle fully up","Throttle fully down","Yaw right","Yaw left","Pitch forward","Pitch back","Roll right","Roll left"};
    final String[] labels={"Throttle","Yaw","Pitch","Roll"};
    final String[] settings={"Wind","Graphics","Motor sound","Horizontal FOV","FPV tilt","Hover gimbal","Acro rate","Acro expo","Quad mass","Peak thrust"};
    final int[] defaults={15,1,22,112,15,-12,640,53,680,408};
    final int[] minVal={0,0,0,75,0,-90,180,0,300,180},maxVal={110,2,100,135,60,35,1120,88,1200,660};
    final int[] steps={5,1,5,3,3,3,20,3,20,12};
    final int[] cfg=defaults.clone();
    Dynamics f;int id,page,step;final Dynamics.Build build=new Dynamics.Build();boolean custom;boolean race,external=true,hover,radio,available,calibrated,freeze,hud=true;
    long last,until;
    float w,h,s,top;
    String msg="";
    Canvas cv;
    Field(MainActivity a,Landscape world){
        super(a);this.world=world;host=a;prefs=a.getPreferences(0);
        bold=Typeface.createFromAsset(a.getAssets(),"Inter_700Bold.ttf");
        display=Typeface.createFromAsset(a.getAssets(),"BarlowCondensed_700Bold.ttf");
        regular=Typeface.createFromAsset(a.getAssets(),"Inter_400Regular.ttf");
        for(int i=0;i<cfg.length;i++)cfg[i]=prefs.getInt("profile12-"+i,defaults[i]);
        hangar.setup(cfg,minVal,maxVal,steps);build.load(prefs::getInt);sess.load(prefs::getInt);
        custom=prefs.getBoolean("custom15",false);race=custom||prefs.getBoolean("rocket",false);hover=!race&&prefs.getBoolean("hover12",false);syncBuild();select(prefs.getInt("scene12",0));
    }
    void select(int region){
        id=Math.floorMod(region,Atlas.NAMES.length);f=new Dynamics(new Atlas(id,sess.seed));apply();
        prefs.edit().putInt("scene12",id).apply();menu();
    }
    void apply(){
        camera.seed=sess.seed;camera.weather=f.weather=sess.weather;f.wind=cfg[0]/10.;camera.quality=cfg[1];f.volume=cfg[2];f.fov=cfg[3];f.tilt=cfg[4];f.gimbal=cfg[5];
        f.rate=cfg[6];f.expo=cfg[7]/100.;f.mass=cfg[8]*.001;f.maxNewtons=cfg[9]/10.;
    }
    void info(String text){msg=text;until=System.nanoTime()+2400000000L;postInvalidateDelayed(2450);invalidate();}
    void menu(){
        freeze=false;apply();page=MENU;pointer[0]=pointer[1]=-1;sound.mute();msg="";
        camera.preview(id);world.submit(camera);invalidate();
    }
    void close(){sound.close();}
    void choose(int mode){
        custom=mode==3;race=mode==2;hover=mode==1;syncBuild();menu();if(custom)page=BUILD;
    }
    void start(){
        syncBuild();apply();if(page!=FLY)external=custom?build.v[9]==1:race;
        f.configure(custom?build:null);
        f.fov=custom?build.v[6]:cfg[3];
        f.race=race;prefs.edit().putBoolean("custom15",custom).putBoolean("rocket",race).apply();
        page=FLY;freeze=false;msg="";last=System.nanoTime();pointer[0]=pointer[1]=-1;
        if(!radio){Arrays.fill(axes,0);axes[0]=hover?.5f:0;}else packet();
        f.reset(hover,radio&&host.bank.manualArm(),radio);
        Freestyle.launch(f,id,hangar.launch);
        prefs.edit().putBoolean("hover12",hover).apply();
        frame();postInvalidateOnAnimation();
    }
    void frame(){
        camera.follow(f,external);
        if(radio&&!external){
            double pitch=host.bank.output(1,(float)f.camPitch);
            camera.tilt(toRadians(pitch-f.camPitch));
            camera.fov=toDegrees(2*atan(tan(toRadians(camera.fov/2))/host.bank.output(2,1)));
        }
        world.submit(camera);
    }
    void pause(boolean on){
        freeze=on;last=System.nanoTime();pointer[0]=pointer[1]=-1;
        if(!radio){axes[1]=axes[2]=axes[3]=0;if(hover)axes[0]=.5f;}
        if(on)sound.mute();
        invalidate();
    }
    void suspend(){if(page==FLY)pause(true);sound.mute();}
    void back(){
        if(page==MENU&&hangar.section!=0){hangar.section=hangar.section==4?2:hangar.section==2?3:0;invalidate();}
        else if(page==MENU)host.finish();
        else if(page==FLY&&!freeze&&f.impact.isEmpty())pause(true);
        else if(page==CAL){restore();page=RADIO;if(available)packet();invalidate();}
        else menu();
    }
    void action(int a){
        if(page!=FLY||!radio)return;
        if(a==18){external=!external;return;}
        if(a==19){sess.weather=(sess.weather+1)%6;camera.weather=f.weather=sess.weather;savePilot();info(Session.SKY[sess.weather]);return;}
        if(a==17){menu();return;}
        if(a==9){start();return;}
        if(!f.impact.isEmpty())return;
        if(a>=6&&a<=8){pause(a==8?!freeze:a==6);return;}
        if(freeze)return;
        String name=SwitchBank.ACTION[a];
        if(a<=3){
            boolean on=a==1||a==3&&f.cut;
            if(!f.arm(on,sticksOut()[0])){info(hover?"Center throttle, then arm":"Lower throttle, then arm");return;}
            name=f.cut?"Disarmed":"Armed";
        }else if(a==4||a==5){
            if(race||custom){info("Select aircraft in the menu");return;}
            if(hover==(a==5))return;
            hover=a==5;f.setMode(hover);f.wait=!f.airborne;
        }else if(a>=10&&a<=12)f.rateScale=a==10?.58:a==11?1:1.28;
        else if(a>=13&&a<=15){
            double base=race?f.baseTilt():hover?f.gimbal:f.tilt;
            f.tiltOffset=a==15?0:Dynamics.limit(base+f.tiltOffset+(a==13?5:-5),-90,60)-base;
            name="Camera  "+round(base+f.tiltOffset)+"°";
        }else if(a==16)hud=!hud;
        info(name);
    }
    void lost(){
        boolean used=radio||page==CAL;
        available=calibrated=radio=false;Arrays.fill(raw,0);Arrays.fill(axes,0);
        if(used){menu();info("Radio disconnected");}
        invalidate();
    }
    void input(int axis,float v){if(axis>=0&&axis<64)raw[axis]=max(-1,min(1,v));}
    void restore(){
        calibrated=false;host.reserveSticks(null);
        String value=prefs.getString(host.calibrationKey(),"");if(value.isEmpty())return;
        String[] parts=value.split(",");
        if(parts.length!=16)return;
        try{
            for(int i=0;i<4;i++){
                int k=i*4;map[i]=Integer.parseInt(parts[k]);
                if(map[i]<0||map[i]>=64||!host.bank.seen[map[i]])return;
                mid[map[i]]=Float.parseFloat(parts[k+1]);pos[i]=Float.parseFloat(parts[k+2]);neg[i]=Float.parseFloat(parts[k+3]);
            }
            if(!RadioChannels.valid(map,mid,pos,neg,host.bank.seen))return;
            calibrated=true;host.reserveSticks(map);
        }catch(NumberFormatException ignore){}
    }
    void packet(){
        if(!available){
            available=true;restore();
            if(calibrated&&page!=FLY&&prefs.getBoolean("preferRadio",true))radio=true;
        }
        if(calibrated&&(radio||page==RADIO)){
            for(int i=0;i<4;i++){
                axes[i]=RadioChannels.normalized(i,raw[map[i]],mid[map[i]],pos[i],neg[i]);
            }
        }
        if(page!=FLY||freeze)invalidate();
    }
    void chooseRadio(boolean on){
        radio=on;prefs.edit().putBoolean("preferRadio",on).apply();if(on)packet();menu();
    }
    void capture(){
        if(step==0)System.arraycopy(raw,0,mid,0,64);
        else{
            int n=(step-1)/2;
            if(step%2==1){
                int axis=RadioChannels.detect(host.bank,mid,map,n);
                if(axis<0){info(RadioChannels.error(axis));return;}
                map[n]=axis;pos[n]=raw[axis];
            }else{
                int axis=map[n];
                if((raw[axis]-mid[axis])*signum(pos[n]-mid[axis])>-.12f){info("Move the same stick the other way");return;}
                neg[n]=raw[axis];
            }
        }
        msg="";
        if(++step==9){
            StringBuilder v=new StringBuilder();
            for(int i=0;i<4;i++)v.append(map[i]).append(',').append(mid[map[i]]).append(',').append(pos[i]).append(',').append(neg[i]).append(',');
            prefs.edit().putString(host.calibrationKey(),v.toString()).apply();
            calibrated=true;host.reserveSticks(map);chooseRadio(true);info("Radio ready");
        }
    }
    void color(int c){pen.setColor(c);pen.setStyle(Paint.Style.FILL);pen.setShader(null);}
    void rect(float x,float y,float width,float height,float r,int col){
        color(col);cv.drawRoundRect(x,y,x+width,y+height,r,r,pen);
    }
    void dot(float x,float y,float r,int col){color(col);cv.drawCircle(x,y,r,pen);}
    void line(float x,float y,float a,float b,int col,float thickness){
        color(col);pen.setStrokeWidth(thickness);pen.setStrokeCap(Paint.Cap.ROUND);cv.drawLine(x,y,a,b,pen);
    }
    void ring(float x,float y,float r,int col,float thickness){
        color(col);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(thickness);cv.drawCircle(x,y,r,pen);
    }
    void txt(String text,float x,float y,float size,int c,Typeface font,Paint.Align align){
        color(c);pen.setTextAlign(align);pen.setTypeface(font);pen.setTextSize(size);
        cv.drawText(text,x,y-(pen.ascent()+pen.descent())*.5f,pen);
    }
    void label(String t,float x,float y,float size,int col){txt(t,x,y,size,col,bold,Paint.Align.LEFT);}
    void center(String t,float x,float y,float size,int col){txt(t,x,y,size,col,bold,Paint.Align.CENTER);}
    void big(String t,float x,float y,float size){txt(t,x,y,size,WHITE,display,Paint.Align.LEFT);}
    void note(String t,float x,float y,float size){txt(t,x,y,size,MUTED,regular,Paint.Align.LEFT);}
    void button(float x,float y,float width,float height,String t,boolean bright){
        rect(x,y,width,height,10,bright?LIME:GLASS);
        center(t,x+width*.5f,y+height*.5f,15,bright?INK:WHITE);
    }
    void arrow(float x,float y,int sign,int col){
        line(x-3*sign,y-7,x+4*sign,y,col,2.7f);line(x+4*sign,y,x-3*sign,y+7,col,2.7f);
    }
    final Hangar hangar=new Hangar(build,true);
    final android.util.LruCache<String,Bitmap> art=new android.util.LruCache<String,Bitmap>(24576){
        protected int sizeOf(String key,Bitmap bitmap){return bitmap.getAllocationByteCount()/1024;}
    };
    final Hangar.Draw painter=new Hangar.Draw(){
        public void box(int x,int y,int w,int h,int radius,int c){rect(x,y,w,h,radius,c);}
        public void text(String text,int x,int y,int size,int c,int style){
            txt(text,x,y,size,c,style==0?regular:bold,style==2?Paint.Align.CENTER:Paint.Align.LEFT);
        }
        public void line(int x,int y,int u,int v,int width,int col){Field.this.line(x,y,u,v,col,width);}
        public void image(String name,int x,int y,int w,int h){
            Bitmap img=art.get(name);
            if(img==null){
                try(java.io.InputStream in=host.getAssets().open("studio/"+name+(name.startsWith("d")?".png":".jpg"))){
                    img=BitmapFactory.decodeStream(in);art.put(name,img);
                }catch(java.io.IOException ex){return;}
            }
            color(WHITE);pen.setFilterBitmap(true);
            float scale=max(w/(float)img.getWidth(),h/(float)img.getHeight());
            if(name.startsWith("d"))scale=min(w/(float)img.getWidth(),h/(float)img.getHeight());
            float dx=(img.getWidth()*scale-w)/2,dy=(img.getHeight()*scale-h)/2;
            cv.save();cv.clipRect(x,y,x+w,y+h);
            cv.drawBitmap(img,null,new RectF(x-dx,y-dy,x+w+dx,y+h+dy),pen);cv.restore();
        }
    };
    void syncBuild(){if(custom){race=build.type==3;hover=build.type==2;}}
    final Session sess=hangar.s;
    void savePilot(){SharedPreferences.Editor e=prefs.edit();sess.save((k,v)->e.putInt(k,v));e.apply();}
    float[] sticksOut(){return sess.apply(axes,hover,radio);}
    int mode(){return custom?3:race?2:hover?1:0;}
    final MenuFit fit=new MenuFit(painter);
    void hangar(){
        hangar.raw=axes;hangar.hovering=hover;hangar.radio=radio;
        if(page==MENU&&hangar.section==0){
            camera.seconds=System.nanoTime()*1.e-9;world.submit(camera);
            if(sess.weather>=4)postInvalidateDelayed(51);
        }else cv.drawColor(Hangar.BG);

        String input=radio?"Radio":"Touch";
        if(page==BUILD)hangar.editor(fit,input);
        else hangar.home(fit,mode(),id,input,cfg[8],cfg[4],cfg[5]);
    }
    void garageTouch(float x,float y,boolean moving){
        if(fit.unit<=0)return;
        int action=hangar.input(fit.touchX(x,y),fit.touchY(y),page==BUILD,moving);
        hangar.px=hangar.py=-1;
        if(action>=0&&action<4)choose(action);
        switch(action){
            case Hangar.START:start();break;
            case Hangar.PREV:select(id-1);break;
            case Hangar.NEXT:select(id+1);break;
            case Hangar.CONTROLS:page=RADIO;if(available)packet();break;
            case Hangar.OPTIONS:hangar.section=3;page=MENU;break;
            case Hangar.DEFAULTS:hangar.resetCategory(defaults);saveTune();info("Category reset");break;
            case Hangar.TUNED:saveTune();break;
            case Hangar.SWITCH:host.openBindings();break;
            case Hangar.PLACES:hangar.begin(id);hangar.section=1;page=MENU;break;
            case Hangar.INPUTS:hangar.section=2;page=MENU;break;
            case Hangar.APPLY:savePilot();hangar.section=0;select(hangar.site);break;
            case Hangar.PROFILE:savePilot();break;
            case Hangar.HOME:hangar.section=0;menu();break;
            case Hangar.EDIT:hangar.section=0;choose(3);break;
            case Hangar.RESET:build.reset();saveBuild();break;
            case 14:saveBuild();break;
        }
        invalidate();
    }
    void saveBuild(){
        syncBuild();SharedPreferences.Editor e=prefs.edit();build.save((key,val)->e.putInt(key,val));e.apply();
    }
    void saveTune(){
        apply();SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<10;i++)e.putInt("profile12-"+i,cfg[i]);
        e.apply();world.submit(camera);
    }
    void radioPanel(){
        cv.drawColor(0xf50b1723);
        big("Radio   /   BLE + USB",36,49,38);button(w-146,26,110,45,page==CAL?"Cancel":"Done",false);
        float x=w*.5f;
        if(page==CAL){
            center("STICK CALIBRATION     /     "+(step+1)+" OF 9",x,129,15,LIME);
            txt(prompts[step],x,193,34,WHITE,display,Paint.Align.CENTER);
            center("Hold this position and tap Capture. Keep all other axes centered.",x,245,16,MUTED);
            rect(x-180,281,360,4,2,0x55698397);rect(x-180,281,360*(step+1)/9,4,2,LIME);
            button(x-120,332,240,60,"Capture",true);
            return;
        }
        button(w-333,26,171,45,"Next device",false);
        String title=host.radioName();
        center(title.length()>58?title.substring(0,55)+"...":title,x,87,14,LIME);
        center(available?calibrated?"Calibrated    /    Move the sticks to check the readings":"Radio detected    /    Calibrate your four stick axes":"Pair BLE Joystick or connect USB, then move both sticks",x,117,18,WHITE);
        if(available&&calibrated){
            for(int i=0;i<4;i++){
                float y=174+i*39;
                label(labels[i]+"  ·  "+android.view.MotionEvent.axisToString(map[i]).replace("AXIS_",""),x-318,y,15,WHITE);
                rect(x-147,y-3,320,6,3,0xff415669);
                float p=i==0?axes[0]:(axes[i]+1)*.5f;
                dot(x-147+320*p,y,7,LIME);label(round(axes[i]*100)+"%",x+198,y,15,LIME);
            }
        }else{
            center("Move both sticks after pairing to select the controller.",x,197,16,MUTED);
            center("Assign independent channels to throttle, yaw, pitch and roll.",x,230,16,MUTED);
            center("After calibration, open Switches to learn switches and knobs.",x,263,16,MUTED);
        }
        button(x-310,355,190,56,"Use touch",!radio&&calibrated);
        button(x-95,355,190,56,calibrated?"Recalibrate":"Calibrate",!calibrated&&available);
        button(x+120,355,190,56,"Use radio",calibrated);
    }
    float stickX(int i){return i==0?132:w-132;}
    int vertical(int i){return Session.LAYOUT[sess.layout][i*2];}
    int horizontal(int i){return Session.LAYOUT[sess.layout][i*2+1];}
    float travel(){return 54+16*sess.reach;}
    void sticks(){
        for(int i=0;i<2;i++){
            float x=stickX(i),y=347;
            float r=travel();
            rect(x-r-14,y-r-14,2*r+28,2*r+28,22,(30+sess.opacity*70)<<24|0x0e1013);
            line(x-r,y,x+r,y,0x99ffffff,1);line(x,y-r,x,y+r,0x99ffffff,1);
            for(int k=-2;k<=2;k++){
                line(x+k*r/2,y-4,x+k*r/2,y+4,0xaaffffff,1);
                line(x-4,y+k*r/2,x+4,y+k*r/2,0xaaffffff,1);
            }
            float a=x+r*axes[horizontal(i)],b=y-r*(vertical(i)==0?axes[0]*2-1:axes[2]);
            dot(a,b,18,0xb0182a36);ring(a,b,16,0xcbffffff,1.8f);dot(a,b,9,LIME);
        }
    }
    String distance(double n){return n>=1000?String.format(Locale.ROOT,"%.2f km",n*.001):round(n)+" m";}
    void flight(){
        long now=System.nanoTime();
        boolean ready=world.loaded(id,sess.seed);
        if(!freeze&&f.impact.isEmpty()){
            if(radio)f.rateScale=host.bank.output(3,(float)(100*f.rateScale))*.01;
            if(ready)f.advance((now-last)*1.e-9,sticksOut());
            if(ready&&!f.wait&&f.impact.isEmpty())sound.tick(f);else sound.mute();
            last=now;
            frame();postInvalidateOnAnimation();
        }
        float x=w*.5f;boolean crash=!f.impact.isEmpty();
        if(!ready&&!crash){cv.drawColor(0xe80b1723);center("Loading  "+Atlas.NAMES[id],x,240,21,LIME);return;}
        if(freeze||crash){
            cv.drawColor(0x99101c26);rect(x-217,112,434,248,19,0xfa101821);
            center(Atlas.NAMES[id].toUpperCase(Locale.ROOT)+"    /    "+(custom?"CUSTOM":race?"ROCKET":hover?"HOVER":"FPV ACRO"),x,151,13,LIME);
            txt(crash?f.impact:"Paused",x,203,44,WHITE,display,Paint.Align.CENTER);
            center("Home  "+distance(hypot(f.x-f.homeX,f.z-f.homeZ))+"      •      Flight  "+(int)f.time+" s",x,244,15,MUTED);
            button(x-185,278,113,54,"Menu",false);
            if(crash)button(x-61,278,246,54,"Fly again",true);
            else{button(x-61,278,113,54,"Reset",false);button(x+63,278,122,54,"Resume",true);}
            return;
        }
        if(!radio)sticks();
        button(w-125,17,91,41,"Pause",false);
        button(w-225,17,91,41,external?"FPV":"Chase",false);
        if(hud){
            cv.save();cv.scale(2f/3,2f/3);
            hangar.instruments(painter,f,mode(),sticksOut()[0],round(w*1.5f));
            cv.restore();
        }
        if(f.wait||f.cut){
            rect(x-161,73,322,36,9,GLASS);
            center(f.wait?(hover?"Center throttle to begin":"Lower throttle to begin"):"Disarmed   /   Trigger Arm",x,91,15,LIME);
        }
    }
    float left,pulseX,pulseY;
    long pulse;
    final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);cv=c;
        int padX=0,padY=0,l=0,t=0,r=0,b=0;
        if(android.os.Build.VERSION.SDK_INT>=28&&getRootWindowInsets()!=null){
            android.view.DisplayCutout cut=getRootWindowInsets().getDisplayCutout();
            if(cut!=null){
                l=cut.getSafeInsetLeft();r=cut.getSafeInsetRight();padX=max(l,r);
                t=cut.getSafeInsetTop();b=cut.getSafeInsetBottom();padY=max(t,b);
            }
        }
        float width=getWidth()-2*padX;
        s=min((getHeight()-2*padY)/480f,width/870f);if(s<=0)return;
        w=min(width/s,1120f);h=480;top=(getHeight()/s-h)*.5f;left=(getWidth()/s-w)*.5f;
        if(page!=FLY&&(page!=MENU||hangar.section!=0))c.drawColor(INK);
        boolean menu=page==MENU||page==BUILD;
        if(menu){
            fit.fit(getWidth(),getHeight(),l,t,r,b,page==MENU&&hangar.section==0);
            hangar();
        }
        c.save();c.scale(s,s);c.translate(left,top);
        if(!menu){if(page==FLY)flight();else radioPanel();}
        if(!world.error.isEmpty()){rect(0,211,w,58,0,INK);center(world.error,w/2,240,17,WHITE);}
        else if(!msg.isEmpty()&&System.nanoTime()<until){
            float y=page==FLY?138:page==MENU?463:443;
            rect(w/2-215,y-15,430,30,8,0xf709151d);center(msg,w/2,y,13,LIME);
        }
        c.restore();
        float age=(System.nanoTime()-pulse)/260000000f;
        if(pulse!=0&&age>=0&&age<1){
            ring.setStyle(Paint.Style.STROKE);ring.setStrokeWidth(2.5f*s);
            ring.setColor(WHITE);ring.setAlpha((int)(210*(1-age)));
            c.drawCircle(pulseX,pulseY,s*(6+age*22),ring);postInvalidateOnAnimation();
        }
    }
    boolean inside(float x,float y,float x1,float y1,float dx,float dy){return x>=x1&&y>=y1&&x<=x1+dx&&y<=y1+dy;}
    void tap(float x,float y){
        float cx=w*.5f;
        if(page==MENU||page==BUILD){garageTouch((x+left)*s,(y+top)*s,false);
        }else if(page==RADIO||page==CAL){
            if(inside(x,y,w-151,15,125,66)){back();return;}
            if(page==RADIO&&inside(x,y,w-333,26,171,45)){host.nextRadio();return;}
            if(page==CAL){if(inside(x,y,cx-126,325,252,74))capture();}
            else if(inside(x,y,cx-310,350,190,68))chooseRadio(false);
            else if(inside(x,y,cx-95,350,190,68)){
                if(!available)info("Connect a joystick and move both sticks first");
                else{step=0;page=CAL;calibrated=radio=false;host.reserveSticks(null);msg="";}
            }else if(inside(x,y,cx+120,350,190,68)){
                if(calibrated)chooseRadio(true);else info("Calibrate the radio first");
            }
        }else if(page==FLY){
            if(freeze||!f.impact.isEmpty()){
                if(inside(x,y,cx-185,278,113,54))menu();
                else if(inside(x,y,cx-61,278,246,54)){
                    if(x>cx+58&&f.impact.isEmpty())pause(false);else start();
                }
            }else if(inside(x,y,w-136,9,112,60))pause(true);
            else if(inside(x,y,w-230,9,95,60))external=!external;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(s==0)return true;
        int what=e.getActionMasked(),idx=e.getActionIndex();
        if(what==MotionEvent.ACTION_DOWN&&(page!=FLY||freeze||!f.impact.isEmpty())){
            pulse=System.nanoTime();pulseX=e.getX();pulseY=e.getY();
            playSoundEffect(android.view.SoundEffectConstants.CLICK);
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            invalidate();
        }
        if(page==MENU||page==BUILD){
            if(what==MotionEvent.ACTION_DOWN||what==MotionEvent.ACTION_MOVE&&hangar.drag>=0)
                garageTouch(e.getX(),e.getY(),what==MotionEvent.ACTION_MOVE);
            if(what==MotionEvent.ACTION_UP||what==MotionEvent.ACTION_CANCEL)hangar.drag=-1;
            return true;
        }
        if(what==MotionEvent.ACTION_DOWN||what==MotionEvent.ACTION_POINTER_DOWN){
            float x=e.getX(idx)/s-left,y=e.getY(idx)/s-top;
            if(page==FLY&&!radio&&!freeze&&f.impact.isEmpty()&&y>=211&&abs(x-stickX(x<w*.5?0:1))<123){
                int which=x<w*.5?0:1;if(pointer[which]==-1)pointer[which]=e.getPointerId(idx);
            }else if(what==MotionEvent.ACTION_DOWN){tap(x,y);invalidate();return true;}
        }
        if(page!=FLY||radio||freeze)return true;
        for(int i=0;i<2;i++){
            if(pointer[i]<0)continue;
            int p=e.findPointerIndex(pointer[i]);
            if(what==MotionEvent.ACTION_CANCEL||p<0||p==idx&&(what==MotionEvent.ACTION_UP||what==MotionEvent.ACTION_POINTER_UP)){
                pointer[i]=-1;axes[horizontal(i)]=0;if(vertical(i)==2)axes[2]=0;else if(hover)axes[0]=.5f;
            }else{
                float x=(e.getX(p)/s-left-stickX(i))/travel(),y=(347-e.getY(p)/s+top)/travel();
                axes[horizontal(i)]=max(-1,min(1,x));
                axes[vertical(i)]=vertical(i)==0?max(0,min(1,(1+y)*.5f)):max(-1,min(1,y));
            }
        }
        invalidate();return true;
    }
}
