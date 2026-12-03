package jogo.engine;

import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.stb.STBImageWrite.stbi_flip_vertically_on_write;
import static org.lwjgl.stb.STBImageWrite.stbi_write_png;

public final class Captura {
    private Captura() {}

    public static void salvar(String arquivo, int largura, int altura) {
        ByteBuffer px = BufferUtils.createByteBuffer(largura * altura * 4);
        glPixelStorei(GL_PACK_ALIGNMENT, 1);
        glReadPixels(0, 0, largura, altura, GL_RGBA, GL_UNSIGNED_BYTE, px);
        for (int i = 3; i < px.capacity(); i += 4) px.put(i, (byte) 255); // ignora o alfa do framebuffer
        stbi_flip_vertically_on_write(true);
        if (stbi_write_png(arquivo, largura, altura, 4, px, largura * 4)) {
            System.out.println("Captura salva em " + arquivo);
        } else {
            System.err.println("Falha ao salvar " + arquivo);
        }
    }
}
