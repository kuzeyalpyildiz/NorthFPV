package studio.north.fpv;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.RenderProcessGoneDetail;
import android.widget.FrameLayout;
import android.widget.Button;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.os.SystemClock;
import android.os.Handler;
import java.util.Arrays;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MainActivity extends Activity implements InputManager.InputDeviceListener {
    final SwitchBank bank=new SwitchBank();
    private BindingsView editor;
    private String profile="tx12-default";
    private boolean stickReady,settling;
    private final Handler handler=new Handler(android.os.Looper.getMainLooper());
    private final Runnable settle=new Runnable(){public void run(){settling=false;evaluate();}};
    private WebView web;
    void persist(){
        getPreferences(0).edit().putString(profile,bank.encode()).apply();
        bank.rebase();
    }
    private void evaluate(){
        if(editor!=null){bank.rebase();editor.refresh();return;}
        if(paused||!canLearn()){bank.rebase();return;}
        if(bank.update(SystemClock.uptimeMillis(),this::perform)&&!settling){
            settling=true;handler.postDelayed(settle,SwitchBank.SETTLE+3);
        }
    }
    private void perform(int action){
        if(field!=null){field.action(action);return;}
        if(packet!=null)flush();
        send("window.radioAction&&radioAction("+action+")");
    }
    boolean canLearn(){return deviceId!=-1&&stickReady;}
    void reserveSticks(int[] ids){
        Arrays.fill(bank.reserved,false);
        stickReady=ids!=null&&ids.length==4;
        if(stickReady){
            for(int id:ids){
                if(id>=0&&id<64)bank.reserved[id]=true;
                else stickReady=false;
            }
        }
        bank.rebase();if(editor!=null)editor.overview();
    }
    void openBindings(){
        if(editor!=null)return;
        editor=new BindingsView(this);
        addContentView(editor,new ViewGroup.LayoutParams(-1,-1));
    }
    void closeBindings(){
        if(editor!=null){
            if(editor.getParent()!=null)((ViewGroup)editor.getParent()).removeView(editor);
            editor=null;
        }
        bank.rebase();immerse();
    }
    private void useProfile(String name){
        profile=name;bank.clearSignals();
        bank.load(getPreferences(0).getString(name,getPreferences(0).getString("tx12-default","")));
        stickReady=false;
        if(editor!=null)editor.overview();
    }
    private Field field;
    private Button fallback;
    private FrameLayout frame;
    private InputManager manager;
    private int deviceId = -1;
    private boolean loaded, scheduled, paused;
    private String packet;
    private final Map<Integer,InputDevice.MotionRange> axes = new LinkedHashMap<>();
    private String label;

    private void immerse(){
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        useProfile("tx12-default");
        manager=(InputManager)getSystemService(INPUT_SERVICE);
        manager.registerInputDeviceListener(this,null);
        immerse();
        if(getPreferences(0).getBoolean("lite",false))startField();
        else tryFull();
    }
    private void startField(){
        getPreferences(0).edit().putBoolean("lite",true).apply();
        closeBindings();reserveSticks(null);field=new Field(this);
        loaded=false;
        setContentView(field);
        if(web!=null){
            if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);
            web.destroy();web=null;
        }
        frame=null;fallback=null;
    }
    @SuppressLint("SetJavaScriptEnabled")
    void tryFull(){
        getPreferences(0).edit().putBoolean("lite",false).apply();
        closeBindings();reserveSticks(null);field=null;
        frame=new FrameLayout(this);
        web = new WebView(this);
        web.setBackgroundColor(0xff101b26);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.setLongClickable(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(web==v)startField();
                return true;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){return true;}
            @Override public void onPageFinished(WebView v,String url){loaded=true;flush();}
        });
        web.addJavascriptInterface(new ExitButton(),"NorthAndroid");
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1));
        fallback=new Button(this);
        fallback.setText("Open Lite practice field");
        fallback.setBackgroundColor(0xffc6fc43);
        fallback.setTextColor(0xff111e29);
        fallback.setAllCaps(false);
        fallback.setPadding(30,8,30,8);
        fallback.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){startField();}
        });
        FrameLayout.LayoutParams loc=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        loc.bottomMargin=38;
        frame.addView(fallback,loc);
        setContentView(frame);
        web.loadUrl("file:///android_asset/index.html");
    }
    public final class ExitButton {
        @JavascriptInterface public boolean manualArm(){return bank.manualArm();}
        @JavascriptInterface public void switches(){runOnUiThread(()->openBindings());}
        @JavascriptInterface public void sticks(String names){
            runOnUiThread(()->{
                if(web==null)return;
                String[] labels=names.split(",");
                int[] ids=new int[labels.length];
                for(int i=0;i<ids.length;i++)ids[i]=MotionEvent.axisFromString("AXIS_"+labels[i]);
                reserveSticks(ids);
            });
        }
        @JavascriptInterface public void started(){runOnUiThread(new Runnable(){
            @Override public void run(){if(fallback!=null)fallback.setVisibility(View.GONE);}
        });}
        @JavascriptInterface public void lite(){runOnUiThread(new Runnable(){
            @Override public void run(){if(field==null)startField();}
        });}
        @JavascriptInterface public void finishApp(){runOnUiThread(new Runnable(){
            @Override public void run(){finish();}
        });}
    }

    private void send(String js){
        if(loaded && web!=null)web.evaluateJavascript(js,null);
    }
    private void flush(){
        scheduled=false;
        if(!loaded||paused||packet==null)return;
        send(packet);
        packet=null;
    }
    // Collect every absolute joystick range once per device. Do not infer the axis order.
    private boolean select(InputDevice device) {
        if(device==null)return false;
        if(deviceId==device.getId()&&!axes.isEmpty())return true;
        if(deviceId!=-1)return false;
        axes.clear();
        for(InputDevice.MotionRange range:device.getMotionRanges()){
            if((range.getSource()&InputDevice.SOURCE_CLASS_JOYSTICK)==0)continue;
            int axis=range.getAxis();
            if(range.getRange()>0 && axis>=0 && axis<64)
                axes.put(axis,range);
        }
        if(axes.size()<4){axes.clear();return false;}
        deviceId=device.getId();
        label=JSONObject.quote(device.getName()+" ("+device.getVendorId()+"/"+device.getProductId()+")");
        useProfile("tx12-"+label);
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int code=event.getKeyCode();
        boolean game=KeyEvent.isGamepadButton(code)||code>=KeyEvent.KEYCODE_DPAD_UP&&code<=KeyEvent.KEYCODE_DPAD_CENTER;
        if(game&&event.getDeviceId()>=0&&select(event.getDevice())&&(event.getAction()==KeyEvent.ACTION_DOWN||event.getAction()==KeyEvent.ACTION_UP)){
            if(event.getRepeatCount()==0){
                bank.key(code,event.getAction()==KeyEvent.ACTION_DOWN);
                evaluate();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if((event.getSource()&InputDevice.SOURCE_CLASS_JOYSTICK)!=0 &&
           event.getActionMasked()==MotionEvent.ACTION_MOVE && select(event.getDevice())){
            // Process batched HID samples in order so a quick push on an analog channel is preserved.
            for(int h=0;h<event.getHistorySize();h++){
                for(InputDevice.MotionRange range:axes.values()){
                    int id=range.getAxis();
                    bank.axis(id,2f*(event.getHistoricalAxisValue(id,h)-range.getMin())/range.getRange()-1);
                }
                evaluate();
            }
            StringBuilder out=new StringBuilder("window.txInput&&txInput(").append(label).append(",{");
            for(InputDevice.MotionRange range:axes.values()){
                int id=range.getAxis();
                float value=2f*(event.getAxisValue(id)-range.getMin())/range.getRange()-1;
                bank.axis(id,value);
                if(field!=null){field.input(id,value);continue;}
                String axis=MotionEvent.axisToString(id).replace("AXIS_","");
                out.append(JSONObject.quote(axis)).append(':').append(Math.max(-1f,Math.min(1f,value))).append(',');
            }
            if(field!=null){field.packet();evaluate();return true;}
            packet=out.append("})").toString();evaluate();
            // Coalesce joystick reports to one update per display frame. Retain stationary throttle values.
            if(!scheduled && web!=null){
                scheduled=true;
                web.postOnAnimation(new Runnable(){@Override public void run(){flush();}});
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
    @Override public void onInputDeviceAdded(int id){}
    @Override public void onInputDeviceChanged(int id){if(id==deviceId)onInputDeviceRemoved(id);}
    @Override public void onInputDeviceRemoved(int id){
        if(id!=deviceId)return;
        packet=null;axes.clear();deviceId=-1;useProfile("tx12-default");if(field!=null)field.lost();send("window.txLost&&txLost()");
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)immerse();else send("window.sleepFlight&&sleepFlight()");
    }
    @Override public void onBackPressed(){
        if(editor!=null){if(!editor.back())closeBindings();return;}
        if(field!=null){field.back();return;}
        if(loaded)send("window.goBack&&goBack()");else finish();
    }
    @Override protected void onPause(){
        paused=true;send("window.sleepFlight&&sleepFlight()");
        if(web!=null)web.onPause();if(field!=null)field.suspend();super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();paused=false;if(web!=null)web.onResume();immerse();flush();
    }
    @Override protected void onDestroy(){
        handler.removeCallbacks(settle);manager.unregisterInputDeviceListener(this);
        loaded=false;if(web!=null){web.removeJavascriptInterface("NorthAndroid");web.destroy();web=null;}super.onDestroy();
    }
}
