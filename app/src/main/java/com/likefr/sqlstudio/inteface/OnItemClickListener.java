package com.likefr.sqlstudio.inteface;

import com.likefr.sqlstudio.bean.DatabaseConnectionItem;

/**
 * @author Likefr
 */
public interface OnItemClickListener {
    void onItemClick(int position, DatabaseConnectionItem databaseConnectionItem);
    void onItemLongClick(int position);

    void onTopClick(int position);
    void onEditClick(int position);
    void onDeleteClick(int position);
}
