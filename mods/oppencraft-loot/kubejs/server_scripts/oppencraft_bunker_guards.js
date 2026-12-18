const OP_GUARD_POSTS = [
  { id: 'bunker_3', x: 9007, z: 7153, count: 5, mob: 'simpleenemymod:ruunit',
    spots: [[9008,68,7156],[9020,68,7141],[9021,69,7164],[9006,68,7142],[9024,68,7152],[9015,68,7148],[9018,68,7157],[9005,68,7163]] },
  { id: 'bunker_1', x: 7781, z: 9532, count: 5, mob: 'simpleenemymod:usunit',
    spots: [[7783,70,9531],[7796,70,9542],[7778,70,9517],[7781,70,9543],[7793,70,9533],[7775,70,9529],[7785,70,9523],[7788,70,9539]] },
  { id: 'bunker_2', x: -6657, z: -7644, count: 5, mob: 'simpleenemymod:ruunit',
    spots: [[-6655,88,-7654],[-6672,88,-7641],[-6647,88,-7641],[-6660,88,-7638],[-6664,88,-7648],[-6646,88,-7658],[-6655,88,-7645],[-6648,88,-7651]] },
  { id: 'bunker_4', x: 8403, z: 4613, count: 5, mob: 'simpleenemymod:usunit',
    spots: [[8401,72,4614],[8388,72,4602],[8406,72,4627],[8403,72,4601],[8391,72,4611],[8409,72,4613],[8396,72,4605],[8400,72,4622]] },
  { id: 'bunker_5', x: 4073, z: 10047, count: 5, mob: 'simpleenemymod:usunit',
    spots: [[4075,68,10051],[4070,68,10033],[4088,68,10058],[4077,68,10041],[4067,68,10045],[4085,68,10049],[4070,68,10058],[4080,68,10059]] },
  { id: 'bunker_6', x: 7589, z: -6520, count: 5, mob: 'simpleenemymod:ruunit',
    spots: [[7592,87,-6530],[7575,87,-6517],[7600,87,-6517],[7587,87,-6514],[7583,87,-6524],[7601,87,-6534],[7592,87,-6521],[7599,87,-6527]] }
]
const OP_GUARD_TRIGGER = 72
const OP_GUARD_RESPAWN_MIN = 60
const OP_GUARD_SPREAD = 14
const OP_GUARD_ARMOR = ['oppencraft_radiation:hazmat_boots', 'oppencraft_radiation:hazmat_pants', 'oppencraft_radiation:hazmat_suit', 'oppencraft_radiation:hazmat_helmet']
const OP_GUARD_DROP = 0.03

const $OpHeightmap = Java.loadClass('net.minecraft.world.level.levelgen.Heightmap$Types')
let opGuardWarned = {}

function opSpawnGuards(level, post) {
  let made = 0
  let box = AABB.of(post.x - 48, -64, post.z - 48, post.x + 48, 320, post.z + 48)
  let alive = level.getEntitiesWithin(box).filter(en => en.tags.contains('opGuard_' + post.id)).length
  let free = post.spots ? post.spots.slice().sort(() => Math.random() - 0.5) : null
  for (let i = alive; i < post.count; i++) {
    let ang = (i / post.count) * Math.PI * 2 + Math.random() * 0.6
    let dist = 5 + Math.random() * (OP_GUARD_SPREAD - 5)
    let gx = Math.floor(post.x + Math.cos(ang) * dist), gz = Math.floor(post.z + Math.sin(ang) * dist)
    let gy = level.getHeight($OpHeightmap.MOTION_BLOCKING_NO_LEAVES, gx, gz)
    if (free && free.length) { let sp = free.pop(); gx = sp[0]; gy = sp[1]; gz = sp[2] }
    let e = level.createEntity(post.mob)
    if (!e || String(e.type) != post.mob) {
      if (!opGuardWarned[post.mob]) { console.warn('[Oppencraft guards] soldier "' + post.mob + '" does not exist (is the soldier mod installed?)'); opGuardWarned[post.mob] = true }
      return made
    }
    e.setPosition(gx + 0.5, gy, gz + 0.5)
    let armor = OP_GUARD_ARMOR.map(id => Item.exists(id) ? { id: id, count: 1 } : {})
    e.mergeNbt({ PersistenceRequired: true, ArmorItems: armor, ArmorDropChances: [OP_GUARD_DROP, OP_GUARD_DROP, OP_GUARD_DROP, OP_GUARD_DROP], Tags: ['opGuard', 'opGuard_' + post.id] })
    e.spawn()
    made++
  }
  return made
}

ServerEvents.tick(event => {
  const server = event.server
  if (server.tickCount % 100 != 0) return
  const now = Date.now()
  const data = server.persistentData
  server.players.forEach(player => {
    if (player.level.dimension != 'minecraft:overworld') return
    if (player.isSpectator()) return
    OP_GUARD_POSTS.forEach(post => {
      let dx = player.x - post.x, dz = player.z - post.z
      if (dx * dx + dz * dz > OP_GUARD_TRIGGER * OP_GUARD_TRIGGER) return
      let key = 'opGuardNext_' + post.id
      if (data.getDouble(key) > now) return
      data.putDouble(key, now + OP_GUARD_RESPAWN_MIN * 60000)
      let n = opSpawnGuards(player.level, post)
      if (n > 0) console.info('[Oppencraft guards] ' + n + ' guards sent out at ' + post.id)
    })
  })
})

ServerEvents.commandRegistry(event => {
  const { commands: Commands } = event
  event.register(Commands.literal('bunkerguards').requires(src => src.hasPermission(2))
    .then(Commands.literal('reset').executes(ctx => {
      OP_GUARD_POSTS.forEach(post => ctx.source.server.persistentData.putDouble('opGuardNext_' + post.id, 0))
      ctx.source.sendSystemMessage(Text.of('Bunker guard posts reset.'))
      return 1
    })))
})
