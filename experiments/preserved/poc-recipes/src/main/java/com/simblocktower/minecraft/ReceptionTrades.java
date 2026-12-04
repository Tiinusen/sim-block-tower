package com.simblocktower.minecraft;

import com.simblocktower.core.TowerWorld.Tower;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Real vanilla MerchantMenu offers for staffed reception workstations.
 * Never mint money in a tick loop. The paid vanilla offer is the transaction;
 * TradeWithVillagerEvent credits maintenance once *after* successful trade.
 */
final class ReceptionTrades {
    private ReceptionTrades(){}
    static final String RECEIPT_KIND="sbt_maintenance_paid",RECEIPT_TOWER="sbt_maintenance_tower";
    private static void add(MerchantOffers offers,Item in,int n,ItemStack out){
        offers.add(new MerchantOffer(new ItemCost(in,n),Optional.empty(),out,999999,0,0f));
    }
    private static void add(MerchantOffers offers,Item in,int n,Item other,int m,ItemStack out){
        offers.add(new MerchantOffer(new ItemCost(in,n),Optional.of(new ItemCost(other,m)),out,999999,0,0f));
    }
    /** All ordinary material trades take ONE 1,000-gold coin and sell large
     * batches to compensate for removing the obsolete 1/10/100 currencies.
     * Vanilla MerchantOffer outputs exactly one ItemStack, at most 64 blocks.
     */
    private static void sell(MerchantOffers offers,ItemStack result){
        add(offers,SimBlockTowerMod.COIN_1000.get(),1,result);
    }
    static MerchantOffers builder(){
        MerchantOffers offers=new MerchantOffers();
        // User-facing tools replace the obsolete flood of individual blueprint blocks.
        // Keep these TWO offers first, both priced at one gold coin (1,000).
        sell(offers,new ItemStack(SimBlockTowerMod.CONSTRUCTION_TABLET.get()));
        sell(offers,new ItemStack(SimBlockTowerMod.ROOM_DESIGN_TABLET.get()));
        sell(offers,new ItemStack(Blocks.STONE_BRICKS,64));
        sell(offers,new ItemStack(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE),64));
        sell(offers,new ItemStack(Blocks.SMOOTH_STONE,64));
        sell(offers,new ItemStack(Blocks.QUARTZ_BLOCK,64));
        sell(offers,new ItemStack(Blocks.CRAFTING_TABLE,16));
        sell(offers,new ItemStack(Blocks.STONECUTTER,16));
        sell(offers,new ItemStack(Blocks.OAK_STAIRS,64));
        sell(offers,new ItemStack(Blocks.OAK_DOOR,64));
        sell(offers,new ItemStack(Blocks.BED.pick(DyeColor.RED),16));
        return offers;
    }
    static MerchantOffers cashier(){
        MerchantOffers offers=new MerchantOffers();
        // No reverse-gold trade: prismatic gold farming must not turn into an
        // infinite ingot/coin/arbitrage loop. Gold coins have a costly vanilla
        // crafting recipe independent from cashier rates.
        add(offers,Items.DIAMOND,32,new ItemStack(SimBlockTowerMod.COIN_1000.get()));
        // Emeralds are easily renewed by vanilla villager trading; require
        // a full stack of condensed blocks (576 emeralds) for one Tower coin.
        add(offers,Blocks.EMERALD_BLOCK.asItem(),64,new ItemStack(SimBlockTowerMod.COIN_1000.get()));
        // To break a 100,000 note into 100 gold coins requires two stacks
        // (99+1), which a vanilla MerchantOffer cannot return atomically.
        // The Treasury chest does exact change and keeps a 100-coin reserve.
        return offers;
    }
    static ItemStack receipt(Tower t,int amount){
        ItemStack item=new ItemStack(Items.PAPER);
        item.set(DataComponents.CUSTOM_NAME,Component.literal("Maintenance deposit receipt · "+amount+" Coins"));
        CompoundTag tag=new CompoundTag();tag.putInt(RECEIPT_KIND,amount);tag.putString(RECEIPT_TOWER,t.id.toString());
        item.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        return item;
    }
    /** Fixed-quantity bulk deposits. Every click consumes exactly the offered
     * coins and produces ONE uniquely-valued receipt; the successful trade
     * event, not a guessed inventory delta, books the whole amount. */
    private static final int[] DEPOSIT_COUNTS={1,8,16,32,64};
    static MerchantOffers maintenance(Tower t){
        MerchantOffers o=new MerchantOffers();
        for(int n:DEPOSIT_COUNTS)add(o,SimBlockTowerMod.COIN_1000.get(),n,receipt(t,1000*n));
        for(int n:DEPOSIT_COUNTS)add(o,SimBlockTowerMod.COIN_100000.get(),n,receipt(t,100000*n));
        return o;
    }
    static int paidAmount(ItemStack stack,Tower t){
        if(!stack.is(Items.PAPER))return 0;
        CustomData data=stack.get(DataComponents.CUSTOM_DATA);if(data==null)return 0;
        CompoundTag expected=new CompoundTag();expected.putString(RECEIPT_TOWER,t.id.toString());
        if(!data.matchedBy(expected))return 0;
        for(int unit:new int[]{1000,100000})for(int count:DEPOSIT_COUNTS){
            int amount=unit*count;
            CompoundTag match=new CompoundTag();match.putInt(RECEIPT_KIND,amount);
            if(data.matchedBy(match))return amount;
        }
        return 0;
    }
    /** Minecraft 26.3 can instantly close screens opened for unprofessional
     * villagers with synthetic trades (MC-310962). Stabilize the vanilla
     * merchant role before setting the offers and opening its real menu.
     */
    static void prepareMerchant(Villager trader){
        if(trader.level() instanceof ServerLevel level)
            trader.setVillagerData(trader.getVillagerData()
                .withProfession(level.registryAccess(),VillagerProfession.LIBRARIAN).withLevel(1));
    }
    static void open(Villager trader,ServerPlayer buyer,MerchantOffers offers,String title){
        prepareMerchant(trader);
        // MC-310962 is triggered by villagers whose first-ever offers are
        // synthetic. Generate their profession's vanilla offers once BEFORE
        // installing our explicit merchant catalogue, and establish the
        // trading player before opening the menu. We still expose ONLY the
        // intended custom offers and keep TradeWithVillagerEvent accounting.
        trader.getOffers();
        trader.setOffers(offers);
        trader.setTradingPlayer(buyer);
        trader.openTradingScreen(buyer,Component.literal(title),1);
    }
}
