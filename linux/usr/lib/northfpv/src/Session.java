package studio.north.fpv;

import static java.lang.Math.*;

/** Per-pilot input profiles ahead of aircraft rate and expo. Units are percentages. */
final class Session {
    static final String[] SKY={"Clear","Golden hour","Fog","Overcast","Rain","Snow"};
    static final String[] CHANNEL={"Throttle","Yaw","Pitch","Roll"};
    static final String[] PROFILE={"Pilot 1","Pilot 2","Pilot 3"};
    static final int[] MIN={0,0,35,0},MAX={20,85,150,1};
    final int[][][] curves=new int[3][4][4];
    final float[] out=new float[4];
    int seed,weather,pilot;
    // Vertical and horizontal channels for left and right touch pads.
    static final int[][] LAYOUT={{2,1,0,3},{0,1,2,3},{2,3,0,1},{0,3,2,1}};
    static final int[] DEFAULT_KEYS={'W','S','A','D',265,264,263,262,'C','V','R','B','H','M',266,267};
    final int[] keys=DEFAULT_KEYS.clone();
    int layout,reach,opacity;
    void resetLayout(){layout=reach=opacity=1;System.arraycopy(DEFAULT_KEYS,0,keys,0,keys.length);}
    boolean bind(int slot,int code){
        if(!(code>=65&&code<=90||code>=48&&code<=57||code>=262&&code<=267))return false;
        for(int j=0;j<keys.length;j++)if(keys[j]==code){keys[j]=keys[slot];break;}
        keys[slot]=code;return true;
    }
    Session(){load((k,d)->d);}
    void reset(int i){int[] v=curves[pilot][i];v[0]=i==0?0:3;v[1]=0;v[2]=100;v[3]=0;}
    void load(Dynamics.Build.Read r){
        layout=max(0,min(3,r.get("layout3",1)));
        reach=max(0,min(2,r.get("reach3",1)));
        opacity=max(0,min(2,r.get("opacity3",1)));
        for(int j=0;j<keys.length;j++)bind(j,r.get("key3."+j,DEFAULT_KEYS[j]));
        seed=Atlas.nativeMaps?max(0,min(999999,r.get("seed3",0))):0;
        weather=max(0,min(5,r.get("weather3",0)));
        for(pilot=0;pilot<3;pilot++)for(int i=0;i<4;i++){
            reset(i);int[] v=curves[pilot][i];
            for(int j=0;j<4;j++)v[j]=max(MIN[j],min(MAX[j],r.get("curve3."+pilot+i+j,v[j])));
        }
        pilot=max(0,min(2,r.get("pilot3",0)));
    }
    void save(Dynamics.Build.Write w){
        w.put("layout3",layout);w.put("reach3",reach);w.put("opacity3",opacity);
        for(int j=0;j<keys.length;j++)w.put("key3."+j,keys[j]);
        w.put("seed3",seed);w.put("weather3",weather);w.put("pilot3",pilot);
        for(int p=0;p<3;p++)for(int i=0;i<4;i++)for(int j=0;j<4;j++)
            w.put("curve3."+p+i+j,curves[p][i][j]);
    }
    float channel(int i,float raw,boolean hover,boolean radio){
        int[] v=curves[pilot][i];
        boolean oneWay=i==0&&!hover;
        float x=i==0&&hover?2*raw-1:raw;
        if(v[3]!=0&&(i!=0||radio))x=oneWay?1-x:-x;
        float a=max(0,min(1,(abs(x)*100-v[0])/(100-v[0])));
        float value=min(1,a*(1+(a*a-1)*v[1]*.01f)*v[2]*.01f);
        if(x<0)value=-value;
        return i==0&&hover?(value+1)*.5f:value;
    }
    float[] apply(float[] raw,boolean hover,boolean radio){
        for(int i=0;i<4;i++)out[i]=channel(i,raw[i],hover,radio);
        return out;
    }
}
