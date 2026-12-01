package com.todaymeokkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.todaymeokkit.domain.MenuKeys;
import org.junit.jupiter.api.Test;

class MenuKeysTest {
    @Test
    void collapsesWhitespaceAndLowercases() {
        assertEquals("cheese pizza", MenuKeys.normalize("  Cheese \t  PIZZA "));
    }

    @Test
    void appliesNfkc() {
        assertEquals("pizza", MenuKeys.normalize("ＰＩＺＺＡ")); // 전각 → 반각
    }

    @Test
    void modifiersArePreserved() {
        assertNotEquals(MenuKeys.normalize("돈가스"), MenuKeys.normalize("치즈돈가스"));
    }
}
