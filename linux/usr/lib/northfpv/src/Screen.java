package studio.north.fpv;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.ArrayList;
import static org.lwjgl.opengl.GL33C.*;
import static org.lwjgl.glfw.GLFW.*;

final class Screen implements Hangar.Draw {
    final java.util.Map<String,BufferedImage> art=new java.util.HashMap<>();
    Font regular;
    public void box(int x,int y,int w,int h,int r,int c){
        g.setColor(new Color(c,true));g.fillRoundRect(x,y,w,h,r*2,r*2);
    }
    public void line(int x,int y,int u,int v,int w,int c){
        g.setColor(new Color(c,true));g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.drawLine(x,y,u,v);
    }
    public void text(String s,int x,int y,int size,int c,int style){
        g.setFont((style==0?regular:bold).deriveFont((float)size));FontMetrics fm=g.getFontMetrics();
        g.setColor(new Color(c,true));g.drawString(s,style==2?x-fm.stringWidth(s)/2:x,y+(fm.getAscent()-fm.getDescent())/2);
    }
    public void image(String name,int x,int y,int w,int h){
        BufferedImage src=art.get(name);
        if(src==null)try{
            src=javax.imageio.ImageIO.read(new File("assets/studio/"+name+(name.startsWith("d")?".png":".jpg")));
            art.put(name,src);
        }catch(IOException e){throw new IllegalStateException(e);}
        g.drawImage(src,x,y,w,h,null);
    }

    static final int LIME=0xffff734b,WHITE=0xfff4f8fa,INK=0xff0e1013,CARD=0xf2262b31,DIM=0xffbac1cb;
    static final int W=1280,H=720;
    final BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g=img.createGraphics();
    final ArrayList<Hit> hit=new ArrayList<>();
    record Hit(Rectangle r,Runnable fn){}
    Font bold,title;
    int texture,program;
    long win;
    int mx,my;
    boolean clicked;
    void init(long w)throws Exception{
        win=w;regular=Font.createFont(Font.TRUETYPE_FONT,new File("assets/Inter_400Regular.ttf"));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        bold=Font.createFont(Font.TRUETYPE_FONT,new File("assets/Inter_700Bold.ttf"));
        title=Font.createFont(Font.TRUETYPE_FONT,new File("assets/BarlowCondensed_700Bold.ttf"));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        program=glCreateProgram();
        attach(GL_VERTEX_SHADER,"out vec2 uv;void main(){vec2 p=vec2(gl_VertexID==1?2.:0.,gl_VertexID==2?2.:0.);uv=vec2(p.x,1.-p.y);gl_Position=vec4(p*2.-1.,0.,1.);}");
        attach(GL_FRAGMENT_SHADER,"in vec2 uv;out vec4 frag;uniform sampler2D panel;void main(){frag=texture(panel,uv);}");
        glLinkProgram(program);if(glGetProgrami(program,GL_LINK_STATUS)==0)throw new Exception(glGetProgramInfoLog(program));
        texture=glGenTextures();glBindTexture(GL_TEXTURE_2D,texture);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,W,H,0,GL_BGRA,GL_UNSIGNED_BYTE,0L);
        glfwSetMouseButtonCallback(win,(a,b,c,d)->{if(b==0&&c==GLFW_PRESS)clicked=true;});
    }
    void attach(int t,String s){
        int sh=glCreateShader(t);glShaderSource(sh,"#version 330 core\n"+s);glCompileShader(sh);
        if(glGetShaderi(sh,GL_COMPILE_STATUS)==0)throw new RuntimeException(glGetShaderInfoLog(sh));
        glAttachShader(program,sh);glDeleteShader(sh);
    }
    int vw,vh,left,bottom,fw,fh,cx,cy;
    long pulse;
    int pointer(double pos,int size,int pixels,int edge,int span,int units){
        return (int)Math.floor((pos*pixels/size-edge)*units/span);
    }
    void begin(int w,int h,int width,int height){
        fw=width;fh=height;
        double scale=Math.min((double)fw/W,(double)fh/H);
        vw=Math.max(1,(int)Math.round(scale*W));vh=Math.max(1,(int)Math.round(scale*H));
        left=(fw-vw)/2;bottom=(fh-vh)/2;
        hit.clear();double[] x={0},y={0};glfwGetCursorPos(win,x,y);
        mx=pointer(x[0],w,fw,left,vw,W);my=pointer(y[0],h,fh,fh-vh-bottom,vh,H);
        if(clicked){cx=mx;cy=my;pulse=System.nanoTime();}
        g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,H);g.setComposite(AlphaComposite.SrcOver);
    }
    void end(){
        float age=(System.nanoTime()-pulse)/260000000f;
        if(pulse!=0&&age>=0&&age<1){
            int radius=9+(int)(age*28);
            g.setColor(new Color(255,255,255,(int)(195*(1-age))));
            g.setStroke(new BasicStroke(3));g.drawOval(cx-radius,cy-radius,2*radius,2*radius);
        }
        glViewport(left,bottom,vw,vh);
        glDisable(GL_DEPTH_TEST);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(program);glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,texture);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,W,H,GL_BGRA,GL_UNSIGNED_BYTE,((DataBufferInt)img.getRaster().getDataBuffer()).getData());
        glDrawArrays(GL_TRIANGLES,0,3);glDisable(GL_BLEND);glEnable(GL_DEPTH_TEST);
        glViewport(0,0,fw,fh);
        if(clicked){clicked=false;for(Hit h:hit)if(h.r.contains(mx,my)){h.fn.run();break;}}
    }
    void rect(int x,int y,int w,int h,int color){g.setColor(new Color(color,true));g.fillRoundRect(x,y,w,h,20,20);}
    void text(String s,int x,int y,int size,int color){
        g.setColor(new Color(color,true));g.setFont((size>29?title:bold).deriveFont((float)size));g.drawString(s,x,y);
    }
    void btn(String s,int x,int y,int w,int h,boolean selected,Runnable fn){
        Rectangle r=new Rectangle(x,y,w,h);
        rect(x,y,w,h,selected?LIME:r.contains(mx,my)?0xff39434d:CARD);
        Font font=bold.deriveFont(17f);int size=Math.min(19,Math.max(11,(w-16)*17/Math.max(1,g.getFontMetrics(font).stringWidth(s))));
        int len=g.getFontMetrics(bold.deriveFont((float)size)).stringWidth(s);
        text(s,x+(w-len)/2,y+h/2+size/3,size,selected?INK:WHITE);
        hit.add(new Hit(r,fn));
    }
}
