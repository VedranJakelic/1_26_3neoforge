package net.beamex.shamaschizm.world.dungeon;

import java.util.Random;
/** java.util.Random's exact 48-bit sequence, with an explicit resumable checkpoint. */
final class DungeonRandom extends Random {
    private static final long MULTIPLIER=0x5DEECE66DL, MASK=(1L<<48)-1;
    private long state;
    DungeonRandom(long seed){super(seed);}
    @Override public synchronized void setSeed(long seed){super.setSeed(seed);state=(seed^MULTIPLIER)&MASK;}
    @Override protected int next(int bits){state=(state*MULTIPLIER+11)&MASK;return (int)(state >>> (48-bits));}
    long checkpoint(){return state;}
    static DungeonRandom restore(long state){var random=new DungeonRandom(0);random.state=state&MASK;return random;}
}
