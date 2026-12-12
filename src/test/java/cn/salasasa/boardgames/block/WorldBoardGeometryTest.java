package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldBoardGeometryTest {
    @Test
    void boardCentersAndBothRacksMapBackToTheSamePieces() {
        for (var type : BoardGameType.values()) {
            for (int row = 0; row < type.height; row++) {
                for (int column = 0; column < type.width; column++) {
                    assertEquals(new DemoBoardLayout.Cell(column, row), DemoBoardLayout.cellAt(type,
                            DemoBoardLayout.x(type, column), DemoBoardLayout.y(type, row)));
                }
            }
            int[] pieces = DemoBoardLayout.rack(type);
            if (type.isGoOrGomoku()) assertArrayEquals(new int[] {1, 1, 1}, pieces);
            else assertEquals(pieces.length, java.util.Arrays.stream(pieces).distinct().count());
            for (int i = 0; i < pieces.length; i++) {
                float y = DemoBoardLayout.rackY(type, i);
                float leftX = DemoBoardLayout.rackX(false);
                float rightX = DemoBoardLayout.rackX(true);
                assertEquals(pieces[i], DemoBoardLayout.rackPiece(type, leftX, y));
                assertEquals(-pieces[i], DemoBoardLayout.rackPiece(type, rightX, y));
                assertNull(DemoBoardLayout.cellAt(type, rightX, y));
            }
            assertEquals(0, DemoBoardLayout.rackPiece(type, 0, 1.4));
            assertFalse(DemoBoardLayout.validPiece(type, Integer.MIN_VALUE));
        }
    }

    @Test
    void isolatedTableHasTwoBlockCollisionAndChairsClearItsOverhang() {
        var table = FurnitureLayout.footprint(0, false, false, false, false);
        var bounds = FurnitureLayout.shape(table).bounds();
        assertEquals(-0.5, bounds.minX);
        assertEquals(-0.5, bounds.minZ);
        assertEquals(1.5, bounds.maxX);
        assertEquals(1.5, bounds.maxZ);
        assertEquals(4, Integer.bitCount(table.corners()));
        var chair = FurnitureLayout.chairPosition(BlockPos.ZERO, Direction.SOUTH);
        assertEquals(0.10, chair.z - FurnitureLayout.CHAIR_WIDTH / 2 - bounds.maxZ, 0.0001);
    }

    @Test
    void adjacentAndDiagonalSurfacesShareEachOverlappingTileExactlyOnce() {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) continue;
                int other = 1 << ((dz + 1) * 3 + dx + 1);
                int inverse = 1 << ((1 - dz) * 3 + 1 - dx);
                var first = FurnitureLayout.footprint(other, dz < 0 && dx == 0, dx > 0 && dz == 0,
                        dz > 0 && dx == 0, dx < 0 && dz == 0);
                var second = FurnitureLayout.footprint(inverse, dz > 0 && dx == 0, dx < 0 && dz == 0,
                        dz < 0 && dx == 0, dx > 0 && dz == 0);
                for (int z = 0; z < 4; z++) {
                    for (int x = 0; x < 4; x++) {
                        int ox = x - 2 * dx, oz = z - 2 * dz;
                        if (ox >= 0 && ox < 4 && oz >= 0 && oz < 4) {
                            assertNotEquals(first.owns(x, z), second.owns(ox, oz));
                        } else assertTrue(first.owns(x, z));
                    }
                }
            }
        }
        var distantJoin = FurnitureLayout.footprint(0, false, true, false, false);
        assertEquals(16, Integer.bitCount(distantJoin.cells()));
        assertFalse(distantJoin.hasLeg(1, 0));
        assertFalse(distantJoin.hasLeg(1, 1));
    }
}
