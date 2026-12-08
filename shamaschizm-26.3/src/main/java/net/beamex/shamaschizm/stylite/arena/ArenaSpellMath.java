package net.beamex.shamaschizm.stylite.arena;
/** Shared timing and tuning, kept independent of rendering and world access. */
public final class ArenaSpellMath {
 public static final int LIGHTNING_TICKS=60,TORNADO_TICKS=240;
 public static final int SWARM_TARGET=400,CAPTURE_TICKS=16,FLING_COOLDOWN=45;
 public static final double TORNADO_SPEED=.035,TORNADO_RANGE=4,MAX_PUSH_SPEED=.70,PULL_RADIUS=6,FLING_SPEED=1.35,FLING_LIFT=1.35;
 public static double pullStrength(double distance){return distance>PULL_RADIUS?0:.12+.10*(1-Math.clamp(distance/PULL_RADIUS,0,1));}
 public static int swarmDeficit(int alive){return Math.max(0,SWARM_TARGET-alive);}
 public static float radius(float age){float t=Math.clamp(age/LIGHTNING_TICKS,0,1);return 3*(1-t*t);}
 public static double targetWeight(double exitDistance){return 1+4*Math.max(0,1-exitDistance/12);}
 private ArenaSpellMath(){}
}
