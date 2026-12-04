package com.simblocktower.a0;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Persisted B2 session plus complete serialized I0-gateway snapshot. */
final class A0B2State extends SavedData {
    static final Codec<A0B2State> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.INT.fieldOf("stage").forGetter(s->s.stage),
        Codec.STRING.fieldOf("run").forGetter(s->s.run),
        Codec.STRING.fieldOf("anchor").forGetter(s->s.anchor),
        Codec.STRING.fieldOf("player").forGetter(s->s.player),
        Codec.STRING.fieldOf("npc_uuid").forGetter(s->s.npcUuid),
        Codec.BOOL.fieldOf("chunk_unloaded").forGetter(s->s.chunkUnloaded),
        Codec.BOOL.fieldOf("chunk_rejoined").forGetter(s->s.chunkRejoined),
        Codec.BOOL.fieldOf("cash_drop_observed").forGetter(s->s.cashDropObserved),
        Codec.LONG.fieldOf("time_cursor").forGetter(s->s.timeCursor),
        Codec.STRING.fieldOf("gateway_snapshot").forGetter(s->s.gatewaySnapshot)
    ).apply(i,A0B2State::new));
    static final SavedDataType<A0B2State> TYPE=new SavedDataType<>(
        Identifier.fromNamespaceAndPath(A0B2Probe.MOD_ID,"a0_b2_checkpoint"), A0B2State::new,CODEC);

    int stage;
    String run="",anchor="",player="",npcUuid="",gatewaySnapshot="";
    boolean chunkUnloaded,chunkRejoined,cashDropObserved;
    long timeCursor;
    A0B2State(){}
    A0B2State(int stage,String run,String anchor,String player,String npcUuid,
              boolean chunkUnloaded,boolean chunkRejoined,boolean cashDropObserved,long timeCursor,String gatewaySnapshot){
        this.stage=stage;this.run=run;this.anchor=anchor;this.player=player;
        this.npcUuid=npcUuid;this.chunkUnloaded=chunkUnloaded;this.chunkRejoined=chunkRejoined;
        this.cashDropObserved=cashDropObserved;
        this.timeCursor=timeCursor;this.gatewaySnapshot=gatewaySnapshot;
    }
    void stage(int newStage){this.stage=newStage;setDirty();}
}
