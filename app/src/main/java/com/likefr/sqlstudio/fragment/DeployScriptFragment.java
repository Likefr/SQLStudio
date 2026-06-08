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

public class DeployScriptFragment extends Fragment {

    private TextView tvScript;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_deploy_script, container, false);
        tvScript = root.findViewById(R.id.tvScript);
        return root;
    }

    public void setScript(String sql) {
        if (tvScript != null) tvScript.setText(sql != null ? sql : "");
    }

    public static DeployScriptFragment newInstance() {
        return new DeployScriptFragment();
    }
}
