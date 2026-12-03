package jogo.engine;

import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL30.glGenerateMipmap;
import static org.lwjgl.stb.STBImage.*;

/** A imagem é invertida na vertical ao carregar: v = 0 é a base. */
public class Textura {
    public final int id;
    public final int largura, altura;

    /** MIPMAP: filtro linear com mipmaps (padrão); PIXELADO: "nearest" sem mipmap (ícones, atlas do mapa);
     *  LINEAR: linear sem mipmap (lightmap: mipmap misturaria blocos vizinhos do atlas). */
    public enum Filtro { MIPMAP, PIXELADO, LINEAR }

    public Textura(String arquivo, boolean repetir) {
        this(arquivo, repetir, Filtro.MIPMAP);
    }

    public Textura(String arquivo, boolean repetir, boolean pixelado) {
        this(arquivo, repetir, pixelado ? Filtro.PIXELADO : Filtro.MIPMAP);
    }

    public Textura(String arquivo, boolean repetir, Filtro filtro) {
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), c = st.mallocInt(1);
            stbi_set_flip_vertically_on_load(true);
            ByteBuffer px = stbi_load(arquivo, w, h, c, 4);
            if (px == null) throw new RuntimeException("Erro ao carregar " + arquivo + ": " + stbi_failure_reason());
            largura = w.get(0);
            altura = h.get(0);
            id = criar(largura, altura, px, repetir, filtro);
            stbi_image_free(px);
        }
    }

    /** Textura 1x1 de uma cor só. */
    public static Textura cor(int r, int g, int b) {
        ByteBuffer px = ByteBuffer.allocateDirect(4).put((byte) r).put((byte) g).put((byte) b).put((byte) 255).flip();
        return new Textura(criar(1, 1, px, true, Filtro.PIXELADO), 1, 1);
    }

    /**
     * Máscara em tons de cinza (0..255 por pixel, linha 0 primeiro), com filtro linear e borda
     * esticada: amostrada entre dois pixels dá valores intermediários, o que suaviza o contorno.
     */
    public static Textura mascara(byte[] valores, int w, int h) {
        ByteBuffer px = ByteBuffer.allocateDirect(w * h * 4);
        for (byte v : valores) px.put(v).put(v).put(v).put((byte) 255);
        px.flip();
        return new Textura(criar(w, h, px, false, Filtro.MIPMAP), w, h);
    }

    private Textura(int id, int w, int h) {
        this.id = id;
        this.largura = w;
        this.altura = h;
    }

    private static int criar(int w, int h, ByteBuffer px, boolean repetir, Filtro filtro) {
        int id = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, id);
        int wrap = repetir ? GL_REPEAT : GL_CLAMP_TO_EDGE;
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, wrap);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, wrap);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, switch (filtro) {
            case MIPMAP -> GL_LINEAR_MIPMAP_LINEAR;
            case PIXELADO -> GL_NEAREST;
            case LINEAR -> GL_LINEAR;
        });
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filtro == Filtro.PIXELADO ? GL_NEAREST : GL_LINEAR);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            glTexParameterf(GL_TEXTURE_2D, 0x84FE /* GL_TEXTURE_MAX_ANISOTROPY */, 8f);
        }
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, px);
        glGenerateMipmap(GL_TEXTURE_2D);
        return id;
    }

    public void usar(int unidade) {
        glActiveTexture(GL_TEXTURE0 + unidade);
        glBindTexture(GL_TEXTURE_2D, id);
    }
}
