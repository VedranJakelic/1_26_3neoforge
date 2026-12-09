package net.beamex.shamaschizm.world.atmosphere;
public final class SchizmFog {
 private SchizmFog(){}
 public static float end(double y){double depth=Math.clamp((140-y)/204,0,1);depth=depth*depth*(3-2*depth);return (float)(64-32*depth);}
 public static boolean bowels(int roomBaseY){return roomBaseY<100;}
}
