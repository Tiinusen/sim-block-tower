package com.simblocktower.core;

import java.util.*;
import java.util.random.RandomGenerator;

/** Randomly balanced real-entity traffic requests. The planner does
 * not teleport, grant free destinations or mark rides arrived. The Minecraft
 * caller enrolls NPCs through the existing physical FIFO + collision engine.
 */
public final class LiftStressDistribution {
    private LiftStressDistribution(){}
    public record Origin(UUID shaftId,int from,List<Integer> destinations,int available){
        public Origin{
            Objects.requireNonNull(shaftId);destinations=List.copyOf(destinations);
            if(available<0||destinations.contains(from))throw new IllegalArgumentException("traffic origin");
        }
    }
    public record Ride(UUID shaftId,int from,int to){}
    public static List<Ride> plan(Collection<Origin> inputs,int requested,RandomGenerator random){
        if(requested<0)throw new IllegalArgumentException("Nonnegative passenger count required");
        List<Origin> origin=new ArrayList<>();List<Integer> remaining=new ArrayList<>();
        for(Origin in:inputs)if(in.available()>0&&!in.destinations().isEmpty()){
            origin.add(in);remaining.add(in.available());
        }
        List<Ride> plan=new ArrayList<>();
        // First distribute one passenger to each eligible shaft before
        // weighted random fill. Small stress requests can cover every type.
        List<UUID> shafts=new ArrayList<>(origin.stream().map(Origin::shaftId).distinct().toList());
        for(int i=shafts.size()-1;i>0;i--)Collections.swap(shafts,i,random.nextInt(i+1));
        for(UUID shaft:shafts){
            if(plan.size()>=requested)break;
            List<Integer> candidates=new ArrayList<>();for(int i=0;i<origin.size();i++)if(origin.get(i).shaftId().equals(shaft)&&remaining.get(i)>0)candidates.add(i);
            if(candidates.isEmpty())continue;
            int idx=candidates.get(random.nextInt(candidates.size()));Origin at=origin.get(idx);
            plan.add(new Ride(at.shaftId(),at.from(),at.destinations().get(random.nextInt(at.destinations().size()))));remaining.set(idx,remaining.get(idx)-1);
        }
        while(plan.size()<requested){
            long total=remaining.stream().mapToLong(Integer::longValue).sum();
            if(total==0)break;
            long pick=random.nextLong(total);int index=0;
            while(pick>=remaining.get(index))pick-=remaining.get(index++);
            Origin at=origin.get(index);
            plan.add(new Ride(at.shaftId(),at.from(),
                at.destinations().get(random.nextInt(at.destinations().size()))));
            remaining.set(index,remaining.get(index)-1);
        }
        return List.copyOf(plan);
    }
}
