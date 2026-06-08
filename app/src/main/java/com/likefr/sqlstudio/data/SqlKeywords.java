package com.likefr.sqlstudio.data;

public class SqlKeywords {

    public static final String[] KEYWORDS = {
        // SQL keywords
        "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE",
        "CREATE", "ALTER", "DROP", "TABLE", "INDEX", "VIEW",
        "JOIN", "LEFT JOIN", "RIGHT JOIN", "INNER JOIN", "OUTER JOIN", "CROSS JOIN", "FULL JOIN",
        "ON", "AND", "OR", "NOT", "IN", "EXISTS", "BETWEEN", "LIKE",
        "ORDER BY", "GROUP BY", "HAVING", "LIMIT", "OFFSET", "DISTINCT",
        "UNION", "ALL", "AS", "SET", "VALUES", "INTO",
        "IF", "ELSE", "CASE", "WHEN", "THEN", "END",
        "BEGIN", "COMMIT", "ROLLBACK", "TRUNCATE",
        "PRIMARY KEY", "FOREIGN KEY", "UNIQUE", "CHECK", "DEFAULT", "NOT NULL", "NULL", "IS",
        "NULLS FIRST", "NULLS LAST", "ASC", "DESC",
        "WITH", "RECURSIVE", "RETURNING", "CONFLICT", "CONSTRAINT", "REFERENCES",
        "CASCADE", "RESTRICT",
        "OVER", "PARTITION", "WINDOW", "RANK", "ROW_NUMBER",
        "COUNT", "SUM", "AVG", "MIN", "MAX", "COALESCE", "CAST",
        "EXTRACT", "DATE_TRUNC", "NOW", "CURRENT_TIMESTAMP",
        // PostgreSQL functions
        "NULLIF", "GREATEST", "LEAST", "ARRAY_AGG", "STRING_AGG",
        "DENSE_RANK", "LAG", "LEAD", "FIRST_VALUE", "LAST_VALUE",
        // PostgreSQL types
        "INTEGER", "BIGINT", "SMALLINT", "SERIAL", "BIGSERIAL",
        "VARCHAR", "TEXT", "CHAR", "CHARACTER", "BOOLEAN",
        "DATE", "TIME", "TIMESTAMP", "TIMESTAMPTZ",
        "NUMERIC", "DECIMAL", "REAL", "DOUBLE PRECISION", "FLOAT",
        "JSON", "JSONB", "BYTEA", "UUID",
        "CIDR", "INET", "MACADDR",
        "POINT", "LINE", "BOX", "PATH", "POLYGON", "CIRCLE",
        "INTERVAL", "BIT", "BIT VARYING", "MONEY", "XML",
        "TSVECTOR", "TSQUERY", "HSTORE",
        // PostgreSQL specific
        "REGCLASS", "REGTYPE", "OID", "NEXTVAL", "SETVAL", "CURRVAL",
        "ONLY", "CONCURRENTLY",
        "IF EXISTS", "IF NOT EXISTS",
        "TEMPORARY", "TEMP", "UNLOGGED", "MATERIALIZED",
        "ILIKE", "SIMILAR TO", "ANY", "SOME",
        "EXCLUDE", "FILTER", "WITHIN", "OVERLAPS",
        "CONTAINS", "CONTAINED BY", "ISNULL", "NOTNULL",
        // psql commands
        "\\d", "\\dt", "\\di", "\\df"
    };
}
