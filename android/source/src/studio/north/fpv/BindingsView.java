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

/** The two Android renderers share this native overlay and the same switch profiles. */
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
        t.setOnClickListener(v->fn.run());return t;
    }
    BindingsView(MainActivity a){
        super(a);host=a;bank=a.bank;
        font=Typeface.createFromAsset(a.getAssets(),"Inter_700Bold.ttf");
        setBackgroundColor(BG);setClickable(true);setOrientation(VERTICAL);
        setPadding(dp(19),dp(8),dp(19),dp(6));
        LinearLayout heading=row(this);
        box(heading,"TX12   /   Switch bindings",4,44,20,FG);
        button(heading,"Done",1,true,host::closeBindings);
        scroller=new ScrollView(a);body=new LinearLayout(a);body.setOrientation(VERTICAL);
        scroller.addView(body);addView(scroller,new LayoutParams(-1,0,1));overview();
    }
    private void page(){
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
        if(b.keys.length>1)return b.keys.length+" keys";
        return KeyEvent.keyCodeToString(b.keys[0]-64).replace("KEYCODE_","").replace("BUTTON_","Key ");
    }
    void overview(){
        page();list=true;
        String status=host.canLearn()?"Live test   ·   Move a switch to highlight its position. Tap an action to change it.":"Choose actions now. Connect the TX12 and calibrate both sticks before learning.";
        box(body,status,0,28,13,host.canLearn()?LIME:DIM);
        LinearLayout r=null;
        for(int i=0;i<6;i++){
            final int slot=i;
            if(i!=5)r=row(body);
            box(r,NAME[i],.45f,42,16,LIME);
            TextView t=button(r,source(i),1.14f,false,()->learn(slot));
            t.setTextColor(DIM);prior[i]=-99;
            for(int j=0;j<(i<4?3:1);j++){
                final int p=j;
                String s=(i<4?POS[j]:"Press")+"\n"+ACTION[bank.actions[i][j]];
                cells[i][j]=button(r,s,i<4?1.48f:1.43f,false,()->pick(slot,p));
            }
        }
        box(body,"Learn each switch once. Tap its input name to relearn or clear it. Actions run only when you change a position or press a button during radio flight.",0,36,12,DIM);
        box(body,"USB setup   ·   On a dedicated simulator model, send SB, SC, SE and SF as four separate axes, then SA and SD as separate buttons. Keep stick channels independent.",0,40,12,DIM);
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
        page();learn=id;step=0;prompt("");
    }
    private void prompt(String error){
        body.removeAllViews();scroller.scrollTo(0,0);
        int id=learn;
        String instruction=id<4?"Move "+NAME[id]+" to "+POS[step]:(step==0?"Release "+NAME[id]:"Press and hold "+NAME[id]);
        box(body,NAME[id]+"   /   "+(step+1)+" of "+count(id),0,28,14,LIME);
        box(body,instruction,0,36,19,FG);
        box(body,"Leave the other controls still and tap Capture with the switch in this position.",0,28,13,DIM);
        live=box(body,"",0,34,12,LIME);refresh();
        if(!error.isEmpty())box(body,error,0,34,14,0xffffb080);
        LinearLayout r=row(body);
        button(r,"Cancel",1,false,this::overview);
        if(bank.bindings[id]!=null)button(r,"Clear input",1,false,()->{bank.bindings[id]=null;host.persist();overview();});
        if(host.canLearn())button(r,"Capture",1,true,()->{
            if(!host.canLearn()){overview();return;}
            bank.capture(step);
            if(++step<count(id)){prompt("");return;}
            String problem=bank.learn(id);
            if(problem!=null){step=0;prompt(problem+" Start again.");return;}
            host.persist();overview();
        });
    }
    void refresh(){
        if(list){
            for(int i=0;i<6;i++){
                int which=bank.index(i);if(which==prior[i])continue;prior[i]=which;
                if(i<4){for(int j=0;j<3;j++)shade(cells[i][j],which==j);}
                else shade(cells[i][0],which==1);
            }
        }else if(live!=null){
            if(!host.canLearn()){live.setText("Connect your radio and calibrate the four stick axes first.");return;}
            StringBuilder sb=new StringBuilder();
            for(int i=0;i<64;i++)if(bank.seen[i]&&!bank.reserved[i])
                sb.append(MotionEvent.axisToString(i).replace("AXIS_","")).append(" ").append(Math.round(bank.values[i]*100)).append("    ");
            for(int i=64;i<SIZE;i++)if(bank.values[i]>.5f)sb.append(KeyEvent.keyCodeToString(i-64).replace("KEYCODE_","")).append("    ");
            String s=sb.length()==0?"Waiting for switch input":sb.toString();
            if(!s.contentEquals(live.getText()))live.setText(s);
        }
    }
}
