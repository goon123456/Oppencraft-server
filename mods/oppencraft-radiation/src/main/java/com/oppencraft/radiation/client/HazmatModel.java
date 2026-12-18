package com.oppencraft.radiation.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

@SuppressWarnings("unused")
public final class HazmatModel {
    private HazmatModel() {}

    public static LayerDefinition outer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).mirror(false).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, new CubeDeformation(1.0F))
                .texOffs(42, 32).mirror(false).addBox(-3.5F, -6.6F, -5.6F, 7, 4, 1, new CubeDeformation(0.0F))
                .texOffs(0, 38).mirror(false).addBox(-1.5F, -2.8F, -6.6F, 3, 3, 2, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).mirror(false).addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, new CubeDeformation(1.01F))
                .texOffs(0, 32).mirror(false).addBox(-4.0F, 9.0F, -2.0F, 8, 2, 4, new CubeDeformation(1.3F))
                .texOffs(26, 38).mirror(false).addBox(1.2F, 1.4F, -3.6F, 2, 3, 1, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).mirror(false).addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, new CubeDeformation(1.0F))
                .texOffs(10, 38).mirror(false).addBox(-3.0F, 6.5F, -2.0F, 4, 1, 4, new CubeDeformation(1.15F)),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 16).mirror(true).addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, new CubeDeformation(1.0F))
                .texOffs(10, 38).mirror(true).addBox(-1.0F, 6.5F, -2.0F, 4, 1, 4, new CubeDeformation(1.15F)),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(30, 16).mirror(false).addBox(-2.0F, 6.0F, -2.0F, 4, 6, 4, new CubeDeformation(1.0F))
                .texOffs(24, 32).mirror(false).addBox(-2.0F, 11.0F, -3.0F, 4, 1, 5, new CubeDeformation(1.05F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(30, 16).mirror(true).addBox(-2.0F, 6.0F, -2.0F, 4, 6, 4, new CubeDeformation(1.0F))
                .texOffs(24, 32).mirror(true).addBox(-2.0F, 11.0F, -3.0F, 4, 1, 5, new CubeDeformation(1.05F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        head.addOrReplaceChild("filter_r", CubeListBuilder.create()
                .texOffs(46, 16).mirror(false).addBox(-1.5F, -1.5F, -2.5F, 3, 3, 3, new CubeDeformation(0.0F))
                .texOffs(40, 38).mirror(false).addBox(-1.0F, -1.0F, -3.3F, 2, 2, 1, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-2.6F, -1.6F, -5.6F, 0.35F, 0.55F, 0.0F));
        head.addOrReplaceChild("filter_l", CubeListBuilder.create()
                .texOffs(46, 16).mirror(true).addBox(-1.5F, -1.5F, -2.5F, 3, 3, 3, new CubeDeformation(0.0F))
                .texOffs(40, 38).mirror(true).addBox(-1.0F, -1.0F, -3.3F, 2, 2, 1, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(2.6F, -1.6F, -5.6F, 0.35F, -0.55F, 0.0F));
        body.addOrReplaceChild("tank", CubeListBuilder.create()
                .texOffs(16, 16).mirror(false).addBox(-2.0F, 1.0F, 0.0F, 4, 9, 3, new CubeDeformation(0.0F))
                .texOffs(32, 38).mirror(false).addBox(-1.0F, -0.5F, 0.5F, 2, 2, 2, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition inner() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 0).mirror(false).addBox(-4.0F, 7.0F, -2.0F, 8, 5, 4, new CubeDeformation(0.5F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 0).mirror(false).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.5F))
                .texOffs(48, 0).mirror(false).addBox(-2.0F, 4.0F, -3.1F, 4, 3, 1, new CubeDeformation(0.0F))
                .texOffs(40, 0).mirror(false).addBox(-3.3F, 1.0F, -1.5F, 1, 3, 3, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 0).mirror(true).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.5F))
                .texOffs(48, 0).mirror(true).addBox(-2.0F, 4.0F, -3.1F, 4, 3, 1, new CubeDeformation(0.0F))
                .texOffs(40, 0).mirror(true).addBox(2.3F, 1.0F, -1.5F, 1, 3, 3, new CubeDeformation(0.0F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
