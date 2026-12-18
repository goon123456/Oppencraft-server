const mineflayer = require('mineflayer'); const { Vec3 } = require('vec3'); const fs = require('fs')
const cmd = c => fs.appendFileSync('/root/loot/server2/in', c + '\n')
const sleep = ms => new Promise(r => setTimeout(r, ms))
const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25565, username: 'Tester', auth: 'offline', version: '1.21.1' })
const CH=["web_server_json_update","web_server_nbt_update","send_data_from_client","send_data_from_server","add_stage","remove_stage","sync_stages","first_click","toast","reload_startup_scripts","display_server_errors","display_client_errors","sync_server_data","set_active_post_shader"].map(c=>'kubejs:'+c).join('\0')
bot._client.on('state', st => { if (st === 'configuration') { try { bot._client.write('custom_payload', { channel: 'minecraft:register', data: Buffer.from(CH) }); console.log('registered channels') } catch (e) { console.log('reg err', e.message) } } })
bot.on('kicked', r => { console.log('KICKED', JSON.stringify(r)); process.exit(1) })
bot.on('error', e => { console.log('ERR', e.message); process.exit(1) })
bot.on('actionBar', m => console.log('ACTIONBAR:', m.toString()))
const items = w => w.containerItems().map(i => `${i.count}x ${i.name}`).join(', ') || '(empty)'
bot.once('spawn', async () => {
  try {
    await sleep(2000); cmd('gamemode survival Tester'); cmd('tp Tester 0.5 -60 0.5'); await sleep(1500)
    cmd('setblock 1 -60 0 minecraft:chest'); cmd('setblock -1 -60 0 minecraft:chest'); cmd('ruinloot set house 1 -60 0'); await sleep(1500)
    const pos = new Vec3(1, -60, 0)
    let w = await bot.openContainer(bot.blockAt(pos)); console.log('OPEN 1 title:', JSON.stringify(w.title), '| items:', items(w))
    await sleep(3500); w.close(); await sleep(1500)
    w = await bot.openContainer(bot.blockAt(pos)); console.log('OPEN 2 title:', JSON.stringify(w.title), '| items:', items(w)); w.close(); await sleep(800)
    cmd('data modify block 1 -60 0 NeoForgeData.opNext set value 1.0d'); await sleep(800)
    w = await bot.openContainer(bot.blockAt(pos)); console.log('OPEN 3 (timer expired) title:', JSON.stringify(w.title), '| items:', items(w)); w.close(); await sleep(800)
    console.log('DIG loot chest...'); try { await bot.dig(bot.blockAt(pos), true) } catch (e) { console.log('dig err', e.message) }
    await sleep(2000); console.log('after dig, loot chest block =', bot.blockAt(pos).name)
    const p2 = new Vec3(-1, -60, 0); try { await bot.dig(bot.blockAt(p2), true) } catch (e) { console.log('dig err', e.message) }
    await sleep(2000); console.log('after dig, normal chest block =', bot.blockAt(p2).name)
    w = await bot.openContainer(bot.blockAt(pos)); console.log('OPEN 4 after dig attempt:', JSON.stringify(w.title), '| items:', items(w)); w.close()
    await sleep(500); process.exit(0)
  } catch (e) { console.log('FAIL', e.stack); process.exit(1) }
})
