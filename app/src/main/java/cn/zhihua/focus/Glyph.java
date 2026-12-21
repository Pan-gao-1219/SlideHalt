package cn.zhihua.focus;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Glyph extends View {
    enum Type { LEAF, HISTORY, BELL, GEAR, GRID, TIME, SHIELD, EDIT, RIGHT, LEFT, SUN, CALENDAR,
        PAUSE, PLAY, RESET, CLOSE, MORE, CHECK, INFO, SWIPE, SIGNAL, BULB, BACK, LOCK,
        CIRCLE, SELECTED, FOCUS, SEARCH, BOLT, BOOK, ERASE, POWER, KEY, LANGUAGE, PHONE }
    private final Type type;
    private final int ink;
    Glyph(Context context,Type type,int color) {
        super(context);this.type=type;ink=color;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c) {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(ink);p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.85f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        float w=getWidth()-getPaddingLeft()-getPaddingRight();
        float h=getHeight()-getPaddingTop()-getPaddingBottom();
        float scale=Math.min(w,h)/24f;
        c.translate(getPaddingLeft()+(w-24*scale)/2,getPaddingTop()+(h-24*scale)/2);
        c.scale(scale,scale);
        Path v=new Path();
        switch(type) {
            case LANGUAGE:
                c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);c.drawLine(3,12,21,12,p);break;
            case PHONE:
                c.drawRoundRect(5,2,19,22,3,3,p);c.drawLine(10,18.5f,14,18.5f,p);break;
            case FOCUS:
                for(int i=0;i<4;i++){
                    Path corner=new Path();corner.moveTo(3,8);corner.lineTo(3,6.5f);
                    corner.quadTo(3,3,6.5f,3);corner.lineTo(8,3);c.drawPath(corner,p);c.rotate(90,12,12);
                }
                p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,4,p);break;
            case BOLT:
                v.moveTo(14,2);v.lineTo(4,14);v.lineTo(11,14);v.lineTo(10,22);
                v.lineTo(20,10);v.lineTo(13,10);v.close();break;
            case KEY:
                c.drawCircle(8,15,5,p);v.moveTo(11.5f,11.5f);v.lineTo(20,3);v.moveTo(16,7);v.lineTo(19,10);v.moveTo(19,4);v.lineTo(21,6);break;
            case BOOK:
                v.moveTo(12,6);v.quadTo(8,3,2,4);v.lineTo(2,19);v.quadTo(8,18,12,21);
                v.quadTo(16,18,22,19);v.lineTo(22,4);v.quadTo(16,3,12,6);v.lineTo(12,21);break;
            case POWER:
                c.drawArc(3,3,21,21,-55,290,false,p);c.drawLine(12,2,12,12,p);break;
            case ERASE:
                c.drawLine(3,6,21,6,p);c.drawLine(9,3,15,3,p);
                v.moveTo(6,6);v.lineTo(7,19);v.quadTo(7,21,9,21);v.lineTo(15,21);v.quadTo(17,21,17,19);v.lineTo(18,6);
                c.drawLine(10,10,10,17,p);c.drawLine(14,10,14,17,p);break;
            case SEARCH:
                c.drawCircle(10.5f,10.5f,7.5f,p);c.drawLine(16,16,21,21,p);break;
            case CIRCLE:
                p.setAlpha(135);c.drawCircle(12,12,9.5f,p);break;
            case SELECTED:
                p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,10.5f,p);
                p.setStyle(Paint.Style.STROKE);p.setColor(Color.WHITE);p.setStrokeWidth(2.3f);
                v.moveTo(7.5f,12);v.lineTo(10.8f,15.4f);v.lineTo(16.7f,9.3f);break;
            case LEAF:
                v.moveTo(6,18);v.cubicTo(-1,5,15,6,20,3);v.cubicTo(21,13,18,22,6,18);
                v.moveTo(3,21);v.quadTo(8,14,15,10);break;
            case HISTORY:
                c.drawRoundRect(2.7f,3,21.3f,21,5,5,p);
                c.drawLine(7.6f,16,7.6f,13,p);c.drawLine(12,16,12,8,p);c.drawLine(16.4f,16,16.4f,11,p);break;
            case BELL:
                v.moveTo(5.5f,9);v.cubicTo(5.5f,.6f,18.5f,.6f,18.5f,9);
                v.quadTo(18.5f,13.4f,20,15);v.quadTo(22,18,17,18);v.lineTo(6,18);
                v.quadTo(2,18,4,15);v.quadTo(5.5f,13,5.5f,9);
                v.moveTo(10,21);v.quadTo(12,22.6f,14,21);break;
            case GEAR:
                c.drawCircle(12,12,3.5f,p);
                for(int i=0;i<24;i++) {
                    double a=i*Math.PI/12-Math.PI/24;
                    double radius=i%4<2?10.2:8;
                    float x=(float)(12+Math.cos(a)*radius), y=(float)(12+Math.sin(a)*radius);
                    if(i==0) v.moveTo(x,y); else v.lineTo(x,y);
                }
                v.close();p.setPathEffect(new CornerPathEffect(1.1f));break;
            case GRID:
                for(int x:new int[]{3,14}) for(int y:new int[]{3,14}) {
                    if(x==14 && y==3) c.drawCircle(17.5f,6.5f,3.6f,p);
                    else c.drawRoundRect(x,y,x+7,y+7,2,2,p);
                }
                break;
            case TIME:
                c.drawCircle(12,12,9,p);v.moveTo(12,7);v.lineTo(12,12);v.lineTo(15.5f,14);break;
            case LOCK:
                c.drawRoundRect(4,10,20,21,3,3,p);
                v.moveTo(7,10);v.lineTo(7,7);v.cubicTo(7,0.6f,17,0.6f,17,7);v.lineTo(17,10);
                c.drawLine(12,14,12,17,p);break;
            case SHIELD:
                v.moveTo(12,2);v.lineTo(20,5);v.lineTo(20,11);v.quadTo(20,18,12,22);
                v.quadTo(4,18,4,11);v.lineTo(4,5);v.close();
                v.moveTo(8.6f,11.8f);v.lineTo(11,14.2f);v.lineTo(15.8f,9.2f);break;
            case RIGHT: case LEFT:
                if(type==Type.LEFT) c.rotate(180,12,12);
                v.moveTo(9,6);v.lineTo(15,12);v.lineTo(9,18);break;
            case SUN:
                c.drawCircle(12,12,4.5f,p);
                for(int i=0;i<8;i++){c.drawLine(12,1.7f,12,4,p);c.rotate(45,12,12);}break;
            case CALENDAR:
                c.drawRoundRect(3,5,21,21,3,3,p);c.drawLine(3,10,21,10,p);c.drawLine(8,3,8,7,p);c.drawLine(16,3,16,7,p);
                c.drawPoint(8,15,p);c.drawPoint(12,15,p);break;
            case PAUSE:
                p.setStyle(Paint.Style.FILL);c.drawRoundRect(5,4,10,20,1.5f,1.5f,p);c.drawRoundRect(14,4,19,20,1.5f,1.5f,p);break;
            case PLAY:
                p.setStyle(Paint.Style.FILL);v.moveTo(6,3);v.lineTo(20,12);v.lineTo(6,21);v.close();p.setPathEffect(new CornerPathEffect(2));break;
            case CLOSE: c.drawLine(6,6,18,18,p);c.drawLine(6,18,18,6,p);break;
            case CHECK: v.moveTo(4,13);v.lineTo(9,18);v.lineTo(20,6);break;
            case SWIPE:
                c.drawRoundRect(5,2,19,22,3,3,p);v.moveTo(9,11);v.lineTo(12,8);v.lineTo(15,11);v.moveTo(12,8);v.lineTo(12,16);break;
            case SIGNAL:
                for(int i=0;i<4;i++)c.drawLine(5+i*5,19,5+i*5,16-i*4,p);break;
            case BULB:
                v.moveTo(9,16);v.lineTo(9,15);v.cubicTo(0,7,8,2,12,2);v.cubicTo(16,2,24,7,15,15);v.lineTo(15,16);v.close();
                c.drawLine(10,20,14,20,p);break;
            case BACK:
                v.moveTo(11,5);v.lineTo(4,12);v.lineTo(11,19);c.drawLine(4,12,20,12,p);break;
            case INFO: c.drawCircle(12,12,9,p);c.drawLine(12,11,12,16,p);c.drawPoint(12,7.5f,p);break;
            case EDIT:
                v.moveTo(4,16);v.lineTo(16,4);v.quadTo(18,2,20,4);v.quadTo(22,6,20,8);v.lineTo(8,20);v.lineTo(3,21);v.close();c.drawLine(15,6,18,9,p);break;
            default: for(int x:new int[]{5,12,19}) c.drawCircle(x,12,.6f,p);
        }
        c.drawPath(v,p);
    }
}
