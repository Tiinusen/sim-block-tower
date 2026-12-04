package com.simblocktower.probe;

import com.simblocktower.core.LiftKernel;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.level.ServerPlayer;

/** PoC behavior, new authority: ONE physical call button -> native Minecraft dialog.
 * Pure LiftKernel decides service floors. Commands are revalidated server-side.
 * This adapter owns no tickets, dispatch policy or world mutation.
 */
final class LiftPanelDialog {
    private static final int PAGE_SIZE=24,COLUMNS=6;
    private LiftPanelDialog() {}
    static void show(ServerPlayer p,LiftKernel sim,int from,int pageRequested){
        if(!sim.availableStop(from)){
            p.sendOverlayMessage(Component.literal("Lift station disabled"));return;
        }
        List<Integer> destinations=new ArrayList<>();
        for(int f=0;f<sim.floors();f++)if(f!=from&&sim.availableStop(f))destinations.add(f);
        if(destinations.isEmpty()){
            p.sendOverlayMessage(Component.literal("No commissioned lift destinations"));return;
        }
        int pages=(destinations.size()+PAGE_SIZE-1)/PAGE_SIZE;
        int page=Math.max(0,Math.min(pageRequested,pages-1));
        List<ActionButton> buttons=new ArrayList<>();
        for(int f:destinations.subList(page*PAGE_SIZE,Math.min(destinations.size(),(page+1)*PAGE_SIZE))){
            buttons.add(command("F"+f,"/sbt ride "+f));
        }
        if(page>0)buttons.add(command("<","/sbt destinations "+(page-1)));
        if(page+1<pages)buttons.add(command(">","/sbt destinations "+(page+1)));
        CommonDialogData header=new CommonDialogData(Component.literal("Lift · F"+from+" · "+(page+1)+"/"+pages),
            Optional.empty(),true,false,DialogAction.CLOSE,List.of(),List.of());
        p.openDialog(Holder.direct(new MultiActionDialog(header,List.copyOf(buttons),
            Optional.of(new ActionButton(new CommonButtonData(Component.literal("Close"),86),Optional.empty())),COLUMNS)));
    }
    private static ActionButton command(String name,String command){
        return new ActionButton(new CommonButtonData(Component.literal(name),46),
            Optional.of(new StaticAction(new ClickEvent.RunCommand(command))));
    }
}
