package studio.north.fpv;
import static java.lang.Math.*;
import java.util.*;

/** Deterministic terrain. Ground queries use the same triangles as the near mesh. */
final class Atlas implements Dynamics.Surface {
    static final String[] NAMES={"Alpine Lake","Copper Narrows","Eastport","Glass District","Foundry 09","Highline","Spiral Park","Floodgate"};
    static final String[] TAGS={"Mountain airstrip","River canyon","Container terminal","City towers","Steel mill   /   Truss gaps","Construction   /   Shaft dives","Parking decks   /   Helix","Spillway   /   Tunnel runs"};
    static final int SIDE=192,GAP=6,HALF=96;
    static final double SEA=-3;
    final int id;
    final int seed;
    static final boolean nativeMaps=loadWorld();
    private static boolean loadWorld(){
        try{
            if("Dalvik".equals(System.getProperty("java.vm.name")))System.loadLibrary("northmap");
            else System.load(new java.io.File(System.mapLibraryName("northmap")).getAbsolutePath());
            return cell(1,4,8)!=cell(2,4,8);
        }catch(UnsatisfiedLinkError ex){System.err.println(ex);return false;}
    }
    private static native double sample(int seed,int kind,double x,double z);
    private static native int cell(int seed,int x,int z);
    Atlas(int id){this(id,0);}
    Atlas(int id,int seed){this.id=id;this.seed=nativeMaps?seed:0;}
    static int randomSeed(int last){
        if(!nativeMaps)return 0;
        long t=System.nanoTime();
        int n=1+(cell(last+1,(int)t,(int)(t>>>32))>>>1)%999999;
        return n==last?n%999999+1:n;
    }
    int tile(int x,int z){return seed==0?hash(x,z):cell(seed,x,z);}
    double vary(int x,int z){return (tile(x,z)>>>1)/2147483648.;}
    double field(double x,double z){return seed==0?noise(x,z):sample(seed,4,x,z);}
    static long key(int a,int b){return ((long)a<<32)^(b&0xffffffffL);}
    static int sector(double x){return (int)floor((x+HALF)/SIDE);}
    static int hash(int x,int z){
        int n=x*73856093^z*19349663;
        n=(n^(n>>>16))*0x7feb352d;n=(n^(n>>>15))*0x846ca68b;return n^(n>>>16);
    }
    static double rand(int x,int z){return (hash(x,z)>>>1)/2147483648.;}
    static double smooth(double x){x=max(0,min(1,x));return x*x*(3-2*x);}
    static double lerp(double x,double y,double a){return x+(y-x)*a;}
    static double noise(double x,double z){
        int a=(int)floor(x),b=(int)floor(z);double u=smooth(x-a),v=smooth(z-b);
        return lerp(lerp(rand(a,b),rand(a+1,b),u),lerp(rand(a,b+1),rand(a+1,b+1),u),v);
    }
    static double mod(double x,double period){return x-period*floor(x/period);}
    static double river(double z){return 19+63*sin(.0051*z)+23*sin(z*.011)+13*(noise(.07*z,8)-.5);}
    double height(double x,double z){
        if(id>=3)return 0;
        if(seed!=0)return sample(seed,id,x,z);
        if(id==2){
            double channel=abs(mod(x-177+24*sin(.002*z)+576,1152)-576)-108;
            double inlet=abs(mod(z+298,768)-384)-23;
            double quay=min(channel,max(inlet,abs(mod(x+46,1152)-280)-196));
            return quay<2?max(-14,2.4*(quay-2)):0;
        }
        if(id==1){
            double d=abs(x-river(z));
            double bed=max(-10,min(1.5,(d-12)*.68));
            double shoulder=12*noise(x/65,z/74)+4*noise(x/19,z/19);
            double cut=d-54-43*noise(z/95,4)+20*noise(x/50,z/65);
            double plateau=smooth(cut/36)*(48+108*noise(x/234,z/220)+18*noise(x/26,z/28));
            double mesa=122*smooth((noise(x/190+27,z/175)-.48)/.26)*smooth((d-36)/46);
            double h=bed+smooth((d-13)/27)*shoulder+plateau+mesa;
            h+=smooth((h-14)/30)*(2.8*sin(h*.33)+1.6*sin(h*.69));
            return h*smooth((hypot(x,z)-12)/19);
        }
        double bend=176+116*sin(z/316)+80*(noise(32,z/240)-.5);
        double edge=abs(x-bend)-(93+27*noise(z*.013,19));
        double hill=noise(x/355,z/363)*.58+noise(x/176+6,z/180)*.25+noise(x/87,z/83)*.12+noise(x/36,z/42)*.05;
        double scale=smooth((abs(x-bend)-180)/390);
        double mount=max(0,hill-.16)*scale*(410+190*noise(x/600,z/600));
        double shore=max(-43,min(0,edge*.49));
        double base=shore+smooth(edge/95)*(hill*45+6*noise(x/24,z/24)+mount);
        double flat=max(abs(x)-66,abs(z+45)-142);
        return base*smooth(flat/60);
    }
    private int cellX=Integer.MIN_VALUE,cellZ=Integer.MIN_VALUE;
    private double a,b,c,d;
    double terrain(double x,double z){
        int i=(int)floor(x/GAP),j=(int)floor(z/GAP);
        if(cellX!=i||cellZ!=j){
            cellX=i;cellZ=j;double l=i*(double)GAP,f=j*(double)GAP;
            a=height(l,f);b=height(l+GAP,f);c=height(l,f+GAP);d=height(l+GAP,f+GAP);
        }
        double u=x/GAP-i,v=z/GAP-j;
        return u+v<1?a*(1-u-v)+b*u+c*v:d*(u+v-1)+b*(1-v)+c*(1-u);
    }
    public double ground(double x,double z){return max(SEA,terrain(x,z));}
    public boolean water(double x,double z){return terrain(x,z)<=SEA;}
    static class Body {
        final double x,y,z,rx,ry,rz;
        final boolean top;
        Body(double x,double y,double z,double w,double h,double l,boolean land){
            this.x=x;this.y=y;this.z=z;rx=w*.5;ry=h*.5;rz=l*.5;top=land;
        }
        boolean near(double east,double south,double r){return abs(east-x)<rx+r&&abs(south-z)<rz+r;}
        boolean hit(double px,double py,double pz){
            return abs(py-y)<ry+.126&&near(px,pz,.13);
        }
        double floor(double px,double pz){
            return top&&near(px,pz,.012)?y+ry:Double.NEGATIVE_INFINITY;
        }
    }
    /** A rotated solid shares its orthonormal basis with the mesh builder. */
    static final class Beam extends Body {
        final double ux,uy,uz,vx,vy,vz,wx,wz,bx,bz;
        Beam(double x,double y,double z,double w,double h,double l,double yaw,double incline){
            super(x,y,z,w,h,l,true);
            double a=cos(yaw),b=sin(yaw),c=cos(incline),d=sin(incline);
            ux=a*c;uy=d;uz=b*c;vx=-a*d;vy=c;vz=-b*d;wx=-b;wz=a;
            bx=abs(ux)*rx+abs(vx)*ry+abs(wx)*rz;
            bz=abs(uz)*rx+abs(vz)*ry+abs(wz)*rz;
        }
        @Override boolean near(double px,double pz,double r){
            return abs(px-x)<bx+r&&abs(pz-z)<bz+r;
        }
        @Override boolean hit(double px,double py,double pz){
            double dx=px-x,dy=py-y,dz=pz-z;
            return abs(dx*wx+dz*wz)<rz+.13 && abs(dx*ux+dy*uy+dz*uz)<rx+.13
                    && abs(dx*vx+dy*vy+dz*vz)<ry+.13;
        }
        @Override double floor(double px,double pz){
            double dx=px-x,dz=pz-z;
            if(abs(dx*wx+dz*wz)>rz+.001)return Double.NEGATIVE_INFINITY;
            double along=dx*wz-dz*wx;
            double v=along*vy,u=-along*uy;
            double lo=Double.NEGATIVE_INFINITY,hi=Double.POSITIVE_INFINITY;
            if(abs(uy)<1e-8){if(abs(v)>rx)return lo;}
            else{
                double r=rx/abs(uy),k=-v/uy;
                lo=k-r;hi=k+r;
            }
            if(abs(vy)<1e-8){if(abs(u)>ry)return Double.NEGATIVE_INFINITY;}
            else{
                double r=ry/abs(vy),k=-u/vy;
                lo=max(lo,k-r);hi=min(hi,k+r);
            }
            return hi>=lo?y+hi:Double.NEGATIVE_INFINITY;
        }
        void draw(Mesh m,double ox,double oz,int col,int mat){
            double x0=x-ox,y0=y,z0=z-oz;
            for(int side=-1;side<=1;side+=2){
                m.quad(col,mat,x0+side*(rz*wx-rx*ux)-ry*vx,y0-side*rx*uy-ry*vy,z0+side*(rz*wz-rx*uz)-ry*vz,
                    side*2*rx*ux,side*2*rx*uy,side*2*rx*uz,2*ry*vx,2*ry*vy,2*ry*vz);
                m.quad(col,mat,x0+side*(rx*ux+rz*wx)-ry*vx,y0+side*rx*uy-ry*vy,z0+side*(rx*uz+rz*wz)-ry*vz,
                    -side*2*rz*wx,0,-side*2*rz*wz,2*ry*vx,2*ry*vy,2*ry*vz);
                m.quad(col,mat,x0+side*(ry*vx+rz*wx)-rx*ux,y0+side*ry*vy-rx*uy,z0+side*(ry*vz+rz*wz)-rx*uz,
                    2*rx*ux,2*rx*uy,2*rx*uz,-side*2*rz*wx,0,-side*2*rz*wz);
            }
        }
    }
    private final LinkedHashMap<Long,ArrayList<Body>> objects=new LinkedHashMap<Long,ArrayList<Body>>(24,.75f,true){
        private static final long serialVersionUID=1L;
        @Override protected boolean removeEldestEntry(Map.Entry<Long,ArrayList<Body>> e){return size()>25;}
    };
    private final ArrayList<Body> neighbors=new ArrayList<>();
    private final ArrayList<Body> local=new ArrayList<>();
    private double sampleX=Double.POSITIVE_INFINITY,sampleZ;
    private int hereX=Integer.MIN_VALUE,hereZ=Integer.MIN_VALUE;
    private void nearby(double x,double z){
        int i=sector(x),j=sector(z);if(i==hereX&&j==hereZ)return;
        hereX=i;hereZ=j;neighbors.clear();
        for(int off=-1;off<=1;off++)for(int k=-1;k<=1;k++){
            int u=i+off,v=j+k;long key=key(u,v);ArrayList<Body> list=objects.get(key);
            if(list==null){
                list=new ArrayList<>();
                new Scenery(this,u,v,null,list,0).objects();
                objects.put(key,list);
            }
            neighbors.addAll(list);
        }
    }
    // Broad phase. Cache a square around the vehicle, including long spans crossing it.
    private void candidates(double x,double z){
        if(abs(x-sampleX)<12&&abs(z-sampleZ)<12)return;
        nearby(x,z);sampleX=x;sampleZ=z;local.clear();
        for(int i=0;i<neighbors.size();i++){
            Body b=neighbors.get(i);if(b.near(x,z,13))local.add(b);
        }
    }
    public double support(double x,double y,double z){
        double h=ground(x,z);
        candidates(x,z);
        for(int i=0;i<local.size();i++){
            double top=local.get(i).floor(x,z);
            if(top>h&&y>=top+.08)h=top;
        }
        return h;
    }
    public boolean strike(double x,double y,double z){
        candidates(x,z);
        for(int i=0;i<local.size();i++){
            Body b=local.get(i);
            if(b.hit(x,y,z))return true;
        }
        return false;
    }
}
