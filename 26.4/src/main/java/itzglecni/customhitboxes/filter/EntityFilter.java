package itzglecni.customhitboxes.filter;

import itzglecni.customhitboxes.config.HitboxSection;
import itzglecni.customhitboxes.config.ModConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// Every entity type in this Minecraft version, read from the game's own registry, sorted into the
// Hitboxes tab sections. Mod entities show up too.
public final class EntityFilter {
    public record Entry(EntityType<?> type, String id, String name, HitboxSection section) {
    }

    // Never sent to the client, so they can never have a hitbox on screen.
    private static final Set<String> SERVER_ONLY = Set.of("minecraft:marker");

    // The class that declares the vanilla entity types.
    private static final Class<?> ENTITY_TYPE_HOLDER = EntityTypes.class;

    private static List<Entry> entries;
    private static final Map<EntityType<?>, Entry> BY_TYPE = new IdentityHashMap<>();

    private EntityFilter() {
    }

    public static synchronized List<Entry> entries() {
        if (entries == null) {
            List<Entry> list = new ArrayList<>();
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                if (SERVER_ONLY.contains(id)) {
                    continue;
                }
                Entry entry = new Entry(type, id, type.getDescription().getString(), classify(type));
                list.add(entry);
                BY_TYPE.put(type, entry);
            }
            // Two types can share a name (the Breeze's and the player's Wind Charge): add the id to tell them apart.
            Map<String, Integer> nameCount = new java.util.HashMap<>();
            for (Entry entry : list) {
                nameCount.merge(entry.name().toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
            for (int i = 0; i < list.size(); i++) {
                Entry entry = list.get(i);
                if (nameCount.get(entry.name().toLowerCase(Locale.ROOT)) > 1) {
                    String path = entry.id().substring(entry.id().indexOf(':') + 1).replace('_', ' ');
                    Entry renamed = new Entry(entry.type(), entry.id(), entry.name() + " (" + path + ")", entry.section());
                    list.set(i, renamed);
                    BY_TYPE.put(entry.type(), renamed);
                }
            }
            list.sort(Comparator.comparing((Entry e) -> e.section().ordinal())
                .thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
            entries = Collections.unmodifiableList(list);
        }
        return entries;
    }

    public static List<String> idsIn(HitboxSection section) {
        List<String> ids = new ArrayList<>();
        for (Entry entry : entries()) {
            if (entry.section() == section) {
                ids.add(entry.id());
            }
        }
        return ids;
    }

    public static Entry entry(EntityType<?> type) {
        entries();
        return BY_TYPE.get(type);
    }

    public static HitboxSection sectionOf(Entity entity) {
        Entry entry = entry(entity.getType());
        return entry != null ? entry.section() : classify(entity.getType());
    }

    // The real class of every vanilla entity type, read from how Minecraft declares them
    // (for example "EntityType<Pig> PIG"). EntityType.getBaseClass() only says "Entity".
    private static Map<EntityType<?>, Class<?>> declaredClasses;

    private static synchronized Map<EntityType<?>, Class<?>> declaredClasses() {
        if (declaredClasses == null) {
            Map<EntityType<?>, Class<?>> out = new IdentityHashMap<>();
            for (Field field : ENTITY_TYPE_HOLDER.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || !EntityType.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                if (field.getGenericType() instanceof ParameterizedType generic
                    && generic.getActualTypeArguments().length == 1
                    && generic.getActualTypeArguments()[0] instanceof Class<?> entityClass) {
                    try {
                        field.setAccessible(true);
                        if (field.get(null) instanceof EntityType<?> type) {
                            out.put(type, entityClass);
                        }
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
            }
            declaredClasses = out;
        }
        return declaredClasses;
    }

    static HitboxSection classify(EntityType<?> type) {
        Class<?> base = declaredClasses().get(type);
        if (base == null) {
            // Entities added by other mods: sort them by their spawn group.
            MobCategory category = type.getCategory();
            if (category == MobCategory.MONSTER) {
                return HitboxSection.HOSTILE;
            }
            return category == MobCategory.MISC ? HitboxSection.OTHER : HitboxSection.PASSIVE;
        }
        if (Player.class.isAssignableFrom(base)) {
            return HitboxSection.PLAYERS;
        }
        if (Projectile.class.isAssignableFrom(base)) {
            return HitboxSection.PROJECTILES;
        }
        if (Mob.class.isAssignableFrom(base)) {
            boolean hostile = Enemy.class.isAssignableFrom(base) || type.getCategory() == MobCategory.MONSTER;
            return hostile ? HitboxSection.HOSTILE : HitboxSection.PASSIVE;
        }
        if (VehicleEntity.class.isAssignableFrom(base)) {
            return HitboxSection.VEHICLES;
        }
        return HitboxSection.OTHER;
    }

    // The Hitboxes tab rules: section switches, entity toggles and the Special toggles.
    // hidden = config.hiddenEntities as a set, made once per frame.
    public static boolean isShown(Entity entity, ModConfig config, Set<String> hidden) {
        HitboxSection section = sectionOf(entity);
        if (!config.isSectionShown(section)) {
            return false;
        }
        Entry entry = entry(entity.getType());
        if (entry != null && hidden.contains(entry.id())) {
            return false;
        }
        if (config.renderEntities && section != HitboxSection.PLAYERS && section != HitboxSection.PROJECTILES) {
            return false;
        }
        return !config.onlyHostileMobs || section != HitboxSection.PASSIVE;
    }
}
