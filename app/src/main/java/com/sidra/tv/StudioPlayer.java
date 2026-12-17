package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.util.TypedValue;
import android.text.TextUtils;

/** Compact version of the library player, using its portrait, equalizer and timeline. */
final class StudioPlayer extends FrameLayout {
    private final float unit;
    private final boolean ar;
    private final TextView time, total;
    private final ImageView fallback;
    private final ImageView[] buttons=new ImageView[5];
    private final ImageView image;
    private final FrameLayout frame;
    private final EqBars eq;
    private final SeekLine line;
    private Ibtihal.Sheikh portrait;
    private int choice=1;
    private boolean selected,wide,extras,queue,live,paused;
    private final Runnable tick=this::progress;

    StudioPlayer(Context c,float scale){
        super(c);
        unit=scale;
        ar=L.ar(c);
        setLayoutDirection(L.dir(c));
        frame=new FrameLayout(c);
        addView(frame);
        fallback=new ImageView(c);fallback.setImageResource(R.drawable.ic_book);fallback.setColorFilter(-1);addView(fallback);
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff2d5488,0xff122443});
        g.setCornerRadius(12*unit);
        fallback.setBackground(g);
        image=new ImageView(c);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(Glass.fill(0x01000000,12*unit));
        image.setClipToOutline(true);
        addView(image);
        time=label(false);total=label(false);

        eq=new EqBars(c,28,0xb3ffffff);
        addView(eq);
        line=new SeekLine(c,unit*.44f);
        line.setFocusable(false);
        addView(line);
        for(int i=0;i<5;i++){
            buttons[i]=new ImageView(c);
            buttons[i].setScaleType(ImageView.ScaleType.FIT_CENTER);
            addView(buttons[i]);
        }
    }
    private String t(String a,String e){return ar?a:e;}
    private TextView label(boolean bold){
        TextView v=new TextView(getContext());
        v.setTypeface(bold?Fonts.bold(getContext()):Fonts.medium(getContext()));
        v.setTextColor(-1);v.setGravity(Gravity.CENTER);
        v.setIncludeFontPadding(false);v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);
        addView(v);return v;
    }
    void bind(){
        Ibtihal.Track track=IbtihalPlayer.current();
        queue=track!=null&&IbtihalPlayer.active();
        live=!queue&&QuranPlayer.playing==-1;
        paused=queue?IbtihalPlayer.paused:QuranPlayer.paused;
        setVisibility(queue||QuranPlayer.active()?VISIBLE:GONE);
        if(getVisibility()!=VISIBLE){removeCallbacks(tick);return;}
        image.setContentDescription(queue?track.title+" · "+track.sheikhName:QuranPlayer.label(getContext()));
        Ibtihal.Sheikh person=queue?track.artist:null;
        if(person!=portrait){
            portrait=person;
            image.setImageDrawable(null);
            if(person!=null){
                Context app=getContext().getApplicationContext();
                android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
                    Bitmap b=Ibtihal.photo(app,person);
                    post(()->{if(portrait==person)image.setImageBitmap(b);});
                });
            }
        }
        if(live||!queue&&(choice>2||choice<0))choice=1;
        requestLayout();paint();progress();
    }
    private void progress(){
        removeCallbacks(tick);
        if(!isShown())return;
        int at=queue?IbtihalPlayer.position():QuranPlayer.elapsed(false);
        int all=queue?IbtihalPlayer.length():QuranPlayer.elapsed(true);
        line.set(at,all);
        time.setText(L.digits(getContext(),IbtihalActivity.clock(line.shown())));
        total.setText(L.digits(getContext(),IbtihalActivity.clock(all)));
        if(!paused)postDelayed(tick,500);
    }
    @Override protected void onVisibilityChanged(View v,int visibility){
        super.onVisibilityChanged(v,visibility);
        if(line!=null&&visibility==VISIBLE)post(tick);
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow();}
    void highlight(boolean on){selected=on;choice=1;paint();}
    boolean key(KeyEvent e){
        int k=e.getKeyCode();
        if(choice==-1&&(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT)){
            if(e.getAction()==KeyEvent.ACTION_DOWN)line.onKeyDown(k,e);
            else if(e.getAction()==KeyEvent.ACTION_UP)line.onKeyUp(k,e);
            progress();
            return true;
        }
        int n=choice;
        if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT){
            int delta=(k==KeyEvent.KEYCODE_DPAD_LEFT)==ar?1:-1;
            n+=delta;
            if(n<0||n>4||choice<3&&n>=3||choice>=3&&n<3||!wide||live)return false;
        }else if(k==KeyEvent.KEYCODE_DPAD_UP&&queue&&choice>=0&&choice<3)n=-1;
        else if(k==KeyEvent.KEYCODE_DPAD_DOWN&&choice==-1)n=1;
        else if(k==KeyEvent.KEYCODE_DPAD_DOWN&&extras&&choice<3)n=choice==2?4:3;
        else if(k==KeyEvent.KEYCODE_DPAD_UP&&choice>=3)n=1;
        else return false;
        if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){choice=n;paint();}
        return true;
    }
    void operate(){
        if(choice==1||choice==-1){if(queue)IbtihalPlayer.toggle();else QuranPlayer.toggle(getContext());}
        else if(choice==3)IbtihalPlayer.shuffle=!IbtihalPlayer.shuffle;
        else if(choice==4)IbtihalPlayer.repeat=(IbtihalPlayer.repeat+1)%4;
        else if(queue){if(choice==0)IbtihalPlayer.previous();else IbtihalPlayer.next();}
        else if(!live)QuranPlayer.start(getContext(),1+Math.floorMod(QuranPlayer.playing-1+(choice==0?-1:1),114));
        paint();
    }
    private void paint(){
        line.cardFocus(selected&&choice==-1);
        requestLayout();
        String[] modes=ar?new String[]{"متتابع","تكرار الكل","تكرار المقطع","مقطع واحد"}:
                new String[]{"In order","Repeat all","Repeat one","Just one"};
        String[] labels={t("السابق","Previous"),paused?t("تشغيل","Play"):t("إيقاف","Pause"),t("التالي","Next"),
            IbtihalPlayer.shuffle?t("عشوائي: نعم","Shuffle: on"):t("عشوائي: لا","Shuffle: off"),modes[IbtihalPlayer.repeat]};
        int[] repeat={R.drawable.ic_studio_order,R.drawable.ic_q_repeat,R.drawable.ic_studio_one,R.drawable.ic_studio_end};
        int[] icons={R.drawable.ic_studio_skip,paused?R.drawable.ic_np_play:R.drawable.ic_np_pause,
                R.drawable.ic_studio_skip,R.drawable.ic_shuffle,repeat[IbtihalPlayer.repeat]};
        for(int i=0;i<5;i++){
            boolean f=selected&&choice==i;
            ImageView b=buttons[i];
            b.setContentDescription(labels[i]);
            b.setImageResource(icons[i]);
            b.setScaleX(i==0?-1:1);
            GradientDrawable pill=SettingsLook.pill(f,Math.round(40*unit));
            if(!f&&i==3&&IbtihalPlayer.shuffle)pill.setColor(0x59ffffff);
            b.setBackground(pill);b.setColorFilter(f?SettingsLook.INK:-1);
        }
    }
    private void place(View v,float x,float y,float w,float h,float size){
        if(v instanceof TextView)((TextView)v).setTextSize(TypedValue.COMPLEX_UNIT_PX,size*unit);
        if(ar)x=getWidth()/unit-x-w;
        int a=Math.round(x*unit),b=Math.round(y*unit),width=Math.round(w*unit),height=Math.round(h*unit);
        v.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        v.layout(a,b,a+width,b+height);
    }
    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        float w=getWidth()/unit,h=getHeight()/unit;
        float edge=Math.min(18,Math.min(w*.05f,h*.07f));
        float art=Math.min(h-2*edge,w*.32f);
        float cy=(h-art)/2;
        frame.setBackground(Glass.fill(0x26ffffff,16*unit));
        place(frame,edge,cy,art,art,0);
        float pad=Math.max(2,art*.028f);
        int inset=Math.round(art*unit*.24f);
        fallback.setPadding(inset,inset,inset,inset);
        for(View v:new View[]{fallback,image})place(v,edge+pad,cy+pad,art-2*pad,art-2*pad,0);
        float x=art+edge*2,space=w-x-edge,mid=x+space/2;
        wide=!live;
        extras=queue;
        float bh=Math.min(48,Math.min(h*.22f,space/3.6f));
        float gap=Math.min(12,bh*.18f);
        float bw=Math.min(bh*1.65f,(space-2*gap)/3.3f);
        float by=h-edge-bh-(extras?bh*.85f+gap:0);
        float bar=by-(h>=145&&space>=135?28:9);
        boolean times=h>=145&&space>=135&&!live;
        float ew=Math.min(space*.80f,280);
        float eh=Math.min(44,(bar-edge)*.55f);
        if(choice==-1&&bar<55)eq.layout(0,0,0,0);
        else place(eq,mid-ew/2,Math.max(2,(bar-eh)/2-3),ew,eh,0);
        if(live)line.layout(0,0,0,0);
        else place(line,x,bar-33,space,44,0);
        if(times){
            place(time,x+3,bar+1,64,20,13);
            place(total,x+space-67,bar+1,64,20,13);
        }else{time.layout(0,0,0,0);total.layout(0,0,0,0);}
        for(int i=0;i<5;i++){
            ImageView v=buttons[i];
            float height=i==1?bh:i<3?bh*.92f:bh*.85f;
            int padding=Math.round(height*unit*(i==1?.14f:.19f));
            v.setPadding(padding,padding,padding,padding);
            if(i==1)place(v,mid-bw*.65f,by,bw*1.3f,bh,0);
            else if(i<3&&wide)place(v,mid+(i==0?-1.65f:.65f)*bw+(i==0?-gap:gap),by+(bh-height)/2,bw,height,0);
            else if(i>=3&&extras)place(v,mid+(i==3?-bw-gap/2:gap/2),by+bh+gap,bw,height,0);
            else v.layout(0,0,0,0);
        }
    }
}
