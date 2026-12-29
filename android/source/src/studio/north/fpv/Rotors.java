package studio.north.fpv;
import android.media.*;
import static java.lang.Math.*;

/** Stream blade-pass harmonics and filtered wind noise from the four live motor speeds. */
final class Rotors implements Runnable {
    private volatile float gain,air,a,b,c,d;
    private volatile boolean done;
    private Thread thread;
    void tick(Dynamics f){
        if(f.volume==0){mute();return;}
        float blade=f.race?960:f.hover?310:f.build!=null&&f.build.type==1?1370:720;
        a=(float)f.rpm[0]*blade;b=(float)f.rpm[1]*blade*1.013f;
        c=(float)f.rpm[2]*blade*1.006f;d=(float)f.rpm[3]*blade*.99f;
        air=(float)min(1,f.airSpeed/32);gain=f.volume/100f;
        if(thread==null){thread=new Thread(this,"Rotor audio");thread.setDaemon(true);thread.start();}
    }
    void mute(){gain=0;}
    void close(){done=true;mute();}
    public void run(){
        AudioTrack out=null;
        try{
            int hz=24000,n=480;
            int size=max(n*6,AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT));
            out=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setSampleRate(hz).build()).setBufferSizeInBytes(size).build();
            short[] buf=new short[n];double[] phase=new double[4],hzNow=new double[4],target=new double[4];
            int seed=713;double noise=0,vol=0;boolean playing=false;
            while(!done){
                if(gain==0&&vol<.001){
                    if(playing){out.pause();out.flush();playing=false;}
                    Thread.sleep(38);continue;
                }
                if(!playing){out.play();playing=true;}
                target[0]=a;target[1]=b;target[2]=c;target[3]=d;
                for(int i=0;i<n;i++){
                    double v=0;
                    for(int k=0;k<4;k++){
                        hzNow[k]+=(target[k]-hzNow[k])*.008;
                        double t=phase[k]+=hzNow[k]*2*PI/hz;
                        if(t>2*PI)phase[k]-=2*PI;
                        double blade=sin(t);
                        v+=(blade+.35*sin(2*t)+.18*sin(3*t))*min(1,hzNow[k]/320);
                    }
                    seed=seed*1664525+1013904223;noise=.76*noise+.24*(seed/2147483648.);
                    vol+=.009*(gain-vol);
                    buf[i]=(short)(vol*(3450*v+noise*(10000*air+1000*min(1,hzNow[0]/100))));
                }
                if(out.write(buf,0,n)<0)break;
            }
        }catch(Exception ex){android.util.Log.w("NorthFPV","Audio unavailable",ex);}
        finally{if(out!=null)out.release();}
    }
}
