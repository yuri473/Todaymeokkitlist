# 음식 사진 출처·라이선스 (Image credits)

`app/src/main/resources/static/images/foods/{menu_key}.webp` 사진의 출처와 저작자 표시입니다.

- 수집 경로: Openverse API(api.openverse.org)로 검색했고, 원본은 Flickr(대부분), rawpixel(2장), WordPress Photo Directory(1장)에 있습니다. 상업적 이용과 변경이 모두 허용되는 라이선스(CC BY, CC BY-SA, CC0)만 썼습니다. NC·ND 라이선스나 권리가 확인되지 않은 사진은 쓰지 않았습니다.
- 변경 사항: 모든 사진은 원본의 가운데를 정사각형으로 자르고 512×512로 줄인 뒤 WebP(품질 78)로 다시 저장했습니다(Cropped and resized).
- CC BY-SA 사진을 바꾼 결과물은 같은 CC BY-SA 조건으로 배포됩니다.
- 사진이 음식 이름과 정확히 맞는지 확인되지 않으면 쓰지 않고 `UNSECURED`(미확보)로 두었습니다. 미확보 메뉴는 화면에서 기존 FoodArt 그림을 그대로 보여 줍니다.
- 같은 사진을 서로 다른 메뉴에 쓰지 않았습니다(메뉴마다 사진이 모두 다름).
- 상태의 원본은 `data/catalog/curation/image_worklist.tsv`입니다(`status`, `source_url`, `license`, `attribution`).

| 우선순위 | 전체 | 확보 | 미확보 |
|---|---|---|---|
| P1_FIXED | 44 | 37 | 7 |
| P2_FAMILY | 116 | 106 | 10 |
| P3_SEARCH | 63 | 50 | 13 |
| 합계 | 223 | 193 | 30 |

## 확보 193개

| menu_key | 메뉴 | 우선순위 | 저작자 표시 | 라이선스 | 원본 |
|---|---|---|---|---|---|
| `pork-belly-01` | 삼겹살 | P1_FIXED | "Samgyeopsal" by Kimtaro | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/51035729853@N01/1543647957) |
| `galbi-01` | 갈비 | P3_SEARCH | "•양념 갈비• Yangnyeom Galbi \| Marinated Galbi Korean Grilled Beef Ribs" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/17769167963) |
| `galbi-02` | 돼지갈비 | P2_FAMILY | "Spicy Korean Pork Spare Ribs (Dwaeji Galbi)" by Girl Interrupted Eating | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/35468144810@N01/4493553778) |
| `galbi-03` | 소갈비 | P2_FAMILY | "Kalbi ―Korean BBQ Short Ribs 🐮 🍚 🐄" by anokarina | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/30760976@N04/7370384782) |
| `jeyuk-01` | 제육볶음 | P2_FAMILY | "Jeyuk bokkeum" by Kimtaro | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/51035729853@N01/4630695299) |
| `bulgogi-01` | 불고기 | P2_FAMILY | "Korean bulgogi (불고기) and assorted side dishes (반찬)" by michaelseangallagher | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/13518023@N03/5442852728) |
| `dakgalbi-01` | 닭갈비 | P2_FAMILY | "닭갈비" by bigbirdz | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/7765825@N03/4334283388) |
| `bossam-01` | 보쌈 | P2_FAMILY | "BOSSAM, napa wraps with pork" by KOREA.NET - Official page of the Republic of Korea | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42438955@N05/4618280268) |
| `jokbal-01` | 족발 | P2_FAMILY | "geumeum jokbal" by lazy fri13th | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73479994@N00/52931123306) |
| `gopchang-01` | 곱창구이 | P2_FAMILY | "sonukjung gopchang" by lazy fri13th | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73479994@N00/52129322795) |
| `gukbap-01` | 국밥 | P3_SEARCH | "yeongjin gukbap" by lazy fri13th | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73479994@N00/46154170224) |
| `gukbap-02` | 돼지국밥 | P1_FIXED | "松亭三代湯飯, 松亭三代豬肉湯飯, 釜山, 釜山廣域市, 韓國, 南韓, 大韓民國, Songjeong Samdae Gukbap, Busan, Pusan, Busan Metropolitan City, South Korea, Republic of Korea, ROK, Daehan Minguk, 송정3대국밥, 부산, 광역시, 부산광역시, 대한민국" by bryan... | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/91049143@N00/43931496240) |
| `gukbap-03` | 순대국밥 | P1_FIXED | "P4030013" by pcamp | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/71711641@N00/2396941275) |
| `gukbap-04` | 콩나물국밥 | P3_SEARCH | "Kongnamul-gukbap (soybean sprout soup rice)" by unknown | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [rawpixel](https://www.rawpixel.com/image/3337769/free-photo-image-bean-sprout-cc0-creative-commons) |
| `kimchi-stew-01` | 김치찌개 | P1_FIXED | "Kimchi Jjigae stew - Hello Cook AUD10.50" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3085705555) |
| `doenjang-01` | 된장찌개 | P2_FAMILY | "된장 찌개 Doenjang jigae - Hello Cook AUD9" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3327400231) |
| `sundubu-01` | 순두부찌개 | P2_FAMILY | "Soondubu" by madmarv00 | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/55254782@N00/4617714761) |
| `gamjatang-01` | 감자탕 | P2_FAMILY | "Gamjatang (pork bone soup)" by travel oriented | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/99958070@N02/11251558963) |
| `budae-01` | 부대찌개 | P2_FAMILY | "부대찌개 (Budae Jjigae)" by iGELig | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32201475@N07/3171482115) |
| `samgyetang-01` | 삼계탕 | P2_FAMILY | "Samgyetang" by knittymarie | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/14671121@N03/15748456820) |
| `yukgaejang-01` | 육개장 | P2_FAMILY | "Yuk Gae Jang - Oriental Spoon" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/2195051360) |
| `galbitang-01` | 갈비탕 | P2_FAMILY | "•갈비탕 \| Galbitang• Korean beef short rib stew" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/20210922920) |
| `seolleongtang-01` | 설렁탕 | P2_FAMILY | "Seolleongtang beef bone soup, food" by unknown | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [rawpixel](https://www.rawpixel.com/image/6024352/photo-image-public-domain-hand-person) |
| `gomtang-01` | 곰탕 | P2_FAMILY | "Gomtang" by Rowan Peter | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/58876504@N02/6245268966) |
| `bibimbap-01` | 비빔밥 | P3_SEARCH | "Bibimbap" by KFoodaddict | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/61056459@N05/7862312676) |
| `bibimbap-02` | 육회비빔밥 | P2_FAMILY | "Bibimbap with raw beef and seongiguk beef blood soup at restaurant that has been around since 1927 Jinju Korea" by amanderson2 | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/49399018@N00/15004166875) |
| `bibimbap-03` | 돌솥비빔밥 | P3_SEARCH | "Dolsot Bibimbap - Stone Bowl Bibimbap - Kimchi and Bab" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/543866063) |
| `ssambap-01` | 쌈밥 | P2_FAMILY | "Ssambap for linner" by seafaringwoman | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/27284887@N03/7104658995) |
| `baekban-01` | 백반 | P2_FAMILY | "생선구의 백반 Lunch set" by michaelseangallagher | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/13518023@N03/6408629667) |
| `pot-rice-01` | 솥밥 | P2_FAMILY | "Yeongyang_Dolsotbap_2016_07" by KOREA.NET - Official page of the Republic of Korea | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42438955@N05/25705650592) |
| `naengmyeon-01` | 냉면 | P3_SEARCH | "mul-naengmyeon, Chilled Buckwheat Noodle Soup" by KOREA.NET - Official page of the Republic of Korea | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42438955@N05/4437642578) |
| `naengmyeon-02` | 물냉면 | P2_FAMILY | "Mul Naengmyeon - Holmes Korea AUD13.50" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4194232237) |
| `naengmyeon-03` | 비빔냉면 | P2_FAMILY | "Bibim-naengmyeon Spicy Mixed Buckwheat Noodles" by KOREA.NET - Official page of the Republic of Korea | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42438955@N05/4594769498) |
| `naengmyeon-04` | 회냉면 | P3_SEARCH | "회냉면" by eekim | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/63669472@N00/5153166517) |
| `kalguksu-01` | 칼국수 | P2_FAMILY | "오늘 저녁 만찬은 칼국수 한 그릇 김치 두 접시 #Seoul #Kalguksu #Korean #Style #Handmade #Knife-cut #Noodles #Kimchi #Food" by IchStyle | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/66172503@N00/8647027285) |
| `guksu-01` | 잔치국수 | P2_FAMILY | "Janchi Guksu [잔치 국수]" by KFoodaddict | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/61056459@N05/7603859406) |
| `bibimguksu-01` | 비빔국수 | P2_FAMILY | "Kimchi bibim guksu with pork belly" by T.Tseng | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68147320@N02/48060011972) |
| `sujebi-01` | 수제비 | P2_FAMILY | "Samchungdong Sujaebi" by michaelseangallagher | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/13518023@N03/6337292480) |
| `jjimdak-01` | 찜닭 | P2_FAMILY | "Andong Jjimdak" by OriginalJo | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/20081689@N00/5385657048) |
| `gejang-01` | 간장게장 | P2_FAMILY | "Ganjang gejang" by T.Tseng | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68147320@N02/11763196895) |
| `gejang-02` | 양념게장 | P2_FAMILY | "Yangnyeom gejang (spicy raw marinated crab)" by T.Tseng | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68147320@N02/30357019030) |
| `dakbokkeumtang-01` | 닭볶음탕 | P2_FAMILY | "닭볶음탕 (Spicy Braised Chicken)" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/9358818052) |
| `seafood-jjim-02` | 아귀찜 | P2_FAMILY | "agu jim" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/520127897) |
| `galbijjim-01` | 갈비찜 | P2_FAMILY | "Galbi Jjim" by T.Tseng | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68147320@N02/11763939446) |
| `jajangmyeon-01` | 짜장면 | P1_FIXED | "Jajangmyeon" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/370040691) |
| `jjamppong-01` | 짬뽕 | P2_FAMILY | "짬뽕." by dalcrose | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/15853051@N00/4628114277) |
| `tantan-01` | 탄탄면 | P2_FAMILY | "Dan Dan Noodles 20080617" by tkudo | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68029429@N00/2585682779) |
| `chinese-fried-noodle-01` | 중식볶음면 | P2_FAMILY | "上海粗炒面 Shanghai Fried Noodle - Shanghai Noodle AUD8" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3946211423) |
| `chinese-fried-rice-01` | 중식볶음밥 | P2_FAMILY | "chinese fried rice" by bvalium | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/36217063@N00/3299070653) |
| `jajangbap-01` | 짜장밥 | P2_FAMILY | "First try cooking 짜장밥, 성공! ㅎㅎ" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/9065865732) |
| `tangsuyuk-01` | 탕수육 | P1_FIXED | "Tangsuyuk" by Lifetime Travelmates | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42372838@N00/5379703540) |
| `shrimp-chinese-02` | 크림새우 | P3_SEARCH | "mayonnaise shrimp" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/2159730410) |
| `menbosha-01` | 멘보샤 | P3_SEARCH | "Chef Ming Tsai Shrimp Toast Recipe" by Breville USA | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/38102750@N06/14091402056) |
| `malatang-01` | 마라탕 | P1_FIXED | "Hotpot noodles (Malatang) in a large bowl with mushrooms, vegetables, meat, chicken broth, and chilies." by Sumi Subedi | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [WordPress Photos](https://wordpress.org/photos/photo/2186a0e50a/) |
| `hotpot-01` | 훠궈 | P2_FAMILY | "Spicy and Plain Soup, Lamb, Beef - Little Lamb Hot Pot" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4119028293) |
| `wonton-01` | 완탕 | P3_SEARCH | "Wonton Soup - David and Camy Noodle Restaurant" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/521426140) |
| `malaxiangguo-01` | 마라샹궈 | P2_FAMILY | "麻辣香锅" by RRRRRRLee | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/47096663@N06/9346740703) |
| `mapo-01` | 마파두부 | P2_FAMILY | "麻婆豆腐饭 Mapo Tofu - Sichuan House AUD8.50" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3881397682) |
| `mapo-02` | 마파두부덮밥 | P2_FAMILY | "Mapo tofu rice bowl at Matsuya, Mitaka" by nakashi | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/81497476@N00/30349132355) |
| `lamb-skewer-01` | 양꼬치 | P2_FAMILY | "Xinjiang Lamb Skewers - Ayiguli 323 Fast Food AUD2 each" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4407962091) |
| `dim-sum-01` | 딤섬 | P2_FAMILY | "Dim Sum in Atlanta" by Clevergrrl | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/40057528@N00/2299493370) |
| `dim-sum-02` | 샤오롱바오 | P3_SEARCH | "Tin Tai Fung Xiaolongbao" by travel oriented | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/99958070@N02/9892065666) |
| `dongpo-01` | 동파육 | P2_FAMILY | "Su Dongpo pork appetizer at Bund Shanghai" by Gary Soup | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/87117631@N00/14245314571) |
| `sushi-01` | 초밥 | P1_FIXED | "Nigiri Sushi - Tuna" by Pogogi | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/144396438@N08/27275796203) |
| `sushi-02` | 연어초밥 | P1_FIXED | "Salmon sushi" by adactio | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/74105777@N00/30956824) |
| `sushi-03` | 모둠초밥 | P1_FIXED | "Oka Sushi - Assorted Sushi" by elsie.hui | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/91188380@N05/16030426923) |
| `sashimi-01` | 사시미 | P2_FAMILY | "sashimi" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/14883328479) |
| `seafood-bowl-01` | 연어덮밥 | P2_FAMILY | "Soy marinated salmon on rice - Zuke don and mini udon lunch set - Jugemu + Shimbashi AUD20" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3822793096) |
| `seafood-bowl-02` | 카이센동 | P2_FAMILY | "Japanese food, Sashimi, Kaisendon" by tppay | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [Flickr](https://www.flickr.com/photos/78564745@N05/21498068162) |
| `gyudon-01` | 규동 | P2_FAMILY | "Gyudon @ Yoshinoya @ Shimbashi" by *_* | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/22539273@N00/9493194182) |
| `oyakodon-01` | 오야코동 | P2_FAMILY | "親子丼 Oyakodon in japan" by sese_87 | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/59820460@N07/31258542004) |
| `katsudon-01` | 가츠동 | P2_FAMILY | "Katsudon @ Katsuya @ Ikebukuro" by *_* | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/22539273@N00/13641384573) |
| `japanese-curry-01` | 일본식 카레 | P2_FAMILY | "japanese curry rice" by boo_licious | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/71284893@N00/3266411532) |
| `japanese-curry-02` | 돈가스카레 | P2_FAMILY | "katsu curry" by Yuya Tamai | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/76758469@N00/9838859654) |
| `unadon-01` | 장어덮밥 | P2_FAMILY | "Unagi don" by G.A.I.N | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/59496030@N02/48263115007) |
| `ramen-01` | 라멘 | P1_FIXED | "Shoyu Ramen @ Japanese Soba Noodles Tsuta @ Sugamo" by *_* | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/22539273@N00/12932004125) |
| `ramen-02` | 돈코츠라멘 | P1_FIXED | "Tonkotsu Ramen - close-up - Momotaro Rahmen AUD11" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4391449593) |
| `ramen-03` | 미소라멘 | P3_SEARCH | "Momotaro Ramen - negi miso ramen" by thatwelike | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/82962172@N07/7647964640) |
| `ramen-04` | 쇼유라멘 | P3_SEARCH | "Charsiu Shoyu Ramen - Shimadaya Shoyu Ramen - Suzuran AUD5.60" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4204650075) |
| `udon-01` | 우동 | P2_FAMILY | "Sanuki udon noodle" by pelican | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/85936780@N00/2223059600) |
| `udon-02` | 카레우동 | P2_FAMILY | "Curry Udon with Chicken - Satsuki AUD13" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3427267057) |
| `soba-01` | 메밀소바 | P2_FAMILY | "Zaru-Soba" by OiMax | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/72396314@N00/2494827386) |
| `yakisoba-01` | 야키소바 | P2_FAMILY | "Yakisoba" by adactio | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/74105777@N00/49134100) |
| `mazesoba-01` | 마제소바 | P2_FAMILY | "black mazesoba super spicy at gekiikara gourmet matsuri" by nakashi | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/81497476@N00/52345911392) |
| `tsukemen-01` | 츠케멘 | P2_FAMILY | "Noodles @ Tsukemen Spicy @ Ramen Bar Akira @ Turin" by *_* | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/22539273@N00/49107838542) |
| `tonkatsu-01` | 돈가스 | P1_FIXED | "Tonkatsu" by Mike Saechang | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/7390466@N06/4804146646) |
| `tonkatsu-02` | 치즈돈가스 | P1_FIXED | "Cheese Katsu at Guru Katsu, Mountain View" by Jun Seita | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/90454079@N00/15079066812) |
| `tonkatsu-03` | 등심돈가스 | P3_SEARCH | "Rosu-katsu(pork cutlet) 上ロースかつ定食(とんき, 築地)" by jetalone | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/92203585@N00/2710476852) |
| `tonkatsu-04` | 안심돈가스 | P3_SEARCH | "Hire Tonkatsu @ Tonkatsu Tombo @ Montparnasse @ Paris" by *_* | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/22539273@N00/32289062365) |
| `tendon-01` | 텐동 | P2_FAMILY | "Tendon" by Yuya Tamai | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/76758469@N00/8163593300) |
| `karaage-01` | 가라아게 | P3_SEARCH | "Chicken karaage with a side of lotus root" by Ruth and Dave | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/95142644@N00/6274391175) |
| `yakitori-01` | 야키토리 | P3_SEARCH | "Yakitori at Shiro" by Ruth and Dave | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/95142644@N00/10147421045) |
| `nabe-01` | 나베 | P2_FAMILY | "Japanese cuisine; steamboat dishes, hot pot, duck meat; Kamo nabe; 鴨鍋" by Nullumayulife | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/72859063@N00/3351212838) |
| `okonomiyaki-01` | 오코노미야키 | P2_FAMILY | "Ebi Okonomiyaki + Modern (noodles) - Jugemu and Shimbashi AUD13+6" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3723766476) |
| `takoyaki-01` | 타코야키 | P3_SEARCH | "Takoyaki with wasabi mayonaise - Cafe Uzu AUD5 for 6" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4466536700) |
| `pasta-01` | 파스타 | P3_SEARCH | "Pasta Dish" by The Marmot | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/38142119@N00/12178241673) |
| `pasta-02` | 토마토파스타 | P1_FIXED | "Tomato Pasta" by junyaogura | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73344268@N00/4822766463) |
| `pasta-03` | 크림파스타 | P1_FIXED | "salmon + courgette cream pasta" by nyaa_birdies_perch | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/94862897@N00/5717344394) |
| `pasta-04` | 알리오올리오 | P3_SEARCH | "Spaghetti aglio e olio" by Vassilis Online | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42741557@N05/11422999135) |
| `pasta-05` | 스파게티 | P3_SEARCH | "spaghetti" by gotosira | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/10424788@N07/4699302559) |
| `lasagna-01` | 라자냐 | P2_FAMILY | "lasagna" by plasticrevolver | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/31474531@N00/5413268570) |
| `gnocchi-01` | 뇨키 | P2_FAMILY | "gnocchi with sage pesto" by Cooking etc. | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/75467868@N07/6864270056) |
| `pizza-01` | 피자 | P3_SEARCH | "Pizza" by matsuyuki | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/12173213@N00/14064528334) |
| `pizza-02` | 고구마피자 | P1_FIXED | "Sweet Potato Pizza" by cezzie901 | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/10053858@N05/14506642911) |
| `pizza-03` | 페퍼로니피자 | P1_FIXED | "Pepperoni Pizza" by TheHungryDudes | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/47854142@N04/4899671067) |
| `pizza-04` | 마르게리타피자 | P3_SEARCH | "Brandi Pizza Margherita" by Ozchin | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/95268887@N00/281406925) |
| `pizza-05` | 고르곤졸라피자 | P3_SEARCH | "Gorgonzola Pizza 고르곤졸라 피자" by Gachi_value | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/127772394@N03/15480777156) |
| `steak-01` | 스테이크 | P1_FIXED | "Steak & Chips" by marksweb | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/92166740@N00/6919739838) |
| `steak-02` | 소등심스테이크 | P3_SEARCH | "Premium Wagyu Beef Sirloin steak with Garlic Soy Sauce - Azuma Chifley AUD38" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3899677545) |
| `steak-03` | 소안심스테이크 | P3_SEARCH | "Beef Tenderloin - Guillaume at Bennelong - By Julia" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3646086909) |
| `ribs-01` | 폭립 | P2_FAMILY | "蒜香骨 Garlic Fried Pork Ribs" by Augapfel | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/47038415@N00/223729056) |
| `hamburg-steak-01` | 함박스테이크 | P2_FAMILY | "hamburg steak" by OiMax | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/72396314@N00/110796186) |
| `roast-chicken-01` | 로스트치킨 | P2_FAMILY | "Roast chicken" by adactio | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/74105777@N00/2207273101) |
| `pork-chop-01` | 폭찹 | P3_SEARCH | "Pork Chops - Ishikai" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/2279580602) |
| `risotto-01` | 리조또 | P2_FAMILY | "Risotto of pancetta, leek, Taleggio cheese and pear - Solarino AUD19.90" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3242824038) |
| `risotto-02` | 버섯리조또 | P3_SEARCH | "Wild mushroom risotto with Greek oregano & Parmigiano cheese" by SaucyGlo | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/67238971@N04/6703097183) |
| `paella-01` | 빠에야 | P2_FAMILY | "El domingo paella" by jacilluch | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/70626035@N00/8418480180) |
| `pilaf-01` | 필라프 | P2_FAMILY | "Turkish Pilaf Rice - degustation - Ottoman Cuisine" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3061206332) |
| `salad-01` | 샐러드 | P2_FAMILY | "Salad" by junyaogura | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73344268@N00/5022035719) |
| `salad-02` | 닭가슴살 샐러드 | P2_FAMILY | "Grilled chicken salad" by @joefoodie | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/98178986@N00/4228866143) |
| `soup-01` | 수프 | P3_SEARCH | "Pumpkin soup bowl" by Le living and co. | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/89292944@N05/8182668947) |
| `brunch-01` | 브런치 | P2_FAMILY | "Brunch" by Librarian Avenger | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32112542@N00/500570946) |
| `brunch-02` | 프렌치토스트 | P2_FAMILY | "Stuffed French Toast (Ear Wax Cafe)" by Kim Scarborough | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/97321205@N00/485750003) |
| `quiche-01` | 키쉬 | P3_SEARCH | "Quiche" by mastermaq | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/24311648@N00/3001807496) |
| `gratin-01` | 그라탱 | P3_SEARCH | "Potato gratin with shrimp and broccoli" by pelican | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/85936780@N00/379175770) |
| `omelette-rice-01` | 오므라이스 | P2_FAMILY | "Omu Rice - Omu Japanese omurice & cafe" by Honou | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/9186550@N08/10546977636) |
| `gambas-01` | 감바스 | P2_FAMILY | "Gambas al ajillo" by juantiagues | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/14058263@N06/14163798971) |
| `tteokbokki-01` | 떡볶이 | P3_SEARCH | "떡볶이 Tteokbokki - Hello Cook AUD7" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/3242611133) |
| `tteokbokki-04` | 라볶이 | P3_SEARCH | "학교 식당에서 파는 라볶이..." by TFurban | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/28021450@N05/4444885064) |
| `gimbap-01` | 김밥 | P1_FIXED | "Kimbap" by manda_wong | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/86227611@N00/3638016630) |
| `gimbap-04` | 충무김밥 | P3_SEARCH | "충무김밥 (chungmu kimbap)" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/9404689724) |
| `cupbap-01` | 컵밥 | P2_FAMILY | "Noryangjin_20150324_06" by KOREA.NET - Official page of the Republic of Korea | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42438955@N05/16294118383) |
| `riceball-01` | 주먹밥 | P3_SEARCH | "Onigiri" by WordRidden | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/97844767@N00/2690993472) |
| `ramyeon-01` | 라면 | P1_FIXED | "Korean Ramyun, spicy chicken broth, slow-cooked chicken, egg, enoki, scallions, sesame leaf ($10.15)" by loustejskal.com | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/63311602@N08/39074980625) |
| `ramyeon-02` | 치즈라면 | P1_FIXED | "Ramyun with Cheese! (라면 w/ 치즈)" by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/9275742183) |
| `jjolmyeon-01` | 쫄면 | P2_FAMILY | "매콤 새콤 달콤 쫄면 #Korean #Food #Jjolmyeon #Spicy #Chewy #Noodles" by IchStyle | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/66172503@N00/8668341896) |
| `sundae-01` | 순대 | P2_FAMILY | "Kyedong Blood Sausages (Soondae)" by Chun's Pictures | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/23203692@N03/4728134105) |
| `fishcake-01` | 어묵 | P3_SEARCH | "Street Food - odeng/oemuk (fishcake)" by travel oriented | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/99958070@N02/10585854544) |
| `mandu-01` | 만두 | P2_FAMILY | "Clear Mandu(Korean-style dumplings) soup [만둣국]" by KFoodaddict | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/61056459@N05/7682228954) |
| `mandu-02` | 군만두 | P2_FAMILY | "Pan fried dumplings" by Allerina & Glen MacLarty | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/97451431@N00/6513820051) |
| `mandu-03` | 김치만두 | P2_FAMILY | "kimchi mandu (more plz!) #eatqueens #vayable" by aimeeorleans | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/71896629@N00/8505763568) |
| `tteok-skewer-01` | 떡꼬치 | P3_SEARCH | "Korean Spicy Rice Cake skewers [Ddukochi]" by KFoodaddict | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/61056459@N05/9656164568) |
| `chicken-01` | 치킨 | P3_SEARCH | "korean fried chicken" by istolethetv | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/44124401641@N01/409217776) |
| `chicken-02` | 후라이드치킨 | P1_FIXED | "Crisp Korean Fried Chicken Wings" by Edsel L | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/27119975@N00/8679632084) |
| `chicken-03` | 양념치킨 | P1_FIXED | "I made spicy Korean Yangnyeom chicken for lunch" by johl | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/37996627153@N01/49875659201) |
| `dakgangjeong-01` | 닭강정 | P2_FAMILY | "•닭강정 \| Sweet and Crispy Chicken• This is one of my top 3 dishes at Tofu House! Sliced chicken bits cooked crispy to perfection (yum!) and tossed into their sweet chili (고추장) sauce." by debbietingzon | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/32031278@N03/25949664903) |
| `burger-01` | 햄버거 | P1_FIXED | "Here's another shot of Hamburger!" by chichacha | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/10673045@N04/2323760575) |
| `burger-02` | 치즈버거 | P1_FIXED | "Nau's Enfield Drug - Large Bacon Cheeseburger" by BurgerAustin | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/42022505@N03/5007282483) |
| `burger-03` | 치킨버거 | P1_FIXED | "Fried Chicken Sandwich @ Peels" by David Berkowitz | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/25897810@N00/7610917416) |
| `burger-04` | 새우버거 | P3_SEARCH | "Shrimp Burger my favorite thing to eat Norwegian Sun" by amanderson2 | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/49399018@N00/16796133934) |
| `burger-05` | 수제버거 | P3_SEARCH | "Gourmet burger" by barry.pousman | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/27202949@N00/5185159100) |
| `sandwich-01` | 샌드위치 | P3_SEARCH | "Club sandwich" by adactio | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/74105777@N00/78755315) |
| `sandwich-02` | 햄샌드위치 | P3_SEARCH | "Barbecue Ham Sandwich" by Kate C Hopkins | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/54151899@N00/4959928258) |
| `sandwich-03` | 베이글샌드위치 | P3_SEARCH | "Lungomare - Bagel Sandwich" by elsie.hui | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/91188380@N05/15792908956) |
| `sandwich-04` | 파니니 | P3_SEARCH | "Breakfast Panini" by @joefoodie | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/98178986@N00/378574804) |
| `wrap-01` | 치킨랩 | P2_FAMILY | "chicken wrap" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/154761523) |
| `hotdog-01` | 핫도그 | P2_FAMILY | "Hot Dog" by TheCulinaryGeek | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/72949902@N00/5076302395) |
| `toast-01` | 토스트 | P2_FAMILY | "Korean sandwich / Gilgeori toast" by pablo em | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/156111741@N07/53623252330) |
| `toast-02` | 햄치즈토스트 | P2_FAMILY | "Ham & Cheese Toasted Sandwich" by Chris Bloom | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/51048785@N00/2659216670) |
| `pho-01` | 쌀국수 | P1_FIXED | "Pho Bo at Pahm Ngu Lao, Hanoi" by jonolist | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/46635911@N00/726927729) |
| `pho-02` | 소고기쌀국수 | P1_FIXED | "Beef Pho - Pho Dzung AUD8 - close" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/4290542086) |
| `bun-cha-01` | 분짜 | P2_FAMILY | "bun cha hanoi" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/3853098028) |
| `pad-thai-01` | 팟타이 | P2_FAMILY | "Pad Thai Noodles with prawn - Pawan Thai" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/2448169497) |
| `banh-mi-01` | 반미 | P2_FAMILY | "banh mi" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/152788004) |
| `nasi-goreng-01` | 나시고렝 | P2_FAMILY | "Nasi Goreng" by BPPrice | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/73082817@N03/9598345367) |
| `spring-roll-01` | 월남쌈 | P2_FAMILY | "Fresh Spring Rolls @ Madame Ching" by le chevre intrigant | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/30743641@N00/6913645428) |
| `tom-yum-01` | 똠얌꿍 | P2_FAMILY | "Tom yum goong" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/2261539) |
| `thai-curry-01` | 태국식 카레 | P2_FAMILY | "Rose Garden Thai - Thai Curry Yellow Chicken" by elsie.hui | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/91188380@N05/16074413431) |
| `thai-curry-02` | 그린커리 | P2_FAMILY | "Green Curry Chicken, Beef with Basil - Simply Thai, Doncaster Shoppingtown" by avlxyz | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/10559879@N00/2756748732) |
| `taco-01` | 타코 | P2_FAMILY | "Tacos al Pastor" by Ari Helminen | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/36093266@N06/4401140214) |
| `burrito-01` | 부리토 | P2_FAMILY | "Mmm... beef and bean burritos" by jeffreyw | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/7927684@N03/8628568071) |
| `quesadilla-01` | 퀘사디아 | P2_FAMILY | "Quesadillas with Pollo Asado" by Mike Saechang | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/7390466@N06/7205464648) |
| `fajita-01` | 파히타 | P3_SEARCH | "Fajitas de Pollo" by mdid | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/58246614@N00/724169891) |
| `indian-curry-01` | 인도식 카레 | P2_FAMILY | "indian curry" by yajico | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/71912190@N00/86713207) |
| `indian-curry-02` | 버터치킨커리 | P2_FAMILY | "Butter Chicken Curry" by mdid | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/58246614@N00/2951742240) |
| `tandoori-01` | 탄두리치킨 | P2_FAMILY | "tandoori chicken" by stu_spivack | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/35034346243@N01/4878835899) |
| `kebab-01` | 케밥 | P2_FAMILY | "Doner kebab @ Ameyoko" by jetalone | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/92203585@N00/2931481052) |
| `falafel-01` | 팔라펠 | P3_SEARCH | "Falafel" by kudumomo | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/9751325@N02/3933231871) |
| `shabu-01` | 샤브샤브 | P1_FIXED | "shabu shabu" by Gustty | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/81619620@N00/253552834) |
| `shabu-02` | 소고기샤브샤브 | P1_FIXED | "Tajima Beef Shabu-Shabu Hot Pot" by nishimuraya.kinosakionsen | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/136749227@N06/25519259666) |
| `poke-01` | 포케 | P1_FIXED | "Poke Bowl" by Mike Saechang | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/7390466@N06/7193749724) |
| `poke-02` | 연어포케 | P1_FIXED | "Salmon Poke" by foilman | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/24484507@N00/48448518311) |
| `buddha-bowl-01` | 비건볼 | P2_FAMILY | "Healthy Vegan Buddha Bowl" by FitTasteTic | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/188303370@N04/49859044118) |
| `pasta-06` | 까르보나라 | P1_FIXED | "Spaghetti alla Carbonara" by Martin Krolikowski | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/33861181@N04/6302915547) |
| `pasta-07` | 로제파스타 | P1_FIXED | "tomato cream pasta at Garofalo" by bvalium | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/36217063@N00/4779684760) |
| `pasta-08` | 봉골레파스타 | P3_SEARCH | "spaghetti alle vongole" by jetalone | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/92203585@N00/5170787838) |
| `pizza-06` | 불고기피자 | P1_FIXED | "Bul Go Gi Pizza - Pizza Hut" by ericn | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/71693419@N00/3316509076) |
| `pizza-07` | 하와이안피자 | P3_SEARCH | "Athena Pizza - Hawaiian Pizza" by elsie.hui | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/91188380@N05/15452035777) |
| `korean-fried-rice-01` | 김치볶음밥 | P2_FAMILY | "Korean Kimchi Fried Rice" by Azchael | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/34003965@N00/12299659176) |
| `korean-rice-bowl-01` | 오징어덮밥 | P2_FAMILY | "Korean spicy stir-fried squid" by KFoodaddict | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/61056459@N05/6880030177) |
| `sushi-04` | 유부초밥 | P3_SEARCH | "Inari Sushi at Mt. Inari" by john.gillespie | [CC BY-SA 2.0](https://creativecommons.org/licenses/by-sa/2.0/) | [Flickr](https://www.flickr.com/photos/48662797@N00/7367516810) |
| `mandu-05` | 물만두 | P3_SEARCH | "Mul mandu (boiled dumplings)" by T.Tseng | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/68147320@N02/35368210943) |
| `sandwich-05` | 서브웨이 | P1_FIXED | "Subway Sandwich" by ShaluSharmaBihar | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Flickr](https://www.flickr.com/photos/98302443@N00/16405491200) |

## 미확보 30개

정확히 맞는 사진을 찾지 못했거나, 맞는 사진의 사용 권한을 확인하지 못한 메뉴입니다.

| menu_key | 메뉴 | 우선순위 |
|---|---|---|
| `gopchang-02` | 곱창볶음 | P2_FAMILY |
| `duck-01` | 오리구이 | P2_FAMILY |
| `makguksu-01` | 막국수 | P2_FAMILY |
| `nakgopsae-01` | 낙곱새 | P2_FAMILY |
| `seafood-jjim-01` | 해물찜 | P2_FAMILY |
| `jajangmyeon-02` | 간짜장 | P1_FIXED |
| `jajangmyeon-03` | 쟁반짜장 | P3_SEARCH |
| `japchaebap-01` | 잡채밥 | P2_FAMILY |
| `tangsuyuk-02` | 꿔바로우 | P1_FIXED |
| `kkanpunggi-01` | 깐풍기 | P2_FAMILY |
| `shrimp-chinese-01` | 깐쇼새우 | P2_FAMILY |
| `shrimp-chinese-03` | 깐풍새우 | P3_SEARCH |
| `gochujapchae-01` | 고추잡채 | P3_SEARCH |
| `yusansul-01` | 유산슬 | P3_SEARCH |
| `udon-03` | 어묵우동 | P3_SEARCH |
| `nabe-02` | 밀푀유나베 | P2_FAMILY |
| `tteokbokki-02` | 로제떡볶이 | P1_FIXED |
| `tteokbokki-03` | 즉석떡볶이 | P3_SEARCH |
| `tteokbokki-05` | 국물떡볶이 | P3_SEARCH |
| `gimbap-02` | 참치김밥 | P1_FIXED |
| `gimbap-03` | 치즈김밥 | P1_FIXED |
| `ramyeon-03` | 떡라면 | P3_SEARCH |
| `bunsik-fried-01` | 분식튀김 | P3_SEARCH |
| `mandu-04` | 고기만두 | P3_SEARCH |
| `chicken-04` | 간장치킨 | P1_FIXED |
| `chicken-05` | 오븐구이치킨 | P3_SEARCH |
| `shabu-03` | 버섯샤브샤브 | P3_SEARCH |
| `chicken-06` | 순살치킨 | P3_SEARCH |
| `tteokbokki-06` | 엽떡 | P1_FIXED |
| `jjimdak-02` | 로제찜닭 | P2_FAMILY |
