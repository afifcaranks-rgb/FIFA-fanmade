package com.fanmade.jungletag;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

final class GameRenderer implements GLSurfaceView.Renderer {
    interface HudListener {
        void onHudUpdate(int secondsLeft, int tags, String message);
        void onSkinStationResult(boolean available);
        void onGameReady();
    }

    private static final float FIELD_X = 18f;
    private static final float FIELD_Z = 12f;
    private static final float STATION_X = 0f;
    private static final float STATION_Z = -7f;
    private static final float[][] OBBY_CHECKPOINTS = {
            {-7, 3}, {0, -5}, {7, 3}, {0, 9}
    };
    private static final float[][] OBBY_OBSTACLES = {
            {-3.5f, -1f, 2.5f, 0.4f, 0.65f},
            {3.5f, -1f, 2.5f, 0.4f, 0.65f},
            {3.5f, 6f, 0.4f, 1.8f, 0.65f},
    };
    private static final float[][] TREE_POSITIONS = {
            {-16, -9}, {-12, 10}, {-7, -10}, {-2, 9}, {4, -10}, {9, 10}, {14, -8},
            {16, 8}, {-17, 1}, {17, -1}, {-10, 4}, {11, -4}, {5, 6}, {-5, -6},
            {-14, -4}, {-13, 6}, {0, 10}, {14, 3}, {9, -10}, {-3, -10}, {3, 5}
    };
    private final Random random = new Random();
    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] viewModel = new float[16];
    private final float[] model = new float[16];
    private final float[] localModel = new float[16];
    private final float[] mvp = new float[16];
    private final float[] root = new float[16];
    private final List<Bot> bots = new ArrayList<>();
    private final List<Collectible> collectibles = new CopyOnWriteArrayList<>();
    private final Map<String, RemotePlayer> remotePlayers = new ConcurrentHashMap<>();
    private final Set<String> infectedPlayers = ConcurrentHashMap.newKeySet();

    private volatile HudListener hudListener;
    private volatile float leftHandX;
    private volatile float leftHandY;
    private volatile float rightHandX;
    private volatile float rightHandY;
    private volatile boolean startRequested;
    private volatile boolean paused;
    private volatile boolean rankedActive;
    private volatile String rankedMode;
    private volatile int obbyProgress;
    private volatile boolean rankedRoundStartPending;
    private volatile int roundDurationSeconds = 120;
    private volatile boolean nearSkinStation;
    private volatile float skinR = 0.55f;
    private volatile float skinG = 0.78f;
    private volatile float skinB = 0.28f;
    private volatile float climbInput;
    private volatile int pendingJumps;
    private volatile int pendingTags;

    private Mesh sphere;
    private Mesh cube;
    private Mesh cylinder;
    private int program;
    private int positionLocation;
    private int normalLocation;
    private int mvpLocation;
    private int modelLocation;
    private int colorLocation;
    private int lightLocation;
    private float playerX;
    private float playerZ = 5f;
    private float velocityX;
    private float velocityZ;
    private float playerHeight;
    private float verticalVelocity;
    private float yaw;
    private float cameraYaw;
    private float animationTime;
    private float elapsed;
    private float hudElapsed;
    private float tugTimer;
    private float tugCooldown;
    private float networkElapsed;
    private float climbMessageCooldown;
    private int tags;
    private int secondsLeft = 120;
    private int tugSide;
    private volatile String localPlayerId = "local";
    private volatile String heldItemId;
    private volatile MultiplayerClient multiplayerClient;
    private long previousFrame;
    private String pendingMessage = "GERAKKAN KEDUA TANGAN UNTUK BERGERAK";
    private String publishedMessage = "";
    private int publishedSeconds = -1;
    private boolean ended;
    private boolean started;

    GameRenderer(HudListener hudListener) {
        this.hudListener = hudListener;
        resetBots();
        if (multiplayerClient == null) resetCollectibles();
    }

    void setHudListener(HudListener listener) {
        hudListener = listener;
    }

    void setHandInput(int side, float x, float y) {
        if (side == 0) {
            leftHandX = x;
            leftHandY = y;
        } else {
            rightHandX = x;
            rightHandY = y;
        }
    }

    void setSkinColor(float red, float green, float blue) {
        skinR = red;
        skinG = green;
        skinB = blue;
    }

    void startRankedRound(String mode, List<String> infectedIds) {
        rankedMode = mode;
        rankedActive = true;
        obbyProgress = 0;
        rankedRoundStartPending = true;
        infectedPlayers.clear();
        infectedPlayers.addAll(infectedIds);
        pendingMessage = mode.equals("obby") ? "RANKED OBBY DIMULAI" : "RANKED INFEKSI DIMULAI";
    }

    void updateInfectedPlayers(List<String> infectedIds) {
        infectedPlayers.clear();
        infectedPlayers.addAll(infectedIds);
    }

    void setObbyProgress(int completed, int total) {
        obbyProgress = completed;
        pendingMessage = completed >= total ? "FINISH OBBY!" : "CHECKPOINT " + completed + "/" + total;
    }

    void finishRankedRound() {
        rankedActive = false;
        rankedMode = null;
        rankedRoundStartPending = false;
        roundDurationSeconds = 120;
        infectedPlayers.clear();
    }

    void setClimbInput(float value) {
        climbInput = value;
    }

    void interactItem() {
        if (heldItemId != null) {
            if (multiplayerClient != null) multiplayerClient.dropItem(heldItemId);
            else setItemHolder(heldItemId, null);
            pendingMessage = "ITEM DILEPAS";
            return;
        }
        Collectible closest = null;
        float closestDistance = 1.8f;
        for (Collectible item : collectibles) {
            if (item.holderId != null) continue;
            float distance = (float) Math.hypot(item.x - playerX, item.z - playerZ);
            if (distance < closestDistance) {
                closest = item;
                closestDistance = distance;
            }
        }
        if (closest == null) {
            pendingMessage = "DEKATI ITEM UNTUK MENGAMBIL";
            return;
        }
        if (multiplayerClient != null) {
            multiplayerClient.takeItem(closest.id);
            pendingMessage = "MENGAMBIL ITEM...";
        } else {
            setItemHolder(closest.id, localPlayerId);
            pendingMessage = "ITEM DIPEGANG";
        }
    }

    void setMultiplayerClient(MultiplayerClient client) {
        multiplayerClient = client;
    }

    void setLocalPlayerId(String id) {
        localPlayerId = id;
    }

    void updateRemotePlayer(RemotePlayer player) {
        remotePlayers.put(player.id, player);
    }

    void removeRemotePlayer(String id) {
        remotePlayers.remove(id);
    }

    void setItemHolder(String itemId, String holderId) {
        for (Collectible item : collectibles) {
            if (!item.id.equals(itemId)) continue;
            item.holderId = holderId;
            if (localPlayerId.equals(holderId)) heldItemId = itemId;
            else if (itemId.equals(heldItemId)) heldItemId = null;
            return;
        }
    }

    void startGame() {
        startRequested = true;
    }

    void setGamePaused(boolean value) {
        paused = value;
    }

    void requestSkinStation() {
        HudListener listener = hudListener;
        if (listener != null) listener.onSkinStationResult(nearSkinStation);
    }

    void jump() {
        pendingJumps++;
    }

    void tagNearby() {
        pendingTags++;
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.42f, 0.70f, 0.91f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_CULL_FACE);
        GLES20.glCullFace(GLES20.GL_BACK);
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        positionLocation = GLES20.glGetAttribLocation(program, "aPosition");
        normalLocation = GLES20.glGetAttribLocation(program, "aNormal");
        mvpLocation = GLES20.glGetUniformLocation(program, "uMvp");
        modelLocation = GLES20.glGetUniformLocation(program, "uModel");
        colorLocation = GLES20.glGetUniformLocation(program, "uColor");
        lightLocation = GLES20.glGetUniformLocation(program, "uLight");
        sphere = createSphere(9, 12);
        cube = createCube();
        cylinder = createCylinder(12);
        previousFrame = System.nanoTime();
        HudListener listener = hudListener;
        if (listener != null) listener.onGameReady();
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float ratio = (float) width / Math.max(1, height);
        Matrix.perspectiveM(projection, 0, 58f, ratio, 0.1f, 140f);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        long now = System.nanoTime();
        float dt = Math.min((now - previousFrame) / 1_000_000_000f, 0.045f);
        previousFrame = now;
        update(dt);

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glUniform3f(lightLocation, -0.38f, 0.82f, 0.42f);
        updateCamera();
        drawArena();
        drawPlayer();
        for (Bot bot : bots) drawBot(bot);
        for (RemotePlayer player : remotePlayers.values()) drawRemotePlayer(player);
        drawCollectibles();
        drawHeldItems();

        hudElapsed += dt;
        if (hudElapsed >= 0.2f) {
            hudElapsed = 0;
            HudListener listener = hudListener;
            if (listener != null && (publishedSeconds != secondsLeft || !publishedMessage.equals(pendingMessage))) {
                boolean messageChanged = !publishedMessage.equals(pendingMessage);
                listener.onHudUpdate(secondsLeft, tags, messageChanged ? pendingMessage : null);
                publishedMessage = pendingMessage;
                publishedSeconds = secondsLeft;
            }
        }
    }

    private void update(float dt) {
        if (startRequested) {
            startRequested = false;
            playerX = 0;
            playerZ = 5f;
            velocityX = 0;
            velocityZ = 0;
            playerHeight = 0;
            verticalVelocity = 0;
            yaw = 0;
            cameraYaw = 0;
            elapsed = 0;
            networkElapsed = 0;
            tags = 0;
            roundDurationSeconds = rankedActive ? 180 : 120;
            secondsLeft = roundDurationSeconds;
            tugTimer = 0;
            tugCooldown = 0;
            nearSkinStation = false;
            heldItemId = null;
            resetCollectibles();
            ended = false;
            started = true;
            resetBots();
            pendingMessage = "GERAKKAN KEDUA TANGAN UNTUK BERGERAK";
        }
        if (rankedRoundStartPending) {
            rankedRoundStartPending = false;
            roundDurationSeconds = 180;
            elapsed = 0;
            secondsLeft = roundDurationSeconds;
            ended = false;
        }
        if (paused) return;
        if (!started) {
            animationTime += dt;
            updateBots(dt);
            return;
        }

        tugTimer = Math.max(0, tugTimer - dt);
        tugCooldown = Math.max(0, tugCooldown - dt);
        climbMessageCooldown = Math.max(0, climbMessageCooldown - dt);
        if (!ended) {
            elapsed += dt;
            secondsLeft = Math.max(0, roundDurationSeconds - (int) elapsed);
            if (secondsLeft == 0) {
                ended = true;
                pendingMessage = "WAKTU HABIS  •  TAG " + tags;
                leftHandX = 0;
                leftHandY = 0;
                rightHandX = 0;
                rightHandY = 0;
            }
        }

        float moveX = (leftHandX + rightHandX) * 0.5f;
        float moveY = (leftHandY + rightHandY) * 0.5f;
        float forwardX = (float) Math.sin(cameraYaw);
        float forwardZ = (float) -Math.cos(cameraYaw);
        float rightX = (float) Math.cos(cameraYaw);
        float rightZ = (float) Math.sin(cameraYaw);
        float inputX = moveX * rightX - moveY * forwardX;
        float inputZ = moveX * rightZ - moveY * forwardZ;
        float inputLength = (float) Math.hypot(inputX, inputZ);
        if (inputLength > 1) {
            inputX /= inputLength;
            inputZ /= inputLength;
        }

        velocityX += inputX * 18f * dt;
        velocityZ += inputZ * 18f * dt;
        float drag = (moveX == 0 && moveY == 0) ? Math.max(0, 1f - 4.8f * dt) : Math.max(0, 1f - 1.3f * dt);
        velocityX *= drag;
        velocityZ *= drag;

        int jumps = pendingJumps;
        int tagActions = pendingTags;
        pendingJumps = 0;
        pendingTags = 0;
        if (!ended && jumps > 0 && playerHeight <= 0.02f) {
            verticalVelocity = 5.3f;
            pendingMessage = "LOMPAT!";
        }

        float speed = (float) Math.hypot(velocityX, velocityZ);
        if (speed > 7.3f) {
            velocityX *= 7.3f / speed;
            velocityZ *= 7.3f / speed;
            speed = 7.3f;
        }
        float previousX = playerX;
        float previousZ = playerZ;
        playerX += velocityX * dt;
        playerZ += velocityZ * dt;
        playerX = clamp(playerX, -FIELD_X + 1.2f, FIELD_X - 1.2f);
        playerZ = clamp(playerZ, -FIELD_Z + 1.2f, FIELD_Z - 1.2f);
        resolveObbyObstacles(previousX, previousZ);

        if (speed > 0.25f) {
            yaw = (float) Math.atan2(velocityX, -velocityZ);
            cameraYaw += angleDifference(yaw, cameraYaw) * Math.min(1f, dt * 4f);
        }
        animationTime += dt * (2f + speed * 1.6f);

        updateBots(dt);
        boolean near = Math.hypot(playerX - STATION_X, playerZ - STATION_Z) < 3.8f;
        if (near && !nearSkinStation) pendingMessage = "KOMPUTER LOBBY TERSEDIA";
        nearSkinStation = near;
        if (!ended && tugCooldown == 0) checkBotTug();
        if (!ended && tagActions > 0) attemptTag();

        boolean nearClimbable = isNearClimbable();
        if (climbInput != 0 && nearClimbable) {
            playerHeight = clamp(playerHeight + climbInput * dt * 2.8f, 0, 7f);
            verticalVelocity = 0;
        } else {
            playerHeight += verticalVelocity * dt;
            verticalVelocity -= 12f * dt;
            if (playerHeight < 0) {
                playerHeight = 0;
                verticalVelocity = 0;
            }
        }
        if (climbInput != 0 && !nearClimbable && climbMessageCooldown == 0) {
            pendingMessage = "DEKATI BATANG POHON UNTUK MEMANJAT";
            climbMessageCooldown = 1.5f;
        }

        networkElapsed += dt;
        if (multiplayerClient != null && started && networkElapsed >= 0.08f) {
            networkElapsed = 0;
            multiplayerClient.sendState(playerX, playerHeight, playerZ, yaw, skinR, skinG, skinB, heldItemId);
        }
    }

    private void checkBotTug() {
        Bot closest = null;
        float closestDistance = 1.65f;
        for (Bot bot : bots) {
            float distance = (float) Math.hypot(bot.x - playerX, bot.z - playerZ);
            if (distance < closestDistance) {
                closest = bot;
                closestDistance = distance;
            }
        }
        if (closest == null) return;

        tugSide = closest.x >= playerX ? 1 : -1;
        tugTimer = 0.75f;
        tugCooldown = 4f;
        float dx = playerX - closest.x;
        float dz = playerZ - closest.z;
        float distance = Math.max(0.1f, (float) Math.hypot(dx, dz));
        velocityX += dx / distance * 1.8f;
        velocityZ += dz / distance * 1.8f;
        pendingMessage = "TANGAN KETARIK!";
    }

    private void updateBots(float dt) {
        for (Bot bot : bots) {
            bot.changeTargetIn -= dt;
            if (bot.changeTargetIn <= 0) {
                bot.changeTargetIn = 1.6f + random.nextFloat() * 2.2f;
                bot.targetX = -FIELD_X + 3f + random.nextFloat() * (FIELD_X * 2f - 6f);
                bot.targetZ = -FIELD_Z + 3f + random.nextFloat() * (FIELD_Z * 2f - 6f);
            }
            float dx = bot.targetX - bot.x;
            float dz = bot.targetZ - bot.z;
            float distance = (float) Math.hypot(dx, dz);
            if (distance > 0.2f) {
                float step = Math.min(distance, dt * 2.3f);
                bot.x += dx / distance * step;
                bot.z += dz / distance * step;
                bot.yaw = (float) Math.atan2(dx, -dz);
            }
            bot.x = clamp(bot.x, -FIELD_X + 1f, FIELD_X - 1f);
            bot.z = clamp(bot.z, -FIELD_Z + 1f, FIELD_Z - 1f);
            bot.animation += dt * 5.2f;
        }
    }

    private boolean isNearClimbable() {
        for (float[] tree : TREE_POSITIONS) {
            if (Math.hypot(playerX - tree[0], playerZ - tree[1]) < 1.65f) return true;
        }
        return false;
    }

    private void attemptTag() {
        if (rankedActive && "infection".equals(rankedMode) && !infectedPlayers.contains(localPlayerId)) {
            pendingMessage = "KAMU BERTAHAN - JANGAN TAG";
            return;
        }
        RemotePlayer nearestRemote = null;
        float remoteDistance = Float.MAX_VALUE;
        for (RemotePlayer player : remotePlayers.values()) {
            float distance = (float) Math.hypot(player.x - playerX, player.z - playerZ);
            if (distance < remoteDistance) {
                nearestRemote = player;
                remoteDistance = distance;
            }
        }
        if (nearestRemote != null && remoteDistance < 2.2f) {
            tags++;
            if (multiplayerClient != null) multiplayerClient.sendTag(nearestRemote.id);
            pendingMessage = "TAG ONLINE!";
            return;
        }

        Bot closest = null;
        float closestDistance = Float.MAX_VALUE;
        for (Bot bot : bots) {
            float distance = (float) Math.hypot(bot.x - playerX, bot.z - playerZ);
            if (distance < closestDistance) {
                closest = bot;
                closestDistance = distance;
            }
        }
        if (closest != null && closestDistance < 2.2f) {
            tags++;
            closest.x = random.nextBoolean() ? -14f : 14f;
            closest.z = random.nextFloat() * 16f - 8f;
            closest.targetX = random.nextFloat() * 24f - 12f;
            closest.targetZ = random.nextFloat() * 16f - 8f;
            closest.changeTargetIn = 2f;
            pendingMessage = "TAG BERHASIL!  +" + 1;
        } else {
            pendingMessage = "BOT TERLALU JAUH";
        }
    }

    private void resolveObbyObstacles(float previousX, float previousZ) {
        if (!rankedActive || !"obby".equals(rankedMode) || playerHeight >= 0.7f) return;
        for (float[] obstacle : OBBY_OBSTACLES) {
            if (Math.abs(playerX - obstacle[0]) < obstacle[2] + 0.42f
                    && Math.abs(playerZ - obstacle[1]) < obstacle[3] + 0.42f) {
                playerX = previousX;
                playerZ = previousZ;
                velocityX = 0;
                velocityZ = 0;
                pendingMessage = "LOMPAT UNTUK MELEWATI RINTANGAN";
                return;
            }
        }
    }

    private void updateCamera() {
        float cameraDistance = 7.1f;
        float cameraX = playerX - (float) Math.sin(cameraYaw) * cameraDistance;
        float cameraZ = playerZ + (float) Math.cos(cameraYaw) * cameraDistance;
        Matrix.setLookAtM(view, 0,
                cameraX, 3.9f + playerHeight * 0.7f, cameraZ,
                playerX + (float) Math.sin(cameraYaw) * 2.5f,
                1.25f + playerHeight * 0.5f,
                playerZ - (float) Math.cos(cameraYaw) * 2.5f,
                0, 1, 0);
    }

    private void drawArena() {
        draw(cube, 0.18f, 0.38f, 0.25f, 0, -0.35f, 0, 38f, 0.7f, 27f, 0);
        draw(cube, 0.26f, 0.54f, 0.31f, 0, 0.01f, 0, 35.5f, 0.08f, 23.5f, 0);

        for (int i = -3; i <= 3; i++) {
            float x = i * 5f;
            draw(cube, 0.65f, 0.78f, 0.63f, x, 0.065f, 0, 0.035f, 0.02f, 23f, 0);
        }
        for (int i = -2; i <= 2; i++) {
            float z = i * 5f;
            draw(cube, 0.65f, 0.78f, 0.63f, 0, 0.067f, z, 35f, 0.02f, 0.035f, 0);
        }

        draw(cube, 0.38f, 0.27f, 0.16f, 0, 1.0f, -FIELD_Z - 0.7f, 39f, 2.3f, 0.9f, 0);
        draw(cube, 0.38f, 0.27f, 0.16f, 0, 1.0f, FIELD_Z + 0.7f, 39f, 2.3f, 0.9f, 0);
        draw(cube, 0.42f, 0.3f, 0.17f, -FIELD_X - 0.7f, 1f, 0, 0.9f, 2.3f, 25f, 0);
        draw(cube, 0.42f, 0.3f, 0.17f, FIELD_X + 0.7f, 1f, 0, 0.9f, 2.3f, 25f, 0);

        for (int i = 0; i < TREE_POSITIONS.length; i++) {
            float x = TREE_POSITIONS[i][0];
            float z = TREE_POSITIONS[i][1];
            float trunkHeight = 2.5f + (i % 3) * 0.35f;
            draw(cylinder, 0.32f, 0.19f, 0.11f, x, trunkHeight / 2f, z, 0.36f, trunkHeight / 2f, 0.36f, 0);
            draw(sphere, 0.12f, 0.39f, 0.18f, x, trunkHeight + 0.5f, z, 1.2f, 1.1f, 1.1f, 0);
            draw(sphere, 0.15f, 0.48f, 0.21f, x + 0.48f, trunkHeight + 0.25f, z - 0.18f, 0.8f, 0.8f, 0.8f, 0);
            draw(sphere, 0.11f, 0.34f, 0.16f, x - 0.42f, trunkHeight + 0.32f, z + 0.15f, 0.85f, 0.83f, 0.85f, 0);
        }

        if (rankedActive && "obby".equals(rankedMode)) drawObbyCourse();

        draw(cube, 0.46f, 0.33f, 0.2f, -8, 0.85f, -3, 3.2f, 1.7f, 2.3f, 0);
        draw(cube, 0.51f, 0.37f, 0.22f, 7, 0.48f, 4, 2.8f, 0.95f, 2.5f, 0);
        draw(cube, 0.38f, 0.26f, 0.15f, 6, 1.35f, -7, 3.4f, 2.7f, 2.6f, 0);
        draw(cylinder, 0.49f, 0.35f, 0.22f, 11, 0.58f, -7, 1.7f, 1.16f, 1.7f, 0);
        draw(cube, 0.14f, 0.19f, 0.16f, STATION_X, 0.72f, STATION_Z, 1.35f, 0.72f, 0.46f, 0);
        draw(cube, 0.08f, 0.12f, 0.1f, STATION_X, 1.52f, STATION_Z + 0.02f, 1.25f, 0.68f, 0.16f, 0);
        draw(cube, skinR, skinG, skinB, STATION_X, 1.55f, STATION_Z + 0.2f, 0.93f, 0.42f, 0.035f, 0);
        draw(cube, 0.7f, 0.74f, 0.66f, STATION_X, 0.93f, STATION_Z + 0.28f, 0.42f, 0.07f, 0.16f, 0);
    }

    private void drawPlayer() {
        float run = Math.min(1f, (float) Math.hypot(velocityX, velocityZ) / 3.2f);
        float bob = (float) Math.sin(animationTime * 2f) * 0.06f * run;
        boolean infected = infectedPlayers.contains(localPlayerId);
        float sr = infected ? 0.95f : skinR;
        float sg = infected ? 0.16f : skinG;
        float sb = infected ? 0.12f : skinB;
        Matrix.setIdentityM(root, 0);
        Matrix.translateM(root, 0, playerX, playerHeight, playerZ);
        Matrix.rotateM(root, 0, (float) Math.toDegrees(yaw), 0, 1, 0);

        drawLocal(sphere, sr, sg, sb, 0, 1.34f + bob, 0, 0.68f, 0.72f, 0.48f, 0);
        drawLocal(sphere, sr, sg, sb, 0, 2.14f + bob, -0.02f, 0.43f, 0.45f, 0.42f, 0);
        drawLocal(sphere, 0.45f, 0.62f, 0.29f, 0, 2.00f + bob, -0.34f, 0.31f, 0.25f, 0.24f, 0);
        drawLocal(sphere, 0.04f, 0.05f, 0.04f, -0.16f, 2.18f + bob, -0.397f, 0.065f, 0.075f, 0.04f, 0);
        drawLocal(sphere, 0.04f, 0.05f, 0.04f, 0.16f, 2.18f + bob, -0.397f, 0.065f, 0.075f, 0.04f, 0);
        drawLocal(sphere, sr, sg, sb, -0.46f, 2.1f + bob, 0.02f, 0.12f, 0.16f, 0.14f, 0);
        drawLocal(sphere, sr, sg, sb, 0.46f, 2.1f + bob, 0.02f, 0.12f, 0.16f, 0.14f, 0);

        float armSwing = (float) Math.sin(animationTime * 2.1f) * 0.43f * run;
        float leftTug = tugSide < 0 ? tugTimer / 0.75f : 0f;
        float rightTug = tugSide > 0 ? tugTimer / 0.75f : 0f;
        float leftLimp = leftTug * (1f - leftTug) * 4f;
        float rightLimp = rightTug * (1f - rightTug) * 4f;
        float limpWiggle = (float) Math.sin(animationTime * 13f) * 0.12f;
        float leftSwing = -armSwing + leftHandY * 0.65f + leftHandX * 0.4f + leftLimp * (0.45f + limpWiggle);
        float rightSwing = armSwing + rightHandY * 0.65f - rightHandX * 0.4f - rightLimp * (0.45f + limpWiggle);
        drawLocal(sphere, sr, sg, sb, -0.69f - leftTug * 0.3f, 1.25f + bob, -armSwing * 0.45f - leftTug * 0.3f, 0.29f, 0.91f + leftTug * 0.22f, 0.29f, leftSwing - leftTug * 0.45f);
        drawLocal(sphere, sr, sg, sb, 0.69f + rightTug * 0.3f, 1.25f + bob, armSwing * 0.45f - rightTug * 0.3f, 0.29f, 0.91f + rightTug * 0.22f, 0.29f, rightSwing + rightTug * 0.45f);
        drawLocal(sphere, sr, sg, sb, -0.74f - leftTug * 0.62f, 0.34f + bob - leftLimp * 0.06f, -0.34f - leftTug * 0.55f, 0.36f, 0.3f, 0.38f, leftSwing + leftLimp * 0.8f);
        drawLocal(sphere, sr, sg, sb, 0.74f + rightTug * 0.62f, 0.34f + bob - rightLimp * 0.06f, -0.34f - rightTug * 0.55f, 0.36f, 0.3f, 0.38f, rightSwing - rightLimp * 0.8f);
        drawLocal(sphere, sr, sg, sb, -1.0f - leftTug * 0.72f, 0.38f + bob - leftLimp * 0.06f, -0.32f - leftTug * 0.55f, 0.15f, 0.2f, 0.18f, leftSwing + leftLimp * 0.8f);
        drawLocal(sphere, sr, sg, sb, 1.0f + rightTug * 0.72f, 0.38f + bob - rightLimp * 0.06f, -0.32f - rightTug * 0.55f, 0.15f, 0.2f, 0.18f, rightSwing - rightLimp * 0.8f);
        if (leftTug > 0.05f) drawTugSparkles(-1, leftTug);
        if (rightTug > 0.05f) drawTugSparkles(1, rightTug);

        float legSwing = (float) Math.sin(animationTime * 2.1f) * 0.22f * run;
        drawLocal(sphere, sr, sg, sb, -0.3f, 0.42f + bob, -legSwing, 0.3f, 0.42f, 0.34f, legSwing);
        drawLocal(sphere, sr, sg, sb, 0.3f, 0.42f + bob, legSwing, 0.3f, 0.42f, 0.34f, -legSwing);
        drawLocal(sphere, sr, sg, sb, -0.3f, 0.14f + bob, -0.2f, 0.4f, 0.18f, 0.55f, 0);
        drawLocal(sphere, sr, sg, sb, 0.3f, 0.14f + bob, -0.2f, 0.4f, 0.18f, 0.55f, 0);
    }

    private void drawTugSparkles(float side, float strength) {
        float x = side * (1.0f + strength * 0.72f);
        float z = -0.32f - strength * 0.55f;
        float y = 0.38f;
        float size = 0.055f * strength;
        drawLocal(sphere, 1f, 0.92f, 0.42f, x, y + 0.18f, z, size, size, size, 0);
        drawLocal(sphere, 1f, 0.92f, 0.42f, x + side * 0.12f, y - 0.08f, z, size * 0.8f, size * 0.8f, size * 0.8f, 0);
        drawLocal(sphere, 1f, 0.92f, 0.42f, x - side * 0.12f, y + 0.02f, z - 0.1f, size * 0.65f, size * 0.65f, size * 0.65f, 0);
    }

    private void drawBot(Bot bot) {
        float bob = (float) Math.sin(bot.animation * 2f) * 0.05f;
        float arm = (float) Math.sin(bot.animation * 1.8f) * 0.35f;
        Matrix.setIdentityM(root, 0);
        Matrix.translateM(root, 0, bot.x, 0, bot.z);
        Matrix.rotateM(root, 0, (float) Math.toDegrees(bot.yaw), 0, 1, 0);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 0, 1.34f + bob, 0, 0.68f, 0.72f, 0.48f, 0);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 0, 2.14f + bob, 0, 0.43f, 0.45f, 0.42f, 0);
        drawLocal(sphere, 0.25f, 0.47f, 0.85f, 0, 2.0f + bob, -0.34f, 0.31f, 0.25f, 0.24f, 0);
        drawLocal(sphere, 0.045f, 0.045f, 0.035f, -0.16f, 2.18f + bob, -0.4f, 0.065f, 0.075f, 0.04f, 0);
        drawLocal(sphere, 0.045f, 0.045f, 0.035f, 0.16f, 2.18f + bob, -0.4f, 0.065f, 0.075f, 0.04f, 0);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, -0.46f, 2.1f + bob, 0.02f, 0.12f, 0.16f, 0.14f, 0);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 0.46f, 2.1f + bob, 0.02f, 0.12f, 0.16f, 0.14f, 0);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, -0.69f, 1.25f + bob, -arm * 0.35f, 0.29f, 0.91f, 0.29f, -arm);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 0.69f, 1.25f + bob, arm * 0.35f, 0.29f, 0.91f, 0.29f, arm);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, -0.74f, 0.34f + bob, -0.34f, 0.36f, 0.3f, 0.38f, -arm);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 0.74f, 0.34f + bob, -0.34f, 0.36f, 0.3f, 0.38f, arm);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, -1.0f, 0.38f + bob, -0.32f, 0.15f, 0.2f, 0.18f, -arm);
        drawLocal(sphere, 0.3f, 0.64f, 0.84f, 1.0f, 0.38f + bob, -0.32f, 0.15f, 0.2f, 0.18f, arm);
        draw(sphere, 0.95f, 0.75f, 0.16f, bot.x, 2.95f + bob, bot.z, 0.12f, 0.12f, 0.12f, 0);
    }

    private void drawRemotePlayer(RemotePlayer player) {
        float bob = (float) Math.sin(animationTime * 2.5f + player.x) * 0.035f;
        boolean infected = infectedPlayers.contains(player.id);
        float red = infected ? 0.95f : player.r;
        float green = infected ? 0.16f : player.g;
        float blue = infected ? 0.12f : player.b;
        Matrix.setIdentityM(root, 0);
        Matrix.translateM(root, 0, player.x, player.y, player.z);
        Matrix.rotateM(root, 0, (float) Math.toDegrees(player.yaw), 0, 1, 0);
        drawLocal(sphere, red, green, blue, 0, 1.34f + bob, 0, 0.68f, 0.72f, 0.48f, 0);
        drawLocal(sphere, red, green, blue, 0, 2.14f + bob, 0, 0.43f, 0.45f, 0.42f, 0);
        drawLocal(sphere, 0.45f, 0.62f, 0.29f, 0, 2.0f + bob, -0.34f, 0.31f, 0.25f, 0.24f, 0);
        drawLocal(sphere, red, green, blue, -0.7f, 1.2f + bob, 0, 0.29f, 0.95f, 0.29f, 0);
        drawLocal(sphere, red, green, blue, 0.7f, 1.2f + bob, 0, 0.29f, 0.95f, 0.29f, 0);
        drawLocal(sphere, red, green, blue, -0.76f, 0.34f + bob, -0.3f, 0.36f, 0.3f, 0.38f, 0);
        drawLocal(sphere, red, green, blue, 0.76f, 0.34f + bob, -0.3f, 0.36f, 0.3f, 0.38f, 0);
        drawLocal(sphere, red, green, blue, -0.3f, 0.42f + bob, 0, 0.3f, 0.42f, 0.34f, 0);
        drawLocal(sphere, red, green, blue, 0.3f, 0.42f + bob, 0, 0.3f, 0.42f, 0.34f, 0);
        if (player.carryingItem != null) drawFruitAt(0.9f, 0.5f, -0.65f, 0.24f, itemColor(player.carryingItem));
    }

    private void drawObbyCourse() {
        for (int i = 0; i < OBBY_CHECKPOINTS.length; i++) {
            float x = OBBY_CHECKPOINTS[i][0];
            float z = OBBY_CHECKPOINTS[i][1];
            boolean next = i == obbyProgress;
            float red = next ? 0.98f : 0.3f;
            float green = next ? 0.88f : 0.57f;
            float blue = next ? 0.2f : 0.34f;
            draw(cube, 0.34f, 0.43f, 0.29f, x, 0.12f, z, 1.3f, 0.12f, 1.3f, 0);
            draw(cube, red, green, blue, x - 0.92f, 1.05f, z, 0.12f, 1.05f, 0.12f, 0);
            draw(cube, red, green, blue, x + 0.92f, 1.05f, z, 0.12f, 1.05f, 0.12f, 0);
            draw(cube, red, green, blue, x, 2.05f, z, 1.04f, 0.12f, 0.12f, 0);
        }
        for (float[] obstacle : OBBY_OBSTACLES) {
            draw(cube, 0.48f, 0.29f, 0.14f,
                    obstacle[0], obstacle[4] / 2f, obstacle[1],
                    obstacle[2], obstacle[4] / 2f, obstacle[3], 0);
            draw(cube, 0.96f, 0.72f, 0.18f,
                    obstacle[0], obstacle[4] + 0.04f, obstacle[1],
                    obstacle[2], 0.04f, obstacle[3], 0);
        }
    }

    private void drawCollectibles() {
        for (Collectible item : collectibles) {
            if (item.holderId != null) continue;
            drawFruit(item.x, 0.32f, item.z, item.color);
        }
    }

    private void drawHeldItems() {
        if (heldItemId != null) {
            Matrix.setIdentityM(root, 0);
            Matrix.translateM(root, 0, playerX, playerHeight, playerZ);
            Matrix.rotateM(root, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
            drawFruitAt(0.9f, 0.5f, -0.65f, 0.24f, itemColor(heldItemId));
        }
    }

    private int itemColor(String itemId) {
        for (Collectible item : collectibles) {
            if (item.id.equals(itemId)) return item.color;
        }
        return 0xFFE65045;
    }

    private void drawFruit(float x, float y, float z, int color) {
        float r = ((color >> 16) & 255) / 255f;
        float g = ((color >> 8) & 255) / 255f;
        float b = (color & 255) / 255f;
        draw(sphere, r, g, b, x, y, z, 0.28f, 0.3f, 0.28f, 0);
        draw(sphere, 0.2f, 0.67f, 0.19f, x, y + 0.26f, z, 0.11f, 0.045f, 0.07f, 0.3f);
    }

    private void drawFruitAt(float x, float y, float z, float size, int color) {
        float r = ((color >> 16) & 255) / 255f;
        float g = ((color >> 8) & 255) / 255f;
        float b = (color & 255) / 255f;
        drawLocal(sphere, r, g, b, x, y, z, size, size * 1.08f, size, 0);
        drawLocal(sphere, 0.2f, 0.67f, 0.19f, x, y + size, z, size * 0.38f, size * 0.16f, size * 0.22f, 0.3f);
    }

    private void resetCollectibles() {
        collectibles.clear();
        collectibles.add(new Collectible("fruit-1", -5f, 2f, 0xFFE65045));
        collectibles.add(new Collectible("fruit-2", 7f, -2f, 0xFFFFB437));
        collectibles.add(new Collectible("fruit-3", 3f, 8f, 0xFF9A5BEA));
        collectibles.add(new Collectible("fruit-4", -11f, -7f, 0xFF45B8E5));
    }

    static final class RemotePlayer {
        final String id;
        final String name;
        final float x;
        final float y;
        final float z;
        final float yaw;
        final float r;
        final float g;
        final float b;
        final String carryingItem;

        RemotePlayer(String id, String name, float x, float y, float z, float yaw,
                     float r, float g, float b, String carryingItem) {
            this.id = id;
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.r = r;
            this.g = g;
            this.b = b;
            this.carryingItem = carryingItem;
        }
    }

    private static final class Collectible {
        final String id;
        final float x;
        final float z;
        final int color;
        volatile String holderId;

        Collectible(String id, float x, float z, int color) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.color = color;
        }
    }

    private void drawLocal(Mesh mesh, float r, float g, float b,
                           float x, float y, float z, float sx, float sy, float sz, float rotationZ) {
        Matrix.setIdentityM(localModel, 0);
        Matrix.translateM(localModel, 0, x, y, z);
        Matrix.rotateM(localModel, 0, (float) Math.toDegrees(rotationZ), 0, 0, 1);
        Matrix.scaleM(localModel, 0, sx, sy, sz);
        Matrix.multiplyMM(model, 0, root, 0, localModel, 0);
        drawMesh(mesh, r, g, b);
    }

    private void draw(Mesh mesh, float r, float g, float b,
                      float x, float y, float z, float sx, float sy, float sz, float rotationY) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.rotateM(model, 0, (float) Math.toDegrees(rotationY), 0, 1, 0);
        Matrix.scaleM(model, 0, sx, sy, sz);
        drawMesh(mesh, r, g, b);
    }

    private void drawMesh(Mesh mesh, float r, float g, float b) {
        Matrix.multiplyMM(viewModel, 0, view, 0, model, 0);
        Matrix.multiplyMM(mvp, 0, projection, 0, viewModel, 0);
        GLES20.glUniformMatrix4fv(mvpLocation, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(modelLocation, 1, false, model, 0);
        GLES20.glUniform4f(colorLocation, r, g, b, 1f);
        mesh.vertices.position(0);
        GLES20.glVertexAttribPointer(positionLocation, 3, GLES20.GL_FLOAT, false, 24, mesh.vertices);
        GLES20.glEnableVertexAttribArray(positionLocation);
        mesh.vertices.position(3);
        GLES20.glVertexAttribPointer(normalLocation, 3, GLES20.GL_FLOAT, false, 24, mesh.vertices);
        GLES20.glEnableVertexAttribArray(normalLocation);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.count);
    }

    private Mesh createSphere(int rings, int segments) {
        List<Float> data = new ArrayList<>();
        for (int ring = 0; ring < rings; ring++) {
            float theta1 = (float) Math.PI * ring / rings;
            float theta2 = (float) Math.PI * (ring + 1) / rings;
            for (int segment = 0; segment < segments; segment++) {
                float phi1 = (float) (2 * Math.PI * segment / segments);
                float phi2 = (float) (2 * Math.PI * (segment + 1) / segments);
                float[] a = point(theta1, phi1);
                float[] b = point(theta2, phi1);
                float[] c = point(theta2, phi2);
                float[] d = point(theta1, phi2);
                addTriangle(data, a, d, b);
                addTriangle(data, b, d, c);
            }
        }
        return mesh(data);
    }

    private float[] point(float theta, float phi) {
        float x = (float) (Math.sin(theta) * Math.cos(phi));
        float y = (float) Math.cos(theta);
        float z = (float) (Math.sin(theta) * Math.sin(phi));
        return new float[]{x, y, z, x, y, z};
    }

    private Mesh createCube() {
        List<Float> data = new ArrayList<>();
        float[][] faces = {
                {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1},
                {1, -1, -1, -1, -1, -1, -1, 1, -1, 1, 1, -1},
                {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1},
                {1, -1, 1, 1, -1, -1, 1, 1, -1, 1, 1, 1},
                {-1, 1, 1, 1, 1, 1, 1, 1, -1, -1, 1, -1},
                {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1}
        };
        float[][] normals = {{0, 0, 1}, {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        for (int face = 0; face < faces.length; face++) {
            float[] values = faces[face];
            float[] a = vertex(values, 0, normals[face]);
            float[] b = vertex(values, 3, normals[face]);
            float[] c = vertex(values, 6, normals[face]);
            float[] d = vertex(values, 9, normals[face]);
            addTriangle(data, a, c, b);
            addTriangle(data, a, d, c);
        }
        return mesh(data);
    }

    private float[] vertex(float[] values, int offset, float[] normal) {
        return new float[]{values[offset], values[offset + 1], values[offset + 2], normal[0], normal[1], normal[2]};
    }

    private Mesh createCylinder(int segments) {
        List<Float> data = new ArrayList<>();
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (2 * Math.PI * i / segments);
            float angle2 = (float) (2 * Math.PI * (i + 1) / segments);
            float x1 = (float) Math.cos(angle1);
            float z1 = (float) Math.sin(angle1);
            float x2 = (float) Math.cos(angle2);
            float z2 = (float) Math.sin(angle2);
            float[] a = {x1, -1, z1, x1, 0, z1};
            float[] b = {x2, -1, z2, x2, 0, z2};
            float[] c = {x2, 1, z2, x2, 0, z2};
            float[] d = {x1, 1, z1, x1, 0, z1};
            addTriangle(data, a, b, c);
            addTriangle(data, a, c, d);
        }
        return mesh(data);
    }

    private void addTriangle(List<Float> data, float[] a, float[] b, float[] c) {
        addVertex(data, a);
        addVertex(data, b);
        addVertex(data, c);
    }

    private void addVertex(List<Float> data, float[] vertex) {
        for (float value : vertex) data.add(value);
    }

    private Mesh mesh(List<Float> values) {
        float[] array = new float[values.size()];
        for (int i = 0; i < values.size(); i++) array[i] = values.get(i);
        ByteBuffer bytes = ByteBuffer.allocateDirect(array.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer buffer = bytes.asFloatBuffer();
        buffer.put(array).position(0);
        return new Mesh(buffer, array.length / 6);
    }

    private int createProgram(String vertexSource, String fragmentSource) {
        int vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource);
        int fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource);
        int result = GLES20.glCreateProgram();
        GLES20.glAttachShader(result, vertex);
        GLES20.glAttachShader(result, fragment);
        GLES20.glLinkProgram(result);
        int[] status = new int[1];
        GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) {
            String error = GLES20.glGetProgramInfoLog(result);
            GLES20.glDeleteProgram(result);
            throw new IllegalStateException("OpenGL program link failed: " + error);
        }
        GLES20.glDeleteShader(vertex);
        GLES20.glDeleteShader(fragment);
        return result;
    }

    private int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            String error = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException("OpenGL shader compile failed: " + error);
        }
        return shader;
    }

    private void resetBots() {
        bots.clear();
        float[][] starts = {{-10, -6}, {-9, 6}, {9, -6}, {10, 6}};
        for (int i = 0; i < starts.length; i++) {
            Bot bot = new Bot();
            bot.x = starts[i][0];
            bot.z = starts[i][1];
            bot.targetX = -bot.x;
            bot.targetZ = -bot.z;
            bot.changeTargetIn = 1f + i * 0.25f;
            bot.yaw = (float) Math.atan2(bot.targetX - bot.x, -(bot.targetZ - bot.z));
            bots.add(bot);
        }
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private float angleDifference(float target, float current) {
        float difference = (target - current + (float) Math.PI) % ((float) Math.PI * 2f);
        if (difference < 0) difference += (float) Math.PI * 2f;
        return difference - (float) Math.PI;
    }

    private static final String VERTEX_SHADER =
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "uniform mat4 uMvp;\n" +
            "uniform mat4 uModel;\n" +
            "uniform vec3 uLight;\n" +
            "varying float vLight;\n" +
            "void main() {\n" +
            "  vec3 normal = normalize(mat3(uModel) * aNormal);\n" +
            "  vLight = 0.48 + 0.58 * max(dot(normal, normalize(uLight)), 0.0);\n" +
            "  gl_Position = uMvp * vec4(aPosition, 1.0);\n" +
            "}\n";
    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "uniform vec4 uColor;\n" +
            "varying float vLight;\n" +
            "void main() {\n" +
            "  gl_FragColor = vec4(uColor.rgb * vLight, uColor.a);\n" +
            "}\n";

    private static final class Mesh {
        final FloatBuffer vertices;
        final int count;

        Mesh(FloatBuffer vertices, int count) {
            this.vertices = vertices;
            this.count = count;
        }
    }

    private static final class Bot {
        float x;
        float z;
        float targetX;
        float targetZ;
        float yaw;
        float animation;
        float changeTargetIn;
    }
}
