/*
 * This file is part of FluidLogged.
 * Copyright (C) 2025 The MEGA Team, FalsePattern
 * All Rights Reserved
 * The above copyright notice, this permission notice and the word "MEGA"
 * shall be included in all copies or substantial portions of the Software.
 * FluidLogged is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, only version 3 of the License.
 * FluidLogged is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with FluidLogged. If not, see <https://www.gnu.org/licenses/>.
 */

package mega.fluidlogged.internal.mixin.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fluids.Fluid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.sugar.Local;

import mega.fluidlogged.api.FLBlockAccess;
import mega.fluidlogged.internal.FLUtil;
import mega.fluidlogged.internal.render.AngelicaCompat;
import mega.fluidlogged.internal.render.PaneFluidFill;
import mega.fluidlogged.internal.render.PaneFluidRenderer;

@Mixin(RenderBlocks.class)
public abstract class RenderBlocksMixin {

    @Shadow
    public IBlockAccess blockAccess;

    /**
     * Glass panes and fluid, in chunk building:
     * <ul>
     * <li>A pane that isn't fluidlogged: draws the fake fluid beside its glass (see PaneFill). Glass panes take part in
     * both passes (BlockRenderPassMixin) so each fluid can draw in its own pass; in a pass that isn't the pane's own,
     * only
     * the fluid is drawn.</li>
     * <li>A fluidlogged pane whose glass is translucent: its stored fluid is drawn in pieces that stop at the glass
     * instead of as a full block (see PaneFluidRenderer.renderStored).</li>
     * </ul>
     */
    @Inject(method = "renderBlockByRenderType", at = @At("HEAD"), cancellable = true)
    private void fl$drawPaneFluid(Block block, int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        if (blockAccess == null) return;
        // Block-breaking cracks are drawn through here with an override texture; leave those alone
        if (((RenderBlocks) (Object) this).hasOverrideBlockTexture()) return;
        int pass = ForgeHooksClient.getWorldRenderPass();
        if (pass < 0) return;

        if (block instanceof BlockLiquid || block instanceof BlockFluidBase) {
            // Only a translucent fluid over translucent glass can hide it; glass drawn in the solid pass is safe
            if (pass != 1 || block.getRenderBlockPass() != 1) return;
            Block host = blockAccess.getBlock(x, y, z);
            if (!PaneFluidFill.isFillablePane(host) || ownPass(host) != 1) return;
            if (PaneFluidRenderer.renderStored((RenderBlocks) (Object) this, block, x, y, z)) {
                cir.setReturnValue(true);
            }
            return;
        }

        if (!PaneFluidFill.isFillablePane(block)) return;
        boolean drew = PaneFluidRenderer.render((RenderBlocks) (Object) this, x, y, z, pass);
        if (pass != ownPass(block)) cir.setReturnValue(drew);
    }

    /** The pass a block draws in; a shader pack under Angelica can move it to another layer. */
    private static int ownPass(Block block) {
        int pass = AngelicaCompat.shaderPackPass(block);
        return pass < 0 ? block.getRenderBlockPass() : pass;
    }

    @Redirect(
        method = "getLiquidHeight",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/IBlockAccess;getBlock(III)Lnet/minecraft/block/Block;"),
        require = 1)
    private Block hijackGetBlock(IBlockAccess instance, int x, int y, int z, @Local(argsOnly = true) Material material,
        @Local(argsOnly = true, ordinal = 0) int cornerX, @Local(argsOnly = true, ordinal = 2) int cornerZ) {
        // A glass pane's fake fluid counts too, by the quarter that touches this corner
        Block paneFluid = PaneFluidFill.liquidHeightStandIn(instance, x, y, z, cornerX, cornerZ, material);
        if (paneFluid != null) return paneFluid;
        if (instance instanceof FLBlockAccess) {
            Fluid fluid = ((FLBlockAccess) instance).fl$getFluid(x, y, z);
            if (fluid != null) {
                Block fluidBlock = fluid.getBlock();
                // Vanilla getLiquidHeight treats non-solid neighbors as empty space. A different fluidlogged fluid
                // should obstruct the surface instead, so substitute a solid block for the height calculation only.
                if (fluidBlock != null && fluidBlock.getMaterial() != material) {
                    return Blocks.stone;
                }
            }
        }
        return FLUtil.getFluidOrBlock(instance, x, y, z);
    }

    @Redirect(
        method = "getLiquidHeight",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getBlockMetadata(III)I"),
        require = 1)
    private int hijackMeta(IBlockAccess instance, int x, int y, int z) {
        // Only reached for a pane when hijackGetBlock stood in its fake fluid: that counts as a source
        if (PaneFluidFill.isFillablePane(instance.getBlock(x, y, z))) return 0;
        return FLUtil.getFluidMeta(instance, x, y, z, 0);
    }

    @Redirect(
        method = "renderBlockLiquid",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getBlockMetadata(III)I"),
        require = 1)
    private int renderBlockLiquidMeta(IBlockAccess instance, int x, int y, int z) {
        return FLUtil.getFluidMeta(instance, x, y, z, 0);
    }
}
