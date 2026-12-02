package com.todaymeokkit.support;

import java.lang.annotation.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * TEST_DB_URL이 있을 때만 실행. @Inherited라서 하위 클래스와 @Nested 테스트에도 적용된다.
 * (JUnit의 @EnabledIfEnvironmentVariable 자체는 상속되지 않는다.)
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
public @interface RequiresMySql {}
