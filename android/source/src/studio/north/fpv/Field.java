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
    static final int LIME=0xffc5ff49,INK=0xff0a0f16,WHITE=0xfff5f9fc,MUTED=0xffb7c9d7,GLASS=0xdd10202d;
    static final int MENU=0,FLY=1,RADIO=2,TUNE=3,CAL=4,BUILD=5;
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
        build.load(prefs::getInt);
        custom=prefs.getBoolean("custom15",false);race=custom||prefs.getBoolean("rocket",false);hover=!race&&prefs.getBoolean("hover12",false);syncBuild();select(prefs.getInt("scene12",0));
    }
    void select(int region){
        id=(region+4)%4;f=new Dynamics(new Atlas(id));apply();
        prefs.edit().putInt("scene12",id).apply();menu();
    }
    void apply(){
        f.wind=cfg[0]/10.;camera.quality=cfg[1];f.volume=cfg[2];f.fov=cfg[3];f.tilt=cfg[4];f.gimbal=cfg[5];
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
        if(page==MENU)host.finish();
        else if(page==FLY&&!freeze&&f.impact.isEmpty())pause(true);
        else if(page==CAL){restore();page=RADIO;if(available)packet();invalidate();}
        else menu();
    }
    void action(int a){
        if(page!=FLY||!radio)return;
        if(a==17){menu();return;}
        if(a==9){start();return;}
        if(!f.impact.isEmpty())return;
        if(a>=6&&a<=8){pause(a==8?!freeze:a==6);return;}
        if(freeze)return;
        String name=SwitchBank.ACTION[a];
        if(a<=3){
            boolean on=a==1||a==3&&f.cut;
            if(!f.arm(on,axes[0])){info(hover?"Center throttle, then arm":"Lower throttle, then arm");return;}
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
        available=calibrated=radio=false;Arrays.fill(raw,0);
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
                float d=raw[map[i]]-mid[map[i]],a=pos[i]-mid[map[i]],b=neg[i]-mid[map[i]];
                float u=max(-1,min(1,d*a>=0?d/a:-d/b));
                axes[i]=i==0?(u+1)*.5f:abs(u)<.035?0:u;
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
                float best=.23f;int axis=-1;
                for(int k=0;k<64;k++){
                    boolean taken=false;
                    for(int j=0;j<n;j++)if(map[j]==k)taken=true;
                    if(!taken&&abs(raw[k]-mid[k])>best){axis=k;best=abs(raw[k]-mid[k]);}
                }
                if(axis<0){info("Hold the requested stick at its endpoint");return;}
                map[n]=axis;pos[n]=raw[axis];
            }else{
                int axis=map[n];
                if((raw[axis]-mid[axis])*signum(pos[n]-mid[axis])>-.23f){info("Move the same stick the other way");return;}
                neg[n]=raw[axis];
            }
        }
        msg="";
        if(++step==9){
            StringBuilder v=new StringBuilder();
            for(int i=0;i<4;i++)v.append(map[i]).append(',').append(mid[map[i]]).append(',').append(pos[i]).append(',').append(neg[i]).append(',');
            prefs.edit().putString(host.calibrationKey(),v.toString()).apply();
            calibrated=true;host.reserveSticks(map);chooseRadio(true);info("TX12 ready");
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
            color(WHITE);pen.setFilterBitmap(true);cv.drawBitmap(img,null,new RectF(x,y,x+w,y+h),pen);
        }
    };
    void syncBuild(){if(custom){race=build.type==3;hover=build.type==2;}}
    int mode(){return custom?3:race?2:hover?1:0;}
    float garageScale(){return min(w/1280f,480f/720f);}
    void hangar(){
        cv.drawColor(Hangar.BG);
        float k=garageScale();
        cv.save();cv.translate((w-1280*k)*.5f,(480-720*k)*.5f);cv.scale(k,k);
        String input=radio?"TX12":"Touch";
        if(page==BUILD)hangar.editor(painter,input);
        else hangar.home(painter,mode(),id,input,cfg[8],cfg[4],cfg[5]);
        cv.restore();
    }
    void garageTouch(float x,float y,boolean moving){
        float k=garageScale();
        int action=hangar.input((int)((x-(w-1280*k)*.5f)/k),(int)((y-(480-720*k)*.5f)/k),page==BUILD,moving);
        hangar.px=hangar.py=-1;
        if(action>=0&&action<4)choose(action);
        switch(action){
            case Hangar.START:start();break;
            case Hangar.PREV:select(id-1);break;
            case Hangar.NEXT:select(id+1);break;
            case Hangar.CONTROLS:page=RADIO;if(available)packet();break;
            case Hangar.OPTIONS:page=TUNE;break;
            case Hangar.SWITCH:host.openBindings();break;
            case Hangar.HOME:menu();break;
            case Hangar.EDIT:choose(3);break;
            case Hangar.RESET:build.reset();saveBuild();break;
            case 14:saveBuild();break;
        }
        invalidate();
    }
    void saveBuild(){
        syncBuild();SharedPreferences.Editor e=prefs.edit();build.save((key,val)->e.putInt(key,val));e.apply();
    }
    void tuning(){
        cv.drawColor(0xff0a0f16);
        big("FLIGHT TUNING",36,49,37);
        button(w-273,25,122,45,"Defaults",false);button(w-138,25,102,45,"Done",true);
        float stepX=(w-52)/2;
        for(int i=0;i<10;i++){
            float x=36+stepX*(i/5),y=95+65*(i%5),box=stepX-20;
            rect(x,y,box,55,9,0xff1b2734);
            label(settings[i],x+17,y+27,15,WHITE);
            float right=x+box;
            rect(right-201,y+5,44,45,8,INK);rect(right-49,y+5,44,45,8,INK);
            center("−",right-179,y+27,21,WHITE);center("+",right-27,y+27,21,WHITE);
            int n=cfg[i];String val="";
            switch(i){
                case 0:val=(n/10f)+" m/s";break;
                case 1:val=n==0?"Eco":n==1?"Medium":"High";break;
                case 2:case 7:val=n+"%";break;
                case 3:case 4:case 5:val=n+"°";break;
                case 6:val=n+"°/s";break;
                case 8:val=n+" g";break;
                case 9:val=(n/10f)+" N";break;
            }
            center(val,right-103,y+27,15,LIME);
        }
        note("Acro hover estimate in calm air    "+round(f.hoverStick()*100)+"% throttle",36,448,14);
        txt("Use Workshop for custom aircraft",w-36,448,13,MUTED,regular,Paint.Align.RIGHT);
    }
    void radioPanel(){
        cv.drawColor(0xf50b1723);
        big("TX12   /   BLE / USB",36,49,38);button(w-146,26,110,45,page==CAL?"Cancel":"Done",false);
        float x=w*.5f;
        if(page==CAL){
            center("STICK CALIBRATION     /     "+(step+1)+" OF 9",x,129,15,LIME);
            txt(prompts[step],x,193,34,WHITE,display,Paint.Align.CENTER);
            center("Hold this position and tap Capture. Keep all other axes centered.",x,245,16,MUTED);
            rect(x-180,281,360,4,2,0x55698397);rect(x-180,281,360*(step+1)/9,4,2,LIME);
            button(x-120,332,240,60,"Capture",true);
            return;
        }
        center(available?calibrated?"Calibrated    /    Move the sticks to check the readings":"Radio detected    /    Calibrate your four stick axes":"Pair BLE Joystick or connect USB, then move both sticks",x,117,18,WHITE);
        if(available&&calibrated){
            for(int i=0;i<4;i++){
                float y=174+i*39;
                label(labels[i],x-265,y,15,WHITE);
                rect(x-147,y-3,320,6,3,0xff415669);
                float p=i==0?axes[0]:(axes[i]+1)*.5f;
                dot(x-147+320*p,y,7,LIME);label(round(axes[i]*100)+"%",x+198,y,15,LIME);
            }
        }else{
            center("Move both sticks after pairing to select the controller.",x,197,16,MUTED);
            center("Assign independent channels to throttle, yaw, pitch and roll.",x,230,16,MUTED);
            center("After calibration, open Switches to learn all six additional controls.",x,263,16,MUTED);
        }
        button(x-310,355,190,56,"Use touch",!radio&&calibrated);
        button(x-95,355,190,56,calibrated?"Recalibrate":"Calibrate",!calibrated&&available);
        button(x+120,355,190,56,"Use radio",calibrated);
    }
    float stickX(int i){return i==0?132:w-132;}
    void sticks(){
        for(int i=0;i<2;i++){
            float x=stickX(i),y=347;
            rect(x-84,y-84,168,168,28,0x640a1016);
            line(x-70,y,x+70,y,0x99ffffff,1);line(x,y-70,x,y+70,0x99ffffff,1);
            for(int k=-2;k<=2;k++){
                line(x+k*35,y-4,x+k*35,y+4,0xaaffffff,1);
                line(x-4,y+k*35,x+4,y+k*35,0xaaffffff,1);
            }
            float a=x+70*axes[i*2+1],b=y-70*(i==0?axes[0]*2-1:axes[2]);
            dot(a,b,18,0xb0182a36);ring(a,b,16,0xcbffffff,1.8f);dot(a,b,9,LIME);
        }
    }
    String distance(double n){return n>=1000?String.format(Locale.ROOT,"%.2f km",n*.001):round(n)+" m";}
    void flight(){
        long now=System.nanoTime();
        boolean ready=world.ready==id;
        if(!freeze&&f.impact.isEmpty()){
            if(radio)f.rateScale=host.bank.output(3,(float)(100*f.rateScale))*.01;
            if(ready)f.advance((now-last)*1.e-9,axes);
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
            center("Home  "+distance(hypot(f.x,f.z))+"      •      Flight  "+(int)f.time+" s",x,244,15,MUTED);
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
            hangar.instruments(painter,f,mode(),axes[0],round(w*1.5f));
            cv.restore();
        }
        if(f.wait||f.cut){
            rect(x-161,73,322,36,9,GLASS);
            center(f.wait?(hover?"Center throttle to begin":"Lower throttle to begin"):"Disarmed   /   Trigger Arm",x,91,15,LIME);
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);cv=c;s=min(getHeight()/480f,getWidth()/870f);if(s<=0)return;
        w=getWidth()/s;h=480;top=(getHeight()/s-h)*.5f;
        c.save();c.scale(s,s);c.translate(0,top);
        if(page==MENU||page==BUILD)hangar();else if(page==FLY)flight();else if(page==TUNE)tuning();else radioPanel();
        if(!world.error.isEmpty()){rect(0,211,w,58,0,INK);center(world.error,w/2,240,17,WHITE);}
        else if(!msg.isEmpty()&&System.nanoTime()<until){
            float y=page==FLY?138:page==MENU?463:443;
            rect(w/2-215,y-15,430,30,8,0xf709151d);center(msg,w/2,y,13,LIME);
        }
        c.restore();
    }
    boolean inside(float x,float y,float x1,float y1,float dx,float dy){return x>=x1&&y>=y1&&x<=x1+dx&&y<=y1+dy;}
    void tap(float x,float y){
        float cx=w*.5f;
        if(page==MENU||page==BUILD){garageTouch(x,y,false);
        }else if(page==RADIO||page==CAL){
            if(inside(x,y,w-151,15,125,66)){back();return;}
            if(page==CAL){if(inside(x,y,cx-126,325,252,74))capture();}
            else if(inside(x,y,cx-310,350,190,68))chooseRadio(false);
            else if(inside(x,y,cx-95,350,190,68)){
                if(!available)info("Connect a joystick and move both sticks first");
                else{step=0;page=CAL;calibrated=radio=false;host.reserveSticks(null);msg="";}
            }else if(inside(x,y,cx+120,350,190,68)){
                if(calibrated)chooseRadio(true);else info("Calibrate the radio first");
            }
        }else if(page==TUNE){
            if(inside(x,y,w-145,15,120,64)){menu();return;}
            if(inside(x,y,w-280,15,130,64)){System.arraycopy(defaults,0,cfg,0,cfg.length);}
            
            float dx=(w-52)/2;
            for(int i=0;i<10;i++){
                float right=16+dx*(1+i/5),a=95+i%5*65;
                int dir=inside(x,y,right-207,a,57,55)?-1:inside(x,y,right-55,a,56,55)?1:0;
                cfg[i]=max(minVal[i],min(maxVal[i],cfg[i]+dir*steps[i]));
            }
            apply();SharedPreferences.Editor e=prefs.edit();
            for(int i=0;i<10;i++)e.putInt("profile12-"+i,cfg[i]);e.apply();world.submit(camera);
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
        if(page==MENU||page==BUILD){
            if(what==MotionEvent.ACTION_DOWN||what==MotionEvent.ACTION_MOVE&&hangar.drag>=0)
                garageTouch(e.getX()/s,e.getY()/s-top,what==MotionEvent.ACTION_MOVE);
            if(what==MotionEvent.ACTION_UP||what==MotionEvent.ACTION_CANCEL)hangar.drag=-1;
            return true;
        }
        if(what==MotionEvent.ACTION_DOWN||what==MotionEvent.ACTION_POINTER_DOWN){
            float x=e.getX(idx)/s,y=e.getY(idx)/s-top;
            if(page==FLY&&!radio&&!freeze&&f.impact.isEmpty()&&y>=211&&abs(x-stickX(x<w*.5?0:1))<123){
                int which=x<w*.5?0:1;if(pointer[which]==-1)pointer[which]=e.getPointerId(idx);
            }else if(what==MotionEvent.ACTION_DOWN){tap(x,y);invalidate();return true;}
        }
        if(page!=FLY||radio||freeze)return true;
        for(int i=0;i<2;i++){
            if(pointer[i]<0)continue;
            int p=e.findPointerIndex(pointer[i]);
            if(what==MotionEvent.ACTION_CANCEL||p<0||p==idx&&(what==MotionEvent.ACTION_UP||what==MotionEvent.ACTION_POINTER_UP)){
                pointer[i]=-1;axes[2*i+1]=0;if(i==1)axes[2]=0;else if(hover)axes[0]=.5f;
            }else{
                float x=(e.getX(p)/s-stickX(i))/70,y=(347-e.getY(p)/s+top)/70;
                axes[2*i+1]=abs(x)<.036?0:max(-1,min(1,x));
                axes[2*i]=i==0?max(0,min(1,(1+y)*.5f)):abs(y)<.036?0:max(-1,min(1,y));
            }
        }
        invalidate();return true;
    }
}
