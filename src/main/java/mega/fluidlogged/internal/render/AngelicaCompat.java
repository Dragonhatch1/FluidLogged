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

package mega.fluidlogged.internal.render;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;

/**
 * Optional Angelica support for the fake fluid in panes, through Angelica's public API only (no mixins), found by
 * reflection so Angelica stays optional. Without Angelica, or if its API changes, every method here does nothing.
 *
 * <ul>
 * <li>Shader packs: Angelica tags each vertex with the shader ID of the block being drawn. The fake fluid is drawn
 * during the pane's draw call, so it would be tagged as glass and get no fluid effects;
 * {@code Iris.setShaderMaterialOverride} tags it as the fluid instead.</li>
 * <li>Layers: a shader pack's block.properties can move panes to another render layer. Angelica then draws them only in
 * that layer's pass, so the pane must draw there even if its own pass is different.</li>
 * </ul>
 */
public final class AngelicaCompat {

    private static final MethodHandle SET_OVERRIDE;
    private static final MethodHandle RESET_OVERRIDE;
    private static final MethodHandle GET_OVERRIDE;
    private static final Class<?> STATE_AWARE_TESSELLATOR;
    private static final MethodHandle GET_PROVIDER;
    private static final MethodHandle GET_BLOCK_TYPE_IDS;
    private static final MethodHandle TO_VANILLA_PASS;

    private static volatile boolean materialsWorking;
    private static volatile boolean layersWorking;

    static {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        ClassLoader loader = AngelicaCompat.class.getClassLoader();

        MethodHandle set = null, reset = null, get = null;
        Class<?> tessellatorType = null;
        try {
            Class<?> iris = Class.forName("net.coderbot.iris.Iris", false, loader);
            tessellatorType = Class
                .forName("com.gtnewhorizons.angelica.rendering.StateAwareTessellator", false, loader);
            set = lookup.findStatic(
                iris,
                "setShaderMaterialOverride",
                MethodType.methodType(void.class, Block.class, int.class));
            reset = lookup.findStatic(iris, "resetShaderMaterialOverride", MethodType.methodType(void.class));
            get = lookup
                .findVirtual(tessellatorType, "angelica$getShaderOverrideBlockId", MethodType.methodType(short.class));
        } catch (Throwable ignored) {
            set = reset = get = null;
            tessellatorType = null;
        }
        SET_OVERRIDE = set;
        RESET_OVERRIDE = reset;
        GET_OVERRIDE = get;
        STATE_AWARE_TESSELLATOR = tessellatorType;
        materialsWorking = set != null && reset != null;

        MethodHandle getProvider = null, getTypeIds = null, toPass = null;
        try {
            String api = "com.gtnewhorizons.angelica.rendering.celeritas.api.";
            Class<?> holder = Class.forName(api + "IrisShaderProviderHolder", false, loader);
            Class<?> provider = Class.forName(api + "IrisShaderProvider", false, loader);
            Class<?> layer = Class
                .forName("com.gtnewhorizons.angelica.rendering.celeritas.BlockRenderLayer", false, loader);
            getProvider = lookup.findStatic(holder, "getProvider", MethodType.methodType(provider));
            getTypeIds = lookup.findVirtual(provider, "getBlockTypeIds", MethodType.methodType(Map.class));
            toPass = lookup.findVirtual(layer, "toVanillaPass", MethodType.methodType(int.class));
        } catch (Throwable ignored) {
            getProvider = getTypeIds = toPass = null;
        }
        GET_PROVIDER = getProvider;
        GET_BLOCK_TYPE_IDS = getTypeIds;
        TO_VANILLA_PASS = toPass;
        layersWorking = getProvider != null && getTypeIds != null && toPass != null;
    }

    private AngelicaCompat() {}

    /**
     * The pass a shader pack's block.properties puts this block in (0 or 1), or -1 if it doesn't move it. Mirrors
     * Angelica's own lookup in its chunk builder.
     */
    public static int shaderPackPass(Block block) {
        if (!layersWorking) return -1;
        try {
            Object provider = GET_PROVIDER.invoke();
            if (provider == null) return -1;
            Map<?, ?> layers = (Map<?, ?>) GET_BLOCK_TYPE_IDS.invoke(provider);
            if (layers == null) return -1;
            Object layer = layers.get(block);
            return layer == null ? -1 : (int) TO_VANILLA_PASS.invoke(layer);
        } catch (Throwable t) {
            layersWorking = false;
            return -1;
        }
    }

    /** Before drawing a fluid's quads: tag them with that fluid's shader ID. */
    public static void beginMaterial(Tessellator tessellator, Block fluidBlock) {
        if (!materialsWorking) return;
        try {
            SET_OVERRIDE.invoke(fluidBlock, 0);
            // Packs may list only the still or the flowing block of a vanilla fluid; try the other one too
            Block other = otherVanillaBlock(fluidBlock);
            if (other != null && GET_OVERRIDE != null
                && STATE_AWARE_TESSELLATOR.isInstance(tessellator)
                && (short) GET_OVERRIDE.invoke(tessellator) == -1) {
                SET_OVERRIDE.invoke(other, 0);
            }
        } catch (Throwable t) {
            materialsWorking = false;
        }
    }

    /** After drawing a fluid's quads, so the pane's own quads keep their normal ID. */
    public static void endMaterial() {
        if (!materialsWorking) return;
        try {
            RESET_OVERRIDE.invoke();
        } catch (Throwable t) {
            materialsWorking = false;
        }
    }

    private static Block otherVanillaBlock(Block block) {
        if (block == Blocks.water) return Blocks.flowing_water;
        if (block == Blocks.lava) return Blocks.flowing_lava;
        return null;
    }
}
