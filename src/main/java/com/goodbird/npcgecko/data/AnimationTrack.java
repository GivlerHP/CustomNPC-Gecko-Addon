package com.goodbird.npcgecko.data;

import java.util.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class AnimationTrack {
    public String file = "";
    public boolean pauseDuringDialog;
    public int seconds = 20;
    public final Map<String, Integer> chances = new LinkedHashMap<>();
    public final Map<String, TreeMap<Integer, String>> sounds = new LinkedHashMap<>();

    public int total() {
        int sum = 0;
        for (int chance : chances.values()) sum += chance;
        return sum;
    }

    public String roll(long period, int entity) {
        int roll = new Random(period * 1000003L + entity * 7919L).nextInt(100);
        for (Map.Entry<String, Integer> entry : chances.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) return entry.getKey();
        }
        return "";
    }

    public NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("File", file);
        tag.setBoolean("PauseDuringDialog", pauseDuringDialog);
        tag.setInteger("Seconds", seconds);
        NBTTagList list = new NBTTagList();
        chances.forEach((clip, chance) -> list.appendTag(entry(clip, chance, "")));
        sounds.forEach((clip, cues) -> cues.forEach((tick, sound) -> list.appendTag(entry(clip, tick, sound))));
        tag.setTag("Entries", list);
        return tag;
    }

    private NBTTagCompound entry(String clip, int value, String sound) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Clip", clip);
        tag.setInteger("Value", value);
        tag.setString("Sound", sound);
        return tag;
    }

    public static AnimationTrack read(NBTTagCompound tag) {
        AnimationTrack track = new AnimationTrack();
        track.file = tag.getString("File");
        track.pauseDuringDialog = tag.getBoolean("PauseDuringDialog");
        if (tag.hasKey("Seconds")) track.seconds = Math.max(1, Math.min(600, tag.getInteger("Seconds")));
        NBTTagList list = tag.getTagList("Entries", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            String clip = row.getString("Clip"), sound = row.getString("Sound");
            int value = row.getInteger("Value");
            if (value < 0 || clip.isEmpty()) continue;
            if (!sound.isEmpty()) track.sounds.computeIfAbsent(clip, k -> new TreeMap<>()).put(value, sound);
            else if (value > 0 && value <= 100 - track.total()) track.chances.put(clip, value);
        }
        return track;
    }
}
