package com.oppencraft.cold.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

@SuppressWarnings("unused")
public final class WinterModel {
    private WinterModel() {}

    public static LayerDefinition outer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(24, 0).mirror(false).addBox(-4.0F, -8.5F, -4.0F, 8, 7, 8, new CubeDeformation(0.9F))
                .texOffs(76, 16).mirror(false).addBox(-3.5F, -10.2F, -3.5F, 7, 1, 7, new CubeDeformation(0.0F))
                .texOffs(20, 27).mirror(false).addBox(-4.0F, -8.3F, -5.4F, 8, 3, 1, new CubeDeformation(0.3F))
                .texOffs(102, 0).mirror(false).addBox(-5.5F, -6.3F, -2.5F, 1, 4, 8, new CubeDeformation(0.1F))
                .texOffs(102, 0).mirror(true).addBox(4.5F, -6.3F, -2.5F, 1, 4, 8, new CubeDeformation(0.1F))
                .texOffs(38, 27).mirror(false).addBox(-5.55F, -2.2F, -1.5F, 1, 1, 3, new CubeDeformation(0.0F))
                .texOffs(38, 27).mirror(true).addBox(4.55F, -2.2F, -1.5F, 1, 1, 3, new CubeDeformation(0.0F))
                .texOffs(0, 27).mirror(false).addBox(-4.5F, -6.3F, 4.6F, 9, 4, 1, new CubeDeformation(0.1F))
                .texOffs(0, 16).mirror(false).addBox(-4.5F, -2.7F, -4.5F, 9, 2, 9, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(56, 0).mirror(false).addBox(-4.0F, 0.0F, -2.0F, 8, 11, 4, new CubeDeformation(0.5F))
                .texOffs(46, 27).mirror(false).addBox(-3.0F, -0.6F, -4.6F, 6, 2, 2, new CubeDeformation(0.0F))
                .texOffs(72, 27).mirror(false).addBox(-2.0F, 1.4F, -3.6F, 4, 1, 1, new CubeDeformation(0.0F))
                .texOffs(82, 27).mirror(false).addBox(-1.0F, 2.4F, -3.6F, 2, 1, 1, new CubeDeformation(0.0F))
                .texOffs(88, 27).mirror(false).addBox(-3.0F, 8.9F, -3.2F, 6, 1, 1, new CubeDeformation(0.0F))
                .texOffs(88, 27).mirror(false).addBox(-3.0F, 8.9F, 2.2F, 6, 1, 1, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 0).mirror(false).addBox(-4.0F, -2.3F, -3.0F, 6, 10, 6, new CubeDeformation(0.0F))
                .texOffs(62, 27).mirror(false).addBox(-3.9F, -2.55F, -1.0F, 3, 1, 2, new CubeDeformation(0.0F))
                .texOffs(104, 16).mirror(false).addBox(-3.0F, 7.0F, -2.0F, 4, 3, 4, new CubeDeformation(0.7F)),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 0).mirror(true).addBox(-2.0F, -2.3F, -3.0F, 6, 10, 6, new CubeDeformation(0.0F))
                .texOffs(62, 27).mirror(true).addBox(0.9F, -2.55F, -1.0F, 3, 1, 2, new CubeDeformation(0.0F))
                .texOffs(104, 16).mirror(true).addBox(-1.0F, 7.0F, -2.0F, 4, 3, 4, new CubeDeformation(0.7F)),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(36, 16).mirror(false).addBox(-2.0F, 5.0F, -2.0F, 4, 7, 4, new CubeDeformation(0.4F))
                .texOffs(52, 16).mirror(false).addBox(-2.8F, 10.3F, -4.3F, 5, 2, 7, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(36, 16).mirror(true).addBox(-2.0F, 5.0F, -2.0F, 4, 7, 4, new CubeDeformation(0.4F))
                .texOffs(52, 16).mirror(true).addBox(-2.2F, 10.3F, -4.3F, 5, 2, 7, new CubeDeformation(0.0F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        body.addOrReplaceChild("skirt_r", CubeListBuilder.create()
                .texOffs(80, 0).mirror(false).addBox(-2.7F, -0.5F, -3.0F, 5, 9, 6, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.9F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("skirt_l", CubeListBuilder.create()
                .texOffs(80, 0).mirror(true).addBox(-2.3F, -0.5F, -3.0F, 5, 9, 6, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.9F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition inner() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 0).mirror(false).addBox(-4.0F, 7.0F, -2.0F, 8, 5, 4, new CubeDeformation(0.3F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 0).mirror(false).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.3F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 0).mirror(true).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.3F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
