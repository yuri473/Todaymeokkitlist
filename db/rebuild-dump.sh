#!/usr/bin/env bash
# 제출용 덤프(db/menu_battle.sql)를 다시 만든다. 운영 DB는 건드리지 않고 격리 DB(WORK_DB)에서만 작업한다.
#   기존 덤프 복원 → 현재 앱으로 Flyway 마이그레이션 → 카탈로그 반영(--apply, 재실행 변경 0 확인) → 덤프
# 마이그레이션이 추가되면(제출 직전 포함) 이 스크립트를 다시 돌리고 결과 덤프를 검증한다.
#
#   DB_USERNAME=menu_app DB_PASSWORD=... ADMIN_USER=root ADMIN_PASSWORD=... db/rebuild-dump.sh
# 환경변수: DB_HOST(localhost) DB_PORT(3306) WORK_DB(menu_battle_rebuild)
#   DB_USERNAME/DB_PASSWORD: 앱·데이터 빌더가 쓰는 계정(WORK_DB 전체 권한)
#   ADMIN_USER/ADMIN_PASSWORD: WORK_DB를 지우고 만들고 덤프하는 계정(기본값은 DB_USERNAME/DB_PASSWORD)
set -euo pipefail
cd "$(dirname "$0")/.."

DB_HOST=${DB_HOST:-localhost}
DB_PORT=${DB_PORT:-3306}
WORK_DB=${WORK_DB:-menu_battle_rebuild}
: "${DB_USERNAME:?DB_USERNAME이 필요합니다}"
DB_PASSWORD=${DB_PASSWORD:-}
ADMIN_USER=${ADMIN_USER:-$DB_USERNAME}
export MYSQL_PWD="${ADMIN_PASSWORD:-$DB_PASSWORD}"   # mysql 명령줄에 비밀번호를 남기지 않는다
case "$WORK_DB" in menu_battle) echo "운영 DB 이름은 쓸 수 없습니다" >&2; exit 2;; esac

MYSQL=(mysql -h "$DB_HOST" -P "$DB_PORT" -u "$ADMIN_USER" --default-character-set=utf8mb4)
JDBC="jdbc:mysql://$DB_HOST:$DB_PORT/$WORK_DB"
mkdir -p build/dump
LOG=build/dump/app-migrate.log

echo "1) 격리 DB $WORK_DB 에 기존 덤프 복원"
"${MYSQL[@]}" -e "DROP DATABASE IF EXISTS \`$WORK_DB\`; CREATE DATABASE \`$WORK_DB\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
"${MYSQL[@]}" "$WORK_DB" < db/menu_battle.sql

echo "2) 앱을 한 번 기동해 Flyway 마이그레이션 (스케줄러 끔: 데모 데이터 보존)"
./gradlew -q :app:bootJar :data-builder:installDist
JAR=$(ls app/build/libs/*.jar | grep -v plain | head -1)
java -jar "$JAR" --spring.datasource.url="$JDBC" --spring.datasource.username="$DB_USERNAME" \
  --spring.datasource.password="$DB_PASSWORD" --app.scheduler.enabled=false --server.port=0 > "$LOG" 2>&1 &
APP=$!
trap 'kill $APP 2>/dev/null || true' EXIT
for _ in $(seq 1 120); do
  grep -q "Started TodayMeokkitApplication" "$LOG" && break
  kill -0 $APP 2>/dev/null || { echo "앱 기동 실패: $LOG" >&2; exit 1; }
  sleep 1
done
grep -q "Started TodayMeokkitApplication" "$LOG" || { echo "앱 기동 시간 초과: $LOG" >&2; exit 1; }
kill $APP; wait $APP 2>/dev/null || true
trap - EXIT

echo "3) 카탈로그 반영 + 재실행 확인"
BUILDER=data-builder/build/install/data-builder/bin/data-builder
DB_URL="$JDBC" DB_USERNAME="$DB_USERNAME" DB_PASSWORD="$DB_PASSWORD" "$BUILDER" catalog --catalog data/catalog --output-dir build/dump/catalog-apply --apply
DB_URL="$JDBC" DB_USERNAME="$DB_USERNAME" DB_PASSWORD="$DB_PASSWORD" "$BUILDER" catalog --catalog data/catalog --output-dir build/dump/catalog-rerun --apply
grep -q '변경 없음' build/dump/catalog-rerun/catalog-report.json \
  || { echo "재실행에서 변경이 생겼습니다: build/dump/catalog-rerun" >&2; exit 1; }

echo "4) 덤프"
mysqldump -h "$DB_HOST" -P "$DB_PORT" -u "$ADMIN_USER" --single-transaction --routines --no-tablespaces \
  --skip-dump-date --default-character-set=utf8mb4 "$WORK_DB" > build/dump/menu_battle.sql
mv build/dump/menu_battle.sql db/menu_battle.sql
"${MYSQL[@]}" -N -e "SELECT CONCAT('flyway ', MAX(version)) FROM \`$WORK_DB\`.flyway_schema_history WHERE success;
  SELECT CONCAT('menu active ', SUM(active), ' / all ', COUNT(*)) FROM \`$WORK_DB\`.menu;"
echo "완료: db/menu_battle.sql (리포트: build/dump/catalog-apply)"
