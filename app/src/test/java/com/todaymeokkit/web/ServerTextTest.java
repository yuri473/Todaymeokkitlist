package com.todaymeokkit.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class ServerTextTest {
    final ServerText text;

    ServerTextTest() throws Exception {
        text = new ServerText();
    }

    @Test
    void translatesExactAndParameterizedMessagesOnlyInEnglish() {
        assertThat(text.size()).isGreaterThan(70);
        assertThat(text.translate("방장만 할 수 있어요.", Locale.ENGLISH)).isEqualTo("Only the host can do this.");
        assertThat(text.translate("3명 이상 모여야 시작할 수 있어요.", Locale.ENGLISH)).isEqualTo("At least 3 people are needed to start.");
        assertThat(text.translate("CSV로 추가할 수 있는 메뉴는 모두 36개까지예요. (지금 30개)", Locale.ENGLISH))
                .isEqualTo("Up to 36 menus can be added from CSV in total (currently 30).");
        assertThat(text.translate("이미 후보에 있는 메뉴예요. (돈가스)", Locale.ENGLISH)).isEqualTo("Already a candidate (돈가스).");
        assertThat(text.translate("방장만 할 수 있어요.", Locale.KOREAN)).isEqualTo("방장만 할 수 있어요.");
        assertThat(text.translate("카탈로그에 없는 문장", Locale.ENGLISH)).isEqualTo("카탈로그에 없는 문장");
    }
}
