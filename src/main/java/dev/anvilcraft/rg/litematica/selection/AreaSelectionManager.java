package dev.anvilcraft.rg.litematica.selection;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.anvilcraft.rg.api.client.RGClientProfileStore;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages client-side {@link AreaSelection}s with JSON persistence via {@link RGClientProfileStore}.
 */
public final class AreaSelectionManager {
    private static final String PROFILE_NAME = "area_selections";
    private static final AreaSelectionManager INSTANCE = new AreaSelectionManager();

    private final List<AreaSelection> selections = new ArrayList<>();
    private int currentIndex = 0;

    private AreaSelectionManager() {
    }

    public static AreaSelectionManager getInstance() {
        return INSTANCE;
    }

    public void load() {
        this.selections.clear();
        JsonObject root = RGClientProfileStore.loadJson(LitematicaRG.MODID, PROFILE_NAME);
        if (root.has("selections") && root.get("selections").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("selections")) {
                if (!el.isJsonObject()) continue;
                JsonObject obj = el.getAsJsonObject();
                String name = obj.has("name") ? obj.get("name").getAsString() : "Selection";
                BlockPos origin = readPos(obj.getAsJsonObject("origin"));
                AreaSelection sel = new AreaSelection(name, origin);
                if (obj.has("subRegions") && obj.get("subRegions").isJsonArray()) {
                    for (JsonElement srEl : obj.getAsJsonArray("subRegions")) {
                        if (!srEl.isJsonObject()) continue;
                        JsonObject srObj = srEl.getAsJsonObject();
                        String srName = srObj.has("name") ? srObj.get("name").getAsString() : "Main";
                        sel.addSubRegion(new SubRegion(
                            srName,
                            readPos(srObj.getAsJsonObject("pos1")),
                            readPos(srObj.getAsJsonObject("pos2"))
                        ));
                    }
                }
                this.selections.add(sel);
            }
        }
        if (root.has("currentIndex")) {
            this.currentIndex = root.get("currentIndex").getAsInt();
        }
    }

    public void save() {
        JsonObject root = new JsonObject();
        root.addProperty("currentIndex", this.currentIndex);
        JsonArray arr = new JsonArray();
        for (AreaSelection sel : this.selections) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", sel.getName());
            obj.add("origin", writePos(sel.getOrigin()));
            JsonArray srs = new JsonArray();
            for (SubRegion sr : sel.getSubRegions()) {
                JsonObject srObj = new JsonObject();
                srObj.addProperty("name", sr.getName());
                srObj.add("pos1", writePos(sr.getPos1()));
                srObj.add("pos2", writePos(sr.getPos2()));
                srs.add(srObj);
            }
            obj.add("subRegions", srs);
            arr.add(obj);
        }
        root.add("selections", arr);
        RGClientProfileStore.saveJson(LitematicaRG.MODID, PROFILE_NAME, root);
    }

    public List<AreaSelection> getSelections() {
        return Collections.unmodifiableList(this.selections);
    }

    public @Nullable AreaSelection getCurrentSelection() {
        if (this.selections.isEmpty()) {
            return null;
        }
        this.currentIndex = Math.clamp(this.currentIndex, 0, this.selections.size() - 1);
        return this.selections.get(this.currentIndex);
    }

    public @NotNull AreaSelection getOrCreateCurrent(@NotNull BlockPos defaultPos) {
        AreaSelection cur = getCurrentSelection();
        if (cur == null) {
            cur = new AreaSelection("Selection 1", defaultPos);
            cur.addSubRegion(new SubRegion("Main", defaultPos, defaultPos));
            this.selections.add(cur);
            this.currentIndex = this.selections.size() - 1;
            this.save();
        }
        return cur;
    }

    public @NotNull AreaSelection createNew(@NotNull String name, @NotNull BlockPos pos) {
        AreaSelection sel = new AreaSelection(name, pos);
        sel.addSubRegion(new SubRegion("Main", pos, pos));
        this.selections.add(sel);
        this.currentIndex = this.selections.size() - 1;
        this.save();
        return sel;
    }

    public void setCurrentIndex(int index) {
        if (!this.selections.isEmpty()) {
            this.currentIndex = Math.clamp(index, 0, this.selections.size() - 1);
            this.save();
        }
    }

    public void setPos1(@NotNull BlockPos pos) {
        AreaSelection sel = getOrCreateCurrent(pos);
        SubRegion sr = sel.getSelectedSubRegion();
        if (sr == null) {
            sel.addSubRegion(new SubRegion("Main", pos, pos));
        } else {
            sr.setPos1(pos);
        }
        sel.setOrigin(sr != null ? sr.minPos() : pos);
        this.save();
    }

    public void setPos2(@NotNull BlockPos pos) {
        AreaSelection sel = getOrCreateCurrent(pos);
        SubRegion sr = sel.getSelectedSubRegion();
        if (sr == null) {
            sel.addSubRegion(new SubRegion("Main", pos, pos));
        } else {
            sr.setPos2(pos);
        }
        sel.setOrigin(sr != null ? sr.minPos() : pos);
        this.save();
    }

    private static JsonObject writePos(BlockPos pos) {
        JsonObject o = new JsonObject();
        o.addProperty("x", pos.getX());
        o.addProperty("y", pos.getY());
        o.addProperty("z", pos.getZ());
        return o;
    }

    private static BlockPos readPos(@Nullable JsonObject o) {
        if (o == null) return BlockPos.ZERO;
        return new BlockPos(
            o.has("x") ? o.get("x").getAsInt() : 0,
            o.has("y") ? o.get("y").getAsInt() : 0,
            o.has("z") ? o.get("z").getAsInt() : 0
        );
    }
}
