package itzglecni.customhitboxes.config;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public class ModConfig {
    private static final float MIN_WIDTH = 0.1f;
    private static final float MAX_WIDTH = 20.0f;
    private static final int MIN_BLOCKS = 1;
    private static final int MAX_BLOCKS = 300;
    // Bump when old settings need moving to new ones (see migrate()).
    private static final int CURRENT_VERSION = 2;
    // A section color of -1 means "use the main hitbox color".
    public static final int SAME_AS_MAIN = -1;
    public static final String FIREWORK_ID = "minecraft:firework_rocket";

    public boolean enabled = true;
    // "Players + Projectiles Only" (Hitboxes tab, Special).
    public boolean renderEntities = false;
    // "Elytra Players Only" (Hitboxes tab, Special).
    public boolean renderOnlyWhenElytraEquipped = false;
    // "Only Hostile Mobs" (Hitboxes tab, Special).
    public boolean onlyHostileMobs = false;
    // Section switches in the Hitboxes tab. renderProjectiles is the Projectiles switch.
    public boolean showPlayers = true;
    public boolean renderProjectiles = true;
    public boolean showHostileMobs = true;
    public boolean showPassiveMobs = true;
    public boolean showVehicles = true;
    public boolean showOtherEntities = true;
    // Entity ids ("minecraft:pig") whose hitbox is switched off in the Hitboxes tab.
    public List<String> hiddenEntities = new ArrayList<>();

    public boolean lookingDirection = false;
    public boolean removeDirectionArrow = true;
    public boolean foreheadLine = false;
    public boolean selfHitbox = false;
    public boolean hoverColorHitbox = true;
    public boolean hitColorHitbox = true;
    public boolean renderHitboxBox = true;
    // Old "Hide Firework Hitbox" toggle. Only read once to move it into hiddenEntities.
    public boolean noFireworkHitbox = true;
    public boolean noStuckArrows = true;
    public boolean openConfigHotkeyEnabled = true;

    public float hitboxWidth = 2.5f;
    public float nonPlayerHitboxWidth = 2.3f;
    public int distanceHitboxBlocks = 30;
    public float distanceHitboxWidth = 1.0f;
    public int disableHitboxesAfterBlocks = 300;

    public int hitboxMainColor = 0xFFFFFF;
    public boolean rainbowMain = false;

    public int hoverColor = 0x00FF00;
    public boolean rainbowHover = false;

    public int hitColor = 0xFF0000;
    public boolean rainbowHit = false;

    public int hoverColorMobs = 0xFFA500;
    public boolean rainbowHoverMobs = false;

    public int lookingDirectionColor = 0x0000FF;
    public boolean rainbowLooking = false;

    public int foreheadLineColor = 0x00FFFF;
    public boolean rainbowForehead = false;

    // Also the Projectiles section color in the Hitboxes tab.
    public int projectilesColor = 0x0000FF;
    public boolean rainbowProjectiles = false;

    // Section colors in the Hitboxes tab (SAME_AS_MAIN = main color).
    public int playersColor = SAME_AS_MAIN;
    public int hostileMobsColor = SAME_AS_MAIN;
    public int passiveMobsColor = SAME_AS_MAIN;
    public int vehiclesColor = SAME_AS_MAIN;
    public int otherEntitiesColor = SAME_AS_MAIN;

    public String rainbowSpecificPlayers = "";

    // Team Color (Players tab)
    public boolean teamColorEnabled = true;
    public int teamColor = 0x3B82F6;
    public boolean rainbowTeam = false;
    public List<String> teamPlayers = new ArrayList<>();

    // Settings saved before this number existed are 0 and get migrated once.
    public int configVersion = 0;

    // Default settings, already migrated (fireworks hidden like before).
    public static ModConfig defaults() {
        ModConfig out = new ModConfig();
        out.normalize();
        return out;
    }

    public ModConfig copy() {
        ModConfig out = new ModConfig();
        out.copyFrom(this);
        return out;
    }

    public void copyFrom(ModConfig other) {
        this.enabled = other.enabled;
        this.renderEntities = other.renderEntities;
        this.renderOnlyWhenElytraEquipped = other.renderOnlyWhenElytraEquipped;
        this.onlyHostileMobs = other.onlyHostileMobs;
        this.showPlayers = other.showPlayers;
        this.renderProjectiles = other.renderProjectiles;
        this.showHostileMobs = other.showHostileMobs;
        this.showPassiveMobs = other.showPassiveMobs;
        this.showVehicles = other.showVehicles;
        this.showOtherEntities = other.showOtherEntities;
        this.hiddenEntities = other.hiddenEntities == null ? new ArrayList<>() : new ArrayList<>(other.hiddenEntities);
        this.lookingDirection = other.lookingDirection;
        this.removeDirectionArrow = other.removeDirectionArrow;
        this.foreheadLine = other.foreheadLine;
        this.selfHitbox = other.selfHitbox;
        this.hoverColorHitbox = other.hoverColorHitbox;
        this.hitColorHitbox = other.hitColorHitbox;
        this.renderHitboxBox = other.renderHitboxBox;
        this.noFireworkHitbox = other.noFireworkHitbox;
        this.noStuckArrows = other.noStuckArrows;
        this.openConfigHotkeyEnabled = other.openConfigHotkeyEnabled;
        this.hitboxWidth = other.hitboxWidth;
        this.nonPlayerHitboxWidth = other.nonPlayerHitboxWidth;
        this.distanceHitboxBlocks = other.distanceHitboxBlocks;
        this.distanceHitboxWidth = other.distanceHitboxWidth;
        this.disableHitboxesAfterBlocks = other.disableHitboxesAfterBlocks;
        this.hitboxMainColor = other.hitboxMainColor;
        this.rainbowMain = other.rainbowMain;
        this.hoverColor = other.hoverColor;
        this.rainbowHover = other.rainbowHover;
        this.hitColor = other.hitColor;
        this.rainbowHit = other.rainbowHit;
        this.hoverColorMobs = other.hoverColorMobs;
        this.rainbowHoverMobs = other.rainbowHoverMobs;
        this.lookingDirectionColor = other.lookingDirectionColor;
        this.rainbowLooking = other.rainbowLooking;
        this.foreheadLineColor = other.foreheadLineColor;
        this.rainbowForehead = other.rainbowForehead;
        this.projectilesColor = other.projectilesColor;
        this.rainbowProjectiles = other.rainbowProjectiles;
        this.playersColor = other.playersColor;
        this.hostileMobsColor = other.hostileMobsColor;
        this.passiveMobsColor = other.passiveMobsColor;
        this.vehiclesColor = other.vehiclesColor;
        this.otherEntitiesColor = other.otherEntitiesColor;
        this.rainbowSpecificPlayers = other.rainbowSpecificPlayers;
        this.teamColorEnabled = other.teamColorEnabled;
        this.teamColor = other.teamColor;
        this.rainbowTeam = other.rainbowTeam;
        this.teamPlayers = other.teamPlayers == null ? new ArrayList<>() : new ArrayList<>(other.teamPlayers);
        this.configVersion = other.configVersion;
    }

    public void normalize() {
        migrate();
        this.hitboxWidth = clampWidth(this.hitboxWidth);
        this.nonPlayerHitboxWidth = clampWidth(this.nonPlayerHitboxWidth);
        this.distanceHitboxBlocks = clampBlocks(this.distanceHitboxBlocks);
        this.distanceHitboxWidth = clampWidth(this.distanceHitboxWidth);
        this.disableHitboxesAfterBlocks = clampBlocks(this.disableHitboxesAfterBlocks);

        if (this.rainbowSpecificPlayers == null) {
            this.rainbowSpecificPlayers = "";
        }

        // Drop blanks, invalid names and case-insensitive duplicates (keeps the first spelling).
        List<String> cleaned = new ArrayList<>();
        if (this.teamPlayers != null) {
            for (String name : this.teamPlayers) {
                TeamNames.add(cleaned, name);
            }
        }
        this.teamPlayers = cleaned;

        // Entity ids: lower case, no blanks or repeats.
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        if (this.hiddenEntities != null) {
            for (String id : this.hiddenEntities) {
                if (id != null && !id.isBlank()) {
                    ids.add(id.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        this.hiddenEntities = new ArrayList<>(ids);

        this.playersColor = cleanSectionColor(this.playersColor);
        this.hostileMobsColor = cleanSectionColor(this.hostileMobsColor);
        this.passiveMobsColor = cleanSectionColor(this.passiveMobsColor);
        this.vehiclesColor = cleanSectionColor(this.vehiclesColor);
        this.otherEntitiesColor = cleanSectionColor(this.otherEntitiesColor);
    }

    // Moves settings from older versions of the mod into their new place, once.
    private void migrate() {
        if (this.configVersion >= CURRENT_VERSION) {
            return;
        }
        if (this.hiddenEntities == null) {
            this.hiddenEntities = new ArrayList<>();
        }
        // 1.4.0: "Hide Firework Hitbox" became the Firework Rocket toggle in the Hitboxes tab.
        if (this.configVersion < 1 && this.noFireworkHitbox && !this.hiddenEntities.contains(FIREWORK_ID)) {
            this.hiddenEntities.add(FIREWORK_ID);
        }
        this.noFireworkHitbox = false;
        // 1.4.0: Rainbow Players used to only narrow down the Colors tab rainbow switches. Now the listed
        // players are always rainbow and the switches apply to everyone, so switches that were limited to
        // the list are turned off to keep everything looking the same.
        if (this.configVersion < 2 && this.rainbowSpecificPlayers != null && !this.rainbowSpecificPlayers.isBlank()) {
            this.rainbowMain = false;
            this.rainbowHover = false;
            this.rainbowHit = false;
            this.rainbowHoverMobs = false;
            this.rainbowLooking = false;
            this.rainbowForehead = false;
            this.rainbowProjectiles = false;
        }
        this.configVersion = CURRENT_VERSION;
    }

    public boolean isSectionShown(HitboxSection section) {
        return switch (section) {
            case PLAYERS -> showPlayers;
            case PROJECTILES -> renderProjectiles;
            case HOSTILE -> showHostileMobs;
            case PASSIVE -> showPassiveMobs;
            case VEHICLES -> showVehicles;
            case OTHER -> showOtherEntities;
        };
    }

    public void setSectionShown(HitboxSection section, boolean shown) {
        switch (section) {
            case PLAYERS -> showPlayers = shown;
            case PROJECTILES -> renderProjectiles = shown;
            case HOSTILE -> showHostileMobs = shown;
            case PASSIVE -> showPassiveMobs = shown;
            case VEHICLES -> showVehicles = shown;
            case OTHER -> showOtherEntities = shown;
        }
    }

    // RGB color for a section, or SAME_AS_MAIN. Projectiles always have their own color.
    public int sectionColor(HitboxSection section) {
        return switch (section) {
            case PLAYERS -> playersColor;
            case PROJECTILES -> projectilesColor;
            case HOSTILE -> hostileMobsColor;
            case PASSIVE -> passiveMobsColor;
            case VEHICLES -> vehiclesColor;
            case OTHER -> otherEntitiesColor;
        };
    }

    public void setSectionColor(HitboxSection section, int rgb) {
        int value = rgb == SAME_AS_MAIN ? SAME_AS_MAIN : rgb & 0xFFFFFF;
        switch (section) {
            case PLAYERS -> playersColor = value;
            case PROJECTILES -> projectilesColor = value == SAME_AS_MAIN ? 0x0000FF : value;
            case HOSTILE -> hostileMobsColor = value;
            case PASSIVE -> passiveMobsColor = value;
            case VEHICLES -> vehiclesColor = value;
            case OTHER -> otherEntitiesColor = value;
        }
    }

    // Puts one section back to its defaults: switch on, default color, entity toggles back to default.
    public void resetSection(HitboxSection section, List<String> sectionIds) {
        ModConfig defaults = defaults();
        setSectionShown(section, defaults.isSectionShown(section));
        if (section == HitboxSection.PROJECTILES) {
            projectilesColor = defaults.projectilesColor;
            rainbowProjectiles = defaults.rainbowProjectiles;
        } else {
            setSectionColor(section, defaults.sectionColor(section));
        }
        hiddenEntities.removeAll(sectionIds);
        for (String id : defaults.hiddenEntities) {
            if (sectionIds.contains(id) && !hiddenEntities.contains(id)) {
                hiddenEntities.add(id);
            }
        }
    }

    public void resetSpecial() {
        ModConfig defaults = defaults();
        renderEntities = defaults.renderEntities;
        renderOnlyWhenElytraEquipped = defaults.renderOnlyWhenElytraEquipped;
        onlyHostileMobs = defaults.onlyHostileMobs;
    }

    public boolean isEntityShown(String id) {
        return !hiddenEntities.contains(id);
    }

    public void setEntityShown(String id, boolean shown) {
        if (shown) {
            hiddenEntities.remove(id);
        } else if (!hiddenEntities.contains(id)) {
            hiddenEntities.add(id);
        }
    }

    private static int cleanSectionColor(int value) {
        return value < 0 ? SAME_AS_MAIN : value & 0xFFFFFF;
    }

    private static float clampWidth(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return 2.5f;
        }
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, value));
    }

    private static int clampBlocks(int value) {
        return Math.max(MIN_BLOCKS, Math.min(MAX_BLOCKS, value));
    }
}
