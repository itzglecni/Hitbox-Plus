package itzglecni.customhitboxes.tracker;

import java.util.HashSet;
import java.util.Set;

// Ids of the entities that got a hitbox in the last frame. Lets the in-game tests check what was drawn.
public final class DrawnHitboxes {
    private static final Set<Integer> CURRENT = new HashSet<>();
    private static Set<Integer> last = Set.of();

    private DrawnHitboxes() {
    }

    public static void beginFrame() {
        last = Set.copyOf(CURRENT);
        CURRENT.clear();
    }

    public static void add(int entityId) {
        CURRENT.add(entityId);
    }

    public static boolean wasDrawn(int entityId) {
        return last.contains(entityId) || CURRENT.contains(entityId);
    }
}
