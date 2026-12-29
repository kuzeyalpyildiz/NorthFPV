package studio.north.fpv;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import static studio.north.fpv.SwitchBank.*;

/** BLE and USB editor shared by both flight modes. */
final class BindingsView extends LinearLayout {
    static final int BG=0xff101b26, LIME=0xffc6fc43,FG=0xfff4f7fa, DIM=0xffa7bac9, CARD=0xff213342;
    private final MainActivity host;
    private final SwitchBank bank;
    private final TextView[][] cells=new TextView[6][3];
    private final int[] prior=new int[6];
    private final ScrollView scroller;
    private final LinearLayout body;
    private TextView live;
    private int learn=-1,step=0,scrollTop=0;
    private boolean list=false;
    private final Typeface font;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(LinearLayout parent){
        LinearLayout r=new LinearLayout(host);
        r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LayoutParams(-1,-2));return r;
    }
    private void shade(TextView t,boolean selected){
        GradientDrawable d=new GradientDrawable();d.setColor(selected?LIME:CARD);d.setCornerRadius(dp(9));
        t.setBackground(d);t.setTextColor(selected?BG:FG);
    }
    private TextView box(LinearLayout parent,String txt,float weight,int height,int size,int color){
        TextView t=new TextView(host);t.setText(txt);t.setTypeface(font);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(5),dp(4),dp(5),dp(4));t.setMinHeight(dp(height));
        LayoutParams params=new LayoutParams(weight>0?0:-1,-2,weight);
        params.setMargins(dp(3),dp(3),dp(3),dp(3));parent.addView(t,params);return t;
    }
    private TextView button(LinearLayout r,String label,float weight,boolean highlight,Runnable fn){
        TextView t=box(r,label,weight,43,13,FG);shade(t,highlight);t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x66ffffff),null,new android.graphics.drawable.ColorDrawable(FG)));
        t.setOnClickListener(v->{v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);fn.run();});return t;
    }
    BindingsView(MainActivity a){
        super(a);host=a;bank=a.bank;
        font=Typeface.createFromAsset(a.getAssets(),"Inter_700Bold.ttf");
        setBackgroundColor(BG);setClickable(true);setOrientation(VERTICAL);
        setPadding(dp(19),dp(8),dp(19),dp(6));
        LinearLayout heading=row(this);
        box(heading,"TX12   /   Controls",3,44,19,FG);
        button(heading,"BLE preset",1.4f,false,()->preset(""));
        button(heading,"Live input",1.3f,false,this::inspect);
        button(heading,"Done",1,true,host::closeBindings);
        scroller=new ScrollView(a);body=new LinearLayout(a);body.setOrientation(VERTICAL);
        scroller.addView(body);addView(scroller,new LayoutParams(-1,0,1));overview();
    }
    private boolean monitor,endpoints;
    private int editing=-1;
    static String keyName(int code){
        return code>=512?"Scan "+(code-512):code>=454?"HID "+(code-454+544):code>=320?"HID "+(code>=390?code-390+704:code-320+256):
            KeyEvent.keyCodeToString(code).replace("KEYCODE_","").replace("BUTTON_","Key ");
    }
    void preset(String error){
        page();
        box(body,"TX12 BLE   /   Android",0,32,17,LIME);
        box(body,"Replace six input bindings on this device. Keep stick calibration, SE, SF and existing switch actions.",0,38,13,FG);
        box(body,"SD   Z   −100 released / +100 pressed     •     SA   Key B\nSB   RZ     •     SC   THROTTLE     •     Up −100 / Middle 0 / Down +100",0,54,13,FG);
        box(body,"An unassigned SD gets Arm / disarm. S1 (Key C) and S2 (Key X) start Off. Choose a target to use their two states.",0,40,13,DIM);
        boolean ready=host.canLearn();
        if(!ready||!error.isEmpty())box(body,ready?error:"Connect the radio and calibrate sticks first.",0,34,13,LIME);
        LinearLayout r=row(body);
        button(r,"Cancel",1,false,this::overview);
        if(ready)button(r,"Apply preset",1,true,()->{
            if(!host.canLearn()){overview();return;}
            String msg=bank.tx12Ble();
            if(msg!=null){preset(msg);return;}
            host.persist();overview();
        });
    }
    private final TextView[] namedCells=new TextView[8];
    private TextView lastChange;
    private boolean named;
    void inspect(){
        page();named=true;
        LinearLayout bar=row(body);
        box(bar,"TX12   /   Live input",2,36,16,LIME);
        button(bar,"Raw input",1,false,this::rawInput);
        button(bar,"Back",1,false,this::overview);
        LinearLayout line=null;
        int col=0;
        for(int i:new int[]{4,0,1,5,2,3,6,7}){
            if(col++%2==0)line=row(body);
            TextView t=box(line,"",1,39,15,FG);
            t.setPadding(dp(14),dp(4),dp(8),dp(4));
            namedCells[i]=t;
        }
        lastChange=box(body,"Move a control to see its name here",0,30,14,LIME);
        box(body,"Saved bindings take priority. Unbound controls preview the TX12 BLE layout. Use Raw input for diagnostics.",0,30,12,DIM);
        refresh();
    }
    void rawInput(){
        page();monitor=true;
        box(body,host.radioName(),0,32,16,LIME);
        box(body,"Move one control at a time. If a knob only changes a key at full travel, this connection carries two states.",0,36,13,DIM);
        live=box(body,"",0,75,14,FG);refresh();
        button(row(body),"Back",1,true,this::overview);
    }
    void knob(int k){
        page();editing=k;Knob n=bank.knobs[k];
        LinearLayout r=row(body);
        box(r,NAME[k+6]+"    /    "+source(k+6),2,40,17,LIME);
        button(r,"Learn",1,false,()->learn(k+6));
        button(r,"Back",1,true,this::overview);
        live=box(body,"",0,30,13,DIM);
        r=row(body);
        for(int i=0;i<4;i++){
            final int t=i;
            button(r,Knob.TARGET[i],1,n.target==t,()->{
                if(t!=0&&bank.knobs[1-k].target==t)bank.knobs[1-k].set(0);
                n.set(t);host.persist();knob(k);
            });
        }
        if(n.target>0){
            for(int i=0;i<3;i++){
                int value=i==0?n.lo:i==1?n.hi:n.curve;
                r=row(body);
                box(r,(i==0?"Minimum":i==1?"Maximum":"Sensitivity")+"    "+value+(i==2||n.target==3?"%":n.target==1?"°":"×"),2,38,14,FG);
                final int j=i;
                for(int sign:new int[]{-1,1})button(r,sign<0?"−":"+",1,false,()->{
                    int t=n.target,inc=sign*Knob.STEP[t];
                    if(j==0)n.lo=Math.max(Knob.LOW[t],Math.min(n.hi-Knob.STEP[t],n.lo+inc));
                    if(j==1)n.hi=Math.min(Knob.HIGH[t],Math.max(n.lo+Knob.STEP[t],n.hi+inc));
                    if(j==2)n.curve=Math.max(25,Math.min(200,n.curve+sign*25));
                    host.persist();knob(k);
                });
            }
            button(row(body),n.invert?"Inverted":"Normal direction",1,n.invert,()->{n.invert=!n.invert;host.persist();knob(k);});
        }
        refresh();
    }
    private void page(){
        named=false;monitor=false;editing=-1;
        if(list)scrollTop=scroller.getScrollY();
        list=false;learn=-1;live=null;body.removeAllViews();scroller.scrollTo(0,0);
    }
    boolean back(){if(list)return false;overview();return true;}
    private String source(int i){
        Binding b=bank.bindings[i];if(b==null)return "Learn";
        if(b.axis>=0){
            String n=MotionEvent.axisToString(b.axis).replace("AXIS_","");
            return bank.reserved[b.axis]?"Stick conflict":n;
        }
        if(i>=6&&b.keys.length==1)return keyName(b.keys[0]-64)+" (digital)";
        if(b.keys.length>1)return b.keys.length+" keys";
        return keyName(b.keys[0]-64);
    }
    void overview(){
        page();list=true;
        String status=host.canLearn()?"Live test   ·   Move a switch to highlight its position. Tap an action to change it.":"Choose actions now. Connect your radio and calibrate both sticks before learning.";
        box(body,status,0,28,13,host.canLearn()?LIME:DIM);
        LinearLayout r=null;
        for(int i=0;i<6;i++){
            final int slot=i;
            if(i!=5)r=row(body);
            box(r,NAME[i],.63f,42,14,LIME).setPadding(0,0,0,0);
            TextView t=button(r,source(i),1.14f,false,()->learn(slot));
            t.setTextColor(DIM);prior[i]=-99;
            for(int j=0;j<(i<4?3:1);j++){
                final int p=j;
                String s=(i<4?POS[j]:"Press")+"\n"+ACTION[bank.actions[i][j]];
                if(j==1&&bank.binary(i)){cells[i][j]=box(r,"Two states",1.48f,43,12,DIM);continue;}
                cells[i][j]=button(r,s,i<4?1.48f:1.43f,false,()->pick(slot,p));
            }
        }
        r=row(body);
        for(int k=0;k<2;k++){
            final int index=k;
            button(r,NAME[k+6]+"    /    "+Knob.TARGET[bank.knobs[k].target]+"    ·    "+source(6+k),1,false,()->knob(index));
        }
        box(body,"Learn each switch once. Tap its input name to relearn or clear it. Actions run only when you change a position or press a button during radio flight.",0,36,12,DIM);
        box(body,"BLE or USB   ·   For a toggle reported as one button, choose Two states. Knobs accept analog axes or digital endpoints.",0,40,12,DIM);
        refresh();scroller.post(()->scroller.scrollTo(0,scrollTop));
    }
    private void pick(int rowId,int p){
        page();
        box(body,NAME[rowId]+"   /   "+(rowId>=4?"Press":POS[p]),0,32,16,LIME);
        LinearLayout r=null;
        for(int i=0;i<ACTION.length;i++){
            if(i%3==0)r=row(body);
            int id=i;button(r,ACTION[id],1,i==bank.actions[rowId][p],()->{
                bank.actions[rowId][p]=id;host.persist();overview();
            });
        }
        button(row(body),"Cancel",1,false,this::overview);
    }
    private void learn(int id){
        page();endpoints=false;learn=id;step=0;prompt("");
    }
    private void prompt(String error){
        body.removeAllViews();scroller.scrollTo(0,0);
        int id=learn;
        int total=endpoints?2:count(id);
        String instruction=id>=6?"Turn "+NAME[id]+(step==0?" fully left":" fully right"):endpoints?"Move "+NAME[id]+(step==0?" up":" down"):id<4?"Move "+NAME[id]+" to "+POS[step]:(step==0?"Release "+NAME[id]:"Press and hold "+NAME[id]);
        box(body,NAME[id]+"   /   "+(step+1)+" of "+total,0,28,14,LIME);
        box(body,instruction,0,36,19,FG);
        box(body,"Leave the other controls still and tap Capture with the switch in this position.",0,28,13,DIM);
        live=box(body,"",0,34,12,LIME);refresh();
        if(!error.isEmpty())box(body,error,0,34,14,0xffffb080);
        LinearLayout r=row(body);
        button(r,"Cancel",1,false,this::overview);
        if(id<4)button(r,endpoints?"Three states":"Two states",1,false,()->{endpoints=!endpoints;step=0;prompt("");});
        if(bank.bindings[id]!=null)button(r,"Clear input",1,false,()->{bank.bindings[id]=null;host.persist();overview();});
        if(host.canLearn())button(r,"Capture",1,true,()->{
            if(!host.canLearn()){overview();return;}
            bank.capture(step);
            if(++step<total){prompt("");return;}
            String problem=bank.learn(id,endpoints);
            if(problem!=null){step=0;prompt(problem+" Start again.");return;}
            host.persist();if(id>=6)knob(id-6);else overview();
        });
    }
    void refresh(){
        if(named){
            for(int i=0;i<8;i++){
                TextView t=namedCells[i];
                String state=bank.liveState(i);
                String title=NAME[i]+"     "+state;
                if(title.contentEquals(t.getText()))continue;
                boolean inactive=state.equals("Waiting")||state.equals("Unmapped")||state.equals("No signal")||state.equals("Stick conflict");
                if(t.length()>0&&!inactive)lastChange.setText("Last change     "+title);
                t.setText(title);
                shade(t,state.equals("Pressed")||state.equals("On")||state.equals("Down"));
                if(inactive)t.setTextColor(DIM);
            }
            return;
        }
        if(list){
            for(int i=0;i<6;i++){
                int which=bank.index(i);if(which==prior[i])continue;prior[i]=which;
                if(i<4){for(int j=0;j<3;j++)shade(cells[i][j],which==j);}
                else shade(cells[i][0],which==1);
            }
        }else if(live!=null){
            if(editing>=0){
                float f=bank.fraction(6+editing);
                Binding b=bank.bindings[6+editing];
                live.setText(Float.isNaN(f)?"Learn both endpoints with sticks calibrated.":(b.axis<0?(f>.5f?"Digital HIGH":"Digital LOW"):"Axis")+"    "+Math.round(f*100)+"%    /    Output "+Math.round(bank.knobs[editing].apply(f)*10)/10f);
                return;
            }
            if(!monitor&&!host.canLearn()){live.setText("Connect your radio and calibrate the four stick axes first.");return;}
            StringBuilder sb=new StringBuilder();
            for(int i=0;i<64;i++)if(bank.seen[i]&&(monitor||!bank.reserved[i]))
                sb.append(MotionEvent.axisToString(i).replace("AXIS_","")).append(" ").append(Math.round(bank.values[i]*100)).append("    ");
            for(int i=64;i<SIZE;i++)if(bank.values[i]>.5f)sb.append(keyName(i-64)).append("    ");
            if(monitor)for(int k=97;k<=99;k++)sb.append(k==97?"\n":"    ").append(keyName(k)).append(bank.values[k+64]>.5f?" ON":" OFF");
            if(monitor)sb.append("\nLast button    ").append(host.lastButton.isEmpty()?"—":host.lastButton);
            String s=sb.length()==0?"Waiting for switch input":sb.toString();
            if(!s.contentEquals(live.getText()))live.setText(s);
        }
    }
}
