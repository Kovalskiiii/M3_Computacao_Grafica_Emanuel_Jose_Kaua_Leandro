# Build e execução do JogoCG no Windows sem Maven (só precisa de JDK 21+; o curl já vem no Windows 10/11).
#
#   .\jogo.bat               -> baixa dependências (1a vez), compila e executa
#   .\jogo.bat run [args]    -> idem, repassando argumentos ao jogo (ex.: run --mapa base1)
#   .\jogo.bat build         -> só compila
#   .\jogo.bat deps          -> só baixa as bibliotecas para lib\
#   .\jogo.bat clean         -> apaga out\
#
# (jogo.bat só chama este script com -ExecutionPolicy Bypass, para não precisar mudar a política do PowerShell)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$LWJGL_VERSION = '3.4.3'
$JOML_VERSION  = '1.10.8'
$MAVEN_URL     = 'https://repo1.maven.org/maven2'
$LIB = 'lib'
$OUT = 'out'

$NATIVES = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') { 'natives-windows-arm64' } else { 'natives-windows' }

function Baixar($grupo, $art, $ver, $cls = '') {
    $nome = if ($cls) { "$art-$ver-$cls.jar" } else { "$art-$ver.jar" }
    $destino = Join-Path $LIB $nome
    if (Test-Path -LiteralPath $destino) { return }
    $caminho = "$($grupo.Replace('.', '/'))/$art/$ver/$nome"
    $cache = Join-Path $HOME ".m2/repository/$caminho"
    if (Test-Path -LiteralPath $cache) {
        Copy-Item -LiteralPath $cache $destino
        Write-Host "  (cache .m2) $nome"
    } else {
        Write-Host "  baixando $nome"
        Invoke-WebRequest -UseBasicParsing -Uri "$MAVEN_URL/$caminho" -OutFile "$destino.part"
        Move-Item -LiteralPath "$destino.part" $destino -Force
    }
}

function Deps {
    New-Item -ItemType Directory -Force -Path $LIB | Out-Null
    foreach ($m in 'lwjgl', 'lwjgl-glfw', 'lwjgl-opengl', 'lwjgl-stb') {
        Baixar 'org.lwjgl' $m $LWJGL_VERSION
        Baixar 'org.lwjgl' $m $LWJGL_VERSION $NATIVES
    }
    Baixar 'org.joml' 'joml' $JOML_VERSION
}

function Exigir($cmd) {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        Write-Host "$cmd não encontrado. Instale um JDK 21 ou mais novo, por exemplo:"
        Write-Host "  winget install EclipseAdoptium.Temurin.21.JDK"
        Write-Host "e abra um terminal novo (para o PATH atualizar)."
        exit 1
    }
}

function Compilar {
    Exigir 'javac'
    if (Test-Path -LiteralPath $OUT) { Remove-Item -Recurse -Force -LiteralPath $OUT }
    New-Item -ItemType Directory -Force -Path $OUT | Out-Null
    # lista de fontes entre aspas e com "/" (o @arquivo do javac trata "\" como escape e quebra em espaços)
    $raiz = (Get-Location).Path
    $fontes = Get-ChildItem -Recurse -Filter *.java -Path src | ForEach-Object {
        '"' + $_.FullName.Substring($raiz.Length + 1).Replace('\', '/') + '"'
    }
    [IO.File]::WriteAllLines((Join-Path $raiz "$OUT/fontes.txt"), $fontes)
    & javac --release 21 -encoding UTF-8 -Xlint:-options -d $OUT -cp "$LIB/*" "@$OUT/fontes.txt"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

function Executar($argsJogo) {
    Exigir 'java'
    $flags = @('--enable-native-access=ALL-UNNAMED')
    # JDK 23+ avisa sobre sun.misc.Unsafe (usado internamente pelo LWJGL); libera explicitamente
    $props = & cmd /c "java -XshowSettings:properties -version 2>&1"
    $linha = $props | Where-Object { $_ -match 'java.specification.version' } | Select-Object -First 1
    if ($linha -and [int](($linha -split '=')[1].Trim().Split('.')[0]) -ge 23) {
        $flags += '--sun-misc-unsafe-memory-access=allow'
    }
    # no Windows o separador do classpath é ";"
    & java @flags -cp "$OUT;$LIB/*" jogo.Main @argsJogo
    exit $LASTEXITCODE
}

$cmd = if ($args.Count -gt 0) { $args[0] } else { 'run' }
$resto = if ($args.Count -gt 1) { $args[1..($args.Count - 1)] } else { @() }
switch ($cmd) {
    'deps'  { Deps }
    'build' { Deps; Compilar }
    'run'   { Deps; Compilar; Executar $resto }
    'clean' { if (Test-Path -LiteralPath $OUT) { Remove-Item -Recurse -Force -LiteralPath $OUT } }
    default { Get-Content -LiteralPath $PSCommandPath -TotalCount 8 | Select-Object -Skip 1; exit 1 }
}
