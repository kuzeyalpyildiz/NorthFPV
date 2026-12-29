package studio.north.fpv;

import java.util.*;
public final class ChannelTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Random rng=new Random(33);
        for(int pass=0;pass<500;pass++){
            SwitchBank b=new SwitchBank();
            List<Integer> ids=new ArrayList<>();
            for(int k=0;k<64;k++)ids.add(k);
            Collections.shuffle(ids,rng);
            float[] mid=new float[64],hi=new float[4],lo=new float[4];
            int[] map=new int[4];
            for(int k=0;k<4;k++){
                int a=ids.get(k);
                mid[a]=rng.nextFloat()*.2f-.1f;
                int sign=rng.nextBoolean()?1:-1;
                hi[k]=mid[a]+sign*(.15f+rng.nextFloat()*.7f);
                lo[k]=mid[a]-sign*(.15f+rng.nextFloat()*.7f);
                b.axis(a,hi[k]);map[k]=RadioChannels.detect(b,mid,map,k);
                check(map[k]==a);
                check(RadioChannels.normalized(k,hi[k],mid[a],hi[k],lo[k])==1);
                check(RadioChannels.normalized(k,lo[k],mid[a],hi[k],lo[k])==(k==0?0:-1));
                check(RadioChannels.normalized(k,mid[a],mid[a],hi[k],lo[k])==(k==0?.5f:0));
            }
            check(RadioChannels.valid(map,mid,hi,lo,b.seen));
            b.seen[map[3]]=false;check(!RadioChannels.valid(map,mid,hi,lo,b.seen));
            b.seen[map[3]]=true;map[3]=map[2];check(!RadioChannels.valid(map,mid,hi,lo,b.seen));
        }
        SwitchBank b=new SwitchBank();
        b.axis(0,1);b.axis(1,.97f);
        check(RadioChannels.detect(b,new float[64],new int[4],0)==-2);
        b.axis(1,Float.NaN);check(b.values[1]==.97f);
        int key=RadioChannels.rawButton(767);
        b.capture(0);b.key(key,true);b.key(key,false);b.capture(1);
        check(b.learn(4)==null);b.actions[4][0]=9;
        List<Integer> events=new ArrayList<>();
        b.key(key,true);b.update(0,events::add);b.update(80,events::add);
        check(events.equals(Arrays.asList(9)));b.releaseButtons();check(b.index(4)==0);
        b.axis(20,-.2f);b.capture(0);b.axis(20,.2f);b.capture(1);check(b.learn(5)==null);
        b.actions[5][0]=3;b.axis(20,-.001f);b.update(100,events::add);
        b.axis(20,.001f);b.update(110,events::add);check(events.size()==1);
        b.axis(20,-.2f);b.update(120,events::add);b.axis(20,.2f);b.update(130,events::add);
        check(events.equals(Arrays.asList(9,3)));
        System.out.println("PASS 500 shuffled stick layouts, asymmetric ranges, missing and duplicate axes, ambiguous input, short HID pulses and midpoint jitter");
    }
}
