package com.simblocktower.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import java.util.*;

/** Client view only. It displays the server's finite commissioned choices; selection
 * returns the server nonce and station UUID. No pause, movement or world effect. */
final class LiftCallScreen extends Screen {
    private static final int PAGE=6;
    private final LiftCallNetwork.Menu menu;
    private final List<Button> rows=new ArrayList<>();
    private int page,shown;
    private Button previous,next,header;
    private LiftCallScreen(LiftCallNetwork.Menu menu){super(Component.literal("Lift destinations"));this.menu=menu;}
    static void open(LiftCallNetwork.Menu menu){var mc=Minecraft.getInstance();if(mc.player!=null)mc.gui.setScreen(new LiftCallScreen(menu));}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        rows.clear();int left=width/2-100,top=Math.max(2,height/2-100);
        shown=Math.max(1,Math.min(PAGE,(height-66)/22));page=Math.min(page,pages()-1);
        header=addRenderableWidget(Button.builder(Component.empty(),b->{}).bounds(left,top,200,20).build());header.active=false;
        for(int i=0;i<shown;i++){final int row=i;rows.add(addRenderableWidget(Button.builder(Component.empty(),b->choose(row)).bounds(left,top+22*(i+1),200,20).build()));}
        int bottom=top+22*(shown+1);
        previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->{if(page>0){page--;refresh();}}).bounds(left,bottom,64,20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(left+68,bottom,64,20).build());
        next=addRenderableWidget(Button.builder(Component.literal("Next"),b->{if(page+1<pages()){page++;refresh();}}).bounds(left+136,bottom,64,20).build());refresh();
    }
    private int pages(){return (menu.floors().size()+shown-1)/shown;}
    private void refresh(){
        header.setMessage(Component.literal("Choose floor   "+(page+1)+" / "+pages()));
        previous.active=page>0;next.active=page+1<pages();
        for(int i=0;i<rows.size();i++){var b=rows.get(i);int index=page*shown+i;b.active=index<menu.floors().size();b.visible=b.active;if(b.active){var f=menu.floors().get(index);b.setMessage(Component.literal("Floor "+f.floor()+"  (Y "+f.height()+")"));}}
    }
    private void choose(int row){int index=page*shown+row;if(index>=menu.floors().size())return;ClientPacketDistributor.sendToServer(new LiftCallNetwork.Choose(menu.nonce(),menu.floors().get(index).station()));onClose();}
}
