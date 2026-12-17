"""Export the blocky mutants to the mod: mesh .bin (bones + quads) and texture .png.
usage: python3 export.py <resources/assets/oppencraft_mutants dir>
bin (big-endian): int magic 'OMUT', int nBones, per bone: UTF name, short parent, 3 float origin;
                  int nQuads, per quad: short bone, byte glow, 3 float normal, 4 x (3 float pos, 2 float uv)."""
import struct, sys, os
import numpy as np
from PIL import Image
import hound_b, tusker, elk, crow, bear

OUT = sys.argv[1]
for name, mod in (('ash_hound', hound_b), ('tusker', tusker), ('rot_elk', elk), ('carrion_crow', crow), ('two_head', bear)):
    c = mod.build()
    names = c.order
    buf = bytearray(struct.pack('>ii', 0x4F4D5554, len(names)))
    for n in names:
        parent, o = c.bones[n]; nb = n.encode()
        buf += struct.pack('>H', len(nb)) + nb + struct.pack('>h3f', names.index(parent) if parent else -1, *o)
    buf += struct.pack('>i', len(c.lofts)); base = 0
    for L in c.lofts:
        assert L.get('quad')
        i = [base, base + 2, base + 3, base + 1]
        buf += struct.pack('>hb3f', int(c.B0[base]), 1 if L['emis'] > 0 else 0, *c.N[base])
        for k in i:
            buf += struct.pack('>5f', *c.V[k], *c.UV[k])
        base += 4
    os.makedirs(OUT + '/models/mesh', exist_ok=True); os.makedirs(OUT + '/textures/entity', exist_ok=True)
    open('%s/models/mesh/%s.bin' % (OUT, name), 'wb').write(buf)
    rgb = (np.clip(c.atlas, 0, 1) * 255).astype(np.uint8)
    a = np.full(rgb.shape[:2] + (1,), 255, np.uint8)
    Image.fromarray(np.concatenate([rgb, a], -1), 'RGBA').save('%s/textures/entity/%s.png' % (OUT, name))
    print(name, 'bones', len(names), 'quads', len(c.lofts), 'atlas', rgb.shape[0], 'bytes', len(buf))
    print('   bones:', ' '.join(names))
