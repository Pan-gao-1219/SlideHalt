package cn.zhihua.focus;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.Handler;
import android.os.Looper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicLong;

final class FocusLog extends SQLiteOpenHelper {
    private static FocusLog instance;
    private final ExecutorService queue=Executors.newSingleThreadExecutor(r->new Thread(r,"zhihua-history"));
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final AtomicLong generation=new AtomicLong();
    volatile long revision;
    volatile boolean writeFailed;

    static synchronized FocusLog get(Context c) {
        if(instance==null) instance=new FocusLog(c.getApplicationContext());
        return instance;
    }
    private FocusLog(Context c) { super(c,"history.db",null,1); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE hits (day TEXT NOT NULL, app TEXT NOT NULL, kind INTEGER NOT NULL, band INTEGER NOT NULL, n INTEGER NOT NULL, PRIMARY KEY(day,app,kind,band))");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to) {
        throw new IllegalStateException("Unsupported history version");
    }

    final class Hit {
        final long epoch=generation.get();
        final LocalDateTime at=LocalDateTime.now();
        final String pkg;
        final int kind;
        private boolean sent;
        Hit(String pkg,int kind) { this.pkg=pkg; this.kind=kind; }
        synchronized void confirm() {
            if(sent || epoch!=generation.get()) return;
            sent=true;
            queue.execute(()->{
                if(epoch!=generation.get()) return;
                try {
                    SQLiteDatabase db=getWritableDatabase();
                    String key=at.toLocalDate().toString();
                    int band=RecordBook.band(at.getHour());
                    // This single statement is atomic on Android 9's SQLite as well.
                    db.execSQL("INSERT OR REPLACE INTO hits(day,app,kind,band,n) VALUES(?,?,?,?,"
                            +"1+COALESCE((SELECT n FROM hits WHERE day=? AND app=? AND kind=? AND band=?),0))",
                            new Object[]{key,pkg,kind,band,key,pkg,kind,band});
                } catch(SQLiteException e) { writeFailed=true; }
                revision++;
            });
        }
    }

    interface Receiver { void ready(RecordBook snapshot, long version); }
    void read(LocalDate date, LocalDate today,Receiver callback) {
        queue.execute(()->{
            RecordBook rows=new RecordBook();
            long version=revision;
            try {
                String lower=RecordBook.from(date,today).toString(), upper=RecordBook.until(date,today).toString();
                // The home page always shows the current month, including on a history visit.
                try(Cursor cursor=getReadableDatabase().rawQuery(
                        "SELECT day,app,kind,band,n FROM hits WHERE (day>=? AND day<?) OR (day>=? AND day<=?)",
                        new String[]{lower,upper,today.withDayOfMonth(1).toString(),today.toString()})) {
                    while(cursor.moveToNext()) rows.add(LocalDate.parse(cursor.getString(0)),cursor.getString(1),
                            cursor.getInt(2),cursor.getInt(3),cursor.getInt(4));
                }
                ui.post(()->callback.ready(rows,version));
            } catch(SQLiteException | java.time.DateTimeException e) { ui.post(()->callback.ready(null,version)); }
        });
    }
    // Always called off the UI thread when rendering a numbered reminder.
    int count(LocalDate date,int kind) {
        try(Cursor c=getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(n),0) FROM hits WHERE day=? AND kind=?",
                new String[]{date.toString(),Integer.toString(kind)})) {
            return c.moveToFirst()?c.getInt(0):0;
        } catch(SQLiteException e) { return -1; }
    }
    interface Completion { void done(boolean success); }
    void clear(Completion callback) {
        generation.incrementAndGet();
        queue.execute(()->{
            try {
                getWritableDatabase().delete("hits",null,null);
                writeFailed=false; revision++;
                ui.post(()->callback.done(true));
            } catch(SQLiteException e) { ui.post(()->callback.done(false)); }
        });
    }
}
