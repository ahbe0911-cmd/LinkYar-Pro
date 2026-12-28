package ir.linkyar.pro;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Compact, consistent native icon family for a crisp utility UI. */
final class Glyph extends Drawable {
    private final String kind;private final int color;private final int size;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    Glyph(String kind,int color,int size){this.kind=kind;this.color=color;this.size=size;}
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int a){p.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void draw(Canvas c){
        Rect b=getBounds();float scale=Math.min(b.width(),b.height())/24f;if(scale<=0)return;int n=c.save();
        c.translate(b.exactCenterX()-12*scale,b.exactCenterY()-12*scale);c.scale(scale,scale);
        p.setColor(color);p.setStrokeWidth(1.9f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
        switch(kind){
            case "grid":c.drawRoundRect(new RectF(3,3,10,10),1.5f,1.5f,p);c.drawRoundRect(new RectF(14,3,21,10),1.5f,1.5f,p);c.drawRoundRect(new RectF(3,14,10,21),1.5f,1.5f,p);c.drawRoundRect(new RectF(14,14,21,21),1.5f,1.5f,p);break;
            case "list":for(int y=5;y<=19;y+=7){c.drawLine(8,y,21,y,p);c.drawRoundRect(new RectF(3,y-1.6f,6,y+1.6f),.7f,.7f,p);}break;
            case "more":p.setStyle(Paint.Style.FILL);c.drawCircle(12,5,1.55f,p);c.drawCircle(12,12,1.55f,p);c.drawCircle(12,19,1.55f,p);break;
            case "search":c.drawCircle(10.5f,10.5f,5.9f,p);c.drawLine(15,15,20,20,p);break;
            case "plus":c.drawLine(12,5,12,19,p);c.drawLine(5,12,19,12,p);break;
            case "open":c.drawRoundRect(new RectF(4,8,16,20),2,2,p);c.drawLine(11,13,20,4,p);c.drawLine(14,4,20,4,p);c.drawLine(20,4,20,10,p);break;
            case "globe":c.drawCircle(12,12,8.5f,p);c.drawOval(new RectF(8,3.5f,16,20.5f),p);c.drawLine(4,12,20,12,p);break;
            case "sort":c.drawLine(4,6,16,6,p);c.drawLine(4,12,12,12,p);c.drawLine(4,18,8,18,p);c.drawLine(19,5,19,19,p);c.drawLine(16,16,19,19,p);c.drawLine(22,16,19,19,p);break;
            case "moon":{Path q=new Path();q.moveTo(20,15);q.cubicTo(12,19,5,10,10,4);q.cubicTo(4,5,2,12,6,17);q.cubicTo(10,22,18,21,20,15);q.close();c.drawPath(q,p);break;}
            case "sun":c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine((float)(12+7*Math.cos(a)),(float)(12+7*Math.sin(a)),(float)(12+9.5*Math.cos(a)),(float)(12+9.5*Math.sin(a)),p);}break;
            case "star":case "star_fill":{if(kind.equals("star_fill"))p.setStyle(Paint.Style.FILL);Path q=new Path();for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?9.5f:4.3f;float x=12+(float)Math.cos(a)*r,y=12+(float)Math.sin(a)*r;if(i==0)q.moveTo(x,y);else q.lineTo(x,y);}q.close();c.drawPath(q,p);break;}
            case "retry":c.drawArc(new RectF(4,4,20,20),-70,292,false,p);c.drawLine(19,4,19,10,p);c.drawLine(19,10,13,10,p);break;
            case "link":c.drawRoundRect(new RectF(3,8.5f,14,15.5f),3.5f,3.5f,p);c.drawRoundRect(new RectF(10,8.5f,21,15.5f),3.5f,3.5f,p);c.drawLine(9,12,15,12,p);break;
            default:c.drawCircle(12,12,8,p);
        }
        c.restoreToCount(n);
    }
}
