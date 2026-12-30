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
            Map<String, String> ids = ColonistSkin.choose(colonist.getAppearanceId(), colonist.getRole());
            PlayerSkin skin = toSkin(ids);
            CosmeticsModule cosmetics = CosmeticsModule.get();
            if (cosmetics == null) {
                return false;
            }
            try {
                cosmetics.validateSkin(skin);
            } catch (CosmeticsModule.InvalidSkinException bad) {
                LOGGER.log(Level.WARNING, "[HyColonies] Skin slot rejected for " + colonist.getId() + ": " + bad.getMessage() + "; using safe base and keeping profession clothes where possible.");
                skin = safeSkin(ids);
                cosmetics.validateSkin(skin);
            }
            ModelComponent current = store.getComponent(ref, ModelComponent.getComponentType());
            PlayerSkinComponent existing = store.getComponent(ref, PlayerSkinComponent.getComponentType());
            if (existing != null && existing.getPlayerSkin() != null && skin.equals(existing.getPlayerSkin())
                    && current != null && current.getModel() != null
                    && ColonistSkin.MODEL_ID.equals(current.getModel().getModelAssetId())) {
                return true;
            }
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


    /** Valid fallback. Ears, face and mouth are bare ids; the other slots use Part.Color. */
    private static PlayerSkin safeSkin(Map<String, String> ids) {
        PlayerSkin skin = toSkin(ids);
        skin.bodyCharacteristic = "Default.01";
        skin.underwear = "Boxer.White";
        skin.face = "Face_Neutral";
        skin.ears = "Default";
        skin.mouth = "Mouth_Default";
        skin.eyes = "Medium_Eyes.Brown";
        skin.haircut = "BobCut.Brown";
        skin.eyebrows = "Medium.Brown";
        if (ids.get("headAccessory") != null) skin.headAccessory = ids.get("headAccessory");
        if (ids.get("overtop") != null) skin.overtop = ids.get("overtop");
        if (ids.get("undertop") != null) skin.undertop = ids.get("undertop");
        if (ids.get("pants") != null) skin.pants = ids.get("pants");
        if (ids.get("shoes") != null) skin.shoes = ids.get("shoes");
        if (ids.get("gloves") != null) skin.gloves = ids.get("gloves");
        return skin;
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
