package studio.north.fpv;
import java.util.*;
public class BleTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args){
   SwitchBank b=new SwitchBank();
   b.actions[4][0]=8;
   b.actions[0]=new int[]{10,11,12};b.actions[1]=new int[]{4,0,5};
   check(b.tx12Ble()!=null);
   b.axis(11,-1);b.axis(14,-1);b.axis(19,-1);
   b.reserved[11]=true;check(b.tx12Ble()!=null);b.reserved[11]=false;
   b.bindings[2]=SwitchBank.Binding.parse("11,-1,1",2);
   check(b.tx12Ble()!=null);b.bindings[2]=null;
   check(b.tx12Ble()==null);
   SwitchBank saved=new SwitchBank();saved.load(b.encode());
   check(saved.knobs[0].target==0&&saved.knobs[1].target==0);
   List<Integer> e=new ArrayList<>();
   b.axis(11,1);b.update(1,e::add);b.update(2,e::add);
   b.axis(11,-1);b.update(3,e::add);
   b.key(97,true);b.update(4,e::add);b.key(97,false);b.update(5,e::add);
   for(int i=0;i<3;i++){
     b.axis(14,i-1);b.axis(19,i-1);b.update(100+i*100,e::add);b.update(180+i*100,e::add);
     check(b.index(0)==i&&b.index(1)==i);
   }
   check(e.equals(Arrays.asList(3,8,11,12,5)));
   for(int j=0;j<2;j++){
     saved.key(98+j,true);check(saved.fraction(6+j)==1);
     saved.key(98+j,false);check(saved.fraction(6+j)==0);
   }
   System.out.println("PASS BLE preset, press-only SD and SA, SB/SC detents, digital knobs, conflicts and persistence");
 }
}
