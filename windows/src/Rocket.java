package studio.north.fpv;
import static java.lang.Math.*;

/** Original X-fin chase aircraft. Model space +Y is nose, +Z is dorsal. */
final class Rocket {
    static final int CARBON=0x172539, BLUE=0x176bba, ICE=0xe4eff7, LIME=0xccff33,
      DARK=0x080f19, METAL=0x6a8698, ORANGE=0xff511d;
    static final int[] coats={BLUE,0xf45322,0x12c7a4,0x9655ff,0xe4eff7,0xc5ff49};
    static final int[] trim={LIME,0xffc43b,0xeafffe,0xff66b6,0x31c6ff,0x101722};
    static void body(Mesh m,int paint){
        int BLUE=coats[paint],LIME=trim[paint];
        double[] y={-.34,-.315,-.21,-.19,-.15,-.14,.08,.105,.18,.21,.258,.28,.305,.315};
        double[] r={.024,.038,.059,.062,.067,.067,.067,.066,.057,.052,.049,.044,.034,.014};
        int[] col={DARK,METAL,CARBON,BLUE,LIME,CARBON,ICE,BLUE,LIME,CARBON,DARK,0x247996,0x80cfe0};
        for(int i=0;i<col.length;i++)m.prism(0,y[i],0,r[i],r[i+1],y[i+1]-y[i],24,col[i],0,0);
        m.prism(0,-.354,0,.02,.025,.013,16,ORANGE,0,0);
        for(int j=0;j<4;j++){
            double a=PI/4+j*PI/2,x=cos(a),z=sin(a);
            int base=m.count();
            m.box(.115,-.087,0,.17,.135,.014,BLUE,0);
            m.box(.117,-.13,0,.165,.022,.016,ICE,0);
            m.box(.116,-.151,0,.17,.012,.017,LIME,0);
            m.box(.116,-.028,0,.17,.027,.018,CARBON,0);
            m.box(.092,.009,0,.104,.052,.013,BLUE,0);
            m.box(.072,.042,0,.058,.035,.011,CARBON,0);
            m.box(.067,.002,0,.007,.164,.019,LIME,0);
            m.box(.066,-.093,0,.008,.04,.02,ICE,0);
            m.prism(.193,-.19,0,.016,.029,.062,12,CARBON,0,0);
            m.prism(.193,-.128,0,.029,.027,.116,12,BLUE,0,0);
            m.prism(.193,-.012,0,.027,.03,.017,12,LIME,0,0);
            m.prism(.193,.005,0,.03,.028,.033,12,DARK,0,0);
            m.prism(.193,.039,0,.014,.007,.027,12,METAL,0,0);
            m.prism(.193,-.193,0,.014,.016,.004,12,ORANGE,0,0);
            rotate(m,base,x,z,0);
        }
    }
    static void rotate(Mesh m,int start,double x,double z,double shift){
        for(int i=start;i<m.count();i++){
            int o=i*28;
            double a=m.buf.getFloat(o)-shift,b=m.buf.getFloat(o+8);
            m.buf.putFloat(o,(float)(a*x-b*z+shift));m.buf.putFloat(o+8,(float)(a*z+b*x));
            a=m.buf.get(o+12);b=m.buf.get(o+14);
            m.buf.put(o+12,(byte)(a*x-b*z));m.buf.put(o+14,(byte)(a*z+b*x));
        }
    }
    static void build(Mesh m,double phase,int paint){
        m.clear();body(m,paint);int LIME=trim[paint];
        for(int j=0;j<4;j++){
            int start=m.count();double a=PI/4+j*PI/2;
            for(int b=0;b<3;b++){
                double th=2*PI*b/3+phase*(j%2==0?1:-1)+j*.53;
                int k=m.count();
                m.box(.245,.044,0,.095,.003,.015,DARK,0);
                m.box(.298,.044,0,.012,.003,.014,LIME,0);
                rotate(m,k,cos(th),sin(th),.193);
            }
            rotate(m,start,cos(a),sin(a),0);
        }
    }
}
