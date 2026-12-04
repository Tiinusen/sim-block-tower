package com.simblocktower.a0;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Server-side, world-persisted checkpoint; never a physical-effect receipt by itself. */
final class A0SavedState extends SavedData {
    static final Codec<A0SavedState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("stage").forGetter(s -> s.stage),
        Codec.STRING.fieldOf("run").forGetter(s -> s.run),
        Codec.STRING.fieldOf("anchor").forGetter(s -> s.anchor),
        Codec.STRING.fieldOf("villager").forGetter(s -> s.villager),
        Codec.STRING.fieldOf("player").forGetter(s -> s.player),
        Codec.INT.fieldOf("initial_player_emeralds").forGetter(s -> s.initialPlayerEmeralds),
        Codec.LONG.fieldOf("time_occurrence").forGetter(s -> s.timeOccurrence),
        Codec.BOOL.fieldOf("observed_chunk_unload").forGetter(s -> s.unloadObserved)
    ).apply(i, A0SavedState::new));
    static final SavedDataType<A0SavedState> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(A0Probe.MOD_ID,"a0_checkpoint"),
        A0SavedState::new, CODEC);

    int stage;
    String run="", anchor="", villager="", player="";
    int initialPlayerEmeralds;
    long timeOccurrence;
    boolean unloadObserved;
    A0SavedState(){}
    A0SavedState(int stage,String run,String anchor,String villager,String player,
                 int initialPlayerEmeralds,long timeOccurrence,boolean unloadObserved){
        this.stage=stage;this.run=run;this.anchor=anchor;this.villager=villager;
        this.player=player;this.initialPlayerEmeralds=initialPlayerEmeralds;
        this.timeOccurrence=timeOccurrence;this.unloadObserved=unloadObserved;
    }
    void checkpoint(int newStage){stage=newStage;setDirty();}
    void markUnload(){if(!unloadObserved){unloadObserved=true;setDirty();}}
}
