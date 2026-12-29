package com.hycolonies.hytale;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.PlayerSkin;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.cosmetics.CosmeticsModule;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.PersistentModel;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerSkinComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkin;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Applies the deterministic human skin after the role appearance is already on the entity.
 * PlayerSkinComponent is not persisted, so this runs on spawn, on retain/reload and when the
 * profession changes. Never uses ApplyRandomSkinPersistedComponent.
 */
public final class ColonistAppearance {

    private static final Logger LOGGER = Logger.getLogger(ColonistAppearance.class.getName());

    private ColonistAppearance() {
    }

    public static boolean apply(Store<EntityStore> store, Ref<EntityStore> ref, ColonistRecord colonist) {
        if (store == null || ref == null || !ref.isValid() || colonist == null) {
            return false;
        }
        try {
            colonist.ensureSkinSeed();
            Map<String, String> ids = ColonistSkin.choose(colonist.getId(), colonist.getRole());
            PlayerSkin skin = toSkin(ids);
            CosmeticsModule cosmetics = CosmeticsModule.get();
            if (cosmetics == null) {
                return false;
            }
            cosmetics.validateSkin(skin);
            Model model = cosmetics.createModel(skin);
            if (model != null) {
                store.putComponent(ref, ModelComponent.getComponentType(), new ModelComponent(model));
                PersistentModel persistent = store.getComponent(ref, PersistentModel.getComponentType());
                Model.ModelReference reference = new Model.ModelReference(ColonistSkin.MODEL_ID, model.getScale(), null);
                if (persistent == null) {
                    store.putComponent(ref, PersistentModel.getComponentType(), new PersistentModel(reference));
                } else {
                    persistent.setModelReference(reference);
                }
            }
            // Skin after the model, so a role appearance refresh cannot leave the NPC unskinned
            // without this method being called again on the next reconcile.
            store.putComponent(ref, PlayerSkinComponent.getComponentType(), new PlayerSkinComponent(skin));
            PlayerSkinComponent applied = store.getComponent(ref, PlayerSkinComponent.getComponentType());
            return applied != null && applied.getPlayerSkin() != null;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "[HyColonies] Could not apply human skin to colonist " + colonist.getId(), e);
            return false;
        }
    }

    static PlayerSkin toSkin(Map<String, String> ids) {
        PlayerSkin skin = new PlayerSkin();
        skin.bodyCharacteristic = ids.get("bodyCharacteristic");
        skin.underwear = ids.get("underwear");
        skin.face = ids.get("face");
        skin.ears = ids.get("ears");
        skin.mouth = ids.get("mouth");
        skin.eyes = ids.get("eyes");
        skin.facialHair = ids.get("facialHair");
        skin.haircut = ids.get("haircut");
        skin.eyebrows = ids.get("eyebrows");
        skin.pants = ids.get("pants");
        skin.overpants = ids.get("overpants");
        skin.undertop = ids.get("undertop");
        skin.overtop = ids.get("overtop");
        skin.shoes = ids.get("shoes");
        skin.headAccessory = ids.get("headAccessory");
        skin.gloves = ids.get("gloves");
        return skin;
    }
}
