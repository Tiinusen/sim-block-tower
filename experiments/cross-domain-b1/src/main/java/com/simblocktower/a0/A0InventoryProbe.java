package com.simblocktower.a0;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Real vanilla Container + hopper observations; no invented CashLotId metadata. */
final class A0InventoryProbe {
    static final int HOPPER_EMERALDS=9, MANUAL_EMERALDS=12, BLOCKED_EMERALDS=5;
    private final A0Fixture f;
    A0InventoryProbe(A0Fixture f){this.f=f;}
    private Container container(int id){
        var entity=f.level.getBlockEntity(f.at(id));
        return entity instanceof Container c ?c:null;
    }
    private static int count(Container c){
        if(c==null)return -1;
        int value=0;
        for(int slot=0;slot<c.getContainerSize();slot++){
            ItemStack s=c.getItem(slot);if(s.is(Items.EMERALD))value+=s.getCount();
        }
        return value;
    }
    static int playerCount(ServerPlayer p){return count(p.getInventory());}
    void seed(A0Evidence out){
        Container source=container(A0Fixture.HOPPER_SOURCE),manual=container(A0Fixture.MANUAL_CHEST);
        Container hopper=container(A0Fixture.HOPPER),sink=container(A0Fixture.HOPPER_SINK);
        if(source==null||manual==null||hopper==null||sink==null){
            out.result("VANILLA_CONTAINER_CREATE","FAIL","MISSING_CHEST_OR_HOPPER_BLOCK_ENTITY");return;
        }
        if(count(source)!=0||count(manual)!=0||count(hopper)!=0||count(sink)!=0){
            out.result("VANILLA_CONTAINER_CREATE","FAIL","NEW_FIXTURE_INVENTORY_NOT_EMPTY");return;
        }
        Container blockedSource=container(A0Fixture.BLOCKED_SOURCE);
        Container blockedHopper=container(A0Fixture.BLOCKED_HOPPER);
        Container blockedSink=container(A0Fixture.BLOCKED_SINK);
        if(blockedSource==null||blockedHopper==null||blockedSink==null){
            out.result("VANILLA_FULL_CHEST_SETUP","FAIL","MISSING_REAL_BLOCK_ENTITY");return;
        }
        for(int slot=0;slot<blockedSink.getContainerSize();slot++)
            blockedSink.setItem(slot,new ItemStack(Items.COBBLESTONE,64));
        blockedSink.setChanged();
        blockedSource.setItem(0,new ItemStack(Items.EMERALD,BLOCKED_EMERALDS));blockedSource.setChanged();
        source.setItem(0,new ItemStack(Items.EMERALD,HOPPER_EMERALDS));source.setChanged();
        manual.setItem(0,new ItemStack(Items.EMERALD,MANUAL_EMERALDS));manual.setChanged();
        out.result("VANILLA_FULL_CHEST_SETUP",count(blockedSink)==0&&count(blockedSource)==BLOCKED_EMERALDS?"PASS":"FAIL",
            "FULL_CHEST_27x64_COBBLESTONE;SOURCE_5_EMERALDS;HOPPER_ATTEMPTS_PUSH");
        out.result("VANILLA_CONTAINER_CREATE",count(source)==HOPPER_EMERALDS&&count(manual)==MANUAL_EMERALDS?"PASS":"FAIL",
            "REAL_CHEST_BLOCK_ENTITY_AND_REAL_HOPPER_SOURCE_SEEDED_9_PLUS_12");
    }
    void hopperResult(A0Evidence out){
        int source=count(container(A0Fixture.HOPPER_SOURCE));
        int hopper=count(container(A0Fixture.HOPPER));
        int sink=count(container(A0Fixture.HOPPER_SINK));
        boolean conserved=source>=0&&hopper>=0&&sink>=0&&source+hopper+sink==HOPPER_EMERALDS;
        out.result("VANILLA_HOPPER_TRANSFER",conserved&&sink>0?"PASS":"FAIL",
            "SOURCE="+source+";HOPPER="+hopper+";SINK="+sink+";TOTAL="+(source+hopper+sink)+";NO_INVENTORY_MOCK");
    }
    void blockedHopperResult(A0Evidence out){
        int source=count(container(A0Fixture.BLOCKED_SOURCE));
        int hopper=count(container(A0Fixture.BLOCKED_HOPPER));
        int sink=count(container(A0Fixture.BLOCKED_SINK));
        Container c=container(A0Fixture.BLOCKED_SINK);
        boolean full=c!=null;
        if(c!=null)for(int i=0;i<c.getContainerSize();i++){
            ItemStack s=c.getItem(i);if(!s.is(Items.COBBLESTONE)||s.getCount()!=64)full=false;
        }
        boolean conserved=source>=0&&hopper>=0&&sink>=0&&source+hopper+sink==BLOCKED_EMERALDS;
        out.result("VANILLA_HOPPER_FULL_DESTINATION",conserved&&sink==0&&full?"PASS":"FAIL",
            "SOURCE="+source+";HOPPER="+hopper+";SINK_EMERALDS="+sink+";BLOCKED_CHEST_FULL="+full);
    }
    void manualResult(ServerPlayer player,int playerBefore,A0Evidence out){
        int chest=count(container(A0Fixture.MANUAL_CHEST));
        int playerDelta=playerCount(player)-playerBefore;
        BlockPos p=f.at(A0Fixture.MANUAL_CHEST);
        int drops=0;
        AABB area=new AABB(p.getX()-2,p.getY()-2,p.getZ()-2,p.getX()+3,p.getY()+4,p.getZ()+3);
        for(ItemEntity entity:f.level.getEntitiesOfClass(ItemEntity.class,area,e->e.isAlive())){
            if(entity.getItem().is(Items.EMERALD))drops+=entity.getItem().getCount();
        }
        int total=chest+playerDelta+drops;
        boolean moved=(chest>=0&&chest!=MANUAL_EMERALDS)||playerDelta!=0||drops>0;
        String detail="CHEST="+chest+";PLAYER_DELTA="+playerDelta+";DROPS="+drops+";TRACKED="+total+";BASELINE="+MANUAL_EMERALDS;
        if(!moved){out.result("MANUAL_CHEST_SHIFT_CLICK","NOT_RUN",detail+";USER_DID_NOT_MOVE_ITEMS");return;}
        out.result("MANUAL_CHEST_SHIFT_CLICK",chest>=0&&total==MANUAL_EMERALDS?"PASS":"FAIL",detail);
    }
}
