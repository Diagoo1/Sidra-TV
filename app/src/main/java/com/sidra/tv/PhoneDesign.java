package com.sidra.tv;

import android.content.Context;
import java.util.*;
import org.json.*;

final class PhoneDesign {
    private static final String[] KEYS={"studio_home","studio_depth","depth_home","depth_saver","depth_mix_minutes","saver_sound","saver_station","saver_clock","saver_clock_size","saver_layout","saver_zoom","tiles"};
    private static final String[] DEFAULTS={"","","","","5","off","","digital","80","","on","m"};

    private static boolean validLayout(String s,boolean deep,int edge,boolean ar) {
        if(s.isEmpty())return true;
        if(s.length()>450)return false;
        StudioLayout l=StudioLayout.read(s);
        if(!s.equals(l.encode()))return false;
        if(!l.free)return true;
        int left=deep?52:ar?45:335;
        for(int i=0;i<l.rect.length;i++)if(l.has(i)){
            l.constrain(i,left,left+(deep?1176:900),edge+15);
            if(l.overlaps(i))return false;
        }
        return s.equals(l.encode());
    }
    private static String thumbnail(Context c,DepthScenes.Scene s){
        if(s.thumb==null)return "";
        try{
            android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();
            String file=DepthScenes.file(c,s.thumb).getPath();
            o.inSampleSize=1;o.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeFile(file,o);
            while(o.outWidth/o.inSampleSize>320)o.inSampleSize*=2;
            o.inJustDecodeBounds=false;
            android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeFile(file,o);
            if(b==null)return "";
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            b.compress(android.graphics.Bitmap.CompressFormat.JPEG,70,out);
            b.recycle();
            return android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
        }catch(RuntimeException ignored){return "";}
    }
    static JSONObject request(Context c, JSONObject post)throws Exception{
        JSONObject locked=new JSONObject().put("locked",true);
        if(!PhoneService.layoutOpen(c))return locked;
        int profile=Prefs.profile(c);
        JSONObject values=new JSONObject();
        for(int i=0;i<KEYS.length;i++)values.put(KEYS[i],Prefs.get(c,KEYS[i],DEFAULTS[i]));
        boolean ar=L.ar(c);
        JSONArray scenes=new JSONArray(),stations=new JSONArray();
        Set<String> ready=new HashSet<>();
        int budget=140000;
        for(DepthScenes.Scene s:DepthScenes.list(c))if(DepthScenes.ready(c,s)){
            ready.add(s.id);
            String thumb=budget>0?thumbnail(c,s):"";
            if(thumb.length()>budget)thumb="";
            budget-=thumb.length();
            scenes.put(new JSONObject().put("id",s.id).put("ar",s.ar).put("en",s.en).put("thumb",thumb));
        }
        if(!ready.isEmpty())ready.add("mix");
        ready.add("");
        List<String> radio=new ArrayList<>();
        for(Reciters.Station r:Reciters.stations(c)){stations.put(r.name);radio.add(r.name);}
        Set<String> switches=new HashSet<>();
        for(Object[] part:Prefs.PARTS){
            String k="show_"+part[0];
            switches.add(k);values.put(k,Prefs.on(c,(String)part[0])?"1":"0");
        }
        for(String part:new String[]{"date","weather","clock","zone","verse","prayer","occasion","season","track"}){
            String k="sv_"+part;
            switches.add(k);values.put(k,Prefs.get(c,k,"1"));
        }
        JSONObject sources=new JSONObject(),sounds=new JSONObject(),readers=new JSONObject();
        sources.put("builtin","").put("mix","");
        if(MyVideo.there(c))sources.put("video","");
        java.io.File[] mine=Library.mine(c).listFiles();
        if(mine!=null&&mine.length>0)sources.put("mine","");
        for(String id:PhotoSets.all(c))if(!PhotoSets.files(c,id).isEmpty())sources.put("set:"+id,PhotoSets.name(c,id));
        JSONObject catalog=Library.cached(c);
        if(catalog!=null){
            for(JSONObject item:Library.list(catalog,"live"))if(Library.has(c,item.optString("file")))
                sources.put("live:"+item.getString("id"),Library.name(c,item));
            for(JSONObject item:Library.list(catalog,"photos")){
                String cat=item.optString("cat");
                if(!cat.isEmpty()&&!sources.has("cat:"+cat)&&!Library.downloaded(c,cat).isEmpty())sources.put("cat:"+cat,cat);
            }
            for(JSONObject item:Library.list(catalog,"sounds"))if(Library.has(c,item.optString("file")))
                sounds.put("relax:"+item.getString("id"),Library.name(c,item));
        }
        for(Reciters.Reciter r:Reciters.load(c))readers.put(QuranLib.PREFIX+r.id,r.name);
        values.put("saver_reciter",Prefs.get(c,"saver_reciter",""));
        values.put("bg_source",Backdrop.chosen(c)).put("bg_order",Prefs.get(c,"bg_order","random")).put("bg_every",Backdrop.minutes(c));
        values.put("sv_source",Prefs.get(c,"sv_source",""));
        values.put("home_clock",Prefs.get(c,"home_clock","digital")).put("home_clock_size",Prefs.get(c,"home_clock_size","100"));
        values.put("theme",Prefs.get(c,"theme","gold")).put("glass_blur",Prefs.get(c,"glass_blur","1"));
        for(String prefix:new String[]{"depth_home_","depth_saver_"}){
            for(String part:new String[]{"size","dx","dy"})values.put(prefix+part,Prefs.get(c,prefix+part,part.equals("size")?"100":"0"));
        }
        values.put("photo_rotation",Prefs.get(c,"photo_rotation","slide"));
        values.put("photo_columns",Prefs.get(c,"photo_columns","3"));
        values.put("dock_count",Prefs.get(c,"dock_count","0"));
        values.put("cards_order",Prefs.get(c,"cards_order","0"));
        values.put("depth_cards",Prefs.get(c,"depth_cards","prayer,verse"));
        String revision=profile+"-"+Prefs.rev(c)+"-"+values.toString().hashCode();
        if(post!=null){
            if(!revision.equals(post.optString("revision")))return new JSONObject().put("stale",true);
            JSONObject delta=post.getJSONObject("changes");
            Map<String,String> edits=new HashMap<>();
            Set<String> failed=new LinkedHashSet<>();   // one bad change never costs the person the others
            for(Iterator<String> it=delta.keys();it.hasNext();){
                String k=it.next(),v=delta.getString(k);
                if(values.has(k)&&v.equals(values.getString(k)))continue;   // already so: nothing to check, nothing to fail
                boolean ok;
                switch(k){
                    case "studio_home":case "studio_depth":ok=true;break;
                    case "depth_home":case "depth_saver":ok=ready.contains(v);break;
                    case "depth_mix_minutes":ok=v.matches("1|3|5|10|15|30|60");break;
                    case "saver_sound":ok=v.matches("off|nature|mix|radio|reciter|tasbeeh|salat")||sounds.has(v);break;
                    case "saver_reciter":ok=readers.has(v);break;
                    case "bg_source":ok=sources.has(v);break;
                    case "sv_source":ok=v.isEmpty()||sources.has(v);break;
                    case "bg_order":ok=v.matches("random|list");break;
                    case "bg_every":ok=v.matches("1|3|5|10|15|30|60");break;
                    case "saver_station":ok=radio.contains(v);break;
                    case "depth_home_size":case "depth_saver_size":ok=v.matches("80|100|120");break;
                    case "depth_home_dx":case "depth_saver_dx":ok=v.matches("-10|0|10");break;
                    case "depth_home_dy":case "depth_saver_dy":ok=v.matches("-4|0|4");break;
                    case "glass_blur":ok=v.matches("[01]");break;
                    case "theme":ok=Arrays.asList(Glass.THEMES).contains(v);break;
                    case "home_clock_size":ok=v.matches("80|100|120|140|160|180|200");break;
                    case "home_clock":case "saver_clock":ok=v.matches("analog|digital");break;
                    case "saver_clock_size":ok=v.matches("[5-9]0|1[0-4]0");break;
                    case "saver_zoom":ok=v.matches("on|off");break;
                    case "saver_layout":ok=v.isEmpty()||v.matches("stack|left|right");break;
                    case "photo_rotation":ok=v.matches("one|group|slide|still");break;
                    case "photo_columns":ok=v.matches("[1-5]");break;
                    case "dock_count":ok=v.matches("0|[4-9]|1[012]");break;
                    case "tiles":ok=v.matches("s|m|l");break;
                    case "cards_order":ok=v.matches("[0-3]");break;
                    case "depth_cards":ok=v.matches("(prayer|verse|adhkar)(,(prayer|verse|adhkar)){0,2}")||v.isEmpty();break;
                    default:ok=switches.contains(k)&&v.matches("[01]");
                }
                if(ok)edits.put(k,v); else failed.add(k);
            }
            for(String k:new String[]{"studio_home","studio_depth"}){
                String tiles=edits.containsKey("tiles")?edits.get("tiles"):values.getString("tiles");
                int edge=MainActivity.designEdge(c,tiles);
                if(edits.containsKey("show_dock"))edge="0".equals(edits.get("show_dock"))?632:MainActivity.designShelf(tiles);
                // only a layout being sent is judged: the remote lets the tile size change under a kept one, so does the phone
                if(edits.containsKey(k)&&!validLayout(edits.get(k),k.equals("studio_depth"),edge,ar))
                    for(String drop:new String[]{k,"tiles","show_dock"}){if(edits.remove(drop)!=null)failed.add(drop);}   // the layout, or what would no longer fit it
            }
            if(edits.isEmpty()&&!failed.isEmpty())return new JSONObject().put("ok",false).put("failed",new org.json.JSONArray(failed));
            if(!PhoneService.layoutOpen(c)||profile!=Prefs.profile(c))return locked;
            Prefs.applyDesign(c,edits);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
                Glass.paint(c);
                MainActivity a=MainActivity.front;
                if(a!=null&&!a.isFinishing()&&!a.isDestroyed())a.recreate();
                if(FloatingCardsService.running)FloatingCardsService.sync(c);
            });
            JSONObject done=new JSONObject().put("ok",true);
            if(!failed.isEmpty())done.put("failed",new org.json.JSONArray(failed));
            return done;
        }
        if(!PhoneService.layoutOpen(c)||profile!=Prefs.profile(c))return locked;
        JSONObject edges=new JSONObject();
        for(String size:new String[]{"s","m","l"})edges.put(size,MainActivity.designShelf(size));
        return new JSONObject().put("ok",true).put("values",values).put("revision",revision)
            .put("sources",sources).put("sounds",sounds).put("readers",readers).put("ar",ar).put("edges",edges).put("scenes",scenes).put("stations",stations);
    }
}
