package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.*;
import java.util.*;

/** A falsifiable diagnostic of the CURRENT boundary, not a G-U0 acceptance suite.
 * One precommission checkpoint cloned into two logical worlds. Only observation availability differs.
 * No claim of actual Minecraft unload, a functioning room profile, or authorized offscreen certificate. */
public final class CommissioningBoundaryDiagnostic {
    private static UUID id(long n){return new UUID(905,n);}
    private static final UUID ROOM=id(910001);
    private static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-gu0-boundary-");
        try{
            Path origin=dir.resolve("origin"),cp=dir.resolve("base"),loaded=dir.resolve("loaded"),absent=dir.resolve("absent");
            UUID section;CellKey cell;Map<CellKey,String> world;
            try(var h=new BusinessEconomySuite.H(new FileJournal(origin))){
                h.setup(1,4,64);var s=h.section(1,1,Kind.ROOM);section=s.id();cell=s.specs().getFirst().cell();
                var layout=new OfficeBook.Layout(ROOM,new TowerId(id(1)),section,id(10106));
                h.run(()->h.r.builds.planRegister(s));h.finish(s);h.run(()->h.r.commissioning.planDeclare(RoomCommissioning.Intent.office(layout)));
                h.advance(10);world=Map.copyOf(h.world.blocks);
            }
            try(var r=new SimulationRoot(new FileJournal(origin))){r.exportCheckpoint(cp);}
            Files.copy(cp,loaded);Files.copy(cp,absent);
            try(var a=new BusinessEconomySuite.H(new FileJournal(loaded));var b=new BusinessEconomySuite.H(new FileJournal(absent))){
                a.world.blocks.putAll(world);b.world.blocks.putAll(world);b.world.unloaded.add(cell);
                require(a.now()==10&&b.now()==10,"identical starting logical time");
                require(a.r.builds.summary(section).equals(b.r.builds.summary(section)),"same committed build state");
                var x=a.run(()->a.r.commissioning.planStep(section,a.world,s->true));
                var y=b.run(()->b.r.commissioning.planStep(section,b.world,s->true));
                require(x.progressed()&&!y.progressed(),"current commissioning requires current physical readback");
                require(a.r.offices.office(ROOM).isPresent()&&b.r.offices.office(ROOM).isEmpty(),"different availability of same planned room");
                require(a.world.writes==0&&b.world.writes==0,"commissioning does not project cells");
                System.out.printf("BOUNDARY tick=%d loaded=%s absent=%s loadedRoom=true absentRoom=false%n",a.now(),x.reason(),y.reason());
                b.world.unloaded.clear();var resumed=b.run(()->b.r.commissioning.planStep(section,b.world,s->true));
                require(resumed.progressed()&&b.r.offices.office(ROOM).orElseThrow().equals(a.r.offices.office(ROOM).orElseThrow()),"later current proof permits normal registration");
                require(!b.run(()->b.r.commissioning.planStep(section,b.world,s->true)).progressed(),"no repeat registration");
            }
            System.out.println("DIAGNOSTIC_EXPECTED_BOUNDARY_REPRODUCED; G-U0=NOT_RUN/OPEN; P is safe pending, not parity; NO operational certificate tested; NO revenue parity claim");
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
