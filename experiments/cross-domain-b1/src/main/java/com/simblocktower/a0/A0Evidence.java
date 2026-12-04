package com.simblocktower.a0;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

/** Raw event evidence. One run-id is shared across both process lifetimes. */
final class A0Evidence {
    private final String run;
    private final Path file;
    A0Evidence(String run){
        this.run=run;
        file=Path.of("sbt-a0-evidence","events-"+run+".jsonl");
    }
    static String q(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ").replace("\r"," ");}
    void event(String name,String...props){
        var text=new StringBuilder("{\"schema\":1,\"suite\":\"").append(A0Probe.SUITE)
            .append("\",\"run_id\":\"").append(q(run)).append("\",\"event\":\"")
            .append(q(name)).append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int k=0;k+1<props.length;k+=2)
            text.append(",\"").append(q(props[k])).append("\":\"").append(q(props[k+1])).append('"');
        text.append("}\n");
        try{Files.createDirectories(file.getParent());Files.writeString(file,text,StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(IOException ex){System.err.println("[SBT A0] EVIDENCE_WRITE_FAIL "+ex);}
    }
    void result(String id,String status,String detail){event("result","scenario",id,"status",status,"detail",detail);}
    void finish(){
        int pass=0,fail=0,notRun=0;
        try(var lines=Files.lines(file,StandardCharsets.UTF_8)){
            for(String line:(Iterable<String>)lines::iterator){
                if(!line.contains("\"event\":\"result\""))continue;
                if(line.contains("\"status\":\"PASS\""))pass++;
                else if(line.contains("\"status\":\"FAIL\""))fail++;
                else if(line.contains("\"status\":\"NOT_RUN\""))notRun++;
            }
        }catch(IOException x){event("evidence_read_failed","reason",x.toString());fail++;}
        event("suite_complete","pass",Integer.toString(pass),"fail",Integer.toString(fail),
            "not_run",Integer.toString(notRun),"overall_status",fail>0?"FAIL":"PASS_WITH_OPEN_GATES",
            "acceptance","ADAPTER_RISKS_PROBED_NOT_FULL_I0_ACCEPTANCE");
    }
}
