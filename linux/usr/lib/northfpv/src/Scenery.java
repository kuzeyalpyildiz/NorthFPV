package studio.north.fpv;
import java.util.ArrayList;
import static java.lang.Math.*;
import static studio.north.fpv.Atlas.*;

final class Scenery {
    final Atlas a;
    final int i,j,lod;
    final double ox,oz;
    final Mesh m;
    final ArrayList<Atlas.Body> hits;
    static final int WHITE=0xf9f6e9,RED=0xfe4a13,STEEL=0x435564,BLACK=0x212834,GOLD=0xffb221;
    static final int[] CONTAINERS={0x1b706b,0xcd3d1b,0x406e9d,0xc58628,0x933d32,0xd8d6c5};
    static final int[] GLASS={0x486685,0x63878c,0x294963,0x263c52,0x7897aa};
    int seed;
    Scenery(Atlas a,int i,int j,Mesh m,ArrayList<Atlas.Body> hits,int lod){
        this.a=a;this.i=i;this.j=j;this.m=m;this.hits=hits;this.lod=lod;ox=i*(double)SIDE;oz=j*(double)SIDE;
        seed=a.tile(i+913,j+47);
    }
    double next(){seed=seed*1664525+1013904223;return (seed>>>1)/2147483648.;}
    double h(double x,double z){return a.terrain(x+ox,z+oz);}
    void collision(double x,double y,double z,double w,double b,double l,boolean top){
        if(hits!=null)hits.add(new Body(x+ox,y,z+oz,w,b,l,top));
    }
    void solid(double x,double y,double z,double w,double b,double l,int col,int mat){
        collision(x,y,z,w,b,l,true);if(m!=null)m.box(x,y,z,w,b,l,col,mat);
    }
    void trim(double x,double y,double z,double w,double b,double l,int col){
        if(m!=null&&lod<2)m.box(x,y,z,w,b,l,col,0);
    }
    void paint(double x,double y,double z,double w,double l,int col,int mat){
        if(m!=null)m.quad(col,mat,x-w*.5,y,z+l*.5,w,0,0,0,0,-l);
    }
    void build(){terrain();objects();}
    private void terrain(){
        if(a.id>=3){paint(0,0,0,SIDE,SIDE,0x5b5d61,3);return;}
        int n=lod==0?32:lod==1?16:8;double s=SIDE/(double)n;
        double[][] grid=new double[n+3][n+3];
        boolean wet=false;
        for(int b=-1;b<=n+1;b++)for(int k=-1;k<=n+1;k++){
            double y=a.height(ox-HALF+k*s,oz-HALF+b*s);
            grid[b+1][k+1]=y;if(y<=SEA)wet=true;
        }
        if(wet)paint(0,SEA,0,SIDE,SIDE,a.id==1?0x458d85:a.id==2?0x124966:0x137d87,7);
        int type=a.id==0?1:a.id==1?2:10;
        for(int b=1;b<=n;b++)for(int k=1;k<=n;k++){
            m.room();
            point(grid,k,b,s,type);point(grid,k,b+1,s,type);point(grid,k+1,b,s,type);
            point(grid,k+1,b,s,type);point(grid,k,b+1,s,type);point(grid,k+1,b+1,s,type);
        }
        for(int k=1;k<=n;k++){
            double x=-HALF+(k-1)*s;
            for(int q=0;q<=1;q++){
                int b=1+q*n;double p=q*SIDE-HALF;
                int col=a.id==0?0x58734d:a.id==1?0xb77347:0x787971;
                m.quad(col,type,x,grid[b][k],p,s,grid[b][k+1]-grid[b][k],0,0,-60,0);
                m.quad(col,type,p,grid[k][b],x,0,grid[k+1][b]-grid[k][b],s,0,-60,0);
            }
        }
    }
    private void point(double[][] g,int k,int b,double s,int type){
        double x=-HALF+(k-1)*s,z=-HALF+(b-1)*s,y=g[b][k];
        double nx=g[b][k-1]-g[b][k+1],ny=2*s,nz=g[b-1][k]-g[b+1][k],inv=1/sqrt(nx*nx+ny*ny+nz*nz);
        int c=a.id==0?0x91a954:a.id==1?0xd89459:0x8d8e87;
        m.v(x,y,z,nx*inv,ny*inv,nz*inv,c,type,x,z);
    }
    void objects(){
        switch(a.id){case 0:alpine();break;case 1:canyon();break;case 2:port();break;case 3:city();break;default:new Freestyle(this).build();}
        if(i==0&&j==0)pad();
    }
    void pad(){
        double y=.062;
        paint(0,y,0,5.6,5.6,0x263c4b,0);
        for(int k=-1;k<=1;k+=2){
            paint(2.56*k,y+.008,0,.12,5.22,WHITE,0);paint(0,y+.008,k*2.56,5.22,.12,WHITE,0);
            paint(.84*k,y+.008,0,.44,3.2,0xccff45,0);
        }
        paint(0,y+.009,0,1.7,.42,0xccff45,0);
    }
    void tree(double x,double y,double z,double size,boolean pine){
        double r=size*(pine?.19:.34);
        collision(x,y+.3*size,z,.058*size,.68*size,.058*size,false);
        collision(x,y+.54*size,z,1.32*r,.55*size,1.32*r,false);
        if(m==null)return;
        int mat=pine?8:11,c=pine?(size>13?0x2b533c:0x375a35):(size>8?0x62772d:0x405b28);
        if(lod==0)m.prism(x,y-.3,z,size*.03,size*.018,size*.48,5,0x66523a,0,0);
        // Vary canopy silhouette, with additional crossed planes only in the near ring.
        double d=r*(1.12+.29*a.vary((int)(ox+x),(int)(oz+z)));
        if(lod==0){
            double q=.69*d;
            m.quad(c,mat,x-q,y-.29,z+q,2*q,0,-2*q,0,size*.96,0);
            m.quad(c,mat,x-q,y-.29,z-q,2*q,0,2*q,0,size*.98,0);
        }
        m.quad(c,mat,x-d,y-.3,z,2*d,0,0,0,size,0);
        m.quad(c,mat,x,y-.3,z+d,0,0,-2*d,0,size,0);
    }
    void bridge(double z,double y,double width,int color){
        solid(0,y,z,SIDE,1.3,width,0x9e9e97,10);
        paint(0,y+.66,z,SIDE,width-.6,0x464e56,3);
        for(int k=-1;k<=1;k+=2){
            solid(0,y+1,z+k*(width*.5-.19),SIDE,.77,.38,color,0);
            for(int s=-72;s<96;s+=48){
                double top=y-1,foot=min(top-3,h(s,z)-5);
                solid(s,(top+foot)/2,z+k*(width*.5-1.4),2.1,top-foot,1.7,0xa59f91,10);
                solid(s,top-.6,z+k*(width*.5-1.4),7.5,1.7,2.1,0x96988f,10);
            }
        }
        for(int x=-92;x<96;x+=8)paint(x,y+.685,z,3,.16,WHITE,0);
    }
    void alpine(){
        if(i==0&&j==0){
            paint(0,.018,0,12,192,0x52595d,3);
            for(int k=-1;k<=1;k+=2)paint(5.74*k,.031,0,.11,192,WHITE,0);
            for(int z=-90;z<96;z+=9)if(abs(z)>6)paint(0,.031,z,.24,3,WHITE,0);
            // Threshold bars and edge lights delineate the runway at low altitude.
            for(int k=-1;k<=1;k+=2){
                for(int w=1;w<=4;w++)paint(k*(.52+w*1.08),.037,-90,.59,9.7,WHITE,0);
                for(int z=-88;z<=93;z+=16){
                    solid(k*6.38,.145,z,.18,.29,.18,BLACK,0);
                    trim(k*6.38,.34,z,.22,.12,.22,0xffeb93);
                }
            }
            // Windsock by the hangars.
            solid(-18,4.3,-34,.12,8.6,.12,STEEL,0);
            for(int p=0;p<6;p++)trim(-18+.43*p,8.49-p*.108,-34,.48,.65-.07*p,.63-.06*p,p%2==0?RED:WHITE);
            for(int n=0;n<6;n++){
                double x=n<2?0:n==2?-6:n==3?-14:23,z=new int[]{-28,-57,-83,-8,16,-40}[n];
                int color=n<3?RED:0x008e92;
                for(int k=-1;k<=1;k+=2){
                    solid(x+k*4,2.85,z,.34,5.7,.44,color,0);
                    solid(x+k*4,.24,z,.95,.48,1.3,BLACK,0);
                    for(int p=1;p<=3;p++)trim(x+k*4,1.44*p,z,.36,.33,.46,WHITE);
                }
                solid(x,5.85,z,8.35,.5,.48,color,0);
                for(int k=-1;k<=1;k++)trim(x+k*.86,5.85,z,.34,.51,.49,WHITE);
            }
            for(int z=-65;z<=83;z+=58){
                for(int k=-1;k<=1;k+=2){
                    solid(-37+k*8,4.5,z,.44,9,24,0x7b8e92,6);
                    trim(-37+k*8,6.8,z,.53,.7,24,RED);
                    for(int j=-2;j<=2;j++){
                        trim(-37+k*8,4.4,z+j*5,.71,8.9,.31,STEEL);
                        trim(-37+k*8,5.2,z+j*5+1.34,.48,1.05,2.15,0x455969);
                    }
                }
                solid(-37,9.1,z,17.6,.48,25,0x475961,5);
                paint(-37,.02,z,17,25,0xadb1a6,10);
                for(int p=-7;p<=7;p+=3)trim(-37+p,9.4,z,1,.15,18,0x8aabb2);
            }
        }
        if(j==-1&&i==0)paint(0,.019,54,12,84,0x505960,3);
        if(j==-1&&i>=0&&i<3)bridge(23,24,10,WHITE);
        for(int p=0;p<156;p++){
            double x=187*(next()-.5),z=187*(next()-.5),size=6+14*next();
            double gx=ox+x,gz=oz+z;
            if(abs(gx)<55&&abs(gz+45)<151||abs(gz+169)<9&&gx> -96&&gx<485)continue;
            double y=h(x,z);
            if(y<-.7||y>193||a.field(gx/93,gz/87)<.24)continue;
            if(lod==2&&p%4!=0)continue;
            tree(x,y,z,size,true);
        }
        if(next()<.45&&i!=0){
            double y=h(0,0);if(y>1&&y<135){
                solid(0,y+1,0,13,9,9,0xb9ac92,9);
                solid(0,y+5.68,0,14,.7,10,0x754238,5);
            }
        }
    }
    void canyon(){
        if(Math.floorMod(j+1,4)==0&&abs(i)<3)bridge(42,45,11,0x773d2b);
        for(int p=0;p<82;p++){
            double x=(next()-.5)*186,z=(next()-.5)*186,size=.3+next()*2.7;
            double y=h(x,z);
            if(y<=SEA+.35||abs(ox+x)<12&&abs(oz+z)<20||abs(y-h(x+1,z))>1.3)continue;
            if(p%4==0){
                if(lod==0)tree(x,y,z,size*.92,false);
            }else if(lod==0||p%7==0){
                collision(x,y,z,size*1.36,size*1.16,size*1.36,false);
                if(m!=null)m.prism(x,y-size*.45,z,size,size*.54,size,6,0xb9784f,2,p*.27);
            }
        }
        for(int p=0;p<3;p++){
            double x=125*(next()-.5),z=125*(next()-.5),y=h(x,z),size=11+next()*23;
            if(y<30||abs(y-h(x+6,z))>7)continue;
            collision(x,y+.64*size,z,size*1.01,size*2.5,size*1.01,false);
            if(m!=null){
                m.prism(x,y-size*.52,z,size,size*.6,size*1.33,8,0xb86d48,2,.29);
                m.prism(x,y+size*.71,z,size*.625,size*.47,size*1.19,8,0xbc7955,2,.37);
            }
        }
    }
    void container(double x,double y,double z,int color){
        solid(x,y+1.33,z,2.48,2.66,12.1,color,6);
        if(lod==0&&m!=null){
            for(int side=-1;side<=1;side+=2){
                for(int k=-1;k<=1;k+=2)trim(x+.75*k,y+1.32,z+6.065*side,.045,2.48,.045,0xc3c9c4);
                trim(x+1.243*side,y+1.93,z+3,.025,.37,1.85,WHITE);
            }
        }
    }
    void crane(double x,double z){
        int color=0xc34a22;
        for(int k=-1;k<=1;k+=2){
            for(int l=-1;l<=1;l+=2){
                double px=x+k*11,pz=z+l*8;
                solid(px,17,pz,1.26,34,1.26,color,0);
                solid(px,1.55,pz,3.5,3.1,5.1,STEEL,5);
            }
            solid(x,33,z+8*k,26,1.8,1.56,color,0);
            solid(x+k*11,29,z,1.8,2.4,18,color,0);
            solid(x-5,45,z+3*k,1,21,1,color,0);
            solid(x+12,35,z+3*k,80,1.38,1.11,color,0);
            if(m!=null){
                for(int b=-1;b<=1;b+=2)m.quad(STEEL,0,x-5,55,z+3*k,.19,0,0,b*38+16,-19,0);
            }
        }
        solid(x-5,56,z,1.8,1.8,8,color,0);
        solid(x-18,37,z,14,5,8,0xcecebc,6);
        solid(x+3,32.1,z,4,4,5,0x547386,4);
        for(int k=-1;k<=1;k+=2)solid(x+28,26.25,z+1.8*k,.13,18,.13,BLACK,0);
        solid(x+28,17.2,z,2.8,1.6,6.2,GOLD,6);
    }
    void port(){
        if(h(0,0)<-2){
            double sx=-13;
            if(h(sx,0)<-7&&h(sx,-62)<-7&&h(sx,62)<-7){
                solid(sx,-.3,0,27,8,135,0x263844,5);
                solid(sx,4,0,26,.7,136,0xba6038,0);
                solid(sx,10,50,23,12,13,0xdfd9c8,9);
                solid(sx,17,50,24,2.4,14,WHITE,4);
                for(int k=-8;k<=8;k+=4)for(int p=-50;p<36;p+=14)
                    solid(sx+k,8,p,3.75,7.4,12,CONTAINERS[(int)(next()*6)],6);
            }
            return;
        }
        for(int k=-1;k<=1;k+=2)if(h(0,82*k)>-.4)paint(0,.02,82*k,192,.22,GOLD,0);
        if(h(34,0)>-.1&&h(54,0)>-.1&&(h(96,0)<-1||i==0))crane(32,-18);
        else if(h(30,0)>-.1){
            solid(36,8,0,38,16,111,0x848e93,6);
            solid(36,16,0,40,.65,113,0xc7c6b9,5);
            for(int k=-3;k<4;k++)trim(16.95,3,k*14,.26,6,8,STEEL);
        }
        for(int x=-81;x<=-13;x+=15){
            for(int z=-70;z<80;z+=18){
                int stack=(int)(next()*4);
                if(h(x,z)<-.1||h(x,z+7)<-.1||h(x,z-7)<-.1)continue;
                if(lod==0){
                    for(int k=-1;k<=1;k++)for(int p=0;p<stack;p++)
                        container(x+k*2.59,p*2.66,z,CONTAINERS[(int)(a.vary(i*43+x+k,j*32+z+p)*6)]);
                }else if(stack>0)solid(x,1.33*stack,z,7.7,stack*2.66,12,CONTAINERS[(int)(a.vary(i*43+x,j*32+z)*6)],6);
            }
        }
        for(int p=-84;p<96;p+=12)if(h(0,p)>-.1)paint(0,.028,p,.26,4,WHITE,0);
        if(lod==0){
            for(int x=-84;x<0;x+=15)for(int z=-70;z<80;z+=18){
                if(h(x,z)<-.1)continue;
                paint(x-.96,.037,z,.1,12.4,0xe1c471,0);
                paint(x+3,.037,z-6.3,8,.105,0xe1c471,0);
            }
            if(h(16,0)>-.1)for(int n=-75;n<75;n+=5)if(h(15,n)>-.1){
                paint(15,.032,n,.29,2.6,0xffc83b,0);
            }
        }
        if(h(7,-68)>-.1){
            solid(7,12,-68,.42,24,.42,STEEL,0);solid(7,24,-68,4,1.6,.8,WHITE,5);
        }
    }
    void city(){
        paint(0,.016,0,22,SIDE,0x454750,3);paint(0,.017,0,SIDE,22,0x454750,3);
        for(int k=-1;k<=1;k+=2){
            paint(.15*k,.026,0,.09,SIDE,GOLD,0);
            for(int z=-92;z<=92;z+=8)if(abs(z)>14){
                paint(k*5.1,.031,z,.15,3.55,WHITE,0);paint(z,.032,k*5.1,3.55,.15,WHITE,0);
            }
            for(int z=-7;z<=7;z+=2){
                paint(z,.036,12*k,1.2,3.3,WHITE,0);paint(12*k,.036,z,3.3,1.2,WHITE,0);
            }
        }
        for(int s=-1;s<=1;s+=2)for(int t=-1;t<=1;t+=2){
            double px=s*54,pz=t*54;
            double level=a.field((ox+px)/510+7,(oz+pz)/480);
            int floors=4+(int)(next()*next()*35+level*12);
            if(a.seed==0&&i==0&&j==0&&t<0)floors=s<0?24:35;
            double height=floors*3.35,w=30+next()*25,l=27+next()*29;
            int col=GLASS[(int)(next()*5)];
            // Plazas and occasional park blocks break up the street grid.
            paint(px,.043,pz,85,85,0x989995,10);
            boolean park=(i!=0||j!=0)&&a.vary(2*i+s,3*j+t)<.15;
            if(park){
                paint(px,.06,pz,70,70,0x5d7e3a,1);
                paint(px,.071,pz,6,70,0xcebd9d,10);paint(px,.072,pz,70,6,0xcebd9d,10);
                for(int n=0;n<26;n++){
                    double ax=a.vary(i*191+n,j)*60-30,az=a.vary(i,j*181+n)*60-30;
                    if(abs(ax)>5&&abs(az)>5)tree(px+ax,0,pz+az,9+a.vary(n,j)*8,false);
                }
                continue;
            }
            solid(px,3.8,pz,66,7.6,66,0x737576,9);
            solid(px,7.9,pz,67,.6,67,0xbec2bd,10);
            solid(px,height*.5+8,pz,w,height,l,col,floors>12?4:9);
            solid(px,height+8.4,pz,w+.5,.8,l+.5,0x9ba5ad,10);
            solid(px+2,height+11,pz,w*.5,5,l*.49,STEEL,5);
            if(lod<2){
                for(int n=0;n<3;n++)solid(px-7+n*5,height+9.7,pz-l*.37,3,2,3,0xc2c5c4,5);
                if(floors>22)solid(px,height+19,pz,.5,19,.5,WHITE,0);
                for(int k=-1;k<=1;k+=2){
                    for(int side=-1;side<=1;side+=2)trim(px+k*w*.49,8+height*.5,pz+side*l*.49,1.4,height,1.4,0xabb2b6);
                    if(k==1&&floors>17)trim(px,8+height*.48,pz,w+1,.68,l+1,0xc4c4bd);
                }
            }
            if(lod==0){
                // Roof parapets, air intake slats and lobby awnings.
                for(int side=-1;side<=1;side+=2){
                    trim(px,height+9,pz+side*l*.492,w,.74,.21,STEEL);
                    trim(px+side*w*.492,height+9,pz,.21,.74,l,STEEL);
                    trim(px,3.8,pz+side*33.8,18,.25,2.2,BLACK);
                    for(int band=1;band<=3;band++)trim(px+side*w*.253,height+9.3+band,pz,.12,.29,l*.46,BLACK);
                }
                for(int n=0;n<5;n++){
                    double q=t*(24+n*14);
                    tree(15.6*s,0,q,7+a.vary(n+i,j)*2,false);
                    if(a.vary(n*i+17,j+n)>.4){
                        int paint=CONTAINERS[(int)(a.vary(i+n*t,j*9+s)*6)];
                        solid(s*8.7,.68,q,2.13,.95,4.8,paint,0);
                        trim(s*8.7,1.75,q,1.89,.08,2.68,paint);
                        for(int edge=-1;edge<=1;edge+=2){
                            for(int end=-1;end<=1;end+=2)trim(s*8.7+edge*1.03,.37,q+end*1.58,.22,.67,.76,BLACK);
                            trim(s*8.7+edge*.68,.8,q+2.41*s,.51,.18,.04,RED);
                            trim(s*8.7+edge*.68,.8,q-2.41*s,.51,.18,.04,WHITE);
                        }
                        solid(s*8.7,1.42,q,1.88,.64,2.66,0x25303e,0);
                    }
                }
                for(int n=0;n<3;n++){
                    solid(13.8*s,4.9,(32+n*25)*t,.17,9.8,.17,STEEL,0);
                    trim(12.4*s,9.8,(32+n*25)*t,3,.19,.56,WHITE);
                }
            }
        }
    }
}
