package studio.north.fpv;

import android.app.Activity;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.os.SystemClock;
import android.os.Handler;
import java.util.Arrays;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

@SuppressWarnings("deprecation")
public final class MainActivity extends Activity implements InputManager.InputDeviceListener {
    final SwitchBank bank=new SwitchBank();
    private BindingsView editor;
    private String profile="tx12-default";
    private boolean stickReady,settling;
    private final Handler handler=new Handler(android.os.Looper.getMainLooper());
    private final Runnable settle=new Runnable(){public void run(){settling=false;evaluate();}};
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
        field.action(action);
    }
    String calibrationKey(){return "sticks-"+profile;}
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
        profile=name;lastButton="";bank.clearSignals();
        bank.load(getPreferences(0).getString(name,getPreferences(0).getString("tx12-default","")));
        stickReady=false;
        if(editor!=null)editor.overview();
    }
    private Field field;
    private InputManager manager;
    private int deviceId = -1;
    private boolean paused;
    private Landscape world;
    private final Map<Integer,InputDevice.MotionRange> axes = new LinkedHashMap<>();
    private String label;

    private void immerse(){
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        useProfile("tx12-default");
        manager=(InputManager)getSystemService(INPUT_SERVICE);
        manager.registerInputDeviceListener(this,null);
        immerse();
        FrameLayout frame=new FrameLayout(this);
        world=new Landscape(this);field=new Field(this,world);
        frame.addView(world,new FrameLayout.LayoutParams(-1,-1));
        frame.addView(field,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);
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
    String lastButton="";
    private int companion=-1;
    String radioName(){
        InputDevice device=InputDevice.getDevice(deviceId);
        return device==null?"Move your radio sticks to connect":device.getName();
    }
    // Some Bluetooth HID devices publish keys and axes as separate logical devices.
    private boolean buttonSource(InputDevice d){
        if(d==null)return false;
        if(deviceId<0)return select(d);
        if(d.getId()==deviceId||d.getId()==companion)return true;
        InputDevice main=InputDevice.getDevice(deviceId);
        if(main==null||companion!=-1||d.isVirtual())return false;
        if(!main.getDescriptor().equals(d.getDescriptor())&&
           !(main.getName().equalsIgnoreCase(d.getName())&&main.getVendorId()==d.getVendorId()&&main.getProductId()==d.getProductId()))return false;
        companion=d.getId();return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int code=event.getKeyCode();
        boolean game=KeyEvent.isGamepadButton(code)||code>=KeyEvent.KEYCODE_DPAD_UP&&code<=KeyEvent.KEYCODE_DPAD_CENTER;
        int scan=event.getScanCode();
        if(!game&&((scan>=256&&scan<=318)||(scan>=704&&scan<744))){
            code=scan>=704?390+scan-704:320+scan-256;game=true;
        }
        if(game&&event.getDeviceId()>=0&&buttonSource(event.getDevice())&&(event.getAction()==KeyEvent.ACTION_DOWN||event.getAction()==KeyEvent.ACTION_UP)){
            if(event.getRepeatCount()==0){
                boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
                bank.key(code,down);
                lastButton=BindingsView.keyName(code)+(down?" pressed":" released");
                evaluate();
            }
            return true;
        }
        if(editor!=null&&event.getDeviceId()==deviceId&&!game&&event.getRepeatCount()==0){
            lastButton="Unmapped "+KeyEvent.keyCodeToString(code)+" / scan "+scan+(event.getAction()==KeyEvent.ACTION_DOWN?" pressed":" released");
            editor.refresh();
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
                    float value=2f*(event.getHistoricalAxisValue(id,h)-range.getMin())/range.getRange()-1;
                    bank.axis(id,value);field.input(id,value);
                }
                field.packet();evaluate();
            }
            for(InputDevice.MotionRange range:axes.values()){
                int id=range.getAxis();
                float value=2f*(event.getAxisValue(id)-range.getMin())/range.getRange()-1;
                bank.axis(id,value);field.input(id,value);
            }
            field.packet();evaluate();return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
    @Override public void onInputDeviceAdded(int id){}
    @Override public void onInputDeviceChanged(int id){if(id==deviceId)onInputDeviceRemoved(id);}
    @Override public void onInputDeviceRemoved(int id){
        if(id!=deviceId&&id!=companion)return;
        companion=-1;lastButton="";
        axes.clear();deviceId=-1;useProfile("tx12-default");field.lost();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus)immerse();else if(field!=null)field.suspend();
    }
    @Override public void onBackPressed(){
        if(editor!=null){if(!editor.back())closeBindings();return;}
        field.back();
    }
    @Override protected void onPause(){
        paused=true;field.suspend();world.onPause();super.onPause();
    }
    @Override protected void onResume(){
        super.onResume();paused=false;world.onResume();world.requestRender();immerse();
    }
    @Override protected void onDestroy(){
        handler.removeCallbacks(settle);manager.unregisterInputDeviceListener(this);
        field.close();super.onDestroy();
    }
}
