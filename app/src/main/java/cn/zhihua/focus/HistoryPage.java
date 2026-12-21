package cn.zhihua.focus;

import android.app.DatePickerDialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static cn.zhihua.focus.Glyph.Type.*;

/** The summary, selected column and ranking always refer to the same day or month. */
final class HistoryPage {
    private static final LocalDate FIRST=LocalDate.of(1900,1,1);
    private final MainActivity ui;
    private final LocalDate date,today;
    private final boolean monthly;
    private final int kind;
    private final RecordBook.Totals total;

    HistoryPage(MainActivity activity) {
        ui=activity;date=ui.date;today=ui.today;monthly=ui.monthly;kind=ui.metric;
        total=totals(date);
        metrics=ui.getResources().getStringArray(R.array.metrics);
    }
    private RecordBook.Totals totals(LocalDate day) {
        return monthly?ui.book.month(day):ui.book.day(day);
    }
    private boolean same(LocalDate a,LocalDate b) {
        return monthly?YearMonth.from(a).equals(YearMonth.from(b)):a.equals(b);
    }
    private void select(LocalDate day) {
        if(day.isAfter(today) || day.isBefore(FIRST) || same(day,date)) return;
        ui.date=day;
        ui.loadRecords();
    }
    private LocalDate shift(int step) {
        return monthly?date.withDayOfMonth(1).plusMonths(step):date.plusDays(step);
    }
    private void picker() {
        DatePickerDialog picker=new DatePickerDialog(ui,(v,y,m,d)->select(LocalDate.of(y,m+1,d)),
                date.getYear(),date.getMonthValue()-1,date.getDayOfMonth());
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }
    private int dp(float f) {return ui.dp(f);}
    private float sp(float f) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,f,ui.getResources().getDisplayMetrics());
    }
    private String metric(int i) {return metrics[i];}
    private final String[] metrics;
    private String dateLabel(LocalDate d) {
        if(ui.english()) return d.format(java.time.format.DateTimeFormatter.ofPattern(
                monthly?"MMM yyyy":"MMM d, yyyy",Locale.ENGLISH));
        return d.getYear()+"年"+d.getMonthValue()+"月"+(monthly?"":d.getDayOfMonth()+"日");
    }
    private String range() {
        if(monthly && ui.english()) return (date.getMonthValue()<=6?"Jan–Jun ":"Jul–Dec ")+date.getYear();
        if(monthly) return date.getYear()+" 年"+(date.getMonthValue()<=6?"上半年":"下半年");
        LocalDate from=RecordBook.firstBar(date,false),to=from.plusDays(6);
        return String.format(Locale.ROOT,"%02d/%02d – %02d/%02d",
                from.getMonthValue(),from.getDayOfMonth(),to.getMonthValue(),to.getDayOfMonth());
    }
    void show() {
        LinearLayout header=ui.header(ui.getString(R.string.history),false);
        if(!same(date,today)) ui.link(header,monthly?ui.getString(R.string.this_month):ui.getString(R.string.today),v->select(today));
        ui.space(header,8);ui.control(header,INFO,ui.getString(R.string.privacy),true,v->ui.privacy());
        ui.attach(ui.stack,ui.segment(new String[]{ui.getString(R.string.daily),ui.getString(R.string.monthly)},monthly?1:0,i->{
            if((i==1)==monthly) return;
            ui.monthly=i==1;
            if(!ui.monthly && YearMonth.from(date).equals(YearMonth.from(today))) ui.date=today;
            ui.render();
        }),12);

        LinearLayout panel=ui.card(14);
        panel.setPadding(dp(12),dp(7),dp(12),dp(13));
        datePickerRow(panel);
        metrics(panel);
        if(!ui.validData()) return;
        LinearLayout title=ui.box(true);ui.pad(title,5,0);
        ui.flex(title,ui.text(ui.getString(R.string.trend,metric(kind)),15,ui.INK,true));
        title.addView(ui.text(range(),12,ui.MUTED,false));
        ui.attach(panel,title,18);
        ui.attach(panel,new Trend(),10);
        if(total.counts[kind]>0) {
            LinearLayout insight=ui.box(true);ui.pad(insight,12,11);
            insight.setBackground(ui.pill(ui.PALE,13));
            ui.icon(insight,BULB,ui.LINK,19);ui.space(insight,9);
            ui.flex(insight,ui.text(total.insight(kind,ui.english()),13,ui.INK,false));
            ui.attach(panel,insight,10);
        }
        breakdown();
        LinearLayout footer=ui.box(true);
        ui.space(footer,4);ui.icon(footer,LOCK,ui.MUTED,14);ui.space(footer,5);
        ui.flex(footer,ui.text(ui.getString(R.string.data_local),12,ui.MUTED,false));
        TextView clear=ui.button(ui.getString(R.string.clear),ui.MUTED,0,v->ui.clearHistory());
        clear.setTextSize(12);clear.setTypeface(Typeface.DEFAULT);
        clear.setPadding(dp(12),0,dp(4),0);
        footer.addView(clear);
        ui.attach(ui.stack,footer,4);
    }
    private void datePickerRow(LinearLayout panel) {
        LinearLayout dates=ui.box(true);
        ui.control(dates,LEFT,monthly?ui.getString(R.string.previous_month):ui.getString(R.string.previous_day),!shift(-1).isBefore(FIRST),v->select(shift(-1)));
        LinearLayout calendar=ui.box(true);calendar.setGravity(Gravity.CENTER);
        calendar.setMinimumHeight(dp(46));
        ui.icon(calendar,CALENDAR,ui.LINK,18);ui.space(calendar,7);
        TextView value=ui.text(dateLabel(date),16,ui.INK,true);
        value.setMaxLines(1);
        value.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,TypedValue.COMPLEX_UNIT_SP);
        calendar.addView(value);
        ui.tappable(calendar,0,14,v->picker());
        calendar.setContentDescription(dateLabel(date)+ui.getString(R.string.choose_date));
        ui.flex(dates,calendar);
        ui.control(dates,RIGHT,monthly?ui.getString(R.string.next_month):ui.getString(R.string.next_day),!same(date,today),v->select(shift(1)));
        ui.attach(panel,dates,0);
    }
    private void metrics(LinearLayout panel) {
        LinearLayout metrics=ui.box(true);
        for(int i=0;i<this.metrics.length;i++) {
            final int index=i;
            boolean selected=i==kind;
            LinearLayout cell=ui.box(false);cell.setGravity(Gravity.CENTER);ui.pad(cell,3,10);
            String label=metric(i);
            String value=ui.validData()?Integer.toString(total.counts[i]):"—";
            TextView caption=ui.text(label,13,selected?Color.WHITE:ui.MUTED,selected);
            caption.setGravity(Gravity.CENTER);ui.attach(cell,caption,0);
            TextView number=ui.text(value,28,selected?Color.WHITE:ui.INK,true);
            number.setGravity(Gravity.CENTER);number.setMinHeight(dp(36));number.setMaxLines(1);
            number.setAutoSizeTextTypeUniformWithConfiguration(12,28,1,TypedValue.COMPLEX_UNIT_SP);
            ui.attach(cell,number,1);
            ui.tappable(cell,0,16,v->{if(index!=kind) {ui.metric=index;ui.render();}});
            if(selected) {
                GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        ui.isNight()?new int[]{0xff1e6b52,0xff105445}:new int[]{0xff16674e,0xff105445});
                surface.setCornerRadius(dp(16));
                cell.setBackground(surface);
            }
            cell.setSelected(selected);cell.setContentDescription(ui.getString(R.string.metric_count,label,value));
            ui.flex(metrics,cell);
        }
        ui.attach(panel,metrics,6);
    }

    /** Chart drawing shares its x positions with the actual buttons, including at large font sizes. */
    private final class Trend extends LinearLayout {
        private final int size=monthly?6:7;
        private final int[] counts=new int[size];
        private final String[] labels=new String[size];
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        private final DashPathEffect dash=new DashPathEffect(new float[]{dp(3),dp(3)},0);
        private final long step,ceiling;
        private final int divisions;
        private final float small=Math.min(sp(11),dp(14)),tick=Math.min(sp(12),dp(16));

        Trend() {
            super(HistoryPage.this.ui);
            setOrientation(HORIZONTAL);setWillNotDraw(false);
            int peak=0;
            for(int i=0;i<size;i++) {
                LocalDate day=RecordBook.bar(date,monthly,i);
                boolean future=day.isAfter(today);
                int n=totals(day).counts[kind];
                peak=Math.max(peak,n);counts[i]=n;
                labels[i]=ui.english()?day.format(java.time.format.DateTimeFormatter.ofPattern(monthly?"MMM":"EEE",Locale.ENGLISH))
                        :monthly?day.getMonthValue()+"月":"周"+"一二三四五六日".charAt(i);
                View target=new View(ui);
                if(!future) {
                    ui.tappable(target,0,10,v->select(day));
                    target.setContentDescription(dateLabel(day)+" · "+ui.getString(R.string.metric_count,metric(kind),String.valueOf(n)));
                    target.setSelected(same(day,date));
                } else target.setEnabled(false);
                addView(target,new LinearLayout.LayoutParams(0,MATCH_PARENT,1));
            }
            // Integer ticks, with about four divisions. Never suggest fractional visits.
            long scale=1;
            while(peak>scale*20) scale*=10;
            step=peak<=scale*4?scale:peak<=scale*8?scale*2:scale*5;
            divisions=Math.max(2,(int)((peak+step-1)/step));
            ceiling=step*divisions;
            pen.setTextSize(small);
            setPadding((int)Math.ceil(pen.measureText(String.valueOf(ceiling)))+dp(9),0,0,0);
            setMinimumHeight(dp(ui.compact()?146:165));
        }
        private void centerText(Canvas c,String label,float x,float y,int color,float font,boolean bold,float maxWidth) {
            pen.setColor(color);pen.setTextAlign(Paint.Align.CENTER);
            pen.setTypeface(bold?Typeface.DEFAULT_BOLD:medium);pen.setTextSize(font);
            float width=pen.measureText(label);
            if(width>maxWidth) pen.setTextSize(font*maxWidth/width);
            c.drawText(label,x,y-(pen.ascent()+pen.descent())/2f,pen);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float top=dp(22),base=getHeight()-dp(36),plot=base-top;
            float left=getPaddingLeft();
            pen.setStrokeWidth(Math.max(1,dp(1)*.7f));pen.setTextSize(small);
            pen.setTextAlign(Paint.Align.RIGHT);pen.setTypeface(Typeface.DEFAULT);
            for(int n=0;n<=divisions;n++) {
                float y=base-plot*n/divisions;
                pen.setColor(ui.MUTED);
                canvas.drawText(String.valueOf(n*step),left-dp(8),y-(pen.ascent()+pen.descent())/2,pen);
                pen.setColor(ui.isNight()?0xff334d40:0xffdce7df);
                pen.setPathEffect(n==0?null:dash);
                canvas.drawLine(left,y,getWidth()-dp(4),y,pen);
            }
            pen.setPathEffect(null);
            for(int i=0;i<size;i++) {
                View target=getChildAt(i);
                float x=(target.getLeft()+target.getRight())/2f;
                float w=target.getWidth(),half=Math.min(dp(11),w*.24f);
                boolean selected=target.isSelected();
                if(target.isEnabled()) {
                    int n=counts[i];
                    float h=n==0?0:Math.max(dp(2),plot*n/ceiling);
                    if(n>0) {
                        if(selected) {
                            pen.setShader(new LinearGradient(0,base-h,0,base,
                                    ui.isNight()?0xffc5eb94:0xff41936c,
                                    ui.isNight()?0xff5bc497:0xff105445,Shader.TileMode.CLAMP));
                        } else pen.setColor(ui.isNight()?0xff44715b:0xffb4d6c3);
                        float radius=Math.min(half*.68f,h*.5f);
                        canvas.drawRoundRect(x-half,base-h,x+half,base,radius,radius,pen);
                        canvas.drawRect(x-half,base-h+radius,x+half,base,pen);
                        pen.setShader(null);
                    } else {
                        pen.setColor(selected?ui.LINK:ui.FAINT);
                        canvas.drawCircle(x,base,dp(selected?3:2),pen);
                    }
                    if(n>0 || selected) centerText(canvas,Integer.toString(n),x,base-h-dp(11),
                            selected?ui.LINK:ui.MUTED,selected?tick:small,selected,w-dp(2));
                }
                float y=getHeight()-dp(13);
                if(selected) {
                    float extent=Math.min(w/2f,dp(22));
                    pen.setColor(ui.PALE);
                    canvas.drawRoundRect(x-extent,y-dp(13),x+extent,y+dp(13),dp(10),dp(10),pen);
                }
                centerText(canvas,labels[i],x,y,selected?ui.LINK:target.isEnabled()?ui.MUTED:ui.FAINT,
                        tick,selected,w-dp(4));
            }
        }
    }

    private void breakdown() {
        List<String> apps=total.sorted(kind);
        LinearLayout heading=ui.section(ui.getString(R.string.apps_breakdown),15);
        heading.addView(ui.text(ui.appsCount(apps.size()),13,ui.MUTED,false));
        LinearLayout panel=ui.card(7);
        if(apps.isEmpty()) {
            LinearLayout empty=ui.box(true);ui.pad(empty,14,21);
            empty.addView(new Sail(),dp(70),dp(56));ui.space(empty,13);
            LinearLayout words=ui.box(false);
            String when=same(date,today)?(monthly?ui.getString(R.string.current_month):ui.getString(R.string.current_day)):(monthly?ui.getString(R.string.selected_month):ui.getString(R.string.selected_day));
            ui.attach(words,ui.text(ui.getString(R.string.no_activity,when,ui.english()?metric(kind).toLowerCase(Locale.ROOT):metric(kind)),14,ui.INK,true),0);
            ui.attach(words,ui.text(ui.getString(R.string.app_order),12,ui.MUTED,false),5);
            ui.flex(empty,words);
            ui.attach(panel,empty,0);
            return;
        }
        for(int i=0;i<apps.size();i++) {
            String pkg=apps.get(i);
            if(i>0) ui.divider(panel,84,17);
            LinearLayout row=ui.box(true);ui.pad(row,15,15);
            TextView rank=ui.text(String.format(Locale.ROOT,"%02d",i+1),12,i==0?ui.LINK:ui.MUTED,true);
            rank.setMinWidth(dp(21));row.addView(rank);ui.space(row,6);
            try {
                ImageView icon=new ImageView(ui);
                icon.setImageDrawable(ui.getPackageManager().getApplicationIcon(pkg));
                row.addView(icon,dp(33),dp(33));
            } catch(android.content.pm.PackageManager.NameNotFoundException | SecurityException e) {
                ui.icon(row,GRID,ui.LINK,33);
            }
            ui.space(row,10);
            int count=total.apps.get(pkg)[kind],all=total.counts[kind];
            String share=Math.round(100.0*count/all)+"%";
            if(count<all && share.equals("100%")) share=">99%";
            if(share.equals("0%")) share="<1%";
            LinearLayout data=ui.box(false),caption=ui.box(true);
            TextView name=ui.text(Policy.name(ui,pkg),14,ui.INK,true);
            name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);
            ui.flex(caption,name);ui.space(caption,6);
            caption.addView(ui.text(share,12,ui.MUTED,false));ui.space(caption,10);
            caption.addView(ui.text(ui.english()?String.valueOf(count):count+" 次",14,ui.INK,true));
            ui.attach(data,caption,0);
            LinearLayout track=ui.box(true);track.setWeightSum(all);
            track.setBackground(ui.pill(ui.SOFT,4));View fill=new View(ui);
            GradientDrawable bar=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{ui.PRIMARY,ui.isNight()?0xffd6f29c:0xff5ea77a});
            bar.setCornerRadius(dp(4));fill.setBackground(bar);
            track.addView(fill,new LinearLayout.LayoutParams(0,dp(5),count));
            ui.attach(data,track,9);ui.flex(row,data);ui.attach(panel,row,0);
        }
    }

    /** A small still-water illustration for dates without any matching applications. */
    private final class Sail extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Sail() {super(HistoryPage.this.ui);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth()/70f,getHeight()/56f);
            p.setColor(ui.PALE);c.drawCircle(34,28,25,p);
            p.setColor(ui.isNight()?0xfffac778:0xffffcf73);c.drawCircle(48,14,5,p);
            p.setColor(ui.isNight()?0xff345d49:0xffcce4d3);
            path.rewind();path.moveTo(2,39);path.lineTo(18,21);path.lineTo(27,32);
            path.lineTo(37,27);path.lineTo(44,33);path.lineTo(56,24);path.lineTo(68,39);path.close();
            c.drawPath(path,p);
            p.setColor(ui.LINK);
            path.rewind();path.moveTo(34,9);path.lineTo(34,35);path.lineTo(17,35);path.close();
            c.drawPath(path,p);
            p.setColor(ui.isNight()?0xffe1f3de:0xff74b68b);
            path.rewind();path.moveTo(37,15);path.lineTo(49,35);path.lineTo(37,35);path.close();
            c.drawPath(path,p);
            p.setColor(ui.isNight()?0xff69bd97:0xff105445);
            path.rewind();path.moveTo(15,37);path.lineTo(53,37);path.lineTo(47,43);path.lineTo(21,43);path.close();
            c.drawPath(path,p);
            p.setColor(ui.isNight()?0xff417862:0xffa1ceb7);
            c.drawRoundRect(7,43,63,45,1,1,p);c.drawRoundRect(22,48,44,50,1,1,p);
        }
    }
}
