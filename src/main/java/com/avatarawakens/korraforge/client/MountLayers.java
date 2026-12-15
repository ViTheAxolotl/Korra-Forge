package com.avatarawakens.korraforge.client;

import com.avatarawakens.korraforge.KorraForge;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** The mount models (1.2.0), generated from the approved box designs (scratchpad mounts/gen_models.py). */
public final class MountLayers {
    private MountLayers() {}

    public static final ModelLayerLocation CLOUD_BISON = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cloud_bison"), "main");
    public static final ModelLayerLocation CLOUD_BISON_ARMOR = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cloud_bison"), "armor");
    public static final ModelLayerLocation CLOUD_BISON_SADDLE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cloud_bison"), "saddle");
    public static final ModelLayerLocation CLOUD_BISON_HOWDAH = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cloud_bison"), "howdah");
    public static final ModelLayerLocation CLOUD_BISON_CRATE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cloud_bison"), "crate");
    /** Baby head offsets (y, z) for AgeableListModel. */
    public static final float[] CLOUD_BISON_BABY = {14.00f, 7.33f};
    public static LayerDefinition cloudBison() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -8.0f, -18.0f, 26, 20, 36).texOffs(112, 56).addBox(-12.0f, -13.0f, -18.0f, 24, 6, 16).texOffs(0, 56).addBox(-11.0f, -10.0f, -22.0f, 22, 21, 6), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);   // 2.14.4: no side bags; its chest is the crate layer
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(124, 0).addBox(-13.0f, -6.0f, 0.0f, 26, 12, 20), PartPose.offset(0.0f, 2.0f, 18.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(56, 56).addBox(-8.0f, -7.0f, -12.0f, 16, 14, 12).texOffs(132, 83).addBox(8.0f, -5.0f, -7.0f, 6, 3, 3).texOffs(108, 83).addBox(12.0f, -11.0f, -7.0f, 3, 6, 3).texOffs(150, 83).addBox(-14.0f, -5.0f, -7.0f, 6, 3, 3).texOffs(120, 83).addBox(-15.0f, -11.0f, -7.0f, 3, 6, 3), PartPose.offset(0.0f, 2.0f, -22.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(192, 56).addBox(-4.0f, 0.0f, -4.0f, 8, 12, 8), PartPose.offset(-8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(224, 56).addBox(-4.0f, 0.0f, -4.0f, 8, 12, 8), PartPose.offset(8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(0, 83).addBox(-4.0f, 0.0f, -4.0f, 8, 12, 8), PartPose.offset(-8.0f, 12.0f, -12.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(32, 83).addBox(-4.0f, 0.0f, -4.0f, 8, 12, 8), PartPose.offset(8.0f, 12.0f, -12.0f));
        return LayerDefinition.create(mesh, 256, 112);
    }
    public static LayerDefinition cloudBisonArmor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -8.0f, -18.0f, 26, 20, 36, new CubeDeformation(0.4f)).texOffs(112, 56).addBox(-12.0f, -13.0f, -18.0f, 24, 6, 16, new CubeDeformation(0.4f)).texOffs(0, 56).addBox(-11.0f, -10.0f, -22.0f, 22, 21, 6, new CubeDeformation(0.4f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, 18.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(56, 56).addBox(-8.0f, -7.0f, -12.0f, 16, 14, 12, new CubeDeformation(0.4f)), PartPose.offset(0.0f, 2.0f, -22.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, -12.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, -12.0f));
        return LayerDefinition.create(mesh, 256, 112);
    }
    /** The saddle drawn over armor (2.14.2): the armor layer's boxes, a little bigger, so the saddle sits on top of the plates. */
    public static LayerDefinition cloudBisonSaddle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0f, -8.0f, -18.0f, 26, 20, 36, new CubeDeformation(0.9f)).texOffs(112, 56).addBox(-12.0f, -13.0f, -18.0f, 24, 6, 16, new CubeDeformation(0.9f)).texOffs(0, 56).addBox(-11.0f, -10.0f, -22.0f, 22, 21, 6, new CubeDeformation(0.9f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, 18.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(56, 56).addBox(-8.0f, -7.0f, -12.0f, 16, 14, 12, new CubeDeformation(0.9f)), PartPose.offset(0.0f, 2.0f, -22.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, -12.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, -12.0f));
        return LayerDefinition.create(mesh, 256, 112);
    }
    /** 2.14.4: the howdah's raised rails and backrest (drawn whenever it is saddled, with cloud_bison_saddle.png; bison_howdah.py). */
    public static LayerDefinition cloudBisonHowdah() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(216, 0).addBox(-13.5f, -14.4f, -2.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(-13.5f, -12.4f, 1.0f, 2.0f, 4.0f, 3.0f).texOffs(216, 0).addBox(-13.5f, -14.4f, 4.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(-13.5f, -12.4f, 7.0f, 2.0f, 4.0f, 3.0f).texOffs(216, 0).addBox(-13.5f, -14.4f, 10.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(11.5f, -14.4f, -2.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(11.5f, -12.4f, 1.0f, 2.0f, 4.0f, 3.0f).texOffs(216, 0).addBox(11.5f, -14.4f, 4.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(11.5f, -12.4f, 7.0f, 2.0f, 4.0f, 3.0f).texOffs(216, 0).addBox(11.5f, -14.4f, 10.0f, 2.0f, 6.0f, 3.0f).texOffs(216, 0).addBox(-5.5f, -17.4f, 13.0f, 11.0f, 9.0f, 2.0f).texOffs(216, 0).addBox(-13.5f, -14.4f, 13.0f, 8.0f, 6.0f, 2.0f).texOffs(216, 0).addBox(5.5f, -14.4f, 13.0f, 8.0f, 6.0f, 2.0f), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, 18.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, -22.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, -12.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, -12.0f));
        return LayerDefinition.create(mesh, 256, 112);
    }
    /** 2.14.4: its chest is a lashed crate on its back behind the howdah (cloud_bison_chest.png), shown only with a chest on. */
    public static LayerDefinition cloudBisonCrate() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -16.4f, 15.3f, 18.0f, 8.0f, 5.0f), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, 18.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 2.0f, -22.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, 12.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 12.0f, -12.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 12.0f, -12.0f));
        return LayerDefinition.create(mesh, 64, 32);
    }


    public static final ModelLayerLocation TUNDRA_HOUND = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "tundra_hound"), "main");
    public static final ModelLayerLocation TUNDRA_HOUND_ARMOR = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "tundra_hound"), "armor");
    public static final ModelLayerLocation TUNDRA_HOUND_SADDLE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "tundra_hound"), "saddle");
    /** Baby head offsets (y, z) for AgeableListModel. */
    public static final float[] TUNDRA_HOUND_BABY = {14.83f, 4.33f};
    public static LayerDefinition tundraHound() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, 0.0f, -12.0f, 14, 12, 24), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create().texOffs(0, 36).addBox(-6.0f, -2.0f, -14.0f, 12, 13, 4).texOffs(0, 53).addBox(7.0f, 2.0f, -4.0f, 3, 8, 8).texOffs(22, 53).addBox(-10.0f, 2.0f, -4.0f, 3, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(44, 53).addBox(-2.0f, -2.0f, 0.0f, 4, 4, 10), PartPose.offset(0.0f, 4.0f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(76, 0).addBox(-5.0f, -4.5f, -9.0f, 10, 9, 9).texOffs(72, 53).addBox(-3.0f, 0.5f, -14.0f, 6, 4, 5).texOffs(94, 53).addBox(2.0f, -7.5f, -4.0f, 3, 3, 2).texOffs(104, 53).addBox(-5.0f, -7.5f, -4.0f, 3, 3, 2), PartPose.offset(0.0f, -0.5f, -13.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(32, 36).addBox(-2.5f, 0.0f, -2.5f, 5, 12, 5), PartPose.offset(-4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(52, 36).addBox(-2.5f, 0.0f, -2.5f, 5, 12, 5), PartPose.offset(4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(72, 36).addBox(-2.5f, 0.0f, -2.5f, 5, 12, 5), PartPose.offset(-4.5f, 12.0f, -8.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(92, 36).addBox(-2.5f, 0.0f, -2.5f, 5, 12, 5), PartPose.offset(4.5f, 12.0f, -8.5f));
        return LayerDefinition.create(mesh, 128, 80);
    }
    public static LayerDefinition tundraHoundArmor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, 0.0f, -12.0f, 14, 12, 24, new CubeDeformation(0.4f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 4.0f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(76, 0).addBox(-5.0f, -4.5f, -9.0f, 10, 9, 9, new CubeDeformation(0.4f)), PartPose.offset(0.0f, -0.5f, -13.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-4.5f, 12.0f, -8.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(4.5f, 12.0f, -8.5f));
        return LayerDefinition.create(mesh, 128, 80);
    }
    /** The saddle drawn over armor (2.14.2): the armor layer's boxes, a little bigger, so the saddle sits on top of the plates. */
    public static LayerDefinition tundraHoundSaddle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, 0.0f, -12.0f, 14, 12, 24, new CubeDeformation(0.9f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 4.0f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(76, 0).addBox(-5.0f, -4.5f, -9.0f, 10, 9, 9, new CubeDeformation(0.9f)), PartPose.offset(0.0f, -0.5f, -13.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(4.5f, 12.0f, 8.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-4.5f, 12.0f, -8.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(4.5f, 12.0f, -8.5f));
        return LayerDefinition.create(mesh, 128, 80);
    }

    public static final ModelLayerLocation BURROW_BADGER = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "burrow_badger"), "main");
    public static final ModelLayerLocation BURROW_BADGER_ARMOR = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "burrow_badger"), "armor");
    public static final ModelLayerLocation BURROW_BADGER_SADDLE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "burrow_badger"), "saddle");
    /** Baby head offsets (y, z) for AgeableListModel. */
    public static final float[] BURROW_BADGER_BABY = {9.50f, 4.00f};
    public static LayerDefinition burrowBadger() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, 8.0f, -12.0f, 20, 12, 24), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create().texOffs(44, 36).addBox(10.0f, 10.0f, -4.0f, 3, 8, 8).texOffs(66, 36).addBox(-13.0f, 10.0f, -4.0f, 3, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(92, 55).addBox(-2.0f, -1.5f, 0.0f, 4, 3, 3), PartPose.offset(0.0f, 12.5f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 36).addBox(-6.0f, -4.5f, -10.0f, 12, 9, 10).texOffs(72, 55).addBox(-3.0f, -0.5f, -14.0f, 6, 5, 4), PartPose.offset(0.0f, 15.5f, -12.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(88, 36).addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6).texOffs(106, 55).addBox(-3.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(116, 55).addBox(-1.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(0, 67).addBox(1.0f, 4.0f, -7.0f, 1, 2, 4), PartPose.offset(-8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(0, 55).addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6).texOffs(10, 67).addBox(-3.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(20, 67).addBox(-1.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(30, 67).addBox(1.0f, 4.0f, -7.0f, 1, 2, 4), PartPose.offset(8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(24, 55).addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6).texOffs(40, 67).addBox(-3.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(50, 67).addBox(-1.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(60, 67).addBox(1.0f, 4.0f, -7.0f, 1, 2, 4), PartPose.offset(-8.0f, 18.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(48, 55).addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6).texOffs(70, 67).addBox(-3.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(80, 67).addBox(-1.0f, 4.0f, -7.0f, 1, 2, 4).texOffs(90, 67).addBox(1.0f, 4.0f, -7.0f, 1, 2, 4), PartPose.offset(8.0f, 18.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 80);
    }
    public static LayerDefinition burrowBadgerArmor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, 8.0f, -12.0f, 20, 12, 24, new CubeDeformation(0.4f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 12.5f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 36).addBox(-6.0f, -4.5f, -10.0f, 12, 9, 10, new CubeDeformation(0.4f)), PartPose.offset(0.0f, 15.5f, -12.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 18.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 18.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 80);
    }
    /** The saddle drawn over armor (2.14.2): the armor layer's boxes, a little bigger, so the saddle sits on top of the plates. */
    public static LayerDefinition burrowBadgerSaddle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, 8.0f, -12.0f, 20, 12, 24, new CubeDeformation(0.9f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 12.5f, 12.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 36).addBox(-6.0f, -4.5f, -10.0f, 12, 9, 10, new CubeDeformation(0.9f)), PartPose.offset(0.0f, 15.5f, -12.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(8.0f, 18.0f, 8.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-8.0f, 18.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(8.0f, 18.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 80);
    }

    public static final ModelLayerLocation CINDER_RHINO = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cinder_rhino"), "main");
    public static final ModelLayerLocation CINDER_RHINO_ARMOR = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cinder_rhino"), "armor");
    public static final ModelLayerLocation CINDER_RHINO_SADDLE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "cinder_rhino"), "saddle");
    /** Baby head offsets (y, z) for AgeableListModel. */
    public static final float[] CINDER_RHINO_BABY = {12.33f, 4.67f};
    public static LayerDefinition cinderRhino() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -2.0f, -14.0f, 18, 16, 28).texOffs(36, 82).addBox(-2.0f, -5.0f, 9.0f, 4, 3, 3).texOffs(50, 82).addBox(-2.0f, -5.0f, 3.0f, 4, 3, 3).texOffs(64, 82).addBox(-2.0f, -5.0f, -3.0f, 4, 3, 3).texOffs(78, 82).addBox(-2.0f, -5.0f, -9.0f, 4, 3, 3), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create().texOffs(72, 66).addBox(9.0f, 2.0f, -4.0f, 3, 8, 8).texOffs(94, 66).addBox(-12.0f, 2.0f, -4.0f, 3, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(48, 44).addBox(-3.0f, -2.5f, 0.0f, 6, 5, 12).texOffs(16, 82).addBox(-2.0f, 0.5f, 12.0f, 4, 3, 6), PartPose.offset(0.0f, 7.5f, 14.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 44).addBox(-6.0f, -5.0f, -12.0f, 12, 10, 12).texOffs(0, 82).addBox(-2.0f, -11.0f, -11.0f, 4, 8, 4).texOffs(92, 82).addBox(-1.0f, -8.0f, -5.0f, 2, 3, 2), PartPose.offset(0.0f, 7.0f, -14.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(84, 44).addBox(-3.0f, 0.0f, -3.0f, 6, 10, 6), PartPose.offset(-6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(0, 66).addBox(-3.0f, 0.0f, -3.0f, 6, 10, 6), PartPose.offset(6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(24, 66).addBox(-3.0f, 0.0f, -3.0f, 6, 10, 6), PartPose.offset(-6.0f, 14.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(48, 66).addBox(-3.0f, 0.0f, -3.0f, 6, 10, 6), PartPose.offset(6.0f, 14.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 96);
    }
    public static LayerDefinition cinderRhinoArmor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -2.0f, -14.0f, 18, 16, 28, new CubeDeformation(0.4f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 7.5f, 14.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 44).addBox(-6.0f, -5.0f, -12.0f, 12, 10, 12, new CubeDeformation(0.4f)), PartPose.offset(0.0f, 7.0f, -14.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-6.0f, 14.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(6.0f, 14.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 96);
    }
    /** The saddle drawn over armor (2.14.2): the armor layer's boxes, a little bigger, so the saddle sits on top of the plates. */
    public static LayerDefinition cinderRhinoSaddle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0f, -2.0f, -14.0f, 18, 16, 28, new CubeDeformation(0.9f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0f, 7.5f, 14.0f));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 44).addBox(-6.0f, -5.0f, -12.0f, 12, 10, 12, new CubeDeformation(0.9f)), PartPose.offset(0.0f, 7.0f, -14.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(6.0f, 14.0f, 9.0f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-6.0f, 14.0f, -9.0f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(6.0f, 14.0f, -9.0f));
        return LayerDefinition.create(mesh, 128, 96);
    }


    // ---- Lantern Stag (2.7.1): its own build, written by mobs/gen_stag2.py (with its textures): do not edit by hand ----
    public static final ModelLayerLocation LANTERN_STAG = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "lantern_stag"), "main");
    public static final ModelLayerLocation LANTERN_STAG_ARMOR = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "lantern_stag"), "armor");
    public static final ModelLayerLocation LANTERN_STAG_SADDLE = new ModelLayerLocation(new ResourceLocation(KorraForge.MODID, "lantern_stag"), "saddle");
    /** Baby head offsets (y, z) for AgeableListModel. */
    public static final float[] LANTERN_STAG_BABY = {12.00f, 4.00f};
    public static LayerDefinition lanternStag() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, 3f, -9f, 9f, 10f, 18f), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create().texOffs(74, 0).addBox(4.5f, 4f, -4f, 3f, 8f, 8f).texOffs(96, 0).addBox(-7.5f, 4f, -4f, 3f, 8f, 8f), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(70, 28).addBox(-1.5f, -0.5f, 0f, 3f, 3f, 3f), PartPose.offsetAndRotation(0.0f, 4.5f, 9.0f, 0.5f, 0.0f, 0.0f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 5.0f, -8.0f));
        head.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(54, 0).addBox(-2.5f, -12f, -2.5f, 5f, 13f, 5f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.5f, 0.0f, 0.0f));
        head.addOrReplaceChild("skull", CubeListBuilder.create().texOffs(0, 28).addBox(-2.5f, -2.5f, -6f, 5f, 5f, 6f).texOffs(82, 28).addBox(-1.5f, -0.5f, -9f, 3f, 3f, 3f).texOffs(48, 40).addBox(-4.5f, -4.5f, -2f, 2f, 3f, 1f).texOffs(54, 40).addBox(2.5f, -4.5f, -2f, 2f, 3f, 1f).texOffs(24, 40).addBox(-1.5f, -12f, -1f, 1f, 10f, 1f).texOffs(28, 40).addBox(0.5f, -12f, -1f, 1f, 10f, 1f).texOffs(32, 40).addBox(-1.5f, -9f, -4f, 1f, 1f, 3f).texOffs(40, 40).addBox(0.5f, -9f, -4f, 1f, 1f, 3f).texOffs(60, 40).addBox(-4.5f, -11f, -1f, 3f, 1f, 1f).texOffs(68, 40).addBox(1.5f, -11f, -1f, 3f, 1f, 1f).texOffs(76, 40).addBox(-3.5f, -14f, -1f, 1f, 3f, 1f).texOffs(80, 40).addBox(1.5f, -14f, -1f, 1f, 3f, 1f), PartPose.offsetAndRotation(0.0f, -11.0f, -6.0f, 0.35f, 0.0f, 0.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(22, 28).addBox(-1.5f, 0f, -1.5f, 3f, 9f, 3f).texOffs(94, 28).addBox(-1.5f, 9f, -1.5f, 3f, 2f, 3f), PartPose.offset(-3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(34, 28).addBox(-1.5f, 0f, -1.5f, 3f, 9f, 3f).texOffs(106, 28).addBox(-1.5f, 9f, -1.5f, 3f, 2f, 3f), PartPose.offset(3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(46, 28).addBox(-1.5f, 0f, -1.5f, 3f, 9f, 3f).texOffs(0, 40).addBox(-1.5f, 9f, -1.5f, 3f, 2f, 3f), PartPose.offset(-3.2f, 13.0f, -6.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(58, 28).addBox(-1.5f, 0f, -1.5f, 3f, 9f, 3f).texOffs(12, 40).addBox(-1.5f, 9f, -1.5f, 3f, 2f, 3f), PartPose.offset(3.2f, 13.0f, -6.5f));
        return LayerDefinition.create(mesh, 128, 96);
    }
    public static LayerDefinition lanternStagArmor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, 3f, -9f, 9f, 10f, 18f, new CubeDeformation(0.4f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 4.5f, 9.0f, 0.5f, 0.0f, 0.0f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 5.0f, -8.0f));
        head.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(54, 0).addBox(-2.5f, -12f, -2.5f, 5f, 13f, 5f, new CubeDeformation(0.5f)), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.5f, 0.0f, 0.0f));
        head.addOrReplaceChild("skull", CubeListBuilder.create().texOffs(0, 28).addBox(-2.5f, -2.5f, -6f, 5f, 5f, 6f, new CubeDeformation(0.5f)), PartPose.offsetAndRotation(0.0f, -11.0f, -6.0f, 0.35f, 0.0f, 0.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-3.2f, 13.0f, -6.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(3.2f, 13.0f, -6.5f));
        return LayerDefinition.create(mesh, 128, 96);
    }
    /** The saddle drawn over armor (2.14.2): the armor layer's boxes, a little bigger, so the saddle sits on top of the plates. */
    public static LayerDefinition lanternStagSaddle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, 3f, -9f, 9f, 10f, 18f, new CubeDeformation(0.9f)), PartPose.ZERO);
        body.addOrReplaceChild("chests", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 4.5f, 9.0f, 0.5f, 0.0f, 0.0f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 5.0f, -8.0f));
        head.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(54, 0).addBox(-2.5f, -12f, -2.5f, 5f, 13f, 5f, new CubeDeformation(1.0f)), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.5f, 0.0f, 0.0f));
        head.addOrReplaceChild("skull", CubeListBuilder.create().texOffs(0, 28).addBox(-2.5f, -2.5f, -6f, 5f, 5f, 6f, new CubeDeformation(1.0f)), PartPose.offsetAndRotation(0.0f, -11.0f, -6.0f, 0.35f, 0.0f, 0.0f));
        root.addOrReplaceChild("leg0", CubeListBuilder.create(), PartPose.offset(-3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(3.2f, 13.0f, 6.5f));
        root.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(-3.2f, 13.0f, -6.5f));
        root.addOrReplaceChild("leg3", CubeListBuilder.create(), PartPose.offset(3.2f, 13.0f, -6.5f));
        return LayerDefinition.create(mesh, 128, 96);
    }

}
