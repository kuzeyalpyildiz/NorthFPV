package studio.north.fpv;
import java.nio.*;
import java.util.*;
import java.util.prefs.Preferences;
import static org.lwjgl.glfw.GLFW.*;
import static java.lang.Math.*;

final class Pad {
    static final String[] STEPS={"Center both sticks, including throttle","Full throttle","Minimum throttle","Yaw right","Yaw left","Pitch forward","Pitch back","Roll right","Roll left"};
    final SwitchBank bank=new SwitchBank();
    final float[] center=new float[64],hi=new float[4],lo=new float[4],sticks=new float[4];
    final int[] map=new int[4];
    String name="No joystick detected",msg="";
    int jid=-1,step=-1,row=-1,stage;
    boolean active,ready,binary;
    Preferences prefs;
    void connect(int j){
        jid=j;active=ready=false;bank.clearSignals();step=row=-1;msg="";
        if(j<0){name="No joystick detected";return;}
        name=glfwGetJoystickName(j);
        prefs=Preferences.userRoot().node("studio/north/fpv/input/"+glfwGetJoystickGUID(j));
        bank.load(prefs.get("bindings",""));restore();
    }
    void restore(){
        ready=false;Arrays.fill(bank.reserved,false);
        if(prefs==null)return;
        try{
            String[] saved=prefs.get("axes","").split(",");
            for(int i=0;i<4;i++){
                int k=4*i,id=map[i]=Integer.parseInt(saved[k]);
                center[id]=Float.parseFloat(saved[k+1]);hi[i]=Float.parseFloat(saved[k+2]);lo[i]=Float.parseFloat(saved[k+3]);
                bank.reserved[id]=true;
            }
            ready=true;bank.rebase();
        }catch(RuntimeException ignored){Arrays.fill(bank.reserved,false);}
    }
    void save(){if(prefs!=null)prefs.put("bindings",bank.encode());bank.rebase();}
    void cancel(){if(step>=0)restore();row=step=-1;msg="";}
    void capture(){
        msg="";
        if(step>=0){
            if(step==0)System.arraycopy(bank.values,0,center,0,64);
            else{
                int n=(step-1)/2;
                if(step%2!=0){
                    int id=-1;float max=.24f;
                    for(int j=0;j<64;j++){
                        if(!bank.seen[j])continue;
                        boolean used=false;for(int k=0;k<n;k++)if(map[k]==j)used=true;
                        float diff=abs(bank.values[j]-center[j]);
                        if(!used&&diff>max){max=diff;id=j;}
                    }
                    if(id<0){msg="Hold the requested axis at full travel.";return;}
                    map[n]=id;hi[n]=bank.values[id];
                }else{
                    int id=map[n];
                    if((bank.values[id]-center[id])*signum(hi[n]-center[id])>-.24){msg="Move the same stick to the opposite end.";return;}
                    lo[n]=bank.values[id];
                }
            }
            if(++step==9){
                String value="";
                for(int i=0;i<4;i++)value+=map[i]+","+center[map[i]]+","+hi[i]+","+lo[i]+",";
                prefs.put("axes",value);restore();step=-1;active=ready;
            }
        }else if(row>=0){
            bank.capture(stage++);
            if(stage==(binary?2:SwitchBank.count(row))){
                String issue=bank.learn(row,binary);
                if(issue!=null){msg=issue;stage=0;return;}
                save();row=-1;
            }
        }
    }
    boolean poll(boolean flying,SwitchBank.Sink sink){
        boolean lost=false;
        if(jid>=0&&!glfwJoystickPresent(jid)){lost=active;connect(-1);}
        if(jid<0)pick(-1);
        if(jid<0)return lost;
        FloatBuffer axes=glfwGetJoystickAxes(jid);
        ByteBuffer keys=glfwGetJoystickButtons(jid);
        if(axes==null||axes.limit()<4){lost=active;connect(-1);return lost;}
        for(int i=0;i<min(64,axes.limit());i++)bank.axis(i,axes.get(i));
        if(keys!=null)for(int i=0;i<keys.limit();i++)bank.key(i,keys.get(i)!=0);
        if(ready&&step<0){
            for(int i=0;i<4;i++){
                int id=map[i];float c=center[id],d=bank.values[id]-c,a=hi[i]-c,b=lo[i]-c;
                float u=max(-1,min(1,d*a>=0?d/a:-d/b));
                sticks[i]=i==0?(u+1)*.5f:abs(u)<.035?0:u;
            }
        }
        if(flying&&active)bank.update(System.nanoTime()/1000000,sink);else bank.rebase();
        return lost;
    }
    void pick(int prev){
        for(int n=1;n<=16;n++){
            int i=(prev+n)%16;
            if(glfwJoystickPresent(i)){
                FloatBuffer f=glfwGetJoystickAxes(i);
                if(f!=null&&f.limit()>=4){if(i!=jid)connect(i);return;}
            }
        }
    }
    String live(){
        StringBuilder str=new StringBuilder();
        for(int i=0;i<64;i++)if(bank.seen[i])str.append("A").append(i+1).append("  ").append(round(bank.values[i]*100)).append("     ");
        return str.toString();
    }
    String buttons(){
        String s="Pressed    ";
        for(int i=64;i<bank.values.length;i++)if(bank.values[i]>.5)s+="B"+(i-63)+"   ";
        return s.length()>11?s:s+"—";
    }
}
