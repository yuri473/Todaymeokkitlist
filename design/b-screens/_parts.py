# 시안 HTML 공통 조각 (build.py가 사용)
CSS = '../../app/src/main/resources/static/css/app.css'
ICON = '../../app/src/main/resources/static/img/icons.svg'
def head(title):
    return f'''<!DOCTYPE html>
<html lang="ko"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title><link rel="stylesheet" href="{CSS}"><link rel="stylesheet" href="_frame.css"></head>
<body class="board">
'''
def icon(n): return f'<svg class="icon" aria-hidden="true"><use href="{ICON}#{n}"/></svg>'
def topbar(lang=True):
    return ('<header class="topbar"><a href="#" class="brand"><span>오늘 뭐</span><span class="stamp-word">빼</span><span>?</span></a>'
            + (f'<a class="lang-btn" href="#">{icon("globe")}<span>English</span></a>' if lang else '') + '</header>')
def tabbar(active):
    items = [('group','group','모임'),('history','history','내 기록'),('home','home','홈'),('game','game','게임'),('profile','user','프로필')]
    out = ['<nav class="tabbar" aria-label="주요 메뉴">']
    for key, ic, label in items:
        cur = ' aria-current="page"' if key == active else ''
        if key == 'home':
            out.append(f'<a href="#" class="home"{cur}><span class="icon-wrap">{icon(ic)}</span><span>{label}</span></a>')
        else:
            out.append(f'<a href="#"{cur}>{icon(ic)}<span>{label}</span></a>')
    return ''.join(out) + '</nav>'
def phone(cap, body, tabs=None, cls=''):
    return (f'<div class="frame-wrap"><span class="cap">{cap}</span><section class="phone {"with-tabs " + cls if tabs else cls}" aria-label="{cap}">'
            + body + (tabbar(tabs) if tabs else '') + '</section></div>\n')
def photo(e, t, cls=''):
    return f'<span class="menu-photo {cls}" data-e="{e}" data-t="{t}" aria-hidden="true"></span>'
