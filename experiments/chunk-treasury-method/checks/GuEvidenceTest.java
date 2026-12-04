package com.simblocktower.a0;
import java.util.Set;
public final class GuEvidenceTest {
 public static void main(String[] args){
  GuEvidence good=new GuEvidence();good.result("required","PASS","");good.result("model","MODEL_PASS","");good.result("optional","NOT_RUN","");good.finish(Set.of("optional"));
  GuEvidence missing=new GuEvidence();missing.result("required","NOT_RUN","");missing.finish(Set.of());
  GuEvidence failed=new GuEvidence();failed.result("required","FAIL","");failed.result("required","PASS","");failed.finish(Set.of());
 }
}
