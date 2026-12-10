package com.todaymeokkit.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.stereotype.Component;

/** 카탈로그 정식 키에 연결되는 음식 특징 초안. 식이 안전 정보와는 별개다. */
@Component
public class FoodFeatures {
    public record Food(String key, String family, String nameEn, Set<String> tags) {}
    private final Map<String, Food> foods = new LinkedHashMap<>();

    public FoodFeatures() throws IOException {
        try (var stream = FoodFeatures.class.getResourceAsStream("/data/food-features.tsv")) {
            if (stream == null) throw new IOException("food-features.tsv missing");
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] columns = line.split("\t");
                    Food food = new Food(columns[0], columns[1], columns[2],
                            Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(columns[3].split(",")))));
                    foods.put(food.key(), food);
                }
            }
        }
    }

    public Food find(String key) { return foods.get(key); }
    public String englishName(String key, String existing) {
        if (existing != null && !existing.isBlank()) return existing;
        Food food = find(key);
        return food == null ? existing : food.nameEn();
    }

    public Collection<Food> all() { return foods.values(); }

    public static double overlap(Set<String> selected, Set<String> candidate) {
        if (selected.isEmpty()) return 0;
        int shared = 0;
        for (String tag : selected) if (candidate.contains(tag)) shared++;
        return (double) shared / selected.size();
    }

    public static double similarity(Set<String> first, Set<String> second) {
        Set<String> union = new HashSet<>(first);
        union.addAll(second);
        if (union.isEmpty()) return 0;
        int shared = 0;
        for (String tag : first) if (second.contains(tag)) shared++;
        return (double) shared / union.size();
    }
}
