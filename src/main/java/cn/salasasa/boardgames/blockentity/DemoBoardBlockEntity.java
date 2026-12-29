package cn.salasasa.boardgames.blockentity;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import cn.salasasa.boardgames.engine.DemoBoardLayout.Cell;
import net.minecraft.core.BlockPos;
//? if >=1.20.5 {
import net.minecraft.core.HolderLookup;
//?}
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Block entity for the universal floor-standing Demo Board (演示挂盘).
 * Independently preserves the board layout of EVERY supported game mode (Shogi, Go 19/13/9, Xiangqi)
 * when switching modes. Reserved pieces remain in the saved game and are hidden in live snapshots.
 */
public class DemoBoardBlockEntity extends BlockEntity {
    public static final BoardGameType[] DEMO_MODES = {
            BoardGameType.GO_19,
            BoardGameType.GO_13,
            BoardGameType.GO_9,
            BoardGameType.SHOGI,
            BoardGameType.XIANGQI,
            BoardGameType.CHESS
    };

    private BoardGameType activeType = BoardGameType.GO_19;
    private int modeRevision;
    private final EnumMap<BoardGameType, int[][]> savedBoards = new EnumMap<>(BoardGameType.class);
    private final Set<Cell> lifted = new HashSet<>();
    private final Map<UUID, Carry> carried = new HashMap<>();
    private CompoundTag visibleCarries = new CompoundTag();

    private record Carry(Cell origin, int code) {}

    public DemoBoardBlockEntity(BlockPos pos, BlockState state) {
        super(BoardGamesMod.DEMO_BOARD_BE, pos, state);
        for (BoardGameType t : DEMO_MODES) {
            savedBoards.put(t, createInitialBoard(t));
        }
    }

    @Override
    public void setLevel(Level level) {
        Level previous = this.level;
        if (previous != null && previous != level) {
            LevelBoardIndex.removeDemoBoard(previous, this);
        }
        super.setLevel(level);
        if (level != null && !isRemoved()) {
            LevelBoardIndex.addDemoBoard(level, this);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (this.level != null) {
            LevelBoardIndex.addDemoBoard(this.level, this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null) {
            LevelBoardIndex.removeDemoBoard(this.level, this);
        }
    }

    private static int[][] createInitialBoard(BoardGameType t) {
        if (t.isGoOrGomoku()) {
            return new int[t.height][t.width];
        }
        BoardState snap = BoardGameEngine.create(t).snapshot();
        int[][] copy = new int[t.height][t.width];
        for (int y = 0; y < t.height; y++) {
            System.arraycopy(snap.cells[y], 0, copy[y], 0, t.width);
        }
        return copy;
    }

    public BoardGameType getActiveType() {
        return activeType;
    }

    public int modeRevision() {
        return modeRevision;
    }

    public int visibleCarry(UUID player) {
        //? if >=1.21.5 {
        /*return visibleCarries.getIntOr(player.toString(), 0);
        *///?} else {
        return visibleCarries.getInt(player.toString());
        //?}
    }

    public int[][] getActiveBoard() {
        var board = activeBoard();
        if (lifted.isEmpty()) return board;
        int[][] visible = board.clone();
        for (int row = 0; row < visible.length; row++) visible[row] = visible[row].clone();
        for (Cell cell : lifted) visible[cell.row()][cell.column()] = 0;
        return visible;
    }

    private int[][] activeBoard() {
        return savedBoards.computeIfAbsent(activeType, DemoBoardBlockEntity::createInitialBoard);
    }

    public int pieceAt(int x, int y) {
        return visiblePiece(new Cell(x, y));
    }

    private int visiblePiece(Cell cell) {
        return contains(cell) && !lifted.contains(cell) ? activeBoard()[cell.row()][cell.column()] : 0;
    }

    private boolean contains(Cell cell) {
        return cell.column() >= 0 && cell.column() < activeType.width && cell.row() >= 0 && cell.row() < activeType.height;
    }

    public void cyclePrimaryType() {
        BoardGameType next = switch (activeType) {
            case SHOGI -> BoardGameType.GO_19;
            case GO_19, GO_13, GO_9, GOMOKU, GOMOKU_LEGACY -> BoardGameType.XIANGQI;
            case XIANGQI -> BoardGameType.CHESS;
            case CHESS -> BoardGameType.SHOGI;
        };
        switchType(next);
    }

    public void switchType(BoardGameType next) {
        if (next == null || next.isGomoku()) return;
        // Current board stays intact in savedBoards; just switch activeType!
        savedBoards.computeIfAbsent(next, DemoBoardBlockEntity::createInitialBoard);
        lifted.clear();
        carried.clear();
        this.activeType = next;
        modeRevision++;
        sync();
    }

    public int pickUp(UUID player, Cell cell, int rackPiece) {
        if (carried.containsKey(player)) return 0;
        int code = cell == null ? rackPiece : visiblePiece(cell);
        if (!DemoBoardLayout.validPiece(activeType, code)) return 0;
        if (cell != null) lifted.add(cell);
        carried.put(player, new Carry(cell, code));
        sync();
        return code;
    }

    public boolean finishCarry(UUID player, Cell destination) {
        Carry carry = carried.get(player);
        if (carry == null) return false;
        int[][] board = activeBoard();
        Cell origin = carry.origin();
        if (destination != null && (!contains(destination) || !destination.equals(origin)
                && board[destination.row()][destination.column()] != 0)) return false;
        if (origin != null) {
            lifted.remove(origin);
            board[origin.row()][origin.column()] = 0;
        }
        if (destination != null) board[destination.row()][destination.column()] = carry.code();
        carried.remove(player);
        sync();
        return true;
    }

    public void cancelCarry(UUID player, int revision) {
        if (revision != modeRevision) return;
        Carry carry = carried.remove(player);
        if (carry == null) return;
        if (carry.origin() != null) lifted.remove(carry.origin());
        sync();
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel serverLevel && !isRemoved()) {
            var packet = getUpdatePacket();
            if (packet != null) {
                for (var player : serverLevel.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition.getX() >> 4, worldPosition.getZ() >> 4), false)) {
                    player.connection.send(packet);
                }
            }
        }
    }

    private static String encodeGrid(int[][] b) {
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < b.length; y++) {
            for (int x = 0; x < b[0].length; x++) {
                if (x > 0 || y > 0) sb.append(',');
                sb.append(b[y][x]);
            }
        }
        return sb.toString();
    }

    private static int[][] decodeGrid(BoardGameType t, String data) {
        int[][] b = new int[t.height][t.width];
        if (data == null || data.isEmpty()) return b;
        String[] nums = data.split(",");
        if (nums.length == t.width * t.height) {
            for (int i = 0; i < nums.length; i++) {
                try {
                    int code = Integer.parseInt(nums[i]);
                    if (DemoBoardLayout.validPiece(t, code)) b[i / t.width][i % t.width] = code;
                } catch (NumberFormatException ignored) {}
            }
        }
        return b;
    }

    //? if >=1.21.6 {
    /*@Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putString("ActiveType", activeType.id);
        output.putInt("ModeRevision", modeRevision);
        var boardsOut = output.child("SavedBoards");
        for (Map.Entry<BoardGameType, int[][]> entry : savedBoards.entrySet()) {
            boardsOut.putString(entry.getKey().id, encodeGrid(entry.getValue()));
        }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        modeRevision = input.getIntOr("ModeRevision", 0);
        visibleCarries = input.read("VisibleCarries", CompoundTag.CODEC).orElseGet(CompoundTag::new);
        String activeId = input.getStringOr("ActiveType", "");
        if (!activeId.isEmpty()) {
            BoardGameType parsed = BoardGameType.byId(activeId);
            if (parsed != null) activeType = parsed;
        }
        input.child("SavedBoards").ifPresent(boardsIn -> {
            for (BoardGameType t : DEMO_MODES) {
                boardsIn.getString(t.id).ifPresent(data -> savedBoards.put(t, decodeGrid(t, data)));
            }
        });
    }
    *///?} else if >=1.20.5 {
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeDemoNbt(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readDemoNbt(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return buildUpdateTag();
    }
    //?} else {
    /*@Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeDemoNbt(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readDemoNbt(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return buildUpdateTag();
    }
    *///?}

    //? if <1.21.6 {
    private void writeDemoNbt(CompoundTag tag) {
        tag.putString("ActiveType", activeType.id);
        tag.putInt("ModeRevision", modeRevision);
        CompoundTag boardsTag = new CompoundTag();
        for (Map.Entry<BoardGameType, int[][]> entry : savedBoards.entrySet()) {
            boardsTag.putString(entry.getKey().id, encodeGrid(entry.getValue()));
        }
        tag.put("SavedBoards", boardsTag);
    }

    private void readDemoNbt(CompoundTag tag) {
        modeRevision = tag.getInt("ModeRevision");
        visibleCarries = tag.getCompound("VisibleCarries");
        if (tag.contains("ActiveType")) {
            BoardGameType parsed = BoardGameType.byId(tag.getString("ActiveType"));
            if (parsed != null) activeType = parsed;
        }
        if (tag.contains("SavedBoards")) {
            CompoundTag boardsTag = tag.getCompound("SavedBoards");
            for (BoardGameType t : DEMO_MODES) {
                if (boardsTag.contains(t.id)) {
                    savedBoards.put(t, decodeGrid(t, boardsTag.getString(t.id)));
                }
            }
        }
    }
    //?}

    private CompoundTag buildUpdateTag() {
        var tag = new CompoundTag();
        tag.putString("ActiveType", activeType.id);
        tag.putInt("ModeRevision", modeRevision);
        var boards = new CompoundTag();
        boards.putString(activeType.id, encodeGrid(getActiveBoard()));
        tag.put("SavedBoards", boards);
        var carries = new CompoundTag();
        carried.forEach((player, carry) -> carries.putInt(player.toString(), carry.code()));
        tag.put("VisibleCarries", carries);
        return tag;
    }

    //? if >=1.21.6 {
    /*@Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return buildUpdateTag();
    }
    *///?}

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
