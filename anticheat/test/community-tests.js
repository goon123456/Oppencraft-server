// Tests for the big-server tools: /report, staff chat, chat filter + auto-mute, block log (/inspect, /lookup),
// packet-flood guard, accounts-per-IP limit, lockdown (manual + automatic) and the panel's Reports/Lag data.
// Test server on port 25566 with -Doppencraft.guardOptional=true, op "Dev", maxAccountsPerIp = 3,
// newPlayersPerMinuteBeforeLockdown = 6.
const mineflayer = require('mineflayer'); const { Vec3 } = require('vec3'); const fs = require('fs')
const DIR = '/root/actest'
const cmd = c => fs.appendFileSync(DIR + '/in', c + '\n')
const sleep = ms => new Promise(r => setTimeout(r, ms))
const results = []
const R = Math.floor(Math.random() * 900 + 100)   // fresh chat names each run (mutes last 5+ minutes)
function record(name, ok, info) { results.push([name, ok ? 'PASS' : 'FAIL', info]); console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}\n      ${String(info).slice(0, 200)}`) }
const acLog = () => { try { return fs.readFileSync(DIR + '/logs/oppencraft-anticheat.log', 'utf8') } catch (e) { return '' } }
let acLogStart = acLog().length
const acNew = () => acLog().slice(acLogStart)
// what the server actually broadcast (bots show the signed original text, real games show the server's version)
const logStart = fs.statSync(DIR + '/server.log').size
const chatLines = who => fs.readFileSync(DIR + '/server.log').slice(logStart).toString().split('\n').filter(l => l.includes('<' + who + '>')).map(l => l.replace(/^.*<\w+> /, ''))
const cfg = (k, v) => { const f = DIR + '/config/oppencraft-anticheat.toml'; fs.writeFileSync(f, fs.readFileSync(f, 'utf8').replace(new RegExp('(' + k + ' = )\\d+'), '$1' + v)) }

function makeBot(name) {
  const b = mineflayer.createBot({ host: '127.0.0.1', port: 25566, username: name, auth: 'offline', version: '1.21.1' })
  b._client.on('state', s => { if (s === 'configuration') b._client.write('custom_payload', { channel: 'minecraft:register', data: Buffer.from('oppencraft_guard:c2s\0oppencraft_guard:s2c') }) })
  b.on('error', e => {})
  b.msgs = []; b.on('messagestr', m => b.msgs.push(m))
  b.kick = null; b.on('kicked', r => { b.kick = JSON.stringify(r) })
  return b
}
const spawned = b => new Promise((res) => { b.once('spawn', () => res(true)); b.once('end', () => res(false)); setTimeout(() => res(false), 15000) })
const ended = b => new Promise((res) => { b.once('end', () => res(true)); setTimeout(() => res(false), 8000) })
function guard(b, obj) {
  const s = Buffer.from(JSON.stringify(obj)); const len = []; let n = s.length
  do { let x = n & 0x7f; n >>>= 7; if (n) x |= 0x80; len.push(x) } while (n)
  b._client.write('custom_payload', { channel: 'oppencraft_guard:c2s', data: Buffer.concat([Buffer.from(len), s]) })
}
async function joinTry(name) {
  const b = makeBot(name); const ok = await spawned(b)
  const why = b.kick || ''
  if (ok) { b.quit(); await sleep(600) }
  return [ok, why]
}

;(async () => {
  cfg('newPlayersPerMinuteBeforeLockdown', 0); await sleep(3000)
  const dev = makeBot('Dev'); await spawned(dev)
  const tester = makeBot('Tester'); await spawned(tester)
  await sleep(1500)
  cmd('gamemode creative Tester'); cmd('gamemode survival Dev'); cmd('fill -5 200 -5 15 200 15 minecraft:stone'); cmd('fill -5 201 -5 15 206 15 minecraft:air')
  cmd('tp Tester 2 201 2'); cmd('tp Dev 6 201 2'); await sleep(1500)

  // ---------- /report
  dev.msgs = []; tester.chat('/report Dev he is flying around my base'); await sleep(1200)
  record('/report reaches staff in game', dev.msgs.some(m => m.includes('[Report] Tester reported Dev')), dev.msgs.join(' | '))
  record('/report is thanked and sent to Discord/log', tester.msgs.some(m => m.includes('your report about Dev')) && acNew().includes('Report: Dev'), tester.msgs.slice(-1))
  tester.msgs = []; tester.chat('/report Dev again'); await sleep(800)
  record('/report cooldown', tester.msgs.some(m => m.includes('wait')), tester.msgs.join(' | '))

  // ---------- staff chat and ops-only commands
  dev.msgs = []; tester.msgs = []; dev.chat('/sc secret staff talk'); await sleep(800)
  record('Staff chat: staff see it, players do not', dev.msgs.some(m => m.includes('[Staff] Dev: secret staff talk')) && !tester.msgs.some(m => m.includes('secret')), dev.msgs.join(' | '))
  tester.msgs = []; tester.chat('/inspect'); tester.chat('/lookup Dev'); tester.chat('/sc hi'); tester.chat('/lockdown on'); await sleep(1000)
  record('/inspect, /lookup, /sc, /lockdown are ops only', tester.msgs.filter(m => /Unknown or incomplete command|Unknown command/.test(m)).length >= 4, tester.msgs.join(' | '))

  // ---------- chat filter (one fresh bot per rule so strikes do not mix)
  async function chatBot(name, fn) { const b = makeBot(name); if (!await spawned(b)) { console.log(name, 'could not join', b.kick); return [b, []] } await sleep(800); dev.msgs = []; await fn(b); await sleep(1000); const seen = dev.msgs.slice(); b.quit(); await sleep(800); return [b, seen] }
  let [b, seen] = await chatBot('ChatA' + R, async b => { for (let i = 1; i <= 7; i++) { b.chat('message number ' + i); await sleep(60) } })
  record('Chat: spam limited (max 4 per 5 s)', chatLines('ChatA' + R).filter(m => m.includes('message number')).length === 4, chatLines('ChatA' + R).join(' | '))
  ;[b, seen] = await chatBot('ChatB' + R, async b => { b.chat('join my server at discord.gg/abcdef'); await sleep(300); b.chat('check www.example.com now') })
  record('Chat: links and invites blocked', !seen.some(m => m.includes('discord.gg') || m.includes('example')), b.msgs.filter(m => m.includes('Links')).join(' | '))
  ;[b, seen] = await chatBot('ChatC' + R, async b => { b.chat('you are a f4gg0t lol'); await sleep(300); b.chat('ok sorry, good game') })
  record('Chat: filtered word blocked (with 4/0 tricks), normal chat fine', !seen.some(m => m.includes('lol')) && seen.some(m => m.includes('good game')), seen.join(' | '))
  ;[b, seen] = await chatBot('ChatD' + R, async b => { b.chat('WHY IS EVERYONE SHOUTING HERE'); await sleep(300); b.chat('same thing twice'); await sleep(1300); b.chat('same thing twice') })
  record('Chat: CAPS made lower case, repeats blocked', chatLines('ChatD' + R).includes('why is everyone shouting here') && chatLines('ChatD' + R).filter(m => m === 'same thing twice').length === 1, chatLines('ChatD' + R).join(' | '))
  ;[b, seen] = await chatBot('ChatE' + R, async b => { for (const s of ['a discord.gg/x', 'b discord.gg/y', 'c discord.gg/z']) { b.chat(s); await sleep(1300) } b.chat('can I talk now?'); await sleep(300); b.chat('/msg Dev hello there') })
  record('Chat: 3 strikes = auto-mute (chat and /msg)', b.msgs.some(m => m.includes('muted for 5 minutes')) && !seen.some(m => m.includes('can I talk') || m.includes('hello there')) && acNew().includes('Auto-mute: ChatE' + R), b.msgs.filter(m => m.includes('muted')).join(' | '))

  // ---------- block log
  cmd('give Tester minecraft:oak_planks 10'); cmd('give Tester minecraft:dirt 20'); cmd('setblock 2 201 5 minecraft:chest'); cmd('setblock 4 201 2 minecraft:stone'); await sleep(1200)
  try {
    await tester.equip(tester.inventory.items().find(i => i.name === 'oak_planks'), 'hand')
    await tester.placeBlock(tester.blockAt(new Vec3(3, 200, 3)), new Vec3(0, 1, 0)); await sleep(400)
    await tester.dig(tester.blockAt(new Vec3(4, 201, 2))); await sleep(400)
    const chest = await tester.openContainer(tester.blockAt(new Vec3(2, 201, 5))); await sleep(400)
    await chest.deposit(tester.registry.itemsByName.dirt.id, null, 7); await sleep(400); chest.close(); await sleep(1200)
  } catch (e) { console.log('blocklog setup', e.message) }
  dev.msgs = []; dev.chat('/inspect'); await sleep(800)
  dev._client.write('block_dig', { status: 0, location: { x: 3, y: 201, z: 3 }, face: 1, sequence: 900 }); await sleep(1500)
  record('/inspect: who placed a block', dev.msgs.some(m => m.includes('Tester placed Oak planks')), dev.msgs.slice(-3).join(' | '))
  record('/inspect: block is not broken while inspecting', dev.blockAt(new Vec3(3, 201, 3))?.name === 'oak_planks', dev.blockAt(new Vec3(3, 201, 3))?.name)
  dev.msgs = []; dev._client.write('block_dig', { status: 0, location: { x: 4, y: 201, z: 2 }, face: 1, sequence: 901 }); await sleep(1500)
  record('/inspect: who broke a block', dev.msgs.some(m => m.includes('Tester broke Stone')), dev.msgs.slice(-2).join(' | '))
  dev.msgs = []; await dev.activateBlock(dev.blockAt(new Vec3(2, 201, 5))).catch(() => {}); await sleep(1500)
  record('/inspect: who put items in a chest', dev.msgs.some(m => m.includes('Tester put in 7 Dirt')), dev.msgs.slice(-2).join(' | '))
  dev.chat('/inspect'); dev.msgs = []; dev.chat('/lookup Tester 1'); await sleep(1500)
  record('/lookup <player>: summary of what they did', dev.msgs.some(m => m.includes('Tester, last 1 h')) && dev.msgs.some(m => m.includes('placed Oak planks')), dev.msgs.slice(0, 4).join(' | '))

  // ---------- panel data (Reports + Lag pages)
  let panel = null
  dev._client.on('custom_payload', p => { if (p.channel !== 'oppencraft_guard:s2c') return; let i = 0; while (p.data[i] & 0x80) i++; try { const o = JSON.parse(p.data.slice(i + 1).toString()); if (o.t === 'panel') panel = o } catch (e) {} })
  guard(dev, { a: 'hello', hwid: 'dev-computer-0001', v: '1.1.2', mods: [], packs: [], gamma: 0.5 }); guard(dev, { a: 'refresh' }); await sleep(1500)
  record('Panel: Reports page has the report', panel && panel.reports.some(r => r.target === 'Dev' && r.open) && panel.openReports >= 1, panel ? panel.openReports + ' open' : 'no panel')
  record('Panel: Lag page has TPS and top chunks', panel && panel.lag && panel.lag.tps > 0 && Array.isArray(panel.lag.machines), panel ? JSON.stringify(panel.lag).slice(0, 150) : 'no panel')
  if (panel) { const id = panel.reports.find(r => r.target === 'Dev').id; guard(dev, { a: 'report_close', id }); await sleep(800); guard(dev, { a: 'refresh' }); await sleep(1000)
    record('Panel: "Done" closes a report', panel.reports.find(r => r.id === id).open === false, 'closed by ' + panel.reports.find(r => r.id === id).handledBy) }

  // ---------- packet flood
  const fl = makeBot('Flooder'); await spawned(fl); await sleep(800)
  for (let i = 0; i < 3000; i++) fl._client.write('arm_animation', { hand: 0 })
  const gone = await ended(fl)
  await sleep(500)
  record('Packet flood: crash/lag client cut off', gone && acNew().includes('Packet flood: Flooder'), fl.kick || 'disconnected')

  // ---------- accounts per IP (Tester + 2 more allowed, Dev is staff and not counted)
  const a1 = makeBot('IpOne'); await spawned(a1); const a2 = makeBot('IpTwo'); await spawned(a2)
  const [ok3, why3] = await joinTry('IpThree')
  record('Join: 4th account from one IP refused', !ok3 && why3.includes('Too many players from your internet'), why3)
  a1.quit(); a2.quit(); await sleep(1500)

  // ---------- manual lockdown
  dev.chat('/lockdown on'); await sleep(800)
  const fresh = 'Fresh' + Math.floor(Math.random() * 1e6)
  const [okF, whyF] = await joinTry(fresh)
  const [okK] = await joinTry('IpOne')
  record('Lockdown: brand-new players refused, known players still join', !okF && whyF.includes('lockdown') && okK, whyF)
  dev.chat('/lockdown off'); await sleep(800)
  const [okF2] = await joinTry(fresh)
  record('Lockdown off: new players join again', okF2, '')

  // ---------- automatic lockdown on a bot raid
  cfg('newPlayersPerMinuteBeforeLockdown', 6); await sleep(3000)
  let refused = null
  for (let i = 0; i < 9 && !refused; i++) { const [ok, why] = await joinTry('Raid' + Math.floor(Math.random() * 1e6)); if (!ok) refused = why }
  record('Bot raid: automatic lockdown after a burst of new accounts', refused && refused.includes('lockdown') && acNew().includes('Lockdown on'), refused)
  dev.chat('/lockdown off'); await sleep(800)
  cfg('newPlayersPerMinuteBeforeLockdown', 6)

  console.log('\n===== RESULTS =====')
  for (const [n, r, i] of results) console.log(`${r}  ${n.padEnd(64)} ${String(i).slice(0, 70)}`)
  fs.writeFileSync('/root/bot/community-results.json', JSON.stringify(results, null, 1))
  process.exit(0)
})()
