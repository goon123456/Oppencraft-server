// Strict-mode tests for the Oppencraft anticheat: new movement checks, AFK bots, mod checks,
// protected areas, combat tag / combat logging and /vanish.
// Needs the test server on port 25566 started with -Doppencraft.guardOptional=true and
// alertViolationLevel = 1, kickViolationLevel = 1000, combatTagSeconds = 20.
const mineflayer = require('mineflayer'); const { Vec3 } = require('vec3'); const fs = require('fs')
const DIR = '/root/actest'
const cmd = c => fs.appendFileSync(DIR + '/in', c + '\n')
const sleep = ms => new Promise(r => setTimeout(r, ms))
let logPos = fs.statSync(DIR + '/server.log').size
function newLines() { const buf = fs.readFileSync(DIR + '/server.log'); const s = buf.slice(logPos).toString(); logPos = buf.length; return s.split('\n') }
function newAlerts() {
  return newLines().filter(l => l.includes('[Anticheat]') && !l.includes('Anti x-ray')).map(l => l.replace(/^.*\[Anticheat\] /, ''))
}
const results = []
const ONLY = process.env.ONLY ? new RegExp(process.env.ONLY, 'i') : null
function record(name, ok, info) { results.push([name, ok ? 'PASS' : 'FAIL', info]); console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}\n      ${info}`) }
async function test(name, expect, fn) {
  if (ONLY && !ONLY.test(name)) return
  newAlerts(); cmd('anticheat reset Tester'); await sleep(400)
  try { await fn() } catch (e) { console.log('  error', e.message) }
  await sleep(1500)
  const a = newAlerts()
  const hit = expect ? a.some(l => l.includes(expect)) : a.filter(l => !l.includes('in combat')).length === 0
  record(name, hit, a.slice(0, 3).join(' | ') || '(no warnings)')
}
function makeBot(name) {
  const b = mineflayer.createBot({ host: '127.0.0.1', port: 25566, username: name, auth: 'offline', version: '1.21.1' })
  b._client.on('state', s => { if (s === 'configuration') b._client.write('custom_payload', { channel: 'minecraft:register', data: Buffer.from('oppencraft_guard:c2s\0oppencraft_guard:s2c') }) })
  b.on('error', e => console.log(name, 'ERR', e.message))
  return b
}
let bot = makeBot('Tester')
let kickedWith = null
bot.on('kicked', r => { kickedWith = JSON.stringify(r); console.log('KICKED', kickedWith) })
let seq = 100
const rawWrite = (n, d) => bot._client.write(n, d)
function hookWrites(b) {
  const raw = b._client.write.bind(b._client)
  b._client.write = (name, data) => { if (!b.physicsEnabled && ['position', 'position_look', 'look', 'flying'].includes(name)) return; raw(name, data) }
  return raw
}
let raw = hookWrites(bot)
const pos = (x, y, z, g) => { bot.entity.position.set(x, y, z); raw('position', { x, y, z, onGround: g }) }
const look = (yaw, pitch) => raw('look', { yaw, pitch, onGround: true })
const attack = (id, swing = true) => { raw('use_entity', { target: id, mouse: 1, sneaking: false }); if (swing) raw('arm_animation', { hand: 0 }) }
const action = (actionId) => raw('entity_action', { entityId: bot.entity.id, actionId, jumpBoost: 0 })
const place = (x, y, z, face, cx = 0.5, cy = 0.5, cz = 0.5) => raw('block_place', { hand: 0, location: { x, y, z }, direction: face, cursorX: cx, cursorY: cy, cursorZ: cz, insideBlock: false, sequence: seq++ })
const dig = (status, x, y, z) => raw('block_dig', { status, location: { x, y, z }, face: 1, sequence: seq++ })
function guard(obj, b = bot) {
  const s = Buffer.from(JSON.stringify(obj)); const len = []; let n = s.length
  do { let x = n & 0x7f; n >>>= 7; if (n) x |= 0x80; len.push(x) } while (n)
  b._client.write('custom_payload', { channel: 'oppencraft_guard:c2s', data: Buffer.concat([Buffer.from(len), s]) })
}
async function tp(x, y, z) { cmd(`tp Tester ${x} ${y} ${z} 0 0`); await sleep(1200) }
async function summon(type, x, y, z, extra = '') {
  cmd(`summon ${type} ${x} ${y} ${z} {NoAI:1b,Silent:1b,Health:200f,Attributes:[{id:"minecraft:generic.max_health",base:200}]${extra}}`); await sleep(700)
  return Object.values(bot.entities).filter(e => e.name === type.replace('minecraft:', '') && e.position.distanceTo(new Vec3(x, y, z)) < 1.5)[0]
}
async function holdStill(x, y, z, ms) { const end = Date.now() + ms; while (Date.now() < end) { pos(x, y, z, true); await sleep(50) } }
async function walk(x, y, z, dx, dz, ticks, ground = true) { for (let i = 0; i < ticks; i++) { x += dx; z += dz; pos(x, y, z, ground); await sleep(50) } return [x, z] }
const blockName = (x, y, z) => { const b = bot.blockAt(new Vec3(x, y, z)); return b ? b.name : 'unloaded' }

bot.once('spawn', async () => {
  try {
    await sleep(2500)
    guard({ a: 'hello', hwid: 'tester-pc', v: '1.0.0', mods: [['minecraft', '1.21.1', 'Minecraft', ''], ['neoforge', '21.1.268', 'NeoForge', ''], ['oppencraft_guard', '1.0.0', 'Oppencraft Guard', 'guard.jar'], ['xaerominimap', '24.0', "Xaero's Minimap", 'xaero.jar']], packs: ['vanilla'], gamma: 0.5 })
    cmd('clear Tester'); cmd('effect clear Tester'); cmd('gamerule doMobSpawning false'); cmd('gamerule doDaylightCycle false'); cmd('time set day'); cmd('kill @e[type=!player]')
    cmd('fill -10 200 -10 60 200 90 minecraft:stone'); cmd('fill -10 201 -10 60 206 40 minecraft:air'); cmd('fill -10 201 41 60 206 90 minecraft:air'); cmd('gamemode survival Tester'); cmd('effect give Tester minecraft:resistance infinite 4 true')
    cmd('effect give Tester minecraft:saturation infinite 1 true')
    await sleep(1500)

    // ---------------- legit play
    await tp(5, 201, 5); await sleep(1500)
    await test('Legit: sprint-jumping around', null, async () => {
      bot.setControlState('sprint', true); bot.setControlState('forward', true); bot.setControlState('jump', true)
      for (let i = 0; i < 8; i++) { await bot.look(i * 0.7, 0, true); await sleep(700) }
      bot.clearControlStates(); await sleep(800)
    })
    await test('Legit: taking knockback from a zombie', null, async () => {
      await tp(20, 201, 20); await sleep(600)
      const z = await summon('minecraft:zombie', 20.5, 201, 23)
      for (let i = 0; i < 4; i++) { cmd('damage Tester 1 minecraft:mob_attack by @e[type=zombie,limit=1,sort=nearest]'); await sleep(1200) }
      cmd('kill @e[type=zombie]')
    })
    await test('Legit: sneaking around', null, async () => {
      await tp(20, 201, 30); bot.setControlState('sneak', true); bot.setControlState('forward', true); await sleep(3000); bot.clearControlStates(); await sleep(500)
    })
    await test('Legit: walking with a chest open is not checked when standing', null, async () => {
      cmd('setblock 21 201 40 minecraft:chest'); await tp(20, 201, 39); await sleep(500)
      await bot.openBlock(bot.blockAt(new Vec3(21, 201, 40))).catch(() => {}); await sleep(2500); bot.closeWindow(bot.currentWindow || { id: 1 })
    })
    const legitNames = ['Legit: sprint-jumping around', 'Legit: taking knockback from a zombie', 'Legit: sneaking around']

    // ---------------- strict movement cheats
    bot.physicsEnabled = false
    await tp(5, 201, 34)
    await test('Step hack (2 blocks up in one tick)', 'Step', async () => {
      cmd('fill 6 201 34 6 202 34 minecraft:stone'); await sleep(300)
      for (let i = 0; i < 3; i++) { await tp(5, 201, 34); await holdStill(5.5, 201, 34.5, 300); pos(5.68, 201, 34.5, true); await sleep(50); pos(6.4, 203, 34.5, true); await sleep(400) }
    })
    await tp(9, 201, 38)
    await test('Phase hack (walking through a wall)', 'Phase', async () => {
      cmd('fill 11 201 36 12 203 40 minecraft:stone'); await sleep(300)
      for (let r = 0; r < 3; r++) { await tp(9, 201, 38); await holdStill(9.5, 201, 38.5, 300); await walk(9.5, 201, 38.5, 0.2, 0, 20) }
    })
    await tp(2, 201, 46)
    await test('Jesus hack (walking on water)', 'Jesus', async () => {
      cmd('fill 0 199 44 9 199 54 minecraft:stone'); cmd('fill 1 200 45 8 200 53 minecraft:water'); await sleep(600)
      await tp(1, 201, 44); await holdStill(1.5, 201, 44.5, 300)
      await walk(1.5, 201, 44.5, 0.1, 0.1, 40); await walk(5.5, 201, 48.5, -0.05, 0.05, 30)
    })
    cmd('fill 1 200 45 8 200 53 minecraft:stone')
    await tp(5, 201, 5)
    await test('NoSlow hack (full speed while drawing a bow)', 'NoSlow', async () => {
      cmd('give Tester minecraft:bow'); cmd('give Tester minecraft:arrow 64'); await sleep(800)
      await bot.equip(bot.inventory.items().find(i => i.name === 'bow'), 'hand'); await holdStill(5.5, 201, 5.5, 300)
      bot.activateItem(); await sleep(100)
      await walk(5.5, 201, 5.5, 0, 0.21, 30)
      bot.deactivateItem()
    })
    await tp(5, 201, 5)
    await test('NoSlow hack (walking speed while sneaking)', 'NoSlow', async () => {
      await holdStill(5.5, 201, 5.5, 300); action(0); await sleep(100)
      await walk(5.5, 201, 5.5, 0, 0.21, 30); action(1)
    })
    await tp(10, 201, 10)
    await test('Anti-knockback (standing still while knocked back)', 'Velocity', async () => {
      const z = await summon('minecraft:zombie', 10.5, 201, 13)
      for (let i = 0; i < 4; i++) { cmd('damage Tester 1 minecraft:mob_attack by @e[type=zombie,limit=1,sort=nearest]'); await holdStill(10.5, 201, 10.5, 1300) }
      cmd('kill @e[type=zombie]')
    })
    await test('Bad packets (looking 150 degrees down)', 'BadPackets', async () => { for (let i = 0; i < 3; i++) { look(0, 150); await sleep(100) } })
    await tp(30, 201, 60)
    await test('Omni-sprint (sprinting backwards)', 'backwards', async () => {
      await holdStill(30.5, 201, 60.5, 300); look(0, 0); action(3); await sleep(100)
      await walk(30.5, 201, 60.5, 0, -0.3, 30); action(4)
    })
    await tp(5, 201, 5)
    await test('Scaffold (placing on the hidden side of a block)', 'Scaffold', async () => {
      cmd('give Tester minecraft:stone 64'); await sleep(800); await bot.equip(bot.inventory.items().find(i => i.name === 'stone'), 'hand')
      await holdStill(5.5, 201, 5.5, 300)
      for (let i = 0; i < 4; i++) { place(5 + i, 200, 8, 0); await sleep(300) }
    })
    await test('Scaffold (20 blocks placed in one second)', 'Scaffold', async () => {
      await holdStill(5.5, 201, 5.5, 200)
      for (let i = 0; i < 20; i++) { place(3 + (i % 5), 200, 3 + Math.floor(i / 5), 1); await sleep(45) }
      cmd('fill 2 201 2 9 201 9 minecraft:air')
    })
    await tp(40, 201, 40)
    await test('Inventory move (walking with a chest open)', 'InventoryMove', async () => {
      cmd('setblock 41 201 40 minecraft:chest'); await sleep(300); await holdStill(40.5, 201, 40.5, 300)
      place(41, 201, 40, 1); await sleep(400)
      await walk(40.5, 201, 40.5, 0, 0.25, 40)
    })
    await tp(45, 201, 20)
    await test('Boat fly', 'VehicleFly', async () => {
      const boat = await summon('minecraft:boat', 45.5, 201, 22.5)
      if (!boat) throw new Error('no boat')
      raw('use_entity', { target: boat.id, mouse: 0, hand: 0, sneaking: false }); await sleep(600)
      let y = 201
      for (let i = 0; i < 12; i++) { y += 0.3; raw('vehicle_move', { x: 45.5, y, z: 22.5, yaw: 0, pitch: 0 }); await sleep(50) }
      for (let i = 0; i < 40; i++) { raw('vehicle_move', { x: 45.5, y, z: 22.5, yaw: 0, pitch: 0 }); await sleep(50) }
      raw('steer_vehicle', { sideways: 0, forward: 0, jump: 0x2 }); cmd('kill @e[type=boat]'); await sleep(500)
    })
    await tp(50, 230, 50)
    await test('Elytra fly (hanging still in the air)', 'ElytraFly', async () => {
      cmd('item replace entity Tester armor.chest with minecraft:elytra'); await sleep(500)
      await tp(50, 230, 50); pos(50.5, 229.9, 50.5, false); await sleep(50); pos(50.5, 229.6, 50.5, false); await sleep(50)
      action(8); await sleep(50)
      for (let i = 0; i < 40; i++) { pos(50.5, 229.6, 50.5, false); await sleep(50) }
      cmd('item replace entity Tester armor.chest with minecraft:air')
    })
    await tp(5, 201, 20)
    await test('Auto-clicker (a hit every 500 ms exactly, 45 times)', 'AutoClicker', async () => {
      const pig = await summon('minecraft:pig', 5.5, 201, 22)
      await holdStill(5.5, 201, 20.5, 200)
      const t0 = Date.now()
      for (let i = 0; i < 45; i++) { while (Date.now() < t0 + i * 500) await sleep(1); attack(pig.id); pos(5.5, 201, 20.5, true) }
      cmd('kill @e[type=pig]')
    })

    // ---------------- protected area (-5,70) to (5,80) and combat
    bot.physicsEnabled = false
    await tp(0, 201, 75)
    if (!ONLY || ONLY.test('area|combat')) {
      cmd('op Tester'); await sleep(500)
      guard({ a: 'area_create', name: 'Test Spawn', x1: -5, z1: 70, x2: 5, z2: 80 }); await sleep(800)
      cmd('deop Tester'); await sleep(500)
      newLines()
      cmd('gamemode creative Tester'); await sleep(400)
      await holdStill(0.5, 201, 74.5, 300)
      dig(0, 0, 200, 76); await sleep(600)
      record('Area: non-op cannot break blocks inside', blockName(0, 200, 76) === 'stone', blockName(0, 200, 76))
      cmd('gamemode survival Tester')
      cmd('summon tnt 0 201 78 {fuse:1}'); cmd('summon tnt 7 201 78 {fuse:1}'); await holdStill(0.5, 201, 72.5, 2500)
      const inside = blockName(4, 200, 78), outside = blockName(7, 200, 78)
      record('Area: TNT does no damage inside (and normal damage outside)', inside === 'stone' && outside === 'air', `inside=${inside} outside=${outside}`)
      cmd('effect clear Tester'); cmd('effect give Tester minecraft:saturation infinite 1 true'); await sleep(300)
      const h0 = bot.health; cmd('damage Tester 5 minecraft:mob_attack'); await holdStill(0.5, 201, 72.5, 800)
      record('Area: players inside take no damage', bot.health === h0, `health ${h0} -> ${bot.health}`)
      cmd('effect give Tester minecraft:resistance infinite 4 true')
      // combat: hit a zombie outside, then try to walk in
      await tp(12, 201, 75); await holdStill(12.5, 201, 75.5, 400)
      const z = await summon('minecraft:zombie', 14.5, 201, 75.5)
      attack(z.id); await holdStill(12.5, 201, 75.5, 600)
      const bars = []; const onBar = m => bars.push(m.toString()); bot.on('actionBar', onBar)
      let bounced = 0; const onPos = () => bounced++; bot._client.on('position', onPos)
      let x = 12.5; for (let i = 0; i < 40; i++) { x -= 0.2; pos(x, 201, 75.5, true); await sleep(50) }
      await sleep(600); bot.removeListener('actionBar', onBar); bot._client.removeListener('position', onPos)
      record('Combat: cannot run into a protected area while in combat', bounced > 0 && bars.some(b => b.includes('cannot enter')), `pushed back ${bounced}x; ${[...new Set(bars)].join(' | ')}`)
      cmd('kill @e[type=zombie]')
    }

    // ---------------- vanish (needs a second player to look)
    if (!ONLY || ONLY.test('vanish')) {
      const watcher = makeBot('Watcher')
      await new Promise(r => watcher.once('spawn', r)); await sleep(1500)
      const msgs = []; watcher.on('messagestr', m => msgs.push(m))
      cmd('op Tester'); await sleep(500)
      bot.chat('/vanish'); await sleep(1500)
      record('Vanish: hidden from the Tab list', !watcher.players['Tester'], Object.keys(watcher.players).join(','))
      record('Vanish: fake "left the game" message', msgs.some(m => m.includes('Tester left the game')), msgs.join(' | '))
      bot.chat('/vanish'); await sleep(1500)
      record('Vanish: back in Tab with "joined" message', !!watcher.players['Tester'] && msgs.some(m => m.includes('Tester joined the game')), msgs.join(' | '))
      cmd('deop Tester'); watcher.quit(); await sleep(500)
    }

    // ---------------- auto-kick when sure
    if (!ONLY || ONLY.test('kick')) {
      cmd('anticheat reset Tester')
      const conf = DIR + '/config/oppencraft-anticheat.toml'
      fs.writeFileSync(conf, fs.readFileSync(conf, 'utf8').replace(/kickViolationLevel = [0-9.]+/, 'kickViolationLevel = 20.0')); await sleep(3000)
      await tp(5, 201, 5)
      for (let r = 0; r < 12 && !kickedWith; r++) { await tp(5, 201, 5); let y = 201; for (let i = 0; i < 25; i++) { y += 0.3; pos(5.5, y, 5.5, false); await sleep(50) } }
      await sleep(1500)
      record('Auto-kick when sure (repeated flying)', !!kickedWith && kickedWith.includes('Kicked by the anticheat'), kickedWith || 'not kicked')
      fs.writeFileSync(conf, fs.readFileSync(conf, 'utf8').replace(/kickViolationLevel = [0-9.]+/, 'kickViolationLevel = 1000.0'))
    }

    // ---------------- combat logging (rejoin afterwards to look)
    if (!ONLY || ONLY.test('combat log')) {
      if (kickedWith) { bot = makeBot('Tester'); raw = hookWrites(bot); await new Promise(r => bot.once('spawn', r)); await sleep(2000); kickedWith = null }
      bot.physicsEnabled = true
      await tp(20, 201, 60); await sleep(800)
      const z = await summon('minecraft:zombie', 22.5, 201, 60.5)
      bot.attack(bot.entities[z.id]); await sleep(800)
      newLines(); bot.quit(); await sleep(2500)
      const lines = newLines().join('\n')
      record('Combat logging: logging out in combat kills you', lines.includes('logged out during combat'), lines.split('\n').filter(l => l.includes('combat') || l.includes('died')).join(' | ').slice(0, 200))
    }

    console.log('\n===== RESULTS =====')
    for (const r of results) console.log(r[1].padEnd(5), r[0].padEnd(66), r[2])
    fs.writeFileSync('/root/bot/strict-results.json', JSON.stringify(results, null, 1))
    process.exit(0)
  } catch (e) { console.log('FAIL', e.stack); process.exit(1) }
})
