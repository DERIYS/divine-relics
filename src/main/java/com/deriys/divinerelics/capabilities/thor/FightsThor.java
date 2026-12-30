package com.deriys.divinerelics.capabilities.thor;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Which Thors a player is fighting, and for which of them the player's game does not play the music any more, because they have left since. */
public class FightsThor {
    private static final String FIGHTS = "fights_thor";
    private static final String LEFT = "left_thor";

    private List<String> thorList = new ArrayList<>();
    private List<String> left = new ArrayList<>();

    /** The player hears the music of his fight. */
    public void addThor(String thor) {
        if (!this.thorList.contains(thor)) {
            this.thorList.add(thor);
        }
        this.left.remove(thor);
    }

    public void removeThor(String thor) {
        this.thorList.remove(thor);
        this.left.remove(thor);
    }

    /** They have logged out, or come back to life far away: no music goes on. */
    public void leaveAll() {
        this.left = new ArrayList<>(this.thorList);
    }

    public boolean hasLeft(String thor) {
        return this.left.contains(thor);
    }

    public void copyFrom(FightsThor source) {
        this.thorList = source.thorList;
        this.left = source.left;
    }

    public void saveNBTData(CompoundTag nbt) {
        save(nbt, FIGHTS, this.thorList);
        save(nbt, LEFT, this.left);
    }

    public void loadNBTData(CompoundTag nbt) {
        this.thorList = load(nbt, FIGHTS);
        this.left = load(nbt, LEFT);
        if (nbt.getBoolean("has_logged_out")) { // from an older version, which did not know which one they had left
            this.leaveAll();
        }
    }

    private static void save(CompoundTag nbt, String name, List<String> thors) {
        if (!thors.isEmpty()) {
            ListTag list = new ListTag();
            thors.forEach(thor -> list.add(StringTag.valueOf(thor)));
            nbt.put(name, list);
        }
    }

    private static List<String> load(CompoundTag nbt, String name) {
        List<String> thors = new ArrayList<>();
        nbt.getList(name, Tag.TAG_STRING).forEach(thor -> thors.add(thor.getAsString()));
        return thors;
    }
}
