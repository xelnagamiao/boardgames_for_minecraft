package cn.salasasa.boardgames.network;

import cn.salasasa.boardgames.BoardGamesMod;
import net.minecraft.core.BlockPos;
//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?} else {
/*import net.minecraft.network.FriendlyByteBuf;
*///?}
import net.minecraft.resources.ResourceLocation;

public final class BoardGamePayloads {
    //? if >=1.20.5 {
    public record TableActionPayload(BlockPos pos, String action, String arg) implements CustomPacketPayload {
        public static final Type<TableActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "table_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, TableActionPayload> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TableActionPayload::pos,
                ByteBufCodecs.STRING_UTF8, TableActionPayload::action,
                ByteBufCodecs.STRING_UTF8, TableActionPayload::arg,
                TableActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenBoardScreenPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenBoardScreenPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "open_board_screen"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenBoardScreenPayload> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenBoardScreenPayload::pos,
                OpenBoardScreenPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record DemoClickPayload(boolean left, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<DemoClickPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "demo_click"));

        public static final StreamCodec<RegistryFriendlyByteBuf, DemoClickPayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, DemoClickPayload::left,
                ByteBufCodecs.FLOAT, DemoClickPayload::yaw,
                ByteBufCodecs.FLOAT, DemoClickPayload::pitch,
                DemoClickPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record DemoHeldPayload(BlockPos pos, int revision, int code, int column, int row) implements CustomPacketPayload {
        public static final Type<DemoHeldPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "demo_held"));

        public static final StreamCodec<RegistryFriendlyByteBuf, DemoHeldPayload> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, DemoHeldPayload::pos,
                ByteBufCodecs.VAR_INT, DemoHeldPayload::revision,
                ByteBufCodecs.VAR_INT, DemoHeldPayload::code,
                ByteBufCodecs.VAR_INT, DemoHeldPayload::column,
                ByteBufCodecs.VAR_INT, DemoHeldPayload::row,
                DemoHeldPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
    //?} else {
    /*public static final ResourceLocation TABLE_ACTION_ID = ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "table_action");
    public static final ResourceLocation OPEN_BOARD_SCREEN_ID = ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "open_board_screen");
    public static final ResourceLocation DEMO_CLICK_ID = ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "demo_click");
    public static final ResourceLocation DEMO_HELD_ID = ResourceLocation.fromNamespaceAndPath(BoardGamesMod.MOD_ID, "demo_held");

    public record TableActionPayload(BlockPos pos, String action, String arg) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeUtf(action);
            buf.writeUtf(arg);
        }

        public static TableActionPayload decode(FriendlyByteBuf buf) {
            return new TableActionPayload(buf.readBlockPos(), buf.readUtf(), buf.readUtf());
        }
    }

    public record OpenBoardScreenPayload(BlockPos pos) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
        }

        public static OpenBoardScreenPayload decode(FriendlyByteBuf buf) {
            return new OpenBoardScreenPayload(buf.readBlockPos());
        }
    }

    public record DemoClickPayload(boolean left, float yaw, float pitch) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(left);
            buf.writeFloat(yaw);
            buf.writeFloat(pitch);
        }

        public static DemoClickPayload decode(FriendlyByteBuf buf) {
            return new DemoClickPayload(buf.readBoolean(), buf.readFloat(), buf.readFloat());
        }
    }

    public record DemoHeldPayload(BlockPos pos, int revision, int code, int column, int row) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(revision);
            buf.writeVarInt(code);
            buf.writeVarInt(column);
            buf.writeVarInt(row);
        }

        public static DemoHeldPayload decode(FriendlyByteBuf buf) {
            return new DemoHeldPayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }
    }
    *///?}
}
