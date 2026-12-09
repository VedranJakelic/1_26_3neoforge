package net.beamex.shamaschizm.stylite;
/** Save migration and fall threshold, independent of world/render access. */
public final class StylitePhaseMath {
 public static double descent(double accumulated,double previousY,double currentY){
  if(!Double.isFinite(previousY))return 0;
  double drop=previousY-currentY;return drop>0?accumulated+drop:drop<-.01?0:accumulated;
 }
 public static boolean fallen(double descent){return descent>.5;}
 public static float health(float saved,boolean migrated){return Math.clamp(migrated?saved:saved*5,0,200);}
 private StylitePhaseMath(){}
}
