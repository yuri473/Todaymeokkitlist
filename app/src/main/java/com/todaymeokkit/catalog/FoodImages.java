package com.todaymeokkit.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * 음식 카탈로그 사진 (static/images/foods/{menu_key}.webp).
 * 사용 권한을 확인한 사진만 저장소에 두므로 "파일이 있음 = 쓸 수 있는 사진"이다(출처·라이선스: data/catalog/curation/image_worklist.tsv).
 * 메뉴 식별은 menu_key(CatalogSnapshot.Menu.catalogKey) 하나로만 한다. 이름으로 찾을 때도 카탈로그 이름과 정확히 같을 때만 연결해
 * 비슷한 이름의 다른 음식 사진이 잘못 붙지 않게 한다. 카탈로그가 없는 설정(app.catalog.source=none)에서는 사진도 없다.
 */
@Component
public class FoodImages {
    private static final Logger log = LoggerFactory.getLogger(FoodImages.class);
    static final String LOCATION = "classpath:static/images/foods/";
    private static final Pattern KEY = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*-\\d{2}");

    private final ResourcePatternResolver resolver;
    private final Set<String> keys;
    private final Map<String, String> keyByName;

    @Autowired
    public FoodImages(ObjectProvider<CatalogQuery> catalog) {
        this(catalog.getIfAvailable(), new PathMatchingResourcePatternResolver());
    }

    FoodImages(CatalogQuery catalog, ResourcePatternResolver resolver) {
        this.resolver = resolver;
        Set<String> found = new TreeSet<>();
        try {
            for (Resource r : resolver.getResources(LOCATION + "*.webp")) {
                String file = r.getFilename();
                if (file == null) continue;
                String key = file.substring(0, file.length() - ".webp".length());
                if (KEY.matcher(key).matches()) found.add(key);
            }
        } catch (IOException e) {
            log.warn("음식 사진 목록을 읽지 못했습니다: {}", e.toString());
        }
        Map<String, String> byName = new HashMap<>();
        Set<String> usable = new TreeSet<>();
        if (catalog != null) {
            for (CatalogSnapshot.Menu m : catalog.snapshot().menus()) {
                if (m.active() && found.contains(m.catalogKey())) {
                    usable.add(m.catalogKey());
                    byName.put(m.nameKo(), m.catalogKey());
                }
            }
        }
        this.keys = Collections.unmodifiableSet(usable);
        this.keyByName = Map.copyOf(byName);
        log.info("음식 사진 {}개 (카탈로그와 연결된 사진 {}개)", found.size(), usable.size());
    }

    /** 이 메뉴(menu_key)에 쓸 수 있는 사진이 있는가. */
    public boolean has(String menuKey) {
        return menuKey != null && keys.contains(menuKey);
    }

    /** 브라우저가 받는 사진 주소. 사진이 없으면 빈 값. */
    public Optional<String> url(String menuKey) {
        return has(menuKey) ? Optional.of("/images/foods/" + menuKey + ".webp") : Optional.empty();
    }

    /** 카탈로그 표준 이름(name_ko)과 정확히 같은 메뉴의 사진 키. 별칭·부분 일치로는 찾지 않는다. */
    public Optional<String> keyForName(String nameKo) {
        return Optional.ofNullable(nameKo == null ? null : keyByName.get(nameKo));
    }

    /** 사진 바이트. 파일 이름은 카탈로그 키 목록에 있는 값으로만 만든다(사용자 입력을 경로로 쓰지 않음). */
    public Optional<byte[]> bytes(String menuKey) {
        if (!has(menuKey)) return Optional.empty();
        try (InputStream in = resolver.getResource(LOCATION + menuKey + ".webp").getInputStream()) {
            return Optional.of(in.readAllBytes());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public Set<String> keys() {
        return keys;
    }
}
