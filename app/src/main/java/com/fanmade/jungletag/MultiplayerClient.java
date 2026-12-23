package com.fanmade.jungletag;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

final class MultiplayerClient extends WebSocketListener {
    interface Listener {
        void onConnected(String playerId, String roomCode, int rankPoints);
        void onRoomCreated(String roomCode);
        void onRemotePlayer(GameRenderer.RemotePlayer player);
        void onRemotePlayerLeft(String playerId);
        void onItemState(String itemId, String holderId);
        void onLeaderboard(List<LeaderboardEntry> entries);
        void onRankedStarted(String mode, List<String> infectedIds, int checkpointCount);
        void onInfectionUpdate(List<String> infectedIds);
        void onObbyCheckpoint(int completed, int total);
        void onRankedResult(List<String> winnerIds, String winnerName, String mode, int rankPoints, int pointsEarned);
        void onRankedCancelled(String mode);
        void onServerMessage(String message);
        void onConnectionError(String message);
    }

    static final class LeaderboardEntry {
        final String name;
        final int tags;
        final int rankPoints;

        LeaderboardEntry(String name, int tags, int rankPoints) {
            this.name = name;
            this.tags = tags;
            this.rankPoints = rankPoints;
        }
    }

    private final OkHttpClient client = new OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .build();
    private final Listener listener;
    private WebSocket socket;
    private String room;
    private String playerName;
    private String profileId;
    private boolean createRoom;
    private String playerId;
    private boolean joined;

    MultiplayerClient(Listener listener) {
        this.listener = listener;
    }

    void connect(String serverUrl, String room, String playerName, String profileId, boolean createRoom) {
        this.room = room;
        this.playerName = playerName;
        this.profileId = profileId;
        this.createRoom = createRoom;
        Request request = new Request.Builder().url(serverUrl).build();
        socket = client.newWebSocket(request, this);
    }

    @Override
    public void onOpen(WebSocket webSocket, Response response) {
        JSONObject message = new JSONObject();
        try {
            message.put("type", createRoom ? "create_room" : "join");
            message.put("room", room);
            message.put("name", playerName);
            message.put("profileId", profileId);
            webSocket.send(message.toString());
        } catch (JSONException exception) {
            listener.onConnectionError("Gagal membentuk data ruang.");
            webSocket.close(1000, "Invalid join data");
        }
    }

    @Override
    public void onMessage(WebSocket webSocket, String text) {
        try {
            JSONObject message = new JSONObject(text);
            String type = message.optString("type");
            switch (type) {
                case "welcome":
                    playerId = message.optString("id");
                    room = message.optString("room", room);
                    JSONArray players = message.optJSONArray("players");
                    if (players != null) {
                        for (int i = 0; i < players.length(); i++) {
                            listener.onRemotePlayer(parsePlayer(players.getJSONObject(i)));
                        }
                    }
                    JSONArray items = message.optJSONArray("items");
                    if (items != null) {
                        for (int i = 0; i < items.length(); i++) {
                            JSONObject item = items.getJSONObject(i);
                            listener.onItemState(item.optString("id"), nullableString(item, "holderId"));
                        }
                    }
                    joined = true;
                    listener.onConnected(playerId, room, message.optInt("rankPoints", 0));
                    break;
                case "room_created":
                    room = message.optString("room", room);
                    listener.onRoomCreated(room);
                    break;
                case "player_join":
                case "player_state":
                    listener.onRemotePlayer(parsePlayer(message.getJSONObject("player")));
                    break;
                case "player_leave":
                    listener.onRemotePlayerLeft(message.optString("id"));
                    break;
                case "item_state":
                    JSONObject item = message.getJSONObject("item");
                    listener.onItemState(item.optString("id"), nullableString(item, "holderId"));
                    break;
                case "tagged":
                    listener.onServerMessage("TAG ONLINE!");
                    break;
                case "leaderboard":
                    List<LeaderboardEntry> entries = new ArrayList<>();
                    JSONArray leaderboard = message.optJSONArray("entries");
                    if (leaderboard != null) {
                        for (int i = 0; i < leaderboard.length(); i++) {
                            JSONObject entry = leaderboard.getJSONObject(i);
                            entries.add(new LeaderboardEntry(
                                    entry.optString("name", "Gorilla"),
                                    entry.optInt("tags", 0),
                                    entry.optInt("rankPoints", 0)
                            ));
                        }
                    }
                    listener.onLeaderboard(entries);
                    break;
                case "ranked_started":
                    listener.onRankedStarted(
                            message.optString("mode"),
                            stringList(message.optJSONArray("infectedIds")),
                            message.optInt("checkpointCount", 0)
                    );
                    break;
                case "infection_update":
                    listener.onInfectionUpdate(stringList(message.optJSONArray("infectedIds")));
                    break;
                case "obby_checkpoint":
                    listener.onObbyCheckpoint(
                            message.optInt("completed", 0),
                            message.optInt("total", 0)
                    );
                    break;
                case "rank_result":
                    int updatedRankPoints = -1;
                    JSONArray rankChanges = message.optJSONArray("rankChanges");
                    if (rankChanges != null) {
                        for (int i = 0; i < rankChanges.length(); i++) {
                            JSONObject change = rankChanges.getJSONObject(i);
                            if (playerId.equals(change.optString("playerId"))) {
                                updatedRankPoints = change.optInt("rankPoints", 0);
                            }
                        }
                    }
                    listener.onRankedResult(
                            stringList(message.optJSONArray("winnerIds")),
                            message.optString("winnerName", "No winner"),
                            message.optString("mode"),
                            updatedRankPoints,
                            message.optInt("pointsEarned", 0)
                    );
                    break;
                case "ranked_cancelled":
                    listener.onRankedCancelled(message.optString("mode"));
                    break;
                case "error":
                    String serverError = message.optString("message", "Kesalahan server.");
                    if (joined) listener.onServerMessage(serverError);
                    else listener.onConnectionError(serverError);
                    break;
                default:
                    listener.onServerMessage("Pesan server tidak dikenali.");
                    break;
            }
        } catch (JSONException exception) {
            listener.onConnectionError("Data dari server tidak valid.");
        }
    }

    @Override
    public void onFailure(WebSocket webSocket, Throwable error, Response response) {
        String message = error.getMessage();
        String detail = message == null ? "Koneksi multiplayer gagal." : message;
        boolean wasJoined = joined;
        joined = false;
        if (wasJoined) listener.onServerMessage("Koneksi terputus: " + detail);
        else listener.onConnectionError(detail);
    }

    @Override
    public void onClosed(WebSocket webSocket, int code, String reason) {
        if (joined) listener.onServerMessage("Koneksi multiplayer terputus.");
        joined = false;
    }

    void sendState(float x, float y, float z, float yaw,
                   float red, float green, float blue, String carryingItem) {
        JSONObject message = new JSONObject();
        try {
            message.put("type", "state");
            message.put("x", x);
            message.put("y", y);
            message.put("z", z);
            message.put("yaw", yaw);
            message.put("r", red);
            message.put("g", green);
            message.put("b", blue);
            message.put("carryingItem", carryingItem == null ? JSONObject.NULL : carryingItem);
            send(message);
        } catch (JSONException exception) {
            listener.onServerMessage("Gagal mengirim posisi.");
        }
    }

    void takeItem(String itemId) {
        sendAction("item_take", "itemId", itemId);
    }

    void dropItem(String itemId) {
        sendAction("item_drop", "itemId", itemId);
    }

    void sendTag(String targetId) {
        sendAction("tag", "targetId", targetId);
    }

    void requestLeaderboard() {
        sendType("leaderboard");
    }

    void startRanked(String mode) {
        sendAction("start_ranked", "mode", mode);
    }

    void updateProfile(String name) {
        JSONObject message = new JSONObject();
        try {
            message.put("type", "profile_update");
            message.put("name", name);
            send(message);
        } catch (JSONException exception) {
            listener.onServerMessage("Gagal memperbarui profil.");
        }
    }

    void close() {
        joined = false;
        if (socket != null) socket.close(1000, "Leaving room");
        client.dispatcher().executorService().shutdown();
    }

    private void sendAction(String type, String key, String value) {
        JSONObject message = new JSONObject();
        try {
            message.put("type", type);
            message.put(key, value);
            send(message);
        } catch (JSONException exception) {
            listener.onServerMessage("Gagal mengirim aksi.");
        }
    }

    private void sendType(String type) {
        JSONObject message = new JSONObject();
        try {
            message.put("type", type);
            send(message);
        } catch (JSONException exception) {
            listener.onServerMessage("Gagal mengirim permintaan.");
        }
    }

    private void send(JSONObject message) {
        WebSocket current = socket;
        if (current != null && joined) current.send(message.toString());
    }

    private GameRenderer.RemotePlayer parsePlayer(JSONObject value) {
        String carrying = nullableString(value, "carryingItem");
        return new GameRenderer.RemotePlayer(
                value.optString("id"),
                value.optString("name", "Player"),
                (float) value.optDouble("x", 0),
                (float) value.optDouble("y", 0),
                (float) value.optDouble("z", 0),
                (float) value.optDouble("yaw", 0),
                (float) value.optDouble("r", 0.4),
                (float) value.optDouble("g", 0.8),
                (float) value.optDouble("b", 0.5),
                carrying
        );
    }

    private String nullableString(JSONObject value, String key) {
        Object raw = value.opt(key);
        return raw == null || raw == JSONObject.NULL ? null : String.valueOf(raw);
    }

    private List<String> stringList(JSONArray values) {
        List<String> result = new ArrayList<>();
        if (values == null) return result;
        for (int i = 0; i < values.length(); i++) {
            String value = values.optString(i);
            if (!value.isEmpty()) result.add(value);
        }
        return result;
    }
}
