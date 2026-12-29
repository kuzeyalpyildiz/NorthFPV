package studio.north.fpv;

import java.util.Arrays;

/** Six learnt sources. Identifiers 0..63 are motion axes, 64+ are Android gamepad keys.
 * The reader captures each detent separately, independent of polarity and channel order. */
final class SwitchBank {
    static final String[] NAME={"SB","SC","SE","SF","SA","SD"};
    static final String[] POS={"Up","Middle","Down"};
    static final String[] ACTION={"None","Arm","Disarm","Arm / disarm","FPV Acro","Hover",
        "Pause","Resume","Pause / resume","Reset flight","Slow rates","Normal rates","Fast rates",
        "Tilt up 5°","Tilt down 5°","Reset tilt","Show / hide HUD","Exit to menu"};
    static final int SIZE=384, SETTLE=75;
    static final int NONE=-1;
    final float[] values=new float[SIZE];
    final boolean[] reserved=new boolean[64],seen=new boolean[64];
    final int[][] actions=new int[6][3];
    final Binding[] bindings=new Binding[6];
    private final int[] prev=new int[6],candidate=new int[6];
    private final long[] since=new long[6];
    final float[][] samples=new float[3][SIZE];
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
            for(int i=0;i<count;i++)b.samples[i]=Float.parseFloat(d[i+1]);
            return b;
        }
    }
    void clearSignals(){
        Arrays.fill(values,0);Arrays.fill(seen,false);Arrays.fill(reserved,false);
        for(int i=0;i<6;i++){bindings[i]=null;Arrays.fill(actions[i],0);}
        rebase();
    }
    void axis(int id,float value){
        if(id>=0&&id<64){values[id]=value;seen[id]=true;}
    }
    void key(int code,boolean down){
        if(code>=0&&code+64<SIZE)values[64+code]=down?1:0;
    }
    void capture(int n){System.arraycopy(values,0,samples[n],0,SIZE);}
    String learn(int row){
        int count=count(row),found=-1;
        for(int id=0;id<64;id++){
            if(!seen[id]||reserved[id])continue;
            float a=samples[0][id],b=samples[1][id],c=samples[2][id];
            if(Math.abs(a-b)<.32f)continue;
            if(count==3&&(Math.abs(b-c)<.32f||(a-b)*(b-c)<=0))continue;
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
            if(n==0)return "No distinct signal. Check the mixer and USB channel assignments.";
            next.keys=Arrays.copyOf(buttons,n);
            for(int i=0;i<count;i++){
                int mask=0;
                for(int j=0;j<n;j++)if(samples[i][buttons[j]]>.5f)mask|=1<<j;
                next.samples[i]=mask;
                for(int j=0;j<i;j++)if(next.samples[j]==mask)
                    return "Two positions look identical. Use a three-value axis or distinct buttons.";
            }
        }
        for(int i=0;i<6;i++)if(i!=row&&bindings[i]!=null){
            for(int id=0;id<SIZE;id++)if(next.uses(id)&&bindings[i].uses(id))
                return "That signal belongs to "+NAME[i]+". Clear it there first.";
        }
        bindings[row]=next;rebase();return null;
    }
    int index(int row){
        Binding b=bindings[row];
        if(b==null||b.axis>=0&&(!seen[b.axis]||reserved[b.axis]))return NONE;
        return b.index(values);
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
            for(int action:actions[i])if(action==1||action==3)return true;
        return false;
    }
    String encode(){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<6;i++){
            for(int a:actions[i])out.append(a).append('/');
            if(bindings[i]!=null)out.append(bindings[i].serial());
            out.append(';');
        }
        return out.toString();
    }
    void load(String value){
        if(value==null||value.length()==0)return;
        String[] rows=value.split(";");
        for(int i=0;i<6&&i<rows.length;i++){
            try{
                String[] row=rows[i].split("/",-1);
                for(int j=0;j<3;j++){int a=Integer.parseInt(row[j]);actions[i][j]=a>=0&&a<ACTION.length?a:0;}
                bindings[i]=row[3].isEmpty()?null:Binding.parse(row[3],count(i));
            }catch(RuntimeException bad){bindings[i]=null;Arrays.fill(actions[i],0);}
        }
        rebase();
    }
}
