package com.oppencraft.mutants.client;

import com.oppencraft.mutants.ModRegistry;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** A cube model exported by art/export.py: named bones (rest pivots) and textured quads, each stuck to one bone. */
public final class MeshData {
    public final String[] boneNames;
    public final int[] parent;
    public final float[] ox, oy, oz;
    public final int quadCount;
    public final short[] quadBone;
    public final boolean[] glow;
    public final float[] normals;   // 3 per quad
    public final float[] verts;     // 4 x (x,y,z,u,v) per quad
    private final Map<String, Integer> index = new HashMap<>();

    private MeshData(DataInputStream in) throws IOException {
        if (in.readInt() != 0x4F4D5554) throw new IOException("not a mutant mesh");
        int nb = in.readInt();
        boneNames = new String[nb]; parent = new int[nb]; ox = new float[nb]; oy = new float[nb]; oz = new float[nb];
        for (int i = 0; i < nb; i++) {
            boneNames[i] = in.readUTF(); parent[i] = in.readShort();
            ox[i] = in.readFloat(); oy[i] = in.readFloat(); oz[i] = in.readFloat();
            index.put(boneNames[i], i);
        }
        quadCount = in.readInt();
        quadBone = new short[quadCount]; glow = new boolean[quadCount]; normals = new float[quadCount * 3]; verts = new float[quadCount * 20];
        for (int q = 0; q < quadCount; q++) {
            quadBone[q] = in.readShort(); glow[q] = in.readByte() != 0;
            for (int k = 0; k < 3; k++) normals[q * 3 + k] = in.readFloat();
            for (int k = 0; k < 20; k++) verts[q * 20 + k] = in.readFloat();
        }
    }

    public int bone(String name) {
        Integer i = index.get(name);
        if (i == null) throw new IllegalArgumentException("no bone " + name);
        return i;
    }

    private static final Map<String, MeshData> CACHE = new HashMap<>();

    public static MeshData get(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            String path = "/assets/" + ModRegistry.id("x").getNamespace() + "/models/mesh/" + n + ".bin";
            try (InputStream raw = MeshData.class.getResourceAsStream(path)) {
                if (raw == null) throw new IOException("missing " + path);
                return new MeshData(new DataInputStream(new java.io.BufferedInputStream(raw)));
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        });
    }
}
