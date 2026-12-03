/*
 * Sovereign Seasons - Advanced Minecraft Seasonal Mechanics Plugin
 * Copyright (C) 2026 Cristian (@Consterna) <cristianguerrero1958@outlook.com>
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

'use strict';

// Load/performance scenarios: a handful of Mineflayer bots hit the hot paths found in the
// plugin code (block-break/place storms, flowing liquids, TNT/fire, many players near
// water/ice or inside greenhouses, a burst of joins against the resource pack HTTP server,
// and a soak test), while Paper's own `/tick query` (no plugin needed) reports MSPT/TPS
// percentiles before, during and after each one.
//
// This is NOT a correctness check like e2e.js: it only measures tick time. A server that is
// slow but otherwise correct passes tools/e2e's suites and fails here; that is the point.
//
// Usage: node tools/e2e/perf/run-load-scenarios.js [path/to/server.properties] [options]
//   --bots <n>        bots to use per scenario (default 6)
//   --scenario <name> run just one scenario (default: all). Names: blockstorm, fluidflow,
//                     tntfire, nearwater, greenhouses, packjoins, soak
//   --soak-ms <n>     soak test duration in ms (default 60000; the plan suggests 30-60 min
//                     for a real pre-release run: pass e.g. 1800000)
//
// Expects a server already running (see tools/e2e/README.md) with the 5 plugins installed.
// It never starts or stops the server itself.

const fs = require('fs');
const path = require('path');
const http = require('http');
const mineflayer = require('mineflayer');
const { Vec3 } = require('vec3');
const { Rcon } = require('../rcon');

const REPO_DIR = path.join(__dirname, '..', '..', '..');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function flag(name, fallback) {
  const i = process.argv.indexOf(name);
  return i !== -1 && process.argv[i + 1] !== undefined ? process.argv[i + 1] : fallback;
}

const propsPath = (process.argv[2] && !process.argv[2].startsWith('--'))
  ? process.argv[2]
  : path.join(REPO_DIR, 'testserver', 'server.properties');
const props = Object.fromEntries(
  fs.readFileSync(propsPath, 'utf8')
    .split(/\r?\n/)
    .filter((l) => l && !l.startsWith('#') && l.includes('='))
    .map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)])
);
const HOST = props['server-ip'] || '127.0.0.1';
const PORT = Number(props['server-port'] || 25565);
const MC_VERSION = process.env.MC_VERSION || '1.21.11';
const NUM_BOTS = Number(flag('--bots', 6));
const ONLY_SCENARIO = flag('--scenario', 'all');
const SOAK_MS = Number(flag('--soak-ms', 60000));
const WORLD = 'world';

// Pass criteria from the test plan: ~20 TPS means a 50ms/tick budget.
const AVG_MSPT_LIMIT = 50;
const SUSTAINED_PEAK_LIMIT = 150; // a single bad tick is fine; staying this high is not.

// --- /tick query, parsed ---------------------------------------------------------------

async function tickQuery(rcon) {
  const text = await rcon.command('tick query');
  const num = (re) => {
    const m = re.exec(text);
    return m ? Number(m[1]) : null;
  };
  return {
    avgMs: num(/Average time per tick:\s*([\d.]+)ms/),
    p50: num(/P50:\s*([\d.]+)ms/),
    p95: num(/P95:\s*([\d.]+)ms/),
    p99: num(/P99:\s*([\d.]+)ms/),
    raw: text,
  };
}

async function sampleDuring(rcon, durationMs, intervalMs, onSample) {
  const start = Date.now();
  const samples = [];
  while (Date.now() - start < durationMs) {
    const reading = await tickQuery(rcon);
    samples.push(reading);
    if (onSample) onSample(reading, Date.now() - start);
    await sleep(intervalMs);
  }
  const avgOf = (key) => samples.reduce((s, r) => s + (r[key] || 0), 0) / samples.length;
  const peakOf = (key) => samples.reduce((m, r) => Math.max(m, r[key] || 0), 0);
  return { samples, avgMs: avgOf('avgMs'), peakMs: peakOf('avgMs'), peakP99: peakOf('p99') };
}

function reportScenario(name, baseline, during, after) {
  console.log(`\n=== ${name} ===`);
  console.log(`baseline  avg=${baseline.avgMs}ms p99=${baseline.p99}ms`);
  console.log(`during    avg=${during.avgMs.toFixed(2)}ms peak=${during.peakMs.toFixed(2)}ms peakP99=${during.peakP99.toFixed(2)}ms (${during.samples.length} samples)`);
  console.log(`after     avg=${after.avgMs}ms p99=${after.p99}ms`);
  const okAvg = during.avgMs <= AVG_MSPT_LIMIT;
  const okRecover = after.avgMs <= AVG_MSPT_LIMIT * 1.5;
  const ok = okAvg && okRecover;
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}  -- avg<=${AVG_MSPT_LIMIT}ms: ${okAvg}, recovered after: ${okRecover}`);
  return ok;
}

// --- bots --------------------------------------------------------------------------------

function spawnBot(username) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({ host: HOST, port: PORT, username, auth: 'offline', version: MC_VERSION });
    bot.on('error', (err) => console.log(`BOT ERROR (${username})`, err.message));
    bot.once('spawn', () => resolve(bot));
    setTimeout(() => reject(new Error(`${username} spawn timeout`)), 60000);
  });
}

async function spawnBots(n, prefix) {
  const bots = [];
  for (let i = 0; i < n; i++) {
    bots.push(await spawnBot(`${prefix}${i}`));
    await sleep(200); // stagger joins a little, except for the packjoins scenario which wants a burst
  }
  return bots;
}

function disconnectAll(bots) {
  for (const bot of bots) {
    try { bot.quit(); } catch { /* already gone */ }
  }
}

// --- scenario setup helpers ---------------------------------------------------------------

async function flattenPlatform(rcon, x, y, z, size) {
  await rcon.command(`fill ${x - size} ${y - 1} ${z - size} ${x + size} ${y - 1} ${z + size} minecraft:stone`);
  await rcon.command(`fill ${x - size} ${y} ${z - size} ${x + size} ${y + 3} ${z + size} minecraft:air`);
}

async function buildGreenhouse(rcon, x, y, z) {
  // A glass ceiling directly above a crop, with a lit furnace as the heat source, matching
  // core's GreenhouseDetector (vertical glass ceiling + lit heat source within its radius).
  await flattenPlatform(rcon, x, y, z, 2);
  await rcon.command(`setblock ${x} ${y} ${z} minecraft:farmland`);
  await rcon.command(`setblock ${x} ${y + 1} ${z} minecraft:wheat[age=0]`);
  await rcon.command(`fill ${x - 2} ${y + 3} ${z - 2} ${x + 2} ${y + 3} ${z + 2} minecraft:glass`);
  await rcon.command(`setblock ${x + 1} ${y} ${z} minecraft:furnace[lit=true]`);
}

// --- scenarios ---------------------------------------------------------------------------

const scenarios = {
  async blockstorm({ rcon }) {
    const bots = await spawnBots(NUM_BOTS, 'stormbot');
    // Each bot stands on its own platform and repeatedly breaks/places the dirt block one
    // step east of it (never the block it stands on), using the always-solid stone beneath
    // that spot as the placement reference. This must be a real player dig/place, not a
    // /setblock: CropGrowthListener listens to BlockBreakEvent/BlockPlaceEvent, which a
    // command-driven world edit never fires.
    const targets = [];
    for (let i = 0; i < bots.length; i++) {
      const x = 100 + i * 4, y = 101, z = 0;
      await flattenPlatform(rcon, x, y, z, 1);
      await rcon.command(`setblock ${x + 1} ${y} ${z} minecraft:dirt`);
      await rcon.command(`tp stormbot${i} ${x} ${y} ${z}`);
      await rcon.command(`give stormbot${i} minecraft:dirt 64`);
      targets.push({ target: new Vec3(x + 1, y, z), reference: new Vec3(x + 1, y - 1, z) });
    }
    await sleep(1000);
    for (const bot of bots) {
      const dirt = bot.inventory.items().find((it) => it.name === 'dirt');
      if (dirt) await bot.equip(dirt, 'hand');
    }
    const baseline = await tickQuery(rcon);
    let running = true;
    for (let i = 0; i < bots.length; i++) {
      (async () => {
        const { target, reference } = targets[i];
        while (running) {
          try {
            const block = bots[i].blockAt(target);
            if (block && block.name !== 'air') await bots[i].dig(block);
          } catch { /* race or out of reach this tick, ignore and retry */ }
          await sleep(100);
          try {
            const refBlock = bots[i].blockAt(reference);
            if (refBlock) await bots[i].placeBlock(refBlock, new Vec3(0, 1, 0));
          } catch { /* already placed back, ignore */ }
          await sleep(100);
        }
      })();
    }
    const during = await sampleDuring(rcon, 20000, 2000);
    running = false;
    await sleep(500);
    const after = await tickQuery(rcon);
    disconnectAll(bots);
    return reportScenario('blockstorm', baseline, during, after);
  },

  async fluidflow({ rcon }) {
    const bots = await spawnBots(NUM_BOTS, 'fluidbot');
    const x = 200, y = 101, z = 0;
    await flattenPlatform(rcon, x, y, z, 8);
    for (let i = 0; i < bots.length; i++) await rcon.command(`tp fluidbot${i} ${x - 5 + i} ${y} ${z}`);
    await sleep(1000);
    const baseline = await tickQuery(rcon);
    await rcon.command(`setblock ${x} ${y} ${z} minecraft:lava`);
    const during = await sampleDuring(rcon, 20000, 2000);
    await rcon.command(`fill ${x - 8} ${y} ${z - 8} ${x + 8} ${y} ${z + 8} minecraft:air`);
    await sleep(500);
    const after = await tickQuery(rcon);
    disconnectAll(bots);
    return reportScenario('fluidflow', baseline, during, after);
  },

  async tntfire({ rcon }) {
    const x = 300, y = 101, z = 0;
    await flattenPlatform(rcon, x, y, z, 10);
    await rcon.command(`fill ${x - 10} ${y} ${z - 10} ${x + 10} ${y} ${z + 10} minecraft:oak_planks`);
    const baseline = await tickQuery(rcon);
    for (let i = 0; i < 6; i++) {
      await rcon.command(`summon minecraft:tnt ${x + i - 3} ${y + 1} ${z} {Fuse:1}`);
    }
    await rcon.command(`setblock ${x} ${y + 1} ${z} minecraft:fire`);
    const during = await sampleDuring(rcon, 15000, 1500);
    await rcon.command(`fill ${x - 10} ${y} ${z - 10} ${x + 10} ${y + 2} ${z + 10} minecraft:air`);
    await sleep(500);
    const after = await tickQuery(rcon);
    return reportScenario('tntfire', baseline, during, after);
  },

  async nearwater({ rcon }) {
    const bots = await spawnBots(NUM_BOTS, 'waterbot');
    const x = 400, y = 101, z = 0;
    await flattenPlatform(rcon, x, y, z, 6);
    await rcon.command(`fill ${x - 4} ${y - 1} ${z - 4} ${x + 4} ${y - 1} ${z + 4} minecraft:water`);
    await rcon.command(`fill ${x - 4} ${y - 1} ${z - 4} ${x + 4} ${y - 1} ${z + 4} minecraft:ice`);
    for (let i = 0; i < bots.length; i++) await rcon.command(`tp waterbot${i} ${x - 3 + i} ${y} ${z}`);
    await sleep(1000);
    const baseline = await tickQuery(rcon);
    const during = await sampleDuring(rcon, 90000, 5000);
    const after = await tickQuery(rcon);
    disconnectAll(bots);
    return reportScenario('nearwater', baseline, during, after);
  },

  async greenhouses({ rcon }) {
    const bots = await spawnBots(NUM_BOTS, 'greenbot');
    for (let i = 0; i < bots.length; i++) {
      const x = 500 + i * 6, y = 101, z = 0;
      await buildGreenhouse(rcon, x, y, z);
      await rcon.command(`tp greenbot${i} ${x} ${y} ${z}`);
    }
    await sleep(1000);
    const baseline = await tickQuery(rcon);
    const during = await sampleDuring(rcon, 60000, 5000);
    const after = await tickQuery(rcon);
    disconnectAll(bots);
    return reportScenario('greenhouses', baseline, during, after);
  },

  async packjoins({ rcon }) {
    // Not a gameplay scenario: it hits PackServer's HTTP endpoint directly, the way a real
    // client's own resource-pack downloader would, to stress its 4-worker/32-queue bound
    // without needing Mineflayer to implement pack downloading itself.
    const packPort = 8163; // hosting.self.port default; see sovereign-seasons-resourcepack config.yml
    const baseline = await tickQuery(rcon);
    const n = 40;
    const get = (urlPath) => new Promise((resolve) => {
      const start = Date.now();
      const req = http.get({ host: HOST, port: packPort, path: urlPath, timeout: 10000 }, (res) => {
        res.resume();
        res.on('end', () => resolve({ status: res.statusCode, ms: Date.now() - start }));
      });
      req.on('error', (e) => resolve({ status: 'ERROR', ms: Date.now() - start, error: e.message }));
      req.on('timeout', () => { req.destroy(); resolve({ status: 'TIMEOUT', ms: Date.now() - start }); });
    });
    const results = await Promise.all(
      Array.from({ length: n }, () => get('/sovereignseasons/sovereign-seasons-base.zip'))
    );
    const ok = results.filter((r) => r.status === 200).length;
    const rejected = results.filter((r) => r.status !== 200).length;
    console.log(`\n=== packjoins ===`);
    console.log(`${n} concurrent requests: ${ok} served (200), ${rejected} rejected/failed`);
    const after = await tickQuery(rcon);
    // Pass: every request eventually got a clean response (served or cleanly rejected, never
    // hung past the 10s timeout) and the server stayed responsive.
    const noneHung = results.every((r) => r.status !== 'TIMEOUT');
    const recovered = after.avgMs <= AVG_MSPT_LIMIT * 1.5;
    const pass = noneHung && recovered;
    console.log(`baseline avg=${baseline.avgMs}ms   after avg=${after.avgMs}ms`);
    console.log(`${pass ? 'PASS' : 'FAIL'}  packjoins  -- none timed out: ${noneHung}, recovered: ${recovered}`);
    return pass;
  },

  async soak({ rcon }) {
    const bots = await spawnBots(NUM_BOTS, 'soakbot');
    console.log(`\n=== soak (${(SOAK_MS / 60000).toFixed(1)} min) ===`);
    const baseline = await tickQuery(rcon);
    console.log(`baseline avg=${baseline.avgMs}ms`);
    const start = Date.now();
    const trend = [];
    while (Date.now() - start < SOAK_MS) {
      // small movement so bots don't look AFK to anything watching idle time
      for (const bot of bots) bot.setControlState('jump', true);
      await sleep(200);
      for (const bot of bots) bot.setControlState('jump', false);
      const reading = await tickQuery(rcon);
      trend.push(reading);
      console.log(`t=${Math.round((Date.now() - start) / 1000)}s avg=${reading.avgMs}ms p99=${reading.p99}ms`);
      await sleep(10000);
    }
    disconnectAll(bots);
    const firstHalf = trend.slice(0, Math.floor(trend.length / 2));
    const secondHalf = trend.slice(Math.floor(trend.length / 2));
    const avgOf = (arr) => arr.reduce((s, r) => s + r.avgMs, 0) / (arr.length || 1);
    const firstAvg = avgOf(firstHalf), secondAvg = avgOf(secondHalf);
    // A real memory/TPS leak shows up as the second half being meaningfully worse than the
    // first, not as a single noisy sample; this is a coarse trend check, not proof either way.
    const noDegradation = secondAvg <= firstAvg * 1.5 + 1;
    console.log(`first half avg=${firstAvg.toFixed(2)}ms   second half avg=${secondAvg.toFixed(2)}ms`);
    console.log(`${noDegradation ? 'PASS' : 'FAIL'}  soak  -- no sustained MSPT growth over the run`);
    return noDegradation;
  },
};

async function main() {
  const rcon = await new Rcon(HOST, Number(props['rcon.port']), props['rcon.password']).connect();
  const names = ONLY_SCENARIO === 'all' ? Object.keys(scenarios) : [ONLY_SCENARIO];
  const results = [];
  for (const name of names) {
    if (!scenarios[name]) {
      console.error(`Unknown scenario: ${name}. Known: ${Object.keys(scenarios).join(', ')}`);
      process.exitCode = 2;
      continue;
    }
    try {
      results.push(await scenarios[name]({ rcon }));
    } catch (e) {
      console.error(`Scenario ${name} threw: ${e.stack}`);
      results.push(false);
    }
  }
  rcon.close();
  console.log(`\n${results.filter(Boolean).length}/${results.length} scenarios passed`);
  // Mineflayer's internal timers (keep-alive, physics) keep the event loop alive even after
  // every bot has quit, so an explicit exit is needed here, same as tools/e2e/e2e.js.
  process.exit(results.every(Boolean) ? 0 : 1);
}

main().catch((e) => {
  console.error(e.stack);
  process.exit(2);
});
