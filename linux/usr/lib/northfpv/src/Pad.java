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
    int axisCount,keyCount;
    void connect(int j){
        jid=j;active=ready=false;prefs=null;Arrays.fill(sticks,0);bank.previewBle=false;bank.clearSignals();step=row=-1;msg="";
        if(j<0){name="No joystick detected";return;}
        name=glfwGetJoystickName(j);
        FloatBuffer axes=glfwGetJoystickAxes(j);
        ByteBuffer keys=glfwGetJoystickButtons(j);
        if(axes==null||axes.limit()<4){connect(-1);return;}
        axisCount=axes.limit();keyCount=keys==null?0:keys.limit();
        for(int k=0;k<min(64,axisCount);k++)bank.axis(k,axes.get(k));
        for(int k=0;k<keyCount;k++)bank.key(k,keys.get(k)!=0);
        String guid=glfwGetJoystickGUID(j);
        if(guid==null||guid.isEmpty())guid="device-"+Integer.toHexString(Objects.hashCode(name));
        Preferences legacy=Preferences.userRoot().node("studio/north/fpv/input/"+guid);
        prefs=legacy.node("layout-"+axisCount+"-"+keyCount);
        if(!legacy.getBoolean("migrated33",false)&&legacy.get("axes",null)!=null){
            prefs.put("axes",legacy.get("axes",""));prefs.put("bindings",legacy.get("bindings",""));
            legacy.putBoolean("migrated33",true);
        }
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
            ready=RadioChannels.valid(map,center,hi,lo,bank.seen);
            if(!ready)Arrays.fill(bank.reserved,false);
            bank.rebase();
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
                    int id=RadioChannels.detect(bank,center,map,n);
                    if(id<0){msg=RadioChannels.error(id);return;}
                    map[n]=id;hi[n]=bank.values[id];
                }else{
                    int id=map[n];
                    if((bank.values[id]-center[id])*signum(hi[n]-center[id])>-.12f){msg="Move the same stick to the opposite end.";return;}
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
        if(axes==null||axes.limit()!=axisCount||(keys==null?0:keys.limit())!=keyCount){
            lost|=active;connect(-1);return lost;
        }
        for(int i=0;i<min(64,axes.limit());i++)bank.axis(i,axes.get(i));
        if(keys!=null)for(int i=0;i<keys.limit();i++)bank.key(i,keys.get(i)!=0);
        if(ready&&step<0){
            for(int i=0;i<4;i++){
                int id=map[i];
                if(!Float.isFinite(axes.get(id))){lost|=active;connect(-1);return lost;}
                sticks[i]=RadioChannels.normalized(i,bank.values[id],center[id],hi[i],lo[i]);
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
    String named(){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<8;i++){
            out.append(SwitchBank.NAME[i]).append(" ").append(bank.bindings[i]==null?"—":bank.liveState(i)).append("     ");
        }
        return out.toString();
    }
    String live(){
        StringBuilder str=new StringBuilder();
        for(int i=0;i<64;i++)if(bank.seen[i]&&(!(row>=0)||!bank.reserved[i]))str.append("A").append(i+1).append("  ").append(round(bank.values[i]*100)).append("     ");
        return str.toString();
    }
    String buttons(){
        String s="Pressed    ";
        for(int i=64;i<bank.values.length;i++)if(bank.values[i]>.5)s+="B"+(i-63)+"   ";
        return s.length()>11?s:s+"—";
    }
}
