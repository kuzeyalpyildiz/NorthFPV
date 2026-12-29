package studio.north.fpv;
import java.util.*;
public class RadioTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("Radio check failed");}
    public static void main(String[] args){
        SwitchBank b=new SwitchBank();
        List<Integer> events=new ArrayList<>();
        // Current TX12 example. Analog SD on CH5, three physical toggles on CH6..8.
        for(int i=0;i<4;i++)b.reserved[i]=true;
        for(int i=0;i<2;i++){
            b.axis(4,i*2-1);b.capture(i);
        }
        check(b.learn(5)==null);b.actions[5][0]=3;
        b.axis(4,-1);b.rebase();b.axis(4,1);b.update(1,events::add);b.update(4,events::add);
        b.axis(4,-1);b.update(9,events::add);
        check(events.equals(Arrays.asList(3)));
        for(int row=0;row<3;row++){
            for(int p=0;p<3;p++){b.axis(5+row,p-1);b.capture(p);}
            check(b.learn(row)==null);
        }
        b.capture(0);b.key(96,true);b.capture(1);check(b.learn(3,true)==null);
        b.actions[3][0]=4;b.actions[3][2]=5;
        b.key(96,false);b.rebase();b.key(96,true);b.update(100,events::add);b.update(179,events::add);
        check(events.equals(Arrays.asList(3,5))&&b.binary(3));
        b.capture(0);b.key(350,true);b.capture(1);check(b.learn(4)==null);
        // Continuous S1 with reversed endpoints and programmable response.
        b.axis(17,1);b.capture(0);b.axis(17,-1);b.capture(1);check(b.learn(6)==null);
        check(b.learn(7)!=null);b.axis(17,0);check(b.output(1,0)==-15);
        b.knobs[0].curve=50;b.knobs[0].invert=true;b.knobs[0].hi=40;
        check(b.output(1,0)==-35);
        b.capture(0);b.key(99,true);b.capture(1);check(b.learn(7)==null);
        check(b.output(2,0)==3);b.key(99,false);check(b.output(2,0)==1);
        SwitchBank c=new SwitchBank();c.load(b.encode());
        check(c.encode().equals(b.encode())&&c.binary(3));c.axis(17,0);check(c.output(1,0)==-35);
        c.reserved[17]=true;check(c.output(1,7)==7);
        c.clearSignals();check(c.output(1,9)==9);
        SwitchBank legacy=new SwitchBank();legacy.load("1/2/3/5,-1.0,0.0,1.0;");
        check(legacy.actions[0][2]==3&&legacy.bindings[0].axis==5&&legacy.knobs[0].target==1);
        System.out.println("PASS mixed BLE profile, binary SF, SD press, raw HID key, knobs, inversion, endpoints, sensitivity, legacy profiles");
    }
}
