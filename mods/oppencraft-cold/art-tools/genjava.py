import sys, spec
def f(x): return ('%sF' % repr(float(x)))
def gen(boxes, children, method):
    uv = spec.pack(boxes)
    L = []
    L.append('    public static LayerDefinition %s() {' % method)
    L.append('        MeshDefinition mesh = new MeshDefinition();')
    L.append('        PartDefinition root = mesh.getRoot();')
    parts = ['head', 'hat', 'body', 'right_arm', 'left_arm', 'right_leg', 'left_leg']
    def cubes(part):
        s = 'CubeListBuilder.create()'
        for b in boxes:
            if b['part'] != part: continue
            src = b['mirror_of'] or b['name']; u, v = uv[src]
            s += '\n                .texOffs(%d, %d)%s.addBox(%s, %s, %s, %d, %d, %d, new CubeDeformation(%s))' % (
                u, v, '.mirror(true)' if b['mirror_of'] else '.mirror(false)', f(b['pos'][0]), f(b['pos'][1]), f(b['pos'][2]),
                b['size'][0], b['size'][1], b['size'][2], f(b['deform']))
        return s
    for p in parts:
        px, py, pz = spec.PIVOTS[p]
        L.append('        PartDefinition %s = root.addOrReplaceChild("%s", %s,\n                PartPose.offset(%s, %s, %s));' % (
            p.replace('_', ''), p, cubes(p), f(px), f(py), f(pz)))
    for c, (parent, off, r) in children.items():
        L.append('        %s.addOrReplaceChild("%s", %s,\n                PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s));' % (
            parent.replace('_', ''), c, cubes(c), f(off[0]), f(off[1]), f(off[2]), f(r[0]), f(r[1]), f(r[2])))
    L.append('        return LayerDefinition.create(mesh, 128, 128);')
    L.append('    }')
    return '\n'.join(L)

src = '''package com.oppencraft.cold.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** 3D Soviet winter sentry outfit. GENERATED from the art tools (spec.py) - edit there, not here. */
@SuppressWarnings("unused")
public final class WinterModel {
    private WinterModel() {}

    /** Ushanka with scarf, greatcoat with gloves, jackboots (uses winter_layer_1.png). */
%s

    /** Wool trousers (uses winter_layer_2.png). */
%s
}
''' % (gen(spec.OUTER, spec.OUTER_CHILDREN, 'outer'), gen(spec.INNER, spec.INNER_CHILDREN, 'inner'))
open(sys.argv[1], 'w').write(src)
