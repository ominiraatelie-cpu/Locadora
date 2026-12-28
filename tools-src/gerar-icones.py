#!/usr/bin/env python3
"""Gera os ícones da Locadora (marquise de cinema neon) sem dependências.

Correção 2026-12-28 (bordas brancas no launcher): a versão anterior desenhava
um retângulo arredondado sobre fundo transparente; os cantos transparentes
eram preenchidos de branco pelo launcher. Agora o fundo escuro (vinho do app)
preenche 100% do canvas, sem transparência e sem margem, e a arte (moldura,
lâmpadas e letra L) fica dentro da zona segura central (~66%), para não ser
cortada quando o launcher recorta em círculo/squircle.

Também gera o foreground do adaptive icon (transparente, arte na zona segura)
e a prévia grande, se pedido.

Uso: python3 gerar-icones.py [pasta_res] [previa.png]
"""
import os, struct, sys, zlib

# Cores do app (letreiro neon sobre vinho escuro)
FUNDO_TOPO = (92, 22, 22)      # #5C1616
FUNDO_BASE = (42, 10, 13)      # #2A0A0D
PAINEL = (61, 15, 18)          # #3D0F12
BORDA = (255, 179, 0)          # #FFB300
LAMPADA = (255, 215, 106)      # #FFD76A
LETRA = (255, 233, 176)        # #FFE9B0
CONTORNO = (255, 140, 0)       # #FF8C00

SS = 4  # supersampling p/ antialiasing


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


def _lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _desenhar(S, com_fundo):
    """Desenha em resolução S (já supersampled). Coordenadas em fração do canvas.
    Arte inteira dentro de 0.17–0.83 (zona segura do adaptive icon)."""
    if com_fundo:
        px = [[_lerp(FUNDO_TOPO, FUNDO_BASE, y / max(1, S - 1)) + (255,)
               for _ in range(S)] for y in range(S)]
    else:
        px = [[(0, 0, 0, 0)] * S for _ in range(S)]

    def rect(x0, y0, x1, y1, cor):
        for y in range(max(0, int(y0 * S)), min(S, int(y1 * S))):
            for x in range(max(0, int(x0 * S)), min(S, int(x1 * S))):
                px[y][x] = cor + (255,)

    def circulo(cx, cy, r, cor):
        for y in range(max(0, int((cy - r) * S)), min(S, int((cy + r) * S) + 1)):
            for x in range(max(0, int((cx - r) * S)), min(S, int((cx + r) * S) + 1)):
                if (x / S - cx) ** 2 + (y / S - cy) ** 2 <= r * r:
                    px[y][x] = cor + (255,)

    # Painel da marquise + moldura dourada (dentro da zona segura)
    rect(0.195, 0.195, 0.805, 0.805, PAINEL)
    esp = 0.020
    rect(0.195, 0.195, 0.805, 0.195 + esp, BORDA)
    rect(0.195, 0.805 - esp, 0.805, 0.805, BORDA)
    rect(0.195, 0.195, 0.195 + esp, 0.805, BORDA)
    rect(0.805 - esp, 0.195, 0.805, 0.805, BORDA)

    # Lâmpadas ao longo da parte interna da moldura
    ini, fim, n = 0.255, 0.745, 9
    pts = []
    for i in range(n):
        t = ini + (fim - ini) * i / (n - 1)
        pts += [(t, 0.255), (t, 0.745)]
    for i in range(1, 4):
        t = ini + (fim - ini) * i / 4
        pts += [(0.255, t), (0.745, t)]
    for cx, cy in pts:
        circulo(cx, cy, 0.021, CONTORNO)   # halo
        circulo(cx, cy, 0.015, LAMPADA)

    # Letra L com contorno laranja (desenha maior atrás, menor na frente)
    def letra(margem, cor):
        x0, y0, x1, y1, e = 0.415, 0.345, 0.615, 0.665, 0.090
        rect(x0 - margem, y0 - margem, x0 + e + margem, y1 + margem, cor)
        rect(x0 - margem, y1 - e - margem, x1 + margem, y1 + margem, cor)

    letra(0.012, CONTORNO)
    letra(0.0, LETRA)
    return px


def _reduzir(px, S, tamanho):
    """Downscale por média de blocos (SS x SS) -> antialiasing."""
    f = S // tamanho
    out = []
    for y in range(tamanho):
        linha = []
        for x in range(tamanho):
            acc = [0, 0, 0, 0]
            for dy in range(f):
                for dx in range(f):
                    p = px[y * f + dy][x * f + dx]
                    for i in range(4):
                        acc[i] += p[i]
            linha.append(tuple(round(v / (f * f)) for v in acc))
        out.append(linha)
    return out


def icone(tamanho, com_fundo=True):
    S = tamanho * SS
    return png(_reduzir(_desenhar(S, com_fundo), S, tamanho), tamanho, tamanho)


if __name__ == '__main__':
    res = sys.argv[1] if len(sys.argv) > 1 else 'app/res'
    for nome, tam in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96),
                      ('xxhdpi', 144), ('xxxhdpi', 192)]:
        pasta = os.path.join(res, 'mipmap-' + nome)
        os.makedirs(pasta, exist_ok=True)
        dados = icone(tam, com_fundo=True)  # fundo escuro até as bordas, sem transparência
        for arq in ('ic_launcher.png', 'ic_launcher_round.png'):
            with open(os.path.join(pasta, arq), 'wb') as f:
                f.write(dados)
    # Foreground do adaptive icon: 432x432 (108dp @ xxxhdpi), transparente,
    # arte na zona segura central; o fundo vem da cor do adaptive icon.
    pasta = os.path.join(res, 'drawable-xxxhdpi')
    os.makedirs(pasta, exist_ok=True)
    with open(os.path.join(pasta, 'ic_launcher_foreground.png'), 'wb') as f:
        f.write(icone(432, com_fundo=False))
    if len(sys.argv) > 2:  # prévia grande
        with open(sys.argv[2], 'wb') as f:
            f.write(icone(1024, com_fundo=True))
    print('ícones gerados em', res)
