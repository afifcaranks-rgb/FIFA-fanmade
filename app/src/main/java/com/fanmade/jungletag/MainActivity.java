package com.fanmade.jungletag;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

public final class MainActivity extends Activity implements GameRenderer.HudListener {
    private GLSurfaceView gameView;
    private GameRenderer renderer;
    private TextView scoreText;
    private TextView timerText;
    private TextView messageText;
    private View hud;
    private FrameLayout controlsLayer;
    private LinearLayout mainMenu;
    private LinearLayout skinPanel;
    private LinearLayout loadingPanel;
    private TextView loadingText;
    private TextView menuStatus;
    private EditText serverInput;
    private EditText roomInput;
    private EditText nameInput;
    private EditText terminalServerInput;
    private EditText terminalRoomInput;
    private EditText terminalNameInput;
    private TextView leaderboardText;
    private TextView rankText;
    private MultiplayerClient multiplayerClient;
    private volatile String localPlayerId;
    private MediaPlayer forestAmbience;
    private SoundPool soundPool;
    private final Set<Integer> loadedSounds = new HashSet<>();
    private int jumpSound;
    private int tagSound;
    private int pickupSound;
    private boolean activityResumed;
    private boolean ambiencePrepared;
    private static final String PREFERENCES = "jungle_tag_profile";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().requestFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(13, 30, 24));

        gameView = new GLSurfaceView(this);
        gameView.setEGLContextClientVersion(2);
        renderer = new GameRenderer(this);
        gameView.setRenderer(renderer);
        gameView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(gameView, new FrameLayout.LayoutParams(-1, -1));

        addHud(root);
        addControls(root);
        addSkinPanel(root);
        addMainMenu(root);
        addLoadingPanel(root);
        setContentView(root);
        initializeGameAudio();
        enterImmersiveMode();
    }

    private void initializeGameAudio() {
        AudioAttributes musicAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        try {
            AssetFileDescriptor ambienceFile = getResources().openRawResourceFd(R.raw.forest_ambience);
            MediaPlayer player = new MediaPlayer();
            player.setAudioAttributes(musicAttributes);
            player.setLooping(true);
            player.setVolume(0.28f, 0.28f);
            player.setOnPreparedListener(prepared -> {
                ambiencePrepared = true;
                if (activityResumed) prepared.start();
            });
            player.setOnErrorListener((failedPlayer, what, extra) -> {
                showMessage("AUDIO HUTAN TIDAK DAPAT DIMUAT");
                return true;
            });
            try (AssetFileDescriptor descriptor = ambienceFile) {
                player.setDataSource(
                        descriptor.getFileDescriptor(),
                        descriptor.getStartOffset(),
                        descriptor.getLength()
                );
            }
            player.prepareAsync();
            forestAmbience = player;
        } catch (IOException exception) {
            showMessage("AUDIO HUTAN GAGAL DIBUKA");
        }

        AudioAttributes effectsAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(effectsAttributes)
                .build();
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) loadedSounds.add(sampleId);
        });
        jumpSound = soundPool.load(this, R.raw.jump, 1);
        tagSound = soundPool.load(this, R.raw.tag, 1);
        pickupSound = soundPool.load(this, R.raw.pickup, 1);
    }

    private void playSound(int soundId) {
        if (soundPool != null && loadedSounds.contains(soundId)) {
            soundPool.play(soundId, 0.75f, 0.75f, 1, 0, 1f);
        }
    }

    private void playSoundForMessage(String message) {
        if (message == null) return;
        if (message.startsWith("TAG")) playSound(tagSound);
        else if (message.startsWith("LOMPAT")) playSound(jumpSound);
        else if (message.contains("ITEM DIPEGANG") || message.contains("MENGAMBIL ITEM")) {
            playSound(pickupSound);
        }
    }

    private void addHud(FrameLayout root) {
        hud = new LinearLayout(this);
        LinearLayout hudRow = (LinearLayout) hud;
        hudRow.setGravity(Gravity.CENTER_VERTICAL);
        hudRow.setPadding(dp(18), dp(10), dp(18), dp(10));
        hudRow.setBackgroundColor(0xB814211C);

        TextView title = label("JUNGLE TAG", 18, Color.rgb(201, 255, 91), true);
        scoreText = label("TAG  0", 18, Color.WHITE, true);
        timerText = label("02:00", 18, Color.WHITE, true);
        hudRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        hudRow.addView(scoreText);
        TextView spacer = label("   ", 14, Color.WHITE, false);
        hudRow.addView(spacer);
        hudRow.addView(timerText);

        FrameLayout.LayoutParams hudParams = new FrameLayout.LayoutParams(-1, dp(54), Gravity.TOP);
        root.addView(hud, hudParams);
        hud.setVisibility(View.GONE);

        messageText = label("", 13, Color.WHITE, true);
        messageText.setGravity(Gravity.CENTER);
        messageText.setPadding(dp(14), dp(8), dp(14), dp(8));
        messageText.setBackgroundColor(0x9914211C);
        FrameLayout.LayoutParams messageParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        messageParams.topMargin = dp(68);
        root.addView(messageText, messageParams);
        messageText.setVisibility(View.GONE);

        renderer.setHudListener(this);
    }

    private void addControls(FrameLayout root) {
        controlsLayer = new FrameLayout(this);
        StickView leftHand = new StickView(this, "TANGAN KIRI");
        leftHand.setListener((x, y) -> renderer.setHandInput(0, x, y));
        FrameLayout.LayoutParams leftParams = new FrameLayout.LayoutParams(dp(132), dp(132), Gravity.BOTTOM | Gravity.START);
        leftParams.leftMargin = dp(18);
        leftParams.bottomMargin = dp(18);
        controlsLayer.addView(leftHand, leftParams);

        StickView rightHand = new StickView(this, "TANGAN KANAN");
        rightHand.setListener((x, y) -> renderer.setHandInput(1, x, y));
        FrameLayout.LayoutParams rightParams = new FrameLayout.LayoutParams(dp(132), dp(132), Gravity.BOTTOM | Gravity.END);
        rightParams.rightMargin = dp(18);
        rightParams.bottomMargin = dp(18);
        controlsLayer.addView(rightHand, rightParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        actions.setOrientation(LinearLayout.VERTICAL);
        LinearLayout rowOne = new LinearLayout(this);
        rowOne.setGravity(Gravity.CENTER);
        rowOne.addView(actionButton("LOMPAT", renderer::jump));
        rowOne.addView(actionButton("TAG", renderer::tagNearby));
        rowOne.addView(actionButton("ITEM", renderer::interactItem));
        LinearLayout rowTwo = new LinearLayout(this);
        rowTwo.setGravity(Gravity.CENTER);
        rowTwo.addView(holdButton("PANJAT ATAS", () -> renderer.setClimbInput(1f), () -> renderer.setClimbInput(0f)));
        rowTwo.addView(holdButton("PANJAT BAWAH", () -> renderer.setClimbInput(-1f), () -> renderer.setClimbInput(0f)));
        rowTwo.addView(actionButton("KOMPUTER", renderer::requestSkinStation));
        actions.addView(rowOne);
        actions.addView(rowTwo);
        FrameLayout.LayoutParams actionParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        actionParams.bottomMargin = dp(38);
        controlsLayer.addView(actions, actionParams);
        root.addView(controlsLayer, new FrameLayout.LayoutParams(-1, -1));
        controlsLayer.setVisibility(View.GONE);
    }

    private View actionButton(String text, Runnable action) {
        TextView button = label(text, 13, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundColor(text.equals("TAG") ? 0xDD92C83E : 0xCC172720);
        button.setPadding(dp(4), dp(8), dp(4), dp(8));
        button.setTextSize(11);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(100), dp(44));
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        button.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                view.setAlpha(0.65f);
                action.run();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                view.setAlpha(1f);
                return true;
            }
            return true;
        });
        button.setLayoutParams(params);
        return button;
    }

    private void addMainMenu(FrameLayout root) {
        mainMenu = new LinearLayout(this);
        mainMenu.setOrientation(LinearLayout.VERTICAL);
        mainMenu.setGravity(Gravity.CENTER);
        mainMenu.setPadding(dp(28), dp(10), dp(28), dp(10));
        mainMenu.setBackgroundColor(0xE60B1711);

        TextView title = label("JUNGLE TAG", 36, Color.rgb(201, 255, 91), true);
        title.setGravity(Gravity.CENTER);
        mainMenu.addView(title);

        TextView subtitle = label("AYUNKAN KEDUA TANGAN • JELAJAHI HUTAN • TAG!", 14, Color.WHITE, true);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-2, -2);
        subtitleParams.topMargin = dp(8);
        mainMenu.addView(subtitle, subtitleParams);

        TextView controls = label("Joystick kiri dan kanan menggerakkan tangan. Panjat pohon, ambil item,\ndan dekati komputer untuk mengganti warna gorila.", 13, 0xFFD4DED7, false);
        controls.setGravity(Gravity.CENTER);
        controls.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams controlsParams = new LinearLayout.LayoutParams(-2, -2);
        controlsParams.topMargin = dp(10);
        mainMenu.addView(controls, controlsParams);

        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        serverInput = menuField("Server WebSocket (wss://...)", preferences.getString("server", ""));
        roomInput = menuField("Kode room", preferences.getString("room", "FOREST"));
        nameInput = menuField("Nama pemain", preferences.getString("name", "Gorilla"));
        mainMenu.addView(serverInput, menuFieldParams());
        mainMenu.addView(roomInput, menuFieldParams());
        mainMenu.addView(nameInput, menuFieldParams());

        LinearLayout menuButtons = new LinearLayout(this);
        menuButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(-2, -2);
        buttonsParams.topMargin = dp(7);
        mainMenu.addView(menuButtons, buttonsParams);
        TextView join = label("GABUNG", 15, Color.rgb(17, 26, 19), true);
        styleMenuButton(join, Color.rgb(201, 255, 91));
        menuButtons.addView(join);
        join.setOnClickListener(view -> connectOnline(false, false));
        TextView create = label("BUAT", 15, Color.WHITE, true);
        styleMenuButton(create, 0xCC31522C);
        menuButtons.addView(create);
        create.setOnClickListener(view -> connectOnline(true, false));
        TextView offline = label("OFFLINE", 15, Color.WHITE, true);
        styleMenuButton(offline, 0xCC172720);
        menuButtons.addView(offline);
        offline.setOnClickListener(view -> startGame(false));

        menuStatus = label("Server online perlu di-host sebelum pemain bisa bergabung.", 11, 0xFFB8C6BC, false);
        menuStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-2, -2);
        statusParams.topMargin = dp(5);
        mainMenu.addView(menuStatus, statusParams);

        root.addView(mainMenu, new FrameLayout.LayoutParams(-1, -1));
        mainMenu.setVisibility(View.GONE);
    }

    private void addLoadingPanel(FrameLayout root) {
        loadingPanel = new LinearLayout(this);
        loadingPanel.setGravity(Gravity.CENTER);
        loadingPanel.setOrientation(LinearLayout.VERTICAL);
        loadingPanel.setBackgroundColor(0xF20B1711);
        ProgressBar spinner = new ProgressBar(this);
        loadingPanel.addView(spinner, new LinearLayout.LayoutParams(dp(52), dp(52)));
        loadingText = label("MEMUAT HUTAN...", 15, Color.WHITE, true);
        loadingText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-2, -2);
        textParams.topMargin = dp(18);
        loadingPanel.addView(loadingText, textParams);
        root.addView(loadingPanel, new FrameLayout.LayoutParams(-1, -1));
    }

    private EditText menuField(String hint, String initialValue) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setTextColor(Color.WHITE);
        field.setHintTextColor(0xFF9EADA3);
        field.setTextSize(13);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setHint(hint);
        field.setText(initialValue);
        field.setPadding(dp(12), 0, dp(12), 0);
        field.setBackgroundColor(0xCC172720);
        return field;
    }

    private LinearLayout.LayoutParams menuFieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(300), dp(36));
        params.topMargin = dp(3);
        return params;
    }

    private void styleMenuButton(TextView button, int backgroundColor) {
        button.setGravity(Gravity.CENTER);
        button.setBackgroundColor(backgroundColor);
        button.setPadding(dp(24), dp(11), dp(24), dp(11));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(42));
        params.setMargins(dp(6), 0, dp(6), 0);
        button.setLayoutParams(params);
    }

    private LinearLayout.LayoutParams terminalFieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(320), dp(40));
        params.topMargin = dp(4);
        return params;
    }

    private View holdButton(String text, Runnable onPress, Runnable onRelease) {
        TextView button = label(text, 10, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundColor(0xCC172720);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(96), dp(42));
        params.setMargins(dp(4), dp(3), dp(4), dp(3));
        button.setLayoutParams(params);
        button.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                view.setAlpha(0.65f);
                onPress.run();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                view.setAlpha(1f);
                onRelease.run();
                return true;
            }
            return true;
        });
        return button;
    }

    private void addSkinPanel(FrameLayout root) {
        skinPanel = new LinearLayout(this);
        skinPanel.setOrientation(LinearLayout.VERTICAL);
        skinPanel.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        skinPanel.setBackgroundColor(0xEE0B1711);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        LinearLayout panelContent = new LinearLayout(this);
        panelContent.setOrientation(LinearLayout.VERTICAL);
        panelContent.setGravity(Gravity.CENTER_HORIZONTAL);
        panelContent.setPadding(dp(22), dp(16), dp(22), dp(16));
        scrollView.addView(panelContent, new ScrollView.LayoutParams(-1, -2));
        skinPanel.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));

        TextView title = label("KOMPUTER LOBBY", 30, Color.rgb(201, 255, 91), true);
        title.setGravity(Gravity.CENTER);
        panelContent.addView(title);

        TextView subtitle = label("PROFIL • LOBBY • LEADERBOARD • SKIN", 14, Color.WHITE, true);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-2, -2);
        subtitleParams.topMargin = dp(10);
        panelContent.addView(subtitle, subtitleParams);

        rankText = label("RANK 0  •  MENANG = +10", 13, 0xFFFFD86B, true);
        rankText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rankParams = new LinearLayout.LayoutParams(-2, -2);
        rankParams.topMargin = dp(5);
        panelContent.addView(rankText, rankParams);
        TextView rankedInfo = label("OBBY: 2+ PEMAIN • INFEKSI: 3+ • 3 MENIT", 11, 0xFFD4DED7, false);
        rankedInfo.setGravity(Gravity.CENTER);
        panelContent.addView(rankedInfo);

        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        terminalServerInput = menuField("Server WebSocket (wss://...)", preferences.getString("server", ""));
        terminalRoomInput = menuField("Kode lobby (kosong = otomatis saat membuat)", preferences.getString("room", ""));
        terminalNameInput = menuField("Nama profil", preferences.getString("name", "Gorilla"));
        panelContent.addView(terminalServerInput, terminalFieldParams());
        panelContent.addView(terminalRoomInput, terminalFieldParams());
        panelContent.addView(terminalNameInput, terminalFieldParams());

        LinearLayout lobbyButtons = new LinearLayout(this);
        lobbyButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lobbyButtonParams = new LinearLayout.LayoutParams(-2, -2);
        lobbyButtonParams.topMargin = dp(5);
        panelContent.addView(lobbyButtons, lobbyButtonParams);
        TextView createLobby = label("BUAT LOBBY", 13, Color.rgb(17, 26, 19), true);
        styleMenuButton(createLobby, Color.rgb(201, 255, 91));
        lobbyButtons.addView(createLobby);
        createLobby.setOnClickListener(view -> connectOnline(true, true));
        TextView joinLobby = label("GABUNG", 13, Color.WHITE, true);
        styleMenuButton(joinLobby, 0xCC31522C);
        lobbyButtons.addView(joinLobby);
        joinLobby.setOnClickListener(view -> connectOnline(false, true));

        LinearLayout rankedButtons = new LinearLayout(this);
        rankedButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rankedButtonParams = new LinearLayout.LayoutParams(-2, -2);
        rankedButtonParams.topMargin = dp(4);
        panelContent.addView(rankedButtons, rankedButtonParams);
        TextView obbyRanked = label("RANKED OBBY", 12, Color.WHITE, true);
        styleMenuButton(obbyRanked, 0xCC31522C);
        rankedButtons.addView(obbyRanked);
        obbyRanked.setOnClickListener(view -> startRanked("obby"));
        TextView infectionRanked = label("RANKED INFEKSI", 12, Color.WHITE, true);
        styleMenuButton(infectionRanked, 0xCC8C332C);
        rankedButtons.addView(infectionRanked);
        infectionRanked.setOnClickListener(view -> startRanked("infection"));

        LinearLayout profileActions = new LinearLayout(this);
        profileActions.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-2, -2);
        profileParams.topMargin = dp(3);
        panelContent.addView(profileActions, profileParams);
        TextView saveProfile = label("SIMPAN PROFIL", 12, Color.WHITE, true);
        styleMenuButton(saveProfile, 0xCC172720);
        profileActions.addView(saveProfile);
        saveProfile.setOnClickListener(view -> saveProfile());
        TextView showLeaderboard = label("LEADERBOARD", 12, Color.WHITE, true);
        styleMenuButton(showLeaderboard, 0xCC172720);
        profileActions.addView(showLeaderboard);
        showLeaderboard.setOnClickListener(view -> {
            if (multiplayerClient == null) {
                showMessage("GABUNG LOBBY UNTUK MEMUAT LEADERBOARD");
            } else {
                multiplayerClient.requestLeaderboard();
            }
        });
        leaderboardText = label("Belum terhubung ke leaderboard.", 12, 0xFFD4DED7, false);
        leaderboardText.setGravity(Gravity.CENTER);
        leaderboardText.setMaxLines(5);
        panelContent.addView(leaderboardText);

        TextView skinTitle = label("PILIH WARNA GORILA", 13, Color.WHITE, true);
        skinTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams skinTitleParams = new LinearLayout.LayoutParams(-2, -2);
        skinTitleParams.topMargin = dp(8);
        panelContent.addView(skinTitle, skinTitleParams);
        int[] colors = {
                0xFF91C83E, 0xFF22BFA0, 0xFF3986F6, 0xFFFF9C38,
                0xFFE24F9B, 0xFFED5D57, 0xFFB88CFF, 0xFFE7E6D8
        };
        LinearLayout palette = new LinearLayout(this);
        palette.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams paletteParams = new LinearLayout.LayoutParams(-2, -2);
        paletteParams.topMargin = dp(6);
        panelContent.addView(palette, paletteParams);
        for (int color : colors) {
            TextView swatch = label("●", 22, Color.WHITE, true);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackgroundColor(color);
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(48), dp(48));
            swatchParams.setMargins(dp(4), 0, dp(4), 0);
            palette.addView(swatch, swatchParams);
            swatch.setOnClickListener(view -> renderer.setSkinColor(
                    Color.red(color) / 255f,
                    Color.green(color) / 255f,
                    Color.blue(color) / 255f
            ));
        }

        TextView close = label("KEMBALI KE ARENA", 15, Color.WHITE, true);
        close.setGravity(Gravity.CENTER);
        close.setBackgroundColor(0xCC172720);
        close.setPadding(dp(20), dp(12), dp(20), dp(12));
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-2, -2);
        closeParams.topMargin = dp(8);
        panelContent.addView(close, closeParams);
        close.setOnClickListener(view -> closeSkinPanel());

        root.addView(skinPanel, new FrameLayout.LayoutParams(-1, -1));
        skinPanel.setVisibility(View.GONE);
    }

    private void startGame() {
        startGame(false);
    }

    private void startGame(boolean online) {
        if (!online) {
            if (multiplayerClient != null) {
                multiplayerClient.close();
                multiplayerClient = null;
            }
            renderer.setMultiplayerClient(null);
            renderer.setLocalPlayerId("local");
        }
        renderer.startGame();
        mainMenu.setVisibility(View.GONE);
        loadingPanel.setVisibility(View.GONE);
        controlsLayer.setVisibility(View.VISIBLE);
        hud.setVisibility(View.VISIBLE);
    }

    private void closeSkinPanel() {
        skinPanel.setVisibility(View.GONE);
        renderer.setGamePaused(false);
    }

    private void connectOnline(boolean createRoom, boolean fromComputer) {
        String endpoint = (fromComputer ? terminalServerInput : serverInput).getText().toString().trim();
        String room = (fromComputer ? terminalRoomInput : roomInput).getText().toString().trim();
        String playerName = (fromComputer ? terminalNameInput : nameInput).getText().toString().trim();
        if (!(endpoint.startsWith("ws://") || endpoint.startsWith("wss://")) || (!createRoom && room.isEmpty())) {
            String error = "Masukkan alamat ws:// atau wss:// dan kode room untuk bergabung.";
            if (fromComputer) showMessage(error);
            else menuStatus.setText(error);
            return;
        }
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                .putString("server", endpoint)
                .putString("room", room)
                .putString("name", playerName.isEmpty() ? "Gorilla" : playerName)
                .apply();
        if (multiplayerClient != null) {
            multiplayerClient.close();
        }
        loadingText.setText(createRoom ? "MEMBUAT LOBBY..." : "MENGHUBUNGKAN KE LOBBY...");
        loadingPanel.setVisibility(View.VISIBLE);
        if (fromComputer) skinPanel.setVisibility(View.GONE);
        else mainMenu.setVisibility(View.GONE);
        multiplayerClient = new MultiplayerClient(new MultiplayerClient.Listener() {
            @Override
            public void onConnected(String playerId, String roomCode, int rankPoints) {
                localPlayerId = playerId;
                renderer.setMultiplayerClient(multiplayerClient);
                renderer.setLocalPlayerId(playerId);
                runOnUiThread(() -> {
                    if (fromComputer) {
                        loadingPanel.setVisibility(View.GONE);
                        renderer.setGamePaused(false);
                        showMessage("TERHUBUNG KE LOBBY " + roomCode);
                    } else {
                        startGame(true);
                    }
                    if (fromComputer) terminalRoomInput.setText(roomCode);
                    else roomInput.setText(roomCode);
                    rankText.setText("RANK " + rankPoints + "  •  MENANG = +10");
                });
                multiplayerClient.requestLeaderboard();
            }

            @Override
            public void onRoomCreated(String roomCode) {
                runOnUiThread(() -> {
                    if (fromComputer) terminalRoomInput.setText(roomCode);
                    else roomInput.setText(roomCode);
                });
            }

            @Override
            public void onRemotePlayer(GameRenderer.RemotePlayer player) {
                renderer.updateRemotePlayer(player);
            }

            @Override
            public void onRemotePlayerLeft(String playerId) {
                renderer.removeRemotePlayer(playerId);
            }

            @Override
            public void onItemState(String itemId, String holderId) {
                renderer.setItemHolder(itemId, holderId);
            }

            @Override
            public void onLeaderboard(java.util.List<MultiplayerClient.LeaderboardEntry> entries) {
                runOnUiThread(() -> {
                    if (leaderboardText == null) return;
                    if (entries.isEmpty()) {
                        leaderboardText.setText("Belum ada skor. Tag pemain lain untuk masuk leaderboard!");
                        return;
                    }
                    StringBuilder board = new StringBuilder("LEADERBOARD\n");
                    for (int i = 0; i < entries.size(); i++) {
                        MultiplayerClient.LeaderboardEntry entry = entries.get(i);
                        board.append(i + 1).append(". ").append(entry.name)
                                .append("  •  RANK ").append(entry.rankPoints)
                                .append(" • ").append(entry.tags).append(" tag\n");
                    }
                    leaderboardText.setText(board.toString().trim());
                });
            }

            @Override
            public void onRankedStarted(String mode, java.util.List<String> infectedIds, int checkpointCount) {
                renderer.startRankedRound(mode, infectedIds);
                runOnUiThread(() -> {
                    skinPanel.setVisibility(View.GONE);
                    renderer.setGamePaused(false);
                    showMessage(mode.equals("obby")
                            ? "OBBY RANKED DIMULAI - LEWATI SEMUA CHECKPOINT"
                            : "INFEKSI DIMULAI - LAST SURVIVOR WINS");
                });
            }

            @Override
            public void onInfectionUpdate(java.util.List<String> infectedIds) {
                renderer.updateInfectedPlayers(infectedIds);
            }

            @Override
            public void onObbyCheckpoint(int completed, int total) {
                renderer.setObbyProgress(completed, total);
            }

            @Override
            public void onRankedResult(java.util.List<String> winnerIds, String winnerName, String mode,
                                       int rankPoints, int pointsEarned) {
                renderer.finishRankedRound();
                runOnUiThread(() -> {
                    if (winnerIds.contains(localPlayerId)) {
                        if (rankPoints >= 0) {
                            rankText.setText("RANK " + rankPoints + "  •  +" + pointsEarned + " POIN");
                        }
                        showMessage("KAMU MENANG! RANK +" + pointsEarned);
                    } else {
                        showMessage(winnerName + " MENANG DI MODE RANKED");
                    }
                });
                multiplayerClient.requestLeaderboard();
            }

            @Override
            public void onRankedCancelled(String mode) {
                renderer.finishRankedRound();
                showMessage("RANKED DIBATALKAN - PEMAIN TIDAK CUKUP");
            }

            @Override
            public void onServerMessage(String message) {
                showMessage(message);
            }

            @Override
            public void onConnectionError(String message) {
                runOnUiThread(() -> {
                    loadingPanel.setVisibility(View.GONE);
                    if (fromComputer) {
                        skinPanel.setVisibility(View.VISIBLE);
                        renderer.setGamePaused(false);
                        showMessage("Koneksi gagal: " + message);
                    } else {
                        mainMenu.setVisibility(View.VISIBLE);
                        menuStatus.setText("Koneksi gagal: " + message);
                    }
                });
            }
        });
        try {
            multiplayerClient.connect(endpoint, room, playerName.isEmpty() ? "Gorilla" : playerName,
                    getOrCreateProfileId(), createRoom);
        } catch (IllegalArgumentException exception) {
            loadingPanel.setVisibility(View.GONE);
            if (fromComputer) {
                skinPanel.setVisibility(View.VISIBLE);
                renderer.setGamePaused(false);
                showMessage("Alamat server tidak valid.");
            } else {
                mainMenu.setVisibility(View.VISIBLE);
                menuStatus.setText("Alamat server tidak valid.");
            }
        }
    }

    private String getOrCreateProfileId() {
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        String profileId = preferences.getString("profile_id", null);
        if (profileId == null || profileId.isEmpty()) {
            profileId = java.util.UUID.randomUUID().toString();
            preferences.edit().putString("profile_id", profileId).apply();
        }
        return profileId;
    }

    private void saveProfile() {
        String name = terminalNameInput.getText().toString().trim();
        if (name.isEmpty()) {
            showMessage("NAMA PROFIL TIDAK BOLEH KOSONG");
            return;
        }
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putString("name", name).apply();
        if (multiplayerClient != null) multiplayerClient.updateProfile(name);
        showMessage("PROFIL TERSIMPAN");
    }

    private void startRanked(String mode) {
        if (multiplayerClient == null) {
            showMessage("GABUNG LOBBY ONLINE DULU");
            return;
        }
        multiplayerClient.startRanked(mode);
    }

    private void showMessage(String message) {
        playSoundForMessage(message);
        runOnUiThread(() -> {
            if (messageText == null) return;
            messageText.setText(message);
            messageText.setVisibility(View.VISIBLE);
            messageText.removeCallbacks(hideMessage);
            messageText.postDelayed(hideMessage, 1800);
        });
    }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(sp);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void enterImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
    }

    @Override
    public void onHudUpdate(int secondsLeft, int tags, String message) {
        playSoundForMessage(message);
        runOnUiThread(() -> {
            if (scoreText == null) return;
            scoreText.setText("TAG  " + tags);
            timerText.setText(String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60));
            if (message != null && !message.isEmpty()) {
                messageText.setText(message);
                messageText.setVisibility(View.VISIBLE);
                messageText.removeCallbacks(hideMessage);
                messageText.postDelayed(hideMessage, 1600);
            }
        });
    }

    @Override
    public void onSkinStationResult(boolean available) {
        runOnUiThread(() -> {
            if (available) {
                renderer.setGamePaused(true);
                skinPanel.setVisibility(View.VISIBLE);
            } else {
                messageText.setText("DEKATI KOMPUTER WARNA DI ARENA");
                messageText.setVisibility(View.VISIBLE);
                messageText.removeCallbacks(hideMessage);
                messageText.postDelayed(hideMessage, 1800);
            }
        });
    }

    @Override
    public void onGameReady() {
        runOnUiThread(() -> {
            loadingPanel.setVisibility(View.GONE);
            mainMenu.setVisibility(View.VISIBLE);
        });
    }

    private final Runnable hideMessage = () -> {
        if (messageText != null) messageText.setVisibility(View.GONE);
    };

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (gameView != null) gameView.onResume();
        if (ambiencePrepared && forestAmbience != null && !forestAmbience.isPlaying()) {
            forestAmbience.start();
        }
        enterImmersiveMode();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        if (forestAmbience != null && forestAmbience.isPlaying()) forestAmbience.pause();
        if (gameView != null) gameView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (multiplayerClient != null) multiplayerClient.close();
        if (forestAmbience != null) {
            forestAmbience.release();
            forestAmbience = null;
        }
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        super.onDestroy();
    }
}
