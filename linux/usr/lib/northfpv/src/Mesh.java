package studio.north.fpv;
import java.nio.*;
import static java.lang.Math.*;
final class Mesh {
    static final int STRIDE=28;
    ByteBuffer buf=ByteBuffer.allocateDirect(512*1024).order(ByteOrder.nativeOrder());
    void clear(){buf.clear();}
    int count(){return buf.position()/STRIDE;}
    void room(){
        if(buf.remaining()<12*STRIDE){
            ByteBuffer next=ByteBuffer.allocateDirect(buf.capacity()*2).order(ByteOrder.nativeOrder());
            buf.flip();next.put(buf);buf=next;
        }
    }
    void v(double x,double y,double z,double nx,double ny,double nz,int c,int mat,double u,double w){
        buf.putFloat((float)x).putFloat((float)y).putFloat((float)z);
        buf.put((byte)(nx*127)).put((byte)(ny*127)).put((byte)(nz*127)).put((byte)0);
        buf.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)mat);
        buf.putFloat((float)u).putFloat((float)w);
    }
    void quad(int color,int mat,double x,double y,double z,double ax,double ay,double az,double bx,double by,double bz){
        room();
        double nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx;
        double k=1/max(.0001,sqrt(nx*nx+ny*ny+nz*nz));nx*=k;ny*=k;nz*=k;
        double u=sqrt(ax*ax+ay*ay+az*az),h=sqrt(bx*bx+by*by+bz*bz);
        if(mat==8||mat==11){u=1;h=1;}
        v(x,y,z,nx,ny,nz,color,mat,0,0);v(x+ax,y+ay,z+az,nx,ny,nz,color,mat,u,0);v(x+bx,y+by,z+bz,nx,ny,nz,color,mat,0,h);
        v(x+bx,y+by,z+bz,nx,ny,nz,color,mat,0,h);v(x+ax,y+ay,z+az,nx,ny,nz,color,mat,u,0);v(x+ax+bx,y+ay+by,z+az+bz,nx,ny,nz,color,mat,u,h);
    }
    void box(double x,double y,double z,double w,double h,double l,int col,int mat){
        double a=x-w*.5,b=y-h*.5,c=z-l*.5;
        quad(col,mat,a,b,c+l,w,0,0,0,h,0);quad(col,mat,a+w,b,c,-w,0,0,0,h,0);
        quad(col,mat,a+w,b,c+l,0,0,-l,0,h,0);quad(col,mat,a,b,c,0,0,l,0,h,0);
        int roof=mat==4||mat==9?0x797f85:col;
        quad(roof,mat==4||mat==9?10:mat,a,b+h,c+l,w,0,0,0,0,-l);
        quad(col,0,a,b,c,w,0,0,0,0,l);
    }
    void prism(double x,double y,double z,double r,double top,double h,int sides,int col,int mat,double shift){
        for(int i=0;i<sides;i++){
            double a=(i+shift)*2*PI/sides,b=(i+1+shift)*2*PI/sides;
            double cx=cos(a),cz=sin(a),dx=cos(b),dz=sin(b),push=(r-top)/h;
            double nx=cos(.5*(a+b)),nz=sin(.5*(a+b)),k=1/sqrt(1+push*push);nx*=k;nz*=k;
            room();
            v(x+r*cx,y,z+r*cz,nx,push*k,nz,col,mat,0,0);v(x+top*cx,y+h,z+top*cz,nx,push*k,nz,col,mat,0,h);v(x+r*dx,y,z+r*dz,nx,push*k,nz,col,mat,r,0);
            if(top>0){
                v(x+r*dx,y,z+r*dz,nx,push*k,nz,col,mat,r,0);v(x+top*cx,y+h,z+top*cz,nx,push*k,nz,col,mat,0,h);v(x+top*dx,y+h,z+top*dz,nx,push*k,nz,col,mat,r,h);
                v(x,y+h,z,0,1,0,col,mat,0,0);v(x+top*cx,y+h,z+top*cz,0,1,0,col,mat,top*cx,top*cz);v(x+top*dx,y+h,z+top*dz,0,1,0,col,mat,top*dx,top*dz);
            }
        }
    }
}
