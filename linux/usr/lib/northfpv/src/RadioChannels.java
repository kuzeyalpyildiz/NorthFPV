package studio.north.fpv;

import static java.lang.Math.*;

/** A channel number is local to a controller and its HID layout. */
final class RadioChannels {
    static boolean valid(int[] ids,float[] mid,float[] hi,float[] lo,boolean[] present){
        long mask=0;
        for(int i=0;i<4;i++){
            int n=ids[i];
            if(n<0||n>=64||!present[n]||(mask&(1L<<n))!=0)return false;
            mask|=1L<<n;
            float c=mid[n],a=hi[i],b=lo[i];
            if(!(abs(c)<=1&&abs(a)<=1&&abs(b)<=1&&abs(a-c)>=.12f&&abs(b-c)>=.12f&&(a-c)*(b-c)<0))return false;
        }
        return true;
    }
    static float normalized(int i,float value,float center,float hi,float lo){
        float d=value-center,a=hi-center,b=lo-center;
        float v=max(-1,min(1,d*a>=0?d/a:-d/b));
        return i==0?(v+1)*.5f:v;
    }
    // Refuse ambiguous moves instead of silently learning a second stick or switch.
    static int detect(SwitchBank bank,float[] mid,int[] map,int n){
        int best=-1;float largest=0,second=0;
        outer:for(int k=0;k<64;k++){
            if(!bank.seen[k])continue;
            for(int i=0;i<n;i++)if(map[i]==k)continue outer;
            float d=abs(bank.values[k]-mid[k]);
            if(d>largest){second=largest;largest=d;best=k;}else second=max(second,d);
        }
        return largest<.12f?-1:second>.80f*largest?-2:best;
    }
    static String error(int id){
        return id==-2?"Several axes moved. Move only the requested stick.":"Hold the requested stick at full travel.";
    }
    static int rawButton(int scan){
        if(scan>=256&&scan<=318)return 320+scan-256;
        if(scan>=704&&scan<744)return 390+scan-704;
        if(scan>=744&&scan<=767)return 430+scan-744;
        if(scan>=544&&scan<=547)return 454+scan-544;
        return -1;
    }
}
