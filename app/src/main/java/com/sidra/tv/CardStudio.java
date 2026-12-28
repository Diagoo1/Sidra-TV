package com.sidra.tv;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.List;

/** Native home cards. Coordinates use the same 1280 x 720 plane as MainActivity. */
final class CardStudio extends FrameLayout {
    private static final int WHITE=Glass.TEXT, SUB=Glass.SUB;
    private static final int[] ICON={R.drawable.ic_moon,R.drawable.ic_book,R.drawable.ic_sun,R.drawable.ic_heart,R.drawable.ic_clock,R.drawable.ic_photo_stack,
        R.drawable.ic_h_globe2,R.drawable.ic_np_play,R.drawable.ic_moon,R.drawable.ic_h_info2,R.drawable.ic_timer};
    private static final int COUNT=StudioLayout.MAX.length;
    private static final int RADIO=6, PLAYER=7, HIJRI=8, DEVICE=9, COUNTDOWN=10;
    private final Drawable[] pills={SettingsLook.pill(false,21),SettingsLook.pill(true,21)};
    private final Drawable galleryFocus=Glass.frame(18,5);
    private final FrameLayout hud;
    private final GlassCard toolbar, instructions, library, emptyRow;
    private final View labels;
    private static final int BROWSE=0, TOOLS=1, GALLERY=2, MOVE=3, SIZE=4;
    private final MainActivity host;
    private final CardsRow dataRow;
    private final Backdrop backgroundPhoto;
    private final boolean ar, deep;
    private final int bottom;
    private final Tile[] tiles=new Tile[COUNT];
    private final Drawable[] icons=new Drawable[COUNT];
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] names;

    private final float scale;
    private StudioLayout layout;
    private String before;
    private int mode, selected, action, pick, previous;
    private Weather.Now weather;
    private DeviceStatus.Snap metrics;
    private final WeatherIcon[] skyIcons=new WeatherIcon[8];
    private final String[] dayNames=new String[7], temperatures=new String[7];
    private StudioPlayer player;
    private String placeName;
    private boolean showIcons;

    private final StudioData data;
    private final android.content.BroadcastReceiver playback=new android.content.BroadcastReceiver(){
        @Override public void onReceive(android.content.Context c,Intent intent){
            data.media();
            syncPlayer();
            tiles[RADIO].invalidate();
            tiles[PLAYER].invalidate();
        }
    };
    private ValueAnimator transition;
    private float top;
    private boolean fresh;

    static String key(boolean deep){return deep?"studio_depth":"studio_home";}
    CardStudio(MainActivity a,CardsRow cards,Backdrop photo,boolean depth,int edge,float unit){
        super(a);
        host=a;dataRow=cards;backgroundPhoto=photo;ar=L.ar(a);deep=depth;bottom=edge;scale=unit;
        names=ar?new String[]{"مواقيت الصلاة","القرآن الكريم","الطقس","الأذكار","الساعة","الصور","إذاعات القرآن","المشغّل الحالي","التاريخ","حالة الجهاز","العدّ التنازلي"}:
            new String[]{"Prayer times","Quran","Weather","Adhkar","Clock","Photos","Quran Radio","Now playing","Date","Device status","Countdown"};
        data=new StudioData(a);
        placeName=Place.name(host);
        showIcons=Weather.pictures(host);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setClipChildren(false);
        String saved=Prefs.get(a,key(deep),"");
        fresh=saved.isEmpty();
        layout=StudioLayout.read(saved);
        selected=layout.has(0)?0:first();
        for(int i=0;i<COUNT;i++){
            icons[i]=a.getDrawable(ICON[i]).mutate();
            icons[i].setTint(WHITE);
            tiles[i]=new Tile(i);
            addView(tiles[i],new LayoutParams(1,1));
        }
        hud=new FrameLayout(a);
        hud.setTranslationZ(scale*2);
        toolbar=panel(233,16,814,58,29);
        instructions=panel(298,664,684,46,23);

        emptyRow=panel(deep?52:ar?45:335,0,deep?1176:900,115,18);
        library=panel(155,100,970,520,28);
        library.tintColor=0x991a1c24;
        labels=new View(a){
            @Override protected void onDraw(Canvas c){
                c.save();c.scale(scale,scale);drawEditor(c);c.restore();
            }
        };
        hud.addView(labels,new LayoutParams(-1,-1));
        addView(hud,new LayoutParams(-1,-1));
        arrange(false);
    }
    // Use the same backdrop sampling and glass_blur setting as the home cards.
    private GlassCard panel(int x,int y,int w,int h,int radius){
        GlassCard g=new GlassCard(host,scale*radius);
        g.source=backgroundPhoto;
        g.even=true;
        g.tintColor=0x601a1c24;
        LayoutParams lp=new LayoutParams(Math.round(w*scale),Math.round(h*scale));
        lp.leftMargin=Math.round(x*scale);
        lp.topMargin=Math.round(y*scale);
        hud.addView(g,lp);
        return g;
    }
    private void showPanels(){
        boolean gallery=mode==GALLERY;
        hud.setVisibility(editing()?VISIBLE:GONE);
        hud.setBackgroundColor(gallery?0x79000000:Color.TRANSPARENT);
        library.setVisibility(gallery?VISIBLE:GONE);
        toolbar.setVisibility(gallery?GONE:VISIBLE);
        instructions.setVisibility(gallery?GONE:VISIBLE);
        emptyRow.setVisibility(!gallery&&!layout.free&&layout.two&&(layout.first.isEmpty()||layout.second.isEmpty())?VISIBLE:GONE);
        emptyRow.setTranslationY((top+(layout.first.isEmpty()?0:130))*scale);
        labels.invalidate();
    }
    int first(){return (layout.first.isEmpty()?layout.second:layout.first).get(0);}
    private String t(String a,String b){return ar?a:b;}
    boolean editing(){return mode!=BROWSE;}
    boolean needsWeather(){return layout.has(2)||editing();}
    private void syncPlayer(){
        player.bind();
    }
    void weather(Weather.Now w){
        weather=w;
        if(w!=null){
            boolean moving=Weather.motion(host);
            skyIcons[0].set(w.code,w.night,moving);
            for(int i=0;i<Math.min(7,w.week.length);i++){
                Weather.Day d=w.week[i];
                skyIcons[i+1].set(d.code,false,moving);
                dayNames[i]=t("اليوم","Today");
                if(i>0)try{
                    dayNames[i]=java.time.LocalDate.parse(d.date).getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT,Dates.locale(host));
                }catch(RuntimeException ignored){dayNames[i]="";}
                temperatures[i]=L.digits(host,d.hi+"°  "+d.lo+"°");
            }
        }
        tiles[2].requestLayout();
        tiles[2].invalidate();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        host.registerReceiver(playback,new android.content.IntentFilter("com.sidra.tv.NOW"),android.content.Context.RECEIVER_NOT_EXPORTED);
        refreshData();
    }
    @Override protected void onDetachedFromWindow(){
        host.unregisterReceiver(playback);
        if(transition!=null)transition.cancel();
        super.onDetachedFromWindow();
    }
    boolean needsStatus(){return layout.has(DEVICE)||editing();}
    void status(DeviceStatus.Snap snap){metrics=snap;data.status(snap);tiles[DEVICE].invalidate();}
    void refreshData(){
        data.media();
        syncPlayer();
        data.load(()->{if(isAttachedToWindow())update();});
        update();
    }
    void updatePrayer(){tiles[0].invalidate();}
    void update(){data.dates();for(Tile t:tiles)if(t.getVisibility()==VISIBLE)t.invalidate();}
    private void note(String msg){Toast.makeText(host,msg,Toast.LENGTH_SHORT).show();}
    private void icon(Canvas c,int id,float x,float y,int size){
        Drawable d=icons[id];d.setBounds((int)x,(int)y,(int)x+size,(int)y+size);d.draw(c);
    }
    private void box(Canvas c,float x,float y,float w,float h,float r,int fill,int stroke){
        pen.setStyle(Paint.Style.FILL);pen.setColor(fill);
        c.drawRoundRect(x,y,x+w,y+h,r,r,pen);
        if(stroke!=0){
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1);pen.setColor(stroke);
            c.drawRoundRect(x,y,x+w,y+h,r,r,pen);pen.setStyle(Paint.Style.FILL);
        }
    }
    private void text(Canvas c,CharSequence value,float x,float y,float w,float size,int color,boolean bold,boolean center){
        if(value==null||w<=0)return;
        String s=value.toString().replace('\n',' ');
        pen.setTypeface(bold?Fonts.bold(host):Fonts.regular(host));
        pen.setTextSize(size);pen.setColor(color);
        float measured=pen.measureText(s);
        if(measured>w){
            float min=Math.max(10,size*.76f);
            pen.setTextSize(Math.max(min,size*(w-2)/measured));
            // Font hinting can round the new glyph advances back above the target width.
            while(pen.getTextSize()>min&&pen.measureText(s)>w)
                pen.setTextSize(Math.max(min,pen.getTextSize()-.5f));
        }
        if(pen.measureText(s)>w){
            int n=pen.breakText(s,true,Math.max(0,w-pen.measureText("…")),null);
            s=s.substring(0,n)+"…";
        }
        pen.setTextAlign(center?Paint.Align.CENTER:ar?Paint.Align.RIGHT:Paint.Align.LEFT);
        c.drawText(s,x+(center?w/2:ar?w:0),y-(pen.ascent()+pen.descent())/2,pen);
    }
    private void label(Canvas c,String s,float x,float y,float w,boolean on){
        Drawable pill=pills[on?1:0];
        pill.setBounds((int)x,(int)y,(int)(x+w),(int)y+42);
        pill.draw(c);
        text(c,s,x+5,y+21,w-10,15,on?SettingsLook.INK:WHITE,on,true);
    }
    private void arrange(boolean animate){
        if(transition!=null)transition.cancel();
        float area=deep?1176:900,step=(area+14)/6;
        float left=deep?52:ar?45:335;
        top=bottom-(layout.two?246:116);
        float[][] dst=new float[COUNT][4],src=new float[COUNT][4];
        for(int row=0;row<2;row++){
            List<Integer> group=row==0?layout.first:layout.second;
            float pos=(6-layout.used(group))*step/2;
            for(int i:group){
                float w=step*layout.span[i]-14;
                if(!layout.free||layout.rect[i][2]==0)
                    layout.rect[i]=new int[]{Math.round(left+(ar?area-pos-w:pos)),Math.round(top+row*130),Math.round(w),116};
                layout.constrain(i,(int)left,(int)(left+area),bottom+15);
                for(int k=0;k<4;k++)dst[i][k]=layout.rect[i][k];
                pos+=w+14;
            }
        }
        for(Tile tile:tiles){
            int i=tile.id;
            if(!layout.has(i)){tile.setVisibility(GONE);continue;}
            boolean added=tile.getVisibility()!=VISIBLE;
            tile.setVisibility(VISIBLE);
            LayoutParams curLp=(LayoutParams)tile.getLayoutParams();
            src[i]=new float[]{curLp.leftMargin/scale,curLp.topMargin/scale,curLp.width/scale,curLp.height/scale};
            if(added){
                src[i]=dst[i].clone();src[i][1]+=18;
                tile.setAlpha(0);
            }
            tile.animate().alpha(editing()&&selected!=i?.84f:1f).setDuration(190).start();
            tile.setTranslationZ(editing()&&selected==i?scale:0);
            tile.invalidate();
        }
        showPanels();
        if(!animate){position(dst,dst,1);return;}
        transition=ValueAnimator.ofFloat(0,1);
        transition.setDuration(mode==MOVE||mode==SIZE?115:265);
        transition.setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f));
        transition.addUpdateListener(v->position(src,dst,(float)v.getAnimatedValue()));
        transition.start();
    }
    private void position(float[][] from,float[][] to,float f){
        for(Tile v:tiles)if(layout.has(v.id)){
            float[] a=from[v.id],b=to[v.id];
            int x=Math.round(scale*(a[0]+(b[0]-a[0])*f));
            int y=Math.round(scale*(a[1]+(b[1]-a[1])*f));
            int w=Math.round(scale*(a[2]+(b[2]-a[2])*f));
            int h=Math.round(scale*(a[3]+(b[3]-a[3])*f));
            LayoutParams lp=(LayoutParams)v.getLayoutParams();
            if(lp.leftMargin!=x||lp.topMargin!=y||lp.width!=w||lp.height!=h){
                lp.leftMargin=x;lp.topMargin=y;lp.width=w;lp.height=h;
                v.setLayoutParams(lp);
            }
            if(v.getTranslationX()!=0f)v.setTranslationX(0f);
            if(v.getTranslationY()!=0f)v.setTranslationY(0f);
        }
    }
    private final class Tile extends GlassCard {
        final int id;
        private final Drawable rule=CardsRow.headerLine(ar);
        private final android.text.TextPaint bodyPaint=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        private android.text.StaticLayout body;
        private CharSequence cachedWords;
        private int bodyWidth,bodyHeight;
        private Typeface cachedFace;
        private final Drawable focusRim=Glass.frame(scale*18,scale*5);
        Tile(int i){
            super(host,scale*18);
            source=backgroundPhoto;
            even=true;
            tintColor=0x261A1C24;
            id=i;setFocusable(true);setVisibility(GONE);setContentDescription(names[i]);
            if(i==2){
                for(int j=0;j<skyIcons.length;j++){
                    skyIcons[j]=new WeatherIcon(host);
                    addView(skyIcons[j],new android.widget.LinearLayout.LayoutParams(1,1));
                }
            }
            if(i==PLAYER){
                player=new StudioPlayer(host,scale);
                player.setVisibility(GONE);
                addView(player,new android.widget.LinearLayout.LayoutParams(1,1));
            }
            setOnLongClickListener(v->{host.editStudio(id);return true;});
            setOnClickListener(v->{
                if(id==1)host.startActivity(new Intent(host,MushafActivity.class));
                else if(id==2)host.startActivity(new Intent(host,WeatherActivity.class));
                else if(id==5)host.startActivity(new Intent(host,PhotosActivity.class).putExtra("manage",true).putExtra("card",true));
                else if(id==DEVICE)host.tidy();
                else if(id==RADIO)host.startActivity(new Intent(host,SettingsActivity.class).putExtra("page","radio"));
                else if(id==PLAYER){
                    if(IbtihalPlayer.active()||QuranPlayer.active())player.operate();
                    else host.startActivity(new Intent(host,SettingsActivity.class).putExtra("page","quran"));
                }
                else host.editStudio(id);
            });
            setOnFocusChangeListener((v,f)->{if(id==PLAYER)player.highlight(f);invalidate();});
        }
        private int days(float w,float h){
            return weather==null||w<300||h<125?0:Math.min(weather.week.length,Math.min(7,(int)((w-22)/66)));
        }
        private void locate(View child,float x,float y,float width,float height){
            child.layout(Math.round(x*scale),Math.round(y*scale),Math.round((x+width)*scale),Math.round((y+height)*scale));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            float w=(r-l)/scale,h=(b-t)/scale;
            if(id==PLAYER){
                if(player.getVisibility()==VISIBLE)player.layout(0,0,r-l,b-t);
            }
            if(id!=2)return;
            int n=days(w,h);
            for(int i=0;i<skyIcons.length;i++){
                if(!showIcons||weather==null||i>n){skyIcons[i].layout(0,0,0,0);continue;}
                if(i==0){
                    float side=skySide(w,h,n);
                    float x=n>0?12:w<224?w/2-51:14;
                    float y=n>0?6:w<224?h*.245f-side/2:(h-side)/2;
                    locate(skyIcons[i],ar?x:w-x-side,y,side,side);
                }else{
                    float cell=(w-22)/n,side=Math.min(46,h-95);
                    float x=11+cell*(ar?n-i:i-1);
                    locate(skyIcons[i],x+(cell-side)/2,(h+42-side)/2,side,side);
                }
            }
        }
        private float skySide(float w,float h,int n){
            return n>0?30:w<224?Math.min(46,h*.37f):Math.min(58,w*.18f);
        }
        private float measure(CharSequence value,float size,boolean bold){
            pen.setTypeface(bold?Fonts.bold(host):Fonts.regular(host));
            pen.setTextSize(size);
            return pen.measureText(value.toString());
        }
        private void contentLine(Canvas c,CharSequence value,float x,float y,float width,float size,
                                 int color,boolean bold,float space){
            String s=value.toString().trim();
            float minimum=Math.min(size,bold?13:11);
            if(measure(s,minimum,bold)>width-5&&space>=30){
                int split=-1;
                float best=Float.MAX_VALUE;
                for(int i=s.indexOf(' ');i>=0;i=s.indexOf(' ',i+1)){
                    float longest=Math.max(measure(s.substring(0,i),minimum,bold),measure(s.substring(i+1),minimum,bold));
                    if(longest<best){best=longest;split=i;}
                }
                if(split>0){
                    float line=Math.min(space*.48f,20);
                    float font=Math.min(size,Math.max(11,line*.78f));
                    text(c,s.substring(0,split),x,y-line/2,width,font,color,bold,false);
                    text(c,s.substring(split+1),x,y+line/2,width,font,color,bold,false);
                    return;
                }
            }
            float fitted=measure(s,size,bold);
            text(c,s,x,y,width,fitted>width?Math.max(minimum,size*(width-3)/fitted):size,color,bold,false);
        }
        private void currentWeather(Canvas c,float w,float h){
            boolean narrow=w<224;
            String degree=L.digits(host,weather.temp+"°");
            String condition=Weather.describe(host,weather.code);
            float side=showIcons?skySide(w,h,0):0;
            if(narrow){
                text(c,degree,side==0?0:(ar?w/2-2:w/2-58),h*.245f,side==0?w:60,Math.min(29,h*.25f),WHITE,true,true);
                text(c,condition,6,h*.56f,w-12,16,WHITE,false,true);
                text(c,placeName,6,h*.79f,w-12,13,SUB,false,true);
            }else{
                float block=side+68;
                text(c,degree,ar?side+12:w-side-70,h*.5f,58,27,WHITE,true,true);
                float x=ar?block+10:14;
                text(c,condition,x,h*.36f,w-block-24,18,WHITE,false,false);
                String range=L.digits(host,"   ↑ "+weather.hi+"°   ↓ "+weather.lo+"°");
                String detail=measure(placeName+range,13,false)<=w-block-24?placeName+range:placeName;
                text(c,detail,x,h*.66f,w-block-24,13,SUB,false,false);
            }
        }

        private void header(Canvas c,float w,float h,int days){
            boolean prayer=id==0&&w>=264;
            boolean verse=id==1&&w>=275&&readingFits(w,h);
            boolean dhikr=id==3&&w>=260&&readingFits(w,h);
            float y=h<110?16:20;
            float edge=w<190?10:14;
            float start=edge;
            if(!prayer&&days==0){
                icon(c,id,ar?w-edge-16:edge,y-8,16);
                start+=22;
            }
            CharSequence title=prayer?dataRow.prayerSummary():dhikr?dataRow.dhikrLabel():
                    days>0?t("طقس الأسبوع","Weekly weather")+" · "+placeName:names[id];
            if(title.length()==0)title=names[id];
            CharSequence note=verse?dataRow.readingLabel():dhikr?dataRow.dhikrPeriod():
                    days>0?L.digits(host,weather.temp+"°"):"";
            float end=days>0?48:edge;
            float size=w<190?13:14;
            float titleW=measure(title,size,false);
            float noteW=measure(note,12,verse)+(verse?18:0);
            if(note.length()>0&&start+titleW+noteW+end+20<=w){
                float x=ar?end:w-end-noteW;
                if(verse)box(c,x,y-12,noteW,24,12,SettingsLook.GLASS,0);
                text(c,note,x,y,noteW,12,verse?WHITE:SUB,verse,true);
                end+=noteW+10;
            }
            float width=Math.min(w-end-start,titleW+1);
            text(c,title,ar?w-start-width:start,y,width,size,WHITE,false,false);
            float from=start+width+10;
            if(w-end-from>12){
                rule.setBounds(Math.round(ar?end:from),(int)y,Math.round(ar?w-from:w-end),(int)y+1);
                rule.draw(c);
            }
        }

        // Preserve Quran spans and font. Never crop a verse or a dhikr to fit.
        private boolean readingFits(float w,float h){
            boolean verse=id==1;
            CharSequence words=verse?dataRow.verseBody():dataRow.dhikrSummary();
            if(words.length()==0)return false;
            Typeface face=verse?dataRow.verseFace():Fonts.quran(host);
            int width=(int)w-28,height=(int)h-56;
            if(cachedWords!=words||bodyWidth!=width||bodyHeight!=height||cachedFace!=face){
                cachedWords=words;bodyWidth=width;bodyHeight=height;cachedFace=face;
                bodyPaint.setColor(WHITE);bodyPaint.setTypeface(face);body=null;
                for(int size=Math.min(23,14+height/10);size>=15;size--){
                    bodyPaint.setTextSize(size);
                    android.text.StaticLayout lines=android.text.StaticLayout.Builder.obtain(words,0,words.length(),bodyPaint,width)
                        .setTextDirection(android.text.TextDirectionHeuristics.RTL).setIncludePad(true).build();
                    if(lines.getHeight()<=height){body=lines;break;}
                }
            }
            return body!=null;
        }
        private boolean reading(Canvas c,float w,float h){
            if(!readingFits(w,h))return false;
            boolean verse=id==1;
            int height=bodyHeight;
            c.save();c.translate(14,33+(height-body.getHeight())/2f);body.draw(c);c.restore();
            text(c,verse?dataRow.verseSummary():dataRow.dhikrSource(),14,h-16,w-28,12,WHITE,false,false);
            if(!verse&&w>=415)text(c,dataRow.dhikrCountLabel(),w*.35f,h-16,w*.3f,12,SUB,false,true);
            return true;
        }

        private void device(Canvas c,float w,float h,boolean on){
            boolean compact=h<162;
            float edge=w<190?10:14,track=w-2*edge;
            float button=h<110?20:h<160?25:32;
            float buttonTop=h-button-8;
            float start=h<110?26:34;
            float step=Math.min(42,(buttonTop-start-4)/3);
            start+=(buttonTop-start-4-step*3)/2;
            for(int index=0;index<3;index++){
                float y=start+step*index;
                String title=index==0?t("المعالج","CPU"):index==1?t("الذاكرة","Memory"):t("التخزين","Storage");
                double fraction=-1;
                if(metrics!=null){
                    if(index==0)fraction=metrics.cpu/100.0;
                    else if(index==1&&metrics.ramTotal>0)fraction=metrics.ramUsed/metrics.ramTotal;
                    else if(index==2&&metrics.diskTotal>0)fraction=metrics.diskUsed/metrics.diskTotal;
                }
                String value=fraction<0?"—":L.digits(host,Math.round(100*fraction)+t("٪","%"));
                if(w>=(compact?325:218)&&index!=0&&metrics!=null){
                    double used=index==1?metrics.ramUsed:metrics.diskUsed,total=index==1?metrics.ramTotal:metrics.diskTotal;
                    value=L.digits(host,String.format(java.util.Locale.US,"%.1f / %.1f GB",used,total));
                }
                float size=Math.min(compact?12:14,step*.70f);
                float labelW=measure(title,size,false)+2,valueW=measure(value,size,false)+2;
                float mid=y+step/2-(compact?0:4);
                text(c,title,ar?w-edge-labelW:edge,mid,labelW,size,WHITE,false,false);
                text(c,value,ar?edge:w-edge-valueW,mid,valueW,size,WHITE,false,false);
                float left=compact?edge+(ar?valueW:labelW)+5:edge;
                float len=compact?track-labelW-valueW-10:track;
                float barY=compact?mid-1.5f:mid+size*.66f+2;
                box(c,left,barY,len,3,2,0x33ffffff,0);
                float fill=len*(float)Math.min(1,fraction);
                if(fill>0)box(c,ar?left+len-fill:left,barY,fill,3,2,Glass.GOLD,0);
            }
            box(c,edge,buttonTop,track,button,Math.min(10,button/2),on?Color.WHITE:Glass.SOFT,0);
            text(c,t("تنظيف","Clean"),edge,buttonTop+button/2,track,h<110?12:14,SettingsLook.INK,true,true);
        }
        private final Paint photoPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path crop=new Path();
        private final Rect cropSrc=new Rect();
        private final RectF cropDst=new RectF();
        private Bitmap[] slide;
        private int turn,previousCount;
        private long since;
        private boolean waiting;
        private void picture(Canvas c,Bitmap b,float w,float h,int alpha){
            float ratio=Math.min(b.getWidth()/w,b.getHeight()/h);
            int sw=Math.max(1,Math.round(w*ratio)),sh=Math.max(1,Math.round(h*ratio));
            int x=(b.getWidth()-sw)/2,y=(b.getHeight()-sh)/2;
            cropSrc.set(x,y,x+sw,y+sh);
            photoPaint.setAlpha(alpha);
            c.drawBitmap(b,cropSrc,cropDst,photoPaint);
        }
        private void album(Canvas c,float w,float h){
            Bitmap[] pair=data.previews;
            long now=android.os.SystemClock.uptimeMillis();
            if(slide!=pair){slide=pair;since=now;turn=0;}
            float time=(now-since)/1000f;
            float mix=Math.min(1,Math.max(0,(time-5)/1.4f));
            mix=mix*mix*(3-2*mix);
            int count=Math.min(pair.length,data.columns);
            float gap=Math.min(8,w/(count*10));
            float width=(w-10-(count-1)*gap)/count;
            if(previousCount!=count){previousCount=count;turn=0;since=now;mix=0;}
            boolean rotate=pair.length>count&&!data.rotation.equals("still");
            boolean single=data.rotation.equals("one");
            int advance=data.rotation.equals("group")?count:1;
            for(int i=0;i<count;i++){
                float x=5+(ar?count-i-1:i)*(width+gap);
                cropDst.set(x,5,x+width,h-5);
                crop.reset();crop.addRoundRect(cropDst,12,12,Path.Direction.CW);
                c.save();c.clipPath(crop);
                // Rotate the queue under fixed slots. Only the selected slot changes in single mode.
                int at=single?(i-turn+count)%count:i;
                picture(c,pair[at],width,h-10,255);
                if(rotate&&mix>0&&(!single||i==turn)){
                    int target=single?count:(i+advance)%pair.length;
                    picture(c,pair[target],width,h-10,Math.round(255*mix));
                }
                c.restore();
            }
            if(!rotate)return;
            box(c,w/2-19,h-24,38,14,7,0x77000000,0);
            box(c,w/2-12,h-18,24,2,1,0x55ffffff,0);
            box(c,w/2-12,h-18,24*Math.min(1,time/6.4f),2,1,WHITE,0);
            if(mix>=1&&!waiting){
                waiting=true;
                data.nextSlide(advance,()->{
                    if(slide==pair&&previousCount==count&&data.previews!=pair){
                        slide=data.previews;
                        turn=single?(turn+1)%count:0;
                        since=android.os.SystemClock.uptimeMillis();
                    }
                    waiting=false;postInvalidateOnAnimation();
                });
            }else if(!waiting)postInvalidateDelayed(33);
        }

        @Override public boolean dispatchKeyEvent(KeyEvent e){
            if(id==PLAYER&&!editing()&&player.getVisibility()==VISIBLE&&player.key(e))return true;
            return super.dispatchKeyEvent(e);
        }

        private void prayerLayer(Canvas c,float w,float h,boolean on,boolean timer,float opacity){
            int save=c.getSaveCount();
            if(opacity<1) c.saveLayerAlpha(0,0,w,h,Math.round(255*opacity));
            drawPrayer(c,w,h,on,timer);
            c.restoreToCount(save);
        }

        private void drawPrayer(Canvas c,float w,float h,boolean on,boolean timer){
            if(timer){
                float edge=w<190?10:14;
                float topY=Math.max(13,h*.17f);
                float headFont=Math.min(14,Math.max(10.5f,h*.12f));
                text(c,w<235?dataRow.shortPrayerLabel():dataRow.prayerCountdownLabel(),ar?edge+24:edge,topY,w-edge*2-26,headFont,WHITE,false,false);
                // 2-dot page indicator
                float dotX=ar?edge+5:w-edge-14;
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(0x59FFFFFF);c.drawCircle(dotX,topY,2.2f,pen);
                pen.setColor(0xFFFFFFFF);c.drawCircle(dotX+8,topY,2.8f,pen);
                // Live countdown digits (proportionally sized for any compact or wide card)
                float digitSize=Math.min(38,Math.min(h*.24f,w*.15f));
                pen.setTypeface(Fonts.bold(host));
                pen.setTextSize(digitSize);
                pen.setColor(dataRow.prayerInIqama()?Glass.LIGHT:WHITE);
                CardsRow.drawTimer(c,pen,dataRow.prayerCountdownClock().toString(),w/2,h*.46f,w-edge*2);
                // Smooth progress bar
                float barY=h*.68f, barW=w-edge*2, barH=Math.max(3f,Math.min(4.5f,h*.038f));
                box(c,edge,barY,barW,barH,barH/2f,0x33FFFFFF,0);
                float fill=Math.max(barH,barW*dataRow.prayerProgress());
                float fx=ar?edge+barW-fill:edge;
                box(c,fx,barY,fill,barH,barH/2f,dataRow.prayerInIqama()?Glass.LIGHT:Glass.GOLD,0);
                pen.setColor(0xFFFFFFFF);
                c.drawCircle(ar?fx:fx+fill,barY+barH/2f,barH*.75f,pen);
                // Target time / Iqama subtitle
                float subFont=Math.min(12,Math.max(9.5f,h*.105f));
                text(c,w<210?dataRow.shortPrayerFooter():dataRow.prayerCountdownSub(),edge,h*.855f,w-edge*2,subFont,SUB,false,true);
                return;
            }
            if(w<264){
                // Five rows keep each prayer and its time together even in a single slot.
                float inset=8; float row=(h-2*inset)/5f;
                float font=Math.min(16,Math.min(row*.63f,w*.08f));
                float col=(w-30)/2f;
                for(int j=0;j<5;j++){
                    float y=inset+row*(j+.5f);
                    boolean next=j==dataRow.upcoming;
                    if(next)box(c,10,y-(row-1)/2,w-20,row-1,(row-1)/2,on?0x50ffffff:0x38ffffff,0xb3ffffff);
                    text(c,dataRow.prayerValue(j,false),ar?15+col:15,y,col,font,next?WHITE:SUB,next,true);
                    text(c,dataRow.prayerValue(j,true),ar?15:15+col,y,col,font,WHITE,next,true);
                }
                return;
            }
            header(c,w,h,0);
            float cell=(w-20)/5, top=h<110?30:36, area=h-top-8;
            for(int j=0;j<5;j++){
                float x=ar?w-10-(j+1)*cell:10+j*cell;
                boolean next=j==dataRow.upcoming;
                if(next)box(c,x+1,top,cell-2,area,10,0x26ffffff,0x80ffffff);
                text(c,dataRow.prayerValue(j,false),x+2,top+area*.28f,cell-4,Math.min(19,Math.min(area*.30f,cell*.24f)),next?WHITE:SUB,false,true);
                text(c,dataRow.prayerValue(j,true),x+2,top+area*.72f,cell-4,Math.min(24,Math.min(area*.32f,cell*.245f)),WHITE,true,true);
            }
        }

        @Override protected void dispatchDraw(Canvas c){
            super.dispatchDraw(c);
            float w=getWidth()/scale;
            boolean on=editing()?selected==id:hasFocus();
            if(on){
                focusRim.setBounds(0,0,getWidth(),getHeight());
                focusRim.draw(c);
            }
            c.save();c.scale(scale,scale);
            float h=getHeight()/scale;
            int count=id==2?days(w,h):0;
            if(id==2&&weather!=null&&count==0){currentWeather(c,w,h);c.restore();return;}
            if(id==5&&data.previews.length>0){album(c,w,h);c.restore();return;}
            if(id==PLAYER){
                if(player.getVisibility()!=VISIBLE){
                    float side=Math.min(w,h)*.48f;
                    icon(c,PLAYER,(w-side)/2,(h-side)/2,Math.round(side));
                }
                c.restore();return;
            }
            if(id==0){
                float blend=dataRow.countOpacity;
                if(blend<1) prayerLayer(c,w,h,on,false,1-blend);
                if(blend>0) prayerLayer(c,w,h,on,true,blend);
                c.restore();return;
            }
            header(c,w,h,count);
            if(((id==1&&w>=275)||(id==3&&w>=260))&&reading(c,w,h)){c.restore();return;}
            if(id==DEVICE){device(c,w,h,on);c.restore();return;}
            if(count>0){
                float step=(w-22)/count;
                for(int i=0;i<count;i++){
                    float x=11+(ar?count-i-1:i)*step;
                    text(c,dayNames[i],x,57,step,13,SUB,false,true);
                    if(!showIcons)text(c,Weather.describe(host,weather.week[i].code),x,(h+42)/2,step,12,WHITE,false,true);
                    text(c,temperatures[i],x,h-16,step,13,WHITE,true,true);
                }
                c.restore();return;
            }
            int span=w>=450?3:w>=264?2:1;
            float center=(h+28)/2;
            float gap=Math.min(42,(h-32)*.39f);
            float primary=center-gap/2,secondary=center+gap/2;
            {
                CharSequence title,detail;
                switch(id){
                    case 0:title=dataRow.prayerValue(dataRow.upcoming,true);detail=dataRow.prayerSummary();break;
                    case 1:
                        title=dataRow.verseSummary();
                        detail=dataRow.readingLabel();break;
                    case 2:
                        title=weather==null?"—":L.digits(host,weather.temp+"°")+"  "+Weather.describe(host,weather.code);
                        detail=placeName;
                        if(span>1&&weather!=null)detail=detail+"   "+L.digits(host,"↑ "+weather.hi+"°   ↓ "+weather.lo+"°");
                        break;
                    case 3:
                        title=dataRow.dhikrLabel();
                        detail=dataRow.dhikrCountLabel();break;
                    case 4:
                        title=data.clock;
                        detail=span==1?data.weekday:Dates.gregFirst(host)?data.civil:data.hijri;break;
                    case 5:
                        title=data.photos;
                        detail=span==1?t("صوري","My photos"):t("عرض وإدارة الصور على التلفزيون","Manage photos on the TV");break;
                    case RADIO:
                        title=data.radio;
                        detail=span==1?data.radioState:data.radioState+"  ·  "+data.stations;break;
                    case HIJRI:
                        boolean solar=Dates.gregFirst(host);
                        title=solar?data.civil.substring(data.civil.indexOf(ar?'،':',')+2):data.hijri;
                        detail=span==1?data.weekday:solar?data.hijri:data.civil;break;
                    case DEVICE:
                        title=data.memory;
                        detail=span==1?data.storage:data.capacity;break;
                    case COUNTDOWN:
                        title=data.event;
                        detail=span==1?data.remaining:data.remaining+"  ·  "+data.eventDate;break;
                    default:return;
                }
                float edge=w<190?10:15;
                float space=Math.min(53,(h-34)/2);
                float titleSize=Math.min(span==1?17:span==2?23:32,h*.175f);
                if(id==4&&span>1)titleSize=Math.min(46,h*.22f);
                contentLine(c,title,edge,center-space/2,w-2*edge,titleSize,WHITE,true,space);
                contentLine(c,detail,edge,center+space/2,w-2*edge,Math.min(span==3?20:16,h*.125f),SUB,false,space);
            }
            c.restore();
        }
    }

    private String[] actions(){
        return new String[]{t("إضافة كارت","Add card"),t("تحريك","Move"),t("الحجم","Size"),
            layout.two?t("صف واحد","One row"):t("صف ثانٍ","Second row"),t("إزالة","Remove"),
            t("موصى به","Recommended"),t("حفظ","Save")};
    }
    private void drawEditor(Canvas c){
        if(mode==GALLERY){

            text(c,t("مكتبة الكروت","Card library"),195,150,890,29,WHITE,true,false);
            text(c,t("اختر كارت لإضافته أو لتعديل مكانه","Choose a card to add or reposition"),195,188,890,16,SUB,false,false);
            for(int i=0;i<COUNT;i++){
                int x=195+(ar?3-i%4:i%4)*226,y=213+(i/4)*112;
                boolean on=i==pick;
                box(c,x,y,211,100,18,SettingsLook.GLASS,0);
                if(on){
                    galleryFocus.setBounds(x,y,x+211,y+100);
                    galleryFocus.draw(c);
                }
                icon(c,i,x+(ar?170:14),y+16,25);
                text(c,names[i],x+14,y+64,183,17,WHITE,true,false);
                text(c,layout.has(i)?t("على الرئيسية","On home"):t("＋ إضافة","＋ Add"),x+(ar?12:46),y+28,150,13,WHITE,false,false);
            }
            text(c,t("OK  اختيار       رجوع  إلغاء","OK  Choose      Back  Cancel"),190,574,900,16,SUB,false,true);
            return;
        }
        if(!layout.free&&layout.two&&(layout.second.isEmpty()||layout.first.isEmpty())){
            float y=layout.first.isEmpty()?top:top+130;
            float x=deep?52:ar?45:335,w=deep?1176:900;
            text(c,t("انقل كارت هنا بالأسهم أو أضف كارت","Move a card here with the arrows or add one"),x,y+57,w,17,WHITE,false,true);
        }
        String[] tools=actions();
        for(int i=0;i<tools.length;i++)label(c,tools[i],241+(ar?6-i:i)*115,24,108,mode==TOOLS&&i==action);
        String hint=t("الأسهم لاختيار الكارت   ·   OK للأدوات   ·   رجوع لإلغاء التعديلات","Arrows select a card   ·   OK for tools   ·   Back discards changes");
        if(mode==TOOLS)hint=t("يمين ويسار لاختيار الأداة   ·   OK للتنفيذ   ·   رجوع للكروت","Left / right for tools   ·   OK to apply   ·   Back to cards");
        if(mode==MOVE||mode==SIZE){
            int[] r=layout.rect[selected];
            String action=mode==MOVE?t("تحريك","Move"):t("الحجم","Size")+"  "+L.digits(host,r[2]+" × "+r[3]);
            hint=action+"   ·   "+(layout.overlaps(selected)?t("فيه تداخل","Overlap"):t("OK تثبيت","OK apply"))+t("   ·   رجوع للتراجع","   ·   Back to undo");
        }
        text(c,hint,308,687,664,15,WHITE,false,true);
    }
    private static final int SELECT=5;
    /** before the first edit: the cards as the home shows them now, so that opening the editor moves nothing */
    void startFrom(java.util.Map<Integer,int[]> shown){
        if(!fresh||shown.isEmpty())return;
        StudioLayout l=StudioLayout.read("2||");
        l.first.clear();l.second.clear();l.two=false;
        int top=Integer.MAX_VALUE;
        for(int[] r:shown.values())top=Math.min(top,r[1]);
        for(java.util.Map.Entry<Integer,int[]> e:shown.entrySet()){
            boolean lower=e.getValue()[1]>top+40;
            if(lower)l.two=true;
            l.span[e.getKey()]=2;
            (lower?l.second:l.first).add(e.getKey());
        }
        for(java.util.List<Integer> row:java.util.Arrays.asList(l.first,l.second))   // the order in a row runs from the reading edge
            row.sort((a,b)->ar?shown.get(b)[0]-shown.get(a)[0]:shown.get(a)[0]-shown.get(b)[0]);
        for(java.util.Map.Entry<Integer,int[]> e:shown.entrySet())l.rect[e.getKey()]=e.getValue().clone();
        l.free=true;
        layout=l;selected=first();fresh=false;
    }
    void begin(int id){
        if(layout.has(id))selected=id;
        if(fresh){
            recommended();
            if(id>=0&&!layout.has(id))layout.add(id,layout.first);
            if(layout.has(id))selected=id;
        }
        mode=SELECT;
        arrange(true);
        hud.setAlpha(0);hud.animate().alpha(1).setDuration(210).start();
    }
    private void recommended(){
        layout=StudioLayout.read("1|120232|");
        selected=0;
    }
    private void chooseTool(){
        before=layout.encode();previous=selected;
        switch(action){
            case 0:
                mode=GALLERY;pick=0;
                hud.setAlpha(0);hud.setTranslationY(20*scale);
                hud.animate().alpha(1).translationY(0).setDuration(230).start();
                break;
            case 1:mode=MOVE;break;
            case 2:
                if(StudioLayout.MAX[selected]==1){note(t("للكارت ده حجم واحد","This card has one size"));return;}
                mode=SIZE;break;
            case 3:
                if(layout.two&&!layout.second.isEmpty()){note(t("انقل كروت الصف التاني الأول","Move the second row cards first"));return;}
                if(layout.free){
                    int shift=layout.two?130:-130;
                    for(int id:layout.first)layout.rect[id][1]+=shift;
                }
                layout.two=!layout.two;mode=SELECT;break;
            case 4:
                if(layout.first.size()+layout.second.size()==1){note(t("لازم يفضل كارت واحد","Keep at least one card"));return;}
                layout.rect[selected]=new int[4];layout.row(selected).remove(Integer.valueOf(selected));selected=first();mode=SELECT;break;
            case 5:recommended();mode=SELECT;break;
            case 6:
                for(int i=0;i<COUNT;i++)if(layout.has(i)&&layout.overlaps(i)){
                    note(t("افصل الكروت المتداخلة قبل الحفظ","Separate overlapping cards first"));return;
                }
                if(layout.first.isEmpty()){note(t("انقل كارت للصف الأول","Move a card to row one"));return;}
                Prefs.put(host,key(deep),layout.encode());
                host.closeStudio(true);return;
        }
        arrange(true);
    }
    void key(KeyEvent e){
        if(e.getAction()!=KeyEvent.ACTION_DOWN)return;
        int k=e.getKeyCode(),dx=k==KeyEvent.KEYCODE_DPAD_LEFT?-1:k==KeyEvent.KEYCODE_DPAD_RIGHT?1:0,
            dy=k==KeyEvent.KEYCODE_DPAD_UP?-1:k==KeyEvent.KEYCODE_DPAD_DOWN?1:0;
        int physicalX=dx;
        if(ar)dx=-dx;
        if(e.getRepeatCount()>0&&(dx==0&&dy==0||((mode!=MOVE&&mode!=SIZE)&&e.getRepeatCount()%3!=0)))return;
        if(k==KeyEvent.KEYCODE_BACK){
            if(mode==SELECT){host.closeStudio(false);return;}
            if(mode==MOVE||mode==SIZE){layout=StudioLayout.read(before);selected=previous;}
            mode=SELECT;
        }else if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER){
            if(mode==SELECT){mode=TOOLS;action=1;}
            else if(mode==TOOLS){chooseTool();return;}
            else if(mode==GALLERY){
                if(!layout.has(pick)){
                    if(!layout.add(pick,layout.first)&&!layout.add(pick,layout.second)){
                        note(t("صغّر كارت أو فعّل الصف التاني","Shrink a card or enable row two"));return;
                    }
                }
                selected=pick;mode=MOVE;
            }else{
                if((mode==MOVE||mode==SIZE)&&layout.overlaps(selected))return;
                mode=SELECT;
            }
        }else if(dx!=0||dy!=0){
            if(mode==TOOLS){action=(action+dx+7)%7;if(dy>0)mode=SELECT;}
            else if(mode==GALLERY){
                if(dx!=0)pick=(pick+dx+COUNT)%COUNT;
                else {
                    int next=pick+dy*4;
                    if(next>=0&&next<COUNT)pick=next;
                    else if(next==COUNT)pick=COUNT-1;
                }
            }
            else if(mode==MOVE||mode==SIZE){
                int step=e.getRepeatCount()>7?20:e.getRepeatCount()>1?10:4;
                int left=deep?52:ar?45:335;
                layout.adjust(selected,physicalX*step,dy*step,mode==SIZE,left,left+(deep?1176:900),bottom+15);
            }else if(layout.free){
                int next=layout.neighbour(selected,physicalX,dy);
                if(next==selected&&dy<0){mode=TOOLS;action=0;}
                else selected=next;
            }else{
                List<Integer> row=layout.row(selected);
                int pos=row.indexOf(selected)+dx;
                if(dy!=0){
                    List<Integer> dest=dy<0?layout.first:layout.second;
                    if(dy<0&&(row==layout.first||dest.isEmpty())){mode=TOOLS;action=0;}
                    else if(!dest.isEmpty()&&row!=dest)selected=dest.get(Math.min(pos,dest.size()-1));
                }else if(pos>=0&&pos<row.size())selected=row.get(pos);
            }
        }else return;
        arrange(true);
    }
}
