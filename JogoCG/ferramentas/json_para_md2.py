#!/usr/bin/env python3
"""
Converte modelos do Quake 2 exportados em JSON (tris.json do quake2 para navegador) de volta para
o formato binário MD2 (https://icculus.org/~phaethon/q3a/formats/md2-schoenblum.html).

O JSON guarda exatamente os campos do MD2 (quadros com escala/deslocamento, vértices em bytes,
índice da normal, triângulos e coordenadas de textura em pixels), então a conversão não perde nada.
Os "glcmds" (otimização de desenho do Quake original) não existem no JSON e ficam vazios: o jogo
não usa.

Uso:  python3 ferramentas/json_para_md2.py arquivo.json [mais.json ...]
Gera um .md2 ao lado de cada JSON (tris.json -> tris.md2) e confere relendo o arquivo gerado.
"""
import json
import struct
import sys
from pathlib import Path

CABECALHO = struct.Struct('<4s16i')  # ident, version e 16 inteiros (68 bytes)


def converter(entrada: Path) -> Path:
    d = json.loads(entrada.read_text())
    fr, tri = d['frames'], d['triangles']
    n_vert = fr['vertexCount']
    nomes = fr['names']
    n_quadros = len(nomes)
    st = d['textureCoordinates']
    n_st = len(st) // 2
    n_tri = len(tri['vertices']) // 3
    skins = d['skin']['names']
    tam_quadro = 40 + 4 * n_vert

    skins_b = b''.join((s + '.pcx').encode('ascii')[:63].ljust(64, b'\0') for s in skins)
    st_b = struct.pack(f'<{len(st)}h', *[int(v) for v in st])
    tri_b = b''.join(
        struct.pack('<6H', *tri['vertices'][t * 3:t * 3 + 3], *tri['textureCoordinates'][t * 3:t * 3 + 3])
        for t in range(n_tri))
    quadros_b = bytearray()
    for f in range(n_quadros):
        quadros_b += struct.pack('<6f', *fr['scale'][f * 3:f * 3 + 3], *fr['translate'][f * 3:f * 3 + 3])
        quadros_b += nomes[f].encode('ascii')[:15].ljust(16, b'\0')
        for v in range(n_vert):
            i = f * n_vert + v
            quadros_b += bytes(fr['vertices'][i * 3:i * 3 + 3]) + bytes([fr['normals'][i]])

    ofs_skins = CABECALHO.size
    ofs_st = ofs_skins + len(skins_b)
    ofs_tris = ofs_st + len(st_b)
    ofs_quadros = ofs_tris + len(tri_b)
    ofs_glcmds = ofs_quadros + len(quadros_b)
    ofs_fim = ofs_glcmds
    cab = CABECALHO.pack(b'IDP2', 8, d['skin']['width'], d['skin']['height'], tam_quadro,
                         len(skins), n_vert, n_st, n_tri, 0, n_quadros,
                         ofs_skins, ofs_st, ofs_tris, ofs_quadros, ofs_glcmds, ofs_fim)
    saida = entrada.with_suffix('.md2')
    saida.write_bytes(cab + skins_b + st_b + tri_b + bytes(quadros_b))
    conferir(saida, d)
    return saida


def conferir(arquivo: Path, d: dict) -> None:
    """Relê o MD2 gerado e compara campo a campo com o JSON."""
    b = arquivo.read_bytes()
    h = CABECALHO.unpack_from(b)
    assert h[0] == b'IDP2' and h[1] == 8
    _, _, sw, sh, tam, n_skins, n_vert, n_st, n_tri, _, n_q, _, o_st, o_tri, o_q, _, o_fim = h
    fr, tri = d['frames'], d['triangles']
    assert (sw, sh) == (d['skin']['width'], d['skin']['height'])
    assert len(b) == o_fim
    assert list(struct.unpack_from(f'<{n_st * 2}h', b, o_st)) == [int(v) for v in d['textureCoordinates']]
    tris = struct.unpack_from(f'<{n_tri * 6}H', b, o_tri)
    for t in range(n_tri):
        assert list(tris[t * 6:t * 6 + 3]) == tri['vertices'][t * 3:t * 3 + 3]
        assert list(tris[t * 6 + 3:t * 6 + 6]) == tri['textureCoordinates'][t * 3:t * 3 + 3]
    for f in range(n_q):
        o = o_q + f * tam
        esc_desl = struct.unpack_from('<6f', b, o)
        esperado = fr['scale'][f * 3:f * 3 + 3] + fr['translate'][f * 3:f * 3 + 3]
        assert all(abs(a - e) <= 1e-6 * max(1, abs(e)) for a, e in zip(esc_desl, esperado))
        assert b[o + 24:o + 40].split(b'\0')[0].decode() == fr['names'][f]
        for v in range(n_vert):
            i = f * n_vert + v
            assert list(b[o + 40 + v * 4:o + 43 + v * 4]) == fr['vertices'][i * 3:i * 3 + 3]
            assert b[o + 43 + v * 4] == fr['normals'][i]


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for a in sys.argv[1:]:
        s = converter(Path(a))
        print(f'{a} -> {s} ({s.stat().st_size} bytes, conferido)')
