package com.simblocktower.activationtest;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.io.BufferedWriter;
import java.nio.file.*;
import java.util.*;

/** Actual vanilla use-item-on packet and actual ordinary screen click, not a direct
 * product payload or menu method. No injected movement or gravity changes. */
@EventBusSubscriber(modid="sbtactivationtest",value=Dist.CLIENT)
public final class ActivationClient {
    private static ActivationSignals.Request request;
    private static TitleScreen title;
    private static boolean initialized,exiting,seedRequested,selected,arrived,restartObserved;
    private static int delay=-1,ticks,attempts,lastCall=-100;
    private static BufferedWriter samples;
    @SubscribeEvent public static void screen(ScreenEvent.Init.Post e){title=e.getScreen() instanceof TitleScreen t?t:null;}
    private static void publish(String name,String value)throws Exception{ActivationSignals.publish(name,request.token(),value);}
    private static String signal(String name)throws Exception{return ActivationSignals.read(name,request.token());}
    private static MouseButtonEvent leftClick(Button button){return new MouseButtonEvent(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));}
    private static void inputContract()throws Exception{
        int[] calls={0};var b=Button.builder(Component.literal("Observer input preflight"),ignored->calls[0]++).bounds(0,0,20,20).build();
        PositiveFixture.require(InputConstants.MOUSE_BUTTON_LEFT==1,"unexpected SDL left button identity");
        b.mouseClicked(new MouseButtonEvent(10,10,new MouseButtonInfo(0,0)),false);
        PositiveFixture.require(calls[0]==0,"legacy button unexpectedly invoked callback");
        PositiveFixture.require(b.mouseClicked(leftClick(b),false)&&calls[0]==1,"actual native Button callback not invoked exactly once");
        publish("input-contract","SDL_LEFT_1_CALLBACK_ONCE");
    }
    private static void createSeed(Minecraft client)throws Exception{
        if(seedRequested||title==null||client.player!=null||client.getSingleplayerServer()!=null)return;
        var saves=Path.of("saves");if(Files.exists(saves,LinkOption.NOFOLLOW_LINKS)){if(Files.isSymbolicLink(saves)||!Files.isDirectory(saves))throw new IllegalStateException("unsafe seed directory");try(var entries=Files.list(saves)){if(entries.findAny().isPresent())throw new IllegalStateException("seed directory must be empty");}}
        inputContract();seedRequested=true;publish("seed-requested",ActivationSignals.GATE_WORLD);
        var settings=new LevelSettings(ActivationSignals.GATE_WORLD,GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
        client.createWorldOpenFlows().createFreshLevel(ActivationSignals.GATE_WORLD,settings,new WorldOptions(0x534254L,false,false),registries->registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),title);
    }
    private static void interact(Minecraft mc)throws Exception{
        if(selected||!"SOURCE_ANCHOR_GROUNDED".equals(signal("call-ready")))return;
        var p=mc.player;var screen=mc.gui.screen();int y=request.phase()==2?65:75;
        String targetLabel=request.phase()==2?"Floor 2  (Y 75)":"Floor 0  (Y 65)";
        Set<String> expected=request.phase()==2?Set.of("Floor 1  (Y 70)","Floor 2  (Y 75)"):Set.of("Floor 0  (Y 65)","Floor 1  (Y 70)");
        if(screen!=null&&screen.getClass().getName().equals("com.simblocktower.neoforge.LiftCallScreen")){
            var labels=new TreeSet<String>();Button target=null;
            for(var widget:screen.children())if(widget instanceof Button b&&b.active&&b.visible&&b.getMessage().getString().startsWith("Floor ")){labels.add(b.getMessage().getString());if(b.getMessage().getString().equals(targetLabel))target=b;}
            PositiveFixture.require(labels.equals(expected)&&target!=null,"unexpected ordinary destination menu "+labels);
            PositiveFixture.require(screen.mouseClicked(leftClick(target),false),"ordinary destination button not consumed");
            PositiveFixture.require(mc.gui.screen()!=screen,"destination callback did not close the ordinary screen");
            selected=true;publish("menu-selection",request.phase()==2?"Floor 1  (Y 70);Floor 2  (Y 75);SELECTED=2":"Floor 0  (Y 65);Floor 1  (Y 70);SELECTED=0");return;
        }
        // Stimulus may survive the slight displacement actually observed in the
        // previous native run. Still click the exact physical button; the product
        // independently checks the full reviewed standing footprint and authority.
        if(screen!=null||p.getX()<42.3||p.getX()>44.2||Math.abs(p.getY()-y)>.03||p.getZ()<13.1||p.getZ()>14.4||!p.onGround()||p.isNoGravity()||ticks-lastCall<20)return;
        PositiveFixture.require(attempts<10&&mc.gameMode!=null,"call did not open ordinary menu");
        var pos=new BlockPos(43,y+1,12);mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(43.5,y+1.5,12.999),Direction.SOUTH,pos,false));
        if(attempts++==0)publish("call-request","VANILLA_USE_ITEM_ON");lastCall=ticks;
    }
    private static boolean egress(net.minecraft.client.player.LocalPlayer p,int y){return p.onGround()&&!p.isNoGravity()&&Math.abs(p.getY()-y)<.03&&p.getX()>=40&&p.getX()<47&&p.getZ()>=16&&p.getZ()<19;}
    private static void observe(Minecraft mc)throws Exception{
        var p=mc.player;if(p==null)return;++ticks;PositiveFixture.require(ticks<=10000,"client pose budget");
        if(samples==null)samples=Files.newBufferedWriter(ActivationSignals.CONTROL.resolve("client-poses.tsv"),StandardOpenOption.CREATE_NEW);
        samples.write(ticks+"\tplayer\t"+p.getUUID()+"\t"+p.getX()+"\t"+p.getY()+"\t"+p.getZ()+"\t"+p.onGround()+"\t"+p.isNoGravity()+"\n");if(ticks%20==0)samples.flush();
        if(request.phase()==3&&!restartObserved&&egress(p,75)){
            restartObserved=true;publish("client-restart-arrival",Integer.toString(ticks));
        }
        interact(mc);
        int targetY=request.phase()==2?75:65;
        if(!arrived&&selected&&signal("menu-ack")!=null&&egress(p,targetY)){arrived=true;publish("client-arrival",request.phase()==2?"UPPER_EGRESS_GROUNDED":"LOWER_EGRESS_GROUNDED");}
    }
    private static void stop()throws Exception{exiting=true;if(samples!=null)samples.close();Minecraft.getInstance().stop();}
    @SubscribeEvent public static void onTick(ClientTickEvent.Post e){
        if(exiting)return;
        try{if(!initialized){request=ActivationSignals.request();ActivationSignals.positiveProfile(request);publish("client-ready","READY");initialized=true;}
            String terminal=signal("terminal");if(signal("stop-request")!=null||"FAIL".equals(terminal)){stop();return;}
            var mc=Minecraft.getInstance();if(terminal==null){if(request.phase()==1)createSeed(mc);else observe(mc);}
            if("READY_TO_STOP".equals(terminal)&&delay<0)delay=20;if(delay==0)stop();else if(delay>0)delay--;
        }catch(Exception e2){e2.printStackTrace(System.err);if(request!=null)try{publish("client-failure",e2.getClass().getSimpleName());}catch(Exception ignored){}try{stop();}catch(Exception ignored){Minecraft.getInstance().stop();}}
    }
}
