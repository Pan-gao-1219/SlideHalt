package cn.zhihua.focus;

import java.util.Locale;
import java.util.regex.Pattern;

/** Contains no Android dependencies. Only flags and geometry survive a scan. */
final class FeedRule {
    enum Result { NONE, CHANNELS, SHORT_PAGER, ACTION_RAIL, DOUYIN, AFTER_SCROLL, REPEATED, STORE_FEED }
    final StoreFeed store=new StoreFeed();
    boolean dedicated;
    private static final Pattern COUNT = Pattern.compile(
        "^(?:按钮|未选中|已选中|未|已|取消|点击|双击|[，,·:： ]|[0-9.万千亿+]|条|次|人|个)*+"
        +"(点赞|喜欢|赞|评论|收藏|分享|转发|推荐|like|comment|save|share)s?"
        +"(?:按钮|数|未选中|已选中|[，,·:： 0-9.万千亿kwm+]|条|次|人|个|获赞|点按两次即可激活)*+$");
    private static final Pattern NUMBER=Pattern.compile("^[0-9][0-9,.]{0,8}[万千亿kwm]?[+]?$");
    private static final int LIKE=1, COMMENTS=2, SAVE=4, SHARE=8;
    private int actions, topY=101, bottomY=-1;
    boolean sensitive, video, feed, pager, shortPager, recommended, longForm, image;
    private boolean follow, headerFollow, headerRecommend, homeTab, extraTab, liveCard;
    private final int[] countRows=new int[5];
    private int rows;

    static boolean channels(String pkg, String activity) {
        return "com.tencent.mm".equals(pkg) && (activity.endsWith(".FinderHomeUI")
                || activity.endsWith(".FinderHomeAffinityUI"));
    }

    // Coordinates are percentages of the active window, not the physical display.
    void node(String cls, String id, int w, int h, boolean scrollable) {
        String k = (cls + " " + id).toLowerCase(Locale.ROOT);
        if (k.contains("password") || k.contains("pay_keyboard")) sensitive = true;
        boolean full = w >= 75 && h >= 63;
        if (full && (k.contains("viewpager") || k.contains("view_pager")
                || k.contains("verticalpager") || k.contains("recyclerview") && scrollable)) {
            pager = true;
        }
        if (full && (k.contains("surfaceview") || k.contains("textureview")
                || k.contains("videoview") || k.contains("video_view") || k.contains("player"))) {
            video = true;
        }
        if (full && (k.contains("short_video") || k.contains("shortvideo")
                || k.contains("video_feed") || k.contains("videofeed")
                || k.contains("reels_viewer") || k.contains("vertical_video"))) {
            feed = true;
            if (k.contains("pager") || k.contains("recyclerview") && scrollable) shortPager = true;
        }
    }

    void label(CharSequence label, int x, int y, boolean control) {
        if (label == null || label.length() > 36 || label.length() == 0) return;
        String s = label.toString().trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return;
        if (y<17) {
            if (s.equals("关注") || s.startsWith("关注，")) headerFollow=true;
            if (s.equals("推荐") || s.startsWith("推荐，")) headerRecommend=true;
            if (s.equals("同城") || s.equals("精选") || s.equals("商城") || s.equals("热点")
                    || s.equals("直播") || s.equals("团购") || s.equals("朋友")) extraTab=true;
        }
        if (y>82 && x<36 && s.startsWith("首页")) homeTab=true;
        if (y>=17 && (s.contains("进入直播间") || s.contains("点击进入直播")
                || s.contains("点击进直播") || s.equals("直播中") || s.contains("正在直播")
                || s.contains("进直播间") || s.contains("点击观看直播"))) liveCard=true;
        switch (s) {
            case "付款码": case "收付款": case "扫一扫": case "银行卡": case "确认支付":
            case "支付密码": case "发送": case "按住 说话": case "切换到语音输入":
            case "切换到键盘": case "表情": case "通讯录": case "聊天信息":
            case "搜索结果": case "会话": case "文件传输助手": case "朋友圈":
                sensitive = true; return;
            case "选集": case "课程目录": case "章节": case "倍速播放": case "课时":
            case "播放列表": case "分集": case "自动连播": case "弹幕设置":
                longForm = true; return;
            case "图文": case "图片浏览": case "查看原图": case "保存图片": case "相册":
                image = true; return;
            case "短视频": case "shorts": case "reels": case "上下滑动切换视频":
            case "上滑看下一个": case "滑动查看更多视频": case "短视频播放器":
                if (y < 22 || y > 65 || s.length() > 5) feed = true;
                return;
            case "视频播放": case "播放视频": case "暂停视频": case "视频播放器":
            case "暂停播放": case "视频进度": case "视频进度条": case "video player":
            case "全屏观看":
                video = true; return;
            case "推荐": case "精选": case "for you": case "视频号":
                if (y < 21) recommended = true;
                if (y < 21 || !s.equals("推荐")) return;
                break;
            case "关注": case "关注作者": case "关注按钮": case "follow":
                if (y < 22 || x > 69) follow = true;
                return;
        }
        if (!control || x < 72 || y < 17 || y > 94) return;
        if (x>=80 && rows<countRows.length && NUMBER.matcher(s).matches()) {
            for(int i=0;i<rows;i++) if(Math.abs(countRows[i]-y)<6) return;
            countRows[rows++]=y;
            return;
        }
        if (!COUNT.matcher(s).matches()) return;
        int a;
        if (s.contains("评论") || s.contains("comment")) a = COMMENTS;
        else if (s.contains("收藏") || s.contains("save")) a = SAVE;
        else if (s.contains("分享") || s.contains("转发") || s.contains("share")) a = SHARE;
        else a = LIKE;
        topY = Math.min(topY, y);
        bottomY = Math.max(bottomY, y);
        actions |= a;
    }

    Result decide(boolean channels, boolean recentPage, boolean repeated, boolean requireSwipe) {
        return decide("",channels,recentPage,repeated,requireSwipe);
    }

    Result decide(String pkg, boolean channels, boolean recentPage, boolean repeated, boolean requireSwipe) {
        if (sensitive || longForm || (requireSwipe && !recentPage)) return Result.NONE;
        boolean douyin="com.ss.android.ugc.aweme".equals(pkg) || "com.ss.android.ugc.aweme.lite".equals(pkg);
        int n = Integer.bitCount(actions);
        boolean tallRail=n>=3 && bottomY-topY>=12;
        // A recommendation feed can contain live previews or photo cards without a player.
        if (douyin && headerFollow && headerRecommend && (liveCard || homeTab || extraTab || tallRail))
            return Result.DOUYIN;
        if (douyin && recommended && follow && liveCard && !image) return Result.DOUYIN;
        if (image) return Result.NONE;
        if (channels) return Result.CHANNELS;
        boolean rail = n >= 3 && bottomY - topY >= 13 && (actions & COMMENTS) != 0;
        if (StoreFeed.PACKAGES.contains(pkg)) {
            if (store.protectedPage()) return Result.NONE;
            if (StoreFeed.TAO.equals(pkg) && pager && headerFollow && headerRecommend
                    && extraTab && !homeTab) return Result.STORE_FEED;
            if (store.matches(pkg,dedicated,video,pager,recentPage,rail,rows,recommended,follow))
                return Result.STORE_FEED;
        }
        if (shortPager) return Result.SHORT_PAGER;
        // Douyin 41.6 exposes a rail and headers but no player, pager or scroll event.
        if (douyin && recommended && follow && tallRail) return Result.DOUYIN;
        if (rail && (feed || video && (pager || recommended)
                || (pager || n==4) && recommended && follow)) return Result.ACTION_RAIL;
        if (recentPage && rows>=3 && (video || feed) && (pager || recommended))
            return Result.AFTER_SCROLL;
        if (recentPage && ((rail && (video || pager || recommended))
                || (pager && (video || feed) && n >= 2 && bottomY - topY >= 7)
                || (feed && video && pager))) return Result.AFTER_SCROLL;
        if (repeated && video && pager) return Result.REPEATED;
        return Result.NONE;
    }

    String signals(boolean channel, boolean swipe, Result result) {
        if(result==Result.STORE_FEED) return "识别到上下滑动的视频流";
        if(store.protectedPage()) return "商品、订单或其他非视频栏目，已放行";
        if(result==Result.DOUYIN) return "抖音推荐流 · "+(liveCard?"直播预览":image?"流内图文":"推荐栏与页面布局");
        if(sensitive || image || longForm) return "命中保护条件，已放行";
        return "视频流标记 "+yn(channel || feed || shortPager)
                +"  ·  播放器 "+yn(video)+"\n全屏翻页控件 "+yn(pager)
                +"  ·  近期翻页 "+yn(swipe)+"\n右侧互动按钮 "+Integer.bitCount(actions)
                +" 个  ·  计数行 "+rows+" 行";
    }
    private String yn(boolean value) { return value ? "有" : "无"; }

    String summary() {
        return "video="+video+" pager="+pager+" feed="+feed+" rail="+Integer.bitCount(actions)
                +" span="+Math.max(0,bottomY-topY)
                +" counts="+rows+" tabs="+recommended+"/"+follow+" header="+headerFollow+"/"+headerRecommend
                +" home="+homeTab+" extra="+extraTab+" live="+liveCard
                +" skip="+(sensitive?"protected":longForm?"course":image?"image":"none");
    }
}
