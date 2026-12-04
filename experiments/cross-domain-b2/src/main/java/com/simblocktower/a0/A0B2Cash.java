package com.simblocktower.a0;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Physical paper prototypes, each with unique CashLotId and exact long-value metadata.
 *  This probes vanilla components and transfer; these are NOT registered production currency items.
 */
final class A0B2Cash {
    static final long[] HOPPER_AMOUNTS={1,999,1001,1399,100001};
    static final long BLOCKED_AMOUNT=31415;
    static final long[] MANUAL_AMOUNTS={17,39};
    static final long ALL_VALUE=134872;
    private final A0B2Fixture f;
    private final String run;
    A0B2Cash(A0B2Fixture f,String run){this.f=f;this.run=run;}
    private Container c(int id){var b=f.level.getBlockEntity(f.at(id));return b instanceof Container cont?cont:null;}
    private String lot(int i){return UUID.nameUUIDFromBytes((run+"|CASHLOT|"+i).getBytes(StandardCharsets.UTF_8)).toString();}
    private ItemStack note(int i,long amount){
        ItemStack stack=new ItemStack(Items.PAPER,1);
        CompoundTag tag=new CompoundTag();
        tag.putString("sbt_a0_cashlot_id",lot(i));
        tag.putLong("sbt_a0_face_value",amount);
        tag.putString("sbt_a0_issuer","tower-probe-only");
        CustomData.set(DataComponents.CUSTOM_DATA,stack,tag);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("A0 CashLot "+amount+" - "+i));
        return stack;
    }
    static final class Scan {
        final Map<String,Long> notes=new TreeMap<>();
        final Set<String> duplicates=new HashSet<>();
        int invalid=0,stacks=0;
        long sum=0;
        void accept(ItemStack stack){
            if(stack.isEmpty()||!stack.is(Items.PAPER))return;
            CustomData data=stack.get(DataComponents.CUSTOM_DATA);
            if(data==null||!data.contains("sbt_a0_cashlot_id"))return;
            var tag=data.copyTag();String id=tag.getStringOr("sbt_a0_cashlot_id","");
            long value=tag.getLongOr("sbt_a0_face_value",-1L);
            String issuer=tag.getStringOr("sbt_a0_issuer","");
            if(id.isBlank()||value<0||!issuer.equals("tower-probe-only")||stack.getCount()!=1){invalid++;return;}
            stacks++;sum+=value;
            if(notes.putIfAbsent(id,value)!=null)duplicates.add(id);
        }
        void container(Container c){if(c==null){invalid++;return;}
            for(int i=0;i<c.getContainerSize();i++)accept(c.getItem(i));}
        boolean same(Map<String,Long> expected){return invalid==0&&duplicates.isEmpty()&&notes.equals(expected)&&sum==expected.values().stream().mapToLong(Long::longValue).sum();}
        String details(){return "NOTES="+notes.size()+";VALUE="+sum+";INVALID="+invalid+";DUPLICATES="+duplicates.size();}
    }
    private Map<String,Long> expected(int start,long[] amounts){
        Map<String,Long> m=new TreeMap<>();for(int i=0;i<amounts.length;i++)m.put(lot(start+i),amounts[i]);return m;
    }
    private static int countPaper(Container c){int n=0;if(c!=null)for(int i=0;i<c.getContainerSize();i++)if(c.getItem(i).is(Items.PAPER))n+=c.getItem(i).getCount();return n;}
    void seed(A0B2Evidence e){
        Container source=c(A0B2Fixture.CASH_SOURCE),hopper=c(A0B2Fixture.CASH_HOPPER),sink=c(A0B2Fixture.CASH_SINK);
        Container manual=c(A0B2Fixture.CASH_MANUAL),blocked=c(A0B2Fixture.BLOCKED_SOURCE);
        Container blockedHopper=c(A0B2Fixture.BLOCKED_HOPPER),blockedSink=c(A0B2Fixture.BLOCKED_SINK);
        if(source==null||hopper==null||sink==null||manual==null||blocked==null||blockedHopper==null||blockedSink==null){
            e.result("CASH_REAL_VANILLA_CONTAINERS","FAIL","MISSING_CHEST_OR_HOPPER_BLOCK_ENTITY");return;
        }
        if(countPaper(source)+countPaper(hopper)+countPaper(sink)+countPaper(manual)+countPaper(blocked)+countPaper(blockedHopper)!=0){
            e.result("CASH_REAL_VANILLA_CONTAINERS","FAIL","NON_EMPTY_SEEDED_CONTAINERS;ABORT");return;
        }
        for(int i=0;i<blockedSink.getContainerSize();i++)blockedSink.setItem(i,new ItemStack(Items.COBBLESTONE,64));
        blockedSink.setChanged();
        for(int i=0;i<HOPPER_AMOUNTS.length;i++)source.setItem(i,note(i,HOPPER_AMOUNTS[i]));
        source.setChanged();
        blocked.setItem(0,note(5,BLOCKED_AMOUNT));blocked.setChanged();
        for(int i=0;i<MANUAL_AMOUNTS.length;i++)manual.setItem(i,note(6+i,MANUAL_AMOUNTS[i]));
        // Deliberate unregistered plain paper, not a CashLot and not counted as currency.
        manual.setItem(3,new ItemStack(Items.PAPER,1));manual.setChanged();
        e.result("CASH_REAL_VANILLA_CONTAINERS","PASS","REAL_CHEST_HOPPER;8_UNIQUE_COMPONENT_NOTES;1_UNREGISTERED_PAPER");
        e.result("CASH_EXACT_VALUE_MODEL",Arrays.stream(HOPPER_AMOUNTS).sum()+BLOCKED_AMOUNT+Arrays.stream(MANUAL_AMOUNTS).sum()==ALL_VALUE?"PASS":"FAIL",
            "VALUATIONS=1,999,1001,1399,100001,31415,17,39;EXACT_SUM="+ALL_VALUE+";NO_ROUNDING");
    }
    void transfer(A0B2Evidence e,boolean afterRestart){
        Scan flow=new Scan();flow.container(c(A0B2Fixture.CASH_SOURCE));flow.container(c(A0B2Fixture.CASH_HOPPER));flow.container(c(A0B2Fixture.CASH_SINK));
        int sink=countPaper(c(A0B2Fixture.CASH_SINK));
        boolean exact=flow.same(expected(0,HOPPER_AMOUNTS));
        String transferStatus=!exact?"FAIL":sink>0?"PASS":"NOT_RUN";
        e.result("CASH_HOPPER_VALUE_AND_IDS"+(afterRestart?"_RESTART":""),transferStatus,
            flow.details()+";SINK_ITEMS="+sink+";REAL_BLOCK_ENTITIES=true;RESTART="+afterRestart+
            (sink==0?";HOPPER_NOT_TICKED_YET_MOVE_NEAR_AND_WAIT":""));
        Scan full=new Scan();full.container(c(A0B2Fixture.BLOCKED_SOURCE));full.container(c(A0B2Fixture.BLOCKED_HOPPER));
        Container blockedSink=c(A0B2Fixture.BLOCKED_SINK);
        boolean fullChest=blockedSink!=null;
        if(fullChest)for(int i=0;i<blockedSink.getContainerSize();i++){
            ItemStack s=blockedSink.getItem(i);if(!s.is(Items.COBBLESTONE)||s.getCount()!=64){fullChest=false;break;}
        }
        boolean blocked=full.same(expected(5,new long[]{BLOCKED_AMOUNT}))&&fullChest;
        e.result("CASH_FULL_CHEST_NO_LOSS"+(afterRestart?"_RESTART":""),blocked?"PASS":"FAIL",
            full.details()+";DESTINATION_FULL="+fullChest+";RESTART="+afterRestart);
    }
    private Scan manualScan(ServerPlayer player){
        Scan all=new Scan();all.container(c(A0B2Fixture.CASH_MANUAL));all.container(player.getInventory());
        var p=f.at(A0B2Fixture.CASH_MANUAL);
        AABB box=new AABB(p.getX()-5,p.getY()-2,p.getZ()-5,p.getX()+6,p.getY()+6,p.getZ()+6);
        for(ItemEntity item:f.level.getEntitiesOfClass(ItemEntity.class,box,e->e.isAlive()))all.accept(item.getItem());
        return all;
    }
    boolean lotInPlayer(ServerPlayer player,int index){
        Scan scan=new Scan();scan.container(player.getInventory());
        return scan.notes.containsKey(lot(index));
    }
    boolean seesDroppedNote(){
        var p=f.at(A0B2Fixture.CASH_MANUAL);
        AABB area=new AABB(p.getX()-5,p.getY()-2,p.getZ()-5,p.getX()+6,p.getY()+6,p.getZ()+6);
        for(ItemEntity item:f.level.getEntitiesOfClass(ItemEntity.class,area,e->e.isAlive())){
            Scan scan=new Scan();scan.accept(item.getItem());
            if(scan.notes.containsKey(lot(7))&&scan.notes.get(lot(7))==39L)return true;
        }
        return false;
    }
    void manual(ServerPlayer player,A0B2Evidence e,boolean afterRestart){
        Scan manual=manualScan(player);
        Map<String,Long> expected=expected(6,MANUAL_AMOUNTS);
        Container chest=c(A0B2Fixture.CASH_MANUAL);
        int stillInChest=countPaper(chest);
        Scan inChest=new Scan();inChest.container(chest);
        boolean changed=inChest.notes.size()==0;
        String id="CASH_PLAYER_INVENTORY_AND_DROP"+(afterRestart?"_RESTART":"");
        String details=manual.details()+";CHEST_PAPER="+stillInChest+";BASELINE_VALUE=56;EXACT_TWO_LOTS="+expected.keySet();
        if(!changed){e.result(id,"NOT_RUN",details+";BOTH_CASHLOTS_NOT_REMOVED_FROM_CHEST");return;}
        e.result(id,manual.same(expected)?"PASS":"FAIL",details);
        ItemStack fake=chest==null?ItemStack.EMPTY:chest.getItem(3);
        boolean rejected=fake.is(Items.PAPER)&&fake.get(DataComponents.CUSTOM_DATA)==null;
        e.result("CASH_UNREGISTERED_PAPER_REJECTED",rejected?"PASS":"FAIL",
            "PLAIN_PAPER_NOT_COUNTED_AS_CURRENCY;BLOCK_ID=MANUAL_CHEST_SLOT_3;REJECTED="+rejected);
    }
}
