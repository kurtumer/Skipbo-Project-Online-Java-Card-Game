package networking;

import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.Player;
import Local.Model.Players.SmartStrategy;
import Local.Model.piles.BuildPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

import protocol.ProtocolException;
import protocol.common.ErrorCode;
import protocol.common.position.HandPosition;
import protocol.common.position.NumberedPilePosition;
import protocol.common.position.StockPilePosition;
import protocol.server.Round;
import protocol.server.Start;
import protocol.server.Stock;
import protocol.server.Turn;
import protocol.server.Winner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class GameRoom {
    private final ServerState state;
    private final Map<String, ClientHandler> handlersByName = new HashMap<>();
    private final Map<String, Player> playersByName = new HashMap<>();
    private final Map<String, ComputerPlayer> botPlayers = new HashMap<>();
    private final Set<String> botNames = new HashSet<>();
    private final List<String> playerOrder = new ArrayList<>();
    private final Set<String> activePlayers = new HashSet<>();
    private final Game game;
    private final boolean protocolFairness;

    private boolean awaitingEnd;
    private String awaitingEndPlayer;
    private boolean roomEnded;

    public GameRoom(ServerState state, List<ClientHandler> handlers, int botCount) {
        this.state = state;
        List<Player> players = new ArrayList<>();
        for (ClientHandler handler : handlers) {
            String name = handler.getPlayerName();
            ClientPlayer player = new ClientPlayer(name);
            players.add(player);
            playersByName.put(name, player);
            handlersByName.put(name, handler);
            playerOrder.add(name);
            activePlayers.add(name);
        }
        for (int i = 1; i <= botCount; i++) {
            String name = uniqueBotName(i);
            ComputerPlayer bot = new ComputerPlayer(name, new Hand(), new StockPile(), new SmartStrategy());
            players.add(bot);
            playersByName.put(name, bot);
            botPlayers.put(name, bot);
            botNames.add(name);
            playerOrder.add(name);
            activePlayers.add(name);
        }
        this.protocolFairness = Boolean.getBoolean("skipbo.protocol.fairness");
        this.game = new Game(players);
    }

    public void start() {
        broadcastStartState();
        playBotsIfNeeded();
    }

    public synchronized void handleCommand(ClientHandler handler, String command, String[] parts) {
        String playerName = handler.getPlayerName();
        if (playerName == null || !playersByName.containsKey(playerName)) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        if (!activePlayers.contains(playerName)) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        switch (command.toUpperCase(Locale.ROOT)) {
            case protocol.client.Play.COMMAND -> handlePlay(handler, parts);
            case protocol.client.End.COMMAND -> handleEnd(handler);
            case protocol.client.Hand.COMMAND -> sendHandTo(playerName);
            case protocol.client.Table.COMMAND -> sendTableTo(playerName);
            default -> handler.sendError(ErrorCode.INVALID_COMMAND);
        }
    }

    public synchronized void playerDisconnected(String name) {
        if (!activePlayers.remove(name)) {
            return;
        }
        handlersByName.remove(name);

        broadcastError(ErrorCode.PLAYER_DISCONNECTED);

        if (handlersByName.isEmpty() || activePlayers.size() < 2) {
            roomEnded = true;
            state.endRoom();
            return;
        }

        if (name.equals(getCurrentPlayerName())) {
            awaitingEnd = false;
            awaitingEndPlayer = null;
            advanceToNextActive();
            broadcastTurn();
            playBotsIfNeeded();
        }
    }

    private void handlePlay(ClientHandler handler, String[] parts) {
        if (parts.length < 3) {
            handler.sendError(ErrorCode.INVALID_COMMAND);
            return;
        }

        String playerName = handler.getPlayerName();
        if (!playerName.equals(getCurrentPlayerName())) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        if (awaitingEnd) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        PositionSpec from = PositionSpec.parse(parts[1]);
        PositionSpec to = PositionSpec.parse(parts[2]);
        if (from == null || to == null) {
            handler.sendError(ErrorCode.INVALID_MOVE);
            return;
        }

        if (!isMoveShapeValid(from, to)) {
            handler.sendError(ErrorCode.INVALID_MOVE);
            return;
        }

        Player player = playersByName.get(playerName);
        Moves move = null;
        protocol.common.position.Position fromPosition = null;
        protocol.common.position.Position toPosition = null;

        if (from.kind == PositionKind.STOCK && to.kind == PositionKind.BUILD) {
            move = new StockMoves('s', to.index);
            fromPosition = new StockPilePosition();
            toPosition = new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, to.index);
        } else if (from.kind == PositionKind.HAND) {
            CardSpec cardSpec = CardSpec.parse(from.cardToken);
            if (cardSpec == null) {
                handler.sendError(ErrorCode.INVALID_MOVE);
                return;
            }
            int handIndex = findHandIndex(player.getHand(), cardSpec);
            if (handIndex < 1) {
                handler.sendError(ErrorCode.INVALID_MOVE);
                return;
            }
            Card card = player.getHand().getCard(handIndex);
            protocol.common.Card protocolCard = toProtocolCard(card);
            if (protocolCard == null) {
                handler.sendError(ErrorCode.INVALID_MOVE);
                return;
            }
            fromPosition = new HandPosition(protocolCard);
            if (to.kind == PositionKind.BUILD) {
                move = new CardMoves('h', handIndex, 'b', to.index);
                toPosition = new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, to.index);
            } else if (to.kind == PositionKind.DISCARD) {
                move = new CardMoves('h', handIndex, 'd', to.index + 1);
                toPosition = new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, to.index);
            }
        } else if (from.kind == PositionKind.DISCARD && to.kind == PositionKind.BUILD) {
            move = new CardMoves('d', from.index + 1, 'b', to.index);
            fromPosition = new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, from.index);
            toPosition = new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, to.index);
        }

        if (move == null || fromPosition == null || toPosition == null) {
            handler.sendError(ErrorCode.INVALID_MOVE);
            return;
        }

        Game.MoveResult result = game.applyMove(move, player);
        if (!result.isApplied()) {
            handler.sendError(ErrorCode.INVALID_MOVE);
            return;
        }

        broadcast(buildPlayMessage(playerName, fromPosition, toPosition));

        if (from.kind == PositionKind.STOCK) {
            broadcastStock(playerName);
        }

        if (from.kind == PositionKind.HAND) {
            sendHandTo(playerName);
        }

        if (result.isEndTurn()) {
            awaitingEnd = true;
            awaitingEndPlayer = playerName;
        }

        if (game.gameOver()) {
            handleRoundEnd();
            playBotsIfNeeded();
            return;
        }

        if (player.getHand().isEmpty()) {
            game.refillHand(player);
            sendHandTo(playerName);
        }
    }

    private void handleEnd(ClientHandler handler) {
        String playerName = handler.getPlayerName();
        if (!playerName.equals(getCurrentPlayerName())) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        if (!awaitingEnd || !playerName.equals(awaitingEndPlayer)) {
            handler.sendError(ErrorCode.COMMAND_NOT_ALLOWED);
            return;
        }

        Player player = playersByName.get(playerName);
        game.refillHand(player);
        sendHandTo(playerName);
        awaitingEnd = false;
        awaitingEndPlayer = null;

        advanceToNextActive();
        broadcastTurn();
        playBotsIfNeeded();
    }

    private synchronized void handleRoundEnd() {
        Game.RoundResult result = game.finishRound();
        broadcast(buildRoundMessage());

        if (game.isMatchOver()) {
            String winnerMessage = buildWinnerMessage();
            broadcast(winnerMessage);
            if (handlersByName.isEmpty()) {
                System.out.println(winnerMessage);
                Player winner = game.getMatchWinner();
                if (winner != null) {
                    System.out.println("Winner: " + winner.getName() + " (" + game.getScore(winner) + ")");
                }
            }
            roomEnded = true;
            state.endRoom();
            return;
        }

        game.startNewRound(result.getWinner());
        awaitingEnd = false;
        awaitingEndPlayer = null;
        broadcastStartState();
    }

    private synchronized void broadcastStartState() {
        broadcast(new Start(playerOrder.toArray(new String[0])).transformToProtocolString());
        for (String name : playerOrder) {
            sendHandTo(name);
        }
        for (String name : playerOrder) {
            broadcastStock(name);
        }
        broadcastTurn();
    }

    private void broadcastTurn() {
        broadcast(new Turn(getCurrentPlayerName()).transformToProtocolString());
    }

    private void sendHandTo(String playerName) {
        Player player = playersByName.get(playerName);
        ClientHandler handler = handlersByName.get(playerName);
        if (player == null || handler == null) {
            return;
        }
        String[] cards = handToStrings(player.getHand());
        handler.send(new protocol.server.Hand(cards).transformToProtocolString());
    }

    private void sendTableTo(String playerName) {
        ClientHandler handler = handlersByName.get(playerName);
        if (handler == null) {
            return;
        }
        handler.send(buildTableMessage());
    }

    private void broadcastStock(String playerName) {
        Player player = playersByName.get(playerName);
        if (player == null) {
            return;
        }
        StockPile stockPile = player.getStockPile();
        String top = cardToProtocol(stockPile.peekTopCard());
        broadcast(new Stock(playerName, top).transformToProtocolString());
    }

    private String buildPlayMessage(String playerName, String fromToken, String toToken) {
        javax.swing.text.Position fromPos = new SwingPositionAdapter(fromToken);
        javax.swing.text.Position toPos = new SwingPositionAdapter(toToken);
        return new protocol.server.Play(fromPos, toPos, playerName).transformToProtocolString();
    }

    private String buildPlayMessage(String playerName, protocol.common.position.Position from,
                                    protocol.common.position.Position to) {
        return buildPlayMessage(playerName, from.toString(), to.toString());
    }

    private String buildTableMessage() {
        protocol.server.Table.PlayerTable[] playerDetails =
                new protocol.server.Table.PlayerTable[playerOrder.size()];
        for (int i = 0; i < playerOrder.size(); i++) {
            String name = playerOrder.get(i);
            Player player = playersByName.get(name);
            String discard1 = "X";
            String discard2 = "X";
            String discard3 = "X";
            String discard4 = "X";
            String stockToken = "X";
            if (player != null) {
                discard1 = cardToProtocol(player.getDiscardPile(1).peekTopCard());
                discard2 = cardToProtocol(player.getDiscardPile(2).peekTopCard());
                discard3 = cardToProtocol(player.getDiscardPile(3).peekTopCard());
                discard4 = cardToProtocol(player.getDiscardPile(4).peekTopCard());
                stockToken = cardToProtocol(player.getStockPile().peekTopCard());
            }
            String detailName = name + "." + stockToken;
            playerDetails[i] = new protocol.server.Table.PlayerTable(
                    detailName, null, discard1, discard2, discard3, discard4);
        }
        return new protocol.server.Table(
                playerDetails,
                buildPileTopToProtocol(game.getBuildPile(0)),
                buildPileTopToProtocol(game.getBuildPile(1)),
                buildPileTopToProtocol(game.getBuildPile(2)),
                buildPileTopToProtocol(game.getBuildPile(3))
        ).transformToProtocolString();
    }

    private String buildRoundMessage() {
        Round.Score[] scores = new Round.Score[playerOrder.size()];
        for (int i = 0; i < playerOrder.size(); i++) {
            String name = playerOrder.get(i);
            Player player = playersByName.get(name);
            scores[i] = new Round.Score(name, game.getScore(player));
        }
        return new Round(scores).transformToProtocolString();
    }

    private String buildWinnerMessage() {
        Winner.Score[] scores = new Winner.Score[playerOrder.size()];
        for (int i = 0; i < playerOrder.size(); i++) {
            String name = playerOrder.get(i);
            Player player = playersByName.get(name);
            scores[i] = new Winner.Score(name, game.getScore(player));
        }
        return new Winner(scores).transformToProtocolString();
    }

    private String[] handToStrings(Hand hand) {
        String[] cards = new String[hand.size()];
        for (int i = 0; i < hand.size(); i++) {
            cards[i] = cardToProtocol(hand.getCard(i + 1));
        }
        return cards;
    }

    private String cardToProtocol(Card card) {
        if (card == null) {
            return "X";
        }
        return card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
    }

    private String buildPileTopToProtocol(BuildPile pile) {
        Card top = pile.peekTopCard();
        if (top == null) {
            return "X";
        }
        if (top.isWild()) {
            return "SB" + pile.size();
        }
        return String.valueOf(top.getCardNumber());
    }

    private boolean isMoveShapeValid(PositionSpec from, PositionSpec to) {
        return switch (from.kind) {
            case STOCK -> to.kind == PositionKind.BUILD;
            case HAND -> to.kind == PositionKind.BUILD || to.kind == PositionKind.DISCARD;
            case DISCARD -> to.kind == PositionKind.BUILD;
            default -> false;
        };
    }

    private int findHandIndex(Hand hand, CardSpec spec) {
        for (int i = 1; i <= hand.size(); i++) {
            Card card = hand.getCard(i);
            if (spec.matches(card)) {
                return i;
            }
        }
        return -1;
    }

    private void advanceToNextActive() {
        if (activePlayers.isEmpty()) {
            return;
        }
        int attempts = 0;
        do {
            game.advanceTurn();
            attempts++;
        } while (!activePlayers.contains(getCurrentPlayerName()) && attempts <= game.getPlayers().size());
    }

    private String getCurrentPlayerName() {
        return game.getCurrentPlayer().getName();
    }

    private void broadcast(String message) {
        if (message == null) {
            return;
        }
        for (ClientHandler handler : handlersByName.values()) {
            handler.send(message);
        }
    }

    private void broadcastError(ErrorCode code) {
        broadcast(new protocol.server.Error(code).transformToProtocolString());
    }

    private synchronized void playBotsIfNeeded() {
        if (roomEnded) {
            return;
        }
        while (isCurrentPlayerBot()) {
            ComputerPlayer bot = botPlayers.get(getCurrentPlayerName());
            if (bot == null) {
                return;
            }
            playBotTurn(bot);
            if (game.gameOver()) {
                handleRoundEnd();
                if (roomEnded) {
                    return;
                }
                continue;
            }
            advanceToNextActive();
            broadcastTurn();
        }
    }

    private synchronized void playBotTurn(ComputerPlayer bot) {
        boolean turnOver = false;
        while (!turnOver && !game.gameOver()) {
            Moves move = protocolFairness ? determineFairBotMove(bot) : bot.determineMove(game);
            if (move == null) {
                turnOver = true;
                break;
            }
            MoveTokens tokens = buildMoveTokens(bot, move);
            if (tokens == null) {
                turnOver = true;
                break;
            }
            Game.MoveResult result = game.applyMove(move, bot);
            if (!result.isApplied()) {
                turnOver = true;
                break;
            }

            broadcast(buildPlayMessage(bot.getName(), tokens.from, tokens.to));

            if (move instanceof StockMoves) {
                broadcastStock(bot.getName());
            }

            if (result.isEndTurn()) {
                game.refillHand(bot);
                turnOver = true;
                break;
            }

            if (bot.getHand().isEmpty()) {
                game.refillHand(bot);
            }
        }
    }

    private Moves determineFairBotMove(ComputerPlayer bot) {
        ProtocolFairnessBridge bridge = new ProtocolFairnessBridge(game, bot.getName());
        ProtocolFairnessBridge.EnhancedFairView fair = bridge.createFairView();
        if (fair.self == null) {
            return bot.determineMove(game);
        }
        if (bot.getStrategy() instanceof SmartStrategy smart) {
            return smart.determineMoveWithSeen(
                    fair.game,
                    fair.self,
                    fair.seenNumbers,
                    fair.seenWild,
                    fair.seenTotal
            );
        }
        return bot.getStrategy().determineMove(fair.game, fair.self);
    }

    private boolean isCurrentPlayerBot() {
        return botNames.contains(getCurrentPlayerName());
    }

    private String uniqueBotName(int index) {
        String base = "BOT" + index;
        String name = base;
        int suffix = 1;
        while (playersByName.containsKey(name)) {
            name = base + "_" + suffix;
            suffix++;
        }
        return name;
    }

    private MoveTokens buildMoveTokens(Player player, Moves move) {
        if (move instanceof StockMoves stockMoves) {
            return new MoveTokens(
                    new StockPilePosition(),
                    new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, stockMoves.getBuildIndex())
            );
        }
        if (move instanceof CardMoves cardMoves) {
            protocol.common.position.Position fromPosition;
            if (cardMoves.getFromPile() == 'h') {
                Card card = player.getHand().getCard(cardMoves.getFromIndex());
                protocol.common.Card protocolCard = toProtocolCard(card);
                if (protocolCard == null) {
                    return null;
                }
                fromPosition = new HandPosition(protocolCard);
            } else if (cardMoves.getFromPile() == 'd') {
                fromPosition = new NumberedPilePosition(
                        NumberedPilePosition.Pile.DISCARD_PILE,
                        cardMoves.getFromIndex() - 1
                );
            } else {
                return null;
            }

            protocol.common.position.Position toPosition;
            if (cardMoves.getToPile() == 'b') {
                toPosition = new NumberedPilePosition(
                        NumberedPilePosition.Pile.BUILDING_PILE,
                        cardMoves.getToIndex()
                );
            } else if (cardMoves.getToPile() == 'd') {
                toPosition = new NumberedPilePosition(
                        NumberedPilePosition.Pile.DISCARD_PILE,
                        cardMoves.getToIndex() - 1
                );
            } else {
                return null;
            }
            return new MoveTokens(fromPosition, toPosition);
        }
        return null;
    }

    private static final class MoveTokens {
        private final protocol.common.position.Position from;
        private final protocol.common.position.Position to;

        private MoveTokens(protocol.common.position.Position from, protocol.common.position.Position to) {
            this.from = from;
            this.to = to;
        }
    }

    private static final class ClientPlayer extends Player {
        private ClientPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    private enum PositionKind {
        HAND,
        STOCK,
        DISCARD,
        BUILD
    }

    private static final class SwingPositionAdapter implements javax.swing.text.Position {
        private final String token;

        private SwingPositionAdapter(String token) {
            this.token = token;
        }

        @Override
        public int getOffset() {
            return 0;
        }

        @Override
        public String toString() {
            return token;
        }
    }

    private static final class PositionSpec {
        private final PositionKind kind;
        private final int index;
        private final String cardToken;
        private final String raw;

        private PositionSpec(PositionKind kind, int index, String cardToken, String raw) {
            this.kind = kind;
            this.index = index;
            this.cardToken = cardToken;
            this.raw = raw;
        }

        private static PositionSpec parse(String token) {
            if (token == null) {
                return null;
            }
            String trimmed = token.trim();
            if (trimmed.equalsIgnoreCase("S")) {
                return new PositionSpec(PositionKind.STOCK, -1, null, "S");
            }
            if (trimmed.length() >= 2 && trimmed.charAt(1) == '.') {
                char prefix = Character.toUpperCase(trimmed.charAt(0));
                String value = trimmed.substring(2).trim();
                if (prefix == 'H') {
                    if (value.isEmpty()) {
                        return null;
                    }
                    CardSpec spec = CardSpec.parse(value);
                    if (spec == null || (spec.skipBo && spec.number != null)) {
                        return null;
                    }
                    String card = value.toUpperCase(Locale.ROOT);
                    return new PositionSpec(PositionKind.HAND, -1, card, "H." + card);
                }
                if (prefix == 'D' || prefix == 'B') {
                    int idx;
                    try {
                        idx = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                    if (idx < 0 || idx > 3) {
                        return null;
                    }
                    PositionKind kind = prefix == 'D' ? PositionKind.DISCARD : PositionKind.BUILD;
                    return new PositionSpec(kind, idx, null, prefix + "." + idx);
                }
            }
            return null;
        }
    }

    private static final class CardSpec {
        private final boolean skipBo;
        private final Integer number;

        private CardSpec(boolean skipBo, Integer number) {
            this.skipBo = skipBo;
            this.number = number;
        }

        private static CardSpec parse(String token) {
            if (token == null || token.isBlank()) {
                return null;
            }
            String value = token.trim().toUpperCase(Locale.ROOT);
            if (value.startsWith("SB")) {
                if (value.length() == 2) {
                    return new CardSpec(true, null);
                }
                String digits = value.substring(2);
                try {
                    int number = Integer.parseInt(digits);
                    if (number < 1 || number > 12) {
                        return null;
                    }
                    return new CardSpec(true, number);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            try {
                int number = Integer.parseInt(value);
                if (number < 1 || number > 12) {
                    return null;
                }
                return new CardSpec(false, number);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private boolean matches(Card card) {
            if (card == null) {
                return false;
            }
            if (skipBo) {
                return card.isWild();
            }
            return !card.isWild() && card.getCardNumber() == number;
        }
    }

    private protocol.common.Card toProtocolCard(Card card) {
        if (card == null) {
            return null;
        }
        if (card.isWild()) {
            return new protocol.common.Card((Integer) null);
        }
        try {
            return new protocol.common.Card(card.getCardNumber());
        } catch (ProtocolException e) {
            return null;
        }
    }
}
