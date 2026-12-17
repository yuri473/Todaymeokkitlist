// 음식 임시 그림 (디자인 v1): 실제 사진이 없을 때 쓴다. 일반 화면은 중립 접시(plate), 배틀은 이모지(decorate).
// 사진이 로드되면 같은 자리에 <img>가 들어가고 그림은 감춰진다(app.css .menu-photo.has-img).
(function () {
  'use strict';
  // 이름에 들어 있는 낱말 → 이모지. 앞에서부터 처음 맞는 것을 쓴다.
  const WORDS = [
    ['냉면', '🍜'], ['라멘', '🍜'], ['라면', '🍜'], ['우동', '🍜'], ['쌀국수', '🍜'], ['국수', '🍜'], ['짬뽕', '🍜'], ['짜장', '🍜'],
    ['소바', '🍜'], ['칼국수', '🍜'], ['면', '🍜'],
    ['마라', '🌶️'], ['떡볶이', '🌶️'], ['순대', '🌭'], ['튀김', '🍤'], ['새우', '🍤'],
    ['탕수육', '🥟'], ['찌개', '🍲'], ['탕', '🍲'], ['국밥', '🍲'], ['전골', '🍲'], ['샤브', '🍲'], ['국', '🍲'],
    ['초밥', '🍣'], ['스시', '🍣'], ['회', '🍣'], ['김밥', '🍙'], ['주먹밥', '🍙'], ['오니기리', '🍙'],
    ['카레', '🍛'], ['커리', '🍛'], ['덮밥', '🍚'], ['비빔밥', '🍚'], ['볶음밥', '🍚'], ['밥', '🍚'], ['정식', '🍱'], ['도시락', '🍱'],
    ['돈가스', '🍱'], ['돈까스', '🍱'], ['카츠', '🍱'],
    ['치킨', '🍗'], ['닭', '🍗'], ['삼겹', '🥓'], ['갈비', '🍖'], ['고기', '🍖'], ['보쌈', '🍖'], ['족발', '🍖'], ['스테이크', '🥩'], ['곱창', '🍖'],
    ['피자', '🍕'], ['버거', '🍔'], ['햄버거', '🍔'], ['파스타', '🍝'], ['스파게티', '🍝'], ['샐러드', '🥗'], ['샌드위치', '🥪'],
    ['타코', '🌮'], ['만두', '🥟'], ['딤섬', '🥟'], ['쌈', '🥬'], ['죽', '🥣'], ['빵', '🥐'], ['토스트', '🍞'],
  ];
  const BY_CATEGORY = { KOREAN: '🍲', CHINESE: '🥟', JAPANESE: '🍣', WESTERN: '🍝', BUNSIK: '🌶️', CHICKEN_BURGER: '🍗', OTHER: '🍽️' };

  function emoji(name, category) {
    const n = String(name || '');
    for (const [w, e] of WORDS) if (n.includes(w)) return e;
    return BY_CATEGORY[category] || '🍽️';
  }
  // 같은 이름은 늘 같은 접시 색(1~6)
  function tint(name) {
    let h = 0;
    for (const ch of String(name || '')) h = (h * 31 + ch.codePointAt(0)) >>> 0;
    return String((h % 6) + 1);
  }
  // 사진 자리(span)에 그림 속성을 붙인다. 글자는 비우고 화면 낭독기에는 숨긴다(이름은 카드에 따로 있다).
  function decorate(box, name, category) {
    box.textContent = '';
    box.dataset.e = emoji(name, category);
    box.dataset.t = tint(name);
    box.setAttribute('aria-hidden', 'true');
    return box;
  }
  // 사진이 없을 때 일반 서비스 화면이 쓰는 중립 접시 (UX V4 §11). 이름 낱말로 고른 이모지는
  // 실제 음식과 어긋날 때가 있어(순대국밥 → 핫도그 등) 메뉴 결정·기록·홈에서는 쓰지 않는다. 배틀은 decorate를 그대로 쓴다.
  function plate(box) {
    box.textContent = '';
    delete box.dataset.e;
    delete box.dataset.t;
    box.dataset.plate = '';
    box.setAttribute('aria-hidden', 'true');
    return box;
  }
  window.FoodArt = { emoji, tint, decorate, plate };
})();
