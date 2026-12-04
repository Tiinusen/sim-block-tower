package com.simblocktower.a3;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * D1 milestone gate: five previously NOT_VERIFIED physical FS tests, followed
 * by sixteen deterministic lift *contract* probes. Never represents these
 * model results as physical cabin/passenger integration.
 */
final class A3MilestoneG2BatchSuite {
    static final String SUITE="A3_G2_MILESTONE_GATE_V31";
    private final ServerPlayer player;
    private A3FloorTakeoverSuite floor;
    private final String runId=UUID.randomUUID().toString();
    private final List<String> outcomes=new ArrayList<>();
    private final StringBuilder pending=new StringBuilder();
    private int probe=-1,delay,lines;
    private boolean done,ioFailure;

    private A3MilestoneG2BatchSuite(ServerPlayer player,A3FloorTakeoverSuite floor){
        this.player=player;this.floor=floor;
        log("milestone_begin","physical_fs_targeted","FS1,FS2,FS3,FS4,FS8",
            "already_passed_not_retested","FS0,FS5,FS6,FS7",
            "lift_contract_probes","16","physical_lift_verification","false",
            "poc_source_reused","false","phase","FLOOR_HANDOFF");
        flush();
    }
    static A3MilestoneG2BatchSuite start(ServerPlayer p){
        A3FloorTakeoverSuite f=A3FloorTakeoverSuite.startFocused(p);
        return f==null?null:new A3MilestoneG2BatchSuite(p,f);
    }
    boolean finished(){return done;}
    void tick(){
        if(done)return;
        if(floor!=null){
            floor.tick();
            if(floor.finished()){
                for(String outcome:floor.focusedOutcomes()){
                    outcomes.add(outcome);
                    log("targeted_floor_retest_result","test_and_status",outcome);
                }
                floor=null;probe=0;delay=20;
                flush();say("G1: fem riktade golvprov avslutade. G2-kontraktsproven börjar.");
            }
            return;
        }
        if(delay-->0)return;
        if(probe>=A3LiftSafetyKernel.TESTS.length){finish();return;}
        A3LiftSafetyKernel.CaseResult result=A3LiftSafetyKernel.run(probe);
        outcomes.add(result.test()+":"+result.status());
        log("lift_contract_probe_result","index",Integer.toString(probe),
            "test",result.test(),"status",result.status(),
            "explanation",result.detail(),"state_transitions",Integer.toString(result.transitions()),
            "riders_recorded",Integer.toString(result.ridersPreserved()),
            "real_cabin_exercised","false","real_npc_boarding_exercised","false");
        if(result.status().startsWith("FAIL"))say("G2 modellrisk: "+result.test()+" -> "+result.detail());
        probe++;delay=20; // one second between contract probes
    }
    private void finish(){
        log("suite_complete","tests","FS1,FS2,FS3,FS4,FS8 + LP0-LP15",
            "outcomes",String.join("|",outcomes),
            "targeted_fs_count","5","pure_contract_count","16",
            "production_lift_verified","false","visible_moving_cabin_verified","false",
            "physical_passenger_boarding_verified","false","replay_earlier_passes","false");
        flush();done=true;
        if(!ioFailure){
            try{
                java.nio.file.Path target=java.nio.file.Path.of("a3-auto-exit.ready");
                java.nio.file.Path log=java.nio.file.Path.of("sbt-a3-evidence","events-"+runId+".jsonl");
                if(Files.exists(log)&&Files.readString(log,StandardCharsets.UTF_8)
                        .contains("\"event\":\"suite_complete\"")){
                    Files.writeString(target,SUITE+"\n"+runId+"\n",StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
                    say("A3 G2 MILESTONE KLAR. Minecraft stangs om 10 sekunder och evidens exporteras.");
                }else say("Evidensen saknar slutkvittens. Klienten lamnas oppen for felsokning.");
            }catch(IOException e){say("Ingen autostangning: "+e.getMessage());}
        }
    }
    private void say(String text){player.sendSystemMessage(Component.literal("A3 G2: "+text));}
    private void log(String event,String...fields){
        StringBuilder line=new StringBuilder("{\"schema\":16,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+event+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<fields.length;i+=2)line.append(",\"").append(fields[i]).append("\":\"")
            .append(fields[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(line).append("}\n");lines++;
        if(lines>=32||event.equals("suite_complete"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);lines=0;
        }catch(IOException e){ioFailure=true;say("Evidensskrivning misslyckades: "+e.getMessage());}
    }
}
