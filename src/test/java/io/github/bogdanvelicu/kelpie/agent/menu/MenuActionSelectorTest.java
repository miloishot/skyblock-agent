package io.github.bogdanvelicu.kelpie.agent.menu;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MenuActionSelectorTest {
    private static final Map<Integer,String> ITEMS = Map.of(11,"§aPatch Notes",13,"§aDeliveries",15,"§aVisits and Guesting",31,"§cClose");
    @Test
    void exactTitleAndUniqueVerifiedItemAtExpectedSlotAllowsOnlyThatSlot() {
        MenuActionSelector.Decision d = MenuActionSelector.select("Jerry The Assistant",ITEMS,"Jerry The Assistant",11,"Patch Notes");
        assertTrue(d.allowed());
        assertEquals(11,d.slot());
        assertEquals("verified_menu_title_item_and_unique_slot",d.reason());
    }
    @Test
    void changedTitleWrongSlotMissingOrDuplicateItemAndMissingDataFailClosed() {
        assertEquals("menu_title_mismatch",MenuActionSelector.select("Bank",ITEMS,"Jerry The Assistant",11,"Patch Notes").reason());
        assertEquals("expected_item_not_at_slot",MenuActionSelector.select("Jerry The Assistant",ITEMS,"Jerry The Assistant",13,"Patch Notes").reason());
        assertEquals("expected_item_not_at_slot",MenuActionSelector.select("Jerry The Assistant",Map.of(11,"§aOther"),"Jerry The Assistant",11,"Patch Notes").reason());
        Map<Integer,String> dup = new HashMap<>(ITEMS); dup.put(12,"§aPatch Notes");
        assertEquals("ambiguous_duplicate_item",MenuActionSelector.select("Jerry The Assistant",dup,"Jerry The Assistant",11,"Patch Notes").reason());
        assertEquals("expected_item_not_at_slot",MenuActionSelector.select("Jerry The Assistant",Map.of(11,"§aPatch Notes"),"Jerry The Assistant",12,"Patch Notes").reason());
        assertFalse(MenuActionSelector.select(null,ITEMS,"Jerry The Assistant",11,"Patch Notes").allowed());
        assertFalse(MenuActionSelector.select("Jerry The Assistant",null,"Jerry The Assistant",11,"Patch Notes").allowed());
        assertFalse(MenuActionSelector.select("Jerry The Assistant",ITEMS,"Jerry The Assistant",-1,"Patch Notes").allowed());
    }
}
