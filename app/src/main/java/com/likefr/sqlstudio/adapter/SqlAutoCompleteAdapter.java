package com.likefr.sqlstudio.adapter;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;

import com.likefr.sqlstudio.data.SqlKeywords;

import java.util.ArrayList;
import java.util.List;

public class SqlAutoCompleteAdapter extends BaseAdapter implements Filterable {

    private final Context context;
    private final int resource;
    private final List<String> allKeywords;
    private List<String> filtered = new ArrayList<>();
    private String currentQuery = "";

    public SqlAutoCompleteAdapter(Context context, int resource) {
        this.context = context;
        this.resource = resource;
        this.allKeywords = new ArrayList<>();
        for (String kw : SqlKeywords.KEYWORDS) {
            this.allKeywords.add(kw);
        }
        this.filtered.addAll(allKeywords);
    }

    @Override
    public int getCount() {
        return filtered.size();
    }

    @Override
    public String getItem(int position) {
        return filtered.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        TextView tv;
        if (convertView == null) {
            tv = (TextView) LayoutInflater.from(context).inflate(resource, parent, false);
        } else {
            tv = (TextView) convertView;
        }
        String keyword = filtered.get(position);
        tv.setTextColor(Color.parseColor("#C0CAF5"));
        tv.setTextSize(14);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setPadding(12, 8, 12, 8);

        // Highlight matching part
        String kwUpper = keyword.toUpperCase();
        String qUpper = currentQuery.toUpperCase();
        int idx = kwUpper.indexOf(qUpper);
        if (idx >= 0 && qUpper.length() > 0) {
            SpannableString ss = new SpannableString(keyword);
            ForegroundColorSpan highlightSpan = new ForegroundColorSpan(Color.parseColor("#7AA2F7"));
            ss.setSpan(highlightSpan, idx, idx + qUpper.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(ss);
        } else {
            tv.setText(keyword);
        }
        return tv;
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults results = new FilterResults();
                if (constraint == null || constraint.length() == 0) {
                    results.values = allKeywords;
                    results.count = allKeywords.size();
                    return results;
                }
                currentQuery = constraint.toString();
                String query = currentQuery.toUpperCase();
                List<String> matches = new ArrayList<>();
                for (String kw : allKeywords) {
                    if (kw.toUpperCase().startsWith(query)) {
                        matches.add(kw);
                    }
                }
                results.values = matches;
                results.count = matches.size();
                return results;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                @SuppressWarnings("unchecked")
                List<String> newFiltered = (List<String>) results.values;
                filtered = newFiltered;
                if (results.count > 0) {
                    notifyDataSetChanged();
                } else {
                    notifyDataSetInvalidated();
                }
            }
        };
    }
}
