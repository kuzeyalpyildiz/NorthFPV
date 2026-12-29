package studio.north.fpv;
public class NamedTest {
 static void state(SwitchBank b,int i,String expected){
  if(!expected.equals(b.liveState(i)))throw new AssertionError(SwitchBank.NAME[i]+" "+b.liveState(i));
 }
 public static void main(String[] args){
  for(boolean preset:new boolean[]{false,true}){
   SwitchBank b=new SwitchBank();b.axis(14,-1);b.axis(19,1);b.axis(11,-1);
   if(preset&&b.tx12Ble()!=null)throw new AssertionError();
   state(b,4,"Waiting");state(b,2,"Unmapped");state(b,3,"Unmapped");
   b.key(97,true);state(b,4,"Pressed");state(b,5,"Released");
   b.axis(11,1);b.key(97,false);state(b,4,"Released");state(b,5,"Pressed");
   state(b,0,"Up");state(b,1,"Down");b.axis(14,0);state(b,0,"Middle");state(b,1,"Down");
   b.axis(19,-1);state(b,1,"Up");state(b,0,"Middle");
   b.key(98,true);b.key(99,false);state(b,6,"On");state(b,7,"Off");
   b.key(98,false);b.key(99,true);state(b,6,"Off");state(b,7,"On");
   b.bindings[2]=SwitchBank.Binding.parse("20,-1,0,1",3);b.axis(20,0);state(b,2,"Middle");
   b.bindings[3]=SwitchBank.Binding.parse("21,-1,1",2);b.axis(21,1);state(b,3,"Down");
   b.clearSignals();state(b,6,"Waiting");
  }
  System.out.println("PASS named controls, isolated states, BLE preview, saved preset, learned SE and SF");
 }
}
