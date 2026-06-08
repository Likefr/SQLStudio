package com.likefr.sqlstudio.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.likefr.sqlstudio.R;

public class DdlCompareFragment extends Fragment {

    private TextView tvSourceDdl, tvTargetDdl;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_ddl_compare, container, false);
        tvSourceDdl = root.findViewById(R.id.tvSourceDdl);
        tvTargetDdl = root.findViewById(R.id.tvTargetDdl);
        return root;
    }

    public void setDdl(String source, String target) {
        if (tvSourceDdl != null) tvSourceDdl.setText(source != null ? source : "(无)");
        if (tvTargetDdl != null) tvTargetDdl.setText(target != null ? target : "(无)");
    }

    public static DdlCompareFragment newInstance() {
        return new DdlCompareFragment();
    }
}
