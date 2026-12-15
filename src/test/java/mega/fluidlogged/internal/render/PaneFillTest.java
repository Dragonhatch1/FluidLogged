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

import static mega.fluidlogged.internal.render.PaneFill.ALL;
import static mega.fluidlogged.internal.render.PaneFill.EAST;
import static mega.fluidlogged.internal.render.PaneFill.NE;
import static mega.fluidlogged.internal.render.PaneFill.NORTH;
import static mega.fluidlogged.internal.render.PaneFill.NORTH_FACE;
import static mega.fluidlogged.internal.render.PaneFill.NW;
import static mega.fluidlogged.internal.render.PaneFill.SE;
import static mega.fluidlogged.internal.render.PaneFill.SOUTH;
import static mega.fluidlogged.internal.render.PaneFill.SOUTH_FACE;
import static mega.fluidlogged.internal.render.PaneFill.SW;
import static mega.fluidlogged.internal.render.PaneFill.WEST;
import static mega.fluidlogged.internal.render.PaneFill.WEST_FACE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PaneFillTest {

    private static final String WATER = "water";
    private static final String LAVA = "lava";

    @Test
    void notAPaneIsEmpty() {
        World world = new World().source(0, 0, -1, WATER);
        assertTrue(
            PaneFill.compute(world, 0, 0, 0)
                .isEmpty());
        assertTrue(
            PaneFill.<String>empty()
                .fluids()
                .isEmpty());
    }

    @Test
    void paneWithoutFluidIsEmpty() {
        World world = new World().pane(0, 0, 0, WEST, EAST);
        assertTrue(
            PaneFill.compute(world, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void straightWallFillsOnlyTheWetSide() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER);
        PaneFill<String> fill = PaneFill.compute(world, 0, 0, 0);
        assertEquals(NORTH_FACE, fill.maskOf(WATER));
        assertTrue(fill.covers(WATER, NORTH_FACE));
        assertFalse(fill.covers(WATER, SOUTH_FACE));
        assertNull(fill.fluidAt(SW));
        assertEquals(WATER, fill.fluidAt(NE));
    }

    @Test
    void wallEndLetsFluidWrapAround() {
        World world = new World().pane(0, 0, 0, WEST)
            .source(0, 0, 1, WATER);
        assertEquals(
            ALL,
            PaneFill.compute(world, 0, 0, 0)
                .maskOf(WATER));
    }

    @Test
    void unconnectedPaneActsAsACross() {
        World world = new World().pane(0, 0, 0)
            .source(0, 0, -1, WATER);
        assertEquals(
            NORTH_FACE,
            PaneFill.compute(world, 0, 0, 0)
                .maskOf(WATER));
    }

    @Test
    void fluidAboveFillsEverythingWithoutCheckingArms() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .source(0, 1, 0, WATER);
        assertEquals(
            ALL,
            PaneFill.compute(world, 0, 0, 0)
                .maskOf(WATER));
        assertEquals(0, world.armQueries);
    }

    @Test
    void tankCornerFillsItsInnerQuarterFromNeighbouringPanes() {
        // Corner at (0,0) with walls running east and south; water inside at (1,1)
        World world = new World().pane(0, 0, 0, SOUTH, EAST)
            .pane(1, 0, 0, WEST, EAST)
            .pane(0, 0, 1, NORTH, SOUTH)
            .source(1, 0, 1, WATER);
        PaneFill<String> corner = PaneFill.compute(world, 0, 0, 0);
        assertEquals(SE, corner.maskOf(WATER));
    }

    @Test
    void paneAbovePassesItsQuartersDownWhereTheSidesAreClosed() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .pane(0, 1, 0, WEST, EAST)
            .source(0, 1, -1, WATER)
            .closed(0, 0, -1)
            .closed(-1, 0, 0)
            .closed(1, 0, 0);
        assertEquals(
            NORTH_FACE,
            PaneFill.compute(world, 0, 0, 0)
                .maskOf(WATER));
    }

    @Test
    void paneAboveDoesNotPassFluidDownIntoOpenAir() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .pane(0, 1, 0, WEST, EAST)
            .source(0, 1, -1, WATER);
        assertTrue(
            PaneFill.compute(world, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void fluidDoesNotCreepAlongAWallPastTheWater() {
        // A glass wall running east past the end of a pool: only the first pane touches the water
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .pane(1, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER);
        assertEquals(
            NORTH_FACE,
            PaneFill.compute(world, 0, 0, 0)
                .maskOf(WATER));
        assertTrue(
            PaneFill.compute(world, 1, 0, 0)
                .isEmpty());
    }

    @Test
    void fluidPassesAlongAWallWhereTheOtherSideIsClosed() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .pane(1, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER)
            .closed(1, 0, -1);
        assertEquals(
            NORTH_FACE,
            PaneFill.compute(world, 1, 0, 0)
                .maskOf(WATER));
    }

    @Test
    void fluidIsOnlyPassedOnOneStep() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .pane(1, 0, 0, WEST, EAST)
            .pane(2, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER)
            .closed(1, 0, -1)
            .closed(2, 0, -1);
        assertFalse(
            PaneFill.compute(world, 1, 0, 0)
                .isEmpty());
        assertTrue(
            PaneFill.compute(world, 2, 0, 0)
                .isEmpty());
    }

    @Test
    void acrossMapsToTheTouchingQuarter() {
        assertEquals(SW, PaneFill.across(NW, NORTH));
        assertEquals(NE, PaneFill.across(SE, SOUTH));
        assertEquals(NE, PaneFill.across(NW, WEST));
        assertEquals(SW, PaneFill.across(SE, EAST));
    }

    @Test
    void differentFluidsOnEachSideOfAWallBothFill() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER)
            .source(0, 0, 1, LAVA);
        PaneFill<String> fill = PaneFill.compute(world, 0, 0, 0);
        assertEquals(NORTH_FACE, fill.maskOf(WATER));
        assertEquals(SOUTH_FACE, fill.maskOf(LAVA));
        assertEquals(Arrays.asList(WATER, LAVA), fill.fluids());
    }

    @Test
    void differentFluidsThatMeetLeaveTheSpaceEmpty() {
        // Wall end: water and lava can both wrap around into the same open space
        World world = new World().pane(0, 0, 0, WEST)
            .source(0, 0, -1, WATER)
            .source(0, 0, 1, LAVA);
        assertTrue(
            PaneFill.compute(world, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void conflictOnlyEmptiesTheSharedSpace() {
        // North-south wall: west side has water only; east side gets water and lava, which meet there
        World world = new World().pane(0, 0, 0, NORTH, SOUTH)
            .source(-1, 0, 0, WATER)
            .source(1, 0, 0, LAVA)
            .source(0, 0, -1, WATER);
        PaneFill<String> fill = PaneFill.compute(world, 0, 0, 0);
        // North water touches NW and NE, but the north arm keeps them apart; NE meets the east lava
        assertEquals(WEST_FACE, fill.maskOf(WATER));
        assertEquals(0, fill.maskOf(LAVA));
    }

    @Test
    void sameFluidFromSeveralSidesMerges() {
        World world = new World().pane(0, 0, 0, WEST, EAST)
            .source(0, 0, -1, WATER)
            .source(0, 0, 1, WATER);
        PaneFill<String> fill = PaneFill.compute(world, 0, 0, 0);
        assertEquals(ALL, fill.maskOf(WATER));
        assertEquals(
            1,
            fill.fluids()
                .size());
        assertFalse(fill.isEmpty());
    }

    @Test
    void floodStopsAtArms() {
        assertEquals(NW, PaneFill.flood(NW, true, true, true, true));
        assertEquals(NORTH_FACE, PaneFill.flood(NW, false, true, true, true));
        assertEquals(ALL, PaneFill.flood(NW, false, false, false, false));
        assertEquals(NW | NE | SE, PaneFill.flood(NW, false, true, true, false));
        assertEquals(WEST_FACE, PaneFill.flood(SW, true, true, false, true));
        assertEquals(0, PaneFill.flood(0, false, false, false, false));
    }

    @Test
    void emptyIsShared() {
        assertSame(PaneFill.empty(), PaneFill.compute(new World(), 0, 0, 0));
    }

    /** A tiny world: source fluids at positions, and panes with the arms they connect with. */
    private static final class World implements PaneFill.WorldView<String> {

        private final Map<String, String> sources = new HashMap<>();
        private final Map<String, boolean[]> panes = new HashMap<>();
        private final Map<String, Boolean> closed = new HashMap<>();
        int armQueries;

        World source(int x, int y, int z, String fluid) {
            sources.put(key(x, y, z), fluid);
            return this;
        }

        World closed(int x, int y, int z) {
            closed.put(key(x, y, z), Boolean.TRUE);
            return this;
        }

        World pane(int x, int y, int z, int... arms) {
            boolean[] connected = new boolean[4];
            for (int arm : arms) connected[arm] = true;
            panes.put(key(x, y, z), connected);
            return this;
        }

        @Override
        public String sourceAt(int x, int y, int z) {
            return sources.get(key(x, y, z));
        }

        @Override
        public boolean isFillablePane(int x, int y, int z) {
            return panes.containsKey(key(x, y, z));
        }

        @Override
        public boolean hasArm(int x, int y, int z, int direction) {
            armQueries++;
            return panes.get(key(x, y, z))[direction];
        }

        @Override
        public boolean isClosed(int x, int y, int z) {
            return closed.containsKey(key(x, y, z));
        }

        private static String key(int x, int y, int z) {
            return x + "," + y + "," + z;
        }
    }
}
