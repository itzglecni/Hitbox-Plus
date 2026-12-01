package itzglecni.customhitboxes.gui;

import itzglecni.customhitboxes.CustomHitboxes;

import itzglecni.customhitboxes.config.ConfigManager;
import itzglecni.customhitboxes.config.HitboxSection;
import itzglecni.customhitboxes.config.ModConfig;
import itzglecni.customhitboxes.config.PresetManager;
import itzglecni.customhitboxes.config.TeamNames;
import itzglecni.customhitboxes.filter.EntityFilter;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.text.OrderedText;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.component.type.ProfileComponent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class CustomConfigScreen extends Screen {
    private enum Tab {
        TOGGLES("Toggles", "Turn features on or off"),
        HITBOXES("Hitboxes", "Choose which hitboxes show"),
        SIZING("Sizing", "Line widths and distance rules"),
        COLORS("Colors", "Hitbox colors and rainbow effects"),
        PLAYERS("Players", "Teammates and player highlights");

        final String label;
        final String subtitle;

        Tab(String label, String subtitle) {
            this.label = label;
            this.subtitle = subtitle;
        }
    }

    // ===== Theme =====
    private static final int BG_TOP = 0xD8070A10;
    private static final int BG_BOTTOM = 0xE805070C;
    private static final int PANEL_BG = 0xFF10151E;
    private static final int PANEL_SHADOW = 0x66000000;
    private static final int SIDEBAR_BG = 0xFF0B0F16;
    private static final int CARD = 0xFF161D29;
    private static final int CARD_HOVER = 0xFF1F2937;
    private static final int HAIRLINE = 0xFF232E3F;
    private static final int ACCENT = 0xFF4ADE9C;
    private static final int ACCENT_HOVER = 0xFF7BF0BC;
    private static final int ON_ACCENT = 0xFF07291B;
    private static final int TEXT_MAIN = 0xFFEAF2FB;
    private static final int TEXT_DIM = 0xFF93A0B4;
    private static final int TEXT_FAINT = 0xFF5A6678;
    private static final int DANGER = 0xFFE57373;
    private static final int DANGER_HOVER = 0xFFFF9B8F;
    private static final int TRACK_OFF = 0xFF2A3547;
    private static final int KNOB = 0xFFF2F7FD;
    private static final int SCROLL_THUMB = 0xFF333F52;
    private static final int SCROLL_THUMB_ACTIVE = 0xFF4A5A73;

    private static final int FOOTER_H = 30;
    private static final int ROW_GAP = 4;
    private static final String VERSION_LABEL = "v" + CustomHitboxes.VERSION;
    private static final int TEAM_RED = 0xFFFF6B6B;
    private static final int TEAM_BLUE = 0xFF6BA8FF;
    private static final int ONLINE = 0xFF4ADE80;
    private static final String TEAM_COLOR_INFO = "Gives your teammates their own hitbox color. "
        + "Add players by name here, or use /hbteam in chat.";
    private static final String RAINBOW_PLAYERS_INFO = "The players on this list always get a rainbow hitbox. "
        + "Everyone else keeps their normal color.";

    private final Screen parent;
    private final ModConfig working;

    private Tab tab = Tab.TOGGLES;
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();

    private float scroll;
    private float scrollTarget;
    private int maxScroll;
    private long lastFrameNanos;
    private float frameDt;
    private long tabSwitchMillis;

    private Row draggedRow;
    private boolean draggingScrollbar;
    private double scrollbarGrabOffset;
    private String tooltipText;
    private List<OrderedText> tooltipLines;

    // Players tab: the open page (Team Color or Rainbow Players) and its "Add Players" popup.
    private enum SubPage { NONE, TEAM, RAINBOW }
    private SubPage page = SubPage.NONE;
    private final List<String> rainbowNames = new ArrayList<>();
    private boolean rowsDirty;
    private boolean addPopupOpen;
    private TextFieldWidget addField;
    private String addPopupError;
    private String lastCompletionPrefix = "";
    private int completionIndex = -1;
    private final Map<String, ProfileComponent> skinProfiles = new HashMap<>();

    // Hitboxes tab search.
    private TextFieldWidget searchField;
    private String searchQuery = "";

    // Presets: the popup in the bottom-left corner of the sidebar.
    private enum PresetMode { LIST, NAME_NEW, NAME_RENAME, CONFIRM_SWITCH, CONFIRM_DELETE }
    private boolean presetsOpen;
    private PresetMode presetMode = PresetMode.LIST;
    private TextFieldWidget presetField;
    private String presetError;
    private String presetTarget = "";
    private float presetScroll;
    // The preset the settings on screen came from ("" = none). Saved with the main Save button.
    private String activePreset = PresetManager.active();

    public CustomConfigScreen(Screen parent) {
        super(Text.literal("Hitbox Plus"));
        this.parent = parent;
        this.working = ConfigManager.getConfig().copy();
        for (String name : TeamNames.split(this.working.rainbowSpecificPlayers)) {
            TeamNames.add(rainbowNames, name);
        }
        this.tabSwitchMillis = System.currentTimeMillis();
        rebuildRows();
    }

    // ===== Layout =====

    private int panelW() {
        return MathHelper.clamp(this.width - 32, 300, 540);
    }

    private int panelH() {
        return MathHelper.clamp(this.height - 24, 196, 330);
    }

    private int panelX() {
        return (this.width - panelW()) / 2;
    }

    private int panelY() {
        return (this.height - panelH()) / 2;
    }

    private int sidebarW() {
        return MathHelper.clamp(panelW() / 4, 92, 118);
    }

    private int contentX() {
        return panelX() + sidebarW() + 12;
    }

    private int contentRight() {
        return panelX() + panelW() - 16;
    }

    private int contentW() {
        return contentRight() - contentX();
    }

    private int viewTop() {
        // The Hitboxes tab has its search box above the list.
        return panelY() + 38 + (tab == Tab.HITBOXES ? 24 : 0);
    }

    private int[] searchBounds() {
        return new int[]{contentX(), panelY() + 37, contentW(), 18};
    }

    private int[] presetButtonBounds() {
        return new int[]{panelX() + 6, panelY() + panelH() - 28, sidebarW() - 12, 20};
    }

    private String resetLabel() {
        return tab == Tab.HITBOXES ? "Reset All" : "Reset Tab";
    }

    private int viewBottom() {
        return panelY() + panelH() - FOOTER_H - 6;
    }

    private int footerTop() {
        return panelY() + panelH() - FOOTER_H;
    }

    private int[] navItemBounds(int index) {
        int x = panelX() + 6;
        int y = panelY() + 44 + index * 25;
        return new int[]{x, y, sidebarW() - 12, 22};
    }

    private int[] saveBounds() {
        int w = 64;
        return new int[]{panelX() + panelW() - 12 - w, footerTop() + 6, w, 18};
    }

    private int[] cancelBounds() {
        int[] save = saveBounds();
        int w = 56;
        return new int[]{save[0] - 6 - w, footerTop() + 6, w, 18};
    }

    private int[] resetBounds() {
        int w = this.textRenderer.getWidth(resetLabel()) + 14;
        int available = cancelBounds()[0] - contentX() - 4;
        return new int[]{contentX(), footerTop() + 6, Math.min(w, Math.max(20, available)), 18};
    }

    // ===== Rows =====

    private void rebuildRows() {
        rows.clear();
        switch (tab) {
            case TOGGLES -> buildToggleRows();
            case HITBOXES -> buildHitboxRows();
            case SIZING -> buildSizingRows();
            case COLORS -> buildColorRows();
            case PLAYERS -> {
                switch (page) {
                    case TEAM -> buildTeamRows();
                    case RAINBOW -> buildRainbowRows();
                    case NONE -> rows.add(new TileRow());
                }
            }
        }
    }

    private void buildToggleRows() {
        rows.add(new ToggleRow("Mod Enabled", "Master toggle for the whole mod.",
            () -> working.enabled, v -> working.enabled = v));
        rows.add(new ToggleRow("Config Hotkey", hotkeyDescription(),
            () -> working.openConfigHotkeyEnabled, v -> working.openConfigHotkeyEnabled = v));
        rows.add(new ToggleRow("Looking Direction Line", "Draw a line showing where each entity is facing.",
            () -> working.lookingDirection, v -> working.lookingDirection = v));
        rows.add(new ToggleRow("Render Hitbox Box", "Show the hitbox box (players only).",
            () -> working.renderHitboxBox, v -> working.renderHitboxBox = v));
        rows.add(new ToggleRow("Remove Direction Arrow", "Hide the arrow tip and keep only the direction line.",
            () -> working.removeDirectionArrow, v -> working.removeDirectionArrow = v));
        rows.add(new ToggleRow("Forehead Line", "Show the small eye-level line on hitboxes.",
            () -> working.foreheadLine, v -> working.foreheadLine = v));
        rows.add(new ToggleRow("Self Hitbox", "Render your own hitbox.",
            () -> working.selfHitbox, v -> working.selfHitbox = v));
        rows.add(new ToggleRow("Hover Color", "Recolor hitboxes when your crosshair is over a hittable target.",
            () -> working.hoverColorHitbox, v -> working.hoverColorHitbox = v));
        rows.add(new ToggleRow("Hurt Color", "Flash the Hit Color (Colors tab) after you damage an entity.",
            () -> working.hitColorHitbox, v -> working.hitColorHitbox = v));
        rows.add(new ToggleRow("Hide Stuck Arrows", "Skip hitboxes for arrows that landed and are no longer flying.",
            () -> working.noStuckArrows, v -> working.noStuckArrows = v));
    }

    // Uses the key the player actually bound, not the default O.
    private static String hotkeyDescription() {
        String key = CustomHitboxes.openConfigKeyName();
        return key == null
            ? "Open this screen with a hotkey. Set one in Controls first."
            : "Press " + key + " in-game to open this screen instantly.";
    }

    private void buildHitboxRows() {
        String query = searchQuery == null ? "" : searchQuery.trim();
        boolean searching = !FuzzySearch.simplify(query).isEmpty();

        List<ToggleRow> special = new ArrayList<>();
        special.add(new ToggleRow("Players + Projectiles Only", "Hide every other hitbox, keep players and projectiles.",
            () -> working.renderEntities, v -> working.renderEntities = v));
        special.add(new ToggleRow("Elytra Players Only", "Only show player hitboxes when that player has an Elytra equipped.",
            () -> working.renderOnlyWhenElytraEquipped, v -> working.renderOnlyWhenElytraEquipped = v));
        special.add(new ToggleRow("Only Hostile Mobs", "Hide passive and neutral mobs, keep monsters.",
            () -> working.onlyHostileMobs, v -> working.onlyHostileMobs = v));
        List<ToggleRow> specialShown = new ArrayList<>();
        boolean specialTitleMatch = searching && FuzzySearch.score(query, "Special") >= 700;
        for (ToggleRow row : special) {
            if (!searching || specialTitleMatch || FuzzySearch.score(query, row.label) > 0) {
                specialShown.add(row);
            }
        }
        if (!specialShown.isEmpty()) {
            rows.add(new HitboxSectionRow(null));
            rows.addAll(specialShown);
        }

        boolean any = !specialShown.isEmpty();
        for (HitboxSection section : HitboxSection.values()) {
            boolean titleMatch = searching && FuzzySearch.score(query, section.title) >= 700;
            List<EntityFilter.Entry> shown = new ArrayList<>();
            Map<EntityFilter.Entry, Integer> scores = new HashMap<>();
            for (EntityFilter.Entry entry : EntityFilter.entries()) {
                if (entry.section() != section) {
                    continue;
                }
                int score = searching
                    ? Math.max(FuzzySearch.score(query, entry.name()), FuzzySearch.score(query, entry.id().substring(entry.id().indexOf(':') + 1)))
                    : 1;
                if (!searching || titleMatch || score > 0) {
                    shown.add(entry);
                    scores.put(entry, score);
                }
            }
            if (shown.isEmpty()) {
                continue;
            }
            if (searching && !titleMatch) {
                shown.sort(Comparator.comparing((EntityFilter.Entry e) -> -scores.get(e))
                    .thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
            }
            any = true;
            rows.add(new HitboxSectionRow(section));
            for (EntityFilter.Entry entry : shown) {
                rows.add(new EntityRow(entry));
            }
        }
        if (!any) {
            rows.add(new InfoRow("No hitboxes match \"" + query + "\". Check the spelling or try fewer letters."));
        }
    }

    private void buildSizingRows() {
        rows.add(new SliderRow("Player Hitbox Width", "Line width for player hitboxes (default 2.50).",
            0.1f, 20.0f, 0.05f, false,
            () -> working.hitboxWidth, v -> working.hitboxWidth = v));
        rows.add(new SliderRow("Non-Player Hitbox Width", "Line width for mobs, animals and other entities.",
            0.1f, 20.0f, 0.05f, false,
            () -> working.nonPlayerHitboxWidth, v -> working.nonPlayerHitboxWidth = v));
        rows.add(new DualSliderRow("Far Player Hitbox Width", "Players more than this many blocks away use this width instead.",
            () -> working.distanceHitboxBlocks, v -> working.distanceHitboxBlocks = v,
            () -> working.distanceHitboxWidth, v -> working.distanceHitboxWidth = v));
        rows.add(new SliderRow("Hide Far Hitboxes", "Hitboxes farther than this many blocks are hidden entirely.",
            1, 300, 1, true,
            () -> (float) working.disableHitboxesAfterBlocks, v -> working.disableHitboxesAfterBlocks = Math.round(v)));
    }

    private void buildColorRows() {
        rows.add(new ColorRow("Hitbox Main Color", "Main color for regular hitboxes.",
            () -> working.hitboxMainColor, v -> working.hitboxMainColor = v,
            () -> working.rainbowMain, v -> working.rainbowMain = v));
        rows.add(new ColorRow("Hover Color", "Shown when your crosshair is over a valid target.",
            () -> working.hoverColor, v -> working.hoverColor = v,
            () -> working.rainbowHover, v -> working.rainbowHover = v));
        rows.add(new ColorRow("Hit Color", "Flashes briefly after you deal real damage.",
            () -> working.hitColor, v -> working.hitColor = v,
            () -> working.rainbowHit, v -> working.rainbowHit = v));
        rows.add(new ColorRow("Hover Color Mobs", "Shown when your crosshair is over a mob or hostile.",
            () -> working.hoverColorMobs, v -> working.hoverColorMobs = v,
            () -> working.rainbowHoverMobs, v -> working.rainbowHoverMobs = v));
        rows.add(new ColorRow("Looking Direction Color", "Color of the looking direction line.",
            () -> working.lookingDirectionColor, v -> working.lookingDirectionColor = v,
            () -> working.rainbowLooking, v -> working.rainbowLooking = v));
        rows.add(new ColorRow("Forehead Line Color", "Color of the eye-level guide line.",
            () -> working.foreheadLineColor, v -> working.foreheadLineColor = v,
            () -> working.rainbowForehead, v -> working.rainbowForehead = v));
        rows.add(new ColorRow("Projectiles Color", "Color used for projectile hitboxes only.",
            () -> working.projectilesColor, v -> working.projectilesColor = v,
            () -> working.rainbowProjectiles, v -> working.rainbowProjectiles = v));
    }

    private void buildTeamRows() {
        rows.add(new SectionRow("Teammate Color", false));
        rows.add(new ToggleRow("Show Team Color", "Give the players on your team their own hitbox color.",
            () -> working.teamColorEnabled, v -> working.teamColorEnabled = v));
        rows.add(new ColorRow("Teammate Color", "The hitbox color used for your teammates.",
            () -> working.teamColor, v -> working.teamColor = v,
            () -> working.rainbowTeam, v -> working.rainbowTeam = v));

        rows.add(new SectionRow("Player Names", true));
        if (working.teamPlayers.isEmpty()) {
            rows.add(new InfoRow("No players yet. Click + to add someone."));
        } else {
            for (String name : working.teamPlayers) {
                rows.add(new NameRow(name, working.teamPlayers));
            }
        }

        rows.add(new SectionRow("Commands", false));
        rows.add(new CommandRow("Add a player", "/hbteam add <player>"));
        rows.add(new CommandRow("Remove a player", "/hbteam remove <player>"));
        rows.add(new CommandRow("Show your team", "/hbteam list"));
        rows.add(new CommandRow("Remove everyone", "/hbteam clear"));
        rows.add(new InfoRow("Type these in chat. Click one to copy it."));
    }

    private void buildRainbowRows() {
        rows.add(new SectionRow("Player Names", true));
        if (rainbowNames.isEmpty()) {
            rows.add(new InfoRow("No players yet. Click + to add someone."));
        } else {
            for (String name : rainbowNames) {
                rows.add(new NameRow(name, rainbowNames));
            }
        }
        rows.add(new InfoRow("These players always have a rainbow hitbox. To make everyone rainbow, turn rainbow on for Hitbox Main Color in the Colors tab."));
    }

    // The name list the open page edits.
    private List<String> pageNames() {
        return page == SubPage.RAINBOW ? rainbowNames : working.teamPlayers;
    }

    // The rainbow list is stored as text ("Steve, Alex") in the config.
    private void syncRainbowNames() {
        working.rainbowSpecificPlayers = String.join(", ", rainbowNames);
    }

    private int contentHeight() {
        int h = 0;
        for (Row row : rows) {
            h += row.height() + ROW_GAP;
        }
        return Math.max(0, h - ROW_GAP);
    }

    // ===== Render =====

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        frameDt = lastFrameNanos == 0 ? 0.016f : MathHelper.clamp((now - lastFrameNanos) / 1_000_000_000f, 0.0f, 0.05f);
        lastFrameNanos = now;
        tooltipText = null;
        tooltipLines = null;
        if (rowsDirty) {
            rowsDirty = false;
            rebuildRows();
        }

        updateScroll();

        g.fillGradient(0, 0, this.width, this.height, BG_TOP, BG_BOTTOM);
        super.render(g, mouseX, mouseY, delta);

        int px = panelX();
        int py = panelY();
        int pw = panelW();
        int ph = panelH();

        g.fill(px + 3, py + 3, px + pw + 3, py + ph + 3, PANEL_SHADOW);
        g.fill(px, py, px + pw, py + ph, PANEL_BG);
        g.fill(px, py, px + sidebarW(), py + ph, SIDEBAR_BG);
        g.fill(px + sidebarW(), py, px + sidebarW() + 1, py + ph, HAIRLINE);
        g.drawStrokedRectangle(px, py, pw, ph, HAIRLINE);

        // While a popup is open, nothing behind it reacts to the mouse.
        int mx = modalOpen() ? -10000 : mouseX;
        int my = modalOpen() ? -10000 : mouseY;
        renderSidebar(g, mx, my);
        renderHeader(g, mx, my);
        if (tab == Tab.HITBOXES) {
            renderSearch(g, mx, my, delta);
        }
        renderRows(g, mx, my);
        renderScrollbar(g, mx, my);
        renderFooter(g, mx, my);

        if (addPopupOpen) {
            renderAddPopup(g, mouseX, mouseY, delta);
        }
        if (presetsOpen) {
            renderPresetsPopup(g, mouseX, mouseY, delta);
        }

        if (tooltipLines != null) {
            g.drawOrderedTooltip(this.textRenderer, tooltipLines, mouseX, mouseY);
        } else if (tooltipText != null) {
            g.drawTooltip(this.textRenderer, Text.literal(tooltipText), mouseX, mouseY);
        }
    }

    private void renderSidebar(DrawContext g, int mouseX, int mouseY) {
        int bx = panelX() + 12;
        int by = panelY() + 12;
        g.drawTextWithShadow(this.textRenderer, "HITBOX", bx, by, TEXT_MAIN);
        g.drawTextWithShadow(this.textRenderer, "+", bx + this.textRenderer.getWidth("HITBOX"), by, ACCENT);
        g.drawTextWithShadow(this.textRenderer, VERSION_LABEL, bx, by + 11, TEXT_FAINT);

        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int[] b = navItemBounds(i);
            boolean active = tab == tabs[i];
            boolean hovered = contains(b, mouseX, mouseY);
            float hover = animate("nav:" + i, hovered && !active);

            if (active) {
                pillFill(g, b[0], b[1], b[2], b[3], CARD_HOVER);
                g.fill(b[0], b[1] + 5, b[0] + 2, b[1] + b[3] - 5, ACCENT);
            } else if (hover > 0.02f) {
                pillFill(g, b[0], b[1], b[2], b[3], blend(SIDEBAR_BG, CARD, hover));
            }

            int iconColor = active ? ACCENT : blend(TEXT_FAINT, TEXT_DIM, hover);
            renderNavIcon(g, tabs[i], b[0] + 8, b[1] + 7, iconColor);
            int textColor = active ? TEXT_MAIN : blend(TEXT_DIM, TEXT_MAIN, hover);
            g.drawTextWithShadow(this.textRenderer, tabs[i].label, b[0] + 22, b[1] + 7, textColor);
        }
        renderPresetButton(g, mouseX, mouseY);
    }

    // Bottom-left corner: "Presets +" until one is saved, then the current preset's name.
    private void renderPresetButton(DrawContext g, int mouseX, int mouseY) {
        int[] b = presetButtonBounds();
        boolean hovered = contains(b, mouseX, mouseY);
        float hover = animate("btn:presets", hovered);
        g.fill(b[0] + 2, b[1] - 5, b[0] + b[2] - 2, b[1] - 4, HAIRLINE);
        pillFill(g, b[0], b[1], b[2], b[3], blend(SIDEBAR_BG, CARD, 0.4f + hover * 0.6f));
        boolean none = PresetManager.presets().isEmpty();
        String name = activePresetName();
        int textX = b[0] + 8;
        int maxW = b[2] - 24;
        if (none || name.isEmpty()) {
            textNS(g, none ? "Presets" : "No preset", textX, b[1] + 6, blend(TEXT_DIM, TEXT_MAIN, hover));
        } else {
            g.fill(textX, b[1] + 8, textX + 4, b[1] + 12, ACCENT);
            String shown = trimmedDesc(name + (presetModified() ? " *" : ""), maxW - 8);
            textNS(g, shown, textX + 8, b[1] + 6, blend(TEXT_MAIN, ACCENT_HOVER, hover));
        }
        // "+" when there are none yet, a small arrow once there are.
        int ix = b[0] + b[2] - 12;
        int iy = b[1] + 10;
        int c = blend(TEXT_DIM, ACCENT, hover);
        if (none) {
            g.fill(ix - 3, iy, ix + 4, iy + 1, c);
            g.fill(ix, iy - 3, ix + 1, iy + 4, c);
        } else {
            g.fill(ix - 2, iy - 2, ix + 3, iy - 1, c);
            g.fill(ix - 1, iy - 1, ix + 2, iy, c);
            g.fill(ix, iy, ix + 1, iy + 1, c);
        }
        if (hovered) {
            if (none) {
                tooltipText = "Save all your settings as a preset";
            } else if (presetModified()) {
                tooltipText = "Settings changed since " + name + " was saved. Click to update it or save a new one.";
            } else {
                tooltipText = "Switch, add or manage presets";
            }
        }
    }

    // Name of the current preset as saved ("" when none or it was deleted).
    private String activePresetName() {
        PresetManager.Preset preset = PresetManager.find(activePreset);
        return preset == null ? "" : preset.name;
    }

    private boolean presetModified() {
        PresetManager.Preset preset = PresetManager.find(activePreset);
        return preset != null && !PresetManager.same(working, preset.settings);
    }

    private void renderSearch(DrawContext g, int mouseX, int mouseY, float delta) {
        int[] b = searchBounds();
        boolean focused = searchField != null && searchField.isFocused();
        boolean hovered = contains(b, mouseX, mouseY);
        float hover = animate("search", hovered || focused);
        pillFill(g, b[0], b[1], b[2], b[3], blend(CARD, CARD_HOVER, hover));
        if (focused) {
            g.drawStrokedRectangle(b[0], b[1], b[2], b[3], ACCENT);
        }
        // Magnifying glass.
        int gx = b[0] + 7;
        int gy = b[1] + 5;
        int gc = focused ? ACCENT : TEXT_FAINT;
        g.fill(gx + 1, gy, gx + 5, gy + 1, gc);
        g.fill(gx, gy + 1, gx + 1, gy + 5, gc);
        g.fill(gx + 5, gy + 1, gx + 6, gy + 5, gc);
        g.fill(gx + 1, gy + 5, gx + 5, gy + 6, gc);
        g.fill(gx + 5, gy + 6, gx + 6, gy + 7, gc);
        g.fill(gx + 6, gy + 7, gx + 7, gy + 8, gc);
        if (searchField != null) {
            searchField.render(g, mouseX, mouseY, delta);
        }
        if (searchQuery != null && !searchQuery.isEmpty()) {
            int[] clear = searchClearBounds();
            boolean over = contains(clear, mouseX, mouseY);
            int c = over ? TEXT_MAIN : TEXT_FAINT;
            for (int i = 0; i < 5; i++) {
                g.fill(clear[0] + 3 + i, clear[1] + 3 + i, clear[0] + 4 + i, clear[1] + 4 + i, c);
                g.fill(clear[0] + 7 - i, clear[1] + 3 + i, clear[0] + 8 - i, clear[1] + 4 + i, c);
            }
            if (over) {
                tooltipText = "Clear search";
            }
        }
    }

    private int[] searchClearBounds() {
        int[] b = searchBounds();
        return new int[]{b[0] + b[2] - 15, b[1] + 4, 11, 11};
    }

    private void createSearchField() {
        if (searchField != null) {
            remove(searchField);
        }
        int[] b = searchBounds();
        searchField = new TextFieldWidget(this.textRenderer, b[0] + 20, b[1] + 5, b[2] - 40, 10, Text.literal("Search hitboxes"));
        searchField.setDrawsBackground(false);
        searchField.setMaxLength(48);
        searchField.setEditableColor(TEXT_MAIN);
        searchField.setTextShadow(false);
        searchField.setPlaceholder(Text.literal("Search hitboxes..."));
        searchField.setText(searchQuery == null ? "" : searchQuery);
        searchField.setChangedListener(text -> {
            if (!text.equals(searchQuery)) {
                searchQuery = text;
                scroll = 0.0f;
                scrollTarget = 0.0f;
                rebuildRows();
            }
        });
        // addWidget (not addRenderableWidget): renderSearch draws it on its own background.
        addSelectableChild(searchField);
    }

    private void removeSearchField() {
        if (searchField != null) {
            remove(searchField);
            if (getFocused() == searchField) {
                setFocused(null);
            }
        }
        searchField = null;
    }

    private void renderNavIcon(DrawContext g, Tab icon, int x, int y, int color) {
        switch (icon) {
            case TOGGLES -> {
                pillFill(g, x, y + 1, 9, 6, color);
                g.fill(x + 5, y + 2, x + 8, y + 6, SIDEBAR_BG);
            }
            case SIZING -> {
                g.fill(x, y, x + 9, y + 1, color);
                g.fill(x + 5, y - 1, x + 7, y + 2, color);
                g.fill(x, y + 4, x + 9, y + 5, color);
                g.fill(x + 1, y + 3, x + 3, y + 6, color);
                g.fill(x, y + 8, x + 9, y + 9, color);
                g.fill(x + 6, y + 7, x + 8, y + 10, color);
            }
            case COLORS -> {
                boolean lit = color == ACCENT;
                g.fill(x, y, x + 4, y + 4, lit ? 0xFFFF6B6B : color);
                g.fill(x + 5, y, x + 9, y + 4, lit ? 0xFF6BFF8A : color);
                g.fill(x, y + 5, x + 4, y + 9, lit ? 0xFF6BA8FF : color);
                g.fill(x + 5, y + 5, x + 9, y + 9, lit ? 0xFFFFD96B : color);
            }
            case HITBOXES -> {
                // A wireframe box: front square with a back square offset up and right.
                int back = blend(color, SIDEBAR_BG, 0.45f);
                g.fill(x + 3, y - 1, x + 10, y, back);
                g.fill(x + 9, y - 1, x + 10, y + 6, back);
                g.fill(x, y + 2, x + 7, y + 3, color);
                g.fill(x, y + 8, x + 7, y + 9, color);
                g.fill(x, y + 2, x + 1, y + 9, color);
                g.fill(x + 6, y + 2, x + 7, y + 9, color);
                g.fill(x + 1, y + 1, x + 2, y + 2, back);
                g.fill(x + 2, y, x + 3, y + 1, back);
                g.fill(x + 7, y + 1, x + 8, y + 2, back);
                g.fill(x + 8, y, x + 9, y + 1, back);
                g.fill(x + 7, y + 7, x + 8, y + 8, back);
                g.fill(x + 8, y + 6, x + 9, y + 7, back);
            }
            case PLAYERS -> {
                // Two players side by side: red behind, blue in front. Grey like the other icons until the tab is open.
                boolean lit = color == ACCENT;
                int red = lit ? TEAM_RED : color;
                int blue = lit ? TEAM_BLUE : blend(color, 0xFF000000, 0.25f);
                g.fill(x + 1, y - 1, x + 4, y + 2, red);
                g.fill(x, y + 3, x + 5, y + 8, red);
                g.fill(x + 6, y, x + 9, y + 3, blue);
                g.fill(x + 5, y + 4, x + 10, y + 9, blue);
            }
        }
    }

    private int[] backBounds() {
        return new int[]{contentX() - 3, panelY() + 7, this.textRenderer.getWidth(pageTitle()) + 18, 14};
    }

    private String pageTitle() {
        return page == SubPage.RAINBOW ? "Rainbow Players" : "Team Color";
    }

    private String pageSubtitle() {
        return page == SubPage.RAINBOW ? "Choose who gets rainbow colors" : "Teammates get their own hitbox color";
    }

    private void renderHeader(DrawContext g, int mouseX, int mouseY) {
        int x = contentX();
        int y = panelY() + 10;
        if (tab == Tab.PLAYERS && page != SubPage.NONE) {
            int[] back = backBounds();
            boolean hovered = contains(back, mouseX, mouseY);
            float hover = animate("btn:back", hovered);
            if (hover > 0.02f) {
                pillFill(g, back[0], back[1], back[2], back[3], blend(PANEL_BG, CARD, hover));
            }
            int arrow = blend(TEXT_DIM, ACCENT, hover);
            // "<" chevron
            g.fill(x + 3, y, x + 4, y + 1, arrow);
            g.fill(x + 2, y + 1, x + 3, y + 2, arrow);
            g.fill(x + 1, y + 2, x + 2, y + 5, arrow);
            g.fill(x + 2, y + 5, x + 3, y + 6, arrow);
            g.fill(x + 3, y + 6, x + 4, y + 7, arrow);
            g.drawTextWithShadow(this.textRenderer, pageTitle(), x + 10, y, TEXT_MAIN);
            g.drawTextWithShadow(this.textRenderer, pageSubtitle(), x, y + 12, TEXT_FAINT);
            if (hovered) {
                tooltipText = "Back to Players";
            }
        } else {
            g.drawTextWithShadow(this.textRenderer, tab.label, x, y, TEXT_MAIN);
            g.drawTextWithShadow(this.textRenderer, tab.subtitle, x, y + 12, TEXT_FAINT);
        }
        g.fill(x, viewTop() - 5, contentRight() + 4, viewTop() - 4, HAIRLINE);
    }

    private void updateScroll() {
        maxScroll = Math.max(0, contentHeight() - (viewBottom() - viewTop()));
        scrollTarget = MathHelper.clamp(scrollTarget, 0.0f, maxScroll);
        scroll = MathHelper.clamp(scroll, 0.0f, maxScroll);

        float diff = scrollTarget - scroll;
        if (Math.abs(diff) < 0.1f) {
            scroll = scrollTarget;
        } else {
            scroll += diff * (1.0f - (float) Math.exp(-14.0 * frameDt));
        }
    }

    private int slideOffset() {
        float a = MathHelper.clamp((System.currentTimeMillis() - tabSwitchMillis) / 160.0f, 0.0f, 1.0f);
        float ease = 1.0f - (1.0f - a) * (1.0f - a) * (1.0f - a);
        return Math.round((1.0f - ease) * 10.0f);
    }

    private void renderRows(DrawContext g, int mouseX, int mouseY) {
        int x = contentX();
        int w = contentW();
        int top = viewTop();
        int bottom = viewBottom();

        g.enableScissor(x - 2, top, contentRight() + 2, bottom);

        int y = top + slideOffset() - Math.round(scroll);
        boolean blockHover = draggedRow != null || draggingScrollbar;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int h = row.height();
            if (y + h >= top && y <= bottom) {
                boolean hovered = !blockHover
                    && mouseX >= x && mouseX <= x + w
                    && mouseY >= y && mouseY <= y + h
                    && mouseY >= top && mouseY <= bottom;
                float hover = animate("row:" + tab + ":" + page + ":" + i, hovered);
                row.render(g, x, y, w, mouseX, mouseY, hovered, hover);
            }
            y += h + ROW_GAP;
        }

        g.disableScissor();

        if (scroll > 0.5f) {
            g.fillGradient(x - 2, top, contentRight() + 2, top + 8, PANEL_BG, PANEL_BG & 0x00FFFFFF);
        }
        if (scroll < maxScroll - 0.5f) {
            g.fillGradient(x - 2, bottom - 8, contentRight() + 2, bottom, PANEL_BG & 0x00FFFFFF, PANEL_BG);
        }
    }

    private void renderScrollbar(DrawContext g, int mouseX, int mouseY) {
        if (maxScroll <= 0) {
            return;
        }
        int[] thumb = scrollThumbBounds();
        boolean hovered = contains(thumb, mouseX, mouseY);
        int color = draggingScrollbar ? ACCENT : (hovered ? SCROLL_THUMB_ACTIVE : SCROLL_THUMB);
        pillFill(g, thumb[0], thumb[1], thumb[2], thumb[3], color);
    }

    private int[] scrollThumbBounds() {
        int viewH = viewBottom() - viewTop();
        int thumbH = Math.max(20, viewH * viewH / Math.max(1, contentHeight()));
        int range = Math.max(1, viewH - thumbH);
        int thumbY = viewTop() + Math.round(scroll / Math.max(1, maxScroll) * range);
        return new int[]{panelX() + panelW() - 10, thumbY, 3, thumbH};
    }

    private void renderFooter(DrawContext g, int mouseX, int mouseY) {
        int left = panelX() + sidebarW() + 1;
        // Opaque footer band: mask any scrolled row content below the viewport so it can never
        // bleed into the Reset/Cancel/Save controls (keeps the fixed footer cleanly separated).
        g.fill(left, viewBottom(), panelX() + panelW(), panelY() + panelH(), PANEL_BG);
        g.fill(left, footerTop(), panelX() + panelW(), footerTop() + 1, HAIRLINE);

        int[] save = saveBounds();
        boolean saveHovered = contains(save, mouseX, mouseY);
        float saveHover = animate("btn:save", saveHovered);
        pillFill(g, save[0], save[1], save[2], save[3], blend(ACCENT, ACCENT_HOVER, saveHover));
        centeredNS(g, "Save", save[0] + save[2] / 2, save[1] + 5, ON_ACCENT);

        int[] cancel = cancelBounds();
        boolean cancelHovered = contains(cancel, mouseX, mouseY);
        float cancelHover = animate("btn:cancel", cancelHovered);
        pillFill(g, cancel[0], cancel[1], cancel[2], cancel[3], blend(CARD, CARD_HOVER, cancelHover));
        centeredNS(g, "Cancel", cancel[0] + cancel[2] / 2, cancel[1] + 5, blend(TEXT_DIM, TEXT_MAIN, cancelHover));

        int[] reset = resetBounds();
        boolean resetHovered = contains(reset, mouseX, mouseY);
        float resetHover = animate("btn:reset", resetHovered);
        if (resetHover > 0.02f) {
            pillFill(g, reset[0], reset[1], reset[2], reset[3], blend(PANEL_BG, CARD, resetHover));
        }
        centeredNS(g, resetLabel(), reset[0] + reset[2] / 2, reset[1] + 5, blend(TEXT_FAINT, DANGER_HOVER, resetHover));
        if (resetHovered) {
            tooltipText = switch (tab) {
                case PLAYERS -> "Restore the Team Color settings. Player names stay.";
                case HITBOXES -> "Restore every section, toggle and section color in this tab";
                default -> "Restore this tab's default settings";
            };
        }
    }

    // ===== Input =====

    private boolean modalOpen() {
        return addPopupOpen || presetsOpen;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (presetsOpen) {
            if (click.button() == 0 && presetsClick(click.x(), click.y())) {
                return true;
            }
            if (presetField != null && contains(presetFieldBounds(), click.x(), click.y())) {
                return super.mouseClicked(click, doubled);
            }
            return true;
        }
        if (addPopupOpen) {
            if (click.button() == 0) {
                if (contains(popupAddBounds(), click.x(), click.y())) {
                    submitAddPopup();
                    return true;
                }
                if (contains(popupCancelBounds(), click.x(), click.y())) {
                    playClick();
                    closeAddPopup();
                    return true;
                }
            }
            if (contains(popupFieldBounds(), click.x(), click.y())) {
                return super.mouseClicked(click, doubled);
            }
            return true;
        }
        if (click.button() == 0 && handleLeftClick(click.x(), click.y())) {
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (presetsOpen) {
            return presetsKey(input);
        }
        if (tab == Tab.HITBOXES && searchField != null && getFocused() == searchField
            && key == GLFW.GLFW_KEY_ESCAPE && !searchField.getText().isEmpty()) {
            searchField.setText("");
            return true;
        }
        if (addPopupOpen) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                closeAddPopup();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                submitAddPopup();
                return true;
            }
            if (key == GLFW.GLFW_KEY_TAB) {
                applyAddCompletion();
                return true;
            }
            return super.keyPressed(input);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && tab == Tab.PLAYERS && page != SubPage.NONE) {
            closePage();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    protected void init() {
        // Screen.init runs again on resize and when coming back from the color picker; it clears widgets.
        if (addPopupOpen) {
            createAddField(addField != null ? addField.getText() : "");
        }
        boolean searchFocused = searchField != null && getFocused() == searchField;
        searchField = null;
        if (tab == Tab.HITBOXES) {
            createSearchField();
            if (searchFocused && !modalOpen()) {
                setFocused(searchField);
            }
        }
        if (presetsOpen && presetField != null) {
            createPresetField(presetField.getText());
        }
    }

    private boolean handleLeftClick(double mx, double my) {
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            if (contains(navItemBounds(i), mx, my)) {
                if (tab != tabs[i]) {
                    switchTab(tabs[i]);
                } else if (page != SubPage.NONE) {
                    closePage();
                }
                return true;
            }
        }

        if (tab == Tab.PLAYERS && page != SubPage.NONE && contains(backBounds(), mx, my)) {
            closePage();
            return true;
        }

        if (contains(presetButtonBounds(), mx, my)) {
            playClick();
            openPresets();
            return true;
        }

        if (tab == Tab.HITBOXES) {
            if (searchQuery != null && !searchQuery.isEmpty() && contains(searchClearBounds(), mx, my)) {
                playClick();
                searchField.setText("");
                setFocused(searchField);
                return true;
            }
            if (contains(searchBounds(), mx, my)) {
                // Let the text box take the click (focus and cursor).
                return false;
            }
            if (searchField != null && getFocused() == searchField) {
                setFocused(null);
            }
        }

        if (contains(saveBounds(), mx, my)) {
            playClick();
            saveAndClose();
            return true;
        }
        if (contains(cancelBounds(), mx, my)) {
            playClick();
            close();
            return true;
        }
        if (contains(resetBounds(), mx, my)) {
            playClick();
            resetCurrentTab();
            return true;
        }

        if (maxScroll > 0) {
            int[] thumb = scrollThumbBounds();
            int trackX = thumb[0];
            if (mx >= trackX - 3 && mx <= trackX + thumb[2] + 3 && my >= viewTop() && my <= viewBottom()) {
                if (my >= thumb[1] && my <= thumb[1] + thumb[3]) {
                    draggingScrollbar = true;
                    scrollbarGrabOffset = my - thumb[1];
                } else {
                    float page = (viewBottom() - viewTop()) * 0.85f;
                    scrollTarget = MathHelper.clamp(scrollTarget + (my < thumb[1] ? -page : page), 0.0f, maxScroll);
                }
                return true;
            }
        }

        int x = contentX();
        int w = contentW();
        if (mx >= x && mx <= x + w && my >= viewTop() && my <= viewBottom()) {
            int y = viewTop() - Math.round(scroll);
            for (Row row : rows) {
                int h = row.height();
                if (my >= y && my <= y + h) {
                    return row.mouseClicked(mx, my, x, y, w);
                }
                y += h + ROW_GAP;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double dragX, double dragY) {
        if (modalOpen()) {
            return super.mouseDragged(click, dragX, dragY);
        }
        if (draggedRow != null) {
            draggedRow.applyDrag(click.x(), contentX(), contentW());
            return true;
        }
        if (draggingScrollbar && maxScroll > 0) {
            int viewH = viewBottom() - viewTop();
            int thumbH = Math.max(20, viewH * viewH / Math.max(1, contentHeight()));
            int range = Math.max(1, viewH - thumbH);
            float value = (float) (click.y() - scrollbarGrabOffset - viewTop()) / range * maxScroll;
            scroll = MathHelper.clamp(value, 0.0f, maxScroll);
            scrollTarget = scroll;
            return true;
        }
        return super.mouseDragged(click, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (draggedRow != null || draggingScrollbar) {
            draggedRow = null;
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (presetsOpen) {
            int max = presetListMaxScroll();
            presetScroll = MathHelper.clamp(presetScroll - (float) (verticalAmount * 20.0), 0.0f, max);
            return true;
        }
        if (addPopupOpen) {
            return true;
        }
        if (mouseX >= panelX() + sidebarW() && mouseX <= panelX() + panelW()
            && mouseY >= panelY() && mouseY <= panelY() + panelH() && maxScroll > 0) {
            scrollTarget = MathHelper.clamp(scrollTarget - (float) (verticalAmount * 36.0), 0.0f, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void switchTab(Tab target) {
        playClick();
        tab = target;
        page = SubPage.NONE;
        if (addPopupOpen) {
            closeAddPopup();
        }
        scroll = 0.0f;
        scrollTarget = 0.0f;
        draggedRow = null;
        draggingScrollbar = false;
        tabSwitchMillis = System.currentTimeMillis();
        if (target == Tab.HITBOXES) {
            createSearchField();
            setFocused(searchField);
        } else {
            removeSearchField();
        }
        rebuildRows();
    }

    private void resetCurrentTab() {
        ModConfig defaults = ModConfig.defaults();
        switch (tab) {
            case HITBOXES -> {
                working.resetSpecial();
                for (HitboxSection section : HitboxSection.values()) {
                    working.resetSection(section, EntityFilter.idsIn(section));
                }
                // Entities that are not in any list right now (from a removed mod) go back to shown.
                working.hiddenEntities.clear();
                working.hiddenEntities.addAll(defaults.hiddenEntities);
            }
            case TOGGLES -> {
                working.enabled = defaults.enabled;
                working.openConfigHotkeyEnabled = defaults.openConfigHotkeyEnabled;
                working.lookingDirection = defaults.lookingDirection;
                working.renderHitboxBox = defaults.renderHitboxBox;
                working.removeDirectionArrow = defaults.removeDirectionArrow;
                working.foreheadLine = defaults.foreheadLine;
                working.selfHitbox = defaults.selfHitbox;
                working.hoverColorHitbox = defaults.hoverColorHitbox;
                working.hitColorHitbox = defaults.hitColorHitbox;
                working.noStuckArrows = defaults.noStuckArrows;
            }
            case SIZING -> {
                working.hitboxWidth = defaults.hitboxWidth;
                working.nonPlayerHitboxWidth = defaults.nonPlayerHitboxWidth;
                working.distanceHitboxBlocks = defaults.distanceHitboxBlocks;
                working.distanceHitboxWidth = defaults.distanceHitboxWidth;
                working.disableHitboxesAfterBlocks = defaults.disableHitboxesAfterBlocks;
            }
            case COLORS -> {
                working.hitboxMainColor = defaults.hitboxMainColor;
                working.rainbowMain = defaults.rainbowMain;
                working.hoverColor = defaults.hoverColor;
                working.rainbowHover = defaults.rainbowHover;
                working.hitColor = defaults.hitColor;
                working.rainbowHit = defaults.rainbowHit;
                working.hoverColorMobs = defaults.hoverColorMobs;
                working.rainbowHoverMobs = defaults.rainbowHoverMobs;
                working.lookingDirectionColor = defaults.lookingDirectionColor;
                working.rainbowLooking = defaults.rainbowLooking;
                working.foreheadLineColor = defaults.foreheadLineColor;
                working.rainbowForehead = defaults.rainbowForehead;
                working.projectilesColor = defaults.projectilesColor;
                working.rainbowProjectiles = defaults.rainbowProjectiles;
            }
            case PLAYERS -> {
                // Player names are kept on purpose; use the x buttons or /hbteam clear to remove them.
                working.teamColorEnabled = defaults.teamColorEnabled;
                working.teamColor = defaults.teamColor;
                working.rainbowTeam = defaults.rainbowTeam;
            }
        }
    }

    private void saveAndClose() {
        if (working.rainbowSpecificPlayers == null) {
            working.rainbowSpecificPlayers = "";
        }
        ModConfig live = ConfigManager.getConfig();
        live.copyFrom(working);
        live.normalize();
        ConfigManager.save();
        PresetManager.setActive(activePresetName());
        close();
    }

    @Override
    public void close() {
        this.client.setScreen(parent);
    }

    private void playClick() {
        this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    // ===== Team Color / Rainbow Players pages =====

    private void openPage(SubPage target) {
        page = target;
        scroll = 0.0f;
        scrollTarget = 0.0f;
        tabSwitchMillis = System.currentTimeMillis();
        rebuildRows();
    }

    private void closePage() {
        playClick();
        if (addPopupOpen) {
            closeAddPopup();
        }
        page = SubPage.NONE;
        scroll = 0.0f;
        scrollTarget = 0.0f;
        tabSwitchMillis = System.currentTimeMillis();
        rebuildRows();
    }

    private int[] popupBounds() {
        int w = Math.min(280, panelW() - 40);
        int h = 108;
        return new int[]{(this.width - w) / 2, (this.height - h) / 2, w, h};
    }

    private int[] popupFieldBounds() {
        int[] p = popupBounds();
        return new int[]{p[0] + 12, p[1] + 30, p[2] - 24, 18};
    }

    private int[] popupAddBounds() {
        int[] p = popupBounds();
        return new int[]{p[0] + p[2] - 12 - 56, p[1] + p[3] - 26, 56, 18};
    }

    private int[] popupCancelBounds() {
        int[] add = popupAddBounds();
        return new int[]{add[0] - 6 - 56, add[1], 56, 18};
    }

    private void openAddPopup() {
        addPopupOpen = true;
        addPopupError = null;
        createAddField("");
    }

    private void createAddField(String value) {
        if (addField != null) {
            remove(addField);
        }
        int[] box = popupFieldBounds();
        addField = new TextFieldWidget(this.textRenderer, box[0] + 6, box[1] + 5, box[2] - 12, 10, Text.literal("Player names"));
        addField.setDrawsBackground(false);
        addField.setMaxLength(256);
        addField.setEditableColor(TEXT_MAIN);
        addField.setTextShadow(false);
        addField.setPlaceholder(Text.literal("Steve, Alex"));
        addField.setText(value);
        addField.setChangedListener(text -> {
            completionIndex = -1;
            updateAddSuggestion();
        });
        // addWidget (not addRenderableWidget): the popup draws the field itself, on top of everything.
        addSelectableChild(addField);
        setFocused(addField);
        updateAddSuggestion();
    }

    private void closeAddPopup() {
        if (addField != null) {
            remove(addField);
        }
        addField = null;
        addPopupOpen = false;
        addPopupError = null;
        setFocused(null);
    }

    private void submitAddPopup() {
        if (addField == null) {
            return;
        }
        List<String> typed = TeamNames.split(addField.getText());
        if (typed.isEmpty()) {
            addPopupError = "Type at least one player name.";
            return;
        }
        List<String> invalid = new ArrayList<>();
        boolean triedSelf = false;
        for (String name : typed) {
            if (page == SubPage.TEAM && name.equalsIgnoreCase(ownName())) {
                triedSelf = true;
            } else if (!TeamNames.isValid(name)) {
                invalid.add(name);
            } else {
                TeamNames.add(pageNames(), properName(name));
            }
        }
        if (page == SubPage.RAINBOW) {
            syncRainbowNames();
        }
        playClick();
        rebuildRows();
        if (!invalid.isEmpty()) {
            // Keep only the names that need fixing in the box.
            addPopupError = "Not a valid name: " + String.join(", ", invalid);
            addField.setText(String.join(", ", invalid));
            return;
        }
        if (triedSelf) {
            addPopupError = "You can't add yourself to your team.";
            addField.setText("");
            return;
        }
        closeAddPopup();
    }

    private String ownName() {
        return this.client.getSession().getUsername();
    }

    private void renderAddPopup(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, 0x99000000);
        int[] p = popupBounds();
        g.fill(p[0] + 3, p[1] + 3, p[0] + p[2] + 3, p[1] + p[3] + 3, PANEL_SHADOW);
        roundedFill(g, p[0], p[1], p[2], p[3], 4, PANEL_BG);
        g.drawStrokedRectangle(p[0], p[1], p[2], p[3], HAIRLINE);

        g.drawTextWithShadow(this.textRenderer, "Add Players", p[0] + 12, p[1] + 10, TEXT_MAIN);
        g.fill(p[0] + 12, p[1] + 21, p[0] + 30, p[1] + 23, ACCENT);

        int[] box = popupFieldBounds();
        g.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], CARD);
        g.drawStrokedRectangle(box[0], box[1], box[2], box[3], addField != null && addField.isFocused() ? ACCENT : HAIRLINE);
        if (addField != null) {
            addField.render(g, mouseX, mouseY, delta);
        }

        textNS(g, "Split names with commas. Press Tab to autocomplete.", p[0] + 12, box[1] + 24, TEXT_FAINT);
        if (addPopupError != null) {
            textNS(g, trimmedDesc(addPopupError, p[2] - 24), p[0] + 12, box[1] + 36, DANGER);
        }

        int[] add = popupAddBounds();
        boolean addHovered = contains(add, mouseX, mouseY);
        float addHover = animate("popup:add", addHovered);
        pillFill(g, add[0], add[1], add[2], add[3], blend(ACCENT, ACCENT_HOVER, addHover));
        centeredNS(g, "Add", add[0] + add[2] / 2, add[1] + 5, ON_ACCENT);

        int[] cancel = popupCancelBounds();
        boolean cancelHovered = contains(cancel, mouseX, mouseY);
        float cancelHover = animate("popup:cancel", cancelHovered);
        pillFill(g, cancel[0], cancel[1], cancel[2], cancel[3], blend(CARD, CARD_HOVER, cancelHover));
        centeredNS(g, "Cancel", cancel[0] + cancel[2] / 2, cancel[1] + 5, blend(TEXT_DIM, TEXT_MAIN, cancelHover));
    }

    // Start of the name the cursor is in: after the last comma before the cursor, skipping spaces.
    private static int segmentStart(String value, int cursor) {
        int start = value.lastIndexOf(',', cursor - 1) + 1;
        while (start < cursor && Character.isWhitespace(value.charAt(start))) {
            start++;
        }
        return start;
    }

    private List<String> completionMatches(String value, int cursor) {
        int start = segmentStart(value, cursor);
        String prefix = value.substring(start, cursor).toLowerCase(Locale.ROOT);
        List<String> typedElsewhere = new ArrayList<>(TeamNames.split(value.substring(0, start)));
        typedElsewhere.addAll(TeamNames.split(value.substring(cursor)));

        List<String> result = new ArrayList<>();
        for (String name : knownPlayerNames()) {
            if ((page == SubPage.TEAM && name.equalsIgnoreCase(ownName())) || TeamNames.contains(pageNames(), name) || TeamNames.contains(typedElsewhere, name)
                || TeamNames.contains(result, name)) {
                continue;
            }
            if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                result.add(name);
            }
        }
        result.sort(Comparator.comparing(name -> name.toLowerCase(Locale.ROOT)));
        return result;
    }

    // Everyone in the tab list (whole server), plus players loaded around you.
    private List<String> knownPlayerNames() {
        List<String> names = new ArrayList<>();
        if (this.client == null) {
            return names;
        }
        ClientPlayNetworkHandler connection = this.client.getNetworkHandler();
        if (connection != null) {
            for (PlayerListEntry info : connection.getPlayerList()) {
                String name = info.getProfile().name();
                if (name != null && !name.isBlank()) {
                    names.add(name);
                }
            }
        }
        if (this.client.world != null) {
            for (PlayerEntity player : this.client.world.getPlayers()) {
                String name = player.getGameProfile().name();
                if (name != null && !name.isBlank()) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    private void applyAddCompletion() {
        if (addField == null) {
            return;
        }
        String value = addField.getText();
        int cursor = addField.getCursor();
        int start = segmentStart(value, cursor);
        String prefix = value.substring(start, cursor).toLowerCase(Locale.ROOT);
        List<String> matches = completionMatches(value, cursor);
        if (matches.isEmpty()) {
            return;
        }
        if (!prefix.equals(lastCompletionPrefix) || completionIndex < 0) {
            completionIndex = 0;
            lastCompletionPrefix = prefix;
        } else {
            completionIndex = (completionIndex + 1) % matches.size();
        }
        String completion = matches.get(completionIndex);
        String updated = value.substring(0, start) + completion + value.substring(cursor);
        int keptIndex = completionIndex;
        String keptPrefix = lastCompletionPrefix;
        addField.setText(updated);
        // setValue fires the responder, which resets the cycle; keep it so the next Tab picks the next name.
        completionIndex = keptIndex;
        lastCompletionPrefix = keptPrefix;
        int newCursor = start + completion.length();
        addField.setCursor(newCursor, false);
        addField.setSelectionEnd(newCursor);
        addField.setSuggestion("");
    }

    private void updateAddSuggestion() {
        if (addField == null) {
            return;
        }
        String value = addField.getText();
        int cursor = addField.getCursor();
        if (cursor != value.length()) {
            addField.setSuggestion("");
            return;
        }
        int start = segmentStart(value, cursor);
        String prefix = value.substring(start, cursor);
        List<String> matches = prefix.isEmpty() ? List.of() : completionMatches(value, cursor);
        if (matches.isEmpty() || matches.get(0).length() <= prefix.length()) {
            addField.setSuggestion("");
        } else {
            addField.setSuggestion(matches.get(0).substring(prefix.length()));
        }
    }

    private boolean isOnline(String name) {
        ClientPlayNetworkHandler connection = this.client.getNetworkHandler();
        return connection != null && connection.getCaseInsensitivePlayerInfo(name) != null;
    }

    // The player's real name spelling: from the tab list when they are online, else from Minecraft's
    // player-head profile lookup once it has loaded. Falls back to what was typed.
    private String properName(String typed) {
        ClientPlayNetworkHandler connection = this.client.getNetworkHandler();
        if (connection != null) {
            PlayerListEntry info = connection.getCaseInsensitivePlayerInfo(typed);
            if (info != null && info.getProfile().name() != null) {
                return info.getProfile().name();
            }
        }
        try {
            ProfileComponent profile = skinProfiles.computeIfAbsent(typed.toLowerCase(Locale.ROOT),
                key -> ProfileComponent.ofDynamic(typed));
            String looked = this.client.getPlayerSkinCache().get(profile).getProfile().name();
            if (looked != null && looked.equalsIgnoreCase(typed)) {
                return looked;
            }
        } catch (RuntimeException ignored) {
        }
        return typed;
    }

    // Skin for the avatar: the server's skin if the player is online, else Minecraft's own player-head
    // skin cache (loads in the background and shows the default skin until it is ready).
    private SkinTextures skinFor(String name) {
        ClientPlayNetworkHandler connection = this.client.getNetworkHandler();
        if (connection != null) {
            PlayerListEntry info = connection.getCaseInsensitivePlayerInfo(name);
            if (info != null) {
                return info.getSkinTextures();
            }
        }
        try {
            ProfileComponent profile = skinProfiles.computeIfAbsent(name.toLowerCase(Locale.ROOT),
                key -> ProfileComponent.ofDynamic(name));
            return this.client.getPlayerSkinCache().get(profile).getTextures();
        } catch (RuntimeException e) {
            return DefaultSkinHelper.getSteve();
        }
    }

    // ===== Presets popup =====

    private static final int PRESET_ROW_H = 20;
    private static final int PRESET_LIST_ROWS = 5;

    private void openPresets() {
        presetsOpen = true;
        presetError = null;
        presetScroll = 0.0f;
        if (PresetManager.presets().isEmpty()) {
            setPresetMode(PresetMode.NAME_NEW, "");
        } else {
            setPresetMode(PresetMode.LIST, "");
        }
    }

    private void closePresets() {
        if (presetField != null) {
            remove(presetField);
        }
        presetField = null;
        presetsOpen = false;
        presetError = null;
        setFocused(null);
    }

    private void setPresetMode(PresetMode mode, String target) {
        presetMode = mode;
        presetTarget = target;
        presetError = null;
        if (presetField != null) {
            remove(presetField);
            presetField = null;
        }
        if (mode == PresetMode.NAME_NEW) {
            createPresetField("");
        } else if (mode == PresetMode.NAME_RENAME) {
            createPresetField(target);
        } else {
            setFocused(null);
        }
    }

    private int[] presetsBounds() {
        int w = Math.min(268, panelW() - 40);
        int h = presetMode == PresetMode.LIST ? 46 + presetVisibleRows() * PRESET_ROW_H + 34 : 116;
        return new int[]{(this.width - w) / 2, (this.height - h) / 2, w, h};
    }

    private int[] presetFieldBounds() {
        int[] p = presetsBounds();
        return new int[]{p[0] + 12, p[1] + 32, p[2] - 24, 18};
    }

    private int[] presetListBounds() {
        int[] p = presetsBounds();
        return new int[]{p[0] + 12, p[1] + 32, p[2] - 24, presetVisibleRows() * PRESET_ROW_H};
    }

    // The list grows with the number of presets, up to PRESET_LIST_ROWS, then scrolls.
    private int presetVisibleRows() {
        return MathHelper.clamp(PresetManager.presets().size(), 1, PRESET_LIST_ROWS);
    }

    private int presetListMaxScroll() {
        return Math.max(0, PresetManager.presets().size() * PRESET_ROW_H - presetVisibleRows() * PRESET_ROW_H);
    }

    // Buttons along the bottom of the popup, right to left. Each is {x, y, w, h}.
    private int[] presetButton(int indexFromRight, String label) {
        int[] p = presetsBounds();
        int x = p[0] + p[2] - 12;
        int y = p[1] + p[3] - 26;
        String[] labels = presetButtonLabels();
        for (int i = 0; i <= indexFromRight && i < labels.length; i++) {
            int w = Math.max(50, this.textRenderer.getWidth(labels[i]) + 16);
            x -= w;
            if (i == indexFromRight) {
                return new int[]{x, y, w, 18};
            }
            x -= 6;
        }
        return new int[]{x, y, 0, 0};
    }

    // Right to left: the main action first.
    private String[] presetButtonLabels() {
        return switch (presetMode) {
            case LIST -> presetModified()
                ? new String[]{"Close", "Save as New", "Update"}
                : new String[]{"Close", "Save as New"};
            case NAME_NEW, NAME_RENAME -> new String[]{"Save", "Cancel"};
            case CONFIRM_SWITCH -> new String[]{"Switch", "Cancel"};
            case CONFIRM_DELETE -> new String[]{"Delete", "Cancel"};
        };
    }

    private void createPresetField(String value) {
        if (presetField != null) {
            remove(presetField);
        }
        int[] box = presetFieldBounds();
        presetField = new TextFieldWidget(this.textRenderer, box[0] + 6, box[1] + 5, box[2] - 12, 10, Text.literal("Preset name"));
        presetField.setDrawsBackground(false);
        presetField.setMaxLength(PresetManager.MAX_NAME_LENGTH);
        presetField.setEditableColor(TEXT_MAIN);
        presetField.setTextShadow(false);
        presetField.setPlaceholder(Text.literal("PvP, Survival, Clean..."));
        presetField.setText(value);
        presetField.setChangedListener(text -> presetError = null);
        // Drawn by the popup itself, on top of everything.
        addSelectableChild(presetField);
        setFocused(presetField);
    }

    private void renderPresetsPopup(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, 0x99000000);
        int[] p = presetsBounds();
        g.fill(p[0] + 3, p[1] + 3, p[0] + p[2] + 3, p[1] + p[3] + 3, PANEL_SHADOW);
        roundedFill(g, p[0], p[1], p[2], p[3], 4, PANEL_BG);
        g.drawStrokedRectangle(p[0], p[1], p[2], p[3], HAIRLINE);

        String title = switch (presetMode) {
            case LIST -> "Presets";
            case NAME_NEW -> "Save Preset";
            case NAME_RENAME -> "Rename Preset";
            case CONFIRM_SWITCH -> "Switch Preset?";
            case CONFIRM_DELETE -> "Delete Preset?";
        };
        g.drawTextWithShadow(this.textRenderer, title, p[0] + 12, p[1] + 10, TEXT_MAIN);
        g.fill(p[0] + 12, p[1] + 21, p[0] + 30, p[1] + 23, presetMode == PresetMode.CONFIRM_DELETE ? DANGER : ACCENT);

        switch (presetMode) {
            case LIST -> renderPresetList(g, mouseX, mouseY);
            case NAME_NEW, NAME_RENAME -> {
                int[] box = presetFieldBounds();
                g.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], CARD);
                g.drawStrokedRectangle(box[0], box[1], box[2], box[3], presetField != null && presetField.isFocused() ? ACCENT : HAIRLINE);
                if (presetField != null) {
                    presetField.render(g, mouseX, mouseY, delta);
                }
                String hint = presetMode == PresetMode.NAME_NEW
                    ? "Saves every setting in every tab."
                    : "Pick a new name for " + presetTarget + ".";
                textNS(g, trimmedDesc(hint, p[2] - 24), p[0] + 12, box[1] + 24, TEXT_FAINT);
                if (presetError != null) {
                    textNS(g, trimmedDesc(presetError, p[2] - 24), p[0] + 12, box[1] + 36, DANGER);
                }
            }
            case CONFIRM_SWITCH, CONFIRM_DELETE -> {
                String message;
                if (presetMode == PresetMode.CONFIRM_DELETE) {
                    message = presetTarget + " will be deleted. Your current settings stay as they are.";
                } else if (!activePresetName().isEmpty()) {
                    message = "Your changes to " + activePresetName() + " are not saved in it yet. Switch to "
                        + presetTarget + " anyway?";
                } else {
                    message = "Your current settings are not saved in a preset. Switch to " + presetTarget + " anyway?";
                }
                List<OrderedText> lines = this.textRenderer.wrapLines(Text.literal(message), p[2] - 24);
                for (int i = 0; i < lines.size() && i < 4; i++) {
                    g.drawText(this.textRenderer, lines.get(i), p[0] + 12, p[1] + 34 + i * 11, TEXT_DIM, false);
                }
            }
        }

        String[] labels = presetButtonLabels();
        for (int i = 0; i < labels.length; i++) {
            int[] b = presetButton(i, labels[i]);
            boolean hovered = contains(b, mouseX, mouseY);
            float hover = animate("preset-btn:" + presetMode + ":" + labels[i], hovered);
            boolean primary = i == 0 && presetMode != PresetMode.LIST;
            boolean danger = primary && presetMode == PresetMode.CONFIRM_DELETE;
            int fill = danger ? blend(DANGER, DANGER_HOVER, hover)
                : primary ? blend(ACCENT, ACCENT_HOVER, hover)
                : blend(CARD, CARD_HOVER, hover);
            int text = primary ? ON_ACCENT : blend(TEXT_DIM, TEXT_MAIN, hover);
            pillFill(g, b[0], b[1], b[2], b[3], fill);
            centeredNS(g, labels[i], b[0] + b[2] / 2, b[1] + 5, text);
            if (hovered && presetMode == PresetMode.LIST) {
                if (labels[i].equals("Update")) {
                    tooltipText = "Save your current settings into " + activePresetName();
                } else if (labels[i].equals("Save as New")) {
                    tooltipText = "Save your current settings as a new preset";
                }
            }
        }
    }

    private void renderPresetList(DrawContext g, int mouseX, int mouseY) {
        int[] list = presetListBounds();
        List<PresetManager.Preset> presets = PresetManager.presets();
        presetScroll = MathHelper.clamp(presetScroll, 0.0f, presetListMaxScroll());
        g.enableScissor(list[0], list[1], list[0] + list[2], list[1] + list[3]);
        String active = activePresetName();
        boolean modified = presetModified();
        for (int i = 0; i < presets.size(); i++) {
            PresetManager.Preset preset = presets.get(i);
            int y = list[1] + i * PRESET_ROW_H - Math.round(presetScroll);
            if (y + PRESET_ROW_H < list[1] || y > list[1] + list[3]) {
                continue;
            }
            int[] row = {list[0], y, list[2], PRESET_ROW_H - 2};
            boolean inList = mouseY >= list[1] && mouseY <= list[1] + list[3];
            boolean over = inList && contains(row, mouseX, mouseY);
            boolean isActive = preset.name.equalsIgnoreCase(active);
            float hover = animate("preset-row:" + preset.name, over);
            pillFill(g, row[0], row[1], row[2], row[3], blend(isActive ? CARD_HOVER : CARD, CARD_HOVER, hover));
            if (isActive) {
                g.fill(row[0], row[1] + 4, row[0] + 2, row[1] + row[3] - 4, ACCENT);
            }
            int[] del = presetDeleteBounds(row);
            int[] ren = presetRenameBounds(row);
            String label = preset.name + (isActive && modified ? " *" : "");
            textNS(g, trimmedDesc(label, ren[0] - row[0] - 14), row[0] + 8, row[1] + 5, isActive ? TEXT_MAIN : TEXT_DIM);

            boolean overRen = inList && contains(ren, mouseX, mouseY);
            boolean overDel = inList && contains(del, mouseX, mouseY);
            int rc = overRen ? ACCENT_HOVER : (over ? TEXT_DIM : TEXT_FAINT);
            // Pencil: a short diagonal with a tip.
            for (int k = 0; k < 6; k++) {
                g.fill(ren[0] + 3 + k, ren[1] + 9 - k, ren[0] + 5 + k, ren[1] + 10 - k, rc);
            }
            g.fill(ren[0] + 2, ren[1] + 10, ren[0] + 4, ren[1] + 11, rc);
            int dc = overDel ? DANGER_HOVER : (over ? DANGER : TEXT_FAINT);
            for (int k = 0; k < 6; k++) {
                g.fill(del[0] + 3 + k, del[1] + 3 + k, del[0] + 4 + k, del[1] + 4 + k, dc);
                g.fill(del[0] + 8 - k, del[1] + 3 + k, del[0] + 9 - k, del[1] + 4 + k, dc);
            }
            if (overRen) {
                tooltipText = "Rename " + preset.name;
            } else if (overDel) {
                tooltipText = "Delete " + preset.name;
            } else if (over) {
                tooltipText = isActive ? (modified ? "Current preset (changed since it was saved)" : "Current preset")
                    : "Switch to " + preset.name;
            }
        }
        g.disableScissor();
        if (presets.isEmpty()) {
            textNS(g, "No presets yet. Click Save as New.", list[0] + 4, list[1] + 6, TEXT_FAINT);
        }
        String count = presets.size() == 1 ? "1 preset" : presets.size() + " presets";
        textNS(g, count, presetsBounds()[0] + 12, presetsBounds()[1] + presetsBounds()[3] - 21, TEXT_FAINT);
    }

    private int[] presetDeleteBounds(int[] row) {
        return new int[]{row[0] + row[2] - 18, row[1] + 3, 12, 12};
    }

    private int[] presetRenameBounds(int[] row) {
        return new int[]{row[0] + row[2] - 34, row[1] + 3, 12, 12};
    }

    private boolean presetsClick(double mx, double my) {
        String[] labels = presetButtonLabels();
        for (int i = 0; i < labels.length; i++) {
            if (contains(presetButton(i, labels[i]), mx, my)) {
                playClick();
                presetAction(labels[i]);
                return true;
            }
        }
        if (presetMode == PresetMode.LIST) {
            int[] list = presetListBounds();
            if (contains(list, mx, my)) {
                List<PresetManager.Preset> presets = PresetManager.presets();
                int index = (int) Math.floor((my - list[1] + presetScroll) / PRESET_ROW_H);
                if (index >= 0 && index < presets.size()) {
                    PresetManager.Preset preset = presets.get(index);
                    int[] row = {list[0], list[1] + index * PRESET_ROW_H - Math.round(presetScroll), list[2], PRESET_ROW_H - 2};
                    playClick();
                    if (contains(presetDeleteBounds(row), mx, my)) {
                        setPresetMode(PresetMode.CONFIRM_DELETE, preset.name);
                    } else if (contains(presetRenameBounds(row), mx, my)) {
                        setPresetMode(PresetMode.NAME_RENAME, preset.name);
                    } else {
                        requestSwitch(preset.name);
                    }
                }
                return true;
            }
            if (!contains(presetsBounds(), mx, my)) {
                // Clicking outside the list closes it.
                closePresets();
                return true;
            }
        }
        return false;
    }

    private boolean presetsKey(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            presetBack();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            String[] labels = presetButtonLabels();
            if (presetMode != PresetMode.LIST) {
                presetAction(labels[0]);
            }
            return true;
        }
        return super.keyPressed(input);
    }

    // Esc and Cancel: back to the list, or close when there is nothing to go back to.
    private void presetBack() {
        if (presetMode == PresetMode.LIST || PresetManager.presets().isEmpty()) {
            closePresets();
        } else {
            setPresetMode(PresetMode.LIST, "");
        }
    }

    private void presetAction(String label) {
        switch (label) {
            case "Close", "Cancel" -> presetBack();
            case "Save as New" -> setPresetMode(PresetMode.NAME_NEW, "");
            case "Update" -> {
                String name = activePresetName();
                if (!name.isEmpty()) {
                    PresetManager.put(name, working);
                }
            }
            case "Save" -> {
                if (presetField == null) {
                    return;
                }
                String name = PresetManager.cleanName(presetField.getText());
                String problem = PresetManager.nameProblem(name, presetMode == PresetMode.NAME_RENAME ? presetTarget : null);
                if (problem != null) {
                    presetError = problem;
                    return;
                }
                if (presetMode == PresetMode.NAME_RENAME) {
                    boolean wasActive = presetTarget.equalsIgnoreCase(activePresetName());
                    PresetManager.rename(presetTarget, name);
                    if (wasActive) {
                        activePreset = name;
                    }
                    setPresetMode(PresetMode.LIST, "");
                } else {
                    PresetManager.put(name, working);
                    activePreset = name;
                    closePresets();
                }
            }
            case "Switch" -> applyPreset(presetTarget);
            case "Delete" -> {
                if (presetTarget.equalsIgnoreCase(activePresetName())) {
                    activePreset = "";
                }
                PresetManager.delete(presetTarget);
                if (PresetManager.presets().isEmpty()) {
                    closePresets();
                } else {
                    setPresetMode(PresetMode.LIST, "");
                }
            }
            default -> {
            }
        }
    }

    // Switching away from settings that are not saved in any preset asks first.
    private void requestSwitch(String name) {
        PresetManager.Preset target = PresetManager.find(name);
        if (target == null) {
            return;
        }
        if (target.name.equalsIgnoreCase(activePresetName()) && !presetModified()) {
            closePresets();
            return;
        }
        boolean savedSomewhere = false;
        for (PresetManager.Preset preset : PresetManager.presets()) {
            if (PresetManager.same(working, preset.settings)) {
                savedSomewhere = true;
                break;
            }
        }
        if (savedSomewhere) {
            applyPreset(target.name);
        } else {
            setPresetMode(PresetMode.CONFIRM_SWITCH, target.name);
        }
    }

    // Loads a preset into the screen. Like every other change, it is kept when you press Save.
    private void applyPreset(String name) {
        PresetManager.Preset preset = PresetManager.find(name);
        if (preset == null) {
            setPresetMode(PresetMode.LIST, "");
            return;
        }
        working.copyFrom(preset.settings);
        working.normalize();
        rainbowNames.clear();
        for (String player : TeamNames.split(working.rainbowSpecificPlayers)) {
            TeamNames.add(rainbowNames, player);
        }
        activePreset = preset.name;
        closePresets();
        rebuildRows();
    }


    // ===== Helpers =====

    private float animate(String key, boolean active) {
        float current = anim.getOrDefault(key, active ? 1.0f : 0.0f);
        float target = active ? 1.0f : 0.0f;
        float next = current + (target - current) * (1.0f - (float) Math.exp(-22.0 * frameDt));
        if (Math.abs(target - next) < 0.003f) {
            next = target;
        }
        anim.put(key, next);
        return next;
    }

    private static boolean contains(int[] bounds, double mx, double my) {
        return mx >= bounds[0] && mx <= bounds[0] + bounds[2] && my >= bounds[1] && my <= bounds[1] + bounds[3];
    }

    private void textNS(DrawContext g, String text, int x, int y, int color) {
        g.drawText(this.textRenderer, text, x, y, color, false);
    }

    private void centeredNS(DrawContext g, String text, int centerX, int y, int color) {
        g.drawText(this.textRenderer, text, centerX - this.textRenderer.getWidth(text) / 2, y, color, false);
    }

    private void pillFill(DrawContext g, int x, int y, int w, int h, int color) {
        if (w < 3 || h < 3) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    // Rounded rectangle with a real corner radius (pillFill only trims one pixel).
    private void roundedFill(DrawContext g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int dy = 0; dy < h; dy++) {
            int fromEdge = Math.min(dy, h - 1 - dy);
            int inset = 0;
            if (fromEdge < r) {
                double d = r - fromEdge - 0.5;
                inset = (int) Math.round(r - Math.sqrt(r * r - d * d));
            }
            g.fill(x + inset, y + dy, x + w - inset, y + dy + 1, color);
        }
    }

    private static int rainbowColor() {
        float hue = (System.currentTimeMillis() % 3000L) / 3000.0f;
        return 0xFF000000 | MathHelper.hsvToRgb(hue, 0.75f, 1.0f);
    }

    private static int blend(int from, int to, float t) {
        t = MathHelper.clamp(t, 0.0f, 1.0f);
        int a = (int) (((from >>> 24) & 0xFF) + ((((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t));
        int r = (int) (((from >>> 16) & 0xFF) + ((((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t));
        int gr = (int) (((from >>> 8) & 0xFF) + ((((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t));
        int b = (int) ((from & 0xFF) + (((to & 0xFF) - (from & 0xFF)) * t));
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    private String trimmedDesc(String desc, int maxWidth) {
        if (this.textRenderer.getWidth(desc) <= maxWidth) {
            return desc;
        }
        return this.textRenderer.trimToWidth(desc, Math.max(0, maxWidth - this.textRenderer.getWidth("..."))) + "...";
    }

    // ===== Row types =====

    private abstract class Row {
        final String label;
        final String desc;

        Row(String label, String desc) {
            this.label = label;
            this.desc = desc;
        }

        int height() {
            return 30;
        }

        int descMaxWidth(int w) {
            return w - 20;
        }

        int labelRestY() {
            return (height() - 8) / 2;
        }

        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            pillFill(g, x, y, w, height(), blend(CARD, CARD_HOVER, hover));

            float labelShift = (6.0f - labelRestY()) * hover;
            String labelShown = trimmedDesc(label, descMaxWidth(w));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(0.0f, labelShift);
            g.drawTextWithShadow(textRenderer, labelShown, x + 10, y + labelRestY(), TEXT_MAIN);
            g.getMatrices().popMatrix();

            if (hover > 0.05f) {
                String shown = trimmedDesc(desc, descMaxWidth(w));
                int alpha = Math.min(255, Math.round(hover * 255.0f));
                int descColor = (alpha << 24) | (TEXT_DIM & 0x00FFFFFF);
                g.getMatrices().pushMatrix();
                g.getMatrices().translate(0.0f, (1.0f - hover) * 3.0f);
                g.drawText(textRenderer, shown, x + 10, y + 17, descColor, false);
                g.getMatrices().popMatrix();
                if (hovered && (!shown.equals(desc) || !labelShown.equals(label))) {
                    tooltipText = label + ": " + desc;
                }
            }
            renderControls(g, x, y, w, mouseX, mouseY, hovered);
        }

        abstract void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered);

        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            return false;
        }

        void applyDrag(double mx, int contentX, int contentW) {
        }
    }

    private class ToggleRow extends Row {
        final Supplier<Boolean> get;
        final Consumer<Boolean> set;

        ToggleRow(String label, String desc, Supplier<Boolean> get, Consumer<Boolean> set) {
            super(label, desc);
            this.get = get;
            this.set = set;
        }

        @Override
        int descMaxWidth(int w) {
            return w - 52;
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
            boolean on = get.get();
            float p = animate("toggle:" + label, on);
            int px = x + w - 32;
            int py = y + 9;
            pillFill(g, px, py, 22, 12, blend(TRACK_OFF, ACCENT, p));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(p * 10.0f, 0.0f);
            pillFill(g, px + 2, py + 2, 8, 8, KNOB);
            g.getMatrices().popMatrix();
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            playClick();
            set.accept(!get.get());
            return true;
        }
    }

    private class SliderRow extends Row {
        final float min;
        final float max;
        final float step;
        final boolean integer;
        final Supplier<Float> get;
        final Consumer<Float> set;

        SliderRow(String label, String desc, float min, float max, float step, boolean integer,
                  Supplier<Float> get, Consumer<Float> set) {
            super(label, desc);
            this.min = min;
            this.max = max;
            this.step = step;
            this.integer = integer;
            this.get = get;
            this.set = set;
        }

        @Override
        int height() {
            return 38;
        }

        @Override
        int descMaxWidth(int w) {
            return w - 64;
        }

        int trackX(int x) {
            return x + 10;
        }

        int trackW(int w) {
            return w - 20 - 44;
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
            boolean dragging = draggedRow == this;
            int tx = trackX(x);
            int tw = trackW(w);
            int ty = y + 27;
            float value = MathHelper.clamp(get.get(), min, max);
            float t = (value - min) / (max - min);

            pillFill(g, tx, ty, tw, 4, TRACK_OFF);
            int fillW = Math.round(t * tw);
            if (fillW > 1) {
                pillFill(g, tx, ty, fillW, 4, dragging ? ACCENT_HOVER : ACCENT);
            }
            int kx = tx + Math.round(t * (tw - 8));
            pillFill(g, kx - 1, ty - 3, 10, 10, blend(PANEL_BG, CARD, 1.0f));
            pillFill(g, kx, ty - 2, 8, 8, dragging ? ACCENT_HOVER : KNOB);

            String text = integer
                ? Integer.toString(Math.round(value))
                : String.format(Locale.ROOT, "%.2f", value);
            int textX = x + w - 10 - textRenderer.getWidth(text);
            textNS(g, text, textX, ty - 2, dragging ? TEXT_MAIN : TEXT_DIM);
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            int tx = trackX(x);
            int tw = trackW(w);
            if (my >= y + 19 && mx >= tx - 5 && mx <= tx + tw + 5) {
                draggedRow = this;
                applyDrag(mx, x, w);
                return true;
            }
            return false;
        }

        @Override
        void applyDrag(double mx, int contentX, int contentW) {
            int tx = trackX(contentX);
            int tw = trackW(contentW);
            float t = MathHelper.clamp((float) ((mx - tx - 4) / (tw - 8)), 0.0f, 1.0f);
            float value = min + t * (max - min);
            value = Math.round(value / step) * step;
            set.accept(MathHelper.clamp(value, min, max));
        }
    }

    private class DualSliderRow extends Row {
        final Supplier<Integer> blocksGet;
        final Consumer<Integer> blocksSet;
        final Supplier<Float> widthGet;
        final Consumer<Float> widthSet;
        int dragChannel;

        DualSliderRow(String label, String desc,
                      Supplier<Integer> blocksGet, Consumer<Integer> blocksSet,
                      Supplier<Float> widthGet, Consumer<Float> widthSet) {
            super(label, desc);
            this.blocksGet = blocksGet;
            this.blocksSet = blocksSet;
            this.widthGet = widthGet;
            this.widthSet = widthSet;
        }

        @Override
        int height() {
            return 56;
        }

        @Override
        int labelRestY() {
            return 13;
        }

        int halfW(int w) {
            return (w - 20 - 10) / 2;
        }

        int trackX(int x, int w, int channel) {
            return channel == 0 ? x + 10 : x + 10 + halfW(w) + 10;
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
            for (int channel = 0; channel < 2; channel++) {
                boolean dragging = draggedRow == this && dragChannel == channel;
                int tx = trackX(x, w, channel);
                int tw = halfW(w);
                int ty = y + 44;
                float t = channel == 0
                    ? (MathHelper.clamp(blocksGet.get(), 1, 300) - 1) / 299.0f
                    : (MathHelper.clamp(widthGet.get(), 0.1f, 20.0f) - 0.1f) / 19.9f;

                String caption = channel == 0 ? "Blocks" : "Width";
                textNS(g, caption, tx, y + 31, TEXT_FAINT);
                String valueText = channel == 0
                    ? Integer.toString(blocksGet.get())
                    : String.format(Locale.ROOT, "%.2f", widthGet.get());
                textNS(g, valueText, tx + tw - textRenderer.getWidth(valueText), y + 31, dragging ? TEXT_MAIN : TEXT_DIM);

                pillFill(g, tx, ty, tw, 4, TRACK_OFF);
                int fillW = Math.round(t * tw);
                if (fillW > 1) {
                    pillFill(g, tx, ty, fillW, 4, dragging ? ACCENT_HOVER : ACCENT);
                }
                int kx = tx + Math.round(t * (tw - 8));
                pillFill(g, kx - 1, ty - 3, 10, 10, blend(PANEL_BG, CARD, 1.0f));
                pillFill(g, kx, ty - 2, 8, 8, dragging ? ACCENT_HOVER : KNOB);
            }
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            if (my < y + 36) {
                return false;
            }
            for (int channel = 0; channel < 2; channel++) {
                int tx = trackX(x, w, channel);
                int tw = halfW(w);
                if (mx >= tx - 5 && mx <= tx + tw + 5) {
                    draggedRow = this;
                    dragChannel = channel;
                    applyDrag(mx, x, w);
                    return true;
                }
            }
            return false;
        }

        @Override
        void applyDrag(double mx, int contentX, int contentW) {
            int tx = trackX(contentX, contentW, dragChannel);
            int tw = halfW(contentW);
            float t = MathHelper.clamp((float) ((mx - tx - 4) / (tw - 8)), 0.0f, 1.0f);
            if (dragChannel == 0) {
                blocksSet.accept(MathHelper.clamp(Math.round(1 + t * 299.0f), 1, 300));
            } else {
                float value = 0.1f + t * 19.9f;
                value = Math.round(value / 0.05f) * 0.05f;
                widthSet.accept(MathHelper.clamp(value, 0.1f, 20.0f));
            }
        }
    }

    private class ColorRow extends Row {
        final Supplier<Integer> colorGet;
        final Consumer<Integer> colorSet;
        final Supplier<Boolean> rainbowGet;
        final Consumer<Boolean> rainbowSet;

        ColorRow(String label, String desc,
                 Supplier<Integer> colorGet, Consumer<Integer> colorSet,
                 Supplier<Boolean> rainbowGet, Consumer<Boolean> rainbowSet) {
            super(label, desc);
            this.colorGet = colorGet;
            this.colorSet = colorSet;
            this.rainbowGet = rainbowGet;
            this.rainbowSet = rainbowSet;
        }

        @Override
        int descMaxWidth(int w) {
            return w - 142;
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
            boolean rainbow = rainbowGet.get();
            int swX = x + w - 26;
            int swY = y + 7;
            int swatchColor = rainbow ? rainbowColor() : (0xFF000000 | (colorGet.get() & 0xFFFFFF));
            pillFill(g, swX, swY, 16, 16, swatchColor);
            g.drawStrokedRectangle(swX, swY, 16, 16, 0x38FFFFFF);

            float p = animate("rainbow:" + label, rainbow);
            int pillX = swX - 32;
            int pillY = y + 9;
            pillFill(g, pillX, pillY, 22, 12, blend(TRACK_OFF, rainbowColor(), p));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(p * 10.0f, 0.0f);
            pillFill(g, pillX + 2, pillY + 2, 8, 8, KNOB);
            g.getMatrices().popMatrix();

            String hex = rainbow ? "RAINBOW" : String.format(Locale.ROOT, "#%06X", colorGet.get() & 0xFFFFFF);
            int hexColor = rainbow ? rainbowColor() : TEXT_DIM;
            textNS(g, hex, pillX - 8 - textRenderer.getWidth(hex), y + 11, hexColor);

            if (mouseX >= pillX - 2 && mouseX <= pillX + 24 && mouseY >= y + 6 && mouseY <= y + 24 && hovered) {
                tooltipText = "Rainbow cycle for this color";
            }
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            int swX = x + w - 26;
            int pillX = swX - 32;
            if (mx >= pillX - 2 && mx <= pillX + 24) {
                playClick();
                rainbowSet.accept(!rainbowGet.get());
                return true;
            }
            playClick();
            client.setScreen(new ColorPickerScreen(CustomConfigScreen.this, Text.literal(label),
                colorGet.get(), colorSet::accept));
            return true;
        }
    }

    private class ActionRow extends Row {
        final String buttonLabel;
        final Runnable action;

        ActionRow(String label, String desc, String buttonLabel, Runnable action) {
            super(label, desc);
            this.buttonLabel = buttonLabel;
            this.action = action;
        }

        @Override
        int descMaxWidth(int w) {
            return w - 70;
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
            int bw = textRenderer.getWidth(buttonLabel) + 16;
            int bx = x + w - bw - 8;
            int by = y + 7;
            float hover = animate("action:" + label, hovered);
            pillFill(g, bx, by, bw, 16, blend(TRACK_OFF, ACCENT, hover));
            centeredNS(g, buttonLabel, bx + bw / 2, by + 4, blend(TEXT_MAIN, ON_ACCENT, hover));
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            playClick();
            action.run();
            return true;
        }
    }

    // ===== Players tab rows =====

    // The Players tab home: one rounded tile per feature. Only Team Color for now.
    // The Players tab home: one rounded card per feature, each with an "i" description.
    private class TileRow extends Row {
        static final int TILE = 90;
        static final int GAP = 8;
        final SubPage[] tiles = {SubPage.TEAM, SubPage.RAINBOW};

        TileRow() {
            super("Players", "");
        }

        int perLine(int w) {
            return Math.max(1, (w + GAP) / (TILE + GAP));
        }

        @Override
        int height() {
            // Height is fixed per frame by the last known width; two lines only on very narrow windows.
            int lines = (tiles.length + perLine(contentW()) - 1) / perLine(contentW());
            return lines * (TILE + GAP);
        }

        int[] tileBounds(int x, int y, int w, int index) {
            int per = perLine(w);
            return new int[]{x + 1 + (index % per) * (TILE + GAP), y + 2 + (index / per) * (TILE + GAP), TILE, TILE};
        }

        int[] infoBounds(int[] t) {
            return new int[]{t[0] + TILE - 15, t[1] + 5, 10, 10};
        }

        String title(SubPage tile) {
            return tile == SubPage.RAINBOW ? "Rainbow Players" : "Team Color";
        }

        String info(SubPage tile) {
            return tile == SubPage.RAINBOW ? RAINBOW_PLAYERS_INFO : TEAM_COLOR_INFO;
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            for (int i = 0; i < tiles.length; i++) {
                SubPage tile = tiles[i];
                int[] t = tileBounds(x, y, w, i);
                boolean overTile = contains(t, mouseX, mouseY);
                float h = animate("tile:" + tile, overTile);
                roundedFill(g, t[0] - 1, t[1] - 1, TILE + 2, TILE + 2, 7, blend(HAIRLINE, ACCENT, h));
                roundedFill(g, t[0], t[1], TILE, TILE, 6, blend(CARD, CARD_HOVER, h));

                if (tile == SubPage.RAINBOW) {
                    renderRainbowIcon(g, t[0] + TILE / 2 - 11, t[1] + 22);
                } else {
                    int iconColor = working.rainbowTeam ? rainbowColor() : (0xFF000000 | (working.teamColor & 0xFFFFFF));
                    renderShieldIcon(g, t[0] + TILE / 2 - 9, t[1] + 19, iconColor);
                }
                centeredNS(g, title(tile), t[0] + TILE / 2, t[1] + TILE - 19, TEXT_MAIN);

                int[] infoBox = infoBounds(t);
                boolean overInfo = contains(infoBox, mouseX, mouseY);
                float ih = animate("tile:" + tile + ":info", overInfo);
                roundedFill(g, infoBox[0], infoBox[1], infoBox[2], infoBox[3], 5, blend(TRACK_OFF, ACCENT, ih));
                int glyph = blend(TEXT_MAIN, ON_ACCENT, ih);
                g.fill(infoBox[0] + 4, infoBox[1] + 2, infoBox[0] + 6, infoBox[1] + 3, glyph);
                g.fill(infoBox[0] + 4, infoBox[1] + 4, infoBox[0] + 6, infoBox[1] + 8, glyph);

                if (overInfo) {
                    // Minecraft tooltips leave a gap under the first line, so make that line a title.
                    tooltipLines = new ArrayList<>();
                    tooltipLines.add(Text.literal(title(tile)).asOrderedText());
                    tooltipLines.addAll(textRenderer.wrapLines(Text.literal(info(tile)), 220));
                } else if (overTile) {
                    tooltipText = "Open " + title(tile) + " settings";
                }
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            for (int i = 0; i < tiles.length; i++) {
                if (contains(tileBounds(x, y, w, i), mx, my)) {
                    playClick();
                    openPage(tiles[i]);
                    return true;
                }
            }
            return false;
        }
    }

    // 22x12 rainbow arch: red outside to purple inside.
    private void renderRainbowIcon(DrawContext g, int x, int y) {
        int[] bands = {0xFFFF6B6B, 0xFFFFB86B, 0xFFFFE66B, 0xFF6BFF8A, 0xFF6BA8FF, 0xFFB98BFF};
        double cx = 11.0;
        double cy = 12.0;
        for (int py = 0; py < 12; py++) {
            for (int px = 0; px < 22; px++) {
                double d = Math.sqrt((px + 0.5 - cx) * (px + 0.5 - cx) + (py + 0.5 - cy) * (py + 0.5 - cy));
                int band = (int) (11.5 - d);
                if (band >= 0 && band < bands.length) {
                    g.fill(x + px, y + py, x + px + 1, y + py + 1, bands[band]);
                }
            }
        }
    }

    // 18x20 shield in the team color with a player cut out of it.
    private void renderShieldIcon(DrawContext g, int x, int y, int color) {
        int[][] shape = {
            {2, 16}, {1, 17}, {0, 18}, {0, 18}, {0, 18}, {0, 18}, {0, 18}, {0, 18}, {0, 18}, {0, 18},
            {0, 18}, {1, 17}, {1, 17}, {2, 16}, {3, 15}, {4, 14}, {5, 13}, {6, 12}, {7, 11}, {8, 10}
        };
        for (int i = 0; i < shape.length; i++) {
            g.fill(x + shape[i][0], y + i, x + shape[i][1], y + i + 1, color);
        }
        int cut = 0xCC0B0F16;
        g.fill(x + 7, y + 3, x + 11, y + 7, cut);
        g.fill(x + 5, y + 8, x + 13, y + 13, cut);
        g.fill(x + 6, y + 13, x + 12, y + 14, cut);
    }

    private class SectionRow extends Row {
        final boolean addButton;

        SectionRow(String title, boolean addButton) {
            super(title, "");
            this.addButton = addButton;
        }

        @Override
        int height() {
            return 22;
        }

        int[] plusBounds(int x, int y, int w) {
            return new int[]{x + w - 20, y + 5, 18, 15};
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            g.drawTextWithShadow(textRenderer, label, x + 2, y + 9, TEXT_MAIN);
            int lineX = x + 8 + textRenderer.getWidth(label);
            int lineRight = addButton ? x + w - 26 : x + w;
            if (lineRight > lineX) {
                g.fill(lineX, y + 13, lineRight, y + 14, HAIRLINE);
            }
            if (addButton) {
                int[] b = plusBounds(x, y, w);
                boolean over = contains(b, mouseX, mouseY);
                float h = animate("plus:" + label, over);
                pillFill(g, b[0], b[1], b[2], b[3], blend(TRACK_OFF, ACCENT, h));
                int c = blend(TEXT_MAIN, ON_ACCENT, h);
                int cx = b[0] + b[2] / 2;
                int cy = b[1] + b[3] / 2;
                g.fill(cx - 3, cy, cx + 4, cy + 1, c);
                g.fill(cx, cy - 3, cx + 1, cy + 4, c);
                if (over) {
                    tooltipText = "Add players";
                }
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            if (addButton && contains(plusBounds(x, y, w), mx, my)) {
                playClick();
                openAddPopup();
                return true;
            }
            return false;
        }
    }

    private class NameRow extends Row {
        final List<String> list;

        NameRow(String name, List<String> list) {
            super(name, "");
            this.list = list;
        }

        @Override
        int height() {
            return 24;
        }

        int[] removeBounds(int x, int y, int w) {
            return new int[]{x + w - 22, y + 4, 16, 16};
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            // Fix the capitalisation as soon as the real spelling is known (e.g. "officialx" -> "OfficialX").
            String proper = properName(label);
            if (!proper.equals(label) && TeamNames.rename(list, label, proper)) {
                if (list == rainbowNames) {
                    syncRainbowNames();
                }
                rowsDirty = true;
            }
            pillFill(g, x, y, w, height(), blend(CARD, CARD_HOVER, hover));
            PlayerSkinDrawer.draw(g, skinFor(label), x + 6, y + 4, 16);
            g.drawTextWithShadow(textRenderer, label, x + 28, y + 8, TEXT_MAIN);

            int[] b = removeBounds(x, y, w);
            if (isOnline(label)) {
                String online = "Online";
                int ox = b[0] - 8 - textRenderer.getWidth(online);
                g.fill(ox - 7, y + 10, ox - 3, y + 14, ONLINE);
                textNS(g, online, ox, y + 8, TEXT_DIM);
            }

            boolean over = contains(b, mouseX, mouseY);
            float h = animate("remove:" + label, over);
            if (h > 0.02f) {
                pillFill(g, b[0], b[1], b[2], b[3], blend(CARD_HOVER, 0xFF3A2228, h));
            }
            int c = over ? DANGER_HOVER : (hovered ? DANGER : TEXT_FAINT);
            for (int i = 0; i < 7; i++) {
                g.fill(b[0] + 4 + i, b[1] + 4 + i, b[0] + 5 + i, b[1] + 5 + i, c);
                g.fill(b[0] + 10 - i, b[1] + 4 + i, b[0] + 11 - i, b[1] + 5 + i, c);
            }
            if (over) {
                tooltipText = "Remove " + label;
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            if (contains(removeBounds(x, y, w), mx, my)) {
                playClick();
                TeamNames.remove(list, label);
                if (list == rainbowNames) {
                    syncRainbowNames();
                }
                rebuildRows();
                return true;
            }
            return false;
        }
    }

    private class CommandRow extends Row {
        final String command;

        CommandRow(String meaning, String command) {
            super(meaning, "");
            this.command = command;
        }

        @Override
        int height() {
            return 20;
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            pillFill(g, x, y, w, height(), blend(PANEL_BG, CARD, 0.5f + hover * 0.5f));
            textNS(g, label + ":", x + 10, y + 6, TEXT_DIM);
            // Commands line up in one column, right after the widest label.
            int labelColumn = 0;
            for (String meaning : new String[]{"Add a player:", "Remove a player:", "Show your team:", "Remove everyone:"}) {
                labelColumn = Math.max(labelColumn, textRenderer.getWidth(meaning));
            }
            int commandX = x + 10 + labelColumn + 10;
            textNS(g, trimmedDesc(command, x + w - 8 - commandX), commandX, y + 6, blend(ACCENT, ACCENT_HOVER, hover));
            if (hovered) {
                tooltipText = "Click to copy";
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            playClick();
            // "/hbteam add <player>" copies as "/hbteam add " so you can type the name right after pasting.
            client.keyboard.setClipboard(command.replace("<player>", ""));
            return true;
        }
    }

    // ===== Hitboxes tab rows =====

    // The color a section's hitboxes get, for the little dots and swatches.
    private int sectionDisplayColor(HitboxSection section) {
        if (section == HitboxSection.PROJECTILES) {
            return working.rainbowProjectiles ? rainbowColor() : (0xFF000000 | working.projectilesColor);
        }
        int color = working.sectionColor(section);
        if (color == ModConfig.SAME_AS_MAIN) {
            return working.rainbowMain ? rainbowColor() : (0xFF000000 | working.hitboxMainColor);
        }
        return 0xFF000000 | color;
    }

    // Section title with a bigger font, its on/off switch, a reset button and a color swatch.
    // section == null is the Special section (no switch, no color).
    private class HitboxSectionRow extends Row {
        final HitboxSection section;

        HitboxSectionRow(HitboxSection section) {
            super(section == null ? "Special" : section.title,
                section == null ? "Quick filters for common setups" : section.subtitle);
            this.section = section;
        }

        @Override
        int height() {
            return 26;
        }

        boolean on() {
            return section == null || working.isSectionShown(section);
        }

        int[] switchBounds(int x, int y, int w) {
            return new int[]{x + w - 32, y + 8, 22, 12};
        }

        int[] resetIconBounds(int x, int y, int w) {
            return new int[]{x + w - (section == null ? 26 : 54), y + 7, 14, 14};
        }

        int[] swatchBounds(int x, int y, int w) {
            return new int[]{x + w - 74, y + 7, 14, 14};
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            float onAnim = animate("section-on:" + label, on());
            int titleColor = blend(TEXT_FAINT, TEXT_MAIN, onAnim);

            g.getMatrices().pushMatrix();
            g.getMatrices().translate(x + 2, y + 9);
            g.getMatrices().scale(1.25f, 1.25f);
            g.drawTextWithShadow(textRenderer, label, 0, 0, titleColor);
            g.getMatrices().popMatrix();
            int titleRight = x + 2 + Math.round(textRenderer.getWidth(label) * 1.25f);

            String count;
            if (section == null) {
                count = "";
            } else if (!on()) {
                count = "Off";
            } else {
                int total = 0;
                int shown = 0;
                for (EntityFilter.Entry entry : EntityFilter.entries()) {
                    if (entry.section() == section) {
                        total++;
                        if (working.isEntityShown(entry.id())) {
                            shown++;
                        }
                    }
                }
                count = shown + "/" + total;
            }
            if (!count.isEmpty()) {
                textNS(g, count, titleRight + 6, y + 11, on() ? TEXT_FAINT : DANGER);
            }

            int lineX = titleRight + 6 + (count.isEmpty() ? 0 : textRenderer.getWidth(count) + 6);
            int lineRight = (section == null ? resetIconBounds(x, y, w)[0] : swatchBounds(x, y, w)[0]) - 6;
            if (lineRight > lineX) {
                g.fill(lineX, y + 14, lineRight, y + 15, HAIRLINE);
            }

            // Reset button: a round arrow.
            int[] r = resetIconBounds(x, y, w);
            boolean overReset = contains(r, mouseX, mouseY);
            float rh = animate("section-reset:" + label, overReset);
            if (rh > 0.02f) {
                pillFill(g, r[0], r[1], r[2], r[3], blend(PANEL_BG, CARD_HOVER, rh));
            }
            renderResetIcon(g, r[0] + 3, r[1] + 3, blend(TEXT_FAINT, DANGER_HOVER, rh));
            if (overReset) {
                tooltipText = section == null ? "Reset the Special toggles"
                    : "Reset " + label + ": switch on, default color and every toggle in it";
            }

            if (section != null) {
                int[] s = swatchBounds(x, y, w);
                boolean overSwatch = contains(s, mouseX, mouseY);
                int swatch = sectionDisplayColor(section);
                if (!on()) {
                    swatch = blend(swatch, PANEL_BG, 0.55f);
                }
                pillFill(g, s[0], s[1], s[2], s[3], swatch);
                g.drawStrokedRectangle(s[0], s[1], s[2], s[3], overSwatch ? ACCENT : 0x38FFFFFF);
                boolean sameAsMain = section != HitboxSection.PROJECTILES && working.sectionColor(section) == ModConfig.SAME_AS_MAIN;
                if (sameAsMain) {
                    // A small "=" marks "same as the main color".
                    int mark = (swatch & 0x00FFFFFF) > 0x00A0A0A0 ? 0xAA000000 : 0xAAFFFFFF;
                    g.fill(s[0] + 4, s[1] + 5, s[0] + 10, s[1] + 6, mark);
                    g.fill(s[0] + 4, s[1] + 8, s[0] + 10, s[1] + 9, mark);
                }
                if (overSwatch) {
                    if (section == HitboxSection.PROJECTILES) {
                        tooltipText = "Projectiles color (same as in the Colors tab). Click to change.";
                    } else if (sameAsMain) {
                        tooltipText = "Uses the main hitbox color. Click to give " + label + " their own color.";
                    } else {
                        tooltipText = label + " color. Click to change, or reset the section to use the main color.";
                    }
                }

                int[] sw = switchBounds(x, y, w);
                float p = animate("section-switch:" + label, on());
                pillFill(g, sw[0], sw[1], sw[2], sw[3], blend(TRACK_OFF, ACCENT, p));
                g.getMatrices().pushMatrix();
                g.getMatrices().translate(p * 10.0f, 0.0f);
                pillFill(g, sw[0] + 2, sw[1] + 2, 8, 8, KNOB);
                g.getMatrices().popMatrix();
                if (contains(new int[]{sw[0] - 2, sw[1] - 3, sw[2] + 4, sw[3] + 6}, mouseX, mouseY)) {
                    tooltipText = on() ? "Turn off every " + label + " hitbox" : "Turn " + label + " hitboxes back on";
                }
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            if (contains(resetIconBounds(x, y, w), mx, my)) {
                playClick();
                if (section == null) {
                    working.resetSpecial();
                } else {
                    working.resetSection(section, EntityFilter.idsIn(section));
                }
                return true;
            }
            if (section == null) {
                return false;
            }
            int[] sw = switchBounds(x, y, w);
            if (contains(new int[]{sw[0] - 2, sw[1] - 3, sw[2] + 4, sw[3] + 6}, mx, my)) {
                playClick();
                working.setSectionShown(section, !working.isSectionShown(section));
                return true;
            }
            if (contains(swatchBounds(x, y, w), mx, my)) {
                playClick();
                int start = sectionDisplayColor(section) & 0xFFFFFF;
                HitboxSection target = section;
                client.setScreen(new ColorPickerScreen(CustomConfigScreen.this, Text.literal(label + " Color"),
                    start, color -> working.setSectionColor(target, color)));
                return true;
            }
            return false;
        }
    }

    // 9x9 round arrow for the section reset buttons.
    private void renderResetIcon(DrawContext g, int x, int y, int color) {
        String[] art = {
            "..xxx.x..",
            ".x...xx..",
            "x...xxx..",
            "x........",
            "x.......x",
            "x.......x",
            ".x.....x.",
            "..xxxxx..",
            "........."
        };
        for (int row = 0; row < art.length; row++) {
            for (int col = 0; col < art[row].length(); col++) {
                if (art[row].charAt(col) == 'x') {
                    g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                }
            }
        }
    }

    // One entity type with its on/off toggle. Greyed out while its section is off; the choice is kept.
    private class EntityRow extends Row {
        final EntityFilter.Entry entry;

        EntityRow(EntityFilter.Entry entry) {
            super(entry.name(), entry.id());
            this.entry = entry;
        }

        @Override
        int height() {
            return 20;
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            boolean sectionOn = working.isSectionShown(entry.section());
            float onAnim = animate("section-on:" + entry.section().title, sectionOn);
            float dim = 0.6f * (1.0f - onAnim);

            pillFill(g, x, y, w, height(), blend(blend(CARD, CARD_HOVER, hover), PANEL_BG, dim));
            g.fill(x + 7, y + 8, x + 11, y + 12, blend(sectionDisplayColor(entry.section()), PANEL_BG, dim));

            int nameColor = blend(TEXT_MAIN, TEXT_FAINT, 1.0f - onAnim);
            int maxName = w - 60;
            String name = trimmedDesc(label, maxName);
            g.drawText(textRenderer, name, x + 17, y + 6, nameColor, false);
            // Mod entities show which mod they come from.
            int colon = entry.id().indexOf(':');
            String namespace = colon > 0 ? entry.id().substring(0, colon) : "minecraft";
            if (!namespace.equals("minecraft")) {
                int tagX = x + 17 + textRenderer.getWidth(name) + 6;
                String tag = trimmedDesc(namespace, Math.max(0, x + w - 40 - tagX));
                textNS(g, tag, tagX, y + 6, blend(TEXT_FAINT, PANEL_BG, dim));
            }

            boolean shown = working.isEntityShown(entry.id());
            float p = animate("entity:" + entry.id(), shown);
            int px = x + w - 32;
            int py = y + 4;
            pillFill(g, px, py, 22, 12, blend(blend(TRACK_OFF, ACCENT, p), PANEL_BG, dim));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(p * 10.0f, 0.0f);
            pillFill(g, px + 2, py + 2, 8, 8, blend(KNOB, PANEL_BG, dim));
            g.getMatrices().popMatrix();

            if (hovered) {
                if (!sectionOn) {
                    tooltipText = entry.section().title + " is off, so this hitbox is hidden. Your choice here is kept for when you turn it back on.";
                } else if (!name.equals(label)) {
                    tooltipText = label;
                }
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }

        @Override
        boolean mouseClicked(double mx, double my, int x, int y, int w) {
            playClick();
            working.setEntityShown(entry.id(), !working.isEntityShown(entry.id()));
            return true;
        }
    }


    private class InfoRow extends Row {
        InfoRow(String text) {
            super(text, "");
        }

        // Wraps onto more lines instead of cutting the text off on small windows.
        List<OrderedText> lines() {
            return textRenderer.wrapLines(Text.literal(label), Math.max(40, contentW() - 8));
        }

        @Override
        int height() {
            return 6 + 10 * lines().size();
        }

        @Override
        void render(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered, float hover) {
            List<OrderedText> lines = lines();
            for (int i = 0; i < lines.size(); i++) {
                g.drawText(textRenderer, lines.get(i), x + 4, y + 4 + i * 10, TEXT_FAINT, false);
            }
        }

        @Override
        void renderControls(DrawContext g, int x, int y, int w, int mouseX, int mouseY, boolean hovered) {
        }
    }
}
