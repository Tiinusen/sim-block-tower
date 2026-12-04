package com.simblocktower.fnd;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.time.Instant;
import java.util.*;
/** Fixture-only evidence, not the product journal. No PASS for an unobserved condition. */
final class FndEvidence {
    final String run;private final Path file;private final Map<String,String> outcomes=new LinkedHashMap<>();
    FndEvidence(Path world)throws IOException{
        var marker=world.resolve("simblocktower/fnd-run-id.txt");if(!Files.exists(marker))Files.writeString(marker,UUID.randomUUID().toString(),StandardOpenOption.CREATE_NEW);run=UUID.fromString(Files.readString(marker).trim()).toString();file=Path.of("sbt-a0-evidence","events-"+run+".jsonl");
        // Resume the same evidence stream after normal Minecraft save reopen. Only this harness writes its exact result shape.
        if(Files.exists(file))for(String line:Files.readAllLines(file,StandardCharsets.UTF_8)){var m=java.util.regex.Pattern.compile("\\\"event\\\":\\\"result\\\".*?\\\"scenario\\\":\\\"(FND-[0-9]{2})\\\".*?\\\"status\\\":\\\"([A-Z_]+)\\\"").matcher(line);if(m.find())outcomes.put(m.group(1),m.group(2));}
    }
    private static String q(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ").replace("\r"," ").replace("\t"," ");}
    void event(String name,String...fields){var b=new StringBuilder("{\"schema\":3,\"suite\":\"").append(FndProbe.SUITE).append("\",\"run_id\":\"").append(run).append("\",\"event\":\"").append(q(name)).append("\",\"time\":\"").append(Instant.now()).append('"');for(int i=0;i+1<fields.length;i+=2)b.append(",\"").append(q(fields[i])).append("\":\"").append(q(fields[i+1])).append('"');b.append("}\n");try{Files.createDirectories(file.getParent());Files.writeString(file,b,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(IOException e){throw new IllegalStateException("evidence write failed",e);}}
    void result(String id,String status,String detail){if("FAIL".equals(outcomes.get(id)))status="FAIL";outcomes.put(id,status);event("result","scenario",id,"status",status,"detail",detail);}
    void finish(String reason){for(int i=1;i<=10;i++){String id=String.format(Locale.ROOT,"FND-%02d",i);if(!outcomes.containsKey(id))result(id,"NOT_RUN",reason);}long pass=outcomes.values().stream().filter("PASS"::equals).count(),fail=outcomes.values().stream().filter("FAIL"::equals).count();event("suite_complete","pass",Long.toString(pass),"fail",Long.toString(fail),"not_run",Long.toString(10-pass-fail),"distinct_scenarios","10","overall_status",fail>0?"FAIL":pass==10?"PASS_SCOPED":"INCOMPLETE","scope","STATIC_CELL_PRODUCTION_FOUNDATION;NORMAL_REOPEN;NOT_GU0_FUNCTIONAL_ROOM;NOT_FULL_D1");}
}
