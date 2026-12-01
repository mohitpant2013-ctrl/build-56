package dev.fyredeft.deftfps.optimization.mesh;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL15;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** OpenGL 2.1-compatible VBO/IBO storage. All methods require the render thread. */
public final class GpuSectionMesh {
    private final int vertexBuffer;
    private final int indexBuffer;
    private final int indexCount;
    private final int byteSize;

    private GpuSectionMesh(int vertexBuffer, int indexBuffer, int indexCount, int byteSize) {
        this.vertexBuffer = vertexBuffer;
        this.indexBuffer = indexBuffer;
        this.indexCount = indexCount;
        this.byteSize = byteSize;
    }

    public static GpuSectionMesh upload(SectionMeshData mesh) {
        float[] positions = mesh.copyPositions();
        int[] indices = mesh.copyIndices();
        FloatBuffer vertices = BufferUtils.createFloatBuffer(positions.length);
        vertices.put(positions).flip();
        IntBuffer elements = BufferUtils.createIntBuffer(indices.length);
        elements.put(indices).flip();

        int vbo = GL15.glGenBuffers();
        int ibo = GL15.glGenBuffers();
        try {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertices, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, elements, GL15.GL_STATIC_DRAW);
            return new GpuSectionMesh(vbo, ibo, indices.length,
                    positions.length * 4 + indices.length * 4);
        } catch (RuntimeException | Error failure) {
            GL15.glDeleteBuffers(vbo);
            GL15.glDeleteBuffers(ibo);
            throw failure;
        } finally {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        }
    }

    public int vertexBuffer() { return vertexBuffer; }
    public int indexBuffer() { return indexBuffer; }
    public int indexCount() { return indexCount; }
    public int byteSize() { return byteSize; }

    public void destroy() {
        GL15.glDeleteBuffers(vertexBuffer);
        GL15.glDeleteBuffers(indexBuffer);
    }
}
