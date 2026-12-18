const OP_DODGE_GRENADES = [
  'mianbaos_modernwarfare:explodegrenade_1',
  'mianbaos_modernwarfare:explodegrenade_2',
  'mianbaos_modernwarfare:explosiongrenade',
  'mianbaos_modernwarfare:clustergrenadetanshe',
  'mianbaos_modernwarfare:wolvesgrenadetanshe_1',
  'mianbaos_modernwarfare:wolvesgrenadetanshe_2',
  'mianbaos_modernwarfare:c_4tanshe_2',
  'minecraft:tnt'
]
const OP_DODGE_RADIUS = 8
const OP_DODGE_DISTANCE = 10
const OP_DODGE_SPEED = 1.6
const OP_DODGE_SCAN = 48

let opDodgeSet = {}
OP_DODGE_GRENADES.forEach(id => opDodgeSet[id] = true)

function opIsSoldier(en) {
  let t = String(en.type)
  return t == 'simpleenemymod:usunit' || t == 'simpleenemymod:ruunit' || t == 'simpleenemymod:pmcunit'
}

function opFlee(unit, gx, gz) {
  let dx = unit.x - gx, dz = unit.z - gz
  let len = Math.sqrt(dx * dx + dz * dz)
  if (len < 0.3) { let a = Math.random() * Math.PI * 2; dx = Math.cos(a); dz = Math.sin(a); len = 1 }
  dx /= len; dz /= len
  let nav = unit.getNavigation()
  let tries = [[dx, dz], [dx - dz, dz + dx], [dx + dz, dz - dx], [-dz, dx], [dz, -dx]]
  let moved = false
  for (let k = 0; k < tries.length && !moved; k++) {
    let tx = tries[k][0], tz = tries[k][1]
    let tl = Math.sqrt(tx * tx + tz * tz)
    moved = nav.moveTo(unit.x + tx / tl * OP_DODGE_DISTANCE, unit.y, unit.z + tz / tl * OP_DODGE_DISTANCE, OP_DODGE_SPEED)
  }
  unit.push(dx * 0.06, 0, dz * 0.06)
}

ServerEvents.tick(event => {
  const server = event.server
  if (server.tickCount % 2 != 0) return
  let seen = {}
  server.players.forEach(player => {
    if (player.isSpectator()) return
    let level = player.level
    let box = AABB.of(player.x - OP_DODGE_SCAN, player.y - 24, player.z - OP_DODGE_SCAN,
                      player.x + OP_DODGE_SCAN, player.y + 24, player.z + OP_DODGE_SCAN)
    let near = level.getEntitiesWithin(box)
    let grenades = near.filter(en => opDodgeSet[String(en.type)] && !seen[en.uuid])
    if (grenades.length == 0) return
    let soldiers = near.filter(en => opIsSoldier(en) && en.isAlive())
    grenades.forEach(g => {
      seen[g.uuid] = true
      soldiers.forEach(s => {
        let dx = s.x - g.x, dy = s.y - g.y, dz = s.z - g.z
        if (dx * dx + dy * dy + dz * dz <= OP_DODGE_RADIUS * OP_DODGE_RADIUS) opFlee(s, g.x, g.z)
      })
    })
  })
})
