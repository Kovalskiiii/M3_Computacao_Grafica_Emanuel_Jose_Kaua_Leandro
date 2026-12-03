package jogo.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL20.*;

public class Shader {
    public final int id;
    private final Map<String, Integer> locais = new HashMap<>();

    public Shader(String vert, String frag) {
        int vs = compilar(Path.of("assets/shaders", vert), GL_VERTEX_SHADER);
        int fs = compilar(Path.of("assets/shaders", frag), GL_FRAGMENT_SHADER);
        id = glCreateProgram();
        glAttachShader(id, vs);
        glAttachShader(id, fs);
        glLinkProgram(id);
        if (glGetProgrami(id, GL_LINK_STATUS) == GL_FALSE) {
            throw new IllegalStateException("Erro ao linkar " + vert + "/" + frag + ":\n" + glGetProgramInfoLog(id));
        }
        glDetachShader(id, vs);
        glDetachShader(id, fs);
        glDeleteShader(vs);
        glDeleteShader(fs);
    }

    private static int compilar(Path arquivo, int tipo) {
        int s = glCreateShader(tipo);
        glShaderSource(s, ler(arquivo));
        glCompileShader(s);
        if (glGetShaderi(s, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new IllegalStateException("Erro ao compilar " + arquivo + ":\n" + glGetShaderInfoLog(s));
        }
        return s;
    }

    private static String ler(Path arquivo) {
        try {
            StringBuilder sb = new StringBuilder();
            for (String linha : Files.readAllLines(arquivo)) {
                String t = linha.trim();
                if (t.startsWith("#include")) {
                    String nome = t.substring(t.indexOf('"') + 1, t.lastIndexOf('"'));
                    sb.append(ler(arquivo.resolveSibling(nome)));
                } else {
                    sb.append(linha).append('\n');
                }
            }
            return sb.toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Não achei o shader " + arquivo.toAbsolutePath(), e);
        }
    }

    public void usar() { glUseProgram(id); }

    private int local(String nome) {
        return locais.computeIfAbsent(nome, n -> glGetUniformLocation(id, n));
    }

    public void set(String nome, Matrix4f m) {
        try (MemoryStack st = MemoryStack.stackPush()) {
            glUniformMatrix4fv(local(nome), false, m.get(st.mallocFloat(16)));
        }
    }

    public void set(String nome, Vector3f v) { glUniform3f(local(nome), v.x, v.y, v.z); }
    public void set(String nome, Vector4f v) { glUniform4f(local(nome), v.x, v.y, v.z, v.w); }
    public void set(String nome, float x, float y) { glUniform2f(local(nome), x, y); }
    public void set(String nome, float x, float y, float z) { glUniform3f(local(nome), x, y, z); }
    public void set(String nome, float x, float y, float z, float w) { glUniform4f(local(nome), x, y, z, w); }
    public void set(String nome, float v) { glUniform1f(local(nome), v); }
    public void set(String nome, int v) { glUniform1i(local(nome), v); }
}
