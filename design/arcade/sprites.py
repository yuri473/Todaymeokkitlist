#!/usr/bin/env python3
"""메뉴 배틀 픽셀 아케이드 그래픽 생성기.

글자 격자로 그린 픽셀 그림을 SVG로 바꾼다. 결과물:
  app/src/main/resources/static/img/arcade/sprites.svg  (<symbol> 모음, <use href="...#id">로 쓴다)
  app/src/main/resources/static/img/arcade/skyline.svg  (배경 밤거리)

다시 만들기: python3 design/arcade/sprites.py
'c'는 currentColor라서 쓰는 곳의 color를 따른다(아바타 옷·머리, 단색 아이콘).
"""
import random
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / 'app/src/main/resources/static/img/arcade'

PAL = {
    'k': '#1a0b2e',  # 외곽선
    'w': '#ffffff',
    'l': '#e9e2ff',  # 밝은 접시
    'g': '#a99ccf',  # 회색 그림자
    'y': '#ffd23f',  # 금색
    'Y': '#fff3b0',  # 금색 하이라이트
    'd': '#c98a00',  # 진한 금색
    'o': '#f0a238',  # 튀김
    'O': '#ffc46b',  # 튀김 하이라이트
    'b': '#9a5a1e',  # 갈색
    'B': '#6b3a12',
    'r': '#ff4d5e',  # 빨강
    'R': '#c42c3d',
    'p': '#ff5fa2',  # 분홍
    'n': '#45e0ff',  # 청록 네온
    'N': '#1d9fd0',
    'v': '#7b4dff',  # 보라
    'V': '#4a2aa8',
    'e': '#5cf08a',  # 초록
    'E': '#23a85a',
    's': '#ffd7b5',  # 피부
    'S': '#e8a982',
    'c': 'currentColor',
}


def rects(rows, ox=0, oy=0):
    """같은 색이 이어지는 가로 구간을 하나의 rect로 합친다."""
    out = []
    for y, row in enumerate(rows):
        x = 0
        while x < len(row):
            ch = row[x]
            if ch in '. ':
                x += 1
                continue
            x2 = x
            while x2 < len(row) and row[x2] == ch:
                x2 += 1
            out.append(f'<rect x="{x + ox}" y="{y + oy}" width="{x2 - x}" height="1" fill="{PAL[ch]}"/>')
            x = x2
    return ''.join(out)


def size(rows):
    return max(len(r) for r in rows), len(rows)


SPRITES = {}


def sprite(name, art):
    rows = [r for r in art.strip('\n').split('\n')]
    rows = [r.rstrip() for r in rows]
    SPRITES[name] = rows


# ---------------------------------------------------------------- 캐릭터 (제목 화면)
sprite('chicken', r'''
.........kkkkk..........
.......kkOOOOOkk........
......kOOOooooOOk.......
.....kOOoooooooook......
....kOOoooooooooook.....
....kOooooooooooook.....
...kOoookkooookkoook....
...kOookwkkoookwkook....
...kooookkooookkoook....
...koooooooooooooook....
...kooopooookoooopok....
...koooooookkoooooook...
....koooooooooooooook...
....kkoooooooooooook....
.....kkoooooooooookk....
.......kkooooooookk.....
.........kkkoookk.......
...........kwwwk........
..........kwwwwk........
.........kwwkkwwk.......
.........kwk..kwk.......
..........k....k........
''')

sprite('pizza', r'''
kkkkkkkkkkkkkkkkkkkkkk
kbbbBbbbbbbbbbbbBbbbbk
kbBbbbbbbbbbbbbbbbbBbk
kkYyyyyyyyyyyyyyyyyykk
.kyyrrryyyyyyyyrrryyk.
.kyrrrrryyyyyyrrrrryk.
..kyrrryykkyykkrrryk..
..kyyyyykwkyykwkyyyk..
...kyyyykkyyyykkyyk...
...kyyyyyyyyyyyyyyk...
....kyyyykkkkkyyyk....
....kyrryykRRkyrrk....
.....kyrryyyyyyrk.....
.....kyyyyyrryyyk.....
......kyyyrrrryk......
......kyyyyrryyk......
.......kyyyyyyk.......
.......kyyyyyyk.......
........kyyyyk........
........kyyyyk........
.........kyyk.........
.........kkkk.........
''')

# 사진이 없을 때 쓰는 빈 접시(음식 그림 대신 중립 표시)
sprite('plate', r'''
........kkkkkkkk........
.....kkklllllllllkkk....
....klllwwwwwwwwwlllk...
...kllwwwlllllllwwwllk..
..kllwwllggggggglllwwlk.
..klwwlggllllllllglwwlk.
.kllwlgllwwwwwwwllglwllk
.klwwlglwwwwwwwwwlglwwlk
.klwwlglwwwwwwwwwlglwwlk
.klwwlglwwwwwwwwwlglwwlk
.kllwlgllwwwwwwwllglwllk
..klwwlggllllllllglwwlk.
..kllwwllggggggglllwwlk.
...kllwwwlllllllwwwllk..
....klllwwwwwwwwwlllk...
.....kkklllllllllkkk....
.......gkkkkkkkkkg......
''')

# 참가자 아바타: 머리카락·옷은 currentColor(이름마다 다른 색)
sprite('avatar', r'''
....kkkkkkkk....
...kcccccccck...
..kccccccccccк..
..kcccssssccck..
..kccssssssscck.
..kcsskssksssck.
..kcsskssksssck.
..kcssssssssssk.
..kcsssSSssssk..
...ksssssssssk..
....kssssssk....
...kkkssssskkk..
..kccckkkkkccck.
.kccccccccccccck
.kccccccccccccck
.kkkkkkkkkkkkkkk
'''.replace('к', 'k'))

# ---------------------------------------------------------------- 종목 아이콘 (16x16)
sprite('g-five', r'''
......kkkk......
......kyyk......
....kkkkkkkk....
...kwwwwwwwwk...
..kwwwwkwwwwwk..
.kwwwwwkwwwwwwk.
.kwwwwwkwwwwwwk.
.kwwwwwkwwwwwwk.
.kwwwwwkkkkkwwk.
.kwwwwwwwwwwwwk.
.kwwwwwwwwwwwwk.
..kwwwwwwwwwwk..
...kwwwwwwwwk...
....kkkkkkkk....
''')

sprite('g-reaction', r'''
.........kkkk...
........kyyyk...
.......kyyyk....
......kyyyk.....
.....kyyyk......
....kyyyykkkk...
...kyyyyyyyyk...
...kkkkyyyyk....
......kyyyk.....
.....kyyyk......
....kyyyk.......
...kyyyk........
...kyyk.........
...kkk..........
''')

sprite('g-timing', r'''
.....kkkkkk.....
...kkrrrrrrkk...
..krrwwwwwwrrk..
.krwwrrrrrrwwrk.
.krwrrwwwwrrwrk.
krwrwwrrrrwwrwrk
krwrwrryyrrwrwrk
krwrwrryyrrwrwrk
krwrwwrrrrwwrwrk
.krwrrwwwwrrwrk.
.krwwrrrrrrwwrk.
..krrwwwwwwrrk..
...kkrrrrrrkk...
.....kkkkkk.....
''')

sprite('g-numbers', r'''
kkkkkkkkkkkkkkkk
knnnnkvvvvkppppk
knnnnkvvvvkppppk
knnnnkvvvvkppppk
knnnnkvvvvkppppk
kkkkkkkkkkkkkkkk
kvvvvkppppknnnnk
kvvvvkppppknnnnk
kvvvvkppppknnnnk
kvvvvkppppknnnnk
kkkkkkkkkkkkkkkk
kppppknnnnkvvvvk
kppppknnnnkvvvvk
kppppknnnnkvvvvk
kppppknnnnkvvvvk
kkkkkkkkkkkkkkkk
''')

# ---------------------------------------------------------------- 장식
sprite('crown', r'''
.k.....kk.....k.
kyk...kyyk...kyk
kyyk..kyyk..kyyk
kyyyk.kyyk.kyyyk
kyyyykyyyykyyyyk
kyyyyyyyyyyyyyyk
kyyryyyyyyyyryyk
kyyyyyynnyyyyyyk
kddddddddddddddk
kkkkkkkkkkkkkkkk
''')

sprite('trophy', r'''
..kkkkkkkkkkkk..
kkkyyyyyyyyyykkk
kyk.kYyyyyyyk.ky
kyk.kYyyyyyyk.ky
.kykkYyyyyyykyk.
..kkkyyyyyyykk..
....kyyyyyyk....
.....kyyyyk.....
......kddk......
......kyyk......
.....kyyyyk.....
....kkkkkkkk....
....kddddddk....
....kkkkkkkk....
''')

sprite('star', r'''
.....kk.....
....kyyk....
....kyyk....
kkkkkyykkkkk
kyyyyyyyyyyk
.kyyyyyyyyk.
..kyyyyyyk..
..kyyyyyyk..
.kyyykkyyyk.
.kyyk..kyyk.
.kkk....kkk.
''')

sprite('laurel', r'''
.....ke.
....keE.
...kek..
..keEk..
.kek.ke.
.keEkeE.
kek..kk.
keEkke..
kek.keE.
.kekk...
.keEke..
..kkeE..
...kk...
''')

# ---------------------------------------------------------------- 단색 아이콘 (currentColor)
sprite('i-back', r'''
....cc......
...ccc......
..cccc......
.ccccccccccc
cccccccccccc
.ccccccccccc
..cccc......
...ccc......
....cc......
''')

sprite('i-people', r'''
...ccc......
..ccccc.cc..
..ccccc.ccc.
..ccccc.ccc.
...ccc...c..
............
.ccccccc.cc.
ccccccccc.cc
ccccccccc.cc
ccccccccc.cc
''')

sprite('i-link', r'''
.......cccc.
......cc..cc
.....cc....c
.....c....cc
...c..c..cc.
..cc...ccc..
.cc..c...c..
cc....c..c..
c....cc.....
cc..cc......
.cccc.......
''')

sprite('i-check', r'''
..........cc
.........ccc
........ccc.
.......ccc..
cc....ccc...
ccc..ccc....
.ccccc......
..ccc.......
...c........
''')

sprite('i-plus', r'''
....cc....
....cc....
....cc....
cccccccccc
cccccccccc
....cc....
....cc....
....cc....
''')

sprite('i-search', r'''
..cccc......
.cc..cc.....
cc....cc....
c......c....
c......c....
cc....cc....
.cc..ccc....
..cccc.cc...
.......ccc..
........ccc.
.........cc.
''')

sprite('i-home', r'''
.....cc.....
....cccc....
...cccccc...
..cccccccc..
.cccccccccc.
cccccccccccc
.cc......cc.
.cc..cc..cc.
.cc..cc..cc.
.cc..cc..cc.
.cccccccccc.
''')

sprite('i-retry', r'''
...ccccc.c..
..cc....ccc.
.cc....cccc.
.c..........
cc..........
cc..........
cc.........c
.c........cc
.cc......cc.
..cc....cc..
...cccccc...
''')

sprite('i-lock', r'''
...cccc...
..cc..cc..
..c....c..
..c....c..
cccccccccc
cccccccccc
cccc..cccc
cccc..cccc
ccccc.cccc
cccccccccc
''')

sprite('i-wifi', r'''
..cccccccc..
.cc......cc.
cc..cccc..cc
...cc..cc...
..cc....cc..
....cccc....
...cc..cc...
.....cc.....
.....cc.....
''')

sprite('i-cart', r'''
cc..........
.c..........
.cccccccccc.
.cccccccccc.
..cccccccc..
..cccccccc..
...cccccc...
............
...cc..cc...
...cc..cc...
''')

sprite('i-swap', r'''
.......c....
.......cc...
cccccccccc..
.......cc...
.......c....
....c.......
...cc.......
..cccccccccc
...cc.......
....c.......
''')


def symbol(name, rows):
    w, h = size(rows)
    return f'<symbol id="{name}" viewBox="0 0 {w} {h}">{rects(rows)}</symbol>'


def write_sheet():
    body = ''.join(symbol(n, r) for n, r in SPRITES.items())
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" shape-rendering="crispEdges">'
           '<!-- generated by design/arcade/sprites.py -->' + body + '</svg>\n')
    (OUT / 'sprites.svg').write_text(svg, encoding='utf-8')


def write_skyline():
    """밤거리 실루엣. 폭 480, 높이 160 단위 격자, 아래 바닥과 이어진다."""
    rnd = random.Random(7)
    W, H = 240, 80
    parts = []
    # 뒤쪽 낮은 건물
    x = 0
    while x < W:
        w = rnd.randint(8, 18)
        h = rnd.randint(18, 40)
        parts.append(f'<rect x="{x}" y="{H - h}" width="{w}" height="{h}" fill="#2a1659"/>')
        x += w + rnd.randint(0, 2)
    # 앞쪽 건물과 창문
    x = -2
    while x < W:
        w = rnd.randint(14, 26)
        h = rnd.randint(26, 58)
        top = H - h
        parts.append(f'<rect x="{x}" y="{top}" width="{w}" height="{h}" fill="#1c0e3f"/>')
        parts.append(f'<rect x="{x}" y="{top}" width="{w}" height="1" fill="#3b2380"/>')
        for wy in range(top + 3, H - 4, 4):
            for wx in range(x + 2, x + w - 2, 3):
                if rnd.random() < 0.28:
                    col = rnd.choice(['#ffd23f', '#ffd23f', '#ff8fc4', '#7fe9ff', '#b79cff'])
                    parts.append(f'<rect x="{wx}" y="{wy}" width="1" height="2" fill="{col}" opacity="0.85"/>')
        # 가끔 네온 간판
        if rnd.random() < 0.35 and w > 16:
            col = rnd.choice(['#ff5fa2', '#45e0ff', '#ffd23f'])
            sx = x + rnd.randint(2, w - 10)
            sy = top + rnd.randint(4, 10)
            parts.append(f'<rect x="{sx}" y="{sy}" width="8" height="3" fill="none" stroke="{col}" stroke-width="1"/>')
        x += w + rnd.randint(1, 4)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" preserveAspectRatio="xMidYMax slice" '
           f'shape-rendering="crispEdges"><!-- generated by design/arcade/sprites.py -->{"".join(parts)}</svg>\n')
    (OUT / 'skyline.svg').write_text(svg, encoding='utf-8')


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    write_sheet()
    write_skyline()
    print('sprites:', ', '.join(SPRITES))
