# 디자인 시스템·대표 화면 시안 (작업 9, 검토용)

- `ds.css`: 공통 토큰과 컴포넌트. 승인 후 `app/src/main/resources/static/css/app.css`의 기준이 된다. 제품 코드에는 아직 적용하지 않았다.
- `src/*.html` → `python3 build.py` → 같은 이름의 화면 파일. `shots/`는 390px 모바일 캡처(2배)와 검토용 모음(`sheet1.png`, `sheet2.png`).
- 음식 그림은 **임시 이미지**다(이모지 + 접시 색, `data-e`). 실제 적용 시 `/images/menus/{이름}.webp` 사진이 같은 자리(`.photo img`)에 들어가고, 사진이 없으면 첫 글자 대체(`.photo.missing`)를 쓴다.
- 글꼴은 시안에서 Google Fonts를 링크한다. 제품 적용 시 자체 호스팅하거나 CSP(font-src, style-src) 변경이 필요하다.
