package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.RoomTemplate.Kind;

/** Declarative Room Design Tablet catalog.
 * Adding a room should mean extending a category and defining the room
 * template, never adding another branch to the NeoForge integration class. */
public final class RoomCatalogue {
    private RoomCatalogue(){}

    public record Category(String id,String title,List<Kind> kinds){
        public Category{
            Objects.requireNonNull(id);Objects.requireNonNull(title);
            kinds=List.copyOf(kinds);
        }
    }
    private static final List<Category> CATEGORIES=List.of(
        new Category("commercial","Commercial",List.of(
            Kind.OFFICE,Kind.SHOP,Kind.FAST_FOOD,Kind.RESTAURANT)),
        new Category("residential","Residential",List.of(Kind.CONDO)),
        new Category("hotel","Hotel",List.of(
            Kind.HOTEL_SINGLE,Kind.HOTEL_DOUBLE,Kind.HOTEL_SUITE,Kind.HOUSEKEEPING)),
        new Category("leisure","Leisure",List.of(
            Kind.CINEMA,Kind.PARTY_HALL,Kind.CATHEDRAL)),
        new Category("services","Services",List.of(
            Kind.SECURITY,Kind.MEDICAL_CENTER,Kind.RECYCLING_CENTER,
            Kind.PARKING_SPACE,Kind.PARKING_RAMP,Kind.METRO_STATION))
    );
    public static List<Category> categories(){return CATEGORIES;}
    public static Optional<Category> category(String id){
        return CATEGORIES.stream().filter(c->c.id().equals(id)).findFirst();
    }
    public static List<Kind> kinds(String id){
        return category(id).map(Category::kinds).orElse(List.of());
    }
    public static boolean belongsTo(String id,Kind room){
        return kinds(id).contains(room);
    }
    public static String title(Kind kind){
        String[] words=kind.name().toLowerCase(Locale.ROOT).split("_");
        StringJoiner out=new StringJoiner(" ");
        for(String word:words)out.add(word);
        return out.toString();
    }
}
