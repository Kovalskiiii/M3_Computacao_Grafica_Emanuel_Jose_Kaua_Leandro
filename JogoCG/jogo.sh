#!/usr/bin/env bash
# Build e execução do JogoCG sem Maven (só precisa de JDK 21+ e curl).
#
#   ./jogo.sh            -> baixa dependências (1a vez), compila e executa
#   ./jogo.sh run [args] -> idem, repassando argumentos ao jogo
#   ./jogo.sh build      -> só compila
#   ./jogo.sh deps       -> só baixa as bibliotecas para lib/
#   ./jogo.sh clean      -> apaga out/
#
# Variáveis úteis:
#   JOGO_WAYLAND=1   usa GLFW nativo Wayland (padrão: X11 via XWayland, mais estável)
set -euo pipefail
cd "$(dirname "$(readlink -f "$0")")"

LWJGL_VERSION=3.4.3
JOML_VERSION=1.10.8
MAVEN_URL=https://repo1.maven.org/maven2
LIB=lib
OUT=out

case "$(uname -m)" in
    x86_64)  NATIVES=natives-linux ;;
    aarch64) NATIVES=natives-linux-arm64 ;;
    *) echo "Arquitetura não suportada: $(uname -m)"; exit 1 ;;
esac

baixar() { # grupo artefato versão [classifier]
    local grupo="$1" art="$2" ver="$3" cls="${4:-}"
    local nome="$art-$ver${cls:+-$cls}.jar"
    local caminho="${grupo//.//}/$art/$ver/$nome"
    [[ -f "$LIB/$nome" ]] && return 0
    if [[ -f "$HOME/.m2/repository/$caminho" ]]; then
        cp "$HOME/.m2/repository/$caminho" "$LIB/$nome"
        echo "  (cache ~/.m2) $nome"
    else
        echo "  baixando $nome"
        curl -fsSL -o "$LIB/$nome.part" "$MAVEN_URL/$caminho"
        mv "$LIB/$nome.part" "$LIB/$nome"
    fi
}

deps() {
    mkdir -p "$LIB"
    for m in lwjgl lwjgl-glfw lwjgl-opengl lwjgl-stb; do
        baixar org.lwjgl "$m" "$LWJGL_VERSION"
        baixar org.lwjgl "$m" "$LWJGL_VERSION" "$NATIVES"
    done
    baixar org.joml joml "$JOML_VERSION"
}

compilar() {
    command -v javac >/dev/null || { echo "javac não encontrado: sudo pacman -S jdk-openjdk"; exit 1; }
    rm -rf "$OUT"
    mkdir -p "$OUT"
    find src -name '*.java' > "$OUT/fontes.txt"
    javac --release 21 -encoding UTF-8 -Xlint:-options -d "$OUT" -cp "$LIB/*" @"$OUT/fontes.txt"
}

executar() {
    local flags=(--enable-native-access=ALL-UNNAMED)
    # JDK 23+ avisa sobre sun.misc.Unsafe (usado internamente pelo LWJGL); libera explicitamente
    local versao
    versao=$(java -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java.specification.version/{print $2}')
    [[ "${versao%%.*}" -ge 23 ]] && flags+=(--sun-misc-unsafe-memory-access=allow)
    exec java "${flags[@]}" -cp "$OUT:$LIB/*" jogo.Main "$@"
}

cmd="${1:-run}"
[[ $# -gt 0 ]] && shift
case "$cmd" in
    deps)  deps ;;
    build) deps; compilar ;;
    run)   deps; compilar; executar "$@" ;;
    clean) rm -rf "$OUT" ;;
    *) sed -n '2,13p' "$0"; exit 1 ;;
esac
