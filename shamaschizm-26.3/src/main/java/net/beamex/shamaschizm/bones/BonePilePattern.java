package net.beamex.shamaschizm.bones;
import java.util.function.IntUnaryOperator;
/** Sampling without replacement: exactly count distinct layers, in a fixed number of draws. */
final class BonePilePattern {
    private BonePilePattern(){}
    static int mask(IntUnaryOperator nextInt,int count){
        if(count<1||count>6)throw new IllegalArgumentException("Bone layer count must be 1–6");
        int[] available={0,1,2,3,4,5};int mask=0;
        for(int i=0;i<count;i++){
            int j=i+nextInt.applyAsInt(6-i),value=available[j];
            available[j]=available[i];available[i]=value;mask|=1<<value;
        }
        return mask;
    }
}
