const OP_REFILL_HOURS = 3
const OP_REFILL_MS = OP_REFILL_HOURS * 60 * 60 * 1000
const OP_TIER_NAMES = {
  house: 'Household Stash', apartment: 'Apartment Stash', shop: 'Shop Shelves', school: 'School Cupboard', hospital: 'Medical Cabinet', farm: 'Farm Store', resort: 'Resort Storage', gas_station: 'Station Supplies', factory: 'Factory Crate',
  radio_tower: 'Radio Equipment', barracks: 'Army Locker', bunker: 'Bunker Stockpile', bunker_hot: 'Sealed Bunker Stockpile'
}

function opLootTier(block) {
  if (!block) return null
  const be = block.entity
  if (!be) return null
  const pd = be.persistentData
  if (!pd || !pd.contains('opLoot')) return null
  return String(pd.getString('opLoot'))
}

function opFormatLeft(ms) {
  let s = Math.max(0, Math.ceil(ms / 1000))
  const h = Math.floor(s / 3600); s -= h * 3600
  const m = Math.floor(s / 60); s -= m * 60
  if (h > 0) return `${h}h ${m < 10 ? '0' : ''}${m}m`
  return `${m}m ${s < 10 ? '0' : ''}${s}s`
}

function opRefresh(block, force) {
  const tier = opLootTier(block)
  if (!tier) return 0
  const now = Date.now()
  let next = block.entity.persistentData.getDouble('opNext')
  if (force || now >= next) {
    next = now + OP_REFILL_MS
    block.entity.persistentData.putDouble('opNext', next)
    block.mergeEntityData({ Items: [], LootTable: `oppencraft:ruins/${tier}` })
  }
  const name = OP_TIER_NAMES[tier] || 'Supplies'
  block.mergeEntityData({ CustomName: JSON.stringify({ text: `${name} - refills in ${opFormatLeft(next - now)}` }) })
  return next
}

BlockEvents.rightClicked(event => {
  if (event.hand != 'MAIN_HAND') return
  const block = event.block
  if (!opLootTier(block)) return
  const next = opRefresh(block, false)
  const player = event.player
  if (player) player.persistentData.putDouble('opLootNext', next)
})

PlayerEvents.tick(event => {
  const player = event.player
  if (player.tickCount % 20 != 0) return
  const pd = player.persistentData
  if (!pd.contains('opLootNext')) return
  if (player.containerMenu == player.inventoryMenu) { pd.remove('opLootNext'); return }
  const left = pd.getDouble('opLootNext') - Date.now()
  player.setStatusMessage(Text.gray('Loot refills in ').append(Text.yellow(left > 0 ? opFormatLeft(left) : 'a moment')))
})

BlockEvents.broken(event => {
  if (!opLootTier(event.block)) return
  const player = event.player
  if (player && player.creative && player.hasPermissions(2)) return
  if (player) player.setStatusMessage(Text.red('This container cannot be broken.'))
  event.cancel()
})

LevelEvents.afterExplosion(event => {
  const keep = []
  event.affectedBlocks.forEach(b => { if (opLootTier(b)) keep.push(b) })
  keep.forEach(b => event.removeAffectedBlock(b))
})

ServerEvents.commandRegistry(event => {
  const Commands = event.commands
  const Arguments = event.arguments

  const target = (ctx, hasPos) => {
    if (hasPos) return ctx.source.level.getBlock(Arguments.BLOCK_POS.getResult(ctx, 'pos'))
    const player = ctx.source.player
    if (!player) return null
    const hit = player.rayTrace(6)
    return hit ? hit.block : null
  }
  const say = (ctx, text) => { ctx.source.sendSystemMessage(Text.of(text)); return 1 }

  const doSet = (ctx, hasPos) => {
    const tier = Arguments.WORD.getResult(ctx, 'tier')
    if (!OP_TIER_NAMES[tier]) return say(ctx, `Unknown tier "${tier}". Use one of: ${Object.keys(OP_TIER_NAMES).join(', ')}`)
    const block = target(ctx, hasPos)
    if (!block || !block.entity || !block.inventory) return say(ctx, 'That is not a container (use a chest or a barrel).')
    block.entity.persistentData.putString('opLoot', tier)
    block.entity.persistentData.putDouble('opNext', 0)
    opRefresh(block, true)
    return say(ctx, `Loot container set: ${tier} at ${block.x} ${block.y} ${block.z}`)
  }
  const doRemove = (ctx, hasPos) => {
    const block = target(ctx, hasPos)
    if (!opLootTier(block)) return say(ctx, 'That is not a loot container.')
    block.entity.persistentData.remove('opLoot'); block.entity.persistentData.remove('opNext')
    block.mergeEntityData({ CustomName: JSON.stringify({ text: 'Container' }) })
    return say(ctx, 'Loot container removed (it is a normal container again).')
  }
  const doRefill = (ctx, hasPos) => {
    const block = target(ctx, hasPos)
    if (!opLootTier(block)) return say(ctx, 'That is not a loot container.')
    opRefresh(block, true)
    return say(ctx, 'Refilled.')
  }
  const doInfo = (ctx, hasPos) => {
    const block = target(ctx, hasPos)
    const tier = opLootTier(block)
    if (!tier) return say(ctx, 'That is not a loot container.')
    const left = block.entity.persistentData.getDouble('opNext') - Date.now()
    return say(ctx, `Loot container: ${tier}, refills in ${opFormatLeft(left)}`)
  }
  const withPos = (name, fn) => Commands.literal(name).executes(ctx => fn(ctx, false))
    .then(Commands.argument('pos', Arguments.BLOCK_POS.create(event)).executes(ctx => fn(ctx, true)))

  event.register(Commands.literal('ruinloot').requires(src => src.hasPermission(2))
    .then(Commands.literal('set').then(Commands.argument('tier', Arguments.WORD.create(event))
      .suggests((ctx, builder) => { Object.keys(OP_TIER_NAMES).forEach(t => builder.suggest(t)); return builder.buildFuture() })
      .executes(ctx => doSet(ctx, false))
      .then(Commands.argument('pos', Arguments.BLOCK_POS.create(event)).executes(ctx => doSet(ctx, true)))))
    .then(withPos('remove', doRemove))
    .then(withPos('refill', doRefill))
    .then(withPos('info', doInfo)))
})
