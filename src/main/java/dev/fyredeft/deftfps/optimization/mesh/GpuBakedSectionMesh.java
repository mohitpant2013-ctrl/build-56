package dev.fyredeft.deftfps.optimization.mesh;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL15;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * GPU-resident baked block geometry for the eventual textured section draw path.
 * Upload and destruction must run on the render thread with a current GL context.
 *
 * This class deliberately does not draw: a draw path must also own render-layer,
 * atlas, tint, lightmap, camera transform and vanilla-buffer replacement semantics.
 */
public final class GpuBakedSectionMesh {
    private final int positionBuffer;
    private final int uvBuffer;
    private final int colorBuffer;
    private final int lightBuffer;
    private final int normalBuffer;
    private final int indexBuffer;
    private final int indexCount;
    private final int byteSize;

    private GpuBakedSectionMesh(int positionBuffer, int uvBuffer, int colorBuffer,
            int lightBuffer, int normalBuffer, int indexBuffer, int indexCount, int byteSize) {
        this.positionBuffer = positionBuffer;
        this.uvBuffer = uvBuffer;
        this.colorBuffer = colorBuffer;
        this.lightBuffer = lightBuffer;
        this.normalBuffer = normalBuffer;
        this.indexBuffer = indexBuffer;
        this.indexCount = indexCount;
        this.byteSize = byteSize;
    }

    public static GpuBakedSectionMesh upload(BakedSectionMeshData mesh) {
        if (mesh == null || mesh.quadCount() == 0) return null;

        float[] positions = mesh.copyPositions();
        float[] uv = mesh.copyUv();
        int[] colors = mesh.copyColors();
        int[] light = mesh.copyLight();
        int[] normals = mesh.copyNormals();
        int[] indices = mesh.copyIndices();

        int[] buffers = new int[6];
        try {
            for (int i = 0; i < buffers.length; i++) buffers[i] = GL15.glGenBuffers();
            uploadFloats(buffers[0], positions);
            uploadFloats(buffers[1], uv);
            uploadInts(buffers[2], colors);
            uploadInts(buffers[3], light);
            uploadInts(buffers[4], normals);
            uploadInts(GL15.GL_ELEMENT_ARRAY_BUFFER, buffers[5], indices);
            int bytes = (positions.length + uv.length) * 4
                    + (colors.length + light.length + normals.length + indices.length) * 4;
            return new GpuBakedSectionMesh(buffers[0], buffers[1], buffers[2],
                    buffers[3], buffers[4], buffers[5], indices.length, bytes);
        } catch (RuntimeException | Error failure) {
            for (int buffer : buffers) if (buffer != 0) GL15.glDeleteBuffers(buffer);
            throw failure;
        } finally {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        }
    }

    private static void uploadFloats(int id, float[] values) {
        FloatBuffer data = BufferUtils.createFloatBuffer(values.length);
        data.put(values).flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
    }

    private static void uploadInts(int id, int[] values) {
        IntBuffer data = BufferUtils.createIntBuffer(values.length);
        data.put(values).flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
    }

    private static void uploadInts(int target, int id, int[] values) {
        IntBuffer data = BufferUtils.createIntBuffer(values.length);
        data.put(values).flip();
        GL15.glBindBuffer(target, id);
        GL15.glBufferData(target, data, GL15.GL_STATIC_DRAW);
    }

    public int positionBuffer() { return positionBuffer; }
    public int uvBuffer() { return uvBuffer; }
    public int colorBuffer() { return colorBuffer; }
    public int lightBuffer() { return lightBuffer; }
    public int normalBuffer() { return normalBuffer; }
    public int indexBuffer() { return indexBuffer; }
    public int indexCount() { return indexCount; }
    public int byteSize() { return byteSize; }

    public void destroy() {
        GL15.glDeleteBuffers(positionBuffer);
        GL15.glDeleteBuffers(uvBuffer);
        GL15.glDeleteBuffers(colorBuffer);
        GL15.glDeleteBuffers(lightBuffer);
        GL15.glDeleteBuffers(normalBuffer);
        GL15.glDeleteBuffers(indexBuffer);
    }
}
