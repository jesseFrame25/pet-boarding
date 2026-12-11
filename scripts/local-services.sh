#!/bin/bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
local_dir="$root/.local"
db_bin="${PET_MYSQL_BIN:-/usr/local/mysql/bin}"
redis_server="${PET_REDIS_SERVER:-$(command -v redis-server)}"
redis_cli="${PET_REDIS_CLI:-$(command -v redis-cli)}"
umask 077
mkdir -p "$local_dir/mysql" "$local_dir/redis" "$local_dir/uploads"
socket="$local_dir/mysql.sock"
if [[ ! -d "$local_dir/mysql/mysql" ]]; then
    "$db_bin/mysqld" --no-defaults --initialize-insecure --datadir="$local_dir/mysql" \
        --log-error="$local_dir/mysql-init.log"
fi
if ! "$db_bin/mysqladmin" --no-defaults --socket="$socket" --user=root ping >/dev/null 2>&1; then
    "$db_bin/mysqld" --no-defaults --daemonize --datadir="$local_dir/mysql" \
        --socket="$socket" --port=3312 --bind-address=127.0.0.1 --mysqlx=OFF \
        --pid-file="$local_dir/mysql.pid" --log-error="$local_dir/mysql.log"
fi
if ! "$redis_cli" -h 127.0.0.1 -p 6382 ping 2>/dev/null | grep -q PONG; then
    "$redis_server" --daemonize yes --bind 127.0.0.1 --port 6382 \
        --dir "$local_dir/redis" --pidfile "$local_dir/redis.pid" --logfile "$local_dir/redis.log" \
        --protected-mode yes --appendonly yes
fi
root_cfg="$local_dir/mysql-admin.cnf"
app_cfg="$local_dir/mysql-app.cnf"
if [[ ! -f "$root_cfg" ]]; then
    root_pass="$(openssl rand -hex 24)"
    app_pass="$(openssl rand -hex 24)"
    token_secret="$(openssl rand -hex 48)"
    "$db_bin/mysql" --no-defaults --socket="$socket" --user=root <<SQL
CREATE DATABASE IF NOT EXISTS pet_boarding CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'pet_boarding'@'127.0.0.1' IDENTIFIED BY '$app_pass';
GRANT ALL PRIVILEGES ON pet_boarding.* TO 'pet_boarding'@'127.0.0.1';
ALTER USER 'root'@'localhost' IDENTIFIED BY '$root_pass';
SQL
    cat > "$root_cfg" <<CFG
[client]
user=root
password=$root_pass
socket=$socket
CFG
    cat > "$app_cfg" <<CFG
[client]
user=pet_boarding
password=$app_pass
host=127.0.0.1
port=3312
database=pet_boarding
CFG
    cat > "$local_dir/application-workstation.yml" <<CFG
server:
  address: 127.0.0.1
  port: 8082
ruoyi:
  name: 宠伴寄养
  profile: "$local_dir/uploads"
spring:
  datasource:
    druid:
      master:
        url: jdbc:mysql://127.0.0.1:3312/pet_boarding?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
        username: pet_boarding
        password: "$app_pass"
      statViewServlet:
        enabled: false
  data:
    redis:
      host: 127.0.0.1
      port: 6382
      database: 0
token:
  secret: "$token_secret"
CFG
fi
mysql=("$db_bin/mysql" "--defaults-file=$app_cfg")
if [[ "$("${mysql[@]}" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'sys_user'")" == 0 ]]; then
    "${mysql[@]}" < "$root/backend/sql/ry_20261117.sql"
    "${mysql[@]}" < "$root/backend/sql/quartz.sql"
    "${mysql[@]}" -e "UPDATE sys_config SET config_value = 'false' WHERE config_key = 'sys.account.captchaEnabled'"
fi
"${mysql[@]}" < "$root/backend/sql/pet_boarding.sql"
printf '%s\n' '宠物寄养 MySQL (3312) 和 Redis (6382) 已就绪。'
