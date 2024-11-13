package com.example.watermonitor.Fragment;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.example.watermonitor.Activity.InputSampleInfoActivity;
import com.example.watermonitor.Activity.ItemListActivity;
import com.example.watermonitor.R;
import com.example.watermonitor.Activity.TrainModelActivity;
import com.example.watermonitor.Activity.SpeciesIdentificationActivity;


public class homeFragment extends Fragment {
    private static final String TAG="PhoneSensor";
    private static final String ARG_PARAM1 = "param1";
    private static final String ARG_PARAM2 = "param2";
    private String mParam1;
    private String mParam2;
    //绑定按钮控件
    private Button btn_SampleDetection;
    private Button btn_ModelTraining;
    private Button btn_SpeciesIdentification;
    private TextView tv_ViewHistory;

    public homeFragment() {
        // Required empty public constructor
    }

    public static homeFragment newInstance(String param1, String param2) {
        homeFragment fragment = new homeFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PARAM1, param1);
        args.putString(ARG_PARAM2, param2);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mParam1 = getArguments().getString(ARG_PARAM1);
            mParam2 = getArguments().getString(ARG_PARAM2);
        }

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        // 加载Fragment的布局文件
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        // 初始化按钮
        btn_SampleDetection = view.findViewById(R.id.btn_SampleDetection);
        btn_ModelTraining =  view.findViewById(R.id.btn_ModelTraining);
        btn_SpeciesIdentification = view.findViewById(R.id.btn_SpeciesIdentification);
        tv_ViewHistory = view.findViewById(R.id.tv_ViewHistory);
        //对按钮设置监听事件
        btn_SampleDetection.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Log.e(TAG,"样品检测");
                Log.d(TAG, "进入样品检测");
                Intent intent = new Intent(getActivity(), InputSampleInfoActivity.class);
                startActivity(intent);

            }
        });

        btn_ModelTraining.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "模型训练");
                Log.d(TAG, "进入模型训练");
                Intent intent = new Intent(getActivity(), TrainModelActivity.class);
                startActivity(intent);
            }
        });

        btn_SpeciesIdentification.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "样品鉴别");
                Log.d(TAG, "进入样品鉴别");
                Intent intent = new Intent(getActivity(), SpeciesIdentificationActivity.class);
                startActivity(intent);
            }
        });

        tv_ViewHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "onClick: 点击查看历史数据");
                Intent intent = new Intent(getActivity(), ItemListActivity.class);
                startActivity(intent);

            }
        });


        return view;
    }
}