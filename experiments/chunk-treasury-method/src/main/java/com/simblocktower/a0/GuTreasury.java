package com.simblocktower.a0;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.*;

/** Central test record: BE stores binding only, never stacks. Old A2 registration/menu
 * recipe used as test reference; not production code and not restart-safe. */
final class GuTreasury {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(GuProbe.MOD_ID);
    static final DeferredBlock<Block> BLOCK=BLOCKS.registerBlock("treasury_probe",MarkerBlock::new,p->p.strength(2.0F));
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,GuProbe.MOD_ID);
    private static final DeferredHolder<BlockEntityType<?>,BlockEntityType<MarkerBE>> TYPE=
        TYPES.register("treasury_probe",()->new BlockEntityType<>(MarkerBE::new,BLOCK.get()));
    static void register(IEventBus b){BLOCKS.register(b);TYPES.register(b);}
    static final class MarkerBlock extends Block implements EntityBlock {
        MarkerBlock(BlockBehaviour.Properties p){super(p);}
        @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new MarkerBE(p,s);}
    }
    static final class MarkerBE extends BlockEntity {
        String binding="";
        MarkerBE(BlockPos p,BlockState s){super(TYPE.get(),p,s);}
        @Override protected void saveAdditional(ValueOutput out){super.saveAdditional(out);out.putString("binding",binding);}
        @Override protected void loadAdditional(ValueInput in){super.loadAdditional(in);binding=in.getStringOr("binding","");}
        // No Container interface, no SimpleContainer, no item capabilities, no saved cash.
    }
    private final GuFixture f;
    private final GuEvidence log;
    private final SimpleContainer record=new SimpleContainer(27);
    private MarkerBE oldBE,activeBE;
    private int generation=1,depositCount,withdrawn,menuCommits,validAttempts;
    private boolean ready;
    GuTreasury(GuFixture f,GuEvidence log){this.f=f;this.log=log;}
    boolean init(){
        if(!(f.level.getBlockEntity(f.chest) instanceof MarkerBE b))return false;
        b.binding=log.run;b.setChanged();oldBE=b;
        for(int i=0;i<3;i++)record.setItem(i,new ItemStack(Items.EMERALD,1));return count(record)==3;
    }
    void beginUnload(){ready=false;if(activeBE!=null)oldBE=activeBE;activeBE=null;generation++;}
    boolean syntheticDeposit(){
        // Explicitly synthetic upstream service receipt, REAL server-side record mutation.
        if(ready||!f.allAbsent()||depositCount!=0||count(record)!=3)return false;
        record.setItem(3,new ItemStack(Items.EMERALD,1));record.setItem(4,new ItemStack(Items.EMERALD,1));
        depositCount=1;log.event("synthetic_service_record_deposit","generation",Integer.toString(generation),"balance",Integer.toString(count(record)),"physical_manager","NOT_RUN");
        return count(record)==5;
    }
    String markerStatus(){
        if(!f.allLoaded())return "NOT_RUN";
        if(!(f.level.getBlockEntity(f.chest) instanceof MarkerBE b)||!b.binding.equals(log.run)||count(record)!=3+2*depositCount-withdrawn)return "FAIL";
        return b!=oldBE?"PASS":"NOT_RUN";
    }
    boolean markerRejoined(){return markerStatus().equals("PASS");}
    boolean isProbeMenuOpen(ServerPlayer p){return p.containerMenu instanceof Menu;}
    boolean enable(){
        if(!markerRejoined())return false;activeBE=(MarkerBE)f.level.getBlockEntity(f.chest);ready=true;return true;
    }
    boolean hopperClean(){
        if(!f.allLoaded())return false;
        for(Direction d:Direction.values())if(f.level.getCapability(Capabilities.Item.BLOCK,f.chest,d)!=null)return false;
        var b=f.level.getBlockEntity(f.below);var a=f.level.getBlockEntity(f.above);
        return b instanceof HopperBlockEntity h&&a instanceof HopperBlockEntity top&&count(h)==0&&count(top)==1;
    }
    boolean admissible(ServerPlayer p,int g){
        return ready&&generation==g&&p.level()==f.level&&f.loaded(f.chest)&&
            f.level.getBlockEntity(f.chest)==activeBE&&activeBE!=null&&activeBE.binding.equals(log.run)&&
            p.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(f.chest))<=64.0;
    }
    boolean open(ServerPlayer p){
        int g=generation;if(!admissible(p,g))return false;
        p.openMenu(new SimpleMenuProvider((id,inventory,ignored)->new Menu(id,inventory,g),Component.literal("GU Treasury - take ONE emerald")));
        return true;
    }
    String withdrawalStatus(){return depositCount==1&&withdrawn==1&&menuCommits==1&&count(record)==4?"PASS":validAttempts>0?"FAIL":"NOT_RUN";}
    int balance(){return count(record);}
    int generation(){return generation;}
    private final class Menu extends ChestMenu {
        final int gen;boolean counted;
        Menu(int id,net.minecraft.world.entity.player.Inventory inventory,int gen){super(MenuType.GENERIC_9x3,id,inventory,record,3);this.gen=gen;}
        @Override public void clicked(int slot,int button,ContainerInput input,Player player){
            if(!(player instanceof ServerPlayer p)||!admissible(p,gen)||counted||withdrawn!=0||slot<0||slot>=27||input!=ContainerInput.QUICK_MOVE){
                log.event("treasury_input_denied","reason","GENERATION_OR_INPUT_OR_SINGLE_WITHDRAWAL","menu_generation",Integer.toString(gen));return;
            }
            if(!record.getItem(slot).is(Items.EMERALD)||record.getItem(slot).getCount()!=1)return;
            validAttempts++;
            int before=count(record),playerBefore=playerCount(p);super.clicked(slot,button,input,p);
            int moved=before-count(record),gained=playerCount(p)-playerBefore;
            log.event("real_menu_transfer","record_delta",Integer.toString(moved),"player_delta",Integer.toString(gained),"generation",Integer.toString(gen));
            if(moved==1&&gained==1){counted=true;withdrawn++;menuCommits++;}
            else if(moved!=0||gained!=0){ready=false;log.result("GU5_REAL_WITHDRAWAL","FAIL","AMBIGUOUS_REAL_TRANSFER");}
        }
    }
    private static int count(Container c){int n=0;for(int i=0;i<c.getContainerSize();i++){ItemStack s=c.getItem(i);if(s.is(Items.EMERALD))n+=s.getCount();}return n;}
    private static int playerCount(ServerPlayer p){int n=count(p.getInventory());ItemStack s=p.containerMenu.getCarried();return n+(s.is(Items.EMERALD)?s.getCount():0);}
}
