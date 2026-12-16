// Cheating test bot for the Oppencraft anticheat. Talks to a local test server (port 25566),
// runs each cheat, and prints which anticheat warnings the server logged for it.
const mineflayer = require('mineflayer'); const { Vec3 } = require('vec3'); const fs = require('fs')
const DIR = '/root/actest'
const cmd = c => fs.appendFileSync(DIR + '/in', c + '\n')
const sleep = ms => new Promise(r => setTimeout(r, ms))
let logPos = fs.statSync(DIR + '/server.log').size
function newAlerts() {
  const buf = fs.readFileSync(DIR + '/server.log'); const s = buf.slice(logPos).toString(); logPos = buf.length
  return s.split('\n').filter(l => l.includes('[Anticheat]') && !l.includes('Anti x-ray')).map(l => l.replace(/^.*\[Anticheat\] /, ''))
}
const results = []
const ONLY = process.env.ONLY ? new RegExp(process.env.ONLY, 'i') : null
async function test(name, expect, fn) {
  if (ONLY && !ONLY.test(name)) return
  newAlerts(); cmd('anticheat reset Tester'); await sleep(400)
  try { await fn() } catch (e) { console.log('  error', e.message) }
  await sleep(1500)
  const a = newAlerts()
  const hit = expect ? a.some(l => l.includes(expect)) : a.length === 0
  results.push([name, hit ? 'PASS' : 'FAIL', a.slice(0, 3).join(' | ') || '(no warnings)'])
  console.log(`${hit ? 'PASS' : 'FAIL'}  ${name}\n      ${a.slice(0, 4).join('\n      ') || '(no warnings)'}`)
}
const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25566, username: 'Tester', auth: 'offline', version: '1.21.1' })
bot.on('kicked', r => { console.log('KICKED', JSON.stringify(r)); process.exit(1) })
bot.on('error', e => { console.log('ERR', e.message) })
let seq = 100
// While physics is off we are the only one sending movement: drop mineflayer's own movement packets.
const rawWrite = bot._client.write.bind(bot._client)
bot._client.write = (name, data) => {
  if (!bot.physicsEnabled && ['position', 'position_look', 'look', 'flying'].includes(name)) return
  rawWrite(name, data)
}
const pos = (x, y, z, g) => { bot.entity.position.set(x, y, z); rawWrite('position', { x, y, z, onGround: g }) }
const look = (yaw, pitch) => rawWrite('look', { yaw, pitch, onGround: true })
const attack = (id, swing = true) => { bot._client.write('use_entity', { target: id, mouse: 1, sneaking: false }); if (swing) bot._client.write('arm_animation', { hand: 0 }) }
const dig = (status, x, y, z) => bot._client.write('block_dig', { status, location: { x, y, z }, face: 1, sequence: seq++ })
async function tp(x, y, z) { cmd(`tp Tester ${x} ${y} ${z} 0 0`); await sleep(1200) }
async function summon(type, x, y, z) {
  cmd(`summon ${type} ${x} ${y} ${z} {NoAI:1b,Silent:1b,Health:200f,Attributes:[{id:"minecraft:generic.max_health",base:200}]}`); await sleep(700)
  return Object.values(bot.entities).filter(e => e.name === type.replace('minecraft:', '') && e.position.distanceTo(new Vec3(x, y, z)) < 1)[0]
}
async function holdStill(x, y, z, ms) { const end = Date.now() + ms; while (Date.now() < end) { pos(x, y, z, true); await sleep(50) } }

bot.once('spawn', async () => {
  try {
    await sleep(3000)
    cmd('clear Tester'); cmd('effect clear Tester'); cmd('gamerule doMobSpawning false'); cmd('gamerule doDaylightCycle false'); cmd('time set day'); cmd('kill @e[type=!player]')
    cmd('fill -10 200 -10 60 200 60 minecraft:stone'); cmd('gamemode survival Tester'); cmd('effect give Tester minecraft:resistance infinite 4 true')
    await sleep(1500)

    // ---------------- legit play: must give no warnings
    await tp(5, 201, 5); await sleep(1500)
    await test('Legit: sprint-jumping around', null, async () => {
      bot.setControlState('sprint', true); bot.setControlState('forward', true); bot.setControlState('jump', true)
      for (let i = 0; i < 8; i++) { await bot.look(i * 0.7, 0, true); await sleep(700) }
      bot.clearControlStates(); await sleep(800)
    })
    await test('Legit: falling 15 blocks', null, async () => { await tp(20, 216, 20); await sleep(3500) })
    await test('Legit: hitting a zombie next to you', null, async () => {
      await tp(10, 201, 10); const z = await summon('minecraft:zombie', 10.5, 201, 12)
      await bot.lookAt(z.position.offset(0, 1.5, 0), true); await sleep(200)
      for (let i = 0; i < 3; i++) { bot.attack(z); await sleep(700) }
      cmd('kill @e[type=zombie]')
    })

    // ---------------- cheats
    bot.physicsEnabled = false
    await tp(5, 201, 30)
    await test('Speed hack (1 block per tick)', 'Speed', async () => {
      for (let i = 0; i < 60; i++) { pos(5 + i * 0.9, 201, 30, true); await sleep(50) }
    })
    await tp(5, 201, 30)
    await test('Fly hack (rise then hover)', 'Fly', async () => {
      let y = 201; for (let i = 0; i < 10; i++) { y += 0.3; pos(5, y, 30, false); await sleep(50) }
      for (let i = 0; i < 50; i++) { pos(5, y, 30, false); await sleep(50) }
    })
    await tp(30, 230, 30)
    await test('NoFall hack (claims ground while falling)', 'NoFall', async () => {
      let y = 230; while (y > 202) { y -= 0.9; pos(30, y, 30, true); await sleep(50) }
      pos(30, 201, 30, true); await holdStill(30, 201, 30, 500)
    })
    await tp(5, 201, 5)
    await test('Timer hack (game at double speed)', 'Timer', async () => {
      const end = Date.now() + 7000; while (Date.now() < end) { pos(5, 201, 5, true); await sleep(22) }
    })
    await holdStill(5, 201, 5, 500)
    await test('Reach hack (hit from 5.5 blocks)', 'Reach', async () => {
      const z = await summon('minecraft:zombie', 5.5, 201, 11); look(0, 0); await sleep(100)
      for (let i = 0; i < 4; i++) { attack(z.id); await sleep(600) }
    })
    cmd('kill @e[type=!player]')
    await test('Killaura (3 targets in one tick)', 'Killaura', async () => {
      const a = await summon('minecraft:pig', 6.5, 201, 7); const b = await summon('minecraft:pig', 3.5, 201, 5.5); const c = await summon('minecraft:pig', 5.5, 201, 3)
      for (let r = 0; r < 4; r++) { attack(a.id); attack(b.id); attack(c.id); await sleep(150) }
    })
    cmd('kill @e[type=!player]')
    await test('Killaura (hits without swinging)', 'without swinging', async () => {
      const a = await summon('minecraft:pig', 5.5, 201, 7.5); look(0, 0)
      for (let r = 0; r < 7; r++) { attack(a.id, false); await sleep(600) }
    })
    cmd('kill @e[type=!player]')
    await test('Killaura (hitting behind you)', 'degrees', async () => {
      const a = await summon('minecraft:pig', 5.5, 201, 2.5); look(0, 0)   // yaw 0 = looking +z, pig is at -z
      for (let r = 0; r < 6; r++) { attack(a.id); await sleep(600) }
    })
    cmd('kill @e[type=!player]')
    await test('Killaura (hitting through a wall)', 'through a wall', async () => {
      cmd('fill 3 201 7 8 203 7 minecraft:stone'); await sleep(300)
      const a = await summon('minecraft:pig', 5.5, 201, 8.5); look(0, 0)
      for (let r = 0; r < 6; r++) { attack(a.id); await sleep(600) }
      cmd('fill 3 201 7 8 203 7 minecraft:air')
    })
    cmd('kill @e[type=!player]')
    await test('Fast break (stone by hand in 2 ticks)', 'FastBreak', async () => {
      for (let i = 0; i < 6; i++) { cmd(`setblock 5 201 6 minecraft:stone`); await sleep(150); dig(0, 5, 201, 6); await sleep(100); dig(2, 5, 201, 6); await sleep(300) }
    })
    await test('Nuker (6 blocks at once)', 'Nuker', async () => {
      for (let r = 0; r < 6; r++) { for (let i = 0; i < 6; i++) dig(0, 3 + i, 200, 3); await sleep(300) }
    })
    await test('Block reach (mining 10 blocks away)', 'Reach', async () => {
      for (let i = 0; i < 6; i++) { dig(0, 5, 200, 16); await sleep(300) }
    })
    await test('Chest stealer (80 clicks in a second)', 'Inventory', async () => {
      for (let i = 0; i < 80; i++) { rawWrite('window_click', { windowId: 0, stateId: 0, slot: 9 + (i % 27), mouseButton: 0, mode: 1, changedSlots: [], cursorItem: { itemCount: 0 } }); await sleep(10) }
    })

    // ---------------- anti x-ray (chunks far away, loaded fresh when we arrive)
    if (!ONLY || ONLY.test('x-ray')) {
    cmd('forceload add 192 192 208 208'); await sleep(1500)
    cmd('fill 194 -42 194 206 -30 206 minecraft:deepslate'); cmd('setblock 200 -36 200 minecraft:diamond_ore')
    cmd('setblock 200 -38 200 minecraft:chest'); cmd('fill 196 -34 196 197 -33 197 minecraft:air'); cmd('setblock 196 -35 196 minecraft:diamond_ore')
    await sleep(1500); cmd('forceload remove all'); await sleep(500)
    await tp(200, 210, 200); await holdStill(200, 210, 200, 3000)
    const name = (x, y, z) => { const b = bot.blockAt(new Vec3(x, y, z)); return b ? b.name : 'unloaded' }
    const buriedOre = name(200, -36, 200), chestFar = name(200, -38, 200), openOre = name(196, -35, 196)
    console.log(`x-ray view from 240 blocks above: buried ore = ${buriedOre}, buried chest = ${chestFar}, ore next to a cave = ${openOre}`)
    results.push(['X-ray: buried diamond ore hidden', buriedOre !== 'diamond_ore' ? 'PASS' : 'FAIL', buriedOre])
    results.push(['X-ray: buried chest hidden from far away', chestFar !== 'chest' ? 'PASS' : 'FAIL', chestFar])
    results.push(['X-ray: ore next to a cave still shows', openOre === 'diamond_ore' ? 'PASS' : 'FAIL', openOre])
    cmd('setblock 200 -35 200 minecraft:air'); await holdStill(200, 210, 200, 1500)
    const opened = name(200, -36, 200)
    results.push(['X-ray: ore appears when dug next to', opened === 'diamond_ore' ? 'PASS' : 'FAIL', opened])
    await tp(200, -28, 200); await holdStill(200, -28, 200, 2000)
    const chestNear = name(200, -38, 200)
    results.push(['X-ray: chest appears when close (10 blocks)', chestNear === 'chest' ? 'PASS' : 'FAIL', chestNear])
    }

    // ---------------- bots
    bot.physicsEnabled = true
    await tp(5, 201, 30); await sleep(1500)
    cmd('give Tester minecraft:netherite_pickaxe'); cmd('effect give Tester minecraft:haste infinite 30 true')
    await sleep(1000); await bot.equip(bot.inventory.items().find(i => i.name === 'netherite_pickaxe'), 'hand')
    await test('Cobblestone generator: same block 45 times, standing still (must NOT warn)', null, async () => {
      for (let i = 0; i < 45; i++) { cmd('setblock 5 201 32 minecraft:cobblestone'); await sleep(250); try { await bot.dig(bot.blockAt(new Vec3(5, 201, 32)), true) } catch (e) {} }
    })
    bot.physicsEnabled = true
    await test('Mining bot (tunnels 22 blocks, aims at exact centres)', 'mining bot', async () => {
      cmd('fill 5 201 31 5 202 60 minecraft:stone'); await sleep(800)
      for (let z = 31; z < 54; z++) {
        for (const y of [202, 201]) { try { const b = bot.blockAt(new Vec3(5, y, z)); await bot.lookAt(b.position.offset(0.5, 0.5, 0.5), true); await sleep(120); await bot.dig(b, 'ignore') } catch (e) {} }
        bot.setControlState('forward', true); await sleep(250); bot.clearControlStates()
      }
    })

    console.log('\n===== RESULTS =====')
    for (const r of results) console.log(r[1].padEnd(5), r[0].padEnd(60), r[2])
    fs.writeFileSync('/root/bot/results.json', JSON.stringify(results, null, 1))
    process.exit(0)
  } catch (e) { console.log('FAIL', e.stack); process.exit(1) }
})
