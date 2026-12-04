/*
 * Sovereign Seasons - Advanced Minecraft Seasonal Mechanics Plugin
 * Copyright (C) 2026 Cristian (@Consterna) <cristianguerrero1958@outlook.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.sovereignseasons.pantry.cellar;

import com.sovereignseasons.pantry.config.PantryConfig;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Openable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CellarDetectorTest {
    private PantryConfig config;
    private CellarDetector detector;

    private final Map<String, Material> blocks = new HashMap<>();
    private final Map<String, Integer> skyLight = new HashMap<>();
    private final AtomicBoolean chunksLoaded = new AtomicBoolean(true);
    private final AtomicInteger blockLookups = new AtomicInteger();
    private World world;

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    private static int[] parseKey(String key) {
        try {
            String[] parts = key.split(",");
            return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @BeforeEach
    void setup() {
        config = new PantryConfig(null);
        detector = new CellarDetector(config);
        UUID uid = UUID.randomUUID();
        world = (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUID" -> uid;
                    case "getName" -> "world";
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "isChunkLoaded" -> chunksLoaded.get();
                    case "getBlockAt" -> {
                        if (args.length == 3) {
                            blockLookups.incrementAndGet();
                            yield block((int) args[0], (int) args[1], (int) args[2]);
                        }
                        yield null;
                    }
                    case "hashCode" -> uid.hashCode();
                    case "equals" -> args[0] == proxy;
                    default -> null;
                }
        );
    }

    private Block block(int x, int y, int z) {
        String k = key(x, y, z);
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> blocks.getOrDefault(k, Material.AIR);
                    case "getLightFromSky" -> (byte) (int) skyLight.getOrDefault(k, 0);
                    case "getX" -> x;
                    case "getY" -> y;
                    case "getZ" -> z;
                    default -> null;
                }
        );
    }

    private void roof(int x, int z, int fromY, int count, Material material) {
        for (int i = 0; i < count; i++) {
            blocks.put(key(x, fromY + i, z), material);
        }
    }

    private Location at(int x, int y, int z) {
        return new Location(world, x, y, z);
    }

    @Test
    @DisplayName("Dark room under three solid blocks is a cellar")
    void shouldDetectCoveredCellar() {
        roof(0, 0, 65, 3, Material.STONE);
        CellarReport report = detector.inspect(at(0, 64, 0));
        assertThat(report.cellar()).isTrue();
        assertThat(report.roofBlocks()).isEqualTo(3);
        assertThat(report.maxSkyLight()).isZero();
        assertThat(report.failureReason()).isNull();
    }

    @Test
    @DisplayName("A genuinely open neighbour reaching the sky disqualifies the cellar")
    void openNeighbourShouldDisqualify() {
        // Every side sealed except the +x neighbour, left as an unmodeled gap straight to the open sky
        Map<String, Material> sealedExceptGap = new HashMap<>();
        sealedExceptGap.put(key(-1, 64, 0), Material.STONE);
        sealedExceptGap.put(key(0, 65, 0), Material.STONE);
        sealedExceptGap.put(key(0, 63, 0), Material.STONE);
        sealedExceptGap.put(key(0, 64, 1), Material.STONE);
        sealedExceptGap.put(key(0, 64, -1), Material.STONE);

        World world = worldFor(sealedExceptGap, Map.of());
        CellarReport report = new CellarDetector(config).inspect(new Location(world, 0, 64, 0));
        assertThat(report.cellar()).isFalse();
        assertThat(report.failureReason()).contains("paso abierto");
    }

    @Test
    @DisplayName("A solid non-occluding block (slab, stair, bars) seals the search just like a full block")
    void solidNonOccludingBlockShouldSealCellar() {
        // Same shape as the open-neighbour test, but the +x side is a slab instead of a gap: still a wall
        Map<String, Material> sealedWithSlab = new HashMap<>();
        sealedWithSlab.put(key(1, 64, 0), Material.STONE_SLAB);
        sealedWithSlab.put(key(-1, 64, 0), Material.STONE);
        sealedWithSlab.put(key(0, 65, 0), Material.STONE);
        sealedWithSlab.put(key(0, 63, 0), Material.STONE);
        sealedWithSlab.put(key(0, 64, 1), Material.STONE);
        sealedWithSlab.put(key(0, 64, -1), Material.STONE);

        World world = worldFor(sealedWithSlab, Map.of());
        PantryConfig deepConfig = new PantryConfig(null);
        deepConfig.setDeepY(70); // isolates the sky-leak mechanism from the roof/depth requirement
        CellarReport report = new CellarDetector(deepConfig).inspect(new Location(world, 0, 64, 0));
        assertThat(report.cellar()).isTrue();
        assertThat(report.failureReason()).isNull();
    }

    @Test
    @DisplayName("Thin roofs only qualify below the deep Y level")
    void thinRoofShouldRequireDepth() {
        roof(0, 0, 65, 1, Material.OAK_PLANKS);
        assertThat(detector.inspect(at(0, 64, 0)).cellar()).isFalse();

        roof(0, 0, 31, 1, Material.OAK_PLANKS);
        CellarReport deep = detector.inspect(at(0, 30, 0));
        assertThat(deep.cellar()).isTrue();
        assertThat(deep.deep()).isTrue();
    }

    @Test
    @DisplayName("Non-solid blocks such as glass panes or torches do not count as roof")
    void nonSolidBlocksShouldNotCount() {
        roof(0, 0, 65, 3, Material.TORCH);
        assertThat(detector.inspect(at(0, 64, 0)).roofBlocks()).isZero();
    }

    @Test
    @DisplayName("Ice within the radius is reported as an ice box independently of the cellar")
    void shouldDetectIceBox() {
        blocks.put(key(2, 63, -2), Material.PACKED_ICE);
        CellarReport report = detector.inspect(at(0, 64, 0));
        assertThat(report.iceNearby()).isTrue();
        assertThat(report.iceMaterial()).isEqualTo(Material.PACKED_ICE);

        blocks.clear();
        blocks.put(key(3, 64, 0), Material.BLUE_ICE); // outside radius 2
        assertThat(detector.inspect(at(10, 64, 10)).iceNearby()).isFalse();
    }

    @Test
    @DisplayName("Results are cached and invalidated when nearby blocks change")
    void shouldCacheAndInvalidate() {
        roof(0, 0, 65, 3, Material.STONE);
        assertThat(detector.inspect(at(0, 64, 0)).fromCache()).isFalse();
        int lookups = blockLookups.get();
        CellarReport cached = detector.inspect(at(0, 64, 0));
        assertThat(cached.fromCache()).isTrue();
        assertThat(cached.cellar()).isTrue();
        assertThat(blockLookups.get()).isEqualTo(lookups);
        assertThat(detector.getCacheHits()).isEqualTo(1);

        // Breaking the roof 10 blocks above invalidates the position below it
        blocks.remove(key(0, 65, 0));
        blocks.remove(key(0, 66, 0));
        detector.invalidateAround(at(0, 74, 0));
        CellarReport fresh = detector.inspect(at(0, 64, 0));
        assertThat(fresh.fromCache()).isFalse();
        assertThat(fresh.cellar()).isFalse();
    }

    @Test
    @DisplayName("Unloaded chunks, invalid heights and null locations fail safely without block lookups")
    void shouldFailSafely() {
        chunksLoaded.set(false);
        CellarReport unloaded = detector.inspect(at(0, 64, 0));
        assertThat(unloaded.cellar()).isFalse();
        assertThat(unloaded.failureReason()).contains("chunk");
        assertThat(blockLookups.get()).isZero();

        chunksLoaded.set(true);
        assertThat(detector.inspect(at(0, 400, 0)).failureReason()).contains("límites");
        assertThat(detector.inspect(null).cellar()).isFalse();
        assertThat(detector.inspect(new Location(null, 0, 0, 0)).cellar()).isFalse();
        detector.invalidateAround(null);
    }

    @Test
    @DisplayName("A closed door at the end of a sealed corridor keeps the cellar valid")
    void closedDoorShouldSealCellar() {
        CellarReport report = evaluateCorridorWithDoor(false);
        assertThat(report.cellar()).isTrue();
        assertThat(report.failureReason()).isNull();
    }

    @Test
    @DisplayName("An open door leading outside disqualifies the cellar even with zero sampled sky light")
    void openDoorShouldLeakSky() {
        CellarReport report = evaluateCorridorWithDoor(true);
        assertThat(report.cellar()).isFalse();
        assertThat(report.failureReason()).contains("paso abierto");
    }

    /**
     * Builds a sealed 1-wide, 2-tall corridor (floor/ceiling/side walls on every segment) with a single
     * door at its far end; everything beyond the door is left unmodeled (open sky). The query sits inside
     * the corridor, deep enough that only the open-path-to-sky check (not roof/depth) can disqualify it.
     */
    private CellarReport evaluateCorridorWithDoor(boolean doorOpen) {
        Map<String, Material> corridorBlocks = new HashMap<>();
        String doorKeyLower = key(0, 10, -2);
        String doorKeyUpper = key(0, 11, -2);

        // Corridor cells at z=0 (query's row) and z=-1, sealed on every side except the door at z=-2
        for (int cz : new int[]{0, -1}) {
            corridorBlocks.put(key(0, 9, cz), Material.STONE);  // floor
            corridorBlocks.put(key(0, 12, cz), Material.STONE); // ceiling
            corridorBlocks.put(key(-1, 10, cz), Material.STONE);
            corridorBlocks.put(key(-1, 11, cz), Material.STONE);
            corridorBlocks.put(key(1, 10, cz), Material.STONE);
            corridorBlocks.put(key(1, 11, cz), Material.STONE);
        }
        corridorBlocks.put(key(0, 10, 1), Material.STONE); // seals the far end, opposite the door
        corridorBlocks.put(key(0, 11, 1), Material.STONE);
        corridorBlocks.put(doorKeyLower, Material.OAK_DOOR);
        corridorBlocks.put(doorKeyUpper, Material.OAK_DOOR);

        Map<String, Boolean> openStates = Map.of(doorKeyLower, doorOpen, doorKeyUpper, doorOpen);
        PantryConfig corridorConfig = new PantryConfig(null);
        corridorConfig.setDeepY(40); // query sits at Y=10, well below: depth alone should suffice if not for the door
        CellarDetector corridorDetector = new CellarDetector(corridorConfig);
        return corridorDetector.inspect(new Location(worldFor(corridorBlocks, openStates), 0, 10, 0));
    }

    /**
     * A standalone, heightmap-aware World mock: every placed block is solid for occlusion purposes except
     * doors/trapdoors/gates (whose open/closed state comes from {@code openStates}), and any column with
     * nothing placed in it reads as open sky, matching how an unbuilt area of a real world would look.
     */
    private World worldFor(Map<String, Material> placedBlocks, Map<String, Boolean> openStates) {
        UUID uid = UUID.randomUUID();
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUID" -> uid;
                    case "getName" -> "standalone_world";
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "isChunkLoaded" -> true;
                    case "getBlockAt" -> {
                        if (args.length == 3) {
                            yield blockFor(placedBlocks, openStates, (int) args[0], (int) args[1], (int) args[2]);
                        }
                        yield null;
                    }
                    case "getHighestBlockYAt" -> {
                        int cx = (int) args[0];
                        int cz = (int) args[1];
                        int highest = -64;
                        for (Map.Entry<String, Material> entry : placedBlocks.entrySet()) {
                            int[] pos = parseKey(entry.getKey());
                            if (pos != null && pos[0] == cx && pos[2] == cz) {
                                highest = Math.max(highest, pos[1]);
                            }
                        }
                        yield highest;
                    }
                    case "hashCode" -> uid.hashCode();
                    case "equals" -> args[0] == proxy;
                    default -> null;
                }
        );
    }

    private static Block blockFor(Map<String, Material> placedBlocks, Map<String, Boolean> openStates, int x, int y, int z) {
        String k = key(x, y, z);
        Material mat = placedBlocks.getOrDefault(k, Material.AIR);
        Boolean open = openStates.get(k);
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> mat;
                    case "getLightFromSky" -> (byte) 0;
                    case "getX" -> x;
                    case "getY" -> y;
                    case "getZ" -> z;
                    case "getBlockData" -> open == null ? null
                            : (Openable) Proxy.newProxyInstance(
                                    Openable.class.getClassLoader(),
                                    new Class<?>[]{Openable.class, BlockData.class},
                                    (p, m, a) -> switch (m.getName()) {
                                        case "isOpen" -> open;
                                        default -> null;
                                    });
                    default -> null;
                }
        );
    }

    @Test
    @DisplayName("Disabling cellars in config always reports no cellar")
    void disabledCellarsShouldNeverQualify() {
        config.setCellarEnabled(false);
        roof(0, 0, 65, 5, Material.STONE);
        CellarReport report = detector.inspect(at(0, 64, 0));
        assertThat(report.cellar()).isFalse();
        assertThat(report.failureReason()).contains("desactivadas");
    }
}
