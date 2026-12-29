package studio.north.fpv;
import java.util.*;
public final class SwitchBankTest {
    static SwitchBank bank=new SwitchBank();
    static List<Integer> fired=new ArrayList<>();
    static long time;
    static void check(boolean actual){if(!actual)throw new AssertionError("unexpected signal "+fired);}
    static void visit(int ms){time+=ms;bank.update(time,fired::add);}
    static void expect(Integer... actions){
        check(fired.equals(Arrays.asList(actions)));fired.clear();
    }
    static void put(int row,int pos){
        if(row<4)bank.axis(4+row,(row%2==0?1:-1)*(pos-1));
        else bank.key(188+row,pos==1);
    }
    public static void main(String[] args){
        for(int i=0;i<4;i++){
            bank.reserved[i]=true;bank.axis(i,0);
        }
        for(int row=0;row<6;row++){
            for(int p=0;p<SwitchBank.count(row);p++){
                put(row,p);bank.axis(0,p-1);bank.capture(p);
            }
            check(bank.learn(row)==null);
            for(int p=0;p<(row<4?3:1);p++)bank.actions[row][p]=row<4?1+3*row+p:row+9;
            put(row,0);
        }
        check(bank.manualArm());
        String saved=bank.encode();bank=new SwitchBank();bank.load(saved);check(bank.encode().equals(saved));
        for(int row=0;row<6;row++)put(row,0);
        visit(1);visit(100);expect();
        for(int row=0;row<4;row++){
            put(row,1);visit(1);visit(80);expect(2+3*row);
            put(row,2);visit(1);visit(80);visit(500);expect(3+3*row);
            put(row,1);visit(2);put(row,0);visit(15);visit(80);expect(1+3*row);
        }
        for(int row=4;row<6;row++){
            put(row,1);visit(1);visit(5);visit(400);put(row,0);visit(1);expect(row+9);
            put(row,1);visit(1);put(row,0);visit(1);expect(row+9);
        }
        bank=new SwitchBank();
        for(int i=0;i<3;i++){
            bank.key(190,i==0);bank.key(191,i==2);bank.capture(i);
        }
        check(bank.learn(0)==null);
        check(bank.learn(1)!=null);
        bank.actions[0][1]=16;bank.actions[0][0]=9;
        bank.key(191,false);visit(1);bank.key(190,true);visit(10);visit(99);expect(9);
        bank.key(190,false);visit(10);visit(90);expect(16);
        bank.axis(10,1);bank.capture(0);bank.axis(10,-1);bank.capture(1);check(bank.learn(4)==null);
        bank.actions[4][0]=10;bank.axis(10,1);visit(1);bank.axis(10,-1);visit(1);visit(400);expect(10);
        bank=new SwitchBank();
        bank.reserved[0]=true;
        for(int i=0;i<3;i++){bank.axis(0,i-1);bank.capture(i);}
        check(bank.learn(0)!=null);
        for(int i=0;i<3;i++){bank.key(190,i==2);bank.capture(i);}
        check(bank.learn(0)!=null);
        System.out.println("PASS 14 assignments, reversed axes, digital detents, fast flicks, button repeat, analog push, save/restore and conflicts");
    }
}
