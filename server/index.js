const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");
const WebSocket = require("ws");

const ITEM_SPAWNS = [
  { id: "fruit-1", x: -5, z: 2 },
  { id: "fruit-2", x: 7, z: -2 },
  { id: "fruit-3", x: 3, z: 8 },
  { id: "fruit-4", x: -11, z: -7 },
];
const OBBY_CHECKPOINTS = [
  { x: -7, z: 3 },
  { x: 0, z: -5 },
  { x: 7, z: 3 },
  { x: 0, z: 9 },
];

function createRoom() {
  return {
    players: new Map(),
    items: new Map(ITEM_SPAWNS.map((item) => [item.id, { ...item, holderId: null }])),
    ranked: createRankedRound(),
  };
}

function createRankedRound() {
  return {
    active: false,
    mode: null,
    participants: new Set(),
    infected: new Set(),
    progress: new Map(),
    timer: null,
  };
}

function clampNumber(value, min, max, fallback = 0) {
  const number = Number(value);
  return Number.isFinite(number) ? Math.min(max, Math.max(min, number)) : fallback;
}

function publicPlayer(player) {
  return {
    id: player.id,
    name: player.name,
    x: player.x,
    y: player.y,
    z: player.z,
    yaw: player.yaw,
    r: player.r,
    g: player.g,
    b: player.b,
    carryingItem: player.carryingItem,
  };
}

function send(socket, value) {
  if (socket.readyState === WebSocket.OPEN) socket.send(JSON.stringify(value));
}

function broadcast(room, value, excludedSocket = null) {
  const message = JSON.stringify(value);
  for (const player of room.players.values()) {
    if (player.socket !== excludedSocket && player.socket.readyState === WebSocket.OPEN) {
      player.socket.send(message);
    }
  }
}

function createRoomServer({
  host = "0.0.0.0",
  port = Number(process.env.PORT) || 8080,
  storageFile = path.join(process.env.DATA_DIR || path.join(__dirname, "data"), "profiles.json"),
} = {}) {
  const rooms = new Map();
  const profiles = loadProfiles(storageFile);
  const server = new WebSocket.Server({ host, port, maxPayload: 16 * 1024, perMessageDeflate: false });

  server.on("connection", (socket) => {
    socket.isAlive = true;
    socket.on("pong", () => { socket.isAlive = true; });
    socket.on("message", (raw) => {
      let message;
      try {
        message = JSON.parse(raw.toString());
      } catch {
        send(socket, { type: "error", message: "Invalid JSON" });
        return;
      }

      if (!socket.player) {
        if (message.type === "create_room") {
          createLobby(socket, message);
          return;
        }
        if (message.type !== "join") {
          send(socket, { type: "error", message: "Create or join a room first" });
          return;
        }
        joinRoom(socket, message);
        return;
      }

      const { player, room } = socket;
      if (message.type === "state") {
        if (Date.now() - player.lastStateAt < 40) return;
        player.lastStateAt = Date.now();
        player.x = clampNumber(message.x, -20, 20);
        player.y = clampNumber(message.y, 0, 8);
        player.z = clampNumber(message.z, -15, 15);
        player.yaw = clampNumber(message.yaw, -Math.PI * 2, Math.PI * 2);
        player.r = clampNumber(message.r, 0, 1, 0.5);
        player.g = clampNumber(message.g, 0, 1, 0.7);
        player.b = clampNumber(message.b, 0, 1, 0.4);
        broadcast(room, { type: "player_state", player: publicPlayer(player) }, socket);
        updateObbyProgress(room, player);
      } else if (message.type === "item_take") {
        const item = room.items.get(String(message.itemId));
        if (!item) {
          send(socket, { type: "error", message: "Unknown item" });
        } else if (item.holderId && item.holderId !== player.id) {
          send(socket, { type: "error", message: "Item already taken" });
        } else {
          item.holderId = player.id;
          player.carryingItem = item.id;
          broadcast(room, { type: "item_state", item: { ...item } });
          broadcast(room, { type: "player_state", player: publicPlayer(player) });
        }
      } else if (message.type === "item_drop") {
        const item = room.items.get(String(message.itemId));
        if (item && item.holderId === player.id) {
          item.holderId = null;
          player.carryingItem = null;
          broadcast(room, { type: "item_state", item: { ...item } });
          broadcast(room, { type: "player_state", player: publicPlayer(player) });
        }
      } else if (message.type === "tag") {
        const target = room.players.get(String(message.targetId));
        processTag(room, player, target);
      } else if (message.type === "start_ranked") {
        startRanked(room, player, message.mode);
      } else if (message.type === "profile_update") {
        const name = sanitizeName(message.name);
        const profile = profiles.get(player.profileId);
        if (profile && name) {
          profile.name = name;
          player.name = name;
          persistProfiles(storageFile, profiles);
          broadcast(room, { type: "player_state", player: publicPlayer(player) });
        }
      } else if (message.type === "leaderboard") {
        send(socket, { type: "leaderboard", entries: getLeaderboard(profiles) });
      }
    });

    socket.on("close", () => leaveRoom(socket, rooms, leaveRanked));
    socket.on("error", () => leaveRoom(socket, rooms, leaveRanked));
  });

  const heartbeat = setInterval(() => {
    for (const socket of server.clients) {
      if (!socket.isAlive) {
        socket.terminate();
        continue;
      }
      socket.isAlive = false;
      socket.ping();
    }
  }, 25_000);
  heartbeat.unref();

  server.on("close", () => clearInterval(heartbeat));
  return server;

  function createLobby(socket, message) {
    let roomCode = String(message.room || "").trim().toUpperCase();
    if (roomCode && !/^[A-Z0-9_-]{1,12}$/.test(roomCode)) {
      send(socket, { type: "error", message: "Room code must use 1-12 letters or numbers" });
      return;
    }
    if (!roomCode) roomCode = generateRoomCode(rooms);
    if (rooms.has(roomCode)) {
      send(socket, { type: "error", message: "Room code already exists; choose another" });
      return;
    }
    rooms.set(roomCode, createRoom());
    send(socket, { type: "room_created", room: roomCode });
    joinRoom(socket, { ...message, type: "join", room: roomCode });
  }

  function joinRoom(socket, message) {
    const roomCode = String(message.room || "").trim().toUpperCase();
    if (!/^[A-Z0-9_-]{1,12}$/.test(roomCode)) {
      send(socket, { type: "error", message: "Room code must use 1-12 letters or numbers" });
      socket.close(1008, "Invalid room");
      return;
    }
    let room = rooms.get(roomCode);
    if (!room) {
      send(socket, { type: "error", message: "Room not found" });
      socket.close(1008, "Room not found");
      return;
    }
    if (room.players.size >= 12) {
      send(socket, { type: "error", message: "Room is full" });
      socket.close(1008, "Room full");
      return;
    }
    if (room.ranked.active) {
      send(socket, { type: "error", message: "Ranked match already in progress" });
      socket.close(1008, "Ranked match already in progress");
      return;
    }
    const profileId = sanitizeProfileId(message.profileId) || crypto.randomUUID();
    const name = sanitizeName(message.name) || "Gorilla";
    let profile = profiles.get(profileId);
    if (!profile) profile = { id: profileId, name, tags: 0, rankPoints: 0 };
    profile.name = name;
    profiles.set(profileId, profile);
    persistProfiles(storageFile, profiles);

    const player = {
      id: crypto.randomUUID(),
      profileId,
      name,
      x: 0,
      y: 0,
      z: 5,
      yaw: 0,
      r: 0.55,
      g: 0.78,
      b: 0.28,
      carryingItem: null,
      socket,
      roomCode,
      lastStateAt: 0,
      lastTagAt: 0,
    };
    socket.player = player;
    socket.room = room;
    room.players.set(player.id, player);
    send(socket, {
      type: "welcome",
      id: player.id,
      room: roomCode,
      rankPoints: profile.rankPoints,
      players: [...room.players.values()].filter((entry) => entry.id !== player.id).map(publicPlayer),
      items: [...room.items.values()].map((item) => ({ ...item })),
    });
    broadcast(room, { type: "player_join", player: publicPlayer(player) }, socket);
  }

  function startRanked(room, player, modeValue) {
    const mode = String(modeValue || "").toLowerCase();
    if (mode !== "obby" && mode !== "infection") {
      send(player.socket, {
        type: "error",
        message: "Ranked mode must be obby or infection",
      });
      return;
    }
    if (room.ranked.active) {
      send(player.socket, { type: "error", message: "Ranked match already in progress" });
      return;
    }
    const minimumPlayers = mode === "infection" ? 3 : 2;
    if (room.players.size < minimumPlayers) {
      send(player.socket, {
        type: "error",
        message: mode === "infection"
          ? "Infection ranked needs at least 3 players"
          : "Obby ranked needs at least 2 players",
      });
      return;
    }

    const participants = [...room.players.keys()];
    const infected = mode === "infection"
      ? new Set([participants[crypto.randomInt(participants.length)]])
      : new Set();
    room.ranked = {
      active: true,
      mode,
      participants: new Set(participants),
      infected,
      progress: new Map(participants.map((playerId) => [playerId, 0])),
      timer: null,
    };
    room.ranked.timer = setTimeout(() => rankedTimeout(room), 180_000);
    room.ranked.timer.unref();
    broadcast(room, {
      type: "ranked_started",
      mode,
      infectedIds: [...infected],
      checkpointCount: OBBY_CHECKPOINTS.length,
      durationSeconds: 180,
    });
  }

  function processTag(room, player, target) {
    if (!target || target.id === player.id) return;
    const round = room.ranked;
    if (round.active && round.mode === "infection") {
      if (!round.participants.has(player.id) || !round.infected.has(player.id)) {
        send(player.socket, { type: "error", message: "Survivors cannot tag players" });
        return;
      }
      if (!round.participants.has(target.id) || round.infected.has(target.id)) return;
      if (Date.now() - player.lastTagAt < 900) return;
      if (Math.hypot(player.x - target.x, player.z - target.z) > 2.4) {
        send(player.socket, { type: "error", message: "Player is too far away to infect" });
        return;
      }
      player.lastTagAt = Date.now();
      round.infected.add(target.id);
      incrementTags(player);
      broadcast(room, { type: "tagged", by: player.id, target: target.id });
      broadcast(room, { type: "infection_update", infectedIds: [...round.infected] });
      const survivors = [...round.participants].filter((id) => !round.infected.has(id));
      if (survivors.length === 1) finishRanked(room, room.players.get(survivors[0]), "last_survivor");
      else if (survivors.length === 0) finishRanked(room, player, "all_infected");
      return;
    }
    if (round.active && round.mode === "obby") return;
    incrementTags(player);
    broadcast(room, { type: "tagged", by: player.id, target: target.id });
  }

  function incrementTags(player) {
    const profile = profiles.get(player.profileId);
    if (!profile) return;
    profile.tags += 1;
    persistProfiles(storageFile, profiles);
  }

  function updateObbyProgress(room, player) {
    const round = room.ranked;
    if (!round.active || round.mode !== "obby" || !round.participants.has(player.id)) return;
    const index = round.progress.get(player.id) || 0;
    const checkpoint = OBBY_CHECKPOINTS[index];
    if (!checkpoint || Math.hypot(player.x - checkpoint.x, player.z - checkpoint.z) > 1.6) return;
    const nextIndex = index + 1;
    round.progress.set(player.id, nextIndex);
    send(player.socket, {
      type: "obby_checkpoint",
      completed: nextIndex,
      total: OBBY_CHECKPOINTS.length,
    });
    if (nextIndex === OBBY_CHECKPOINTS.length) finishRanked(room, player, "obby_finish");
  }

  function finishRanked(room, winner, reason) {
    finishRankedForPlayers(room, winner ? [winner] : [], reason);
  }

  function finishRankedForPlayers(room, winners, reason) {
    const round = room.ranked;
    if (!round.active) return;
    if (round.timer) clearTimeout(round.timer);
    if (winners.length === 0) {
      cancelRanked(room);
      return;
    }
    round.active = false;
    const rankChanges = [];
    for (const winner of winners) {
      const profile = profiles.get(winner.profileId);
      if (!profile) continue;
      profile.rankPoints += 10;
      rankChanges.push({ playerId: winner.id, rankPoints: profile.rankPoints });
    }
    if (rankChanges.length) persistProfiles(storageFile, profiles);
    broadcast(room, {
      type: "rank_result",
      mode: round.mode,
      reason,
      winnerId: winners.length === 1 ? winners[0].id : null,
      winnerIds: winners.map((winner) => winner.id),
      winnerName: winners.length === 1 ? winners[0].name : "Survivors",
      rankChanges,
      pointsEarned: 10,
    });
  }

  function cancelRanked(room) {
    if (!room.ranked.active) return;
    const mode = room.ranked.mode;
    if (room.ranked.timer) clearTimeout(room.ranked.timer);
    room.ranked = createRankedRound();
    broadcast(room, { type: "ranked_cancelled", mode });
  }

  function rankedTimeout(room) {
    const round = room.ranked;
    if (!round.active) return;
    if (round.mode === "infection") {
      const survivors = [...round.participants]
        .filter((id) => !round.infected.has(id))
        .map((id) => room.players.get(id))
        .filter(Boolean);
      finishRankedForPlayers(room, survivors, "survival_timeout");
      return;
    }
    const highestProgress = Math.max(...round.progress.values());
    const leaders = [...round.progress.entries()]
      .filter(([, progress]) => progress === highestProgress && highestProgress > 0)
      .map(([id]) => room.players.get(id))
      .filter(Boolean);
    finishRankedForPlayers(room, leaders, "time_limit");
  }

  function leaveRanked(room, player) {
    const round = room.ranked;
    if (!round.active || !round.participants.has(player.id)) return;
    round.participants.delete(player.id);
    round.infected.delete(player.id);
    round.progress.delete(player.id);
    if (round.participants.size === 1) {
      finishRanked(room, room.players.get([...round.participants][0]), "opponent_left");
    } else if (round.participants.size < 1) cancelRanked(room);
    else if (round.mode === "infection") {
      const survivors = [...round.participants].filter((id) => !round.infected.has(id));
      if (survivors.length === 1) finishRanked(room, room.players.get(survivors[0]), "last_survivor");
      else if (survivors.length === 0) cancelRanked(room);
    }
  }
}

function generateRoomCode(rooms) {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  for (let attempt = 0; attempt < 100; attempt++) {
    let code = "";
    for (let i = 0; i < 5; i++) code += alphabet[crypto.randomInt(alphabet.length)];
    if (!rooms.has(code)) return code;
  }
  throw new Error("Unable to allocate a unique room code");
}

function sanitizeName(value) {
  return String(value || "").replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, 16);
}

function sanitizeProfileId(value) {
  const profileId = String(value || "").trim();
  return /^[A-Za-z0-9_-]{8,64}$/.test(profileId) ? profileId : null;
}

function getLeaderboard(profiles) {
  return [...profiles.values()]
    .sort((left, right) => right.rankPoints - left.rankPoints
      || right.tags - left.tags
      || left.name.localeCompare(right.name))
    .slice(0, 10)
    .map(({ id, name, tags, rankPoints }) => ({ id, name, tags, rankPoints }));
}

function loadProfiles(storageFile) {
  if (!storageFile) return new Map();
  try {
    const contents = fs.readFileSync(storageFile, "utf8");
    const records = JSON.parse(contents);
    if (!Array.isArray(records)) throw new Error("Profile store must contain an array");
    return new Map(records.filter((profile) => profile && typeof profile.id === "string")
      .map((profile) => [profile.id, {
        id: profile.id,
        name: sanitizeName(profile.name) || "Gorilla",
        tags: Math.max(0, Number(profile.tags) || 0),
        rankPoints: Math.max(0, Math.floor(Number(profile.rankPoints) || 0)),
      }]));
  } catch (error) {
    if (error.code === "ENOENT") return new Map();
    throw error;
  }
}

function persistProfiles(storageFile, profiles) {
  if (!storageFile) return;
  try {
    fs.mkdirSync(path.dirname(storageFile), { recursive: true });
    const temporaryFile = `${storageFile}.${process.pid}.tmp`;
    fs.writeFileSync(temporaryFile, JSON.stringify([...profiles.values()]));
    fs.renameSync(temporaryFile, storageFile);
  } catch (error) {
    console.error("Could not persist leaderboard profiles:", error);
    throw error;
  }
}

function leaveRoom(socket, rooms, leaveRanked) {
  const player = socket.player;
  const room = socket.room;
  if (!player || !room) return;
  leaveRanked(room, player);
  room.players.delete(player.id);
  for (const item of room.items.values()) {
    if (item.holderId === player.id) {
      item.holderId = null;
      broadcast(room, { type: "item_state", item: { ...item } });
    }
  }
  broadcast(room, { type: "player_leave", id: player.id });
  if (room.players.size === 0) rooms.delete(player.roomCode);
  socket.player = null;
  socket.room = null;
}

if (require.main === module) {
  const server = createRoomServer();
  server.on("listening", () => {
    const address = server.address();
    console.log(`Jungle Tag server listening on ${address.address}:${address.port}`);
  });
}

module.exports = { createRoomServer, loadProfiles };
