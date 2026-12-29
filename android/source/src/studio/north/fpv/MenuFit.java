package studio.north.fpv;

import static java.lang.Math.*;

/** Reflow the phone menu in display pixels. The map absorbs most extra width.
 * Surface edges bleed to the glass. Interactive content respects each inset. */
final class MenuFit implements Hangar.Draw {
    final Hangar.Draw out;
    boolean fly;
    int width,height,left,top,right,bottom;
    float sx,sy,unit,map,rail,split;
    MenuFit(Hangar.Draw out){this.out=out;}
    void fit(int w,int h,int l,int t,int r,int b,boolean home){
        width=w;height=h;left=l;top=t;right=w-r;bottom=h-b;fly=home;
        sx=(right-left)/1280f;sy=(bottom-top)/720f;
        unit=min(sx,sy);
        rail=unit+.30f*(sx-unit);
        split=right-428*rail;
        map=(split-left)/852;
    }
    int x(int px,int py){
        if(!fly||py<78)return round(left+sx*px);
        return round(px<852?left+map*px:split+rail*(px-852));
    }
    int y(int py){return round(top+sy*py);}
    int touchY(float py){return (int)floor((py-top)/sy);}
    int touchX(float px,float py){
        if(!fly||touchY(py)<78)return (int)floor((px-left)/sx);
        return (int)floor(px<split?(px-left)/map:852+(px-split)/rail);
    }
    int size(int n){return n==0?0:max(1,round(n*unit));}
    public void box(int a,int b,int w,int h,int radius,int color){
        int l=a==0?0:x(a,b),r=a+w==1280?width:x(a+w,b);
        int t=b==0?0:y(b),u=b+h==720?height:y(b+h);
        if(w==h&&radius*2>=w-1&&w<=24){
            int d=size(w);l=x(a+w/2,b)-d/2;t=y(b+h/2)-d/2;r=l+d;u=t+d;
        }
        out.box(l,t,r-l,u-t,size(radius),color);
    }
    public void text(String s,int a,int b,int n,int color,int style){
        int pos=x(a,b);
        if(b==39&&a==183)pos=x(92,b)+size(91);
        out.text(s,pos,y(b),size(n),color,style);
    }
    public void line(int a,int b,int c,int d,int n,int color){
        int start=x(a,b),end=x(c,d);
        if(b<78&&a<90){start=x(39,b)+size(a-39);end=x(39,d)+size(c-39);}
        out.line(start,y(b),end,y(d),size(n),color);
    }
    public void image(String name,int a,int b,int w,int h){
        int l=x(a,b),r=x(a+w,b),t=y(b),u=y(b+h);
        if(name.startsWith("d")){
            float scale=min((r-l)/(float)w,(u-t)/(float)h);
            int iw=round(w*scale),ih=round(h*scale);
            out.image(name,(l+r-iw)/2,(t+u-ih)/2,iw,ih);
        }else out.image(name,l,t,r-l,u-t);
    }
}
