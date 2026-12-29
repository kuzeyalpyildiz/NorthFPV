package studio.north.fpv;
import static java.lang.Math.*;
import static studio.north.fpv.Atlas.*;

/** Four continuous freestyle districts. Base coordinates are in metres from the launch pad.
 * Render and collision passes replay the same solids. Only flush markings lack colliders. */
final class Freestyle {
    static final int CEMENT=0xb2afa6,IVORY=0xeee9d9,BLUE=0x26688b,INK=0x212c38,
        STEEL=0x43535e,RUST=0x9d4425,RED=0xe24227,AMBER=0xffac17,CYAN=0x2fede3,MINT=0x16a7a2;
    static final int CONCRETE=12, METAL=13, LIGHT=14, STRIPE=15, BRICK=16;
    static final int[] SIDES={-1,1};
    static final String[] HIGH={"Stack","Roof","Top deck","Crest"};
    static final String[][] LINE={
        {"Thread the orange pipe under the catwalk.","Rise over the striped stack, dive and exit at its base.","Slalom through the four orange windows."},
        {"Weave between the cores under the skybridges.","Drop through the yellow shaft and exit at street level.","Alternate sides of the red scaffold braces."},
        {"Stay low into the well. Pick up the spiral on the far side.","Dive the open well and turn out through the bays.","Skim up the ramp under three low beams."},
        {"Fly low through the central outfall.","Pass under the lintel, then dive the intake and turn out.","Weave through three sluices, then split the bars."}
    };
    static final double[][] START={{-36,36,-35},{-22,84,-34},{0,24,-20},{0,46,-34}};
    static final double[][] PRO={{8,0,-4},{42,0,-8},{38,0,-5},{22,0,29}};
    static void launch(Dynamics f,int id,int launch){
        if(id<4||launch==0)return;
        double[] p=(launch==1?START:PRO)[id-4];f.platform(p[0],p[1],p[2]);
    }
    final Scenery s;
    final boolean detail;
    final Mesh m;
    Freestyle(Scenery tile){s=tile;m=s.m;detail=s.lod==0;}
    void box(double x,double y,double z,double w,double h,double d,int col,int mat){
        s.solid(x,y,z,w,h,d,col,mat);
    }
    void stone(double x,double y,double z,double w,double h,double d){
        box(x,y,z,w,h,d,CEMENT,CONCRETE);
    }
    void metal(double x,double y,double z,double w,double h,double d,int col){
        box(x,y,z,w,h,d,col,METAL);
    }
    void bar(double x,double y,double z,double w,double h,double d,double yaw,double tilt,int col,int mat){
        Beam b=new Beam(s.ox+x,y,s.oz+z,w,h,d,yaw,tilt);
        if(s.hits!=null)s.hits.add(b);
        if(m!=null)b.draw(m,s.ox,s.oz,col,mat);
    }
    void link(double x,double y,double z,double a,double b,double c,double thick,int col){
        double flat=hypot(a-x,c-z);
        bar((a+x)*.5,(b+y)*.5,(c+z)*.5,hypot(flat,b-y),thick,thick,
            atan2(c-z,a-x),atan2(b-y,flat),col,METAL);
    }
    void stripe(double x,double y,double z,double w,double d,int col){
        s.paint(x,y,z,w,d,col,0);
    }
    void lights(double x,double y,double z,double w,double h,double d,int col){
        box(x,y,z,w,h,d,col,LIGHT);
    }
    void arrows(double x,double y,double z,int col){
        if(m==null)return;
        for(int j=0;j<2;j++)for(int k:SIDES)
            m.quad(col,LIGHT,x,y,z+j*1.04,k*1.03,0,.62,0,0,.29);
    }
    void pad(){
        double[] p=START[s.a.id-4];double x=p[0],y=p[1]+.024,z=p[2];
        stripe(x,y,z,4.2,4.2,INK);
        for(int k:SIDES){
            stripe(x+1.97*k,y+.009,z,.12,4,AMBER);stripe(x,y+.009,z+1.97*k,4,.12,AMBER);
            stripe(x+.68*k,y+.01,z,.31,2.48,IVORY);
        }
        stripe(x,y+.011,z,1.4,.35,IVORY);
        arrows(0,.035,-7,AMBER);
    }
    // Segments of a hollow pipe facing along Z. The bore itself stays empty.
    void bore(double x,double y,double z,double r,double length,double skin,int col,int mat,int n){
        for(int j=0;j<n;j++){
            double a=2*PI*j/n;
            bar(x-(r+skin/2)*sin(a),y+(r+skin/2)*cos(a),z,2*(r+skin)*tan(PI/n),skin,length,0,a,col,mat);
        }
    }
    // Segments of a hollow vertical shaft. The opening starts at y0.
    void stack(double x,double z,double y0,double h,double r,double skin,int n,int col,int mat){
        for(int j=0;j<n;j++){
            double a=2*PI*j/n;
            bar(x-(r+skin/2)*sin(a),y0+h/2,z+(r+skin/2)*cos(a),2*(r+skin)*tan(PI/n),h,skin,a,0,col,mat);
        }
    }
    // Numerals on enamel fascia panels help pilots identify a floor at speed.
    static final int[] SEG={63,6,91,79,102,109,125,7,127,111};
    void sign(int number,double x,double y,double z,double scale,int color){
        metal(x,y,z,3.2*scale,2.66*scale,.2,INK);
        for(int i=0;i<2;i++){
            int bits=SEG[i==0?number/10:number%10];
            double center=x+(i==0?-.73:.73)*scale;
            for(int j=0;j<7;j++)if((bits&(1<<j))!=0){
                boolean wide=j==0||j==3||j==6;
                double dx=wide?0:(j==1||j==2?.53:-.53);
                double dy=j==0?1:j==3?-1:j==6?0:(j==1||j==5?.5:-.5);
                lights(center+dx*scale,y+dy*scale,z+.12,(wide?1.04:.15)*scale,(wide?.15:.94)*scale,.06,color);
            }
        }
    }
    void walk(double x,double y,double z,double width,double depth,int col){
        metal(x,y-.14,z,width,.28,depth,STEEL);
        for(int k:SIDES){
            double p=z+k*(depth/2-.07);
            metal(x,y+.96,p,width,.11,.11,col);
            for(double a=-width/2+.12;a<width/2;a+=3.5)metal(x+a,y+.48,p,.11,.96,.11,col);
        }
    }
    void build(){
        if(s.i!=0||s.j!=0){district();return;}
        switch(s.a.id){
            case 4:mill();break;
            case 5:highline();break;
            case 6:garage();break;
            case 7:dam();break;
        }
        pad();precision();yard();
    }
    void mill(){
        // Six open structural bays, alternating roof lights and an overhead travelling crane.
        stripe(0,.014,-47,50,61,0x948a78);
        for(int row=0;row<=6;row++){
            int z=-17-10*row;
            for(int x=-24;x<=24;x+=12){
                if(x==0)continue;
                metal(x,8,z,.68,16,.74,RUST);
                stone(x,.55,z,1.26,1.1,1.26);
                box(x,1.55,z,.72,.92,.78,AMBER,STRIPE);
            }
            metal(0,16,z,49,.48,.57,RUST);
            metal(0,12,z,49,.4,.47,RUST);
            for(int n=0;n<12;n++)link(-24+n*4,12+(n%2)*4,z,-20+n*4,16-(n%2)*4,z,.29,RUST);
            if(row==6)continue;
            for(int k:SIDES){
                metal(k*12,11,z-5,.42,.5,10,INK);
                box(24*k,10,z-5,.41,4,9.8,0xa15c42,BRICK);
                if(row%3!=1)box(24*k,2,z-5,.43,4,9.9,0xaf6440,BRICK);
                if(row%2==0)link(24*k,4,z,24*k,8,z-10,.28,STEEL);
            }
            for(int x=-24;x<24;x+=12){
                if((x==0||x==-12)&&(row==2||row==4))continue;
                bar(x+6,17.18,z-5,12.25,.26,9.93,0,.177,0x62737a,5);
                metal(x,17,z-5,.2,2,10,RUST);
            }
        }
        for(int k:SIDES){
            metal(k*4,5,-17,.66,10,.72,RUST);
            if(k<0)box(14*k,3.4,-17,19.35,6.8,.34,0x9b5e43,BRICK);
            if(k<0)box(k*14,9.3,-17,19,4.3,.32,0x668092,9);
            metal(k*4,3.4,-16.58,.5,6.8,.18,AMBER);
            lights(k*3.69,3.5,-16.62,.15,6.5,.17,0xffdd7d);
            metal(20*k,6,-47,7.9,.49,60,STEEL);
            for(int row=0;row<6;row++)lights(16*k,5.68,-22-10*row,.22,.15,6,0xffe2ab);
            // Multilevel pipe rack between the mill and stacks.
            for(int p=0;p<3;p++)metal(29*k,9+p*1.24,-47,.76,.76,57,p==1?AMBER:RED);
            for(int p=0;p<4;p++){
                int z=-20-p*18;metal(29*k,4.2,z,.35,8.4,.4,INK);
                metal(29*k,8.4,z,3,.24,.51,INK);
            }
        }
        box(0,7.36,-17,8.2,1.03,.66,AMBER,STRIPE);
        metal(0,10.6,-17,8,.62,.6,RUST);
        walk(0,7,-29,48,2.7,AMBER);walk(0,8,-62,48,3,AMBER);
        for(int k:SIDES){
            link(16*k,6,-38,10*k,0,-38,.52,AMBER);
            link(16*k,6,-41,10*k,0,-41,.52,AMBER);
            for(int t=0;t<12;t++)stone(k*(10.25+.5*t),t*.5+.2,-39.5,.5,.4,3);
        }
        bore(0,3,-42,1.56,16,.25,0x99573b,METAL,16);
        for(int j=0;j<5;j++){
            bore(0,3,-34-4*j,1.55,.22,.42,j%2==0?AMBER:IVORY,j%2==0?LIGHT:METAL,16);
            if(j%2==0)stone(0,.61,-34-4*j,3.4,1.22,1);
        }
        arrows(0,.035,-21,AMBER);arrows(0,.035,-59,AMBER);
        for(int k:SIDES)stripe(k*2.3,.025,-47,.13,60,IVORY);
        sign(9,-11,9.77,-16.66,1.28,0xffd886);
        for(int k:SIDES){
            metal(19*k,12.7,-46,.45,.38,60,AMBER);
            for(int v=0;v<3;v++){
                int z=-22-20*v;
                metal(19*k,10,z,.06,5.4,.07,INK);
                lights(19*k,7.28,z,.7,.22,.7,0xffd494);
            }
        }
        // Hollow top-entry flue, supported on four piers with a side exit below.
        for(int k:SIDES)for(int q:SIDES)stone(-36+2.65*k,3,-48+2.65*q,1.2,6,1.2);
        for(int i=0;i<8;i++)stack(-36,-48,6+i*4,4,3,.62,16,i%2==0?IVORY:RED,METAL);
        stack(-36,-48,37.97,.34,3,.95,16,AMBER,LIGHT);
        stone(-36,35.7,-35,7,.6,8);
        for(int k:SIDES)metal(-36+3*k,17.7,-32,.72,35.4,.72,INK);
        for(int k:SIDES)link(-36+3*k,35.5,-38,-36+2*k,25,-45,.55,STEEL);
        for(int p=0;p<3;p++){
            double z=-25-19*p;
            stack(38,z,0,16,5,.54,12,0x849697,5);
            for(int q=0;q<3;q++)stack(38,z,4+5*q,.54,5,.66,12,RUST,METAL);
        }
        walk(38,10,-34.5,19,2.2,RED);
    }
    void highline(){
        // The cores have 5 m square openings on every floor. Open exits on four levels.
        for(int side:SIDES){
            int x=22*side,floors=side<0?21:15,accent=side<0?AMBER:RED;
            for(int i=1;i<=floors;i++){
                double y=4*i;
                for(int k:SIDES){
                    if(k>0&&i%4==1&&i>1){
                        stone(x+5.25,y-.22,-45,5.5,.44,40);
                        stone(x+14,y-.22,-45,4,.44,40);
                        stone(x+10,y-.22,-55,4,.44,20);
                        stone(x+10,y-.22,-30.5,4,.44,11);
                    }else stone(x+k*9.25,y-.22,-45,13.5,.44,40);
                    stone(x,y-.22,-45+11.25*k,5,.44,17.5);
                    if(i%3==0||i==1)metal(x,y-.25,-45+20.02*k,32,.28,.14,accent);
                    if(i%4==0)metal(x+16.02*k,y-.26,-45,.14,.26,40,accent);
                    // Solid core side walls. Leave a street-level exit and transfer lobbies.
                    if(i%5!=1){
                        stone(x+2.72*k,y-2.22,-45,.44,3.56,5.88);
                        if(i%5!=3)stone(x,y-2.22,-45+2.72*k,5,3.56,.44);
                    }
                    lights(x,y-.2,-45+k*2.54,5,.12,.12,accent);
                    metal(x+k*2.54,y-.2,-45,.12,.19,5,accent);
                }
                for(int k:SIDES){
                    // Exposed formwork and interrupted safety screens.
                    if(i%4==2)box(x+k*11,y-2.1,-25,9,3.3,.19,0x317888,5);
                    if(i%5==4)link(x+k*5,y-4,-64,x+k*15,y-.39,-64,.33,accent);
                    if(i%3==1)box(x+k*12,y-1.53,-45,7.5,2.2,.28,0x707979,CONCRETE);
                    if(i%4==1&&i<floors)stone(x+k*15.7,y+.52,-55, .5,1.04,20);
                }
                if(i%4==0&&i<floors){
                    for(int t=0;t<12;t++)stone(x+10,y+.15+t*.29,-37-t*.6,3,.29,.64);
                }
            }
            for(int k:SIDES)for(int a=0;a<2;a++)for(int z=-64;z<=-26;z+=19){
                double px=x+k*(a==0?15:5);
                stone(px,2*floors,z,.88,4*floors,.88);
                for(int y=1;y<4*floors;y+=16)box(px,y,z,.94,.55,.94,accent,STRIPE);
                if(a==0)metal(px,4*floors+1,z,.15,2,.15,STEEL);
            }
            for(int k:SIDES){
                stripe(x+2.83*k,4*floors+.013,-45,.5,6.2,accent);
                stripe(x,4*floors+.014,-45+2.83*k,5.2,.5,accent);
            }
            arrows(x,4*floors+.018,-39,accent);
            for(int n=1;n<=floors;n+=2){
                sign(n,x+side*15,n*4-1.41,-25.23,.74,accent);
                metal(x+side*15,n*4-1.4,-25.61,.55,2.7,.78,INK);
            }
            for(int n=0;n<4;n++){
                box(x+side*10,4*floors+.82,-57+n*3,4.2,1.64,2.25,0x8a9294,6);
                metal(x+side*10,4*floors+1.69,-57+n*3,3.8,.12,1.94,STEEL);
            }
        }
        for(int n=0;n<4;n++){
            int y=8+16*n,z=n%2==0?-36:-55;
            stone(0,y-.29,z,12,.58,5.6);
            for(int k:SIDES){
                double p=z+2.65*k;
                metal(0,y+3.22,p,12,.33,.27,AMBER);
                metal(0,y+.21,p,12,.42,.3,AMBER);
                for(int j=-6;j<6;j+=4)link(j,y+.2,p,j+4,y+3.18,p,.24,AMBER);
                lights(0,y-.62,p,11,.1,.13,0xffdf94);
            }
        }
        // A box-truss crane with a climbable mast and an underslung load.
        crane(-44,-51,94,AMBER);
        crane(42,-72,68,RED);
        for(int k:SIDES){
            stripe(4.2*k,.023,-45,.18,74,AMBER);
            for(int j=0;j<4;j++)s.container((12+2.65*j)*k,0,-12,j%2==0?RED:STEEL);
        }
        for(int i=0;i<4;i++)arrows(0,.025,-20-i*16,IVORY);
    }
    void crane(double x,double z,int height,int col){
        int dir=x<0?1:-1;
        for(int k:SIDES){
            for(int j:SIDES)metal(x+2*k,height*.5,z+2*j,.38,height,.38,col);
            for(int y=0;y<height-4;y+=5){
                link(x-2,y,z+2*k,x+2,y+5,z+2*k,.26,col);
                link(x+2*k,y,z-2,x+2*k,y+5,z+2,.26,col);
                metal(x,y,z+2*k,4,.17,.17,col);
                metal(x+2*k,y,z,.17,.17,4,col);
            }
            metal(x+25*dir,height,z+k*1.65,78,.42,.39,col);
            for(int n=-14;n<64;n+=3){
                double from=x+n*dir,to=from+dir*3;
                link(from,height,z+k*1.65,to,height+3,z,.26,col);
                link(from,height+3,z,to,height,z+k*1.65,.21,col);
            }
            link(x,height+12,z,x+dir*49,height+3,z+.6*k,.16,INK);
            link(x,height+12,z,x-dir*12,height+1,z+.6*k,.15,INK);
            metal(x+53*dir,height-7,z+k*1.1,.12,14,.12,INK);
        }
        metal(x+25*dir,height+3,z,78,.35,.35,col);
        metal(x,height+6,z,.65,12,.6,col);
        stone(x-dir*11,height-2,z,6,4,4);
        box(x+3*dir,height+1.45,z,3,2.8,3,0x5393b3,4);
        box(x+53*dir,height-14,z,6,1,3,AMBER,STRIPE);
        lights(x,height+12.2,z,.5,.4,.5,RED);
    }
    // Polygonal outer decks around a continuous 6-turn spiral. The sloped
    // running surface and each parapet have the same pitch in collision space.
    void garage(){
        int n=32;
        double step=2*PI/n,t=tan(PI/n);
        for(int j=0;j<n;j++){
            double a=-PI/2+(j+.5)*step,c=cos(a),d=sin(a),az=a+PI/2;
            double px=25*c,pz=-42+25*d;
            for(int h=1;h<=6;h++){
                int y=h*4,col=h%2==1?MINT:BLUE;
                bar(px,y-.23,pz,62*t,.46,12,az,0,0xb8c0bf,CONCRETE);
                bar(c*31.03,y-.29,-42+d*31.03,62.2*t,.31,.17,az,0,col,METAL);
                if(j%4!=0&&j%4!=3){
                    bar(30.86*c,y+.41,-42+30.86*d,62*t,.82,.25,az,0,IVORY,CONCRETE);
                    bar(30.86*c,y+.85,-42+30.86*d,62*t,.09,.27,az,0,col,LIGHT);
                }
                if(h%2==1&&j%4==2){
                    bar(px,y+1.13,pz,.32,2.26,9.6,az,0,col,METAL);
                }
                // Each segment rises 0.125 m. Clearance under the first turn is deliberate.
                double rise=4./n,run=29*t,tilt=atan2(rise,run);
                double level=y-4+(j+.5)*rise;
                bar(14.5*c,level-.16,-42+14.5*d,38*t+.02,.32,9,az,tilt,0x878f90,CONCRETE);
                if(j%8!=0){
                    bar(10.12*c,level+.26,-42+10.12*d,20.7*t,.52,.24,az,atan2(rise,20.25*t),col,METAL);
                    bar(10.12*c,level+.57,-42+10.12*d,20.7*t,.1,.25,az,atan2(rise,20.25*t),CYAN,LIGHT);
                }
                if(j%2==0)bar(26*c,y-.54,-42+26*d,2.8,.12,.29,az,0,0xffefde,LIGHT);
            }
            if(j%2==0)for(int r:new int[]{19,30}){
                metal(r*c,12,-42+r*d,.67,24,.67,STEEL);
                for(int i=0;i<6;i++)box(r*c,i*4+1,-42+r*d,.74,.74,.74,AMBER,STRIPE);
            }
        }
        for(int k:SIDES){
            for(int i=0;i<=4;i++){
                stone(47*k,6.25,-42+i*7,1,12.5,1);
                stone(67*k,6.25,-42+i*7,1,12.5,1);
            }
            for(int y=4;y<=12;y+=4){
                stone(57*k,y-.24,-28,24,.48,36);
                stone(38*k,y-.24,-42,16,.48,6.5);
                for(int q:SIDES)metal(38*k,y+.34,-42+q*3.16,16,.68,.22,MINT);
            }
            for(int z=4;z<74;z+=5)stripe(21*k,.024,z,9,.14,IVORY);
            for(int z=-4;z>=-80;z-=4)stripe(3.2*k,.022,z,.15,2,IVORY);
        }
        for(int h=1;h<=6;h++){
            sign(h,-8.93,h*4-1.38,-12,.68,h%2==1?CYAN:IVORY);
            metal(-8.93,h*4-1.4,-12.59,.38,2.4,1.1,STEEL);
        }
        // Service lanes and a suspended footbridge on the far side.
        for(int k:SIDES)metal(32*k,5,-82,.84,10,.84,STEEL);
        walk(0,10,-82,68,3,MINT);
        arrows(0,24.025,-24,CYAN);
    }
    void dam(){
        // Seven outfalls. The middle barrel opens into the foot of the intake shaft.
        for(int j=-3;j<=3;j++){
            double x=j*22;
            stone(x,28,-37,12,36,16);
            stone(x,28,-61,12,36,8);
            if(j==0){
                for(int k:SIDES)stone(x+5*k,28,-51,2,36,12);
                for(int n=0;n<6;n++)stack(0,-51,10+n*6,6,3.4,.54,16,n%2==0?STEEL:0x66797c,CONCRETE);
                for(int y=10;y<=46;y+=6)stack(0,-51,y,.16,3.37,.6,16,CYAN,LIGHT);
            }else{
                stone(x,28,-51,12,36,12);
            }
            bore(x,5,-34,4.16,22,.75,0x838d8f,CONCRETE,16);
            bore(x,5,-62,4.16,11,.75,0x838d8f,CONCRETE,16);
            for(int n=0;n<4;n++)bore(x,5,-23.1-6*n,4.05,.22,.94,j==0?CYAN:AMBER,LIGHT,16);
            if(j!=0)for(int k:SIDES)metal(x+1.35*k,5,-33,.34,10,.61,RED);
            for(int k:SIDES){
                double a=x+5.5*k;
                stone(a,5,-45,1,10,40);
                stone(a,5,-24,1,10,2);
                box(a,6,-22.9,.93,6,.25,AMBER,STRIPE);
                stone(x+4.6*k,49,-40,.76,6,.76);
                lights(x+4.6*k,52,-40,.9,.32,.88,0xffd472);
            }
            stone(x,51.5,-40,10,.9,2.4);
            metal(x,25,-28.65,8,24,.86,j%2==0?0x2d717a:0x22566c);
            for(int y=14;y<=37;y+=3)metal(x,y,-28,8.8,.37,.58,0x82a8af);
            if(j!=0)metal(x,41,-28,1.3,8,1.25,STEEL);
            sign(4+j,x,17.5,-27.53,1.19,j==0?CYAN:0xffde97);
            for(int z=-23;z<=70;z+=8)stripe(x,.021,z,.24,3,0xbacbc5);
        }
        for(int j=-4;j<=3;j++){
            int x=11+22*j;
            stone(x,23,-47,10,46,36);
            // Slanted fin over an open triangular slot.
            bar(x,21.6,-19,48,3.8,4.6,-PI/2,1.08,0xc2c5b9,CONCRETE);
            stone(x,1.8,-9,6.1,3.6,6.2);
            stone(x,2.3,15,2.2,4.6,44);
            metal(x,4.69,15,1.4,.17,44,BLUE);
            stone(x,10,-21,2.9,1,17);
            for(int k:SIDES)metal(x+2.55*k,16,-18,.43,32,.43,RED);
        }
        walk(0,32.5,-18,162,2.8,RED);
        walk(0,14,-20,162,2.2,AMBER);
        for(int k:SIDES){
            metal(k*43,46.48,-29,84,.96,.45,MINT);
            metal(k*43,46.48,-65,84,.96,.45,MINT);
            for(int j=0;j<4;j++)stone(k*(18+18*j),52,-58,1,12,1);
        }
        for(int k:SIDES){
            box(k*46,58,-58,61,1.1,6,0xb8c6c1,CONCRETE);
            box(k*52,61,-58,29,5,6,0x376385,4);
            metal(k*52,63.7,-58,30,.45,7,STEEL);
        }
        arrows(0,46.032,-42,CYAN);
        for(int k:SIDES)stripe(3*k,.025,-14,.25,16,CYAN);
    }
    // A second ground approach on each site, with a non-collinear sequence of gaps.
    static final int HOT=0xff562e;
    void precision(){
        double[] p=PRO[s.a.id-4];double x=p[0],z=p[2];
        stripe(x,.05,z,4.2,4.2,INK);
        for(int k:SIDES){
            stripe(x+2*k,.065,z,.13,4,HOT);stripe(x,.065,z+2*k,4,.13,HOT);
            stripe(x+.7*k,.07,z,.38,2.43,IVORY);
        }
        stripe(x,.07,z,1.5,.38,IVORY);arrows(x,.049,z-6,HOT);
        switch(s.a.id){
        case 4:
            window(-17,8,3.2,2.3,1.95,4.35,23.7,6.8,0x9b5e43,BRICK);
            window(-31,5.8,4.4,2.3,2.1,3.3,11.7,6,STEEL,5);
            window(-45,8.3,2.65,1.86,1.86,3.3,11.7,6,RUST,5);
            window(-59,6,4.45,2.1,2.2,3.3,11.7,6,STEEL,5);
            for(int k:SIDES){
                metal(7.5+k*4.2,6.1,-45,.27,.34,29,RUST);
                metal(3.3,3,-45+14*k,.24,6,.24,RUST);
            }
            metal(3.3,3,-45,.24,6,.24,RUST);
            // A row of knocked-out panes above the main doors.
            for(int i=0;i<5;i++)metal(5.5+i*4.3,9.36,-17,.26,5.1,.35,RUST);
            metal(14,8.1,-17,19.6,.26,.43,RUST);
            break;
        case 5:
            // Two scaffold runs against the east face. The cross braces alternate direction.
            for(int q=0;q<2;q++){
                int y=11*q;
                for(int a=0;a<8;a++){
                    int depth=-23-6*a;
                    for(int k:SIDES){
                        metal(42+3*k,y+5.5,depth,.22,11,.22,STEEL);
                        if(a<7)link(42+3*k,y,depth,42+3*k,y+5,depth-6,.19,STEEL);
                    }
                    metal(42,y+5.4,depth,6,.27,.35,AMBER);
                    int sign=a%2==0?1:-1;
                    link(42-3*sign,y,depth,42+3*sign,y+5.4,depth,.31,RED);
                    link(42+3*sign,y+5.4,depth,42-3*sign,y+11,depth,.26,AMBER);
                    if(a<7){
                        metal(42,y+10.89,depth-3,6,.22,6,0x8e9494);
                        lights(42+1.52*sign,y+4.92,depth,1.6,.1,.24,HOT);
                    }
                }
            }
            break;
        case 6:
            // Service ramp and false ceilings at the edge of two multi-storey structures.
            bar(38,1.83,-24,21.4,.36,5.55,-PI/2,atan2(4,21),0x969ba1,CONCRETE);
            for(int k:SIDES){
                link(38+2.69*k,.48,-13.5,38+2.69*k,4.48,-34.5,.23,RED);
                metal(38+2.6*k,4,-30,.26,8,.26,INK);
                metal(38+2.6*k,4,-19,.26,8,.26,INK);
                metal(38+2.6*k,4,-36,.26,8,.26,INK);
            }
            stone(38,4,-37,5.55,.35,5);
            metal(38,3.6,-19,5.45,.48,1.6,RED);
            metal(38,5.88,-30,5.45,.48,1.6,RED);
            metal(38,6.93,-36,5.45,.43,1.6,RED);
            for(int i=0;i<3;i++){
                int y=4*(i+1);
                metal(38,y+1.55,-42,.71,3.1,.63,INK);
                box(38,y+1.65,-42,.77,.88,.68,AMBER,STRIPE);
                for(int a=0;a<4;a++){
                    double px=53+3.4*a;
                    stripe(px,y+.011,-20,.12,6,IVORY);
                    if((a+i)%3!=1)continue;
                    metal(px+1.7,y+.54,-20,2,1.06,4.6,a%2==0?RED:IVORY);
                    box(px+1.7,y+1.28,-20,1.8,.5,2.6,0x30546a,4);
                }
            }
            break;
        case 7:
            // Three staggered sluices feed the narrow slot between the intake bars.
            for(int i=0;i<3;i++){
                int depth=15-i*13;
                for(int sign:SIDES){
                    stone(22+sign*8,6,depth,2,12,3);
                    link(22+sign*8,0,depth+5,22+sign*8,10,depth,.66,MINT);
                }
                stone(22,11,depth,16,1.42,3);
                box(22,10,depth,14,.54,1,AMBER,STRIPE);
                window(depth,22+(i==1?2:-1.4),i==1?6.7:3.9,3.1,2.6,15,29,10,0x2c616d,5);
            }
            break;
        }
    }
    void window(double z,double x,double y,double width,double height,double left,double right,double ceiling,int color,int mat){
        double l=x-width*.5,r=x+width*.5,b=y-height*.5,t=y+height*.5;
        box(.5*(left+l),ceiling*.5,z,l-left,ceiling,.46,color,mat);
        box(.5*(right+r),ceiling*.5,z,right-r,ceiling,.46,color,mat);
        box(x,b*.5,z,width,b,.46,color,mat);
        box(x,.5*(ceiling+t),z,width,ceiling-t,.46,color,mat);
        for(int k:SIDES){
            lights(x+k*(width+.13)/2,y,z,.13,height+.25,.55,HOT);
            metal(x,y+k*(height+.13)/2,z,width,.13,.55,IVORY);
        }
    }
    void yard(){
        // Seeded secondary structures leave both published lines unobstructed.
        for(int side:SIDES){
            double x=side*(47+18*s.next()),z=45+14*s.next();
            int h=3+(int)(5*s.next());
            for(int j=0;j<h;j++){
                double y=4*j+4;
                stone(x,y-.23,z,36,.46,30);
                for(int k:SIDES)for(int l:SIDES)stone(x+k*16,y-2,z+l*13,.81,4,.81);
                if(j%2==0)box(x+side*10,y-2,z,7,4,9,0x8598a5,9);
                metal(x,y-.27,z-15,36,.4,.15,side<0?RED:BLUE);
            }
            for(int j=0;j<4;j++){
                double px=side*(8+6*j),pz=(s.a.id==7?42:34)+14*s.next();
                for(int k=0;k<1+(s.a.tile(j,side)&1);k++)s.container(px,2.66*k,pz,Scenery.CONTAINERS[(s.a.tile(side,j)>>>1)%6]);
            }
        }
        for(int k:SIDES){
            for(int n=0;n<12;n++){
                double x=(s.a.id==7?87:77)+7*s.next(),z=-76+13*n;
                s.tree(x*k,0,z,5+7*s.next(),s.a.id==7);
            }
        }
    }
    void district(){
        // Keep the repeatable launch block unique. Distant lots get low-cost silhouettes.
        boolean urban=s.a.id==5||s.a.id==6;
        for(int a:SIDES)for(int b:SIDES){
            int kind=(int)(s.next()*5);
            double x=a*(40+s.next()*14),z=b*(38+s.next()*15);
            int h=3+(int)(s.next()*(urban?20:6)),col=Scenery.CONTAINERS[(int)(s.next()*6)];
            if(s.a.id==7&&abs(s.i)<=1&&s.j==1)kind=4;
            if(kind==4){
                for(int t=0;t<(s.lod==2?3:15);t++){
                    double u=x-30+(t%5)*14,v=z-23+(t/5)*21;
                    if(s.lod<2)s.tree(u,0,v,8+5*s.a.vary((int)u,(int)v),!urban);
                    else metal(u,5,v,4,10,4,0x43674d);
                }
            }else if(s.lod==2){
                box(x,2*h,z,46,h*4,46,urban?0x607b94:0x989185,urban?4:5);
            }else if(kind==0||kind==1){
                int floors=min(10,h);
                for(int n=1;n<=floors;n++){
                    for(int k:SIDES){
                        stone(x+k*13,4*n-.2,z,20,.4,46);
                        stone(x,4*n-.2,z+13*k,6,.4,20);
                    }
                }
                for(int k:SIDES)for(int l:SIDES){
                    stone(x+k*21,2*floors,z+l*21,1.1,4*floors,1.1);
                    metal(x+k*4,2*floors,z+l*4,.75,4*floors,.75,col);
                }
            }else if(urban){
                for(int k:SIDES){
                    box(x+k*15,2*h,z,23,4*h,50,0x6a8799,4);
                    stone(x+k*15,h*4,z,24,1,51);
                }
                for(int n=1;n<h;n+=3)stone(x,n*4,z,8,1,8);
            }else if(kind==2){
                for(int k:SIDES){
                    stack(x+k*13,z,0,h*4,6,.66,10,col,5);
                    stack(x+k*13,z,h*4,.7,6,.97,10,IVORY,METAL);
                }
                metal(x,8,z,12,1.1,4,AMBER);
            }else{
                for(int k:SIDES){
                    box(x+k*17,6,z,12,12,52,col,5);
                    for(int n=-2;n<=2;n++)metal(x+k*7,6,z+n*12,.5,12,.5,RUST);
                }
                metal(x,12,z,48,.72,53,STEEL);
                if(detail)for(int n=-2;n<=2;n++)s.container(x+6,0,z+n*12,col);
            }
        }
        if(s.lod!=2)for(int n=-90;n<=90;n+=12){
            stripe(0,.026,n,.17,4,IVORY);stripe(n,.025,0,4,.17,IVORY);
        }
    }
}
