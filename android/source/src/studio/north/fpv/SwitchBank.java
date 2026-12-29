package studio.north.fpv;

import java.util.Arrays;

/** Six switches plus two knobs. Identifiers 0..63 are motion axes, 64+ are buttons or OS key codes.
 * The reader captures each detent separately, independent of polarity and channel order. */
final class SwitchBank {
    static final String[] NAME={"SB","SC","SE","SF","SA","SD","S1","S2"};
    static final String[] POS={"Up","Middle","Down"};
    static final String[] ACTION={"None","Arm","Disarm","Arm / disarm","FPV Acro","Hover",
        "Pause","Resume","Pause / resume","Reset flight","Slow rates","Normal rates","Fast rates",
        "Tilt up 5°","Tilt down 5°","Reset tilt","Show / hide HUD","Exit to menu","Toggle camera","Cycle weather"};
    static final int SIZE=1344, SETTLE=75;
    static final int NONE=-1;
    boolean previewBle=true;
    final boolean[] pressedSinceCapture=new boolean[SIZE];
    final boolean[] keySeen=new boolean[SIZE];
    final float[] values=new float[SIZE];
    final boolean[] reserved=new boolean[64],seen=new boolean[64];
    final int[][] actions=new int[8][3];
    final Binding[] bindings=new Binding[8];
    private final int[] prev=new int[6],candidate=new int[6];
    private final long[] since=new long[6];
    final float[][] samples=new float[3][SIZE];
    final Knob[] knobs={new Knob(1),new Knob(2)};
    static final class Knob {
        static final String[] TARGET={"Off","Camera pitch","Zoom","Rate scale"};
        static final int[] LOW={0,-90,1,30},HIGH={1,60,5,150},STEP={1,5,1,5};
        int target,lo,hi,curve=100;
        boolean invert;
        Knob(int t){set(t);}
        void set(int t){
            target=t;lo=t==1?-60:LOW[t];hi=t==1?30:t==2?3:HIGH[t];
        }
        float apply(float fraction){
            float x=Math.min(1,Math.max(0,fraction));
            if(invert)x=1-x;
            return lo+(hi-lo)*(float)Math.pow(x,100.0/curve);
        }
        String serial(){return target+","+lo+","+hi+","+curve+","+(invert?1:0);}
        void load(String str){
            String[] p=str.split(",");
            int t=Integer.parseInt(p[0]),l=Integer.parseInt(p[1]),h=Integer.parseInt(p[2]),c=Integer.parseInt(p[3]);
            if(t<0||t>3||l<LOW[t]||h>HIGH[t]||h<=l||c<25||c>200)return;
            invert=p[4].equals("1");target=t;lo=l;hi=h;curve=c;
        }
    }
    boolean binary(int row){
        Binding b=bindings[row];
        return row<4&&b!=null&&b.samples.length==2;
    }
    float fraction(int row){
        Binding b=bindings[row];
        if(index(row)<0)return Float.NaN;
        if(b.axis<0)return index(row);
        return Math.max(0,Math.min(1,(values[b.axis]-b.samples[0])/(b.samples[1]-b.samples[0])));
    }
    float output(int target,float fallback){
        for(int i=0;i<2;i++)if(knobs[i].target==target){
            float input=fraction(i+6);
            if(!Float.isNaN(input))return knobs[i].apply(input);
        }
        return fallback;
    }
    interface Sink { void fire(int action); }
    SwitchBank(){rebase();}
    static int count(int i){return i<4?3:2;}
    static final class Binding {
        int axis=-1;
        int[] keys;
        float[] samples;
        boolean uses(int n){
            if(axis!=-1)return axis==n;
            for(int k:keys)if(k==n)return true;
            return false;
        }
        int index(float[] raw){
            if(axis!=-1){
                float d=Float.MAX_VALUE;int idx=-1;
                for(int i=0;i<samples.length;i++){
                    float gap=Math.abs(samples[i]-raw[axis]);
                    if(gap<d){d=gap;idx=i;}
                }
                return idx;
            }
            int mask=0;
            for(int j=0;j<keys.length;j++)if(raw[keys[j]]>.5f)mask|=1<<j;
            for(int i=0;i<samples.length;i++)if(mask==samples[i])return i;
            return NONE;
        }
        String serial(){
            StringBuilder out=new StringBuilder().append(axis);
            if(axis<0)for(int key:keys)out.append(':').append(key);
            for(float sample:samples)out.append(',').append(sample);
            return out.toString();
        }
        static Binding parse(String s,int count){
            Binding b=new Binding();String[] d=s.split(",");
            if(d.length!=count+1)throw new IllegalArgumentException();
            String[] k=d[0].split(":");b.axis=Integer.parseInt(k[0]);
            if(b.axis>=64||b.axis< -1||b.axis==-1&&k.length<2)throw new IllegalArgumentException();
            b.keys=new int[k.length-1];
            for(int i=1;i<k.length;i++){
                b.keys[i-1]=Integer.parseInt(k[i]);
                if(b.keys[i-1]<64||b.keys[i-1]>=SIZE)throw new IllegalArgumentException();
            }
            b.samples=new float[count];
            for(int i=0;i<count;i++){
                float value=b.samples[i]=Float.parseFloat(d[i+1]);
                if(!Float.isFinite(value)||b.axis>=0&&Math.abs(value)>1)throw new IllegalArgumentException();
                for(int j=0;j<i;j++)if(value==b.samples[j])throw new IllegalArgumentException();
            }
            return b;
        }
    }
    // Android MotionEvent Z, RZ, THROTTLE and KeyEvent BUTTON_B, C, X.
    // The channel named THROTTLE here is SC on this particular BLE profile.
    private static final int[] BLE={14,19,-1,-1,161,11,162,163};
    // Preview the reported TX12 layout without changing persisted flight bindings.
    String liveState(int row){
        Binding b=bindings[row];
        int pos;
        if(b!=null){
            if(b.axis<0){
                boolean received=false;
                for(int key:b.keys)received|=keySeen[key];
                if(!received)return "Waiting";
            }
            pos=index(row);
            if(pos<0)return "No signal";
            if(row>=6&&b.axis>=0)return Math.round(fraction(row)*100)+"%";
        }else{
            if(!previewBle)return "Unmapped";
            int id=BLE[row];
            if(id<0)return "Unmapped";
            for(Binding other:bindings)if(other!=null&&other.uses(id))return "Unmapped";
            if(id<64){
                if(reserved[id])return "Stick conflict";
                if(!seen[id])return "Waiting";
                float v=values[id];
                pos=row<4?(v<-.5f?0:v>.5f?2:1):(v>0?1:0);
            }else{
                if(!keySeen[id])return "Waiting";
                pos=values[id]>.5f?1:0;
            }
        }
        if(row<4)return POS[pos];
        if(row<6)return pos==1?"Pressed":"Released";
        return pos==1?"On":"Off";
    }
    String tx12Ble(){
        for(int axis:new int[]{11,14,19}){
            if(reserved[axis])return "Z, RZ or THROTTLE is a calibrated stick. Check stick calibration first.";
            if(!seen[axis])return "Move SD, SB and SC on the connected BLE radio and try again.";
        }
        int[] rows={0,1,4,5,6,7};
        String[] sources={"14,-1,0,1","19,-1,0,1","-1:161,0,1","11,-1,1","-1:162,0,1","-1:163,0,1"};
        for(int i=2;i<=3;i++)if(bindings[i]!=null)
            for(int signal:new int[]{11,14,19,161,162,163})if(bindings[i].uses(signal))
                return "Clear the conflicting input on "+NAME[i]+" first.";
        for(int i=0;i<rows.length;i++)bindings[rows[i]]=Binding.parse(sources[i],count(rows[i]));
        if(actions[5][0]==0)actions[5][0]=3;
        for(Knob k:knobs)k.set(0);
        rebase();return null;
    }
    void clearSignals(){
        knobs[0]=new Knob(1);knobs[1]=new Knob(2);
        Arrays.fill(pressedSinceCapture,false);Arrays.fill(keySeen,false);Arrays.fill(values,0);Arrays.fill(seen,false);Arrays.fill(reserved,false);
        for(int i=0;i<8;i++){bindings[i]=null;Arrays.fill(actions[i],0);}
        rebase();
    }
    void axis(int id,float value){
        if(id>=0&&id<64&&Float.isFinite(value)){values[id]=Math.max(-1,Math.min(1,value));seen[id]=true;}
    }
    void key(int code,boolean down){
        if(code>=0&&code<SIZE-64){if(down&&values[64+code]==0)pressedSinceCapture[64+code]=true;keySeen[64+code]=true;values[64+code]=down?1:0;}
    }
    void capture(int n){
        System.arraycopy(values,0,samples[n],0,SIZE);
        if(n==0)Arrays.fill(pressedSinceCapture,false);
    }
    void releaseButtons(){
        Arrays.fill(values,64,SIZE,0);
        Arrays.fill(pressedSinceCapture,false);
        rebase();
    }
    String learn(int row){return learn(row,false);}
    String learn(int row,boolean endpoints){
        int count=endpoints?2:count(row),found=-1;
        for(int id=0;id<64;id++){
            if(!seen[id]||reserved[id])continue;
            float a=samples[0][id],b=samples[1][id],c=samples[2][id];
            if(Math.abs(a-b)<.16f)continue;
            if(count==3&&(Math.abs(b-c)<.16f||(a-b)*(b-c)<=0))continue;
            if(found>=0)return "Several axes moved. Try again with just one switch.";
            found=id;
        }
        Binding next=new Binding();next.samples=new float[count];next.axis=found;
        if(found>=0){
            for(int i=0;i<count;i++)next.samples[i]=samples[i][found];
        }else{
            int[] buttons=new int[3];int n=0;
            for(int id=64;id<SIZE;id++){
                if(samples[0][id]==samples[1][id]&&(count==2||samples[1][id]==samples[2][id]))continue;
                if(n==buttons.length)return "Too many buttons changed. Try one switch at a time.";
                buttons[n++]=id;
            }
            // Some HID firmware emits a short pulse even when a button stays held.
            if(n==0&&row>=4&&row<6){
                for(int id=64;id<SIZE;id++)if(pressedSinceCapture[id]&&samples[0][id]==0){
                    if(n!=0)return "Several buttons pulsed. Press only the requested control.";
                    buttons[n++]=id;
                }
                if(n==1)samples[1][buttons[0]]=1;
            }
            if(n==0)return "No distinct signal. Check the radio channel monitor and BLE or USB mapping.";
            next.keys=Arrays.copyOf(buttons,n);
            for(int i=0;i<count;i++){
                int mask=0;
                for(int j=0;j<n;j++)if(samples[i][buttons[j]]>.5f)mask|=1<<j;
                next.samples[i]=mask;
                for(int j=0;j<i;j++)if(next.samples[j]==mask)
                    return "Two positions look identical. Use a three-value axis or distinct buttons.";
            }
        }
        for(int i=0;i<8;i++)if(i!=row&&bindings[i]!=null){
            for(int id=0;id<SIZE;id++)if(next.uses(id)&&bindings[i].uses(id))
                return "That signal belongs to "+NAME[i]+". Clear it there first.";
        }
        bindings[row]=next;rebase();return null;
    }
    int index(int row){
        Binding b=bindings[row];
        if(b==null||b.axis>=0&&(!seen[b.axis]||reserved[b.axis]))return NONE;
        int pos=b.index(values);return binary(row)&&pos==1?2:pos;
    }
    void rebase(){
        for(int i=0;i<6;i++)prev[i]=candidate[i]=index(i);
    }
    // Settle toggle detents to ignore the transient middle during an end-to-end flick.
    // Momentary buttons dispatch immediately on a fresh press, never on release or repeat.
    boolean update(long time,Sink sink){
        boolean pending=false;
        for(int i=0;i<6;i++){
            int now=index(i);
            Binding binding=bindings[i];
            if(now>=0&&prev[i]>=0&&now!=prev[i]&&binding.axis>=0){
                int a=binary(i)?prev[i]/2:prev[i],b=binary(i)?now/2:now;
                float x=binding.samples[a],y=binding.samples[b];
                if((values[binding.axis]-x)/(y-x)<.56f)now=prev[i];
            }
            if(now!=candidate[i]){candidate[i]=now;since[i]=time;}
            if(now<0||now==prev[i])continue;
            if(i<4&&time-since[i]<SETTLE){pending=true;continue;}
            int before=prev[i];prev[i]=now;
            if(before<0||i>=4&&now==0)continue;
            int action=actions[i][i<4?now:0];if(action!=0)sink.fire(action);
        }
        return pending;
    }
    boolean manualArm(){
        for(int i=0;i<6;i++)if(index(i)>=0)
            for(int j=0;j<(i<4?3:1);j++)if(!(j==1&&binary(i))&&(actions[i][j]==1||actions[i][j]==3))return true;
        return false;
    }
    String encode(){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<8;i++){
            for(int a:actions[i])out.append(a).append('/');
            if(bindings[i]!=null)out.append(bindings[i].serial());
            if(i>=6)out.append('/').append(knobs[i-6].serial());
            out.append(';');
        }
        return out.toString();
    }
    void load(String value){
        if(value==null||value.length()==0)return;
        String[] rows=value.split(";");
        for(int i=0;i<8&&i<rows.length;i++){
            try{
                String[] row=rows[i].split("/",-1);
                for(int j=0;j<3;j++){int a=Integer.parseInt(row[j]);actions[i][j]=a>=0&&a<ACTION.length?a:0;}
                bindings[i]=row[3].isEmpty()?null:Binding.parse(row[3],i<4&&row[3].split(",").length==3?2:count(i));
                if(i>=6&&row.length>4)knobs[i-6].load(row[4]);
            }catch(RuntimeException bad){bindings[i]=null;Arrays.fill(actions[i],0);}
        }
        rebase();
    }
}
