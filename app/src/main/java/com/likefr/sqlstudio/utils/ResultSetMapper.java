package com.likefr.sqlstudio.utils;

import java.lang.reflect.Field;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;

public class ResultSetMapper {

    public static <T> List<T> mapResultSetToEntity(ResultSet rs, Class<T> clazz) throws Exception {
        List<T> list = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        while (rs.next()) {
            T obj = clazz.getDeclaredConstructor().newInstance();

            for (int i = 1; i <= columnCount; i++) {
                String columnName = metaData.getColumnName(i);
                Object value = rs.getObject(i);

                try {
                    Field field = clazz.getDeclaredField(columnName);
                    field.setAccessible(true);

                    if (value != null) {
                        field.set(obj, value);
                    }
                } catch (NoSuchFieldException ignored) {
                    // 如果字段不存在，跳过
                }
            }

            list.add(obj);
        }

        return list;
    }
}
