package cn.zhihua.focus;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Additional signals for the five shopping and lifestyle apps. Stores no labels or IDs. */
final class StoreFeed {
    static final String RED="com.xingin.xhs", PDD="com.xunmeng.pinduoduo",
            TAO="com.taobao.taobao", JD="com.jingdong.app.mall", MT="com.sankuai.meituan";
    static final List<String> PACKAGES=Arrays.asList(RED,PDD,TAO,JD,MT);
    static String name(String pkg) {
        switch(pkg) {
            case RED: return "小红书";
            case PDD: return "拼多多";
            case TAO: return "淘宝";
            case JD: return "京东";
            case MT: return "美团";
            default: return "";
        }
    }
    static boolean useHome(String pkg,FeedRule.Result r) {
        return (TAO.equals(pkg) || MT.equals(pkg)) && r==FeedRule.Result.STORE_FEED;
    }
    private boolean transaction, product, videoTab, selectedVideo, navSelected, preview, commentBox;
    private boolean railAction, fullPlayer, timeBar, recognisable;
    boolean detailFeed, recentVideoEvidence, tappedVideo;
    private int icons, iconX=-1;
    private final int[] row=new int[6];

    static boolean feedScreen(String pkg,String cls) {
        if(!PACKAGES.contains(pkg)) return false;
        String name=cls.substring(cls.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        return name.equals("shortvideoactivity") || name.equals("videofeedactivity")
                || name.equals("shortvideofeedactivity") || name.equals("videoflowactivity");
    }

    static boolean redDetail(String pkg,String cls) {
        return RED.equals(pkg) && cls.endsWith(".matrix.detail.activity.DetailFeedActivity");
    }

    boolean videoEvidence() { return timeBar || fullPlayer || preview; }

    static boolean tab(CharSequence text) {
        if(text==null || text.length()>22) return false;
        String s=text.toString().trim().replaceFirst("^(已选中|未选中)[，, ]*", "");
        if(s.equalsIgnoreCase("video") || s.equalsIgnoreCase("videos") || s.equalsIgnoreCase("watch videos")) return true;
        return s.equals("视频") || s.startsWith("视频，") || s.startsWith("多多视频")
                || s.startsWith("逛逛") || s.equals("短视频") || s.startsWith("看视频")
                || s.startsWith("京东视频") || s.startsWith("视频赚") || s.startsWith("美团视频")
                || s.startsWith("视频,") || s.equals("视频号") || s.equals("视频领现金");
    }

    void node(String cls,String id,int x,int y,int w,int h,boolean clickable) {
        String k=(cls+" "+id).toLowerCase(Locale.ROOT);
        if(k.contains("pay_keyboard") || k.contains("checkout") || k.contains("submit_order")) transaction=true;
        if(w>=72 && h>=55 && (k.contains("video_player") || k.contains("video_surface")
                || k.contains("videoview") || k.contains("surfaceview") || k.contains("textureview"))) fullPlayer=true;
        if(y>=62 && w>=55 && (k.contains("seekbar") || k.contains("seek_bar") || k.contains("video_progress"))) timeBar=true;
        if(x<78 || y<23 || y>90 || w>22 || h>16 || w<3 || h<2) return;
        if(k.contains("like") || k.contains("comment") || k.contains("share") || k.contains("favorite")) railAction=true;
        if(!clickable && !k.contains("imageview") && !k.contains("button")) return;
        if(iconX>=0 && Math.abs(iconX-x)>6) return;
        if(icons==row.length) return;
        for(int i=0;i<icons;i++) if(Math.abs(y-row[i])<6) return;
        row[icons++]=y;
        iconX=x;
    }

    void label(CharSequence text,int x,int y,boolean selected) {
        if(text==null || text.length()==0 || text.length()>36) return;
        String s=text.toString().trim();
        if(s.isEmpty()) return;
        String en=s.toLowerCase(Locale.ROOT);
        switch(en) {
            case "order details": case "confirm order": case "check out": case "shipping address":
            case "delivery address": case "place order": case "payment successful": case "pay now":
            case "checkout": case "payment method": transaction=true;return;
            case "add to cart": case "buy now": case "add to bag":
                if(y>76) product=true; return;
            case "play video": case "pause video": case "video player": preview=true;break;
            case "add a comment": case "write a comment": if(y>65) commentBox=true;break;
            case "home": case "cart": case "profile": case "messages":
                if(selected && y>=82) navSelected=true;break;
        }
        if(s.equals("确认订单") || s.startsWith("提交订单") || s.startsWith("确认付款")
                || s.equals("收货地址") || s.startsWith("立即支付") || s.startsWith("去结算")
                || s.equals("选择支付方式") || s.equals("订单详情") || s.equals("联系商家")
                || s.equals("支付方式") || s.equals("申请退款") || s.equals("修改地址")
                || s.equals("外卖订单") || s.equals("配送地址") || s.equals("确认收货")
                || s.equals("查看物流") || s.equals("发票信息") || s.equals("支付成功")) transaction=true;
        if(y>76 && (s.startsWith("加入购物车") || s.equals("加购") || s.equals("立即购买")
                || s.equals("立即抢购") || s.equals("马上抢") || s.startsWith("发起拼单")
                || s.equals("单独购买") || s.equals("去拼单") || s.equals("立即预订")
                || s.equals("立即下单") || s.equals("进店逛逛") || s.equals("店铺客服"))) product=true;
        if(y>65 && (s.startsWith("说点什么") || s.startsWith("写评论") || s.startsWith("发条评论")
                || s.startsWith("留下你的") || s.startsWith("善语") || s.startsWith("说点儿什么"))) commentBox=true;
        if(s.startsWith("上滑看") || s.contains("滑动切换视频") || s.contains("上滑查看更多视频")) recognisable=true;
        if(s.equals("播放视频") || s.equals("暂停播放") || s.equals("点击暂停") || s.equals("视频播放器")) preview=true;
        boolean active=selected || s.contains("已选中") && !s.contains("未选中");
        if(y<82) return;
        boolean feed=tab(s);
        if(feed) { videoTab=true; if(active) selectedVideo=true; }
        if(active && (s.startsWith("首页") || s.startsWith("购物车") || s.equals("我的")
                || s.startsWith("我的淘宝") || s.startsWith("我的京东") || s.startsWith("消息")
                || s.startsWith("个人中心"))) navSelected=true;
    }

    boolean protectedPage(){ return transaction || product || navSelected && !selectedVideo; }
    boolean matches(String pkg,boolean dedicated,boolean player,boolean pager,boolean flipped,
                    boolean rail,int counts,boolean header,boolean follow) {
        if(!PACKAGES.contains(pkg) || protectedPage()) return false;
        boolean media=fullPlayer || player || timeBar || preview;
        boolean column=rail || counts>=3 || icons>=3 && (railAction || follow || commentBox || media);
        if(dedicated) return true;
        if(RED.equals(pkg) && pager && commentBox && (detailFeed || flipped || recentVideoEvidence)
                && (media || recentVideoEvidence)) return true;
        if((TAO.equals(pkg) || MT.equals(pkg) || JD.equals(pkg) || PDD.equals(pkg))
                && (selectedVideo || tappedVideo) && (pager && (follow || header || media || flipped)
                || (follow && header) || column || media && commentBox)) return true;
        if(recognisable && (column || media || pager)) return true;
        if(selectedVideo && (column || media && (pager || flipped || follow))) return true;
        if(column && (media || commentBox && follow || videoTab && (follow || header || flipped))) return true;
        return flipped && pager && media && (commentBox || railAction || icons>=2);
    }
    String info() {
        return " shop="+(transaction?"pay":product?"product":navSelected?"nav":"ok")
                +" tab="+videoTab+"/"+selectedVideo+" icons="+icons+"/"+railAction
                +" player="+fullPlayer+"/"+timeBar+"/"+preview+" comments="+commentBox
                +" detail="+detailFeed+" held="+recentVideoEvidence+" tap="+tappedVideo;
    }
}
