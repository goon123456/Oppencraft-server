const OP_HAS = mod => Platform.isLoaded(mod)

const GUN = (id, w) => ({ item: 'tacz:modern_kinetic_gun', w: w, data: `{GunId:"tacz:${id}",GunFireMode:"SEMI"}`, mod: 'tacz' })
const AMMO = (id, w, a, b) => ({ item: 'tacz:ammo', w: w, min: a, max: b, data: `{AmmoId:"tacz:${id}"}`, mod: 'tacz' })
const ATT = (id, w) => ({ item: 'tacz:attachment', w: w, data: `{AttachmentId:"tacz:${id}"}`, mod: 'tacz' })
const I = (item, w, a, b) => ({ item: item, w: w, min: a || 1, max: b || a || 1, mod: item.split(':')[0] })
const NOTHING = w => ({ empty: true, w: w })

const FOOD_POOR = [I('minecraft:bread', 10, 1, 2), I('minecraft:potato', 8, 1, 3), I('minecraft:carrot', 6, 1, 3), I('minecraft:apple', 5, 1, 2),
  I('minecraft:beetroot_soup', 3), I('minecraft:dried_kelp', 5, 1, 4), I('minecraft:cookie', 4, 1, 3), I('minecraft:honey_bottle', 2), I('minecraft:rotten_flesh', 4, 1, 2)]
const HOUSEHOLD = [I('minecraft:book', 6, 1, 2), I('minecraft:paper', 6, 1, 4), I('minecraft:string', 6, 1, 3), I('minecraft:stick', 6, 1, 4), I('minecraft:bowl', 4),
  I('minecraft:glass_bottle', 5, 1, 2), I('minecraft:candle', 4, 1, 2), I('minecraft:torch', 6, 1, 4), I('minecraft:white_wool', 4, 1, 2), I('minecraft:leather', 4, 1, 2),
  I('minecraft:bone', 3, 1, 2), I('minecraft:coal', 6, 1, 3), I('minecraft:flint_and_steel', 2), I('minecraft:bucket', 2), I('minecraft:shears', 2),
  I('minecraft:leather_boots', 2), I('minecraft:leather_chestplate', 2), I('minecraft:leather_helmet', 2), I('minecraft:iron_nugget', 5, 1, 4), I('minecraft:emerald', 2)]
const PISTOLS = [GUN('m1911', 4), GUN('cz75', 4), GUN('glock_17', 3), GUN('taurus943', 4), GUN('db_short', 3), GUN('rhino357', 2)]
const PISTOL_AMMO = [AMMO('9mm', 6, 4, 12), AMMO('45acp', 5, 4, 10), AMMO('22wmr', 4, 4, 12), AMMO('12g', 4, 2, 6), AMMO('357mag', 2, 3, 6)]
const INDUSTRIAL = [I('minecraft:iron_ingot', 8, 1, 3), I('minecraft:copper_ingot', 8, 1, 4), I('minecraft:iron_nugget', 6, 2, 6), I('minecraft:coal', 8, 1, 5), I('minecraft:charcoal', 4, 1, 3),
  I('minecraft:redstone', 6, 1, 4), I('minecraft:chain', 4, 1, 3), I('minecraft:lantern', 2), I('minecraft:tripwire_hook', 2), I('minecraft:bucket', 3), I('minecraft:flint_and_steel', 3),
  I('minecraft:gunpowder', 4, 1, 3), I('minecraft:iron_pickaxe', 2), I('minecraft:iron_axe', 2), I('minecraft:iron_shovel', 2), I('minecraft:piston', 2), I('minecraft:hopper', 1), I('minecraft:rail', 3, 2, 6),
  I('create:andesite_alloy', 5, 1, 4), I('create:cogwheel', 4, 1, 3), I('create:shaft', 4, 1, 4), I('create:iron_sheet', 4, 1, 3), I('create:belt_connector', 2, 1, 2)]
const ELECTRONICS = [I('minecraft:redstone', 8, 2, 6), I('minecraft:repeater', 5, 1, 2), I('minecraft:comparator', 4), I('minecraft:observer', 2), I('minecraft:copper_ingot', 6, 1, 4),
  I('minecraft:lightning_rod', 2), I('minecraft:daylight_detector', 2), I('minecraft:redstone_torch', 5, 1, 3), I('minecraft:compass', 3), I('minecraft:clock', 3), I('minecraft:spyglass', 2), I('minecraft:map', 3),
  I('create:electron_tube', 3, 1, 2)]
const RATIONS = [I('minecraft:bread', 8, 1, 3), I('minecraft:cooked_beef', 6, 1, 2), I('minecraft:cooked_porkchop', 5, 1, 2), I('minecraft:baked_potato', 6, 1, 3), I('minecraft:golden_carrot', 3, 1, 2), I('minecraft:pumpkin_pie', 2)]
const MIL_GEAR = [I('minecraft:iron_helmet', 4), I('minecraft:iron_chestplate', 3), I('minecraft:iron_leggings', 3), I('minecraft:iron_boots', 4), I('minecraft:shield', 3), I('minecraft:iron_sword', 2),
  I('minecraft:spyglass', 2), I('minecraft:compass', 2), I('minecraft:gunpowder', 5, 2, 5), I('minecraft:iron_ingot', 5, 1, 4)]
const EXPLOSIVES_LIGHT = []
const EXPLOSIVES_HEAVY = []
const SIGHTS = [ATT('sight_t1', 4), ATT('sight_552', 4), ATT('sight_okp7', 4), ATT('sight_pk06_rifle', 3), ATT('sight_rmr_dot', 3), ATT('sight_coyote', 3), ATT('scope_retro_2x', 2),
  ATT('laser_compact', 3), ATT('laser_lopro', 2), ATT('grip_vertical_military', 3), ATT('grip_rk0', 2), ATT('oem_stock_light', 2), ATT('oem_stock_tactical', 2), ATT('extended_mag_1', 3), ATT('light_extended_mag_1', 3)]
const GOOD_ATTACHMENTS = [ATT('scope_acog_ta31', 4), ATT('scope_elcan_4x', 3), ATT('scope_hamr', 3), ATT('scope_lpvo_1_6', 2), ATT('scope_standard_8x', 2), ATT('sight_exp3', 4), ATT('sight_uh1', 3),
  ATT('muzzle_silencer_knight_qd', 3), ATT('muzzle_silencer_phantom_s1', 3), ATT('muzzle_silencer_ursus', 2), ATT('muzzle_brake_trex', 3), ATT('muzzle_compensator_trident', 3),
  ATT('extended_mag_2', 4), ATT('extended_mag_3', 2), ATT('light_extended_mag_2', 3), ATT('sniper_extended_mag_1', 2), ATT('shotgun_extended_mag_1', 2),
  ATT('laser_peq15', 3), ATT('grip_magpul_afg_2', 3), ATT('grip_cobra', 2), ATT('stock_tactical_ar', 3), ATT('stock_moe', 2), ATT('bayonet_6h3', 2)]

const OP_TIERS = {
  house: [
    { rolls: [1, 3], list: [NOTHING(18)].concat(FOOD_POOR) },
    { rolls: [1, 3], list: [NOTHING(25)].concat(HOUSEHOLD) },
    { rolls: [1, 1], list: [NOTHING(160), I('oppencraft_radiation:radaway', 4), I('minecraft:iron_ingot', 10, 1, 2), I('minecraft:gold_nugget', 8, 1, 4), I('minecraft:clock', 3), I('minecraft:golden_apple', 1)].concat(PISTOL_AMMO) },
    { rolls: [1, 1], list: [NOTHING(380)].concat(PISTOLS) }
  ],
  apartment: [
    { rolls: [1, 2], list: [NOTHING(22)].concat(FOOD_POOR) },
    { rolls: [1, 3], list: [NOTHING(25), I('minecraft:book', 8, 1, 3), I('minecraft:writable_book', 2), I('minecraft:painting', 2), I('minecraft:flower_pot', 3), I('minecraft:music_disc_13', 1)].concat(HOUSEHOLD) },
    { rolls: [1, 1], list: [NOTHING(150), I('oppencraft_radiation:radaway', 4), I('minecraft:iron_ingot', 8, 1, 2), I('minecraft:gold_ingot', 3), I('minecraft:gold_nugget', 8, 1, 4), I('minecraft:emerald', 5, 1, 2), I('minecraft:clock', 3), I('minecraft:golden_apple', 1)].concat(PISTOL_AMMO) },
    { rolls: [1, 1], list: [NOTHING(400)].concat(PISTOLS) }
  ],
  shop: [
    { rolls: [2, 4], list: [NOTHING(16)].concat(FOOD_POOR).concat(RATIONS) },
    { rolls: [1, 3], list: [NOTHING(22)].concat(HOUSEHOLD) },
    { rolls: [1, 1], list: [NOTHING(120), I('oppencraft_radiation:radaway', 4), I('minecraft:gold_nugget', 8, 2, 5), I('minecraft:emerald', 4, 1, 2)].concat(PISTOL_AMMO) },
    { rolls: [1, 1], list: [NOTHING(300)].concat(PISTOLS) }
  ],
  school: [
    { rolls: [2, 4], list: [NOTHING(18), I('minecraft:book', 12, 1, 3), I('minecraft:paper', 12, 2, 6), I('minecraft:writable_book', 4), I('minecraft:ink_sac', 4, 1, 2), I('minecraft:feather', 3, 1, 2),
      I('minecraft:map', 3), I('minecraft:compass', 2), I('minecraft:clock', 2), I('minecraft:glass_bottle', 4, 1, 3), I('minecraft:string', 4, 1, 3), I('minecraft:leather', 3, 1, 2), I('minecraft:experience_bottle', 3, 1, 3)] },
    { rolls: [1, 2], list: [NOTHING(22)].concat(FOOD_POOR) },
    { rolls: [1, 1], list: [NOTHING(140), I('oppencraft_radiation:radaway', 3), I('minecraft:emerald', 4, 1, 2), I('minecraft:gold_nugget', 6, 2, 5)].concat(PISTOL_AMMO) },
    { rolls: [1, 1], list: [NOTHING(600)].concat(PISTOLS) }
  ],
  hospital: [
    { rolls: [2, 4], list: [NOTHING(16), I('oppencraft_radiation:radaway', 12, 1, 2), I('minecraft:golden_apple', 4), I('minecraft:golden_carrot', 6, 1, 3), I('minecraft:glistering_melon_slice', 5, 1, 3), I('minecraft:honey_bottle', 6, 1, 2),
      I('minecraft:milk_bucket', 3), I('minecraft:glass_bottle', 8, 1, 4), I('minecraft:paper', 6, 1, 4), I('minecraft:white_wool', 5, 1, 3), I('minecraft:string', 5, 1, 4), I('minecraft:shears', 3), I('minecraft:sugar', 5, 1, 3),
      I('minecraft:nether_wart', 2, 1, 2), I('minecraft:experience_bottle', 4, 1, 3), I('minecraft:brewing_stand', 1)] },
    { rolls: [0, 2], list: [NOTHING(20)].concat(FOOD_POOR) },
    { rolls: [1, 1], list: [NOTHING(60), I('oppencraft_radiation:geiger_counter', 4), I('oppencraft_radiation:hazmat_helmet', 2), I('oppencraft_radiation:hazmat_boots', 2), I('oppencraft_radiation:radaway', 10, 1, 3)] },
    { rolls: [1, 1], list: [NOTHING(400)].concat(PISTOLS) }
  ],
  farm: [
    { rolls: [2, 4], list: [NOTHING(14), I('minecraft:wheat', 12, 2, 6), I('minecraft:potato', 10, 1, 4), I('minecraft:carrot', 8, 1, 4), I('minecraft:beetroot', 6, 1, 3), I('minecraft:wheat_seeds', 8, 2, 6), I('minecraft:beetroot_seeds', 4, 1, 4),
      I('minecraft:egg', 4, 1, 3), I('minecraft:bread', 6, 1, 2), I('minecraft:apple', 5, 1, 2), I('minecraft:hay_block', 3, 1, 2), I('minecraft:bone_meal', 5, 1, 4), I('minecraft:leather', 5, 1, 3), I('minecraft:milk_bucket', 2)] },
    { rolls: [1, 2], list: [NOTHING(25), I('minecraft:iron_hoe', 4), I('minecraft:iron_shovel', 4), I('minecraft:iron_axe', 3), I('minecraft:shears', 4), I('minecraft:bucket', 5), I('minecraft:lead', 4, 1, 2), I('minecraft:saddle', 1),
      I('minecraft:flint_and_steel', 3), I('minecraft:lantern', 3), I('minecraft:coal', 6, 1, 4), I('minecraft:iron_ingot', 5, 1, 2), I('minecraft:string', 5, 1, 4)] },
    { rolls: [1, 1], list: [NOTHING(70), AMMO('12g', 10, 3, 8), AMMO('762x39', 4, 5, 10), I('oppencraft_radiation:radaway', 3)] },
    { rolls: [1, 1], list: [NOTHING(190), GUN('db_long', 6), GUN('db_short', 5), GUN('m870', 2)] }
  ],
  resort: [
    { rolls: [2, 4], list: [NOTHING(16), I('minecraft:mushroom_stew', 4), I('minecraft:rabbit_stew', 2), I('minecraft:cooked_cod', 4, 1, 2), I('minecraft:honey_bottle', 4), I('minecraft:sweet_berries', 6, 2, 5), I('minecraft:cocoa_beans', 3, 1, 3)].concat(FOOD_POOR).concat(RATIONS) },
    { rolls: [1, 3], list: [NOTHING(22), I('minecraft:leather_helmet', 6), I('minecraft:leather_chestplate', 6), I('minecraft:leather_leggings', 6), I('minecraft:leather_boots', 7), I('minecraft:white_wool', 6, 1, 3), I('minecraft:red_wool', 3, 1, 2),
      I('minecraft:rabbit_hide', 4, 1, 3), I('minecraft:campfire', 2), I('minecraft:coal', 8, 1, 4), I('minecraft:torch', 6, 2, 6), I('minecraft:lantern', 3), I('minecraft:flint_and_steel', 4), I('minecraft:lead', 3, 1, 2), I('minecraft:chain', 3, 1, 3),
      I('minecraft:compass', 3), I('minecraft:map', 3), I('minecraft:spyglass', 2), I('minecraft:book', 4, 1, 2), I('minecraft:music_disc_cat', 1), I('minecraft:iron_shovel', 3)] },
    { rolls: [1, 1], list: [NOTHING(75), I('oppencraft_radiation:radaway', 6, 1, 2), I('minecraft:golden_apple', 2), I('minecraft:golden_carrot', 5, 1, 2), I('minecraft:gold_ingot', 3), I('minecraft:emerald', 5, 1, 3),
      AMMO('9mm', 5, 4, 12), AMMO('12g', 5, 2, 6), AMMO('762x39', 3, 5, 10)] },
    { rolls: [1, 1], list: [NOTHING(210), GUN('db_long', 4), GUN('m870', 2), GUN('sks_tactical', 2), GUN('m1911', 4), GUN('cz75', 3), GUN('glock_17', 2)] }
  ],
  gas_station: [
    { rolls: [2, 4], list: [NOTHING(20)].concat(INDUSTRIAL) },
    { rolls: [0, 2], list: [NOTHING(15)].concat(FOOD_POOR) },
    { rolls: [1, 1], list: [NOTHING(60), AMMO('12g', 10, 3, 8), AMMO('762x39', 6, 5, 12), AMMO('9mm', 6, 5, 12), I('oppencraft_radiation:radaway', 3), I('minecraft:tnt', 2)] },
    { rolls: [1, 1], list: [NOTHING(170), GUN('db_long', 5), GUN('db_short', 4), GUN('m870', 3), GUN('sks_tactical', 2), GUN('m1911', 3)] }
  ],
  factory: [
    { rolls: [2, 5], list: [NOTHING(18)].concat(INDUSTRIAL) },
    { rolls: [1, 1], list: [NOTHING(50), I('minecraft:iron_block', 3), I('minecraft:diamond', 1), I('minecraft:anvil', 1), AMMO('762x39', 6, 5, 14), AMMO('9mm', 6, 5, 14), AMMO('12g', 5, 3, 8), I('oppencraft_radiation:radaway', 3)] },
    { rolls: [1, 1], list: [NOTHING(180), GUN('uzi', 3), GUN('sks_tactical', 3), GUN('db_long', 3), GUN('m870', 3), GUN('cz75', 3)] }
  ],
  radio_tower: [
    { rolls: [2, 4], list: [NOTHING(18)].concat(ELECTRONICS) },
    { rolls: [1, 1], list: [NOTHING(70), I('oppencraft_radiation:geiger_counter', 14), I('oppencraft_radiation:radaway', 5), AMMO('9mm', 6, 5, 12), AMMO('762x39', 5, 5, 12)] },
    { rolls: [1, 1], list: [NOTHING(120)].concat(SIGHTS) },
    { rolls: [1, 1], list: [NOTHING(220), GUN('glock_17', 3), GUN('m1911', 3), GUN('uzi', 2)] }
  ],
  barracks: [
    { rolls: [1, 3], list: [NOTHING(12)].concat(RATIONS) },
    { rolls: [1, 2], list: [NOTHING(30)].concat(MIL_GEAR) },
    { rolls: [1, 3], list: [NOTHING(30), AMMO('762x39', 12, 8, 20), AMMO('556x45', 8, 8, 20), AMMO('9mm', 8, 8, 18), AMMO('12g', 6, 4, 10), AMMO('45acp', 5, 6, 14), AMMO('792x57', 3, 4, 8)] },
    { rolls: [1, 1], list: [NOTHING(125), GUN('ak47', 6), GUN('type_81', 5), GUN('sks_tactical', 5), GUN('m16a1', 3), GUN('hk_mp5a5', 3), GUN('uzi', 3), GUN('m870', 3), GUN('kar98', 2), GUN('glock_17', 4), GUN('m1911', 4), GUN('cz75', 3)] },
    { rolls: [1, 1], list: [NOTHING(110)].concat(SIGHTS) },
    { rolls: [1, 1], list: [NOTHING(110), I('oppencraft_radiation:radaway', 14, 1, 2), I('oppencraft_radiation:geiger_counter', 5), I('oppencraft_radiation:hazmat_boots', 2), I('oppencraft_radiation:hazmat_helmet', 2)] },
    { rolls: [1, 1], list: [NOTHING(90)].concat(EXPLOSIVES_LIGHT) }
  ],
  bunker_hot: [
    { rolls: [2, 4], list: [NOTHING(5)].concat(RATIONS) },
    { rolls: [2, 3], list: [NOTHING(12), I('minecraft:diamond', 7, 1, 3), I('minecraft:gold_ingot', 6, 2, 4), I('minecraft:golden_apple', 5, 1, 2), I('minecraft:ender_pearl', 3, 1, 2), I('minecraft:experience_bottle', 5, 2, 6), I('minecraft:netherite_scrap', 1)].concat(MIL_GEAR) },
    { rolls: [3, 5], list: [NOTHING(12), AMMO('556x45', 12, 15, 30), AMMO('762x39', 10, 15, 30), AMMO('308', 8, 10, 24), AMMO('9mm', 6, 12, 28), AMMO('45acp', 6, 10, 24), AMMO('12g', 6, 6, 14), AMMO('30_06', 3, 5, 12), AMMO('57x28', 3, 12, 28), AMMO('58x42', 3, 12, 28)] },
    { rolls: [1, 1], list: [NOTHING(36), GUN('hk416d', 4), GUN('m4a1', 4), GUN('scar_l', 3), GUN('scar_h', 3), GUN('fn_fal', 3), GUN('hk_g3', 3), GUN('mk14', 3), GUN('m700', 3), GUN('spr15hb', 3),
      GUN('qbz_95', 3), GUN('aug', 3), GUN('g36k', 3), GUN('vector45', 2), GUN('p90', 2), GUN('ump45', 2), GUN('m1014', 2), GUN('ak47', 4), GUN('m16a4', 3)] },
    { rolls: [1, 3], list: [NOTHING(35)].concat(GOOD_ATTACHMENTS) },
    { rolls: [1, 2], list: [NOTHING(20), I('oppencraft_radiation:radaway', 14, 1, 3), I('oppencraft_radiation:geiger_counter', 4), I('oppencraft_radiation:hazmat_helmet', 5), I('oppencraft_radiation:hazmat_suit', 5), I('oppencraft_radiation:hazmat_pants', 5), I('oppencraft_radiation:hazmat_boots', 5)] }
  ],
  bunker: [
    { rolls: [1, 3], list: [NOTHING(8)].concat(RATIONS) },
    { rolls: [1, 2], list: [NOTHING(20), I('minecraft:diamond', 5, 1, 2), I('minecraft:gold_ingot', 6, 1, 3), I('minecraft:golden_apple', 3), I('minecraft:ender_pearl', 2), I('minecraft:experience_bottle', 4, 1, 4)].concat(MIL_GEAR) },
    { rolls: [2, 4], list: [NOTHING(20), AMMO('556x45', 12, 10, 28), AMMO('762x39', 10, 10, 28), AMMO('308', 8, 8, 20), AMMO('9mm', 6, 10, 24), AMMO('45acp', 6, 8, 20), AMMO('12g', 6, 5, 12), AMMO('30_06', 3, 4, 10), AMMO('57x28', 3, 10, 25), AMMO('58x42', 3, 10, 25)] },
    { rolls: [1, 1], list: [NOTHING(90), GUN('hk416d', 4), GUN('m4a1', 4), GUN('scar_l', 3), GUN('scar_h', 2), GUN('fn_fal', 3), GUN('hk_g3', 3), GUN('mk14', 2), GUN('m700', 2), GUN('spr15hb', 2),
      GUN('qbz_95', 3), GUN('aug', 3), GUN('g36k', 3), GUN('vector45', 2), GUN('p90', 2), GUN('ump45', 3), GUN('m1014', 2), GUN('ak47', 4), GUN('m16a4', 3)] },
    { rolls: [1, 2], list: [NOTHING(70)].concat(GOOD_ATTACHMENTS) },
    { rolls: [1, 1], list: [NOTHING(45), I('oppencraft_radiation:radaway', 14, 1, 3), I('oppencraft_radiation:geiger_counter', 5), I('oppencraft_radiation:hazmat_helmet', 5), I('oppencraft_radiation:hazmat_suit', 5), I('oppencraft_radiation:hazmat_pants', 5), I('oppencraft_radiation:hazmat_boots', 5)] },
    { rolls: [1, 1], list: [NOTHING(55)].concat(EXPLOSIVES_HEAVY) }
  ]
}

const ZC = (id, w) => I('zerocontact:' + id, w)
OP_TIERS.airdrop = [
  { rolls: [1, 2], list: [NOTHING(6), ZC('armor_6b23_1', 5), ZC('armor_6b23_2', 5), ZC('armor_6b43', 3), ZC('armor_avs', 4), ZC('armor_jpc_v1', 5), ZC('armor_jpc_v2', 4),
      ZC('armor_jpc_v2_swimmer_cut', 3), ZC('armor_thor_black', 3), ZC('armor_defender_2', 3), ZC('armor_hexgrid_black', 3), ZC('armor_iotv_gen4', 3), ZC('armor_fcpc_v5', 3),
      ZC('armor_c2r_lite', 4), ZC('armor_6b2', 6), ZC('armor_iba_otv', 4), ZC('armor_lv119_wedge', 3), ZC('armor_hound_wolf', 3), ZC('armor_untar_blue', 4)] },
  { rolls: [2, 3], list: [NOTHING(8), ZC('plate_steel', 10), ZC('plate_slime', 7), ZC('plate_ballistic_convoy', 5), ZC('plate_cult_locust', 5), ZC('plate_colossus', 2), ZC('kit_armor', 6)] },
  { rolls: [1, 1], list: [NOTHING(20), ZC('helmet_6b47_ratnik_arc', 4), ZC('helmet_6b47_ratnik_emr', 4), ZC('helmet_airframe', 3), ZC('helmet_bastion_black', 3), ZC('helmet_bastion_green', 3),
      ZC('helmet_bastion_multicam', 3), ZC('helmet_tbh_iiia', 4), ZC('helmet_phonetalker_iiia', 4), ZC('helmet_british23', 4), ZC('helmet_untar_blue', 4), ZC('helmet_c2r', 3), ZC('helmet_hound_wolf', 3),
      ZC('mask_m50', 3), ZC('mask_pmk2', 3), ZC('sb_pvs31a', 2), ZC('sb_gpnvg', 1)] },
  { rolls: [1, 1], list: [NOTHING(15), GUN('hk416d', 4), GUN('m4a1', 4), GUN('scar_l', 4), GUN('scar_h', 3), GUN('fn_fal', 3), GUN('hk_g3', 3), GUN('mk14', 3), GUN('m700', 3), GUN('spr15hb', 3),
      GUN('qbz_95', 3), GUN('aug', 3), GUN('g36k', 3), GUN('vector45', 2), GUN('p90', 2), GUN('ump45', 2), GUN('m1014', 2), GUN('ak47', 3), GUN('m16a4', 3)] },
  { rolls: [2, 4], list: [NOTHING(5), AMMO('556x45', 12, 20, 40), AMMO('762x39', 10, 20, 40), AMMO('308', 8, 12, 28), AMMO('9mm', 6, 16, 32), AMMO('45acp', 6, 12, 28), AMMO('12g', 6, 8, 16),
      AMMO('30_06', 3, 6, 14), AMMO('57x28', 3, 16, 32), AMMO('58x42', 3, 16, 32)] },
  { rolls: [1, 2], list: [NOTHING(15)].concat(GOOD_ATTACHMENTS) },
  { rolls: [1, 2], list: [NOTHING(10), I('oppencraft_radiation:radaway', 14, 1, 3), I('minecraft:golden_apple', 8, 1, 2), I('minecraft:enchanted_golden_apple', 1), I('oppencraft_radiation:hazmat_helmet', 3),
      I('oppencraft_radiation:hazmat_suit', 3), I('oppencraft_radiation:hazmat_pants', 3), I('oppencraft_radiation:hazmat_boots', 3), I('oppencraft_radiation:geiger_counter', 3)] },
  { rolls: [0, 2], list: [NOTHING(10), I('minecraft:diamond', 6, 1, 3), I('minecraft:gold_ingot', 6, 2, 5), I('minecraft:ender_pearl', 4, 1, 3), I('minecraft:experience_bottle', 5, 3, 8), I('minecraft:netherite_scrap', 1)] }
]
const FLARE_GUN = I('oppencraft_airdrops:flare_gun', 3)
OP_TIERS.bunker.push({ rolls: [1, 1], list: [NOTHING(97), FLARE_GUN] })
OP_TIERS.bunker_hot.push({ rolls: [1, 1], list: [NOTHING(97), FLARE_GUN] })
OP_TIERS.barracks.push({ rolls: [1, 1], list: [NOTHING(98), I('oppencraft_airdrops:flare_gun', 2)] })

ServerEvents.generateData('after_mods', event => {
  Object.keys(OP_TIERS).forEach(tier => {
    const pools = []
    OP_TIERS[tier].forEach(pool => {
      const entries = []
      pool.list.forEach(e => {
        if (e.empty) { entries.push({ type: 'minecraft:empty', weight: e.w }); return }
        if (!OP_HAS(e.mod)) return
        const fns = []
        if (e.data) fns.push({ function: 'minecraft:set_components', components: { 'minecraft:custom_data': e.data } })
        if ((e.max || 1) > 1) fns.push({ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min: e.min || 1, max: e.max } })
        const entry = { type: 'minecraft:item', name: e.item, weight: e.w }
        if (fns.length) entry.functions = fns
        entries.push(entry)
      })
      if (entries.some(x => x.type === 'minecraft:item')) {
        pools.push({ rolls: { type: 'minecraft:uniform', min: pool.rolls[0], max: pool.rolls[1] }, entries: entries })
      }
    })
    event.json(`oppencraft:loot_table/ruins/${tier}`, { type: 'minecraft:chest', pools: pools })
  })
})
