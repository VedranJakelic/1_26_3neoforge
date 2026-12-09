package net.beamex.shamaschizm.mimic;
/** Stored on the chest block entity, so breaking/replacing a chest cannot inherit its old roll. */
public interface MimicChest {
 int UNKNOWN=0,ORDINARY=1,MIMIC=2,OPENED=3;
 int mimicDecision();
 void mimicDecision(int value);
}
