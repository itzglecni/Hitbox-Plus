package itzglecni.customhitboxes.config;

// The groups in the Hitboxes tab. Every entity type in the game belongs to exactly one.
public enum HitboxSection {
    PLAYERS("Players", "Other players"),
    PROJECTILES("Projectiles", "Arrows, pearls, tridents and more"),
    HOSTILE("Hostile Mobs", "Monsters that attack you"),
    PASSIVE("Passive Mobs", "Animals, villagers and neutral mobs"),
    VEHICLES("Vehicles", "Boats and minecarts"),
    OTHER("Other", "Items, armor stands, displays and the rest");

    public final String title;
    public final String subtitle;

    HitboxSection(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
    }
}
