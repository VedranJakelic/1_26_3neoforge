package net.beamex.shamaschizm.stylite.arena;
/** Pure geometry shared by server and client. */
public final class ArenaMath {
 public static final int BIND_TICKS=55;
 public static double radius(double age){double t=Math.clamp(age/BIND_TICKS,0,1);return 3.6*(1-t*t);}
 /** Swept contact with an accelerating ring, including foot height at crossing time. */
 public static boolean touches(double oldDistance,double distance,double oldRadius,double radius,double oldY,double y,double height,double ringY,double width){
  double old=oldDistance-oldRadius,now=distance-radius;
  if(Math.min(old,now)>width||Math.max(old,now)<-width)return false;
  double t=Math.abs(now-old)<1e-8?1:Math.clamp(-old/(now-old),0,1);
  double foot=oldY+(y-oldY)*t;
  return foot<=ringY+.14 && foot+height>=ringY-.14;
 }
}
