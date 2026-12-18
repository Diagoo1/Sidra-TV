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

    int columns=3;
    private java.io.File[] albumFiles;
    private int cursor;
    private boolean fetching;
    String rotation="slide";
    void nextSlide(int advance,Runnable ready){
        if(fetching||previews.length<2)return;
        fetching=true;
        java.io.File[] files=albumFiles;
        android.graphics.Bitmap[] frames=previews;
        int start=cursor;
        AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
            android.graphics.Bitmap[] shifted=new android.graphics.Bitmap[frames.length];
            System.arraycopy(frames,advance,shifted,0,frames.length-advance);
            int i=start;
            for(int k=0;k<advance;k++){
                android.graphics.Bitmap next=null;
                if(files.length>frames.length)for(int n=0;n<files.length;n++){
                    i=(i+1)%files.length;
                    next=preview(files[i]);
                    if(next!=null)break;
                }
                shifted[frames.length-advance+k]=next==null?frames[k]:next;
            }
            int index=i;
            main.post(()->{
                fetching=false;
                if(files==albumFiles){cursor=index;previews=shifted;}
                ready.run();
            });
        });
    }
    private static android.graphics.Bitmap preview(java.io.File f){
        try{return decodePreview(f);}catch(RuntimeException|OutOfMemoryError failed){return null;}
    }
    private static android.graphics.Bitmap decodePreview(java.io.File f){
        android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeFile(f.getPath(),opts);
        if(opts.outWidth<=0||opts.outHeight<=0)return null;
        opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>960)opts.inSampleSize*=2;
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
            int visible=Prefs.number(ctx,"photo_columns",3,1,5);
            String selection=Prefs.get(ctx,"photo_selection","");
            String mode=Prefs.get(ctx,"photo_rotation","slide");
            int buffer=mode.equals("group")?visible*2:visible+1;
            if(files!=null){
                java.util.Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
                java.util.Map<String,java.io.File> available=new java.util.LinkedHashMap<>();
                for(java.io.File file:files)if(file.isFile()&&!file.isHidden())available.put(file.getName(),file);
                if(selection.isEmpty())album.addAll(available.values());
                else try{
                    org.json.JSONArray ids=new org.json.JSONArray(selection);
                    for(int i=0;i<ids.length();i++){
                        java.io.File file=available.remove(ids.optString(i));
                        if(file!=null)album.add(file);
                    }
                }catch(org.json.JSONException ignored){}
                java.util.Iterator<java.io.File> it=album.iterator();
                while(it.hasNext()&&samples.size()<buffer){
                    android.graphics.Bitmap image=preview(it.next());
                    if(image==null)it.remove();else samples.add(image);
                }
                count=album.size();
            }
            final int total=count;
            main.post(()->{
                stations=t("عدد المحطات ","Stations: ")+digits(""+items.size());
                photos=total==0?t("لا توجد صور","No photos"):t("الصور ","Photos: ")+digits(""+total);
                albumFiles=album.toArray(new java.io.File[0]);cursor=samples.size()-1;
                columns=visible;rotation=mode;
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
