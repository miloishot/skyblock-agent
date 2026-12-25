package io.github.bogdanvelicu.kelpie.agent.memory;

import java.util.List;
import java.util.Map;

/** Raw passive readings for {@link AccountScanner}. Null means unreadable/unknown; never substitute a guessed value. */
public final class AccountReadings {
    public String server;
    public String island;
    public String area;
    public String subArea;
    public ProfileSnapshot.Coordinates coords;
    public Double purse;
    public Double coins;
    public List<ProfileSnapshot.ItemInfo> hotbar;
    public List<ProfileSnapshot.ItemInfo> inventory;
    public List<ProfileSnapshot.ItemInfo> equipment;
    public ProfileSnapshot.ItemInfo pet;
    public Float health;
    public Integer mana;
    public Integer maxMana;
    public List<String> effects;
    public List<String> sidebar;
    public List<String> tab;
    public List<String> visibleEntities;
    public ProfileSnapshot.ScreenInfo screen;
    public List<String> chat;
    public Map<String, Object> minionIndicators;
    public Map<String, Integer> cooldowns;
}
