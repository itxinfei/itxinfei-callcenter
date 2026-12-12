#!/bin/bash
set -e

# -------------------------------------------------------
# 1. 生成 odbc.ini（如果缺失或为空）
# -------------------------------------------------------
if [ ! -s /etc/odbc.ini ]; then
    echo "Warning: /etc/odbc.ini is missing or empty. Generating from environment variables..."
    cat > /etc/odbc.ini <<EOF
[asterisk-connector]
Description = MySQL connection to 'asterisk' database
Driver = ${DB_DRIVER:-MariaDB Unicode}
Database = ${DB_DATABASE:-asterisk}
Server = ${DB_HOST:-127.0.0.1}
Port = ${DB_PORT:-3306}
UserName = ${DB_USERNAME:-asterisk}
Password = ${DB_PASSWORD:-asterisk}
Option = ${DB_OPTION:-3}
Charset = ${DB_CHARSET:-utf8}
EOF
fi

# -------------------------------------------------------
# 2. 替换 res_odbc.conf 中的占位符
# -------------------------------------------------------
if [ -f /etc/asterisk/res_odbc.conf ]; then
    if mountpoint -q /etc/asterisk/res_odbc.conf 2>/dev/null; then
        echo "SKIP: res_odbc.conf is bind-mounted, no changes made."
    else
        export DB_USERNAME_VALUE="${DB_USERNAME:-root}"
        export DB_PASSWORD_VALUE="${DB_PASSWORD:?need DB_PASSWORD}"
        perl -pi -e 's/\{\{DB_USERNAME\}\}/$ENV{DB_USERNAME_VALUE}/g' /etc/asterisk/res_odbc.conf
        perl -pi -e 's/\{\{DB_PASSWORD\}\}/$ENV{DB_PASSWORD_VALUE}/g' /etc/asterisk/res_odbc.conf
        echo "res_odbc.conf: username and password replaced."
    fi
fi

# -------------------------------------------------------
# 3. 配置 pjsip.conf 外网地址
# -------------------------------------------------------
if [ -f /etc/asterisk/pjsip.conf ]; then
    if mountpoint -q /etc/asterisk/pjsip.conf 2>/dev/null; then
        echo "SKIP: pjsip.conf is bind-mounted, no changes made."
    else
        if [ -n "$EXTERNAL_ADDRESS" ]; then
            export EXTERNAL_ADDRESS_VALUE="$EXTERNAL_ADDRESS"
            perl -0pi -e 's/^;\{\{EXTERNAL_ADDRESS\}\}/"external_media_address=" . $ENV{EXTERNAL_ADDRESS_VALUE} . "\nexternal_signaling_address=" . $ENV{EXTERNAL_ADDRESS_VALUE}/me' /etc/asterisk/pjsip.conf
            echo "pjsip.conf: external addresses set to ${EXTERNAL_ADDRESS}"
        else
            perl -0pi -e 's/^;\{\{EXTERNAL_ADDRESS\}\}.*\n//m' /etc/asterisk/pjsip.conf
            echo "pjsip.conf: EXTERNAL_ADDRESS not set, placeholder removed."
        fi
    fi
fi

# -------------------------------------------------------
# 4. 替换 extensions.conf 中的 AGI 地址
# -------------------------------------------------------
if [ -f /etc/asterisk/extensions.conf ]; then
    # 注意：/etc/asterisk 通常是命名卷，mountpoint 对卷内文件也会判定为"已挂载"，
    # 用它做跳过条件会导致 {{AGI_HOST}} 永远不被渲染、AGI 解析不到主机（实测 200 路全 603）。
    export AGI_HOST_VALUE="${AGI_HOST:-itxinfei-callcenter-boot}"
    if grep -q '{{AGI_HOST}}' /etc/asterisk/extensions.conf 2>/dev/null; then
        perl -pi -e 's/\{\{AGI_HOST\}\}/$ENV{AGI_HOST_VALUE}/g' /etc/asterisk/extensions.conf
        echo "extensions.conf: AGI host set to ${AGI_HOST_VALUE}"
    else
        echo "WARN: extensions.conf 内已无 {{AGI_HOST}} 占位符，跳过渲染，请自行确认 AGI 地址"
    fi
fi

# -------------------------------------------------------
# 4.1 替换 extensions.conf 中的录音回传地址
# -------------------------------------------------------
if [ -f /etc/asterisk/extensions.conf ]; then
    # URL 含 http:// 斜杠，必须用 s{}...{} 形式，否则 perl 把替换串里的 / 当分隔符报错
    export ITXINFEI_CALLCENTER_RECORD_URL_VALUE="${ITXINFEI_CALLCENTER_RECORD_URL:-}"
    if grep -q '{{ITXINFEI_CALLCENTER_RECORD_URL}}' /etc/asterisk/extensions.conf 2>/dev/null; then
        perl -pi -e 's{\{\{ITXINFEI_CALLCENTER_RECORD_URL\}\}}{$ENV{ITXINFEI_CALLCENTER_RECORD_URL_VALUE}}g' /etc/asterisk/extensions.conf
        echo "extensions.conf: record upload url set to '${ITXINFEI_CALLCENTER_RECORD_URL_VALUE}'"
    else
        echo "WARN: extensions.conf 内已无 {{ITXINFEI_CALLCENTER_RECORD_URL}} 占位符，跳过渲染"
    fi
fi

# -------------------------------------------------------
# 5. 生成 WSS 自签证书（仅内网联调；生产应挂载正式证书）
# -------------------------------------------------------
KEYS_DIR=/etc/asterisk/keys
if [ ! -s "$KEYS_DIR/asterisk.pem" ] || [ ! -s "$KEYS_DIR/asterisk.key" ]; then
    mkdir -p "$KEYS_DIR"
    CERT_CN="${WSS_CERT_CN:-itxinfei-callcenter.local}"
    CERT_IP="${WSS_CERT_IP:-192.168.20.88}"
    openssl req -x509 -newkey rsa:2048 -nodes -days 825 \
        -keyout "$KEYS_DIR/asterisk.key" \
        -out "$KEYS_DIR/asterisk.pem" \
        -subj "/CN=${CERT_CN}" \
        -addext "subjectAltName=IP:${CERT_IP},DNS:${CERT_CN}" >/dev/null 2>&1
    chmod 600 "$KEYS_DIR/asterisk.key"
    echo "WSS self-signed certificate generated: CN=${CERT_CN}, IP=${CERT_IP}"
fi

# -------------------------------------------------------
# 6. 其他固定操作
# -------------------------------------------------------
# 避免重复添加 hosts 记录
if ! grep -q "127.0.0.1 $(hostname)" /etc/hosts 2>/dev/null; then
    echo "127.0.0.1 $(hostname)" >> /etc/hosts
fi

exec "$@"