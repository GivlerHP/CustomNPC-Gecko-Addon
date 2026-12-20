package com.goodbird.npcgecko.client.gui;

import com.goodbird.npcgecko.data.AnimationTrack;
import com.goodbird.npcgecko.entity.EntityCustomModel;
import kamkeel.npcs.addon.client.GeckoAddonClient;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.StatCollector;
import noppes.npcs.client.gui.select.GuiSoundSelection;
import noppes.npcs.client.gui.util.*;
import noppes.npcs.controllers.data.DialogAnimation;
import noppes.npcs.entity.EntityNPCInterface;
import java.util.TreeMap;
import java.util.function.Consumer;

final class TrackEditor extends SubGuiInterface implements ISubGuiListener {
    private final GuiModelPreview preview = new GuiModelPreview();
    private final Consumer<AnimationTrack> apply;
    private final AnimationTrack track;
    private String clip;
    private EntityCustomModel sample;
    private boolean playing, dragging;
    private int tick, end;
    private int left, right, bar;

    TrackEditor(EntityNPCInterface npc, String file, String clip, AnimationTrack original, Consumer<AnimationTrack> apply) {
        this.npc = npc;
        this.apply = apply;
        this.clip = clip;
        track = file.equals(original.file) ? AnimationTrack.read(original.save()) : new AnimationTrack();
        track.file = file;
        setMenuBackground();
    }

    private TreeMap<Integer, String> cues() {
        return track.sounds.computeIfAbsent(clip, k -> new TreeMap<>());
    }

    private int chance() {
        return track.chances.getOrDefault(clip, 0);
    }

    private void button(int id, int x, int y, int width, String text, boolean enabled) {
        GuiNpcButton button = new GuiNpcButton(id, x, y, width, 20, text);
        button.enabled = enabled;
        addButton(button);
    }

    @Override
    public void initGui() {
        xSize = Math.min(390, width - 12);
        ySize = Math.min(232, height - 8);
        super.initGui();
        preview.close();
        sample = null;
        if (hasSubGui()) return;
        left = guiLeft + 9;
        right = guiLeft + xSize - 9;
        bar = guiTop + ySize - 69;
        int x = left + xSize / 3;
        int y = guiTop + 9;
        int w = right - x;
        preview.bounds(left, y, x - 6, bar - 17);
        GeckoAddonClient.ModelResources resources = GeckoAddonClient.modelResources();
        if (resources != null && !clip.isEmpty()) {
            GeckoAddonClient.GesturePreview view = resources.previewModel(npc, null, false,
                DialogAnimation.of(track.file, clip), true);
            if (view != null && view.entity() instanceof EntityCustomModel && Double.isFinite(view.durationTicks())
                && view.durationTicks() > 0 && view.durationTicks() < Integer.MAX_VALUE) {
                sample = (EntityCustomModel) view.entity();
                end = (int) Math.ceil(view.durationTicks()) - 1;
                tick = Math.min(end, tick);
                sample.track = track;
                sample.getFactory().getOrCreateAnimationData(sample.getUniqueID().hashCode())
                    .getAnimationControllers().get("movement").transitionLengthTicks = 0;
                sample.scrub = playing ? -1 : tick;
                preview.show(view, true);
            } else if (view != null) view.close();
        }
        boolean valid = sample != null;
        button(1, x, y, w, clip.isEmpty() ? "gui.choose" : fontRendererObj.trimStringToWidth(clip, w - 12), true);
        getButton(1).setHoverText(clip);
        button(2, x, y + 23, w - 52, playing ? "track.pause" : "track.play", valid);
        button(3, right - 49, y + 23, 23, "<", valid);
        button(4, right - 23, y + 23, 23, ">", valid);
        button(14, x, y + 47, w - 58, "track.add", track.total() < 100);
        getButton(14).setHoverText(tr(track.total() == 100 ? "track.full" : "track.addHint"));
        button(5, right - 55, y + 47, 55, "Idle (" + track.chances.size() + ") >", !track.chances.isEmpty());
        getButton(5).setHoverText(tr("track.next"));
        for (int i = 0; i < 2; i++) {
            int row = y + 71 + i * 23;
            button(6 + i * 2, x, row, 22, "-", i == 0 ? chance() > 0 : track.seconds > 1);
            button(7 + i * 2, right - 22, row, 22, "+", i == 0 ? valid && track.total() < 100 : track.seconds < 600);
            String label = i == 0 ? "Idle " + chance() + "%  (" + tr("track.sum") + " " + track.total() + "%)"
                : tr("track.interval") + " " + track.seconds + " " + tr("track.sec");
            addLabel(new GuiNpcLabel(20 + i, label, x + 26, row + 6, 0x33291F));
            getButton(6 + i * 2).setHoverText(tr("track.step"));
            getButton(7 + i * 2).setHoverText(tr("track.step"));
        }
        button(10, left, bar + 12, right - left - 26,  "gui.selectSound", valid);
        button(11, right - 23, bar + 12, 23, "X", valid);
        button(15, left + 66, bar + 36, right - left - 132, tr(track.pauseDuringDialog ? "track.idleOff" : "track.idleOn"), true);
        button(12, left, bar + 36, 63, "gui.cancel", true);
        button(13, right - 63, bar + 36, 63, "gui.done", true);
    }

    private static String tr(String key) {
        return StatCollector.translateToLocal(key);
    }

    void addIdle(String name) {
        if (name.isEmpty()) return;
        choose(name);
        if (!track.chances.containsKey(name) && track.total() < 100) {
            track.chances.put(name, Math.min(50, 100 - track.total()));
        }
    }

    private void choose(String name) {
        clip = name;
        playing = false;
        tick = 0;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        int delta = (isShiftKeyDown() ? 10 : 1) * (button.id % 2 == 0 ? -1 : 1);
        switch (button.id) {
            case 15:
                track.pauseDuringDialog = !track.pauseDuringDialog;
                initGui();
                return;
            case 14:
                setSubGui(new GuiStringSelection(npc, "track.add", track.file, "", false, false, this::addIdle));
                return;
            case 1:
                setSubGui(new GuiStringSelection(npc, "track.title", track.file, clip, false, true, this::choose));
                return;
            case 2:
                playing = !playing;
                if (playing) tick = 0;
                break;
            case 3: case 4:
                seek(tick + (button.id == 3 ? -1 : 1));
                return;
            case 5:
                java.util.List<String> names = new java.util.ArrayList<>(track.chances.keySet());
                choose(names.get((names.indexOf(clip) + 1) % names.size()));
                break;
            case 6: case 7:
                int value = Math.min(100 - track.total() + chance(), chance() + delta);
                if (value <= 0) track.chances.remove(clip);
                else track.chances.put(clip, value);
                break;
            case 8: case 9:
                track.seconds = Math.max(1, Math.min(600, track.seconds + delta));
                break;
            case 10:
                seek(tick);
                setSubGui(new GuiSoundSelection(cues().getOrDefault(tick, "")));
                return;
            case 11:
                seek(tick);
                cues().remove(tick);
                return;
            case 13:
                apply.accept(track);
                close();
                return;
            case 12:
                close();
                return;
        }
        initGui();
    }

    private void seek(int frame) {
        playing = false;
        tick = Math.max(0, Math.min(end, frame));
        sample.scrub = tick;
        getButton(2).setDisplayText(tr("track.play"));
    }

    @Override
    public void subGuiClosed(SubGuiInterface child) {
        if (child instanceof GuiSoundSelection) {
            GuiSoundSelection picker = (GuiSoundSelection) child;
            if (picker.selectedResource != null) cues().put(tick, picker.selectedResource.toString());
        }
    }

    private int position(int frame) {
        return left + (int) Math.round((right - left) * (double) frame / Math.max(1, end));
    }

    @Override
    public void mouseClicked(int x, int y, int button) {
        dragging = false;
        if (!hasSubGui() && sample != null && button == 0 && x >= left && x <= right && Math.abs(y - bar) <= 7) {
            dragging = true;
            int frame = (int) Math.round((x - left) * (double) end / (right - left));
            for (int marker : cues().keySet()) {
                if (Math.abs(position(marker) - x) <= 2) { frame = marker; break; }
            }
            seek(frame);
        } else if (hasSubGui() || !preview.mouseClicked(x, y, button)) super.mouseClicked(x, y, button);
    }

    @Override
    public void mouseClickMove(int x, int y, int button, long elapsed) {
        if (dragging && !hasSubGui() && sample != null && button == 0) {
            seek((int) Math.round((x - left) * (double) end / (right - left)));
        } else super.mouseClickMove(x, y, button, elapsed);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (!hasSubGui()) preview.tick();
    }

    @Override
    public void drawScreen(int x, int y, float partial) {
        if (!hasSubGui() && sample != null) {
            if (playing) tick = Math.min(end, (int) sample.cursor);
            String sound = cues().get(tick);
            getButton(10).setDisplayText(sound == null ? tr("gui.selectSound") : fontRendererObj.trimStringToWidth(sound, right - left - 40));
            getButton(11).enabled = sound != null;
        }
        super.drawScreen(x, y, partial);
        if (hasSubGui()) return;
        preview.draw(x, 0xFF211F24, 0xFF211F24);
        if (sample == null) {
            fontRendererObj.drawString(tr("track.choose"), left, bar - 8, 0x532A1F);
            return;
        }
        if (track.total() == 100 && chance() == 0) {
            fontRendererObj.drawString(tr("track.full"), left + 82, bar + 41, 0x822A16);
        }
        String time = tr("track.frame") + " " + tick + " / " + end + "    " + tick / 20.0 + " " + tr("track.sec");
        fontRendererObj.drawString(time, left, bar - 16, 0x30241C);
        drawRect(left, bar - 3, right + 1, bar + 4, 0xFF443B35);
        drawRect(left, bar - 3, position(tick), bar + 4, 0xFF45827F);
        String hint = null;
        for (int marker : cues().keySet()) {
            if (marker > end) continue;
            int px = position(marker);
            if (Math.abs(px - x) <= 3 && Math.abs(y - bar) <= 6) hint = marker + "  " + cues().get(marker);
            drawRect(px - 2, bar - 5, px + 3, bar + 6, 0xFFFFB342);
        }
        drawRect(position(tick), bar - 6, position(tick) + 1, bar + 7, 0xFFFFFFFF);
        if (hint != null) drawHoveringText(fontRendererObj.listFormattedStringToWidth(hint, width - 30), x, y, fontRendererObj);
    }

    @Override public void close() { preview.close(); super.close(); }
    @Override public void onGuiClosed() { preview.close(); super.onGuiClosed(); }
}
