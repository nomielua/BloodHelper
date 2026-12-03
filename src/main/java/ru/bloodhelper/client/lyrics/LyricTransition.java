package ru.bloodhelper.client.lyrics;

/** Presentation only: changes emphasis without moving cue times or delaying a seek. */
public final class LyricTransition {
    private int current=-1,previous=-1;
    private long changed,position=Long.MIN_VALUE;
    private String track="";
    public void update(String identity,int index,long playback,long now,boolean animate) {
        boolean reset=!track.equals(identity)||position!=Long.MIN_VALUE&&(playback<position-400||playback>position+1800);
        if(reset){current=index;previous=-1;changed=0;track=identity;}
        else if(current!=index){previous=animate?current:-1;current=index;changed=animate?now:0;}
        position=playback;
        if(!animate||now-changed>=240_000_000L)previous=-1;
    }
    public double weight(int index,long now) {
        double t=changed==0?1:Math.clamp((now-changed)/240_000_000.0,0,1);double smooth=t*t*(3-2*t);
        return index==current?previous<0?1:smooth:index==previous?1-smooth:0;
    }
}
