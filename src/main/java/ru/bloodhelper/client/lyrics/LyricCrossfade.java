package ru.bloodhelper.client.lyrics;

/** A fixed, short visual transition, independent of how long a song line lasts. */
public final class LyricCrossfade {
    private String track="",current="",previous="";
    private long changed,lastFrame,position=Long.MIN_VALUE;
    public record Frame(String previous,double progress) {}
    public Frame update(String identity,String text,long playback,long now,boolean enabled) {
        boolean reset=!enabled||!track.equals(identity)||now-lastFrame>1_500_000_000L||
                position!=Long.MIN_VALUE&&(playback<position-400||playback>position+1800);
        if(reset){current=text;previous="";changed=0;}
        else if(!text.equals(current)){previous=current;current=text;changed=now;}
        track=identity;position=playback;lastFrame=now;
        double t=changed==0?1:Math.clamp((now-changed)/220_000_000.0,0,1);
        if(t>=1)previous="";
        return new Frame(previous,t*t*(3-2*t));
    }
}
