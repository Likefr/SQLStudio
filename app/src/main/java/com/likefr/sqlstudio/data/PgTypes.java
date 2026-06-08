package com.likefr.sqlstudio.data;

import java.util.Arrays;
import java.util.List;

public class PgTypes {
    public static final List<String> ALL = Arrays.asList(
        // 数值
        "SMALLINT", "INTEGER", "BIGINT", "DECIMAL", "NUMERIC",
        "REAL", "DOUBLE PRECISION", "SMALLSERIAL", "SERIAL", "BIGSERIAL",
        "INT2", "INT4", "INT8", "FLOAT4", "FLOAT8",
        // 字符
        "CHARACTER VARYING", "VARCHAR", "CHARACTER", "CHAR", "TEXT", "BPCHAR",
        // 二进制
        "BYTEA",
        // 日期时间
        "DATE", "TIME", "TIME WITH TIME ZONE", "TIMESTAMP",
        "TIMESTAMP WITH TIME ZONE", "INTERVAL",
        "TIMESTAMPTZ", "TIMETZ",
        // 布尔
        "BOOLEAN", "BOOL",
        // 金币
        "MONEY",
        // 位串
        "BIT", "BIT VARYING", "VARBIT",
        // UUID
        "UUID",
        // XML / JSON
        "XML", "JSON", "JSONB",
        // 几何
        "POINT", "LINE", "LSEG", "BOX", "PATH", "POLYGON", "CIRCLE",
        // 网络
        "CIDR", "INET", "MACADDR", "MACADDR8",
        // 文本搜索
        "TSVECTOR", "TSQUERY",
        // 数组
        "ARRAY",
        // 其他
        "OID", "REGCLASS", "REGTYPE", "REGPROC", "REGPROCEDURE",
        "REGOPERATOR", "REGOPER", "REGNAMESPACE", "REGROLE",
        "NAME", "INT4RANGE", "INT8RANGE", "NUMRANGE",
        "TSRANGE", "TSTZRANGE", "DATERANGE",
        "PG_LSN", "PG_SNAPSHOT", "TXID_SNAPSHOT",
        "HSTORE", "LTREE", "CUBE", "ISN"
    );

    public static final List<String> KEY_TYPES = Arrays.asList(
        "", "PK (主键)", "UQ (唯一)"
    );
}
