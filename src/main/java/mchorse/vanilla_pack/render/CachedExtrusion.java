package mchorse.vanilla_pack.render;

import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

import java.nio.ByteBuffer;

public class CachedExtrusion
{
    /* 6 vertices * (3f vertex + 3f normal + 2f uv) */
    private static final int BYTES_PER_VERTEX = (3 * 4 + 3 * 4 + 2 * 4);
    private static final int BYTES_PER_QUAD = 6 * BYTES_PER_VERTEX;

    private ResourceLocation texture;
    private int vertices;
    private int vbo;
    private ByteBuffer buffer;
    private float[] data;

    public CachedExtrusion(ResourceLocation texture, int w, int h)
    {
        this.texture = texture;
        this.data = new float[Math.min(w * h, 1024) * BYTES_PER_QUAD / 4];
    }

    public void addVertex(float x, float y, float z, float nx, float ny, float nz, float u, float v)
    {
        int i = this.vertices * BYTES_PER_VERTEX / 4;

        if (i + BYTES_PER_VERTEX / 4 > this.data.length)
        {
            this.data = Arrays.copyOf(this.data, this.data.length * 2);
        }

        this.data[i] = x;
        this.data[i + 1] = y;
        this.data[i + 2] = z;

        this.data[i + 3] = nx;
        this.data[i + 4] = ny;
        this.data[i + 5] = nz;

        this.data[i + 6] = u;
        this.data[i + 7] = v;

        this.vertices += 1;
    }

    /**
     * Upload the vertices to the video memory
     *
     * Off-heap memory is allocated only here, with the exact size, and it isn't kept
     * afterwards. It used to be reserved for the worst case and stay there until the exit.
     */
    public void flush()
    {
        this.buffer = BufferUtils.createByteBuffer(this.vertices * BYTES_PER_VERTEX);
        this.buffer.asFloatBuffer().put(this.data, 0, this.vertices * BYTES_PER_VERTEX / 4);

        this.vbo = GL15.glGenBuffers();

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, this.buffer, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        this.buffer = null;
        this.data = null;
    }

    /**
     * Free the video memory
     */
    public void delete()
    {
        if (this.vbo != 0)
        {
            GL15.glDeleteBuffers(this.vbo);

            this.vbo = 0;
            this.vertices = 0;
        }
    }

    public void render()
    {
        if (this.vbo == 0)
        {
            return;
        }

        GlStateManager.disableCull();

        Minecraft.getMinecraft().renderEngine.bindTexture(this.texture);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vbo);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, BYTES_PER_VERTEX, 0);
        GL11.glNormalPointer(GL11.GL_FLOAT, BYTES_PER_VERTEX, 3 * 4);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, BYTES_PER_VERTEX, 6 * 4);

        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

        /* Render with index buffer */
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, this.vertices);

        /* Unbind the buffer. REQUIRED to avoid OpenGL crash */
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

        GlStateManager.enableCull();
    }
}