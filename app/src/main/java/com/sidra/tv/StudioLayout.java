package com.sidra.tv;

import java.util.ArrayList;
import java.util.List;

/** Row order runs from the reading edge. Only valid, non-overlapping layouts are persisted. */
final class StudioLayout {
    static final int SLOTS = 6;
    static final int[] MAX = {3,2,2,2,2,2,2,2,2,2,2};
    final List<Integer> first = new ArrayList<>(), second = new ArrayList<>();
    final int[] span = {2,2,1,1,1,1,1,1,1,1,1};
    boolean two;

    List<Integer> row(int id) { return second.contains(id) ? second : first; }
    int used(List<Integer> row) {
        int n=0;
        for (int i : row) n+=span[i];
        return n;
    }
    boolean has(int id) { return first.contains(id)||second.contains(id); }
    boolean add(int id, List<Integer> target) {
        if (has(id) || used(target)>=SLOTS || target==second&&!two) return false;
        span[id]=Math.min(span[id],SLOTS-used(target));
        target.add(id);
        return true;
    }
    boolean resize(int id,int delta) {
        int n=span[id]+delta;
        if (!has(id)||n<1||n>MAX[id]) return false;
        if (used(row(id))+delta>SLOTS) {
            int other=-1;
            for (int i:row(id)) if (i!=id&&span[i]>1) { other=i; break; }
            if (other==-1) return false;
            span[other]--;
        }
        span[id]=n;
        return true;
    }
    boolean move(int id,int dx,int dy) {
        List<Integer> r=row(id);
        int pos=r.indexOf(id);
        if(pos<0)return false;
        if(dy!=0){
            List<Integer> target=dy>0?second:first;
            if(!two||target==r||used(target)+span[id]>SLOTS)return false;
            r.remove(pos);
            target.add(Math.min(pos,target.size()),id);
        }else{
            if(pos+dx<0||pos+dx>=r.size())return false;
            java.util.Collections.swap(r,pos,pos+dx);
        }
        return true;
    }
    // Optional absolute coordinates in the same logical plane as MainActivity.
    final int[][] rect=new int[MAX.length][4];
    boolean free;
    static int limit(int value,int low,int high){return Math.max(low,Math.min(value,high));}
    void constrain(int id,int left,int right,int bottom){
        int[] b=rect[id];
        b[2]=limit(b[2],136,Math.min(760,right-left));
        b[3]=limit(b[3],96,Math.min(280,bottom-86));
        b[0]=limit(b[0],left,right-b[2]);
        b[1]=limit(b[1],86,bottom-b[3]);
    }
    void adjust(int id,int dx,int dy,boolean size,int left,int right,int bottom){
        free=true;
        int[] b=rect[id];
        if(size){
            int w=limit(b[2]+dx,136,Math.min(760,right-left));
            int h=limit(b[3]-dy,96,Math.min(280,bottom-86));
            b[0]+=(b[2]-w)/2;b[1]+=(b[3]-h)/2;
            b[2]=w;b[3]=h;
        }else{b[0]+=dx;b[1]+=dy;}
        constrain(id,left,right,bottom);
    }
    boolean overlaps(int id){
        int[] a=rect[id];
        for(int j=0;j<rect.length;j++)if(id!=j&&has(j)){
            int[] b=rect[j];
            if(a[0]<b[0]+b[2]+4&&a[0]+a[2]+4>b[0]&&a[1]<b[1]+b[3]+4&&a[1]+a[3]+4>b[1])return true;
        }
        return false;
    }
    int neighbour(int id,int dx,int dy){
        int best=id;
        double score=Double.MAX_VALUE;
        for(int i=0;i<rect.length;i++)if(i!=id&&has(i)){
            int[] a=rect[id],b=rect[i];
            int x=b[0]-a[0]+(b[2]-a[2])/2,y=b[1]-a[1]+(b[3]-a[3])/2;
            int forward=x*dx+y*dy,cross=Math.abs(x*dy-y*dx);
            if(forward>0&&forward+cross*2.0<score){score=forward+cross*2.0;best=i;}
        }
        return best;
    }

    String encode(){
        StringBuilder b=new StringBuilder(two?"2":"1");
        for(List<Integer> r:java.util.Arrays.asList(first,second)){
            b.append('|');
            for(int i:r)b.append(Character.forDigit(i,36)).append(span[i]);
        }
        if(free)for(int i=0;i<rect.length;i++)if(has(i)){
            b.append(';').append(i);
            for(int n:rect[i])b.append(',').append(n);
        }
        return b.toString();
    }
    static StudioLayout read(String value){
        StudioLayout l=new StudioLayout();
        String[] sections=value.split(";");
        if(sections.length==0)return defaults();
        String[] parts=sections[0].split("\\|",-1);
        if(parts.length!=3||!parts[0].matches("[12]"))return defaults();
        l.two=parts[0].equals("2");
        for(int r=1;r<=2;r++){
            String s=parts[r];
            if(s.length()%2!=0)return defaults();
            for(int p=0;p<s.length();p+=2){
                int id=Character.digit(s.charAt(p),36),size=s.charAt(p+1)-'0';
                if(id<0||id>=MAX.length||size<1||size>MAX[id])return defaults();
                l.span[id]=size;
                if(!l.add(id,r==1?l.first:l.second)||l.span[id]!=size)return defaults();
            }
        }
        if(sections.length>1)try{
            for(int i=1;i<sections.length;i++){
                String[] fields=sections[i].split(",");
                if(fields.length!=5)return l;
                int id=Integer.parseInt(fields[0]);
                if(id<0||id>=MAX.length||!l.has(id))return l;
                for(int j=0;j<4;j++)l.rect[id][j]=Integer.parseInt(fields[j+1]);
            }
            l.free=true;
        }catch(NumberFormatException ignored){l.free=false;}
        return l.first.isEmpty()&&l.second.isEmpty()?defaults():l;
    }
    private static StudioLayout defaults(){
        StudioLayout l=new StudioLayout();
        java.util.Collections.addAll(l.first,2,1,0,3);
        return l;
    }
}
