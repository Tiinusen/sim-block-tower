package com.simblocktower.a0;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

/** Durable plain-text observation log; PASS/FAIL scoped to actual executed scenario. */
final class A0B2Evidence {
    private final String run;
    private final Path file;
    A0B2Evidence(String run){this.run=run;file=Path.of("sbt-a0-evidence","events-"+run+".jsonl");}
    static String q(String s){return (s==null?"":s).replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ").replace("\r"," ");}
    void event(String name,String...props){
        StringBuilder b=new StringBuilder("{\"schema\":2,\"suite\":\"").append(A0B2Probe.SUITE)
            .append("\",\"run_id\":\"").append(q(run)).append("\",\"event\":\"")
            .append(q(name)).append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<props.length;i+=2)b.append(",\"").append(q(props[i])).append("\":\"").append(q(props[i+1])).append('"');
        b.append("}\n");
        try{Files.createDirectories(file.getParent());Files.writeString(file,b,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(IOException ex){System.err.println("[SBT A0 B2] EVIDENCE_WRITE_FAIL "+ex);}
    }
    void result(String id,String status,String detail){event("result","scenario",id,"status",status,"detail",detail);}
    private static String value(String json,String key){
        String needle="\""+key+"\":\"";int i=json.indexOf(needle);if(i<0)return "";
        i+=needle.length();int e=json.indexOf('"',i);return e<0?"":json.substring(i,e);
    }
    void finish(){
        Map<String,String> latest=new LinkedHashMap<>();
        Set<String> everFailed=new HashSet<>();
        try(var lines=Files.lines(file,StandardCharsets.UTF_8)){
            lines.filter(s->s.contains("\"event\":\"result\"")).forEach(s->{
                String id=value(s,"scenario"),status=value(s,"status");
                if(!id.isBlank()){if(status.equals("FAIL"))everFailed.add(id);latest.put(id,status);}
            });
        }catch(IOException x){event("evidence_read_failed","reason",x.toString());latest.put("EVIDENCE_READ","FAIL");}
        long pass=latest.entrySet().stream().filter(en->!everFailed.contains(en.getKey())&&en.getValue().equals("PASS")).count();
        long fail=latest.entrySet().stream().filter(en->everFailed.contains(en.getKey())||en.getValue().equals("FAIL")).count();
        long pending=latest.entrySet().stream().filter(en->!everFailed.contains(en.getKey())&&en.getValue().equals("NOT_RUN")).count();
        event("suite_complete","pass",Long.toString(pass),"fail",Long.toString(fail),
            "not_run",Long.toString(pending),"ever_failed_scenarios",Integer.toString(everFailed.size()),
            "distinct_scenarios",Integer.toString(latest.size()),
            "overall_status",fail>0?"FAIL":pending>0?"PASS_WITH_OPEN_GATES":"PASS",
            "acceptance","REAL_MC_SCOPE_ONLY_HARD_CRASH_AND_MULTIPLAYER_REMAIN_CONDITIONAL");
    }
}
