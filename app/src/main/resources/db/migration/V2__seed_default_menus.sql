-- 대표 메뉴 20개 (명세 §5). canonical_key는 MenuKeys.normalize 결과와 같아야 한다.
INSERT INTO menu (canonical_key, name, name_en, category, allergen_tags, source_ref, default_position) VALUES
 ('떡볶이',   '떡볶이',   'Tteokbokki',         'KOREAN',   JSON_ARRAY(), 'default:1',  1),
 ('김밥',     '김밥',     'Gimbap',             'KOREAN',   JSON_ARRAY(), 'default:2',  2),
 ('김치찌개', '김치찌개', 'Kimchi Stew',        'KOREAN',   JSON_ARRAY(), 'default:3',  3),
 ('삼겹살',   '삼겹살',   'Grilled Pork Belly', 'KOREAN',   JSON_ARRAY(), 'default:4',  4),
 ('국밥',     '국밥',     'Gukbap',             'KOREAN',   JSON_ARRAY(), 'default:5',  5),
 ('비빔밥',   '비빔밥',   'Bibimbap',           'KOREAN',   JSON_ARRAY(), 'default:6',  6),
 ('닭갈비',   '닭갈비',   'Dakgalbi',           'KOREAN',   JSON_ARRAY(), 'default:7',  7),
 ('짜장면',   '짜장면',   'Jajangmyeon',        'CHINESE',  JSON_ARRAY(), 'default:8',  8),
 ('짬뽕',     '짬뽕',     'Jjamppong',          'CHINESE',  JSON_ARRAY(), 'default:9',  9),
 ('마라탕',   '마라탕',   'Malatang',           'CHINESE',  JSON_ARRAY(), 'default:10', 10),
 ('초밥',     '초밥',     'Sushi',              'JAPANESE', JSON_ARRAY(), 'default:11', 11),
 ('라멘',     '라멘',     'Ramen',              'JAPANESE', JSON_ARRAY(), 'default:12', 12),
 ('돈가스',   '돈가스',   'Pork Cutlet',        'JAPANESE', JSON_ARRAY(), 'default:13', 13),
 ('피자',     '피자',     'Pizza',              'WESTERN',  JSON_ARRAY(), 'default:14', 14),
 ('파스타',   '파스타',   'Pasta',              'WESTERN',  JSON_ARRAY(), 'default:15', 15),
 ('햄버거',   '햄버거',   'Burger',             'WESTERN',  JSON_ARRAY(), 'default:16', 16),
 ('치킨',     '치킨',     'Fried Chicken',      'OTHER',    JSON_ARRAY(), 'default:17', 17),
 ('쌀국수',   '쌀국수',   'Pho',                'OTHER',    JSON_ARRAY(), 'default:18', 18),
 ('샤브샤브', '샤브샤브', 'Shabu-shabu',        'OTHER',    JSON_ARRAY(), 'default:19', 19),
 ('샐러드',   '샐러드',   'Salad',              'OTHER',    JSON_ARRAY(), 'default:20', 20);

-- 승인된 별칭: 돈까스 → 돈가스 (치즈돈가스는 별개 메뉴)
INSERT INTO menu_alias (alias_key, menu_id)
SELECT '돈까스', id FROM menu WHERE canonical_key = '돈가스';
