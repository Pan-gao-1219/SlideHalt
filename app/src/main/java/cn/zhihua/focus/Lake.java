package cn.zhihua.focus;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.view.View;
import java.util.Random;

/** Alpine lake at sunrise or moonrise, drawn in a 356 × 190 coordinate system. */
final class Lake extends View {
    private static final int W=356,H=190,MAX_PIXELS=768*1024;
    private static Bitmap scene;
    private static boolean nightScene;
    private final Paint imagePaint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);
    private final Rect bounds=new Rect();

    Lake(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        int w=getWidth(),h=getHeight();
        if(w<=0 || h<=0) return;
        boolean isNight=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                ==Configuration.UI_MODE_NIGHT_YES;
        // Rasterize paths once with software antialiasing. Supersample on small
        // screens, retaining a single background of at most 3 MiB on large ones.
        double scale=Math.min(1.6,Math.sqrt(MAX_PIXELS/((double)w*h)));
        int bw=Math.max(1,(int)(w*scale)),bh=Math.max(1,(int)(h*scale));
        if(scene==null || nightScene!=isNight || scene.getWidth()!=bw || scene.getHeight()!=bh) {
            Bitmap next=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
            Canvas art=new Canvas(next);
            float sx=(float)bw/W,sy=(float)bh/H;
            art.scale(sx,sy);
            new Painter(art,sx/sy,isNight).paint();
            scene=next;nightScene=isNight;
        }
        bounds.set(0,0,w,h);
        canvas.drawBitmap(scene,null,bounds,imagePaint);
    }

    private static final class Painter {
        private static final Shader.TileMode CLAMP=Shader.TileMode.CLAMP;
        private static final float SUN=260, HORIZON=109;
        private final Canvas c;
        private final float aspect;
        private final boolean night;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
        private final Path path=new Path();
        private final Random random=new Random(147);

        Painter(Canvas canvas,float aspect,boolean isNight) {
            c=canvas;this.aspect=aspect;night=isNight;
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        void paint() {
            sky();
            peaks();
            water();
            shores();
            yacht();
            // Keep the status, title and action readable, including on small cards.
            int[] fade=night
                    ?new int[]{0xff092e25,0xff0a352d,0xfc0c3b34,0xd811443d,0x67115044,0x00105544}
                    :new int[]{0xff105445,0xff115747,0xfc15604c,0xd7186b56,0x64197762,0x00208672};
            gradient(-7,58,254,74,fade,new float[]{0,.32f,.52f,.63f,.805f,1});
            c.drawRect(0,0,W,H,p);
            gradient(75,0,74,H,0x1d459578,0x00115947,0x36092b28);
            c.drawRect(0,0,W,H,p);
        }
        private int tone(int day,int moon) { return night ? moon : day; }
        private void color(int argb) {
            p.setShader(null);p.setColor(argb);
        }
        private void gradient(float x,float y,float u,float v,int... colors) {
            gradient(x,y,u,v,colors,null);
        }
        private void gradient(float x,float y,float u,float v,int[] colors,float[] stops) {
            p.setColor(Color.WHITE);
            p.setShader(new LinearGradient(x,y,u,v,colors,stops,CLAMP));
        }
        private void shape(float... pts) {
            path.rewind();path.moveTo(pts[0],pts[1]);
            for(int i=2;i<pts.length;i+=2) path.lineTo(pts[i],pts[i+1]);
            path.close();c.drawPath(path,p);
        }
        private void facet(int tint,float... pts) {
            color(tint);shape(pts);
        }
        private void dash(float x,float y,float length,float thickness,int tint) {
            color(tint);p.setStrokeWidth(thickness);c.drawLine(x,y,x+length,y,p);
        }
        private void glow(float x,float y,float r,int... colors) {
            p.setColor(Color.WHITE);
            p.setShader(new RadialGradient(x,y,r,colors,null,CLAMP));
            c.drawCircle(x,y,r,p);
        }
        private void sky() {
            if(night) {
                nightSky();
                return;
            }
            gradient(0,-12,0,100,0xff328d8c,0xff95d7bc,0xfff4fbdc);
            c.drawRect(0,0,W,H,p);
            gradient(196,0,348,16,0xbd145348,0x0038ab94,0x40319689);
            c.drawRect(0,0,W,HORIZON,p);
            glow(SUN,72,91,0xffffe49b,0xffffe9c0,0x9afff5ca,0x2488e1cb,0x0040aa9f);
            c.save();
            c.scale(Math.min(1f,1f/aspect),Math.min(1f,aspect),SUN,57);
            glow(SUN,57,45,0xfffffcde,0x99ffd98d,0x00ffe5be);
            gradient(0,40,0,75,0xfffffffa,0xfffff8ce,0xffffdc8e);
            c.drawCircle(SUN,57,17.5f,p);
            c.restore();

            // Wind-swept streaks catch the warm edge of the morning light.
            facet(0x75fff5e3,288,31,302,29.7f,320,29.4f,345,26.8f,360,27,360,29,309,31);
            facet(0x52fff5ea,313,33,338,31,358,31,341,32.4f);
            facet(0x70fff7e6,205,48,228,48.2f,237,49.5f,251,51,222,50);
            facet(0xa3fff8db,272,61,280,60,294,60.3f,303,62,264,62.2f);
            dash(276,58.2f,10,.64f,0xa1fff8ee);
            dash(229,53,11,.8f,0x83fff6e1);
            bird(220,36,1.0f);bird(233,31,.72f);bird(211,44,.6f);
        }
        private void nightSky() {
            gradient(0,-4,0,112,0xff061e28,0xff0c414b,0xff297975,0xffa4dece);
            c.drawRect(0,0,W,H,p);
            glow(SUN,69,111,0xaaa9ffe9,0x5738a49f,0x0018535a);
            c.save();
            c.scale(Math.min(1f,1f/aspect),Math.min(1f,aspect),SUN,52);
            glow(SUN,52,49,0xffe5ffff,0x8b87e8de,0x384bb9af,0x001b706b);
            glow(SUN,52,25,0xffeffffa,0x8dd9fff8,0x004fe0cd);
            gradient(0,37,0,65,0xffffffff,0xffe4fff8,0xffade6de);
            c.drawCircle(SUN,52,13.2f,p);
            c.restore();

            // A sparse field, with room for the halo and peaks.
            float[] stars={156,27,176,43,183,15,198,38,211,11,212,50,219,27,
                    230,46,239,17,247,27,262,12,272,24,284,12,290,32,296,42,
                    303,21,316,13,321,36,329,25,341,42,349,32,188,53,277,62};
            for(int i=0;i<stars.length;i+=2) {
                color(i%6==0?0xdaf4ffff:0x96b5eee1);
                c.drawCircle(stars[i],stars[i+1],i%4==0?.65f:.48f,p);
            }
            star(204,24,2.2f);star(231,32,1.35f);star(289,21,2.8f);star(335,14,1.65f);
            facet(0x34b0e7dc,288,40,312,37,348,35,328,38);
            facet(0x53c8f2eb,212,53,230,55,249,59,227,57);
            facet(0x4ed2f8f5,264,63,280,61,297,62,271,64);
        }
        private void star(float x,float y,float r) {
            glow(x,y,r*2.5f,0x8daeffef,0x00348b82);
            c.save();c.translate(x,y);c.scale(r,r);
            facet(0xfffafff7,0,-1,.17f,-.15f,.77f,0,.16f,.15f,0,1,-.17f,.15f,-.77f,0,-.16f,-.15f);
            c.restore();
        }
        private void bird(float x,float y,float size) {
            c.save();c.translate(x,y);c.scale(size,size);
            color(0xe0144c43);path.rewind();path.moveTo(-6,-1.5f);
            path.quadTo(-2.5f,-2.2f,0,0);
            path.quadTo(1.7f,-3.4f,6,-3.8f);
            path.quadTo(1.8f,-2.2f,.5f,1.8f);path.lineTo(-.4f,1.9f);
            path.quadTo(-2.3f,-.9f,-6,-1.5f);path.close();c.drawPath(path,p);c.restore();
        }
        private void peaks() {
            // Far ridges behind the sunlit valley.
            gradient(0,66,0,HORIZON,tone(0xffbfddcb,0xff337275),tone(0xfff6e6c8,0xff8ecbbf));
            shape(155,93,223,70,235,73,242,69,248,78,252,76,259,80,270,71,
                    277,75,287,61,298,72,363,65,363,111,155,111);
            facet(tone(0xfffff2d3,0xff9ad9cb),258,81,270,71,277,75,271,74,272,79,268,76,266,79);
            facet(tone(0xffc6d7c2,0xff447778),266,91,279,77,283,76,287,68,294,72,317,93);
            // Western ridge, with its illuminated eastern face.
            gradient(0,55,0,102,tone(0xff519893,0xff164b52),tone(0xffb5ddd0,0xff599c98));
            shape(100,77,182,65,192,69,203,58,206,60,214,56,225,68,229,66,237,75,
                    244,79,248,83,265,90,274,110,100,110);
            facet(tone(0xffe4f6e7,0xffa6dbca),188,76,203,58,206,60,214,56,225,68,229,66,237,75,
                    223,70,217,71,214,65,207,69,210,62,205,64,203,62,198,68,196,68);
            facet(tone(0xfffff1d0,0xffdbfaf0),214,56,225,68,229,66,238,76,245,80,235,79,
                    233,75,228,74,228,71,222,72,216,66);
            facet(tone(0xffa6cdbf,0xff47888a),213,57,213,65,216,69,214,70,219,74,210,72,206,75,210,66);
            facet(tone(0xff2f7c71,0xff103f46),166,62,190,72,195,70,206,80,213,80,225,89,251,100,250,110,132,110);
            facet(tone(0xff7eafa3,0xff2e6e6f),212,75,223,80,227,84,235,86,246,96,217,85);

            // A folded, sunlit snow cap on the high ridge.
            gradient(0,37,0,106,
                    tone(0xff398685,0xff12404e),tone(0xff6eb0a3,0xff246c71),
                    tone(0xffcceada,0xff78b8ad));
            shape(233,101,261,88,273,78,279,70,285,65,291,55,295,56,302,48,
                    306,45,311,38,316,46,320,48,325,57,330,54,338,64,344,60,356,53,
                    366,61,366,111,233,111);
            gradient(0,40,0,96,
                    tone(0xfffff8e9,0xffe7faf2),tone(0xfff5ffed,0xffbfe8dd),
                    tone(0xffaae1d3,0xff5da79e));
            shape(247,96,261,88,273,78,279,70,285,65,291,55,295,56,302,48,
                    306,45,311,38,316,46,320,48,325,57,330,54,338,64,344,60,356,53,361,60,
                    354,58,347,65,343,65,343,69,337,66,331,63,328,64,324,61,317,53,
                    316,55,310,50,309,55,306,56,303,64,299,66,295,74,285,81,277,83,280,79,269,88);
            facet(tone(0xffffdd9c,0xfff8fffc),273,78,279,70,285,65,291,55,295,56,306,45,311,38,
                    305,49,302,50,295,60,294,59,286,70,285,68);
            facet(tone(0xff65a8a3,0xff387f81),311,38,316,46,320,48,325,57,321,53,323,57,318,54,
                    316,50,314,49,312,45,312,49,309,47);
            facet(tone(0xff296b6c,0xff123e4a),312,46,315,53,320,56,323,63,327,67,317,64,
                    312,58,312,62,309,65,309,57,310,55,309,51);
            facet(tone(0xffb3dfd1,0xff75b6ac),308,46,305,56,300,60,298,66,295,66,290,74,290,68,
                    287,69,295,60,295,64,303,53);
            facet(tone(0xff75b0a7,0xff376e7a),291,56,293,61,290,63,287,65);
            facet(tone(0xff49988b,0xff1a535d),289,70,284,79,275,85,279,80,269,87,276,79,284,75);
            facet(tone(0xff327574,0xff103e46),330,54,338,64,333,63,333,69,330,66,328,61,325,61);
            facet(tone(0xffd8f5e5,0xff9dcdbe),325,57,330,54,327,61,325,61,322,66);
            facet(tone(0xffb7e5dc,0xff77b1aa),336,69,344,60,354,54,346,66,342,65,340,70,334,75);
            facet(tone(0xffcaede4,0xff72b0a6),316,57,319,62,322,63,328,72,323,69,320,68,317,63);
            facet(tone(0xffadd8cd,0xff559b95),305,62,301,68,302,71,294,78,291,83,292,77,298,71,298,67);
            facet(tone(0xff408d83,0xff245b61),311,65,309,74,305,76,301,85,309,81,314,72,321,73,318,70);
            gradient(276,101,344,70,
                    tone(0xffb4dbbe,0xff68b4a6),tone(0xff6ca98c,0xff30716f),
                    tone(0xff2e7862,0xff113a43));
            shape(238,109,272,99,287,94,300,86,310,83,325,73,330,74,340,69,
                    344,71,356,65,362,67,362,110);
            gradient(0,76,0,109,tone(0x00ddf7e5,0x0038595a),tone(0xaff3f9df,0x859ae4d1));
            c.drawRect(160,76,W,111,p);
        }

        private void water() {
            gradient(0,HORIZON,0,H,
                    tone(0xffcdf3d8,0xff7eddc9),tone(0xff63c5ac,0xff26887e),
                    tone(0xff2da28f,0xff146059),tone(0xff156f68,0xff083c3e));
            c.drawRect(0,HORIZON,W,H,p);
            // Inverted silhouettes blurred by distance, then broken by ripples.
            gradient(0,108,0,174,tone(0xa66bad9a,0xa6256866),tone(0x58509281,0x581a4d54),0x00156f68);
            shape(235,109,264,122,277,127,278,131,292,142,299,147,302,147,310,159,
                    319,155,329,142,347,149,359,156,359,109);
            shape(134,109,183,149,195,147,203,153,212,143,218,145,226,132,
                    237,132,247,123,255,121,269,109);
            gradient(0,109,0,169,
                    tone(0x9bfdf4cc,0x9bb9f4e9),tone(0x6dfff5c2,0x6dcff7ec),
                    tone(0x00ffefb4,0x0055dbb7));
            shape(249,109,269,109,276,160,246,168);
            for(int n=0;n<54;n++) {
                float x=164+random.nextFloat()*190;
                float d=random.nextFloat(),y=110+d*79;
                float length=(.45f+d)*(3+random.nextFloat()*21);
                dash(x,y,length,.45f+d*.46f,n%3==1?0x33a2efd2:0x1f226649);
            }
            for(int n=0;n<28;n++) {
                float t=n/28f,y=110+9*t+57*t*t;
                float len=.8f+(1-t)*(4+13*random.nextFloat());
                float x=SUN+(random.nextFloat()-.5f)*(7+13*t)-len*.5f;
                dash(x,y,len,.65f+.65f*random.nextFloat(),n<17?tone(0xd6fffad6,0xd6d7fff3):tone(0x91ffffec,0x91bffdeb));
            }
            dash(236,120,14,.7f,tone(0x9cfaf9da,0x9cd0f3ea));dash(249,142,5,.78f,tone(0xa7fffad8,0xa7d5f6f0));
            dash(239,150,10,.85f,0x8ce2fff1);dash(229,152,13,.6f,0x63d9fbec);
            dash(263,173,8,1,0x77f7fff5);
        }
        private void pine(float x,float y,float h) {
            float w=h*.18f;
            // Each branch gets its own incline so that the skyline is organic.
            path.rewind();path.moveTo(x,y-h);
            for(int side=-1;side<=1;side+=2) {
                path.moveTo(x,y-h);
                for(int j=0;j<7;j++) {
                    float k=j/7f;
                    float dx=side*w*(.25f+k*.78f)*(.8f+.32f*random.nextFloat());
                    float dy=y-h*(.78f-.12f*j);
                    path.lineTo(x+dx*.77f,dy-h*.052f);
                    path.lineTo(x+dx,dy);
                    path.lineTo(x+dx*.36f,dy-h*.024f);
                }
                path.lineTo(x,y);path.close();
            }
            c.drawPath(path,p);
            c.drawRect(x-.012f*h,y-.23f*h,x+.012f*h,y+.014f*h,p);
        }
        private void wood(int count,float x,float y,float end,float bottom,float ht) {
            for(int i=0;i<count;i++) {
                float f=(i+random.nextFloat())/count;
                float height=ht*(.25f+.75f*f)*(.25f+.75f*random.nextFloat());
                pine(x+(end-x)*f,y+(bottom-y)*f,height);
            }
        }
        private void shores() {
            gradient(0,79,0,110,tone(0xff2c795f,0xff0e403d),tone(0xff7dba92,0xff38756b));
            shape(153,74,188,78,203,82,211,87,230,92,239,100,270,108,270,109,153,109);
            gradient(0,75,0,111,tone(0xff17664f,0xff09352f),tone(0xff57a97b,0xff356b5f));
            shape(261,109,288,101,301,95,309,94,320,87,330,86,347,75,362,74,362,109);
            wood(48,284,105,362,79,9);
            dash(230,109,61,.66f,tone(0xfff2ffe3,0xff92d6c7));
            // Two narrow headlands enclose the light on the lake.
            gradient(0,108,0,166,tone(0xbd358265,0xbd154d49),tone(0x56246755,0x560d413d),0x0016594b);
            shape(170,110,242,111,242,114,229,116,209,124,225,125,190,145,168,154);
            shape(357,108,283,112,283,115,311,122,305,124,335,141,362,161);
            gradient(0,69,0,116,tone(0xff125637,0xff0a2e2b),tone(0xff298260,0xff145349));
            shape(281,114,305,105,316,101,340,88,348,83,366,74,366,114);
            wood(58,283,114,363,82,17);
            dash(281,114,24,.64f,tone(0xbbd7ffe7,0xbbaae2cd));
            gradient(135,78,226,112,
                    tone(0xff103f37,0xff092a28),tone(0xff145d45,0xff103c38),
                    tone(0xff2c8762,0xff164f44));
            shape(52,78,147,69,166,75,174,80,186,86,193,92,211,99,222,106,
                    234,109,243,113,52,113);
            wood(56,242,115,159,78,19);
            dash(218,113,25,.66f,0xbff1ffed);
            dash(215,116,15,.7f,0x75d5ffdc);
            gradient(0,96,0,144,tone(0xff104d3c,0xff072722),tone(0xff176f4d,0xff16483c));
            shape(52,91,163,93,185,101,198,107,202,112,211,115,222,121,
                    211,123,169,122,200,130,172,130,52,126);
            wood(24,211,117,157,99,23);
            gradient(0,122,0,180,tone(0xb0175b49,0xb0072923),0x00104737);
            shape(115,120,222,122,211,127,190,130,204,135,169,159,115,162);
            // Framing trees in the lower-right corner.
            gradient(0,93,0,166,tone(0xff176849,0xff0c312e),tone(0xff104e3d,0xff0a3832));
            shape(362,94,362,168,318,156,331,146,314,145,306,139,319,135,318,130,
                    336,121,345,107);
            wood(22,311,141,359,110,28);
            pine(343,130,36);pine(351,123,44);
            gradient(0,139,0,185,tone(0xc40b5847,0xc4052828),0x13104d40);
            shape(308,140,359,141,359,189,343,177,348,172,327,160,327,154,313,152,325,147);
            dash(301,140,17,.62f,0x91d4ffe4);dash(304,143,10,.85f,0x93b9efce);
            gradient(0,109,0,188,tone(0xff0d4633,0xff062520),tone(0xff092f29,0xff041917));
            shape(359,113,352,129,348,138,337,146,326,158,313,164,321,168,
                    305,177,295,181,277,190,358,190);
            wood(24,304,180,360,135,21);
            pine(351,161,83);pine(342,164,54);pine(334,167,65);
            pine(326,171,35);pine(316,175,30);pine(309,177,14);
            gradient(0,120,0,190,tone(0xff10503e,0xff092d27),tone(0xff0e3a30,0xff061e1a));
            shape(52,119,158,125,169,136,181,142,198,158,222,165,209,169,224,179,248,190,52,190);
            wood(21,210,167,162,137,31);
            pine(178,153,42);pine(195,163,34);pine(202,163,17);
        }
        private void yacht() {
            c.save();c.translate(281,151);
            // Independent sizing prevents a stretched boat in landscape.
            c.scale(Math.min(1f,1f/aspect),Math.min(1,aspect));
            color(0x651d6c56);c.drawOval(-20,-1,23,1.8f,p);
            dash(-45,-1,31,.64f,0x93dcffea);dash(-33,.7f,24,.67f,0xc2f6fff2);
            dash(-10,2,24,.85f,0xd1efffe9);dash(-7,4,15,1,0x97dbf3e5);
            facet(0x46eefff6,-11,6,12,6,-2,24);
            dash(-12,7,12,.78f,0xc6ddffec);dash(2,7,7,.7f,0xa8edfff8);
            dash(-8,9,18,.74f,0x98e3fff5);dash(-2,12,9,.94f,0xa5e3ffee);
            dash(-6,15,7,.8f,0x86dffff1);dash(-2,18,4,.76f,0x6ddffbef);
            // Main sail and jib, separated by a narrow sliver of sky.
            color(0xff175347);p.setStrokeWidth(.85f);c.drawLine(-1,-34,-1,-3,p);
            facet(tone(0xffffb748,0xffa1ebd7),-.7f,-34,-9,-32,-.7f,-30);
            gradient(-13,-25,-1,-6,0xffffffff,tone(0xfffffbe5,0xffdef8ef),tone(0xffc9f0e3,0xff96d3c4));
            path.rewind();path.moveTo(-2,-30);path.quadTo(-8,-15,-16,-7);
            path.quadTo(-10,-8,-2,-6);path.close();c.drawPath(path,p);
            facet(tone(0xfffcffff,0xffeafff5),.1f,-29,15,-6,.5f,-6);
            facet(tone(0xffd4efe9,0xff84c7bc),1,-27,15,-6,10,-6);
            facet(tone(0xff0e4837,0xff042d25),-17,-4,19,-5,12,0,-11,0);
            facet(tone(0xfffffce8,0xffc2f3e2),-18,-4.8f,4,-4.3f,20,-5.6f,16,-2.6f,2,-1.6f,-15,-2.4f);
            c.restore();
        }
    }
}
