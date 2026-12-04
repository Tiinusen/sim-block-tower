package com.simblocktower.core;
import java.util.*;
import com.simblocktower.core.RoomTemplate.Kind;
/** The old treasury layout is a save/UI contract, not the current enum size. */
public final class DesignCatalogue {
    private DesignCatalogue(){}
    public static final int LEGACY_ROOM_SLOTS=16;
    public static final int TREASURY_FIRST=LEGACY_ROOM_SLOTS+3;
    public static List<Kind> legacyKinds(){return Arrays.asList(Kind.values()).subList(0,LEGACY_ROOM_SLOTS);}
    public static List<Kind> rooms(){return Kind.catalogue();}
    public static int toolSlot(){return rooms().size();}
}
