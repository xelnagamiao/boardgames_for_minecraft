package cn.salasasa.boardgames.entity;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.FurnitureLayout;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Seat entity for board games.
 * - For Shogi: persistent, visible, clickable Japanese Zabuton (蒲团) cushion placed on both sides of the floor board.
 *   Right-clicking the Zabuton kneels/sits the player on that side and opens the 2D top-down Shogi UI.
 * - For Xiangqi / Go: lightweight temporary seat placed beside the table while occupied.
 */
public class BoardSeatEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_ZABUTON =
            SynchedEntityData.defineId(BoardSeatEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CHAIR =
            SynchedEntityData.defineId(BoardSeatEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SIDE =
            SynchedEntityData.defineId(BoardSeatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_TABLE_POS =
            SynchedEntityData.defineId(BoardSeatEntity.class, EntityDataSerializers.BLOCK_POS);


    public BoardSeatEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static BoardSeatEntity create(Level level, BlockPos tablePos, int side, Vec3 seatPos, float yaw, boolean zabuton) {
        BoardSeatEntity seat = new BoardSeatEntity(BoardGamesMod.BOARD_SEAT_ENTITY, level);
        seat.entityData.set(DATA_TABLE_POS, tablePos.immutable());
        seat.entityData.set(DATA_ZABUTON, zabuton);
        seat.entityData.set(DATA_CHAIR, false);
        seat.entityData.set(DATA_SIDE, side);
        seat.setPos(seatPos.x, seatPos.y, seatPos.z);
        seat.setYRot(yaw);
        seat.setXRot(24f);
        return seat;
    }

    public static BoardSeatEntity createChair(Level level, BlockPos furniturePos, int side, Vec3 seatPos, float yaw) {
        BoardSeatEntity seat = new BoardSeatEntity(BoardGamesMod.BOARD_SEAT_ENTITY, level);
        seat.entityData.set(DATA_TABLE_POS, furniturePos.immutable());
        seat.entityData.set(DATA_ZABUTON, false);
        seat.entityData.set(DATA_CHAIR, true);
        seat.entityData.set(DATA_SIDE, side);
        seat.setPos(seatPos.x, seatPos.y, seatPos.z);
        seat.setYRot(yaw);
        seat.setXRot(18f);
        return seat;
    }

    public static boolean mountPlayer(ServerPlayer player, Entity seat) {
        //? if >=1.21.9 {
        /*return player.startRiding(seat, true, true);
        *///?} else {
        return player.startRiding(seat, true);
        //?}
    }

    public void alignChair(Vec3 position, float yaw) {
        if (position().distanceToSqr(position) < 0.00001 && getYRot() == yaw) return;
        //? if >=1.21.5 {
        /*snapTo(position.x, position.y, position.z, yaw, 18f);
        *///?} else {
        moveTo(position.x, position.y, position.z, yaw, 18f);
        //?}
    }

    public BlockPos getTablePos() {
        return entityData.get(DATA_TABLE_POS);
    }

    public int getSide() {
        return entityData.get(DATA_SIDE);
    }

    public boolean isZabuton() {
        return entityData.get(DATA_ZABUTON);
    }

    public boolean isChair() {
        return entityData.get(DATA_CHAIR);
    }

    public boolean isPersistentSeat() {
        return isZabuton() || isChair();
    }

    //? if >=1.20.5 {
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ZABUTON, false);
        builder.define(DATA_CHAIR, false);
        builder.define(DATA_SIDE, 0);
        builder.define(DATA_TABLE_POS, BlockPos.ZERO);
    }
    //?} else {
    /*@Override
    protected void defineSynchedData() {
        entityData.define(DATA_ZABUTON, false);
        entityData.define(DATA_CHAIR, false);
        entityData.define(DATA_SIDE, 0);
        entityData.define(DATA_TABLE_POS, BlockPos.ZERO);
    }
    *///?}

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_CHAIR.equals(key)) refreshDimensions();
    }

    //? if >=1.21.2 {
    /*@Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }
    *///?}

    //? if >=1.21.6 {
    /*@Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        input.getInt("TableX").ifPresent(tx ->
                entityData.set(DATA_TABLE_POS, new BlockPos(tx, input.getIntOr("TableY", 0), input.getIntOr("TableZ", 0))));
        entityData.set(DATA_SIDE, input.getIntOr("Side", 0));
        entityData.set(DATA_ZABUTON, input.getBooleanOr("Zabuton", false));
        entityData.set(DATA_CHAIR, input.getBooleanOr("Chair", false));
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        var tablePos = getTablePos();
        output.putInt("TableX", tablePos.getX());
        output.putInt("TableY", tablePos.getY());
        output.putInt("TableZ", tablePos.getZ());
        output.putInt("Side", getSide());
        output.putBoolean("Zabuton", isZabuton());
        output.putBoolean("Chair", isChair());
    }
    *///?} else {
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("TableX")) {
            entityData.set(DATA_TABLE_POS, new BlockPos(tag.getInt("TableX"), tag.getInt("TableY"), tag.getInt("TableZ")));
        }
        int side = tag.getInt("Side");
        boolean zabuton = tag.getBoolean("Zabuton");
        boolean chair = tag.getBoolean("Chair");
        entityData.set(DATA_SIDE, side);
        entityData.set(DATA_ZABUTON, zabuton);
        entityData.set(DATA_CHAIR, chair);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        var tablePos = getTablePos();
        tag.putInt("TableX", tablePos.getX());
        tag.putInt("TableY", tablePos.getY());
        tag.putInt("TableZ", tablePos.getZ());
        tag.putInt("Side", getSide());
        tag.putBoolean("Zabuton", isZabuton());
        tag.putBoolean("Chair", isChair());
    }
    //?}

    public BlockPos resolvedBoardPos() {
        return isChair() ? getTablePos().above() : getTablePos();
    }

    //? if >=26.1 {
    /*@Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        return interactSeat(player, hand);
    }
    *///?} else {
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return interactSeat(player, hand);
    }
    //?}

    public InteractionResult interactSeat(Player player, InteractionHand hand) {
        if (!isPersistentSeat()) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        var tablePos = getTablePos();
        int side = getSide();

        if (isChair()) {
            if (!(level().getBlockState(tablePos).getBlock() instanceof BoardgameFurnitureTableBlock)) {
                discard();
                return InteractionResult.PASS;
            }
            BlockPos boardPos = tablePos.above();
            BoardGameBlockEntity be = (level().getBlockEntity(boardPos) instanceof BoardGameBlockEntity b) ? b : null;

            if (hasPassenger(serverPlayer)) {
                if (be != null) {
                    BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(boardPos));
                }
                return InteractionResult.CONSUME;
            }
            if (isVehicle()) {
                if (be != null) {
                    serverPlayer.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.zabuton_occupied"), true);
                    BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(boardPos));
                }
                return InteractionResult.CONSUME;
            }
            if (serverPlayer.getVehicle() instanceof BoardSeatEntity other && other.getTablePos().equals(tablePos)) {
                serverPlayer.stopRiding();
            }
            serverPlayer.setYRot(getYRot());
            serverPlayer.setYHeadRot(getYRot());
            if (!mountPlayer(serverPlayer, this)) return InteractionResult.PASS;
            if (be != null) {
                be.confirmSeatOccupant(side, serverPlayer.getUUID(), serverPlayer.getName().getString());
                serverPlayer.sendSystemMessage(
                        Component.translatable("boardgames_for_minecraft.msg.seated_table", be.seatDisplayComponent(side)),
                        true
                );
                BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(boardPos));
            }
            return InteractionResult.CONSUME;
        }

        if (!(level().getBlockEntity(tablePos) instanceof BoardGameBlockEntity be)) {
            discard();
            return InteractionResult.PASS;
        }

        // Already sitting on this zabuton -> open 2D top-down Shogi UI
        if (hasPassenger(serverPlayer)) {
            BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(tablePos));
            return InteractionResult.CONSUME;
        }

        // Occupied by someone else -> inform and open 3D spectate view
        if (isVehicle()) {
            serverPlayer.sendSystemMessage(Component.translatable("boardgames_for_minecraft.msg.zabuton_occupied"), true);
            BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(tablePos));
            return InteractionResult.CONSUME;
        }

        // Switch from the other seat if already seated on the opposite zabuton
        if (serverPlayer.getVehicle() instanceof BoardSeatEntity other && other.getTablePos().equals(tablePos)) {
            serverPlayer.stopRiding();
        }

        serverPlayer.setYRot(getYRot());
        serverPlayer.setYHeadRot(getYRot());
        mountPlayer(serverPlayer, this);
        be.confirmSeatOccupant(side, serverPlayer.getUUID(), serverPlayer.getName().getString());
        serverPlayer.sendSystemMessage(
                Component.translatable("boardgames_for_minecraft.msg.seated_zabuton", be.seatDisplayComponent(side)),
                true
        );
        BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(tablePos));
        return InteractionResult.CONSUME;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            var tablePos = getTablePos();
            int side = getSide();
            if (isChair()) {
                if (!level().isLoaded(tablePos)) return;
                var furniture = level().getBlockState(tablePos);
                if (!(furniture.getBlock() instanceof BoardgameFurnitureTableBlock)) {
                    discard();
                    return;
                }
                var direction = FurnitureLayout.chairSide(furniture.getValue(BoardgameFurnitureTableBlock.FACING), side);
                if (FurnitureLayout.chairBlocked(level(), tablePos, direction)) {
                    ejectPassengers();
                    discard();
                    return;
                }
                alignChair(FurnitureLayout.chairPosition(tablePos, direction),
                        direction.getOpposite().toYRot());
                if (level().getBlockEntity(tablePos.above()) instanceof BoardGameBlockEntity be) {
                    if (isVehicle()) {
                        Entity passenger = getFirstPassenger();
                        if (passenger == null || !passenger.isAlive()) {
                            be.clearSeat(side);
                        } else {
                            be.confirmSeatOccupant(side, passenger.getUUID(), passenger.getName().getString());
                        }
                    } else if (be.getSeatUuid(side) != null) {
                        be.clearSeat(side);
                    }
                }
                return;
            }
            if (!level().isLoaded(tablePos)) return;
            if (!(level().getBlockEntity(tablePos) instanceof BoardGameBlockEntity be)) {
                discard();
                return;
            }
            if (isZabuton()) {
                // Persistent zabuton stays on the floor even when unoccupied
                if (isVehicle()) {
                    Entity passenger = getFirstPassenger();
                    if (passenger == null || !passenger.isAlive()) {
                        be.clearSeat(side);
                    } else {
                        be.confirmSeatOccupant(side, passenger.getUUID(), passenger.getName().getString());
                    }
                } else if (be.getSeatUuid(side) != null) {
                    be.clearSeat(side);
                }
            } else {
                // Temporary seat for non-Shogi tables
                if (!isVehicle()) {
                    be.clearSeat(side);
                    discard();
                } else {
                    Entity passenger = getFirstPassenger();
                    if (passenger == null || !passenger.isAlive()) {
                        be.clearSeat(side);
                        discard();
                    } else {
                        be.confirmSeatOccupant(side, passenger.getUUID(), passenger.getName().getString());
                    }
                }
            }
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide()) {
            releaseSeat();
            if (!isPersistentSeat()) {
                discard();
            }
        }
    }

    private void releaseSeat() {
        if (level().getBlockEntity(resolvedBoardPos()) instanceof BoardGameBlockEntity be) {
            be.clearSeat(getSide());
        }
    }

    //? if >=1.20.5 {
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        if (isChair()) {
            return new Vec3(0.0, FurnitureLayout.CHAIR_SEAT_TOP, 0.0);
        }
        // Low kneeling (seiza / 跪坐) height on the Zabuton cushion
        double yOffset = isZabuton() ? 0.08 : 0.22;
        return new Vec3(0.0, yOffset, 0.0);
    }
    //?} else {
    /*@Override
    public double getPassengersRidingOffset() {
        if (isChair()) return FurnitureLayout.CHAIR_SEAT_TOP;
        return isZabuton() ? 0.08 : 0.22;
    }
    *///?}

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return new Vec3(getX(), getY() + (isChair() ? 0.65 : 0.35), getZ());
    }

    @Override
    public EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return isChair() ? EntityDimensions.scalable((float) FurnitureLayout.CHAIR_WIDTH,
                (float) FurnitureLayout.CHAIR_HEIGHT) : super.getDimensions(pose);
    }

    @Override
    public boolean isPickable() {
        return isPersistentSeat();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isInvisible() {
        return !isPersistentSeat();
    }
}
