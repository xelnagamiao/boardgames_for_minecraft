package cn.salasasa.boardgames.blockentity;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.api.BoardGameEvents;
import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.WorldSpaceRay;
import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.OpeningDraw;
import cn.salasasa.boardgames.engine.go.GoGomokuEngine;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import cn.salasasa.boardgames.engine.chess.ChessEngine;
import cn.salasasa.boardgames.entity.BoardSeatEntity;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if >=1.20.5 {
import net.minecraft.core.HolderLookup;
//?}
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Authoritative in-world board game table state.
 * Decouples match state from seated players so anyone can spectate, dismount, or take over seamlessly.
 */
public class BoardGameBlockEntity extends BlockEntity {
    private BoardGameType gameType;
    private BoardGameEngine engine;
    private BoardState boardSnapshot;
    private int firstSeat;
    private boolean openingDecided;
    private boolean guessing;
    // Only the phase and the assigned seats travel to the client until both players commit.
    private boolean choosingCount;
    private int hiddenWhiteCount;
    private int openingGuess;
    private int openingGuesser = -1;
    private int openingFaces;
    private long openingEnd;
    @Nullable private UUID seat0Uuid;
    @Nullable private UUID seat1Uuid;
    private String seat0Name = "";
    private String seat1Name = "";
    /** Pending mutual-consent request ("UNDO" or "RESET") when opponent is seated. */
    private String pendingRequestType = "";
    private int pendingRequestSide = -1;
    /** World gameTime tick when solo undo/reset unlocks after an opponent leaves mid-match (30s = 600 ticks). */
    private long soloUnlockTick = 0L;

    public BoardGameBlockEntity(BlockPos pos, BlockState state) {
        super(BoardGamesMod.BOARD_TABLE_BE, pos, state);
        if (state.getBlock() instanceof BoardTableBlock tableBlock) {
            this.gameType = tableBlock.getDefaultGameType();
        } else {
            this.gameType = BoardGameType.GO_19;
        }
        this.engine = BoardGameEngine.create(this.gameType);
    }

    private boolean tracksOverhang() {
        return getBlockState().getBlock() instanceof BoardTableBlock tableBlock && tableBlock.hasChessOverhang();
    }

    @Override
    public void setLevel(Level level) {
        Level previous = this.level;
        if (previous != null && previous != level) {
            LevelBoardIndex.removeOverhangTarget(previous, this);
        }
        super.setLevel(level);
        if (level != null && !isRemoved() && tracksOverhang()) {
            LevelBoardIndex.addOverhangTarget(level, this);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (this.level != null && tracksOverhang()) {
            LevelBoardIndex.addOverhangTarget(this.level, this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null) {
            LevelBoardIndex.removeOverhangTarget(this.level, this);
        }
    }

    public BoardGameType getGameType() {
        return gameType;
    }

    public BoardGameEngine getEngine() {
        return engine;
    }

    public BoardState getBoardState() {
        if (boardSnapshot == null) boardSnapshot = engine.snapshot();
        return boardSnapshot;
    }

    public int physicalSeatFor(int side) { return side ^ firstSeat; }

    public boolean canPlay(int physicalSeat, int side) {
        if (physicalSeat < 0 || isDecidingFirst()) return false;
        int turnSeat = physicalSeatFor(side);
        return gameType == BoardGameType.XIANGQI || physicalSeat == turnSeat || getSeatUuid(turnSeat) == null;
    }

    public Direction boardFacing() {
        Direction facing = getBlockState().getValue(BoardTableBlock.FACING);
        return firstSeat == 0 ? facing : facing.getOpposite();
    }

    public boolean isGuessingFirst() { return guessing; }

    public boolean isChoosingCount() { return choosingCount; }

    public boolean isDecidingFirst() {
        return guessing || level != null && openingEnd > level.getGameTime();
    }

    public int openingFaces() { return openingFaces; }
    public int openingGuess() { return openingGuess; }
    public int openingGuesser() { return openingGuesser; }

    public boolean canStartOpening(int physicalSeat) {
        BoardState state = getBoardState();
        return physicalSeat >= 0 && getSeatUuid(physicalSeat) != null
                && pendingRequestType.isEmpty() && !openingDecided && !guessing && openingEnd == 0
                && state.moveCount == 0 && state.winner < 0
                && gameType != BoardGameType.XIANGQI
                && !(engine instanceof GoGomokuEngine go && go.isScoringMode());
    }

    public float openingElapsed(float partialTick) {
        return level == null || openingEnd == 0 ? Float.POSITIVE_INFINITY
                : level.getGameTime() + partialTick - (openingEnd - OpeningDraw.REVEAL_TICKS);
    }

    /** Board surface and seated camera framing for optional broadcast integration. */
    public double[] getBroadcastCameraFraming() {
        var state = getBlockState();
        double surface = state.getBlock() instanceof BoardTableBlock board ? board.getTableTopY(state) : 0;
        return new double[]{surface, gameType.cameraBack(), gameType.cameraHeight(), BoardGameType.BOARD_CAMERA_FOV};
    }

    @Nullable
    public UUID getSeatUuid(int side) {
        return side == 0 ? seat0Uuid : seat1Uuid;
    }

    public String getSeatName(int side) {
        return side == 0 ? seat0Name : seat1Name;
    }

    public int findSeatOf(UUID playerUuid) {
        if (playerUuid == null) return -1;
        if (playerUuid.equals(seat0Uuid)) return 0;
        if (playerUuid.equals(seat1Uuid)) return 1;
        return -1;
    }

    public String getPendingRequestType() {
        return pendingRequestType;
    }

    public int getPendingRequestSide() {
        return pendingRequestSide;
    }

    public int getSoloCooldownSeconds() {
        if (level == null || soloUnlockTick <= 0L) return 0;
        if (seat0Uuid != null && seat1Uuid != null) return 0;
        long remTicks = soloUnlockTick - level.getGameTime();
        if (remTicks <= 0L) return 0;
        return (int) Math.min(30L, (remTicks + 19L) / 20L);
    }

    public void confirmSeatOccupant(int side, UUID uuid, String name) {
        boolean changed = false;
        if (side == 0) {
            if (!uuid.equals(seat0Uuid) || !name.equals(seat0Name)) {
                seat0Uuid = uuid;
                seat0Name = name;
                changed = true;
            }
        } else if (side == 1) {
            if (!uuid.equals(seat1Uuid) || !name.equals(seat1Name)) {
                seat1Uuid = uuid;
                seat1Name = name;
                changed = true;
            }
        }
        if (seat0Uuid != null && seat1Uuid != null && soloUnlockTick > 0L) {
            soloUnlockTick = 0L;
            changed = true;
        }
        if (changed) {
            syncToClients();
        }
    }

    public void clearSeat(int side) {
        boolean changed = false;
        boolean otherSeated = (side == 0) ? (seat1Uuid != null) : (seat0Uuid != null);
        if (side == 0 && (seat0Uuid != null || !seat0Name.isEmpty())) {
            seat0Uuid = null;
            seat0Name = "";
            changed = true;
        } else if (side == 1 && (seat1Uuid != null || !seat1Name.isEmpty())) {
            seat1Uuid = null;
            seat1Name = "";
            changed = true;
        }
        if (changed) {
            if (guessing) {
                guessing = choosingCount = false;
                openingGuesser = -1;
                hiddenWhiteCount = 0;
            }
            // Opponent left mid-match while the other player is still seated -> 30s protection cooldown!
            if (otherSeated && level != null && !level.isClientSide()) {
                soloUnlockTick = level.getGameTime() + 600L;
            } else if (!otherSeated) {
                soloUnlockTick = 0L;
            }
            if (!pendingRequestType.isEmpty()) {
                pendingRequestType = "";
                pendingRequestSide = -1;
            }
            syncToClients();
        }
    }

    public void ensureZabutons() {
        if (level == null || level.isClientSide()) return;
        if (gameType != BoardGameType.SHOGI && !gameType.isGoOrGomoku()) return;
        Direction facing = getBlockState().getValue(BoardTableBlock.FACING);
        double offset = gameType.isGoOrGomoku() ? 1.06 : 0.86;
        for (int side = 0; side <= 1; side++) {
            if (findZabutonEntity(side) != null) continue;
            Direction seatDir = side == 0 ? facing : facing.getOpposite();
            Vec3 seatPos = new Vec3(
                    worldPosition.getX() + 0.5 + seatDir.getStepX() * offset,
                    worldPosition.getY(),
                    worldPosition.getZ() + 0.5 + seatDir.getStepZ() * offset
            );
            float yaw = seatDir.getOpposite().toYRot();
            BoardSeatEntity zabuton = BoardSeatEntity.create(level, worldPosition, side, seatPos, yaw, true);
            level.addFreshEntity(zabuton);
        }
    }

    public void removeLinkedSeats() {
        if (level == null || level.isClientSide()) return;
        AABB box = new AABB(worldPosition).inflate(2.5);
        List<BoardSeatEntity> seats = level.getEntitiesOfClass(
                BoardSeatEntity.class, box, s -> worldPosition.equals(s.getTablePos()));
        for (BoardSeatEntity seat : seats) {
            seat.ejectPassengers();
            seat.discard();
        }
    }

    @Nullable
    public BoardSeatEntity findZabutonEntity(int side) {
        if (level == null) return null;
        AABB box = new AABB(worldPosition).inflate(2.5);
        List<BoardSeatEntity> seats = level.getEntitiesOfClass(
                BoardSeatEntity.class, box,
                s -> s.isZabuton() && s.getSide() == side && worldPosition.equals(s.getTablePos()));
        return seats.isEmpty() ? null : seats.get(0);
    }

    public boolean trySitPlayer(ServerPlayer player, int preferredSide) {
        if (level == null || level.isClientSide()) return false;
        int current = findSeatOf(player.getUUID());
        if (current >= 0) return true;

        int target = preferredSide;
        if (target != 0 && target != 1) target = 0;
        if (getSeatUuid(target) != null) {
            target = 1 - target;
            if (getSeatUuid(target) != null) {
                player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.seats_full"), true);
                return false;
            }
        }

        var furniturePos = worldPosition.below();
        var furniture = level.getBlockState(furniturePos);
        if (furniture.getBlock() instanceof BoardgameFurnitureTableBlock) {
            BoardgameFurnitureTableBlock.ensureChairs(level, furniturePos, furniture);
            int requested = target;
            var chairs = level.getEntitiesOfClass(BoardSeatEntity.class, new AABB(furniturePos).inflate(2.5),
                    chair -> chair.isChair() && !chair.isVehicle() && furniturePos.equals(chair.getTablePos()));
            var chair = chairs.stream().filter(seat -> seat.getSide() == requested).findFirst()
                    .orElseGet(() -> chairs.stream().filter(seat -> getSeatUuid(seat.getSide()) == null).findFirst().orElse(null));
            if (chair == null) return false;
            chair.interactSeat(player, InteractionHand.MAIN_HAND);
            return player.getVehicle() == chair;
        }

        if (gameType == BoardGameType.SHOGI || gameType.isGoOrGomoku()) {
            ensureZabutons();
            BoardSeatEntity zabuton = findZabutonEntity(target);
            if (zabuton != null && !zabuton.isVehicle()) {
                player.setYRot(zabuton.getYRot());
                player.setYHeadRot(zabuton.getYRot());
                BoardSeatEntity.mountPlayer(player, zabuton);
                confirmSeatOccupant(target, player.getUUID(), player.getName().getString());
                player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.seated_zabuton", seatDisplayComponent(target)), true);
                return true;
            }
            return false;
        }

        Direction facing = getBlockState().getValue(BoardTableBlock.FACING);
        // Side 0 sits on the 'facing' side (looking opposite of facing), side 1 sits opposite.
        Direction seatDir = target == 0 ? facing : facing.getOpposite();
        double offset = 0.78;
        Vec3 seatPos = new Vec3(
                worldPosition.getX() + 0.5 + seatDir.getStepX() * offset,
                worldPosition.getY() + 0.15,
                worldPosition.getZ() + 0.5 + seatDir.getStepZ() * offset
        );
        float yaw = seatDir.getOpposite().toYRot();
        BoardSeatEntity seat = BoardSeatEntity.create(level, worldPosition, target, seatPos, yaw, false);
        level.addFreshEntity(seat);
        BoardSeatEntity.mountPlayer(player, seat);
        confirmSeatOccupant(target, player.getUUID(), player.getName().getString());
        player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.seated_table", seatDisplayComponent(target)), true);
        return true;
    }

    public Component sideDisplayComponent(int side) {
        return switch (gameType) {
            case SHOGI -> Component.translatable(side == 0 ? "boardgames_for_minecraft.side.shogi.0" : "boardgames_for_minecraft.side.shogi.1");
            case XIANGQI -> Component.translatable(side == 0 ? "boardgames_for_minecraft.side.xiangqi.0" : "boardgames_for_minecraft.side.xiangqi.1");
            case CHESS -> Component.translatable("boardgames_for_minecraft.side.chess." + side);
            case GO_19, GO_13, GO_9, GOMOKU, GOMOKU_LEGACY -> Component.translatable(side == 0 ? "boardgames_for_minecraft.side.go.0" : "boardgames_for_minecraft.side.go.1");
        };
    }

    public Component seatDisplayComponent(int physicalSeat) {
        return sideDisplayComponent(physicalSeatFor(physicalSeat));
    }

    private void beginOpening(ServerPlayer starter) {
        int starterSeat = findSeatOf(starter.getUUID());
        if (level == null || level.isClientSide() || !canStartOpening(starterSeat)) return;
        if (gameType.isGoFamily()) {
            guessing = true;
            choosingCount = getSeatUuid(1 - starterSeat) != null;
            var random = ThreadLocalRandom.current();
            openingGuesser = choosingCount ? random.nextInt(2) : starterSeat;
            hiddenWhiteCount = choosingCount ? 0 : random.nextInt(1, OpeningDraw.MAX_NIGIRI + 1);
        } else {
            revealOpening(OpeningDraw.toss(gameType, ThreadLocalRandom.current()));
        }
        syncToClients();
    }

    private void revealOpening(OpeningDraw draw) {
        guessing = choosingCount = false;
        openingGuess = 0;
        hiddenWhiteCount = 0;
        openingDecided = true;
        firstSeat = draw.firstSeat();
        openingGuesser = -1;
        openingFaces = draw.faces();
        openingEnd = level.getGameTime() + OpeningDraw.REVEAL_TICKS;
        level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.15f);
    }

    private void restartOpening() {
        if (gameType == BoardGameType.GOMOKU_LEGACY) {
            gameType = BoardGameType.GOMOKU;
            engine = BoardGameEngine.create(gameType);
        }
        boardSnapshot = null;
        openingDecided = false;
        guessing = choosingCount = false;
        hiddenWhiteCount = openingGuess = openingFaces = 0;
        firstSeat = 0;
        openingEnd = 0;
        openingGuesser = -1;
    }

    public void handleAction(ServerPlayer player, String action, String arg) {
        if (level == null || level.isClientSide()) return;
        if (WorldSpaceRay.distanceSqrInWorld(level, player.position(), Vec3.atCenterOf(worldPosition)) > 64.0) return;

        if (isDecidingFirst() && !action.equals("STAND") && !action.equals("SIT")
                && !action.equals("OPENING_GUESS") && !action.equals("OPENING_COUNT"))
            return;

        switch (action) {
            case "OPENING_START" -> beginOpening(player);
            case "OPENING_COUNT" -> {
                if (!guessing || !choosingCount || findSeatOf(player.getUUID()) != 1 - openingGuesser
                        || !arg.matches("[1-9]|10")) return;
                hiddenWhiteCount = Integer.parseInt(arg);
                choosingCount = false;
                syncToClients();
            }
            case "OPENING_GUESS" -> {
                if (!guessing || choosingCount || findSeatOf(player.getUUID()) != openingGuesser || !List.of("odd", "even").contains(arg)) return;
                boolean odd = "odd".equals(arg);
                revealOpening(OpeningDraw.nigiriForGuesser(hiddenWhiteCount, odd, openingGuesser));
                openingGuess = odd ? 1 : 2;
                syncToClients();
            }
            case "SIT" -> {
                int side = "1".equals(arg) ? 1 : 0;
                trySitPlayer(player, side);
            }
            case "STAND" -> {
                if (player.getVehicle() instanceof BoardSeatEntity seat && seat.resolvedBoardPos().equals(worldPosition)) {
                    player.stopRiding();
                }
            }
            case "MOVE" -> {
                if (findSeatOf(player.getUUID()) < 0) {
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.need_seat"), true);
                    return;
                }
                BoardMove move = BoardMove.decode(arg);
                if (canPlay(findSeatOf(player.getUUID()), getBoardState().turn) && move != null && engine.applyMove(move)) {
                    level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.7f, 1.35f);
                    BoardState after = engine.snapshot();
                    syncToClients();
                    if (after.winner >= 0 && level instanceof ServerLevel serverLevel) {
                        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.1f);
                        BoardGameEvents.fireMatchFinished(serverLevel, worldPosition, gameType, after.winner,
                                getSeatUuid(physicalSeatFor(0)), getSeatUuid(physicalSeatFor(1)), after.statusText);
                    }
                } else {
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.illegal_move"), true);
                }
            }
            case "CHESS_DRAW" -> {
                int seat = findSeatOf(player.getUUID());
                if (!(engine instanceof ChessEngine chess) || seat < 0
                        || !canPlay(seat, chess.turn())) return;
                if (chess.claimDraw()) {
                    syncToClients();
                    if (level instanceof ServerLevel serverLevel) {
                        BoardGameEvents.fireMatchFinished(serverLevel, worldPosition, gameType, 2,
                                getSeatUuid(physicalSeatFor(0)), getSeatUuid(physicalSeatFor(1)), chess.snapshot().statusText);
                    }
                }
            }
            case "PASS" -> {
                if (!canPlay(findSeatOf(player.getUUID()), getBoardState().turn)) return;
                if (engine.applyMove(BoardMove.pass())) {
                    syncToClients();
                }
            }
            case "UNDO" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0) return;
                if (getSeatUuid(1 - seatSide) != null) {
                    // Opponent is seated -> requires opponent consent!
                    pendingRequestType = "UNDO";
                    pendingRequestSide = seatSide;
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.req_sent_undo"), true);
                    syncToClients();
                    return;
                }
                int cd = getSoloCooldownSeconds();
                if (cd > 0) {
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.cooldown_wait", cd), true);
                    return;
                }
                if (engine.undo()) {
                    level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.9f);
                    syncToClients();
                }
            }
            case "RESIGN" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0) return;
                pendingRequestType = "";
                pendingRequestSide = -1;
                engine.resign(physicalSeatFor(seatSide));
                BoardState after = engine.snapshot();
                syncToClients();
                if (after.winner >= 0 && level instanceof ServerLevel serverLevel) {
                    BoardGameEvents.fireMatchFinished(serverLevel, worldPosition, gameType, after.winner,
                            getSeatUuid(physicalSeatFor(0)), getSeatUuid(physicalSeatFor(1)), after.statusText);
                }
            }
            case "RESET" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0 && (seat0Uuid != null || seat1Uuid != null)) return;
                if (seatSide >= 0 && getSeatUuid(1 - seatSide) != null) {
                    // Opponent is seated -> requires opponent consent!
                    pendingRequestType = "RESET";
                    pendingRequestSide = seatSide;
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.req_sent_reset"), true);
                    syncToClients();
                    return;
                }
                int cd = getSoloCooldownSeconds();
                if (cd > 0) {
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.cooldown_wait", cd), true);
                    return;
                }
                pendingRequestType = "";
                pendingRequestSide = -1;
                engine.reset();
                restartOpening();
                level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 0.8f);
                syncToClients();
            }
            case "APPROVE_REQ" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0 || pendingRequestType.isEmpty() || seatSide == pendingRequestSide) return;
                String req = pendingRequestType;
                pendingRequestType = "";
                pendingRequestSide = -1;
                if ("UNDO".equals(req)) {
                    if (engine.undo()) {
                        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.9f);
                    }
                } else if ("RESET".equals(req)) {
                    engine.reset();
                    restartOpening();
                    level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 0.8f);
                } else if (req.startsWith("SWITCH:") && gameType.isGoOrGomoku()) {
                    BoardGameType nextType = BoardGameType.byId(req.substring("SWITCH:".length()));
                    if (nextType.isGoOrGomoku()) {
                        this.gameType = nextType;
                        this.engine = BoardGameEngine.create(nextType);
                        restartOpening();
                        level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.0f);
                    }
                }
                syncToClients();
            }
            case "REJECT_REQ" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0 || pendingRequestType.isEmpty() || seatSide == pendingRequestSide) return;
                pendingRequestType = "";
                pendingRequestSide = -1;
                syncToClients();
            }
            case "SWITCH_MODE" -> {
                if (!gameType.isGoOrGomoku()) return;
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0 && (seat0Uuid != null || seat1Uuid != null)) return;
                BoardGameType nextType = BoardGameType.byId(arg);
                if (!nextType.isGoOrGomoku() || nextType == this.gameType) return;

                if (seatSide >= 0 && getSeatUuid(1 - seatSide) != null) {
                    // Opponent is seated -> requires opponent consent!
                    pendingRequestType = "SWITCH:" + nextType.id;
                    pendingRequestSide = seatSide;
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.req_sent_switch"), true);
                    syncToClients();
                    return;
                }
                int cd = getSoloCooldownSeconds();
                if (cd > 0) {
                    player.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.cooldown_wait", cd), true);
                    return;
                }
                pendingRequestType = "";
                pendingRequestSide = -1;
                this.gameType = nextType;
                this.engine = BoardGameEngine.create(nextType);
                restartOpening();
                level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.0f);
                syncToClients();
            }
            // ---- Go Interactive Scoring Phase (数子 / 标记死子与双方确认) ----
            case "SCORE_ENTER" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof GoGomokuEngine go) || !gameType.isGoFamily()) return;
                go.enterScoringMode();
                syncToClients();
            }
            case "SCORE_TOGGLE_DEAD" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof GoGomokuEngine go)) return;
                String[] p = arg.split(",");
                if (p.length == 2 && go.toggleDeadGroup(Integer.parseInt(p[0]), Integer.parseInt(p[1]))) {
                    level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 1.15f);
                    syncToClients();
                }
            }
            case "SCORE_CONFIRM" -> {
                int seatSide = findSeatOf(player.getUUID());
                if (seatSide < 0 || !(engine instanceof GoGomokuEngine go)) return;
                boolean opponentSeated = getSeatUuid(1 - seatSide) != null;
                if (go.confirmScoring(physicalSeatFor(seatSide), opponentSeated)) {
                    BoardState after = engine.snapshot();
                    syncToClients();
                    if (after.winner >= 0 && level instanceof ServerLevel serverLevel) {
                        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.1f);
                        BoardGameEvents.fireMatchFinished(serverLevel, worldPosition, gameType, after.winner,
                                getSeatUuid(physicalSeatFor(0)), getSeatUuid(physicalSeatFor(1)), after.statusText);
                    }
                }
            }
            case "SCORE_RESUME" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof GoGomokuEngine go)) return;
                go.resumeFromScoring();
                syncToClients();
            }
            // ---- Shogi Setup / Redeploy Mode actions ----
            case "SETUP_MOVE" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                String[] p = arg.split(",");
                if (p.length == 4 && shogi.setupMoveOrSwap(
                        Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                        Integer.parseInt(p[2]), Integer.parseInt(p[3]))) {
                    level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.2f);
                    syncToClients();
                }
            }
            case "SETUP_PROMOTE" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                String[] p = arg.split(",");
                if (p.length == 2 && shogi.setupTogglePromote(Integer.parseInt(p[0]), Integer.parseInt(p[1]))) {
                    syncToClients();
                }
            }
            case "SETUP_FLIP" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                String[] p = arg.split(",");
                if (p.length == 2 && shogi.setupFlipOwner(Integer.parseInt(p[0]), Integer.parseInt(p[1]))) {
                    syncToClients();
                }
            }
            case "SETUP_TO_HAND" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                String[] p = arg.split(",");
                if (p.length == 2 && shogi.setupMoveToHand(Integer.parseInt(p[0]), Integer.parseInt(p[1]))) {
                    level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.5f, 0.95f);
                    syncToClients();
                }
            }
            case "SETUP_FROM_HAND" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                String[] p = arg.split(",");
                if (p.length == 4 && shogi.setupPlaceFromHand(
                        Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                        Integer.parseInt(p[2]), Integer.parseInt(p[3]))) {
                    level.playSound(null, worldPosition, woodPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.25f);
                    syncToClients();
                }
            }
            case "SETUP_CLEAR" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                shogi.setupClearNonKings();
                syncToClients();
            }
            case "SETUP_TURN" -> {
                if (findSeatOf(player.getUUID()) < 0 || !(engine instanceof ShogiEngine shogi)) return;
                shogi.setupToggleTurn();
                syncToClients();
            }
        }
    }

    private static net.minecraft.sounds.SoundEvent woodPlaceSound() {
        //? if >=26.4 {
        /*return SoundEvents.WOODEN_BUTTON_CLICK_ON;
        *///?} else {
        return SoundEvents.WOOD_PLACE;
        //?}
    }

    public void syncToClients() {
        boardSnapshot = null;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    //? if >=1.21.5 {
    /*@Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        removeLinkedSeats();
        super.preRemoveSideEffects(pos, state);
    }
    *///?}

    //? if >=1.21.6 {
    /*@Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putString("GameType", gameType.id);
        output.putString("EngineState", engine.serialize());
        if (seat0Uuid != null) output.store("Seat0Uuid", net.minecraft.core.UUIDUtil.CODEC, seat0Uuid);
        if (seat1Uuid != null) output.store("Seat1Uuid", net.minecraft.core.UUIDUtil.CODEC, seat1Uuid);
        output.putString("Seat0Name", seat0Name);
        output.putString("Seat1Name", seat1Name);
        output.putString("PendingReqType", pendingRequestType);
        output.putInt("PendingReqSide", pendingRequestSide);
        output.putLong("SoloUnlockTick", soloUnlockTick);
        output.putInt("FirstSeat", firstSeat);
        output.putBoolean("OpeningDecided", openingDecided);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        String gameTypeId = input.getStringOr("GameType", "");
        String engineState = input.getStringOr("EngineState", "");
        if (!gameTypeId.isEmpty()) {
            BoardGameType loadedType = BoardGameType.byId(gameTypeId);
            if (loadedType == BoardGameType.GOMOKU && GoGomokuEngine.isLegacyGomokuMatch(engineState))
                loadedType = BoardGameType.GOMOKU_LEGACY;
            if (loadedType != this.gameType) {
                this.gameType = loadedType;
                this.engine = BoardGameEngine.create(loadedType);
            }
        }
        if (!engineState.isEmpty()) {
            this.engine.deserialize(engineState);
        }
        this.seat0Uuid = input.read("Seat0Uuid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.seat1Uuid = input.read("Seat1Uuid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.seat0Name = input.getStringOr("Seat0Name", "");
        this.seat1Name = input.getStringOr("Seat1Name", "");
        this.pendingRequestType = input.getStringOr("PendingReqType", "");
        this.pendingRequestSide = input.getIntOr("PendingReqSide", -1);
        this.soloUnlockTick = input.getLongOr("SoloUnlockTick", 0L);
        firstSeat = input.getIntOr("FirstSeat", 0) & 1;
        openingDecided = input.getBooleanOr("OpeningDecided", false);
        guessing = input.getBooleanOr("OpeningGuess", false);
        choosingCount = guessing && input.getBooleanOr("ChoosingCount", false);
        hiddenWhiteCount = 0;
        openingFaces = input.getIntOr("OpeningFaces", 0);
        openingGuess = input.getIntOr("OpeningGuessCount", 0);
        openingGuesser = input.getInt("OpeningGuesser").orElse(guessing ? 1 : -1);
        openingEnd = input.getLongOr("OpeningEnd", 0L);
        boardSnapshot = null;
    }
    *///?} else if >=1.20.5 {
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeBoardNbt(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readBoardNbt(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return buildUpdateTag(saveWithoutMetadata(registries));
    }
    //?} else {
    /*@Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeBoardNbt(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readBoardNbt(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return buildUpdateTag(saveWithoutMetadata());
    }
    *///?}

    //? if <1.21.6 {
    private void writeBoardNbt(CompoundTag tag) {
        tag.putString("GameType", gameType.id);
        tag.putString("EngineState", engine.serialize());
        if (seat0Uuid != null) tag.putUUID("Seat0Uuid", seat0Uuid);
        if (seat1Uuid != null) tag.putUUID("Seat1Uuid", seat1Uuid);
        tag.putString("Seat0Name", seat0Name);
        tag.putString("Seat1Name", seat1Name);
        tag.putString("PendingReqType", pendingRequestType);
        tag.putInt("PendingReqSide", pendingRequestSide);
        tag.putLong("SoloUnlockTick", soloUnlockTick);
        tag.putInt("FirstSeat", firstSeat);
        tag.putBoolean("OpeningDecided", openingDecided);
    }

    private void readBoardNbt(CompoundTag tag) {
        if (tag.contains("GameType")) {
            BoardGameType loadedType = BoardGameType.byId(tag.getString("GameType"));
            if (loadedType == BoardGameType.GOMOKU && GoGomokuEngine.isLegacyGomokuMatch(tag.getString("EngineState")))
                loadedType = BoardGameType.GOMOKU_LEGACY;
            if (loadedType != this.gameType) {
                this.gameType = loadedType;
                this.engine = BoardGameEngine.create(loadedType);
            }
        }
        if (tag.contains("EngineState")) {
            this.engine.deserialize(tag.getString("EngineState"));
        }
        this.seat0Uuid = tag.hasUUID("Seat0Uuid") ? tag.getUUID("Seat0Uuid") : null;
        this.seat1Uuid = tag.hasUUID("Seat1Uuid") ? tag.getUUID("Seat1Uuid") : null;
        this.seat0Name = tag.getString("Seat0Name");
        this.seat1Name = tag.getString("Seat1Name");
        this.pendingRequestType = tag.getString("PendingReqType");
        this.pendingRequestSide = tag.contains("PendingReqSide") ? tag.getInt("PendingReqSide") : -1;
        this.soloUnlockTick = tag.getLong("SoloUnlockTick");
        firstSeat = tag.getInt("FirstSeat") & 1;
        openingDecided = tag.getBoolean("OpeningDecided");
        guessing = tag.getBoolean("OpeningGuess");
        choosingCount = guessing && tag.getBoolean("ChoosingCount");
        hiddenWhiteCount = 0;
        openingFaces = tag.getInt("OpeningFaces");
        openingGuess = tag.getInt("OpeningGuessCount");
        openingGuesser = tag.contains("OpeningGuesser") ? tag.getInt("OpeningGuesser") : (guessing ? 1 : -1);
        openingEnd = tag.getLong("OpeningEnd");
        boardSnapshot = null;
    }
    //?}

    private CompoundTag buildUpdateTag(CompoundTag tag) {
        tag.putBoolean("OpeningGuess", guessing);
        tag.putBoolean("ChoosingCount", choosingCount);
        tag.putInt("OpeningFaces", openingFaces);
        tag.putInt("OpeningGuessCount", openingGuess);
        tag.putInt("OpeningGuesser", openingGuesser);
        tag.putLong("OpeningEnd", openingEnd);
        return tag;
    }

    //? if >=1.21.6 {
    /*@Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return buildUpdateTag(saveWithoutMetadata(registries));
    }
    *///?}

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
