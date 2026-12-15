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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Which quarters of a glass pane hold fake fluid. Pure logic with no Minecraft types, so it can be unit tested; the
 * world is read through {@link WorldView}.
 *
 * <p>
 * A pane that isn't fluidlogged leaves a gap between its glass and the fluid next to it. The pane's arms split its
 * block into four quarters (NW, NE, SW, SE). A source fluid next to the pane fills the quarters on that side, then
 * spreads to any quarter not walled off by an arm. Fluid above fills all four. If two different fluids can reach the
 * same open space, that space stays empty instead of picking one.
 *
 * <p>
 * Neighbouring panes, beside or above, pass fluid on one step; that is what fills the inner corner of a tank, which
 * only
 * touches the water diagonally. A quarter fed that way only fills if both of its outer sides are wet with the same
 * fluid or closed off by a solid block, so fluid doesn't creep along a glass wall past the edge of a pool and hang
 * next to open air.
 *
 * @param <F> fluid identity; compared with {@link Object#equals(Object)}
 */
public final class PaneFill<F> {

    public static final int NW = 1;
    public static final int NE = 2;
    public static final int SW = 4;
    public static final int SE = 8;
    public static final int ALL = NW | NE | SW | SE;

    /** Quarters along each face of the block. */
    public static final int NORTH_FACE = NW | NE;
    public static final int SOUTH_FACE = SW | SE;
    public static final int WEST_FACE = NW | SW;
    public static final int EAST_FACE = NE | SE;

    /** Horizontal directions, as passed to {@link WorldView#hasArm}. */
    public static final int NORTH = 0;
    public static final int SOUTH = 1;
    public static final int WEST = 2;
    public static final int EAST = 3;

    /** How many steps fluid is passed on through neighbouring panes. */
    static final int DEPTH = 1;

    private static final PaneFill<?> EMPTY = new PaneFill<>(new Object[4]);

    /** Read-only access to the world around a pane. */
    public interface WorldView<F> {

        /** The fluid of a source block or stored fluid at this position, or null. */
        F sourceAt(int x, int y, int z);

        /** Whether this position holds a pane that can get fake fluid (a glass pane that isn't fluidlogged). */
        boolean isFillablePane(int x, int y, int z);

        /** Whether the pane at this position has an arm toward {@code direction} ({@link #NORTH} .. {@link #EAST}). */
        boolean hasArm(int x, int y, int z, int direction);

        /** Whether this position is closed off to fluid (a solid, opaque block). */
        boolean isClosed(int x, int y, int z);
    }

    /** For each quarter (by bit position): its two outer sides. */
    private static final int[] SIDE_A = { NORTH, NORTH, SOUTH, SOUTH };
    private static final int[] SIDE_B = { WEST, EAST, WEST, EAST };

    /** Quarters along the face toward each direction. */
    private static final int[] FACE = { NORTH_FACE, SOUTH_FACE, WEST_FACE, EAST_FACE };

    /** The fluid in each quarter, indexed by bit position (NW, NE, SW, SE); null where empty. */
    private final Object[] quarters;

    private PaneFill(Object[] quarters) {
        this.quarters = quarters;
    }

    @SuppressWarnings("unchecked")
    public static <F> PaneFill<F> empty() {
        return (PaneFill<F>) EMPTY;
    }

    /** The fake fluid of the pane at (x, y, z); empty if it isn't a fillable pane or has none. */
    public static <F> PaneFill<F> compute(WorldView<F> view, int x, int y, int z) {
        return compute(view, x, y, z, DEPTH);
    }

    static <F> PaneFill<F> compute(WorldView<F> view, int x, int y, int z, int depth) {
        if (!view.isFillablePane(x, y, z)) return empty();

        List<Side<F>> sides = new ArrayList<>(4);
        sides.add(new Side<>(view, x, y, z - 1, depth));
        sides.add(new Side<>(view, x, y, z + 1, depth));
        sides.add(new Side<>(view, x - 1, y, z, depth));
        sides.add(new Side<>(view, x + 1, y, z, depth));

        Seeds<F> seeds = new Seeds<>();

        // A source beside the pane fills the quarters along that face; a source above fills all four
        for (int dir = 0; dir < 4; dir++) {
            F source = sides.get(dir).source;
            if (source != null) seeds.add(source, FACE[dir]);
        }
        F above = view.sourceAt(x, y + 1, z);
        if (above != null) seeds.add(above, ALL);

        // Fluid passed on by neighbouring panes, one quarter at a time
        PaneFill<F> abovePane = above == null && depth > 0 ? compute(view, x, y + 1, z, depth - 1) : empty();
        for (int i = 0; i < 4; i++) {
            int quarter = 1 << i;
            Side<F> a = sides.get(SIDE_A[i]);
            Side<F> b = sides.get(SIDE_B[i]);
            F fromA = a.paneFluidFor(quarter, SIDE_A[i]);
            if (fromA != null && b.accepts(fromA, quarter, SIDE_B[i])) seeds.add(fromA, quarter);
            F fromB = b.paneFluidFor(quarter, SIDE_B[i]);
            if (fromB != null && a.accepts(fromB, quarter, SIDE_A[i])) seeds.add(fromB, quarter);
            F fromAbove = abovePane.fluidAt(quarter);
            if (fromAbove != null && a.accepts(fromAbove, quarter, SIDE_A[i])
                && b.accepts(fromAbove, quarter, SIDE_B[i])) {
                seeds.add(fromAbove, quarter);
            }
        }

        if (seeds.isEmpty()) return empty();

        boolean armN = false, armS = false, armW = false, armE = false;
        if (seeds.needsArms()) {
            armN = view.hasArm(x, y, z, NORTH);
            armS = view.hasArm(x, y, z, SOUTH);
            armW = view.hasArm(x, y, z, WEST);
            armE = view.hasArm(x, y, z, EAST);
            if (!armN && !armS && !armW && !armE) {
                // A pane with no connections renders as a full "+" in 1.7.10
                armN = armS = armW = armE = true;
            }
        }
        return seeds.resolve(armN, armS, armW, armE);
    }

    /** The quarter of a neighbour in {@code direction} that touches our {@code quarter}. */
    static int across(int quarter, int direction) {
        switch (direction) {
            case NORTH:
                return quarter << 2;
            case SOUTH:
                return quarter >> 2;
            case WEST:
                return quarter << 1;
            default:
                return quarter >> 1;
        }
    }

    /** What lies beside the pane in one direction. */
    private static final class Side<F> {

        private final WorldView<F> view;
        private final int x, y, z;
        final F source;
        private final PaneFill<F> pane;

        Side(WorldView<F> view, int x, int y, int z, int depth) {
            this.view = view;
            this.x = x;
            this.y = y;
            this.z = z;
            this.source = view.sourceAt(x, y, z);
            this.pane = source == null && depth > 0 ? compute(view, x, y, z, depth - 1) : PaneFill.<F>empty();
        }

        /** Fluid a neighbouring pane passes to our {@code quarter}, or null. */
        F paneFluidFor(int quarter, int direction) {
            return pane.fluidAt(across(quarter, direction));
        }

        /** Whether this side lets {@code quarter} hold {@code fluid}: wet with it, or closed off. */
        boolean accepts(F fluid, int quarter, int direction) {
            return fluid.equals(source) || fluid.equals(paneFluidFor(quarter, direction)) || view.isClosed(x, y, z);
        }
    }

    /** Quarters reachable from {@code seeds} without crossing an arm. */
    static int flood(int seeds, boolean armN, boolean armS, boolean armW, boolean armE) {
        int fill = seeds;
        while (true) {
            int before = fill;
            if (!armN && (fill & NORTH_FACE) != 0) fill |= NORTH_FACE; // north arm separates NW and NE
            if (!armS && (fill & SOUTH_FACE) != 0) fill |= SOUTH_FACE;
            if (!armW && (fill & WEST_FACE) != 0) fill |= WEST_FACE;
            if (!armE && (fill & EAST_FACE) != 0) fill |= EAST_FACE;
            if (fill == before) return fill;
        }
    }

    public boolean isEmpty() {
        return this == EMPTY;
    }

    /** The fluid in one quarter ({@link #NW}, {@link #NE}, {@link #SW} or {@link #SE}), or null. */
    @SuppressWarnings("unchecked")
    public F fluidAt(int quarter) {
        return (F) quarters[Integer.numberOfTrailingZeros(quarter)];
    }

    /** The quarters holding {@code fluid}. */
    public int maskOf(F fluid) {
        int mask = 0;
        for (int i = 0; i < 4; i++) {
            if (quarters[i] != null && quarters[i].equals(fluid)) mask |= 1 << i;
        }
        return mask;
    }

    /** Whether {@code fluid} fills every quarter in {@code face}. */
    public boolean covers(F fluid, int face) {
        return (maskOf(fluid) & face) == face;
    }

    /** Each fluid held, once. */
    @SuppressWarnings("unchecked")
    public List<F> fluids() {
        if (isEmpty()) return Collections.emptyList();
        List<F> result = new ArrayList<>(2);
        for (Object fluid : quarters) {
            if (fluid != null && !result.contains(fluid)) result.add((F) fluid);
        }
        return result;
    }

    /** Seed quarters per fluid, before spreading. */
    private static final class Seeds<F> {

        private final List<F> fluids = new ArrayList<>(2);
        private final List<Integer> masks = new ArrayList<>(2);

        void add(F fluid, int mask) {
            int i = fluids.indexOf(fluid);
            if (i < 0) {
                fluids.add(fluid);
                masks.add(mask);
            } else {
                masks.set(i, masks.get(i) | mask);
            }
        }

        boolean isEmpty() {
            return fluids.isEmpty();
        }

        /** Arms only matter if something could spread, i.e. not a single fluid already filling everything. */
        boolean needsArms() {
            return !(fluids.size() == 1 && masks.get(0) == ALL);
        }

        PaneFill<F> resolve(boolean armN, boolean armS, boolean armW, boolean armE) {
            int count = fluids.size();
            int[] filled = new int[count];
            int claimed = 0;
            int conflicts = 0;
            for (int i = 0; i < count; i++) {
                filled[i] = flood(masks.get(i), armN, armS, armW, armE);
                conflicts |= claimed & filled[i];
                claimed |= filled[i];
            }
            // Flooded regions are whole open spaces, so two fluids that overlap share the whole space: leave it empty
            Object[] quarters = new Object[4];
            boolean any = false;
            for (int i = 0; i < count; i++) {
                int mask = filled[i] & ~conflicts;
                for (int q = 0; q < 4; q++) {
                    if ((mask & (1 << q)) != 0) {
                        quarters[q] = fluids.get(i);
                        any = true;
                    }
                }
            }
            return any ? new PaneFill<>(quarters) : PaneFill.<F>empty();
        }
    }
}
