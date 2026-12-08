package net.beamex.shamaschizm.worldgen.structure;
/** Horizontal footprints: height differences never permit buildings on top of each other. */
final class AgarthaClusterBounds {
    private AgarthaClusterBounds(){}
    static boolean within(int cx,int cz,int minX,int minZ,int maxX,int maxZ){
        return minX>=(long)cx-120&&maxX<=(long)cx+120&&minZ>=(long)cz-120&&maxZ<=(long)cz+120;
    }
    static boolean overlaps(int aMinX,int aMinZ,int aMaxX,int aMaxZ,int bMinX,int bMinZ,int bMaxX,int bMaxZ){
        return (long)aMaxX+6>=bMinX&&(long)bMaxX+6>=aMinX&&(long)aMaxZ+6>=bMinZ&&(long)bMaxZ+6>=aMinZ;
    }
}
