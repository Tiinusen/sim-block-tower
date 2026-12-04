package com.simblocktower.a0;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

/** Test-only JSONL, same export format as A0 B2. No synthetic Minecraft PASS. */
final class GuEvidence {
    final String run=UUID.randomUUID().toString();
    private final Path file=Path.of("sbt-a0-evidence","events-"+run+".jsonl");
    private final Map<String,String> results=new LinkedHashMap<>();
    private static String q(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\r"," ").replace("\n"," ");}
    void event(String name,String...fields){
        StringBuilder b=new StringBuilder("{\"schema\":3,\"suite\":\"").append(GuProbe.SUITE)
            .append("\",\"run_id\":\"").append(run).append("\",\"event\":\"").append(q(name))
            .append("\",\"time\":\"").append(Instant.now()).append('"');
        for(int i=0;i+1<fields.length;i+=2)b.append(",\"").append(q(fields[i])).append("\":\"").append(q(fields[i+1])).append('"');
        b.append("}\n");
        try{Files.createDirectories(file.getParent());Files.writeString(file,b,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(IOException x){throw new IllegalStateException("EVIDENCE_WRITE_FAILED",x);}
    }
    void result(String id,String status,String detail){
        if("FAIL".equals(results.get(id)))status="FAIL";
        results.put(id,status);event("result","scenario",id,"status",status,"detail",detail);
    }
    boolean has(String id){return results.containsKey(id);}
    void finish(Set<String> optional){
        long pass=results.values().stream().filter("PASS"::equals).count();
        long fail=results.values().stream().filter("FAIL"::equals).count();
        long modelPass=results.values().stream().filter("MODEL_PASS"::equals).count();
        long notRun=results.values().stream().filter("NOT_RUN"::equals).count();
        long missingRequired=results.entrySet().stream().filter(x->!optional.contains(x.getKey())&&"NOT_RUN".equals(x.getValue())).count();
        event("suite_complete","missing_required",Long.toString(missingRequired),"pass",Long.toString(pass),"fail",Long.toString(fail),"not_run",Long.toString(notRun),"model_pass",Long.toString(modelPass),
          "distinct_scenarios",Integer.toString(results.size()),"overall_status",fail>0?"FAIL":missingRequired>0?"INCOMPLETE_REQUIRED_OBSERVATIONS":"PASS_WITH_OPEN_GATES",
          "scope","EXTENDED_NORMAL_UNLOAD_METHOD_PROBE_ONLY;NOT_FULL_D1_PARITY;NOT_HARD_CRASH;DISPOSABLE_FIXTURE_RETAINED");
    }
}
