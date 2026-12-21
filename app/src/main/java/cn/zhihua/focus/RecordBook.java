package cn.zhihua.focus;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Aggregate only. There are no timestamps, screen contents or individual visits here. */
final class RecordBook {
    static final int EXIT=0, REMINDER=1, LOCK=2;
    static final String[] TIMES={"凌晨","早上","上午","中午","下午","晚上","深夜"};
    static final int[] HOURS={0,6,9,12,14,18,22,24};
    private final Map<LocalDate,Totals> days=new HashMap<>();
    private final Map<YearMonth,Totals> months=new HashMap<>();

    static final class Totals {
        final int[] counts=new int[3];
        final int[][] times=new int[3][TIMES.length];
        final Map<String,int[]> apps=new HashMap<>();
        private void add(String pkg,int kind,int band,int n) {
            counts[kind]+=n;
            times[kind][band]+=n;
            apps.computeIfAbsent(pkg,k->new int[3])[kind]+=n;
        }
        List<String> sorted(int kind) {
            List<String> result=new ArrayList<>();
            for(String pkg:apps.keySet()) if(apps.get(pkg)[kind]>0) result.add(pkg);
            result.sort((a,b)-> {
                int diff=Integer.compare(apps.get(b)[kind],apps.get(a)[kind]);
                return diff==0 ? a.compareTo(b) : diff;
            });
            return result;
        }
        String insight(int kind) { return insight(kind,false); }
        String insight(int kind,boolean english) {
            int n=counts[kind];
            if(english && n<3) return "Peak times appear after three events.";
            if(n==0) return "有记录后，这里会显示最常触发的时段。";
            if(n<3) return "目前有 "+n+" 次记录，满 3 次后显示最常触发的时段。";
            int peak=0;
            for(int i=1;i<TIMES.length;i++) if(times[kind][i]>times[kind][peak]) peak=i;
            int max=times[kind][peak];
            int ties=0;
            for(int t:times[kind]) if(t==max) ties++;
            if(english) {
                if(ties>1) return ties+" time periods tied for the peak at "+max+" each.";
                return String.format(Locale.ENGLISH,"Most active from %02d:00 to %02d:00 (%d of %d, %d%%).",
                        HOURS[peak],HOURS[peak+1],max,n,Math.round(100.0*max/n));
            }
            if(ties>1) return "有 "+ties+" 个时段并列最多，各 "+max+" 次。";
            String time=TIMES[peak]+" "+HOURS[peak]+"–"+HOURS[peak+1]+" 点";
            return time+"触发最多，共 "+max+" 次，占 "+Math.round(100.0*max/n)+"%。";
        }
    }
    static int band(int hour) {
        if(hour<0 || hour>=24) throw new IllegalArgumentException("Hour out of range");
        for(int b=0;b<TIMES.length;b++) if(hour<HOURS[b+1]) return b;
        throw new AssertionError();
    }
    void add(LocalDate day,String pkg,int kind,int band,int count) {
        if(count<=0 || kind<0 || kind>LOCK || band<0 || band>=TIMES.length) return;
        days.computeIfAbsent(day,d->new Totals()).add(pkg,kind,band,count);
        months.computeIfAbsent(YearMonth.from(day),m->new Totals()).add(pkg,kind,band,count);
    }
    Totals day(LocalDate date) { return days.getOrDefault(date,new Totals()); }
    Totals month(LocalDate date) { return months.getOrDefault(YearMonth.from(date),new Totals()); }

    static LocalDate firstBar(LocalDate anchor,boolean monthly) {
        // Six-month semesters and Monday-to-Sunday weeks are stable while tapping bars.
        return monthly ? LocalDate.of(anchor.getYear(),anchor.getMonthValue()<=6 ? 1 : 7,1)
                : anchor.minusDays(anchor.getDayOfWeek().getValue()-1);
    }
    static LocalDate bar(LocalDate anchor,boolean monthly,int index) {
        LocalDate first=firstBar(anchor,monthly);
        return monthly ? first.plusMonths(index) : first.plusDays(index);
    }
    static LocalDate from(LocalDate date,LocalDate today) {
        LocalDate week=firstBar(date,false);
        LocalDate half=firstBar(date,true);
        LocalDate first=week.isBefore(half)?week:half;
        return first.isBefore(today.withDayOfMonth(1))?first:today.withDayOfMonth(1);
    }
    static LocalDate until(LocalDate date,LocalDate today) {
        LocalDate week=firstBar(date,false).plusDays(7);
        LocalDate half=firstBar(date,true).plusMonths(6);
        LocalDate end=week.isAfter(half)?week:half;
        return end.isAfter(today.plusDays(1))?today.plusDays(1):end;
    }
}
