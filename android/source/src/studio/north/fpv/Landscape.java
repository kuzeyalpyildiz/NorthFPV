package studio.north.fpv;
import android.content.Context;
import android.graphics.*;
import android.opengl.Matrix;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.util.Log;
import static android.opengl.GLES30.*;
import java.util.*;
import java.io.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static java.lang.Math.*;

/** Camera-relative world with a bounded GPU cache. Simulation position never wraps. */
final class Landscape extends GLSurfaceView implements GLSurfaceView.Renderer {
    static final class Lens {
        int id,quality=1,seed,weather;
        double x,y,z,seconds,fov;
        final double[] r=new double[9];
        boolean show,display;
        final double[] aircraft=new double[9];
        int paint,kind=3;double span,prop;double phase,cx,cy,cz;
        void bank(double angle){
            for(int i=0;i<9;i+=3){
                double a=r[i],b=r[i+1];
                r[i]=a*cos(angle)+b*sin(angle);r[i+1]=b*cos(angle)-a*sin(angle);
            }
        }
        void model(double yaw,double pitch,double bank){
            aim(yaw,pitch);bank(bank);tilt(-PI*.5);
            System.arraycopy(r,0,aircraft,0,9);
        }
        void chase(Dynamics f,boolean external){
            kind=3;seconds=f.time;fov=f.fov;show=external;display=false;
            model(f.heading,f.climb,-f.bank);
            paint=f.build==null?0:f.build.v[10];phase=f.time*31;
            if(external){
                fov=87;aim(f.heading+.31*exp(-f.speed/16),f.climb*.65-(f.build==null?.16:toRadians(f.build.v[7])));
                cx=-1.07*r[2]-.14*r[1];cy=-1.07*r[5]-.14*r[4];cz=-1.07*r[8]-.14*r[7];
                x=f.x-cx;y=f.y-cy;z=f.z-cz;
            }else{
                x=f.x;y=f.y+.06;z=f.z;aim(f.heading,f.climb+toRadians(f.camPitch));bank(-f.bank*.58);
            }
        }
        void exhibit(int region){
            model(1.01,.34,-.22);
            preview(region);display=show=true;phase=.24;
            cx=.36*r[0]-.87*r[2];cy=.36*r[3]-.87*r[5];cz=.36*r[6]-.87*r[8];
        }
        void copy(Lens from){
            seed=from.seed;weather=from.weather;kind=from.kind;span=from.span;prop=from.prop;show=from.show;display=from.display;paint=from.paint;phase=from.phase;cx=from.cx;cy=from.cy;cz=from.cz;
            if(show)System.arraycopy(from.aircraft,0,aircraft,0,9);
            x=from.x;y=from.y;z=from.z;seconds=from.seconds;id=from.id;quality=from.quality;fov=from.fov;
            System.arraycopy(from.r,0,r,0,9);
        }
        void aim(double yaw,double pitch){
            double c=cos(yaw),s=sin(yaw);
            r[0]=c;r[1]=r[3]=r[7]=0;r[2]=s;r[4]=1;r[5]=0;r[6]=-s;r[8]=c;
            tilt(pitch);
        }
        void tilt(double pitch){
            double a=cos(pitch),b=sin(pitch);
            for(int i=0;i<9;i+=3){
                double u=r[i+1],v=r[i+2];r[i+1]=a*u+b*v;r[i+2]=a*v-b*u;
            }
        }
        void preview(int region){
            show=display=false;id=region;fov=89;seconds=3;
            if(id==0){x=-13;y=23;z=63;aim(-.05,-.19);}
            if(id==1){x=14;y=98;z=36;aim(.01,-.42);}
            if(id==2){x=-8;y=35;z=82;aim(-.20,-.12);}
            if(id==3){x=-12;y=88;z=17;aim(-.15,-.32);}
            if(id==4){x=21;y=18;z=26;aim(.08,-.20);}
            if(id==5){x=25;y=95;z=26;aim(.11,-.52);}
            if(id==6){x=32;y=35;z=7;aim(.30,-.46);}
            if(id==7){x=19;y=20;z=28;aim(.10,-.09);}
        }
        void follow(Dynamics f,boolean outside){
            if(f.race){chase(f,outside);return;}
            if(!outside){flight(f);return;}
            show=true;display=false;seconds=f.time;phase=f.time*(f.cut?0:76);
            kind=f.build==null?(f.hover?2:0):f.build.type;
            paint=f.build==null?(f.hover?4:5):f.build.v[10];
            span=f.build==null?(f.hover?.335:.225):f.build.v[14]*.001;
            prop=f.build==null?(f.hover?.204:.127):f.build.v[13]*.001;
            System.arraycopy(f.r,0,aircraft,0,9);
            fov=84;
            double dir=hypot(f.vx,f.vz)>3&&!f.hover?atan2(-f.vx,-f.vz):f.heading();
            aim(dir,-toRadians(f.build==null?14:f.build.v[7]));
            double dist=span*3.54;
            cx=(-r[2]-.116*r[1])*dist;cy=(-r[5]-.116*r[4])*dist;cz=(-r[8]-.116*r[7])*dist;
            x=f.x-cx;y=f.y-cy;z=f.z-cz;
        }
        void flight(Dynamics f){
            show=display=false;
            x=f.x;y=f.y+.06;z=f.z;fov=f.hover&&f.build==null?min(f.fov,88):f.fov;seconds=f.time;
            if(f.hover)aim(f.heading,toRadians(f.camPitch));
            else{System.arraycopy(f.r,0,r,0,9);tilt(toRadians(f.camPitch));}
        }
    }
    private final Lens current=new Lens(),cam=new Lens();
    private final Mesh mesh=new Mesh();
    private final int[] textures=new int[9], tmp=new int[1];
    private final float[] proj=new float[16],view=new float[16],vp=new float[16],basis=new float[9];
    private final float[] light=new float[16],ortho=new float[16],look=new float[16],sun=new float[3];
    private int width=1,height=1,ground,air,depth,fbo;
    private boolean canShadow,changed=true;
    private double sx,sy,sz;
    private int radius=6,lampSize=1536;
    private Atlas atlas;
    private final Map<Long,Tile> loaded=new HashMap<>();
    private static final String[] NAMES={"day","aerial_grass_rock","aerial_rocks_02","asphalt_02","cracked_concrete_wall","rock_ground_02","clear","gold"};
    private static final String[] SLOTS={"sky","grass","rocks","asphalt","concrete","gravel","shade","mirrorView"};
    private float offset,end;
    private final float[][] haze={{.77f,.84f,.9f},{.91f,.846f,.77f},{.96f,.79f,.63f},{.77f,.83f,.88f}};
    volatile String error="";
    volatile int ready=-1,readySeed=-1;int lastWeather=-1;
    boolean loaded(int region,int seed){return ready==region&&readySeed==seed;}
    private static final class Tile {
        int x,z,lod,vbo,count;
        Tile(int i,int j,int n){x=i;z=j;lod=n;}
    }
    Landscape(Context c){
        super(c);current.preview(0);
        setEGLContextClientVersion(3);setEGLConfigChooser(8,8,8,0,24,0);
        setPreserveEGLContextOnPause(true);setRenderer(this);setRenderMode(RENDERMODE_WHEN_DIRTY);
    }
    // Scale just the 3D surface. HUD text always stays at the panel resolution.
    private int resolution=-1,lastW,lastH;
    private void sizeFor(int q){
        int cap=q==0?960:q==1?1600:2400;
        int full=getWidth(),tall=getHeight();
        if(full<=0||tall<=0)return;
        if(resolution==q&&lastW==full&&lastH==tall)return;
        resolution=q;lastW=full;lastH=tall;
        if(full<=cap)getHolder().setSizeFromLayout();
        else getHolder().setFixedSize(cap,max(1,round(tall*(float)cap/full)));
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);sizeFor(current.quality);
    }
    void submit(Lens pose){
        sizeFor(pose.quality);
        synchronized(current){current.copy(pose);}
        requestRender();
    }
    private String asset(String file){
        try(InputStream in=getContext().getAssets().open("gl/"+file)){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] bytes=new byte[4096];
            for(int n;(n=in.read(bytes))!=-1;)out.write(bytes,0,n);
            return out.toString("UTF-8")+"\n";
        }catch(IOException e){throw new RuntimeException(e);}
    }
    private int shader(int type,String src){
        int s=glCreateShader(type);glShaderSource(s,src);glCompileShader(s);glGetShaderiv(s,GL_COMPILE_STATUS,tmp,0);
        if(tmp[0]!=1)throw new RuntimeException(glGetShaderInfoLog(s));return s;
    }
    private int program(String vs,String fs){
        int a=shader(GL_VERTEX_SHADER,asset(vs)),b=shader(GL_FRAGMENT_SHADER,asset("air.glsl")+asset(fs));
        int p=glCreateProgram();glAttachShader(p,a);glAttachShader(p,b);glLinkProgram(p);glGetProgramiv(p,GL_LINK_STATUS,tmp,0);
        if(tmp[0]!=1)throw new RuntimeException(glGetProgramInfoLog(p));glDeleteShader(a);glDeleteShader(b);
        glUseProgram(p);
        for(int i=0;i<SLOTS.length;i++)glUniform1i(loc(p,SLOTS[i]),i);
        return p;
    }
    private int loc(int p,String name){return glGetUniformLocation(p,name);}
    private void loadTexture(int slot){
        try(InputStream in=getContext().getAssets().open("gl/"+NAMES[slot]+".jpg")){
            Bitmap img=BitmapFactory.decodeStream(in);
            glBindTexture(GL_TEXTURE_2D,textures[slot]);GLUtils.texImage2D(GL_TEXTURE_2D,0,img,0);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glGenerateMipmap(GL_TEXTURE_2D);img.recycle();
        }catch(IOException e){throw new RuntimeException(e);}
    }
    private void shadowBuffer(){
        glBindTexture(GL_TEXTURE_2D,textures[8]);
        glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT24,lampSize,lampSize,0,GL_DEPTH_COMPONENT,GL_UNSIGNED_INT,null);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glGenFramebuffers(1,tmp,0);fbo=tmp[0];
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,textures[8],0);
        glDrawBuffers(1,new int[]{GL_NONE},0);glReadBuffer(GL_NONE);
        canShadow=glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
        glBindFramebuffer(GL_FRAMEBUFFER,0);changed=true;
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        try{
            rocketBuffer=0;error="";loaded.clear();atlas=null;ready=-1;
            air=program("sky.vert","sky.frag");ground=program("terrain.vert","terrain.frag");depth=program("terrain.vert","depth.frag");
            glGenTextures(textures.length,textures,0);
            for(int i=0;i<8;i++)loadTexture(i);
            shadowBuffer();mirrorBuffer();glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);
            glClearColor(.12f,.18f,.24f,1);
            Log.i("NorthFPV","GL initialized. Shadow map "+canShadow);
        }catch(RuntimeException ex){error="Graphics setup failed";Log.e("NorthFPV",error,ex);}
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){width=w;height=max(1,h);glViewport(0,0,width,height);}
    private void remove(Tile t){tmp[0]=t.vbo;glDeleteBuffers(1,tmp,0);}
    private void clearWorld(){
        for(Tile t:loaded.values())remove(t);
        loaded.clear();atlas=new Atlas(cam.id,cam.seed);changed=true;ready=-1;readySeed=-1;lastWeather=-1;
    }
    private void skyLight(){
        changed=true;lastWeather=cam.weather;
        double az=toRadians(cam.weather==1?25:cam.id==2?42:cam.id==1?-52:46);
        double el=toRadians(cam.weather==1?8:cam.id==2?12:cam.id==1?28:48);
        sun[0]=(float)(sin(az)*cos(el));sun[1]=(float)sin(el);sun[2]=(float)(-cos(az)*cos(el));
        offset=(float)((cam.weather==1?.6128:cam.id==2?.6128:cam.id==1?.5996:.5947)-az/(2*PI));
    }
    private void populate(int i,int j,int lod,Tile t){
        mesh.clear();new Scenery(atlas,i,j,mesh,null,lod).build();
        if(t==null){t=new Tile(i,j,lod);glGenBuffers(1,tmp,0);t.vbo=tmp[0];loaded.put(Atlas.key(i,j),t);}
        t.lod=lod;t.count=mesh.count();mesh.buf.flip();
        glBindBuffer(GL_ARRAY_BUFFER,t.vbo);
        glBufferData(GL_ARRAY_BUFFER,t.count*Mesh.STRIDE,mesh.buf,GL_STATIC_DRAW);
        if(lod==0)changed=true;
    }
    private boolean stream(){
        int cx=Atlas.sector(cam.x),cz=Atlas.sector(cam.z);
        Iterator<Tile> it=loaded.values().iterator();
        while(it.hasNext()){
            Tile t=it.next();
            if(abs(t.x-cx)>radius||abs(t.z-cz)>radius){remove(t);it.remove();}
        }
        long start=System.nanoTime();int added=0;
        for(int r=0;r<=radius;r++)for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
            if(max(abs(i),abs(j))!=r)continue;
            int lod=r<=1?0:(r<=(cam.quality==0?2:3)?1:2);
            Tile t=loaded.get(Atlas.key(cx+i,cz+j));
            if(t!=null&&t.lod==lod)continue;
            if(added>0&&r>0&&(added>=12||System.nanoTime()-start>5000000))return true;
            populate(cx+i,cz+j,lod,t);added++;
        }
        return false;
    }
    private void draw(int program,float[] matrix,boolean shadowPass){
        glUseProgram(program);glUniformMatrix4fv(loc(program,"vp"),1,false,matrix,0);
        int delta=loc(program,"origin");
        for(int i=0;i<4;i++)glEnableVertexAttribArray(i);
        for(Tile t:loaded.values()){
            float x=(float)(t.x*192.-cam.x),z=(float)(t.z*192.-cam.z);
            if(program==mirror){if(x*x+z*z>670*670)continue;}else if(shadowPass){
                if(abs(x)>310||abs(z)>310)continue;
            }else{
                if(x*x+z*z>(end+140)*(end+140))continue;
                double below=cam.y-97;
                double fx=x*cam.r[0]-below*cam.r[3]+z*cam.r[6];
                double fy=x*cam.r[1]-below*cam.r[4]+z*cam.r[7];
                double fz=-x*cam.r[2]+below*cam.r[5]-z*cam.r[8];
                double bound=atlas.id<2?365:188;
                if(fz< -bound||abs(fx)>max(0,fz)*tan(toRadians(cam.fov*.5))+bound*2.6||
                        abs(fy)>max(0,fz)*tan(toRadians(cam.fov*.5))*height/width+bound*1.7)continue;
            }
            glUniform3f(delta,x,(float)-cam.y,z);
            glBindBuffer(GL_ARRAY_BUFFER,t.vbo);
            glVertexAttribPointer(0,3,GL_FLOAT,false,28,0);glVertexAttribPointer(1,3,GL_BYTE,true,28,12);
            glVertexAttribPointer(2,4,GL_UNSIGNED_BYTE,true,28,16);glVertexAttribPointer(3,2,GL_FLOAT,false,28,20);
            glDrawArrays(GL_TRIANGLES,0,t.count);
        }
        for(int i=0;i<4;i++)glDisableVertexAttribArray(i);
    }
    private final Mesh rocketMesh=new Mesh();
    private final float[] orientation=new float[9];
    private int rocketBuffer;
    private void aircraft(){
        if(!cam.show)return;
        if(rocketBuffer==0){glGenBuffers(1,tmp,0);rocketBuffer=tmp[0];}
        if(cam.kind==3)Rocket.build(rocketMesh,cam.phase,cam.paint);
        else Quad.build(rocketMesh,cam.kind,cam.paint,cam.phase,cam.span,cam.prop);
        int n=rocketMesh.count();rocketMesh.buf.flip();
        glBindBuffer(GL_ARRAY_BUFFER,rocketBuffer);
        glBufferData(GL_ARRAY_BUFFER,n*28,rocketMesh.buf,GL_STREAM_DRAW);
        for(int i=0;i<9;i++)orientation[i]=(float)cam.aircraft[(i%3)*3+i/3];
        glUniform1i(loc(ground,"vehicle"),1);
        glUniform1i(loc(ground,"shadows"),0);
        glUniformMatrix3fv(loc(ground,"pose"),1,false,orientation,0);
        glUniform3f(loc(ground,"origin"),(float)cam.cx,(float)cam.cy,(float)cam.cz);
        for(int i=0;i<4;i++)glEnableVertexAttribArray(i);
        glVertexAttribPointer(0,3,GL_FLOAT,false,28,0);glVertexAttribPointer(1,3,GL_BYTE,true,28,12);
        glVertexAttribPointer(2,4,GL_UNSIGNED_BYTE,true,28,16);glVertexAttribPointer(3,2,GL_FLOAT,false,28,20);
        glDrawArrays(GL_TRIANGLES,0,n);
        for(int i=0;i<4;i++)glDisableVertexAttribArray(i);
        glUniform1i(loc(ground,"vehicle"),0);
    }
    // A small offscreen reflection pass. Mirror the world around the sea or
    // wet road plane, then sample it in the main pass at displaced coordinates.
    int mirror,mirrorFbo,mirrorDepth,mirrorTexture;
    boolean canReflect;
    final float[] reflected=new float[16];
    void mirrorBuffer(){
        mirror=program("terrain.vert","reflect.frag");
        glGenTextures(1,tmp,0);mirrorTexture=tmp[0];
        glBindTexture(GL_TEXTURE_2D,mirrorTexture);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,640,360,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glGenRenderbuffers(1,tmp,0);mirrorDepth=tmp[0];
        glBindRenderbuffer(GL_RENDERBUFFER,mirrorDepth);
        glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,640,360);
        glGenFramebuffers(1,tmp,0);mirrorFbo=tmp[0];
        glBindFramebuffer(GL_FRAMEBUFFER,mirrorFbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,mirrorTexture,0);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,mirrorDepth);
        canReflect=glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
        glBindFramebuffer(GL_FRAMEBUFFER,0);
    }
    void reflect(){
        boolean road=cam.weather==4&&(cam.id>=3||cam.id==0);
        boolean enabled=canReflect&&cam.quality==2&&cam.y<350&&(cam.id<3||road);
        float plane=road?0:-3;
        glActiveTexture(GL_TEXTURE0+7);
        if(enabled){
            glBindTexture(GL_TEXTURE_2D,0);
            glBindFramebuffer(GL_FRAMEBUFFER,mirrorFbo);glViewport(0,0,640,360);
            glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
            System.arraycopy(vp,0,reflected,0,16);
            for(int j=0;j<4;j++){
                reflected[12+j]+=2*(float)(plane-cam.y)*vp[4+j];reflected[4+j]=-vp[4+j];
            }
            common(mirror);glUniform1f(loc(mirror,"plane"),plane);
            draw(mirror,reflected,false);
            glBindFramebuffer(GL_FRAMEBUFFER,0);glViewport(0,0,width,height);
            glClearColor(.12f,.18f,.24f,1);
        }
        glBindTexture(GL_TEXTURE_2D,mirrorTexture);
        glUseProgram(ground);
        glUniform1i(loc(ground,"reflectionMode"),enabled?(road?2:1):0);
    }
    private void lighting(){
        if(abs(cam.x-sx)>24||abs(cam.y-sy)>24||abs(cam.z-sz)>24){changed=true;sx=cam.x;sy=cam.y;sz=cam.z;}
        float dx=(float)(sx-cam.x),dy=(float)(sy-cam.y),dz=(float)(sz-cam.z);
        Matrix.setLookAtM(look,0,dx+sun[0]*395,dy+sun[1]*395,dz+sun[2]*395,dx,dy,dz,0,1,0);
        Matrix.orthoM(ortho,0,-125,125,-125,125,1,796);Matrix.multiplyMM(light,0,ortho,0,look,0);
        if(!changed)return;
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);glViewport(0,0,lampSize,lampSize);glClear(GL_DEPTH_BUFFER_BIT);
        draw(depth,light,true);
        glBindFramebuffer(GL_FRAMEBUFFER,0);glViewport(0,0,width,height);changed=false;
    }
    private void common(int p){
        glUseProgram(p);glUniform3fv(loc(p,"sun"),1,sun,0);
        glUniform3fv(loc(p,"haze"),1,haze[min(cam.id,3)],0);
        glUniform1f(loc(p,"offset"),offset);glUniform1i(loc(p,"region"),cam.id);
        glUniform1f(loc(p,"fogEnd"),end);
        glUniform1i(loc(p,"weather"),cam.weather);glUniform1i(loc(p,"quality"),cam.quality);
        glUniform1f(loc(p,"seconds"),(float)(cam.seconds%2400));
        glUniform2f(loc(p,"screenSize"),width,height);
        glUniform3f(loc(p,"eye"),(float)Atlas.mod(cam.x,36864),(float)cam.y,(float)Atlas.mod(cam.z,36864));
    }
    @Override public void onDrawFrame(GL10 gl){
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        if(!error.isEmpty())return;
        synchronized(current){cam.copy(current);}
        if(atlas==null||cam.id!=atlas.id||cam.seed!=atlas.seed)clearWorld();
        if(lastWeather!=cam.weather)skyLight();
        radius=cam.quality==0?4:cam.quality==2?8:6;end=radius*192-64;
        boolean more=stream();
        int slot=cam.weather==1?7:cam.id==2?7:cam.id==1?6:0;
        for(int i=0;i<7;i++){glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,textures[i==0?slot:i==6?8:i]);}
        boolean shadows=cam.quality>0&&canShadow&&cam.y<470;
        if(shadows)lighting();
        float tx=(float)tan(toRadians(cam.fov*.5)),ty=tx*height/width;
        float near=(float)max(.052,cam.show?0:(cam.y-408)*.1);
        Matrix.frustumM(proj,0,-tx*near,tx*near,-ty*near,ty*near,near,(float)(3150+abs(cam.y)));
        Matrix.setIdentityM(view,0);
        for(int i=0;i<3;i++)for(int j=0;j<3;j++){
            view[4*i+j]=(float)cam.r[i*3+j];basis[3*i+j]=(float)cam.r[j*3+i];
        }
        Matrix.multiplyMM(vp,0,proj,0,view,0);
        reflect();
        common(ground);glUniform1f(loc(ground,"seconds"),(float)(cam.seconds%2400));
        glUniform1i(loc(ground,"shadows"),shadows?1:0);glUniformMatrix4fv(loc(ground,"light"),1,false,light,0);
        draw(ground,vp,false);aircraft();
        common(air);glUniform2f(loc(air,"extent"),tx,ty);glUniformMatrix3fv(loc(air,"basis"),1,false,basis,0);
        glDrawArrays(GL_TRIANGLES,0,3);
        if(ready!=cam.id&&loaded.size()>=9){readySeed=cam.seed;ready=cam.id;Log.i("NorthFPV","Map ready "+atlas.id+" GL "+glGetError());}
        if(more)requestRender();
    }
}
