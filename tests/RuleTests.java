package cn.zhihua.focus;

import static cn.zhihua.focus.FeedRule.Result.*;

public final class RuleTests {
    static int passed;
    static void check(boolean ok,String test) {
        if(!ok) throw new AssertionError(test);
        System.out.println("PASS "+test);passed++;
    }
    static FeedRule rail(boolean player,boolean vertical) {
        FeedRule r=new FeedRule();
        r.label("点赞 1.2万",88,38,true);
        r.label("评论，348",89,vertical?49:38,true);
        r.label("收藏",90,vertical?60:38,true);
        r.label("分享",89,vertical?71:38,true);
        r.node("androidx.viewpager.widget.ViewPager","",100,95,true);
        if(player) r.node("android.view.SurfaceView","",100,95,false);
        return r;
    }
    static void historyChecks() {
        RecordBook book=new RecordBook();
        java.time.LocalDate day=java.time.LocalDate.of(2024,2,29);
        check(book.day(day).counts[0]==0 && book.month(day).sorted(0).isEmpty(),"empty history");
        check(RecordBook.band(0)==0 && RecordBook.band(23)==6,"hour boundaries");
        check(RecordBook.band(5)==0 && RecordBook.band(6)==1 && RecordBook.band(9)==2,
                "time bands begin at exact hour");
        book.add(day,"b",0,0,2);
        book.add(day,"a",0,5,2);
        book.add(day,"a",0,5,1);
        book.add(day,"b",1,0,7);
        book.add(day,"c",2,2,1);
        book.add(day.minusDays(1),"d",0,4,10);
        book.add(day.plusDays(1),"e",0,5,12);
        book.add(day.minusYears(1),"e",0,0,9);
        book.add(day,"bad",0,0,-1);
        book.add(day,"bad",4,0,3);
        book.add(day,"bad",0,7,3);
        RecordBook.Totals t=book.day(day);
        check(t.counts[0]==5 && t.counts[1]==7 && t.counts[2]==1,"three actions tracked separately");
        check(book.month(day).counts[0]==15 && book.month(day.plusDays(1)).counts[0]==12,"leap month rollover");
        check(book.month(day.minusYears(1)).counts[0]==9,"same month different year");
        check(t.sorted(0).equals(java.util.Arrays.asList("a","b")) && t.apps.get("a")[0]==3,"app ranking by selected action");
        check(t.sorted(1).size()==1 && t.sorted(1).get(0).equals("b"),"empty apps excluded");
        check(t.insight(0).contains("60%") && t.insight(0).contains("晚上"),"peak based on counts");
        check(t.insight(2).contains("满 3 次"),"no premature conclusions");
        book.add(day,"b",0,0,1);
        check(t.insight(0).contains("并列") && t.sorted(0).get(0).equals("a"),"ties stable and disclosed");
        java.time.LocalDate boundary=java.time.LocalDate.of(2025,1,1);
        check(RecordBook.bar(boundary,false,0).equals(boundary.minusDays(2)),"week begins Monday across year");
        check(RecordBook.bar(boundary,false,6).equals(boundary.plusDays(4)),"week ends Sunday");
        check(RecordBook.bar(day,true,5).getMonthValue()==6,"first half of year");
        check(RecordBook.bar(day.plusMonths(6),true,0).getMonthValue()==7,"second half of year");
        check(RecordBook.from(boundary,boundary).equals(boundary.minusDays(2))
                && RecordBook.until(boundary,boundary).equals(boundary.plusDays(1)),"cross-year query skips future");
        check(RecordBook.until(day,boundary).equals(java.time.LocalDate.of(2024,7,1)),"historical semester range");
        check(ReminderText.clean(" \n ","default").equals("default"),"blank reminder falls back");
        check(ReminderText.clean(" A\nB ","default").equals("A B"),"normalize whitespace");
        check(ReminderText.expand("{应用} 第{今日次数}次 · {应用}","微信",12).equals("微信 第12次 · 微信"),"placeholders");
        check(ReminderText.expand("{今日次数}","微信",0).equals("—"),"unavailable counter");
        check(ReminderText.interval(99)==0 && ReminderText.interval(120)==3,"interval validation");
        BannerTime timer=new BannerTime();
        check(timer.begin(1000,1010,false,true,10) && timer.remaining(1010)==1790,"exit uses short timeout");
        check(!timer.begin(2000,2100,false,true,10) && timer.remaining(2100)==700,"repeat cannot extend exit");
        check(!timer.begin(2100,4050,false,true,15),"drop stale banner after suspension");
        check(timer.begin(5000,5010,false,true,45) && timer.remaining(7600)==0,"long exit bounded");
        check(timer.begin(8000,8000,true,true,10) && timer.remaining(8000)==4200,"short reminder unchanged");
        check(timer.begin(13000,13000,true,true,55) && timer.remaining(13000)==6500,"long reminder unchanged");
        timer.clear();
        check(timer.remaining(13000)==0,"cancel reminder");
        Recheck reminders=new Recheck();reminders.afterAction(1000,true,60000);
        check(reminders.suppress(60999) && !reminders.suppress(61000),"custom reminder interval");
        reminders.afterAction(1000,false,60000);
        check(!reminders.suppress(3700),"custom interval independent of exits");
        ExitCheck probe=new ExitCheck();
        check(!probe.sample(ExitCheck.State.FEED) && !probe.sample(ExitCheck.State.SAME_WINDOW_CLEAR),"single transient state ignored");
        check(!probe.sample(ExitCheck.State.UNKNOWN) && !probe.sample(ExitCheck.State.SAME_WINDOW_CLEAR),"unknown resets same-window evidence");
        check(probe.sample(ExitCheck.State.SAME_WINDOW_CLEAR) && !probe.sample(ExitCheck.State.LEFT),"two clear samples count once");
        probe=new ExitCheck();
        check(!probe.sample(ExitCheck.State.FEED) && probe.sample(ExitCheck.State.LEFT)
                && !probe.sample(ExitCheck.State.LEFT),"fallback exit counts once");
    }
    static void focusChecks() throws Exception {
        long wall=1700000000000L,tick=8450000L;
        FocusWindow timer=FocusWindow.start(25,wall,tick,5);
        check(timer.left(tick)==1500000L,"timer duration");
        check(timer.left(tick+1499999)==1 && timer.left(tick+1500000)==0,"timer cutoff");
        check(FocusWindow.clock(1).equals("00:01") && FocusWindow.clock(0).equals("00:00"),"no early expiry");
        check(FocusWindow.clock(86400000L).equals("24:00:00"),"24 hour limit");
        check(FocusWindow.restore(timer.encode(),wall+90000000L,tick+30000L,5).left(tick+30000)==1470000,"forward clock adjustment ignored");
        check(FocusWindow.restore(timer.encode(),wall-3600000L,tick+30000L,5).left(tick+30000)==1470000,"backward clock adjustment ignored");
        check(FocusWindow.restore(timer.encode(),wall-1,tick+1500001L,5)==null,"expired after app restart");
        FocusWindow reboot=FocusWindow.restore(timer.encode(),wall+60000L,30000L,6);
        check(reboot.left(30000)==1440000L && reboot.boot==6,"restore on reboot");
        check(FocusWindow.restore(reboot.encode(),wall+99000000L,40000L,6).left(40000)==1430000L,"reboot anchoring");
        check(FocusWindow.restore(timer.encode(),wall+2000000,10000L,6)==null,"expired during reboot");
        check(FocusWindow.restore(timer.encode(),wall-7200000,30000L,6).left(30000)==1500000L,"bounded if reboot clock wrong");
        check(FocusWindow.restore("bad",wall,tick,5)==null,"invalid timer");
        for(int invalid:new int[]{0,-1,1441}) {
            boolean rejected=false;
            try {FocusWindow.start(invalid,wall,tick,1);} catch(IllegalArgumentException expected) {rejected=true;}
            check(rejected,"invalid duration "+invalid);
        }
        char[] sample="00283714".toCharArray();
        check(PinProof.valid(sample) && !PinProof.valid("12345".toCharArray())
                && !PinProof.valid("1234567890123".toCharArray()) && !PinProof.valid("124567A".toCharArray()),"PIN format");
        String proof=PinProof.create(sample);
        check(!proof.equals(PinProof.create(sample)),"unique salt");
        check(PinProof.matches(sample,proof),"correct PIN with leading zeros");
        check(!PinProof.matches("00283715".toCharArray(),proof),"wrong PIN");
        check(!PinProof.matches(sample,"invalid") && !PinProof.matches(sample,null),"invalid stored PIN");
    }
    static void compatibilityChecks() {
        String[][] brands={{"Redmi","XIAOMI"},{"POCO","XIAOMI"},{"OPPO","OPPO"},{"OnePlus","OPPO"},
                {"realme","OPPO"},{"ViVo","VIVO"},{"iQOO","VIVO"},{" HONOR ","HONOR"},
                {"HUAWEI","HUAWEI"},{"Samsung","SAMSUNG"},{"Google","PIXEL"},{"Unknown","GENERIC"}};
        for(String[] row:brands) check(DeviceProfile.identify(row[0],"other").name().equals(row[1]),"setup "+row[0]);
        check(DeviceProfile.identify("honor","Huawei")==DeviceProfile.HONOR,"brand before manufacturer");
        check(DeviceProfile.identify(null,"vivo")==DeviceProfile.VIVO,"manufacturer fallback");
        for(String pkg:new String[]{"com.miui.home","com.oplus.launcher","com.bbk.launcher",
                "com.hihonor.systemmanager","com.huawei.android.launcher","com.samsung.android.incallui",
                "com.google.android.apps.nexuslauncher"}) check(DeviceProfile.protectedSystemApp(pkg),"exclude "+pkg);
        check(!DeviceProfile.protectedSystemApp("com.tencent.mm"),"regular apps selectable");
        check(ReminderText.expand("{app} {应用} {count} {今日次数}","Test",5).equals("Test Test 5 5"),"mixed-language tokens");
        check(ReminderText.usesCount("Today #{count}") && ReminderText.usesCount("{今日次数}"),"both counters recognized");
        FeedRule en=new FeedRule();
        en.node("ViewPager","",100,92,true);
        en.label("Short video player",45,70,false);
        en.label("Like, 4.2K",88,35,true);
        en.label("67 comments",90,51,true);
        en.label("Share, button",89,70,true);
        check(en.decide(false,false,false,false)==ACTION_RAIL,"English actions and count");
        check(en.decide(false,false,false,true)==NONE,"English practice waits for swipe");
        check(en.decide(false,true,false,true)==ACTION_RAIL,"English practice after swipe");
        check(en.englishSignals(false,true,ACTION_RAIL).contains("Side buttons 3"),"English diagnostics");
        for(String label:new String[]{"Confirm payment","Payment method","Send message","Chat history",
                "Search results","Course outline","Playback speed","Gallery","Chapters","Photo album"}) {
            FeedRule page=rail(true,true);page.label(label,13,60,true);
            check(page.decide(false,true,true,false)==NONE,"protect "+label);
        }
        for(String title:new String[]{"Shipping address","Check out","Buy now","Add to cart","Payment successful"}) {
            FeedRule page=rail(true,true);page.store.label(title,45,90,true);
            check(page.decide(StoreFeed.TAO,false,true,true,false)==NONE,"protect "+title);
        }
        check(StoreFeed.tab("Watch videos") && !StoreFeed.tab("Video courses"),"English video tab");
        FeedRule ordinary=new FeedRule();
        ordinary.label("Shorts",50,92,true);
        ordinary.label("Like",84,50,true);
        ordinary.label("Comment",84,51,true);
        ordinary.label("Share",84,52,true);
        check(ordinary.decide(false,false,false,false)==NONE,"ordinary page with Shorts tab");
    }

    public static void main(String[] args) throws Exception {
        compatibilityChecks();
        focusChecks();
        historyChecks();
        FeedRule tb=new FeedRule();
        tb.pager=true;
        tb.label("推荐",60,7,true);tb.label("关注",30,8,true);tb.label("直播",13,7,true);
        check(tb.decide(StoreFeed.TAO,false,false,false,false)==STORE_FEED,"Taobao pager and three channel tabs");
        check(tb.decide(StoreFeed.TAO,false,false,false,true)==NONE,"Taobao respects swipe mode");
        check(StoreFeed.useHome(StoreFeed.TAO,STORE_FEED) && StoreFeed.useHome(StoreFeed.MT,STORE_FEED),"shopping tab consumed back");
        check(!StoreFeed.useHome(StoreFeed.JD,STORE_FEED) && !StoreFeed.useHome(StoreFeed.TAO,NONE),"home policy stays narrow");
        check(tb.decide(StoreFeed.TAO,false,true,false,false)==STORE_FEED,"Taobao full swipe and header");
        tb.store.label("首页",9,95,true);
        check(tb.decide(StoreFeed.TAO,false,true,true,false)==NONE,"Taobao selected home");
        FeedRule red=new FeedRule();
        red.pager=true;
        red.store.detailFeed=StoreFeed.redDetail(StoreFeed.RED,"com.xingin.matrix.detail.activity.DetailFeedActivity");
        red.store.label("说点什么",20,93,false);
        check(red.decide(StoreFeed.RED,false,false,false,false)==NONE,"RED note with comments");
        red.store.node("android.widget.SeekBar","",50,88,95,2,false);
        check(red.decide(StoreFeed.RED,false,false,false,false)==STORE_FEED,"RED note with timeline");
        red.label("查看原图",30,95,true);
        check(red.decide(StoreFeed.RED,false,false,false,false)==NONE,"RED gallery wins");
        FeedRule mt=new FeedRule();
        mt.pager=true;mt.label("推荐",63,8,true);
        mt.store.label("看视频",32,95,false);
        check(mt.decide(StoreFeed.MT,false,true,true,false)==NONE,"Meituan inactive tab");
        mt.store.tappedVideo=true;
        check(mt.decide(StoreFeed.MT,false,false,false,false)==STORE_FEED,"Meituan tapped video tab and header");
        mt.store.label("配送地址",12,35,false);
        check(mt.decide(StoreFeed.MT,false,true,true,false)==NONE,"Meituan delivery first");
        check(StoreFeed.tab("视频，已选中") && StoreFeed.tab("多多视频") && !StoreFeed.tab("商品视频"),"bottom video tabs");
        for(String app:StoreFeed.PACKAGES) {
            FeedRule homePage=new FeedRule();
            homePage.store.label("首页",10,94,true);
            homePage.store.label("视频",33,94,false);
            homePage.node("androidx.recyclerview.widget.RecyclerView","",95,87,true);
            check(homePage.decide(app,false,true,true,false)==NONE,app+" ordinary homepage");
            FeedRule product=rail(true,true);
            product.store.label("加入购物车",72,92,false);
            check(product.decide(app,false,true,true,false)==NONE,app+" product with video");
            FeedRule checkout=rail(true,true);
            checkout.store.label("提交订单",83,93,false);
            checkout.dedicated=true;
            check(checkout.decide(app,false,true,true,false)==NONE,app+" checkout priority");
            FeedRule featured=rail(false,true);
            featured.store.label("视频",30,94,true);
            check(featured.decide(app,false,false,false,false)==STORE_FEED,app+" selected video and controls");
            check(featured.decide(app,false,false,false,true)==NONE,app+" delayed action");
            FeedRule separate=new FeedRule();
            separate.dedicated=StoreFeed.feedScreen(app,"prefix.VideoFeedActivity");
            check(separate.decide(app,false,false,false,false)==STORE_FEED,app+" dedicated activity");
            separate.label("查看原图",54,88,true);
            check(separate.decide(app,false,true,true,false)==NONE,app+" image viewer");
            check(!StoreFeed.feedScreen(app,"prefix.VideoDetailActivity"),app+" ordinary details");
        }
        Recheck gate=new Recheck();
        check(gate.retryMs()==190 && gate.retryMs()==420,"retry a partially loaded window");
        check(gate.retryMs()==850 && gate.retryMs()==1450 && gate.retryMs()==-1,"bounded retry");
        gate.confirmed();
        check(gate.retryMs()==190,"stable page resets retries");
        gate.afterAction(1000,true);
        check(gate.suppress(15999) && !gate.suppress(16000),"repeat reminder on continued viewing");
        gate.afterAction(20000,false);
        check(gate.suppress(21000) && !gate.suppress(22700),"back action cooldown");
        gate.clear();
        check(!gate.suppress(21000),"other window not blocked by old cooldown");
        check(FeedRule.channels("com.tencent.mm","xxx.FinderHomeUI"),"WeChat home");
        check(!FeedRule.channels("com.other","xxx.FinderHomeUI"),"package mismatch");
        check(FeedRule.channels("com.tencent.mm","com.tencent.mm.plugin.finder.ui.FinderHomeAffinityUI"),"WeChat 8.0.80");
        check(!FeedRule.channels("com.tencent.mm","com.tencent.mm.ui.LauncherUI"),"WeChat non-feed home");
        FeedRule dy=new FeedRule();
        dy.label("推荐",60,8,true); dy.label("关注",30,8,true);
        dy.label("点赞",90,39,true); dy.label("评论",90,51,true); dy.label("收藏",90,63,true);
        String aweme="com.ss.android.ugc.aweme";
        check(dy.decide(aweme,false,false,false,false)==DOUYIN,"Douyin 41.6 no player or pager");
        check(dy.decide("com.other",false,false,false,false)==NONE,"scoped to Douyin");
        check(dy.decide(aweme,false,false,false,true)==NONE,"respect swipe setting");
        dy.label("图文",30,10,true);
        check(dy.decide(aweme,false,false,false,false)==DOUYIN,"photo inside Douyin feed");
        FeedRule preview=new FeedRule();
        preview.label("点击进入直播间",60,68,true);
        check(preview.decide(aweme,false,false,false,false)==NONE,"standalone livestream link");
        preview.label("关注",37,6,true); preview.label("推荐",80,6,true);
        check(preview.decide(aweme,false,false,false,false)==DOUYIN,"live preview in feed");
        check(preview.decide("com.tencent.mm",false,false,false,false)==NONE,"not a Douyin preview");
        preview.label("发送",84,86,true);
        check(preview.decide(aweme,false,false,false,false)==NONE,"chat has priority");
        FeedRule profile=new FeedRule();
        profile.label("关注",21,32,true); profile.label("推荐",47,11,true);
        profile.label("首页",11,94,true); profile.label("图文",17,41,true);
        check(profile.decide(aweme,false,false,false,false)==NONE,"standalone photo or profile");
        FeedRule home=new FeedRule();
        home.label("关注",36,7,true); home.label("推荐",71,7,true);
        check(home.decide(aweme,false,false,false,false)==NONE,"two tabs insufficient");
        home.label("首页",8,94,true);
        check(home.decide(aweme,false,false,false,false)==DOUYIN,"Douyin recommendation chrome");
        check(new FeedRule().decide(true,false,false,false)==CHANNELS,"dedicated feed");
        check(new FeedRule().decide(true,false,false,true)==NONE,"wait for swipe");
        check(rail(true,true).decide(false,false,false,false)==ACTION_RAIL,"video controls");
        check(rail(true,false).decide(false,false,false,false)==NONE,"horizontal controls");
        check(rail(false,true).decide(false,false,false,false)==NONE,"no media evidence");
        check(rail(true,true).decide(false,true,false,true)==ACTION_RAIL,"swipe mode");
        FeedRule counts=new FeedRule();
        counts.node("android.view.SurfaceView","",96,99,false);
        counts.node("androidx.viewpager.widget.ViewPager","",98,99,true);
        counts.label("3.2万",92,40,true);
        counts.label("3.2万",92,41,true);
        counts.label("237",92,51,true);
        check(counts.decide(false,true,false,false)==NONE,"duplicate count ignored");
        counts.label("520",93,62,true);
        check(counts.decide(false,false,false,false)==NONE,"counts alone ignored");
        check(counts.decide(false,true,false,false)==AFTER_SCROLL,"numeric controls and swipe");
        FeedRule semantic=new FeedRule();
        semantic.label("推荐",56,11,true); semantic.label("关注",32,11,true);
        semantic.label("未选中，点赞，4.5万，按钮",86,30,true);
        semantic.label("351 条评论",86,46,true);
        semantic.label("已收藏，按钮",86,56,true); semantic.label("分享",86,66,true);
        check(semantic.decide(false,false,false,false)==ACTION_RAIL,"obfuscated player and labels");
        for(String s:new String[]{"发送","收付款","确认支付","付款码","扫一扫","课程目录","选集","查看原图","相册","聊天信息","通讯录","播放列表","按住 说话"}) {
            FeedRule r=rail(true,true);
            r.label(s,16,60,false);
            check(r.decide(true,true,true,false)==NONE,"exclude "+s);
        }
        FeedRule r=new FeedRule();
        r.node("android.widget.ListView","",100,96,true);
        r.label("短视频",10,5,false);
        check(r.decide(false,true,true,false)==NONE,"list even with keyword");
        r.node("android.widget.FrameLayout","short_video_pager",100,88,true);
        check(r.decide(false,false,false,false)==SHORT_PAGER,"named full-screen pager");
        r=new FeedRule();
        r.node("androidx.viewpager.widget.ViewPager","",98,93,true);
        r.node("android.view.TextureView","",98,88,false);
        check(r.decide(false,true,false,false)==NONE,"sparse single page");
        check(r.decide(false,true,true,false)==REPEATED,"sparse repeated");
        PageMotion m=new PageMotion();
        m.observe(2000,0,900,1000,false,0,8,100);
        check(!m.recent(2100),"multi-row list ignored");
        m.observe(3000,815,22,1000,true,0,0,5);
        m.observe(4000,-810,11,1000,true,1,1,5);
        check(!m.recent(4100),"horizontal swipes ignored");
        m.observe(5000,0,210,1000,true,1,1,5);
        check(!m.recent(5000),"partial motion");
        m.observe(5080,0,250,1000,true,1,1,5);
        m.observe(5180,0,420,1000,true,2,2,5);
        check(m.recent(5200) && !m.repeated(5200),"coalesced callback burst");
        m.observe(6400,0,-600,1000,true,1,1,5);
        check(m.repeated(6500),"two separate pages");
        check(!m.recent(8200),"stale evidence");
        m.observe(20000,0,-600,1000,true,0,0,5);
        check(!m.repeated(20050),"outside session");
        PageMotion legacy=new PageMotion();
        legacy.observePosition(1000,0,800,0,5000,1000,true,1,1,6);
        check(!legacy.recent(1100),"initial position is not a swipe");
        legacy.observePosition(2000,0,1800,0,5000,1000,true,1,1,6);
        check(legacy.recent(2100),"legacy absolute position change");
        legacy.observePosition(3000,-1,-1,5000,0,1000,true,2,2,6);
        legacy.observePosition(4000,-1,-1,5000,0,1000,true,3,3,6);
        check(!legacy.recent(4100),"horizontal-only index changes ignored");
        legacy.observePosition(5000,-1,-1,0,5000,1000,true,4,4,6);
        check(legacy.recent(5100),"vertical index without deltas");
        System.out.println(passed+" rule checks passed");
    }
}
