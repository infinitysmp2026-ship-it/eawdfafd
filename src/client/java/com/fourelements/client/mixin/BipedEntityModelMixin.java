package com.fourelements.client.mixin;

import com.fourelements.client.ClientBattle;
import com.fourelements.core.Pose;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the battle pose after vanilla has animated the model. Hooking the biped model rather than
 * the player model keeps armour in step with the body.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V",
            at = @At("TAIL"))
    private void fourElements$pose(BipedEntityRenderState state, CallbackInfo ci) {
        if (!(state instanceof PlayerEntityRenderState player)) return;
        Pose pose = ClientBattle.poseFor(player.id, state.age - (float) Math.floor(state.age));
        if (pose == null) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
        set(model.head, pose.headPitch(), 0, 0);
        set(model.body, 0, 0, 0);
        set(model.rightArm, pose.rightPitch(), pose.rightYaw(), pose.rightRoll());
        set(model.leftArm, pose.leftPitch(), pose.leftYaw(), pose.leftRoll());
        set(model.rightLeg, pose.rightLeg(), 0, 0);
        set(model.leftLeg, pose.leftLeg(), 0, 0);
        // Tip the whole model about its feet (24 pixels below the model origin).
        ModelPart root = model.getRootPart();
        float lean = pose.lean();
        root.pitch = lean;
        root.originY += 24 * (1 - (float) Math.cos(lean)) + pose.drop();
        root.originZ += -24 * (float) Math.sin(lean);
    }

    private static void set(ModelPart part, float pitch, float yaw, float roll) {
        part.pitch = pitch;
        part.yaw = yaw;
        part.roll = roll;
    }
}
