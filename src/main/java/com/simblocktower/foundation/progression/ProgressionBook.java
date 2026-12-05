package com.simblocktower.foundation.progression;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.*;
import java.util.*;
import java.util.stream.Stream;

/** Server-owned progression state and explanation. No production balance profile is silently invented. */
public final class ProgressionBook {
    public static final long DEFAULT_PRESTIGE_POPULATION=10_000;
    public record State(int stars,boolean prestige,boolean testOverride,long revision,String profile){
        public State{Objects.requireNonNull(profile);if(stars<1||stars>5||revision<0||prestige&&stars!=5||testOverride&&stars!=5||revision>0&&profile.isBlank())throw new IllegalArgumentException("progression state");}
    }
    public record Settings(long prestigePopulation,long revision){public Settings{if(prestigePopulation<1||revision<0)throw new IllegalArgumentException("prestige setting");}}
    /** Versioned balance data; the historical FAQ must not implicitly be a production profile. */
    public record Rule(int stars,long population,Set<Requirement> requirements,String version){
        public Rule{requirements=Set.copyOf(requirements);com.simblocktower.foundation.core.Ids.text(version);if(stars<2||stars>5||population<0)throw new IllegalArgumentException("star rule");}
    }
    public enum Requirement { SECURITY, POSITIVE_VIP, TWO_SUITES, MEDICAL, RECYCLING, METRO }
    public record Facts(long population,Set<Requirement> operating,OptionalInt cathedralFloor,boolean cathedralQualified){
        public Facts{operating=Set.copyOf(operating);Objects.requireNonNull(cathedralFloor);if(population<0||cathedralQualified&&cathedralFloor.isEmpty())throw new IllegalArgumentException("progression facts");}
    }
    /** Authoritative server producer, not a player-submitted count. Empty means unavailable evidence. */
    @FunctionalInterface public interface FactsPort { Optional<Facts> current(TowerId tower); }
    public record Assessment(boolean eligible,List<String> missing){public Assessment{missing=List.copyOf(missing);}}
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final Map<TowerId,State> records=new HashMap<>();
    private Map<Integer,Rule> approvedRules=Map.of();
    private List<String> boundProfile=List.of();
    private java.util.function.Predicate<TowerId> vipEvidence=t->false;
    private boolean vipEvidenceInstalled;
    public void installVipEvidence(java.util.function.Predicate<TowerId> proof){journal.checkThread();if(vipEvidenceInstalled)throw new IllegalStateException("VIP evidence already composed");vipEvidence=Objects.requireNonNull(proof);vipEvidenceInstalled=true;}
    private Optional<Facts> currentFacts(TowerId t,FactsPort port){return port.current(t).map(f->{var requirements=EnumSet.noneOf(Requirement.class);requirements.addAll(f.operating());requirements.remove(Requirement.POSITIVE_VIP);if(vipEvidence.test(t))requirements.add(Requirement.POSITIVE_VIP);return new Facts(f.population(),requirements,f.cathedralFloor(),f.cathedralQualified());});}
    private Settings settings=new Settings(DEFAULT_PRESTIGE_POPULATION,0);
    public ProgressionBook(JournalEngine j,TowerRegistry towers){
        journal=j;this.towers=towers;
        j.registerModule(new CheckpointModule("progression-v1",Map.of("progression.state.v1",this::apply,"progression.settings.v1",this::applySettings,"progression.profile.bind.v1",this::restoreProfile),Map.of("snapshot.progression.state.v1",this::restore,"snapshot.progression.settings.v1",this::restoreSettings,"snapshot.progression.profile.v1",this::restoreProfile),this::snapshot));
        j.registerTransactionValidator(this::validateProfileFrame);
    }
    private void validateProfileFrame(List<Event> frame){
        var bindings=frame.stream().filter(e->e.kind().equals("progression.profile.bind.v1")).toList();if(bindings.isEmpty())return;
        if(bindings.size()!=1||!boundProfile.isEmpty()||bindings.getFirst().fields().size()!=9)throw new IllegalArgumentException("invalid profile binding frame");
        var awards=frame.stream().filter(e->e.kind().equals("progression.state.v1")).map(ProgressionBook::decode).toList();
        if(awards.size()!=1||awards.getFirst().testOverride()||!awards.getFirst().profile().equals(bindings.getFirst().fields().getFirst()))throw new IllegalArgumentException("profile binding requires normal award");
    }
    /** Server composition must explicitly install a reviewed complete profile. Default is fail-closed. */
    public void installProfile(List<Rule> rules){
        journal.checkThread();if(!journal.idle()||!approvedRules.isEmpty())throw new IllegalStateException("profile install lifecycle");
        var indexed=new HashMap<Integer,Rule>();for(var r:rules)if(indexed.putIfAbsent(r.stars(),r)!=null)throw new IllegalArgumentException("duplicate star rule");
        if(!indexed.keySet().equals(Set.of(2,3,4,5))||rules.stream().map(Rule::version).distinct().count()!=1)throw new IllegalArgumentException("complete single-version profile required");
        var canonical=profileFields(indexed);
        if(!boundProfile.isEmpty()&&!boundProfile.equals(canonical))throw new IllegalArgumentException("profile differs from durable binding");
        if(records.values().stream().anyMatch(x->!x.testOverride()&&!x.profile().equals(canonical.getFirst())))throw new IllegalArgumentException("legacy progression profile mismatch");
        approvedRules=Map.copyOf(indexed);
    }
    private static List<String> profileFields(Map<Integer,Rule> indexed){
        var f=new ArrayList<String>();f.add(indexed.get(2).version());
        for(int i=2;i<=5;i++){var r=indexed.get(i);f.add(Long.toString(r.population()));f.add(String.join(",",r.requirements().stream().sorted().map(Enum::name).toList()));}
        return List.copyOf(f);
    }
    private void restoreProfile(Event e){
        if(!boundProfile.isEmpty()||e.fields().size()!=9)throw new IllegalStateException("duplicate/invalid progression profile binding");
        var rules=new HashMap<Integer,Rule>();var f=e.fields();
        for(int i=2;i<=5;i++){int offset=1+(i-2)*2;var req=EnumSet.noneOf(Requirement.class);if(!f.get(offset+1).isEmpty())for(String r:f.get(offset+1).split(","))if(!req.add(Requirement.valueOf(r)))throw new IllegalStateException("duplicate requirement");rules.put(i,new Rule(i,Long.parseLong(f.get(offset)),req,f.getFirst()));}
        if(!profileFields(rules).equals(f))throw new IllegalStateException("noncanonical profile");boundProfile=List.copyOf(f);
    }
    private Transition<Boolean> award(TowerId tower,State next){
        var e=stateEvent("progression.state.v1",tower,next);
        if(!boundProfile.isEmpty())return Transition.of(true,e);
        return Transition.of(true,List.of(new Event("progression.profile.bind.v1",profileFields(approvedRules)),e));
    }
    public Settings settings(){journal.requireHealthy();return settings;}
    public State state(TowerId tower){journal.requireHealthy();requireActive(tower);return records.getOrDefault(tower,new State(1,false,false,0,""));}
    private TowerGeometry.Placement requireActive(TowerId t){var c=towers.core(t.value()).orElseThrow(()->new IllegalArgumentException("unknown tower"));if(towers.status(c.id())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalArgumentException("inactive tower");return c.placement();}
    public Transition<Boolean> planPrestigePopulation(TowerRegistry.Actor host,long expectedRevision,long population){
        journal.requirePlanning();if(!host.serverHost()||settings.revision()!=expectedRevision)throw new IllegalArgumentException("host/current settings required");
        if(settings.prestigePopulation()==population)return Transition.done(false);
        var next=new Settings(population,Math.addExact(expectedRevision,1));return Transition.of(true,settingsEvent("progression.settings.v1",next));
    }
    /** Explicit admin test tool, never a normal bootstrap or source of economic/person/build events. */
    public Transition<Boolean> planTestFive(TowerRegistry.Actor host,TowerId tower,long revision){
        journal.requirePlanning();var old=state(tower);if(!host.serverHost()||old.revision()!=revision)throw new IllegalArgumentException("host/current progression required");
        if(old.stars()!=1||old.revision()!=0)return Transition.done(false);
        return Transition.of(true,stateEvent("progression.state.v1",tower,new State(5,false,true,1,"ADMIN_TEST")));
    }
    public static Assessment assess(Rule rule,Facts facts){
        var missing=new ArrayList<String>();if(facts.population()<rule.population())missing.add("POPULATION");
        rule.requirements().stream().sorted().filter(r->!facts.operating().contains(r)).forEach(r->missing.add(r.name()));
        return new Assessment(missing.isEmpty(),missing);
    }
    /** Top of a 100-floor tower if the full monument fits, otherwise the true dimension-limited maximum. */
    public static OptionalLong prestigeFloor(TowerGeometry.Placement placement){var max=placement.highestMonumentFloor();return max.isEmpty()?max:OptionalLong.of(Math.min(100,max.getAsLong()));}
    public Assessment assessPrestige(TowerId tower,Facts facts){
        var s=state(tower);var missing=new ArrayList<String>();if(s.stars()!=5||s.testOverride())missing.add("NORMAL_FIVE_STARS");
        if(facts.population()<settings.prestigePopulation())missing.add("POPULATION");
        var required=prestigeFloor(requireActive(tower));
        if(required.isEmpty()||!facts.cathedralQualified()||facts.cathedralFloor().orElse(-1)!=required.getAsLong())missing.add("CATHEDRAL_AT_REQUIRED_TOP");
        return new Assessment(missing.isEmpty(),missing);
    }
    /** No award path until production profile/fact producer is approved and composed by runtime. */
    public Transition<Boolean> planAdvance(TowerId tower,long revision,Rule rule,FactsPort producer){
        journal.requirePlanning();var old=state(tower);if(old.revision()!=revision||old.testOverride()||rule.stars()!=old.stars()+1)throw new IllegalArgumentException("stale or invalid star transition");
        if(!rule.equals(approvedRules.get(rule.stars()))||old.revision()>0&&!old.profile().equals(rule.version()))return Transition.done(false);
        var facts=currentFacts(tower,producer);if(facts.isEmpty()||!assess(rule,facts.get()).eligible())return Transition.done(false);
        return award(tower,new State(rule.stars(),false,false,Math.addExact(revision,1),rule.version()));
    }
    /** No prestige solely from lowering a setting; all current criteria and final event proof are required. */
    public Transition<Boolean> planPrestige(TowerId tower,long revision,long settingsRevision,FactsPort producer,boolean finalEventVerified){
        journal.requirePlanning();var old=state(tower);if(old.revision()!=revision||settings.revision()!=settingsRevision)throw new IllegalArgumentException("stale prestige assessment");
        if(old.prestige()||!finalEventVerified||approvedRules.isEmpty()||!old.profile().equals(Optional.ofNullable(approvedRules.get(5)).map(Rule::version).orElse("")))return Transition.done(false);
        var facts=currentFacts(tower,producer);if(facts.isEmpty()||!assessPrestige(tower,facts.get()).eligible())return Transition.done(false);
        return award(tower,new State(5,true,false,Math.addExact(revision,1),old.profile()));
    }
    @FunctionalInterface public interface PrestigeEventPort {boolean verified(TowerId tower,Facts facts,long settingsRevision);}
    public record Ports(FactsPort facts,PrestigeEventPort prestigeEvent){public Ports{Objects.requireNonNull(facts);Objects.requireNonNull(prestigeEvent);}}
    public record Step(boolean progressed,String reason,List<String> missing){public Step{missing=List.copyOf(missing);}}
    private static Transition<Step> waitFor(String reason,String... missing){return Transition.done(new Step(false,reason,List.of(missing)));}
    /** Current owner-thread assessment only, never advances from an invented historical observation. */
    public Transition<Step> planStep(TowerId tower,Ports ports){
        journal.requirePlanning();var old=state(tower);
        if(old.testOverride()||old.prestige())return waitFor("PROGRESSION_COMPLETE_OR_TEST");
        if(approvedRules.isEmpty())return waitFor("PROFILE_UNAVAILABLE","APPROVED_PROFILE");
        var facts=currentFacts(tower,ports.facts());if(facts.isEmpty())return waitFor("FACTS_UNAVAILABLE","CURRENT_FACTS");
        return old.stars()<5?starStep(tower,old,facts.get()):prestigeStep(tower,old,facts.get(),ports.prestigeEvent());
    }
    private Transition<Step> starStep(TowerId tower,State old,Facts facts){
        var rule=approvedRules.get(old.stars()+1);var a=assess(rule,facts);
        if(!a.eligible())return Transition.done(new Step(false,"STAR_REQUIREMENTS_MISSING",a.missing()));
        var award=planAdvance(tower,old.revision(),rule,t->Optional.of(facts));
        return result(award,"STAR_AWARDED");
    }
    private Transition<Step> prestigeStep(TowerId tower,State old,Facts facts,PrestigeEventPort event){
        var a=assessPrestige(tower,facts);if(!a.eligible())return Transition.done(new Step(false,"PRESTIGE_REQUIREMENTS_MISSING",a.missing()));
        if(!event.verified(tower,facts,settings.revision()))return waitFor("PRESTIGE_EVENT_UNVERIFIED","FINAL_EVENT");
        return result(planPrestige(tower,old.revision(),settings.revision(),t->Optional.of(facts),true),"PRESTIGE_AWARDED");
    }
    private static Transition<Step> result(Transition<Boolean> t,String success){return new Transition<>(t.events(),new Step(t.value(),t.value()?success:"PROFILE_MISMATCH",t.value()?List.of():List.of("PROFILE_VERSION")),t.afterInstall());}
    private void apply(Event e){var t=tower(e);var next=decode(e);var old=records.getOrDefault(t,new State(1,false,false,0,""));if(next.revision()!=Math.addExact(old.revision(),1)||next.stars()<old.stars()||old.prestige()||old.testOverride())throw new IllegalStateException("progression transition");records.put(t,next);}
    private void restore(Event e){if(records.putIfAbsent(tower(e),decode(e))!=null)throw new IllegalStateException("duplicate progression");}
    private void applySettings(Event e){var n=decodeSettings(e);if(n.revision()!=Math.addExact(settings.revision(),1))throw new IllegalStateException("settings revision");settings=n;}
    private void restoreSettings(Event e){settings=decodeSettings(e);}
    public void validateRestored(){journal.requireHealthy();for(var t:records.keySet())requireActive(t);if(!boundProfile.isEmpty()&&records.values().stream().anyMatch(s->!s.testOverride()&&!s.profile().equals(boundProfile.getFirst())))throw new IllegalStateException("progression state/profile mismatch");}
    private static TowerId tower(Event e){return new TowerId(UUID.fromString(e.fields().getFirst()));}
    private static State decode(Event e){var f=e.fields();return new State(Integer.parseInt(f.get(1)),Boolean.parseBoolean(f.get(2)),Boolean.parseBoolean(f.get(3)),Long.parseLong(f.get(4)),f.get(5));}
    private static Settings decodeSettings(Event e){var f=e.fields();return new Settings(Long.parseLong(f.get(0)),Long.parseLong(f.get(1)));}
    private static Event stateEvent(String kind,TowerId t,State s){return Event.of(kind,t.value(),s.stars(),s.prestige(),s.testOverride(),s.revision(),s.profile());}
    private static Event settingsEvent(String kind,Settings s){return Event.of(kind,s.prestigePopulation(),s.revision());}
    private Stream<Event> snapshot(){var profile=boundProfile.isEmpty()?Stream.<Event>empty():Stream.of(new Event("snapshot.progression.profile.v1",boundProfile));return Stream.concat(Stream.concat(Stream.of(settingsEvent("snapshot.progression.settings.v1",settings)),profile),records.entrySet().stream().map(e->stateEvent("snapshot.progression.state.v1",e.getKey(),e.getValue())));}
}
