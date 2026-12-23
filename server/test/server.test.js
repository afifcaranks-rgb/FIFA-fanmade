const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const test = require("node:test");
const WebSocket = require("ws");
const { createRoomServer, loadProfiles } = require("../index");

function waitForMessage(socket, type, timeout = 3000) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      socket.off("message", handleMessage);
      reject(new Error(`Timed out waiting for ${type}`));
    }, timeout);
    function handleMessage(raw) {
      const message = JSON.parse(raw.toString());
      if (message.type !== type) return;
      clearTimeout(timer);
      socket.off("message", handleMessage);
      resolve(message);
    }
    socket.on("message", handleMessage);
  });
}

test("lobbies synchronize players and persist the tag leaderboard", async (t) => {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), "jungle-tag-profiles-"));
  const storageFile = path.join(directory, "profiles.json");
  const server = createRoomServer({ host: "127.0.0.1", port: 0, storageFile });
  await new Promise((resolve) => server.once("listening", resolve));
  const { port } = server.address();
  const first = new WebSocket(`ws://127.0.0.1:${port}`);
  const second = new WebSocket(`ws://127.0.0.1:${port}`);
  const third = new WebSocket(`ws://127.0.0.1:${port}`);
  t.after(async () => {
    first.terminate();
    second.terminate();
    third.terminate();
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(directory, { recursive: true, force: true });
  });

  await Promise.all([
    new Promise((resolve) => first.once("open", resolve)),
    new Promise((resolve) => second.once("open", resolve)),
    new Promise((resolve) => third.once("open", resolve)),
  ]);
  const createdPromise = waitForMessage(first, "room_created");
  const firstWelcomePromise = waitForMessage(first, "welcome");
  first.send(JSON.stringify({ type: "create_room", name: "One", profileId: "profile-one" }));
  const created = await createdPromise;
  assert.match(created.room, /^[A-HJ-NP-Z2-9]{5}$/);
  const firstWelcome = await firstWelcomePromise;

  const joinNoticePromise = waitForMessage(first, "player_join");
  const secondWelcomePromise = waitForMessage(second, "welcome");
  second.send(JSON.stringify({
    type: "join",
    room: created.room,
    name: "Two",
    profileId: "profile-two",
  }));
  const secondWelcome = await secondWelcomePromise;
  await joinNoticePromise;
  assert.equal(secondWelcome.players.length, 1);
  assert.equal(secondWelcome.players[0].id, firstWelcome.id);

  const thirdWelcomePromise = waitForMessage(third, "welcome");
  const thirdJoinNoticePromise = waitForMessage(first, "player_join");
  third.send(JSON.stringify({
    type: "join",
    room: created.room,
    name: "Three",
    profileId: "profile-three",
  }));
  const thirdWelcome = await thirdWelcomePromise;
  await thirdJoinNoticePromise;
  assert.equal(thirdWelcome.players.length, 2);

  const playerStatePromise = waitForMessage(second, "player_state");
  first.send(JSON.stringify({ type: "state", x: 4, y: 1, z: -2, r: 0.9, g: 0.2, b: 0.3 }));
  const playerState = await playerStatePromise;
  assert.equal(playerState.player.x, 4);

  const itemStatePromise = waitForMessage(second, "item_state");
  first.send(JSON.stringify({ type: "item_take", itemId: "fruit-1" }));
  const itemState = await itemStatePromise;
  assert.equal(itemState.item.holderId, firstWelcome.id);

  const errorPromise = waitForMessage(second, "error");
  second.send(JSON.stringify({ type: "item_take", itemId: "fruit-1" }));
  const error = await errorPromise;
  assert.equal(error.message, "Item already taken");
  assert.equal(firstWelcome.room, created.room);
  const taggedPromise = waitForMessage(second, "tagged");
  first.send(JSON.stringify({ type: "tag", targetId: secondWelcome.id }));
  await taggedPromise;
  const updatedPlayerPromise = waitForMessage(second, "player_state");
  first.send(JSON.stringify({ type: "profile_update", name: "Ranger" }));
  const updatedPlayer = await updatedPlayerPromise;
  assert.equal(updatedPlayer.player.name, "Ranger");
  const leaderboardPromise = waitForMessage(first, "leaderboard");
  first.send(JSON.stringify({ type: "leaderboard" }));
  const leaderboard = await leaderboardPromise;
  assert.equal(leaderboard.entries[0].name, "Ranger");
  assert.equal(leaderboard.entries[0].tags, 1);
  assert.equal(loadProfiles(storageFile).get("profile-one").name, "Ranger");
  assert.equal(loadProfiles(storageFile).get("profile-one").tags, 1);

  await new Promise((resolve) => setTimeout(resolve, 50));
  const firstMovedPromise = waitForMessage(second, "player_state");
  first.send(JSON.stringify({ type: "state", x: 0, y: 0, z: 5 }));
  await firstMovedPromise;
  const secondMovedPromise = waitForMessage(first, "player_state");
  second.send(JSON.stringify({ type: "state", x: 0, y: 0, z: 5 }));
  await secondMovedPromise;
  const thirdMovedPromise = waitForMessage(first, "player_state");
  third.send(JSON.stringify({ type: "state", x: 0, y: 0, z: 5 }));
  await thirdMovedPromise;

  const firstStartedPromise = waitForMessage(first, "ranked_started");
  const secondStartedPromise = waitForMessage(second, "ranked_started");
  const thirdStartedPromise = waitForMessage(third, "ranked_started");
  first.send(JSON.stringify({ type: "start_ranked", mode: "infection" }));
  const rankedStarted = await firstStartedPromise;
  await Promise.all([secondStartedPromise, thirdStartedPromise]);
  assert.equal(rankedStarted.infectedIds.length, 1);
  const playerSockets = new Map([
    [firstWelcome.id, { socket: first, profileId: "profile-one" }],
    [secondWelcome.id, { socket: second, profileId: "profile-two" }],
    [thirdWelcome.id, { socket: third, profileId: "profile-three" }],
  ]);
  const infectedId = rankedStarted.infectedIds[0];
  const infected = playerSockets.get(infectedId);
  const survivorIds = [...playerSockets.keys()].filter((id) => id !== infectedId);
  const targetId = survivorIds[0];
  const winnerId = survivorIds[1];
  const rankResultPromise = waitForMessage(infected.socket, "rank_result");
  infected.socket.send(JSON.stringify({ type: "tag", targetId }));
  const rankResult = await rankResultPromise;
  assert.deepEqual(rankResult.winnerIds, [winnerId]);
  assert.equal(loadProfiles(storageFile).get(playerSockets.get(winnerId).profileId).rankPoints, 10);

  const firstRankBeforeObby = loadProfiles(storageFile).get("profile-one").rankPoints;
  const obbyStartedPromises = [first, second, third].map((socket) => waitForMessage(socket, "ranked_started"));
  first.send(JSON.stringify({ type: "start_ranked", mode: "obby" }));
  const obbyStarted = await Promise.all(obbyStartedPromises);
  assert.equal(obbyStarted[0].mode, "obby");
  const obbyResultPromise = waitForMessage(first, "rank_result");
  const checkpoints = [[-7, 3], [0, -5], [7, 3], [0, 9]];
  await new Promise((resolve) => setTimeout(resolve, 50));
  for (let i = 0; i < checkpoints.length; i++) {
    const checkpointPromise = waitForMessage(first, "obby_checkpoint");
    const [x, z] = checkpoints[i];
    first.send(JSON.stringify({ type: "state", x, y: 0, z }));
    const checkpoint = await checkpointPromise;
    assert.equal(checkpoint.completed, i + 1);
    if (i < checkpoints.length - 1) await new Promise((resolve) => setTimeout(resolve, 50));
  }
  const obbyResult = await obbyResultPromise;
  assert.deepEqual(obbyResult.winnerIds, [firstWelcome.id]);
  assert.equal(loadProfiles(storageFile).get("profile-one").rankPoints, firstRankBeforeObby + 10);
  const rankedLeaderboardPromise = waitForMessage(first, "leaderboard");
  first.send(JSON.stringify({ type: "leaderboard" }));
  const rankedLeaderboard = await rankedLeaderboardPromise;
  assert.equal(
    rankedLeaderboard.entries.find((entry) => entry.id === "profile-one").rankPoints,
    firstRankBeforeObby + 10
  );
});
