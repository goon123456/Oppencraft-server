import sys, crate, boxmodel as bm
R = '/root/airdrops/src/main/resources/assets/oppencraft_airdrops/'
uv, atlas = crate.build()
import os; os.makedirs(R + 'textures/entity', exist_ok=True)
bm.to_img(atlas).save(R + 'textures/entity/supply_crate.png')
src = '''package com.oppencraft.airdrops.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class CrateModelData {
    private CrateModelData() {}

%s
}
''' % bm.java_layer('create', crate.parts, crate.boxes, uv, crate.TW, crate.TH)
os.makedirs('/root/airdrops/src/main/java/com/oppencraft/airdrops/client', exist_ok=True)
open('/root/airdrops/src/main/java/com/oppencraft/airdrops/client/CrateModelData.java', 'w').write(src)
print('ok', atlas.shape)
