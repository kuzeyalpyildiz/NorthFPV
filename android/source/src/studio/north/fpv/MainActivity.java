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
import android.util.Log;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MainActivity extends Activity implements InputManager.InputDeviceListener {
    private WebView web;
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
        manager=(InputManager)getSystemService(INPUT_SERVICE);
        manager.registerInputDeviceListener(this,null);
        immerse();
        if(getPreferences(0).getBoolean("lite",false))startField();
        else tryFull();
    }
    private void startField(){
        getPreferences(0).edit().putBoolean("lite",true).apply();
        field=new Field(this);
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
        field=null;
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
            if(range.getRange()>0 && axis!=MotionEvent.AXIS_HAT_X && axis!=MotionEvent.AXIS_HAT_Y)
                axes.put(axis,range);
        }
        if(axes.size()<4){axes.clear();return false;}
        deviceId=device.getId();
        label=JSONObject.quote(device.getName()+" ("+device.getVendorId()+"/"+device.getProductId()+")");
        return true;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if((event.getSource()&InputDevice.SOURCE_CLASS_JOYSTICK)!=0 &&
           event.getActionMasked()==MotionEvent.ACTION_MOVE && select(event.getDevice())){
            StringBuilder out=new StringBuilder("window.txInput&&txInput(").append(label).append(",{");
            for(InputDevice.MotionRange range:axes.values()){
                int id=range.getAxis();
                float value=2f*(event.getAxisValue(id)-range.getMin())/range.getRange()-1;
                if(field!=null){field.input(id,value);continue;}
                String axis=MotionEvent.axisToString(id).replace("AXIS_","");
                out.append(JSONObject.quote(axis)).append(':').append(Math.max(-1f,Math.min(1f,value))).append(',');
            }
            if(field!=null){field.packet();return true;}
            packet=out.append("})").toString();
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
        packet=null;axes.clear();deviceId=-1;if(field!=null)field.lost();send("window.txLost&&txLost()");
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)immerse();else send("window.sleepFlight&&sleepFlight()");
    }
    @Override public void onBackPressed(){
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
        manager.unregisterInputDeviceListener(this);
        loaded=false;if(web!=null){web.removeJavascriptInterface("NorthAndroid");web.destroy();web=null;}super.onDestroy();
    }
}
