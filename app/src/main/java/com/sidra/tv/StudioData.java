package com.sidra.tv;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Cached strings for the home tiles. No file access or calendar calculations during drawing. */
final class StudioData {
    private final Context ctx;
    private final boolean ar;
    private final Handler main=new Handler(Looper.getMainLooper());
    private LocalDate day;
    private boolean loading, reload;
    android.graphics.Bitmap[] previews=new android.graphics.Bitmap[0];

    private java.io.File[] albumFiles;
    private int cursor;
    private boolean fetching;
    void nextSlide(Runnable ready){
        if(fetching||previews.length<2)return;
        if(albumFiles.length==2){
            previews=new android.graphics.Bitmap[]{previews[1],previews[0]};
            ready.run();return;
        }
        fetching=true;
        java.io.File[] files=albumFiles;
        android.graphics.Bitmap[] pair=previews;
        int start=cursor;
        AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
            int i=start;
            android.graphics.Bitmap next=null;
            for(int n=0;n<files.length;n++){
                i=(i+1)%files.length;
                if(i==start)break;
                next=preview(files[i]);
                if(next!=null)break;
            }
            int index=i;
            android.graphics.Bitmap result=next;
            main.post(()->{
                fetching=false;
                if(files==albumFiles){
                    cursor=index;
                    previews=result==null?new android.graphics.Bitmap[]{pair[1]}:
                        new android.graphics.Bitmap[]{pair[1],result};
                }
                ready.run();
            });
        });
    }

    private static android.graphics.Bitmap preview(java.io.File f){
        android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeFile(f.getPath(),opts);
        if(opts.outWidth<=0||opts.outHeight<=0)return null;
        opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1536)opts.inSampleSize*=2;
        opts.inJustDecodeBounds=false;
        return android.graphics.BitmapFactory.decodeFile(f.getPath(),opts);
    }
    String photos="—", stations="—", radio, radioState, track, state, transport;
    String memory="—", storage="—", capacity="—";
    String clock, weekday, civil, hijri, event, remaining, eventDate;

    StudioData(Context context){
        ctx=context;
        ar=L.ar(ctx);
        dates();
        media();
    }

    private String t(String a,String b){return ar?a:b;}
    private String digits(String value){return L.digits(ctx,value);}

    void load(Runnable ready){
        if(loading){reload=true;return;}
        loading=true;
        AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
            List<Reciters.Station> items=Reciters.stations(ctx);
            java.io.File[] files=Library.mine(ctx).listFiles();
            java.util.ArrayList<java.io.File> album=new java.util.ArrayList<>();
            int count=0;
            java.util.ArrayList<android.graphics.Bitmap> samples=new java.util.ArrayList<>();
            if(files!=null){
                java.util.Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
                for(java.io.File file:files)if(file.isFile()&&!file.isHidden()){
                    if(samples.size()<2){
                        android.graphics.Bitmap photo=preview(file);
                        if(photo==null)continue;
                        samples.add(photo);
                    }
                    album.add(file);count++;
                }
            }
            final int total=count;
            main.post(()->{
                stations=t("عدد المحطات ","Stations: ")+digits(""+items.size());
                photos=total==0?t("لا توجد صور","No photos"):t("الصور ","Photos: ")+digits(""+total);
                albumFiles=album.toArray(new java.io.File[0]);cursor=samples.size()-1;
                previews=samples.toArray(new android.graphics.Bitmap[0]);
                loading=false;
                if(reload){reload=false;load(ready);return;}
                ready.run();
            });
        });
    }

    void dates(){
        Calendar now=Calendar.getInstance();
        clock=Dates.clockShort(ctx);
        LocalDate today=LocalDate.of(now.get(Calendar.YEAR),now.get(Calendar.MONTH)+1,now.get(Calendar.DAY_OF_MONTH));
        if(today.equals(day))return;
        day=today;
        weekday=today.format(DateTimeFormatter.ofPattern("EEEE",Dates.locale(ctx)));
        civil=Dates.gregorian(ctx,now);
        hijri=Dates.hijri(ctx,now);
        Occasions.Next next=Occasions.next(ctx,today,false);
        event=remaining=eventDate="—";
        if(next==null)return;
        event=next.name;
        remaining=next.days==0?t("اليوم","Today"):next.days==1?t("غدًا","Tomorrow"):
                t("متبقي ","In ")+digits(""+next.days)+t(" يوم"," days");
        eventDate=digits(next.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Dates.locale(ctx))));
    }

    void media(){
        Ibtihal.Track current=IbtihalPlayer.current();
        boolean queue=IbtihalPlayer.active()&&current!=null;
        boolean active=queue||QuranPlayer.active();
        boolean paused=queue?IbtihalPlayer.paused:QuranPlayer.paused;
        boolean live=!queue&&QuranPlayer.playing==-1;
        radio=live?QuranPlayer.station:t("إذاعات القرآن","Quran Radio");
        radioState=live?(paused?t("متوقف مؤقتًا","Paused"):t("بث مباشر","Live")):t("اختر محطة","Choose station");
        track=queue?digits(current.title+" · "+current.sheikhName):
                active?QuranPlayer.label(ctx):t("لا يوجد تشغيل","Nothing playing");
        state=!active?t("مكتبة التلاوة","Recitations"):paused?t("متوقف مؤقتًا","Paused"):t("قيد التشغيل","Playing");
        transport=!active?t("OK لفتح المكتبة","OK to browse"):paused?t("OK للاستئناف","OK to resume"):t("OK للإيقاف المؤقت","OK to pause");
    }

    private String percent(double used,double total){
        return total<=0?"—":digits(Math.round(100*used/total)+t("٪","%"));
    }

    void status(DeviceStatus.Snap s){
        memory=t("الذاكرة ","RAM ")+percent(s.ramUsed,s.ramTotal);
        storage=t("التخزين ","Storage ")+percent(s.diskUsed,s.diskTotal);
        capacity=storage+"  ·  "+digits(String.format(Locale.US,"%.1f",Math.max(0,s.diskTotal-s.diskUsed)))+t(" جيجا متاحة"," GB free");
    }
}
