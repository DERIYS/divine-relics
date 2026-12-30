package com.deriys.divinerelics.capabilities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** The weapons of one kind that a player has thrown and not got back yet, by their UUIDs. Each kind has a class of its own, because that is how Forge tells them apart. */
public abstract class ThrownWeapons {
    /**
     * Upper bound for remembered thrown weapons. Entries are only removed when the weapon is picked up again, so the
     * UUIDs of weapons that vanished otherwise (void, /kill, despawn) would pile up in the player data for ever.
     */
    private static final int MAX_ENTRIES = 16;

    private final String savedAs;
    private List<String> weapons = new ArrayList<>();

    protected ThrownWeapons(String savedAs) {
        this.savedAs = savedAs;
    }

    public List<String> getAll() {
        return this.weapons;
    }

    public void add(String weapon) {
        if (this.weapons.contains(weapon)) {
            return;
        }
        if (this.weapons.size() >= MAX_ENTRIES) {
            this.weapons.remove(0);
        }
        this.weapons.add(weapon);
    }

    public void remove(String weapon) {
        this.weapons.remove(weapon);
    }

    public void copyFrom(ThrownWeapons source) {
        this.weapons = new ArrayList<>(source.weapons);
    }

    public void saveNBTData(CompoundTag nbt) {
        if (!this.weapons.isEmpty()) {
            ListTag listTag = nbt.getList(this.savedAs, Tag.TAG_STRING);
            for (String weapon : this.weapons) {
                listTag.add(StringTag.valueOf(weapon));
            }
            nbt.put(this.savedAs, listTag);
        }
    }

    public void loadNBTData(CompoundTag nbt) {
        this.weapons.clear(); // loading into an already populated capability must not duplicate entries
        ListTag listTag = nbt.getList(this.savedAs, Tag.TAG_STRING);
        for (int i = 0; i < listTag.size(); i++) {
            this.add(listTag.getString(i));
        }
    }
}
