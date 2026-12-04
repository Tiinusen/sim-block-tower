package com.simblocktower.minecraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Server-triggered, replaceable original sounds. No client-only sound engine. */
public final class ModSounds {
    private ModSounds(){}
    public static final DeferredRegister<SoundEvent> SOUNDS=
        DeferredRegister.create(Registries.SOUND_EVENT,SimBlockTowerMod.MOD_ID);
    private static DeferredHolder<SoundEvent,SoundEvent> register(String path){
        return SOUNDS.register(path,()->SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath(SimBlockTowerMod.MOD_ID,path)));
    }
    // Bundled recordings: registered now; gameplay triggers are added only
    // after an exact server-authoritative event has been identified.
    public static final DeferredHolder<SoundEvent,SoundEvent> BLUEPRINT_DEPLOYED=register("blueprint.deployed");
    public static final DeferredHolder<SoundEvent,SoundEvent> MONEY_CASH=register("money.cash");
    public static final DeferredHolder<SoundEvent,SoundEvent> MONEY_CASH_DOUBLE=register("money.cash_double");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_CONDO_VACUUM=register("ambient.condo_vacuum");
    public static final DeferredHolder<SoundEvent,SoundEvent> LIFT_ACCELERATING=register("lift.accelerating");
    public static final DeferredHolder<SoundEvent,SoundEvent> LIFT_BELL=register("lift.bell");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_FOOD_PLACE=register("ambient.food_place");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_MORNING_CHIMES=register("ambient.morning_chimes");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_MORNING_ROOSTER=register("ambient.morning_rooster");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_NIGHT=register("ambient.night");
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBIENT_SUBWAY=register("ambient.subway");
    public static final DeferredHolder<SoundEvent,SoundEvent> RECEPTION_BELL=SOUNDS.register(
        "reception.bell",()->SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath(SimBlockTowerMod.MOD_ID,"reception.bell")));
}
