package com.zombieapoc.client;

import com.zombieapoc.TeammateEntity;
import com.zombieapoc.ZombieApocMod;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.Identifier;

public class TeammateRenderer extends BipedEntityRenderer<TeammateEntity, PlayerEntityRenderState, PlayerEntityModel> {
    /** Вариант союзника (0..2) передаётся из сущности в render state через Fabric API. */
    private static final RenderStateDataKey<Integer> VARIANT = RenderStateDataKey.create(() -> "zombieapoc:variant");

    private static final Identifier[] TEXTURES = {
            Identifier.of(ZombieApocMod.MOD_ID, "textures/entity/teammate_0.png"),
            Identifier.of(ZombieApocMod.MOD_ID, "textures/entity/teammate_1.png"),
            Identifier.of(ZombieApocMod.MOD_ID, "textures/entity/teammate_2.png")
    };

    public TeammateRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new PlayerEntityModel(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f);
    }

    @Override
    public PlayerEntityRenderState createRenderState() {
        return new PlayerEntityRenderState();
    }

    @Override
    public void updateRenderState(TeammateEntity entity, PlayerEntityRenderState state, float tickDelta) {
        super.updateRenderState(entity, state, tickDelta);
        state.setData(VARIANT, entity.getVariant());
        // как у обычного игрока: показываем все слои скина
        state.hatVisible = true;
        state.jacketVisible = true;
        state.leftSleeveVisible = true;
        state.rightSleeveVisible = true;
        state.leftPantsLegVisible = true;
        state.rightPantsLegVisible = true;
    }

    @Override
    public Identifier getTexture(PlayerEntityRenderState state) {
        int v = state.getDataOrDefault(VARIANT, 0);
        return TEXTURES[Math.max(0, Math.min(2, v))];
    }
}
