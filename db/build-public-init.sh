#!/usr/bin/env bash
# 공개 배포(Railway)용 초기 DB(db/public-init.sql)를 만든다.
#   빈 격리 DB → 현재 앱으로 Flyway V1~최신 적용 → 음식 카탈로그 반영(--apply, 재실행 변경 0 확인)
#   → 계정·방·모임 등 사용자 데이터가 하나도 없는지 확인 → 덤프
# 제출용 덤프(db/menu_battle.sql, 데모 계정·데모 방 포함)와 달리 사람이 만든 데이터는 넣지 않는다.
# 운영 DB와 팀원 DB는 건드리지 않고 WORK_DB에서만 작업한다.
#
#   DB_USERNAME=menu_app DB_PASSWORD=... ADMIN_USER=root ADMIN_PASSWORD=... db/build-public-init.sh
# 환경변수: DB_HOST(localhost) DB_PORT(3306) WORK_DB(menu_battle_public)
#   DB_USERNAME/DB_PASSWORD: 앱·데이터 빌더가 쓰는 계정(WORK_DB 전체 권한)
#   ADMIN_USER/ADMIN_PASSWORD: WORK_DB를 지우고 만들고 덤프하는 계정(기본값은 DB_USERNAME/DB_PASSWORD)
set -euo pipefail
cd "$(dirname "$0")/.."

DB_HOST=${DB_HOST:-localhost}
DB_PORT=${DB_PORT:-3306}
WORK_DB=${WORK_DB:-menu_battle_public}
: "${DB_USERNAME:?DB_USERNAME이 필요합니다}"
DB_PASSWORD=${DB_PASSWORD:-}
ADMIN_USER=${ADMIN_USER:-$DB_USERNAME}
export MYSQL_PWD="${ADMIN_PASSWORD:-$DB_PASSWORD}"   # mysql 명령줄에 비밀번호를 남기지 않는다
case "$WORK_DB" in menu_battle|menu_battle_test) echo "개발·테스트 DB 이름은 쓸 수 없습니다" >&2; exit 2;; esac

MYSQL=(mysql -h "$DB_HOST" -P "$DB_PORT" -u "$ADMIN_USER" --default-character-set=utf8mb4)
JDBC="jdbc:mysql://$DB_HOST:$DB_PORT/$WORK_DB"
OUT=build/public-init
mkdir -p "$OUT"
LOG=$OUT/app-migrate.log

echo "1) 빈 격리 DB $WORK_DB 만들기"
"${MYSQL[@]}" -e "DROP DATABASE IF EXISTS \`$WORK_DB\`; CREATE DATABASE \`$WORK_DB\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"

echo "2) 앱을 한 번 기동해 Flyway 마이그레이션 (카탈로그는 아직 없으므로 tsv로 기동, 스케줄러·데모 데이터 끔)"
./gradlew -q :app:bootJar :data-builder:installDist
JAR=$(ls app/build/libs/*.jar | grep -v plain | head -1)
java -jar "$JAR" --spring.datasource.url="$JDBC" --spring.datasource.username="$DB_USERNAME" \
  --spring.datasource.password="$DB_PASSWORD" --app.catalog.source=tsv --app.scheduler.enabled=false \
  --app.demo-seed=false --server.port=0 > "$LOG" 2>&1 &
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

echo "3) 음식 카탈로그 반영 + 재실행 확인"
BUILDER=data-builder/build/install/data-builder/bin/data-builder
DB_URL="$JDBC" DB_USERNAME="$DB_USERNAME" DB_PASSWORD="$DB_PASSWORD" "$BUILDER" catalog --catalog data/catalog --output-dir "$OUT/catalog-apply" --apply
DB_URL="$JDBC" DB_USERNAME="$DB_USERNAME" DB_PASSWORD="$DB_PASSWORD" "$BUILDER" catalog --catalog data/catalog --output-dir "$OUT/catalog-rerun" --apply
grep -q '변경 없음' "$OUT/catalog-rerun/catalog-report.json" \
  || { echo "재실행에서 변경이 생겼습니다: $OUT/catalog-rerun" >&2; exit 1; }

echo "4) 사용자 데이터가 없는지 확인 (카탈로그·마이그레이션 기록 외 모든 표는 0행이어야 한다)"
CATALOG="'flyway_schema_history','menu','menu_alias','menu_family','menu_feature','menu_feature_policy','feature_tag','tag_relation','reason','menu_reason_option','menu_independent_option'"
LEFT=0
while read -r t; do
  n=$("${MYSQL[@]}" -N -e "SELECT COUNT(*) FROM \`$WORK_DB\`.\`$t\`")
  if [ "$n" != 0 ]; then echo "  사용자 데이터 표 $t: ${n}행" >&2; LEFT=1; fi
done < <("${MYSQL[@]}" -N -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$WORK_DB' AND table_type='BASE TABLE' AND table_name NOT IN ($CATALOG)")
[ "$LEFT" = 0 ] || { echo "사용자 데이터가 남아 있어 덤프하지 않습니다" >&2; exit 1; }

echo "5) 덤프 (GTID·덤프 시각·DB 이름 없이: 어느 DB 이름에나 넣을 수 있다)"
mysqldump -h "$DB_HOST" -P "$DB_PORT" -u "$ADMIN_USER" --single-transaction --no-tablespaces --set-gtid-purged=OFF \
  --skip-dump-date --default-character-set=utf8mb4 "$WORK_DB" > "$OUT/public-init.sql"
mv "$OUT/public-init.sql" db/public-init.sql
"${MYSQL[@]}" -N -e "SELECT CONCAT('flyway ', MAX(CAST(version AS UNSIGNED))) FROM \`$WORK_DB\`.flyway_schema_history WHERE success;
  SELECT CONCAT('menu active ', SUM(active), ' / all ', COUNT(*)) FROM \`$WORK_DB\`.menu;"
echo "완료: db/public-init.sql (리포트: $OUT/catalog-apply)"
