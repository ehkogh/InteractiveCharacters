package dev.ehko.interactivecharacters.inspect;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentRegistry;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import org.bson.BsonDocument;
import org.bson.BsonValue;
import org.bson.json.JsonWriterSettings;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public final class ComponentFields {

    private ComponentFields() {
    }

    public static boolean editable(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                   @Nonnull ComponentType<EntityStore, ?> type) {
        return encode(store, ref, type) != null;
    }

    @Nonnull
    public static String readRaw(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                 @Nonnull ComponentType<EntityStore, ?> type) {
        BsonDocument doc = encode(store, ref, type);
        if (doc == null) return "";
        try {
            return doc.toJson(JsonWriterSettings.builder().indent(true).build());
        } catch (Exception e) {
            return "";
        }
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String applyRaw(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                  @Nonnull ComponentType<EntityStore, ?> type, @Nonnull String json) {
        Codec codec = codec(type);
        if (codec == null) return "component has no codec";
        try {
            BsonDocument doc = BsonDocument.parse(json);
            Component<EntityStore> updated = (Component<EntityStore>) codec.decode(doc);
            store.putComponent(ref, (ComponentType) type, updated);
            markNeedsSave(store, ref);
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    @Nonnull
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List<String[]> addable(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref) {
        List<String[]> out = new ArrayList<>();
        try {
            ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
            if (npcType == null) return out;
            ComponentRegistry<EntityStore> registry = npcType.getRegistry();
            ComponentRegistry.Data<EntityStore> data = registry.getData();
            java.lang.reflect.Field field = data.getClass().getDeclaredField("componentTypes");
            field.setAccessible(true);
            ComponentType[] all = (ComponentType[]) field.get(data);
            for (ComponentType t : all) {
                if (t == null) continue;
                if (data.getComponentCodec(t) == null) continue;
                if (store.getComponent(ref, t) != null) continue;
                String id = data.getComponentId(t);
                if (id == null) continue;
                out.add(new String[]{ id, t.getTypeClass().getSimpleName() });
            }
        } catch (Exception ignored) {
        }
        out.sort((a, b) -> a[1].compareToIgnoreCase(b[1]));
        return out;
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String remove(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                @Nonnull ComponentType<EntityStore, ?> type) {
        try {
            markNeedsSave(store, ref);
            store.removeComponentIfExists(ref, (ComponentType) type);
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ComponentType<EntityStore, ?> typeById(@Nonnull String compId) {
        try {
            ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
            if (npcType == null) return null;
            return npcType.getRegistry().getData().getComponentType(compId);
        } catch (Exception e) {
            return null;
        }
    }

    @Nonnull
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List<String[]> allTypes() {
        List<String[]> out = new ArrayList<>();
        try {
            ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
            if (npcType == null) return out;
            ComponentRegistry.Data<EntityStore> data = npcType.getRegistry().getData();
            java.lang.reflect.Field field = data.getClass().getDeclaredField("componentTypes");
            field.setAccessible(true);
            ComponentType[] all = (ComponentType[]) field.get(data);
            for (ComponentType t : all) {
                if (t == null) continue;
                if (data.getComponentCodec(t) == null) continue;
                String id = data.getComponentId(t);
                if (id == null) continue;
                out.add(new String[]{ id, t.getTypeClass().getSimpleName() });
            }
        } catch (Exception ignored) {
        }
        out.sort((a, b) -> a[1].compareToIgnoreCase(b[1]));
        return out;
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String add(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref, @Nonnull String compId) {
        try {
            ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
            if (npcType == null) return "registry unavailable";
            ComponentRegistry.Data<EntityStore> data = npcType.getRegistry().getData();
            ComponentType<EntityStore, ?> type = data.getComponentType(compId);
            if (type == null) return "unknown component";
            store.ensureAndGetComponent(ref, (ComponentType) type);
            markNeedsSave(store, ref);
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }


    @Nullable
    private static BsonDocument encode(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                       @Nonnull ComponentType<EntityStore, ?> type) {
        Component<EntityStore> comp = store.getComponent(ref, type);
        Codec codec = codec(type);
        if (comp == null || codec == null) return null;
        try {
            BsonValue v = codec.encode(comp);
            return (v != null && v.isDocument()) ? v.asDocument() : null;
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Codec codec(@Nonnull ComponentType<EntityStore, ?> type) {
        try {
            return type.getRegistry().getData().getComponentCodec((ComponentType) type);
        } catch (Exception e) {
            return null;
        }
    }

    private static void markNeedsSave(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref) {
        ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
        if (npcType == null) return;
        NPCEntity npc = store.getComponent(ref, npcType);
        if (npc != null) npc.markNeedsSave();
    }
}
