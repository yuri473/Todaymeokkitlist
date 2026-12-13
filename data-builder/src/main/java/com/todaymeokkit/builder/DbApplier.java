package com.todaymeokkit.builder;

import java.sql.*;
import java.util.*;

/**
 * --apply: 미리 마이그레이션된 MySQL(앱과 같은 DB)에 canonical_key 기준 upsert (명세 §10-6).
 * <ul>
 *   <li>단일 트랜잭션. 하나라도 실패하면 전부 롤백</li>
 *   <li>Builder 데이터셋 행(source_ref가 'mfds-nutri-std:'로 시작)만 이름·분류·출처를 갱신. 알레르기 값은 건드리지 않음</li>
 *   <li>대표 20개(default_position 있음)와 키가 같으면 기존 행을 그대로 두고 매칭 건수만 센다</li>
 *   <li>음식 카탈로그가 관리하는 행(catalog_key 있음, catalog 명령)은 이름·분류를 덮어쓰지 않고 건수만 센다</li>
 *   <li>음식 카탈로그가 이미 반영된 DB(catalog_order 있는 행 존재)에서는 새 행을 active=FALSE로 넣는다.
 *       카탈로그 밖 메뉴는 비활성이라는 반영 규칙(docs/CONTRACT.md §2)을 다시 실행해도 지키기 위해서다</li>
 *   <li>그 밖의 데이터셋·수동 관리 행과 키가 겹치면 적용을 중단한다</li>
 *   <li>아무것도 지우지 않는다. 이번 결과에 없는 기존 Builder 행은 남기고 건수만 보고</li>
 *   <li>별칭(menu_alias): 원천에서 본 표기와 승인된 별칭을 추가. 기존 별칭은 바꾸지 않음</li>
 * </ul>
 */
final class DbApplier {
    static final String PREFIX = MfdsAdapter.FORMAT + ":";

    record Summary(int inserted, int updated, int unchanged, int matchedDefault, int previousNotInRun,
                   int aliasInserted, int aliasUnchanged, List<String> aliasSkipped, int catalogManaged,
                   int insertedInactive) {}

    static final class ConflictException extends Exception {
        final List<String> conflicts;
        ConflictException(List<String> conflicts) {
            super("다른 데이터셋·수동 관리 메뉴와 키가 겹쳐 적용을 중단했습니다: " + conflicts);
            this.conflicts = conflicts;
        }
    }

    static Summary apply(Connection c, Pipeline.Result result, Rules rules) throws SQLException, ConflictException {
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        try {
            int inserted = 0, updated = 0, unchanged = 0, matchedDefault = 0, catalogManaged = 0;
            boolean catalogApplied;
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT EXISTS (SELECT 1 FROM menu WHERE catalog_order IS NOT NULL)")) {
                rs.next();
                catalogApplied = rs.getBoolean(1);
            }
            List<String> conflicts = new ArrayList<>();
            Map<String, Long> menuIds = new HashMap<>();
            try (PreparedStatement find = c.prepareStatement(
                         "SELECT id, name, category, source_ref, default_position, catalog_key FROM menu WHERE canonical_key = ? FOR UPDATE");
                 PreparedStatement insert = c.prepareStatement(
                         "INSERT INTO menu (canonical_key, name, name_en, category, allergen_status, allergen_tags, source_ref, default_position, active) "
                                 + "VALUES (?, ?, NULL, ?, 'UNKNOWN', JSON_ARRAY(), ?, NULL, ?)", Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement update = c.prepareStatement(
                         "UPDATE menu SET name = ?, category = ?, source_ref = ? WHERE id = ?")) {
                for (Pipeline.Menu m : result.menus) {
                    String sourceRef = PREFIX + m.representativeSourceId();
                    find.setString(1, m.canonicalKey());
                    try (ResultSet rs = find.executeQuery()) {
                        if (!rs.next()) {
                            insert.setString(1, m.canonicalKey());
                            insert.setString(2, m.name());
                            insert.setString(3, m.category());
                            insert.setString(4, sourceRef);
                            insert.setBoolean(5, !catalogApplied);
                            insert.executeUpdate();
                            try (ResultSet keys = insert.getGeneratedKeys()) { keys.next(); menuIds.put(m.canonicalKey(), keys.getLong(1)); }
                            inserted++;
                            continue;
                        }
                        long id = rs.getLong(1);
                        menuIds.put(m.canonicalKey(), id);
                        String name = rs.getString(2), category = rs.getString(3), ref = rs.getString(4);
                        rs.getInt(5);
                        if (!rs.wasNull()) { matchedDefault++; continue; } // 대표 20개는 그대로
                        if (rs.getString(6) != null) { catalogManaged++; continue; } // 카탈로그가 관리 (catalog 명령)
                        if (ref == null || !ref.startsWith(PREFIX)) { conflicts.add(m.canonicalKey() + " (기존 출처 " + ref + ")"); continue; }
                        if (name.equals(m.name()) && category.equals(m.category()) && ref.equals(sourceRef)) { unchanged++; continue; }
                        update.setString(1, m.name());
                        update.setString(2, m.category());
                        update.setString(3, sourceRef);
                        update.setLong(4, id);
                        update.executeUpdate();
                        updated++;
                    }
                }
            }
            if (!conflicts.isEmpty()) throw new ConflictException(conflicts);

            // 별칭: 원천 표기(공백 유지 형태)와 승인된 별칭
            Set<String> canonicalKeys = new HashSet<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT canonical_key FROM menu")) {
                while (rs.next()) canonicalKeys.add(rs.getString(1));
            }
            Map<String, String> wanted = new TreeMap<>(); // alias_key → canonical_key
            for (Pipeline.Menu m : result.menus) for (String a : m.appAliasKeys()) wanted.put(a, m.canonicalKey());
            for (Rules.Alias a : rules.aliases.values()) {
                if (menuIds.containsKey(a.canonicalKey())) wanted.putIfAbsent(a.aliasKey(), a.canonicalKey());
            }
            int aliasInserted = 0, aliasUnchanged = 0;
            List<String> aliasSkipped = new ArrayList<>();
            try (PreparedStatement findAlias = c.prepareStatement("SELECT menu_id FROM menu_alias WHERE alias_key = ?");
                 PreparedStatement insAlias = c.prepareStatement("INSERT INTO menu_alias (alias_key, menu_id) VALUES (?, ?)")) {
                for (var e : wanted.entrySet()) {
                    String aliasKey = e.getKey();
                    long target = menuIds.get(e.getValue());
                    if (canonicalKeys.contains(aliasKey)) { aliasSkipped.add(aliasKey + " (다른 메뉴의 정식 키)"); continue; }
                    findAlias.setString(1, aliasKey);
                    try (ResultSet rs = findAlias.executeQuery()) {
                        if (rs.next()) {
                            if (rs.getLong(1) == target) aliasUnchanged++;
                            else aliasSkipped.add(aliasKey + " (이미 다른 메뉴의 별칭, 기존 유지)");
                            continue;
                        }
                    }
                    insAlias.setString(1, aliasKey);
                    insAlias.setLong(2, target);
                    insAlias.executeUpdate();
                    aliasInserted++;
                }
            }

            int previous = 0;
            Set<String> current = new HashSet<>();
            result.menus.forEach(m -> current.add(m.canonicalKey()));
            try (PreparedStatement ps = c.prepareStatement("SELECT canonical_key FROM menu WHERE source_ref LIKE ?")) {
                ps.setString(1, PREFIX + "%");
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) if (!current.contains(rs.getString(1))) previous++; }
            }
            c.commit();
            return new Summary(inserted, updated, unchanged, matchedDefault, previous, aliasInserted, aliasUnchanged, aliasSkipped, catalogManaged,
                    catalogApplied ? inserted : 0);
        } catch (SQLException | ConflictException | RuntimeException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(auto);
        }
    }
}
