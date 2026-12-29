package studio.north.fpv;
public class LayoutTest implements Hangar.Draw {
    boolean header,panel,base;
    int width,height;
    public void box(int x,int y,int w,int h,int r,int c){
        if(x==0&&y==0&&w==width){if(h==height)base=true;else header=true;}
        if(x>width/2&&x+w==width&&y+h==height)panel=true;
    }
    public void image(String n,int x,int y,int w,int h){
        if(n.startsWith("d")&&Math.abs(390*h-221*w)>430)throw new AssertionError("aircraft aspect");
    }
    public void line(int x,int y,int u,int v,int w,int c){}
    public void text(String n,int x,int y,int size,int color,int style){}
    static void check(boolean ok){if(!ok)throw new AssertionError("layout");}
    static int tap(MenuFit f,Hangar h,int x,int y){
        return h.input(f.touchX(f.x(x,y),f.y(y)),f.touchY(f.y(y)),false,false);
    }
    public static void main(String[] args){
        LayoutTest out=new LayoutTest();
        MenuFit f=new MenuFit(out);
        for(int[] d:new int[][]{{1536,709},{2340,1080},{2400,1080},{1280,720},{1024,768},{2520,1080},{854,480},{3200,1440}}){
            for(int cut:new int[]{-64,0,64}){
                out.width=d[0];out.height=d[1];out.panel=out.header=out.base=false;
                Hangar h=new Hangar(new Dynamics.Build(),true);
                h.setup(new int[10],new int[10],new int[]{1,2,100,120,90,90,800,99,800,400},new int[10]);
                h.raw=new float[4];
                for(int section=0;section<=5;section++){
                    boolean home=section==0;
                    f.fit(d[0],d[1],Math.max(0,cut),0,Math.max(0,-cut),0,home);
                    h.section=section;
                    out.header=out.base=false;
                    if(section==5)h.editor(f,"Touch");else h.home(f,0,5,"Touch",680,15,-12);
                    check(out.header&&(home?out.panel:out.base));
                    check(tap(f,h,725,39)==Hangar.OPTIONS);
                    if(home){
                        check(tap(f,h,1100,646)==Hangar.START);
                        check(tap(f,h,1090,449)==1);
                        check(tap(f,h,446,645)==15&&h.launch==1);
                        check(tap(f,h,777,645)==Hangar.NEXT);
                    }
                    for(int y=20;y<720;y+=29)for(int x=12;x<1278;x+=21){
                        check(Math.abs(f.touchX(f.x(x,y),f.y(y))-x)<=1);
                        check(Math.abs(f.touchY(f.y(y))-y)<=1);
                    }
                }
            }
        }
        System.out.println("PASS six menu screens, eight resolutions, left/right/no cutout, edge coverage and touch mapping");
    }
}
