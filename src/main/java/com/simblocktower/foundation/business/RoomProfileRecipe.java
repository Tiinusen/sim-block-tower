package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork;
import java.io.*;
import java.util.*;

/** Versioned, bounded reviewed observation recipe. Stores external requirements and route IDs,
 * not a second canonical section/route registry. The original digest must match after resolution.
 * Nothing in this payload is a physical observation or session coverage. */
record RoomProfileRecipe(String version,Map<CellKey,String> external,List<UUID> nodes,List<UUID> edges,
                         Map<UUID,List<CellKey>> walks,List<RoomVolumeReadback.StateGroup> states) {
    private static final int MAX_BYTES=96*1024, PART=12000;
    private static final Comparator<CellKey> ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z);
    RoomProfileRecipe {
        com.simblocktower.foundation.core.Ids.text(version);external=Map.copyOf(external);nodes=List.copyOf(nodes);edges=List.copyOf(edges);
        var paths=new HashMap<UUID,List<CellKey>>();walks.forEach((id,path)->paths.put(id,List.copyOf(path)));walks=Map.copyOf(paths);states=List.copyOf(states);
        if(external.isEmpty()||external.size()>512||nodes.isEmpty()||nodes.size()>32||edges.isEmpty()||edges.size()>64||states.size()>32)throw new IllegalArgumentException("profile recipe bounds");
        if(new HashSet<>(nodes).size()!=nodes.size()||new HashSet<>(edges).size()!=edges.size()||!walks.keySet().equals(Set.copyOf(edges)))throw new IllegalArgumentException("profile recipe route IDs");
        for(var path:walks.values())if(path.size()<2||path.size()>64)throw new IllegalArgumentException("profile recipe walk bound");
    }
    static RoomProfileRecipe of(RoomVolumeReadback.Profile p){return new RoomProfileRecipe(p.version(),p.external(),p.nodes().stream().map(RouteNetwork.Node::id).toList(),p.edges().stream().map(RouteNetwork.Edge::id).toList(),p.walks(),p.functionalStates());}
    Optional<RoomVolumeReadback.Profile> resolve(BuildPlanRegistry.Section section,RouteNetwork routes,String digest){
        return resolve(section,routes::node,routes::edge,digest);
    }
    Optional<RoomVolumeReadback.Profile> resolveForFrame(BuildPlanRegistry.Section section,RouteNetwork routes,String digest){return resolve(section,routes::nodeForFrame,routes::edgeForFrame,digest);}
    private Optional<RoomVolumeReadback.Profile> resolve(BuildPlanRegistry.Section section,java.util.function.Function<UUID,Optional<RouteNetwork.Node>> node,java.util.function.Function<UUID,Optional<RouteNetwork.Edge>> edge,String digest){
        var ns=new ArrayList<RouteNetwork.Node>();var es=new ArrayList<RouteNetwork.Edge>();
        for(var id:nodes){var n=node.apply(id);if(n.isEmpty())return Optional.empty();ns.add(n.get());}
        for(var id:edges){var e=edge.apply(id);if(e.isEmpty())return Optional.empty();es.add(e.get());}
        try{var p=new RoomVolumeReadback.Profile(version,section,external,ns,es,walks,states);return RoomProfileDigest.of(p).equals(digest)?Optional.of(p):Optional.empty();}
        catch(IllegalArgumentException ex){return Optional.empty();}
    }
    List<String> encode(){
        try{var bytes=new BoundedBytes();try(var out=new DataOutputStream(bytes)){write(out);}if(bytes.size()>MAX_BYTES)throw new IllegalArgumentException("profile recipe byte budget");
            String base=Base64.getEncoder().encodeToString(bytes.toByteArray());var parts=new ArrayList<String>();for(int i=0;i<base.length();i+=PART)parts.add(base.substring(i,Math.min(base.length(),i+PART)));return List.copyOf(parts);
        }catch(IOException ex){throw new IllegalArgumentException("profile recipe encoding",ex);}
    }
    private static final class BoundedBytes extends ByteArrayOutputStream {
        private void require(int n){if(n<0||n>MAX_BYTES-count)throw new IllegalArgumentException("profile recipe byte budget");}
        @Override public synchronized void write(int b){require(1);super.write(b);}
        @Override public synchronized void write(byte[] b,int off,int len){require(len);super.write(b,off,len);}
    }
    private void write(DataOutputStream out)throws IOException{
        out.writeUTF("room-recipe-v1");out.writeUTF(version);writeMap(out,external);writeIds(out,nodes);writeIds(out,edges);
        for(var id:edges){var path=walks.get(id);out.writeInt(path.size());for(var c:path)writeCell(out,c);}
        out.writeInt(states.size());for(var g:states){out.writeInt(g.variants().size());for(var v:g.variants())writeMap(out,v);}
    }
    static RoomProfileRecipe decode(List<String> parts){
        if(parts.isEmpty()||parts.size()>12||parts.stream().anyMatch(p->p.isEmpty()||p.length()>PART))throw new IllegalArgumentException("profile recipe fields");
        byte[] bytes=Base64.getDecoder().decode(String.join("",parts));if(bytes.length>MAX_BYTES)throw new IllegalArgumentException("profile recipe byte budget");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){var recipe=read(in);if(in.read()!=-1||!recipe.encode().equals(parts))throw new IllegalArgumentException("noncanonical profile recipe");return recipe;}
        catch(IOException ex){throw new IllegalArgumentException("truncated profile recipe",ex);}
    }
    private static RoomProfileRecipe read(DataInputStream in)throws IOException{
        if(!in.readUTF().equals("room-recipe-v1"))throw new IllegalArgumentException("profile recipe version");String version=in.readUTF();var external=readMap(in,512);var nodes=readIds(in,32);var edges=readIds(in,64);
        var walks=new HashMap<UUID,List<CellKey>>();for(var id:edges){int n=count(in,64);var path=new ArrayList<CellKey>();for(int i=0;i<n;i++)path.add(readCell(in));walks.put(id,path);}
        int n=count(in,32);var states=new ArrayList<RoomVolumeReadback.StateGroup>();for(int i=0;i<n;i++)states.add(readGroup(in));return new RoomProfileRecipe(version,external,nodes,edges,walks,states);
    }
    private static RoomVolumeReadback.StateGroup readGroup(DataInputStream in)throws IOException{int n=count(in,8);var variants=new ArrayList<Map<CellKey,String>>();for(int i=0;i<n;i++)variants.add(readMap(in,8));return new RoomVolumeReadback.StateGroup(variants);}
    private static int count(DataInputStream in,int max)throws IOException{int n=in.readInt();if(n<0||n>max)throw new IllegalArgumentException("profile recipe count");return n;}
    private static void writeCell(DataOutputStream out,CellKey c)throws IOException{out.writeUTF(c.dimension());out.writeInt(c.x());out.writeInt(c.y());out.writeInt(c.z());}
    private static CellKey readCell(DataInputStream in)throws IOException{return new CellKey(in.readUTF(),in.readInt(),in.readInt(),in.readInt());}
    private static void writeMap(DataOutputStream out,Map<CellKey,String> map)throws IOException{out.writeInt(map.size());for(var e:map.entrySet().stream().sorted(Map.Entry.comparingByKey(ORDER)).toList()){writeCell(out,e.getKey());out.writeUTF(e.getValue());}}
    private static Map<CellKey,String> readMap(DataInputStream in,int max)throws IOException{int n=count(in,max);var map=new HashMap<CellKey,String>();for(int i=0;i<n;i++)if(map.putIfAbsent(readCell(in),com.simblocktower.foundation.core.Ids.text(in.readUTF()))!=null)throw new IllegalArgumentException("duplicate profile cell");return map;}
    private static void writeIds(DataOutputStream out,List<UUID> ids)throws IOException{out.writeInt(ids.size());for(var id:ids){out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}}
    private static List<UUID> readIds(DataInputStream in,int max)throws IOException{int n=count(in,max);var ids=new ArrayList<UUID>();for(int i=0;i<n;i++)ids.add(new UUID(in.readLong(),in.readLong()));return ids;}
}
