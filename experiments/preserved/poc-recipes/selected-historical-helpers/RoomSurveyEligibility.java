package com.simblocktower.core;

import com.simblocktower.core.TowerWorld.Room;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;

/** Reservation guard shared by Room Design Tablet placement, right-click
 * context and payment. An unfinished room is an owned reservation, never a
 * blank construction site. No client-side preview can override this rule. */
public final class RoomSurveyEligibility {
    private RoomSurveyEligibility() {}
    public static Optional<Room> unfinishedAt(Tower t,int floor,int x) {
        return t.rooms.values().stream().filter(room -> room.floor==floor
            && x>=room.leftX&&x<=room.rightX() && !room.everActive)
            .findFirst();
    }
    public static boolean available(Tower t,int floor,int x){
        return unfinishedAt(t,floor,x).isEmpty();
    }
}
