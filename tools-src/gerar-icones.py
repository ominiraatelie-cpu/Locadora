#!/usr/bin/env python3
"""Gera os ícones da Locadora (marquise de cinema neon) sem dependências.
Uso: python3 gerar-icones.py [pasta_res]"""
import os, struct, sys, zlib

def png(pixels, w, h):
    raw = b''.join(b'\x00' + b''.join(struct.pack('4B', *pixels[y][x]) for x in range(w))
                   for y in range(h))
    def chunk(tipo, dados):
        c = struct.pack('>I', len(dados)) + tipo + dados
        return c + struct.pack('>I', zlib.crc32(tipo + dados) & 0xffffffff)
    return (b'\x89PNG\r\n\x1a\n'
            + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(raw))
            + chunk(b'IEND', b''))

def icone(size):
    S = size
    px = [[(0, 0, 0, 0)] * S for _ in range(S)]
    fundo, borda, lampada, letra = (61,15,18,255), (255,183,0,255), (255,215,106,255), (255,233,176,255)
    raio = S // 6
    for y in range(S):
        for x in range(S):
            # retângulo arredondado
            cx = min(max(x, raio), S - raio - 1); cy = min(max(y, raio), S - raio - 1)
            if (x - cx) ** 2 + (y - cy) ** 2 <= raio ** 2:
                px[y][x] = fundo
    m = max(2, S // 18)
    for y in range(m, S - m):
        for x in range(m, S - m):
            if x < m + max(1, S // 40) or x >= S - m - max(1, S // 40) \
               or y < m + max(1, S // 40) or y >= S - m - max(1, S // 40):
                px[y][x] = borda
    # lâmpadas da marquise
    mm = S // 9; r = max(1, S // 42); n = 14; pts = []
    for i in range(n):
        t = i / (n - 1)
        pts.append((mm + t * (S - 2 * mm), mm)); pts.append((mm + t * (S - 2 * mm), S - mm))
    for i in range(1, 5):
        t = i / 5
        pts.append((mm, mm + t * (S - 2 * mm))); pts.append((S - mm, mm + t * (S - 2 * mm)))
    for cx, cy in pts:
        for y in range(int(cy - r), int(cy + r) + 1):
            for x in range(int(cx - r), int(cx + r) + 1):
                if 0 <= x < S and 0 <= y < S and (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    px[y][x] = lampada
    # letra L
    lx, ly, lw, lh, esp = int(S * 0.36), int(S * 0.28), int(S * 0.30), int(S * 0.44), max(2, int(S * 0.11))
    for y in range(ly, ly + lh):
        for x in range(lx, lx + esp):
            px[y][x] = letra
    for y in range(ly + lh - esp, ly + lh):
        for x in range(lx, lx + lw):
            px[y][x] = letra
    return png(px, S, S)

if __name__ == '__main__':
    res = sys.argv[1] if len(sys.argv) > 1 else 'app/res'
    for nome, tam in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
        pasta = os.path.join(res, 'mipmap-' + nome)
        os.makedirs(pasta, exist_ok=True)
        dados = icone(tam)
        for arq in ('ic_launcher.png', 'ic_launcher_round.png'):
            with open(os.path.join(pasta, arq), 'wb') as f:
                f.write(dados)
    print('ícones gerados em', res)
