package ru.bloodhelper.client.community;
/** Menu coordinates, independently testable at every supported GUI scale. */
public final class ChangelogLayout {
 private ChangelogLayout(){}
 public record Box(int x,int y,int width,int height,int rows){public boolean contains(double x,double y){return width>0&&x>=this.x&&x<this.x+width&&y>=this.y&&y<this.y+height;}}
 public static Box box(int width,int height,int lines){
  if(width<400||height<180)return new Box(10,10,0,0,0);
  int w=Math.min(220,(width-200)/2-20),maxHeight=Math.min(176,height-20),rows=Math.max(1,Math.min(Math.max(0,lines),(maxHeight-36)/10));
  return new Box(10,10,w,Math.min(maxHeight,36+rows*10),rows);
 }
}
