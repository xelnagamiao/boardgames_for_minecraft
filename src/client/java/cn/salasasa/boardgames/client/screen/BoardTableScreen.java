package cn.salasasa.boardgames.client.screen;

import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.client.ClientBoardSelection;
import cn.salasasa.boardgames.client.SeatedBoardCamera;
import cn.salasasa.boardgames.client.render.ChessPieces;
import cn.salasasa.boardgames.client.render.RenderCompat;
import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.OpeningDraw;
import cn.salasasa.boardgames.engine.go.GoGomokuEngine;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import cn.salasasa.boardgames.engine.chess.ChessEngine;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.List;

/**
 * Compact, edge-flush 3D world-space tabletop interaction overlay:
 * - Shrunk Bottom-Left & Top-Right corner docks for maximum 3D visibility on large 19x19 Go boards.
 * - Go/Gomoku Top-Right dock includes:
 *   - Board-mode dropdown list (always openable even during 30s leave cooldown; shares mutual-consent & cooldown logic)
 *   - Score Estimator (形势判断) live toggle + Interactive Dead-Stone Scoring Phase (数子 / 标记死子 / 互相确认) + Pass
 * - Shogi Top-Right dock includes Kifu dropdown right next to move counter.
 * - ESC opens Minecraft's normal PauseScreen; Left Shift leaves the seat.
 */
public class BoardTableScreen extends Screen {
    private static final BoardGameType[] GO_MODES = {
            BoardGameType.GO_19, BoardGameType.GO_13, BoardGameType.GO_9, BoardGameType.GOMOKU
    };

    private final BlockPos tablePos;
    private boolean cameraInitialized = false;
    private BoardGameType lastRenderedType = null;
    private int selectionMoveCount = -1;
    private int selectionTurn = -1;

    // Top-Right compact edge-flush dock
    private int rightX, rightW = 148, rightTop = 0, rightBot;
    private boolean kifuExpanded = false;
    private int kifuTop, kifuBot, kifuScroll = 0, kifuMaxScroll = 0;

    // Go Mode dropdown list (always openable even during 30s leave cooldown)
    private boolean modeDropdownOpen = false;
    private int modeDropTop, modeDropBot;

    // Go Scoring panel bounds (shown when GoGomokuEngine.isScoringMode() is true)
    private int scoreBoxTop, scoreBoxBot;

    // Bottom-Left compact edge-flush dock (2x2 buttons)
    private int leftX = 0, leftW = 134, leftTop, leftBot;
    private Button undoBtn;
    private Button resetBtn;
    private Button modeDropBtn;
    private final Button[] stoneCounts = new Button[OpeningDraw.MAX_NIGIRI];
    private Button openingStartBtn, guessOddBtn, guessEvenBtn;
    private Button estimateBtn;
    private Button chessDrawBtn;
    private static final int CHESS_PROMOTION_WIDTH = 44;

    // Modals
    private boolean confirmResetOpen = false;
    private int promoFromX = -1, promoFromY = -1, promoToX = -1, promoToY = -1;

    public BoardTableScreen(BlockPos tablePos) {
        super(Component.translatable("boardgames_for_minecraft.ui.title"));
        this.tablePos = tablePos.immutable();
    }

    private BoardGameBlockEntity getBe() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(tablePos) instanceof BoardGameBlockEntity be) {
            return be;
        }
        return null;
    }

    private int mySeat(BoardGameBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || be == null) return -1;
        return be.findSeatOf(mc.player.getUUID());
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("boardgames_for_minecraft." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        BoardGameBlockEntity be = getBe();
        if (be == null) {
            leaveAndClose(false);
            return;
        }
        if (!cameraInitialized) {
            int seat = mySeat(be);
            SeatedBoardCamera.activate(tablePos, seat == 1 ? 1 : 0);
            cameraInitialized = true;
        }

        BoardGameType type = be.getGameType();
        lastRenderedType = type;
        boolean isShogi = type == BoardGameType.SHOGI;
        boolean isChess = type == BoardGameType.CHESS;
        boolean isGoOrGomoku = type.isGoOrGomoku();
        chessDrawBtn = null;

        // ---- Bottom-Left Compact Edge-Flush Dock (x = 0, bottom = height) ----
        leftBot = this.height;
        leftTop = leftBot - 41;
        int bx = leftX + 4;
        int bw = leftW - 8;
        int w2 = (bw - 3) / 2;
        int w2Right = bw - w2 - 3;
        int row2Y = leftBot - 19;
        int row1Y = row2Y - 18;

        String openingLabel = type.isGoFamily() ? "opening.start_go"
                : isShogi ? "opening.start_shogi" : "opening.start_lots";
        openingStartBtn = addRenderableWidget(Button.builder(tr(openingLabel), b -> sendAction("OPENING_START", ""))
                .bounds(bx, leftBot - 56, bw, 16).build());
        setVis(openingStartBtn, false);

        undoBtn = addRenderableWidget(Button.builder(tr("ui.undo"), b -> {
            ClientBoardSelection.clear();
            sendAction("UNDO", "");
        }).bounds(bx, row1Y, w2, 16).build());

        addRenderableWidget(Button.builder(tr("ui.resign"), b -> {
            ClientBoardSelection.clear();
            sendAction("RESIGN", "");
        }).bounds(bx + w2 + 3, row1Y, w2Right, 16).build());

        if (isShogi) {
            addRenderableWidget(Button.builder(
                    tr(ClientBoardSelection.doubleCharMode ? "ui.char_double" : "ui.char_single"),
                    b -> {
                        ClientBoardSelection.doubleCharMode = !ClientBoardSelection.doubleCharMode;
                        init();
                    })
                    .bounds(bx, row2Y, w2, 16).build());
            resetBtn = addRenderableWidget(Button.builder(tr("ui.reset_table"), b -> {
                promoFromX = -1;
                confirmResetOpen = true;
            }).bounds(bx + w2 + 3, row2Y, w2Right, 16).build());
        } else if (isChess) {
            addRenderableWidget(Button.builder(chessStyleLabel(), b -> {
                ClientBoardSelection.flatChessPieces = !ClientBoardSelection.flatChessPieces;
                b.setMessage(chessStyleLabel());
            }).bounds(bx, row2Y, w2, 16).build());
            resetBtn = addRenderableWidget(Button.builder(tr("ui.reset_table"), b -> {
                promoFromX = -1;
                confirmResetOpen = true;
            }).bounds(bx + w2 + 3, row2Y, w2Right, 16).build());
        } else {
            resetBtn = addRenderableWidget(Button.builder(tr("ui.reset_table"), b -> {
                promoFromX = -1;
                confirmResetOpen = true;
            }).bounds(bx, row2Y, bw, 16).build());
        }

        // ---- Top-Right Compact Edge-Flush Dock (x = width - rightW, y = 0) ----
        rightX = this.width - rightW;
        rightTop = 0;
        if (isShogi || type == BoardGameType.XIANGQI || isChess) {
            rightBot = isChess ? 63 : 44;
            addRenderableWidget(Button.builder(
                    tr(kifuExpanded ? "ui.kifu_up" : "ui.kifu_down"),
                    b -> {
                        kifuExpanded = !kifuExpanded;
                        b.setMessage(tr(kifuExpanded ? "ui.kifu_up" : "ui.kifu_down"));
                    })
                    .bounds(rightX + rightW - 40, rightTop + 25, 37, 15).build());
            if (isChess) {
                chessDrawBtn = addRenderableWidget(Button.builder(tr("ui.chess_draw"), b -> sendAction("CHESS_DRAW", ""))
                        .bounds(rightX + 4, rightTop + 44, rightW - 8, 15).build());
            }
            kifuTop = rightBot;
            kifuBot = Math.min(this.height - 8, kifuTop + 118);
        } else if (isGoOrGomoku) {
            // Mode dropdown button right next to turn line (always clickable to open list!)
            modeDropBtn = addRenderableWidget(Button.builder(
                    modeDropdownLabel(type),
                    b -> modeDropdownOpen = !modeDropdownOpen)
                    .bounds(rightX + rightW - 44, rightTop + 25, 41, 15).build());

            if (type.isGoFamily()) {
                int rx = rightX + 4;
                int rw = rightW - 8;
                int w3 = (rw - 4) / 3;
                int w3Last = rw - w3 * 2 - 4;
                int toolY = 44;
                estimateBtn = addRenderableWidget(Button.builder(
                        tr(ClientBoardSelection.goEstimateMode ? "ui.go_estimate_on" : "ui.go_estimate"),
                        b -> {
                            ClientBoardSelection.goEstimateMode = !ClientBoardSelection.goEstimateMode;
                            b.setMessage(tr(ClientBoardSelection.goEstimateMode ? "ui.go_estimate_on" : "ui.go_estimate"));
                        })
                        .bounds(rx, toolY, w3, 15).build());
                addRenderableWidget(Button.builder(tr("ui.go_score"), b -> sendAction("SCORE_ENTER", ""))
                        .bounds(rx + w3 + 2, toolY, w3, 15).build());
                addRenderableWidget(Button.builder(tr("ui.pass_short"), b -> sendAction("PASS", ""))
                        .bounds(rx + w3 * 2 + 4, toolY, w3Last, 15).build());
                rightBot = 64;
            } else {
                rightBot = 44;
            }
            modeDropTop = rightBot;
            modeDropBot = modeDropTop + GO_MODES.length * 16 + 4;
            scoreBoxTop = rightBot + 2;
            scoreBoxBot = scoreBoxTop + 56;
        } else {
            rightBot = 44;
        }
        int openingY = openingButtonsY();
        for (int i = 0; i < stoneCounts.length; i++) {
            String count = Integer.toString(i + 1);
            stoneCounts[i] = addRenderableWidget(Button.builder(Component.literal(count),
                    b -> sendAction("OPENING_COUNT", count))
                    .bounds(width / 2 - 69 + (i % 5) * 28, openingY + i / 5 * 20, 26, 18).build());
            setVis(stoneCounts[i], false);
        }
        guessOddBtn = addRenderableWidget(Button.builder(tr("opening.odd"), b -> sendAction("OPENING_GUESS", "odd"))
                .bounds(width / 2 - 72, openingY, 68, 18).build());
        guessEvenBtn = addRenderableWidget(Button.builder(tr("opening.even"), b -> sendAction("OPENING_GUESS", "even"))
                .bounds(width / 2 + 4, openingY, 68, 18).build());
        setVis(guessOddBtn, false);
        setVis(guessEvenBtn, false);
    }

    private int openingButtonsY() {
        return Math.min(height - 46, height / 2 + height / 8 + 18);
    }

    private Component modeDropdownLabel(BoardGameType type) {
        String base = tr("ui.mode." + type.id).getString();
        return Component.literal(base + (modeDropdownOpen ? "▴" : "▾"));
    }

    private void sendAction(String action, String arg) {
        BoardGamesClientPlatform.get().sendToServer(new BoardGamePayloads.TableActionPayload(tablePos, action, arg));
    }

    private void leaveAndClose(boolean standUp) {
        if (standUp) {
            sendAction("STAND", "");
        }
        ClientBoardSelection.clear();
        ClientBoardSelection.goEstimateMode = false;
        SeatedBoardCamera.reset();
        RenderCompat.setScreen(Minecraft.getInstance(), null);
    }

    private boolean isOverHud(double mx, double my, BoardGameBlockEntity be) {
        boolean overRight = mx >= rightX && mx <= rightX + rightW && my >= rightTop && my <= rightBot;
        boolean overLeft = mx >= leftX && mx <= leftX + leftW && my >= leftTop && my <= leftBot;
        boolean overKifu = kifuExpanded && mx >= rightX && mx <= rightX + rightW && my >= kifuTop && my <= kifuBot;
        boolean overMode = modeDropdownOpen && mx >= rightX && mx <= rightX + rightW && my >= modeDropTop && my <= modeDropBot;
        boolean scoring = be != null && be.getEngine() instanceof GoGomokuEngine go && go.isScoringMode();
        boolean overScore = scoring && !modeDropdownOpen && mx >= rightX && mx <= rightX + rightW && my >= scoreBoxTop && my <= scoreBoxBot;
        return overRight || overLeft || overKifu || overMode || overScore;
    }

    private boolean hasIncomingRequest(BoardGameBlockEntity be, int seat) {
        return seat >= 0 && !be.getPendingRequestType().isEmpty() && be.getPendingRequestSide() != seat;
    }

    private static void setVis(Button btn, boolean visible) {
        //? if >=26.4 {
        /*btn.setVisible(visible);
        *///?} else {
        btn.visible = visible;
        //?}
    }

    private static boolean isVis(Button btn) {
        //? if >=26.4 {
        /*return btn.isVisible();
        *///?} else {
        return btn.visible;
        //?}
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    //? if >=1.21.9 {
    /*@Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (handleKeyPressed(event.key())) return true;
        return super.keyPressed(event);
    }
    *///?} else {
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (handleKeyPressed(keyCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    //?}

    private boolean handleKeyPressed(int keyCode) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            if (confirmResetOpen) {
                confirmResetOpen = false;
                return true;
            }
            if (promoFromX >= 0) {
                promoFromX = -1;
                return true;
            }
            if (modeDropdownOpen) {
                modeDropdownOpen = false;
                return true;
            }
            SeatedBoardCamera.markPausedInMenu();
            if (this.minecraft != null) {
                RenderCompat.setScreen(this.minecraft, new PauseScreen(true));
            }
            return true;
        }
        if (keyCode == InputConstants.KEY_LSHIFT) {
            leaveAndClose(true);
            return true;
        }
        return false;
    }

    //? if >=26.4 {
    /*@Override
    public void extractBackground(GuiGraphics g) {
        // Keep the live 3D Minecraft world completely unobstructed
    }

    @Override
    public void extractRenderState(GuiGraphics g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        float partialTick = 0f;
    *///?} else if >=26.1 {
    /*@Override
    public void extractBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Keep the live 3D Minecraft world completely unobstructed
    }

    @Override
    public void extractRenderState(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    *///?} else if >=1.20.5 {
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Keep the live 3D Minecraft world completely unobstructed
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*@Override
    public void renderBackground(GuiGraphics g) {
        // Keep the live 3D Minecraft world completely unobstructed
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    *///?}
        BoardGameBlockEntity be = getBe();
        if (be == null) {
            leaveAndClose(false);
            return;
        }
        // Rebuild compact HUD widgets if Go/Gomoku mode switched remotely
        if (lastRenderedType != be.getGameType()) {
            modeDropdownOpen = false;
            init();
        }

        BoardState state = be.getBoardState();
        refreshMoveSelection(state);
        BoardGameType type = state.type;
        int seat = mySeat(be);
        boolean deciding = be.isDecidingFirst();
        boolean canStart = be.canStartOpening(seat);
        setVis(openingStartBtn, canStart);
        leftTop = leftBot - (canStart ? 59 : 41);
        boolean isGuesser = seat >= 0 && seat == be.openingGuesser();
        boolean picker = be.isChoosingCount() && seat >= 0 && !isGuesser;
        boolean showGuess = be.isGuessingFirst() && !be.isChoosingCount() && isGuesser;
        for (Button count : stoneCounts) setVis(count, picker);
        setVis(guessOddBtn, showGuess);
        setVis(guessEvenBtn, showGuess);
        if (deciding) {
            modeDropdownOpen = false;
            confirmResetOpen = false;
        }
        boolean incomingReq = hasIncomingRequest(be, seat);
        GoGomokuEngine go = (be.getEngine() instanceof GoGomokuEngine ge) ? ge : null;
        boolean scoring = go != null && go.isScoringMode();
        if (chessDrawBtn != null && be.getEngine() instanceof ChessEngine chess) {
            chessDrawBtn.active = be.canPlay(seat, state.turn)
                    && chess.canClaimDraw();
        }

        // Update 30-second solo cooldown labels & active state on Undo & Reset buttons
        int cd = be.getSoloCooldownSeconds();
        if (undoBtn != null) {
            undoBtn.active = cd <= 0 && !deciding;
            undoBtn.setMessage(cd > 0 ? tr("ui.undo_cd", cd) : tr("ui.undo"));
        }
        if (resetBtn != null) {
            resetBtn.active = cd <= 0 && !deciding;
            resetBtn.setMessage(cd > 0 ? tr("ui.reset_cd", cd) : tr("ui.reset_table"));
        }
        if (modeDropBtn != null) {
            modeDropBtn.setMessage(modeDropdownLabel(type));
        }

        // Update 3D world-space hover
        if (!deciding && !confirmResetOpen && promoFromX < 0 && !incomingReq && !isOverHud(mouseX, mouseY, be)) {
            double[] uv = raycastBoardUV(be, mouseX, mouseY);
            if (uv != null) {
                int[] hitCell = ClientBoardSelection.uvToGrid(type, uv[0], uv[1]);
                if (hitCell != null) {
                    ClientBoardSelection.setHover(tablePos, hitCell[0], hitCell[1]);
                } else if (type == BoardGameType.SHOGI) {
                    int[] kdHit = ClientBoardSelection.uvToKomadaiPiece(uv[0], uv[1], state.hand0, state.hand1);
                    if (kdHit != null) {
                        ClientBoardSelection.setHoverKomadai(tablePos, kdHit[0], kdHit[2]);
                    } else {
                        ClientBoardSelection.clearHover();
                    }
                } else {
                    ClientBoardSelection.clearHover();
                }
            } else {
                ClientBoardSelection.clearHover();
            }
        } else {
            ClientBoardSelection.clearHover();
        }

        int turnAccent = type == BoardGameType.SHOGI
                ? (state.turn == 0 ? 0xFF42A5F5 : 0xFFEF5350)
                : (type == BoardGameType.XIANGQI
                        ? (state.turn == 0 ? 0xFFE53935 : 0xFF546E7A)
                        : (state.turn == 0 ? 0xFF424242 : 0xFFECEFF1));

        // ---- 1. Bottom-Left Compact Edge-Flush Dock ----
        g.fill(leftX, leftTop, leftX + leftW, leftBot, 0xCC1E1713);
        g.fill(leftX, leftTop, leftX + leftW, leftTop + 2, turnAccent);

        // ---- 2. Top-Right Compact Edge-Flush Dock ----
        g.fill(rightX, rightTop, rightX + rightW, rightBot, 0xCC1E1713);
        g.fill(rightX, rightBot - 2, rightX + rightW, rightBot, turnAccent);

        String s0 = be.getSeatName(be.physicalSeatFor(0));
        String s1 = be.getSeatName(be.physicalSeatFor(1));
        if (s0.isEmpty()) s0 = tr("ui.empty_seat").getString();
        if (s1.isEmpty()) s1 = tr("ui.empty_seat").getString();
        int s0Col = type == BoardGameType.SHOGI ? 0xFF81D4FA : (type == BoardGameType.XIANGQI ? 0xFFFF8A80 : 0xFFE0E0E0);
        int s1Col = type == BoardGameType.SHOGI ? 0xFFFFAB91 : (type == BoardGameType.XIANGQI ? 0xFFB0BEC5 : 0xFFFFF8E1);
        g.drawString(font, "▲ " + be.sideDisplayComponent(0).getString() + ": " + trim(s0, 10),
                rightX + 5, rightTop + 4, s0Col, false);
        g.drawString(font, "△ " + be.sideDisplayComponent(1).getString() + ": " + trim(s1, 10),
                rightX + 5, rightTop + 14, s1Col, false);

        Component turnComp = state.winner == 2 ? tr("ui.game_draw") : state.winner >= 0
                ? tr("ui.winner", be.sideDisplayComponent(state.winner))
                : tr("ui.turn_status", be.sideDisplayComponent(state.turn), state.moveCount);
        int statusColor = state.winner >= 0 ? 0xFFFFD54F : (state.inCheck ? 0xFFFF6E6E : 0xFFA5D6A7);
        String checkKey = type == BoardGameType.XIANGQI ? "ui.check_xiangqi" : "ui.check";
        String turnLine = turnComp.getString() + (state.inCheck && state.winner < 0 ? " " + tr(checkKey).getString() : "");
        g.drawString(font, trim(turnLine, 14), rightX + 5, rightTop + 28, statusColor, false);

        // Render widgets (buttons)
        if (be.isGuessingFirst()) {
            Component hint = be.isChoosingCount() ? tr(picker ? "opening.choose" : "opening.wait_choose")
                    : tr(isGuesser ? "opening.guess" : "opening.wait_guess");
            int cx = width / 2, cy = openingButtonsY() - 14;
            int extent = Math.max(78, font.width(hint) / 2 + 9);
            g.fill(cx - extent, cy - 9, cx + extent, cy + (picker ? 57 : isVis(guessOddBtn) ? 37 : 14), 0xE51C1510);
            g.drawCenteredString(font, hint, cx, cy, 0xFFFFE0A3);
        } else if (deciding && be.openingElapsed(partialTick) > 36) {
            String first = be.getSeatName(be.physicalSeatFor(0));
            if (first.isEmpty()) first = tr("opening.seat_name", be.physicalSeatFor(0) + 1).getString();
            int pawns = Integer.bitCount(be.openingFaces());
            Component result = type.isGoFamily() ? tr("opening.go_result", be.openingFaces(), first)
                    : type == BoardGameType.SHOGI ? tr("opening.shogi_result", pawns, 5 - pawns, first)
                    : tr("opening.lots_result", first);
            int extent = font.width(result) / 2 + 8;
            int y = height - 70;
            g.fill(width / 2 - extent, y - 5, width / 2 + extent, y + 13, 0xE51C1510);
            g.drawCenteredString(font, result, width / 2, y, 0xFFFFE0A3);
        }
        //? if >=26.4 {
        /*super.extractRenderState(g);
        *///?} else if >=26.1 {
        /*super.extractRenderState(g, mouseX, mouseY, partialTick);
        *///?} else {
        super.render(g, mouseX, mouseY, partialTick);
        //?}

        // Top-Right Dropdowns / Overlays below the compact dock
        int extraTop = rightBot + 2;
        if ((type == BoardGameType.SHOGI || type == BoardGameType.XIANGQI || type == BoardGameType.CHESS) && kifuExpanded) {
            drawDropdownKifu(g, be.getEngine().moveHistory());
            extraTop = kifuBot + 2;
        } else if (type.isGoOrGomoku() && modeDropdownOpen) {
            drawModeDropdown(g, type, cd, mouseX, mouseY);
            extraTop = modeDropBot + 2;
        } else if (go != null && type.isGoFamily() && scoring) {
            drawGoScoringPanel(g, go, be, seat);
            extraTop = scoreBoxBot + 2;
        } else if (go != null && type.isGoFamily() && ClientBoardSelection.goEstimateMode) {
            drawGoEstimateStrip(g, go, extraTop);
            extraTop += 26;
        }

        // Waiting for opponent consent banner
        if (seat >= 0 && !be.getPendingRequestType().isEmpty() && be.getPendingRequestSide() == seat) {
            g.fill(rightX, extraTop, rightX + rightW, extraTop + 14, 0xDD3A2A14);
            g.drawString(font, tr("ui.waiting_consent").getString(), rightX + 5, extraTop + 3, 0xFFFFE082, false);
        }

        // Subtle camera hint beside bottom-left dock
        g.drawString(font, tr("ui.camera_hint").getString(), leftX + leftW + 6, this.height - 12, 0xBBDDDDDD);

        if (promoFromX >= 0 && type == BoardGameType.CHESS) {
            int mx = this.width / 2, my = this.height / 2;
            int left = mx - 2 * CHESS_PROMOTION_WIDTH;
            g.fill(left - 6, my - 28, mx + 2 * CHESS_PROMOTION_WIDTH + 6, my + 28, 0xF2221814);
            g.drawCenteredString(font, tr("ui.chess_promote"), mx, my - 19, 0xFFFFE082);
            for (int i = 0; i < ChessEngine.PROMOTIONS.size(); i++) {
                int x = left + i * CHESS_PROMOTION_WIDTH;
                boolean hover = mouseX >= x && mouseX < x + CHESS_PROMOTION_WIDTH && mouseY >= my - 6 && mouseY < my + 20;
                g.fill(x + 1, my - 6, x + CHESS_PROMOTION_WIDTH - 1, my + 20, hover ? 0xFF72523E : 0xFF4E342E);
                g.drawCenteredString(font, tr("chess.piece." + ChessEngine.PROMOTIONS.get(i)),
                        x + CHESS_PROMOTION_WIDTH / 2, my + 3, 0xFFF5E6C8);
            }
        } else if (promoFromX >= 0) {
            int piece = state.pieceAt(promoFromX, promoFromY);
            int baseAbs = Math.abs(piece);
            String unpromoLabel = ShogiEngine.pieceLabel(baseAbs);
            String promoLabel = ShogiEngine.pieceLabel(baseAbs + ShogiEngine.PROMOTE_OFFSET);

            int mx = this.width / 2;
            int my = this.height / 2;
            g.fill(mx - 80, my - 34, mx + 80, my + 32, 0xEE221812);
            g.fill(mx - 80, my - 34, mx + 80, my - 32, 0xFFD9B25F);
            g.drawCenteredString(font, tr("ui.promote_title"), mx, my - 25, 0xFFFFE082);

            g.fill(mx - 70, my - 6, mx - 6, my + 20, 0xFF9C2B2B);
            g.drawCenteredString(font, tr("ui.promote_yes", promoLabel), mx - 38, my + 3, 0xFFFFFFFF);

            g.fill(mx + 6, my - 6, mx + 70, my + 20, 0xFF4E342E);
            g.drawCenteredString(font, tr("ui.promote_no", unpromoLabel), mx + 38, my + 3, 0xFFF5E6C8);
        }

        // Modal 2: Reset Table Confirmation Dialog
        if (confirmResetOpen) {
            int mx = this.width / 2;
            int my = this.height / 2;
            g.fill(0, 0, this.width, this.height, 0x77000000);
            g.fill(mx - 104, my - 42, mx + 104, my + 40, 0xF2221814);
            g.fill(mx - 104, my - 42, mx + 104, my - 40, 0xFFE57373);
            g.drawCenteredString(font, tr("ui.reset_confirm_title"), mx, my - 31, 0xFFFFCDD2);
            g.drawCenteredString(font, tr("ui.reset_confirm_desc"), mx, my - 16, 0xFFE0D5C8);

            g.fill(mx - 88, my + 6, mx - 8, my + 28, 0xFFB71C1C);
            g.drawCenteredString(font, tr("ui.confirm"), mx - 48, my + 13, 0xFFFFFFFF);
            g.fill(mx + 8, my + 6, mx + 88, my + 28, 0xFF455A64);
            g.drawCenteredString(font, tr("ui.cancel"), mx + 48, my + 13, 0xFFFFFFFF);
        }

        // Modal 3: Opponent Mutual-Consent Approval Popup (Undo / Reset / Switch Board)
        if (incomingReq && !confirmResetOpen) {
            int mx = this.width / 2;
            int my = this.height / 2;
            String req = be.getPendingRequestType();
            Component title;
            if ("UNDO".equals(req)) {
                title = tr("ui.req_undo_title");
            } else if ("RESET".equals(req)) {
                title = tr("ui.req_reset_title");
            } else if (req.startsWith("SWITCH:")) {
                String modeId = req.substring("SWITCH:".length());
                title = tr("ui.req_switch_title", tr("game." + modeId));
            } else {
                title = tr("ui.req_reset_title");
            }
            g.fill(0, 0, this.width, this.height, 0x66000000);
            g.fill(mx - 114, my - 42, mx + 114, my + 40, 0xF21E1814);
            g.fill(mx - 114, my - 42, mx + 114, my - 40, 0xFFFFD54F);
            g.drawCenteredString(font, title, mx, my - 30, 0xFFFFE082);
            g.drawCenteredString(font, tr("ui.req_consent_desc"), mx, my - 15, 0xFFE0D5C8);

            g.fill(mx - 88, my + 6, mx - 8, my + 28, 0xFF2E7D32);
            g.drawCenteredString(font, tr("ui.agree"), mx - 48, my + 13, 0xFFFFFFFF);
            g.fill(mx + 8, my + 6, mx + 88, my + 28, 0xFF7B2424);
            g.drawCenteredString(font, tr("ui.decline"), mx + 48, my + 13, 0xFFFFFFFF);
        }
    }

    private void drawModeDropdown(GuiGraphics g, BoardGameType current, int cd, int mouseX, int mouseY) {
        g.fill(rightX, modeDropTop, rightX + rightW, modeDropBot, 0xEE1A1410);
        g.fill(rightX, modeDropBot - 1, rightX + rightW, modeDropBot, 0xFFD9B25F);
        for (int i = 0; i < GO_MODES.length; i++) {
            BoardGameType m = GO_MODES[i];
            int y0 = modeDropTop + 2 + i * 16;
            int y1 = y0 + 15;
            boolean isCur = (m == current);
            boolean hovered = !isCur && cd <= 0 && mouseX >= rightX + 3 && mouseX <= rightX + rightW - 3 && mouseY >= y0 && mouseY <= y1;
            int bg = isCur ? 0xFF3E3024 : (hovered ? 0xFF5D4632 : 0xFF261E18);
            g.fill(rightX + 3, y0, rightX + rightW - 3, y1, bg);

            String label = tr("game." + m.id).getString();
            if (isCur) label = "✓ " + label;
            else if (cd > 0) label = label + " (" + cd + ")";
            int col = isCur ? 0xFFFFE082 : (cd > 0 ? 0xFF888888 : 0xFFF0E6D8);
            g.drawString(font, label, rightX + 7, y0 + 4, col, false);
        }
    }

    private void drawGoEstimateStrip(GuiGraphics g, GoGomokuEngine go, int topY) {
        GoGomokuEngine.ScoreSummary sum = go.computeTerritory(true);
        g.fill(rightX, topY, rightX + rightW, topY + 24, 0xDD1C1814);
        g.fill(rightX, topY, rightX + rightW, topY + 1, 0xFF4FC3F7);
        g.drawString(font, tr("ui.go_est_area", sum.blackArea(), sum.whiteArea()).getString(),
                rightX + 5, topY + 3, 0xFFE0E0E0, false);
        String leadStr = sum.blackLead() >= 0
                ? tr("ui.go_lead_black", String.format("%.1f", sum.blackLead())).getString()
                : tr("ui.go_lead_white", String.format("%.1f", -sum.blackLead())).getString();
        g.drawString(font, leadStr, rightX + 5, topY + 13, 0xFFFFE082, false);
    }

    private void drawGoScoringPanel(GuiGraphics g, GoGomokuEngine go, BoardGameBlockEntity be, int seat) {
        GoGomokuEngine.ScoreSummary sum = go.computeTerritory(false);
        g.fill(rightX, scoreBoxTop, rightX + rightW, scoreBoxBot, 0xEE1F1914);
        g.fill(rightX, scoreBoxTop, rightX + rightW, scoreBoxTop + 2, 0xFFFFB300);

        g.drawString(font, tr("ui.go_scoring_hint").getString(), rightX + 5, scoreBoxTop + 4, 0xFFFFE082, false);
        String leadStr = sum.blackLead() >= 0
                ? tr("ui.go_lead_black", String.format("%.1f", sum.blackLead())).getString()
                : tr("ui.go_lead_white", String.format("%.1f", -sum.blackLead())).getString();
        g.drawString(font, sum.blackArea() + ":" + sum.whiteArea() + " " + leadStr, rightX + 5, scoreBoxTop + 15, 0xFFE6D5C0, false);

        String c0 = go.isScoreConfirmed(0) ? "✓" : "…";
        String c1 = go.isScoreConfirmed(1) ? "✓" : "…";
        g.drawString(font, "▲" + c0 + "  △" + c1, rightX + 5, scoreBoxTop + 26, 0xFFA5D6A7, false);

        // Two clickable buttons inside the scoring panel: [确认结果] | [继续对局]
        int btnY = scoreBoxTop + 37;
        int w2 = (rightW - 12) / 2;
        boolean alreadyConfirmed = seat >= 0 && go.isScoreConfirmed(be.physicalSeatFor(seat));
        g.fill(rightX + 4, btnY, rightX + 4 + w2, btnY + 15, alreadyConfirmed ? 0xFF388E3C : 0xFF2E7D32);
        g.drawCenteredString(font, tr(alreadyConfirmed ? "ui.go_confirmed" : "ui.go_confirm_score"),
                rightX + 4 + w2 / 2, btnY + 4, 0xFFFFFFFF);

        int bx2 = rightX + 8 + w2;
        g.fill(bx2, btnY, rightX + rightW - 4, btnY + 15, 0xFF546E7A);
        g.drawCenteredString(font, tr("ui.go_resume"), bx2 + (rightX + rightW - 4 - bx2) / 2, btnY + 4, 0xFFFFFFFF);
    }

    private void drawDropdownKifu(GuiGraphics g, List<String> kifu) {
        int x0 = rightX;
        int x1 = rightX + rightW;
        g.fill(x0, kifuTop, x1, kifuBot, 0xDC1C1511);
        g.fill(x0, kifuBot - 1, x1, kifuBot, 0xAA9E7B4F);

        int listTop = kifuTop + 4;
        int listBot = kifuBot - 4;
        int viewH = Math.max(12, listBot - listTop);
        int lineH = 11;
        int contentH = kifu.size() * lineH;
        kifuMaxScroll = Math.max(0, contentH - viewH);
        kifuScroll = Math.max(0, Math.min(kifuMaxScroll, kifuScroll));

        g.enableScissor(x0 + 2, listTop, x1 - 5, listBot);
        if (kifu.isEmpty()) {
            g.drawString(font, tr("ui.none").getString(), x0 + 8, listTop + 4, 0xFF9E8B7A, false);
        } else {
            int y = listTop - kifuScroll;
            for (int i = 0; i < kifu.size(); i++) {
                if (y + lineH >= listTop && y <= listBot) {
                    boolean latest = (i == kifu.size() - 1);
                    if (latest) {
                        g.fill(x0 + 3, y - 1, x1 - 6, y + lineH - 1, 0x44FFD54F);
                    }
                    g.drawString(font, kifu.get(i), x0 + 6, y, latest ? 0xFFFFF59D : 0xFFE6D5C0, false);
                }
                y += lineH;
            }
        }
        g.disableScissor();

        if (kifuMaxScroll > 0) {
            int barX = x1 - 4;
            g.fill(barX, listTop, barX + 3, listBot, 0x55000000);
            int thumbH = Math.max(10, Math.round(viewH * (viewH / (float) contentH)));
            int thumbY = listTop + Math.round((viewH - thumbH) * (kifuScroll / (float) kifuMaxScroll));
            g.fill(barX, thumbY, barX + 3, thumbY + thumbH, 0xCCD9B25F);
        }
    }

    //? if >=1.20.5 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return handleScroll(mouseX, mouseY, scrollY);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        return handleScroll(mouseX, mouseY, scrollY);
    }
    *///?}

    private boolean handleScroll(double mouseX, double mouseY, double scrollY) {
        if (confirmResetOpen || promoFromX >= 0) return true;
        if (kifuExpanded && mouseX >= rightX && mouseX <= rightX + rightW && mouseY >= kifuTop && mouseY <= kifuBot) {
            if (kifuMaxScroll > 0) {
                kifuScroll = Math.max(0, Math.min(kifuMaxScroll, kifuScroll + (int) Math.round(-scrollY * 14.0)));
                return true;
            }
        }
        SeatedBoardCamera.adjustZoom(scrollY);
        return true;
    }

    //? if >=1.21.9 {
    /*@Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubled) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.buttonInfo().button();
    *///?} else {
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
    //?}
        BoardGameBlockEntity be = getBe();
        if (be == null) return false;
        BoardState state = be.getBoardState();
        refreshMoveSelection(state);
        int seat = mySeat(be);

        if (be.isDecidingFirst()) {
            //? if >=1.21.9 {
            /*for (Button count : stoneCounts) if (count.mouseClicked(event, doubled)) return true;
            if (!guessOddBtn.mouseClicked(event, doubled)) guessEvenBtn.mouseClicked(event, doubled);
            *///?} else {
            for (Button count : stoneCounts) if (count.mouseClicked(mouseX, mouseY, button)) return true;
            if (!guessOddBtn.mouseClicked(mouseX, mouseY, button)) guessEvenBtn.mouseClicked(mouseX, mouseY, button);
            //?}
            return true;
        }

        // 1. Incoming opponent consent popup (Agree / Decline)
        if (hasIncomingRequest(be, seat) && !confirmResetOpen) {
            if (button == 0) {
                int mx = this.width / 2;
                int my = this.height / 2;
                if (mouseY >= my + 6 && mouseY <= my + 28) {
                    if (mouseX >= mx - 88 && mouseX <= mx - 8) {
                        ClientBoardSelection.clear();
                        sendAction("APPROVE_REQ", "");
                        return true;
                    }
                    if (mouseX >= mx + 8 && mouseX <= mx + 88) {
                        sendAction("REJECT_REQ", "");
                        return true;
                    }
                }
            }
            return true;
        }

        // 2. Reset Confirmation Modal
        if (confirmResetOpen) {
            if (button == 0) {
                int mx = this.width / 2;
                int my = this.height / 2;
                if (mouseY >= my + 6 && mouseY <= my + 28) {
                    if (mouseX >= mx - 88 && mouseX <= mx - 8) {
                        ClientBoardSelection.clear();
                        sendAction("RESET", "");
                        confirmResetOpen = false;
                        return true;
                    }
                    if (mouseX >= mx + 8 && mouseX <= mx + 88) {
                        confirmResetOpen = false;
                        return true;
                    }
                }
            } else if (button == 1) {
                confirmResetOpen = false;
                return true;
            }
            return true;
        }

        // 3. Promotion Choice Modal
        if (promoFromX >= 0) {
            if (be.getGameType() == BoardGameType.CHESS) {
                int left = this.width / 2 - 2 * CHESS_PROMOTION_WIDTH;
                int index = (int) Math.floor((mouseX - left) / CHESS_PROMOTION_WIDTH);
                if (button == 0 && mouseY >= this.height / 2 - 6 && mouseY < this.height / 2 + 20
                        && index >= 0 && index < ChessEngine.PROMOTIONS.size()) {
                    sendAction("MOVE", BoardMove.promoteTo(promoFromX, promoFromY, promoToX, promoToY,
                            ChessEngine.PROMOTIONS.get(index)).encode());
                    ClientBoardSelection.clear();
                }
                promoFromX = -1;
                return true;
            }
            if (button == 0) {
                int mx = this.width / 2;
                int my = this.height / 2;
                if (mouseY >= my - 6 && mouseY <= my + 20) {
                    if (mouseX >= mx - 70 && mouseX <= mx - 6) {
                        sendAction("MOVE", BoardMove.move(promoFromX, promoFromY, promoToX, promoToY, true).encode());
                        ClientBoardSelection.clear();
                        promoFromX = -1;
                        return true;
                    }
                    if (mouseX >= mx + 6 && mouseX <= mx + 70) {
                        sendAction("MOVE", BoardMove.move(promoFromX, promoFromY, promoToX, promoToY, false).encode());
                        ClientBoardSelection.clear();
                        promoFromX = -1;
                        return true;
                    }
                }
            }
            promoFromX = -1;
            return true;
        }

        // 4. Go Mode Dropdown list click
        if (modeDropdownOpen && button == 0
                && mouseX >= rightX && mouseX <= rightX + rightW && mouseY >= modeDropTop && mouseY <= modeDropBot) {
            int cd = be.getSoloCooldownSeconds();
            for (int i = 0; i < GO_MODES.length; i++) {
                int y0 = modeDropTop + 2 + i * 16;
                if (mouseY >= y0 && mouseY <= y0 + 15) {
                    BoardGameType target = GO_MODES[i];
                    if (target != be.getGameType() && cd <= 0) {
                        ClientBoardSelection.clear();
                        sendAction("SWITCH_MODE", target.id);
                        modeDropdownOpen = false;
                    }
                    return true;
                }
            }
            return true;
        }

        // 5. Go Scoring panel button clicks ([确认结果] / [继续对局])
        GoGomokuEngine go = (be.getEngine() instanceof GoGomokuEngine ge) ? ge : null;
        if (go != null && go.isScoringMode() && !modeDropdownOpen && button == 0
                && mouseX >= rightX && mouseX <= rightX + rightW && mouseY >= scoreBoxTop && mouseY <= scoreBoxBot) {
            int btnY = scoreBoxTop + 37;
            int w2 = (rightW - 12) / 2;
            if (mouseY >= btnY && mouseY <= btnY + 15) {
                if (mouseX >= rightX + 4 && mouseX <= rightX + 4 + w2) {
                    sendAction("SCORE_CONFIRM", "");
                    return true;
                }
                if (mouseX >= rightX + 8 + w2 && mouseX <= rightX + rightW - 4) {
                    sendAction("SCORE_RESUME", "");
                    return true;
                }
            }
            return true;
        }

        // 6. Standard HUD widgets
        //? if >=1.21.9 {
        /*if (super.mouseClicked(event, doubled)) return true;
        *///?} else {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        //?}
        if (modeDropdownOpen) {
            modeDropdownOpen = false;
            return true;
        }
        if (isOverHud(mouseX, mouseY, be)) return false;

        if (button == 1) {
            ClientBoardSelection.clear();
            return true;
        }
        if (button != 0 || state.winner >= 0 || !be.canPlay(seat, state.turn)) return false;

        double[] uv = raycastBoardUV(be, mouseX, mouseY);
        if (uv == null) {
            ClientBoardSelection.clear();
            return false;
        }

        // 7. Shogi Komadai direct 3D click
        if (state.type == BoardGameType.SHOGI) {
            int[] kdHit = ClientBoardSelection.uvToKomadaiPiece(uv[0], uv[1], state.hand0, state.hand1);
            if (kdHit != null) {
                int hitSide = kdHit[0];
                int hitKind = kdHit[1];
                int hitIdx = kdHit[2];
                if (hitSide == state.turn) {
                    if (ClientBoardSelection.isDropIndexSelected(tablePos, hitSide, hitIdx)) {
                        ClientBoardSelection.clear();
                    } else {
                        ClientBoardSelection.selectDrop(tablePos, hitSide, hitKind, hitIdx);
                    }
                }
                return true;
            }
        }

        // 8. Main 3D board grid click
        int[] grid = ClientBoardSelection.uvToGrid(state.type, uv[0], uv[1]);
        if (grid == null) {
            ClientBoardSelection.clear();
            return false;
        }
        int gx = grid[0], gy = grid[1];

        // In Go Scoring Phase, clicking any stone group toggles Dead/Alive!
        if (go != null && go.isScoringMode()) {
            if (state.pieceAt(gx, gy) != 0) {
                sendAction("SCORE_TOGGLE_DEAD", gx + "," + gy);
            }
            return true;
        }

        if (state.type.isGoOrGomoku()) {
            sendAction("MOVE", BoardMove.place(gx, gy).encode());
            return true;
        }

        if (ClientBoardSelection.selectedDropPiece > 0 && state.type == BoardGameType.SHOGI) {
            boolean legalDrop = be.getEngine().legalDrops(ClientBoardSelection.selectedDropPiece).stream()
                    .anyMatch(d -> d.toX == gx && d.toY == gy);
            if (legalDrop) {
                sendAction("MOVE", BoardMove.drop(ClientBoardSelection.selectedDropPiece, gx, gy).encode());
                ClientBoardSelection.clear();
            } else if (state.pieceAt(gx, gy) != 0 && BoardState.ownerOf(state.pieceAt(gx, gy)) == state.turn) {
                ClientBoardSelection.selectCell(tablePos, gx, gy);
            } else {
                ClientBoardSelection.clear();
            }
            return true;
        }

        int clickedPiece = state.pieceAt(gx, gy);
        if (tablePos.equals(ClientBoardSelection.selectedPos) && ClientBoardSelection.selectedX >= 0 && ClientBoardSelection.selectedY >= 0) {
            int sx = ClientBoardSelection.selectedX;
            int sy = ClientBoardSelection.selectedY;
            if (sx == gx && sy == gy) {
                ClientBoardSelection.clear();
                return true;
            }
            if (clickedPiece != 0 && BoardState.ownerOf(clickedPiece) == state.turn) {
                ClientBoardSelection.selectCell(tablePos, gx, gy);
                return true;
            }
            BoardGameEngine engine = be.getEngine();
            List<BoardMove> legal = engine.legalMovesFrom(sx, sy);
            boolean targetLegal = legal.stream().anyMatch(m -> m.toX == gx && m.toY == gy);
            if (!targetLegal) {
                ClientBoardSelection.clear();
                return true;
            }
            boolean chessPromotion = state.type == BoardGameType.CHESS
                    && legal.stream().anyMatch(m -> m.toX == gx && m.toY == gy && m.promotionPiece != 0);
            if (chessPromotion || (state.type == BoardGameType.SHOGI
                    && engine.canPromote(sx, sy, gx, gy) && !engine.mustPromote(sx, sy, gx, gy))) {
                promoFromX = sx;
                promoFromY = sy;
                promoToX = gx;
                promoToY = gy;
                return true;
            }
            boolean forcePromote = state.type == BoardGameType.SHOGI && engine.mustPromote(sx, sy, gx, gy);
            sendAction("MOVE", BoardMove.move(sx, sy, gx, gy, forcePromote).encode());
            ClientBoardSelection.clear();
            return true;
        }

        if (clickedPiece != 0 && BoardState.ownerOf(clickedPiece) == state.turn) {
            ClientBoardSelection.selectCell(tablePos, gx, gy);
            return true;
        }
        return false;
    }

    private static Component chessStyleLabel() {
        return tr(ClientBoardSelection.flatChessPieces ? "ui.chess_discs" : "ui.chess_3d");
    }

    private void refreshMoveSelection(BoardState state) {
        if (selectionMoveCount != state.moveCount || selectionTurn != state.turn) {
            if (tablePos.equals(ClientBoardSelection.selectedPos)) ClientBoardSelection.clear();
            promoFromX = -1;
            selectionMoveCount = state.moveCount;
            selectionTurn = state.turn;
        }
    }

    private double[] raycastBoardUV(BoardGameBlockEntity be, double mouseX, double mouseY) {
        BlockState bs = be.getBlockState();
        if (!(bs.getBlock() instanceof BoardTableBlock tb)) return null;
        var ray = SeatedBoardCamera.boardRay(mouseX, mouseY, this.width, this.height);
        if (ray == null) return null;
        BoardGameType type = be.getGameType();
        Direction facing = be.boardFacing();
        double topY = tablePos.getY() + tb.getTableTopY(bs);
        if (type == BoardGameType.CHESS || type == BoardGameType.XIANGQI) {
            double[] origin = BoardTableBlock.worldHitToBoardUV(tablePos, facing, ray.eye());
            double[] ahead = BoardTableBlock.worldHitToBoardUV(tablePos, facing, ray.eye().add(ray.direction()));
            Vec3 localEye = new Vec3(origin[0], ray.eye().y - topY - 0.001, origin[1]);
            Vec3 localDirection = new Vec3(ahead[0] - origin[0], ray.direction().y, ahead[1] - origin[1]);
            boolean thisBoard = tablePos.equals(ClientBoardSelection.selectedPos);
            int selectedX = thisBoard ? ClientBoardSelection.selectedX : -1;
            int selectedY = thisBoard ? ClientBoardSelection.selectedY : -1;
            BoardState state = be.getBoardState();
            var clicked = type == BoardGameType.CHESS && !ClientBoardSelection.flatChessPieces
                    ? ChessPieces.pick(state, localEye, localDirection, selectedX, selectedY)
                    : ClientBoardSelection.pickRoundPiece(state, localEye, localDirection, selectedX, selectedY);
            if (clicked != null) return new double[] {
                    ClientBoardSelection.gridToBoardX(type, clicked[0]), ClientBoardSelection.gridToBoardZ(type, clicked[1])
            };
        }
        double yOffset = type == BoardGameType.CHESS || type == BoardGameType.XIANGQI || type.isGoOrGomoku() ? 0.004 : 0.015;
        Vec3 hit = ray.hitPlane(topY + yOffset);
        return hit == null ? null : BoardTableBlock.worldHitToBoardUV(tablePos, facing, hit);
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
