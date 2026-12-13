"""시안 조립: src/*.html 본문에 공통 head와 하단 탭을 붙여 같은 이름의 html을 만든다."""
import pathlib, re
here = pathlib.Path(__file__).parent
head = (here / '_head.html').read_text()
tabs = (here / '_tabs.html').read_text()
for src in sorted((here / 'src').glob('*.html')):
    body = src.read_text()
    title = re.search(r'<!--\s*title:(.*?)-->', body).group(1).strip()
    def tabbar(m):
        cur = m.group(1)
        return re.sub(r'CUR-(\w+)', lambda t: 'aria-current="page"' if t.group(1) == cur else '', tabs)
    body = re.sub(r'\{\{tabs:(\w+)\}\}', tabbar, body)
    # 받지 못한 사진은 제품과 같은 '사진 없음' 상태(이름 첫 글자)로 그린다
    def photo(m):
        name = m.group(1)
        return m.group(0) if (here / 'photos' / f'{name}.jpg').exists() else f'<b class="initial" aria-hidden="true">{name[0]}</b>'
    body = re.sub(r'<img src="photos/([^".]+)\.jpg" alt="[^"]*">', photo, body)
    (here / src.name).write_text(head + f'<title>{title}</title></head>\n<body>\n' + body + '\n</body></html>\n')
    print(src.name)
