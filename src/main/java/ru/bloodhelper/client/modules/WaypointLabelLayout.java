package ru.bloodhelper.client.modules;
import java.util.ArrayList;
import java.util.List;
/** Bounded, deterministic label placement. The actual world anchor never moves. */
public final class WaypointLabelLayout {
 public record Rect(int x,int y,int width,int height) {
  public boolean overlaps(Rect other){return x<other.x+other.width+3 && x+width+3>other.x && y<other.y+other.height+3 && y+height+3>other.y;}
 }
 private WaypointLabelLayout(){}
 public static Rect place(double anchorX,double anchorY,int w,int h,int sw,int sh,List<Rect> occupied){
  if(!Double.isFinite(anchorX)||!Double.isFinite(anchorY)||w<=0||h<=0||w>sw-8||h>sh-8)return null;
  int idealX=(int)Math.round(anchorX-w/2.),idealY=(int)Math.round(anchorY-h-9);
  List<Integer> xs=new ArrayList<>(),ys=new ArrayList<>();xs.add(idealX);ys.add(idealY);ys.add((int)Math.round(anchorY+9));
  for(var r:occupied){xs.add(r.x-w-4);xs.add(r.x+r.width+4);ys.add(r.y-h-4);ys.add(r.y+r.height+4);}
  Rect best=null;double score=Double.POSITIVE_INFINITY;
  for(int x:xs)for(int y:ys){
   Rect candidate=new Rect(Math.clamp(x,4,sw-w-4),Math.clamp(y,4,sh-h-4),w,h);
   if(occupied.stream().anyMatch(candidate::overlaps))continue;
   double dx=candidate.x-idealX,dy=candidate.y-idealY,cost=dx*dx+dy*dy;
   if(cost<score){score=cost;best=candidate;}
  }
  return best;
 }
}
