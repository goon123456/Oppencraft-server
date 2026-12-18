package com.oppencraft.airdrops.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class CrateModelData {
    private CrateModelData() {}

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_pallet = root.addOrReplaceChild("pallet", CubeListBuilder.create()
                .texOffs(105, 0).addBox(-13.0F, 21.0F, -14.0F, 4.0F, 3.0F, 28.0F, new CubeDeformation(0.0F))
                .texOffs(170, 0).addBox(-2.0F, 21.0F, -14.0F, 4.0F, 3.0F, 28.0F, new CubeDeformation(0.0F))
                .texOffs(0, 43).addBox(9.0F, 21.0F, -14.0F, 4.0F, 3.0F, 28.0F, new CubeDeformation(0.0F))
                .texOffs(45, 155).addBox(-14.0F, 20.0F, -14.0F, 28.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(112, 155).addBox(-14.0F, 20.0F, -8.25F, 28.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(179, 155).addBox(-14.0F, 20.0F, -2.5F, 28.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(0, 165).addBox(-14.0F, 20.0F, 3.25F, 28.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(67, 165).addBox(-14.0F, 20.0F, 9.0F, 28.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-13.0F, 4.0F, -13.0F, 26.0F, 16.0F, 26.0F, new CubeDeformation(0.0F))
                .texOffs(217, 105).addBox(-13.5F, 3.0F, -13.5F, 3.0F, 17.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(230, 105).addBox(-13.5F, 3.0F, 10.5F, 3.0F, 17.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(243, 105).addBox(10.5F, 3.0F, -13.5F, 3.0F, 17.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(0, 134).addBox(10.5F, 3.0F, 10.5F, 3.0F, 17.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(65, 43).addBox(-13.4F, 18.0F, -13.4F, 26.8F, 2.0F, 26.8F, new CubeDeformation(0.0F))
                .texOffs(0, 105).addBox(-13.3F, 11.0F, -13.3F, 26.6F, 1.2F, 26.6F, new CubeDeformation(0.0F))
                .texOffs(237, 134).addBox(-14.8F, 8.5F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(149, 172).addBox(-14.8F, 8.5F, -4.6F, 1.8F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(156, 172).addBox(-14.8F, 8.5F, 3.6F, 1.8F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(0, 155).addBox(13.8F, 8.5F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(163, 172).addBox(13.0F, 8.5F, -4.6F, 1.8F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(170, 172).addBox(13.0F, 8.5F, 3.6F, 1.8F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(177, 172).addBox(-4.0F, 8.5F, 13.8F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(198, 165).addBox(-4.6F, 8.5F, 13.0F, 1.0F, 1.0F, 1.8F, new CubeDeformation(0.0F))
                .texOffs(205, 165).addBox(3.6F, 8.5F, 13.0F, 1.0F, 1.0F, 1.8F, new CubeDeformation(0.0F))
                .texOffs(150, 165).addBox(-9.0F, 2.6F, 13.3F, 3.0F, 2.0F, 1.2F, new CubeDeformation(0.0F))
                .texOffs(160, 165).addBox(-1.5F, 2.6F, 13.3F, 3.0F, 2.0F, 1.2F, new CubeDeformation(0.0F))
                .texOffs(170, 165).addBox(6.0F, 2.6F, 13.3F, 3.0F, 2.0F, 1.2F, new CubeDeformation(0.0F))
                .texOffs(134, 165).addBox(-7.4F, 2.4F, -14.1F, 2.4F, 4.6F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(142, 165).addBox(5.0F, 2.4F, -14.1F, 2.4F, 4.6F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_lid = root.addOrReplaceChild("lid", CubeListBuilder.create()
                .texOffs(0, 75).addBox(-13.5F, -2.0F, -27.0F, 27.0F, 2.0F, 27.0F, new CubeDeformation(0.0F))
                .texOffs(108, 105).addBox(-10.0F, -2.3F, -23.5F, 20.0F, 0.3F, 20.0F, new CubeDeformation(0.0F))
                .texOffs(212, 165).addBox(-12.5F, -2.6F, -26.0F, 1.5F, 0.6F, 1.5F, new CubeDeformation(0.0F))
                .texOffs(219, 165).addBox(-12.5F, -2.6F, -2.5F, 1.5F, 0.6F, 1.5F, new CubeDeformation(0.0F))
                .texOffs(226, 165).addBox(11.0F, -2.6F, -26.0F, 1.5F, 0.6F, 1.5F, new CubeDeformation(0.0F))
                .texOffs(233, 165).addBox(11.0F, -2.6F, -2.5F, 1.5F, 0.6F, 1.5F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 4.0F, 13.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_straps = root.addOrReplaceChild("straps", CubeListBuilder.create()
                .texOffs(0, 172).addBox(-13.9F, 1.3F, -10.4F, 27.8F, 0.4F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(189, 105).addBox(-13.9F, 1.7F, -10.4F, 0.4F, 18.3F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(196, 105).addBox(13.5F, 1.7F, -10.4F, 0.4F, 18.3F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(23, 155).addBox(13.9F, 13.0F, -10.7F, 0.8F, 3.2F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(109, 75).addBox(-10.4F, 0.9F, -14.3F, 2.4F, 0.4F, 28.6F, new CubeDeformation(0.0F))
                .texOffs(13, 134).addBox(-10.4F, 1.3F, -14.3F, 2.4F, 18.7F, 0.4F, new CubeDeformation(0.0F))
                .texOffs(20, 134).addBox(-10.4F, 1.3F, 13.9F, 2.4F, 18.7F, 0.4F, new CubeDeformation(0.0F))
                .texOffs(180, 165).addBox(-10.7F, 13.0F, 14.3F, 3.0F, 3.2F, 0.8F, new CubeDeformation(0.0F))
                .texOffs(62, 172).addBox(-13.9F, 1.3F, 8.0F, 27.8F, 0.4F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(203, 105).addBox(-13.9F, 1.7F, 8.0F, 0.4F, 18.3F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(210, 105).addBox(13.5F, 1.7F, 8.0F, 0.4F, 18.3F, 2.4F, new CubeDeformation(0.0F))
                .texOffs(32, 155).addBox(13.9F, 13.0F, 7.7F, 0.8F, 3.2F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(172, 75).addBox(8.0F, 0.9F, -14.3F, 2.4F, 0.4F, 28.6F, new CubeDeformation(0.0F))
                .texOffs(27, 134).addBox(8.0F, 1.3F, -14.3F, 2.4F, 18.7F, 0.4F, new CubeDeformation(0.0F))
                .texOffs(34, 134).addBox(8.0F, 1.3F, 13.9F, 2.4F, 18.7F, 0.4F, new CubeDeformation(0.0F))
                .texOffs(189, 165).addBox(7.7F, 13.0F, 14.3F, 3.0F, 3.2F, 0.8F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_lockbox = root.addOrReplaceChild("lockbox", CubeListBuilder.create()
                .texOffs(216, 134).addBox(-4.0F, 4.6F, -15.0F, 8.0F, 7.5F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(124, 172).addBox(-3.4F, 12.1F, -14.6F, 6.8F, 1.0F, 1.4F, new CubeDeformation(0.0F))
                .texOffs(142, 172).addBox(1.6F, 3.4F, -14.6F, 1.4F, 1.2F, 1.4F, new CubeDeformation(0.0F))
                .texOffs(19, 155).addBox(2.0F, -3.4F, -14.2F, 0.6F, 6.8F, 0.6F, new CubeDeformation(0.0F))
                .texOffs(41, 155).addBox(-4.6F, 7.0F, -14.4F, 0.6F, 6.0F, 0.6F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_light = root.addOrReplaceChild("light", CubeListBuilder.create()
                .texOffs(196, 172).addBox(-3.3F, 3.7F, -14.3F, 1.6F, 0.9F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition p_cargo = root.addOrReplaceChild("cargo", CubeListBuilder.create()
                .texOffs(150, 134).addBox(-11.0F, 3.2F, -11.0F, 7.0F, 1.0F, 9.0F, new CubeDeformation(0.0F))
                .texOffs(183, 134).addBox(-11.0F, 3.2F, -1.0F, 7.0F, 1.0F, 9.0F, new CubeDeformation(0.0F))
                .texOffs(41, 134).addBox(-2.5F, 2.8F, -11.0F, 13.0F, 1.4F, 10.0F, new CubeDeformation(0.0F))
                .texOffs(88, 134).addBox(-2.5F, 3.0F, 1.0F, 6.0F, 1.2F, 9.0F, new CubeDeformation(0.0F))
                .texOffs(119, 134).addBox(5.0F, 3.1F, 1.0F, 6.0F, 1.1F, 9.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 256, 256);
    }
}
